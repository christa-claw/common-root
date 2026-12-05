// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Christa Claw
package org.religioustext.app.config;

import com.vaadin.flow.spring.SpringServlet;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.religioustext.app.i18n.LocaleUtil;
import org.religioustext.app.i18n.TranslationProvider;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.web.servlet.ServletRegistrationBean;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.HtmlUtils;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.Enumeration;
import java.util.Locale;
import java.util.Set;
import java.util.function.BooleanSupplier;

/**
 * Holds page requests back with a {@code 503} until the Vaadin servlet has started.
 *
 * <p>Spring Boot's embedded Tomcat opens its port <em>before</em> it initialises
 * load-on-startup servlets. In that window, about a second on a cold start and on
 * every deploy, Vaadin's {@code SpringServlet.getService()} is still {@code null},
 * and Vaadin's own security check
 * ({@code com.vaadin.flow.spring.security.RequestUtil#isAnonymousRoute}) answers
 * "not a public view" for <em>every</em> route when it cannot reach the service.
 * Spring Security then sends {@code /}, {@code /reader} and every topic page to
 * {@code /login}, so a reader who arrives in that second lands on the sign-in form
 * of a site that needs no account.
 *
 * <p>This filter runs ahead of the security chain ({@link #ORDER}) and, while the
 * service is missing, answers with {@code 503 Service Unavailable},
 * {@code Retry-After: 1} and a small page that reloads itself, in the visitor's
 * language from {@code Accept-Language} (one of {@link LocaleUtil#LOCALES}, else
 * English). Once the servlet is up the filter opens for good and never checks
 * again. {@code /api/**} is never held: the API does not go through Vaadin, and
 * {@code /api/v1/health} must answer during startup.
 *
 * <p>Pattern: Gate — a latch that closes the door until a readiness condition
 * holds, then stays open.
 *
 * @author Christa Claw
 * @version 1.2.6-SNAPSHOT
 * @since 1.2.6
 * @see SecurityConfig
 */
@Component
@Order(StartupGateFilter.ORDER)
public class StartupGateFilter extends OncePerRequestFilter {

    /**
     * Just after Spring's character-encoding filter ({@link Ordered#HIGHEST_PRECEDENCE})
     * and well before the Spring Security chain ({@code -100}).
     */
    static final int ORDER = Ordered.HIGHEST_PRECEDENCE + 10;

    /** Seconds the browser is told to wait before trying again. */
    static final int RETRY_SECONDS = 1;

    /** Locales written right to left, for the page's {@code dir} attribute. */
    private static final Set<String> RTL = Set.of("ar", "he");

    private final BooleanSupplier started;
    private final TranslationProvider translations;

    /** Set once the servlet is up; read without locking on every request after that. */
    private volatile boolean open;

    /**
     * The production constructor: the gate opens when Vaadin's servlet has a service.
     *
     * @param aVaadinRegistration  Vaadin's servlet registration (from its Spring Boot
     *                             auto-configuration); missing means there is no
     *                             Vaadin servlet to wait for, and the gate stays open
     * @param aTranslationProvider the UI string bundles, for the waiting page's text
     */
    @Autowired
    public StartupGateFilter(
             final ObjectProvider<ServletRegistrationBean<SpringServlet>> aVaadinRegistration
            , final TranslationProvider aTranslationProvider) {
        this(() -> isServiceUp(aVaadinRegistration.getIfAvailable()), aTranslationProvider);
    }

    /**
     * For tests: the readiness check is given directly.
     *
     * @param aStartedCheck        answers {@code true} once page requests can be served
     * @param aTranslationProvider the UI string bundles, for the waiting page's text
     */
    StartupGateFilter(final BooleanSupplier aStartedCheck, final TranslationProvider aTranslationProvider) {
        this.started = aStartedCheck;
        this.translations = aTranslationProvider;
    }

    /**
     * Whether Vaadin's servlet has been initialised: {@code init()} is what creates its
     * {@code VaadinServletService}.
     *
     * @param aRegistration Vaadin's servlet registration, or {@code null} if there is none
     * @return {@code true} if there is no Vaadin servlet or it has its service
     */
    static boolean isServiceUp(final ServletRegistrationBean<SpringServlet> aRegistration) {
        if (aRegistration == null) return true;
        final SpringServlet servlet = aRegistration.getServlet();
        return servlet == null || servlet.getService() != null;
    }

    @Override
    protected boolean shouldNotFilter(final HttpServletRequest aRequest) {
        return open || aRequest.getRequestURI().startsWith("/api/");
    }

    @Override
    protected void doFilterInternal(
             final HttpServletRequest aRequest
            , final HttpServletResponse aResponse
            , final FilterChain aChain) throws ServletException, IOException {
        if (started.getAsBoolean()) {
            open = true;
            aChain.doFilter(aRequest, aResponse);
            return;
        }
        final Locale locale = pickLocale(aRequest.getLocales());
        aResponse.setStatus(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
        aResponse.setHeader("Retry-After", Integer.toString(RETRY_SECONDS));
        aResponse.setHeader("Cache-Control", "no-store");
        aResponse.setContentType("text/html;charset=UTF-8");
        aResponse.setCharacterEncoding(StandardCharsets.UTF_8.name());
        aResponse.getWriter().write(page(locale));
    }

    /**
     * The first of the browser's languages that the site offers, matched on language
     * alone ({@code fi-FI} gives Finnish), or English.
     *
     * @param theLocales the request's locales in preference order ({@code Accept-Language})
     * @return one of {@link LocaleUtil#LOCALES}
     */
    static Locale pickLocale(final Enumeration<Locale> theLocales) {
        for (final Locale wanted : Collections.list(theLocales)) {
            for (final Locale offered : LocaleUtil.LOCALES) {
                if (offered.getLanguage().equals(wanted.getLanguage())) return offered;
            }
        }
        return LocaleUtil.EN;
    }

    /**
     * The waiting page: the site's name, one sentence, and a one-second refresh.
     *
     * @param aLocale the page's language
     * @return a complete HTML document
     */
    String page(final Locale aLocale) {
        final String lang = aLocale.toLanguageTag();
        final String dir = RTL.contains(aLocale.getLanguage()) ? "rtl" : "ltr";
        // The UTF-8 overload escapes only the markup characters; the one-argument
        // form would also turn letters such as "ä" into named entities.
        final String utf8 = StandardCharsets.UTF_8.name();
        final String title = HtmlUtils.htmlEscape(translations.getTranslation("startup.title", aLocale), utf8);
        final String message = HtmlUtils.htmlEscape(translations.getTranslation("startup.message", aLocale), utf8);
        return "<!doctype html><html lang=\"" + lang + "\" dir=\"" + dir + "\"><head>"
            + "<meta charset=\"utf-8\">"
            + "<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">"
            + "<meta http-equiv=\"refresh\" content=\"" + RETRY_SECONDS + "\">"
            + "<title>" + title + "</title>"
            + "<style>body{font-family:system-ui,sans-serif;margin:0;min-height:100vh;display:flex;"
            + "align-items:center;justify-content:center;background:#faf8f5;color:#333}"
            + "@media (prefers-color-scheme:dark){body{background:#1b1a18;color:#ddd}}"
            + "p{margin:0 16px;text-align:center}</style>"
            + "</head><body><p>" + message + "</p></body></html>";
    }
}

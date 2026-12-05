// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Christa Claw
package org.religioustext.app.config;

import com.vaadin.flow.spring.SpringServlet;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.Test;
import org.religioustext.app.i18n.LocaleUtil;
import org.religioustext.app.i18n.TranslationProvider;
import org.springframework.boot.web.servlet.ServletRegistrationBean;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * {@link StartupGateFilter}: page requests wait with a {@code 503} until Vaadin's
 * servlet is up, instead of being sent to {@code /login} by the security chain.
 */
class StartupGateFilterTest {

    private final TranslationProvider translations = new TranslationProvider();

    private static MockHttpServletRequest get(final String aPath) {
        final MockHttpServletRequest request = new MockHttpServletRequest("GET", aPath);
        request.setRequestURI(aPath);
        return request;
    }

    @Test
    void holdsPageRequestsWithA503WhileVaadinIsStarting() throws Exception {
        final StartupGateFilter gate = new StartupGateFilter(() -> false, translations);
        final MockHttpServletResponse response = new MockHttpServletResponse();
        final MockFilterChain chain = new MockFilterChain();

        gate.doFilter(get("/topics/christianity/healing"), response, chain);

        assertThat(response.getStatus()).isEqualTo(503);
        assertThat(response.getHeader("Retry-After")).isEqualTo("1");
        assertThat(response.getHeader("Cache-Control")).isEqualTo("no-store");
        assertThat(response.getRedirectedUrl()).isNull();
        assertThat(response.getContentAsString())
            .contains("http-equiv=\"refresh\"")
            .contains("Common Root? is starting.");
        assertThat(chain.getRequest()).as("the security chain is not reached").isNull();
    }

    @Test
    void passesThroughOnceStartedAndStopsChecking() throws Exception {
        final AtomicInteger checks = new AtomicInteger();
        final StartupGateFilter gate = new StartupGateFilter(() -> { checks.incrementAndGet(); return true; }, translations);

        final MockFilterChain first = new MockFilterChain();
        gate.doFilter(get("/reader"), new MockHttpServletResponse(), first);
        final MockFilterChain second = new MockFilterChain();
        gate.doFilter(get("/"), new MockHttpServletResponse(), second);

        assertThat(first.getRequest()).isNotNull();
        assertThat(second.getRequest()).isNotNull();
        assertThat(checks).as("the gate stays open once it has opened").hasValue(1);
    }

    @Test
    void neverHoldsTheApi() throws Exception {
        final StartupGateFilter gate = new StartupGateFilter(() -> false, translations);
        final MockHttpServletResponse response = new MockHttpServletResponse();
        final FilterChain chain = new MockFilterChain();

        gate.doFilter(get("/api/v1/health"), response, chain);

        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(((MockFilterChain) chain).getRequest()).isNotNull();
    }

    @Test
    void answersInTheVisitorsLanguage() throws Exception {
        final StartupGateFilter gate = new StartupGateFilter(() -> false, translations);
        final MockHttpServletRequest request = get("/");
        request.addPreferredLocale(Locale.forLanguageTag("fi-FI"));
        final MockHttpServletResponse response = new MockHttpServletResponse();

        gate.doFilter(request, response, new MockFilterChain());

        assertThat(response.getContentAsString())
            .contains("lang=\"fi\"")
            .contains("Common Root? käynnistyy.");
    }

    @Test
    void writesHebrewRightToLeft() {
        final StartupGateFilter gate = new StartupGateFilter(() -> false, translations);

        assertThat(gate.page(Locale.forLanguageTag("he"))).contains("dir=\"rtl\"");
        assertThat(gate.page(LocaleUtil.EN)).contains("dir=\"ltr\"");
    }

    @Test
    void picksTheFirstOfferedLanguageElseEnglish() {
        assertThat(StartupGateFilter.pickLocale(Collections.enumeration(List.of(
            Locale.forLanguageTag("pt-BR"), Locale.forLanguageTag("de-AT")))))
            .isEqualTo(LocaleUtil.DE);
        assertThat(StartupGateFilter.pickLocale(Collections.enumeration(List.of(
            Locale.forLanguageTag("pt-BR")))))
            .isEqualTo(LocaleUtil.EN);
    }

    @Test
    void everyBundleHasTheWaitingPageText() {
        for (final Locale locale : LocaleUtil.LOCALES) {
            assertThat(translations.getTranslation("startup.title", locale)).as(locale + " title").isNotEqualTo("startup.title");
            assertThat(translations.getTranslation("startup.message", locale)).as(locale + " message").startsWith("Common Root?");
        }
    }

    @Test
    void isUpOnlyOnceTheServletHasItsService() {
        assertThat(StartupGateFilter.isServiceUp(null)).as("no Vaadin servlet: nothing to wait for").isTrue();
        final SpringServlet notStarted = new SpringServlet(null, false);
        assertThat(StartupGateFilter.isServiceUp(new ServletRegistrationBean<>(notStarted)))
            .as("init() has not run, so there is no service yet").isFalse();
    }
}

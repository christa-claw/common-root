// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Christa Claw
package org.religioustext.app.ui.components;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.html.Anchor;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.server.VaadinService;
import com.vaadin.flow.server.VaadinSession;
import com.vaadin.flow.spring.security.AuthenticationContext;
import org.religioustext.app.service.UserService;

/**
 * The account controls at the end of the shared site header: for a visitor,
 * {@code Sign In} and {@code Create Account}; for a signed-in reader, their name
 * (linking to {@code /profile}) and {@code Sign Out}.
 *
 * <p>Every content page built on {@code SiteHeader} gets them, so a visitor can
 * sign in, and a reader sign out, from any page, not only from the home page and
 * the reader, which build their own headers.
 *
 * <p><b>Returning to the page.</b> {@code Sign In} is a button, not a link, so that
 * at click time it can remember where the visitor was: it stores the current path
 * under {@link #POST_LOGIN_REDIRECT_ATTR}, which the home page consumes after a
 * successful sign-in and forwards to (see {@link #isSafeReturnPath}). It also drops
 * any stale Spring Security saved request, the same rule the reader's own
 * {@code Sign In} follows, so a protected page bounced days ago cannot hijack it.
 *
 * <p>A plain component rather than a Spring bean, like {@link ThemeToggle}: the
 * services come from the Vaadin instantiator because the header is built per page.
 *
 * @author Christa Claw
 * @version 1.3.3-SNAPSHOT
 * @since 1.3.3
 */
public final class AccountLinks extends Span {

    /**
     * The session attribute holding the local path to return to after sign-in.
     * The same key the reader uses, so the home page has one place to look.
     */
    public static final String POST_LOGIN_REDIRECT_ATTR = "cr.postLoginRedirect";

    /**
     * Builds the controls for the current visitor.
     *
     * @param theLabels the translated labels, in order: sign in, create account,
     *                  sign out
     */
    public AccountLinks(final String... theLabels) {
        getStyle().set("display", "inline-flex").set("align-items", "center")
            .set("gap", "10px").set("white-space", "nowrap");
        final var instantiator = VaadinService.getCurrent().getInstantiator();
        final AuthenticationContext auth = instantiator.getOrCreate(AuthenticationContext.class);
        if (auth.isAuthenticated()) {
            final UserService users = instantiator.getOrCreate(UserService.class);
            final Anchor profile = new Anchor("/profile",
                users.displayLabel(auth.getPrincipalName().orElse("")));
            profile.getStyle().set("font-size", "14px")
                .set("color", "var(--lumo-secondary-text-color)").set("text-decoration", "none");
            final Button signOut = new Button(theLabels[2], e -> auth.logout());
            signOut.addThemeVariants(ButtonVariant.LUMO_TERTIARY_INLINE);
            signOut.getStyle().set("font-size", "14px");
            add(profile, signOut);
        } else {
            final Button signIn = new Button(theLabels[0], e -> signIn());
            signIn.addThemeVariants(ButtonVariant.LUMO_TERTIARY_INLINE);
            signIn.getStyle().set("font-size", "14px")
                .set("color", "var(--cr-brand, var(--lumo-primary-color))").set("font-weight", "600");
            final Anchor create = new Anchor("/register", theLabels[1]);
            // a new account comes back here too, once it is confirmed and signed in
            create.getElement().addEventListener("click", e -> getUI().ifPresent(AccountLinks::rememberHere));
            create.getStyle().set("font-size", "14px").set("background", "#c9a84c")
                .set("color", "#1a3a5c").set("font-weight", "600").set("padding", "5px 12px")
                .set("border-radius", "4px").set("text-decoration", "none");
            add(signIn, create);
        }
    }

    /** Remembers the current page, clears any stale saved request, and opens the sign-in page. */
    private void signIn() {
        VaadinSession.getCurrent().getSession().removeAttribute("SPRING_SECURITY_SAVED_REQUEST");
        getUI().ifPresent(ui -> {
            rememberHere(ui);
            ui.navigate("login");
        });
    }

    /**
     * Stores the page a UI is showing as the place to return to after sign-in,
     * if {@link #isSafeReturnPath} allows it. Used by {@code Sign In}, and by
     * {@code Create Account}, since a new reader signs in once the account is
     * confirmed and should come back to the same passage or topic.
     *
     * @param aUi the UI whose current page to remember
     */
    public static void rememberHere(final com.vaadin.flow.component.UI aUi) {
        final String here = "/" + aUi.getInternals().getActiveViewLocation().getPathWithQueryParameters();
        if (isSafeReturnPath(here)) {
            VaadinSession.getCurrent().getSession().setAttribute(POST_LOGIN_REDIRECT_ATTR, here);
        }
    }

    /**
     * Whether a stored path may be forwarded to after sign-in: a path on this
     * site, not another host ({@code //evil.example}, {@code /\evil}), and not the
     * sign-in, sign-up or sign-out pages themselves.
     *
     * @param aPath the stored path, with any query string
     * @return {@code true} if it is safe and useful to return to
     */
    public static boolean isSafeReturnPath(final String aPath) {
        if (aPath == null || !aPath.startsWith("/") || aPath.length() < 2) return false;
        if (aPath.startsWith("//") || aPath.contains("\\") || aPath.contains("://")) return false;
        final String route = aPath.substring(1).split("[?#]", 2)[0];
        return !(route.equals("login") || route.equals("register") || route.equals("logout")
            || route.startsWith("login/") || route.startsWith("register/"));
    }
}

// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Christa Claw
package org.religioustext.app.ui.views;

import org.religioustext.app.ui.Analytics;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.formlayout.FormLayout;
import com.vaadin.flow.component.html.Anchor;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.textfield.Autocomplete;
import com.vaadin.flow.component.textfield.EmailField;
import com.vaadin.flow.component.textfield.PasswordField;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.router.HasDynamicTitle;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.server.auth.AnonymousAllowed;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.religioustext.app.service.UserService;
import org.religioustext.app.i18n.LocaleUtil;

/**
 * Account creation page. Accessible without authentication.
 *
 * On success the user is redirected to /login?registered so a confirmation
 * notification is shown. Auto-login after registration is a future iteration.
 *
 * Reading and studying is always free — no account needed. The page lists
 * what an account adds ({@link AccountPerks}, shared with the home page), and
 * everything on it is in the reader's language.
 */
@Route("register")
@AnonymousAllowed
public class RegisterView extends VerticalLayout implements HasDynamicTitle {

    private static final Logger log = LoggerFactory.getLogger(RegisterView.class);

    private final UserService userService;

    public RegisterView(final UserService aUserService, final BuildInfo aBuildInfo) {
        this.userService = aUserService;

        setSizeFull();
        setAlignItems(Alignment.CENTER);
        // Centred when it fits; on a short screen it starts at the top and scrolls
        // (justify-content:center would push the title above the visible area).
        setJustifyContentMode(JustifyContentMode.START);
        getStyle().set("overflow", "auto");

        final Div card = new Div();
        card.getStyle().set("margin", "auto 0");
        card.getStyle()
            .set("width", "100%")
            .set("max-width", "400px")
            .set("display", "flex")
            .set("flex-direction", "column")
            .set("gap", "8px");

        final H2 title = new H2(t("register.title"));
        title.getStyle().set("margin", "0 0 4px 0");

        final Paragraph note = new Paragraph(t("account.more.intro"));
        note.getStyle()
            .set("font-size", "13px")
            .set("color", "var(--lumo-secondary-text-color)")
            .set("margin", "0");
        final var perks = AccountPerks.list(this::t, "var(--lumo-secondary-text-color)");
        perks.getStyle().set("font-size", "13px").set("margin", "0 0 8px 0");

        final EmailField email = new EmailField(t("register.email"));
        email.setWidthFull();
        email.setRequired(true);
        email.setPlaceholder(t("register.email.placeholder"));
        // the hints tell a browser what each field is, so it neither fills a saved address into
        // the display name nor a saved password into a new account; it offers a new one instead
        email.setAutocomplete(Autocomplete.USERNAME);

        final TextField displayName = new TextField(t("register.displayName"));
        displayName.setWidthFull();
        displayName.setPlaceholder(t("register.displayName.placeholder"));
        displayName.setAutocomplete(Autocomplete.NICKNAME);

        final PasswordField password = new PasswordField(t("register.password"));
        password.setWidthFull();
        password.setRequired(true);
        password.setHelperText(t("register.password.helper"));
        password.setAutocomplete(Autocomplete.NEW_PASSWORD);

        final PasswordField confirm = new PasswordField(t("register.confirm"));
        confirm.setWidthFull();
        confirm.setRequired(true);
        confirm.setAutocomplete(Autocomplete.NEW_PASSWORD);

        final FormLayout form = new FormLayout(email, displayName, password, confirm);
        form.setWidthFull();
        form.setResponsiveSteps(new FormLayout.ResponsiveStep("0", 1));

        final Span errorMsg = new Span();
        errorMsg.getStyle()
            .set("color", "var(--lumo-error-color)")
            .set("font-size", "13px")
            .set("display", "none");

        final Button submit = new Button(t("register.submit"));
        submit.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        submit.setWidthFull();
        submit.addClickListener(e -> handleSubmit(
            email, displayName, password, confirm, errorMsg));

        // Allow submitting by pressing Enter in the confirm-password field
        confirm.addKeyPressListener(com.vaadin.flow.component.Key.ENTER,
            e -> handleSubmit(email, displayName, password, confirm, errorMsg));

        // the rules a published comment keeps, readable before the account exists
        final Paragraph terms = new Paragraph();
        terms.add(t("register.terms") + " ");
        terms.add(new Anchor("/terms", t("terms.link")));
        terms.getStyle().set("font-size", "13px").set("margin", "4px 0 0 0")
            .set("color", "var(--lumo-secondary-text-color)");

        final Paragraph signIn = new Paragraph();
        signIn.add(t("register.haveAccount") + " ");
        signIn.add(new Anchor("login", t("register.signIn")));
        signIn.getStyle().set("font-size", "14px").set("margin-top", "4px");

        final Paragraph back = new Paragraph();
        back.add(new Anchor("/", t("register.back")));
        back.getStyle().set("font-size", "13px")
            .set("color", "var(--lumo-secondary-text-color)");

        card.add(title, note, perks, form, errorMsg, terms, submit, signIn, back);
        add(card, aBuildInfo.pinned());
    }

    private void handleSubmit(final EmailField anEmailField,
                              final TextField aDisplayName,
                              final PasswordField aPassword,
                              final PasswordField aConfirm,
                              final Span anErrorMsg) {
        clearError(anErrorMsg);

        final String emailVal = anEmailField.getValue().trim();
        final String nameVal  = aDisplayName.getValue().trim();
        final String passVal  = aPassword.getValue();
        final String confVal  = aConfirm.getValue();

        if (emailVal.isEmpty())             { error(anErrorMsg, t("register.error.emailRequired")); return; }
        if (!emailVal.contains("@"))        { error(anErrorMsg, t("register.error.emailInvalid")); return; }
        if (passVal.length() < 8)           { error(anErrorMsg, t("register.error.passwordShort")); return; }
        if (!passVal.equals(confVal))       { error(anErrorMsg, t("register.error.mismatch")); return; }

        try {
            userService.register(emailVal, nameVal.isEmpty() ? null : nameVal, passVal);
            Analytics.trackWhenReady(this, "register-complete");
            getUI().ifPresent(ui -> ui.navigate("login?registered"));
        } catch (final UserService.EmailAlreadyUsedException ex) {
            Analytics.trackWhenReady(this, "register-failure", "reason", "email-taken");   // never the address itself
            error(anErrorMsg, t("register.error.emailTaken"));
        } catch (final Exception ex) {
            Analytics.trackWhenReady(this, "register-failure", "reason", "error");
            log.error("Registration failed for {}", emailVal, ex);
            error(anErrorMsg, t("register.error.failed"));
        }
    }

    @Override
    public String getPageTitle() {
        return t("register.title") + " — Common Root?";
    }

    /** Translate a key in the reader's language; unknown keys fall back to English. */
    private String t(final String aKey) {
        return getTranslation(aKey, LocaleUtil.currentLocale());
    }

    private void error(final Span anElement, final String aMessage) {
        anElement.setText(aMessage);
        anElement.getStyle().set("display", "block");
    }

    private void clearError(final Span anElement) {
        anElement.setText("");
        anElement.getStyle().set("display", "none");
    }
}

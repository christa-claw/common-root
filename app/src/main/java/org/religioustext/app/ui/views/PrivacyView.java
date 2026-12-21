// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Christa Claw
package org.religioustext.app.ui.views;

import com.vaadin.flow.component.html.Anchor;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.router.HasDynamicTitle;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.server.auth.AnonymousAllowed;

import org.religioustext.app.i18n.LocaleUtil;

import java.util.List;

/**
 * {@code /privacy}: what the website and the Android app keep, why, and how to take it away
 * or delete it. Public, as Google Play requires of the policy an app links to; its
 * {@code #delete} section is the web page Play asks for where anyone can learn how to have an
 * account deleted without installing the app.
 *
 * <p>Every statement here is a fact about the code or the server; when one of them changes
 * (a new outside service, a log that starts keeping addresses), this page changes with it.
 *
 * @author Christa Claw
 * @version 1.3.3-SNAPSHOT
 * @since 1.3.3
 */
@Route("privacy")
@AnonymousAllowed
public class PrivacyView extends VerticalLayout implements HasDynamicTitle {

    /** The sections in page order; each has {@code privacy.<name>.h} and {@code .p} keys. */
    static final List<String> SECTIONS = List.of(
        "reading", "counts", "account", "comments", "email", "dictation", "where", "export", "delete", "contact");

    /**
     * @param aBuildInfo the build identity, for the shared header
     */
    public PrivacyView(final BuildInfo aBuildInfo) {
        setSizeFull();
        setPadding(false);
        setSpacing(false);
        getStyle().set("overflow-y", "auto").set("overflow-x", "hidden");
        final Div page = new Div();
        page.setWidthFull();
        page.getStyle().set("padding", "40px 10% 64px").set("box-sizing", "border-box")
            .set("background", "var(--cr-surface-2, #f0f4f8)");
        add(new SiteHeader(aBuildInfo), page);

        final H1 title = new H1(t("privacy.title"));
        title.getStyle().set("color", "var(--cr-ink-navy, #1a3a5c)").set("margin", "0 0 8px 0")
            .set("border-bottom", "3px solid #c9a84c").set("padding-bottom", "8px")
            .set("display", "inline-block");
        page.add(title, paragraph(t("privacy.lead")), paragraph(t("privacy.updated")));
        for (final String s : SECTIONS) {
            final H2 h = new H2(t("privacy." + s + ".h"));
            h.setId(s);
            h.getStyle().set("color", "var(--cr-ink-navy, #1a3a5c)").set("font-size", "20px")
                .set("margin", "28px 0 8px 0");
            page.add(h, paragraph(t("privacy." + s + ".p")));
        }
        final Paragraph terms = paragraph("");
        terms.add(new Anchor("/terms", t("terms.link")));
        page.add(terms);
    }

    /** {@inheritDoc} */
    @Override
    public String getPageTitle() {
        return t("privacy.title") + " | Common Root?";
    }

    private static Paragraph paragraph(final String aText) {
        final Paragraph p = new Paragraph(aText);
        p.getStyle().set("color", "var(--cr-ink-2, #444)").set("font-size", "15px")
            .set("margin", "0 0 12px").set("max-width", "760px").set("line-height", "1.65");
        return p;
    }

    private String t(final String aKey) {
        return getTranslation(aKey, LocaleUtil.currentLocale());
    }
}

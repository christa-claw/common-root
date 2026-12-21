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
 * {@code /terms}: the terms of use of the website and the Android app: reading, the texts'
 * own licences, accounts, what a published comment may not contain, who owns it, and how
 * reports and moderation work. Public, so Google Play can link to it, and so the rules a
 * comment must keep can be read before an account exists.
 *
 * <p>Every statement here is a fact about how the site works (a comment linking elsewhere
 * waits for a moderator, anyone may report one); when that changes, this page changes too.
 * The page has the same shape as {@link PrivacyView}, and each links to the other.
 *
 * @author Christa Claw
 * @version 1.3.6-SNAPSHOT
 * @since 1.3.6
 */
@Route("terms")
@AnonymousAllowed
public class TermsView extends VerticalLayout implements HasDynamicTitle {

    /** The sections in page order; each has {@code terms.<name>.h} and {@code .p} keys. */
    static final List<String> SECTIONS = List.of(
        "reading", "texts", "account", "comments", "yours", "moderation", "changes", "contact");

    /**
     * @param aBuildInfo the build identity, for the shared header
     */
    public TermsView(final BuildInfo aBuildInfo) {
        setSizeFull();
        setPadding(false);
        setSpacing(false);
        getStyle().set("overflow-y", "auto").set("overflow-x", "hidden");
        final Div page = new Div();
        page.setWidthFull();
        page.getStyle().set("padding", "40px 10% 64px").set("box-sizing", "border-box")
            .set("background", "var(--cr-surface-2, #f0f4f8)");
        add(new SiteHeader(aBuildInfo), page);

        final H1 title = new H1(t("terms.title"));
        title.getStyle().set("color", "var(--cr-ink-navy, #1a3a5c)").set("margin", "0 0 8px 0")
            .set("border-bottom", "3px solid #c9a84c").set("padding-bottom", "8px")
            .set("display", "inline-block");
        page.add(title, paragraph(t("terms.lead")), paragraph(t("terms.updated")));
        for (final String s : SECTIONS) {
            final H2 h = new H2(t("terms." + s + ".h"));
            h.setId(s);
            h.getStyle().set("color", "var(--cr-ink-navy, #1a3a5c)").set("font-size", "20px")
                .set("margin", "28px 0 8px 0");
            page.add(h, paragraph(t("terms." + s + ".p")));
        }
        final Paragraph privacy = paragraph("");
        privacy.add(new Anchor("/privacy", t("privacy.link")));
        page.add(privacy);
    }

    /** {@inheritDoc} */
    @Override
    public String getPageTitle() {
        return t("terms.title") + " | Common Root?";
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

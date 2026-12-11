// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Christa Claw
package org.religioustext.app.ui.views;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.html.Anchor;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;

import org.religioustext.app.i18n.LocaleUtil;

import java.util.function.Function;

/**
 * One text's card on the texts page: badge, name, language · year · licence, the whole
 * card opening the reader, with an info corner when the text has an info page and a
 * print corner when it can be printed.
 *
 * <p>Moved here from the front page ({@code AboutView}), where the cards used to be.
 *
 * <p>Pattern: Factory Method — {@link #of} builds either a bare card anchor or a
 * positioned wrapper holding the anchor and its corner links, since a link inside the
 * card's own anchor would be a nested {@code <a>}.
 *
 * @author Christa Claw
 * @version 1.2.8-SNAPSHOT
 * @since 1.2.8
 */
final class TextCard {

    private TextCard() { }

    /**
     * A card.
     *
     * @param anAbbr      the badge text, and the key its info page is looked up by
     * @param aName       the name shown
     * @param aMeta       the line under the name: language · year · licence, already joined
     * @param aReaderHref where clicking the card goes
     * @param theBundle   translation lookup for the card's own labels
     * @return the component to add to a grid
     */
    static Component of(final String anAbbr, final String aName, final String aMeta,
                        final String aReaderHref,
                        final Function<String, String> theBundle) {
        final Div card = new Div();
        card.getStyle()
            .set("background", "var(--cr-surface, white)").set("border-radius", "6px")
            .set("padding", "14px 16px").set("border", "1px solid var(--cr-line, #e0e8f0)")
            .set("display", "flex").set("align-items", "center").set("gap", "12px");

        final String pageKey = EditionInfo.pageKey(anAbbr);

        final Span abbrSpan = new Span(anAbbr);
        abbrSpan.getStyle()
            .set("background", "#1a3a5c").set("color", "white")
            .set("font-weight", "700").set("font-size", "13px")
            .set("padding", "4px 10px").set("border-radius", "4px").set("white-space", "nowrap");
        // The info corner is pinned over the card's top-left, where the badge sits:
        // indent the badge past it (26px leaves a 5px gap) rather than move the corner.
        if (pageKey != null) abbrSpan.getStyle().set("margin-left", "26px");

        final Div info = new Div();
        info.getStyle().set("flex-grow", "1");
        final Span nameSpan = new Span(aName);
        nameSpan.getStyle().set("font-weight", "600").set("font-size", "14px")
                .set("color", "var(--cr-ink-navy, #1a3a5c)").set("display", "block");
        final Span meta = new Span(aMeta);
        meta.getStyle().set("font-size", "12px").set("color", "var(--cr-ink-3, #888)");
        info.add(nameSpan, meta);
        // A printable edition gets room under its details for the print corner.
        final boolean printable = EditionInfoView.PRINT_READY.contains(anAbbr);
        if (printable) card.getStyle().set("padding-bottom", "38px");

        card.add(abbrSpan, info);

        // The whole card is the link: a plain Anchor, since the target is a full /reader?… URL.
        final Anchor open = new Anchor(aReaderHref, card);
        open.getElement().setAttribute("title", theBundle.apply("about.texts.openInReader"));
        open.addClassName("text-card-link");
        open.getStyle().set("text-decoration", "none").set("color", "inherit").set("display", "flex");
        card.getStyle().set("flex-grow", "1");

        if (pageKey == null && !printable) return open;
        // Corners sit beside the card anchor in a positioned wrapper, never inside it.
        final Div wrapper = new Div();
        wrapper.getStyle()
            .set("position", "relative").set("display", "flex")
            // The wrapper is the grid item, so the anchor must stretch with it or a corner,
            // positioned against the wrapper, drifts out into the gap.
            .set("width", "100%").set("align-items", "stretch");
        open.getStyle().set("flex", "1 1 auto");
        wrapper.add(open);
        if (pageKey != null) wrapper.add(infoCorner(pageKey, theBundle));
        if (printable) wrapper.add(printCorner(anAbbr, theBundle));
        return wrapper;
    }

    /** The "about this edition" corner: the page in the current language when it exists,
     *  else the English one ({@link EditionInfo#slugFor} owns that fallback). */
    private static Anchor infoCorner(final String aPageKey, final Function<String, String> theBundle) {
        final String slug = EditionInfo.slugFor(aPageKey, LocaleUtil.currentLocale().getLanguage());
        final Anchor info = new Anchor(EditionInfo.PREFIX + slug, "ℹ");
        info.getElement().setAttribute("title", theBundle.apply("about.texts.editionInfo"));
        info.getElement().setAttribute("aria-label", theBundle.apply("about.texts.editionInfo"));
        info.getStyle()
            .set("position", "absolute").set("top", "7px").set("left", "8px")
            .set("font-size", "13px").set("font-weight", "700").set("line-height", "1")
            .set("padding", "4px 7px").set("border-radius", "5px")
            .set("color", "var(--cr-link, #3f6285)").set("text-decoration", "none")
            .set("background", "var(--cr-surface-2, #f2f6fa)");
        info.addClassName("text-card-info");
        return info;
    }

    /** "Can be printed": the print page with this edition already chosen, pinned to the
     *  card's bottom-left in the room its extra padding makes. */
    private static Anchor printCorner(final String anAbbr, final Function<String, String> theBundle) {
        final Anchor print = new Anchor(
            "/edition-designer.html?source=" + anAbbr, "📖 " + theBundle.apply("about.texts.printable"));
        print.getElement().setAttribute("title", theBundle.apply("about.texts.printable.hint"));
        print.getStyle()
            .set("position", "absolute").set("bottom", "9px").set("left", "16px")
            .set("font-size", "11px").set("font-weight", "600").set("line-height", "1")
            .set("color", "var(--cr-warn-ink, #8a5a12)").set("background", "var(--cr-warn-bg, #fbf3e2)")
            .set("padding", "4px 9px").set("border-radius", "10px")
            .set("text-decoration", "none");
        print.addClassName("text-card-print");
        // A static page, not a Vaadin route: let the browser navigate to it.
        print.getElement().setAttribute("router-ignore", true);
        return print;
    }
}

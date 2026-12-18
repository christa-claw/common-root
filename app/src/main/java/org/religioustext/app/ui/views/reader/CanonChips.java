// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Christa Claw
package org.religioustext.app.ui.views.reader;

import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.html.Span;

import java.util.List;
import java.util.function.Function;

import org.religioustext.app.canon.CanonRegistry;

/**
 * The row of small chips under the reader's nav saying which traditions hold
 * the open book as scripture.
 *
 * <p>Quiet on purpose, like the thanks line: it is a fact about the text, not a
 * verdict on it. Appearance lives in {@code canon.css} rather than in inline
 * styles, because the hues have to change with the night theme and an inline
 * style cannot follow {@code html[theme~="dark"]}. Status is carried by hue AND
 * border style, so the row survives monochrome print and colour-blindness.
 *
 * <p>Each chip is a single mark -- J, C, EO -- because the row sits in a sticky
 * bar above the text and full names wrapped to three lines on a phone, pushing
 * the reading area down. The mark is translated, never derived from English.
 *
 * <p>Each chip's tooltip is its authority. That is the whole point: a reader who
 * doubts a cell can see on whose word it rests without leaving the page. The
 * fuller explanation -- what each status means, and where the table itself is
 * uncertain -- is the legend on the edition info page.
 *
 * @author Christa Claw
 * @version 1.3.5-SNAPSHOT
 * @since 1.3.5
 */
public final class CanonChips {

    private CanonChips() { }

    /** Pull in the chips' palette once per UI. */
    public static void loadStyles() {
        final UI ui = UI.getCurrent();
        if (ui != null) ui.getPage().addStyleSheet("/canon.css");
    }

    /**
     * Build the chip row for one book.
     *
     * @param aTextType   the edition's type (bible, quran, lds, ...)
     * @param aBookCode   the open book's code
     * @param aTranslator i18n lookup, normally {@code ReaderView::t}
     * @return the row, invisible when no canon records this book
     */
    public static Span of(final String aTextType, final String aBookCode,
                          final Function<String, String> aTranslator) {
        return of(aTextType, aBookCode, aTranslator, null, null);
    }

    /**
     * Build the chip row, with the container opening the legend.
     *
     * @param aTextType   the edition's type
     * @param aBookCode   the open book's code
     * @param aTranslator i18n lookup
     * @param anOnOpen    what to run when the container is activated, or
     *                    {@code null} for a row that does not open anything
     * @param anAriaHint  the accessible name for that action
     * @return the row, invisible when no canon records this book
     */
    public static Span of(final String aTextType, final String aBookCode,
                          final Function<String, String> aTranslator,
                          final Runnable anOnOpen, final String anAriaHint) {
        final Span row = new Span();
        row.addClassName("canon-row");

        final List<CanonRegistry.Mark> marks =
            CanonRegistry.marksFor(aTextType, aBookCode);
        if (marks.isEmpty()) {
            row.setVisible(false);
            return row;
        }

        // One bounded object, not a scatter of chips: the row says a single
        // thing -- where this book stands -- and should read as one thing in a
        // bar that already holds a book picker and four controls.
        final Span caption = new Span(aTranslator.apply("canon.label"));
        caption.addClassName("canon-cap");
        row.add(caption);

        if (anOnOpen != null) {
            // The marks are opaque by design -- there is room for a letter and
            // nothing else -- so something has to carry the way in. A dialog,
            // not a link: a reader in Genesis 1 should not lose their place to
            // find out what EO means. On a phone there is no hover at all, so
            // without this the row would be unreadable by construction.
            //
            // The BUTTON is the caption, not the container. Giving the
            // container role=button would make it a leaf to a screen reader:
            // it would announce "what these canon marks mean" and then never
            // read the marks. So the caption is the control, and the container
            // merely also responds to a tap, which is the larger target.
            caption.addClassName("canon-openable");
            caption.getElement().setAttribute("role", "button");
            caption.getElement().setAttribute("tabindex", "0");
            if (anAriaHint != null) caption.getElement().setAttribute("aria-label", anAriaHint);
            caption.getElement().addEventListener("keydown", e -> anOnOpen.run())
                   .setFilter("event.key === 'Enter' || event.key === ' '");
            row.addClassName("canon-tappable");
            row.getElement().addEventListener("click", e -> anOnOpen.run());
        }

        for (final CanonRegistry.Mark m : marks) {
            final Span chip = new Span(aTranslator.apply(m.markKey()));
            chip.addClassNames("canon-chip", "canon-mark", m.status().cssClass());
            if (m.isFamily()) chip.addClassName("canon-family");
            final Span glyph = new Span(m.status().glyph());
            glyph.addClassName("canon-glyph");
            chip.add(glyph);

            // The reader shows a mark; the whole story is the legend. The
            // tooltip bridges them for a mouse, and the aria-label keeps a
            // screen reader from meeting a bare letter.
            //
            // A collapsed family lists every member's own citation. The mark
            // says they agree; it must not imply they agree for one reason.
            final String full = aTranslator.apply(m.nameKey());
            final StringBuilder tip = new StringBuilder(full)
                .append(" \u2014 ").append(aTranslator.apply(m.status().key()));
            for (final CanonRegistry.Entry e : m.behind()) {
                tip.append("\n  ");
                if (m.isFamily()) tip.append(aTranslator.apply(e.tradition().key())).append(": ");
                tip.append(e.source());
            }
            chip.getElement().setAttribute("title", tip.toString());
            chip.getElement().setAttribute(
                "aria-label", full + ", " + aTranslator.apply(m.status().key()));
            row.add(chip);
        }
        return row;
    }
}

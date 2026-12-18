// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Christa Claw
package org.religioustext.app.ui.views;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.html.Anchor;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.dom.Element;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Function;

import org.religioustext.app.canon.CanonStatus;
import org.religioustext.app.canon.Family;
import org.religioustext.app.canon.Tradition;

/**
 * The legend that explains the reader's canon chips, shown on every edition
 * info page.
 *
 * <p>The chips themselves are deliberately terse -- a tradition's name and a
 * border. That is right in the reader, where they must not compete with the
 * text, but it leaves no room to say what "deuterocanonical" means, or why one
 * chip is double-ruled, or where the underlying table is itself unsure. This is
 * where that is said.
 *
 * <p>The closing caveat is not boilerplate. Two rows of the table rest on
 * genuinely contested ground, and a site that prints a confident chip while
 * hiding the contest would be doing the thing this project exists not to do.
 *
 * @author Christa Claw
 * @version 1.3.5-SNAPSHOT
 * @since 1.3.5
 */
public final class CanonLegend {

    private CanonLegend() { }

    /** Status → the i18n key of its explanation, in display order. */
    private static final Map<CanonStatus, String> BLURBS = new LinkedHashMap<>();
    static {
        BLURBS.put(CanonStatus.CANONICAL,        "canon.legend.canonical");
        BLURBS.put(CanonStatus.DEUTEROCANONICAL, "canon.legend.deuterocanonical");
        BLURBS.put(CanonStatus.DISPUTED,         "canon.legend.disputed");
        BLURBS.put(CanonStatus.CONFIRMED,        "canon.legend.confirmed");
        BLURBS.put(CanonStatus.EXCLUDED,         "canon.legend.excluded");
    }

    /**
     * Build the legend.
     *
     * @param aTranslator i18n lookup
     * @return the block, ready to add to an info page
     */
    public static Div of(final Function<String, String> aTranslator) {
        final Div box = new Div();
        box.addClassName("canon-legend");

        final H2 title = new H2(aTranslator.apply("canon.legend.title"));
        final Paragraph lead = new Paragraph(aTranslator.apply("canon.legend.lead"));
        lead.addClassName("canon-legend-lead");
        box.add(title, lead);

        // What the letters mean. This is the half the reader cannot show: in
        // the sticky bar there is room for a mark and nothing else, so the
        // mapping has to live somewhere, and it lives here.
        box.add(subhead(aTranslator.apply("canon.legend.marks")));
        final Element marks = new Element("dl");
        for (final Tradition tr : Tradition.values()) {
            final Span mark = new Span(aTranslator.apply(tr.shortKey()));
            mark.addClassNames("canon-chip", "canon-mark", "canon-neutral");
            final Element dt = new Element("dt");
            dt.appendChild(mark.getElement());
            final Element dd = new Element("dd");
            dd.setText(aTranslator.apply(tr.key()));
            marks.appendChild(dt, dd);
        }
        box.getElement().appendChild(marks);

        // The families. Put after the letters because a reader meets "Chr"
        // only once they already know "C" -- and because the rule behind it
        // (one mark only when all agree) is the thing most worth explaining.
        box.add(subhead(aTranslator.apply("canon.legend.families")));
        final Paragraph famLead =
            new Paragraph(aTranslator.apply("canon.legend.familiesLead"));
        famLead.addClassName("canon-legend-lead");
        box.add(famLead);
        final Element fams = new Element("dl");
        for (final Family f : Family.values()) {
            final Span mark = new Span(aTranslator.apply(f.shortKey()));
            mark.addClassNames("canon-chip", "canon-mark", "canon-neutral", "canon-family");
            final Element dt = new Element("dt");
            dt.appendChild(mark.getElement());
            final Element dd = new Element("dd");
            dd.setText(aTranslator.apply(f.key()) + " \u2014 "
                       + membersOf(f, aTranslator));
            fams.appendChild(dt, dd);
        }
        box.getElement().appendChild(fams);

        box.add(subhead(aTranslator.apply("canon.legend.colours")));
        final Element dl = new Element("dl");
        for (final Map.Entry<CanonStatus, String> e : BLURBS.entrySet()) {
            final Span sample = new Span(aTranslator.apply(e.getKey().key()));
            sample.addClassNames("canon-chip", e.getKey().cssClass());

            final Element dt = new Element("dt");
            dt.appendChild(sample.getElement());
            final Element dd = new Element("dd");
            dd.setText(aTranslator.apply(e.getValue()));
            dl.appendChild(dt, dd);
        }
        box.getElement().appendChild(dl);

        // No chip at all is itself a statement, and the one most easily misread.
        final Paragraph absent = new Paragraph(aTranslator.apply("canon.legend.absent"));
        absent.addClassName("canon-caveat");
        final Paragraph caveat = new Paragraph(aTranslator.apply("canon.legend.caveat"));
        caveat.addClassName("canon-caveat");
        box.add(absent, caveat);
        return box;
    }

    /**
     * The legend as a dialog, for the reader.
     *
     * <p>A dialog and not a link away: the marks sit above the text a person is
     * reading, and answering "what does EO mean?" must not cost them their
     * place in Genesis 1. The way through to the edition's own page is offered
     * inside, for whoever wants the longer version.
     *
     * <p>This matters most on a phone, where there is no hover at all. Without
     * it the marks would be unreadable there by construction.
     *
     * @param aTranslator i18n lookup
     * @param anAbbr      the edition being read, for the page link; may be null
     * @param aLang       the reader's language
     * @return the dialog, not yet opened
     */
    public static Dialog dialog(final Function<String, String> aTranslator,
                                final String anAbbr, final String aLang) {
        final Dialog d = new Dialog();
        d.addClassNames("instant-close", "canon-dialog");
        d.setHeaderTitle(aTranslator.apply("canon.legend.title"));
        d.setMaxHeight("82vh");
        d.setWidth("min(540px, 92vw)");
        d.add(of(aTranslator));
        if (anAbbr != null && !anAbbr.isBlank()) {
            final Anchor more = new Anchor(EditionInfo.infoHref(anAbbr, aLang),
                                           aTranslator.apply("canon.legend.more"));
            more.addClassName("canon-legend-more");
            d.add(more);
        }
        final Button close = new Button(aTranslator.apply("action.close"), e -> d.close());
        close.addThemeVariants(com.vaadin.flow.component.button.ButtonVariant.LUMO_TERTIARY);
        d.getFooter().add(close);
        return d;
    }

    /** The traditions a family stands for, named in order. */
    private static String membersOf(final Family aFamily,
                                    final Function<String, String> aTranslator) {
        final StringBuilder sb = new StringBuilder();
        for (final Tradition t : Tradition.values()) {
            if (t.family() != aFamily) continue;
            if (sb.length() > 0) sb.append(", ");
            sb.append(aTranslator.apply(t.key()));
        }
        return sb.toString();
    }

    /** A small heading inside the legend. */
    private static com.vaadin.flow.component.html.H3 subhead(final String aText) {
        final com.vaadin.flow.component.html.H3 h =
            new com.vaadin.flow.component.html.H3(aText);
        h.addClassName("canon-subhead");
        return h;
    }
}

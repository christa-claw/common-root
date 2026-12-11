// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Christa Claw
package org.religioustext.app.ui.views;

import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.Paragraph;

import java.util.function.Function;

/**
 * The translation-lineage explainer under the Bible cards on the texts page: what an
 * edition stands on, and the recorded chains. Moved from the front page with the cards.
 *
 * @author Christa Claw
 * @version 1.2.8-SNAPSHOT
 * @since 1.2.8
 */
final class LineageSection {

    private LineageSection() { }

    /**
     * The translation-lineage ("rungs") explainer.
     *
     * <p>Promoted from a 12px grey caption to a real section on 2026-07-29. It was
     * the site's most distinctive feature described in its least prominent
     * typography, and the caption omitted the two things a reader most needs:
     * that rungs render ONLY in the Verses and Titles display modes (the single
     * likeliest reason someone concludes the feature is broken), and which
     * editions actually have a recorded ancestry.
     *
     * <p>The chain list is deliberately hard-coded rather than derived from
     * {@code SourceCatalog}: it mirrors the curated {@code @basedOn} map in
     * {@code patch_lineage.py}, and if the two drift apart that is a fact worth
     * noticing in review rather than papering over at render time. Abbreviations
     * and years are proper nouns and stay untranslated.
     *
     * @param theBundle translation lookup in the reader's language
     * @return the section, to sit under the Bible cards
     */
    static Div build(final Function<String, String> theBundle) {
        final Div section = new Div();
        final H3 header = new H3(theBundle.apply("about.texts.lineageTitle"));
        header.getStyle().set("color", "var(--cr-ink-navy, #1a3a5c)").set("margin", "8px 0 12px 0")
            .set("font-size", "17px");
        section.add(header);

        for (final String key : new String[] {
                "about.texts.lineageIntro", "about.texts.lineageHow",
                "about.texts.lineageModes" }) {
            section.add(lineagePara(theBundle.apply(key)));
        }

        final Paragraph chainsIntro = lineagePara(theBundle.apply("about.texts.lineageChains"));
        chainsIntro.getStyle().set("margin", "0 0 8px 0");
        section.add(chainsIntro);

        final Div chains = new Div();
        chains.getStyle()
            .set("font-family", "ui-monospace, SFMono-Regular, Menlo, monospace")
            .set("font-size", "13px").set("color", "var(--cr-ink, #345)").set("line-height", "2")
            .set("background", "var(--cr-surface, #fff)").set("border", "1px solid var(--cr-line, #dde5ec)")
            .set("border-radius", "6px").set("padding", "12px 16px")
            .set("margin", "0 0 16px 0").set("max-width", "760px")
            .set("overflow-x", "auto");
        for (final String chain : new String[] {
                // Every line runs whole, down to the witness floor, so each
                // reads on its own without referring to another. Re-synced with patch_lineage.py --list on
                // 2026-11-17: TYN, LXX and the six single-rung editions had
                // been added there since 2026-09-29 without reaching this list.
                "WEB \u2192 ASV \u2192 RV \u2192 KJV \u2192 GNV \u2192 TYN "
                    + "\u2192 \u2248 WLC / \u2248 TR",
                "CUV \u2192 RV \u2192 KJV \u2192 GNV \u2192 TYN \u2192 \u2248 WLC / \u2248 TR",
                "DRA \u2192 VUL \u2192 LXX \u2192 \u2248 WLC / \u2248 TR",
                "VULC \u2192 VUL \u2192 LXX \u2192 \u2248 WLC / \u2248 TR",
                "LXXE \u2192 LXX \u2192 \u2248 WLC / \u2248 TR",
                "SYN \u2192 LXX \u2192 \u2248 WLC / \u2248 TR",
                "KR3338 \u2192 FB1776 \u2192 FB1642 \u2192 AGR1548 \u2192 "
                    + "LUT1545 \u2192 \u2248 TR / \u2248 WLC",
                "AGR1548 \u2192 VUL \u2192 LXX \u2192 \u2248 WLC / \u2248 TR",
                "LUT1912 \u2192 LUT1545 \u2192 \u2248 TR / \u2248 WLC" }) {
            final Div row = new Div();
            row.setText(chain);
            chains.add(row);
        }
        section.add(chains);

        final Paragraph witness = lineagePara(theBundle.apply("about.texts.lineageWitness"));
        witness.getStyle().set("color", "var(--cr-ink-2, #666)").set("font-size", "13px")
            .set("margin", "0 0 32px 0");
        section.add(witness);
        return section;
    }

    /** Body paragraph inside the lineage section \u2014 matches the problem-example prose. */
    private static Paragraph lineagePara(final String aText) {
        final Paragraph p = new Paragraph(aText);
        p.getStyle().set("font-size", "14px").set("color", "var(--cr-ink, #444)")
            .set("line-height", "1.8").set("margin", "0 0 14px 0")
            .set("max-width", "760px");
        return p;
    }
}

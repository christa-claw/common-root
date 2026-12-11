// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Christa Claw
package org.religioustext.app.ui.views;

import org.junit.jupiter.api.Test;
import org.religioustext.app.ui.views.TextCatalogue.Card;
import org.religioustext.app.ui.views.TextCatalogue.Section;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The texts page's card model: one card per work, in the right section.
 *
 * @author Christa Claw
 * @version 1.2.8-SNAPSHOT
 * @since 1.2.8
 */
class TextCatalogueTest {

    /** A catalogue row: id, name, abbreviation, direction, licence, source, type, language, …, year. */
    private static String[] row(final String anAbbr, final String aType, final String aName,
                                final String aLang, final String aLicence, final String aYear) {
        return new String[] {anAbbr.toLowerCase(), aName, anAbbr, "ltr", aLicence, "", aType, aLang,
            "", "", "", aYear};
    }

    private static List<String[]> rows(final String[]... theRows) {
        return List.of(theRows);
    }

    private static final TextCatalogue CATALOGUE = new TextCatalogue(
        List.of("# comment", "KJV=bible|King James Version|english|1611|pd",
                "BUK=hadith|Sahih al-Bukhari|arabic+english||hadith"),
        Map.of("RASHI-TOR-HE", "Jewish", "RASHI-TOR-EN", "Jewish", "BARNES", "Protestant"),
        Map.of("RASHI-TOR-HE", List.of("WLC", "JPS1917"), "BARNES", List.of("KJV")));

    @Test
    void aCommentarysHebrewAndEnglishAreOneCardOpeningSideBySide() {
        final Map<Section, List<Card>> s = CATALOGUE.build(rows(
            row("RASHI-TOR-EN", "commentary", "Rashi on the Torah (tr. Rosenbaum, 1934)", "en", "CC0", "1934"),
            row("RASHI-TOR-HE", "commentary", "Rashi on the Torah (Vilna)", "he", "Public Domain", "")),
            Map.of("RASHI-TOR-HE", "GEN"));
        final Card c = s.get(Section.COMMENTARY_JEWISH).get(0);
        assertEquals("RASHI-TOR", c.abbr());
        assertEquals("Rashi on the Torah", c.name());
        assertEquals(List.of("hebrew", "english"), c.languageKeys());
        assertEquals("pd / CC0", c.licence());
        assertEquals("/reader?c1.src=wlc&c1.ref=GEN.1&c2.src=rashi-tor-he&c3.src=rashi-tor-en", c.readerHref());
    }

    @Test
    void aCommentaryOpensAtItsOwnFirstBook() {
        final Card c = CATALOGUE.build(rows(
            row("BARNES", "commentary", "Barnes' Notes on the New Testament", "en", "Public Domain", "")),
            Map.of("BARNES", "MAT")).get(Section.COMMENTARY_PROTESTANT).get(0);
        assertEquals("/reader?c1.src=kjv&c1.ref=MAT.1&c2.src=barnes", c.readerHref());
    }

    @Test
    void aCommentaryWithNoTraditionRecordedIsStillListed() {
        final Map<Section, List<Card>> s = CATALOGUE.build(rows(
            row("NEWONE", "commentary", "A New Commentary", "en", "Public Domain", "")), Map.of());
        assertEquals("NEWONE", s.get(Section.COMMENTARY_OTHER).get(0).abbr());
    }

    @Test
    void aHadithCollectionIsOneHandTunedCardWithItsCompanion() {
        final Card c = CATALOGUE.build(rows(
            row("BUK-AR", "hadith", "Sahih al-Bukhari (Arabic)", "ar", "Arabic matn", ""),
            row("BUK-EN", "hadith", "Sahih al-Bukhari (English)", "en", "Translation", "")),
            Map.of()).get(Section.HADITH).get(0);
        assertEquals("Sahih al-Bukhari", c.name());
        assertEquals(List.of("BUK-AR", "BUK-EN"), c.members());
        assertEquals("/reader?c1.src=buk-ar&c1.companion=1", c.readerHref());
    }

    @Test
    void anUnlistedBibleIsDerivedFromItsRow() {
        final Card c = CATALOGUE.build(rows(
            row("YLT", "bible", "Young's Literal Translation 1898", "en", "Public Domain", "1898")),
            Map.of()).get(Section.BIBLE).get(0);
        assertEquals("Young's Literal Translation 1898", c.name());
        assertEquals(List.of("english"), c.languageKeys());
        assertEquals("pd", c.licence());
        assertEquals("/reader?c1.src=ylt", c.readerHref());
    }

    @Test
    void aTextOnlyInTheHandTunedListHasNoCard() {
        // KJV is listed but the catalogue (withdrawals already applied) does not hold it
        assertTrue(CATALOGUE.build(List.of(), Map.of()).isEmpty());
    }

    @Test
    void aTypeThePageHasNoSectionForIsLeftOut() {
        assertTrue(CATALOGUE.build(rows(row("X", "lexicon", "X", "en", "", "")), Map.of()).isEmpty());
    }

    @Test
    void theWorkKeyStripsOnlyTheLanguageSuffixOfItsKind() {
        assertEquals("BUK", TextCatalogue.workKey("BUK-EN", "hadith"));
        assertEquals("IE-ISA", TextCatalogue.workKey("IE-ISA-HE", "commentary"));
        assertEquals("Q-EN", TextCatalogue.workKey("Q-EN", "quran"));
        assertEquals("BUK-AR", TextCatalogue.workKey("BUK-AR", "commentary"));
        assertFalse(TextCatalogue.workKey("-EN", "hadith").isEmpty());
    }

    @Test
    void theRealCardListParsesAndKeepsItsOrder() {
        final TextCatalogue real = TextCatalogue.fromClasspath(Map.of());
        assertEquals("ONAV", real.curatedKeys().iterator().next());
        assertTrue(real.curatedKeys().contains("Q-WARSH"));
    }
}

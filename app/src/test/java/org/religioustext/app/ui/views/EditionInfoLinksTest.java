// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Christa Claw
package org.religioustext.app.ui.views;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** {@code [[ABBR|text]]} cross-links in an edition page's narrative, not only
 *  its facts strip. The view once rendered paragraphs as plain text, so every
 *  page that named another edition in its prose showed the brackets. */
class EditionInfoLinksTest {

    /** A narrative paragraph splits into the same runs a fact value does, and
     *  its links stay in the page's language. */
    @Test
    void aParagraphsLinksResolveInThePagesLanguage() {
        final String para = EditionInfo.PAGES.get("de/BOM").heroBody;
        final List<EditionInfo.FactPart> parts = EditionInfo.parseFact(para, "de");

        assertThat(parts).anySatisfy(p -> assertThat(p.href()).isEqualTo("/edition/de/DC"));
        assertThat(parts).anySatisfy(p -> assertThat(p.href()).isEqualTo("/edition/de/PGP"));
    }

    @Test
    void theEnglishParagraphLinksToTheEnglishPages() {
        final List<EditionInfo.FactPart> parts =
            EditionInfo.parseFact(EditionInfo.PAGES.get("BOM").heroBody, "en");

        assertThat(parts).anySatisfy(p -> {
            assertThat(p.text()).isEqualTo("Doctrine and Covenants");
            assertThat(p.href()).isEqualTo("/edition/DC");
        });
    }

    /** Markup a page gets wrong (a missing pipe, a stray bracket) would survive
     *  parsing and reach the reader as raw text. No page, in any language, may. */
    @Test
    void noPageLeavesMarkupBehindInItsParagraphsOrFacts() {
        for (final EditionInfo page : EditionInfo.PAGES.values()) {
            final StringBuilder seen = new StringBuilder();
            for (final String para : page.heroBody.split("\n\n")) {
                EditionInfo.parseFact(para, page.lang).forEach(p -> seen.append(p.text()));
            }
            page.facts.values().forEach(v ->
                EditionInfo.parseFact(v, page.lang).forEach(p -> seen.append(p.text())));
            assertThat(seen.toString()).as(page.slug).doesNotContain("[[").doesNotContain("]]");
        }
    }
}

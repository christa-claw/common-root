// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Christa Claw
package org.religioustext.app.ui.views.topic;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Translations of topics: a translation gives the page's words, the English draft
 * everything else, and the catalog in a language is the English one with the
 * translated topics swapped in.
 *
 * @author Christa Claw
 * @version 1.3.9-SNAPSHOT
 * @since 1.3.9
 */
class TopicTranslationTest {

    private static final String ENGLISH = """
        Kind: **doctrine**. Religion: **christianity**. Also: **lds**. Category: **god**. Parent: **godhead**. Order: **2**.

        ---
        ## The Trinity

        **Summary.** One God in three persons.

        ### Related topics
        Atonement · The Restoration
        """;

    private static final String FINNISH = """
        <!-- language: fi — translation draft, not reviewed -->
        Kind: **comparison**. Religion: **islam**. Category: **practice**. Status: translation draft.

        ---
        ## Kolminaisuus

        **Tiivistelmä.** Yksi Jumala kolmessa persoonassa.
        """;

    @Test
    void aTranslationGivesTheWordsAndTheEnglishDraftTheRest() {
        final TopicCatalog.Topic en = TopicCatalog.parse("trinity", ENGLISH);
        final var byLang = TopicCatalog.translate(List.of(en),
            Map.of("trinity_fi.md", FINNISH, "nosuch_fi.md", FINNISH, "glossary-fi.md", FINNISH));

        assertThat(byLang).containsOnlyKeys("fi");
        assertThat(byLang.get("fi")).containsOnlyKeys("trinity");
        final TopicCatalog.Topic fi = byLang.get("fi").get("trinity");
        assertThat(fi.title()).isEqualTo("Kolminaisuus");
        assertThat(fi.summary()).isEqualTo("Yksi Jumala kolmessa persoonassa.");
        assertThat(fi.body()).contains("Yksi Jumala");
        // kind, religion, category, parents and order are the English draft's, whatever the translation says
        assertThat(fi.kind()).isEqualTo("doctrine");
        assertThat(fi.religion()).isEqualTo("christianity");
        assertThat(fi.also()).containsExactly("lds");
        assertThat(fi.category()).isEqualTo("god");
        assertThat(fi.parents()).containsExactly("godhead");
        assertThat(fi.order()).isEqualTo(2);
    }

    @Test
    void aSummaryLosesItsLabelInAnyLanguage() {
        for (final String label : List.of("**Summary.**", "**Tiivistelmä.**", "**概要。**", "**सारांश।**", "**خلاصة.**")) {
            final TopicCatalog.Topic t = TopicCatalog.parse("x", "---\n## X\n\n" + label + " Words here.\n");
            assertThat(t.summary()).as(label).isEqualTo("Words here.");
        }
    }

    @Test
    void aLongSummaryWithoutSpacesIsCutAllTheSame() {
        final TopicCatalog.Topic t = TopicCatalog.parse("x", "---\n## X\n\n**概要。** " + "字".repeat(300) + "\n");
        assertThat(t.summary()).hasSize(238).endsWith("…");
    }

    @Test
    void theShippedTranslationsEachNameATopicAndCarryATitle() {
        final TopicCatalog catalog = TopicCatalog.shared();
        final Map<String, String> drafts = TopicCatalog.translationDrafts();
        assertThat(drafts).isNotEmpty();
        drafts.keySet().forEach(name -> {
            final String slug = name.substring(0, name.indexOf('_'));
            final String lang = name.substring(name.indexOf('_') + 1, name.length() - 3);
            assertThat(catalog.bySlug(slug)).as(name).isPresent();
            assertThat(catalog.translated(slug, lang)).as(name).isTrue();
            final TopicCatalog.Topic t = catalog.in(catalog.bySlug(slug).orElseThrow(), lang);
            assertThat(t.title()).as(name).isNotEqualTo(slug).isNotBlank();
            assertThat(t.summary()).as(name).isNotBlank();
        });
        // a language's catalog is the English one, in the same order, with translations swapped in
        assertThat(catalog.all("fi")).extracting(TopicCatalog.Topic::slug)
            .containsExactlyElementsOf(catalog.all().stream().map(TopicCatalog.Topic::slug).toList());
        assertThat(catalog.all("en")).isSameAs(catalog.all());
    }
}

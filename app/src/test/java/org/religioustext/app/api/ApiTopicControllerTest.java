// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Christa Claw
package org.religioustext.app.api;

import org.junit.jupiter.api.Test;
import org.religioustext.app.i18n.TranslationProvider;
import org.religioustext.app.ui.views.topic.TopicCatalog;
import org.religioustext.app.ui.views.topic.TopicCatalog.Topic;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

/** The routes' contract, against hand-made topics and the real translation bundles. */
class ApiTopicControllerTest {

    private static final Topic SHEMA = new Topic("shema", "The Shema", "doctrine", "judaism",
        List.of("christianity"), "Hear, O Israel.",
        "**Summary.** Hear ([Deut 6:4](/reader?c1.ref=DEU.6.4)).\n\n### The text\n\n"
        + "- one\n  - *two* `KJV`\n\n---\n\n[2:163](/reader?c1.src=q-en&c1.ref=Q.2.163)");
    private static final Topic PILLARS = new Topic("five-pillars", "The Five Pillars", "doctrine", "islam",
        List.of(), "Five acts.", "Text.");

    private static final String JUDAISM_LINE = "## From Abraham to today\n\n- **Abraham.** Called ([Genesis 12:1](/reader?c1.ref=GEN.12.1)).";

    private static ApiTopicController controller() {
        return controller(JUDAISM_LINE);
    }

    private static ApiTopicController controller(final String aJudaismLine) {
        return new ApiTopicController(new TranslationProvider(), List.of(PILLARS, SHEMA),
            r -> "judaism".equals(r) ? Optional.of(aJudaismLine) : Optional.empty());
    }

    @Test
    @SuppressWarnings("unchecked")
    void aGroupCarriesItsLineFromAbrahamAsBlocks() {
        final var body = (Map<String, Object>) controller().index(null, null).getBody();
        final var groups = (List<Map<String, Object>>) body.get("groups");
        final var line = (List<Map<String, Object>>) groups.get(0).get("lineage");
        assertThat(line).extracting(b -> b.get("type")).containsExactly("heading", "item");
        final var runs = (List<Map<String, Object>>) line.get(1).get("runs");
        assertThat(runs).anySatisfy(r -> assertThat((Map<String, Object>) r.get("link")).containsEntry("ref", "GEN.12.1"));
        assertThat(groups.get(1)).doesNotContainKey("lineage");
    }

    @Test
    void aChangedCategoryChangesTheTopicVersion() {
        final Topic plain = new Topic("x", "X", "doctrine", "islam", List.of(), "S.", "Body.", "");
        final Topic filed = new Topic("x", "X", "doctrine", "islam", List.of(), "S.", "Body.", "god");
        assertThat(ApiTopicController.version(filed)).isNotEqualTo(ApiTopicController.version(plain));
    }

    @Test
    @SuppressWarnings("unchecked")
    void aChangedLineChangesTheIndexVersion() {
        final var before = (Map<String, Object>) controller().index(null, null).getBody();
        final var after = (Map<String, Object>) controller(JUDAISM_LINE + " More.").index(null, null).getBody();
        assertThat(after.get("version")).isNotEqualTo(before.get("version"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void indexGroupsTopicsUnderEachReligionTheyAreListedUnder() {
        final var res = controller().index("fi", null);
        assertThat(res.getStatusCode().value()).isEqualTo(200);
        final Map<String, Object> body = (Map<String, Object>) res.getBody();
        assertThat(body).containsEntry("lang", "fi").containsEntry("language", "en");
        final var groups = (List<Map<String, Object>>) body.get("groups");
        assertThat(groups).extracting(g -> g.get("religion")).containsExactly("judaism", "christianity", "islam", "lds");
        assertThat(groups.get(0)).containsEntry("topics", List.of("shema")).containsEntry("href", "/topics/judaism");
        assertThat(groups.get(1)).containsEntry("topics", List.of("shema"));
        assertThat(groups.get(2)).containsEntry("topics", List.of("five-pillars"));
        // each group says its category order: Christianity's tribes come last, Judaism's do not
        assertThat((List<String>) groups.get(1).get("categories")).endsWith("traditions", "tribes", "hebrew-writers");
        assertThat((List<String>) groups.get(0).get("categories")).isEqualTo(TopicCatalog.CATEGORIES);
        assertThat((String) groups.get(0).get("name")).isNotEqualTo("Judaism").doesNotStartWith("topics.");
        final var topics = (List<Map<String, Object>>) body.get("topics");
        assertThat(topics.get(1)).containsEntry("slug", "shema").containsEntry("also", List.of("christianity"))
            .containsEntry("href", "/topics/judaism/shema").containsKey("version");
        assertThat(((Map<String, String>) body.get("kinds"))).containsKeys("doctrine", "comparison", "person");
        assertThat(((Map<String, String>) body.get("categories"))).containsKeys("god", "disciples", "tribes")
            .doesNotContainValue("topics.category.god");
        assertThat(topics.get(1)).containsEntry("category", "");
        assertThat(res.getHeaders().getETag()).isEqualTo("\"" + body.get("version") + "\"");
    }

    @Test
    void anUnknownLanguageFallsBackToEnglish() {
        @SuppressWarnings("unchecked")
        final var body = (Map<String, Object>) controller().index("xx", null).getBody();
        assertThat(body).containsEntry("lang", "en");
    }

    @Test
    @SuppressWarnings("unchecked")
    void aTopicComesAsBlocksWithReaderLinksSpelledOut() {
        final var body = (Map<String, Object>) controller().topic("shema", null, null).getBody();
        assertThat(body).containsEntry("religionName", "Judaism").containsEntry("kindName", "Doctrine");
        final var blocks = (List<Map<String, Object>>) body.get("blocks");
        assertThat(blocks).extracting(b -> b.get("type"))
            .containsExactly("paragraph", "heading", "item", "item", "rule", "paragraph");
        assertThat(blocks.get(1)).containsEntry("level", 2);
        assertThat(blocks.get(2)).containsEntry("depth", 0);
        assertThat(blocks.get(3)).containsEntry("depth", 1);
        assertThat(blocks.get(4)).doesNotContainKey("runs");
        final var runs = (List<Map<String, Object>>) blocks.get(0).get("runs");
        assertThat(runs.get(0)).isEqualTo(Map.of("text", "Summary.", "bold", true));
        assertThat(runs.get(2)).containsEntry("text", "Deut 6:4")
            .containsEntry("link", Map.of("href", "/reader?c1.ref=DEU.6.4", "ref", "DEU.6.4"));
        final var item = (List<Map<String, Object>>) blocks.get(3).get("runs");
        assertThat(item.get(0)).isEqualTo(Map.of("text", "two", "italic", true));
        assertThat(item.get(2)).isEqualTo(Map.of("text", "KJV", "code", true));
        final var quran = (List<Map<String, Object>>) blocks.get(5).get("runs");
        assertThat((Map<String, Object>) quran.get(0).get("link"))
            .containsEntry("ref", "Q.2.163").containsEntry("src", "q-en");
    }

    @Test
    void aMatchingETagIs304AndAnUnknownSlug404() {
        final var c = controller();
        final String etag = c.topic("shema", "de", null).getHeaders().getETag();
        assertThat(c.topic("shema", "de", etag).getStatusCode().value()).isEqualTo(304);
        assertThat(c.topic("shema", "fi", etag).getStatusCode().value()).isEqualTo(200);
        final var missing = c.topic("nope", null, null);
        assertThat(missing.getStatusCode().value()).isEqualTo(404);
        assertThat(((ApiError) missing.getBody()).error()).isEqualTo("unknown_topic");
    }

    @Test
    void theVersionFollowsTheDraft() {
        final Topic edited = new Topic("shema", "The Shema", "doctrine", "judaism",
            List.of("christianity"), "Hear, O Israel.", SHEMA.body() + " more");
        assertThat(ApiTopicController.version(SHEMA)).hasSize(16).isNotEqualTo(ApiTopicController.version(edited));
    }

    @Test
    @SuppressWarnings("unchecked")
    void aTranslatedTopicIsServedInTheReadersLanguageAndSaysSo() {
        final Topic shemaFi = new Topic("shema", "Šema", "doctrine", "judaism", List.of("christianity"),
            "Kuule, Israel.", "**Tiivistelmä.** Kuule.");
        final ApiTopicController api = new ApiTopicController(new TranslationProvider(), List.of(PILLARS, SHEMA),
            r -> Optional.empty(), lang -> "fi".equals(lang) ? List.of(PILLARS, shemaFi) : List.of(PILLARS, SHEMA));

        final var fi = (Map<String, Object>) api.index("fi", null).getBody();
        final var listed = (List<Map<String, Object>>) fi.get("topics");
        assertThat(listed.get(1)).containsEntry("title", "Šema").containsEntry("language", "fi")
            .containsEntry("translated", true);
        assertThat(listed.get(0)).containsEntry("language", "en").doesNotContainKey("translated");
        final var page = (Map<String, Object>) api.topic("shema", "fi", null).getBody();
        assertThat(page).containsEntry("title", "Šema").containsEntry("language", "fi");

        final var en = (Map<String, Object>) api.index("en", null).getBody();
        assertThat(((List<Map<String, Object>>) en.get("topics")).get(1)).containsEntry("title", "The Shema");
        assertThat(fi.get("version")).isNotEqualTo(en.get("version"));
        assertThat(listed.get(1).get("version"))
            .isNotEqualTo(((List<Map<String, Object>>) en.get("topics")).get(1).get("version"));
    }
}

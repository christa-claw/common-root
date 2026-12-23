// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Christa Claw
package org.religioustext.app.ui.views.topic;

import com.vaadin.flow.component.html.Nav;
import com.vaadin.flow.dom.Element;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.function.Function;

import static org.assertj.core.api.Assertions.assertThat;

/** The trail at the top of a topics page: each step's text and link, the last one the page itself. */
class TopicBreadcrumbTest {

    private static final Function<String, String> T = key -> switch (key) {
        case "topics.title" -> "Topics";
        case "topics.religion.christianity" -> "Christianity";
        case "topics.category.god" -> "God";
        case "topics.breadcrumb" -> "Breadcrumb";
        default -> key;
    };

    /** @return each step as "text → href", or "text (current)" for the page itself */
    private static List<String> steps(final Nav aNav) {
        final Element list = aNav.getElement().getChild(0);
        return list.getChildren().map(li -> {
            final Element step = li.getChild(0);
            return "a".equals(step.getTag())
                ? step.getText() + " → " + step.getAttribute("href")
                : step.getText() + (step.hasAttribute("aria-current") ? " (current)" : "");
        }).toList();
    }

    @Test
    void aTopicShowsItsReligionAndCategory() {
        final TopicCatalog.Topic father = new TopicCatalog.Topic("heavenly-father", "Heavenly Father", "person",
            "christianity", List.of("lds"), "", "", "god");
        final Nav nav = TopicBreadcrumb.forTopic(T, father);
        assertThat(nav.getElement().getAttribute("aria-label")).isEqualTo("Breadcrumb");
        assertThat(steps(nav)).containsExactly(
            "Topics → /topics",
            "Christianity → /topics/christianity",
            "God → /topics/christianity#category-god",
            "Heavenly Father (current)");
    }

    @Test
    void aTopicWithNoCategorySkipsThatStep() {
        final TopicCatalog.Topic messiah = new TopicCatalog.Topic("messiah", "The Messiah", "comparison",
            "other", List.of(), "", "");
        assertThat(steps(TopicBreadcrumb.forTopic(T, messiah)))
            .containsExactly("Topics → /topics", "topics.religion.other → /topics/across", "The Messiah (current)");
    }

    @Test
    void aSubtopicShowsItsAncestorsUnderTheTopCategory() {
        final TopicCatalog.Topic spirit = new TopicCatalog.Topic("holy-spirit", "Holy Spirit", "person",
            "christianity", List.of(), "", "", "god");
        final TopicCatalog.Topic gifts = new TopicCatalog.Topic("gifts-of-the-spirit", "Gifts of the Spirit",
            "doctrine", "christianity", List.of(), "", "", "", 0, List.of(), List.of("holy-spirit"));
        final TopicCatalog.Topic tongues = new TopicCatalog.Topic("speaking-in-tongues", "Speaking in tongues",
            "doctrine", "christianity", List.of(), "", "", "practice", 0, List.of(), List.of("gifts-of-the-spirit"));
        assertThat(steps(TopicBreadcrumb.forTopic(T, tongues, List.of(spirit, gifts)))).containsExactly(
            "Topics → /topics",
            "Christianity → /topics/christianity",
            "God → /topics/christianity#category-god",
            "Holy Spirit → /topics/christianity/holy-spirit",
            "Gifts of the Spirit → /topics/christianity/gifts-of-the-spirit",
            "Speaking in tongues (current)");
    }

    @Test
    void aReligionsPageEndsWithTheReligion() {
        assertThat(steps(TopicBreadcrumb.forGroup(T, "christianity")))
            .containsExactly("Topics → /topics", "Christianity (current)");
    }
}

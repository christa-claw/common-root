// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Christa Claw
package org.religioustext.app.ui.views.topic;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Topics under other topics: the {@code Parent:} line, the walk up the tree, and the drafts' parents. */
class TopicTreeTest {

    private static TopicCatalog.Topic topic(final String aSlug, final String... theParents) {
        return new TopicCatalog.Topic(aSlug, aSlug, "doctrine", "christianity", List.of(), "", "", "god", 0,
            List.of(), List.of(theParents));
    }

    @Test
    void theParentLineNamesTheHomeParentFirstAndSkipsTheTopicItself() {
        final TopicCatalog.Topic t = TopicCatalog.parse("tongues",
            "Kind: **doctrine**. Religion: **christianity**. Category: **god**.\n"
                + "Parent: **gifts-of-the-spirit**, **pentecost**, **tongues**, **pentecost**.\n---\n## Speaking in tongues\nText.");
        assertThat(t.parents()).containsExactly("gifts-of-the-spirit", "pentecost");
        assertThat(t.parent()).isEqualTo("gifts-of-the-spirit");
    }

    @Test
    void aDraftWithNoParentLineSitsAtTheTop() {
        final TopicCatalog.Topic t = TopicCatalog.parse("holy-spirit",
            "Kind: **person**. Religion: **christianity**.\n---\n## Holy Spirit\nText.");
        assertThat(t.parents()).isEmpty();
        assertThat(t.parent()).isEmpty();
    }

    @Test
    void ancestorsRunFromTheTopDownAlongHomeParents() {
        final List<TopicCatalog.Topic> all = List.of(topic("holy-spirit"), topic("gifts", "holy-spirit"),
            topic("tongues", "gifts", "pentecost"), topic("pentecost"));
        assertThat(TopicCatalog.ancestors(all.get(2), all)).extracting(TopicCatalog.Topic::slug)
            .containsExactly("holy-spirit", "gifts");
        assertThat(TopicCatalog.ancestors(all.get(0), all)).isEmpty();
    }

    @Test
    void aLoopOrAMissingParentEndsTheWalk() {
        final List<TopicCatalog.Topic> loop = List.of(topic("a", "b"), topic("b", "a"));
        assertThat(TopicCatalog.ancestors(loop.get(0), loop)).extracting(TopicCatalog.Topic::slug).containsExactly("b");
        final List<TopicCatalog.Topic> orphan = List.of(topic("a", "nowhere"));
        assertThat(TopicCatalog.ancestors(orphan.get(0), orphan)).isEmpty();
    }

    @Test
    void childrenAreEveryTopicNamingItAsAParentHomeOrNot() {
        final List<TopicCatalog.Topic> all = List.of(topic("gifts", "holy-spirit"), topic("pentecost"),
            topic("tongues", "gifts", "pentecost"), topic("prophecy", "gifts"));
        assertThat(TopicCatalog.children(all.get(1), all)).extracting(TopicCatalog.Topic::slug).containsExactly("tongues");
        assertThat(TopicCatalog.children(all.get(0), all)).extracting(TopicCatalog.Topic::slug)
            .containsExactly("tongues", "prophecy");
    }

    @Test
    void aTopicIsNestedOnlyWhereOneOfItsParentsIsListed() {
        final TopicCatalog.Topic tongues = topic("tongues", "gifts");
        assertThat(TopicCatalog.nestedIn(tongues, List.of(topic("gifts"), tongues))).isTrue();
        assertThat(TopicCatalog.nestedIn(tongues, List.of(tongues))).isFalse();
    }

    @Test
    void aTopicInAnotherCategoryKeepsItsOwnPlaceAndIsListedUnderItsParent() {
        final TopicCatalog.Topic church = new TopicCatalog.Topic("church", "church", "doctrine", "christianity",
            List.of(), "", "", "church", 0, List.of(), List.of());
        final TopicCatalog.Topic ministries = new TopicCatalog.Topic("five-ministries", "five-ministries", "doctrine",
            "christianity", List.of(), "", "", "church", 0, List.of(), List.of("church"));
        final TopicCatalog.Topic apostle = new TopicCatalog.Topic("apostle", "apostle", "doctrine", "christianity",
            List.of(), "", "", "disciples", 0, List.of(), List.of("five-ministries"));
        final List<TopicCatalog.Topic> all = List.of(church, ministries, apostle);
        assertThat(TopicCatalog.nestedIn(apostle, all)).isFalse();
        assertThat(TopicCatalog.home(apostle, all)).isEmpty();
        assertThat(TopicCatalog.children(ministries, all)).containsExactly(apostle);
        assertThat(TopicCatalog.nestedIn(ministries, all)).isTrue();
        assertThat(TopicCatalog.home(ministries, all)).containsExactly(church);
    }

    /** Every parent a draft names is a topic, and following home parents never comes back round. */
    @Test
    void everyDraftsParentsAreTopicsAndTheTreeHasNoLoops() {
        final List<TopicCatalog.Topic> all = new ArrayList<>();
        TopicCatalog.drafts().values().forEach(all::addAll);
        final Set<String> slugs = all.stream().map(TopicCatalog.Topic::slug).collect(Collectors.toSet());
        final List<String> problems = new ArrayList<>();
        for (final TopicCatalog.Topic t : all) {
            for (final String p : t.parents()) if (!slugs.contains(p)) problems.add(t.slug() + " → missing " + p);
            final Map<String, TopicCatalog.Topic> bySlug = all.stream()
                .collect(Collectors.toMap(TopicCatalog.Topic::slug, x -> x, (x, y) -> x));
            final List<String> seen = new ArrayList<>(List.of(t.slug()));
            TopicCatalog.Topic at = t;
            while (!at.parent().isEmpty() && bySlug.containsKey(at.parent())) {
                if (seen.contains(at.parent())) { problems.add(t.slug() + " → loop " + seen); break; }
                seen.add(at.parent());
                at = bySlug.get(at.parent());
            }
        }
        assertThat(problems).isEmpty();
    }
}

// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Christa Claw
package org.religioustext.app.ui.views.topic;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Pins the rule that a topic is listed only under religions that inherit from its
 * home: Christianity from Judaism, Islam and the Latter-day Saints from both, Judaism
 * from none (docs/topics-spec.md, "Only later traditions inherit"). Runs over every
 * draft the app ships, so a new draft's {@code Also:} line cannot break it unnoticed.
 *
 * @author Christa Claw
 * @version 1.2.7-SNAPSHOT
 * @since 1.2.7
 */
class TopicInheritanceTest {

    /** For each religion, the religions it inherits from. */
    private static final Map<String, Set<String>> INHERITS_FROM = Map.of(
        "judaism", Set.of(),
        "christianity", Set.of("judaism"),
        "islam", Set.of("judaism", "christianity"),
        "lds", Set.of("judaism", "christianity"));

    @Test
    void noTopicIsListedUnderAReligionThatDoesNotInheritFromItsHome() {
        final List<String> wrong = new ArrayList<>();
        for (final TopicCatalog.Topic topic : TopicCatalog.shared().all()) {
            for (final String also : topic.also()) {
                final Set<String> from = INHERITS_FROM.get(also);
                if (from != null && INHERITS_FROM.containsKey(topic.religion())
                        && !from.contains(topic.religion())) {
                    wrong.add(topic.slug() + " (" + topic.religion() + ") under " + also);
                }
            }
        }
        assertThat(TopicCatalog.shared().all()).isNotEmpty();
        assertThat(wrong).isEmpty();
    }
}

// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Christa Claw
package org.religioustext.app.ui.views.topic;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** The lines from Abraham: the review preamble is cut, and every religion with a group page has one. */
class TopicLineageTest {

    @Test
    void theBodyIsWhatFollowsThePreamble() {
        assertThat(TopicLineage.body("# Draft\nReligion: **islam**.\n\n---\n\n## From Abraham\n\n- one\n"))
            .isEqualTo("## From Abraham\n\n- one");
        assertThat(TopicLineage.body("## No preamble")).isEqualTo("## No preamble");
    }

    @Test
    void everyReligionHasALineThatOpensWithAbraham() {
        for (final String religion : TopicCatalog.RELIGIONS) {
            assertThat(TopicLineage.shared().of(religion)).as(religion).hasValueSatisfying(md -> {
                assertThat(md).startsWith("## From Abraham");
                assertThat(TopicMarkdown.toHtml(md, 0)).contains("<ul>").contains("Abraham").doesNotContain("**");
            });
        }
    }
}

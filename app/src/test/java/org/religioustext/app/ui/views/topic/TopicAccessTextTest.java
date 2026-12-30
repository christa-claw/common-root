// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Christa Claw
package org.religioustext.app.ui.views.topic;

import org.junit.jupiter.api.Test;
import org.religioustext.app.service.TopicAccess.Source;
import org.religioustext.app.service.TopicAclEditor.State;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * What an admin reads about a topic's access: the "Access" link under the breadcrumb
 * ({@link TopicsView#accessSummary}) and the editor's first line ({@link TopicAclDialog#sourceLine}).
 *
 * @author Christa Claw
 * @version 1.3.13-SNAPSHOT
 * @since 1.3.13
 */
class TopicAccessTextTest {

    @Test
    void inheritedFromTheGroup() {
        final State s = new State(Source.GROUP, "Christianity", null, false, null);
        assertThat(TopicsView.accessSummary(s)).isEqualTo("Christianity");
        assertThat(TopicAclDialog.sourceLine(s)).startsWith("Inherited from the shared ACL “Christianity”");
    }

    @Test
    void ownCustomCopy() {
        final State s = new State(Source.OWN, "custom", null, true, null);
        assertThat(TopicsView.accessSummary(s)).isEqualTo("custom");
        assertThat(TopicAclDialog.sourceLine(s)).startsWith("This topic has its own access");
    }

    @Test
    void ownSharedChoiceIsNotCalledCustom() {
        final State s = new State(Source.OWN, "System default", null, false, null);
        assertThat(TopicsView.accessSummary(s)).isEqualTo("System default");
        assertThat(TopicAclDialog.sourceLine(s)).contains("uses the shared ACL “System default”")
            .contains("the shared ACL is not changed");
    }

    @Test
    void inheritedFromAParentTopic() {
        final State s = new State(Source.PARENT, "custom", "Holy Spirit", true, null);
        assertThat(TopicsView.accessSummary(s)).isEqualTo("custom (from Holy Spirit)");
        assertThat(TopicAclDialog.sourceLine(s)).startsWith("Inherited from the parent topic “Holy Spirit”");
    }

    @Test
    void nothingApplies() {
        final State s = new State(Source.NONE, "the site's default rule", null, false, null);
        assertThat(TopicsView.accessSummary(s)).isEqualTo("site default");
        assertThat(TopicAclDialog.sourceLine(s)).contains("signed-in readers may read");
    }
}

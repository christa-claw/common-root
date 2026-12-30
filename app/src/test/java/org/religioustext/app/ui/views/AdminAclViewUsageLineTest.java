// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Christa Claw
package org.religioustext.app.ui.views;

import org.junit.jupiter.api.Test;
import org.religioustext.app.service.NamedAclService.AclSummary;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The second line of each entry in {@code /admin/acls}: a topic group's ACL is tied to its
 * topics by machine key, not by an org default, so it must say how many topics use it rather
 * than "unattached".
 *
 * @author Christa Claw
 * @version 1.3.13-SNAPSHOT
 * @since 1.3.13
 */
class AdminAclViewUsageLineTest {

    private static AclSummary summary(final String aName, final boolean theSystem, final String anOrg) {
        return new AclSummary("id-1", aName, "Label", theSystem, anOrg);
    }

    @Test
    void topicGroupSaysHowManyTopicsUseIt() {
        assertThat(AdminAclView.usageLine(summary("topics:christianity", false, null), 41))
            .isEqualTo("Topics · 41 topics use this");
    }

    @Test
    void singularForOneTopic() {
        assertThat(AdminAclView.usageLine(summary("topic:taqiyya", false, null), 1))
            .isEqualTo("Topics · 1 topic uses this");
    }

    @Test
    void topicGroupNoTopicLeftStillSaysTopics() {
        assertThat(AdminAclView.usageLine(summary("topics:lds", false, null), 0))
            .isEqualTo("Topics · 0 topics use this");
    }

    @Test
    void anOrgDefaultSaysCommentsThoughMarkedSystem() {
        assertThat(AdminAclView.usageLine(summary("channel-comments:usr-1", true, "The Crucible"), 0))
            .isEqualTo("Comments · org");
    }

    @Test
    void onlyTheSiteWideDefaultIsCalledThePlatformFallback() {
        assertThat(AdminAclView.editorNote(summary("system-default", true, null), 0))
            .startsWith("Reserved ACL");
        assertThat(AdminAclView.editorNote(summary("channel-comments:usr-1", true, "Ali Dawah"), 0))
            .startsWith("Org ACL").doesNotContain("platform-wide");
        assertThat(AdminAclView.editorNote(summary("topics:islam", false, null), 12))
            .isEqualTo("Shared by topics — edits here change every topic that uses it (12 topics).");
        assertThat(AdminAclView.editorNote(summary("named:x", false, null), 0)).isNull();
    }

    @Test
    void systemAndOrgAndUnusedAreUnchanged() {
        assertThat(AdminAclView.usageLine(summary("system:default", true, null), 0)).isEqualTo("system");
        assertThat(AdminAclView.usageLine(summary("named:x", false, "Elders"), 0)).isEqualTo("Comments · org");
        assertThat(AdminAclView.usageLine(summary("named:x", false, null), 0)).isEqualTo("unattached");
    }
}

// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Christa Claw
package org.religioustext.app.model.user;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/**
 * A topic's ACL pointer — what {@code acl_id} is to a {@link Comment}.
 *
 * <p>Topics are Markdown on the classpath and have no row of their own, so this is the only row
 * a topic has: slug to ACL. It exists so a topic can take part in the one access-control
 * mechanism (docs/access-control.md §4a) rather than needing a second one of its own. A topic
 * with no row here inherits; a topic with one points at a custom ACL made when someone edited
 * its access in the topic's own context.
 *
 * @author Christa Claw
 * @since 1.3.11
 */
@Entity
@Table(name = "topic_acls")
public class TopicAclRef {

    /** The topic's slug, its identity in {@link org.religioustext.app.ui.views.topic.TopicCatalog}. */
    @Id
    @Column(length = 190)
    private String slug;

    /** The ACL this topic points at. Soft reference, as {@code Comment.aclId} is. */
    @Column(name = "acl_id", nullable = false, length = 40)
    private String aclId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    protected TopicAclRef() { }

    public TopicAclRef(final String aSlug, final String anAclId) {
        this.slug = aSlug;
        this.aclId = anAclId;
    }

    @PrePersist
    void onInsert() {
        final LocalDateTime now = LocalDateTime.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }

    public String getSlug()  { return slug; }
    public String getAclId() { return aclId; }

    public void setAclId(final String anAclId) {
        this.aclId = anAclId;
    }
}

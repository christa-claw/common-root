// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Christa Claw
package org.religioustext.app.service;

import org.religioustext.app.ui.views.topic.TopicCatalog;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Makes sure each topic group's SHARED ACL exists, and reports orphaned pointers.
 *
 * <p>It provisions the four {@code topics:<religion>} ACLs and nothing else. A topic's own ACL
 * is <em>not</em> created here: under docs/access-control.md §4a a per-object ACL comes into
 * being only when someone edits that object's access, by copy-on-write
 * ({@link TopicAccess#ensureCustomAcl}). Creating one per topic up front would point every topic
 * at a private copy on day one, which silently retires the shared ACL — edits to
 * {@code topics:islam} would then move nothing, because nothing would still be inheriting it.
 * An earlier cut of this class did exactly that; this is the correction.
 *
 * <p>The group ACLs are created OPEN — {@code world read} — so that the mechanism can be put
 * into service and every topic link works without an account. That is a starting point, not the
 * resting state: {@code world} is lowered to {@code browse} per group in {@code /admin/acls}
 * afterwards, which leaves titles and summaries public and puts the bodies behind an account.
 * They are shared and named, so one edit there moves every topic in the group that has not been
 * given an ACL of its own.
 *
 * <p>This is MORE open than the site was before ACLs existed, where a topic body always needed
 * an account. Only a group's first boot writes its grants, so a restart never re-opens a group
 * that has been lowered — but anything crawled while a group is open stays crawled.
 *
 * <p>Idempotent: an ACL that exists is left exactly as it is, grants included, so a restart never
 * undoes an edit made in the admin screen.
 *
 * @author Christa Claw
 * @since 1.3.11
 */
@Component
public class TopicAclProvisioner {

    private static final Logger log = LoggerFactory.getLogger(TopicAclProvisioner.class);

    private final TopicAccess topics;

    public TopicAclProvisioner(final TopicAccess aTopicAccess) {
        this.topics = aTopicAccess;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void provision() {
        try {
            for (final String religion : TopicCatalog.RELIGIONS) {
                topics.findOrCreateGroupAcl(religion);
            }
            log.info("topic ACLs: group ACLs present for {}", String.join(", ", TopicCatalog.RELIGIONS));

            final List<String> orphans = topics.orphanedAclNames();
            if (!orphans.isEmpty()) {
                log.warn("topic ACL pointers with no such topic (renamed or deleted drafts): {}."
                    + " Each of those topics now inherits again — if its own ACL was RESTRICTING"
                    + " it, it is no longer restricted.", String.join(", ", orphans));
            }
        } catch (final RuntimeException e) {
            // Never stop the application starting over this: a topic that resolves to nothing
            // falls back to signed-in-only, which is the safe direction.
            log.error("could not provision topic group ACLs; topics fall back to signed-in-only", e);
        }
    }
}

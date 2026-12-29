// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Christa Claw
package org.religioustext.app.service;

import org.religioustext.app.model.user.Acl;
import org.religioustext.app.model.user.Ace;
import org.religioustext.app.model.user.BasicLevel;
import org.religioustext.app.ui.views.topic.TopicCatalog;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;

/**
 * Who may read a topic, and how much of it.
 *
 * <p>Topics are Markdown on the classpath, not rows, so they carry no {@code aclId} of their
 * own. They are addressed instead by the machine-key convention {@link Acl#getName()} already
 * uses for {@code channel-comments:&lt;id&gt;} and {@code comment:&lt;id&gt;}:
 *
 * <ul>
 *   <li>{@code topic:&lt;slug&gt;} — one topic, overriding its group;</li>
 *   <li>{@code topics:&lt;religion&gt;} — every topic whose home religion is that group.</li>
 * </ul>
 *
 * <p>Resolution runs topic → group → the built-in default, and the built-in default
 * reproduces exactly what the site did before any of this existed: a signed-in reader may
 * read a topic, nobody else may. So deploying this changes nothing until an ACL is created,
 * and a topic with no ACL behaves as it always has.
 *
 * <h2>What the levels mean here</h2>
 * {@link BasicLevel#browse} is the level this was built for, and it already means the right
 * thing: see the object and its metadata, not its content. For a topic that is the
 * breadcrumb, the kind, the title, the summary and the links to its subtopics — the opening
 * paragraph is already public through the open topic index, so {@code browse} publishes
 * nothing new. {@link BasicLevel#read} adds the body. Below {@code browse} the page says
 * only that an account is needed, as now.
 *
 * <h2>Accessors</h2>
 * Only {@code world} and {@code users} are consulted: a topic has no owner and group grants
 * would need the {@link org.religioustext.app.model.user.User} behind the session, which the
 * topic view does not hold. A {@code group} ACE on a topic ACL therefore does not match yet;
 * it is not an error, and the day a topic needs one, this is the method to widen.
 *
 * @author Christa Claw
 * @since 1.3.5
 */
@Service
public class TopicAccess {

    /** Machine-key prefix for one topic's ACL: {@code topic:<slug>}. */
    public static final String TOPIC_ACL_PREFIX = "topic:";

    /** Machine-key prefix for a whole group's ACL: {@code topics:<religion>}. */
    public static final String GROUP_ACL_PREFIX = "topics:";

    private static final Set<String> ANONYMOUS = Set.of("world");
    private static final Set<String> SIGNED_IN = Set.of("world", "users");

    private final AclService acls;

    public TopicAccess(final AclService anAclService) {
        this.acls = anAclService;
    }

    /** @return the ACL machine key for one topic */
    public static String topicAclName(final String aSlug) {
        return TOPIC_ACL_PREFIX + aSlug;
    }

    /** @return the ACL machine key for a topic group (a home religion) */
    public static String groupAclName(final String aReligion) {
        return GROUP_ACL_PREFIX + aReligion;
    }

    /**
     * The level a reader holds on a topic.
     *
     * @param aTopic        the topic
     * @param theSignedIn   whether the reader is signed in
     * @return the effective level, never null
     */
    @Transactional(readOnly = true)
    public BasicLevel levelFor(final TopicCatalog.Topic aTopic, final boolean theSignedIn) {
        if (aTopic == null) return BasicLevel.none;
        final Set<String> keys = theSignedIn ? SIGNED_IN : ANONYMOUS;
        Acl acl = acls.findByName(topicAclName(aTopic.slug()));
        if (acl == null) acl = acls.findByName(groupAclName(aTopic.religion()));
        // No ACL anywhere: the rule the site shipped with.
        if (acl == null) return theSignedIn ? BasicLevel.read : BasicLevel.none;
        return acls.effectiveLevel(acl, keys);
    }

    /** @return whether the reader may read the topic's body */
    public boolean canReadBody(final TopicCatalog.Topic aTopic, final boolean theSignedIn) {
        return levelFor(aTopic, theSignedIn).atLeast(BasicLevel.read);
    }

    /** @return whether the reader may see the topic's metadata and summary */
    public boolean canBrowse(final TopicCatalog.Topic aTopic, final boolean theSignedIn) {
        return levelFor(aTopic, theSignedIn).atLeast(BasicLevel.browse);
    }

    /**
     * Whether any topic in a group is still closed to an anonymous reader — so the index and
     * group pages can stop telling visitors that "reading one needs a free account" once
     * every topic they list is open.
     *
     * @param theTopics the topics listed on the page
     * @return {@code true} if at least one of them withholds its body from the world
     */
    public boolean anyClosedToWorld(final Iterable<TopicCatalog.Topic> theTopics) {
        for (final TopicCatalog.Topic t : theTopics) {
            if (!canReadBody(t, false)) return true;
        }
        return false;
    }

    /**
     * Idempotently provision a group's ACL at the level the site already behaves at:
     * {@code world none, users read}. Creating it changes nothing; it exists so the grant can
     * then be raised or lowered in the admin ACL editor, which lists named (non-custom) ACLs.
     *
     * @param aReligion one of {@link TopicCatalog#RELIGIONS}
     * @return the ACL, created or found
     */
    /**
     * Give one topic an ACL of its own, copied from whatever it inherits now — the
     * object-context edit of docs/access-control.md §4a. Idempotent, so "change this topic's
     * access" may call it every time; the copy means raising or lowering the topic does not
     * touch the group, and the group's other topics do not move.
     *
     * @param aTopic the topic
     * @return the topic's own ACL, created or found
     */
    @Transactional
    public Acl ensureOwnAcl(final TopicCatalog.Topic aTopic) {
        findOrCreateGroupAcl(aTopic.religion());    // so there is something to copy from
        return acls.forkAclByName(topicAclName(aTopic.slug()),
                                  groupAclName(aTopic.religion()),
                                  "Topic — " + aTopic.slug());
    }

    /**
     * Drop a topic's own ACL, so it inherits from its group again.
     *
     * @param aTopic the topic
     * @return {@code true} if it had one
     */
    @Transactional
    public boolean resetToInherited(final TopicCatalog.Topic aTopic) {
        return acls.removeAclByName(topicAclName(aTopic.slug()));
    }

    /**
     * @param aTopic the topic
     * @return whether this topic's access is its own rather than inherited from its group
     */
    @Transactional(readOnly = true)
    public boolean hasOwnAcl(final TopicCatalog.Topic aTopic) {
        return acls.findByName(topicAclName(aTopic.slug())) != null;
    }

    /**
     * Topic ACLs whose topic no longer exists.
     *
     * <p>A comment's fork is keyed to a database id that cannot change. A topic's is keyed to
     * its slug, which is a filename: rename or move a draft and its ACL quietly stops applying,
     * and the topic falls back to its group. Where the ACL was RESTRICTING the topic, falling
     * back opens it. So the orphans are worth knowing about, and this is what an audit or a
     * startup check should call.
     *
     * @return the machine keys of {@code topic:} ACLs with no matching topic, sorted
     */
    @Transactional(readOnly = true)
    public java.util.List<String> orphanedAclNames() {
        final java.util.Set<String> slugs = new java.util.HashSet<>();
        for (final TopicCatalog.Topic t : TopicCatalog.shared().all()) slugs.add(t.slug());
        return acls.listByNamePrefix(TOPIC_ACL_PREFIX).stream()
            .map(Acl::getName)
            .filter(n -> !slugs.contains(n.substring(TOPIC_ACL_PREFIX.length())))
            .sorted()
            .toList();
    }

    @Transactional
    public Acl findOrCreateGroupAcl(final String aReligion) {
        final String name = groupAclName(aReligion);
        final Acl existing = acls.findByName(name);
        if (existing != null) return existing;
        final Acl acl = acls.createNamedAcl("Topics — " + aReligion, null, name);
        acls.setGrantById(acl.getId(), Ace.AccessorKind.world, null, BasicLevel.none, null);
        acls.setGrantById(acl.getId(), Ace.AccessorKind.users, null, BasicLevel.read, null);
        return acl;
    }
}

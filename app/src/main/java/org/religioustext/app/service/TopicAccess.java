// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Christa Claw
package org.religioustext.app.service;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.religioustext.app.model.user.Ace;
import org.religioustext.app.model.user.Acl;
import org.religioustext.app.model.user.BasicLevel;
import org.religioustext.app.model.user.TopicAclRef;
import org.religioustext.app.ui.views.topic.TopicCatalog;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * A topic's access, through the one mechanism the rest of the system uses.
 *
 * <p>A topic points at an ACL exactly as a comment does — the pointer lives in
 * {@link TopicAclRef} because a topic has no row of its own (V29) — and the two edit modes of
 * docs/access-control.md §4a work the same way:
 *
 * <ul>
 *   <li><b>In the topic's context.</b> {@link #ensureCustomAcl} copy-on-writes the ACL the topic
 *       currently inherits into a CUSTOM ACL named {@code topic:<slug>}, and points the topic at
 *       it. Nothing else that pointed at the inherited ACL is touched.</li>
 *   <li><b>In the ACL's context.</b> Editing a shared ACL in {@code /admin/acls} moves every
 *       topic still inheriting it, which is the point of a shared ACL.</li>
 * </ul>
 *
 * <h2>What a topic inherits</h2>
 * Its own ACL if it has one; else the nearest ANCESTOR TOPIC's, walking the parent chain the
 * breadcrumb walks ({@link TopicCatalog#trail}), so Speaking in tongues follows Gifts of the
 * Spirit follows Holy Spirit; else its group's {@code topics:<religion>}; else the system
 * default. A topic with nothing anywhere resolves to the rule the site shipped with — signed in
 * reads, anonymous does not.
 *
 * <h2>What the levels mean</h2>
 * {@link BasicLevel#browse} means what it has always meant: the object and its metadata, not its
 * content. For a topic that is the breadcrumb, kind, title, summary and subtopic links — the
 * summary is already public through the open topic index, so {@code browse} publishes nothing
 * new. {@link BasicLevel#read} adds the body.
 *
 * <h2>Accessors</h2>
 * Only {@code world} and {@code users} are consulted: a topic has no owner, and group grants
 * would need the {@link org.religioustext.app.model.user.User} behind the session, which the
 * topic view does not hold. A {@code group} ACE on a topic's ACL therefore does not match yet.
 *
 * @author Christa Claw
 * @since 1.3.11
 */
@Service
public class TopicAccess {

    /** Machine-key prefix for a topic's own ACL: {@code topic:<slug>}. */
    public static final String TOPIC_ACL_PREFIX = "topic:";

    /** Machine-key prefix for a group's shared ACL: {@code topics:<religion>}. */
    public static final String GROUP_ACL_PREFIX = "topics:";

    private static final Set<String> ANONYMOUS = Set.of("world");
    private static final Set<String> SIGNED_IN = Set.of("world", "users");

    @PersistenceContext
    private EntityManager em;

    private final AclService acls;

    public TopicAccess(final AclService anAclService) {
        this.acls = anAclService;
    }

    /** @return the ACL machine key for one topic */
    public static String topicAclName(final String aSlug) {
        return TOPIC_ACL_PREFIX + aSlug;
    }

    /** How each group's shared ACL is labelled in {@code /admin/acls}: the religion alone, since
     *  the list's second line already says the ACL is used by topics. */
    private static final Map<String, String> GROUP_LABELS = Map.of(
        "judaism", "Judaism", "christianity", "Christianity",
        "islam", "Islam", "lds", "Latter-day Saints");

    /**
     * @param aReligion one of {@link TopicCatalog#RELIGIONS}
     * @return the human label of that group's shared ACL
     */
    public static String groupLabel(final String aReligion) {
        return GROUP_LABELS.getOrDefault(aReligion, aReligion);
    }

    /** @return the ACL machine key for a topic group (a home religion) */
    public static String groupAclName(final String aReligion) {
        return GROUP_ACL_PREFIX + aReligion;
    }

    // ---- resolution ----

    /**
     * The level a reader holds on a topic.
     *
     * @param aTopic      the topic, in English (a translation inherits its original's access)
     * @param theSignedIn whether the reader is signed in
     * @return the effective level, never null
     */
    @Transactional(readOnly = true)
    public BasicLevel levelFor(final TopicCatalog.Topic aTopic, final boolean theSignedIn) {
        if (aTopic == null) return BasicLevel.none;
        final String own = aclIdOf(aTopic.slug());
        final String inherited = inheritedAclId(aTopic);
        if (own == null && inherited == null) {
            return theSignedIn ? BasicLevel.read : BasicLevel.none;   // the rule the site shipped with
        }
        return acls.resolveLevel(own, inherited, theSignedIn ? SIGNED_IN : ANONYMOUS);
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
     * Whether any topic listed on a page is still closed to an anonymous reader, so the index and
     * group pages can stop saying that reading one needs an account once none of them is.
     *
     * @param theTopics the topics the page lists
     * @return {@code true} if at least one withholds its body from the world
     */
    public boolean anyClosedToWorld(final Iterable<TopicCatalog.Topic> theTopics) {
        for (final TopicCatalog.Topic t : theTopics) {
            if (!canReadBody(t, false)) return true;
        }
        return false;
    }

    /** Where a topic's access comes from, for the topic-context editor's first line. */
    public enum Source {
        /** The topic points at an ACL itself: a custom one, or a shared one chosen for it. */
        OWN,
        /** Inherited from the nearest ancestor topic that points at one. */
        PARENT,
        /** Inherited from its group's shared {@code topics:<religion>}. */
        GROUP,
        /** Nothing anywhere: the rule the site shipped with applies. */
        NONE
    }

    /**
     * The ACL that governs a topic, and where it comes from.
     *
     * @param aclId the governing ACL's id, or {@code null} for {@link Source#NONE}
     * @param source where it comes from
     * @param from  the ancestor topic it is inherited from, for {@link Source#PARENT}; else null
     */
    public record Effective(String aclId, Source source, TopicCatalog.Topic from) { }

    /**
     * @param aTopic the topic, in English
     * @return the ACL that governs it — its own, else the nearest ancestor topic's, else its
     *         group's — and where that comes from
     */
    @Transactional(readOnly = true)
    public Effective effective(final TopicCatalog.Topic aTopic) {
        final String own = aclIdOf(aTopic.slug());
        if (own != null) return new Effective(own, Source.OWN, null);
        return inherited(aTopic);
    }

    /**
     * The ACL a topic inherits if it has none of its own: the nearest ancestor topic's, else its
     * group's. {@link Source#NONE} when neither exists, which leaves
     * {@link AclService#resolveLevel} to fall through to the system default.
     */
    private Effective inherited(final TopicCatalog.Topic aTopic) {
        final List<TopicCatalog.Topic> ancestors = new ArrayList<>(TopicCatalog.shared().trail(aTopic));
        // trail may include the topic itself; its own ACL is handled separately.
        ancestors.removeIf(t -> t.slug().equals(aTopic.slug()));
        for (int i = ancestors.size() - 1; i >= 0; i--) {     // nearest parent first
            final String id = aclIdOf(ancestors.get(i).slug());
            if (id != null) return new Effective(id, Source.PARENT, ancestors.get(i));
        }
        final Acl group = acls.findByName(groupAclName(aTopic.religion()));
        return group == null ? new Effective(null, Source.NONE, null)
                             : new Effective(group.getId(), Source.GROUP, null);
    }

    /** @return the id of the ACL a topic inherits, or null — see {@link #inherited} */
    private String inheritedAclId(final TopicCatalog.Topic aTopic) {
        return inherited(aTopic).aclId();
    }

    /** @return the ACL a topic points at, or null when it inherits */
    private String aclIdOf(final String aSlug) {
        final TopicAclRef ref = em.find(TopicAclRef.class, aSlug);
        return ref == null ? null : ref.getAclId();
    }

    // ---- mode 2: editing in the topic's own context ----

    /**
     * Give a topic an ACL of its own, copied from whatever it inherits now — the object-context
     * edit of §4a, and the same move {@link AclService#ensureCustomCommentAcl} makes for a
     * comment. Idempotent, so "change this topic's access" may call it on every edit. Nothing
     * else pointing at the inherited ACL is affected.
     *
     * @param aTopic the topic
     * @return the topic's own custom ACL
     */
    @Transactional
    public Acl ensureCustomAcl(final TopicCatalog.Topic aTopic) {
        final String ownId = aclIdOf(aTopic.slug());
        if (ownId != null) {
            final Acl own = acls.findById(ownId);
            // already topic-private. A SHARED ACL chosen for this topic is copied like an
            // inherited one: editing it in place would change every other object using it.
            if (own != null && own.isCustom() && !own.isSystem()) return own;
        }
        final String sourceId = ownId != null ? ownId : inheritedAclId(aTopic);
        final Acl source = sourceId != null ? acls.findById(sourceId) : null;
        final Acl custom = acls.cloneAsCustom(source, topicAclName(aTopic.slug()));
        final TopicAclRef ref = em.find(TopicAclRef.class, aTopic.slug());
        if (ref == null) {
            em.persist(new TopicAclRef(aTopic.slug(), custom.getId()));
        } else {
            ref.setAclId(custom.getId());
        }
        return custom;
    }

    /**
     * Point a topic at a SHARED ACL — the system default, a group's, or any named one — instead
     * of what it inherits. Its own custom ACL, if it had one, is removed, since nothing else can
     * be pointing at it. Later edits in the topic's context copy the shared ACL rather than
     * change it ({@link #ensureCustomAcl}).
     *
     * @param aTopic  the topic
     * @param anAclId a non-custom ACL's id
     * @throws IllegalArgumentException if no such ACL, or it is another object's custom ACL
     */
    @Transactional
    public void useSharedAcl(final TopicCatalog.Topic aTopic, final String anAclId) {
        final Acl target = acls.findById(anAclId);
        if (target == null || target.isCustom()) {
            throw new IllegalArgumentException("Not a shared ACL: " + anAclId);
        }
        final TopicAclRef ref = em.find(TopicAclRef.class, aTopic.slug());
        if (ref == null) {
            em.persist(new TopicAclRef(aTopic.slug(), target.getId()));
            return;
        }
        final Acl previous = acls.findById(ref.getAclId());
        ref.setAclId(target.getId());
        if (previous != null && previous.isCustom() && !previous.isSystem()
                && !previous.getId().equals(target.getId())) {
            acls.removeAclById(previous.getId());
        }
    }

    /**
     * Drop a topic's own ACL so it inherits again — the reset-to-inherited of §4a. Removes the
     * custom ACL as well as the pointer, since nothing else can be pointing at it.
     *
     * @param aTopic the topic
     * @return {@code true} if it had one
     */
    @Transactional
    public boolean resetToInherited(final TopicCatalog.Topic aTopic) {
        final TopicAclRef ref = em.find(TopicAclRef.class, aTopic.slug());
        if (ref == null) return false;
        final Acl own = acls.findById(ref.getAclId());
        em.remove(ref);
        if (own != null && own.isCustom() && !own.isSystem()) acls.removeAclById(own.getId());
        return true;
    }

    /**
     * @param aTopic the topic
     * @return whether this topic's access is its own rather than inherited
     */
    @Transactional(readOnly = true)
    public boolean hasOwnAcl(final TopicCatalog.Topic aTopic) {
        return aclIdOf(aTopic.slug()) != null;
    }

    // ---- shared group ACLs, and housekeeping ----

    /**
     * Idempotently provision a group's SHARED ACL at {@code world read} — open — so it exists to
     * be inherited and to be edited in {@code /admin/acls}. Not custom: it is shared by every
     * topic in the group that has not been given one of its own, which is exactly what a named
     * ACL is for.
     *
     * <p>Open is a DELIBERATE starting point, not the intended resting state. The site launches
     * the mechanism permissively so every topic link works for a reader without an account, and
     * {@code world} is then lowered to {@code browse} per group in {@code /admin/acls} once the
     * mechanism has been seen to work. Note the direction: this is more open than the site was
     * before ACLs, where a topic body needed an account. Anything crawled while a group sits at
     * {@code read} stays crawled after it is lowered.
     *
     * <p>Only the FIRST boot of a group writes these grants. A restart never re-opens a group
     * that has since been lowered, which is what makes the plan above safe to leave running.
     *
     * @param aReligion one of {@link TopicCatalog#RELIGIONS}
     * @return the ACL, created or found
     */
    @Transactional
    public Acl findOrCreateGroupAcl(final String aReligion) {
        final String name = groupAclName(aReligion);
        final Acl existing = acls.findByName(name);
        if (existing != null) return existing;
        final Acl acl = acls.createNamedAcl(groupLabel(aReligion), null, name);
        acls.setGrantById(acl.getId(), Ace.AccessorKind.world, null, BasicLevel.read, null);
        acls.setGrantById(acl.getId(), Ace.AccessorKind.users, null, BasicLevel.read, null);
        return acl;
    }

    /**
     * How many topics use each ACL — their own, else the one they inherit — for the second line
     * of each entry in {@code /admin/acls}. Resolves exactly as {@link #levelFor} does, but reads
     * every pointer in one query instead of one per ancestor.
     *
     * @return ACL id to the number of topics using it; ACLs no topic uses are absent
     */
    @Transactional(readOnly = true)
    public Map<String, Integer> topicCountsByAcl() {
        final Map<String, String> refs = new HashMap<>();
        for (final TopicAclRef r : em.createQuery("SELECT r FROM TopicAclRef r", TopicAclRef.class)
                .getResultList()) {
            refs.put(r.getSlug(), r.getAclId());
        }
        final Map<String, String> groups = new HashMap<>();
        for (final String religion : TopicCatalog.RELIGIONS) {
            final Acl group = acls.findByName(groupAclName(religion));
            if (group != null) groups.put(religion, group.getId());
        }
        final Map<String, Integer> counts = new HashMap<>();
        for (final TopicCatalog.Topic t : TopicCatalog.shared().all()) {
            String id = refs.get(t.slug());
            if (id == null) {
                final List<TopicCatalog.Topic> trail = TopicCatalog.shared().trail(t);
                for (int i = trail.size() - 1; i >= 0 && id == null; i--) {   // nearest parent first
                    if (!trail.get(i).slug().equals(t.slug())) id = refs.get(trail.get(i).slug());
                }
            }
            if (id == null) id = groups.get(t.religion());
            if (id != null) counts.merge(id, 1, Integer::sum);
        }
        return counts;
    }

    /**
     * Pointers whose topic no longer exists.
     *
     * <p>A comment's pointer is keyed to an id that cannot change; a topic's is keyed to its
     * slug, which is a filename. Rename or move a draft and its pointer is orphaned: the topic
     * falls back to inheriting, and where its ACL was RESTRICTING it, it is no longer restricted.
     *
     * @return the orphaned slugs, sorted
     */
    @Transactional(readOnly = true)
    public List<String> orphanedAclNames() {
        final Set<String> slugs = new java.util.HashSet<>();
        for (final TopicCatalog.Topic t : TopicCatalog.shared().all()) slugs.add(t.slug());
        return em.createQuery("SELECT r.slug FROM TopicAclRef r ORDER BY r.slug", String.class)
            .getResultList().stream()
            .filter(s -> !slugs.contains(s))
            .toList();
    }
}

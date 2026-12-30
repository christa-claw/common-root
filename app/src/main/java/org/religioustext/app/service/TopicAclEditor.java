// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Christa Claw
package org.religioustext.app.service;

import org.religioustext.app.model.user.Acl;
import org.religioustext.app.repository.UserRepository;
import org.religioustext.app.service.NamedAclService.AccessorOption;
import org.religioustext.app.service.NamedAclService.AceRow;
import org.religioustext.app.service.NamedAclService.AclSummary;
import org.religioustext.app.service.NamedAclService.NamedAclView;
import org.religioustext.app.ui.views.topic.TopicCatalog;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The topic-context ACL editor's operations (docs/access-control.md §4a, mode 2), admin only.
 *
 * <p>Pattern: Facade — over {@link TopicAccess}, which knows how a topic finds its ACL, and
 * {@link NamedAclService}, which edits an ACL's grants and does the admin check. Three moves,
 * mirroring the per-comment dialog:
 *
 * <ul>
 *   <li><b>Save the grants</b> — copy-on-write: the ACL the topic uses now is copied into a
 *       custom {@code topic:<slug>} and the editor's staged changes made to the copy, so only
 *       this topic (and its subtopics that inherit from it) is affected.</li>
 *   <li><b>Use a shared ACL</b> — point the topic at the system default, a group's, or any
 *       named ACL, dropping its custom one.</li>
 *   <li><b>Reset to inherited</b> — remove the topic's own pointer.</li>
 * </ul>
 *
 * @author Christa Claw
 * @version 1.3.13-SNAPSHOT
 * @since 1.3.13
 */
@Service
public class TopicAclEditor {

    private final TopicAccess topics;
    private final NamedAclService namedAcls;
    private final AccessService access;
    private final UserRepository users;
    private final AclService acls;

    public TopicAclEditor(final TopicAccess aTopicAccess, final NamedAclService aNamedAclService,
                          final AccessService anAccessService, final UserRepository aUserRepository,
                          final AclService anAclService) {
        this.topics = aTopicAccess;
        this.namedAcls = aNamedAclService;
        this.access = anAccessService;
        this.users = aUserRepository;
        this.acls = anAclService;
    }

    /**
     * What the editor shows for one topic.
     *
     * @param source   where the topic's access comes from
     * @param acl      the governing ACL's label (or "custom" for a custom copy), never null
     * @param fromTitle the ancestor topic's title when inherited from one, else null
     * @param custom   whether the governing ACL is a custom copy — the topic's own, or, when
     *                 inherited, its ancestor's
     * @param entries  the governing ACL's grants, or {@code null} for {@link TopicAccess.Source#NONE}
     */
    public record State(TopicAccess.Source source, String acl, String fromTitle, boolean custom,
                        NamedAclView entries) { }

    /**
     * @param anEmail the signed-in user's email, or null
     * @return whether that user may edit topic ACLs: an active admin
     */
    @Transactional(readOnly = true)
    public boolean canEdit(final String anEmail) {
        if (anEmail == null || anEmail.isBlank()) return false;
        return users.findByEmailIgnoreCase(anEmail.trim()).map(access::canManageAcls).orElse(false);
    }

    /**
     * @param anEmail the signed-in user's email
     * @param aTopic  the topic, in English
     * @return its access as the editor shows it
     * @throws IllegalStateException if not an admin
     */
    @Transactional(readOnly = true)
    public State state(final String anEmail, final TopicCatalog.Topic aTopic) {
        final TopicAccess.Effective e = topics.effective(aTopic);
        if (e.aclId() == null) {
            namedAcls.list(anEmail);   // the admin check
            return new State(e.source(), "the site's default rule", null, false, null);
        }
        final NamedAclView view = namedAcls.view(anEmail, e.aclId());
        final Acl acl = acls.findById(e.aclId());
        final boolean custom = acl != null && acl.isCustom();
        final String label = custom ? "custom" : (view == null || view.label() == null ? e.aclId() : view.label());
        return new State(e.source(), label, e.from() == null ? null : e.from().title(), custom, view);
    }

    /**
     * One grant as the editor stages it before Save.
     *
     * @param accessorKind an accessor kind name
     * @param accessorId   the accessor id, or null for a special
     * @param level        a basic level name
     */
    public record Grant(String accessorKind, String accessorId, String level) {
        /** @return the key a grant is matched on: its accessor */
        String key() { return accessorKind + ":" + (accessorId == null ? "" : accessorId); }
    }

    /**
     * The editor's Save: make the topic's grants exactly {@code theGrants}, in one transaction.
     * Nothing happens when they equal what the topic uses now; otherwise the ACL is copied into
     * the topic's own custom one first (copy-on-write) and the differences applied to the copy.
     *
     * @param anEmail   the signed-in user's email
     * @param aTopic    the topic, in English
     * @param theGrants every grant the topic should have
     * @return whether anything changed
     * @throws IllegalStateException if not an admin
     */
    @Transactional
    public boolean saveGrants(final String anEmail, final TopicCatalog.Topic aTopic, final List<Grant> theGrants) {
        requireAdmin(anEmail);
        final String currentId = topics.effective(aTopic).aclId();
        final NamedAclView current = currentId == null ? null : namedAcls.view(anEmail, currentId);
        final Map<String, Grant> before = new LinkedHashMap<>();
        if (current != null) {
            for (final AceRow r : current.entries()) {
                final Grant g = new Grant(r.accessorKind(), r.accessorId(), r.basicLevel());
                before.put(g.key(), g);
            }
        }
        final Map<String, Grant> after = new LinkedHashMap<>();
        for (final Grant g : theGrants) after.put(g.key(), g);
        if (before.equals(after)) return false;

        final String customId = topics.ensureCustomAcl(aTopic).getId();
        for (final Grant g : before.values()) {
            if (!after.containsKey(g.key())) {
                namedAcls.removeGrant(anEmail, customId, g.accessorKind(), g.accessorId());
            }
        }
        for (final Grant g : after.values()) {
            if (!g.equals(before.get(g.key()))) {
                namedAcls.setGrant(anEmail, customId, g.accessorKind(), g.accessorId(), g.level(), null);
            }
        }
        return true;
    }



    /**
     * @param anEmail the signed-in user's email
     * @return the shared ACLs a topic can be pointed at: the system default, the topic groups'
     *         and any other named one
     * @throws IllegalStateException if not an admin
     */
    @Transactional(readOnly = true)
    public List<AclSummary> sharedAcls(final String anEmail) {
        return namedAcls.list(anEmail);
    }

    /**
     * Point the topic at a shared ACL; see {@link TopicAccess#useSharedAcl}.
     *
     * @param anEmail the signed-in user's email
     * @param aTopic  the topic, in English
     * @param anAclId the shared ACL's id
     * @throws IllegalStateException if not an admin
     */
    @Transactional
    public void useShared(final String anEmail, final TopicCatalog.Topic aTopic, final String anAclId) {
        requireAdmin(anEmail);
        topics.useSharedAcl(aTopic, anAclId);
    }

    /**
     * Drop the topic's own pointer so it inherits again; see {@link TopicAccess#resetToInherited}.
     *
     * @param anEmail the signed-in user's email
     * @param aTopic  the topic, in English
     * @throws IllegalStateException if not an admin
     */
    @Transactional
    public void reset(final String anEmail, final TopicCatalog.Topic aTopic) {
        requireAdmin(anEmail);
        topics.resetToInherited(aTopic);
    }

    /**
     * @param anEmail the signed-in user's email
     * @param aTopic  the topic, in English
     * @return accessors not yet granted on the ACL the topic uses now
     * @throws IllegalStateException if not an admin
     */
    @Transactional(readOnly = true)
    public List<AccessorOption> availableAccessors(final String anEmail, final TopicCatalog.Topic aTopic) {
        final String id = topics.effective(aTopic).aclId();
        return namedAcls.availableAccessors(anEmail, id == null ? "" : id);
    }

    private void requireAdmin(final String anEmail) {
        if (!canEdit(anEmail)) throw new IllegalStateException("Only an admin may change a topic's access");
    }
}

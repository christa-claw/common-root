// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Christa Claw
package org.religioustext.app.service;

import java.util.ArrayList;
import java.util.List;
import org.religioustext.app.model.user.AccessGroup;
import org.religioustext.app.model.user.ChannelClaim;
import org.religioustext.app.model.user.GroupMembership;
import org.religioustext.app.model.user.User;
import org.religioustext.app.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * A claimed channel's team: the people in its member group, managed by the group's owner — the
 * founding member, whose claim was approved ({@link ChannelClaimService#approve}). Members gain
 * the channel's org ACL grant (by default {@code write}) over its comments.
 *
 * <p>Only the owner may add or remove members here; administrators manage any group from
 * {@code /admin/accessors}.
 *
 * @author Christa Claw
 * @version 1.3.14-SNAPSHOT
 * @since 1.3.14
 */
@Service
public class ChannelTeamService {

    /** One member as the owner sees it. */
    public record Member(String userId, String label, boolean owner) { }

    private final ChannelClaimService claims;
    private final GroupService        groups;
    private final UserRepository      users;
    private final MailService         mail;

    public ChannelTeamService(final ChannelClaimService aClaimService,
                              final GroupService aGroupService,
                              final UserRepository aUserRepository,
                              final MailService aMailService) {
        this.claims = aClaimService;
        this.groups = aGroupService;
        this.users  = aUserRepository;
        this.mail   = aMailService;
    }

    /**
     * The channels whose team this person runs.
     *
     * @param anEmail the signed-in person's address
     * @return channel accounts whose member group they own
     */
    @Transactional(readOnly = true)
    public List<User> channelsOwned(final String anEmail) {
        final List<User> out = new ArrayList<>();
        for (final ChannelClaim c : claims.mine(anEmail)) {
            if (c.getStatus() != ChannelClaim.Status.approved) continue;
            final User ch = c.getChannel();
            if (out.stream().anyMatch(u -> u.getId().equals(ch.getId()))) continue;
            final AccessGroup g = groups.findChannelMemberGroup(ch.getId());
            if (g != null && c.getClaimant().getId().equals(g.getOwnerAccessorId())) out.add(ch);
        }
        return out;
    }

    /**
     * The team of a channel this person owns.
     *
     * @param anEmail    the owner's address
     * @param aChannelId the channel account's id
     * @return its user members, owner first
     * @throws IllegalStateException if the person does not own the channel's group
     */
    @Transactional(readOnly = true)
    public List<Member> team(final String anEmail, final String aChannelId) {
        final AccessGroup g = ownedGroupOrThrow(anEmail, aChannelId);
        final List<Member> out = new ArrayList<>();
        for (final GroupMembership m : groups.membersOf(g.getId())) {
            users.findById(m.getMemberAccessorId()).ifPresent(u -> out.add(
                new Member(u.getId(), ChannelClaimService.claimantLabel(u), u.getId().equals(g.getOwnerAccessorId()))));
        }
        out.sort((a, b) -> Boolean.compare(b.owner(), a.owner()));
        return out;
    }

    /**
     * Add someone to the team by the address of their own account.
     *
     * @param anEmail       the owner's address
     * @param aChannelId    the channel account's id
     * @param aMemberEmail  the new member's account address
     * The new member is told by mail; someone already on the team is not added or mailed again.
     *
     * @throws IllegalStateException if the person does not own the group, no confirmed
     *         personal account has that address, or they are already on the team
     */
    @Transactional
    public void add(final String anEmail, final String aChannelId, final String aMemberEmail) {
        final AccessGroup g = ownedGroupOrThrow(anEmail, aChannelId);
        final User member = users.findByEmailIgnoreCase(aMemberEmail == null ? "" : aMemberEmail.strip())
            .filter(ChannelClaimService::canClaim)
            .orElseThrow(() -> new IllegalStateException(
                "No confirmed account has that address. Ask them to create one first."));
        if (groups.isMember(g.getId(), member.getId()))
            throw new IllegalStateException("They're already on the team.");
        groups.addMember(g.getId(), member.getId());
        final User owner = users.findById(g.getOwnerAccessorId()).orElse(null);
        final User channel = users.findById(aChannelId).orElse(null);
        mail.sendChannelTeamAdded(member.getEmail(),
            channel == null ? "the channel" : channel.getDisplayName(),
            owner == null ? "The channel's owner" : ChannelClaimService.claimantLabel(owner));
    }

    /**
     * Remove someone from the team. The owner cannot be removed.
     *
     * @param anEmail    the owner's address
     * @param aChannelId the channel account's id
     * @param aUserId    the member's {@code usr-} id
     * @throws IllegalStateException if the person does not own the group, or names the owner
     */
    @Transactional
    public void remove(final String anEmail, final String aChannelId, final String aUserId) {
        final AccessGroup g = ownedGroupOrThrow(anEmail, aChannelId);
        if (aUserId == null || aUserId.equals(g.getOwnerAccessorId()))
            throw new IllegalStateException("The channel's owner can't be removed");
        groups.removeMember(g.getId(), aUserId);
    }

    private AccessGroup ownedGroupOrThrow(final String anEmail, final String aChannelId) {
        final User me = users.findByEmailIgnoreCase(anEmail == null ? "" : anEmail)
            .orElseThrow(() -> new IllegalStateException("Sign in first"));
        final AccessGroup g = groups.findChannelMemberGroup(aChannelId);
        if (g == null || !me.getId().equals(g.getOwnerAccessorId()))
            throw new IllegalStateException("Only the channel's owner can manage its team");
        return g;
    }
}

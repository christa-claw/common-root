// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Christa Claw
package org.religioustext.app.model.user;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import org.religioustext.app.util.TypedId;

/**
 * A signed-in person's request to claim a channel (table {@code channel_claims}, V34).
 *
 * <p>The claimant proves control of the channel by one {@link Method}, which moves the claim
 * from {@link Status#pending} to {@link Status#proven}; an administrator then approves or
 * rejects it. Only approval provisions the channel's member group and org ACL
 * ({@code AccessService#claimChannel}), with the claimant as founding member. The claimant keeps
 * their own account throughout: nobody signs in as the channel.
 *
 * @author Christa Claw
 * @version 1.3.14-SNAPSHOT
 * @since 1.3.14
 * @see org.religioustext.app.service.ChannelClaimService
 */
@Entity
@Table(name = "channel_claims")
public class ChannelClaim {

    /** How the claimant proves control of the channel. */
    public enum Method {
        /** A link sent to the channel's outreach address was opened; {@code secret} is its token. */
        email,
        /** A one-time code was found in the channel's YouTube description; {@code secret} is the code. */
        code
    }

    /** Where the claim stands. */
    public enum Status {
        /** Created; the proof has not been given yet. */
        pending,
        /** Proof given; waiting for an administrator. */
        proven,
        /** Approved: the claimant is the channel's founding member. */
        approved,
        /** Turned down by an administrator. */
        rejected,
        /** Closed without a decision: the same claimant's other claim for the channel was approved. */
        closed
    }

    @Id
    @Column(length = 40)
    private String id;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "channel_user_id", nullable = false)
    private User channel;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "claimant_user_id", nullable = false)
    private User claimant;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private Method method;

    /** The email token or the description code: unguessable, unique. */
    @Column(nullable = false, length = 64, unique = true)
    private String secret;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private Status status = Status.pending;

    /** What proved the claim, in words an administrator can check. */
    @Column(length = 500)
    private String evidence;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;

    @Column(name = "proven_at")
    private LocalDateTime provenAt;

    @Column(name = "decided_at")
    private LocalDateTime decidedAt;

    /** The deciding administrator's {@code usr-} id. */
    @Column(name = "decided_by", length = 40)
    private String decidedBy;

    @PrePersist
    void onCreate() {
        if (id == null) id = TypedId.generate(TypedId.Type.CLAIM);
        if (createdAt == null) createdAt = LocalDateTime.now();
    }

    public String        getId()        { return id; }
    public User          getChannel()   { return channel; }
    public User          getClaimant()  { return claimant; }
    public Method        getMethod()    { return method; }
    public String        getSecret()    { return secret; }
    public Status        getStatus()    { return status; }
    public String        getEvidence()  { return evidence; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getExpiresAt() { return expiresAt; }
    public LocalDateTime getProvenAt()  { return provenAt; }
    public LocalDateTime getDecidedAt() { return decidedAt; }
    public String        getDecidedBy() { return decidedBy; }

    public void setChannel(final User aChannel)                { this.channel = aChannel; }
    public void setClaimant(final User aClaimant)              { this.claimant = aClaimant; }
    public void setMethod(final Method aMethod)                { this.method = aMethod; }
    public void setSecret(final String aSecret)                { this.secret = aSecret; }
    public void setStatus(final Status aStatus)                { this.status = aStatus; }
    public void setEvidence(final String anEvidence)           { this.evidence = anEvidence; }
    public void setCreatedAt(final LocalDateTime aTime)        { this.createdAt = aTime; }
    public void setExpiresAt(final LocalDateTime aTime)        { this.expiresAt = aTime; }
    public void setProvenAt(final LocalDateTime aTime)         { this.provenAt = aTime; }
    public void setDecidedAt(final LocalDateTime aTime)        { this.decidedAt = aTime; }
    public void setDecidedBy(final String anAdminId)           { this.decidedBy = anAdminId; }

    /**
     * Has this claim run out before its proof was given?
     *
     * @param aNow the current time
     * @return {@code true} if still {@link Status#pending} past {@link #getExpiresAt()}
     */
    public boolean isExpired(final LocalDateTime aNow) {
        return status == Status.pending && expiresAt != null && aNow.isAfter(expiresAt);
    }
}

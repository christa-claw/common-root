// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Christa Claw
package org.religioustext.app.service;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import org.religioustext.app.model.user.ChannelClaim;
import org.religioustext.app.model.user.ChannelClaim.Method;
import org.religioustext.app.model.user.ChannelClaim.Status;
import org.religioustext.app.model.user.Role;
import org.religioustext.app.model.user.User;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Claiming a channel (docs/access-control.md §4b): a signed-in person proves they control a
 * channel, an administrator approves, and only then is the channel provisioned — its member
 * group and org ACL created by {@link AccessService#claimChannel(User, User)} with the claimant
 * as founding member.
 *
 * <p>Two proofs, either of which moves a claim from {@link Status#pending} to
 * {@link Status#proven}:
 * <ol>
 *   <li>{@link Method#email}: a confirmation link is mailed to the channel account's outreach
 *       address, and opening it proves control of that mailbox. Channels with only a placeholder
 *       address ({@link ChannelDirectory#isPlaceholder}) cannot use it.</li>
 *   <li>{@link Method#code}: the claimant puts a one-time code in their channel's YouTube
 *       description, and {@link ChannelPageReader} finds it there. This proves the claimant can
 *       edit the channel itself.</li>
 * </ol>
 * A proven claim waits for an administrator ({@link #pendingReview()}), who sees the evidence
 * and decides. Nobody ever signs in as the channel account: the claimant keeps their own.
 *
 * <p>Pattern: Facade — one entry point over users, mail, the channel directory, the page reader
 * and {@link AccessService}, for the claim pages and the admin review page.
 *
 * @author Christa Claw
 * @version 1.3.14-SNAPSHOT
 * @since 1.3.14
 */
@Service
public class ChannelClaimService {

    /** How long a confirmation link stays valid. */
    public static final int EMAIL_VALID_DAYS = 7;
    /** How long a description code stays valid. */
    public static final int CODE_VALID_DAYS = 14;
    /** Prefix of every description code, so a claimant can tell it apart in their description. */
    public static final String CODE_PREFIX = "common-root-claim-";
    /**
     * At most one confirmation mail per channel in this many hours, whoever asks: without it,
     * anyone with a free account could use the site to fill a channel's inbox.
     */
    public static final int EMAIL_MIN_HOURS = 24;

    /** What {@link #startEmail} does, decided by {@link #emailStep}. */
    public enum EmailStep {
        /** Create a claim and mail the link. */
        send,
        /** The claimant's earlier link is still open: mail nothing, show that claim again. */
        reuse,
        /** The claimant already holds the channel. */
        held,
        /** Someone else's claim for the channel was approved. */
        taken,
        /** The claimant's claim for the channel is already proven and waiting for review. */
        proven,
        /** A link went to this channel less than {@link #EMAIL_MIN_HOURS} hours ago. */
        tooSoon
    }

    /** The outcome of {@link #startEmail}: the claim, and whether a mail went out for it. */
    public record EmailStart(ChannelClaim claim, boolean sent) { }

    /** System accounts that are not channels: editions' footnote accounts and the platform. */
    private static final List<String> NOT_CHANNEL_DOMAINS =
        List.of("@" + NotesSeeder.EDITION_EMAIL_DOMAIN, "@religioustext.platform");

    private static final String CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final SecureRandom RANDOM = new SecureRandom();

    /** The result of {@link #checkCode}. */
    public enum CheckResult {
        /** The code was found: the claim is proven. */
        found,
        /** The pages were read but the code is not in them. */
        notFound,
        /** None of the channel's pages could be read. */
        unreadable,
        /** The claim is not a pending code claim of this caller, or it has expired. */
        notApplicable
    }

    @PersistenceContext
    private EntityManager em;

    private final UserService       users;
    private final GroupService      groups;
    private final AccessService     access;
    private final MailService       mail;
    private final ChannelDirectory  directory;
    private final ChannelPageReader pages;
    private final Clock             clock;

    public ChannelClaimService(final UserService aUserService,
                               final GroupService aGroupService,
                               final AccessService anAccessService,
                               final MailService aMailService,
                               final ChannelDirectory aDirectory,
                               final ChannelPageReader aPageReader,
                               final Clock aClock) {
        this.users     = aUserService;
        this.groups    = aGroupService;
        this.access    = anAccessService;
        this.mail      = aMailService;
        this.directory = aDirectory;
        this.pages     = aPageReader;
        this.clock     = aClock;
    }

    // ---- What can be claimed ------------------------------------------------

    /**
     * The channel accounts a person can claim, by name.
     *
     * @return every channel (system) account, excluding edition and platform accounts and
     *         channels taken off the site
     */
    @Transactional(readOnly = true)
    public List<User> claimableChannels() {
        return em.createQuery("SELECT u FROM User u WHERE u.system = true ORDER BY u.displayName", User.class)
            .getResultList().stream().filter(ChannelClaimService::isChannelAccount).toList();
    }

    /**
     * Is this account a channel, as opposed to another kind of system account?
     *
     * @param aUser any account
     * @return {@code true} for a system account that owns a channel's comments
     */
    public static boolean isChannelAccount(final User aUser) {
        if (aUser == null || !aUser.isSystem()) return false;
        final String email = aUser.getEmail() == null ? "" : aUser.getEmail().toLowerCase(Locale.ROOT);
        for (final String d : NOT_CHANNEL_DOMAINS) if (email.endsWith(d)) return false;
        final String name = aUser.getDisplayName();
        return name != null && !name.isBlank() && !name.startsWith("_");
    }

    /**
     * Find a claimable channel by its account id.
     *
     * @param aChannelId the channel account's {@code usr-} id
     * @return the channel account, if it is one
     */
    @Transactional(readOnly = true)
    public Optional<User> channel(final String aChannelId) {
        if (aChannelId == null || aChannelId.isBlank()) return Optional.empty();
        return Optional.ofNullable(em.find(User.class, aChannelId)).filter(ChannelClaimService::isChannelAccount);
    }

    /**
     * Can this channel be claimed by email, i.e. does its account hold a real address?
     *
     * @param aChannel the channel account
     * @return {@code true} if a confirmation link can be sent
     */
    public boolean emailAvailable(final User aChannel) {
        return aChannel != null && !ChannelDirectory.isPlaceholder(aChannel.getEmail());
    }

    /**
     * The channel's YouTube addresses, where a description code can be placed.
     *
     * @param aChannel the channel account
     * @return its listed channel addresses
     */
    public List<String> channelUrls(final User aChannel) {
        return directory.channelUrls(aChannel);
    }

    // ---- Starting a claim ----------------------------------------------------

    /**
     * Start an email claim: mail a confirmation link to the channel's outreach address.
     *
     * <p>Mails at most once: a claimant whose earlier link is still open gets that claim back
     * and nothing is sent ({@link EmailStart#sent()} false); and no channel is mailed more than
     * once in {@link #EMAIL_MIN_HOURS} hours, whoever asks (see {@link #emailStep}).
     *
     * @param aClaimantEmail the signed-in claimant's address
     * @param aChannelId     the channel account's id
     * @return the claim, and whether a mail went out for it
     * @throws IllegalStateException if the claimant or channel is unknown, the claimant may not
     *         claim, the channel has no real address, is already claimed or held, the
     *         claimant's claim is already proven, or the channel was mailed too recently
     */
    @Transactional
    public EmailStart startEmail(final String aClaimantEmail, final String aChannelId) {
        final User claimant = claimantOrThrow(aClaimantEmail);
        final User channel  = channel(aChannelId).orElseThrow(() -> new IllegalStateException("Not a channel"));
        if (!emailAvailable(channel))
            throw new IllegalStateException("This channel has no address a confirmation can be sent to");
        final List<ChannelClaim> forChannel = claimsFor(channel);
        final List<ChannelClaim> theirs = forChannel.stream()
            .filter(c -> c.getClaimant().getId().equals(claimant.getId())).toList();
        final EmailStep step = emailStep(isClaimed(channel), theirs, forChannel, now());
        if (step == EmailStep.reuse)
            return new EmailStart(theirs.stream().filter(c -> openEmail(c, now())).findFirst().orElseThrow(), false);
        if (step != EmailStep.send) throw new IllegalStateException(refusal(step));
        final ChannelClaim claim = create(claimant, channel, Method.email,
            UUID.randomUUID().toString(), EMAIL_VALID_DAYS);
        for (final String to : addresses(channel.getEmail()))
            mail.sendChannelClaimConfirmation(to, claimantLabel(claimant),
                channel.getDisplayName(), claim.getSecret(), EMAIL_VALID_DAYS);
        return new EmailStart(claim, true);
    }

    /**
     * What a request for a confirmation mail should do. In order: a channel whose claim was
     * approved is {@link EmailStep#held} (by this claimant) or {@link EmailStep#taken}; a claimant
     * whose claim is proven waits ({@link EmailStep#proven}); an open link of theirs is shown
     * again ({@link EmailStep#reuse}); a channel mailed in the last {@link #EMAIL_MIN_HOURS}
     * hours by anyone is {@link EmailStep#tooSoon}; otherwise {@link EmailStep#send}.
     *
     * @param theClaimedFlag {@code true} if a claim for the channel was approved (its group has an owner)
     * @param theClaimantsClaims this claimant's claims for the channel
     * @param theChannelsClaims  every claim for the channel, anyone's
     * @param aNow               the current time, on the claims' clock
     * @return the step to take
     */
    static EmailStep emailStep(final boolean theClaimedFlag, final List<ChannelClaim> theClaimantsClaims,
                               final List<ChannelClaim> theChannelsClaims, final LocalDateTime aNow) {
        final EmailStep barred = startBar(theClaimedFlag, theClaimantsClaims);
        if (barred != null) return barred;
        if (theClaimantsClaims.stream().anyMatch(c -> openEmail(c, aNow))) return EmailStep.reuse;
        final LocalDateTime since = aNow.minusHours(EMAIL_MIN_HOURS);
        if (theChannelsClaims.stream().anyMatch(c -> c.getMethod() == Method.email
                && c.getCreatedAt() != null && c.getCreatedAt().isAfter(since)))
            return EmailStep.tooSoon;
        return EmailStep.send;
    }

    /**
     * Why no new claim of either kind may start, or {@code null} if one may.
     *
     * @param theClaimedFlag {@code true} if a claim for the channel was approved (its group has an owner)
     * @param theClaimantsClaims this claimant's claims for the channel
     * @return {@link EmailStep#held}, {@link EmailStep#taken}, {@link EmailStep#proven} or {@code null}
     */
    static EmailStep startBar(final boolean theClaimedFlag, final List<ChannelClaim> theClaimantsClaims) {
        if (theClaimantsClaims.stream().anyMatch(c -> c.getStatus() == Status.approved)) return EmailStep.held;
        if (theClaimedFlag) return EmailStep.taken;
        if (theClaimantsClaims.stream().anyMatch(c -> c.getStatus() == Status.proven)) return EmailStep.proven;
        return null;
    }

    /**
     * What the claimant is told when a claim can't start.
     *
     * @param aStep a refusing step
     * @return the message for the claim page
     */
    static String refusal(final EmailStep aStep) {
        return switch (aStep) {
            case held    -> "You already hold this channel. Add your team under \"Your team\".";
            case taken   -> "This channel has already been claimed. Ask its owner to add you to the team.";
            case proven  -> "Your claim for this channel is proven and waiting for an administrator.";
            case tooSoon -> "A confirmation link went to this channel's address in the last "
                            + EMAIL_MIN_HOURS + " hours, so another can't be sent yet. The code in the "
                            + "channel's description works meanwhile.";
            default      -> "This claim can't be started.";
        };
    }

    private static boolean openEmail(final ChannelClaim aClaim, final LocalDateTime aNow) {
        return aClaim.getMethod() == Method.email && aClaim.getStatus() == Status.pending && !aClaim.isExpired(aNow);
    }

    /** Has the channel been claimed? Its member group has an owner only once a claim is approved
     *  (AccessService#claimChannel); a group without one (provisioned by older code, or by
     *  hand) is not a claim. */
    private boolean isClaimed(final User aChannel) {
        final org.religioustext.app.model.user.AccessGroup g = groups.findChannelMemberGroup(aChannel.getId());
        return g != null && g.getOwnerAccessorId() != null;
    }

    private List<ChannelClaim> claimsFor(final User aChannel) {
        return em.createQuery("SELECT c FROM ChannelClaim c WHERE c.channel.id = :ch", ChannelClaim.class)
            .setParameter("ch", aChannel.getId()).getResultList();
    }

    /**
     * Start a description-code claim: issue a code to put in the channel's description.
     *
     * @param aClaimantEmail the signed-in claimant's address
     * @param aChannelId     the channel account's id
     * @return the pending claim, whose {@link ChannelClaim#getSecret()} is the code to show
     * @throws IllegalStateException if the claimant or channel is unknown, the claimant may not
     *         claim, or the channel has no listed YouTube address
     */
    @Transactional
    public ChannelClaim startCode(final String aClaimantEmail, final String aChannelId) {
        final User claimant = claimantOrThrow(aClaimantEmail);
        final User channel  = channel(aChannelId).orElseThrow(() -> new IllegalStateException("Not a channel"));
        if (channelUrls(channel).isEmpty())
            throw new IllegalStateException("This channel has no YouTube address on record");
        final EmailStep barred = startBar(isClaimed(channel), claimsFor(channel).stream()
            .filter(c -> c.getClaimant().getId().equals(claimant.getId())).toList());
        if (barred != null) throw new IllegalStateException(refusal(barred));
        final Optional<ChannelClaim> open = mine(aClaimantEmail).stream()
            .filter(c -> c.getChannel().getId().equals(channel.getId()))
            .filter(c -> c.getMethod() == Method.code && c.getStatus() == Status.pending)
            .filter(c -> !c.isExpired(now()))
            .findFirst();
        if (open.isPresent()) return open.get();
        return create(claimant, channel, Method.code, newCode(), CODE_VALID_DAYS);
    }

    private ChannelClaim create(final User aClaimant, final User aChannel, final Method aMethod,
                                final String aSecret, final int aValidDays) {
        final ChannelClaim c = new ChannelClaim();
        c.setClaimant(aClaimant);
        c.setChannel(aChannel);
        c.setMethod(aMethod);
        c.setSecret(aSecret);
        c.setStatus(Status.pending);
        c.setCreatedAt(now());
        c.setExpiresAt(now().plusDays(aValidDays));
        em.persist(c);
        return c;
    }

    // ---- Proving it ----------------------------------------------------------

    /**
     * The email claim a confirmation link names, without confirming it. The landing page shows
     * it and asks for a button press: mail scanners open links on their own, and opening must not
     * be taken as the mailbox owner's consent.
     *
     * @param aToken the token from the link
     * @return the pending claim; empty if the token is unknown, used or expired
     */
    @Transactional(readOnly = true)
    public Optional<ChannelClaim> pendingEmailClaim(final String aToken) {
        if (aToken == null || aToken.isBlank()) return Optional.empty();
        final List<ChannelClaim> found = em.createQuery(
                "SELECT c FROM ChannelClaim c WHERE c.secret = :s AND c.method = :m", ChannelClaim.class)
            .setParameter("s", aToken.strip()).setParameter("m", Method.email)
            .setMaxResults(1).getResultList();
        if (found.isEmpty()) return Optional.empty();
        final ChannelClaim c = found.get(0);
        return c.getStatus() != Status.pending || c.isExpired(now()) ? Optional.empty() : Optional.of(c);
    }

    /**
     * Confirm an email claim: the mailbox owner pressed Confirm on the link's page.
     *
     * @param aToken the token from the link
     * @return the claim, now proven; empty if the token is unknown, used or expired
     */
    @Transactional
    public Optional<ChannelClaim> confirmEmail(final String aToken) {
        final Optional<ChannelClaim> found = pendingEmailClaim(aToken);
        if (found.isEmpty()) return found;
        final ChannelClaim c = em.find(ChannelClaim.class, found.get().getId());
        final List<String> on = addresses(c.getChannel().getEmail());
        prove(c, on.size() == 1
            ? "Confirmed from the mailbox " + on.get(0) + ", the outreach address on record for this channel."
            : "Confirmed from one of the mailboxes " + String.join(", ", on)
                + ", the outreach addresses on record for this channel.");
        return Optional.of(c);
    }

    /**
     * Look for a code claim's code in the channel's descriptions.
     *
     * @param aClaimantEmail the signed-in claimant's address
     * @param aClaimId       the claim's id
     * @return what the check found
     */
    @Transactional
    public CheckResult checkCode(final String aClaimantEmail, final String aClaimId) {
        final ChannelClaim c = em.find(ChannelClaim.class, aClaimId);
        if (c == null || c.getMethod() != Method.code || c.getStatus() != Status.pending
                || c.isExpired(now()) || !c.getClaimant().getEmail().equalsIgnoreCase(aClaimantEmail))
            return CheckResult.notApplicable;
        boolean anyRead = false;
        for (final String url : channelUrls(c.getChannel())) {
            final List<String> texts = pages.ownerTexts(url);
            if (texts.isEmpty()) continue;
            anyRead = true;
            if (containsCode(texts, c.getSecret())) {
                prove(c, "Code " + c.getSecret() + " found in the description of " + url + ".");
                return CheckResult.found;
            }
        }
        return anyRead ? CheckResult.notFound : CheckResult.unreadable;
    }

    private void prove(final ChannelClaim aClaim, final String anEvidence) {
        aClaim.setStatus(Status.proven);
        aClaim.setProvenAt(now());
        aClaim.setEvidence(anEvidence);
    }

    // ---- Deciding ------------------------------------------------------------

    /**
     * Proven claims waiting for an administrator, oldest first.
     *
     * @return the claims to review
     */
    @Transactional(readOnly = true)
    public List<ChannelClaim> pendingReview() {
        return em.createQuery("SELECT c FROM ChannelClaim c WHERE c.status = :s ORDER BY c.provenAt",
                ChannelClaim.class).setParameter("s", Status.proven).getResultList();
    }

    /**
     * Recently decided claims, newest first.
     *
     * @param aLimit how many
     * @return approved and rejected claims
     */
    @Transactional(readOnly = true)
    public List<ChannelClaim> recentlyDecided(final int aLimit) {
        return em.createQuery("SELECT c FROM ChannelClaim c WHERE c.status IN :s ORDER BY c.decidedAt DESC",
                ChannelClaim.class).setParameter("s", List.of(Status.approved, Status.rejected))
            .setMaxResults(aLimit).getResultList();
    }

    /**
     * Approve a proven claim: provision the channel with the claimant as founding member.
     *
     * @param anAdminEmail the deciding administrator's address
     * @param aClaimId     the claim's id
     * @throws IllegalStateException if the caller is not an administrator or the claim is not proven
     */
    @Transactional
    public void approve(final String anAdminEmail, final String aClaimId) {
        final User admin = adminOrThrow(anAdminEmail);
        final ChannelClaim c = provenOrThrow(aClaimId);
        access.claimChannel(c.getClaimant(), c.getChannel());
        decide(c, Status.approved, admin);
        // The claimant's other open claims for this channel (a second link, a code) are moot now;
        // left open, one could be confirmed and reach review a second time.
        for (final ChannelClaim other : claimsFor(c.getChannel()))
            if (!other.getId().equals(c.getId()) && other.getClaimant().getId().equals(c.getClaimant().getId())
                    && (other.getStatus() == Status.pending || other.getStatus() == Status.proven))
                decide(other, Status.closed, admin);
        mail.sendChannelClaimDecision(c.getClaimant().getEmail(), c.getChannel().getDisplayName(), true);
    }

    /**
     * Reject a proven claim. Nothing is provisioned.
     *
     * @param anAdminEmail the deciding administrator's address
     * @param aClaimId     the claim's id
     * @throws IllegalStateException if the caller is not an administrator or the claim is not proven
     */
    @Transactional
    public void reject(final String anAdminEmail, final String aClaimId) {
        final User admin = adminOrThrow(anAdminEmail);
        final ChannelClaim c = provenOrThrow(aClaimId);
        decide(c, Status.rejected, admin);
        mail.sendChannelClaimDecision(c.getClaimant().getEmail(), c.getChannel().getDisplayName(), false);
    }

    private void decide(final ChannelClaim aClaim, final Status aStatus, final User anAdmin) {
        aClaim.setStatus(aStatus);
        aClaim.setDecidedAt(now());
        aClaim.setDecidedBy(anAdmin.getId());
    }

    // ---- The claimant's own claims --------------------------------------------

    /**
     * The signed-in person's claims, newest first.
     *
     * @param aClaimantEmail their address
     * @return their claims
     */
    @Transactional(readOnly = true)
    public List<ChannelClaim> mine(final String aClaimantEmail) {
        if (aClaimantEmail == null || aClaimantEmail.isBlank()) return List.of();
        return em.createQuery("SELECT c FROM ChannelClaim c WHERE LOWER(c.claimant.email) = :e "
                + "ORDER BY c.createdAt DESC", ChannelClaim.class)
            .setParameter("e", aClaimantEmail.toLowerCase(Locale.ROOT)).getResultList();
    }

    // ---- Helpers ------------------------------------------------------------------

    private User claimantOrThrow(final String anEmail) {
        final User u = users.findByEmail(anEmail).orElseThrow(() -> new IllegalStateException("Sign in first"));
        if (!canClaim(u)) throw new IllegalStateException("This account cannot claim a channel");
        return u;
    }

    /**
     * May this account claim a channel? An active, verified personal account may.
     *
     * @param aUser the would-be claimant
     * @return {@code false} for channel and other system accounts, and for inactive or
     *         unverified accounts
     */
    public static boolean canClaim(final User aUser) {
        return aUser != null && !aUser.isSystem() && aUser.isActive() && aUser.isVerified();
    }

    private User adminOrThrow(final String anEmail) {
        final User u = users.findByEmail(anEmail).orElseThrow(() -> new IllegalStateException("Sign in first"));
        if (!u.isActive() || !u.getRole().atLeast(Role.admin))
            throw new IllegalStateException("Only an administrator can decide a claim");
        return u;
    }

    private ChannelClaim provenOrThrow(final String aClaimId) {
        final ChannelClaim c = em.find(ChannelClaim.class, aClaimId);
        if (c == null || c.getStatus() != Status.proven)
            throw new IllegalStateException("Only a proven claim can be decided");
        return c;
    }

    private LocalDateTime now() { return LocalDateTime.now(clock); }

    /**
     * Has this claim run out before its proof was given? Uses the service's clock, the one
     * the claim's times were written with.
     *
     * @param aClaim a claim
     * @return {@code true} if it is pending and past its expiry
     */
    public boolean expired(final ChannelClaim aClaim) {
        return aClaim != null && aClaim.isExpired(now());
    }

    /**
     * How the claimant is named to the channel's mailbox: display name and address.
     *
     * @param aClaimant the claimant
     * @return e.g. {@code Jane Doe (jane@example.org)}
     */
    public static String claimantLabel(final User aClaimant) {
        final String name = aClaimant.getDisplayName();
        return name == null || name.isBlank() ? aClaimant.getEmail() : name + " (" + aClaimant.getEmail() + ")";
    }

    /**
     * A new description code: {@value #CODE_PREFIX} and ten characters with no look-alikes
     * ({@code 0/O}, {@code 1/I}), about 50 bits.
     *
     * @return the code
     */
    static String newCode() {
        final StringBuilder sb = new StringBuilder(CODE_PREFIX);
        for (int i = 0; i < 10; i++) sb.append(CODE_ALPHABET.charAt(RANDOM.nextInt(CODE_ALPHABET.length())));
        return sb.toString();
    }

    /**
     * Does any of these texts contain the code? Case is ignored, since a code may be retyped.
     *
     * @param theTexts the owner-written texts of a channel page
     * @param aCode    the claim's code
     * @return {@code true} if one contains it
     */
    static boolean containsCode(final List<String> theTexts, final String aCode) {
        if (aCode == null || aCode.isBlank()) return false;
        final String needle = aCode.toLowerCase(Locale.ROOT);
        for (final String t : theTexts) if (t != null && t.toLowerCase(Locale.ROOT).contains(needle)) return true;
        return false;
    }

    /**
     * The separate addresses in a channel account's email field. A channel's entry in
     * {@code channels.properties} may list several, comma-separated, and the account keeps
     * them as one string; a mailer accepts only one address per recipient.
     *
     * @param anEmailField the account's email field
     * @return each address, trimmed, in order; empty for {@code null} or blank
     */
    static List<String> addresses(final String anEmailField) {
        if (anEmailField == null) return List.of();
        return java.util.Arrays.stream(anEmailField.split(","))
            .map(String::strip).filter(s -> !s.isEmpty()).toList();
    }

    /**
     * Show an address with most of its local part hidden; several addresses each masked,
     * joined with "or".
     *
     * @param anEmail the address, or a comma-separated list of them
     * @return e.g. {@code c•••@example.org}, or {@code a•••@one.org or b•••@two.org}
     */
    public static String maskEmail(final String anEmail) {
        if (anEmail == null) return "";
        final List<String> each = addresses(anEmail);
        if (each.isEmpty()) return "";
        return String.join(" or ", each.stream().map(ChannelClaimService::maskOne).toList());
    }

    private static String maskOne(final String anEmail) {
        final int at = anEmail.indexOf('@');
        if (at <= 0) return anEmail;
        return anEmail.charAt(0) + "•••" + anEmail.substring(at);
    }
}

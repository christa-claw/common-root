// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Christa Claw
package org.religioustext.app.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.religioustext.app.model.user.ChannelClaim;
import org.religioustext.app.model.user.User;

/**
 * {@link ChannelClaimService}'s rules: who may claim, which accounts are channels, what a code
 * looks like and where it counts, and how the claimant and the channel's address are shown.
 *
 * @author Christa Claw
 * @version 1.3.14-SNAPSHOT
 * @since 1.3.14
 */
class ChannelClaimServiceTest {

    private static User user(final String anEmail, final String aName, final boolean theSystemFlag) {
        final User u = new User();
        u.setEmail(anEmail);
        u.setDisplayName(aName);
        u.setSystem(theSystemFlag);
        u.setActive(true);
        u.setVerified(true);
        return u;
    }

    @Test
    void onlyConfirmedPersonalAccountsMayClaim() {
        assertThat(ChannelClaimService.canClaim(user("a@b.cd", "A", false))).isTrue();
        assertThat(ChannelClaimService.canClaim(user("c@channel.example.org", "Channel", true))).isFalse();
        final User unverified = user("a@b.cd", "A", false);
        unverified.setVerified(false);
        assertThat(ChannelClaimService.canClaim(unverified)).isFalse();
        final User inactive = user("a@b.cd", "A", false);
        inactive.setActive(false);
        assertThat(ChannelClaimService.canClaim(inactive)).isFalse();
        assertThat(ChannelClaimService.canClaim(null)).isFalse();
    }

    @Test
    void channelAccountsExcludeEditionsPlatformAndRemovedChannels() {
        assertThat(ChannelClaimService.isChannelAccount(user("contact@channel.example.org", "Apologia Studios", true))).isTrue();
        assertThat(ChannelClaimService.isChannelAccount(user("x@channels.common-root.org", "Some Channel", true))).isTrue();
        assertThat(ChannelClaimService.isChannelAccount(user("kjv@editions.common-root.org", "King James Version", true))).isFalse();
        assertThat(ChannelClaimService.isChannelAccount(user("system@religioustext.platform", "Platform", true))).isFalse();
        assertThat(ChannelClaimService.isChannelAccount(user("r@channels.common-root.org", "_removed", true))).isFalse();
        assertThat(ChannelClaimService.isChannelAccount(user("a@b.cd", "A person", false))).isFalse();
    }

    @Test
    void codesArePrefixedUnambiguousAndUnique() {
        final String a = ChannelClaimService.newCode();
        final String b = ChannelClaimService.newCode();
        assertThat(a).startsWith(ChannelClaimService.CODE_PREFIX)
            .hasSize(ChannelClaimService.CODE_PREFIX.length() + 10)
            .matches("common-root-claim-[A-HJ-NP-Z2-9]{10}");
        assertThat(a).isNotEqualTo(b);
    }

    @Test
    void codeMatchesAnywhereInADescriptionIgnoringCase() {
        final String code = "common-root-claim-ABCDE23456";
        assertThat(ChannelClaimService.containsCode(List.of("Welcome!\nverify: common-root-claim-abcde23456 thanks"), code)).isTrue();
        assertThat(ChannelClaimService.containsCode(List.of("first", "has " + code), code)).isTrue();
        assertThat(ChannelClaimService.containsCode(List.of("common-root-claim-ABCDE2345"), code)).isFalse();
        assertThat(ChannelClaimService.containsCode(List.of(), code)).isFalse();
        assertThat(ChannelClaimService.containsCode(List.of("anything"), "")).isFalse();
    }

    @Test
    void addressIsMaskedAndClaimantNamedWithAddress() {
        assertThat(ChannelClaimService.maskEmail("contact@channel.example.org")).isEqualTo("c•••@channel.example.org");
        assertThat(ChannelClaimService.maskEmail(null)).isEmpty();
        assertThat(ChannelClaimService.maskEmail("a@one.example.org, b@two.example.org"))
            .isEqualTo("a•••@one.example.org or b•••@two.example.org");
        assertThat(ChannelClaimService.addresses("a@one.example.org,b@two.example.org"))
            .containsExactly("a@one.example.org", "b@two.example.org");
        assertThat(ChannelClaimService.addresses(" ")).isEmpty();
        assertThat(ChannelClaimService.claimantLabel(user("jane@example.org", "Jane Doe", false))).isEqualTo("Jane Doe (jane@example.org)");
        assertThat(ChannelClaimService.claimantLabel(user("jane@example.org", " ", false))).isEqualTo("jane@example.org");
    }

    @Test
    void onlyAPendingClaimExpires() {
        final ChannelClaim c = new ChannelClaim();
        c.setExpiresAt(LocalDateTime.of(2027, 1, 1, 0, 0));
        final LocalDateTime after = LocalDateTime.of(2027, 1, 2, 0, 0);
        assertThat(c.isExpired(after)).isTrue();
        assertThat(c.isExpired(LocalDateTime.of(2026, 12, 31, 0, 0))).isFalse();
        c.setStatus(ChannelClaim.Status.proven);
        assertThat(c.isExpired(after)).isFalse();
    }

    // ---- Starting a claim: at most one mail, no second claim once held -------------

    private static final LocalDateTime NOW = LocalDateTime.of(2027, 1, 2, 12, 0);

    private static ChannelClaim claim(final ChannelClaim.Method aMethod, final ChannelClaim.Status aStatus,
                                      final LocalDateTime aCreated) {
        final ChannelClaim c = new ChannelClaim();
        c.setMethod(aMethod);
        c.setStatus(aStatus);
        c.setCreatedAt(aCreated);
        c.setExpiresAt(aCreated.plusDays(ChannelClaimService.EMAIL_VALID_DAYS));
        return c;
    }

    private static ChannelClaimService.EmailStep step(final boolean theProvisionedFlag,
                                                      final List<ChannelClaim> theMine,
                                                      final List<ChannelClaim> theAll) {
        return ChannelClaimService.emailStep(theProvisionedFlag, theMine, theAll, NOW);
    }

    @Test
    void aFirstRequestSendsTheMail() {
        assertThat(step(false, List.of(), List.of())).isEqualTo(ChannelClaimService.EmailStep.send);
    }

    @Test
    void anOpenLinkIsShownAgainInsteadOfMailingTheChannelAgain() {
        final ChannelClaim open = claim(ChannelClaim.Method.email, ChannelClaim.Status.pending, NOW.minusHours(2));
        assertThat(step(false, List.of(open), List.of(open))).isEqualTo(ChannelClaimService.EmailStep.reuse);
    }

    @Test
    void aChannelIsMailedAtMostOnceADayWhoeverAsks() {
        final ChannelClaim someoneElses = claim(ChannelClaim.Method.email, ChannelClaim.Status.pending,
            NOW.minusHours(ChannelClaimService.EMAIL_MIN_HOURS - 1));
        assertThat(step(false, List.of(), List.of(someoneElses))).isEqualTo(ChannelClaimService.EmailStep.tooSoon);
        final ChannelClaim yesterday = claim(ChannelClaim.Method.email, ChannelClaim.Status.pending,
            NOW.minusHours(ChannelClaimService.EMAIL_MIN_HOURS + 1));
        assertThat(step(false, List.of(), List.of(yesterday))).isEqualTo(ChannelClaimService.EmailStep.send);
    }

    @Test
    void anExpiredLinkOfTheirsDoesNotBlockANewOne() {
        final ChannelClaim old = claim(ChannelClaim.Method.email, ChannelClaim.Status.pending, NOW.minusDays(30));
        assertThat(step(false, List.of(old), List.of(old))).isEqualTo(ChannelClaimService.EmailStep.send);
    }

    @Test
    void aProvenClaimWaitsAndAHeldOrTakenChannelIsRefused() {
        final ChannelClaim proven = claim(ChannelClaim.Method.email, ChannelClaim.Status.proven, NOW.minusDays(2));
        assertThat(step(false, List.of(proven), List.of(proven))).isEqualTo(ChannelClaimService.EmailStep.proven);
        final ChannelClaim approved = claim(ChannelClaim.Method.email, ChannelClaim.Status.approved, NOW.minusDays(2));
        assertThat(step(true, List.of(approved), List.of(approved))).isEqualTo(ChannelClaimService.EmailStep.held);
        assertThat(step(true, List.of(), List.of(approved))).isEqualTo(ChannelClaimService.EmailStep.taken);
    }

    @Test
    void theCodeRouteIsBarredTheSameWayButHasNoMailLimit() {
        assertThat(ChannelClaimService.startBar(false, List.of())).isNull();
        assertThat(ChannelClaimService.startBar(true, List.of())).isEqualTo(ChannelClaimService.EmailStep.taken);
        final ChannelClaim recent = claim(ChannelClaim.Method.email, ChannelClaim.Status.pending, NOW.minusHours(1));
        assertThat(ChannelClaimService.startBar(false, List.of(recent))).isNull();
    }

    @Test
    void everyRefusalTellsTheClaimantWhatToDo() {
        for (final ChannelClaimService.EmailStep s : List.of(ChannelClaimService.EmailStep.held,
                ChannelClaimService.EmailStep.taken, ChannelClaimService.EmailStep.proven,
                ChannelClaimService.EmailStep.tooSoon))
            assertThat(ChannelClaimService.refusal(s)).isNotBlank().doesNotContain("can't be started");
        assertThat(ChannelClaimService.refusal(ChannelClaimService.EmailStep.tooSoon)).contains("code");
    }
}

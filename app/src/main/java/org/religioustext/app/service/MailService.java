// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Christa Claw
package org.religioustext.app.service;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

/**
 * Sends transactional emails. Falls back to logging the link to the console
 * when no SMTP server is configured (dev mode), so the full auth flow can be
 * tested without a real mail server.
 *
 * SMTP configuration (goes in application-local.properties, NOT committed):
 *
 *   spring.mail.host=smtp.gmail.com
 *   spring.mail.port=587
 *   spring.mail.username=your@gmail.com
 *   spring.mail.password=your-app-password
 *   spring.mail.properties.mail.smtp.auth=true
 *   spring.mail.properties.mail.smtp.starttls.enable=true
 *   religioustext.mail.from=your@gmail.com
 *   religioustext.base-url=http://localhost:8090
 *
 * For Mailgun / Amazon SES the host/port differ; consult their SMTP docs.
 */
@Service
public class MailService {

    private static final Logger log = LoggerFactory.getLogger(MailService.class);

    // Optional: Spring only injects this if spring-boot-starter-mail is on the
    // classpath AND spring.mail.host is configured. When absent, falls back to log.
    @Autowired(required = false)
    private JavaMailSender mailSender;

    @org.springframework.beans.factory.annotation.Value(
        "${religioustext.mail.from:noreply@commonroot.local}")
    private String fromAddress;

    @org.springframework.beans.factory.annotation.Value(
        "${religioustext.base-url:http://localhost:8090}")
    private String baseUrl;

    /**
     * Sends an email-verification link.
     *
     * @param aToEmail  The recipient's email address.
     * @param aToken    The one-time verification token stored on the user record.
     */
    public void sendVerificationEmail(final String aToEmail, final String aToken) {
        final String link = baseUrl + "/verify?token=" + aToken;
        final String subject = "Verify your Common Root? account";
        final String body = """
            <p>Hello,</p>
            <p>Click the link below to verify your email address and activate
            your <strong>Common Root?</strong> account:</p>
            <p><a href="%s">%s</a></p>
            <p>The link is valid until you use it. If you did not create this
            account, you can safely ignore this email.</p>
            <p style="color:#888;font-size:12px">
            Reading and studying the texts is always free — no account needed.
            Your account only adds private notes and comments on verses.</p>
            """.formatted(link, link);

        if (mailSender == null) {
            // No SMTP configured — log the link so the feature can be tested locally.
            log.warn("===== EMAIL VERIFICATION (no SMTP configured) =====");
            log.warn("To: {}", aToEmail);
            log.warn("Verification link: {}", link);
            log.warn("===================================================");
            return;
        }

        try {
            final MimeMessage msg = mailSender.createMimeMessage();
            final MimeMessageHelper h = new MimeMessageHelper(msg, "utf-8");
            h.setFrom(fromAddress);
            h.setTo(aToEmail);
            h.setSubject(subject);
            h.setText(body, true);
            mailSender.send(msg);
            log.info("Verification email sent to {}", aToEmail);
        } catch (final MessagingException | MailException ex) {
            log.error("Failed to send verification email to {}: {}", aToEmail, ex.getMessage());
            log.warn("Verification link (fallback): {}", link);
        }
    }

    /**
     * Sends a password-reset link. Same dev fallback as verification: when no
     * SMTP is configured the link is logged so the flow is testable locally.
     *
     * @param aToEmail        The recipient's email address.
     * @param aToken          The one-time reset token stored on the user record.
     * @param aValidMinutes   How long the link stays valid, for the email copy.
     */
    public void sendPasswordResetEmail(final String aToEmail, final String aToken,
                                       final long aValidMinutes) {
        final String link = baseUrl + "/reset?token=" + aToken;
        final String subject = "Reset your Common Root? password";
        final String body = """
            <p>Hello,</p>
            <p>We received a request to reset the password for your
            <strong>Common Root?</strong> account. Click the link below to choose
            a new password:</p>
            <p><a href="%s">%s</a></p>
            <p>This link is valid for about %d minutes. If you did not request a
            password reset, you can safely ignore this email — your password will
            not change.</p>
            """.formatted(link, link, aValidMinutes);

        if (mailSender == null) {
            // No SMTP configured — log the link so the feature can be tested locally.
            log.warn("===== PASSWORD RESET (no SMTP configured) =====");
            log.warn("To: {}", aToEmail);
            log.warn("Reset link: {}", link);
            log.warn("===============================================");
            return;
        }

        try {
            final MimeMessage msg = mailSender.createMimeMessage();
            final MimeMessageHelper h = new MimeMessageHelper(msg, "utf-8");
            h.setFrom(fromAddress);
            h.setTo(aToEmail);
            h.setSubject(subject);
            h.setText(body, true);
            mailSender.send(msg);
            log.info("Password-reset email sent to {}", aToEmail);
        } catch (final MessagingException | MailException ex) {
            log.error("Failed to send password-reset email to {}: {}", aToEmail, ex.getMessage());
            log.warn("Reset link (fallback): {}", link);
        }
    }

    /**
     * Sends an admin-invitation link. The invited account exists but has an unusable random
     * password; the link is a normal reset link, so claiming the invite proves mailbox control
     * and marks the account verified (the same claim-by-reset trick channel accounts use).
     * Same dev fallback as the other mails: no SMTP → the link is logged.
     *
     * @param aToEmail    The invitee's email address.
     * @param aToken      The one-time reset token stored on the user record.
     * @param aValidDays  How long the link stays valid, for the email copy.
     */
    public void sendInviteEmail(final String aToEmail, final String aToken,
                                final long aValidDays) {
        final String link = baseUrl + "/reset?token=" + aToken;
        final String subject = "You have been invited to Common Root?";
        final String body = """
            <p>Hello,</p>
            <p>An administrator has created a <strong>Common Root?</strong> account
            for this address. Click the link below to choose a password and
            activate it:</p>
            <p><a href="%s">%s</a></p>
            <p>The link is valid for about %d days. If you were not expecting this
            invitation, you can safely ignore this email — the account stays
            unusable without it.</p>
            <p style="color:#888;font-size:12px">
            Reading and studying the texts is always free — no account needed.
            Your account only adds private notes and comments on verses.</p>
            """.formatted(link, link, aValidDays);

        if (mailSender == null) {
            // No SMTP configured — log the link so the feature can be tested locally.
            log.warn("===== ACCOUNT INVITE (no SMTP configured) =====");
            log.warn("To: {}", aToEmail);
            log.warn("Invite link: {}", link);
            log.warn("===============================================");
            return;
        }

        try {
            final MimeMessage msg = mailSender.createMimeMessage();
            final MimeMessageHelper h = new MimeMessageHelper(msg, "utf-8");
            h.setFrom(fromAddress);
            h.setTo(aToEmail);
            h.setSubject(subject);
            h.setText(body, true);
            mailSender.send(msg);
            log.info("Invite email sent to {}", aToEmail);
        } catch (final MessagingException | MailException ex) {
            log.error("Failed to send invite email to {}: {}", aToEmail, ex.getMessage());
            log.warn("Invite link (fallback): {}", link);
        }
    }

    /**
     * Sends the confirmation link for a requested email change to the NEW address — clicking it
     * proves the new mailbox is the requester's. Same dev fallback: no SMTP → the link is logged.
     */
    public void sendEmailChangeConfirmation(final String aNewEmail, final String aToken,
                                            final long aValidHours) {
        final String link = baseUrl + "/confirm-email?token=" + aToken;
        deliver(aNewEmail, "Confirm your new Common Root? email address", "EMAIL CHANGE", link, """
            <p>Hello,</p>
            <p>Someone asked to use this address for a <strong>Common Root?</strong> account.
            Click the link below to confirm the change:</p>
            <p><a href="%s">%s</a></p>
            <p>The link is valid for about %d hours. If this was not you, ignore this email —
            nothing will change.</p>
            """.formatted(link, link, aValidHours));
    }

    /** Tells the OLD address that a change was requested, so a hijacked session cannot do it silently. */
    public void sendEmailChangeNotice(final String anOldEmail, final String aNewEmail) {
        deliver(anOldEmail, "Email change requested on your Common Root? account", "EMAIL CHANGE NOTICE",
            "(notice to " + anOldEmail + ": change to " + aNewEmail + " requested)", """
            <p>Hello,</p>
            <p>A change of your <strong>Common Root?</strong> sign-in address to <strong>%s</strong>
            was requested. Nothing changes until that address confirms. If this was not you,
            change your password now.</p>
            """.formatted(aNewEmail));
    }

    /**
     * Tells the moderators that a reader reported a published comment.
     *
     * @param aModerationEmail where reports go
     * @param aLink            the comment's permalink
     * @param aReason          the reason the reader chose
     * @param aDetail          the reader's own words, or {@code null}
     * @param aContent         the comment's text as it stood when reported
     * @param theSignedInFlag  whether the reporter was signed in
     */
    public void sendCommentReport(final String aModerationEmail, final String aLink, final String aReason,
                                  final String aDetail, final String aContent, final boolean theSignedInFlag) {
        deliver(aModerationEmail, "Comment reported (" + aReason + ") — Common Root?", "COMMENT REPORT",
            aLink + " reason=" + aReason, """
            <p>A reader reported a comment as <strong>%s</strong>%s.</p>
            <p><a href="%s">%s</a></p>
            %s
            <blockquote>%s</blockquote>
            """.formatted(escape(aReason), theSignedInFlag ? " (signed in)" : " (signed out)",
                aLink, aLink,
                aDetail == null ? "" : "<p>Their words: " + escape(aDetail) + "</p>",
                escape(aContent)));
    }

    /** Escapes text for the HTML body of a mail. */
    private static String escape(final String aText) {
        return aText == null ? "" : aText.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    /**
     * Ask a channel's outreach mailbox to confirm that a named person may claim the channel.
     * Sent only because a signed-in person asked for it on the claim page; opening the link
     * proves control of this mailbox, and an administrator still reviews the claim afterwards.
     *
     * @param aChannelEmail  the channel's outreach address
     * @param aClaimantLabel who asked: display name and address (escaped here)
     * @param aChannelName   the channel's name (escaped here)
     * @param aToken         the claim's one-time token
     * @param aValidDays     how long the link stays valid, for the copy
     */
    public void sendChannelClaimConfirmation(final String aChannelEmail, final String aClaimantLabel,
                                             final String aChannelName, final String aToken,
                                             final long aValidDays) {
        final String link = baseUrl + "/claim/confirm?token=" + aToken;
        final String channel = org.springframework.web.util.HtmlUtils.htmlEscape(aChannelName);
        final String who = org.springframework.web.util.HtmlUtils.htmlEscape(aClaimantLabel);
        final String body = """
            <p>Hello,</p>
            <p>On <strong>Common Root?</strong>, the account <strong>%s</strong> has asked to
            claim the channel <strong>%s</strong>. Claiming lets that person, and the team they
            add, correct and manage the channel's arguments shown on the site.</p>
            <p>This address is the one we have on record for the channel. If that person speaks
            for the channel, confirm it here:</p>
            <p><a href="%s">%s</a></p>
            <p>The link is valid for about %d days. An administrator reviews every claim before it
            takes effect. If you don't know this person, or don't want the channel claimed, ignore
            this email: nothing changes without the link.</p>
            """.formatted(who, channel, link, link, aValidDays);
        deliver(aChannelEmail, "Confirm a claim for " + aChannelName + " on Common Root?",
            "CHANNEL CLAIM", "Confirmation link: " + link, body);
    }

    /**
     * Tell a claimant how their channel claim was decided.
     *
     * @param aClaimantEmail the claimant's address
     * @param aChannelName   the channel's name (escaped here)
     * @param theApprovedFlag {@code true} if approved
     */
    public void sendChannelClaimDecision(final String aClaimantEmail, final String aChannelName,
                                         final boolean theApprovedFlag) {
        final String channel = org.springframework.web.util.HtmlUtils.htmlEscape(aChannelName);
        final String body = theApprovedFlag
            ? """
              <p>Hello,</p>
              <p>Your claim for <strong>%s</strong> on <strong>Common Root?</strong> has been
              approved. You are now the channel's founding member: you can correct its arguments,
              and add your team from your account.</p>
              <p><a href="%s/claim">%s/claim</a></p>
              """.formatted(channel, baseUrl, baseUrl)
            : """
              <p>Hello,</p>
              <p>Your claim for <strong>%s</strong> on <strong>Common Root?</strong> was not
              approved. If you speak for this channel, reply to this email and tell us how we can
              confirm it.</p>
              """.formatted(channel);
        deliver(aClaimantEmail, (theApprovedFlag ? "Your claim for " : "About your claim for ")
            + aChannelName + " on Common Root?", "CHANNEL CLAIM DECISION",
            theApprovedFlag ? "approved" : "rejected", body);
    }

    /**
     * Tell someone they were added to a channel's team.
     *
     * @param aMemberEmail the new member's account address
     * @param aChannelName the channel's name (escaped here)
     * @param anOwnerLabel who added them, as the claim pages name people (escaped here)
     */
    public void sendChannelTeamAdded(final String aMemberEmail, final String aChannelName,
                                     final String anOwnerLabel) {
        final String channel = org.springframework.web.util.HtmlUtils.htmlEscape(aChannelName);
        final String owner = org.springframework.web.util.HtmlUtils.htmlEscape(anOwnerLabel);
        final String body = """
            <p>Hello,</p>
            <p><strong>%s</strong> has added you to the team for <strong>%s</strong> on
            <strong>Common Root?</strong>. As a member you can correct and manage the channel's
            arguments on the site, signed in with your own account.</p>
            <p><a href="%s/reader">%s</a></p>
            <p>If you didn't expect this, ask them, or reply to this email.</p>
            """.formatted(owner, channel, baseUrl, baseUrl);
        deliver(aMemberEmail, "You're on the team for " + aChannelName + " on Common Root?",
            "CHANNEL TEAM ADDED", "added to " + aChannelName + " by " + anOwnerLabel, body);
    }

    /** Send one HTML mail, or log {@code aLogDetail} when no SMTP is configured. */
    private void deliver(final String aTo, final String aSubject, final String aLabel,
                         final String aLogDetail, final String aBody) {
        if (mailSender == null) {
            log.warn("===== {} (no SMTP configured) =====", aLabel);
            log.warn("To: {}", aTo);
            log.warn("{}", aLogDetail);
            return;
        }
        try {
            final MimeMessage msg = mailSender.createMimeMessage();
            final MimeMessageHelper h = new MimeMessageHelper(msg, "utf-8");
            h.setFrom(fromAddress);
            h.setTo(aTo);
            h.setSubject(aSubject);
            h.setText(aBody, true);
            mailSender.send(msg);
            log.info("{} mail sent to {}", aLabel, aTo);
        } catch (final MessagingException | MailException ex) {
            log.error("Failed to send {} mail to {}: {}", aLabel, aTo, ex.getMessage());
            log.warn("{}", aLogDetail);
        }
    }
}

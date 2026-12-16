// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Christa Claw
package org.religioustext.app.service;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.Tuple;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * A reader's report that a published comment is offensive, spam or otherwise out of place.
 *
 * <p>The report is kept in {@code comment_reports} (V28) and sent by e-mail to the
 * moderation address, {@code religioustext.moderation.email}. Only a comment the public can
 * see may be reported: a private or rejected one, or one that no longer exists, is answered
 * as not found, so reporting never confirms that a hidden comment exists. The reporter may be
 * signed out. Google Play asks this of any app that shows what its users write, and the site
 * offers the same.
 *
 * @author Christa Claw
 * @version 1.3.3-SNAPSHOT
 * @since 1.3.3
 */
@Service
public class CommentReportService {

    /** The reasons a reader can give. */
    public static final Set<String> REASONS = Set.of("offensive", "spam", "other");

    /** The longest free-text detail kept with a report. */
    public static final int MAX_DETAIL_CHARS = 500;

    private final MailService mail;

    @PersistenceContext
    private EntityManager em;

    @Value("${religioustext.moderation.email:info@common-root.org}")
    private String moderationEmail;

    @Value("${religioustext.base-url:http://localhost:8090}")
    private String baseUrl;

    /**
     * @param aMailService sends the report to the moderation address
     */
    public CommentReportService(final MailService aMailService) {
        this.mail = aMailService;
    }

    /**
     * Records a report and mails it to the moderation address.
     *
     * @param aPublicId      the comment's public id ({@code cmt_…})
     * @param aReason        one of {@link #REASONS}
     * @param aDetail        optional words from the reader; cut to {@value #MAX_DETAIL_CHARS} characters
     * @param aReporterEmail the signed-in reporter, or {@code null} when signed out
     * @return {@code true} when the report was taken; {@code false} when there is no such
     *         public comment
     * @throws IllegalArgumentException when the reason is not one of {@link #REASONS}
     */
    @Transactional
    public boolean report(final String aPublicId, final String aReason, final String aDetail,
                          final String aReporterEmail) {
        if (aReason == null || !REASONS.contains(aReason)) {
            throw new IllegalArgumentException("Unknown reason: " + aReason);
        }
        if (aPublicId == null || aPublicId.isBlank()) return false;
        @SuppressWarnings("unchecked")
        final List<Tuple> found = em.createNativeQuery(
                "SELECT id, content FROM comments WHERE public_id = :pid "
                    + "AND is_public = 1 AND moderation_status = 'approved'", Tuple.class)
            .setParameter("pid", aPublicId.trim()).getResultList();
        if (found.isEmpty()) return false;
        final String commentId = String.valueOf(found.get(0).get(0));
        final String content = String.valueOf(found.get(0).get(1));

        final String detail = trimDetail(aDetail);
        final String reporterId = reporterId(aReporterEmail);
        em.createNativeQuery("INSERT INTO comment_reports (id, comment_id, reporter_user_id, reason, detail) "
                + "VALUES (:id, :cid, :rid, :reason, :detail)")
            .setParameter("id", UUID.randomUUID().toString())
            .setParameter("cid", commentId)
            .setParameter("rid", reporterId)
            .setParameter("reason", aReason)
            .setParameter("detail", detail)
            .executeUpdate();

        mail.sendCommentReport(moderationEmail, baseUrl + "/reader?comment=" + aPublicId.trim(),
            aReason, detail, content, reporterId != null);
        return true;
    }

    /**
     * The detail as it is kept: trimmed, empty as {@code null}, cut to
     * {@value #MAX_DETAIL_CHARS} characters.
     *
     * @param aDetail the reader's words, or {@code null}
     * @return the stored form
     */
    static String trimDetail(final String aDetail) {
        if (aDetail == null || aDetail.isBlank()) return null;
        final String d = aDetail.strip();
        return d.length() <= MAX_DETAIL_CHARS ? d : d.substring(0, MAX_DETAIL_CHARS);
    }

    private String reporterId(final String anEmail) {
        if (anEmail == null || anEmail.isBlank()) return null;
        final List<?> ids = em.createNativeQuery("SELECT id FROM users WHERE LOWER(email) = LOWER(:e)")
            .setParameter("e", anEmail.trim()).getResultList();
        return ids.isEmpty() ? null : String.valueOf(ids.get(0));
    }
}

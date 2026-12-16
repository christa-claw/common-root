// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Christa Claw
package org.religioustext.app.api;

import jakarta.servlet.http.HttpServletRequest;

import org.religioustext.app.model.user.User;
import org.religioustext.app.service.ApiKeyService.ResolvedKey;
import org.religioustext.app.service.CommentReportService;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.regex.Pattern;

/**
 * {@code POST /api/v1/comments/{id}/report} — report a published comment as offensive, spam
 * or otherwise out of place. Any key may report, a guest key included, so a reader without an
 * account can too ({@link ApiAuthFilter#guestMay}). The report goes to the moderators
 * ({@link CommentReportService}); a comment the public cannot see answers 404, as everywhere
 * else in the API.
 *
 * @author Christa Claw
 * @version 1.3.3-SNAPSHOT
 * @since 1.3.3
 */
@RestController
@RequestMapping("/api/v1")
public class ApiReportController {

    private static final Pattern REPORT_PATH = Pattern.compile("^/api/v1/comments/[^/]+/report$");

    private final CommentReportService reports;

    /**
     * A report as the client sends it.
     *
     * @param reason one of {@link CommentReportService#REASONS}
     * @param detail optional words from the reader
     */
    public record ReportIn(String reason, String detail) { }

    /**
     * @param aCommentReportService records and forwards reports
     */
    public ApiReportController(final CommentReportService aCommentReportService) {
        this.reports = aCommentReportService;
    }

    /**
     * Whether a path is this controller's, so the key filter can let a guest key through.
     *
     * @param aPath the request URI
     * @return {@code true} for {@code /api/v1/comments/{id}/report}
     */
    static boolean isReportPath(final String aPath) {
        return aPath != null && REPORT_PATH.matcher(aPath).matches();
    }

    /**
     * Reports one comment.
     *
     * @param anId     the comment's id, as {@code GET /api/v1/comments} gives it
     * @param aReport  the reason and optional detail
     * @param aRequest carries the resolved key
     * @return 202 when taken, 400 for an unknown reason, 404 for no such public comment
     */
    @PostMapping(value = "/comments/{id}/report", consumes = MediaType.APPLICATION_JSON_VALUE,
                 produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Object> report(@PathVariable("id") final String anId,
                                         @RequestBody(required = false) final ReportIn aReport,
                                         final HttpServletRequest aRequest) {
        final String reason = aReport == null ? null : aReport.reason();
        if (reason == null || !CommentReportService.REASONS.contains(reason)) {
            return error(400, "bad_reason", "reason must be one of offensive, spam, other.");
        }
        final ResolvedKey key = (ResolvedKey) aRequest.getAttribute(ApiAuthFilter.ATTR_KEY);
        final User who = key == null ? null : key.owner();
        final String email = who == null ? null : who.getEmail();
        if (!reports.report(anId, reason, aReport.detail(), email)) {
            return error(404, "no_such_comment", "There is no public comment '" + anId + "'.");
        }
        return ResponseEntity.accepted().build();
    }

    private static ResponseEntity<Object> error(final int aStatus, final String aSlug, final String aMessage) {
        return ResponseEntity.status(aStatus).contentType(MediaType.APPLICATION_JSON)
            .body(ApiError.of(aStatus, aSlug, aMessage, "comments"));
    }
}

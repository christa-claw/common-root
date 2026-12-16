// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Christa Claw
package org.religioustext.app.api;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/**
 * {@link ApiReportController#isReportPath}: the one write a guest key may make besides
 * checking an attestation.
 *
 * @author Christa Claw
 * @version 1.3.3-SNAPSHOT
 * @since 1.3.3
 */
class ApiReportControllerTest {

    @Test
    void matchesOnlyTheReportRoute() {
        assertThat(ApiReportController.isReportPath("/api/v1/comments/cmt_abc/report")).isTrue();
        assertThat(ApiReportController.isReportPath("/api/v1/comments")).isFalse();
        assertThat(ApiReportController.isReportPath("/api/v1/comments/cmt_abc")).isFalse();
        assertThat(ApiReportController.isReportPath("/api/v1/comments/a/b/report")).isFalse();
        assertThat(ApiReportController.isReportPath(null)).isFalse();
    }
}

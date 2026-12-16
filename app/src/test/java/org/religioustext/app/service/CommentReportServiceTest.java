// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Christa Claw
package org.religioustext.app.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

/**
 * {@link CommentReportService}: the reader's words are kept trimmed and bounded, and an
 * unknown reason is refused before anything is looked up.
 *
 * @author Christa Claw
 * @version 1.3.3-SNAPSHOT
 * @since 1.3.3
 */
class CommentReportServiceTest {

    @Test
    void detailIsTrimmedEmptyAsNullAndCut() {
        assertThat(CommentReportService.trimDetail(null)).isNull();
        assertThat(CommentReportService.trimDetail("   ")).isNull();
        assertThat(CommentReportService.trimDetail("  rude  ")).isEqualTo("rude");
        assertThat(CommentReportService.trimDetail("x".repeat(900))).hasSize(CommentReportService.MAX_DETAIL_CHARS);
    }

    @Test
    void unknownReasonIsRefused() {
        final CommentReportService service = new CommentReportService(null);
        assertThatThrownBy(() -> service.report("cmt_1", "boring", null, null))
            .isInstanceOf(IllegalArgumentException.class);
    }
}

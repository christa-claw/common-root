// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Christa Claw
package org.religioustext.app.ui.views;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.religioustext.app.service.CommentQueryService.VerseComment.Ref;

class CommentRefRunsTest {

    private static Ref bible(final String aCode, final int aChapter, final int aVerse) {
        return new Ref(false, aCode, aChapter, aVerse);
    }

    private static List<String> labels(final List<Ref> aRefList) {
        return CommentRefRuns.of(aRefList).stream().map(CommentRefRuns.Run::label).toList();
    }

    @Test
    void consecutiveVersesBecomeOneRange() {
        assertThat(labels(List.of(bible("MAT", 3, 1), bible("MAT", 3, 2), bible("MAT", 3, 3))))
            .containsExactly("MAT 3:1-3");
    }

    @Test
    void aRangeOpensAtItsFirstVerseThroughItsLast() {
        final CommentRefRuns.Run run = CommentRefRuns.of(
            List.of(bible("MAT", 3, 1), bible("MAT", 3, 2))).get(0);
        assertThat(run.start().verse()).isEqualTo(1);
        assertThat(run.endVerse()).isEqualTo(2);
    }

    @Test
    void aGapStartsANewRun() {
        assertThat(labels(List.of(bible("JHN", 15, 1), bible("JHN", 15, 2), bible("JHN", 15, 5))))
            .containsExactly("JHN 15:1-2", "JHN 15:5");
    }

    @Test
    void anotherChapterOrBookStartsANewRun() {
        assertThat(labels(List.of(bible("JHN", 15, 1), bible("JHN", 16, 2), bible("ROM", 16, 3))))
            .containsExactly("JHN 15:1", "JHN 16:2", "ROM 16:3");
    }

    @Test
    void aSingleVerseHasNoEndVerse() {
        final CommentRefRuns.Run run = CommentRefRuns.of(List.of(bible("ACT", 19, 11))).get(0);
        assertThat(run.endVerse()).isZero();
        assertThat(run.label()).isEqualTo("ACT 19:11");
    }

    @Test
    void aRepeatedVerseIsFoldedIn() {
        assertThat(labels(List.of(bible("EPH", 6, 10), bible("EPH", 6, 10), bible("EPH", 6, 11))))
            .containsExactly("EPH 6:10-11");
    }

    @Test
    void aChapterOnlyReferenceStandsAlone() {
        assertThat(labels(List.of(bible("DAN", 9, 0), bible("DAN", 9, 1))))
            .containsExactly("DAN 9:0", "DAN 9:1");
    }

    @Test
    void quranVersesMergeWithinASurahButNotWithTheBible() {
        assertThat(labels(List.of(new Ref(true, "2", 2, 255), new Ref(true, "2", 2, 256),
                                  bible("2", 2, 257))))
            .containsExactly("Q 2:255-256", "2 2:257");
    }

    @Test
    void nothingGivesNoRuns() {
        assertThat(CommentRefRuns.of(null)).isEmpty();
        assertThat(CommentRefRuns.of(List.of())).isEmpty();
    }
}

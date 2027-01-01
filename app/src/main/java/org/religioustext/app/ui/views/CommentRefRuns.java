// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Christa Claw
package org.religioustext.app.ui.views;

import java.util.ArrayList;
import java.util.List;

import org.religioustext.app.service.CommentQueryService.VerseComment;

/**
 * Groups a comment's cited verses into runs of consecutive verses, so that
 * {@code MAT 3:1}, {@code MAT 3:2} and {@code MAT 3:3} become one passage,
 * {@code MAT 3:1-3}, opened in one column rather than three.
 *
 * <p>Only neighbours in the comment's own order are merged: a run grows while the
 * next reference is the same book (or surah) and chapter and its verse is the
 * previous one plus one. A repeat of the same verse is folded into the run. A
 * chapter-only reference ({@code verse == 0}) always stands alone.
 *
 * @author Christa Claw
 * @version 1.3.16-SNAPSHOT
 * @since 1.3.16
 */
final class CommentRefRuns {

    /**
     * One passage: {@code start} through {@code endVerse} in the same chapter.
     *
     * @param start    the first verse of the run
     * @param endVerse the last verse, or {@code 0} when the run is a single verse
     */
    record Run(VerseComment.Ref start, int endVerse) {

        /** @return {@code true} when the run covers more than one verse */
        boolean isRange() {
            return endVerse > start.verse();
        }

        /**
         * The short label the comment card shows, e.g. {@code MAT 3:1-3} or
         * {@code Q 2:255}.
         *
         * @return the label, with {@code -endVerse} only for a range
         */
        String label() {
            final String head = start.quran()
                ? "Q " + start.bookCode() + ":" + start.verse()
                : start.bookCode() + " " + start.chapter() + ":" + start.verse();
            return isRange() ? head + "-" + endVerse : head;
        }
    }

    private CommentRefRuns() {
    }

    /**
     * Groups {@code aRefList} into runs of consecutive verses.
     *
     * @param aRefList a comment's references in the order it cites them; may be {@code null}
     * @return the runs in the same order; empty for a {@code null} or empty list
     */
    static List<Run> of(final List<VerseComment.Ref> aRefList) {
        final List<Run> runs = new ArrayList<>();
        if (aRefList == null) return runs;
        VerseComment.Ref start = null;
        int end = 0;
        for (final VerseComment.Ref r : aRefList) {
            if (r == null) continue;
            if (start != null && continues(start, end, r)) {
                end = Math.max(end, r.verse());
                continue;
            }
            if (start != null) runs.add(new Run(start, end > start.verse() ? end : 0));
            start = r;
            end = r.verse();
        }
        if (start != null) runs.add(new Run(start, end > start.verse() ? end : 0));
        return runs;
    }

    /** Whether {@code aNext} extends the run {@code aStart..anEnd} by one verse, or repeats its last verse. */
    private static boolean continues(final VerseComment.Ref aStart, final int anEnd,
                                     final VerseComment.Ref aNext) {
        return aStart.verse() > 0 && aNext.verse() > 0
            && aStart.quran() == aNext.quran()
            && aStart.bookCode() != null && aStart.bookCode().equals(aNext.bookCode())
            && aStart.chapter() == aNext.chapter()
            && (aNext.verse() == anEnd + 1 || aNext.verse() == anEnd);
    }
}

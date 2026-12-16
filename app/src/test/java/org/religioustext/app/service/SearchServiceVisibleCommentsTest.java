// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Christa Claw
package org.religioustext.app.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.religioustext.app.service.SearchService.CommentHit;

/**
 * {@link SearchService#keepVisible}: a comment the index still holds but the database no
 * longer shows publicly stays out of search.
 *
 * @author Christa Claw
 * @version 1.3.3-SNAPSHOT
 * @since 1.3.3
 */
class SearchServiceVisibleCommentsTest {

    private static CommentHit hit(final String anId) {
        return new CommentHit(anId, "text " + anId, "text " + anId, "user", List.of());
    }

    @Test
    void keepsOnlyCommentsStillPublicInTheirOrder() {
        final List<CommentHit> hits = List.of(hit("a"), hit("gone"), hit("b"));
        assertThat(SearchService.keepVisible(hits, Set.of("b", "a")))
            .extracting(CommentHit::id).containsExactly("a", "b");
    }

    @Test
    void showsNoCommentsWhenNoneAreKnownToBePublic() {
        assertThat(SearchService.keepVisible(List.of(hit("a")), Set.of())).isEmpty();
    }
}

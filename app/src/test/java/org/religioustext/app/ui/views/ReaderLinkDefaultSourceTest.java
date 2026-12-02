// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Christa Claw
package org.religioustext.app.ui.views;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A link may leave out {@code cK.src}: the column then opens in the reader's own default
 * edition for the reference's scripture. Topic pages rely on this, linking
 * {@code /reader?c1.ref=JHN.1.1} so each reader sees their own Bible.
 */
class ReaderLinkDefaultSourceTest {

    private static ReaderLink.ColSpec only(final Map<String, String> aQuery) {
        return ReaderLink.parse(aQuery).cols.get(0);
    }

    @Test
    void srcLessBibleRefIsKeptForTheReaderToFill() {
        final ReaderLink.ColSpec c = only(Map.of("c1.ref", "JHN.1.1"));
        assertThat(c.src).isNull();
        assertThat(c.ref.format()).isEqualTo("JHN.1.1");
    }

    @Test
    void bibleRefFallsBackToTheDefaultBible() {
        final ReaderLink.ColSpec c = only(Map.of("c1.ref", "JHN.1.1"));
        assertThat(ReaderLink.fallbackToken(c.ref, "kr3338")).isEqualTo("kr3338");
    }

    @Test
    void quranRefFallsBackToTheQuranNotTheBible() {
        final ReaderLink.ColSpec c = only(Map.of("c1.ref", "Q.2.255"));
        assertThat(ReaderLink.fallbackToken(c.ref, "niv")).isEqualTo(ReaderLink.QURAN_BASE);
    }

    @Test
    void noRefAtAllFallsBackToTheDefaultBible() {
        assertThat(ReaderLink.fallbackToken(null, "niv")).isEqualTo("niv");
    }

    @Test
    void srcLessQuranColumnShowsItsTranslation() {
        final ReaderLink.ColSpec c = only(Map.of("c1.ref", "Q.2.255"));
        assertThat(ReaderLink.companionFor(c, false)).isEqualTo(1);
    }

    @Test
    void namedQuranColumnKeepsTheLinksOwnChoice() {
        final ReaderLink.ColSpec c = only(Map.of("c1.src", "q-ar", "c1.ref", "Q.2.255"));
        assertThat(ReaderLink.companionFor(c, true)).isZero();
    }

    @Test
    void srcLessBibleColumnOpensNoRungsUnlessAsked() {
        assertThat(ReaderLink.companionFor(only(Map.of("c1.ref", "JHN.1.1")), false)).isZero();
        assertThat(ReaderLink.companionFor(only(Map.of("c1.ref", "JHN.1.1", "c1.companion", "2")), false))
            .isEqualTo(2);
    }

    @Test
    void unknownTokenIsTreatedLikeNoToken() {
        // The reader passes named=false when the token resolves to nothing.
        final ReaderLink.ColSpec c = only(Map.of("c1.src", "nosuch", "c1.ref", "Q.1.1"));
        assertThat(ReaderLink.fallbackToken(c.ref, "niv")).isEqualTo(ReaderLink.QURAN_BASE);
        assertThat(ReaderLink.companionFor(c, false)).isEqualTo(1);
    }
}

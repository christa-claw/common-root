// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Christa Claw
package org.religioustext.app.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

/** The removed-editions record: its format, its lookups, and that it withdraws what it lists. */
class RemovedEditionsTest {

    private static final RemovedEditions TWO = RemovedEditions.parse(List.of(
        "# a comment", "",
        "Q-WARSH\tquran-ar-kfgqpc-warsh\tQur'an — Warsh\t2026-12-31\tkfgqpc",
        "X-ONE\tx-one\tX One\t2027-01-02\tother"));

    @Test
    void readsTheColumnsAndSkipsComments() {
        assertThat(TWO.all()).hasSize(2);
        final RemovedEditions.Removed w = TWO.all().get(0);
        assertThat(w.abbr()).isEqualTo("Q-WARSH");
        assertThat(w.id()).isEqualTo("quran-ar-kfgqpc-warsh");
        assertThat(w.name()).isEqualTo("Qur'an — Warsh");
        assertThat(w.removed()).isEqualTo(LocalDate.of(2026, 12, 31));
        assertThat(w.reasonKey()).isEqualTo("removed.reason.kfgqpc");
    }

    @Test
    void findsByReaderTokenInAnyCase() {
        assertThat(TWO.byAbbreviation("q-warsh")).map(RemovedEditions.Removed::id).contains("quran-ar-kfgqpc-warsh");
        assertThat(TWO.byAbbreviation(" Q-WARSH ")).isPresent();
        assertThat(TWO.byAbbreviation("q-hafs")).isEmpty();
        assertThat(TWO.byAbbreviation(null)).isEmpty();
        assertThat(TWO.isRemoved("x-one")).isTrue();
        assertThat(TWO.isRemoved("kjv")).isFalse();
    }

    @Test
    void refusesABrokenLine() {
        assertThatThrownBy(() -> RemovedEditions.parse(List.of("A\tb\tc\t2026-12-31")))
            .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("line 1");
        assertThatThrownBy(() -> RemovedEditions.parse(List.of("A\tb\tc\t31.12.2026\tr")))
            .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("bad date");
        assertThatThrownBy(() -> RemovedEditions.parse(List.of("A\tb\tc\t2026-12-31\tr", "a\td\te\t2026-12-31\tr")))
            .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("twice");
    }

    @Test
    void theShippedListHasTheEightRiwayat() {
        final RemovedEditions shipped = RemovedEditions.shared();
        assertThat(shipped.all()).hasSize(8)
            .allSatisfy(r -> assertThat(r.id()).startsWith("quran-ar-kfgqpc-"))
            .allSatisfy(r -> assertThat(r.reason()).isEqualTo("kfgqpc"));
        assertThat(shipped.byAbbreviation("q-warsh")).isPresent();
    }

    @Test
    void aRemovedEditionIsWithdrawnWhateverTheVariableSays() {
        final CorpusWithdrawal w = new CorpusWithdrawal("", TWO);
        assertThat(w.isWithdrawn("x-one")).isTrue();
        assertThat(w.isWithdrawn("quran-ar-kfgqpc-warsh")).isTrue();
        assertThat(w.isWithdrawn("kjv")).isFalse();
        assertThat(w.searchFilter()).contains("\"x-one\"");
        assertThat(new CorpusWithdrawal("").isWithdrawn("quran-ar-kfgqpc-soosi")).isTrue();
    }
}

// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Christa Claw
package org.religioustext.app.canon;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Pins the claims the chips make. Each case is a fact someone could dispute,
 *  which is exactly why it is asserted here rather than left to the table. */
final class CanonRegistryTest {

    private static Optional<CanonStatus> status(final String aType, final String aCode,
                                                final Tradition aTradition) {
        return CanonRegistry.forBook(aType, aCode).stream()
            .filter(e -> e.tradition() == aTradition)
            .map(CanonRegistry.Entry::status).findFirst();
    }

    @Test
    @DisplayName("1 Enoch is canonical in Ethiopia and for Beta Israel, excluded in the West")
    void enochSplits() {
        assertEquals(Optional.of(CanonStatus.CANONICAL),
                     status("enoch", "ENO1", Tradition.ETHIOPIAN_TEWAHEDO));
        assertEquals(Optional.of(CanonStatus.CANONICAL),
                     status("enoch", "ENO1", Tradition.BETA_ISRAEL));
        assertEquals(Optional.of(CanonStatus.EXCLUDED),
                     status("enoch", "ENO1", Tradition.PROTESTANT));
    }

    @Test
    @DisplayName("Tobit is where the Christian branches part company")
    void deuterocanonSplits() {
        assertEquals(Optional.of(CanonStatus.EXCLUDED),
                     status("bible", "TOB", Tradition.PROTESTANT));
        assertEquals(Optional.of(CanonStatus.DEUTEROCANONICAL),
                     status("bible", "TOB", Tradition.CATHOLIC));
        assertEquals(Optional.of(CanonStatus.CANONICAL),
                     status("bible", "TOB", Tradition.ETHIOPIAN_TEWAHEDO));
    }

    @Test
    @DisplayName("Islam confirms the three books it names, and is silent on the rest")
    void islamOnlyWhereTheQuranNamesIt() {
        assertEquals(Optional.of(CanonStatus.CONFIRMED),
                     status("bible", "GEN", Tradition.SUNNI));   // Tawrat
        assertEquals(Optional.of(CanonStatus.CONFIRMED),
                     status("bible", "PSA", Tradition.SHIA));    // Zabur
        assertEquals(Optional.of(CanonStatus.CONFIRMED),
                     status("bible", "MAT", Tradition.IBADI));   // Injil
        // Romans is not a named prior revelation; no claim is made either way.
        assertEquals(Optional.empty(), status("bible", "ROM", Tradition.SUNNI));
    }

    private static List<String> markKeys(final String aType, final String aCode) {
        return CanonRegistry.marksFor(aType, aCode).stream()
            .map(CanonRegistry.Mark::markKey).toList();
    }

    @Test
    @DisplayName("A family that agrees gets one mark")
    void familiesCollapseWhenTheyAgree() {
        // Genesis: all of Judaism, all of Christianity, all of Islam agree.
        assertEquals(List.of("canon.family.judaism.short",
                             "canon.family.christianity.short",
                             "canon.family.islam.short"),
                     markKeys("bible", "GEN"));
        // The Qur'an: Sunni, Shia and Ibadi receive the same text.
        assertEquals(List.of("canon.family.islam.short"), markKeys("quran", "2"));
    }

    @Test
    @DisplayName("A family that disagrees comes apart")
    void familiesExpandOnDisagreement() {
        // Tobit is the disagreement, so Christianity must not speak as one.
        assertEquals(5, markKeys("bible", "TOB").size());
        assertTrue(markKeys("bible", "TOB").stream().noneMatch(k -> k.startsWith("canon.family")));
        // Revelation: received in the West, contested in the East.
        assertTrue(markKeys("bible", "REV").stream().noneMatch(k -> k.startsWith("canon.family")));
    }

    @Test
    @DisplayName("An unrecorded member blocks the collapse rather than being spoken for")
    void silenceIsNotAgreement() {
        // Beta Israel has no Tobit row, so "Judaism" must not answer for it.
        assertTrue(markKeys("bible", "TOB").contains("canon.tradition.jewish.short"));
        assertFalse(markKeys("bible", "TOB").contains("canon.family.judaism.short"));
    }

    @Test
    @DisplayName("No mark ever covers two different statuses")
    void aMarkNeverHidesADisagreement() {
        for (final String code : List.of("GEN", "PSA", "MAT", "ROM", "REV", "2PE",
                                        "TOB", "SIR", "1MA")) {
            for (final CanonRegistry.Mark m : CanonRegistry.marksFor("bible", code)) {
                assertEquals(1, m.behind().stream().map(CanonRegistry.Entry::status)
                                 .distinct().count(),
                             code + " / " + m.markKey() + " covers more than one status");
            }
        }
    }

    @Test
    @DisplayName("Revelation and the Peshitta omissions are disputed, not plainly canonical")
    void disputedBooks() {
        assertEquals(Optional.of(CanonStatus.DISPUTED),
                     status("bible", "REV", Tradition.EASTERN_ORTHODOX));
        assertEquals(Optional.of(CanonStatus.DISPUTED),
                     status("bible", "2PE", Tradition.ORIENTAL_ORTHODOX));
    }

    @Test
    @DisplayName("A commentary on Genesis is not Genesis")
    void commentariesGetNoChips() {
        assertTrue(CanonRegistry.forBook("commentary", "GEN").isEmpty());
        assertTrue(CanonRegistry.forBook("lexicon", "GEN").isEmpty());
    }

    @Test
    @DisplayName("An unmapped book shows nothing rather than guessing")
    void unknownBookIsSilent() {
        assertTrue(CanonRegistry.forBook("bible", "ZZZ").isEmpty());
        assertTrue(CanonRegistry.forBook(null, null).isEmpty());
    }

    @Test
    @DisplayName("Every cell cites an authority")
    void everyCellIsSourced() {
        for (final String code : List.of("GEN", "PSA", "MAT", "ROM", "REV", "JUD",
                                        "2PE", "TOB", "SIR", "1MA")) {
            for (final CanonRegistry.Entry e : CanonRegistry.forBook("bible", code)) {
                assertFalse(e.source() == null || e.source().isBlank(),
                            code + " / " + e.tradition() + " has no source");
            }
        }
    }
}

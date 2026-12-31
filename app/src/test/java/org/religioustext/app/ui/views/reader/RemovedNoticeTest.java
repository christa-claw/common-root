// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Christa Claw
package org.religioustext.app.ui.views.reader;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import org.junit.jupiter.api.Test;
import org.religioustext.app.service.RemovedEditions;

/** Which of a link's unknown tokens get the removal note, and how its date reads. */
class RemovedNoticeTest {

    private static final RemovedEditions LIST = RemovedEditions.parse(List.of(
        "Q-WARSH\tquran-ar-kfgqpc-warsh\tWarsh\t2026-12-31\tkfgqpc",
        "Q-HAFS\tquran-ar-kfgqpc-hafs\tHafs\t2026-12-31\tkfgqpc"));

    @Test
    void onlyRemovedEditionsOnceEachInLinkOrder() {
        assertThat(RemovedNotice.named(List.of("q-warsh", "typo", "Q-HAFS", "q-warsh"), LIST))
            .extracting(RemovedEditions.Removed::abbr).containsExactly("Q-WARSH", "Q-HAFS");
        assertThat(RemovedNotice.named(List.of("typo"), LIST)).isEmpty();
        assertThat(RemovedNotice.named(List.of(), LIST)).isEmpty();
    }

    @Test
    void everyLanguageFormatsTheSentencesWhole() {
        for (final String lang : List.of("en", "ar", "de", "es", "fi", "fr", "he", "hi", "it", "ja", "ru", "sv", "tr", "zh")) {
            final Locale l = Locale.forLanguageTag(lang);
            final java.util.ResourceBundle b = java.util.ResourceBundle.getBundle("i18n.translations", l);
            final String notice = new java.text.MessageFormat(b.getString("removed.notice"), l)
                .format(new Object[] {"NAME", "DATE", b.getString("removed.reason.kfgqpc")});
            assertThat(notice).as(lang).contains("NAME", "DATE", "Common Root?").doesNotContain("{");
            final String when = new java.text.MessageFormat(b.getString("texts.removed.when"), l)
                .format(new Object[] {"DATE", "WHY"});
            assertThat(when).as(lang).contains("DATE", "WHY").doesNotContain("{");
        }
    }

    @Test
    void theDateIsWrittenOutInTheReadersLanguage() {
        final LocalDate d = LocalDate.of(2026, 12, 31);
        assertThat(RemovedNotice.date(d, Locale.ENGLISH)).contains("December").contains("2026");
        assertThat(RemovedNotice.date(d, Locale.forLanguageTag("fi"))).contains("joulukuuta");
    }
}

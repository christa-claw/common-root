// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Christa Claw
package org.religioustext.app.ui.views;

import org.junit.jupiter.api.Test;

import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AboutCardsTest {

    @Test
    void aNativeScriptNameKeepsItsLatinGloss() {
        assertEquals("Freedom Bible", AboutCards.displayName("フリーダム・バイブル (Freedom Bible)", "JFB"));
        assertEquals("Synodal", AboutCards.displayName("Synodal", "SYN"));
        assertEquals("和合本", AboutCards.displayName("和合本", "CUV"));
        assertEquals("ZZZ", AboutCards.displayName("", "ZZZ"));
    }

    @Test
    void languageKeysCoverTheBundlesAndFallBackToTheCode() {
        assertEquals("greek", AboutCards.languageKey("grc"));
        assertEquals("chinese", AboutCards.languageKey("zh-Hant"));
        assertEquals("iso:ja", AboutCards.languageKey("ja"));
        assertEquals("iso:und", AboutCards.languageKey(""));
    }

    @Test
    void anUnbundledLanguageIsNamedByTheJdk() {
        assertEquals("Japanese", AboutCards.languageName("iso:ja", Locale.ENGLISH, (k, l) -> k));
        assertEquals("Arabic", AboutCards.languageName("arabic", Locale.ENGLISH, (k, l) -> "Arabic"));
    }
}

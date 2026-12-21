// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Christa Claw
package org.religioustext.app.ui.views;

import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The {@code /terms} page in every language the site speaks: each section of
 * {@link TermsView#SECTIONS} has a heading and a text, and the sign-up form's line about
 * the terms is there too.
 *
 * @author Christa Claw
 * @version 1.3.6-SNAPSHOT
 * @since 1.3.6
 */
class TermsStringsTest {

    private static final List<String> LANGS = List.of(
        "", "ar", "de", "es", "fi", "fr", "he", "hi", "it", "ja", "ru", "sv", "tr", "zh");

    private static Properties bundle(final String aLang) throws Exception {
        final String name = "/i18n/translations" + (aLang.isEmpty() ? "" : "_" + aLang) + ".properties";
        try (InputStream in = TermsStringsTest.class.getResourceAsStream(name)) {
            final Properties p = new Properties();
            p.load(new InputStreamReader(in, StandardCharsets.UTF_8));
            return p;
        }
    }

    @Test
    void everyLanguageHasEveryStringOfThePage() throws Exception {
        for (final String lang : LANGS) {
            final Properties p = bundle(lang);
            for (final String key : List.of("terms.title", "terms.lead", "terms.updated",
                                             "terms.link", "register.terms")) {
                assertThat(p.getProperty(key)).as("%s in '%s'", key, lang).isNotBlank();
            }
            for (final String s : TermsView.SECTIONS) {
                assertThat(p.getProperty("terms." + s + ".h")).as("%s heading in '%s'", s, lang).isNotBlank();
                assertThat(p.getProperty("terms." + s + ".p")).as("%s text in '%s'", s, lang).isNotBlank();
            }
        }
    }

    @Test
    void everyLanguageGivesTheSameAgeAndAddress() throws Exception {
        for (final String lang : LANGS) {
            final Properties p = bundle(lang);
            assertThat(p.getProperty("terms.account.p")).as(lang).contains("16");
            assertThat(p.getProperty("terms.contact.p")).as(lang).contains("info@common-root.org");
        }
    }
}

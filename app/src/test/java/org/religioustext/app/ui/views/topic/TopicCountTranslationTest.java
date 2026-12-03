// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Christa Claw
package org.religioustext.app.ui.views.topic;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.text.MessageFormat;
import java.text.NumberFormat;
import java.util.Locale;
import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Every locale's {@code topics.count}, the topic count on a religion's tile, is a
 * choice pattern that formats for no topics, one, and many, in the locale's own digits.
 *
 * @author Christa Claw
 * @version 1.2.3-SNAPSHOT
 * @since 1.2.3
 */
class TopicCountTranslationTest {

    @ParameterizedTest
    @ValueSource(strings = {"", "_ar", "_de", "_es", "_fi", "_fr", "_he", "_hi", "_it", "_ja", "_ru", "_sv", "_tr", "_zh"})
    void countFormatsForEveryNumber(final String aSuffix) throws IOException {
        final Properties props = new Properties();
        try (InputStream in = getClass().getResourceAsStream("/i18n/translations" + aSuffix + ".properties")) {
            assertThat(in).as("bundle %s", aSuffix).isNotNull();
            props.load(new InputStreamReader(in, StandardCharsets.UTF_8));
        }
        final String pattern = props.getProperty("topics.count");
        assertThat(pattern).as("topics.count in %s", aSuffix).isNotBlank();
        final Locale locale = aSuffix.isEmpty() ? Locale.ENGLISH : Locale.forLanguageTag(aSuffix.substring(1));
        final String none = new MessageFormat(pattern, locale).format(new Object[] {0});
        assertThat(none).doesNotContain("{").doesNotContain("0");
        for (final int n : new int[] {1, 2, 3, 11, 25}) {
            final String text = new MessageFormat(pattern, locale).format(new Object[] {n});
            assertThat(text).as("%s for %d", aSuffix, n).isNotBlank().doesNotContain("{");
            // in the locale's own digits: Arabic writes 3 as ٣
            if (n > 2) assertThat(text).as("%s for %d", aSuffix, n).contains(NumberFormat.getIntegerInstance(locale).format(n));
        }
    }
}

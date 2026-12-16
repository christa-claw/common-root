// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Christa Claw
package org.religioustext.app.api;

import org.junit.jupiter.api.Test;
import org.religioustext.app.i18n.LocaleUtil;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The phone app's guide, {@link ApiGuideController}: the home page's texts, in every
 * language the site has.
 *
 * @author Christa Claw
 * @version 1.3.4-SNAPSHOT
 * @since 1.3.4
 */
class ApiGuideControllerTest {

    private static Properties bundle(final Locale aLocale) throws IOException {
        final String name = LocaleUtil.EN.equals(aLocale)
            ? "i18n/translations.properties"
            : "i18n/translations_" + aLocale.getLanguage() + ".properties";
        final Properties p = new Properties();
        try (InputStream in = ApiGuideControllerTest.class.getClassLoader().getResourceAsStream(name)) {
            assertThat(in).as(name).isNotNull();
            p.load(new InputStreamReader(in, StandardCharsets.UTF_8));
        }
        return p;
    }

    @Test
    void everyLanguageHasEveryTextTheGuideReads() throws IOException {
        for (final Locale locale : LocaleUtil.LOCALES) {
            final Properties p = bundle(locale);
            for (final String key : ApiGuideController.keys()) {
                assertThat(p.getProperty(key)).as(locale + " " + key).isNotBlank();
            }
        }
    }

    @Test
    void theGuideFollowsTheHomePageOrder() {
        final Map<String, Object> guide = ApiGuideController.guide(key -> key);
        assertThat(guide.get("title")).isEqualTo("about.footer.aboutHelp");
        @SuppressWarnings("unchecked")
        final List<Map<String, Object>> sections = (List<Map<String, Object>>) guide.get("sections");
        assertThat(sections).extracting(s -> s.get("id"))
            .containsExactly("intro", "modes", "orders", "problems", "quran", "account", "about", "support");
    }

    @Test
    void actionsNameTheAppsModesOrdersAndPassages() {
        for (final ApiGuideController.Section s : ApiGuideController.SECTIONS) {
            for (final ApiGuideController.Item i : s.items()) {
                if (i.action() == null) continue;
                switch (i.action().kind()) {
                    case "mode" -> assertThat(i.action().value())
                        .isIn("original", "continuous", "chapters", "verses", "titles");
                    case "order" -> assertThat(i.action().value()).isIn("canon", "chrono", "tanakh", "writing");
                    case "passage" -> assertThat(i.action().value())
                        .matches("[1-3]?[A-Z]{2,3}\\.\\d+\\.\\d+-(\\d+\\.)?\\d+");
                    default -> throw new AssertionError("unknown action " + i.action().kind());
                }
            }
        }
    }

    @Test
    void leavesOutWhatOnlyTheWebsiteHas() {
        assertThat(ApiGuideController.keys())
            .noneMatch(k -> k.startsWith("about.howto."))
            .doesNotContain("about.modes.intro", "about.orders.intro",
                "about.quran.orders.p2", "about.quran.original.p2", "about.quran.callout.p1");
    }
}

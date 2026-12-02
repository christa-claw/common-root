// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Christa Claw
package org.religioustext.app.ui.views.reader;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;

/**
 * Which Bible edition(s) each commentary is written against, from
 * {@code commentary-editions.properties} on the classpath: commentary
 * abbreviation -> edition abbreviations. Loaded once; a missing or unreadable
 * file yields an empty map, which simply hides the reader's Commentary button.
 */
public final class CommentaryEditions {

    private static final String RESOURCE = "/commentary-editions.properties";
    private static final Map<String, List<String>> MAP = load();

    private CommentaryEditions() { }

    /** Commentary abbreviation -> edition abbreviations; never null, unmodifiable. */
    public static Map<String, List<String>> map() { return MAP; }

    static Map<String, List<String>> parse(final Properties theProps) {
        final Map<String, List<String>> out = new LinkedHashMap<>();
        for (final String key : theProps.stringPropertyNames()) {
            final List<String> eds = Arrays.stream(theProps.getProperty(key, "").split(","))
                .map(String::trim).filter(s -> !s.isEmpty()).toList();
            if (!key.isBlank() && !eds.isEmpty()) out.put(key.trim(), eds);
        }
        return Collections.unmodifiableMap(out);
    }

    private static Map<String, List<String>> load() {
        final Properties p = new Properties();
        try (InputStream in = CommentaryEditions.class.getResourceAsStream(RESOURCE)) {
            if (in == null) return Map.of();
            p.load(new InputStreamReader(in, StandardCharsets.UTF_8));
        } catch (final IOException e) {
            return Map.of();
        }
        return parse(p);
    }
}

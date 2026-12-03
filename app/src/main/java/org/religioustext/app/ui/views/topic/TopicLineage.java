// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Christa Claw
package org.religioustext.app.ui.views.topic;

import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Each religion's line from Abraham to its present forms, shown at the top of its
 * group page ({@code /topics/judaism}). Read once from {@code classpath:topics/lineage/<religion>.md},
 * packed from {@code docs/topics/lineage/}: a review preamble, a {@code ---} line, then the
 * Markdown the page shows, in the subset {@link TopicMarkdown} reads.
 *
 * @author Christa Claw
 * @version 1.2.3-SNAPSHOT
 * @since 1.2.3
 */
public final class TopicLineage {

    private final Map<String, String> bodies;

    /** @return the lineages, loaded on first use */
    public static TopicLineage shared() {
        return Holder.INSTANCE;
    }

    private TopicLineage() {
        final Map<String, String> found = new LinkedHashMap<>();
        try {
            for (final Resource r : new PathMatchingResourcePatternResolver()
                    .getResources("classpath*:topics/lineage/*.md")) {
                final String name = r.getFilename();
                if (name == null) continue;
                found.put(name.substring(0, name.length() - 3),
                    body(new String(r.getInputStream().readAllBytes(), StandardCharsets.UTF_8)));
            }
        } catch (final IOException e) {
            throw new UncheckedIOException(e);
        }
        this.bodies = Map.copyOf(found);
    }

    /**
     * @param aReligion a religion, as in {@link TopicCatalog#RELIGIONS}
     * @return its lineage as Markdown, if it has one
     */
    public Optional<String> of(final String aReligion) {
        return Optional.ofNullable(bodies.get(aReligion));
    }

    /**
     * @param aFile a lineage file's text
     * @return what follows its first {@code ---} line, or all of it when there is none
     */
    static String body(final String aFile) {
        final String text = aFile.replace("\r\n", "\n");
        final int rule = text.indexOf("\n---\n");
        return (rule < 0 ? text : text.substring(rule + 5)).strip();
    }

    private static final class Holder {
        private static final TopicLineage INSTANCE = new TopicLineage();
    }
}

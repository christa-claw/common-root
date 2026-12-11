// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Christa Claw
package org.religioustext.app.ui.views.topic;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Pins the layout of the drafts: {@code docs/topics/<group>/<slug>.md}, one folder for
 * each URL group of {@code /topics/<group>/<slug>}. A draft lives in the folder of its
 * home religion ({@code across} for a topic across traditions), so the sources read as
 * the site does; and none is left loose in {@code docs/topics/}, where the app pom would
 * not pack it and the page would silently go missing.
 *
 * @author Christa Claw
 * @version 1.2.7-SNAPSHOT
 * @since 1.2.7
 */
class TopicFolderTest {

    /** The drafts folder, from the app module's working directory. */
    private static final Path DRAFTS = Path.of("..", "docs", "topics");

    /** Files in {@link #DRAFTS} that are not pages: the reviewer's running notes. */
    private static final List<String> NOT_PAGES = List.of("review_notes.md");

    @Test
    void everyDraftLivesInTheFolderOfItsHomeReligion() {
        final List<String> misfiled = new ArrayList<>();
        final Map<String, List<TopicCatalog.Topic>> drafts = TopicCatalog.drafts();
        drafts.forEach((folder, topics) -> topics.forEach(t -> {
            if (!TopicPaths.group(t.religion()).equals(folder)) {
                misfiled.add(folder + "/" + t.slug() + " (religion " + t.religion() + ")");
            }
        }));
        assertThat(drafts.values().stream().mapToInt(List::size).sum())
            .isEqualTo(TopicCatalog.shared().all().size()).isPositive();
        assertThat(misfiled).isEmpty();
    }

    @Test
    void noDraftIsLeftLooseInTheTopicsFolder() throws IOException {
        try (Stream<Path> loose = Files.list(DRAFTS)) {
            assertThat(loose.filter(p -> p.toString().endsWith(".md"))
                .filter(p -> !NOT_PAGES.contains(p.getFileName().toString()))).isEmpty();
        }
    }

    @Test
    void everyFolderOnDiskIsAGroupOrIsNotPages() throws IOException {
        final List<String> known = new ArrayList<>(TopicCatalog.folders());
        known.addAll(List.of("lineage", "i18n"));
        try (Stream<Path> dirs = Files.list(DRAFTS)) {
            assertThat(dirs.filter(Files::isDirectory).map(p -> p.getFileName().toString()))
                .allMatch(known::contains);
        }
    }
}

// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Christa Claw
package org.religioustext.app.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

/**
 * Finds and reads the channel-argument ledger that {@link DataSeeder} seeds from.
 *
 * <p>The ledger is a directory, {@code transcripts/arguments/}, holding one JSON
 * array per channel ({@code apologia-studios.json}, …). It was a single
 * {@code transcripts/arguments.json} until 2026-12-25, when that file passed
 * GitHub's 100 MB per-file limit and the push was refused; the writer side is
 * {@code scripts/channels/ledger.py}. Reading concatenates the shards in file-name
 * order, so callers still see one flat list of entries.
 *
 * <p>The legacy single file is still accepted when no directory exists, so an
 * older checkout or image keeps seeding.
 *
 * <p>A relative transcripts dir is tried from the working directory AND from its
 * parent: {@code mvn spring-boot:run} uses the app module as the working
 * directory while the transcripts live at the repo root, one level up.
 *
 * @author Christa Claw
 * @version 1.3.8-SNAPSHOT
 * @since 1.3.8
 * @see DataSeeder
 */
final class ArgumentLedger {

    /** Name of the shard directory under the transcripts dir. */
    static final String DIR_NAME = "arguments";

    /** Name of the pre-2026-12-25 single-file ledger. */
    static final String LEGACY_FILE_NAME = "arguments.json";

    private final File location;

    private ArgumentLedger(final File aLocation) {
        this.location = aLocation;
    }

    /**
     * Locates the ledger under a transcripts dir.
     *
     * @param aTranscriptsDir the configured transcripts dir, absolute or relative
     * @return the ledger, or {@code null} when neither a shard directory with at
     *         least one {@code .json} file nor the legacy file exists
     */
    static ArgumentLedger locate(final String aTranscriptsDir) {
        final List<File> roots = new ArrayList<>();
        roots.add(new File(aTranscriptsDir));
        if (!new File(aTranscriptsDir).isAbsolute()) {
            roots.add(new File(".." + File.separator + aTranscriptsDir));
        }
        for (final File root : roots) {
            final File dir = new File(root, DIR_NAME);
            if (shards(dir).length > 0) return new ArgumentLedger(dir);
        }
        for (final File root : roots) {
            final File legacy = new File(root, LEGACY_FILE_NAME);
            if (legacy.isFile()) return new ArgumentLedger(legacy);
        }
        return null;
    }

    /**
     * Where the ledger was found: the shard directory or the legacy file.
     *
     * @return the ledger's location
     */
    File location() {
        return location;
    }

    /**
     * Reads every entry, shard by shard in file-name order.
     *
     * @param aMapper the Jackson mapper to parse with
     * @return all entries as one list
     * @throws IOException if any shard is missing or unparseable; a partial
     *         ledger must never seed, because the orphan sweep would delete the
     *         rows of every shard that failed to load
     */
    List<Map<String, Object>> read(final ObjectMapper aMapper) throws IOException {
        if (location.isFile()) {
            return aMapper.readValue(location, new TypeReference<>() {});
        }
        final List<Map<String, Object>> entries = new ArrayList<>();
        for (final File shard : shards(location)) {
            final List<Map<String, Object>> part = aMapper.readValue(shard, new TypeReference<>() {});
            entries.addAll(part);
        }
        return entries;
    }

    /** Sorted {@code .json} files in a directory (none if it does not exist). */
    private static File[] shards(final File aDir) {
        final File[] files = aDir.listFiles(
            (theDir, aName) -> aName.endsWith(".json") && !aName.startsWith("."));
        if (files == null) return new File[0];
        Arrays.sort(files);
        return files;
    }
}

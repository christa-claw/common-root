// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Christa Claw
package org.religioustext.app.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Pins how {@link ArgumentLedger} finds and reads the per-channel ledger.
 *
 * @author Christa Claw
 * @version 1.3.8-SNAPSHOT
 * @since 1.3.8
 */
class ArgumentLedgerTest {

    private final ObjectMapper mapper = new ObjectMapper();

    @TempDir
    Path tmp;

    @Test
    void readsAllShardsInFileNameOrder() throws IOException {
        final Path dir = Files.createDirectories(tmp.resolve("arguments"));
        Files.writeString(dir.resolve("b-channel.json"), "[{\"id\":\"b1\"}]");
        Files.writeString(dir.resolve("a-channel.json"), "[{\"id\":\"a1\"},{\"id\":\"a2\"}]");
        Files.writeString(dir.resolve("a-channel.json.tmp"), "not json");   // ignored

        final ArgumentLedger ledger = ArgumentLedger.locate(tmp.toString());
        final List<Map<String, Object>> entries = ledger.read(mapper);

        assertThat(ledger.location()).isEqualTo(dir.toFile());
        assertThat(entries).extracting(e -> e.get("id")).containsExactly("a1", "a2", "b1");
    }

    @Test
    void prefersShardDirectoryOverLegacyFile() throws IOException {
        final Path dir = Files.createDirectories(tmp.resolve("arguments"));
        Files.writeString(dir.resolve("x.json"), "[{\"id\":\"new\"}]");
        Files.writeString(tmp.resolve("arguments.json"), "[{\"id\":\"old\"}]");

        assertThat(ArgumentLedger.locate(tmp.toString()).read(mapper))
            .extracting(e -> e.get("id")).containsExactly("new");
    }

    @Test
    void fallsBackToLegacyFile() throws IOException {
        Files.writeString(tmp.resolve("arguments.json"), "[{\"id\":\"old\"}]");

        assertThat(ArgumentLedger.locate(tmp.toString()).read(mapper))
            .extracting(e -> e.get("id")).containsExactly("old");
    }

    @Test
    void emptyDirectoryWithoutLegacyFileIsNoLedger() throws IOException {
        Files.createDirectories(tmp.resolve("arguments"));

        assertThat(ArgumentLedger.locate(tmp.toString())).isNull();
    }

    @Test
    void oneBadShardFailsTheWholeRead() throws IOException {
        final Path dir = Files.createDirectories(tmp.resolve("arguments"));
        Files.writeString(dir.resolve("a.json"), "[{\"id\":\"a1\"}]");
        Files.writeString(dir.resolve("b.json"), "[{\"id\":");

        final ArgumentLedger ledger = ArgumentLedger.locate(tmp.toString());
        assertThatThrownBy(() -> ledger.read(mapper)).isInstanceOf(IOException.class);
    }
}

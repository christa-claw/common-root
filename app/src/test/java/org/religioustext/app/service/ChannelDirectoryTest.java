// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Christa Claw
package org.religioustext.app.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.religioustext.app.model.user.User;

/**
 * {@link ChannelDirectory}: {@code channels.properties} entries, and which YouTube addresses
 * belong to a channel account — by folder name, or by a shared outreach address.
 *
 * @author Christa Claw
 * @version 1.3.14-SNAPSHOT
 * @since 1.3.14
 */
class ChannelDirectoryTest {

    @TempDir Path dir;

    @Test
    void entriesAndAnAccountsChannels() throws Exception {
        final File f = dir.resolve("channels.properties").toFile();
        Files.writeString(f.toPath(), String.join("\n",
            "# comment",
            "one = https://www.youtube.com/@One",
            "one.folder = Channel One",
            "one.email = team@one.example.org",
            "two = https://www.youtube.com/@Two",
            "two.folder = Channel Two",
            "two.email = team@one.example.org",
            "three = https://www.youtube.com/@Three",
            "three.types = videos",
            "broken = not-a-url"));
        final List<ChannelDirectory.Entry> entries = ChannelDirectory.load(f);
        assertThat(entries).extracting(ChannelDirectory.Entry::key).containsExactlyInAnyOrder("one", "two", "three");

        final ChannelDirectory d = new ChannelDirectory() {
            @Override public List<Entry> entries() { return entries; }
        };
        final User org = new User();
        org.setDisplayName("Channel One");
        org.setEmail("TEAM@one.example.org");
        assertThat(d.channelUrls(org)).containsExactlyInAnyOrder(
            "https://www.youtube.com/@One", "https://www.youtube.com/@Two");

        final User unknown = new User();
        unknown.setDisplayName("Nobody");
        unknown.setEmail("nobody@channels.common-root.org");
        assertThat(d.channelUrls(unknown)).isEmpty();
        assertThat(d.channelUrls(null)).isEmpty();
    }

    @Test
    void placeholderAddresses() {
        assertThat(ChannelDirectory.isPlaceholder("x@channels.common-root.org")).isTrue();
        assertThat(ChannelDirectory.isPlaceholder("X@Channels.Common-Root.org")).isTrue();
        assertThat(ChannelDirectory.isPlaceholder(" ")).isTrue();
        assertThat(ChannelDirectory.isPlaceholder("contact@channel.example.org")).isFalse();
    }

    @Test
    void aMissingFileGivesNoEntries() {
        assertThat(ChannelDirectory.load(null)).isEmpty();
        assertThat(ChannelDirectory.load(dir.resolve("absent.properties").toFile())).isEmpty();
    }
}

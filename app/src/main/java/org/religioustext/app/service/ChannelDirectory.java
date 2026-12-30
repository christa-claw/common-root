// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Christa Claw
package org.religioustext.app.service;

import java.io.File;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import org.religioustext.app.model.user.User;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * The channels the corpus was ingested from, as {@code channels.properties} lists them: each
 * channel's YouTube address, the folder name its account carries, and its outreach address.
 *
 * <p>A channel account ({@link User#isSystem() system} user) belongs to one organisation, which
 * may run several channels (accounts are keyed on the outreach address, see
 * {@link DataSeeder}). {@link #channelUrls(User)} therefore returns every YouTube address whose
 * folder is the account's name or whose outreach address is the account's.
 *
 * @author Christa Claw
 * @version 1.3.14-SNAPSHOT
 * @since 1.3.14
 * @see ChannelClaimService
 */
@Component
public class ChannelDirectory {

    private static final Logger log = LoggerFactory.getLogger(ChannelDirectory.class);

    /** The domain of placeholder addresses given to channels with no known outreach address. */
    public static final String PLACEHOLDER_DOMAIN = "channels.common-root.org";

    /** One {@code channels.properties} entry. */
    public record Entry(String key, String url, String folder, String email) { }

    private volatile List<Entry> entries;

    /**
     * Every listed channel. Read once, on first use.
     *
     * @return the entries, in no particular order; empty if the file is missing
     */
    public List<Entry> entries() {
        List<Entry> e = entries;
        if (e == null) entries = e = load(locate());
        return e;
    }

    /**
     * The YouTube addresses of the channels a channel account owns.
     *
     * @param aChannelAccount the channel (system) account
     * @return its channels' addresses, without duplicates; empty if none is listed
     */
    public List<String> channelUrls(final User aChannelAccount) {
        if (aChannelAccount == null) return List.of();
        final String name  = aChannelAccount.getDisplayName();
        final String email = aChannelAccount.getEmail();
        final List<String> urls = new ArrayList<>();
        for (final Entry e : entries()) {
            final boolean byName  = name != null && name.equals(e.folder());
            final boolean byEmail = email != null && e.email() != null && email.equalsIgnoreCase(e.email());
            if ((byName || byEmail) && e.url() != null && !urls.contains(e.url())) urls.add(e.url());
        }
        return urls;
    }

    /**
     * Is this address a placeholder, which no mail reaches?
     *
     * @param anEmail an account's address
     * @return {@code true} for a blank address or one at {@value #PLACEHOLDER_DOMAIN}
     */
    public static boolean isPlaceholder(final String anEmail) {
        return anEmail == null || anEmail.isBlank()
            || anEmail.toLowerCase(Locale.ROOT).endsWith("@" + PLACEHOLDER_DOMAIN);
    }

    /**
     * Locate {@code channels.properties}: the working directory (prod: {@code /app}, baked in by
     * the Dockerfile) or its parent (dev: Maven runs in the app module, the file is at the repo root).
     *
     * @return the file, or {@code null} if neither place has it
     */
    static File locate() {
        final File direct = new File("channels.properties");
        if (direct.exists()) return direct;
        final File parent = new File("..", "channels.properties");
        return parent.exists() ? parent : null;
    }

    /**
     * Parse the file: a bare {@code key = url} line is a channel; {@code key.folder} and
     * {@code key.email} add its folder name and outreach address.
     *
     * @param aFile the file, or {@code null}
     * @return the entries; empty if the file is missing or unreadable
     */
    static List<Entry> load(final File aFile) {
        if (aFile == null) return List.of();
        final Properties props = new Properties();
        try (Reader r = Files.newBufferedReader(aFile.toPath(), StandardCharsets.UTF_8)) {
            props.load(r);
        } catch (final Exception ex) {
            log.warn("Could not read {}: {}", aFile, ex.getMessage());
            return List.of();
        }
        final List<Entry> out = new ArrayList<>();
        for (final String key : props.stringPropertyNames()) {
            if (key.contains(".")) continue;
            final String url = props.getProperty(key, "").strip();
            if (!url.startsWith("http")) continue;
            final String folder = strip(props.getProperty(key + ".folder"));
            final String email  = strip(props.getProperty(key + ".email"));
            out.add(new Entry(key, url, folder, email));
        }
        return List.copyOf(out);
    }

    private static String strip(final String aValue) {
        return aValue == null || aValue.isBlank() ? null : aValue.strip();
    }
}

// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Christa Claw
package org.religioustext.app.service;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * The editions that were public on the site and were then taken off it, read from
 * {@code removed-editions.tsv} on the classpath.
 *
 * <p>{@link CorpusWithdrawal} hides an edition; this class remembers that it existed, so a
 * copied link to it still gets an answer. The reader names the edition, the date and the
 * reason in a notice, {@code /edition/<ABBR>} shows the same instead of a 404, and
 * {@code /texts} lists every one under "Removed texts". Only the name readers saw is
 * kept: no text, no font, no description.
 *
 * <p>An edition hidden before it was ever published stays on {@code CORPUS_WITHDRAWN}
 * alone and never appears here, since naming it would announce it.
 *
 * <p>Pattern: Registry. One immutable list, loaded once, shared by the reader, the edition
 * page and the texts page.
 *
 * @author Christa Claw
 * @version 1.3.15-SNAPSHOT
 * @since 1.3.15
 * @see CorpusWithdrawal
 */
public final class RemovedEditions {

    /** The classpath resource the shared instance is read from. */
    static final String RESOURCE = "/removed-editions.tsv";

    /**
     * One removed edition.
     *
     * @param abbr    the abbreviation: the reader's token, case-insensitive, and the
     *                {@code /edition/} path
     * @param id      the edition id, the BaseX document name without {@code .xml}
     * @param name    the name readers saw in the catalogue
     * @param removed the day it came off the site
     * @param reason  the reason's key, {@code removed.reason.<reason>} in the bundles
     */
    public record Removed(String abbr, String id, String name, LocalDate removed, String reason) {

        /** @return the bundle key of the reason, e.g. {@code removed.reason.kfgqpc} */
        public String reasonKey() {
            return "removed.reason." + reason;
        }
    }

    private static final class Holder {
        private static final RemovedEditions SHARED = fromClasspath();
    }

    private final List<Removed> all;

    private RemovedEditions(final List<Removed> theRemoved) {
        this.all = List.copyOf(theRemoved);
    }

    /** @return the list shipped with the app */
    public static RemovedEditions shared() {
        return Holder.SHARED;
    }

    /** @return a list with nothing in it, for tests */
    public static RemovedEditions none() {
        return new RemovedEditions(List.of());
    }

    /**
     * Read the list from lines of the TSV format: blank lines and {@code #} comments are
     * skipped; every other line has five tab-separated columns.
     *
     * @param theLines the file's lines
     * @return the list, in file order
     * @throws IllegalArgumentException on a line without five columns, a bad date, or an
     *                                  abbreviation listed twice
     */
    public static RemovedEditions parse(final List<String> theLines) {
        final List<Removed> out = new ArrayList<>();
        int n = 0;
        for (final String line : theLines) {
            n++;
            if (line.isBlank() || line.stripLeading().startsWith("#")) continue;
            final String[] f = line.split("\t", -1);
            if (f.length != 5 || java.util.Arrays.stream(f).anyMatch(String::isBlank)) {
                throw new IllegalArgumentException("removed-editions line " + n + ": expected 5 tab-separated columns");
            }
            final LocalDate date;
            try {
                date = LocalDate.parse(f[3].strip());
            } catch (final DateTimeParseException ex) {
                throw new IllegalArgumentException("removed-editions line " + n + ": bad date " + f[3], ex);
            }
            final Removed r = new Removed(f[0].strip(), f[1].strip(), f[2].strip(), date, f[4].strip());
            if (out.stream().anyMatch(o -> o.abbr().equalsIgnoreCase(r.abbr()))) {
                throw new IllegalArgumentException("removed-editions line " + n + ": " + r.abbr() + " listed twice");
            }
            out.add(r);
        }
        return new RemovedEditions(out);
    }

    private static RemovedEditions fromClasspath() {
        try (InputStream in = RemovedEditions.class.getResourceAsStream(RESOURCE)) {
            if (in == null) return none();
            return parse(new String(in.readAllBytes(), StandardCharsets.UTF_8).lines().toList());
        } catch (final IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    /** @return every removed edition, in file order */
    public List<Removed> all() {
        return all;
    }

    /**
     * @param aToken a reader token or {@code /edition/} abbreviation, any case
     *               ({@code q-warsh}, {@code Q-WARSH})
     * @return the removed edition it names, if any
     */
    public Optional<Removed> byAbbreviation(final String aToken) {
        if (aToken == null || aToken.isBlank()) return Optional.empty();
        final String t = aToken.strip().toUpperCase(Locale.ROOT);
        return all.stream().filter(r -> r.abbr().toUpperCase(Locale.ROOT).equals(t)).findFirst();
    }

    /**
     * @param anId an edition id, e.g. {@code quran-ar-kfgqpc-warsh}
     * @return whether that edition is on the list
     */
    public boolean isRemoved(final String anId) {
        return anId != null && all.stream().anyMatch(r -> r.id().equals(anId));
    }
}

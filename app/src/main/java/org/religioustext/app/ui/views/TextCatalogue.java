// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Christa Claw
package org.religioustext.app.ui.views;

import org.religioustext.app.ui.views.reader.SourceRow;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Turns the corpus catalogue into the cards of the texts page ({@link TextsView}): one
 * card per WORK, in the section it belongs to.
 *
 * <p>Every text the catalogue lists gets a card. Most are one document each; two kinds
 * are several documents read as one work, and get one card between them:
 * <ul>
 *   <li>a hadith collection, stored as its Arabic matn and English translation
 *       ({@code BUK-AR}, {@code BUK-EN} → {@code BUK});</li>
 *   <li>a commentary with an English translation beside its Hebrew original
 *       ({@code RASHI-TOR-HE}, {@code RASHI-TOR-EN} → {@code RASHI-TOR}).</li>
 * </ul>
 * The work key is the shared info page's key too ({@link EditionInfo#pageKey}).
 *
 * <p>A hand-tuned line in {@code text-cards.properties} fixes a card's name, language
 * label or licence wording; anything not listed is derived from its catalogue row, so a
 * newly ingested text appears on its own. Withdrawn editions never reach this class: the
 * catalogue ({@code TextQueryService#listSources}) has already dropped them.
 *
 * <p>Pattern: Builder — assembles the grouped card model from three sources (catalogue,
 * hand-tuned overrides, commentary traditions); the view only renders it.
 *
 * @author Christa Claw
 * @version 1.2.8-SNAPSHOT
 * @since 1.2.8
 */
final class TextCatalogue {

    /** The page's sections, in page order. */
    enum Section {
        BIBLE, GLOSS, ETHIOPIC, QURAN, HADITH, LDS,
        COMMENTARY_JEWISH, COMMENTARY_CATHOLIC, COMMENTARY_ORTHODOX, COMMENTARY_PROTESTANT,
        COMMENTARY_OTHER;

        /** Whether this is one of the commentary sections. */
        boolean isCommentary() { return name().startsWith("COMMENTARY_"); }
    }

    /**
     * One card.
     *
     * @param abbr         the badge: the work key ({@code BUK}, {@code RASHI-TOR}) or the
     *                     edition's own abbreviation
     * @param name         the name shown
     * @param languageKeys {@code about.lang.*} keys, or {@code iso:xx}, one per language
     * @param year         the year shown, or {@code ""}
     * @param licence      {@code pd}, {@code pdRegional}, {@code licensed}, {@code hadith},
     *                     {@code notice}, or literal text
     * @param readerHref   where the card opens the reader
     * @param members      the corpus abbreviations the card stands for
     */
    record Card(String abbr, String name, List<String> languageKeys, String year,
                String licence, String readerHref, List<String> members) { }

    /** Hand-tuned card line: {@code group|name|languages|year|licence}. */
    private record Curated(String group, String name, List<String> languageKeys,
                           String year, String licence) { }

    private static final String CARDS = "/text-cards.properties";
    private static final String TRADITIONS = "/commentary-traditions.properties";

    private final Map<String, Curated> curated;
    private final Map<String, String> traditions;
    private final Map<String, List<String>> commentaryBibles;

    /**
     * A catalogue built from the given lookups; see {@link #fromClasspath} for the real ones.
     *
     * @param theCardLines       the lines of {@code text-cards.properties}
     * @param theTraditions      commentary abbreviation → tradition ({@code Jewish}, …)
     * @param theCommentaryBibles commentary abbreviation → the Bibles it is written against
     */
    TextCatalogue(final List<String> theCardLines, final Map<String, String> theTraditions,
                  final Map<String, List<String>> theCommentaryBibles) {
        curated = parseCards(theCardLines);
        traditions = theTraditions;
        commentaryBibles = theCommentaryBibles;
    }

    /**
     * The catalogue with the app's own resources.
     *
     * @param theCommentaryBibles commentary abbreviation → the Bibles it is written against
     *                            ({@code CommentaryEditions.map()})
     * @return a catalogue ready to {@link #build}
     */
    static TextCatalogue fromClasspath(final Map<String, List<String>> theCommentaryBibles) {
        final Map<String, String> traditions = new LinkedHashMap<>();
        for (final String line : lines(TRADITIONS)) {
            final int eq = line.indexOf('=');
            if (eq > 0) traditions.put(line.substring(0, eq).strip(), line.substring(eq + 1).strip());
        }
        return new TextCatalogue(lines(CARDS), traditions, theCommentaryBibles);
    }

    /**
     * The cards, by section. Sections with no cards are absent. Hand-tuned cards keep the
     * file's order within their section and derived ones follow in catalogue order; the
     * view sorts the Bibles by language itself, since that needs the bundles.
     *
     * @param theRows    catalogue rows ({@code TextQueryService#listSources})
     * @param theStarts  corpus abbreviation → its first book code, for commentaries; a
     *                   commentary card opens the reader there
     * @return the sections in page order
     */
    Map<Section, List<Card>> build(final List<String[]> theRows, final Map<String, String> theStarts) {
        // Gather the members of each work, keeping catalogue order.
        final Map<String, List<SourceRow>> works = new LinkedHashMap<>();
        final Map<String, Section> sectionOf = new LinkedHashMap<>();
        for (final String[] raw : theRows) {
            final SourceRow row = SourceRow.of(raw);
            if (row == null || row.abbreviation() == null || row.abbreviation().isBlank()) continue;
            final String abbr = row.abbreviation();
            final String work = workKey(abbr, row.type());
            final Section section = sectionFor(work, abbr, row.type());
            if (section == null) continue;
            works.computeIfAbsent(work, k -> new ArrayList<>()).add(row);
            sectionOf.putIfAbsent(work, section);
        }

        final Map<Section, List<Card>> out = new EnumMap<>(Section.class);
        // Hand-tuned first, in file order, then the rest in catalogue order.
        final Set<String> order = new LinkedHashSet<>();
        for (final String key : curated.keySet()) if (works.containsKey(key)) order.add(key);
        order.addAll(works.keySet());
        for (final String work : order) {
            final Card card = card(work, works.get(work), sectionOf.get(work), theStarts);
            out.computeIfAbsent(sectionOf.get(work), k -> new ArrayList<>()).add(card);
        }
        return out;
    }

    /**
     * The work a document belongs to: the abbreviation without its language suffix for a
     * hadith collection ({@code -AR}/{@code -EN}) or a commentary ({@code -HE}/{@code -EN}),
     * otherwise the abbreviation itself.
     *
     * @param anAbbr the document's abbreviation
     * @param aType  its catalogue type
     * @return the work key
     */
    static String workKey(final String anAbbr, final String aType) {
        final String upper = anAbbr.toUpperCase(Locale.ROOT);
        final List<String> suffixes = switch (aType == null ? "" : aType) {
            case "hadith" -> List.of("-AR", "-EN");
            case "commentary" -> List.of("-HE", "-EN");
            default -> List.of();
        };
        for (final String s : suffixes) {
            if (upper.endsWith(s) && upper.length() > s.length()) {
                return anAbbr.substring(0, anAbbr.length() - s.length());
            }
        }
        return anAbbr;
    }

    private Section sectionFor(final String aWork, final String anAbbr, final String aType) {
        final Curated c = curated.get(aWork);
        if (c != null) {
            final Section s = switch (c.group()) {
                case "bible" -> Section.BIBLE;
                case "gloss" -> Section.GLOSS;
                case "ethiopic" -> Section.ETHIOPIC;
                case "quran" -> Section.QURAN;
                case "hadith" -> Section.HADITH;
                case "lds" -> Section.LDS;
                default -> null;
            };
            if (s != null) return s;
        }
        return switch (aType == null ? "" : aType) {
            case "bible" -> Section.BIBLE;
            case "ethiopic" -> Section.ETHIOPIC;
            case "quran" -> Section.QURAN;
            case "hadith" -> Section.HADITH;
            case "lds" -> Section.LDS;
            case "commentary" -> switch (traditions.getOrDefault(anAbbr, "")) {
                case "Jewish" -> Section.COMMENTARY_JEWISH;
                case "Catholic" -> Section.COMMENTARY_CATHOLIC;
                case "Orthodox" -> Section.COMMENTARY_ORTHODOX;
                case "Protestant" -> Section.COMMENTARY_PROTESTANT;
                default -> Section.COMMENTARY_OTHER;
            };
            default -> null;   // a type the page has no section for is not guessed at
        };
    }

    private Card card(final String aWork, final List<SourceRow> theMembers,
                      final Section aSection, final Map<String, String> theStarts) {
        final List<String> abbrs = theMembers.stream().map(SourceRow::abbreviation).toList();
        final Curated c = curated.get(aWork);
        // The original first: the Hebrew of a commentary, the Arabic of a collection.
        final SourceRow lead = theMembers.stream()
            .filter(r -> r.abbreviation().toUpperCase(Locale.ROOT).matches(".*-(HE|AR)$"))
            .findFirst().orElse(theMembers.get(0));
        final String href = readerHref(aSection, lead, theMembers, theStarts);
        if (c != null) {
            return new Card(aWork, c.name(), c.languageKeys(), c.year(), c.licence(), href, abbrs);
        }
        final List<String> langs = new ArrayList<>();
        final Set<String> licences = new LinkedHashSet<>();
        for (final SourceRow r : orderedLeadFirst(theMembers, lead)) {
            final String key = AboutCards.languageKey(r.language());
            if (!langs.contains(key)) langs.add(key);
            licences.add(licenceKind(r.license()));
        }
        licences.remove("");
        final String name = theMembers.size() > 1
            ? stripTrailingBrackets(lead.name())
            : AboutCards.displayName(lead.name(), lead.abbreviation());
        final String year = lead.year() == null ? "" : lead.year().strip();
        return new Card(aWork, name, langs, year, String.join(" / ", licences), href, abbrs);
    }

    private static List<SourceRow> orderedLeadFirst(final List<SourceRow> theMembers, final SourceRow aLead) {
        final List<SourceRow> out = new ArrayList<>();
        out.add(aLead);
        for (final SourceRow r : theMembers) if (r != aLead) out.add(r);
        return out;
    }

    /** The reader link: the text alone, a collection with its translation beneath, or a
     *  commentary beside the Bible it was written against, at its first book. */
    private String readerHref(final Section aSection, final SourceRow aLead,
                              final List<SourceRow> theMembers, final Map<String, String> theStarts) {
        final String lead = aLead.abbreviation().toLowerCase(Locale.ROOT);
        if (aSection == Section.HADITH) return "/reader?c1.src=" + lead + "&c1.companion=1";
        if (!aSection.isCommentary()) return "/reader?c1.src=" + lead;
        final String start = theStarts.getOrDefault(aLead.abbreviation(), "GEN");
        final StringBuilder href = new StringBuilder("/reader?");
        int column = 1;
        final List<String> bibles = commentaryBibles.get(aLead.abbreviation());
        final String bible = bibles != null && !bibles.isEmpty() ? bibles.get(0)
            : aSection == Section.COMMENTARY_JEWISH ? "JPS1917" : "KJV";
        href.append("c1.src=").append(bible.toLowerCase(Locale.ROOT))
            .append("&c1.ref=").append(start).append(".1");
        for (final SourceRow r : orderedLeadFirst(theMembers, aLead)) {
            column++;
            href.append("&c").append(column).append(".src=")
                .append(r.abbreviation().toLowerCase(Locale.ROOT));
        }
        return href.toString();
    }

    /** {@code pd}, {@code CC0} and the like from a catalogue licence string. */
    static String licenceKind(final String aLicence) {
        if (aLicence == null || aLicence.isBlank()) return "";
        final String l = aLicence.strip();
        final String lower = l.toLowerCase(Locale.ROOT);
        if (lower.startsWith("public domain")) return "pd";
        if ("licensed".equals(lower)) return "licensed";
        if (lower.startsWith("cc0")) return "CC0";
        return l;
    }

    /** "Abarbanel on the Torah (Warsaw 1862)" → "Abarbanel on the Torah". */
    static String stripTrailingBrackets(final String aName) {
        if (aName == null) return "";
        final String s = aName.strip();
        return s.endsWith(")") && s.lastIndexOf(" (") > 0 ? s.substring(0, s.lastIndexOf(" (")) : s;
    }

    private static Map<String, Curated> parseCards(final List<String> theLines) {
        final Map<String, Curated> out = new LinkedHashMap<>();
        for (final String raw : theLines) {
            final String line = raw.strip();
            if (line.isEmpty() || line.startsWith("#")) continue;
            final int eq = line.indexOf('=');
            if (eq <= 0) continue;
            final String[] f = line.substring(eq + 1).split("\\|", -1);
            if (f.length < 5) continue;
            out.put(line.substring(0, eq).strip(), new Curated(f[0].strip(), f[1].strip(),
                List.of(f[2].strip().split("\\+")), f[3].strip(), f[4].strip()));
        }
        return out;
    }

    private static List<String> lines(final String aResource) {
        try (InputStream in = TextCatalogue.class.getResourceAsStream(aResource)) {
            if (in == null) return List.of();
            return new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8)).lines().toList();
        } catch (final IOException e) {
            return List.of();   // the page still lists every text, only less finely
        }
    }

    /** For tests: the hand-tuned card keys, in file order. */
    Set<String> curatedKeys() { return curated.keySet(); }
}

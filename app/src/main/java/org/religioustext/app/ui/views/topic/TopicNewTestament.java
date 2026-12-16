// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Christa Claw
package org.religioustext.app.ui.views.topic;

import org.religioustext.app.service.CrossRefQueryService.XRef;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Adds, under each Old Testament passage a topic page walks through, the New Testament
 * passages that cross-reference it most strongly, from the OpenBible.info cross-references
 * the reader already shows.
 *
 * <p>Only the passages of a page's "Through the Bible" (or, for the Latter-day Saints,
 * "Through the standard works") section are given them, not a page that walks the Hebrew
 * Bible on its own terms ("Through the Hebrew Bible"): an entry
 * that opens with a bold reader link, {@code - **[Isaiah 53:5](…c1.ref=ISA.53.5)**: …}.
 * An entry that already links to the New Testament is left alone, since its writer chose
 * those passages. A reference needs at least {@value #MIN_VOTES} votes, and an entry shows
 * at most {@value #MAX_SHOWN}, strongest first. A page that gains any ends with the
 * credit the licence asks for.
 *
 * @author Christa Claw
 * @version 1.3.3-SNAPSHOT
 * @since 1.3.3
 */
public final class TopicNewTestament {

    /** The fewest OpenBible votes a reference needs to be shown. */
    static final int MIN_VOTES = 20;

    /** The most references shown under one passage. */
    static final int MAX_SHOWN = 4;

    /** The credit the CC BY 4.0 licence asks for, wherever the references are shown. */
    static final String CREDIT = "*New Testament cross-references from "
        + "[OpenBible.info](https://www.openbible.info/labs/cross-references/) (CC BY 4.0).*";

    /** The sections whose entries are given references; a page that walks only the Hebrew Bible is not. */
    private static final List<String> SECTIONS = List.of("### Through the Bible", "### Through the standard works");
    private static final String READER = "https://common-root.org/reader?c1.ref=";
    private static final Pattern ENTRY = Pattern.compile(
        "^- \\*\\*\\[[^\\]]+]\\(https://common-root\\.org/reader\\?(?:[^)]*&)?c1\\.ref=([1-3A-Z]{3})\\.(\\d+)"
            + "(?:\\.(\\d+)(?:-(\\d+)(?:\\.(\\d+))?)?)?[)&]");
    private static final Pattern ANY_REF = Pattern.compile("c\\d\\.ref=([1-3A-Z]{3})\\.");

    private static final Map<String, String> NEW_TESTAMENT = names(
        "MAT", "Matthew", "MRK", "Mark", "LUK", "Luke", "JHN", "John", "ACT", "Acts", "ROM", "Romans",
        "1CO", "1 Corinthians", "2CO", "2 Corinthians", "GAL", "Galatians", "EPH", "Ephesians",
        "PHP", "Philippians", "COL", "Colossians", "1TH", "1 Thessalonians", "2TH", "2 Thessalonians",
        "1TI", "1 Timothy", "2TI", "2 Timothy", "TIT", "Titus", "PHM", "Philemon", "HEB", "Hebrews",
        "JAS", "James", "1PE", "1 Peter", "2PE", "2 Peter", "1JN", "1 John", "2JN", "2 John",
        "3JN", "3 John", "JUD", "Jude", "REV", "Revelation");

    private static final List<String> OLD_TESTAMENT = List.of(
        "GEN", "EXO", "LEV", "NUM", "DEU", "JOS", "JDG", "RUT", "1SA", "2SA", "1KI", "2KI", "1CH", "2CH",
        "EZR", "NEH", "EST", "JOB", "PSA", "PRO", "ECC", "SNG", "ISA", "JER", "LAM", "EZK", "DAN", "HOS",
        "JOL", "AMO", "OBA", "JON", "MIC", "NAM", "HAB", "ZEP", "HAG", "ZEC", "MAL");

    private TopicNewTestament() { }

    /**
     * @param aBody       a topic's body, as markdown
     * @param aCrossRefs  a chapter's references by verse, as
     *                    {@link org.religioustext.app.service.CrossRefQueryService#forChapter} gives them
     * @return the body with a line of New Testament passages under each Old Testament
     *         entry that has strong enough references, and the credit at the end if any
     */
    public static String add(final String aBody, final BiFunction<String, Integer, Map<Integer, List<XRef>>> aCrossRefs) {
        final String[] lines = aBody.split("\n", -1);
        final List<String> out = new ArrayList<>();
        boolean inSection = false;
        boolean added = false;
        int i = 0;
        while (i < lines.length) {
            final String line = lines[i];
            if (line.startsWith("### ")) inSection = SECTIONS.contains(line.strip());
            final Matcher m = ENTRY.matcher(line);
            if (!inSection || !m.find() || !OLD_TESTAMENT.contains(m.group(1))) {
                out.add(line);
                i++;
                continue;
            }
            // the entry runs on through its indented lines
            int j = i + 1;
            while (j < lines.length && lines[j].startsWith(" ") && !lines[j].isBlank()) j++;
            final List<String> entry = List.of(lines).subList(i, j);
            out.addAll(entry);
            if (!linksNewTestament(String.join("\n", entry))) {
                final String shown = shown(m, aCrossRefs);
                if (!shown.isEmpty()) {
                    out.add("  - *In the New Testament:* " + shown);
                    added = true;
                }
            }
            i = j;
        }
        String body = String.join("\n", out);
        if (added) body = withCredit(body);
        return body;
    }

    /**
     * @param anEntry an entry and its indented lines
     * @return whether it already links to a New Testament passage
     */
    private static boolean linksNewTestament(final String anEntry) {
        final Matcher m = ANY_REF.matcher(anEntry);
        while (m.find()) {
            if (NEW_TESTAMENT.containsKey(m.group(1))) return true;
        }
        return false;
    }

    /**
     * @param anEntry    the matched entry: book, chapter, then optionally verse, end verse
     *                   or end chapter and verse
     * @param aCrossRefs a chapter's references by verse
     * @return the strongest New Testament references of the passage as links, joined by
     *         {@code ·}, or empty if none is strong enough
     */
    private static String shown(final Matcher anEntry, final BiFunction<String, Integer, Map<Integer, List<XRef>>> aCrossRefs) {
        final String book = anEntry.group(1);
        final int chapter = Integer.parseInt(anEntry.group(2));
        final Integer verse = anEntry.group(3) == null ? null : Integer.valueOf(anEntry.group(3));
        int endChapter = chapter;
        Integer endVerse = verse;
        if (anEntry.group(5) != null) {
            endChapter = Integer.parseInt(anEntry.group(4));
            endVerse = Integer.valueOf(anEntry.group(5));
        } else if (anEntry.group(4) != null) {
            endVerse = Integer.valueOf(anEntry.group(4));
        }
        final Map<String, XRef> best = new LinkedHashMap<>();
        for (int c = chapter; c <= endChapter; c++) {
            for (final Map.Entry<Integer, List<XRef>> byVerse : aCrossRefs.apply(book, c).entrySet()) {
                final int v = byVerse.getKey();
                if (verse != null && c == chapter && v < verse) continue;
                if (endVerse != null && c == endChapter && v > endVerse) continue;
                for (final XRef x : byVerse.getValue()) {
                    if (x.votes() < MIN_VOTES || !NEW_TESTAMENT.containsKey(x.toBook())) continue;
                    best.merge(x.linkRef(), x, (a, b) -> a.votes() >= b.votes() ? a : b);
                }
            }
        }
        return best.values().stream()
            .sorted((a, b) -> Integer.compare(b.votes(), a.votes()))
            .limit(MAX_SHOWN)
            .map(x -> "[" + label(x) + "](" + READER + x.linkRef() + ")")
            .reduce((a, b) -> a + " · " + b).orElse("");
    }

    /**
     * @param aRef a reference
     * @return its name as the topic pages write it: "1 Peter 2:24–25"
     */
    static String label(final XRef aRef) {
        final String start = NEW_TESTAMENT.get(aRef.toBook()) + " " + aRef.toChapter() + ":" + aRef.toVerse();
        if (aRef.toEndChapter() == null || aRef.toEndVerse() == null) return start;
        if (aRef.toEndChapter() == aRef.toChapter()) {
            return aRef.toEndVerse() == aRef.toVerse() ? start : start + "–" + aRef.toEndVerse();
        }
        return start + "–" + aRef.toEndChapter() + ":" + aRef.toEndVerse();
    }

    /**
     * @param aBody a body that gained references
     * @return the body with the credit before its "Related topics", or at its end
     */
    private static String withCredit(final String aBody) {
        final int at = aBody.indexOf("### Related topics");
        if (at < 0) return aBody.stripTrailing() + "\n\n" + CREDIT + "\n";
        return aBody.substring(0, at) + CREDIT + "\n\n" + aBody.substring(at);
    }

    /**
     * @param thePairs code, name, code, name…
     * @return them as an ordered map
     */
    private static Map<String, String> names(final String... thePairs) {
        final Map<String, String> m = new LinkedHashMap<>();
        for (int k = 0; k < thePairs.length; k += 2) m.put(thePairs[k], thePairs[k + 1]);
        return Map.copyOf(m);
    }
}

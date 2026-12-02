// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Christa Claw
package org.religioustext.ingestion.parser;

import org.religioustext.ingestion.config.BibleSourcesConfig.TranslationDef;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Parses API.Bible chapter JSON into our canonical verse/chapter model.
 *
 * <p>API.Bible content is a tree of {@code para}/{@code char}/{@code verse} tags
 * with text nodes. A text node normally carries a {@code verseId} attribute
 * (e.g. {@code GEN.1.1}); its text is appended to that verse.
 *
 * <p>A text node does NOT always carry one. The verse it belongs to is then
 * taken from its paragraph: the last {@code verse} marker seen in that
 * paragraph ({@code sid}), else the paragraph's own {@code vid} (API.Bible puts
 * {@code vid} on a paragraph that continues a verse begun in an earlier one).
 * Relying on {@code verseId} alone is what lost ~330 NIV verses: the 2026-05
 * ingest kept no text from list headers/footers ({@code lh}/{@code lf}),
 * indented and opening paragraphs ({@code pi1}/{@code po}) — Gen 10:1, Num
 * 33:3–49, 2 Pet 1:1–2. See docs/notes/corpus-pipeline.md.
 *
 * <p>A bridged verse ({@code ROM.16.25-ROM.16.27}, or a marker {@code sid} of
 * {@code ROM 16:25-27}) is stored on its FIRST number, the same rule the USFM
 * converter applies; the later numbers simply do not appear.
 *
 * <p>Every chapter is checked against the {@code verseCount} the API reports for
 * it, and the numbers it did not cover are returned in
 * {@link ParsedChapter#missing()} (and logged) so a short ingest is loud.
 *
 * <p>Section titles appear as para items with style {@code s}, {@code s1},
 * {@code s2}, {@code ms}, {@code mr}.
 *
 * @author Christa Claw
 * @version 1.2.0-SNAPSHOT
 * @since 0.1.0
 */
@Component
public class BibleApiParser {

    private static final Logger log = LoggerFactory.getLogger(BibleApiParser.class);

    /** Last number in a reference part: {@code GEN.10.1} -> 1, {@code ROM 16:25} -> 25. */
    private static final Pattern LAST_NUMBER = Pattern.compile("(\\d+)\\D*$");

    /** Mutable state for one chapter's walk. */
    private static final class ParseState {
        final Map<Integer, StringBuilder> verseText = new TreeMap<>();
        final Map<Integer, String>        verseIds  = new LinkedHashMap<>();
        final Set<Integer>                covered   = new TreeSet<>();
        /** Paragraph each verse last received text from (identity of its holder). */
        final Map<Integer, Object>        lastPara  = new HashMap<>();
        String firstTitle;
    }

    /**
     * Parses a single API.Bible chapter response into its verses, in order,
     * plus an optional chapter title.
     *
     * @param aChapterData the {@code data} object from the API.Bible chapter response
     * @return the chapter with verses, title and the verse numbers not found
     */
    @SuppressWarnings("unchecked")
    public ParsedChapter parseChapter(final Map<String, Object> aChapterData) {
        final String chapterId  = (String) aChapterData.get("id");
        final String reference  = (String) aChapterData.get("reference");
        final List<Object> content = (List<Object>) aChapterData.get("content");

        final ParseState state = new ParseState();
        if (content != null) {
            for (final Object item : content) {
                if (item instanceof Map) {
                    processNode((Map<String, Object>) item, state, null);
                }
            }
        }

        // Build verse list in order
        final List<ParsedVerse> verses = new ArrayList<>();
        for (final Map.Entry<Integer, StringBuilder> entry : state.verseText.entrySet()) {
            final String text = entry.getValue().toString().trim();
            if (!text.isEmpty()) {
                verses.add(new ParsedVerse(entry.getKey()
                    , state.verseIds.get(entry.getKey()), text));
            }
        }

        final List<Integer> missing = new ArrayList<>();
        final Object countObj = aChapterData.get("verseCount");
        final int expected = countObj instanceof Number n ? n.intValue() : 0;
        for (int v = 1; v <= expected; v++) {
            if (!state.covered.contains(v)) missing.add(v);
        }
        if (!missing.isEmpty()) {
            log.warn("Chapter {}: API reports {} verses, {} not found: {}"
                , chapterId, expected, missing.size(), missing);
        }

        log.debug("Parsed chapter {} — {} verses, title: {}"
            , chapterId, verses.size(), state.firstTitle);

        return new ParsedChapter(chapterId, reference, state.firstTitle, verses, missing);
    }

    /**
     * Recursively processes a content node, collecting verse text and titles.
     *
     * @param aNode         the node
     * @param aState        the chapter's accumulated state
     * @param aParaVerse    the verse in force for text without a {@code verseId}
     *                      inside the current paragraph, as a one-element holder
     *                      (shared by the paragraph's descendants), or {@code null}
     *                      outside any paragraph
     */
    @SuppressWarnings("unchecked")
    private void processNode(
             final Map<String, Object> aNode
            , final ParseState          aState
            , final String[]            aParaVerse) {

        final String type = (String) aNode.get("type");
        final String name = (String) aNode.get("name");
        final Map<String, Object> attrs = (Map<String, Object>) aNode.get("attrs");

        // Text node — append to its verse
        if ("text".equals(type)) {
            final String text = (String) aNode.get("text");
            String verseRef = attrs != null ? (String) attrs.get("verseId") : null;
            if (verseRef == null && aParaVerse != null) verseRef = aParaVerse[0];
            if (verseRef != null && text != null && !text.trim().isEmpty()) {
                appendVerseText(aState, verseRef, text, aParaVerse);
            }
            return;
        }

        String[] paraVerse = aParaVerse;

        // Tag node — check if it's a section title or verse marker
        if ("tag".equals(type)) {
            final String style = attrs != null ? (String) attrs.get("style") : null;

            // Section title styles: s, s1, s2, ms, mr
            if (style != null && (style.startsWith("s") || style.equals("ms")
                    || style.equals("mr")) && !"sp".equals(style)) {
                final String titleText = extractText(aNode);
                if (titleText != null && !titleText.isBlank()
                        && aState.firstTitle == null) {
                    aState.firstTitle = titleText.trim();
                }
                return; // Don't recurse into title nodes for verse text
            }

            // Verse marker: its number text is not verse text, but it sets the
            // verse for the rest of the paragraph
            if ("verse".equals(name)) {
                final String sid = attrs != null ? (String) attrs.get("sid") : null;
                if (paraVerse != null && sid != null) paraVerse[0] = sid;
                return;
            }

            // A new paragraph starts its own context, seeded by its vid
            if ("para".equals(name)) {
                paraVerse = new String[] {attrs != null ? (String) attrs.get("vid") : null};
            }
        }

        // Recurse into children
        final List<Object> items = (List<Object>) aNode.get("items");
        if (items != null) {
            for (final Object child : items) {
                if (child instanceof Map) {
                    processNode((Map<String, Object>) child, aState, paraVerse);
                }
            }
        }
    }

    /**
     * Appends text to the verse a reference names. A bridged reference
     * ({@code ROM.16.25-ROM.16.27}, {@code ROM 16:25-27}) goes on its first
     * number and marks the whole range as present.
     *
     * <p>A verse that runs on into another paragraph (a poetry line, a list
     * item, the next speaker) gets a space at the join when neither side has
     * whitespace there — the paragraph break was the only separator, so
     * without it the text reads {@code animals.But} or {@code Japheth:Gomer}.
     * Fragments inside one paragraph ({@code the } + {@code Lord}) are joined
     * as they are.
     *
     * @param aState    the chapter's accumulated state
     * @param aVerseRef a {@code verseId}, {@code sid} or {@code vid}
     * @param aText     the text fragment
     * @param aPara     the paragraph the fragment is in (compared by identity),
     *                  or {@code null} outside any paragraph
     */
    private void appendVerseText(
             final ParseState aState
            , final String     aVerseRef
            , final String     aText
            , final Object     aPara) {
        final int[] range = parseVerseRange(aVerseRef);
        if (range == null) return;
        final StringBuilder sb =
            aState.verseText.computeIfAbsent(range[0], k -> new StringBuilder());
        final Object previousPara = aState.lastPara.put(range[0], aPara);
        if (!sb.isEmpty() && previousPara != aPara
                && !Character.isWhitespace(sb.charAt(sb.length() - 1))
                && !Character.isWhitespace(aText.charAt(0))) {
            sb.append(' ');
        }
        sb.append(aText);
        aState.verseIds.putIfAbsent(range[0], aVerseRef);
        for (int v = range[0]; v <= range[1]; v++) aState.covered.add(v);
    }

    /**
     * Parses a verse reference into its first and last verse number.
     * {@code GEN.1.1} -> [1,1]; {@code ROM.16.25-ROM.16.27} and
     * {@code ROM 16:25-27} -> [25,27].
     *
     * @param aVerseRef the reference
     * @return {@code {first, last}}, or {@code null} if no number is found
     */
    static int[] parseVerseRange(final String aVerseRef) {
        final int dash = aVerseRef.indexOf('-');
        final String head = dash >= 0 ? aVerseRef.substring(0, dash) : aVerseRef;
        final Matcher first = LAST_NUMBER.matcher(head);
        if (!first.find()) return null;
        final int from = Integer.parseInt(first.group(1));
        int to = from;
        if (dash >= 0) {
            final Matcher last = LAST_NUMBER.matcher(aVerseRef.substring(dash + 1));
            if (last.find()) to = Math.max(from, Integer.parseInt(last.group(1)));
        }
        return new int[] {from, to};
    }

    /**
     * Extracts all text from a node and its children as a flat string.
     */
    @SuppressWarnings("unchecked")
    private String extractText(final Map<String, Object> aNode) {
        if ("text".equals(aNode.get("type"))) {
            return (String) aNode.get("text");
        }
        final List<Object> items = (List<Object>) aNode.get("items");
        if (items == null) return null;
        final StringBuilder sb = new StringBuilder();
        for (final Object child : items) {
            if (child instanceof Map) {
                final String t = extractText((Map<String, Object>) child);
                if (t != null) sb.append(t);
            }
        }
        return sb.toString();
    }

    /**
     * Serialises a book to an XML string fragment for BaseX insertion.
     */
    public String serialiseBook(
             final TranslationDef           aTranslationDef
            , final String                   aBookName
            , final String                   aBookAltName
            , final int                      aCanonicalOrder
            , final String                   aTestament
            , final List<ParsedChapter>      theChapters) {
        return serialiseBook(aTranslationDef, aBookName, aBookAltName
            , aCanonicalOrder, aTestament, theChapters, null);
    }

    public String serialiseBook(
             final TranslationDef           aTranslationDef
            , final String                   aBookName
            , final String                   aBookAltName
            , final int                      aCanonicalOrder
            , final String                   aTestament
            , final List<ParsedChapter>      theChapters
            , final String                   aBookCode) {

        final StringBuilder sb = new StringBuilder();
        sb.append("<book xmlns=\"http://religioustext.org/schema/1.0\"");
        sb.append(" name=\"").append(escapeXml(aBookName)).append("\"");
        sb.append(" canonicalOrder=\"").append(aCanonicalOrder).append("\"");
        sb.append(" testament=\"").append(aTestament).append("\"");
        if (aBookCode != null) {
            sb.append(" code=\"").append(escapeXml(aBookCode)).append("\"");
        }
        if (aBookAltName != null) {
            sb.append(" altName=\"").append(escapeXml(aBookAltName)).append("\"");
        }
        sb.append(">");

        for (final ParsedChapter chapter : theChapters) {
            if (chapter.verses().isEmpty()) continue;

            // Extract chapter number from id e.g. "GEN.1" -> 1
            final int chapterNum = parseChapterNumber(chapter.id());

            sb.append("<chapter number=\"").append(chapterNum).append("\"");
            if (chapter.title() != null) {
                sb.append(" title=\"").append(escapeXml(chapter.title())).append("\"");
            }
            sb.append(">");

            for (final ParsedVerse verse : chapter.verses()) {
                sb.append("<verse");
                sb.append(" number=\"").append(verse.number()).append("\"");
                sb.append(" bookName=\"").append(escapeXml(aBookName)).append("\"");
                sb.append(" chapterNumber=\"").append(chapterNum).append("\"");
                if (chapter.title() != null) {
                    sb.append(" chapterTitle=\"")
                      .append(escapeXml(chapter.title())).append("\"");
                }
                sb.append(">");
                sb.append(escapeXml(verse.text()));
                sb.append("</verse>");
            }

            sb.append("</chapter>");
        }

        sb.append("</book>");
        return sb.toString();
    }

    private int parseChapterNumber(final String aChapterId) {
        try {
            return Integer.parseInt(aChapterId.split("\\.")[1]);
        } catch (final Exception e) {
            return 0;
        }
    }

    private String escapeXml(final String aValue) {
        if (aValue == null) return "";
        return aValue
            .replace("&",  "&amp;")
            .replace("\"", "&quot;")
            .replace("<",  "&lt;")
            .replace(">",  "&gt;")
            .replaceAll("[\\r\\n\\t]+", " ")
            .trim();
    }

    // ── Result records ────────────────────────────────────────────────

    /**
     * One parsed chapter.
     *
     * @param id        API chapter id, e.g. {@code GEN.1}
     * @param reference human reference, e.g. {@code Gen. 1}
     * @param title     first section title, or {@code null}
     * @param verses    verses in order (a bridge sits on its first number)
     * @param missing   verse numbers the source says exist but no text was found for
     */
    public record ParsedChapter(
         String            id
        , String            reference
        , String            title
        , List<ParsedVerse> verses
        , List<Integer>     missing) {

        /** A chapter from a source with no expected verse count. */
        public ParsedChapter(
                 final String            anId
                , final String            aReference
                , final String            aTitle
                , final List<ParsedVerse> theVerses) {
            this(anId, aReference, aTitle, theVerses, List.of());
        }
    }

    public record ParsedVerse(
         int    number
        , String verseId
        , String text) {}
}

// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Christa Claw
package org.religioustext.app.ui.views.topic;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Links the first mention of another topic in a topic's text to that topic's page.
 *
 * <p>A mention is the topic's title as written, with its case: "the Trinity" or "The
 * Trinity" for a title "The Trinity", "Moses" for "Moses". Each topic links once, at its
 * first mention below the summary's heading; the page's own topic never does. Headings,
 * the "Related topics" line ({@link TopicRelated} links that), existing links,
 * quotations, italic titles and words inside a longer name are left alone: "Matthew" in "Matthew Henry", "Atonement" in "Day of
 * Atonement", "Paul" in "Paul VI". Titles that name more than one person or place in the
 * pages, such as John or Joseph, are never linked from the text: see {@link #AMBIGUOUS}.
 *
 * @author Christa Claw
 * @version 1.3.3-SNAPSHOT
 * @since 1.3.3
 */
public final class TopicMentions {

    /**
     * Slugs whose title means someone else as often as the topic: John the Baptist, Joseph
     * of Nazareth, Thomas Aquinas, Philip the evangelist, the tribes beside the men.
     */
    static final Set<String> AMBIGUOUS = Set.of(
        "john-the-apostle", "joseph", "thomas", "philip", "judah", "levi", "dan", "gad", "asher",
        "simeon", "benjamin", "the-twelve");

    /** What is never searched: links, code, addresses, quotations and italic titles. */
    private static final Pattern LINK = Pattern.compile("\\[[^\\]]*]\\([^)]*\\)|`[^`]*`|https?://\\S+"
        + "|\"[^\"]*\"|“[^”]*”|(?<![*\\w])\\*(?![*\\s])[^*]+(?<![*\\s])\\*(?![*\\w])");

    private TopicMentions() { }

    /**
     * @param aBody     a topic's body, as markdown
     * @param aTopic    the topic it belongs to, never linked to itself
     * @param theTopics every topic
     * @return the body with each other topic's first mention linked
     */
    public static String link(final String aBody, final TopicCatalog.Topic aTopic, final List<TopicCatalog.Topic> theTopics) {
        final List<Candidate> candidates = candidates(aTopic, theTopics);
        final Set<String> done = new HashSet<>();
        final String[] lines = aBody.split("\n", -1);
        boolean related = false;
        for (int i = 0; i < lines.length; i++) {
            final String line = lines[i];
            if (line.startsWith("#")) {
                related = line.strip().equals("### Related topics");
                continue;
            }
            if (related || line.isBlank()) continue;
            lines[i] = linkLine(line, candidates, done);
        }
        return String.join("\n", lines);
    }

    /**
     * @param aLine       one line of text
     * @param theCandidates the topics that may be linked, longest title first
     * @param theDone     the slugs already linked on the page, added to
     * @return the line with first mentions linked
     */
    private static String linkLine(final String aLine, final List<Candidate> theCandidates, final Set<String> theDone) {
        String line = aLine;
        for (final Candidate c : theCandidates) {
            if (theDone.contains(c.href())) continue;
            final String masked = mask(line);
            final Matcher m = c.pattern().matcher(masked);
            while (m.find()) {
                if (insideName(masked, m.start(), m.end())) continue;
                line = line.substring(0, m.start()) + "[" + line.substring(m.start(), m.end()) + "](" + c.href() + ")"
                    + line.substring(m.end());
                theDone.add(c.href());
                break;
            }
        }
        return line;
    }

    /**
     * @param aLine a line
     * @return the line with its links, code and addresses blanked out, the same length, so
     *         nothing inside them is matched
     */
    private static String mask(final String aLine) {
        final StringBuilder b = new StringBuilder(aLine);
        final Matcher m = LINK.matcher(aLine);
        while (m.find()) {
            for (int k = m.start(); k < m.end(); k++) b.setCharAt(k, '\u0000');
        }
        return b.toString();
    }

    /**
     * @param aLine  the masked line
     * @param aStart where the mention starts
     * @param anEnd  where it ends
     * @return whether it is part of a longer name or a reference: followed by a
     *         capitalised word, a Roman numeral or a chapter number ("Isaiah 14"), after
     *         "of" that follows a capitalised word, after a book number ("1 Peter"), or
     *         after a title ("Brother Daniel")
     */
    static boolean insideName(final String aLine, final int aStart, final int anEnd) {
        final String after = aLine.substring(anEnd);
        if (after.matches("(?s)^ (?:[A-Z][a-z]|[IVX]+\\b|\\d).*")) return true;
        final String before = aLine.substring(0, aStart);
        return before.matches("(?s).*\\b[A-Z][a-z]+ of $") || before.matches("(?s).*\\b[1-3] $")
            || before.matches("(?s).*\\b(?:Brother|Sister|Father|Pope|Rabbi|Mar) $");
    }

    /**
     * @param aTopic    the page's own topic
     * @param theTopics every topic
     * @return the topics that may be linked from its text, longest title first, each
     *         preferring the page's religion where titles repeat
     */
    private static List<Candidate> candidates(final TopicCatalog.Topic aTopic, final List<TopicCatalog.Topic> theTopics) {
        final List<Candidate> list = new ArrayList<>();
        final Set<String> titles = new HashSet<>();
        final List<TopicCatalog.Topic> ordered = new ArrayList<>(theTopics);
        ordered.sort(Comparator.comparing((TopicCatalog.Topic t) -> !t.religion().equals(aTopic.religion())));
        for (final TopicCatalog.Topic t : ordered) {
            if (AMBIGUOUS.contains(t.slug()) || t.title().equals(aTopic.title())) continue;
            if (t.slug().equals(aTopic.slug()) && t.religion().equals(aTopic.religion())) continue;
            final String title = t.title().replaceAll("[:(].*$", "").strip();
            if (title.length() < 4 || !titles.add(title)) continue;
            list.add(new Candidate(TopicPaths.href(t), pattern(title)));
        }
        list.sort(Comparator.comparingInt((Candidate c) -> -c.pattern().pattern().length()));
        return list;
    }

    /**
     * @param aTitle a title, "The Trinity" or "Moses"
     * @return a pattern for it as a whole word, its leading "The" in either case
     */
    static Pattern pattern(final String aTitle) {
        final String body = aTitle.startsWith("The ")
            ? "[Tt]he " + Pattern.quote(aTitle.substring(4))
            : Pattern.quote(aTitle);
        return Pattern.compile("(?<![\\p{L}\\p{N}'’-])" + body + "(?![\\p{L}\\p{N}-])");
    }

    /** A topic that may be linked: its address, and how its title is found. */
    private record Candidate(String href, Pattern pattern) { }
}

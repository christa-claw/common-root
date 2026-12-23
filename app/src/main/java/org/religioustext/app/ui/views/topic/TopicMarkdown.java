// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Christa Claw
package org.religioustext.app.ui.views.topic;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Renders the small Markdown subset the topic drafts use into safe HTML.
 *
 * <p>Supported: {@code ###}/{@code ####} headings, paragraphs, {@code -} lists nested by
 * two-space indents, {@code **bold**}, {@code *italic*}, {@code `code`} and
 * {@code [text](url)} links, and a line that is only {@code ![caption](/images/…)}, a figure
 * with its caption. All text is HTML-escaped first, so nothing in a draft
 * can inject markup. Only {@code http(s)} and site-relative link targets are kept,
 * and {@code https://common-root.org/} links are made site-relative, so a draft's
 * reader links open on whichever host serves the page (localhost included). An image
 * comes only from the site's own {@code /images/} folder ({@link #IMAGE_SRC}); any other
 * source leaves the line as text.
 *
 * <p>A run of lines that start with {@code |}, whose second line is a separator
 * ({@code |---|---|}), is a table. The website draws it as a {@code <table>}; the topics
 * API, for the phone app's narrow screen, gives each row as a paragraph: the first cell
 * in bold, then one line per other column, {@code Column: value}. A run of {@code |}
 * lines without a separator stays text.
 *
 * <p>Inside a paragraph, a line that opens on an italic label ending in a colon
 * ({@code *Held by:*}, {@code *Sources:*}, {@code *Claim:*}) or on bold (a
 * {@code **Shia:**} line, a glossary term) begins a new line
 * ({@code <br>}): the drafts write a position's labelled lines as consecutive lines
 * that read as separate lines. Any other line, an italic word or title wrapped to
 * the start of a line included, runs on.
 *
 * <p>The same walk over the lines feeds both {@link #toHtml} (the website) and
 * {@link #toBlocks} (the topics API, drawn natively by the phone app), so the two
 * can never read a draft differently.
 *
 * <p>Pattern: Strategy — one line walker, two outputs ({@code HtmlOut}, {@code BlockOut}).
 *
 * @author Christa Claw
 * @version 1.2.7-SNAPSHOT
 * @since 1.2.0
 */
public final class TopicMarkdown {

    private static final String SITE = "https://common-root.org/";
    private static final Pattern LINK = Pattern.compile("\\[([^\\]]+)]\\(([^)\\s]+)\\)");
    private static final Pattern BOLD = Pattern.compile("\\*\\*(.+?)\\*\\*");
    private static final Pattern ITALIC = Pattern.compile("(?<![*\\w])\\*(?!\\s)(.+?)(?<!\\s)\\*(?![*\\w])");
    private static final Pattern CODE = Pattern.compile("`([^`]+)`");
    private static final Pattern LIST_ITEM = Pattern.compile("^( *)- (.*)$");
    private static final Pattern LABEL = Pattern.compile("\\*\\*|\\*[^*\\s][^*]*:\\*");
    private static final Pattern IMAGE_LINE = Pattern.compile("^!\\[([^\\]]+)]\\(([^)\\s]+)\\)$");
    /** The only image sources a draft may use: a file in the site's {@code /images/} folder. */
    static final Pattern IMAGE_SRC = Pattern.compile("^/images/[A-Za-z0-9_-]+(/[A-Za-z0-9_-]+)*\\.(svg|png|jpg|webp)$");
    private static final Pattern TABLE_RULE = Pattern.compile("^\\|?\\s*:?-{3,}:?\\s*(\\|\\s*:?-{3,}:?\\s*)*\\|?$");
    private static final Pattern TAG = Pattern.compile("<(/?)(strong|em|code|a|br)(?: href=\"([^\"]*)\")?>");

    private TopicMarkdown() { }

    /**
     * @param aMarkdown the draft text
     * @param aHeadingShift how many levels to lift headings by, so a draft's
     *                      {@code ###} can render as {@code <h2>}
     * @return HTML for the text, wrapped in one {@code <div>}
     */
    public static String toHtml(final String aMarkdown, final int aHeadingShift) {
        final HtmlOut out = new HtmlOut();
        walk(aMarkdown, aHeadingShift, out);
        return "<div class=\"topic-body\">" + out.html + "</div>";
    }

    /**
     * The same reading of a draft as {@link #toHtml}, as a flat list of blocks for a
     * client that draws the page itself (the phone app, through
     * {@code GET /api/v1/topics/{slug}}). Lists are flattened: each item carries its
     * depth, {@code 0} for the outermost.
     *
     * @param aMarkdown the draft text
     * @param aHeadingShift how many levels to lift headings by, as for {@link #toHtml}
     * @return the blocks, in reading order
     */
    public static List<Block> toBlocks(final String aMarkdown, final int aHeadingShift) {
        final BlockOut out = new BlockOut();
        walk(aMarkdown, aHeadingShift, out);
        return out.blocks();
    }

    /**
     * One block of a topic page.
     *
     * @param type  {@value #HEADING}, {@value #PARAGRAPH}, {@value #ITEM}, {@value #RULE} or {@value #IMAGE}
     * @param level a heading's level (after the shift), a list item's depth from
     *              {@code 0}; {@code 0} otherwise
     * @param runs  the block's text, empty for a rule; for an image, its caption, linked to the
     *              image, so a client that predates images shows the caption as a link to it
     */
    public record Block(String type, int level, List<Run> runs) {

        /** Copies {@code runs}. */
        public Block {
            runs = List.copyOf(runs);
        }
    }

    /**
     * A stretch of text in one style. A line break inside a paragraph (a position's
     * "Held by" line) is a run whose text is {@code "\n"}.
     *
     * @param text   the plain text, unescaped
     * @param bold   inside {@code **…**}
     * @param italic inside {@code *…*}
     * @param code   inside {@code `…`}
     * @param href   the link target, site-relative for the site's own pages, or {@code null}
     */
    public record Run(String text, boolean bold, boolean italic, boolean code, String href) { }

    /** Block type: a heading. */
    public static final String HEADING = "heading";
    /** Block type: a paragraph. */
    public static final String PARAGRAPH = "paragraph";
    /** Block type: a list item. */
    public static final String ITEM = "item";
    /** Block type: a horizontal rule. */
    public static final String RULE = "rule";
    /** Block type: a figure; its runs are the caption, linked to the image. */
    public static final String IMAGE = "image";

    /** What the line walker produces; {@link HtmlOut} writes HTML, {@link BlockOut} blocks. */
    private interface Out {
        void heading(int aLevel, String anInlineHtml);
        void paragraph(String anInlineHtml);
        void rule();
        void image(String aSrc, String aCaptionHtml);
        void openList();
        void closeList();
        void openItem(String anInlineHtml);
        void extendItem(String anInlineHtml);
        void closeItem();
        void table(List<String> theHeaderHtml, List<List<String>> theRowsHtml);
    }

    /** The one reading of a draft's lines, shared by {@link #toHtml} and {@link #toBlocks}. */
    private static void walk(final String aMarkdown, final int aHeadingShift, final Out anOut) {
        final List<String> para = new ArrayList<>();
        final List<String> table = new ArrayList<>();
        final List<Integer> openLists = new ArrayList<>();   // indent of each open list
        boolean itemOpen = false;
        for (final String raw : aMarkdown.split("\r?\n", -1)) {
            final String line = raw.stripTrailing();
            if (line.startsWith("|")) {
                flushPara(anOut, para);
                itemOpen = closeLists(anOut, openLists, -1, itemOpen);
                table.add(line);
                continue;
            }
            flushTable(anOut, table, para);
            final Matcher li = LIST_ITEM.matcher(line);
            if (line.isBlank()) {
                flushPara(anOut, para);
                itemOpen = closeLists(anOut, openLists, -1, itemOpen);
                continue;
            }
            if (line.startsWith("#")) {
                flushPara(anOut, para);
                itemOpen = closeLists(anOut, openLists, -1, itemOpen);
                int level = 0;
                while (level < line.length() && line.charAt(level) == '#') level++;
                anOut.heading(Math.max(1, Math.min(6, level - aHeadingShift)), inline(line.substring(level).strip()));
                continue;
            }
            if (line.equals("---")) {
                flushPara(anOut, para);
                itemOpen = closeLists(anOut, openLists, -1, itemOpen);
                anOut.rule();
                continue;
            }
            final Matcher img = IMAGE_LINE.matcher(line);
            if (img.matches() && IMAGE_SRC.matcher(img.group(2)).matches()) {
                flushPara(anOut, para);
                itemOpen = closeLists(anOut, openLists, -1, itemOpen);
                anOut.image(img.group(2), inline(img.group(1)));
                continue;
            }
            if (li.matches()) {
                flushPara(anOut, para);
                final int indent = li.group(1).length();
                if (openLists.isEmpty() || indent > openLists.get(openLists.size() - 1)) {
                    anOut.openList();
                    openLists.add(indent);
                } else {
                    itemOpen = closeLists(anOut, openLists, indent, itemOpen);
                    if (itemOpen) anOut.closeItem();
                }
                anOut.openItem(inline(li.group(2)));
                itemOpen = true;
                continue;
            }
            if (itemOpen && raw.startsWith(" ")) {   // continuation of a list item
                anOut.extendItem(inline(line.strip()));
                continue;
            }
            itemOpen = closeLists(anOut, openLists, -1, itemOpen);
            para.add(line.strip());
        }
        flushTable(anOut, table, para);
        flushPara(anOut, para);
        closeLists(anOut, openLists, -1, itemOpen);
    }

    /**
     * Writes the collected {@code |} lines as a table, or, without a separator line
     * under the first, back into the paragraph as plain lines.
     */
    private static void flushTable(final Out anOut, final List<String> theLines, final List<String> thePara) {
        if (theLines.isEmpty()) return;
        if (theLines.size() < 2 || !TABLE_RULE.matcher(theLines.get(1).strip()).matches()) {
            for (final String l : theLines) thePara.add(l.strip());
            flushPara(anOut, thePara);
            theLines.clear();
            return;
        }
        final List<String> header = cells(theLines.get(0));
        final List<List<String>> rows = new ArrayList<>();
        for (final String l : theLines.subList(2, theLines.size())) {
            final List<String> row = new ArrayList<>(cells(l));
            while (row.size() < header.size()) row.add("");
            rows.add(row.subList(0, header.size()));
        }
        anOut.table(header, rows);
        theLines.clear();
    }

    /** @return the inline HTML of each cell of one {@code |} line */
    private static List<String> cells(final String aLine) {
        String s = aLine.strip();
        if (s.startsWith("|")) s = s.substring(1);
        if (s.endsWith("|")) s = s.substring(0, s.length() - 1);
        final List<String> out = new ArrayList<>();
        for (final String c : s.split("\\|", -1)) out.add(inline(c.strip()));
        return out;
    }

    /** Closes lists deeper than {@code anIndent} ({@code -1} closes all); returns whether an item is still open. */
    private static boolean closeLists(final Out anOut, final List<Integer> theOpen,
                                      final int anIndent, final boolean theItemOpenFlag) {
        boolean itemOpen = theItemOpenFlag;
        while (!theOpen.isEmpty() && theOpen.get(theOpen.size() - 1) > anIndent) {
            if (itemOpen) anOut.closeItem();
            anOut.closeList();
            theOpen.remove(theOpen.size() - 1);
            itemOpen = !theOpen.isEmpty();   // the parent's item is still open
        }
        return itemOpen;
    }

    private static void flushPara(final Out anOut, final List<String> theLines) {
        if (theLines.isEmpty()) return;
        final StringBuilder p = new StringBuilder();
        for (int i = 0; i < theLines.size(); i++) {
            final String l = theLines.get(i);
            if (i > 0) p.append(LABEL.matcher(l).lookingAt() ? "<br>" : " ");
            p.append(inline(l));
        }
        anOut.paragraph(p.toString());
        theLines.clear();
    }

    /** Writes the walk as the HTML the website shows. */
    private static final class HtmlOut implements Out {
        private final StringBuilder html = new StringBuilder();

        @Override public void heading(final int aLevel, final String anInlineHtml) {
            html.append("<h").append(aLevel).append('>').append(anInlineHtml).append("</h").append(aLevel).append('>');
        }
        @Override public void paragraph(final String anInlineHtml) { html.append("<p>").append(anInlineHtml).append("</p>"); }
        @Override public void rule() { html.append("<hr>"); }
        @Override public void image(final String aSrc, final String aCaptionHtml) {
            html.append("<figure class=\"topic-figure\"><img src=\"").append(aSrc)
                .append("\" alt=\"").append(TAG.matcher(aCaptionHtml).replaceAll(""))
                .append("\" loading=\"lazy\"><figcaption>").append(aCaptionHtml).append("</figcaption></figure>");
        }
        @Override public void openList() { html.append("<ul>"); }
        @Override public void closeList() { html.append("</ul>"); }
        @Override public void openItem(final String anInlineHtml) { html.append("<li>").append(anInlineHtml); }
        @Override public void extendItem(final String anInlineHtml) { html.append(' ').append(anInlineHtml); }
        @Override public void closeItem() { html.append("</li>"); }
        @Override public void table(final List<String> theHeaderHtml, final List<List<String>> theRowsHtml) {
            html.append("<div class=\"topic-table\"><table><thead><tr>");
            for (final String h : theHeaderHtml) html.append("<th>").append(h).append("</th>");
            html.append("</tr></thead><tbody>");
            for (final List<String> row : theRowsHtml) {
                html.append("<tr>");
                for (final String c : row) html.append("<td>").append(c).append("</td>");
                html.append("</tr>");
            }
            html.append("</tbody></table></div>");
        }
    }

    /** Collects the walk as blocks; an item's text is kept open until the walk ends, for continuation lines. */
    private static final class BlockOut implements Out {
        private final List<Object[]> entries = new ArrayList<>();      // {type, level, StringBuilder}
        private final List<StringBuilder> openItems = new ArrayList<>(); // one per open list
        private int depth;

        @Override public void heading(final int aLevel, final String anInlineHtml) { add(HEADING, aLevel, anInlineHtml); }
        @Override public void paragraph(final String anInlineHtml) { add(PARAGRAPH, 0, anInlineHtml); }
        @Override public void rule() { add(RULE, 0, ""); }
        @Override public void image(final String aSrc, final String aCaptionHtml) {
            add(IMAGE, 0, "<a href=\"" + aSrc + "\">" + aCaptionHtml + "</a>");
        }
        @Override public void openList() { depth++; openItems.add(null); }
        @Override public void closeList() { depth--; openItems.remove(openItems.size() - 1); }
        @Override public void openItem(final String anInlineHtml) { openItems.set(depth - 1, add(ITEM, depth - 1, anInlineHtml)); }
        @Override public void extendItem(final String anInlineHtml) {
            final StringBuilder item = openItems.isEmpty() ? null : openItems.get(depth - 1);
            if (item != null) item.append(' ').append(anInlineHtml);
        }
        @Override public void closeItem() { /* an item's end is the next block's start */ }
        /** A row per paragraph: the first cell in bold, then {@code Column: value} lines. */
        @Override public void table(final List<String> theHeaderHtml, final List<List<String>> theRowsHtml) {
            for (final List<String> row : theRowsHtml) {
                final StringBuilder p = new StringBuilder();
                final String first = row.get(0);
                p.append(first.startsWith("<strong>") ? first : "<strong>" + first + "</strong>");
                for (int i = 1; i < row.size(); i++) {
                    if (row.get(i).isEmpty()) continue;
                    p.append("<br><em>").append(TAG.matcher(theHeaderHtml.get(i)).replaceAll(""))
                        .append(":</em> ").append(row.get(i));
                }
                add(PARAGRAPH, 0, p.toString());
            }
        }

        private StringBuilder add(final String aType, final int aLevel, final String anInlineHtml) {
            final StringBuilder sb = new StringBuilder(anInlineHtml);
            entries.add(new Object[] {aType, aLevel, sb});
            return sb;
        }

        List<Block> blocks() {
            final List<Block> blocks = new ArrayList<>();
            for (final Object[] e : entries) {
                blocks.add(new Block((String) e[0], (Integer) e[1], runs(e[2].toString())));
            }
            return blocks;
        }
    }

    /**
     * Reads back the inline HTML {@link #inline} writes — only its own tags, over
     * escaped text — as styled runs, merging neighbours of the same style.
     *
     * @param anInlineHtml the output of {@link #inline}, lines joined by {@code <br>}
     * @return the runs
     */
    static List<Run> runs(final String anInlineHtml) {
        final List<Run> runs = new ArrayList<>();
        boolean bold = false;
        boolean italic = false;
        boolean code = false;
        String href = null;
        final Matcher m = TAG.matcher(anInlineHtml);
        int at = 0;
        while (true) {
            final boolean found = m.find();
            final int end = found ? m.start() : anInlineHtml.length();
            if (end > at) addRun(runs, new Run(unescape(anInlineHtml.substring(at, end)), bold, italic, code, href));
            if (!found) break;
            at = m.end();
            final boolean on = m.group(1).isEmpty();
            switch (m.group(2)) {
                case "strong" -> bold = on;
                case "em" -> italic = on;
                case "code" -> code = on;
                case "a" -> href = on ? unescape(m.group(3)) : null;
                default -> runs.add(new Run("\n", false, false, false, null));   // <br>
            }
        }
        return runs;
    }

    private static void addRun(final List<Run> theRuns, final Run aRun) {
        if (!theRuns.isEmpty()) {
            final Run last = theRuns.get(theRuns.size() - 1);
            if (last.bold() == aRun.bold() && last.italic() == aRun.italic() && last.code() == aRun.code()
                    && java.util.Objects.equals(last.href(), aRun.href()) && !"\n".equals(last.text())) {
                theRuns.set(theRuns.size() - 1,
                    new Run(last.text() + aRun.text(), aRun.bold(), aRun.italic(), aRun.code(), aRun.href()));
                return;
            }
        }
        theRuns.add(aRun);
    }

    private static String unescape(final String anHtml) {
        return anHtml.replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"").replace("&amp;", "&");
    }

    /**
     * @param aText one line of draft text
     * @return the line escaped, with inline marks turned into tags
     */
    static String inline(final String aText) {
        final List<String> codes = new ArrayList<>();
        final Matcher cm = CODE.matcher(escape(aText));
        final StringBuilder sb = new StringBuilder();
        while (cm.find()) {
            codes.add("<code>" + cm.group(1) + "</code>");
            cm.appendReplacement(sb, "\u0000" + (codes.size() - 1) + "\u0000");
        }
        cm.appendTail(sb);
        String s = sb.toString();

        final Matcher lm = LINK.matcher(s);
        final StringBuilder sl = new StringBuilder();
        while (lm.find()) {
            final String href = href(lm.group(2));
            lm.appendReplacement(sl, Matcher.quoteReplacement(href == null ? lm.group(1)
                : "<a href=\"" + href + "\">" + lm.group(1) + "</a>"));
        }
        lm.appendTail(sl);
        s = BOLD.matcher(sl.toString()).replaceAll("<strong>$1</strong>");
        s = ITALIC.matcher(s).replaceAll("<em>$1</em>");
        for (int i = 0; i < codes.size(); i++) {
            s = s.replace("\u0000" + i + "\u0000", codes.get(i));
        }
        return s;
    }

    /** @return a safe href for an (already escaped) link target, or {@code null} to drop the link */
    private static String href(final String aTarget) {
        if (aTarget.startsWith(SITE)) return "/" + aTarget.substring(SITE.length());
        if (aTarget.startsWith("/") && !aTarget.startsWith("//")) return aTarget;
        if (aTarget.startsWith("https://") || aTarget.startsWith("http://")) return aTarget;
        return null;
    }

    private static String escape(final String aText) {
        return aText.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }
}

// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Christa Claw
package org.religioustext.app.ui.views.topic;

import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The topics the site offers, read once at start-up from {@code classpath:topics/*.md}
 * (packed from {@code docs/topics/} by the app pom).
 *
 * <p>Each draft has a review preamble, a {@code ---} line, then the page itself,
 * opening with a {@code ## Title} heading. The slug is the file name without
 * {@code .md}; the kind and the religion come from the preamble's
 * {@code Kind: **…**} and {@code Religion: **…**} markers.
 *
 * <p>A topic has one home religion, which gives it its address, and may also be
 * listed under others with {@code Also: **christianity**} (several may be given,
 * {@code Also: **christianity**, **islam**}), much as a document can be linked into
 * more than one folder while it lives in one.
 *
 * <p>Topics are listed by title, except that a draft may set its place with
 * {@code Order: **1**}: topics with an order come first, lowest first, then the rest by
 * title. Since a group page shows each category's topics in this order, it is how a
 * category puts its own sequence first (Heavenly Father, Jesus Christ, Holy Spirit).
 *
 * <p>Pattern: Singleton (lazy holder) — the topics are fixed for the life of the jar.
 *
 * @author Christa Claw
 * @version 1.2.0-SNAPSHOT
 * @since 1.2.0
 */
public final class TopicCatalog {

    private static final class Holder {
        static final TopicCatalog INSTANCE = new TopicCatalog();
    }

    /**
     * One topic page.
     *
     * @param slug    the URL segment, {@code /topics/<group>/<slug>} ({@link TopicPaths})
     * @param title   the page heading
     * @param kind     one of {@link #KINDS}
     * @param religion the tradition it lives under, one of {@link #RELIGIONS}, or {@code other}
     * @param also     the other religions it is also listed under, never its own
     * @param summary the opening paragraph, as plain text
     * @param body    the page's Markdown, title line removed
     * @param category the heading it is shown under on a group page, one of
     *                 {@link #CATEGORIES}, or empty when it has none
     * @param order    its place before the topics listed by title, lowest first, or
     *                 {@code 0} when it has none ({@link #LISTED})
     */
    public record Topic(String slug, String title, String kind, String religion, List<String> also,
                        String summary, String body, String category, int order) {

        /** Copies {@code also}; a missing category is empty. */
        public Topic {
            also = List.copyOf(also);
            category = category == null ? "" : category;
        }

        /**
         * A topic with no category.
         *
         * @param slug     the URL segment
         * @param title    the page heading
         * @param kind     one of {@link #KINDS}
         * @param religion its home religion
         * @param also     the other religions it is listed under
         * @param summary  the opening paragraph
         * @param body     the page's Markdown
         */
        public Topic(final String slug, final String title, final String kind, final String religion,
                     final List<String> also, final String summary, final String body) {
            this(slug, title, kind, religion, also, summary, body, "", 0);
        }

        /**
         * A topic with no set order.
         *
         * @param slug     the URL segment
         * @param title    the page heading
         * @param kind     one of {@link #KINDS}
         * @param religion its home religion
         * @param also     the other religions it is listed under
         * @param summary  the opening paragraph
         * @param body     the page's Markdown
         * @param category its category, or empty
         */
        public Topic(final String slug, final String title, final String kind, final String religion,
                     final List<String> also, final String summary, final String body, final String category) {
            this(slug, title, kind, religion, also, summary, body, category, 0);
        }

        /** @return its home religion, then the others it is also listed under */
        public List<String> groups() {
            final List<String> all = new ArrayList<>(List.of(religion));
            all.addAll(also);
            return all;
        }
    }

    /**
     * The kinds of topic, as the preamble's {@code Kind: **…**} names them: a teaching
     * ({@code doctrine}), the divisions within or across traditions ({@code comparison}),
     * or a person the traditions speak of ({@code person}, such as Jesus Christ). An
     * unknown or missing kind reads as {@code doctrine}.
     */
    public static final List<String> KINDS = List.of("doctrine", "comparison", "person");

    /**
     * The categories a religion's page groups its topics under, in the order they are
     * shown, as the preamble's {@code Category: **…**} names them. A category is shown
     * only where a topic uses it; topics with none come last, under "More topics".
     */
    public static final List<String> CATEGORIES = List.of(
        "god", "scripture", "salvation", "practice", "church", "last",
        "patriarchs", "tribes", "prophets", "writers", "disciples", "people", "traditions");

    /**
     * The categories a religion's page shows after all its others, in this order: those
     * whose topics are all borrowed from another tradition and would otherwise crowd the
     * top of its page (the twelve tribes on Christianity's).
     */
    private static final Map<String, List<String>> SHOWN_LAST = Map.of("christianity", List.of("tribes"));

    /**
     * @param aReligion a religion, or {@code other}
     * @return the categories in the order its page shows them: {@link #CATEGORIES}, with
     *         any it shows last moved to the end
     */
    public static List<String> categoriesFor(final String aReligion) {
        final List<String> last = SHOWN_LAST.getOrDefault(aReligion, List.of());
        final List<String> order = new ArrayList<>(CATEGORIES);
        order.removeAll(last);
        order.addAll(last);
        return List.copyOf(order);
    }

    private static final Pattern CATEGORY = Pattern.compile("Category: \\*\\*([\\w-]+)\\*\\*");

    private static final Pattern ORDER = Pattern.compile("Order: \\*\\*(\\d{1,4})\\*\\*");

    /**
     * The order topics are listed in: those with an {@link Topic#order()} first, lowest
     * first, then the rest; each by title where the order ties.
     */
    static final Comparator<Topic> LISTED = Comparator
        .comparingInt((final Topic t) -> t.order() > 0 ? t.order() : Integer.MAX_VALUE)
        .thenComparing(Topic::title);

    private static final Pattern KIND = Pattern.compile("Kind: \\*\\*(\\w+)\\*\\*");

    /** The traditions topics are grouped under, oldest first. */
    public static final List<String> RELIGIONS = List.of("judaism", "christianity", "islam", "lds");

    private static final Pattern RELIGION = Pattern.compile("Religion: \\*\\*(\\w+)\\*\\*");
    private static final Pattern ALSO = Pattern.compile("Also:((?:[\\s,]*\\*\\*\\w+\\*\\*)+)");
    private static final Pattern MARKED = Pattern.compile("\\*\\*(\\w+)\\*\\*");

    private final List<Topic> topics;

    /** @return the catalog, loaded on first use */
    public static TopicCatalog shared() {
        return Holder.INSTANCE;
    }

    /** Loads every topic on the classpath. */
    private TopicCatalog() {
        final List<Topic> found = new ArrayList<>();
        try {
            for (final Resource r : new PathMatchingResourcePatternResolver()
                    .getResources("classpath*:topics/*.md")) {
                final String name = r.getFilename();
                if (name == null) continue;
                found.add(parse(name.substring(0, name.length() - 3),
                    new String(r.getInputStream().readAllBytes(), StandardCharsets.UTF_8)));
            }
        } catch (final IOException e) {
            throw new UncheckedIOException(e);
        }
        found.sort(LISTED);
        this.topics = List.copyOf(found);
    }

    /** @return every topic, in the {@link #LISTED} order */
    public List<Topic> all() {
        return topics;
    }

    /**
     * @return every topic under its religion: each of {@link #RELIGIONS} in order,
     *         empty or not, then {@code other} if any topic carries no known religion
     */
    public Map<String, List<Topic>> byReligion() {
        return byReligion(topics);
    }

    /**
     * @param theTopics the topics to group
     * @return each topic under its home religion and under every religion it is also
     *         listed under, in the order of {@link #byReligion()}
     */
    public static Map<String, List<Topic>> byReligion(final List<Topic> theTopics) {
        final Map<String, List<Topic>> groups = new LinkedHashMap<>();
        RELIGIONS.forEach(r -> groups.put(r, new ArrayList<>()));
        for (final Topic t : theTopics) {
            for (final String g : t.groups()) groups.computeIfAbsent(g, r -> new ArrayList<>()).add(t);
        }
        return groups;
    }

    /**
     * @param aSlug the URL segment
     * @return the topic, if there is one by that slug
     */
    public Optional<Topic> bySlug(final String aSlug) {
        return topics.stream().filter(t -> t.slug().equals(aSlug)).findFirst();
    }

    /**
     * @param aSlug the slug to give it
     * @param aText the draft's whole text
     * @return the topic the draft describes
     */
    static Topic parse(final String aSlug, final String aText) {
        final String[] lines = aText.split("\r?\n", -1);
        String kind = "doctrine";
        String religion = "other";
        String category = "";
        int order = 0;
        final List<String> also = new ArrayList<>();
        int start = 0;
        for (int i = 0; i < lines.length; i++) {
            final Matcher k = KIND.matcher(lines[i]);
            if (k.find() && KINDS.contains(k.group(1))) kind = k.group(1);
            final Matcher c = CATEGORY.matcher(lines[i]);
            if (c.find() && CATEGORIES.contains(c.group(1))) category = c.group(1);
            final Matcher o = ORDER.matcher(lines[i]);
            if (o.find()) order = Integer.parseInt(o.group(1));
            final Matcher m = RELIGION.matcher(lines[i]);
            if (m.find() && RELIGIONS.contains(m.group(1))) religion = m.group(1);
            final Matcher a = ALSO.matcher(lines[i]);
            if (a.find()) {
                final Matcher each = MARKED.matcher(a.group(1));
                while (each.find()) {
                    if (RELIGIONS.contains(each.group(1)) && !also.contains(each.group(1))) also.add(each.group(1));
                }
            }
            if (lines[i].equals("---")) { start = i + 1; break; }
        }
        String title = aSlug;
        final StringBuilder body = new StringBuilder();
        boolean titled = false;
        for (int i = start; i < lines.length; i++) {
            if (!titled && lines[i].startsWith("## ")) {
                title = lines[i].substring(3).strip();
                titled = true;
                continue;
            }
            body.append(lines[i]).append('\n');
        }
        also.remove(religion);
        return new Topic(aSlug, title, kind, religion, also, summary(body.toString()), body.toString().strip(),
            category, order);
    }

    /** @return the first paragraph as plain text, without a leading "Summary." */
    private static String summary(final String aBody) {
        for (final String p : aBody.strip().split("\n\\s*\n")) {
            if (p.isBlank() || p.startsWith("#")) continue;
            final String plain = p.replace('\n', ' ')
                .replaceAll("\\[([^\\]]+)]\\([^)]+\\)", "$1")
                .replace("**Summary.**", "").replace("*", "").replace("`", "").strip();
            return plain.length() > 240 ? plain.substring(0, plain.lastIndexOf(' ', 237)) + "…" : plain;
        }
        return "";
    }
}

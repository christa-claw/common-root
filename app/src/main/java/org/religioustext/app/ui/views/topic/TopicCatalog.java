// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Christa Claw
package org.religioustext.app.ui.views.topic;

import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The topics the site offers, read once at start-up from
 * {@code classpath:topics/<group>/*.md} (packed from {@code docs/topics/<group>/} by the
 * app pom), one folder for each URL group, as in {@code /topics/<group>/<slug>}.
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
 * <p>A topic has one home category, and may be listed under more:
 * {@code Category: **disciples**, **writers**} files John under the disciples, where his
 * breadcrumb points, and lists him among the New Testament writers too.
 *
 * <p>Topics are listed by title, except that a draft may set its place with
 * {@code Order: **1**}: topics with an order come first, lowest first, then the rest by
 * title. Since a group page shows each category's topics in this order, it is how a
 * category puts its own sequence first (Heavenly Father, Jesus Christ, Holy Spirit).
 * {@code Order: **last**} puts a topic after the rest instead, by title among those that
 * share it (Judas Iscariot, then Matthias, chosen in his place).
 *
 * <p>A topic may sit under another topic, its parent, named by slug:
 * {@code Parent: **holy-spirit**} puts Gifts of the Spirit under Holy Spirit, and
 * {@code Parent: **gifts-of-the-spirit**} puts Speaking in tongues under that, so the
 * topics form a tree of any depth. Any topic may be a parent, whatever its religion or
 * category. As with religions and categories, the first parent named is its home, where
 * its breadcrumb runs ({@link #trail}); any further parents list it under them too. A topic
 * whose own category is not that of its home parent's tree keeps its own place, card and
 * breadcrumb in its category, and is only listed under its parents: the Apostle stays among
 * the disciples and is listed under the five ministries too. Its address stays {@code /topics/<group>/<slug>}: the tree arranges the pages, it does not
 * move them. A parent that names no topic, or that would make a loop, is passed over.
 *
 * <p>A topic may have translations, {@code docs/topics/i18n/<slug>_<lang>.md} (packed as
 * {@code classpath:topics/i18n/}), each a whole draft in the same format. A translation
 * gives the page's title, summary and body in that language; everything else (kind,
 * religion, category, parents, order) is the English draft's. {@link #all(String)} is the
 * catalog as a reader of a language sees it: every topic, translated where a translation
 * exists, English where none does.
 *
 * <p>Pattern: Singleton (lazy holder) — the topics are fixed for the life of the jar.
 *
 * @author Christa Claw
 * @version 1.2.7-SNAPSHOT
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
     * @param order    its place before the topics listed by title, lowest first;
     *                 {@code 0} when it has none, {@value #LAST} to come after them
     *                 ({@link #LISTED})
     * @param alsoIn   the other categories it is listed under, beside its own
     * @param parents  the slugs of the topics it sits under, its home parent first;
     *                 empty for a topic at the top of the tree
     */
    public record Topic(String slug, String title, String kind, String religion, List<String> also,
                        String summary, String body, String category, int order, List<String> alsoIn,
                        List<String> parents) {

        /** Copies {@code also}, {@code alsoIn} and {@code parents}; a missing category is empty. */
        public Topic {
            also = List.copyOf(also);
            category = category == null ? "" : category;
            alsoIn = alsoIn == null ? List.of() : List.copyOf(alsoIn);
            parents = parents == null ? List.of() : List.copyOf(parents);
        }

        /**
         * A topic at the top of the tree.
         *
         * @param slug     the URL segment
         * @param title    the page heading
         * @param kind     one of {@link #KINDS}
         * @param religion its home religion
         * @param also     the other religions it is listed under
         * @param summary  the opening paragraph
         * @param body     the page's Markdown
         * @param category its category, or empty
         * @param order    its place, as for the canonical constructor
         * @param alsoIn   the other categories it is listed under
         */
        public Topic(final String slug, final String title, final String kind, final String religion,
                     final List<String> also, final String summary, final String body, final String category,
                     final int order, final List<String> alsoIn) {
            this(slug, title, kind, religion, also, summary, body, category, order, alsoIn, List.of());
        }

        /** @return the slug of its home parent, or empty when it sits at the top */
        public String parent() {
            return parents.isEmpty() ? "" : parents.get(0);
        }

        /**
         * A topic in one category.
         *
         * @param slug     the URL segment
         * @param title    the page heading
         * @param kind     one of {@link #KINDS}
         * @param religion its home religion
         * @param also     the other religions it is listed under
         * @param summary  the opening paragraph
         * @param body     the page's Markdown
         * @param category its category, or empty
         * @param order    its place, as for the canonical constructor
         */
        public Topic(final String slug, final String title, final String kind, final String religion,
                     final List<String> also, final String summary, final String body, final String category,
                     final int order) {
            this(slug, title, kind, religion, also, summary, body, category, order, List.of());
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
            this(slug, title, kind, religion, also, summary, body, "", 0, List.of());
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
            this(slug, title, kind, religion, also, summary, body, category, 0, List.of());
        }

        /**
         * @param aCategory one of {@link #CATEGORIES}, or empty for "More topics"
         * @return whether a group page shows it under that heading: its own category,
         *         or one it is also listed under
         */
        public boolean shownUnder(final String aCategory) {
            return category.equals(aCategory) || !aCategory.isEmpty() && alsoIn.contains(aCategory);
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
        "patriarchs", "tribes", "prophets", "hebrew-writers", "writers", "disciples", "people", "traditions");

    /**
     * The categories a religion's page shows after all its others, in this order: those
     * whose topics are all borrowed from another tradition and would otherwise crowd the
     * top of its page (the twelve tribes on Christianity's, the writers of the Hebrew
     * Bible on every page but Judaism's, the New Testament writers and the disciples on
     * Islam's).
     */
    private static final Map<String, List<String>> SHOWN_LAST = Map.of(
        "christianity", List.of("tribes", "hebrew-writers"),
        "islam", List.of("hebrew-writers", "writers", "disciples"),
        "lds", List.of("hebrew-writers"));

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

    private static final Pattern CATEGORY = Pattern.compile("Category:((?:[\\s,]*\\*\\*[\\w-]+\\*\\*)+)");
    private static final Pattern CATEGORY_NAME = Pattern.compile("\\*\\*([\\w-]+)\\*\\*");

    private static final Pattern PARENT = Pattern.compile("Parent:((?:[\\s,]*\\*\\*[\\w-]+\\*\\*)+)");

    private static final Pattern ORDER = Pattern.compile("Order: \\*\\*(\\d{1,4}|last)\\*\\*");

    /** {@link Topic#order()} of a topic listed after those listed by title ({@code Order: **last**}). */
    public static final int LAST = -1;

    /**
     * The order topics are listed in: those with an {@link Topic#order()} first, lowest
     * first, then the rest, then those set {@link #LAST}; each by title where the order ties.
     */
    static final Comparator<Topic> LISTED = Comparator
        .comparingLong((final Topic t) -> t.order() > 0 ? t.order() : t.order() == LAST ? Long.MAX_VALUE : Integer.MAX_VALUE)
        .thenComparing(Topic::title);

    private static final Pattern KIND = Pattern.compile("Kind: \\*\\*(\\w+)\\*\\*");

    /** The traditions topics are grouped under, oldest first. */
    public static final List<String> RELIGIONS = List.of("judaism", "christianity", "islam", "lds");

    private static final Pattern RELIGION = Pattern.compile("Religion: \\*\\*(\\w+)\\*\\*");
    private static final Pattern ALSO = Pattern.compile("Also:((?:[\\s,]*\\*\\*\\w+\\*\\*)+)");
    private static final Pattern MARKED = Pattern.compile("\\*\\*(\\w+)\\*\\*");

    private final List<Topic> topics;
    /** Language, then slug: the translated topics. */
    private final Map<String, Map<String, Topic>> translations;
    /** Language: {@link #all(String)}, made once per language. */
    private final Map<String, List<Topic>> byLanguage;

    /** A translation's file name: {@code <slug>_<lang>.md}. */
    private static final Pattern TRANSLATION = Pattern.compile("^([a-z0-9-]+)_([a-z]{2,3})\\.md$");

    /** @return the catalog, loaded on first use */
    public static TopicCatalog shared() {
        return Holder.INSTANCE;
    }

    /** Loads every topic on the classpath. */
    private TopicCatalog() {
        final List<Topic> found = new ArrayList<>();
        drafts().values().forEach(found::addAll);
        found.sort(LISTED);
        this.topics = List.copyOf(found);
        this.translations = translate(this.topics, translationDrafts());
        final Map<String, List<Topic>> langs = new LinkedHashMap<>();
        translations.forEach((lang, bySlug) -> langs.put(lang,
            topics.stream().map(t -> bySlug.getOrDefault(t.slug(), t)).toList()));
        this.byLanguage = Collections.unmodifiableMap(langs);
    }

    /**
     * @return each translation's file name and text, {@code classpath:topics/i18n/<slug>_<lang>.md}
     * @throws UncheckedIOException if one cannot be read
     */
    static Map<String, String> translationDrafts() {
        final Map<String, String> found = new LinkedHashMap<>();
        try {
            for (final Resource r : new PathMatchingResourcePatternResolver()
                    .getResources("classpath*:topics/i18n/*_*.md")) {
                if (r.getFilename() == null) continue;
                found.put(r.getFilename(), new String(r.getInputStream().readAllBytes(), StandardCharsets.UTF_8));
            }
        } catch (final IOException e) {
            throw new UncheckedIOException(e);
        }
        return found;
    }

    /**
     * @param theTopics the English topics
     * @param theDrafts translation drafts by file name, {@code <slug>_<lang>.md}
     * @return language, then slug: each translated topic, the English topic with the
     *         translation's title, summary and body. A file whose slug names no topic, or
     *         whose name does not match, is passed over
     */
    static Map<String, Map<String, Topic>> translate(final List<Topic> theTopics, final Map<String, String> theDrafts) {
        final Map<String, Map<String, Topic>> out = new LinkedHashMap<>();
        theDrafts.forEach((name, text) -> {
            final Matcher m = TRANSLATION.matcher(name);
            if (!m.matches()) return;
            final String slug = m.group(1);
            final String lang = m.group(2);
            theTopics.stream().filter(t -> t.slug().equals(slug)).findFirst().ifPresent(en -> {
                final Topic tr = parse(slug, text);
                out.computeIfAbsent(lang, l -> new LinkedHashMap<>()).put(slug, new Topic(en.slug(), tr.title(),
                    en.kind(), en.religion(), en.also(), tr.summary(), tr.body(), en.category(), en.order(),
                    en.alsoIn(), en.parents()));
            });
        });
        return out;
    }

    /**
     * @param aLang a language code, {@code fi}; English or unknown gives the English topics
     * @return every topic as a reader of that language sees it: translated where a
     *         translation exists, else English; in the {@link #LISTED} order of the English
     */
    public List<Topic> all(final String aLang) {
        return aLang == null ? topics : byLanguage.getOrDefault(aLang, topics);
    }

    /**
     * @param aTopic a topic
     * @param aLang  a language code
     * @return the topic in that language if it has a translation, else as it is
     */
    public Topic in(final Topic aTopic, final String aLang) {
        if (aLang == null) return aTopic;
        return translations.getOrDefault(aLang, Map.of()).getOrDefault(aTopic.slug(), aTopic);
    }

    /**
     * @param aSlug a topic's slug
     * @param aLang a language code
     * @return whether the topic has a translation in that language
     */
    public boolean translated(final String aSlug, final String aLang) {
        return aLang != null && translations.getOrDefault(aLang, Map.of()).containsKey(aSlug);
    }

    /**
     * @return the URL groups, each a folder of drafts: {@link #RELIGIONS}, then
     *         {@value TopicPaths#ACROSS}
     */
    static List<String> folders() {
        final List<String> folders = new ArrayList<>(RELIGIONS);
        folders.add(TopicPaths.ACROSS);
        return folders;
    }

    /**
     * Reads the drafts folder by folder, {@code classpath:topics/<group>/*.md}, as the
     * app pom packs them from {@code docs/topics/<group>/}. The folder is the draft's
     * URL group, for the reader of the sources; the slug alone finds the page.
     *
     * @return each folder's drafts, in {@link #folders()} order
     * @throws UncheckedIOException if a draft cannot be read
     */
    static Map<String, List<Topic>> drafts() {
        final Map<String, List<Topic>> byFolder = new LinkedHashMap<>();
        final PathMatchingResourcePatternResolver resolver = new PathMatchingResourcePatternResolver();
        try {
            for (final String folder : folders()) {
                final List<Topic> inFolder = new ArrayList<>();
                for (final Resource r : resolver.getResources("classpath*:topics/" + folder + "/*.md")) {
                    final String name = r.getFilename();
                    if (name == null) continue;
                    inFolder.add(parse(name.substring(0, name.length() - 3),
                        new String(r.getInputStream().readAllBytes(), StandardCharsets.UTF_8)));
                }
                byFolder.put(folder, inFolder);
            }
        } catch (final IOException e) {
            throw new UncheckedIOException(e);
        }
        return byFolder;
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
     * @param aTopic a topic
     * @return the topics above it, from the top of the tree down to its home parent;
     *         empty for a topic at the top. The walk stops at a parent that names no
     *         topic, or one already passed, so a loop cannot run forever
     */
    public List<Topic> ancestors(final Topic aTopic) {
        return ancestors(aTopic, topics);
    }

    /**
     * @param aTopic    a topic
     * @param theTopics the topics its parents are looked up in
     * @return as {@link #ancestors(Topic)}, looking up only in {@code theTopics}
     */
    static List<Topic> ancestors(final Topic aTopic, final List<Topic> theTopics) {
        final List<Topic> up = new ArrayList<>();
        final Set<String> seen = new HashSet<>(List.of(aTopic.slug()));
        Topic at = aTopic;
        while (!at.parent().isEmpty() && seen.add(at.parent())) {
            final String parent = at.parent();
            final Optional<Topic> next = theTopics.stream().filter(t -> t.slug().equals(parent)).findFirst();
            if (next.isEmpty()) break;
            at = next.get();
            up.add(0, at);
        }
        return up;
    }

    /**
     * @param aTopic a topic
     * @return the ancestors its breadcrumb runs through: as {@link #ancestors(Topic)}, or none
     *         if it keeps its own place in another category
     */
    public List<Topic> trail(final Topic aTopic) {
        return home(aTopic, topics);
    }

    /**
     * @param aTopic    a topic
     * @param theTopics the topics its parents are looked up in
     * @return its ancestors if it lives in its home parent's tree, that is, it has no category
     *         of its own or is shown under the category of the tree's top topic; else none
     */
    static List<Topic> home(final Topic aTopic, final List<Topic> theTopics) {
        final List<Topic> up = ancestors(aTopic, theTopics);
        if (up.isEmpty() || aTopic.category().isEmpty() || aTopic.shownUnder(up.get(0).category())) return up;
        return List.of();
    }

    /**
     * @param aTopic a topic
     * @return the topics that name it as a parent, home or not, in the {@link #LISTED} order
     */
    public List<Topic> childrenOf(final Topic aTopic) {
        return children(aTopic, topics);
    }

    /**
     * @param aTopic    a topic
     * @param theTopics the topics to look among
     * @return those of {@code theTopics} that name it as a parent, in their order; never itself
     */
    static List<Topic> children(final Topic aTopic, final List<Topic> theTopics) {
        return theTopics.stream()
            .filter(t -> !t.slug().equals(aTopic.slug()) && t.parents().contains(aTopic.slug())).toList();
    }

    /**
     * @param aTopic    a topic
     * @param theTopics the topics a page lists
     * @return whether it lives in its home parent's tree there ({@link #home}), so the page
     *         shows it under that parent instead of on its own; a topic that keeps its own
     *         place in another category is listed under its parents and has its own card too
     */
    static boolean nestedIn(final Topic aTopic, final List<Topic> theTopics) {
        return !home(aTopic, theTopics).isEmpty();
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
        final List<String> alsoIn = new ArrayList<>();
        int order = 0;
        final List<String> also = new ArrayList<>();
        final List<String> parents = new ArrayList<>();
        int start = 0;
        for (int i = 0; i < lines.length; i++) {
            final Matcher k = KIND.matcher(lines[i]);
            if (k.find() && KINDS.contains(k.group(1))) kind = k.group(1);
            final Matcher c = CATEGORY.matcher(lines[i]);
            if (c.find()) {
                final Matcher each = CATEGORY_NAME.matcher(c.group(1));
                while (each.find()) {
                    final String name = each.group(1);
                    if (!CATEGORIES.contains(name)) continue;
                    if (category.isEmpty()) category = name;
                    else if (!name.equals(category) && !alsoIn.contains(name)) alsoIn.add(name);
                }
            }
            final Matcher up = PARENT.matcher(lines[i]);
            if (up.find()) {
                final Matcher each = CATEGORY_NAME.matcher(up.group(1));
                while (each.find()) {
                    if (!each.group(1).equals(aSlug) && !parents.contains(each.group(1))) parents.add(each.group(1));
                }
            }
            final Matcher o = ORDER.matcher(lines[i]);
            if (o.find()) order = "last".equals(o.group(1)) ? LAST : Integer.parseInt(o.group(1));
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
            category, order, alsoIn, parents);
    }

    /** @return the first paragraph as plain text, without a leading "Summary." */
    private static String summary(final String aBody) {
        for (final String p : aBody.strip().split("\n\\s*\n")) {
            if (p.isBlank() || p.startsWith("#")) continue;
            final String plain = p.replace('\n', ' ')
                .replaceAll("\\[([^\\]]+)]\\([^)]+\\)", "$1")
                .replaceFirst("^\\*\\*[^*]{1,40}?[.:：。।]\\*\\*\\s*", "")   // its label: **Summary.**, **Tiivistelmä.**
                .replace("*", "").replace("`", "").strip();
            if (plain.length() <= 240) return plain;
            final int space = plain.lastIndexOf(' ', 237);   // Chinese and Japanese have none: cut where it falls
            return plain.substring(0, space > 120 ? space : 237) + "…";
        }
        return "";
    }
}

// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Christa Claw
package org.religioustext.app.api;

import com.vaadin.flow.i18n.I18NProvider;
import org.religioustext.app.i18n.LocaleUtil;
import org.religioustext.app.ui.views.topic.TopicCatalog;
import org.religioustext.app.ui.views.topic.TopicCatalog.Topic;
import org.religioustext.app.ui.views.topic.TopicLineage;
import org.religioustext.app.ui.views.topic.TopicMarkdown;
import org.religioustext.app.ui.views.topic.TopicMarkdown.Block;
import org.religioustext.app.ui.views.topic.TopicMarkdown.Run;
import org.religioustext.app.ui.views.topic.TopicPaths;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ConcurrentHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

/**
 * {@code GET /api/v1/topics} and {@code GET /api/v1/topics/{slug}} — the website's
 * Topics section ({@code /topics}) for API clients, first of all the phone app,
 * which draws the pages itself and keeps them for reading offline.
 *
 * <p>There is one source: the drafts {@link TopicCatalog} loads, read by
 * {@link TopicMarkdown} — the website renders {@link TopicMarkdown#toHtml}, this
 * route returns {@link TopicMarkdown#toBlocks} from the same walk over the lines,
 * so a fix to a draft reaches site and app with the same deploy.
 *
 * <p>Each topic carries a {@code version} (a digest of what this route serves for
 * it, computed once at start-up) and the index one for the whole set, so a client holding a copy can tell whether it
 * is stale without fetching the page again. The same value is the {@code ETag};
 * a matching {@code If-None-Match} is a 304.
 *
 * <p>{@code lang} translates the names of the groups and kinds
 * ({@code topics.religion.*}, {@code topics.kind.*}), and gives a topic's title, summary
 * and page in that language where it has a translation ({@link TopicCatalog#all(String)}),
 * else in English. Each topic's {@code language} says which: {@code en}, or the language
 * of its translation, which has not been checked by a native speaker.
 *
 * @author Christa Claw
 * @version 1.2.0-SNAPSHOT
 * @since 1.2.0
 */
@RestController
@RequestMapping("/api/v1")
public class ApiTopicController {

    /** The language the topic pages are written in. */
    static final String CONTENT_LANGUAGE = "en";

    private static final String READER = "/reader?";

    private final I18NProvider translations;
    private final List<Topic> topics;
    private final Function<String, Optional<String>> lineage;
    private final Map<String, String> versions = new LinkedHashMap<>();
    /** The topics as a reader of a language sees them, translated where they can be. */
    private final Function<String, List<Topic>> inLanguage;
    /** The English topics by slug: a topic not among them is a translation. */
    private final Map<String, Topic> english = new LinkedHashMap<>();
    /** Each translation's version, {@code <lang>/<slug>}, made on first use. */
    private final Map<String, String> translatedVersions = new ConcurrentHashMap<>();

    /**
     * @param aTranslations the site's translations, for group and kind names
     */
    @Autowired
    public ApiTopicController(final I18NProvider aTranslations) {
        this(aTranslations, TopicCatalog.shared().all(), TopicLineage.shared()::of, TopicCatalog.shared()::all);
    }

    /**
     * @param aTranslations the translations
     * @param theTopics     the topics to serve, in the catalog's listed order
     * @param aLineage      a religion's line from Abraham, as Markdown, if it has one
     */
    ApiTopicController(final I18NProvider aTranslations, final List<Topic> theTopics,
                       final Function<String, Optional<String>> aLineage) {
        this(aTranslations, theTopics, aLineage, lang -> theTopics);
    }

    /**
     * @param aTranslations the translations
     * @param theTopics     the topics to serve, in the catalog's listed order
     * @param aLineage      a religion's line from Abraham, as Markdown, if it has one
     * @param anInLanguage  the topics as a reader of a language sees them, in the same order
     */
    ApiTopicController(final I18NProvider aTranslations, final List<Topic> theTopics,
                       final Function<String, Optional<String>> aLineage,
                       final Function<String, List<Topic>> anInLanguage) {
        this.translations = aTranslations;
        this.topics = List.copyOf(theTopics);
        this.lineage = aLineage;
        this.inLanguage = anInLanguage;
        for (final Topic t : this.topics) {
            versions.put(t.slug(), version(t));
            english.put(t.slug(), t);
        }
    }

    /** @return the topics in a language, translated where they can be */
    private List<Topic> in(final Locale aLocale) {
        return inLanguage.apply(aLocale.getLanguage());
    }

    /** @return whether a topic, as served, is a translation rather than the English */
    private boolean translated(final Topic aTopic) {
        return english.get(aTopic.slug()) != aTopic;
    }

    /** @return the language a topic is served in: {@code en}, or its translation's */
    private String languageOf(final Topic aTopic, final Locale aLocale) {
        return translated(aTopic) ? aLocale.getLanguage() : CONTENT_LANGUAGE;
    }

    /** @return the version of a topic as served: the English one's, or its translation's */
    private String versionOf(final Topic aTopic, final Locale aLocale) {
        if (!translated(aTopic)) return versions.get(aTopic.slug());
        return translatedVersions.computeIfAbsent(aLocale.getLanguage() + "/" + aTopic.slug(), k -> version(aTopic));
    }

    /**
     * Every topic, and the groups the website shows them in.
     *
     * @param aLang        optional language tag for the names; English when absent or unknown
     * @param anIfNoneMatch the client's last {@code ETag}, if any
     * @return the index, or 304 when the client's copy is current
     */
    @GetMapping(value = "/topics", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Object> index(@RequestParam(value = "lang", required = false) final String aLang,
                                        @RequestHeader(value = "If-None-Match", required = false)
                                        final String anIfNoneMatch) {
        final Locale locale = locale(aLang);
        final List<Map<String, Object>> list = new ArrayList<>();
        final StringBuilder all = new StringBuilder(locale.getLanguage());
        final List<Topic> shown = in(locale);
        for (final Topic t : shown) {
            list.add(summary(t, locale));
            all.append('|').append(versionOf(t, locale));
        }
        final List<Map<String, Object>> groups = new ArrayList<>();
        TopicCatalog.byReligion(shown).forEach((religion, held) -> {
            final Map<String, Object> g = new LinkedHashMap<>();
            g.put("religion", religion);
            g.put("name", t(locale, "topics.religion." + religion));
            g.put("href", TopicPaths.groupHref(religion));
            g.put("topics", held.stream().map(Topic::slug).toList());
            // the order its screen shows the categories in; part of the version, so a change reaches the phone
            g.put("categories", TopicCatalog.categoriesFor(religion));
            all.append('|').append(String.join(",", TopicCatalog.categoriesFor(religion)));
            lineage.apply(religion).ifPresent(md -> {
                g.put("lineage", TopicMarkdown.toBlocks(md, 0).stream().map(ApiTopicController::block).toList());
                all.append('|').append(digest(md));
            });
            groups.add(g);
        });
        final Map<String, String> kinds = new LinkedHashMap<>();
        for (final String k : TopicCatalog.KINDS) kinds.put(k, t(locale, "topics.kind." + k));
        final Map<String, String> categories = new LinkedHashMap<>();
        for (final String c : TopicCatalog.CATEGORIES) categories.put(c, t(locale, "topics.category." + c));

        final String version = digest(all.toString());
        final Map<String, Object> body = new LinkedHashMap<>();
        body.put("lang", locale.getLanguage());
        body.put("language", CONTENT_LANGUAGE);
        body.put("version", version);
        body.put("kinds", kinds);
        body.put("categories", categories);
        body.put("groups", groups);
        body.put("topics", list);
        return ok(version, anIfNoneMatch, body);
    }

    /**
     * One topic, its page as blocks.
     *
     * @param aSlug         the topic's slug
     * @param aLang         optional language tag for the names; English when absent or unknown
     * @param anIfNoneMatch the client's last {@code ETag}, if any
     * @return the topic, 304 when the client's copy is current, or 404 {@code unknown_topic}
     */
    @GetMapping(value = "/topics/{slug}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Object> topic(@PathVariable("slug") final String aSlug,
                                        @RequestParam(value = "lang", required = false) final String aLang,
                                        @RequestHeader(value = "If-None-Match", required = false)
                                        final String anIfNoneMatch) {
        final Optional<Topic> found = in(locale(aLang)).stream().filter(t -> t.slug().equals(aSlug)).findFirst();
        if (found.isEmpty()) {
            return ResponseEntity.status(404).contentType(MediaType.APPLICATION_JSON)
                .body(ApiError.of(404, "unknown_topic", "No topic '" + aSlug + "'. See /api/v1/topics.", "topics"));
        }
        final Topic topic = found.get();
        final Locale locale = locale(aLang);
        final Map<String, Object> body = summary(topic, locale);
        body.put("kindName", t(locale, "topics.kind." + topic.kind()));
        body.put("religionName", t(locale, "topics.religion." + topic.religion()));
        body.put("lang", locale.getLanguage());
        body.put("blocks", TopicMarkdown.toBlocks(topic.body(), 1).stream().map(ApiTopicController::block).toList());
        // the version is the page's; the names follow lang, so the ETag carries both
        return ok(versionOf(topic, locale) + "-" + locale.getLanguage(), anIfNoneMatch, body);
    }

    /**
     * @return a topic's index entry: what a list of topics shows, its version, and the
     *         language it is served in ({@code language}; {@code translated} when that is a
     *         translation, not checked by a native speaker)
     */
    private Map<String, Object> summary(final Topic aTopic, final Locale aLocale) {
        final Map<String, Object> m = new LinkedHashMap<>();
        m.put("slug", aTopic.slug());
        m.put("title", aTopic.title());
        m.put("kind", aTopic.kind());
        m.put("religion", aTopic.religion());
        m.put("also", aTopic.also());
        m.put("category", aTopic.category());
        if (!aTopic.alsoIn().isEmpty()) m.put("alsoIn", aTopic.alsoIn());
        if (!aTopic.parents().isEmpty()) m.put("parents", aTopic.parents());
        m.put("summary", aTopic.summary());
        m.put("href", TopicPaths.href(aTopic));
        m.put("version", versionOf(aTopic, aLocale));
        m.put("language", languageOf(aTopic, aLocale));
        if (translated(aTopic)) m.put("translated", true);
        return m;
    }

    /**
     * @param aBlock a block of the page
     * @return it as JSON: {@code type}, then {@code level} for a heading or
     *         {@code depth} for a list item, then {@code runs} (none for a rule)
     */
    static Map<String, Object> block(final Block aBlock) {
        final Map<String, Object> m = new LinkedHashMap<>();
        m.put("type", aBlock.type());
        if (TopicMarkdown.HEADING.equals(aBlock.type())) m.put("level", aBlock.level());
        if (TopicMarkdown.ITEM.equals(aBlock.type())) m.put("depth", aBlock.level());
        if (!TopicMarkdown.RULE.equals(aBlock.type())) {
            m.put("runs", aBlock.runs().stream().map(ApiTopicController::run).toList());
        }
        return m;
    }

    /**
     * @param aRun a run of text
     * @return it as JSON: {@code text}, then only the styles it has, and its {@code link}
     */
    static Map<String, Object> run(final Run aRun) {
        final Map<String, Object> m = new LinkedHashMap<>();
        m.put("text", aRun.text());
        if (aRun.bold()) m.put("bold", true);
        if (aRun.italic()) m.put("italic", true);
        if (aRun.code()) m.put("code", true);
        if (aRun.href() != null) m.put("link", link(aRun.href()));
        return m;
    }

    /**
     * A link, with a reader link's place spelled out so a client can open it
     * natively: {@code ref} is the link-format reference of the first column
     * ({@code DEU.6.4-9}, {@code Q.2.255}) and {@code src} its edition token
     * ({@code q-en}), when the link names one.
     *
     * @param anHref a link target, site-relative for the site's own pages
     * @return {@code href}, and {@code ref}/{@code src} for a reader link
     */
    static Map<String, Object> link(final String anHref) {
        final Map<String, Object> m = new LinkedHashMap<>();
        m.put("href", anHref);
        if (anHref.startsWith(READER)) {
            for (final String pair : anHref.substring(READER.length()).split("&")) {
                final int eq = pair.indexOf('=');
                if (eq <= 0) continue;
                final String key = pair.substring(0, eq);
                final String value = URLDecoder.decode(pair.substring(eq + 1), StandardCharsets.UTF_8);
                if ("c1.ref".equals(key)) m.put("ref", value);
                if ("c1.src".equals(key)) m.put("src", value);
            }
        }
        return m;
    }

    /**
     * A digest of what the API serves for a topic — its fields and its page as blocks,
     * not the draft's text — so it changes when a draft does and also when the way
     * drafts are read does (a fix in {@link TopicMarkdown}), and a client's kept copy
     * is never left stale by a deploy.
     *
     * @param aTopic a topic
     * @return a short digest, 16 hex digits
     */
    static String version(final Topic aTopic) {
        return digest(String.join("\u0000", aTopic.slug(), aTopic.title(), aTopic.kind(), aTopic.religion(),
            String.join(",", aTopic.also()), aTopic.category(), String.join(",", aTopic.alsoIn()),
            String.join(",", aTopic.parents()), aTopic.summary(),
            TopicMarkdown.toBlocks(aTopic.body(), 1).toString()));
    }

    private static String digest(final String aText) {
        try {
            final byte[] hash = MessageDigest.getInstance("SHA-256").digest(aText.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash, 0, 8);
        } catch (final NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is always present", e);
        }
    }

    private static Locale locale(final String aLang) {
        final Locale l = LocaleUtil.fromTag(aLang);
        return l == null ? LocaleUtil.EN : l;
    }

    private String t(final Locale aLocale, final String aKey) {
        return translations.getTranslation(aKey, aLocale);
    }

    /** 200 with the version as {@code ETag}, or 304 when the client already holds it. */
    private static ResponseEntity<Object> ok(final String aVersion, final String anIfNoneMatch, final Object aBody) {
        final String etag = "\"" + aVersion + "\"";
        // drafts change only with a deploy; a short cache, then a cheap revalidation
        final CacheControl cache = CacheControl.maxAge(Duration.ofMinutes(10)).cachePublic();
        if (anIfNoneMatch != null && anIfNoneMatch.contains(etag)) {
            return ResponseEntity.status(HttpStatus.NOT_MODIFIED).eTag(etag).cacheControl(cache).build();
        }
        return ResponseEntity.ok().eTag(etag).cacheControl(cache).body(aBody);
    }
}

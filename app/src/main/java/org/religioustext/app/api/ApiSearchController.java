// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Christa Claw
package org.religioustext.app.api;

import org.religioustext.app.service.ApiCorpusService;
import org.religioustext.app.service.SearchService;
import org.religioustext.app.service.SearchService.CommentHit;
import org.religioustext.app.service.SearchService.Results;
import org.religioustext.app.service.SearchService.VerseHit;
import org.religioustext.app.ui.views.reader.SourceRow;
import org.religioustext.app.web.CorpusDownloadController;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import jakarta.servlet.http.HttpServletRequest;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * {@code GET /api/v1/search?q=…&limit=…} — the website's full-text search
 * (the reader's 🔍 dialog) for API clients, first of all the phone app. It is
 * {@link SearchService} as the web uses it: one hit per verse (the editions
 * folded together), and the public, approved comments that match, each bucket
 * with its estimated total.
 *
 * <p>Vocabulary is the reader's, as on every route: a verse hit carries the
 * edition's {@code token} and a link-format {@code ref} ({@code JHN.3.16},
 * {@code Q.2.255}), so it opens with {@code /texts/{token}/{ref}}.
 * {@code snippet} is the verse with the matched words wrapped in
 * {@code <mark>…</mark>}; nothing else in it is markup.
 *
 * <p>A licensed edition's verse is returned only to the app (the
 * {@link AppReadPolicy#CLIENT_HEADER} header), which reads those editions
 * anyway; anyone else gets public-domain hits only. Search is one verse per
 * hit, so it is not counted against the app's daily licensed passages.
 *
 * <p>Meilisearch down or unreachable is a 503 {@code search_unavailable}.
 *
 * @author Christa Claw
 * @version 1.2.0-SNAPSHOT
 * @since 1.2.0
 */
@RestController
@RequestMapping("/api/v1")
public class ApiSearchController {

    static final int DEFAULT_LIMIT = 20;
    static final int MAX_LIMIT = 50;
    static final int MAX_QUERY = 200;

    private final SearchService search;
    private final ApiCorpusService corpus;

    public ApiSearchController(final SearchService aSearch, final ApiCorpusService aCorpus) {
        this.search = aSearch;
        this.corpus = aCorpus;
    }

    /**
     * @param aQuery   the words to look for
     * @param aLimit   hits per bucket, 1–50 (20)
     * @param aRequest whether the caller is the app
     * @return verses and comments, or an {@link ApiError}
     */
    @GetMapping(value = "/search", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Object> search(@RequestParam(value = "q", required = false) final String aQuery,
                                         @RequestParam(value = "limit", required = false) final Integer aLimit,
                                         final HttpServletRequest aRequest) {
        final String q = aQuery == null ? "" : aQuery.trim();
        if (q.isEmpty()) return error(400, "missing_query", "Say what to search for with ?q=.");
        if (q.length() > MAX_QUERY) return error(400, "query_too_long",
            "A search is at most " + MAX_QUERY + " characters.");
        final int limit = aLimit == null ? DEFAULT_LIMIT : aLimit;
        if (limit < 1 || limit > MAX_LIMIT) return error(400, "bad_limit",
            "limit is 1 to " + MAX_LIMIT + ".");

        final Results r;
        try {
            r = search.search(q, limit);
        } catch (final SearchService.SearchUnavailableException e) {
            return error(503, "search_unavailable", "Search is not available just now. Try again later.");
        }
        final boolean app = AppReadPolicy.APP_CLIENT.equals(aRequest.getHeader(AppReadPolicy.CLIENT_HEADER));

        final List<Map<String, Object>> verses = new ArrayList<>();
        for (final VerseHit h : r.verses()) {
            final SourceRow row = corpus.resolve(h.sourceId());
            if (row == null) continue; // an edition the index still has but the catalogue no longer does
            if (!app && !CorpusDownloadController.isPublicDomain(row.license())) continue;
            verses.add(verse(h, row));
        }
        final List<Map<String, Object>> comments = new ArrayList<>();
        for (final CommentHit c : r.comments()) comments.add(comment(c));

        final Map<String, Object> body = new LinkedHashMap<>();
        body.put("query", r.query());
        body.put("verses", verses);
        body.put("verseTotal", r.verseTotal());
        body.put("comments", comments);
        body.put("commentTotal", r.commentTotal());
        // the index changes with a deploy or a new comment; a short private cache spares a retyped query
        return ResponseEntity.ok().cacheControl(CacheControl.maxAge(java.time.Duration.ofMinutes(5)).cachePrivate())
            .body(body);
    }

    static Map<String, Object> verse(final VerseHit h, final SourceRow aRow) {
        final Map<String, Object> m = new LinkedHashMap<>();
        m.put("ref", linkRef(h));
        m.put("token", ApiTextController.token(aRow));
        m.put("abbreviation", aRow.abbreviation());
        m.put("type", aRow.type());
        m.put("language", aRow.language());
        m.put("direction", ApiTextController.direction(aRow));
        m.put("book", h.bookCode());
        m.put("bookName", h.bookName());
        m.put("chapter", h.quran() ? Integer.parseInt(h.bookCode()) : h.chapter());
        m.put("verse", h.verse());
        m.put("text", h.text());
        m.put("snippet", h.snippet());
        return m;
    }

    static Map<String, Object> comment(final CommentHit c) {
        final Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", c.id());
        m.put("kind", "user".equals(c.authorType()) ? "personal" : "channel");
        m.put("refs", c.refs());
        m.put("body", c.content());
        m.put("snippet", c.snippet());
        return m;
    }

    /**
     * The index keys a Qur'an ayah as {@code surah.1.ayah} (the surah number as the book, one
     * "chapter"); the reader and the API address it as {@code Q.surah.ayah}.
     */
    static String linkRef(final VerseHit h) {
        return h.quran() ? "Q." + h.bookCode() + "." + h.verse() : h.bookCode() + "." + h.chapter() + "." + h.verse();
    }

    private static ResponseEntity<Object> error(final int aStatus, final String aSlug, final String aMessage) {
        return ResponseEntity.status(aStatus).contentType(MediaType.APPLICATION_JSON)
            .body(ApiError.of(aStatus, aSlug, aMessage, "search"));
    }
}

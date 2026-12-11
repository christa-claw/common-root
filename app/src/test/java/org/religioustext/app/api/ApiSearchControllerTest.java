// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Christa Claw
package org.religioustext.app.api;

import org.junit.jupiter.api.Test;
import org.religioustext.app.service.ApiCorpusService;
import org.religioustext.app.service.SearchService;
import org.religioustext.app.service.SearchService.CommentHit;
import org.religioustext.app.service.SearchService.Results;
import org.religioustext.app.service.SearchService.VerseHit;
import org.religioustext.app.ui.views.reader.SourceRow;
import org.springframework.mock.web.MockHttpServletRequest;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** The route's contract, against hand-rolled search and catalogue services (no Meilisearch, no BaseX). */
class ApiSearchControllerTest {

    private static final Map<String, String[]> ROWS = Map.of(
        "bible-web", new String[] {"bible-web", "World English Bible", "WEB", "ltr", "Public Domain", "", "bible", "en"},
        "bible-niv-2011", new String[] {"bible-niv-2011", "New International Version", "NIV", "ltr", "© Biblica", "", "bible", "en"},
        "quran-en-yusufali", new String[] {"quran-en-yusufali", "Yusuf Ali", "Q-YA", "ltr", "Public Domain", "", "quran", "en"});

    private static ApiSearchController controller(final Results theResults) {
        final SearchService search = new SearchService(null, null, null) {
            @Override public Results search(final String aQuery, final int aLimit) {
                if ("down".equals(aQuery)) throw new SearchUnavailableException("down", null);
                return theResults;
            }
        };
        final ApiCorpusService corpus = new ApiCorpusService(null, null, null, null) {
            @Override public SourceRow resolve(final String aToken) { return SourceRow.of(ROWS.get(aToken)); }
        };
        return new ApiSearchController(search, corpus);
    }

    private static VerseHit hit(final String aSource, final String aBook, final int aChapter, final int aVerse) {
        return new VerseHit(aBook + "." + aChapter + "." + aVerse, "bible", aBook, "Book", aChapter, aVerse,
            "text", "a <mark>text</mark>", aBook.chars().allMatch(Character::isDigit), aSource, "", "en");
    }

    private static final Results RESULTS = new Results("love",
        List.of(hit("bible-web", "JHN", 3, 16), hit("bible-niv-2011", "ROM", 5, 8),
                hit("quran-en-yusufali", "2", 1, 255), hit("bible-gone", "GEN", 1, 1)), 4,
        List.of(new CommentHit("cmt-1", "body", "<mark>body</mark>", "user", List.of("JHN.3.16"))), 1);

    @Test
    @SuppressWarnings("unchecked")
    void appGetsEveryEditionInReaderVocabulary() {
        final MockHttpServletRequest req = new MockHttpServletRequest();
        req.addHeader(AppReadPolicy.CLIENT_HEADER, AppReadPolicy.APP_CLIENT);
        final var res = controller(RESULTS).search("love", null, req);
        assertThat(res.getStatusCode().value()).isEqualTo(200);
        final Map<String, Object> body = (Map<String, Object>) res.getBody();
        final var verses = (List<Map<String, Object>>) body.get("verses");
        // the edition the catalogue no longer has is left out
        assertThat(verses).extracting(m -> m.get("ref")).containsExactly("JHN.3.16", "ROM.5.8", "Q.2.255");
        assertThat(verses.get(0)).containsEntry("token", "web").containsEntry("snippet", "a <mark>text</mark>");
        assertThat(verses.get(2)).containsEntry("chapter", 2).containsEntry("type", "quran");
        assertThat(body).containsEntry("verseTotal", 4).containsEntry("commentTotal", 1);
        final var comments = (List<Map<String, Object>>) body.get("comments");
        assertThat(comments.get(0)).containsEntry("kind", "personal").containsEntry("refs", List.of("JHN.3.16"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void othersGetPublicDomainVersesOnly() {
        final var body = (Map<String, Object>) controller(RESULTS)
            .search("love", 5, new MockHttpServletRequest()).getBody();
        assertThat((List<Map<String, Object>>) body.get("verses")).extracting(m -> m.get("token"))
            .containsExactly("web", "q-ya");
    }

    @Test
    void badQueriesAre400AndADownIndexIs503() {
        final var c = controller(RESULTS);
        final var req = new MockHttpServletRequest();
        assertThat(c.search("  ", null, req).getStatusCode().value()).isEqualTo(400);
        assertThat(c.search("x".repeat(201), null, req).getStatusCode().value()).isEqualTo(400);
        assertThat(c.search("love", 0, req).getStatusCode().value()).isEqualTo(400);
        assertThat(c.search("love", 51, req).getStatusCode().value()).isEqualTo(400);
        final var down = c.search("down", null, req);
        assertThat(down.getStatusCode().value()).isEqualTo(503);
        assertThat(((ApiError) down.getBody()).error()).isEqualTo("search_unavailable");
    }
}

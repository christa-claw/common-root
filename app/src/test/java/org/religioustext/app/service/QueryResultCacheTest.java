// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Christa Claw
package org.religioustext.app.service;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.religioustext.app.config.BaseXConfig.BaseXProperties;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.ExpectedCount.once;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

/**
 * Pins the {@link QueryResultCache} bounds, and that {@link TextQueryService} asks BaseX
 * once for a repeated query but never remembers a failure.
 *
 * @author Christa Claw
 * @version 1.2.7-SNAPSHOT
 * @since 1.2.7
 */
class QueryResultCacheTest {

    @Test
    void aStoredQueryIsAnsweredFromMemory() {
        final QueryResultCache cache = new QueryResultCache(1_000);
        cache.put("q1", List.of("a", "b"));
        assertThat(cache.get("q1")).containsExactly("a", "b");
        assertThat(cache.get("q2")).isNull();
        assertThat(cache.chars()).isEqualTo(4);
    }

    @Test
    void theLeastRecentlyUsedGoFirstWhenFull() {
        final QueryResultCache cache = new QueryResultCache(12);
        cache.put("q1", List.of("1111"));
        cache.put("q2", List.of("2222"));
        cache.get("q1");
        cache.put("q3", List.of("3333"));
        assertThat(cache.get("q2")).isNull();
        assertThat(cache.get("q1")).isNotNull();
        assertThat(cache.get("q3")).isNotNull();
        assertThat(cache.chars()).isEqualTo(12);
    }

    @Test
    void aResultLargerThanTheCacheIsNotStored() {
        final QueryResultCache cache = new QueryResultCache(5);
        cache.put("q1", List.of("123456"));
        assertThat(cache.size()).isZero();
        assertThat(new QueryResultCache(0).get("q1")).isNull();
    }

    @Test
    void storingAQueryAgainReplacesItsWeight() {
        final QueryResultCache cache = new QueryResultCache(100);
        cache.put("q1", List.of("aaaa"));
        cache.put("q1", List.of("a"));
        assertThat(cache.chars()).isEqualTo(3);
        assertThat(cache.size()).isEqualTo(1);
    }

    @Test
    void textQueryServiceAsksBaseXOnceForARepeatedQuery() {
        final RestTemplate http = new RestTemplate();
        final MockRestServiceServer basex = MockRestServiceServer.bindTo(http).build();
        basex.expect(once(), method(HttpMethod.GET)).andRespond(withSuccess("KJV|King James|en\n", MediaType.TEXT_PLAIN));
        final TextQueryService service = service(http);
        assertThat(service.listSources()).hasSize(1);
        assertThat(service.listSources()).hasSize(1);
        basex.verify();
    }

    @Test
    void aFailedQueryIsNotRemembered() {
        final RestTemplate http = new RestTemplate();
        final MockRestServiceServer basex = MockRestServiceServer.bindTo(http).build();
        basex.expect(once(), method(HttpMethod.GET)).andRespond(withServerError());
        basex.expect(once(), method(HttpMethod.GET)).andRespond(withSuccess("KJV|King James|en\n", MediaType.TEXT_PLAIN));
        final TextQueryService service = service(http);
        assertThat(service.listSources()).isEmpty();
        assertThat(service.listSources()).hasSize(1);
        basex.verify();
    }

    private static TextQueryService service(final RestTemplate anHttp) {
        return new TextQueryService(new BaseXProperties("http://basex:8984/rest", "u", "p", "religioustext"),
            anHttp, new QueryResultCache(1_000_000), new CorpusWithdrawal("", RemovedEditions.none()));
    }
}

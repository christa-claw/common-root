// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Christa Claw
package org.religioustext.app.config;

import java.io.IOException;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.ClientHttpRequestExecution;
import org.springframework.http.client.ClientHttpResponse;
import org.springframework.mock.http.client.MockClientHttpRequest;
import org.springframework.mock.http.client.MockClientHttpResponse;
import org.springframework.web.client.RestTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Pins the {@link BaseXGate}: no more BaseX requests open than its limit, a turn held
 * until the response is closed, other hosts untouched, and a bounded wait.
 *
 * @author Christa Claw
 * @version 1.2.7-SNAPSHOT
 * @since 1.2.7
 */
class BaseXGateTest {

    private static final String BASEX = "http://basex:8984/rest";

    private static MockClientHttpRequest request(final String aUri) {
        return new MockClientHttpRequest(HttpMethod.GET, URI.create(aUri));
    }

    private static ClientHttpRequestExecution ok() {
        return (theRequest, theBody) -> new MockClientHttpResponse(new byte[0], HttpStatus.OK);
    }

    @Test
    void neverMoreRequestsOpenThanTheLimit() throws Exception {
        final BaseXGate gate = new BaseXGate(BASEX, 2, 5_000);
        final AtomicInteger open = new AtomicInteger();
        final AtomicInteger most = new AtomicInteger();
        final ClientHttpRequestExecution slow = (theRequest, theBody) -> {
            most.accumulateAndGet(open.incrementAndGet(), Math::max);
            try {
                Thread.sleep(40);
            } catch (final InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            open.decrementAndGet();
            return new MockClientHttpResponse(new byte[0], HttpStatus.OK);
        };
        final ExecutorService pool = Executors.newFixedThreadPool(8);
        try {
            final List<Future<?>> calls = new ArrayList<>();
            for (int i = 0; i < 8; i++) {
                calls.add(pool.submit(() -> {
                    try (ClientHttpResponse r = gate.intercept(request(BASEX + "/religioustext?query=1"), new byte[0], slow)) {
                        return r.getStatusCode();
                    }
                }));
            }
            for (final Future<?> call : calls) {
                call.get(10, TimeUnit.SECONDS);
            }
        } finally {
            pool.shutdownNow();
        }
        assertThat(most.get()).isEqualTo(2);
        assertThat(gate.available()).isEqualTo(2);
    }

    @Test
    void theTurnLastsUntilTheResponseIsClosed() throws IOException {
        final BaseXGate gate = new BaseXGate(BASEX, 1, 5_000);
        final ClientHttpResponse response = gate.intercept(request(BASEX + "/religioustext"), new byte[0], ok());
        assertThat(gate.available()).isZero();
        response.close();
        response.close();
        assertThat(gate.available()).isEqualTo(1);
    }

    @Test
    void otherHostsAreNotGated() throws IOException {
        final BaseXGate gate = new BaseXGate(BASEX, 1, 50);
        final ClientHttpResponse held = gate.intercept(request(BASEX + "/religioustext"), new byte[0], ok());
        try (ClientHttpResponse meili = gate.intercept(request("http://meilisearch:7700/indexes"), new byte[0], ok())) {
            assertThat(meili.getStatusCode()).isEqualTo(HttpStatus.OK);
        }
        held.close();
    }

    @Test
    void aRequestThatWaitsTooLongFails() throws IOException {
        final BaseXGate gate = new BaseXGate(BASEX, 1, 50);
        final ClientHttpResponse held = gate.intercept(request(BASEX + "/religioustext"), new byte[0], ok());
        assertThatThrownBy(() -> gate.intercept(request(BASEX + "/religioustext"), new byte[0], ok()))
            .isInstanceOf(IOException.class).hasMessageContaining("BaseX busy");
        held.close();
        assertThat(gate.available()).isEqualTo(1);
    }

    @Test
    void aFailedRequestGivesItsTurnBack() {
        final BaseXGate gate = new BaseXGate(BASEX, 1, 50);
        final ClientHttpRequestExecution broken = (theRequest, theBody) -> {
            throw new IOException("connection refused");
        };
        assertThatThrownBy(() -> gate.intercept(request(BASEX + "/religioustext"), new byte[0], broken))
            .isInstanceOf(IOException.class).hasMessage("connection refused");
        assertThat(gate.available()).isEqualTo(1);
    }

    @Test
    void aLimitBelowOneIsRefused() {
        assertThatThrownBy(() -> new BaseXGate(BASEX, 0, 50)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void theSharedRestTemplateGoesThroughTheGate() {
        new ApplicationContextRunner()
            .withUserConfiguration(BaseXConfig.class)
            .withPropertyValues("basex.uri=" + BASEX, "basex.username=u", "basex.password=p",
                "basex.database=religioustext", "basex.max-concurrent=3")
            .run(theContext -> {
                final BaseXGate gate = theContext.getBean(BaseXGate.class);
                assertThat(theContext.getBean(RestTemplate.class).getInterceptors()).containsExactly(gate);
                assertThat(gate.available()).isEqualTo(3);
            });
    }
}

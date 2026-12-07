// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Christa Claw
package org.religioustext.app.config;

import java.io.IOException;
import java.net.URI;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpRequest;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.client.ClientHttpRequestExecution;
import org.springframework.http.client.ClientHttpRequestInterceptor;
import org.springframework.http.client.ClientHttpResponse;

/**
 * Caps how many requests the app has open against BaseX at once; the rest wait their
 * turn, in arrival order.
 *
 * <p>Why: on 2026-12-07 a crawler opened about 400 reader pages a minute, so about 100
 * reader queries were in BaseX at the same time. A verse query that takes about 20 ms
 * alone took 15–18 s (worst 96 s) in that crowd, for every reader on the site. BaseX's
 * own limit ({@code PARALLEL}) queues transactions too, but only after each request has
 * already been parsed and is holding memory in its 1 GB heap. Queueing here, before the
 * request is sent, keeps BaseX working on a handful of queries at full speed.
 *
 * <p>Only requests to BaseX pass the gate: the shared {@code RestTemplate} also carries
 * Meilisearch calls, which go straight through. A request that waits longer than
 * {@code aWait} fails with an {@link IOException}, which the BaseX services already
 * treat as a failed query, so a stuck BaseX cannot pile up waiting threads without end.
 *
 * <p>Pattern: Bulkhead — a fixed pool of permits isolates BaseX from a flood of callers.
 *
 * @author Christa Claw
 * @version 1.2.7-SNAPSHOT
 * @since 1.2.7
 * @see BaseXConfig#restTemplate(BaseXGate)
 */
public final class BaseXGate implements ClientHttpRequestInterceptor {

    private final String    baseXOrigin;
    private final Semaphore permits;
    private final long      waitMillis;

    /**
     * @param aBaseXUri  the BaseX REST URI ({@code basex.uri}); only requests to its
     *                   scheme, host and port are gated
     * @param aLimit     how many BaseX requests may be open at once, at least 1
     * @param aWaitMillis how long a request may wait for its turn before it fails
     * @throws IllegalArgumentException if {@code aLimit} is below 1
     */
    public BaseXGate(final String aBaseXUri, final int aLimit, final long aWaitMillis) {
        if (aLimit < 1) {
            throw new IllegalArgumentException("basex.max-concurrent must be at least 1, was " + aLimit);
        }
        this.baseXOrigin = origin(URI.create(aBaseXUri));
        this.permits     = new Semaphore(aLimit, true);
        this.waitMillis  = aWaitMillis;
    }

    /**
     * {@inheritDoc}
     *
     * @throws IOException when the request is to BaseX and no turn came within the wait,
     *                     or the thread was interrupted while waiting
     */
    @Override
    public ClientHttpResponse intercept(final HttpRequest aRequest, final byte[] aBody,
            final ClientHttpRequestExecution anExecution) throws IOException {
        if (!baseXOrigin.equals(origin(aRequest.getURI()))) {
            return anExecution.execute(aRequest, aBody);
        }
        try {
            if (!permits.tryAcquire(waitMillis, TimeUnit.MILLISECONDS)) {
                throw new IOException("BaseX busy: no turn within " + waitMillis + " ms");
            }
        } catch (final InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Interrupted while waiting for BaseX", e);
        }
        final ClientHttpResponse response;
        try {
            response = anExecution.execute(aRequest, aBody);
        } catch (final IOException | RuntimeException e) {
            permits.release();
            throw e;
        }
        // BaseX may still be streaming the result while the caller reads the body, so the
        // turn ends when RestTemplate closes the response, not when the headers arrive.
        return new ReleasingResponse(response, permits);
    }

    /** @return how many requests could start right now; for tests and diagnostics */
    int available() {
        return permits.availablePermits();
    }

    private static String origin(final URI aUri) {
        return aUri.getScheme() + "://" + aUri.getHost() + ":" + aUri.getPort();
    }

    /** A response that gives the gate's permit back, once, when it is closed. */
    private static final class ReleasingResponse implements ClientHttpResponse {

        private final ClientHttpResponse delegate;
        private final Semaphore          permits;
        private final AtomicBoolean      released = new AtomicBoolean();

        ReleasingResponse(final ClientHttpResponse aDelegate, final Semaphore thePermits) {
            this.delegate = aDelegate;
            this.permits  = thePermits;
        }

        @Override public HttpStatusCode getStatusCode() throws IOException { return delegate.getStatusCode(); }
        @Override public String getStatusText() throws IOException { return delegate.getStatusText(); }
        @Override public HttpHeaders getHeaders() { return delegate.getHeaders(); }
        @Override public java.io.InputStream getBody() throws IOException { return delegate.getBody(); }

        @Override
        public void close() {
            try {
                delegate.close();
            } finally {
                if (released.compareAndSet(false, true)) {
                    permits.release();
                }
            }
        }
    }
}

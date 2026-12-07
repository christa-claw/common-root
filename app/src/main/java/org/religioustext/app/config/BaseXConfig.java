// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Christa Claw
package org.religioustext.app.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestTemplate;

/**
 * Configures the BaseX XML database connection.
 * BaseX is accessed via its REST API using standard HTTP.
 */
@Configuration
public class BaseXConfig {

    @Value("${basex.uri}")
    private String uri;

    @Value("${basex.username}")
    private String username;

    @Value("${basex.password}")
    private String password;

    @Value("${basex.database}")
    private String database;

    @Value("${basex.max-concurrent:6}")
    private int maxConcurrent;

    @Value("${basex.queue-wait-ms:20000}")
    private long queueWaitMillis;

    @Bean
    public BaseXProperties baseXProperties() {
        return new BaseXProperties(uri, username, password, database);
    }

    /**
     * The gate every BaseX request passes: at most {@code basex.max-concurrent} open at
     * once, each waiting at most {@code basex.queue-wait-ms} for its turn.
     *
     * @return the gate, shared by the app's one {@link RestTemplate}
     */
    @Bean
    public BaseXGate baseXGate() {
        return new BaseXGate(uri, maxConcurrent, queueWaitMillis);
    }

    /**
     * The shared HTTP client for BaseX and Meilisearch, with the {@link BaseXGate} in
     * front of BaseX.
     *
     * @param aGate the BaseX concurrency gate
     * @return the client
     */
    @Bean
    public RestTemplate restTemplate(final BaseXGate aGate) {
        final RestTemplate template = new RestTemplate();
        template.getInterceptors().add(aGate);
        return template;
    }

    /**
     * Strongly typed holder for BaseX connection properties. A record's components are its
     * public accessors and fields (not ordinary parameters), so they are EXEMPT from the
     * {@code a/an/the} parameter-naming convention — {@code uri()}, not {@code anUri()}.
     */
    public record BaseXProperties(String uri, String username, String password, String database) {}
}

// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Christa Claw
package org.religioustext.app.service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Remembers the rows of recent reader queries, so the same passage asked for twice costs
 * BaseX one query, not two.
 *
 * <p>Safe because the corpus does not change while the app runs: a new corpus reaches
 * prod as a new BaseX image, and the app is restarted after BaseX is (see the release
 * steps), which empties this cache. The key is the full XQuery text, so two queries
 * share an entry only when they would return the same rows.
 *
 * <p>Bounded by size, not count: the weight of an entry is the characters of its key and
 * rows, and the least recently used entries go first once the total passes
 * {@code basex.query-cache-chars}. Zero turns the cache off.
 *
 * <p>Pattern: Cache-Aside — {@link TextQueryService} looks here first and fills it after
 * a successful query; a failed query is never stored.
 *
 * @author Christa Claw
 * @version 1.2.7-SNAPSHOT
 * @since 1.2.7
 * @see TextQueryService
 */
@Component
public class QueryResultCache {

    private final long maxChars;
    private final LinkedHashMap<String, List<String>> entries = new LinkedHashMap<>(256, 0.75f, true);
    private long chars;

    /**
     * @param aMaxChars the most characters (keys and rows) to hold; {@code 0} disables
     */
    public QueryResultCache(@Value("${basex.query-cache-chars:32000000}") final long aMaxChars) {
        this.maxChars = aMaxChars;
    }

    /**
     * @param aQuery the XQuery text
     * @return the rows stored for it, or {@code null} if none are
     */
    public synchronized List<String> get(final String aQuery) {
        return entries.get(aQuery);
    }

    /**
     * Stores the rows of a successful query, evicting the least recently used entries
     * until the total fits. A result larger than the whole cache is not stored.
     *
     * @param aQuery the XQuery text
     * @param theRows the rows it returned
     */
    public synchronized void put(final String aQuery, final List<String> theRows) {
        final long weight = weigh(aQuery, theRows);
        if (weight > maxChars) {
            return;
        }
        final List<String> previous = entries.put(aQuery, List.copyOf(theRows));
        if (previous != null) {
            chars -= weigh(aQuery, previous);
        }
        chars += weight;
        final var it = entries.entrySet().iterator();
        while (chars > maxChars && it.hasNext()) {
            final Map.Entry<String, List<String>> eldest = it.next();
            chars -= weigh(eldest.getKey(), eldest.getValue());
            it.remove();
        }
    }

    /** @return how many queries are held */
    public synchronized int size() {
        return entries.size();
    }

    /** @return the characters held, keys and rows together */
    public synchronized long chars() {
        return chars;
    }

    private static long weigh(final String aQuery, final List<String> theRows) {
        long weight = aQuery.length();
        for (final String row : theRows) {
            weight += row.length();
        }
        return weight;
    }
}

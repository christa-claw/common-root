// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Christa Claw
package org.religioustext.app.service;

import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * The editions taken off the site on request, without touching the corpus.
 *
 * <p>Some editions are shown on notice to their publisher rather than under a licence,
 * with a promise to remove them quickly if asked (the King Fahd Complex's riwayat, see
 * {@code docs/kfgqpc-notice-2026-12-08.md}). Removing one must not wait for a corpus
 * rebuild, so the list lives in the environment: {@code corpus.withdrawn}, set on prod
 * as {@code CORPUS_WITHDRAWN} in {@code .env}, a comma-separated list of edition ids
 * (the BaseX document names without {@code .xml}, e.g.
 * {@code quran-ar-kfgqpc-warsh}). An edit and an app restart take the edition out of:
 * <ul>
 *   <li>the catalogue every list is built from ({@link TextQueryService#listSources()}),
 *       so the reader, preferences, About, and the app's API no longer offer it;</li>
 *   <li>every verse query ({@link TextQueryService}), so an old link shows nothing;</li>
 *   <li>search ({@link SearchService}), filtered at query time, before any reindex.</li>
 * </ul>
 * The search index itself is purged by {@code scripts/publish/reindex_search.py}, which
 * reads the same variable, and the document leaves the corpus image at the next weekly
 * publish.
 *
 * <p>An edition on {@link RemovedEditions} (one that was public and was then taken off
 * the site) is withdrawn too, whatever the variable says, so editing {@code .env} cannot
 * bring it back.
 *
 * <p>Pattern: Specification. One predicate, {@link #isWithdrawn(String)}, consulted at
 * each gate rather than a filtered copy of the corpus.
 *
 * @author Christa Claw
 * @version 1.2.8-SNAPSHOT
 * @since 1.2.8
 * @see TextQueryService
 * @see SearchService
 */
@Component
public class CorpusWithdrawal {

    private final Set<String> ids;

    /**
     * The site's list: the variable, plus every edition on {@link RemovedEditions#shared()}.
     *
     * @param aList comma-separated edition ids; blank for none
     */
    @org.springframework.beans.factory.annotation.Autowired
    public CorpusWithdrawal(@Value("${corpus.withdrawn:}") final String aList) {
        this(aList, RemovedEditions.shared());
    }

    /**
     * @param aList    comma-separated edition ids; blank for none
     * @param aRemoved editions removed after being public, withdrawn as well
     */
    public CorpusWithdrawal(final String aList, final RemovedEditions aRemoved) {
        final java.util.stream.Stream<String> listed = aList == null ? java.util.stream.Stream.empty()
            : Arrays.stream(aList.split(",")).map(String::trim).filter(anId -> !anId.isEmpty());
        this.ids = java.util.stream.Stream.concat(listed,
                aRemoved.all().stream().map(RemovedEditions.Removed::id))
            .collect(Collectors.toUnmodifiableSet());
    }

    /**
     * @param anId an edition id, e.g. {@code quran-ar-kfgqpc-warsh}
     * @return whether that edition is withdrawn from the site
     */
    public boolean isWithdrawn(final String anId) {
        return anId != null && ids.contains(anId);
    }

    /**
     * A Meilisearch filter clause that leaves withdrawn editions out, to be joined to
     * another clause with {@code AND}; empty when nothing is withdrawn.
     *
     * @return e.g. {@code source_id NOT IN ["quran-ar-kfgqpc-warsh"]}, or {@code ""}
     */
    public String searchFilter() {
        if (ids.isEmpty()) {
            return "";
        }
        return ids.stream().sorted()
            .map(anId -> '"' + anId.replace("\\", "\\\\").replace("\"", "\\\"") + '"')
            .collect(Collectors.joining(", ", "source_id NOT IN [", "]"));
    }
}

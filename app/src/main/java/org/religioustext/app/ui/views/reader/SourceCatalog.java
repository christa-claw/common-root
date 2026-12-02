// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Christa Claw
package org.religioustext.app.ui.views.reader;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The reader's source catalogue: the {@code List<String[]>} from
 * {@code TextQueryService.listSources()} plus the lookups the view needs over it.
 *
 * Collects the by-id / by-abbreviation / primary-vs-translation queries that were
 * open-coded as repeated for-loops and stream filters throughout ReaderView, each
 * re-deriving the field positions by hand. Rows are returned raw ({@code String[]})
 * so the existing Vaadin combo boxes keep working unchanged during the migration;
 * the field decoding goes through {@link SourceRow}.
 *
 * <p>Every method mirrors the exact behaviour of the ReaderView helper it replaces,
 * including the null / short-row guards (an unknown id or a row too short to carry
 * a type yields null / false / excluded, never an exception). Pinned by
 * {@code SourceCatalogTest}.
 *
 * <p>Pattern: repository / collection wrapper over the raw source rows.
 */
public final class SourceCatalog {

    private final List<String[]> rows;

    public SourceCatalog(final List<String[]> aRows) {
        this.rows = aRows != null ? aRows : List.of();
    }

    /** The raw rows, in catalogue order. */
    public List<String[]> rows() { return rows; }

    /** Full source row for an id, or null. Mirrors {@code ReaderView.sourceById}. */
    public String[] byId(final String anId) {
        if (anId == null) return null;
        for (final String[] row : rows)
            if (row.length > 0 && anId.equals(row[0])) return row;
        return null;
    }

    /** Row whose @abbreviation matches the token (case-insensitive), or null.
     *  Mirrors {@code ReaderView.sourceByToken}. */
    public String[] byToken(final String aToken) {
        if (aToken == null) return null;
        for (final String[] row : rows)
            if (row.length > 2 && aToken.equalsIgnoreCase(row[2])) return row;
        return null;
    }

    /** Whether the source with this id is a Qur'an text. Mirrors
     *  {@code ReaderView.isQuranSource}: an id miss (or a row too short to carry a
     *  type) yields false. */
    public boolean isQuran(final String aSourceId) {
        for (final String[] row : rows)
            if (row.length > 6 && row[0].equals(aSourceId)) return "quran".equals(row[6]);
        return false;
    }

    /** Primary (directly-selectable) sources: Bibles + Qur'an/hadith bases,
     *  excluding companion translations. Mirrors {@code ReaderView.primarySources}. */
    public List<String[]> primaries() {
        return rows.stream().filter(r -> SourceRow.of(r).isPrimary()).toList();
    }

    /** One lineage rung: a source row plus whether the link is ATTESTED (a
     *  recorded {@code @basedOn} parent, rendered plain) or a stand-in
     *  original-language WITNESS supplied by the floor (rendered marked —
     *  shown because every translation stands on the Hebrew/Greek, but NOT a
     *  claim that this exact text was the edition's base). */
    public record Rung(String[] row, boolean attested) { }

    /**
     * Antecedent generations for an edition: generation 0 = its direct parents
     * ({@code @basedOn}, ordered main-line first), generation 1 = their parents,
     * and so on up the family tree. Each text appears once, at its SHALLOWEST
     * generation — diamonds collapse and cycles terminate, because a claimed id
     * is never revisited.
     *
     * <p>Every BIBLE edition additionally gets an ORIGINAL-LANGUAGE FLOOR: a
     * final generation holding the corpus's original-language witnesses
     * ({@code @original} rows — WLC/Hebrew, TR/Greek) that the recorded chain
     * didn't already reach, since every translation ultimately stands on the
     * Hebrew and the Greek. Verse-level pruning shows each verse exactly the
     * witness that covers it. Editions that ARE originals get no floor; a
     * chain already ending at the originals is unchanged. Empty when the id is
     * unknown or the edition is a lineage root itself.
     *
     * @param anEditionId the edition whose ancestry to walk (nullable)
     * @return one row-list per generation, nearest first; never null
     */
    public List<List<Rung>> lineageGenerationsOf(final String anEditionId) {
        final List<List<Rung>> generations = new ArrayList<>();
        if (anEditionId == null) return generations;
        final Set<String> seen = new HashSet<>();
        seen.add(anEditionId);
        List<Rung> frontier = parentsOf(anEditionId, seen);
        while (!frontier.isEmpty()) {
            generations.add(frontier);
            final List<Rung> next = new ArrayList<>();
            for (final Rung rung : frontier)
                next.addAll(parentsOf(rung.row().length > 0 ? rung.row()[0] : null, seen));
            frontier = next;
        }
        final SourceRow edition = SourceRow.of(byId(anEditionId));
        if (edition != null && edition.isBible() && !edition.isOriginal()) {
            final List<Rung> floor = new ArrayList<>();
            for (final String[] row : rows) {
                final SourceRow s = SourceRow.of(row);
                if (s.isOriginal() && s.id() != null && seen.add(s.id()))
                    floor.add(new Rung(row, false));
            }
            if (!floor.isEmpty()) generations.add(floor);
        }
        return generations;
    }

    /** The direct parents of an edition — its {@code @basedOn} ids resolved to
     *  rows in stored order, unknown ids skipped — excluding any id already
     *  claimed by a shallower generation via {@code theSeen} (which this method
     *  extends as it claims). */
    private List<Rung> parentsOf(final String anId, final Set<String> theSeen) {
        final String[] row = byId(anId);
        if (row == null) return List.of();
        final String basedOn = SourceRow.of(row).basedOn();
        if (basedOn == null || basedOn.isBlank()) return List.of();
        final List<Rung> out = new ArrayList<>();
        for (final String pid : basedOn.split(",")) {
            final String id = pid.trim();
            if (id.isEmpty() || !theSeen.add(id)) continue;
            final String[] parent = byId(id);
            if (parent != null) out.add(new Rung(parent, true));
        }
        return out;
    }

    /**
     * Descendant generations for an edition: generation 0 = the editions that
     * name this one in their own {@code @basedOn}, generation 1 = their
     * descendants, and so on down the family tree. The mirror of
     * {@link #lineageGenerationsOf} and it behaves the same way — each text
     * appears once, at its SHALLOWEST generation, so diamonds collapse and
     * cycles terminate.
     *
     * <h4>Attested links only — the floor is NOT inverted</h4>
     * Walking upwards, a Bible is also shown an original-language WITNESS it may
     * never have used ({@code Rung.attested() == false}), marked as such,
     * because every translation ultimately stands on the Hebrew and the Greek.
     * That is an honest hedge in one direction and a falsehood in the other:
     * inverted, it would make the WLC the parent of nearly the whole corpus and
     * assert of each descendant that it derives from this text. So there is no
     * descendant floor, and every rung returned here is attested — which is why
     * callers never need the marked rendering on this side.
     *
     * @param anEditionId the edition whose descendants to walk (nullable)
     * @return one row-list per generation, nearest first; never null, and empty
     *         for an unknown id or an edition nothing is based on
     */
    public List<List<Rung>> descendantGenerationsOf(final String anEditionId) {
        final List<List<Rung>> generations = new ArrayList<>();
        if (anEditionId == null || byId(anEditionId) == null) return generations;
        final Set<String> seen = new HashSet<>();
        seen.add(anEditionId);
        List<Rung> frontier = childrenOf(anEditionId, seen);
        while (!frontier.isEmpty()) {
            generations.add(frontier);
            final List<Rung> next = new ArrayList<>();
            for (final Rung rung : frontier)
                next.addAll(childrenOf(rung.row().length > 0 ? rung.row()[0] : null, seen));
            frontier = next;
        }
        return generations;
    }

    /** The editions that name {@code anId} among their {@code @basedOn} parents,
     *  in catalog order, excluding any already claimed by a shallower generation
     *  via {@code theSeen} (which this method extends as it claims). */
    private List<Rung> childrenOf(final String anId, final Set<String> theSeen) {
        if (anId == null) return List.of();
        final List<Rung> out = new ArrayList<>();
        for (final String[] row : rows) {
            final SourceRow child = SourceRow.of(row);
            final String basedOn = child.basedOn();
            if (basedOn == null || basedOn.isBlank()) continue;
            boolean namesIt = false;
            for (final String pid : basedOn.split(",")) {
                if (anId.equals(pid.trim())) { namesIt = true; break; }
            }
            if (!namesIt) continue;
            final String id = child.id();
            if (id == null || !theSeen.add(id)) continue;
            out.add(new Rung(row, true));
        }
        return out;
    }

    /** One commentary offered for an edition: the commentary's row, the edition
     *  it is keyed to (the open edition itself, or a relative in its lineage),
     *  and how far that edition is from the open one — 0 = the edition itself,
     *  n = n generations up or down the family tree. */
    public record CommentaryMatch(String[] commentary, String[] keyedTo, int distance) { }

    /**
     * The commentaries that belong with an edition: those keyed to the edition
     * itself, then those keyed to its relatives, nearest generation first —
     * ancestors and descendants alike, so the KJV's commentaries are offered on
     * the Geneva it revised and on the RV/ASV/WEB that revised it. Within one
     * distance, commentaries in the edition's own language come first, then
     * catalog order. Each commentary appears once, at its nearest edition.
     *
     * <p>Only ATTESTED lineage links are walked, and the walk never passes
     * through an original-language witness ({@code @original}: WLC, TR): every
     * translation stands on those, so going through them would offer the whole
     * rabbinic shelf on every Christian Bible and vice versa. An original itself
     * is offered only the commentaries keyed to it.
     *
     * @param anEditionId the open edition (nullable)
     * @param theKeyedTo  commentary abbreviation (any case) -> the edition
     *                    abbreviations it is written against (any case)
     * @return the matches, never null; empty for an unknown or non-Bible id
     */
    public List<CommentaryMatch> commentariesFor(final String anEditionId,
                                                 final java.util.Map<String, List<String>> theKeyedTo) {
        final List<CommentaryMatch> out = new ArrayList<>();
        final SourceRow edition = SourceRow.of(byId(anEditionId));
        if (edition == null || !edition.isBible() || theKeyedTo == null || theKeyedTo.isEmpty()) return out;

        // Editions to look under, nearest first: the edition, then generation by
        // generation the attested ancestors and descendants, originals excluded.
        final List<String[]> editions = new ArrayList<>();
        final List<Integer> distances = new ArrayList<>();
        editions.add(byId(anEditionId));
        distances.add(0);
        if (!edition.isOriginal()) {
            final List<List<Rung>> up = attestedNonOriginal(lineageGenerationsOf(anEditionId));
            final List<List<Rung>> down = attestedNonOriginal(descendantGenerationsOf(anEditionId));
            for (int g = 0; g < Math.max(up.size(), down.size()); g++) {
                for (final List<List<Rung>> side : List.of(up, down)) {
                    if (g >= side.size()) continue;
                    for (final Rung r : side.get(g)) { editions.add(r.row()); distances.add(g + 1); }
                }
            }
        }

        // Invert the map once: edition abbreviation (lower) -> commentary abbreviations.
        final java.util.Map<String, List<String>> byEdition = new java.util.HashMap<>();
        theKeyedTo.forEach((comm, eds) -> {
            if (comm == null || eds == null) return;
            for (final String ed : eds)
                if (ed != null && !ed.isBlank())
                    byEdition.computeIfAbsent(ed.trim().toLowerCase(java.util.Locale.ROOT), k -> new ArrayList<>())
                             .add(comm.trim().toLowerCase(java.util.Locale.ROOT));
        });

        final Set<String> claimed = new HashSet<>();
        final String lang = edition.language();
        for (int i = 0; i < editions.size(); i++) {
            final SourceRow ed = SourceRow.of(editions.get(i));
            if (ed == null || ed.abbreviation() == null) continue;
            final List<String> wanted = byEdition.get(ed.abbreviation().toLowerCase(java.util.Locale.ROOT));
            if (wanted == null) continue;
            final List<CommentaryMatch> same = new ArrayList<>(), other = new ArrayList<>();
            for (final String[] row : rows) {                       // catalog order
                final SourceRow c = SourceRow.of(row);
                if (!"commentary".equals(c.type()) || c.abbreviation() == null || c.id() == null) continue;
                if (!wanted.contains(c.abbreviation().toLowerCase(java.util.Locale.ROOT))) continue;
                if (!claimed.add(c.id())) continue;
                (lang.equals(c.language()) ? same : other)
                    .add(new CommentaryMatch(row, editions.get(i), distances.get(i)));
            }
            out.addAll(same);
            out.addAll(other);
        }
        return out;
    }

    /** The generations with only attested, non-original rungs kept; a
     *  generation left empty ends the walk there, since what lies beyond it
     *  was reached only through an original. */
    private static List<List<Rung>> attestedNonOriginal(final List<List<Rung>> theGenerations) {
        final List<List<Rung>> out = new ArrayList<>();
        for (final List<Rung> gen : theGenerations) {
            final List<Rung> kept = gen.stream()
                .filter(r -> r.attested() && !SourceRow.of(r.row()).isOriginal()).toList();
            if (kept.isEmpty()) break;
            out.add(kept);
        }
        return out;
    }

    /** Companion translations attached to a base text — the Qur'an/hadith
     *  translations whose @baseText is {@code baseId}. Mirrors the loops in
     *  {@code setCompanion} and {@code translationFlags}. Empty when baseId is null. */
    public List<String[]> translationsOf(final String aBaseId) {
        if (aBaseId == null) return List.of();
        return rows.stream().filter(r -> {
            final SourceRow s = SourceRow.of(r);
            return s.hasCompanions() && aBaseId.equals(s.baseText());
        }).toList();
    }
}

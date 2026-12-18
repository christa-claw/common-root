// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Christa Claw
package org.religioustext.app.canon;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Which traditions hold a given book as scripture, and on whose authority.
 *
 * <h2>Why this is a table and not an attribute</h2>
 *
 * Canon membership is a fact about a WORK, not about an edition. Genesis is in
 * the Jewish and every Christian canon whether you read it in the WLC, the KJV
 * or Agricola. Stamping {@code @canon} onto {@code rt:book} would write the same
 * assertion into all ~36 Bible documents, so the first correction from a
 * scholar would mean 36 edits and a re-ingest -- the {@code globalCanonicalSeq}
 * mistake again. The join key is the book code the documents already carry.
 *
 * <h2>Why most rows are per-corpus</h2>
 *
 * Canon status attaches mainly at corpus level and only occasionally per book.
 * All 114 s\u016brahs share one status; so do the 39 books of the Protestant Old
 * Testament. So the table is corpus defaults plus a short list of overrides,
 * which keeps it near 100 hand-auditable rows instead of 500 generated ones.
 *
 * <h2>Every cell carries its source</h2>
 *
 * A canon chip is a confident factual claim about a living religious community
 * -- the same class of claim this project refuses to make unsourced about a
 * print lineage. {@link Entry#source()} is not decoration: a cell that cannot
 * cite its authority does not belong in the table.
 *
 * @author Christa Claw
 * @version 1.3.5-SNAPSHOT
 * @since 1.3.5-SNAPSHOT
 */
public final class CanonRegistry {

    /**
     * One tradition's position on one book.
     *
     * @param tradition whose canon
     * @param status    what standing the book has there
     * @param source    the authority for the claim -- a council, confession,
     *                  canon list or scriptural passage, never "commonly held"
     */
    public record Entry(Tradition tradition, CanonStatus status, String source) { }

    // ---- authorities, named once ------------------------------------------
    private static final String TRENT   = "Council of Trent, session 4 (1546)";
    private static final String ART_VI  = "Thirty-Nine Articles, Article VI (1571)";
    private static final String WESTM   = "Westminster Confession 1.3 (1646)";
    private static final String BABA    = "b. Bava Batra 14b";
    private static final String JERUS   = "Synod of Jerusalem (1672)";
    private static final String ETH     = "Ethiopian Orthodox Tewahedo broader canon (contested; see note)";
    private static final String PESH    = "Peshitta NT canon (22 books)";
    private static final String PESH_OT = "Peshitta Old Testament (Syriac); the Pentateuch and "
                                        + "Prophets are received across the Oriental Orthodox churches";
    private static final String MURAT   = "Muratorian Fragment, c. 170-200";
    private static final String QURAN_P = "Q 5:43-48, 3:93 -- named prior revelation, confirmed not superseded";
    private static final String ZABUR   = "Q 4:163, 17:55 -- the Zab\u016br given to David";
    private static final String INJIL   = "Q 5:46-47 -- the Inj\u012bl given to Jesus (the revelation, not the four-Gospel canon)";
    private static final String LDS_CAN = "Doctrine and Covenants, Articles of Faith 1:8 and the standard works";

    // ---- corpus tokens -----------------------------------------------------
    private static final String TANAKH = "tanakh";          // protocanonical OT
    private static final String TORAH  = "torah";           // GEN-DEU: the Tawrat proper
    private static final String GOSPEL = "gospel";          // MAT-JHN
    private static final String NT     = "nt";              // the rest of the NT
    private static final String DEUTERO = "deutero";
    private static final String ENOCH  = "enoch";
    private static final String APOCPET = "apocpet";
    private static final String QURAN  = "quran";
    private static final String LDS_W  = "lds";

    /**
     * The same claim for all three Islamic branches.
     *
     * <p>Sunni, Shia and Ib\u0101\u1e0d\u012b receive the same Qur'an and take the same view of
     * the earlier scriptures, so on every text this site currently holds they
     * speak with one voice -- and {@link #marksFor} will collapse them back to
     * a single mark. They are stored separately all the same, because the
     * had\u012bth canons differ and the day those are ingested the rows must be
     * able to come apart without a schema change.
     */
    private static List<Entry> islam(final CanonStatus aStatus, final String aSource) {
        return List.of(new Entry(Tradition.SUNNI,  aStatus, aSource),
                       new Entry(Tradition.SHIA,   aStatus, aSource),
                       new Entry(Tradition.IBADI,  aStatus, aSource));
    }

    /** One corpus row: the given entries, then the Islamic branches. */
    private static List<Entry> withIslam(final List<Entry> theEntries,
                                         final CanonStatus aStatus, final String aSource) {
        final List<Entry> out = new ArrayList<>(theEntries);
        out.addAll(islam(aStatus, aSource));
        return List.copyOf(out);
    }

    private static final Map<String, List<Entry>> BY_CORPUS = new LinkedHashMap<>();
    static {
        // The Tawrat: the one stretch of the Bible the Qur'an names directly.
        BY_CORPUS.put(TORAH, withIslam(List.of(
            new Entry(Tradition.JEWISH,             CanonStatus.CANONICAL, BABA),
            new Entry(Tradition.BETA_ISRAEL,        CanonStatus.CANONICAL, "Beta Israel Orit"),
            new Entry(Tradition.PROTESTANT,         CanonStatus.CANONICAL, ART_VI),
            new Entry(Tradition.CATHOLIC,           CanonStatus.CANONICAL, TRENT),
            new Entry(Tradition.EASTERN_ORTHODOX,   CanonStatus.CANONICAL, JERUS),
            new Entry(Tradition.ORIENTAL_ORTHODOX,  CanonStatus.CANONICAL, PESH_OT),
            new Entry(Tradition.ETHIOPIAN_TEWAHEDO, CanonStatus.CANONICAL, ETH)),
            CanonStatus.CONFIRMED, QURAN_P));

        BY_CORPUS.put(TANAKH, List.of(
            new Entry(Tradition.JEWISH,             CanonStatus.CANONICAL, BABA),
            new Entry(Tradition.BETA_ISRAEL,        CanonStatus.CANONICAL, "Beta Israel canon"),
            new Entry(Tradition.PROTESTANT,         CanonStatus.CANONICAL, ART_VI),
            new Entry(Tradition.CATHOLIC,           CanonStatus.CANONICAL, TRENT),
            new Entry(Tradition.EASTERN_ORTHODOX,   CanonStatus.CANONICAL, JERUS),
            new Entry(Tradition.ORIENTAL_ORTHODOX,  CanonStatus.CANONICAL, PESH_OT),
            new Entry(Tradition.ETHIOPIAN_TEWAHEDO, CanonStatus.CANONICAL, ETH)));

        BY_CORPUS.put(GOSPEL, withIslam(List.of(
            new Entry(Tradition.PROTESTANT,         CanonStatus.CANONICAL, ART_VI),
            new Entry(Tradition.CATHOLIC,           CanonStatus.CANONICAL, TRENT),
            new Entry(Tradition.EASTERN_ORTHODOX,   CanonStatus.CANONICAL, JERUS),
            new Entry(Tradition.ORIENTAL_ORTHODOX,  CanonStatus.CANONICAL, PESH),
            new Entry(Tradition.ETHIOPIAN_TEWAHEDO, CanonStatus.CANONICAL, ETH)),
            CanonStatus.CONFIRMED, INJIL));

        BY_CORPUS.put(NT, List.of(
            new Entry(Tradition.PROTESTANT,         CanonStatus.CANONICAL, ART_VI),
            new Entry(Tradition.CATHOLIC,           CanonStatus.CANONICAL, TRENT),
            new Entry(Tradition.EASTERN_ORTHODOX,   CanonStatus.CANONICAL, JERUS),
            new Entry(Tradition.ORIENTAL_ORTHODOX,  CanonStatus.CANONICAL, PESH),
            new Entry(Tradition.ETHIOPIAN_TEWAHEDO, CanonStatus.CANONICAL, ETH)));

        // Where the traditions split most visibly.
        BY_CORPUS.put(DEUTERO, List.of(
            new Entry(Tradition.JEWISH,             CanonStatus.EXCLUDED,         BABA),
            new Entry(Tradition.PROTESTANT,         CanonStatus.EXCLUDED,         ART_VI + "; " + WESTM),
            new Entry(Tradition.CATHOLIC,           CanonStatus.DEUTEROCANONICAL, TRENT),
            new Entry(Tradition.EASTERN_ORTHODOX,   CanonStatus.DEUTEROCANONICAL, JERUS),
            new Entry(Tradition.ETHIOPIAN_TEWAHEDO, CanonStatus.CANONICAL,        ETH)));

        BY_CORPUS.put(ENOCH, List.of(
            new Entry(Tradition.ETHIOPIAN_TEWAHEDO, CanonStatus.CANONICAL, ETH),
            new Entry(Tradition.BETA_ISRAEL,        CanonStatus.CANONICAL, "Beta Israel canon"),
            new Entry(Tradition.JEWISH,             CanonStatus.EXCLUDED,  BABA),
            new Entry(Tradition.PROTESTANT,         CanonStatus.EXCLUDED,  ART_VI),
            new Entry(Tradition.CATHOLIC,           CanonStatus.EXCLUDED,  TRENT)));

        // Canonical nowhere today -- but the history is the point.
        BY_CORPUS.put(APOCPET, List.of(
            new Entry(Tradition.CATHOLIC,         CanonStatus.EXCLUDED, TRENT),
            new Entry(Tradition.PROTESTANT,       CanonStatus.EXCLUDED, ART_VI),
            new Entry(Tradition.EASTERN_ORTHODOX, CanonStatus.EXCLUDED, JERUS)));

        // Sunni, Shia and Ibadi receive the same 114-surah text; collapses to one mark.
        BY_CORPUS.put(QURAN,
            islam(CanonStatus.CANONICAL, "The \u02bfUthm\u0101nic mu\u1e63\u1e25af; received by every branch"));

        BY_CORPUS.put(LDS_W, List.of(
            new Entry(Tradition.LDS, CanonStatus.CANONICAL, LDS_CAN)));
    }

    /** USFM codes of the Pentateuch -- the Tawr\u0101t the Qur'an names. */
    private static final Set<String> TORAH_CODES =
        Set.of("GEN", "EXO", "LEV", "NUM", "DEU");

    /** USFM codes of the four Gospels. */
    private static final Set<String> GOSPEL_CODES =
        Set.of("MAT", "MRK", "LUK", "JHN");

    /** USFM codes of the rest of the protocanonical Old Testament. */
    private static final Set<String> TANAKH_CODES = Set.of(
        "JOS", "JDG", "RUT", "1SA", "2SA", "1KI", "2KI", "1CH", "2CH", "EZR",
        "NEH", "EST", "JOB", "PSA", "PRO", "ECC", "SNG", "ISA", "JER", "LAM",
        "EZK", "DAN", "HOS", "JOL", "AMO", "OBA", "JON", "MIC", "NAM", "HAB",
        "ZEP", "HAG", "ZEC", "MAL");

    /** USFM codes of the rest of the New Testament. */
    private static final Set<String> NT_CODES = Set.of(
        "ACT", "ROM", "1CO", "2CO", "GAL", "EPH", "PHP", "COL", "1TH", "2TH",
        "1TI", "2TI", "TIT", "PHM", "HEB", "JAS", "1PE", "2PE", "1JN", "2JN",
        "3JN", "JUD", "REV");

    /** USFM codes of the deuterocanonical books and additions. */
    private static final Set<String> DEUTERO_CODES = Set.of(
        "TOB", "JDT", "WIS", "SIR", "BAR", "LJE", "1MA", "2MA", "ESG", "DAG",
        "S3Y", "SUS", "BEL", "1ES", "2ES", "MAN", "3MA", "4MA", "PS2");

    /**
     * Per-book departures from the corpus default. Each one is a real historical
     * fact that a corpus-wide row would erase.
     */
    private static final Map<String, List<Entry>> OVERRIDES = Map.of(
        // Received, but never read liturgically in the East and absent from the
        // Syriac NT -- "canonical" alone would overstate both.
        "REV", List.of(
            new Entry(Tradition.PROTESTANT,         CanonStatus.CANONICAL, ART_VI),
            new Entry(Tradition.CATHOLIC,           CanonStatus.CANONICAL, TRENT),
            new Entry(Tradition.EASTERN_ORTHODOX,   CanonStatus.DISPUTED,
                      "Received; absent from the Byzantine lectionary"),
            new Entry(Tradition.ORIENTAL_ORTHODOX,  CanonStatus.DISPUTED,
                      "Omitted from the " + PESH),
            new Entry(Tradition.ETHIOPIAN_TEWAHEDO, CanonStatus.CANONICAL, ETH)),
        // The four the Peshitta leaves out.
        "2PE", peshittaOmission(), "2JN", peshittaOmission(),
        "3JN", peshittaOmission(), "JUD", peshittaOmission(),
        // The Psalms are the Zabur by name.
        "PSA", withIslam(List.of(
            new Entry(Tradition.JEWISH,             CanonStatus.CANONICAL, BABA),
            new Entry(Tradition.BETA_ISRAEL,        CanonStatus.CANONICAL, "Beta Israel canon"),
            new Entry(Tradition.PROTESTANT,         CanonStatus.CANONICAL, ART_VI),
            new Entry(Tradition.CATHOLIC,           CanonStatus.CANONICAL, TRENT),
            new Entry(Tradition.EASTERN_ORTHODOX,   CanonStatus.CANONICAL, JERUS),
            new Entry(Tradition.ORIENTAL_ORTHODOX,  CanonStatus.CANONICAL, PESH_OT),
            new Entry(Tradition.ETHIOPIAN_TEWAHEDO, CanonStatus.CANONICAL, ETH)),
            CanonStatus.CONFIRMED, ZABUR));

    private static List<Entry> peshittaOmission() {
        return List.of(
            new Entry(Tradition.PROTESTANT,         CanonStatus.CANONICAL, ART_VI),
            new Entry(Tradition.CATHOLIC,           CanonStatus.CANONICAL, TRENT),
            new Entry(Tradition.EASTERN_ORTHODOX,   CanonStatus.CANONICAL, JERUS),
            new Entry(Tradition.ORIENTAL_ORTHODOX,  CanonStatus.DISPUTED,
                      "Omitted from the " + PESH),
            new Entry(Tradition.ETHIOPIAN_TEWAHEDO, CanonStatus.CANONICAL, ETH));
    }

    /** The edition types that ARE scripture. Anything else -- commentary,
     *  lexicon, apparatus -- is about scripture and gets no chips. */
    private static final Set<String> SCRIPTURE_TYPES =
        Set.of("bible", "quran", "lds", "enoch", "apocpet");

    private CanonRegistry() { }

    /**
     * Every tradition's position on one book, display order, or an empty list
     * when nothing is known -- in which case the reader shows no chips at all
     * rather than an empty row.
     *
     * @param aTextType the edition's {@code @type}: bible, quran, lds, ...
     * @param aBookCode the book's {@code @code} -- USFM for Bibles, a s\u016brah
     *                  number for the Qur'an, {@code ALM}/{@code DC} for the
     *                  standard works
     * @return the entries, never {@code null}
     */
    public static List<Entry> forBook(final String aTextType, final String aBookCode) {
        final String type = aTextType == null ? "" : aTextType.toLowerCase();
        final String code = aBookCode == null ? "" : aBookCode.trim().toUpperCase();

        // Only scripture itself carries canon chips. A commentary ON Genesis is
        // not Genesis, and inheriting Genesis's row would announce the
        // commentary as canonical -- so an unlisted type gets nothing.
        if (!SCRIPTURE_TYPES.contains(type)) return List.of();

        if ("quran".equals(type))  return BY_CORPUS.get(QURAN);
        if ("lds".equals(type))    return BY_CORPUS.get(LDS_W);
        if ("enoch".equals(type))  return BY_CORPUS.get(ENOCH);
        if ("apocpet".equals(type)) return BY_CORPUS.get(APOCPET);

        final List<Entry> override = OVERRIDES.get(code);
        if (override != null) return override;

        if (TORAH_CODES.contains(code))   return BY_CORPUS.get(TORAH);
        if (GOSPEL_CODES.contains(code))  return BY_CORPUS.get(GOSPEL);
        if (TANAKH_CODES.contains(code))  return BY_CORPUS.get(TANAKH);
        if (NT_CODES.contains(code))      return BY_CORPUS.get(NT);
        if (DEUTERO_CODES.contains(code)) return BY_CORPUS.get(DEUTERO);
        return List.of();
    }

    /**
     * One thing the reader draws: either a single tradition, or a whole family
     * that agrees.
     *
     * @param nameKey i18n key for the full name ("Catholic", or "Christianity")
     * @param markKey i18n key for the letter the reader shows
     * @param status  the standing -- the same for every entry behind this mark
     * @param behind  the entries it stands for: one, or a family's several,
     *                each keeping its own citation
     */
    public record Mark(String nameKey, String markKey, CanonStatus status, List<Entry> behind) {

        /** Whether this mark stands for more than one tradition. */
        public boolean isFamily() { return behind.size() > 1; }
    }

    /**
     * What the reader actually draws for a book: families collapsed where they
     * agree, members shown where they do not.
     *
     * <p>A family collapses only when EVERY member is recorded and all of them
     * share a status. Both halves matter. Requiring every member stops a
     * missing row from being read as agreement -- if the table says nothing
     * about the Oriental Orthodox, "Christianity" must not answer for them.
     * Comparing status and not source is deliberate the other way: traditions
     * reach the same verdict on different authority, and a shared conclusion
     * is not a shared reason, so the citations ride along inside the mark
     * instead of preventing it.
     *
     * <p>The effect is that the row grows exactly where the traditions
     * disagree. Genesis collapses to three marks; Tobit stays at five, because
     * Tobit is the disagreement.
     *
     * @param aTextType the edition's type
     * @param aBookCode the book's code
     * @return the marks in display order, never {@code null}
     */
    public static List<Mark> marksFor(final String aTextType, final String aBookCode) {
        final List<Entry> entries = forBook(aTextType, aBookCode);
        if (entries.isEmpty()) return List.of();

        // How many of each family the table actually records, and what it says.
        final Map<Family, List<Entry>> byFamily = new LinkedHashMap<>();
        for (final Entry e : entries) {
            final Family f = e.tradition().family();
            if (f != null) byFamily.computeIfAbsent(f, k -> new ArrayList<>()).add(e);
        }

        final Set<Family> collapsible = new LinkedHashSet<>();
        for (final Map.Entry<Family, List<Entry>> fe : byFamily.entrySet()) {
            final List<Entry> members = fe.getValue();
            if (members.size() != sizeOf(fe.getKey())) continue;          // a member is unrecorded
            final CanonStatus first = members.get(0).status();
            if (members.stream().allMatch(m -> m.status() == first)) collapsible.add(fe.getKey());
        }

        final List<Mark> out = new ArrayList<>();
        final Set<Family> done = new LinkedHashSet<>();
        for (final Entry e : entries) {
            final Family f = e.tradition().family();
            if (f != null && collapsible.contains(f)) {
                if (done.add(f)) {
                    final List<Entry> members = byFamily.get(f);
                    out.add(new Mark(f.key(), f.shortKey(), members.get(0).status(),
                                     List.copyOf(members)));
                }
            } else {
                out.add(new Mark(e.tradition().key(), e.tradition().shortKey(),
                                 e.status(), List.of(e)));
            }
        }
        return List.copyOf(out);
    }

    /** How many traditions belong to a family -- the denominator the collapse
     *  rule checks against, so an unrecorded member blocks the collapse. */
    private static int sizeOf(final Family aFamily) {
        int n = 0;
        for (final Tradition t : Tradition.values()) if (t.family() == aFamily) n++;
        return n;
    }

    /** Every tradition this table can speak for, so a legend can list them. */
    public static List<Tradition> traditions() {
        return new ArrayList<>(List.of(Tradition.values()));
    }
}

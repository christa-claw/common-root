// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Christa Claw
package org.religioustext.app.canon;

/**
 * A community whose canon this site reports.
 *
 * <p>The axis is deliberately finer than "Judaism / Christianity / Islam".
 * "Christian" is not a canon: a chip reading Christian would be false for
 * Tobit (in for Rome, out for Geneva), false for 1 Enoch (in for Ethiopia,
 * out for everyone else in the list) and false for Revelation (absent from
 * the Byzantine lectionary and from the Peshitta). The branches disagree with
 * each other, and flattening them would hide exactly the disagreement a
 * reader comes here to see.
 *
 * <p>Two entries carry a standing caveat the info pages must state rather
 * than resolve:
 * <ul>
 *   <li>{@link #ETHIOPIAN_TEWAHEDO} -- there is no single agreed Ethiopian
 *       list. The "broader" and "narrower" canons differ, and which is
 *       authoritative is itself contested. Entries here follow the broader
 *       canon and say so.</li>
 *   <li>{@link #ORIENTAL_ORTHODOX} -- a family, not one canon. The Syriac
 *       Peshitta omits 2 Peter, 2-3 John, Jude and Revelation; the Armenian
 *       and Coptic lists differ again. Used here only where the family
 *       agrees; where it does not, the specific church is named instead.</li>
 * </ul>
 *
 * @author Christa Claw
 * @version 1.3.5-SNAPSHOT
 * @since 1.3.5-SNAPSHOT
 */
public enum Tradition {

    /** Rabbinic Judaism. */
    JEWISH("canon.tradition.jewish", Family.JUDAISM),

    /** Beta Israel -- the only Jewish community holding 1 Enoch canonical. */
    BETA_ISRAEL("canon.tradition.betaIsrael", Family.JUDAISM),

    PROTESTANT("canon.tradition.protestant", Family.CHRISTIANITY),
    CATHOLIC("canon.tradition.catholic", Family.CHRISTIANITY),
    EASTERN_ORTHODOX("canon.tradition.easternOrthodox", Family.CHRISTIANITY),

    /** See the class note: a family, not one canon. */
    ORIENTAL_ORTHODOX("canon.tradition.orientalOrthodox", Family.CHRISTIANITY),

    /** See the class note: broader canon, contested. */
    ETHIOPIAN_TEWAHEDO("canon.tradition.ethiopianTewahedo", Family.CHRISTIANITY),

    /**
     * The three branches below receive the SAME Qur'anic text -- same 114
     * surahs, same content -- so on the Qur'an and on the earlier scriptures
     * they collapse to one mark and nothing is lost. They are named separately
     * because the hadīth canons genuinely differ: Kutub al-Sittah, the Four
     * Books, and Musnad al-Rabīʿ are three different bodies of scripture, and
     * a single "Islam" mark would have to misstate at least two of them.
     */
    SUNNI("canon.tradition.sunni", Family.ISLAM),
    SHIA("canon.tradition.shia", Family.ISLAM),
    IBADI("canon.tradition.ibadi", Family.ISLAM),

    /** The Latter-day Saint standard works. A family of one, so never
     *  collapsed: there is nothing to collapse it with. */
    LDS("canon.tradition.lds", null);

    private final String key;
    private final Family family;

    Tradition(final String aKey, final Family aFamily) {
        this.key = aKey;
        this.family = aFamily;
    }

    /** The group this tradition collapses into, or {@code null} when it stands
     *  alone. See {@link Family}. */
    public Family family() { return family; }

    /** i18n key for this tradition's full name. */
    public String key() { return key; }

    /**
     * i18n key for the one- or two-letter mark the reader shows.
     *
     * <p>Deliberately a translated string and not the first letter of
     * {@link #key()}: the initial has to follow the READER'S language, and
     * Catholic is {@code katolinen} in Finnish and {@code katolsk} in Swedish.
     * Deriving a letter from the English would print a J beside a Finnish page
     * that says juutalainen, which is nonsense.
     *
     * <p>The letters also have to be distinct within a language, and English
     * already collides: Eastern Orthodox and Ethiopian Tewahedo both begin E.
     * The bundle resolves that (EO / ET); a translator must do the same.
     */
    public String shortKey() { return key + ".short"; }
}

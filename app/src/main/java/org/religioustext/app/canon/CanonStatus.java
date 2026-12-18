// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Christa Claw
package org.religioustext.app.canon;

/**
 * What standing a book has in one tradition's canon.
 *
 * <p>Deliberately not a boolean. "Is this scripture?" has no tradition-free
 * answer, and the two texts that forced this type to exist prove it from both
 * ends: 1 Enoch is canonical scripture in Ethiopia and excluded in Rome and
 * Geneva, while the Apocalypse of Peter is canonical nowhere today yet was
 * listed as received in the Muratorian Fragment. A chip that could only say
 * yes or no would have to lie about one of them.
 *
 * <p>{@link #CONFIRMED} is the status that most needed a name. The Qur'an names
 * three prior books -- Tawr\u0101t, Zab\u016br, Inj\u012bl -- as genuine revelation, tells
 * its hearers to consult them (Q 5:43, 5:47, 3:93), and sets the Qur'an over
 * them as {@code muhaymin}, guardian and confirmer (Q 5:48). That is neither
 * "in the canon" nor "rejected", and rendering it as either misstates the
 * doctrine. Note what this status does NOT assert: the claim that the received
 * texts are textually corrupt ({@code ta\u1e25r\u012bf al-laf\u1e93}) is a later polemical
 * development, not the Qur'an's own position, and this vocabulary does not
 * carry it.
 *
 * <p>A book with no entry for a tradition is ABSENT from it -- not rejected,
 * simply not part of that tradition's literature. Absence renders nothing;
 * there is no chip for "the Book of Mormon is not in the Tanakh", because no
 * one ever proposed that it was.
 *
 * @author Christa Claw
 * @version 1.3.5-SNAPSHOT
 * @since 1.3.5-SNAPSHOT
 */
public enum CanonStatus {

    /** In the canon proper. */
    CANONICAL("canon.status.canonical", "solid"),

    /** Canonical, but in an explicitly second tier: the Catholic deuterocanon,
     *  the Orthodox anagignoskomena. Canonical for doctrine, received later. */
    DEUTEROCANONICAL("canon.status.deuterocanonical", "solid"),

    /** Received now but historically contested, or received unevenly:
     *  Revelation, absent from the Byzantine lectionary and from the Peshitta. */
    DISPUTED("canon.status.disputed", "dashed"),

    /** Affirmed as genuine prior revelation without being part of this
     *  tradition's own scripture. See the class note. */
    CONFIRMED("canon.status.confirmed", "double"),

    /** Explicitly placed outside the canon by this tradition -- a position
     *  taken, not a silence. */
    EXCLUDED("canon.status.excluded", "dotted");

    private final String key;
    private final String border;
    private final String glyph;

    CanonStatus(final String aKey, final String aBorder) {
        this.key = aKey;
        this.border = aBorder;
        this.glyph = switch (aKey.substring(aKey.lastIndexOf('.') + 1)) {
            case "canonical"        -> "\u25cf";   // filled
            case "deuterocanonical" -> "\u25c9";   // filled, ringed: in, at one remove
            case "disputed"         -> "\u25cb";   // hollow
            case "confirmed"        -> "\u2248";   // the lineage ladder's "related, not the same"
            default                 -> "\u00b7";   // a dot: outside
        };
    }

    /**
     * A glyph that says the standing without using colour at all.
     *
     * <p>The five read as a scale -- filled, ringed, hollow, approximate, absent
     * -- so the row still carries its meaning in monochrome print, for a
     * colour-blind reader, and in the phone app, whose palette has no spare
     * hues. {@code \u2248} is borrowed deliberately from the lineage ladder's
     * unattested witness: in both places it means related but not the same thing.
     *
     * <p>Chosen for font coverage as much as for sense. {@code \u25d0} (half-filled)
     * would have been the obvious mark for a second tier and was dropped: it
     * falls back to a wedge in common UI stacks.
     */
    public String glyph() { return glyph; }

    /** i18n key for this status's short label. */
    public String key() { return key; }

    /** The chip's CSS class. Appearance -- hue, border style, night variant --
     *  lives in {@code canon.css}, because colour has to change with the theme
     *  and an inline style cannot. Status is carried by BOTH hue and border
     *  style there, never hue alone. */
    public String cssClass() { return "canon-" + name().toLowerCase(java.util.Locale.ROOT); }

    /** The border style {@code canon.css} gives this status; kept so the Java
     *  stays the single source of truth for the non-colour channel. */
    public String borderStyle() { return border; }
}

// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Christa Claw
package org.religioustext.app.canon;

/**
 * A group of traditions that usually, but not always, agree about a book.
 *
 * <p>Exists so the reader can say the shorter true thing. Genesis is canonical
 * for every Christian branch, and printing five marks to say so is noise;
 * Tobit is where they part, and printing one mark to cover that would be a
 * lie. {@link CanonRegistry#marksFor} collapses a family to a single mark only
 * when every one of its members is recorded and they agree, and shows the
 * members otherwise -- so the row grows exactly where the traditions disagree
 * and shrinks where they do not.
 *
 * <p>A family mark never hides the authorities behind it: the collapsed chip
 * carries each member's own citation, because a shared conclusion is not a
 * shared reason. The Jewish canon and the Beta Israel canon both hold Genesis,
 * and they do not hold it on the same authority.
 *
 * @author Christa Claw
 * @version 1.3.5-SNAPSHOT
 * @since 1.3.5
 */
public enum Family {

    JUDAISM("canon.family.judaism"),
    CHRISTIANITY("canon.family.christianity"),
    ISLAM("canon.family.islam");

    private final String key;

    Family(final String aKey) { this.key = aKey; }

    /** i18n key for the family's full name. */
    public String key() { return key; }

    /** i18n key for the family's mark. See {@link Tradition#shortKey()} on why
     *  these are translated rather than cut from the English. */
    public String shortKey() { return key + ".short"; }
}

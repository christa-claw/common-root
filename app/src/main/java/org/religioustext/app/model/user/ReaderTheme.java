// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Christa Claw
package org.religioustext.app.model.user;

import java.util.Locale;

/**
 * Day or night: the page's colours, light text on a dark page at night.
 *
 * <p>Resolved from "who is reading", as {@link ReaderLook} is: a signed-OUT reader
 * always gets the day page ({@value #GUEST}); a signed-IN reader follows their
 * device's light or dark setting ({@value #DEVICE}, the empty string) unless their
 * preferences fix it to {@value #LIGHT} or {@value #DARK}. The stored column is
 * nullable for that reason: null means "follow the device".
 *
 * <p>These four values are also what the page-head script
 * ({@code ThemeToggle.bootScript}) and the API ({@code /api/v1/me/preferences},
 * field {@code theme}) carry, so they are the whole vocabulary.
 *
 * @author Christa Claw
 * @version 1.2.8-SNAPSHOT
 * @since 1.2.8
 */
public final class ReaderTheme {

    /** Follow the device's light or dark setting; stored as null. */
    public static final String DEVICE = "";
    /** Always the day page. */
    public static final String LIGHT = "light";
    /** Always the night page. */
    public static final String DARK = "dark";
    /** A signed-out reader: always the day page, and no switch to change it. */
    public static final String GUEST = "guest";

    private ReaderTheme() { }

    /**
     * The mode a reader gets.
     *
     * @param aSignedIn whether the reader is signed in
     * @param aPrefs    their stored preferences, or {@code null}
     * @return {@value #GUEST} for a signed-out reader, else {@value #LIGHT},
     *         {@value #DARK} or {@value #DEVICE}
     */
    public static String of(final boolean aSignedIn, final UserPreferences aPrefs) {
        if (!aSignedIn) return GUEST;
        return normalize(aPrefs == null ? null : aPrefs.getReaderTheme());
    }

    /**
     * A stored or submitted value as one of the three choices.
     *
     * @param aValue anything, including {@code null}
     * @return {@value #LIGHT} or {@value #DARK} when it names one, else {@value #DEVICE}
     */
    public static String normalize(final String aValue) {
        if (aValue == null) return DEVICE;
        final String v = aValue.trim().toLowerCase(Locale.ROOT);
        return LIGHT.equals(v) || DARK.equals(v) ? v : DEVICE;
    }

    /**
     * Whether a submitted value is one of the three choices.
     *
     * @param aValue the value; {@code null} is not
     * @return true for {@value #DEVICE}, {@value #LIGHT} or {@value #DARK}
     */
    public static boolean valid(final String aValue) {
        return DEVICE.equals(aValue) || LIGHT.equals(aValue) || DARK.equals(aValue);
    }

    /**
     * The value to store for a choice.
     *
     * @param aChoice one of the three choices
     * @return {@code null} for {@value #DEVICE}, else the choice
     */
    public static String stored(final String aChoice) {
        final String v = normalize(aChoice);
        return DEVICE.equals(v) ? null : v;
    }
}

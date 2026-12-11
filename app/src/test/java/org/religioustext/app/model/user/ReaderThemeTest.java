// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Christa Claw
package org.religioustext.app.model.user;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** {@link ReaderTheme}: day/night is a signed-in feature; empty follows the device. */
class ReaderThemeTest {

    @Test
    void aSignedOutReaderAlwaysGetsTheDayPage() {
        final UserPreferences night = new UserPreferences();
        night.setReaderTheme("dark");
        assertThat(ReaderTheme.of(false, night)).isEqualTo(ReaderTheme.GUEST);
        assertThat(ReaderTheme.of(false, null)).isEqualTo(ReaderTheme.GUEST);
    }

    @Test
    void aSignedInReaderFollowsTheDeviceUntilTheyChoose() {
        assertThat(ReaderTheme.of(true, null)).isEqualTo(ReaderTheme.DEVICE);
        final UserPreferences p = new UserPreferences();
        assertThat(ReaderTheme.of(true, p)).isEqualTo(ReaderTheme.DEVICE);
        p.setReaderTheme("dark");
        assertThat(ReaderTheme.of(true, p)).isEqualTo(ReaderTheme.DARK);
        p.setReaderTheme("LIGHT");
        assertThat(ReaderTheme.of(true, p)).isEqualTo(ReaderTheme.LIGHT);
        p.setReaderTheme("sepia");
        assertThat(ReaderTheme.of(true, p)).as("an unknown value follows the device").isEqualTo(ReaderTheme.DEVICE);
    }

    @Test
    void followTheDeviceIsStoredAsNull() {
        assertThat(ReaderTheme.stored("")).isNull();
        assertThat(ReaderTheme.stored("dark")).isEqualTo("dark");
        assertThat(ReaderTheme.valid("")).isTrue();
        assertThat(ReaderTheme.valid("guest")).as("guest is never a choice").isFalse();
        assertThat(ReaderTheme.valid(null)).isFalse();
    }
}

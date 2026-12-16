// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Christa Claw
package org.religioustext.app.ui.components;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Pins which stored paths {@link AccountLinks#isSafeReturnPath} lets the home page
 * forward to after sign-in: pages on this site, never another host, never the
 * sign-in pages themselves.
 *
 * @author Christa Claw
 * @version 1.3.3-SNAPSHOT
 * @since 1.3.3
 */
class AccountLinksTest {

    @Test
    void acceptsPagesOnThisSite() {
        assertThat(AccountLinks.isSafeReturnPath("/topics/islam/taqiyya")).isTrue();
        assertThat(AccountLinks.isSafeReturnPath("/reader?c1.ref=JHN.1.1")).isTrue();
        assertThat(AccountLinks.isSafeReturnPath("/texts")).isTrue();
        assertThat(AccountLinks.isSafeReturnPath("/edition/KJV")).isTrue();
    }

    @Test
    void refusesOtherHostsAndOddPaths() {
        assertThat(AccountLinks.isSafeReturnPath(null)).isFalse();
        assertThat(AccountLinks.isSafeReturnPath("")).isFalse();
        assertThat(AccountLinks.isSafeReturnPath("/")).isFalse();
        assertThat(AccountLinks.isSafeReturnPath("topics")).isFalse();
        assertThat(AccountLinks.isSafeReturnPath("//evil.example/x")).isFalse();
        assertThat(AccountLinks.isSafeReturnPath("/\\evil.example")).isFalse();
        assertThat(AccountLinks.isSafeReturnPath("https://evil.example")).isFalse();
        assertThat(AccountLinks.isSafeReturnPath("/x?next=https://evil.example")).isFalse();
    }

    @Test
    void refusesTheSignInPagesThemselves() {
        assertThat(AccountLinks.isSafeReturnPath("/login")).isFalse();
        assertThat(AccountLinks.isSafeReturnPath("/login?error")).isFalse();
        assertThat(AccountLinks.isSafeReturnPath("/register")).isFalse();
        assertThat(AccountLinks.isSafeReturnPath("/logout")).isFalse();
    }
}

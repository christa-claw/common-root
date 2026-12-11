// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Christa Claw
package org.religioustext.app.service;

import com.vaadin.flow.spring.security.AuthenticationContext;
import org.religioustext.app.model.user.ReaderTheme;
import org.springframework.stereotype.Service;

/**
 * The current reader's day/night choice: read when the page head is written, and
 * saved when they press the switch or change it in Preferences.
 *
 * <p>Day/night is a signed-in feature, like the book look: a signed-out reader is
 * always {@link ReaderTheme#GUEST} and has nothing to save.
 *
 * @author Christa Claw
 * @version 1.2.8-SNAPSHOT
 * @since 1.2.8
 * @see ReaderTheme
 */
@Service
public class ReaderThemeService {

    private final AuthenticationContext authContext;
    private final UserPreferencesService prefs;

    /**
     * @param anAuthContext            who is reading
     * @param aUserPreferencesService  where the choice is kept
     */
    public ReaderThemeService(final AuthenticationContext anAuthContext,
                              final UserPreferencesService aUserPreferencesService) {
        this.authContext = anAuthContext;
        this.prefs = aUserPreferencesService;
    }

    /** @return whether the current reader is signed in, and so may choose */
    public boolean signedIn() {
        return authContext.isAuthenticated();
    }

    /**
     * @return the current reader's mode: {@link ReaderTheme#GUEST} when signed out,
     *         else their stored choice ({@link ReaderTheme#DEVICE} when they made none)
     */
    public String current() {
        if (!signedIn()) return ReaderTheme.GUEST;
        return ReaderTheme.of(true,
            prefs.find(authContext.getPrincipalName().orElse("")).orElse(null));
    }

    /**
     * Keeps the signed-in reader's choice; does nothing for a signed-out reader or a
     * value that is not a choice.
     *
     * @param aChoice {@link ReaderTheme#DEVICE}, {@link ReaderTheme#LIGHT} or {@link ReaderTheme#DARK}
     */
    public void save(final String aChoice) {
        if (!signedIn() || !ReaderTheme.valid(aChoice)) return;
        final String email = authContext.getPrincipalName().orElse("");
        if (email.isBlank()) return;
        prefs.save(email, p -> p.setReaderTheme(ReaderTheme.stored(aChoice)));
    }
}

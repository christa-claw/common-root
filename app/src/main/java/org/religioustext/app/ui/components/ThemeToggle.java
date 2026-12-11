// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Christa Claw
package org.religioustext.app.ui.components;

import com.vaadin.flow.component.html.NativeButton;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.server.VaadinService;
import org.religioustext.app.model.user.ReaderTheme;
import org.religioustext.app.service.ReaderThemeService;

import java.util.function.Consumer;

/**
 * The day/night switch for a signed-in reader, in the site header and the reader
 * toolbar: light text on a dark page, or the reverse.
 *
 * <p><b>A signed-in feature,</b> like the book look. A signed-out reader always
 * gets the day page and no switch ({@link #ifSignedIn} gives {@code null}). A
 * signed-in reader follows their device's light or dark setting
 * ({@code prefers-color-scheme}, and keeps following it at dusk) until they press
 * this button. The choice is kept in their account
 * ({@code user_preferences.reader_theme}), so it follows them to any browser and
 * to the Android app. Flipping back to what the device already says stores "follow
 * the device" again: two states on the button, three in effect.
 *
 * <p><b>Why the mode is applied client-side.</b> It has to be in place before the
 * first paint, or a night reader sees a white flash on every page load, and only
 * the browser knows the device setting at that moment. So {@link #bootScript}
 * runs in the page head (added by {@code ReligiousTextsApp.configurePage}, which
 * fills in the reader's stored choice) and sets Lumo's {@code theme="dark"} on
 * {@code <html>}. Lumo's own colours follow from that attribute; the site's
 * hard-coded colours follow through the {@code --cr-*} variables in the theme's
 * {@code styles.css}. A press flips the page at once and then tells the server
 * the new choice to keep.
 *
 * @author Christa Claw
 * @version 1.2.8-SNAPSHOT
 * @since 1.2.8
 * @see ReaderTheme
 */
public class ThemeToggle extends NativeButton {

    /** The event the button fires, carrying the new choice, for the server to keep. */
    private static final String CHANGED = "cr-theme-change";

    /**
     * The page-head script: applies the reader's mode to {@code <html>} and defines
     * {@code window.crTheme}. Runs before the body renders.
     *
     * @param aChoice the reader's mode, as {@link ReaderThemeService#current()}
     *                gives it: {@link ReaderTheme#GUEST}, {@link ReaderTheme#DEVICE},
     *                {@link ReaderTheme#LIGHT} or {@link ReaderTheme#DARK}
     * @return the script, without {@code <script>} tags
     */
    public static String bootScript(final String aChoice) {
        final String choice = ReaderTheme.GUEST.equals(aChoice) ? aChoice : ReaderTheme.normalize(aChoice);
        return "(function () {\n"
            + "  var choice = '" + choice + "', root = document.documentElement;\n"
            + """
              var mq = window.matchMedia ? window.matchMedia('(prefers-color-scheme: dark)') : null;
              function device() { return mq && mq.matches ? 'dark' : 'light'; }
              function mode() { return choice === 'guest' ? 'light' : (choice || device()); }
              function apply() {
                var m = mode();
                root.setAttribute('theme', m);
                document.querySelectorAll('.theme-toggle').forEach(function (b) { b.setAttribute('aria-pressed', String(m === 'dark')); });
              }
              window.crTheme = {
                sync: apply,
                set: function (aChoice) { choice = aChoice; apply(); },
                toggle: function () {
                  var next = mode() === 'dark' ? 'light' : 'dark';
                  choice = next === device() ? '' : next;
                  apply();
                  return choice;
                }
              };
              apply();
              if (mq && mq.addEventListener) { mq.addEventListener('change', function () { if (choice === '') { apply(); } }); }
            })();
            """;
    }

    /**
     * The switch for the current reader, or nothing for a signed-out one.
     *
     * @param aLabel the translated accessible name and tooltip, {@code theme.toggle}
     * @return a switch that keeps the choice in the reader's account, or {@code null}
     *         when the reader is not signed in
     */
    public static ThemeToggle ifSignedIn(final String aLabel) {
        final ReaderThemeService service =
            VaadinService.getCurrent().getInstantiator().getOrCreate(ReaderThemeService.class);
        return service.signedIn() ? new ThemeToggle(aLabel, service::save) : null;
    }

    /**
     * Builds the button: a moon by day (press for night), a sun by night.
     *
     * @param aLabel  the translated accessible name and tooltip, {@code theme.toggle}
     * @param aSaver  keeps the new choice ({@link ReaderTheme#DEVICE},
     *                {@link ReaderTheme#LIGHT} or {@link ReaderTheme#DARK})
     */
    public ThemeToggle(final String aLabel, final Consumer<String> aSaver) {
        final Span moon = new Span("☾");
        moon.addClassName("tt-moon");
        final Span sun = new Span("☀︎");
        sun.addClassName("tt-sun");
        add(moon, sun);
        addClassName("theme-toggle");
        getElement().setAttribute("type", "button");
        getElement().setAttribute("aria-label", aLabel);
        getElement().setAttribute("title", aLabel);
        getElement().addEventListener(CHANGED, e -> aSaver.accept(e.getEventData().getString("event.detail")))
            .addEventData("event.detail");
        getElement().executeJs(
            "this.addEventListener('click', () => {"
            + "  if (!window.crTheme) return;"
            + "  this.dispatchEvent(new CustomEvent($0, { detail: window.crTheme.toggle() }));"
            + "});"
            + "window.crTheme && window.crTheme.sync();", CHANGED);
    }
}

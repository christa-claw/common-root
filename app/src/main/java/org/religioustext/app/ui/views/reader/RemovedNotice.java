// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Christa Claw
package org.religioustext.app.ui.views.reader;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.html.Anchor;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.notification.Notification;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.List;
import java.util.Locale;
import org.religioustext.app.i18n.LocaleUtil;
import org.religioustext.app.service.RemovedEditions;
import org.religioustext.app.service.RemovedEditions.Removed;

/**
 * The note a reader link gets when a column names an edition that was removed from the
 * site: which edition, when, and why, and that the column shows another edition instead.
 *
 * <p>Without it the reader quietly opened the default edition for the reference, so a
 * copied link to a removed edition looked like a broken link or a wrong one. The note
 * stays until it is closed, and links to the list under "Removed texts" on
 * {@code /texts}.
 *
 * @author Christa Claw
 * @version 1.3.15-SNAPSHOT
 * @since 1.3.15
 * @see RemovedEditions
 */
public final class RemovedNotice {

    /** The anchor of the list on {@code /texts}. */
    public static final String TEXTS_HREF = "/texts#removed";

    private RemovedNotice() { }

    /**
     * The removed editions a link's tokens name, once each, in the link's order.
     *
     * @param theTokens the {@code cN.src} tokens the catalogue did not know
     * @param aRemoved  the removed editions
     * @return those that are on the list; tokens that are simply unknown are left out
     */
    static List<Removed> named(final List<String> theTokens, final RemovedEditions aRemoved) {
        return theTokens.stream().map(aRemoved::byAbbreviation)
            .flatMap(java.util.Optional::stream).distinct().toList();
    }

    /**
     * "Qur'an — Warsh … was removed from Common Root? on 31 December 2026. Its
     * publisher … asked …".
     *
     * @param aRemoved the removed edition
     * @param aHost    a component, for the bundles
     * @return the sentence in the reader's language
     */
    public static String sentence(final Removed aRemoved, final Component aHost) {
        final Locale locale = LocaleUtil.currentLocale();
        return aHost.getTranslation("removed.notice", locale, aRemoved.name(),
            date(aRemoved.removed(), locale), aHost.getTranslation(aRemoved.reasonKey(), locale));
    }

    /**
     * @param aDate   a day
     * @param aLocale the reader's language
     * @return the day written out, e.g. "31 December 2026" or "31. joulukuuta 2026"
     */
    public static String date(final LocalDate aDate, final Locale aLocale) {
        return aDate.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG).withLocale(aLocale));
    }

    /**
     * Open the note for the removed editions among a link's unknown tokens; nothing
     * happens when none of them is removed.
     *
     * @param aHost     the reader, for the bundles
     * @param theTokens the {@code cN.src} tokens the catalogue did not know
     */
    public static void show(final Component aHost, final List<String> theTokens) {
        final List<Removed> gone = named(theTokens, RemovedEditions.shared());
        if (gone.isEmpty()) return;
        final Locale locale = LocaleUtil.currentLocale();
        final Notification n = new Notification();
        n.setDuration(0);
        n.setPosition(Notification.Position.TOP_CENTER);
        final Div box = new Div();
        box.getStyle().set("max-width", "560px").set("line-height", "1.5");
        for (final Removed r : gone) {
            box.add(new Paragraph(sentence(r, aHost)));
        }
        box.add(new Paragraph(aHost.getTranslation(gone.size() == 1
            ? "removed.notice.instead" : "removed.notice.insteadMany", locale)));
        final Anchor more = new Anchor(TEXTS_HREF, aHost.getTranslation("removed.notice.more", locale));
        final Button close = new Button(aHost.getTranslation("removed.notice.close", locale), e -> n.close());
        close.addThemeVariants(ButtonVariant.LUMO_SMALL, ButtonVariant.LUMO_TERTIARY_INLINE);
        close.getStyle().set("margin-left", "16px");
        final Div actions = new Div(more, close);
        box.add(actions);
        box.getChildren().filter(c -> c instanceof Paragraph)
            .forEach(c -> c.getElement().getStyle().set("margin", "0 0 8px"));
        n.add(box);
        n.open();
    }
}

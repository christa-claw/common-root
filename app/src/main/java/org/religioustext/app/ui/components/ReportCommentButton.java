// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Christa Claw
package org.religioustext.app.ui.components;

import com.vaadin.flow.component.HasComponents;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.radiobutton.RadioButtonGroup;
import com.vaadin.flow.component.textfield.TextArea;
import com.vaadin.flow.server.VaadinService;
import com.vaadin.flow.spring.security.AuthenticationContext;

import org.religioustext.app.service.CommentQueryService.VerseComment;
import org.religioustext.app.service.CommentReportService;

import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * The ⚑ on a published comment: opens a small dialog to report it as offensive, spam or
 * something else, with optional words for the moderators, and hands the report to
 * {@link CommentReportService}. Signed-out readers can report too.
 *
 * @author Christa Claw
 * @version 1.3.3-SNAPSHOT
 * @since 1.3.3
 */
public final class ReportCommentButton extends Button {

    private final transient CommentReportService reports;
    private final transient Function<String, String> t;
    private final String publicId;
    private final transient Supplier<String> reporterEmail;

    /**
     * @param aCommentReportService records and forwards the report
     * @param aTranslator           the page's translation lookup
     * @param aPublicId             the comment's public id
     * @param aReporterEmail        the signed-in reader's e-mail, or {@code null} when signed out
     */
    public ReportCommentButton(final CommentReportService aCommentReportService,
                               final Function<String, String> aTranslator, final String aPublicId,
                               final Supplier<String> aReporterEmail) {
        super(VaadinIcon.FLAG_O.create());
        this.reports = aCommentReportService;
        this.t = aTranslator;
        this.publicId = aPublicId;
        this.reporterEmail = aReporterEmail;
        addThemeVariants(ButtonVariant.LUMO_TERTIARY_INLINE, ButtonVariant.LUMO_SMALL);
        setTooltipText(t.apply("report.button"));
        getElement().setAttribute("aria-label", t.apply("report.button"));
        addClickListener(e -> openDialog());
    }

    /**
     * Adds the ⚑ to a comment card's action row when the comment is someone else's and
     * public; one's own comments and private ones have nothing to report.
     *
     * @param aRow         the card's action row
     * @param aComment     the comment the card shows
     * @param aTranslator  the page's translation lookup
     * @param anAuthContext who is signed in, if anyone
     */
    public static void addTo(final HasComponents aRow, final VerseComment aComment,
                             final Function<String, String> aTranslator, final AuthenticationContext anAuthContext) {
        if (aComment.own() || aComment.unpublished() || aComment.publicId() == null || aComment.publicId().isBlank()) {
            return;
        }
        aRow.add(new ReportCommentButton(
            VaadinService.getCurrent().getInstantiator().getOrCreate(CommentReportService.class),
            aTranslator, aComment.publicId(), () -> anAuthContext.getPrincipalName().orElse(null)));
    }

    private void openDialog() {
        final Dialog dialog = new Dialog();
        dialog.setHeaderTitle(t.apply("report.title"));
        dialog.setMaxWidth("440px");

        final RadioButtonGroup<String> reason = new RadioButtonGroup<>();
        reason.setItems(List.of("offensive", "spam", "other"));
        reason.setItemLabelGenerator(r -> t.apply("report.reason." + r));
        reason.setValue("offensive");

        final TextArea detail = new TextArea(t.apply("report.detail"));
        detail.setMaxLength(CommentReportService.MAX_DETAIL_CHARS);
        detail.setWidthFull();

        final Paragraph lead = new Paragraph(t.apply("report.lead"));
        lead.getStyle().set("margin-top", "0").set("font-size", "14px");
        dialog.add(lead, reason, detail);

        final Button send = new Button(t.apply("report.send"), e -> {
            final boolean taken = reports.report(publicId, reason.getValue(), detail.getValue(),
                reporterEmail.get());
            dialog.close();
            Notification.show(t.apply(taken ? "report.thanks" : "report.gone"), 4000,
                Notification.Position.BOTTOM_START);
        });
        send.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        dialog.getFooter().add(new Button(t.apply("action.cancel"), e -> dialog.close()), send);
        dialog.open();
    }
}

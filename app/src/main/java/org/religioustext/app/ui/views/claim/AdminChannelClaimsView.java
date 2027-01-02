// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Christa Claw
package org.religioustext.app.ui.views.claim;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.html.Anchor;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.spring.security.AuthenticationContext;
import jakarta.annotation.security.RolesAllowed;
import java.time.format.DateTimeFormatter;
import java.util.List;
import org.religioustext.app.model.user.ChannelClaim;
import org.religioustext.app.service.ChannelClaimService;

/**
 * The administrator's review of channel claims: each proven claim with its evidence, to approve
 * or reject. Approving makes the claimant the channel's founding member and creates the channel's
 * member group and org ACL; rejecting changes nothing. Either way the claimant is told by email.
 * English only, like the other admin pages.
 *
 * @author Christa Claw
 * @version 1.3.14-SNAPSHOT
 * @since 1.3.14
 * @see ChannelClaimService#approve(String, String)
 */
@Route("admin/claims")
@PageTitle("Channel claims — Common Root?")
@RolesAllowed("ADMIN")
public class AdminChannelClaimsView extends VerticalLayout {

    /** Claim times are stored on the app's UTC clock (ClockConfig); say so rather than pass them off as local. */
    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm 'UTC'");

    private final ChannelClaimService claims;
    private final String              email;
    private final Div                 waiting = new Div();
    private final Div                 decided = new Div();

    public AdminChannelClaimsView(final ChannelClaimService aClaimService,
                                  final AuthenticationContext anAuthContext) {
        this.claims = aClaimService;
        this.email  = anAuthContext.getPrincipalName().orElse("");
        setMaxWidth("900px");
        getStyle().set("margin", "0 auto");

        final Div nav = new Div(new Anchor("admin/acls", "Access control (ACLs) →"), new Span("  "),
            new Anchor("admin/accessors", "Users & groups →"));
        add(new H2("Channel claims"), nav, new Paragraph("A claim reaches this list once its claimant has "
            + "proved control of the channel: a confirmation link opened from the channel's outreach "
            + "address, or a code found in its YouTube description. Check the evidence, then decide. "
            + "Approving makes the claimant the channel's founding member."), waiting, decided);
        refresh();
    }

    private void refresh() {
        waiting.removeAll();
        decided.removeAll();
        final List<ChannelClaim> open = claims.pendingReview();
        waiting.add(new H3("Waiting for review (" + open.size() + ")"));
        if (open.isEmpty()) waiting.add(new Paragraph("Nothing to review."));
        for (final ChannelClaim c : open) waiting.add(card(c, true));
        final List<ChannelClaim> done = claims.recentlyDecided(20);
        if (!done.isEmpty()) {
            decided.add(new H3("Recently decided"));
            for (final ChannelClaim c : done) decided.add(card(c, false));
        }
    }

    private Component card(final ChannelClaim aClaim, final boolean theOpenFlag) {
        final Div box = new Div();
        box.getStyle().set("border", "1px solid var(--lumo-contrast-10pct)").set("border-radius", "6px")
            .set("padding", "10px 14px").set("margin-bottom", "8px");
        final Span head = new Span(aClaim.getChannel().getDisplayName() + " — claimed by "
            + ChannelClaimService.claimantLabel(aClaim.getClaimant()));
        head.getStyle().set("font-weight", "600");
        final Paragraph evidence = new Paragraph(
            (aClaim.getMethod() == ChannelClaim.Method.email ? "By email. " : "By description code. ")
            + (aClaim.getEvidence() == null ? "" : aClaim.getEvidence())
            + (aClaim.getProvenAt() == null ? "" : " Proven " + WHEN.format(aClaim.getProvenAt()) + "."));
        evidence.getStyle().set("margin", "4px 0").set("font-size", "14px");
        box.add(head, evidence);
        final List<String> urls = claims.channelUrls(aClaim.getChannel());
        if (!urls.isEmpty()) {
            final Div links = new Div(new Span("Channel: "));
            for (final String u : urls) {
                final Anchor a = new Anchor(u, u);
                a.setTarget("_blank");
                links.add(a, new Span(" "));
            }
            links.getStyle().set("font-size", "13px");
            box.add(links);
        }
        if (theOpenFlag) {
            final Button approve = new Button("Approve", e -> decide(() -> claims.approve(email, aClaim.getId()),
                "Approved: " + aClaim.getClaimant().getEmail() + " now holds " + aClaim.getChannel().getDisplayName()));
            approve.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
            final Button reject = new Button("Reject", e -> decide(() -> claims.reject(email, aClaim.getId()),
                "Rejected. The claimant has been told."));
            reject.addThemeVariants(ButtonVariant.LUMO_ERROR, ButtonVariant.LUMO_TERTIARY);
            final Div buttons = new Div(approve, reject);
            buttons.getStyle().set("display", "flex").set("gap", "8px").set("margin-top", "6px");
            box.add(buttons);
        } else {
            final Span outcome = new Span(aClaim.getStatus() + (aClaim.getDecidedAt() == null ? ""
                : " · " + WHEN.format(aClaim.getDecidedAt())));
            outcome.getStyle().set("font-size", "13px").set("color", "var(--lumo-secondary-text-color)");
            box.add(outcome);
        }
        return box;
    }

    private void decide(final Runnable anAction, final String aDoneMessage) {
        try {
            anAction.run();
            Notification.show(aDoneMessage, 5000, Notification.Position.TOP_CENTER);
        } catch (final IllegalStateException ex) {
            Notification.show(ex.getMessage(), 6000, Notification.Position.TOP_CENTER);
        }
        refresh();
    }
}

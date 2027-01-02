// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Christa Claw
package org.religioustext.app.ui.views.claim;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeEnterObserver;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.server.auth.AnonymousAllowed;
import java.util.List;
import org.religioustext.app.model.user.ChannelClaim;
import org.religioustext.app.service.ChannelClaimService;
import org.religioustext.app.ui.views.BuildInfo;

/**
 * Where the link in a channel-claim confirmation mail lands ({@code /claim/confirm?token=…}).
 * It names who is claiming which channel and asks the mailbox owner to press Confirm: opening
 * the link alone changes nothing, since mail scanners open links on their own. Once confirmed,
 * the claim waits for an administrator. Open to anyone: the token is the proof, and whoever
 * reads the mailbox need not have an account.
 *
 * @author Christa Claw
 * @version 1.3.14-SNAPSHOT
 * @since 1.3.14
 * @see ChannelClaimService#confirmEmail(String)
 */
@Route("claim/confirm")
@PageTitle("Confirm a channel claim — Common Root?")
@AnonymousAllowed
public class ConfirmChannelClaimView extends VerticalLayout implements BeforeEnterObserver {

    private final ChannelClaimService claims;
    private final Div                 card = new Div();

    public ConfirmChannelClaimView(final ChannelClaimService aClaimService, final BuildInfo aBuildInfo) {
        this.claims = aClaimService;
        setSizeFull();
        setAlignItems(Alignment.CENTER);
        setJustifyContentMode(JustifyContentMode.CENTER);
        card.getStyle().set("width", "100%").set("max-width", "480px");
        add(card, aBuildInfo.pinned());
    }

    /** {@inheritDoc} Shows the claim named by {@code ?token=} and offers to confirm it. */
    @Override
    public void beforeEnter(final BeforeEnterEvent anEvent) {
        final List<String> param = anEvent.getLocation().getQueryParameters().getParameters().get("token");
        final String token = param == null || param.isEmpty() ? null : param.get(0);
        card.removeAll();
        final var claim = claims.pendingEmailClaim(token);
        if (claim.isEmpty()) { unusable(); return; }
        final ChannelClaim c = claim.get();
        final String who = ChannelClaimService.claimantLabel(c.getClaimant());
        final String channel = c.getChannel().getDisplayName();
        final Button confirm = new Button("Confirm", e -> {
            card.removeAll();
            if (claims.confirmEmail(token).isEmpty()) { unusable(); return; }
            card.add(new H2("Thank you"), new Paragraph("You've confirmed that " + who + " may claim "
                + channel + ". An administrator reviews the claim before it takes effect, and tells them "
                + "the result by email."));
        });
        confirm.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        card.add(new H2("Confirm a channel claim"),
            new Paragraph(who + " has asked on Common Root? to claim " + channel + ". Press Confirm if "
                + "this person speaks for the channel. If you don't know them, close this page: "
                + "nothing changes."),
            confirm);
    }

    private void unusable() {
        card.add(new H2("This link doesn't work"), new Paragraph("It may have been used already, or "
            + "it has expired. If you are claiming a channel, start again from the claim page."));
    }
}

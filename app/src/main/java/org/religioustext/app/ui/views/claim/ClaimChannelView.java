// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Christa Claw
package org.religioustext.app.ui.views.claim;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.html.Anchor;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeEnterObserver;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.server.auth.AnonymousAllowed;
import com.vaadin.flow.spring.security.AuthenticationContext;
import java.time.format.DateTimeFormatter;
import java.util.List;
import org.religioustext.app.model.user.ChannelClaim;
import org.religioustext.app.model.user.User;
import org.religioustext.app.service.ChannelClaimService.CheckResult;
import org.religioustext.app.service.ChannelTeamService;
import org.religioustext.app.service.ChannelClaimService;
import org.religioustext.app.service.UserService;
import org.religioustext.app.ui.components.AccountLinks;
import org.religioustext.app.ui.views.BuildInfo;

/**
 * "Claim a channel": a signed-in person picks a channel and proves they speak for it, by a
 * confirmation link to the channel's outreach address or by a code in its YouTube description.
 * A proven claim then waits for an administrator ({@link AdminChannelClaimsView}).
 *
 * <p>English only, like the other account pages (sign-in, password reset): its readers are
 * channel owners, whom the outreach mails also address in English.
 *
 * @author Christa Claw
 * @version 1.3.14-SNAPSHOT
 * @since 1.3.14
 * @see ChannelClaimService
 */
@Route("claim")
@PageTitle("Claim a channel — Common Root?")
@AnonymousAllowed
public class ClaimChannelView extends VerticalLayout implements BeforeEnterObserver {

    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("d MMM yyyy");

    private final ChannelClaimService claims;
    private final String              email;
    private final Div                 card    = new Div();
    private final Div                 options = new Div();
    private final Div                 mine    = new Div();
    private final Div                 teams   = new Div();
    private final ChannelTeamService  team;
    private ComboBox<User>            picker;

    public ClaimChannelView(final ChannelClaimService aClaimService,
                            final ChannelTeamService aTeamService,
                            final UserService aUserService,
                            final AuthenticationContext anAuthContext,
                            final BuildInfo aBuildInfo) {
        this.claims = aClaimService;
        this.team   = aTeamService;
        this.email  = anAuthContext.isAuthenticated() ? anAuthContext.getPrincipalName().orElse("") : "";

        setAlignItems(Alignment.CENTER);
        getStyle().set("overflow", "auto");
        card.getStyle().set("width", "100%").set("max-width", "640px")
            .set("display", "flex").set("flex-direction", "column").set("gap", "8px");

        final H2 title = new H2("Claim a channel");
        title.getStyle().set("margin", "0 0 4px 0");
        card.add(title, note("If you speak for a YouTube channel whose arguments appear on Common Root?, "
            + "you can claim it. Once a claim is approved, you and the team you add can correct and "
            + "manage that channel's arguments. You keep your own account: nobody signs in as the channel."));

        final User me = email.isBlank() ? null : aUserService.findByEmail(email).orElse(null);
        if (me == null) {
            final Button signIn = new Button("Sign in", e -> getUI().ifPresent(ui -> {
                AccountLinks.rememberHere(ui);
                ui.navigate("login");
            }));
            signIn.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
            final Anchor create = new Anchor("/register", "Create an account");
            create.getElement().addEventListener("click", e -> getUI().ifPresent(AccountLinks::rememberHere));
            card.add(note("Sign in, or create an account, to claim a channel."), new Div(signIn), create);
        } else if (!ChannelClaimService.canClaim(me)) {
            card.add(note("This account can't claim a channel. Use a confirmed personal account."));
        } else {
            picker = new ComboBox<>("Channel");
            picker.setItems(claims.claimableChannels());
            picker.setItemLabelGenerator(User::getDisplayName);
            picker.setWidthFull();
            picker.setPlaceholder("Find your channel");
            picker.addValueChangeListener(e -> showOptions(e.getValue()));
            card.add(teams, picker, options, mine);
            refreshTeams();
            refreshMine();
        }
        add(card, aBuildInfo.pinned());
    }

    /** {@inheritDoc} Preselects {@code ?channel=<usr-id>}. */
    @Override
    public void beforeEnter(final BeforeEnterEvent anEvent) {
        if (picker == null) return;
        final List<String> id = anEvent.getLocation().getQueryParameters().getParameters().get("channel");
        if (id != null && !id.isEmpty()) claims.channel(id.get(0)).ifPresent(picker::setValue);
    }

    private void showOptions(final User aChannel) {
        options.removeAll();
        if (aChannel == null) return;
        options.getStyle().set("display", "flex").set("flex-direction", "column").set("gap", "6px");

        options.add(heading("Confirm by email"));
        if (claims.emailAvailable(aChannel)) {
            final boolean several = aChannel.getEmail().contains(",");
            options.add(note("We'll send a confirmation link to "
                + ChannelClaimService.maskEmail(aChannel.getEmail())
                + (several ? ", the addresses we have on record for this channel. Whoever reads either "
                           + "mailbox confirms that you speak for the channel."
                           : ", the address we have on record for this channel. Whoever reads that "
                           + "mailbox confirms that you speak for the channel.")));
            final Button send = new Button("Send confirmation link");
            send.addClickListener(e -> run(() -> {
                final ChannelClaimService.EmailStart start = claims.startEmail(email, aChannel.getId());
                send.setEnabled(false);
                options.add(note(start.sent()
                    ? "Sent. When the link is opened, an administrator reviews the claim."
                    : "A link already went to this channel on " + WHEN.format(start.claim().getCreatedAt())
                      + " and stays valid until " + WHEN.format(start.claim().getExpiresAt())
                      + ", so nothing new was sent. Ask whoever reads that mailbox to open it."));
                refreshMine();
            }));
            options.add(new Div(send));
        } else {
            options.add(note("We have no address on record for this channel, so it can't be confirmed by email."));
        }

        options.add(heading("Put a code in your channel's description"));
        final List<String> urls = claims.channelUrls(aChannel);
        if (urls.isEmpty()) {
            options.add(note("We have no YouTube address on record for this channel."));
        } else {
            options.add(note("This proves you can edit the channel itself. We give you a code; you add it "
                + "anywhere in the channel's description on YouTube, then press Check now. You can remove it "
                + "once the claim is proven."));
            final Button code = new Button("Get a code");
            code.addClickListener(e -> run(() -> {
                claims.startCode(email, aChannel.getId());
                refreshMine();
                code.setEnabled(false);
            }));
            options.add(new Div(code));
        }
    }

    /** A team box for each channel this person owns: members, remove, add by account address. */
    private void refreshTeams() {
        teams.removeAll();
        for (final User ch : team.channelsOwned(email)) {
            final Div box = new Div();
            box.getStyle().set("border", "1px solid var(--lumo-contrast-10pct)").set("border-radius", "6px")
                .set("padding", "8px 12px").set("margin-bottom", "8px");
            box.add(heading("Your team for " + ch.getDisplayName()));
            box.add(note("Members can correct and manage this channel's arguments. Add people by the "
                + "address of their own Common Root? account."));
            for (final ChannelTeamService.Member m : team.team(email, ch.getId())) {
                final Div line = new Div(new Span(m.label() + (m.owner() ? " · owner" : "")));
                line.getStyle().set("display", "flex").set("align-items", "center").set("gap", "8px");
                if (!m.owner()) {
                    final Button remove = new Button("Remove", e -> run(() -> {
                        team.remove(email, ch.getId(), m.userId());
                        refreshTeams();
                    }));
                    remove.addThemeVariants(ButtonVariant.LUMO_TERTIARY_INLINE, ButtonVariant.LUMO_ERROR);
                    line.add(remove);
                }
                box.add(line);
            }
            final TextField who = new TextField();
            who.setPlaceholder("their@address");
            who.setWidth("260px");
            final Button add = new Button("Add", e -> run(() -> {
                team.add(email, ch.getId(), who.getValue());
                refreshTeams();
            }));
            final Div addRow = new Div(who, add);
            addRow.getStyle().set("display", "flex").set("gap", "8px").set("margin-top", "6px");
            box.add(addRow);
            teams.add(box);
        }
    }

    private void refreshMine() {
        mine.removeAll();
        final List<ChannelClaim> list = claims.mine(email);
        if (list.isEmpty()) return;
        mine.getStyle().set("display", "flex").set("flex-direction", "column").set("gap", "6px")
            .set("margin-top", "12px");
        mine.add(heading("Your claims"));
        for (final ChannelClaim c : list) mine.add(row(c));
    }

    private Component row(final ChannelClaim aClaim) {
        final Div box = new Div();
        box.getStyle().set("border", "1px solid var(--lumo-contrast-10pct)").set("border-radius", "6px")
            .set("padding", "8px 12px").set("display", "flex").set("flex-direction", "column").set("gap", "4px");
        final Span head = new Span(aClaim.getChannel().getDisplayName() + " · " + statusText(aClaim)
            + " · started " + WHEN.format(aClaim.getCreatedAt()));
        head.getStyle().set("font-weight", "600");
        box.add(head);
        if (aClaim.getMethod() == ChannelClaim.Method.code
                && aClaim.getStatus() == ChannelClaim.Status.pending
                && !claims.expired(aClaim)) {
            final TextField code = new TextField("Your code");
            code.setValue(aClaim.getSecret());
            code.setReadOnly(true);
            code.setWidth("320px");
            final Div where = new Div(new Span("Add it to the description of: "));
            for (final String url : claims.channelUrls(aClaim.getChannel())) {
                final Anchor a = new Anchor(url, url);
                a.setTarget("_blank");
                where.add(a, new Span(" "));
            }
            where.getStyle().set("font-size", "13px");
            final Button check = new Button("Check now", e -> {
                final CheckResult r = claims.checkCode(email, aClaim.getId());
                notify(switch (r) {
                    case found        -> "Found. Your claim now waits for an administrator.";
                    case notFound     -> "The code isn't in the description yet. YouTube can take a few "
                                       + "minutes to show a change; try again shortly.";
                    case unreadable   -> "We couldn't read the channel's page just now. Try again later.";
                    case notApplicable -> "This claim can no longer be checked.";
                });
                refreshMine();
            });
            check.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
            box.add(code, where, new Div(check));
        }
        return box;
    }

    private String statusText(final ChannelClaim aClaim) {
        if (claims.expired(aClaim)) return "expired";
        return switch (aClaim.getStatus()) {
            case pending  -> aClaim.getMethod() == ChannelClaim.Method.email
                             ? "waiting for the email link" : "waiting for the code";
            case proven   -> "proven, waiting for review";
            case approved -> "approved";
            case rejected -> "not approved";
            case closed   -> "closed: your other claim for this channel was approved";
        };
    }

    private void run(final Runnable anAction) {
        try {
            anAction.run();
        } catch (final IllegalStateException ex) {
            notify(ex.getMessage());
        }
    }

    private static void notify(final String aMessage) {
        com.vaadin.flow.component.notification.Notification.show(aMessage, 6000,
            com.vaadin.flow.component.notification.Notification.Position.TOP_CENTER);
    }

    private static H3 heading(final String aText) {
        final H3 h = new H3(aText);
        h.getStyle().set("margin", "12px 0 0 0").set("font-size", "16px");
        return h;
    }

    private static Paragraph note(final String aText) {
        final Paragraph p = new Paragraph(aText);
        p.getStyle().set("font-size", "14px").set("color", "var(--lumo-secondary-text-color)").set("margin", "0");
        return p;
    }
}

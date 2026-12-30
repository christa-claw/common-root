// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Christa Claw
package org.religioustext.app.ui.views.topic;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.Html;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.html.Anchor;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.router.BeforeEvent;
import com.vaadin.flow.router.HasDynamicTitle;
import com.vaadin.flow.router.HasUrlParameter;
import com.vaadin.flow.router.NavigationTrigger;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.router.WildcardParameter;
import com.vaadin.flow.server.auth.AnonymousAllowed;
import com.vaadin.flow.spring.security.AuthenticationContext;
import org.religioustext.app.model.user.BasicLevel;
import org.religioustext.app.service.TopicAccess;
import org.religioustext.app.service.TopicAclEditor;
import org.religioustext.app.i18n.LocaleUtil;
import org.religioustext.app.service.CrossRefQueryService;
import org.religioustext.app.ui.Analytics;
import org.religioustext.app.ui.components.AccountLinks;
import org.religioustext.app.ui.views.BuildInfo;
import org.religioustext.app.ui.views.SiteHeader;
import org.religioustext.app.ui.views.TranslationNotice;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Everything under {@code /topics}: the index, one tile per religion; a religion's
 * group page, its line from Abraham ({@link TopicLineage}) and its topics
 * ({@code /topics/islam}); and a topic page
 * ({@code /topics/islam/tawhid}),
 * as {@link TopicPaths#resolve} decides. A topic page is rendered from its draft by
 * {@link TopicMarkdown}.
 *
 * <p>A topic that sits under another ({@link TopicCatalog}, {@code Parent:}) has its
 * parents in its breadcrumb, and a topic with subtopics lists them after its text.
 *
 * <p>The index and the religions' pages are open to everyone; a topic itself needs an
 * account. A reader who is not signed in gets its title and a way to sign in or create
 * an account, which brings them back to the topic ({@link AccountLinks}).
 *
 * <p>Opening a topic page sends the Umami event {@code topic-view} ({@link Analytics}),
 * with the topic's title, home religion and category.
 *
 * <p>Reader links in a draft carry no edition, so each opens in the reader's own
 * default Bible ({@code docs/link-format.md}, Default edition).
 *
 * @author Christa Claw
 * @version 1.2.0-SNAPSHOT
 * @since 1.2.0
 */
@Route("topics")
@AnonymousAllowed
public class TopicsView extends VerticalLayout implements HasUrlParameter<String>, HasDynamicTitle {

    private final TopicCatalog catalog = TopicCatalog.shared();
    private final Div page = new Div();
    private final CrossRefQueryService crossRefs;
    private final AuthenticationContext auth;
    private final TopicAccess access;
    private final TopicAclEditor aclEditor;
    private String title = "";

    /**
     * @param aBuildInfo the injected build identity, for the shared header
     * @param aCrossRefs the cross-references, for the New Testament passages shown under
     *                   a topic's Old Testament ones ({@link TopicNewTestament})
     * @param anAuth     who is reading: a topic's text is for signed-in readers
     * @param anAccess   how much of a topic the reader may see
     * @param anAclEditor the topic-context ACL editor, for the admin-only "Access" link
     */
    public TopicsView(final BuildInfo aBuildInfo, final CrossRefQueryService aCrossRefs,
                      final AuthenticationContext anAuth, final TopicAccess anAccess,
                      final TopicAclEditor anAclEditor) {
        this.crossRefs = aCrossRefs;
        this.auth = anAuth;
        this.access = anAccess;
        this.aclEditor = anAclEditor;
        setSizeFull();
        setPadding(false);
        setSpacing(false);
        getStyle().set("overflow-y", "auto").set("overflow-x", "hidden");
        page.addClassName("topic-page");
        final SiteHeader header = new SiteHeader(aBuildInfo);
        add(header, page);
        // the breadcrumb sticks just below the sticky header, whose height changes as its row wraps
        // (a height of 0 means not laid out yet: keep the stylesheet's default until it is)
        getElement().executeJs("const h = $0, set = () => h.offsetHeight && this.style.setProperty("
            + "'--site-header-h', h.offsetHeight + 'px'); set(); setTimeout(set, 300);"
            + " new ResizeObserver(set).observe(h);", header.getElement());
    }

    /** {@inheritDoc} */
    @Override
    public void setParameter(final BeforeEvent anEvent, @WildcardParameter final String aPath) {
        page.removeAll();
        switch (TopicPaths.resolve(aPath, catalog::bySlug)) {
            case TopicPaths.Index i -> showIndex();
            case TopicPaths.Group g -> showGroup(g.religion());
            case TopicPaths.Page p -> showTopic(p.topic());
            case TopicPaths.Redirect r -> anEvent.forwardTo(r.path().substring(1));
            case TopicPaths.NotFound n -> showNotFound();
        }
        scrollToTopUnlessHistory(anEvent.getTrigger());
    }

    /**
     * Moving from one topic to another keeps this same view, so the page would stay
     * scrolled where the last topic was left. A newly opened topic starts at the top;
     * back, forward and a reload are left to the browser. A group page's
     * {@code #category-…} link still scrolls to its category afterwards.
     */
    private void scrollToTopUnlessHistory(final NavigationTrigger aTrigger) {
        if (aTrigger == NavigationTrigger.HISTORY || aTrigger == NavigationTrigger.REFRESH) return;
        page.getElement().executeJs("window.scrollTo(0, 0);"
            + " for (let e = this; e; e = e.parentElement) if (e.scrollTop) e.scrollTop = 0;");
    }

    private void showIndex() {
        title = t("topics.title");
        page.add(new H1(title), new Paragraph(t("topics.indexLead")));
        final List<TopicCatalog.Topic> listed = catalog.all(lang());
        addAccountNote(listed);
        page.add(TopicLinks.religions(listed, this::t,
            n -> getTranslation("topics.count", LocaleUtil.currentLocale(), n)));
    }

    /**
     * Tells a reader who is not signed in, above a list of topics, that reading one needs an
     * account - but only while that is still true of something on the page. Once every topic
     * listed is open to the world the sentence is false, and telling a visitor they need an
     * account for pages they can already read is worse than saying nothing.
     *
     * @param theListed the topics this page lists
     */
    private void addAccountNote(final java.util.Collection<TopicCatalog.Topic> theListed) {
        if (auth.isAuthenticated()) return;
        if (!access.anyClosedToWorld(theListed)) return;
        final Paragraph note = new Paragraph(t("topics.account.note"));
        note.addClassName("topic-account-note");
        page.add(note);
    }

    private void showGroup(final String aReligion) {
        title = t("topics.religion." + aReligion);
        page.add(TopicBreadcrumb.forGroup(this::t, aReligion), new H1(title));
        TopicLineage.shared().of(aReligion).ifPresent(lineage -> {
            final Html line = new Html(TopicMarkdown.toHtml(lineage, 0));
            line.addClassName("topic-lineage");
            page.add(line, new H2(t("topics.title")));
        });
        final List<TopicCatalog.Topic> listed =
            TopicCatalog.byReligion(catalog.all(lang())).getOrDefault(aReligion, List.of());
        addAccountNote(listed);
        page.add(TopicLinks.group(aReligion, listed, this::t));
        // a breadcrumb's category link ends in #category-…: scroll to it once the page is drawn. The router
        // sets the address after this runs, so look again a moment later as well
        page.getElement().executeJs("const go = () => { const e = location.hash"
            + " && document.getElementById(location.hash.slice(1)); if (e) e.scrollIntoView(); };"
            + " go(); setTimeout(go, 60); setTimeout(go, 300);");
    }

    private void showTopic(final TopicCatalog.Topic anEnglish) {
        // the page in the reader's language where it has a translation; its tree and links too
        final String lang = lang();
        final TopicCatalog.Topic aTopic = catalog.in(anEnglish, lang);
        final List<TopicCatalog.Topic> all = catalog.all(lang);
        final List<TopicCatalog.Topic> trail = catalog.trail(anEnglish).stream().map(t -> catalog.in(t, lang)).toList();
        title = aTopic.title();
        final Span kind = new Span(t("topics.kind." + aTopic.kind()));
        kind.addClassName("topic-kind");
        // How much of this topic the reader may see: the body (read), its metadata and
        // summary (browse), or neither. Keyed on the ENGLISH topic, so a translation inherits
        // the access of the page it translates. A topic with no ACL resolves to the rule the
        // site shipped with - signed in reads, anonymous does not - so nothing changes here
        // until an ACL exists. See TopicAccess.
        final BasicLevel level = access.levelFor(anEnglish, auth.isAuthenticated());
        if (!level.atLeast(BasicLevel.read)) {
            final Paragraph lead = new Paragraph(t("topics.account.lead"));
            lead.addClassName("topic-account-lead");
            page.add(TopicBreadcrumb.forTopic(this::t, aTopic, trail));
            addAccessLink(anEnglish);
            page.add(kind, new H1(aTopic.title()));
            // browse: the opening paragraph, which the open topic index already serves, so
            // showing it here publishes nothing that was not public already.
            if (level.atLeast(BasicLevel.browse) && !aTopic.summary().isBlank()) {
                final Paragraph summary = new Paragraph(aTopic.summary());
                summary.addClassName("topic-summary");
                page.add(summary);
            }
            page.add(lead,
                new AccountLinks(t("action.signIn"), t("action.createAccount"), t("action.signOut")));
            TopicLinks.subtopics(aTopic, all, this::t).ifPresent(page::add);
            return;
        }
        final Paragraph draft = new Paragraph(t("topics.draft"));
        draft.addClassName("topic-draft");
        page.add(TopicBreadcrumb.forTopic(this::t, aTopic, trail));
        addAccessLink(anEnglish);
        page.add(kind, new H1(aTopic.title()));
        // a translated page says it has not been checked by a native speaker, and links the English
        if (catalog.translated(aTopic.slug(), lang)) {
            final Component notice = TranslationNotice.forLocale(LocaleUtil.currentLocale(), this::getTranslation,
                TopicPaths.href(aTopic) + "?lang=en");
            if (notice != null) page.add(notice);
        }
        page.add(draft, new Html(TopicMarkdown.toHtml(linked(aTopic, all), 1)));
        TopicLinks.subtopics(aTopic, all, this::t).ifPresent(page::add);
        // one event per topic read, broken down by topic in Umami; sent once the tracker has loaded,
        // since a topic is often the first page of a visit. A topic with no category leaves it out
        Analytics.trackWhenReady(this, "topic-view", "topic", anEnglish.title(), "religion", aTopic.religion(),
            "category", aTopic.category().isEmpty() ? null : aTopic.category());
    }

    /**
     * For an admin only, an "Access" link under the breadcrumb that opens the topic-context ACL
     * editor ({@link TopicAclDialog}); it says which ACL the topic uses now. Everyone else sees
     * nothing, and the editor's own calls check the role again.
     *
     * @param anEnglish the topic, in English: a translation shares its original's access
     */
    private void addAccessLink(final TopicCatalog.Topic anEnglish) {
        final String email = auth.getPrincipalName().orElse(null);
        if (!aclEditor.canEdit(email)) return;
        final TopicAclEditor.State state = aclEditor.state(email, anEnglish);
        final Button link = new Button("ACL: " + accessSummary(state), e ->
            new TopicAclDialog(aclEditor, anEnglish, email,
                () -> getUI().ifPresent(ui -> ui.getPage().reload())).open());
        link.addThemeVariants(ButtonVariant.LUMO_TERTIARY_INLINE, ButtonVariant.LUMO_SMALL);
        link.setIcon(VaadinIcon.LOCK.create());
        link.addClassName("topic-access-link");
        page.add(link);
    }

    /**
     * @param aState the topic's access
     * @return the name the link shows after {@code ACL: } — the governing ACL's own name, e.g.
     *         {@code Islam}; a custom copy, which has none, says whose it is
     */
    static String accessSummary(final TopicAclEditor.State aState) {
        return switch (aState.source()) {
            case OWN -> aState.custom() ? "custom" : aState.acl();
            case PARENT -> (aState.custom() ? "custom" : aState.acl()) + " (from " + aState.fromTitle() + ")";
            case GROUP -> aState.acl();
            case NONE -> "site default";
        };
    }

    /**
     * @param aTopic    a topic, in the reader's language
     * @param theTopics every topic, in the reader's language
     * @return its body with the New Testament passages under its Old Testament ones, and
     *         its mentions of other topics and its related topics linked
     */
    private String linked(final TopicCatalog.Topic aTopic, final List<TopicCatalog.Topic> theTopics) {
        final String body = TopicNewTestament.add(aTopic.body(), (book, chapter) -> {
            try {
                return crossRefs.forChapter(book, chapter);
            } catch (final RuntimeException e) {
                return Map.of();   // without the database the page still shows, without them
            }
        });
        // a translated page's related names are in its language, and some name topics not yet
        // translated by their English title: look them up in both
        final List<TopicCatalog.Topic> names = new ArrayList<>(theTopics);
        names.addAll(catalog.all());
        return TopicRelated.link(TopicMentions.link(body, aTopic, theTopics), aTopic.religion(), names);
    }

    private void showNotFound() {
        title = t("topics.notFound");
        page.add(back(), new H1(title));
    }

    private Anchor back() {
        final Anchor back = new Anchor(TopicPaths.INDEX, t("topics.back"));
        back.addClassName("topic-back");
        return back;
    }

    /** {@inheritDoc} */
    @Override
    public String getPageTitle() {
        return title + " · Common Root?";
    }

    /** @return the reader's language code, as the topics are looked up in */
    private static String lang() {
        return LocaleUtil.currentLocale().getLanguage();
    }

    private String t(final String aKey) {
        return getTranslation(aKey, LocaleUtil.currentLocale());
    }
}

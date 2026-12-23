// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Christa Claw
package org.religioustext.app.ui.views.topic;

import com.vaadin.flow.component.Html;
import com.vaadin.flow.component.html.Anchor;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.router.BeforeEvent;
import com.vaadin.flow.router.HasDynamicTitle;
import com.vaadin.flow.router.HasUrlParameter;
import com.vaadin.flow.router.NavigationTrigger;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.router.WildcardParameter;
import com.vaadin.flow.server.auth.AnonymousAllowed;
import com.vaadin.flow.spring.security.AuthenticationContext;
import org.religioustext.app.i18n.LocaleUtil;
import org.religioustext.app.service.CrossRefQueryService;
import org.religioustext.app.ui.Analytics;
import org.religioustext.app.ui.components.AccountLinks;
import org.religioustext.app.ui.views.BuildInfo;
import org.religioustext.app.ui.views.SiteHeader;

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
    private String title = "";

    /**
     * @param aBuildInfo the injected build identity, for the shared header
     * @param aCrossRefs the cross-references, for the New Testament passages shown under
     *                   a topic's Old Testament ones ({@link TopicNewTestament})
     * @param anAuth     who is reading: a topic's text is for signed-in readers
     */
    public TopicsView(final BuildInfo aBuildInfo, final CrossRefQueryService aCrossRefs,
                      final AuthenticationContext anAuth) {
        this.crossRefs = aCrossRefs;
        this.auth = anAuth;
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
        addAccountNote();
        page.add(TopicLinks.religions(catalog, this::t,
            n -> getTranslation("topics.count", LocaleUtil.currentLocale(), n)));
    }

    /** Tells a reader who is not signed in, above a list of topics, that reading one needs an account. */
    private void addAccountNote() {
        if (auth.isAuthenticated()) return;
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
        addAccountNote();
        page.add(TopicLinks.group(aReligion, catalog.byReligion().getOrDefault(aReligion, List.of()), this::t));
        // a breadcrumb's category link ends in #category-…: scroll to it once the page is drawn. The router
        // sets the address after this runs, so look again a moment later as well
        page.getElement().executeJs("const go = () => { const e = location.hash"
            + " && document.getElementById(location.hash.slice(1)); if (e) e.scrollIntoView(); };"
            + " go(); setTimeout(go, 60); setTimeout(go, 300);");
    }

    private void showTopic(final TopicCatalog.Topic aTopic) {
        title = aTopic.title();
        final Span kind = new Span(t("topics.kind." + aTopic.kind()));
        kind.addClassName("topic-kind");
        if (!auth.isAuthenticated()) {
            final Paragraph lead = new Paragraph(t("topics.account.lead"));
            lead.addClassName("topic-account-lead");
            page.add(TopicBreadcrumb.forTopic(this::t, aTopic, catalog.trail(aTopic)), kind,
                new H1(aTopic.title()), lead,
                new AccountLinks(t("action.signIn"), t("action.createAccount"), t("action.signOut")));
            TopicLinks.subtopics(aTopic, catalog.all(), this::t).ifPresent(page::add);
            return;
        }
        final Paragraph draft = new Paragraph(t("topics.draft"));
        draft.addClassName("topic-draft");
        page.add(TopicBreadcrumb.forTopic(this::t, aTopic, catalog.trail(aTopic)), kind,
            new H1(aTopic.title()), draft, new Html(TopicMarkdown.toHtml(linked(aTopic), 1)));
        TopicLinks.subtopics(aTopic, catalog.all(), this::t).ifPresent(page::add);
        // one event per topic read, broken down by topic in Umami; sent once the tracker has loaded,
        // since a topic is often the first page of a visit. A topic with no category leaves it out
        Analytics.trackWhenReady(this, "topic-view", "topic", aTopic.title(), "religion", aTopic.religion(),
            "category", aTopic.category().isEmpty() ? null : aTopic.category());
    }

    /**
     * @param aTopic a topic
     * @return its body with the New Testament passages under its Old Testament ones, and
     *         its mentions of other topics and its related topics linked
     */
    private String linked(final TopicCatalog.Topic aTopic) {
        final String body = TopicNewTestament.add(aTopic.body(), (book, chapter) -> {
            try {
                return crossRefs.forChapter(book, chapter);
            } catch (final RuntimeException e) {
                return Map.of();   // without the database the page still shows, without them
            }
        });
        return TopicRelated.link(TopicMentions.link(body, aTopic, catalog.all()), aTopic.religion(), catalog.all());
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

    private String t(final String aKey) {
        return getTranslation(aKey, LocaleUtil.currentLocale());
    }
}

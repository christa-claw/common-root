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
import com.vaadin.flow.router.Route;
import com.vaadin.flow.router.WildcardParameter;
import com.vaadin.flow.server.auth.AnonymousAllowed;
import org.religioustext.app.i18n.LocaleUtil;
import org.religioustext.app.ui.views.BuildInfo;
import org.religioustext.app.ui.views.SiteHeader;

import java.util.List;

/**
 * Everything under {@code /topics}: the index, one tile per religion; a religion's
 * group page, its line from Abraham ({@link TopicLineage}) and its topics
 * ({@code /topics/islam}); and a topic page
 * ({@code /topics/islam/tawhid}),
 * as {@link TopicPaths#resolve} decides. A topic page is rendered from its draft by
 * {@link TopicMarkdown}.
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
    private String title = "";

    /**
     * @param aBuildInfo the injected build identity, for the shared header
     */
    public TopicsView(final BuildInfo aBuildInfo) {
        setSizeFull();
        setPadding(false);
        setSpacing(false);
        getStyle().set("overflow-y", "auto").set("overflow-x", "hidden");
        page.addClassName("topic-page");
        add(new SiteHeader(aBuildInfo), page);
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
    }

    private void showIndex() {
        title = t("topics.title");
        page.add(new H1(title), new Paragraph(t("topics.indexLead")),
            TopicLinks.religions(catalog, this::t, n -> getTranslation("topics.count", LocaleUtil.currentLocale(), n)));
    }

    private void showGroup(final String aReligion) {
        title = t("topics.religion." + aReligion);
        page.add(TopicBreadcrumb.forGroup(this::t, aReligion), new H1(title));
        TopicLineage.shared().of(aReligion).ifPresent(lineage -> {
            final Html line = new Html(TopicMarkdown.toHtml(lineage, 0));
            line.addClassName("topic-lineage");
            page.add(line, new H2(t("topics.title")));
        });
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
        final Paragraph draft = new Paragraph(t("topics.draft"));
        draft.addClassName("topic-draft");
        page.add(TopicBreadcrumb.forTopic(this::t, aTopic), kind, new H1(aTopic.title()), draft,
            new Html(TopicMarkdown.toHtml(aTopic.body(), 1)));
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

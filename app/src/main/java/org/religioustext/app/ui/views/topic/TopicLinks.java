// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Christa Claw
package org.religioustext.app.ui.views.topic;

import com.vaadin.flow.component.html.Anchor;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;

import java.util.List;
import java.util.function.Function;
import java.util.function.IntFunction;

/**
 * The ways into Topics from other pages: a header link and a hero button, and
 * the religion tiles and topic cards that the Topics pages show.
 *
 * <p>Kept apart from the pages that carry them so the home page, which is over
 * the class-size ceiling and may not grow, gains them by changing a line rather
 * than adding a block (the same approach as {@code AppLink}).
 *
 * @author Christa Claw
 * @version 1.2.0-SNAPSHOT
 * @since 1.2.0
 */
public final class TopicLinks {

    private TopicLinks() { }

    /**
     * @param aLabel the translated label, {@code topics.nav}
     * @return a header link to {@code /topics}
     */
    public static Anchor nav(final String aLabel) {
        final Anchor a = new Anchor(TopicPaths.INDEX, aLabel);
        a.getElement().setAttribute("data-umami-event", "topics");
        a.getElement().setAttribute("data-umami-event-from", "header");
        a.getStyle()
            .set("font-size", "14px").set("color", "var(--cr-brand, var(--lumo-primary-color))")
            .set("font-weight", "600").set("text-decoration", "none")
            .set("margin-right", "16px").set("white-space", "nowrap");
        return a;
    }

    /**
     * @param aLabel the translated label, {@code topics.cta}
     * @return an outlined hero button to {@code /topics}, for a dark background
     */
    public static Anchor hero(final String aLabel) {
        final Anchor a = new Anchor(TopicPaths.INDEX, aLabel);
        a.getElement().setAttribute("data-umami-event", "topics");
        a.getElement().setAttribute("data-umami-event-from", "hero");
        a.getStyle()
            .set("display", "inline-block").set("color", "white")
            .set("border", "2px solid rgba(255,255,255,0.7)")
            .set("font-weight", "700").set("font-size", "16px")
            .set("padding", "10px 24px").set("border-radius", "4px").set("text-decoration", "none")
            .set("margin", "0 0 0 12px");
        return a;
    }

    /** How many topic titles a religion's tile names before it trails off. */
    private static final int TILE_TITLES = 4;

    /**
     * The index's top level: one tile per religion, in the order of
     * {@link TopicCatalog#byReligion()}, each linking to its group page.
     *
     * @param aCatalog the topics to show
     * @param theT     the page's translator
     * @param theCount the translated topic count, {@code topics.count}, for a number
     * @return a grid with one tile per religion: its topic count, its name, and the
     *         first few of its topics' titles
     */
    static Div religions(final TopicCatalog aCatalog, final Function<String, String> theT,
                         final IntFunction<String> theCount) {
        final Div grid = new Div();
        grid.addClassName("topic-cards");
        aCatalog.byReligion().forEach((religion, topics) -> {
            final Anchor tile = new Anchor(TopicPaths.groupHref(religion));
            tile.addClassName("topic-card");
            final Span count = new Span(theCount.apply(topics.size()));
            count.addClassName("topic-kind");
            final Span name = new Span(theT.apply("topics.religion." + religion));
            name.addClassName("topic-card-title");
            final List<String> titles = topics.stream().map(TopicCatalog.Topic::title).toList();
            final String shown = String.join(" · ", titles.subList(0, Math.min(TILE_TITLES, titles.size())))
                + (titles.size() > TILE_TITLES ? " …" : "");
            final Span summary = new Span(shown);
            summary.addClassName("topic-card-summary");
            tile.add(count, name, summary);
            grid.add(tile);
        });
        return grid;
    }

    /**
     * @param aReligion  the religion, or {@code other}
     * @param theTopics  its topics
     * @param theT       the page's translator
     * @return the religion's cards, for its group page, or a "coming" line where it
     *         has none yet
     */
    static Div group(final String aReligion, final List<TopicCatalog.Topic> theTopics,
                     final Function<String, String> theT) {
        final Div group = new Div();
        group.addClassName("topic-group");
        if (theTopics.isEmpty()) {
            final Paragraph none = new Paragraph(theT.apply("topics.none"));
            none.addClassName("topic-none");
            group.add(none);
        } else if (theTopics.stream().allMatch(t -> t.category().isEmpty())) {
            group.add(cards(aReligion, theTopics, theT));
        } else {
            for (final String category : TopicCatalog.categoriesFor(aReligion)) {
                section(group, aReligion, category, theTopics, theT);
            }
            section(group, aReligion, "", theTopics, theT);
        }
        return group;
    }

    /**
     * Adds one category's heading and cards, if any of the topics are in it.
     *
     * @param aGroup    the group to add to
     * @param aReligion the group's religion
     * @param aCategory the category, or empty for the topics in none ("More topics")
     * @param theTopics the group's topics
     * @param theT      the page's translator
     */
    private static void section(final Div aGroup, final String aReligion, final String aCategory,
                                final List<TopicCatalog.Topic> theTopics, final Function<String, String> theT) {
        final List<TopicCatalog.Topic> in = theTopics.stream().filter(t -> t.shownUnder(aCategory)).toList();
        if (in.isEmpty()) return;
        final Div section = new Div();
        section.addClassName("topic-category");
        if (!aCategory.isEmpty()) section.setId(TopicBreadcrumb.anchor(aCategory));
        final H3 heading = new H3(theT.apply("topics.category." + (aCategory.isEmpty() ? "other" : aCategory)));
        heading.addClassName("topic-category-title");
        section.add(heading, cards(aReligion, in, theT));
        aGroup.add(section);
    }

    /**
     * @param aReligion the group the cards are shown under
     * @param theTopics the topics to show
     * @param theT      the page's translator
     * @return a grid with one card per topic; a topic whose home is another religion
     *         names that religion beside its kind
     */
    private static Div cards(final String aReligion, final List<TopicCatalog.Topic> theTopics,
                             final Function<String, String> theT) {
        final Div grid = new Div();
        grid.addClassName("topic-cards");
        for (final TopicCatalog.Topic t : theTopics) {
            final Anchor card = new Anchor(TopicPaths.href(t));
            card.addClassName("topic-card");
            final String home = t.religion().equals(aReligion) ? ""
                : " · " + theT.apply("topics.religion." + t.religion());
            final Span kind = new Span(theT.apply("topics.kind." + t.kind()) + home);
            kind.addClassName("topic-kind");
            final Span title = new Span(t.title());
            title.addClassName("topic-card-title");
            final Span summary = new Span(t.summary());
            summary.addClassName("topic-card-summary");
            card.add(kind, title, summary);
            grid.add(card);
        }
        return grid;
    }
}

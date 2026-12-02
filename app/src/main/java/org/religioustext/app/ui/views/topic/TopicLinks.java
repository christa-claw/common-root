// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Christa Claw
package org.religioustext.app.ui.views.topic;

import com.vaadin.flow.component.html.Anchor;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;

import java.util.List;
import java.util.function.Function;

/**
 * The ways into Topics from other pages: a header link, a hero button and the
 * home-page band of topic cards.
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
            .set("font-size", "14px").set("color", "var(--lumo-primary-color)")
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

    /**
     * @param theT the page's translator
     * @return the home-page band: a heading, a lead and a card per topic
     */
    public static Div band(final Function<String, String> theT) {
        final Div band = new Div();
        band.addClassName("topic-band");
        final Div head = new Div();
        head.addClassName("topic-band-head");
        final Div words = new Div();
        words.add(new H2(theT.apply("topics.title")), new Paragraph(theT.apply("topics.lead")));
        final Anchor all = new Anchor(TopicPaths.INDEX, theT.apply("topics.all"));
        head.add(words, all);
        band.add(head, grouped(TopicCatalog.shared(), theT));
        return band;
    }

    /**
     * @param aCatalog the topics to show
     * @param theT     the page's translator
     * @return one section per religion ({@link TopicCatalog#byReligion()}), each a
     *         heading over its cards, or a "coming" line where it has none yet
     */
    static Div grouped(final TopicCatalog aCatalog, final Function<String, String> theT) {
        final Div all = new Div();
        all.addClassName("topic-groups");
        aCatalog.byReligion().forEach((religion, topics) -> all.add(group(religion, topics, theT, true)));
        return all;
    }

    /**
     * @param aReligion  the religion, or {@code other}
     * @param theTopics  its topics
     * @param theT       the page's translator
     * @param aHeadingFlag whether to head the section with the religion's name,
     *                   linked to its group page
     * @return the religion's cards, or a "coming" line where it has none yet
     */
    static Div group(final String aReligion, final List<TopicCatalog.Topic> theTopics,
                     final Function<String, String> theT, final boolean aHeadingFlag) {
        final Div group = new Div();
        group.addClassName("topic-group");
        if (aHeadingFlag) {
            group.add(new H3(new Anchor(TopicPaths.groupHref(aReligion),
                theT.apply("topics.religion." + aReligion))));
        }
        if (theTopics.isEmpty()) {
            final Paragraph none = new Paragraph(theT.apply("topics.none"));
            none.addClassName("topic-none");
            group.add(none);
        } else {
            group.add(cards(aReligion, theTopics, theT));
        }
        return group;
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

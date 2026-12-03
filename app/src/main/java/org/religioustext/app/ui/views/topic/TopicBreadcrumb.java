// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Christa Claw
package org.religioustext.app.ui.views.topic;

import com.vaadin.flow.component.html.Anchor;
import com.vaadin.flow.component.html.ListItem;
import com.vaadin.flow.component.html.Nav;
import com.vaadin.flow.component.html.OrderedList;
import com.vaadin.flow.component.html.Span;

import java.util.function.Function;

/**
 * The trail at the top of a topics page: {@code Topics › Christianity › God › God the Father}.
 * Every step but the last is a link; the category links to its heading on the religion's
 * page ({@link #categoryHref}). The last step is the page itself, marked
 * {@code aria-current="page"}.
 *
 * @author Christa Claw
 * @version 1.2.4-SNAPSHOT
 * @since 1.2.4
 */
final class TopicBreadcrumb {

    private TopicBreadcrumb() { }

    /**
     * @param theT      the page's translator
     * @param aReligion the religion whose page this is
     * @return {@code Topics › Religion}
     */
    static Nav forGroup(final Function<String, String> theT, final String aReligion) {
        final OrderedList trail = trail(theT);
        trail.add(current(theT.apply("topics.religion." + aReligion)));
        return nav(theT, trail);
    }

    /**
     * @param theT   the page's translator
     * @param aTopic the topic the page shows
     * @return {@code Topics › Religion › Category › Title}, without the category when it has none
     */
    static Nav forTopic(final Function<String, String> theT, final TopicCatalog.Topic aTopic) {
        final OrderedList trail = trail(theT);
        trail.add(link(TopicPaths.groupHref(aTopic.religion()), theT.apply("topics.religion." + aTopic.religion())));
        if (!aTopic.category().isEmpty()) {
            trail.add(link(categoryHref(aTopic.religion(), aTopic.category()),
                theT.apply("topics.category." + aTopic.category())));
        }
        trail.add(current(aTopic.title()));
        return nav(theT, trail);
    }

    /**
     * @param aReligion a religion
     * @param aCategory one of {@link TopicCatalog#CATEGORIES}
     * @return its heading on the religion's page, {@code /topics/christianity#category-god}
     */
    static String categoryHref(final String aReligion, final String aCategory) {
        return TopicPaths.groupHref(aReligion) + "#" + anchor(aCategory);
    }

    /**
     * @param aCategory one of {@link TopicCatalog#CATEGORIES}
     * @return the id of its heading on a religion's page
     */
    static String anchor(final String aCategory) {
        return "category-" + aCategory;
    }

    private static OrderedList trail(final Function<String, String> theT) {
        final OrderedList trail = new OrderedList();
        trail.add(link(TopicPaths.INDEX, theT.apply("topics.title")));
        return trail;
    }

    private static ListItem link(final String anHref, final String aText) {
        return new ListItem(new Anchor(anHref, aText));
    }

    private static ListItem current(final String aText) {
        final Span here = new Span(aText);
        here.getElement().setAttribute("aria-current", "page");
        return new ListItem(here);
    }

    private static Nav nav(final Function<String, String> theT, final OrderedList aTrail) {
        final Nav nav = new Nav(aTrail);
        nav.addClassName("topic-breadcrumb");
        nav.getElement().setAttribute("aria-label", theT.apply("topics.breadcrumb"));
        return nav;
    }
}

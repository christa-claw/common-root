// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Christa Claw
package org.religioustext.app.ui.views.topic;

import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

/**
 * The topic URLs: {@code /topics}, {@code /topics/<group>} and
 * {@code /topics/<group>/<slug>}, where the group is a topic's religion
 * ({@link TopicCatalog#RELIGIONS}), or {@value #ACROSS} for topics across traditions.
 *
 * <p>A slug is unique across all groups, so the group in a URL is for the reader,
 * not for lookup. A topic asked for under the wrong group, or by its slug alone
 * ({@code /topics/<slug>}), is redirected to its own address, so a link keeps
 * working when a topic moves to another group. A slug a topic no longer has, because
 * the page was renamed or split, is redirected to the page that took it over
 * ({@link #MOVED}).
 *
 * @author Christa Claw
 * @version 1.2.0-SNAPSHOT
 * @since 1.2.0
 */
public final class TopicPaths {

    /** The index of every topic. */
    public static final String INDEX = "/topics";

    /** The URL group for topics across traditions (religion {@code other}). */
    static final String ACROSS = "across";

    /**
     * Slugs no page has any more, each with the slug of the page that took it over, so
     * an old link still lands. {@code isaac-and-ishmael} was split on 2026-12-16 into
     * {@code isaac} (the patriarchs) and {@code ishmael} (people).
     */
    static final Map<String, String> MOVED = Map.of("isaac-and-ishmael", "isaac");

    private TopicPaths() { }

    /**
     * @param aSlug   a slug from a URL
     * @param aLookup finds a topic by slug
     * @return the topic of that slug, or of the slug it {@link #MOVED} to
     */
    private static Optional<TopicCatalog.Topic> find(final String aSlug,
                                                     final Function<String, Optional<TopicCatalog.Topic>> aLookup) {
        final Optional<TopicCatalog.Topic> topic = aLookup.apply(aSlug);
        if (topic.isPresent() || !MOVED.containsKey(aSlug)) return topic;
        return aLookup.apply(MOVED.get(aSlug));
    }

    /** What a path under {@code /topics} shows. */
    sealed interface Resolved permits Index, Group, Page, Redirect, NotFound { }

    /** The index of every topic. */
    record Index() implements Resolved { }

    /** @param religion the religion whose topics to list */
    record Group(String religion) implements Resolved { }

    /** @param topic the topic to show */
    record Page(TopicCatalog.Topic topic) implements Resolved { }

    /** @param path the address to send the reader to, with a leading {@code /} */
    record Redirect(String path) implements Resolved { }

    /** Nothing at this address. */
    record NotFound() implements Resolved { }

    /**
     * @param aReligion a topic's religion
     * @return its URL group: the religion itself, or {@value #ACROSS} for {@code other}
     */
    static String group(final String aReligion) {
        return TopicCatalog.RELIGIONS.contains(aReligion) ? aReligion : ACROSS;
    }

    /**
     * @param aGroup a URL group
     * @return the religion it names, if it names one
     */
    static Optional<String> religion(final String aGroup) {
        if (ACROSS.equals(aGroup)) return Optional.of("other");
        return TopicCatalog.RELIGIONS.contains(aGroup) ? Optional.of(aGroup) : Optional.empty();
    }

    /**
     * @param aReligion a religion, or {@code other}
     * @return the address of its group page
     */
    public static String groupHref(final String aReligion) {
        return INDEX + "/" + group(aReligion);
    }

    /**
     * @param aTopic a topic
     * @return its address, {@code /topics/<group>/<slug>}
     */
    public static String href(final TopicCatalog.Topic aTopic) {
        return groupHref(aTopic.religion()) + "/" + aTopic.slug();
    }

    /**
     * @param aPath    the path after {@code /topics/}, empty for the index
     * @param aLookup  finds a topic by slug
     * @return what to show there
     */
    static Resolved resolve(final String aPath, final Function<String, Optional<TopicCatalog.Topic>> aLookup) {
        final String path = aPath == null ? "" : aPath.replaceAll("^/+|/+$", "");
        if (path.isEmpty()) return new Index();
        final String[] parts = path.split("/+");
        if (parts.length == 1) {
            final Optional<String> religion = religion(parts[0]);
            if (religion.isPresent()) return new Group(religion.get());
            return find(parts[0], aLookup).<Resolved>map(t -> new Redirect(href(t))).orElse(new NotFound());
        }
        if (parts.length == 2) {
            final Optional<TopicCatalog.Topic> topic = find(parts[1], aLookup);
            if (topic.isEmpty()) return new NotFound();
            return parts[0].equals(group(topic.get().religion())) && parts[1].equals(topic.get().slug())
                ? new Page(topic.get()) : new Redirect(href(topic.get()));
        }
        return new NotFound();
    }
}

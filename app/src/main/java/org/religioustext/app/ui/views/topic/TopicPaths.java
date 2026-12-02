// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Christa Claw
package org.religioustext.app.ui.views.topic;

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
 * working when a topic moves to another group.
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

    private TopicPaths() { }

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
            return aLookup.apply(parts[0]).<Resolved>map(t -> new Redirect(href(t))).orElse(new NotFound());
        }
        if (parts.length == 2) {
            final Optional<TopicCatalog.Topic> topic = aLookup.apply(parts[1]);
            if (topic.isEmpty()) return new NotFound();
            return parts[0].equals(group(topic.get().religion()))
                ? new Page(topic.get()) : new Redirect(href(topic.get()));
        }
        return new NotFound();
    }
}

// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Christa Claw
package org.religioustext.app.ui.views.topic;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.function.Function;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The topic URL rules in {@link TopicPaths}.
 *
 * @author Christa Claw
 * @version 1.2.0-SNAPSHOT
 * @since 1.2.0
 */
class TopicPathsTest {

    private static final TopicCatalog.Topic TAWHID =
        new TopicCatalog.Topic("tawhid", "Tawhid", "doctrine", "islam", List.of("christianity"), "", "");
    private static final TopicCatalog.Topic MESSIAH =
        new TopicCatalog.Topic("messiah", "The Messiah", "comparison", "other", List.of(), "", "");

    private static final Function<String, Optional<TopicCatalog.Topic>> LOOKUP =
        slug -> List.of(TAWHID, MESSIAH).stream().filter(t -> t.slug().equals(slug)).findFirst();

    private static TopicPaths.Resolved resolve(final String aPath) {
        return TopicPaths.resolve(aPath, LOOKUP);
    }

    @Test
    void topicLivesUnderItsReligion() {
        assertThat(TopicPaths.href(TAWHID)).isEqualTo("/topics/islam/tawhid");
        assertThat(TopicPaths.groupHref("christianity")).isEqualTo("/topics/christianity");
    }

    @Test
    void topicsAcrossTraditionsLiveUnderAcross() {
        assertThat(TopicPaths.href(MESSIAH)).isEqualTo("/topics/across/messiah");
        assertThat(resolve("across")).isEqualTo(new TopicPaths.Group("other"));
    }

    @Test
    void aSlugThatMovedRedirectsToThePageThatTookItOver() {
        final TopicCatalog.Topic isaac =
            new TopicCatalog.Topic("isaac", "Isaac", "person", "judaism", List.of(), "", "");
        final Function<String, Optional<TopicCatalog.Topic>> lookup =
            slug -> "isaac".equals(slug) ? Optional.of(isaac) : Optional.empty();
        assertThat(TopicPaths.resolve("judaism/isaac-and-ishmael", lookup))
            .isEqualTo(new TopicPaths.Redirect("/topics/judaism/isaac"));
        assertThat(TopicPaths.resolve("isaac-and-ishmael", lookup))
            .isEqualTo(new TopicPaths.Redirect("/topics/judaism/isaac"));
        assertThat(TopicPaths.resolve("judaism/isaac", lookup)).isEqualTo(new TopicPaths.Page(isaac));
    }

    @Test
    void everyMovedSlugLandsOnARealPageAndNoPageStillHasIt() {
        final TopicCatalog catalog = TopicCatalog.shared();
        TopicPaths.MOVED.forEach((theOld, theNew) -> {
            assertThat(catalog.bySlug(theNew)).as(theOld + " -> " + theNew).isPresent();
            assertThat(catalog.bySlug(theOld)).as(theOld + " is still a page").isEmpty();
        });
    }

    @Test
    void emptyPathIsTheIndex() {
        assertThat(resolve(null)).isEqualTo(new TopicPaths.Index());
        assertThat(resolve("")).isEqualTo(new TopicPaths.Index());
        assertThat(resolve("/")).isEqualTo(new TopicPaths.Index());
    }

    @Test
    void religionAloneIsItsGroupPage() {
        assertThat(resolve("islam")).isEqualTo(new TopicPaths.Group("islam"));
        assertThat(resolve("judaism/")).isEqualTo(new TopicPaths.Group("judaism"));
    }

    @Test
    void topicUnderItsReligionIsItsPage() {
        assertThat(resolve("islam/tawhid")).isEqualTo(new TopicPaths.Page(TAWHID));
        assertThat(resolve("across/messiah")).isEqualTo(new TopicPaths.Page(MESSIAH));
    }

    @Test
    void topicUnderAnotherReligionRedirectsToItsAddress() {
        assertThat(resolve("christianity/tawhid")).isEqualTo(new TopicPaths.Redirect("/topics/islam/tawhid"));
        assertThat(resolve("other/messiah")).isEqualTo(new TopicPaths.Redirect("/topics/across/messiah"));
    }

    @Test
    void topicListedAlsoUnderAReligionStillHasOneAddress() {
        assertThat(TopicPaths.href(TAWHID)).isEqualTo("/topics/islam/tawhid");
        assertThat(resolve("christianity/tawhid")).isEqualTo(new TopicPaths.Redirect("/topics/islam/tawhid"));
    }

    @Test
    void slugAloneRedirectsToItsAddress() {
        assertThat(resolve("tawhid")).isEqualTo(new TopicPaths.Redirect("/topics/islam/tawhid"));
    }

    @Test
    void unknownAddressesAreNotFound() {
        assertThat(resolve("nothing")).isEqualTo(new TopicPaths.NotFound());
        assertThat(resolve("islam/nothing")).isEqualTo(new TopicPaths.NotFound());
        assertThat(resolve("islam/tawhid/more")).isEqualTo(new TopicPaths.NotFound());
    }
}

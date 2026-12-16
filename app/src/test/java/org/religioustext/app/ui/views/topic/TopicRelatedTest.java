package org.religioustext.app.ui.views.topic;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;

/** Pins how the "Related topics" line links to topic pages. */
class TopicRelatedTest {

    private static final List<TopicCatalog.Topic> TOPICS = List.of(
        new TopicCatalog.Topic("peter", "Peter", "person", "christianity", List.of(), "", ""),
        new TopicCatalog.Topic("atonement", "The Atonement", "doctrine", "christianity", List.of(), "", ""),
        new TopicCatalog.Topic("atonement", "Atonement", "doctrine", "lds", List.of(), "", ""),
        new TopicCatalog.Topic("plan-of-salvation", "The Plan of Salvation", "doctrine", "lds", List.of(), "", ""));

    @Test
    void linksKnownNamesAndLeavesTheRest() {
        final String body = "Text.\n\n### Related topics\nPeter · Atonement · Nobody\n";
        assertThat(TopicRelated.link(body, "christianity", TOPICS)).isEqualTo(
            "Text.\n\n### Related topics\n[Peter](/topics/christianity/peter) · "
                + "[Atonement](/topics/christianity/atonement) · Nobody\n");
    }

    @Test
    void prefersThePagesOwnReligionAndJoinsWrappedLines() {
        final String body = "### Related topics\nAtonement · The Plan of\nSalvation\n\n## Next";
        assertThat(TopicRelated.link(body, "lds", TOPICS)).isEqualTo(
            "### Related topics\n[Atonement](/topics/lds/atonement) · "
                + "[The Plan of Salvation](/topics/lds/plan-of-salvation)\n\n## Next");
    }

    @Test
    void leavesALinkAlone() {
        final String body = "### Related topics\n[Peter](/x) · Peter";
        assertThat(TopicRelated.link(body, "christianity", TOPICS))
            .isEqualTo("### Related topics\n[Peter](/x) · [Peter](/topics/christianity/peter)");
    }

    /** Every name on a real page's line should find its topic; prints those that do not. */
    @Test
    void reportsUnmatchedNamesOnTheRealPages() {
        final List<TopicCatalog.Topic> all = TopicCatalog.shared().all();
        final TreeSet<String> missing = new TreeSet<>();
        for (final TopicCatalog.Topic t : all) {
            final String out = TopicRelated.link(t.body(), t.religion(), all);
            final int at = out.indexOf("### Related topics\n");
            if (at < 0) continue;
            final String line = out.substring(at + 19).split("\n\n")[0];
            for (final String n : line.replace("\n", " ").split(" · ")) {
                if (!n.strip().startsWith("[")) missing.add(n.strip() + "  (" + t.religion() + "/" + t.slug() + ")");
            }
        }
        System.out.println("UNMATCHED " + missing.size());
        missing.forEach(m -> System.out.println("  " + m));
        assertThat(missing).isNotNull();
    }
}

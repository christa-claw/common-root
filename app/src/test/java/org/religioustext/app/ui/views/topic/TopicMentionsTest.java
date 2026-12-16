package org.religioustext.app.ui.views.topic;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

/** Pins which mentions of other topics are linked. */
class TopicMentionsTest {

    private static final TopicCatalog.Topic PAGE = topic("atonement", "Atonement", "christianity");
    private static final List<TopicCatalog.Topic> TOPICS = List.of(PAGE,
        topic("trinity", "The Trinity", "christianity"), topic("moses", "Moses", "judaism"),
        topic("matthew", "Matthew", "christianity"), topic("paul", "Paul", "christianity"),
        topic("john-the-apostle", "John", "christianity"), topic("bible", "The Bible", "christianity"));

    private static TopicCatalog.Topic topic(final String aSlug, final String aTitle, final String aReligion) {
        return new TopicCatalog.Topic(aSlug, aTitle, "doctrine", aReligion, List.of(), "", "");
    }

    @Test
    void linksEachFirstMentionOnce() {
        assertThat(TopicMentions.link("Moses and the Trinity.\nMoses again; the Bible.", PAGE, TOPICS)).isEqualTo(
            "[Moses](/topics/judaism/moses) and [the Trinity](/topics/christianity/trinity).\n"
                + "Moses again; [the Bible](/topics/christianity/bible).");
    }

    @Test
    void leavesLongerNamesLinksHeadingsAndTheAmbiguousAlone() {
        final String body = "### Moses\nMatthew Henry on Paul VI, the Day of Atonement, John, [Moses](/x).\n"
            + "### Related topics\nMoses";
        assertThat(TopicMentions.link(body, PAGE, TOPICS)).isEqualTo(body);
    }

    @Test
    void linksAPossessive() {
        assertThat(TopicMentions.link("Paul's letter.", PAGE, TOPICS)).isEqualTo("[Paul](/topics/christianity/paul)'s letter.");
    }

    @Test
    void leavesABookOfTheBibleAlone() {
        assertThat(TopicMentions.link("As 1 Peter says.", PAGE, TOPICS)).isEqualTo("As 1 Peter says.");
    }

    /** Prints every link the real pages gain, with its context, for review. */
    @Test
    void reportsTheLinksOnTheRealPages() {
        final List<TopicCatalog.Topic> all = TopicCatalog.shared().all();
        final java.util.regex.Pattern added = java.util.regex.Pattern.compile("\\[([^\\]]+)]\\((/topics/[^)]+)\\)");
        int n = 0;
        for (final TopicCatalog.Topic t : all) {
            final String before = t.body();
            final String after = TopicMentions.link(before, t, all);
            final java.util.regex.Matcher m = added.matcher(after);
            while (m.find()) {
                if (before.contains(m.group())) continue;
                final int s = Math.max(0, m.start() - 35);
                final int e = Math.min(after.length(), m.end() + 25);
                System.out.println("MENTION " + t.religion() + "/" + t.slug() + " | " + after.substring(s, e).replace('\n', ' '));
                n++;
            }
        }
        System.out.println("MENTIONS " + n);
        assertThat(n).isPositive();
    }
}

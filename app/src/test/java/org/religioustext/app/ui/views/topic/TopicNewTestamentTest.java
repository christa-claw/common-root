package org.religioustext.app.ui.views.topic;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;
import org.junit.jupiter.api.Test;
import org.religioustext.app.service.CrossRefQueryService.XRef;

/** Pins which Old Testament entries gain New Testament passages, and how. */
class TopicNewTestamentTest {

    private static final BiFunction<String, Integer, Map<Integer, List<XRef>>> REFS = (book, chapter) ->
        book.equals("ISA") && chapter == 53 ? Map.of(
            5, List.of(new XRef("a", "1PE", 2, 24, 2, 25, 250), new XRef("b", "MAT", 20, 28, null, null, 113),
                new XRef("c", "PSA", 1, 1, null, null, 90), new XRef("d", "ROM", 1, 1, null, null, 5)),
            7, List.of(new XRef("e", "ACT", 8, 32, null, null, 60)))
            : Map.of();

    @Test
    void addsTheStrongestUnderAnOldTestamentEntry() {
        final String body = "### Through the Bible\n\n- **[Isaiah 53:5](https://common-root.org/reader?c1.ref=ISA.53.5)**: wounded.\n  more.\n\n### Related topics\nX";
        assertThat(TopicNewTestament.add(body, REFS)).isEqualTo(
            "### Through the Bible\n\n- **[Isaiah 53:5](https://common-root.org/reader?c1.ref=ISA.53.5)**: wounded.\n  more.\n"
                + "  - *In the New Testament:* [1 Peter 2:24–25](https://common-root.org/reader?c1.ref=1PE.2.24-25) · "
                + "[Matthew 20:28](https://common-root.org/reader?c1.ref=MAT.20.28)\n\n"
                + TopicNewTestament.CREDIT + "\n\n### Related topics\nX");
    }

    @Test
    void takesARangeAndLeavesEntriesThatLinkTheNewTestament() {
        final String range = "### Through the Bible\n- **[Isaiah 53](https://common-root.org/reader?c1.ref=ISA.53.5-7)**: x";
        assertThat(TopicNewTestament.add(range, REFS)).contains("Acts 8:32").contains("1 Peter 2:24–25");
        final String chosen = "### Through the Bible\n- **[Isaiah 53:5](https://common-root.org/reader?c1.ref=ISA.53.5)**: x\n"
            + "  - [1 Peter 2:24](https://common-root.org/reader?c1.ref=1PE.2.24)";
        assertThat(TopicNewTestament.add(chosen, REFS)).isEqualTo(chosen);
    }

    @Test
    void leavesOtherSectionsAlone() {
        final String body = "### Where they differ\n- **[Isaiah 53:5](https://common-root.org/reader?c1.ref=ISA.53.5)**: x";
        assertThat(TopicNewTestament.add(body, REFS)).isEqualTo(body);
    }
}

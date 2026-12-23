// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Christa Claw
package org.religioustext.app.ui.views.topic;

import java.util.List;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class TopicMarkdownTest {

    @Test
    void readerLinksBecomeSiteRelative() {
        assertThat(TopicMarkdown.inline("[1:1](https://common-root.org/reader?c1.ref=JHN.1.1)"))
            .isEqualTo("<a href=\"/reader?c1.ref=JHN.1.1\">1:1</a>");
    }

    @Test
    void markupInTheDraftIsEscaped() {
        assertThat(TopicMarkdown.inline("<script>x</script> & **b**"))
            .isEqualTo("&lt;script&gt;x&lt;/script&gt; &amp; <strong>b</strong>");
    }

    @Test
    void scriptLinksAreDropped() {
        assertThat(TopicMarkdown.inline("[x](javascript:alert(1))")).doesNotContain("href");
    }

    @Test
    void italicAndCode() {
        assertThat(TopicMarkdown.inline("*Held by:* the `KJV`"))
            .isEqualTo("<em>Held by:</em> the <code>KJV</code>");
    }

    @Test
    void aPipeTableBecomesATableOnTheWebsite() {
        assertThat(TopicMarkdown.toHtml("Intro\n| Text | **Written** |\n|---|---|\n| Caesar | 50 BCE |\n| Tacitus | |\nAfter", 1))
            .isEqualTo("<div class=\"topic-body\"><p>Intro</p><div class=\"topic-table\"><table><thead><tr>"
                + "<th>Text</th><th><strong>Written</strong></th></tr></thead><tbody>"
                + "<tr><td>Caesar</td><td>50 BCE</td></tr><tr><td>Tacitus</td><td></td></tr>"
                + "</tbody></table></div><p>After</p></div>");
    }

    @Test
    void aPipeTableBecomesOneParagraphPerRowForThePhone() {
        final List<TopicMarkdown.Block> blocks =
            TopicMarkdown.toBlocks("| Text | Written | Copies |\n|---|:---:|---|\n| Caesar | 50 BCE | 250 |\n| **Tacitus** | | 2 |", 1);
        assertThat(blocks).hasSize(2);
        assertThat(blocks.get(0).type()).isEqualTo(TopicMarkdown.PARAGRAPH);
        assertThat(blocks.get(0).runs()).extracting(TopicMarkdown.Run::text)
            .containsExactly("Caesar", "\n", "Written:", " 50 BCE", "\n", "Copies:", " 250");
        assertThat(blocks.get(1).runs()).extracting(TopicMarkdown.Run::text)
            .containsExactly("Tacitus", "\n", "Copies:", " 2");
    }

    @Test
    void pipeLinesWithoutASeparatorStayText() {
        assertThat(TopicMarkdown.toHtml("| a | b |\n| c | d |", 1))
            .isEqualTo("<div class=\"topic-body\"><p>| a | b | | c | d |</p></div>");
    }

    @Test
    void anImageLineBecomesAFigure() {
        assertThat(TopicMarkdown.toHtml("![The portion of *Dan*](/images/tribes/dan.svg)", 1))
            .isEqualTo("<div class=\"topic-body\"><figure class=\"topic-figure\">"
                + "<img src=\"/images/tribes/dan.svg\" alt=\"The portion of Dan\" loading=\"lazy\">"
                + "<figcaption>The portion of <em>Dan</em></figcaption></figure></div>");
    }

    @Test
    void anImageOnlyComesFromTheSitesOwnImages() {
        for (final String src : new String[] {"https://evil.example/x.svg", "//evil.example/x.svg",
                "javascript:alert(1)", "/reader?x.svg", "/images/../x.svg"}) {
            assertThat(TopicMarkdown.toHtml("![x](" + src + ")", 1)).doesNotContain("<img");
        }
    }

    @Test
    void anImageIsABlockThatOlderAppsReadAsALinkedCaption() {
        final var blocks = TopicMarkdown.toBlocks("![The portion of Dan](/images/tribes/dan.svg)", 1);
        assertThat(blocks).hasSize(1);
        assertThat(blocks.get(0).type()).isEqualTo(TopicMarkdown.IMAGE);
        assertThat(blocks.get(0).runs()).containsExactly(
            new TopicMarkdown.Run("The portion of Dan", false, false, false, "/images/tribes/dan.svg"));
    }

    @Test
    void nestedListsCloseCleanly() {
        final String html = TopicMarkdown.toHtml("- a\n  - b\n  - c\n- d\n\nafter", 1);
        assertThat(html).isEqualTo("<div class=\"topic-body\"><ul><li>a<ul><li>b</li><li>c</li></ul></li>"
            + "<li>d</li></ul><p>after</p></div>");
    }

    @Test
    void positionLinesBreakWithinAParagraph() {
        assertThat(TopicMarkdown.toHtml("**Name**\n*Held by:* x\nmore", 1))
            .isEqualTo("<div class=\"topic-body\"><p><strong>Name</strong><br><em>Held by:</em> x more</p></div>");
    }

    @Test
    void anItalicWordWrappedToTheStartOfALineRunsOn() {
        assertThat(TopicMarkdown.toHtml("its first Hebrew word,\n*shema*, \"hear\".\n*Institutes* II.16.", 1))
            .isEqualTo("<div class=\"topic-body\"><p>its first Hebrew word, <em>shema</em>, &quot;hear&quot;. "
                + "<em>Institutes</em> II.16.</p></div>");
    }

    @Test
    void headingsShift() {
        assertThat(TopicMarkdown.toHtml("### Common ground", 1))
            .isEqualTo("<div class=\"topic-body\"><h2>Common ground</h2></div>");
    }

    @Test
    void blocksReadTheDraftAsTheHtmlDoes() {
        final var blocks = TopicMarkdown.toBlocks("### Head\n\n**Name**\n*Held by:* x\n\n- a\n  - b\n    cont\n- c", 1);
        assertThat(blocks).extracting(TopicMarkdown.Block::type)
            .containsExactly("heading", "paragraph", "item", "item", "item");
        assertThat(blocks).extracting(TopicMarkdown.Block::level).containsExactly(2, 0, 0, 1, 0);
        assertThat(blocks.get(1).runs()).extracting(TopicMarkdown.Run::text)
            .containsExactly("Name", "\n", "Held by:", " x");
        assertThat(blocks.get(3).runs().get(0).text()).isEqualTo("b cont");
    }

    @Test
    void runsUnescapeAndKeepNestedStyles() {
        assertThat(TopicMarkdown.runs(TopicMarkdown.inline("a & **[b *c*](/reader?c1.ref=X&c1.src=y)**")))
            .containsExactly(new TopicMarkdown.Run("a & ", false, false, false, null),
                new TopicMarkdown.Run("b ", true, false, false, "/reader?c1.ref=X&c1.src=y"),
                new TopicMarkdown.Run("c", true, true, false, "/reader?c1.ref=X&c1.src=y"));
    }

    @Test
    void draftParsesTitleKindAndSummary() {
        final TopicCatalog.Topic t = TopicCatalog.parse("x",
            "# X (draft)\n\nKind: **comparison**. Religion: **islam**.\n\n---\n\n## Sunni and Shia\n\n**Summary.** Two traditions.\n\n### More");
        assertThat(t.title()).isEqualTo("Sunni and Shia");
        assertThat(t.kind()).isEqualTo("comparison");
        assertThat(t.religion()).isEqualTo("islam");
        assertThat(t.summary()).isEqualTo("Two traditions.");
    }

    @Test
    void aCategoryIsReadFromThePreambleAndAnUnknownOneIsIgnored() {
        assertThat(TopicCatalog.parse("x",
            "Kind: **doctrine**. Religion: **christianity**. Also: **lds**. Category: **god**.\n---\n## The Trinity"))
            .satisfies(t -> {
                assertThat(t.category()).isEqualTo("god");
                assertThat(t.also()).containsExactly("lds");
            });
        assertThat(TopicCatalog.parse("x", "Religion: **islam**. Category: **nonsense**.\n---\n## X").category()).isEmpty();
        assertThat(TopicCatalog.parse("x", "Religion: **islam**.\n---\n## X").category()).isEmpty();
    }

    @Test
    void anOrderedTopicComesFirstAndTheRestFollowByTitle() {
        final TopicCatalog.Topic father = TopicCatalog.parse("heavenly-father",
            "Religion: **christianity**. Category: **god**. Order: **1**.\n---\n## Heavenly Father");
        final TopicCatalog.Topic jesus = TopicCatalog.parse("jesus-christ",
            "Religion: **christianity**. Category: **god**. Order: **2**.\n---\n## Jesus Christ");
        final TopicCatalog.Topic spirit = TopicCatalog.parse("holy-spirit",
            "Religion: **christianity**. Category: **god**. Order: **3**.\n---\n## Holy Spirit");
        final TopicCatalog.Topic shema = TopicCatalog.parse("shema",
            "Religion: **judaism**. Category: **god**.\n---\n## The Shema");
        final TopicCatalog.Topic atonement = TopicCatalog.parse("atonement",
            "Religion: **christianity**.\n---\n## Atonement");
        assertThat(father.order()).isEqualTo(1);
        assertThat(shema.order()).isZero();
        assertThat(java.util.stream.Stream.of(shema, spirit, atonement, jesus, father)
            .sorted(TopicCatalog.LISTED).map(TopicCatalog.Topic::slug))
            .containsExactly("heavenly-father", "jesus-christ", "holy-spirit", "atonement", "shema");
    }

    @Test
    void aPersonIsItsOwnKindAndAnUnknownKindIsADoctrine() {
        assertThat(TopicCatalog.parse("x", "Kind: **person**. Religion: **christianity**.\n---\n## Jesus Christ").kind())
            .isEqualTo("person");
        assertThat(TopicCatalog.parse("x", "Kind: **practice**. Religion: **islam**.\n---\n## X").kind())
            .isEqualTo("doctrine");
    }

    @Test
    void alsoListsTheOtherReligions() {
        final TopicCatalog.Topic t = TopicCatalog.parse("shema",
            "Kind: **doctrine**. Religion: **judaism**. Also: **christianity**, **islam**.\n---\n## The Shema");
        assertThat(t.religion()).isEqualTo("judaism");
        assertThat(t.also()).containsExactly("christianity", "islam");
        assertThat(t.groups()).containsExactly("judaism", "christianity", "islam");
    }

    @Test
    void alsoIgnoresItsOwnReligionUnknownNamesAndRepeats() {
        final TopicCatalog.Topic t = TopicCatalog.parse("x",
            "Religion: **judaism**. Also: **judaism**, **christianity**, **zoroastrian**, **christianity**.\n---\n## X");
        assertThat(t.also()).containsExactly("christianity");
        assertThat(TopicCatalog.parse("x", "Religion: **islam**.\n---\n## X").also()).isEmpty();
    }

    @Test
    void aTopicIsGroupedUnderEveryReligionItNames() {
        final TopicCatalog.Topic shema = TopicCatalog.parse("shema",
            "Religion: **judaism**. Also: **christianity**.\n---\n## The Shema");
        final TopicCatalog.Topic messiah = TopicCatalog.parse("messiah", "Religion: **other**.\n---\n## The Messiah");
        final var groups = TopicCatalog.byReligion(java.util.List.of(shema, messiah));
        assertThat(groups.keySet()).containsExactly("judaism", "christianity", "islam", "lds", "other");
        assertThat(groups.get("judaism")).containsExactly(shema);
        assertThat(groups.get("christianity")).containsExactly(shema);
        assertThat(groups.get("islam")).isEmpty();
        assertThat(groups.get("other")).containsExactly(messiah);
    }

    @Test
    void aTopicMayBeListedUnderSeveralCategoriesWithTheFirstItsHome() {
        final TopicCatalog.Topic john = TopicCatalog.parse("john-the-apostle",
            "Religion: **christianity**. Category: **disciples**, **writers**, **nonsense**.\n---\n## John");
        assertThat(john.category()).isEqualTo("disciples");
        assertThat(john.alsoIn()).containsExactly("writers");
        assertThat(john.shownUnder("disciples")).isTrue();
        assertThat(john.shownUnder("writers")).isTrue();
        assertThat(john.shownUnder("people")).isFalse();
        assertThat(john.shownUnder("")).isFalse();
    }

    @Test
    void orderLastComesAfterTheTopicsListedByTitle() {
        final TopicCatalog.Topic andrew = TopicCatalog.parse("andrew", "Category: **disciples**.\n---\n## Andrew");
        final TopicCatalog.Topic thomas = TopicCatalog.parse("thomas", "Category: **disciples**.\n---\n## Thomas");
        final TopicCatalog.Topic judas = TopicCatalog.parse("judas",
            "Category: **disciples**. Order: **last**.\n---\n## Judas Iscariot");
        final TopicCatalog.Topic matthias = TopicCatalog.parse("matthias",
            "Category: **disciples**. Order: **last**.\n---\n## Matthias");
        final TopicCatalog.Topic paul = TopicCatalog.parse("paul", "Category: **writers**. Order: **1**.\n---\n## Paul");
        final var listed = new java.util.ArrayList<>(java.util.List.of(matthias, thomas, judas, paul, andrew));
        listed.sort(TopicCatalog.LISTED);
        assertThat(listed).containsExactly(paul, andrew, thomas, judas, matthias);
    }

    @Test
    void unknownReligionFallsToOther() {
        assertThat(TopicCatalog.parse("x", "Religion: **zoroastrian**.\n---\n## X").religion()).isEqualTo("other");
        assertThat(TopicCatalog.parse("x", "Kind: **doctrine**.\n---\n## X").religion()).isEqualTo("other");
    }
}

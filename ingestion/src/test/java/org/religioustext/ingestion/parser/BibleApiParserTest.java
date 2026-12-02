// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Christa Claw
package org.religioustext.ingestion.parser;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.religioustext.ingestion.parser.BibleApiParser.ParsedChapter;
import org.religioustext.ingestion.parser.BibleApiParser.ParsedVerse;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * {@link BibleApiParser} against a synthetic API.Bible chapter shaped like the
 * NIV chapters that lost verses (list headers, opening paragraphs, continuation
 * paragraphs carrying only {@code vid}). Text is invented, not the NIV's.
 */
class BibleApiParserTest {

    private static final String CHAPTER = """
        {"id":"TST.1","reference":"Test 1","verseCount":8,"content":[
          {"type":"tag","name":"para","attrs":{"style":"s1"},
           "items":[{"type":"text","text":"A Heading"}]},
          {"type":"tag","name":"para","attrs":{"style":"po"},"items":[
            {"type":"tag","name":"verse","attrs":{"number":"1","style":"v","sid":"TST 1:1"},
             "items":[{"type":"text","text":"1"}]},
            {"type":"text","attrs":{"verseId":"TST.1.1"},"text":"One with an id,"}]},
          {"type":"tag","name":"para","attrs":{"style":"po","vid":"TST 1:1"},"items":[
            {"type":"text","text":" continued with no id."}]},
          {"type":"tag","name":"para","attrs":{"style":"r"},"items":[
            {"type":"text","text":"(Elsewhere 2:3)"}]},
          {"type":"tag","name":"para","attrs":{"style":"lh"},"items":[
            {"type":"tag","name":"verse","attrs":{"number":"2","style":"v","sid":"TST 1:2"},
             "items":[{"type":"text","text":"2"}]},
            {"type":"text","text":"Two, a list header with no id."}]},
          {"type":"tag","name":"para","attrs":{"style":"pi1"},"items":[
            {"type":"tag","name":"verse","attrs":{"number":"3-4","style":"v","sid":"TST 1:3-4"},
             "items":[{"type":"text","text":"3-4"}]},
            {"type":"text","attrs":{"verseId":"TST.1.3-TST.1.4"},"text":"Three and four, bridged."}]},
          {"type":"tag","name":"para","attrs":{"style":"q1"},"items":[
            {"type":"tag","name":"verse","attrs":{"number":"6","style":"v","sid":"TST 1:6"},
             "items":[{"type":"text","text":"6"}]},
            {"type":"text","attrs":{"verseId":"TST.1.6"},"text":"Six, the "},
            {"type":"tag","name":"char","attrs":{"style":"nd"},"items":[
              {"type":"text","attrs":{"verseId":"TST.1.6"},"text":"Lord"}]},
            {"type":"text","attrs":{"verseId":"TST.1.6"},"text":" said:"}]},
          {"type":"tag","name":"para","attrs":{"style":"q2","vid":"TST 1:6"},"items":[
            {"type":"text","attrs":{"verseId":"TST.1.6"},"text":"Line two.”"}]},
          {"type":"tag","name":"para","attrs":{"style":"lf"},"items":[
            {"type":"tag","name":"verse","attrs":{"number":"5","style":"v","sid":"TST 1:5"},
             "items":[{"type":"text","text":"5"}]},
            {"type":"text","attrs":{"verseId":"TST.1.5"},"text":"Five."}]}
        ]}
        """;

    @SuppressWarnings("unchecked")
    private ParsedChapter parse() throws Exception {
        return new BibleApiParser().parseChapter(new ObjectMapper().readValue(CHAPTER, Map.class));
    }

    @Test
    void keepsTextWithoutVerseIdAndPutsBridgeOnFirstNumber() throws Exception {
        final ParsedChapter chapter = parse();
        assertThat(chapter.title()).isEqualTo("A Heading");
        assertThat(chapter.verses()).extracting(ParsedVerse::number).containsExactly(1, 2, 3, 5, 6);
        assertThat(chapter.verses()).extracting(ParsedVerse::text).containsExactly(
             "One with an id, continued with no id."
            , "Two, a list header with no id."
            , "Three and four, bridged."
            , "Five."
            , "Six, the Lord said: Line two.”");
    }

    @Test
    void reportsVersesTheApiCountsButTheTextLacks() throws Exception {
        assertThat(parse().missing()).isEqualTo(List.of(7, 8));
    }

    @Test
    void parsesVerseRanges() {
        assertThat(BibleApiParser.parseVerseRange("GEN.10.1")).containsExactly(1, 1);
        assertThat(BibleApiParser.parseVerseRange("ROM.16.25-ROM.16.27")).containsExactly(25, 27);
        assertThat(BibleApiParser.parseVerseRange("ROM 16:25-27")).containsExactly(25, 27);
        assertThat(BibleApiParser.parseVerseRange("2PE 1:1")).containsExactly(1, 1);
    }
}

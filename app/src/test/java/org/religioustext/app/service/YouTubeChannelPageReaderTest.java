// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Christa Claw
package org.religioustext.app.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/**
 * {@link YouTubeChannelPageReader}: the description strings are pulled out of a page's embedded
 * data, unescaped and de-duplicated, and nothing else on the page is returned.
 *
 * @author Christa Claw
 * @version 1.3.14-SNAPSHOT
 * @since 1.3.14
 */
class YouTubeChannelPageReaderTest {

    @Test
    void descriptionsAreExtractedUnescapedAndOnce() {
        final String page = "<script>var ytInitialData = {\"title\":\"common-root-claim-NOTHERE22\","
            + "\"description\":\"Welcome \\\"friends\\\"\\nCode: common-root-claim-ABCDE23456\\u0021\","
            + "\"other\":{\"description\":\"Welcome \\\"friends\\\"\\nCode: common-root-claim-ABCDE23456\\u0021\"},"
            + "\"x\":{\"description\":\"\"}};</script>";
        assertThat(YouTubeChannelPageReader.descriptions(page))
            .containsExactly("Welcome \"friends\"\nCode: common-root-claim-ABCDE23456!");
    }

    @Test
    void aPageWithoutDescriptionsGivesNothing() {
        assertThat(YouTubeChannelPageReader.descriptions("<html>consent</html>")).isEmpty();
        assertThat(YouTubeChannelPageReader.descriptions(null)).isEmpty();
    }

    @Test
    void onlyYouTubeAddressesAreFetched() {
        assertThat(new YouTubeChannelPageReader().ownerTexts("https://evil.example/@x")).isEmpty();
        assertThat(new YouTubeChannelPageReader().ownerTexts(null)).isEmpty();
    }
}

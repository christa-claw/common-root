// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Christa Claw
package org.religioustext.app.service;

import org.junit.jupiter.api.Test;
import org.religioustext.app.config.BaseXConfig.BaseXProperties;
import org.religioustext.app.model.DisplayOptions;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.ExpectedCount.once;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;

/**
 * Pins the withdrawal switch: what the setting accepts, the search filter it makes, and
 * that {@link TextQueryService} neither lists a withdrawn edition nor opens its document.
 *
 * @author Christa Claw
 * @version 1.2.8-SNAPSHOT
 * @since 1.2.8
 */
class CorpusWithdrawalTest {

    @Test
    void theSettingIsACommaListOfIdsAndBlankMeansNone() {
        final CorpusWithdrawal w = new CorpusWithdrawal(" quran-ar-kfgqpc-warsh , ,quran-ar-kfgqpc-hafs", RemovedEditions.none());
        assertThat(w.isWithdrawn("quran-ar-kfgqpc-warsh")).isTrue();
        assertThat(w.isWithdrawn("quran-ar-kfgqpc-hafs")).isTrue();
        assertThat(w.isWithdrawn("quran-ar-uthmani")).isFalse();
        assertThat(w.isWithdrawn(null)).isFalse();
        assertThat(new CorpusWithdrawal("", RemovedEditions.none()).searchFilter()).isEmpty();
        assertThat(new CorpusWithdrawal(null, RemovedEditions.none()).isWithdrawn("x")).isFalse();
    }

    @Test
    void theSearchFilterNamesEveryWithdrawnEditionInOrder() {
        assertThat(new CorpusWithdrawal("b,a", RemovedEditions.none()).searchFilter()).isEqualTo("source_id NOT IN [\"a\", \"b\"]");
    }

    @Test
    void aWithdrawnEditionIsLeftOutOfTheCatalogue() {
        final RestTemplate http = new RestTemplate();
        final MockRestServiceServer basex = MockRestServiceServer.bindTo(http).build();
        basex.expect(once(), method(HttpMethod.GET)).andRespond(withSuccess(
            "quran-ar-uthmani|Quran|Q-AR\nquran-ar-kfgqpc-warsh|Warsh|Q-WARSH\n", MediaType.TEXT_PLAIN));
        assertThat(service(http, "quran-ar-kfgqpc-warsh").listSources())
            .extracting(row -> row[0]).containsExactly("quran-ar-uthmani");
        basex.verify();
    }

    @Test
    void aWithdrawnEditionsDocumentIsNeverOpened() {
        final RestTemplate http = new RestTemplate();
        final MockRestServiceServer basex = MockRestServiceServer.bindTo(http).build();
        basex.expect(once(), requestTo(allOf(containsString("quran-ar-uthmani.xml"))))
            .andRespond(withSuccess("1\n", MediaType.TEXT_PLAIN));
        basex.expect(once(), requestTo(not(containsString("kfgqpc-warsh.xml"))))
            .andRespond(withSuccess("", MediaType.TEXT_PLAIN));
        final TextQueryService service = service(http, "quran-ar-kfgqpc-warsh");
        service.minSeq("quran-ar-uthmani", DisplayOptions.OrderMode.CANONICAL);
        service.minSeq("quran-ar-kfgqpc-warsh", DisplayOptions.OrderMode.CANONICAL);
        basex.verify();
    }

    private static TextQueryService service(final RestTemplate anHttp, final String aWithdrawnList) {
        return new TextQueryService(new BaseXProperties("http://basex:8984/rest", "u", "p", "religioustext"),
            anHttp, new QueryResultCache(0), new CorpusWithdrawal(aWithdrawnList, RemovedEditions.none()));
    }
}

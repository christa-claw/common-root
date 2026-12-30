// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Christa Claw
package org.religioustext.app.service;

import java.util.List;

/**
 * Reads the text a channel's owner controls on its public page — for a YouTube channel, the
 * channel description — so a claim code placed there can be found.
 *
 * <p>Pattern: Strategy — the seam between {@link ChannelClaimService} and the network;
 * {@link YouTubeChannelPageReader} is the production strategy, tests supply their own.
 *
 * @author Christa Claw
 * @version 1.3.14-SNAPSHOT
 * @since 1.3.14
 */
public interface ChannelPageReader {

    /**
     * The owner-written texts on a channel's page.
     *
     * @param aChannelUrl the channel's address, e.g. {@code https://www.youtube.com/@Handle}
     * @return the description texts found, unescaped; empty if the page could not be read
     */
    List<String> ownerTexts(String aChannelUrl);
}

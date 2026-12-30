// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Christa Claw
package org.religioustext.app.service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * {@link ChannelPageReader} for YouTube: fetches the channel's public About page and pulls the
 * {@code "description":"…"} strings out of the page data embedded in it. No API key is needed.
 *
 * <p>The consent cookie skips the EU consent interstitial, which otherwise answers instead of the
 * page. Only description strings are returned, never the whole page, so a code is matched only
 * where the channel's owner wrote it.
 *
 * @author Christa Claw
 * @version 1.3.14-SNAPSHOT
 * @since 1.3.14
 */
@Component
public class YouTubeChannelPageReader implements ChannelPageReader {

    private static final Logger log = LoggerFactory.getLogger(YouTubeChannelPageReader.class);

    private static final Pattern DESCRIPTION =
        Pattern.compile("\"description\":\"((?:[^\"\\\\]|\\\\.)*)\"");

    private final HttpClient http = HttpClient.newBuilder()
        .followRedirects(HttpClient.Redirect.NORMAL)
        .connectTimeout(Duration.ofSeconds(15))
        .build();

    /** {@inheritDoc} */
    @Override
    public List<String> ownerTexts(final String aChannelUrl) {
        if (aChannelUrl == null || !aChannelUrl.startsWith("https://www.youtube.com/")) return List.of();
        final String about = aChannelUrl.replaceAll("/+$", "") + "/about";
        try {
            final HttpRequest req = HttpRequest.newBuilder(URI.create(about))
                .timeout(Duration.ofSeconds(30))
                .header("User-Agent", "Mozilla/5.0")
                .header("Accept-Language", "en")
                .header("Cookie", "SOCS=CAI; CONSENT=YES+1")
                .GET().build();
            final HttpResponse<String> res = http.send(req, HttpResponse.BodyHandlers.ofString());
            if (res.statusCode() != 200) {
                log.warn("Channel page {} answered {}", about, res.statusCode());
                return List.of();
            }
            return descriptions(res.body());
        } catch (final InterruptedException ex) {
            Thread.currentThread().interrupt();
            return List.of();
        } catch (final Exception ex) {
            log.warn("Could not read channel page {}: {}", about, ex.getMessage());
            return List.of();
        }
    }

    /**
     * The unescaped {@code "description"} strings in a YouTube page's embedded data.
     *
     * @param aPage the page's HTML
     * @return each description once, in page order
     */
    static List<String> descriptions(final String aPage) {
        final List<String> out = new ArrayList<>();
        if (aPage == null) return out;
        final Matcher m = DESCRIPTION.matcher(aPage);
        while (m.find()) {
            final String text = unescape(m.group(1));
            if (!text.isBlank() && !out.contains(text)) out.add(text);
        }
        return out;
    }

    /**
     * Undo JSON string escaping: {@code \n}, {@code \"}, {@code \\}, {@code \/} and {@code \}{@code uXXXX}.
     *
     * @param anEscaped the raw JSON string body
     * @return the text it encodes
     */
    static String unescape(final String anEscaped) {
        final StringBuilder sb = new StringBuilder(anEscaped.length());
        for (int i = 0; i < anEscaped.length(); i++) {
            final char c = anEscaped.charAt(i);
            if (c != '\\' || i + 1 >= anEscaped.length()) { sb.append(c); continue; }
            final char n = anEscaped.charAt(++i);
            switch (n) {
                case 'n' -> sb.append('\n');
                case 't' -> sb.append('\t');
                case 'r' -> sb.append('\r');
                case 'u' -> {
                    if (i + 4 < anEscaped.length()) {
                        try {
                            sb.append((char) Integer.parseInt(anEscaped.substring(i + 1, i + 5), 16));
                            i += 4;
                        } catch (final NumberFormatException ex) { sb.append("\\u"); }
                    } else sb.append("\\u");
                }
                default -> sb.append(n);
            }
        }
        return sb.toString();
    }
}

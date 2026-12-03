// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Christa Claw
package org.religioustext.app.ui.views;

import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * The book codes a reader link uses for the Latter-day Saint standard works
 * ({@code ALM.11.42}, {@code DC.19.16}, {@code MOSE.1.39}), and where each book is.
 *
 * <p>The codes are those of {@code docs/link-format.md} and of
 * {@code scripts/bibles/03_ingest_bom.py}'s {@code BOOK_CODES}: unique across the
 * three works, so a code alone names the work and a link needs no {@code src}. The
 * ingested documents number their books instead ({@code code="9"} is Alma), so a
 * code is turned into that number before the reader looks a book up.
 *
 * @author Christa Claw
 * @version 1.2.3-SNAPSHOT
 * @since 1.2.3
 */
public final class LdsBooks {

    /**
     * Where a book is: its work's source token and its number in that work.
     *
     * @param token  the work's source token: {@code bom}, {@code dc} or {@code pgp}
     * @param number the book's {@code @code} in the ingested document
     */
    public record Book(String token, String number) { }

    private static final Map<String, Book> BOOKS = Map.ofEntries(
        book("1NE", "bom", 1), book("2NE", "bom", 2), book("JAC", "bom", 3), book("ENO", "bom", 4),
        book("JAR", "bom", 5), book("OMN", "bom", 6), book("WOM", "bom", 7), book("MOS", "bom", 8),
        book("ALM", "bom", 9), book("HEL", "bom", 10), book("3NE", "bom", 11), book("4NE", "bom", 12),
        book("MRM", "bom", 13), book("ETH", "bom", 14), book("MNI", "bom", 15),
        book("DC", "dc", 1),
        book("MOSE", "pgp", 1), book("ABR", "pgp", 2), book("JSM", "pgp", 3), book("JSH", "pgp", 4),
        book("AOF", "pgp", 5));

    private LdsBooks() { }

    private static Map.Entry<String, Book> book(final String aCode, final String aToken, final int aNumber) {
        return Map.entry(aCode, new Book(aToken, String.valueOf(aNumber)));
    }

    /**
     * @param aCode a reference's book code, in any case
     * @return the book, if the code names one of the standard works'
     */
    public static Optional<Book> of(final String aCode) {
        return aCode == null ? Optional.empty() : Optional.ofNullable(BOOKS.get(aCode.toUpperCase(Locale.ROOT)));
    }
}

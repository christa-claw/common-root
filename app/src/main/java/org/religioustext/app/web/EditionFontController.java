// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Christa Claw
package org.religioustext.app.web;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.regex.Pattern;

import org.religioustext.app.service.CorpusWithdrawal;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

/**
 * Serves an edition's own font, at {@code /fonts/kfgqpc/{id}.otf}, for the King Fahd
 * Complex's riwayat: their texts spell some marks in a way only the Complex's font
 * draws, so each riwaya is shown in the font that came with it.
 *
 * <p>The fonts are not in the repository or the jar. They are the Complex's files,
 * shown on notice ({@code docs/kfgqpc-notice-2026-12-08.md}) and not offered for
 * download, and the repository is mirrored publicly. They are read from
 * {@code corpus.fonts-dir} ({@code CORPUS_FONTS_DIR}; on prod a read-only mount),
 * where {@code scripts/quran/ingest_riwayat.py} puts each one, byte for byte as the
 * Complex ships it, named by edition id.
 *
 * <p>A withdrawn edition's font answers 404, so the same {@link CorpusWithdrawal}
 * setting that hides the text stops serving its font. Nothing lists these files.
 *
 * <p>Pattern: Guarded resource. The edition id is checked against a strict pattern
 * before it becomes a path, so no request can leave the folder.
 *
 * @author Christa Claw
 * @version 1.2.8-SNAPSHOT
 * @since 1.2.8
 * @see CorpusWithdrawal
 */
@RestController
public class EditionFontController {

    /** An edition id of the riwayat, e.g. {@code quran-ar-kfgqpc-warsh}. */
    private static final Pattern ID = Pattern.compile("quran-ar-kfgqpc-[a-z]{2,16}");

    private static final MediaType OTF = MediaType.parseMediaType("font/otf");

    private final Path dir;
    private final CorpusWithdrawal withdrawal;

    /**
     * @param aDir        the folder holding {@code {id}.otf}
     * @param aWithdrawal the editions withdrawn from the site
     */
    public EditionFontController(@Value("${corpus.fonts-dir}") final String aDir,
                                 final CorpusWithdrawal aWithdrawal) {
        this.dir        = Path.of(aDir).toAbsolutePath().normalize();
        this.withdrawal = aWithdrawal;
    }

    /**
     * @param anId the edition id, without {@code .otf}
     * @return the font, cached for a day (inside the three-day removal promise); 404 if unknown, missing or withdrawn
     */
    @GetMapping("/fonts/kfgqpc/{id}.otf")
    public ResponseEntity<Resource> font(@PathVariable("id") final String anId) {
        if (!ID.matcher(anId).matches() || withdrawal.isWithdrawn(anId)) {
            return ResponseEntity.notFound().build();
        }
        final Path file = dir.resolve(anId + ".otf");
        if (!Files.isRegularFile(file)) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok()
            .contentType(OTF)
            .cacheControl(CacheControl.maxAge(Duration.ofDays(1)))
            .body(new FileSystemResource(file));
    }
}

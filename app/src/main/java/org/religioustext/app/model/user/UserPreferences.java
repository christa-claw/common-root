// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Christa Claw
package org.religioustext.app.model.user;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/**
 * Per-user reader preferences: one row per user, created on first save.
 *
 * String-valued fields hold ReaderLink TOKENS (src / mode / order), not enum
 * names or database ids — the same vocabulary shareable links use, so applying
 * preferences is synthesizing a link and the row stays human-readable.
 * lastPosition IS a reader link's query string (what Copy-link emits, minus
 * "/reader?"), written while resumeEnabled is on and replayed when the reader
 * is opened without any link state.
 */
@Entity
@Table(name = "user_preferences")
public class UserPreferences {

    /** The owning user's id (users.id) — a strict 1:1, so it is the PK. */
    @Id
    @Column(name = "user_id", length = 40)
    private String userId;

    @Column(name = "default_source", length = 40)
    private String defaultSource;

    @Column(name = "default_mode", length = 20)
    private String defaultMode;

    @Column(name = "default_order", length = 20)
    private String defaultOrder;

    @Column(name = "show_comments_panel", nullable = false)
    private boolean showCommentsPanel;

    @Column(name = "show_comment_markers", nullable = false)
    private boolean showCommentMarkers;

    @Column(name = "show_xref_markers", nullable = false)
    private boolean showXrefMarkers;

    /** Show the reader's own verse highlights (V24). On unless switched off. */
    @Column(name = "show_highlights", nullable = false)
    private boolean showHighlights = true;

    /** Newline-separated voices this reader has muted (V17) — channel names and
     *  author display names in one list. Null/blank = mute nothing. */
    @Column(name = "muted_voices", columnDefinition = "TEXT")
    private String mutedVoices;

    /** On by default for new rows (0.8.4): a signed-in reader's position is
     *  recorded from the first chapter they read; unticking it in Preferences
     *  stops the recording and forgets the position. */
    @Column(name = "resume_enabled", nullable = false)
    private boolean resumeEnabled = true;

    /** The reader's look (V19): 'book' | 'classic'. Null = the default for a
     *  signed-in reader (book). See {@link ReaderLook}. */
    @Column(name = "reader_style", length = 10)
    private String readerStyle;

    /** Accent colour of the book look: rubric | black | indigo | sepia | forest.
     *  Null = rubric. */
    @Column(name = "reader_accent", length = 10)
    private String readerAccent;

    /** Show the traditional long title under each book's name (English editions).
     *  Null = on. */
    @Column(name = "reader_long_titles")
    private Boolean readerLongTitles;

    /** Day or night colours (V27): 'light' | 'dark'. Null = follow the device.
     *  See {@link ReaderTheme}. */
    @Column(name = "reader_theme", length = 10)
    private String readerTheme;

    @Column(name = "last_position", length = 2000)
    private String lastPosition;

    @Column(name = "ui_language", length = 10)
    private String uiLanguage;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    @PreUpdate
    void touch() { updatedAt = LocalDateTime.now(); }

    public String  getUserId()             { return userId; }
    public String  getDefaultSource()      { return defaultSource; }
    public String  getDefaultMode()        { return defaultMode; }
    public String  getDefaultOrder()       { return defaultOrder; }
    public boolean isShowCommentsPanel()   { return showCommentsPanel; }
    public boolean isShowCommentMarkers()  { return showCommentMarkers; }
    public boolean isShowXrefMarkers()     { return showXrefMarkers; }
    public boolean isShowHighlights()      { return showHighlights; }
    public String  getMutedVoices()         { return mutedVoices; }
    public boolean isResumeEnabled()       { return resumeEnabled; }
    public String  getLastPosition()       { return lastPosition; }
    public String  getReaderStyle()        { return readerStyle; }
    public String  getReaderAccent()       { return readerAccent; }
    public Boolean getReaderLongTitles()   { return readerLongTitles; }
    public String  getReaderTheme()        { return readerTheme; }
    public String  getUiLanguage()         { return uiLanguage; }
    public LocalDateTime getUpdatedAt()    { return updatedAt; }

    public void setUserId(final String aUserId)             { this.userId = aUserId; }
    public void setDefaultSource(final String aDefaultSource)      { this.defaultSource = aDefaultSource; }
    public void setDefaultMode(final String aDefaultMode)        { this.defaultMode = aDefaultMode; }
    public void setDefaultOrder(final String aDefaultOrder)       { this.defaultOrder = aDefaultOrder; }
    public void setShowCommentsPanel(final boolean aShowCommentsPanel) { this.showCommentsPanel = aShowCommentsPanel; }
    public void setShowCommentMarkers(final boolean aShowCommentMarkers){ this.showCommentMarkers = aShowCommentMarkers; }
    public void setShowXrefMarkers(final boolean aShowXrefMarkers)      { this.showXrefMarkers = aShowXrefMarkers; }
    public void setShowHighlights(final boolean aShowHighlights)        { this.showHighlights = aShowHighlights; }
    public void setMutedVoices(final String aMutedVoices)          { this.mutedVoices = aMutedVoices; }
    public void setResumeEnabled(final boolean aResumeEnabled)     { this.resumeEnabled = aResumeEnabled; }
    public void setLastPosition(final String aLastPosition)       { this.lastPosition = aLastPosition; }
    public void setReaderStyle(final String aReaderStyle)         { this.readerStyle = aReaderStyle; }
    public void setReaderAccent(final String aReaderAccent)       { this.readerAccent = aReaderAccent; }
    public void setReaderLongTitles(final Boolean aReaderLongTitles) { this.readerLongTitles = aReaderLongTitles; }
    public void setReaderTheme(final String aReaderTheme)         { this.readerTheme = aReaderTheme; }
    public void setUiLanguage(final String aUiLanguage)         { this.uiLanguage = aUiLanguage; }
}

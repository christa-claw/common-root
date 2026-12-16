-- A reader's report that a published comment is offensive, spam or otherwise out of
-- place (Google Play's user-generated-content rule, and the site's own). Each report
-- also goes to the moderation address by e-mail; the row is the record that outlives
-- the mail. The reporter may be signed out (reporter_user_id NULL). Reports go with
-- the comment when it is deleted, and lose their reporter when that account is.
CREATE TABLE comment_reports (
    id               VARCHAR(40)  NOT NULL PRIMARY KEY,
    comment_id       VARCHAR(40)  NOT NULL,
    reporter_user_id VARCHAR(40)  NULL,
    reason           VARCHAR(20)  NOT NULL,    -- 'offensive' | 'spam' | 'other'
    detail           VARCHAR(500) NULL,
    created_at       DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_report_comment  FOREIGN KEY (comment_id)       REFERENCES comments(id) ON DELETE CASCADE,
    CONSTRAINT fk_report_reporter FOREIGN KEY (reporter_user_id) REFERENCES users(id)    ON DELETE SET NULL,
    INDEX idx_report_comment (comment_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ============================================================
-- V34__channel_claims.sql
-- A request by a signed-in person to claim a channel (docs/access-control.md §4b).
-- The claimant proves control of the channel one of two ways, then an admin decides:
--   email - a link sent to the channel's outreach address was opened (secret = token)
--   code  - a one-time code was found in the channel's YouTube description (secret = code)
-- status: pending (proof not yet given) -> proven -> approved | rejected.
-- Approval calls AccessService.claimChannel: the channel's member group and org ACL are
-- created then, with the claimant as founding member, and never before.
-- ============================================================
CREATE TABLE channel_claims (
    id               VARCHAR(40)  NOT NULL PRIMARY KEY,
    channel_user_id  VARCHAR(40)  NOT NULL,
    claimant_user_id VARCHAR(40)  NOT NULL,
    method           VARCHAR(16)  NOT NULL,
    secret           VARCHAR(64)  NOT NULL,
    status           VARCHAR(16)  NOT NULL,
    evidence         VARCHAR(500) NULL,
    created_at       DATETIME     NOT NULL,
    expires_at       DATETIME     NOT NULL,
    proven_at        DATETIME     NULL,
    decided_at       DATETIME     NULL,
    decided_by       VARCHAR(40)  NULL,
    CONSTRAINT uq_channel_claim_secret UNIQUE (secret),
    CONSTRAINT fk_claim_channel FOREIGN KEY (channel_user_id)
        REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_claim_claimant FOREIGN KEY (claimant_user_id)
        REFERENCES users (id) ON DELETE CASCADE
);
CREATE INDEX ix_channel_claims_status ON channel_claims (status);

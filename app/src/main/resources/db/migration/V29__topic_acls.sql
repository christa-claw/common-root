-- SPDX-License-Identifier: AGPL-3.0-or-later
-- Copyright (C) 2026 Christa Claw
--
-- Where a topic's ACL pointer lives.
--
-- A comment carries acl_id on its own row (V11), which is how the two edit modes of
-- docs/access-control.md §4a work: edit in the object's context and the object is repointed at a
-- copy-on-write custom ACL; edit the shared ACL directly and every object pointing at it moves.
--
-- Topics are Markdown on the classpath with no row, so they had nowhere to carry that pointer.
-- A first attempt resolved them by naming convention instead (topic:<slug> found by name), which
-- worked but was a SECOND access-control mechanism living beside the first. This table gives a
-- topic the same pointer a comment has, so there is one mechanism.
--
-- Keyed on the slug because that is the topic's identity in the catalogue; the catalogue is the
-- source of truth and this table only annotates it. A row whose slug no longer names a topic is
-- an orphan: harmless, but it means a renamed draft lost its ACL and fell back to inheriting,
-- which for a restricted page means it is no longer restricted. TopicAccess.orphanedAclNames()
-- reports them and the provisioner logs them at every boot.
--
-- No foreign key to acls: the same soft-reference convention V11 uses for acl_id elsewhere.
-- ON DELETE is therefore ours to handle — dropping a custom ACL means dropping its row here too,
-- which TopicAccess.resetToInherited does in one transaction.

CREATE TABLE topic_acls (
    slug        VARCHAR(190) NOT NULL,            -- the topic's slug, its identity in the catalogue
    acl_id      CHAR(40)     NOT NULL,            -- acl-<uuidv7>; soft ref, no FK (as V11)
    created_at  DATETIME(6)  NOT NULL,
    updated_at  DATETIME(6)  NOT NULL,
    PRIMARY KEY (slug),
    KEY ix_topic_acls_acl_id (acl_id)             -- "what points at this ACL?", for the editor
) ENGINE=InnoDB;

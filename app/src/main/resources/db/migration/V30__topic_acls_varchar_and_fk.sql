-- SPDX-License-Identifier: AGPL-3.0-or-later
-- Copyright (C) 2026 Christa Claw
--
-- Correct two mistakes in V29. Both are the same mistake really: V29 was written from V11
-- without noticing that V12 had already superseded it.
--
-- 1. acl_id was CHAR(40). Every id column in this database is VARCHAR(40), because every one
--    is mapped as @Column(length = 40), which Hibernate validates as VARCHAR. V11 created the
--    access-control columns as CHAR(40) and V12 exists for no other purpose than converting
--    them, quoting the very error V29 then reproduced:
--
--      Schema-validation: wrong column type encountered in column [acl_id] in table
--      [topic_acls]; found [char (Types#CHAR)], but expecting [varchar(40) (Types#VARCHAR)]
--
--    With ddl-auto=validate that is not a warning: the SessionFactory fails to build, no
--    EntityManager is created, and the application does not start. Release 1.3.11 deployed and
--    could not boot on account of it.
--
-- 2. V29's header claimed acl_id was a soft reference carrying no foreign key, "as V11". That
--    was wrong on both counts. V11 declared fk_comments_acl, and V12 recreated it. A comment's
--    acl_id is a real FK to acls(id) ON DELETE SET NULL, and topic_acls should be no different.
--
--    ON DELETE CASCADE rather than SET NULL, because acl_id is NOT NULL here: a topic with no
--    ACL is a topic with no ROW, which is what inheriting means. Deleting a custom topic ACL in
--    /admin/acls therefore drops the pointer and the topic inherits again, which is exactly what
--    TopicAccess.resetToInherited does by hand. Without the constraint that deletion left a row
--    pointing at an ACL that no longer existed.
--
-- V29 cannot be edited: it is applied, and Flyway checksums the file, comments included. So the
-- record is corrected here instead, and V29's header should be read with this migration beside
-- it. The table is empty at the time of writing — no topic has been given its own ACL — so
-- neither statement touches data.

ALTER TABLE topic_acls
    MODIFY COLUMN acl_id VARCHAR(40) NOT NULL;

ALTER TABLE topic_acls
    ADD CONSTRAINT fk_topic_acls_acl FOREIGN KEY (acl_id)
        REFERENCES acls (id) ON DELETE CASCADE;

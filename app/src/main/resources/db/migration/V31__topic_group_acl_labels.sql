-- SPDX-License-Identifier: AGPL-3.0-or-later
-- Copyright (C) 2026 Christa Claw
--
-- Label each topic group's shared ACL by its religion alone ("Christianity", not
-- "Topics — christianity"). The admin list now says on each entry's second line that the ACL is
-- used by topics, and how many, so the prefix only repeated it. TopicAccess.findOrCreateGroupAcl
-- gives a group created from now on the same label.
--
-- Only a label still at its original value is changed: one an admin has already renamed in
-- /admin/acls is left as they wrote it. The machine key (name) is untouched, and that key, not
-- the label, is what ties a topic to its group's ACL.

UPDATE acls SET label = 'Judaism'           WHERE name = 'topics:judaism'      AND label = 'Topics — judaism';
UPDATE acls SET label = 'Christianity'      WHERE name = 'topics:christianity' AND label = 'Topics — christianity';
UPDATE acls SET label = 'Islam'             WHERE name = 'topics:islam'        AND label = 'Topics — islam';
UPDATE acls SET label = 'Latter-day Saints' WHERE name = 'topics:lds'          AND label = 'Topics — lds';

-- SPDX-License-Identifier: AGPL-3.0-or-later
-- Copyright (C) 2026 Christa Claw
--
-- Drop the word "default" from ACL labels in /admin/acls:
--
--   "System default — fallback when an object has no ACL and no org default"
--       → "System — fallback when an object has no ACL of its own"
--   "<org> default ACL"  → "<org>"      (e.g. "Apologia Studios default ACL" → "Apologia Studios")
--
-- The admin list's second line says what each one governs ("system", "Comments · org"), so the
-- word only repeated it. AclService writes the same labels for ACLs created from now on.
--
-- Only labels still at their generated value change; one an admin has renamed is left alone.
-- Machine keys (name) are untouched, and they, not labels, tie objects to their ACLs.

UPDATE acls SET label = 'System — fallback when an object has no ACL of its own'
 WHERE name = 'system-default'
   AND label = 'System default — fallback when an object has no ACL and no org default';

UPDATE acls SET label = LEFT(label, CHAR_LENGTH(label) - CHAR_LENGTH(' default ACL'))
 WHERE name LIKE 'channel-comments:%'
   AND label LIKE '% default ACL';

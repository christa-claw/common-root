-- SPDX-License-Identifier: AGPL-3.0-or-later
-- Copyright (C) 2026 Christa Claw
--
-- The system default ACL's label says what it holds — permissions — rather than its role as a
-- fallback. V32 had just written the "fallback" wording; V33 follows it in the same release. Only the generated value changes; a label an admin has renamed is kept.

UPDATE acls SET label = 'System — permissions for anything without an ACL of its own'
 WHERE name = 'system-default'
   AND label IN ('System — fallback when an object has no ACL of its own',
                 'System default — fallback when an object has no ACL and no org default');

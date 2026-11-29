-- Puts the live-demo items back to where the demo scripts (docs/demo-script-ai.md, docs/demo-script-no-ai.md) start, after a rehearsal, WITHOUT touching the AI results
-- (embeddings and match suggestions), so no AI call is needed to get ready again.
--
-- What it changes, and nothing else:
--   1. Deletes the claims on the demo FOUND report "silver calculator with a name written in marker on the back"
--      (the same thing the app does when a student cancels a claim).
--   2. Sets that report back to OPEN and not verified.
--   3. Marks the "Black umbrella" LOST reports the demo student filed on stage as REMOVED (soft delete, reason kept),
--      so the same umbrella can be filed again the same day.
-- It never deletes a report or a user, and keeps every activity_logs row (the log is the history).
-- It is safe to run twice, and on a database without the demo data it changes nothing.
--
-- Escriva (server):  mysql -u <mysql-login> -p reclaim < demo-reset.sql
-- Local (PowerShell): & "C:\Program Files\MySQL\MySQL Server 26.7\bin\mysql.exe" --commands -u root -p -D reclaim -e "source C:/Users/alxvlo/Documents/NetBeansProjects/ReClaim/db/demo-reset.sql"
-- The last query prints the state to check: one row, status OPEN, verified 0, claims 0, and suggestions above 0
-- when Smart Match was warmed up (docs/demo-setup.md, Step 1).

SET @student = (SELECT user_id FROM users WHERE email = 'student@reclaim.test');
SET @staff   = (SELECT user_id FROM users WHERE email = 'staff@reclaim.test');
SET @calc    = (SELECT MIN(item_id) FROM item_reports
                WHERE reporter_id = @staff AND report_type = 'FOUND'
                  AND item_name = 'silver calculator with a name written in marker on the back');

START TRANSACTION;
DELETE FROM claims WHERE item_id = @calc;
UPDATE item_reports SET status = 'OPEN', is_verified = FALSE, verified_by = NULL, verified_at = NULL
 WHERE item_id = @calc;
UPDATE item_reports SET status = 'REMOVED', remove_reason = 'Demo reset'
 WHERE reporter_id = @student AND report_type = 'LOST' AND item_name = 'Black umbrella' AND status <> 'REMOVED';
COMMIT;

SELECT r.item_id, r.status, r.is_verified AS verified,
       (SELECT COUNT(*) FROM claims WHERE item_id = r.item_id) AS claims,
       (SELECT COUNT(*) FROM match_suggestions WHERE matched_item_id = r.item_id OR source_item_id = r.item_id) AS suggestions
  FROM item_reports r WHERE r.item_id = @calc;

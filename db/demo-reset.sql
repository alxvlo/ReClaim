-- puts the demo items back to the start, keeps the AI results
-- run it after each practice run: mysql -u <login> -p reclaim < demo-reset.sql
-- the last query shows the state to check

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

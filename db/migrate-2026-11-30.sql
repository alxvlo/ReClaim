-- run once on a database made before 2026-11-30
-- drops the old academic_term column. back up first
USE reclaim;
ALTER TABLE item_reports DROP COLUMN academic_term;

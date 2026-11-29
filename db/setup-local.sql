-- Run ONCE as root on your local MySQL. Change the password first, then (PowerShell; "<" does not work there):
--   & "C:\Program Files\MySQL\MySQL Server 26.7\bin\mysql.exe" --commands -u root -p -e "source C:/Users/alxvlo/Documents/NetBeansProjects/ReClaim/db/setup-local.sql"
-- Creates only a new empty database and a user limited to it. Touches nothing else.
CREATE DATABASE IF NOT EXISTS reclaim CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE USER IF NOT EXISTS 'reclaim_app'@'localhost' IDENTIFIED BY 'Password';
GRANT SELECT, INSERT, UPDATE, DELETE ON reclaim.* TO 'reclaim_app'@'localhost';
-- schema.sql is loaded by root (it needs CREATE); the app user cannot alter tables.

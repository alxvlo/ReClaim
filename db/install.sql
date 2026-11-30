-- ReClaim database setup in one file. With ReClaim.war it is all you need.
-- Import it once as root (or the school server's admin login), from the project folder:
--   mysql -u root -p < db/install.sql
--   PowerShell has no "<", so use: mysql --commands -u root -p -e "source db/install.sql"
-- It makes the reclaim database, a login for the app (same password as web/META-INF/context.xml),
-- the tables, and 3 demo accounts (student, staff, admin @reclaim.test, password password123).
-- Optional after this: db/seed-demo.sql adds 120 sample reports.

CREATE DATABASE IF NOT EXISTS reclaim CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE USER IF NOT EXISTS 'reclaim_app'@'localhost' IDENTIFIED BY 'ReclaimLocal2026';
CREATE USER IF NOT EXISTS 'reclaim_app'@'127.0.0.1' IDENTIFIED BY 'ReclaimLocal2026';
ALTER USER 'reclaim_app'@'localhost' IDENTIFIED BY 'ReclaimLocal2026';
ALTER USER 'reclaim_app'@'127.0.0.1' IDENTIFIED BY 'ReclaimLocal2026';
GRANT SELECT, INSERT, UPDATE, DELETE ON reclaim.* TO 'reclaim_app'@'localhost';
GRANT SELECT, INSERT, UPDATE, DELETE ON reclaim.* TO 'reclaim_app'@'127.0.0.1';
-- ReClaim tables. install.sql has these too
USE reclaim;

CREATE TABLE users (
  user_id        INT AUTO_INCREMENT PRIMARY KEY,
  email          VARCHAR(120) NOT NULL UNIQUE,
  first_name     VARCHAR(60)  NOT NULL,
  last_name      VARCHAR(60)  NOT NULL,
  password_hash  VARCHAR(255) NOT NULL,                 -- hashed password
  role           ENUM('STUDENT','STAFF','ADMIN') NOT NULL DEFAULT 'STUDENT',
  is_active      BOOLEAN NOT NULL DEFAULT TRUE,         -- false = suspended
  created_at     DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE item_reports (
  item_id          INT AUTO_INCREMENT PRIMARY KEY,
  reporter_id      INT NOT NULL,
  report_type      ENUM('LOST','FOUND') NOT NULL,
  item_name        VARCHAR(100) NOT NULL,
  category         VARCHAR(40)  NOT NULL,
  description      VARCHAR(1000) NOT NULL,
  location         VARCHAR(150) NULL,
  date_lost_found  DATE NOT NULL,
  status           ENUM('OPEN','CLAIMED','RETURNED','REMOVED') NOT NULL DEFAULT 'OPEN',
  remove_reason    VARCHAR(255) NULL,                   -- why it was removed
  is_verified      BOOLEAN NOT NULL DEFAULT FALSE,      -- found items: handed in at the desk
  verified_by      INT NULL,
  verified_at      DATETIME NULL,
  is_flagged       BOOLEAN NOT NULL DEFAULT FALSE,      -- flagged as abuse
  flag_reason      VARCHAR(255) NULL,
  flagged_by       INT NULL,
  embedding        JSON NULL,                           -- Smart Match
  embedded_at      DATETIME NULL,
  embedding_model  VARCHAR(64) NULL,
  embedding_hash   CHAR(64) NULL,                       -- hash of the text
  created_at       DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at       DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  FOREIGN KEY (reporter_id) REFERENCES users(user_id),
  FOREIGN KEY (verified_by) REFERENCES users(user_id),
  FOREIGN KEY (flagged_by)  REFERENCES users(user_id),
  INDEX idx_board (status, report_type, category),
  INDEX idx_match (report_type, status, date_lost_found),
  FULLTEXT INDEX ft_search (item_name, description, location)
);

CREATE TABLE claims (
  claim_id      INT AUTO_INCREMENT PRIMARY KEY,
  item_id       INT NOT NULL,
  claimant_id   INT NOT NULL,
  explanation   VARCHAR(1000) NOT NULL,                 -- only staff see this
  status        ENUM('PENDING','APPROVED','REJECTED') NOT NULL DEFAULT 'PENDING',
  decided_by    INT NULL,
  decided_at    DATETIME NULL,
  decision_note VARCHAR(255) NULL,
  created_at    DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at    DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  FOREIGN KEY (item_id)     REFERENCES item_reports(item_id),
  FOREIGN KEY (claimant_id) REFERENCES users(user_id),
  FOREIGN KEY (decided_by)  REFERENCES users(user_id),
  UNIQUE KEY uq_one_claim_per_user (item_id, claimant_id)  -- one claim per student per item
);

CREATE TABLE match_suggestions (
  suggestion_id   INT AUTO_INCREMENT PRIMARY KEY,
  source_item_id  INT NOT NULL,
  matched_item_id INT NOT NULL,
  similarity      DECIMAL(5,4) NOT NULL,
  confidence      INT NULL,
  reason          VARCHAR(255) NULL,
  date_generated  DATETIME DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT uq_pair UNIQUE (source_item_id, matched_item_id),
  FOREIGN KEY (source_item_id)  REFERENCES item_reports(item_id) ON DELETE CASCADE,
  FOREIGN KEY (matched_item_id) REFERENCES item_reports(item_id) ON DELETE CASCADE
);

CREATE TABLE activity_logs (
  log_id       INT AUTO_INCREMENT PRIMARY KEY,
  actor_id     INT NULL,                                -- null = system
  action       VARCHAR(40) NOT NULL,
  entity_type  ENUM('USER','REPORT','CLAIM') NOT NULL,
  entity_id    INT NOT NULL,
  details      VARCHAR(500) NULL,
  created_at   DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  FOREIGN KEY (actor_id) REFERENCES users(user_id),
  INDEX idx_log_entity (entity_type, entity_id),
  INDEX idx_log_time (created_at)
);

-- demo data: 3 accounts (password is password123) and 4 reports
USE reclaim;

INSERT INTO users (user_id, email, first_name, last_name, password_hash, role) VALUES
 (1, 'student@reclaim.test', 'Demo', 'Student', '210000:BjyU/HMDaQLukk5ZC7nsQg==:7R8tngAWFQSQuHjHr04iVunx4TWHwNpvo0k+KX5tH4g=', 'STUDENT'),
 (2, 'staff@reclaim.test',   'Demo', 'Staff',   '210000:BjyU/HMDaQLukk5ZC7nsQg==:7R8tngAWFQSQuHjHr04iVunx4TWHwNpvo0k+KX5tH4g=', 'STAFF'),
 (3, 'admin@reclaim.test',   'Demo', 'Admin',   '210000:BjyU/HMDaQLukk5ZC7nsQg==:7R8tngAWFQSQuHjHr04iVunx4TWHwNpvo0k+KX5tH4g=', 'ADMIN');

-- sample reports, dates are relative to today
INSERT INTO item_reports (item_id, reporter_id, report_type, item_name, category, description, location, date_lost_found) VALUES
 (1, 1, 'LOST',  'blue tumbler',          'Bottles',   'blue tumbler, lost near the cafeteria',                  'Cafeteria',               CURDATE() - INTERVAL 3 DAY),
 (2, 1, 'FOUND', 'Keys on a red lanyard', 'Keys',      'three keys on a red lanyard',                            'Stairs near the library', CURDATE() - INTERVAL 2 DAY),
 (3, 1, 'FOUND', 'Student ID',            'IDs',       'student ID card with a green lanyard',                   'Library turnstile',       CURDATE() - INTERVAL 1 DAY),
 (4, 1, 'LOST',  'Black folding umbrella','Umbrellas', 'black folding umbrella, lost during the rain on Monday', 'Guard house',            CURDATE());

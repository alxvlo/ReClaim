-- ReClaim schema (M2 + Smart Match columns for the Final). Run as root after setup-local.sql:
--   & "C:\Program Files\MySQL\MySQL Server 26.7\bin\mysql.exe" --commands -u root -p -D reclaim -e "source C:/Users/alxvlo/Documents/NetBeansProjects/ReClaim/db/schema.sql"
-- Source: DEVELOPMENT-GUIDE.md section 6, adapted for first/last name, academic term,
-- soft-delete reason and abuse flags (spec 2026-11-08-m2-final-design.md).
USE reclaim;

CREATE TABLE users (
  user_id        INT AUTO_INCREMENT PRIMARY KEY,
  email          VARCHAR(120) NOT NULL UNIQUE,
  first_name     VARCHAR(60)  NOT NULL,
  last_name      VARCHAR(60)  NOT NULL,
  password_hash  VARCHAR(255) NOT NULL,                 -- PBKDF2 string from util/Passwords
  role           ENUM('STUDENT','STAFF','ADMIN') NOT NULL DEFAULT 'STUDENT',
  is_active      BOOLEAN NOT NULL DEFAULT TRUE,         -- FALSE = suspended; users are never deleted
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
  academic_term    VARCHAR(30)  NOT NULL,               -- e.g. '2026-2027 Term 1'
  status           ENUM('OPEN','CLAIMED','RETURNED','REMOVED') NOT NULL DEFAULT 'OPEN',
  remove_reason    VARCHAR(255) NULL,                   -- required when status = REMOVED (soft delete)
  is_verified      BOOLEAN NOT NULL DEFAULT FALSE,      -- FOUND only: physically at the custody desk
  verified_by      INT NULL,
  verified_at      DATETIME NULL,
  is_flagged       BOOLEAN NOT NULL DEFAULT FALSE,      -- abuse flag
  flag_reason      VARCHAR(255) NULL,
  flagged_by       INT NULL,
  embedding        JSON NULL,                           -- Smart Match (Final)
  embedded_at      DATETIME NULL,
  embedding_model  VARCHAR(64) NULL,
  embedding_hash   CHAR(64) NULL,                       -- SHA-256 of canonical text; unchanged = no new API call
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
  explanation   VARCHAR(1000) NOT NULL,                 -- private ownership detail
  status        ENUM('PENDING','APPROVED','REJECTED') NOT NULL DEFAULT 'PENDING',
  decided_by    INT NULL,
  decided_at    DATETIME NULL,
  decision_note VARCHAR(255) NULL,
  created_at    DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at    DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  FOREIGN KEY (item_id)     REFERENCES item_reports(item_id),
  FOREIGN KEY (claimant_id) REFERENCES users(user_id),
  FOREIGN KEY (decided_by)  REFERENCES users(user_id),
  UNIQUE KEY uq_one_claim_per_user (item_id, claimant_id)  -- a cancelled claim is deleted, so re-claiming works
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
  actor_id     INT NULL,                                -- NULL = system
  action       VARCHAR(40) NOT NULL,
  entity_type  ENUM('USER','REPORT','CLAIM') NOT NULL,
  entity_id    INT NOT NULL,
  details      VARCHAR(500) NULL,
  created_at   DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  FOREIGN KEY (actor_id) REFERENCES users(user_id),
  INDEX idx_log_entity (entity_type, entity_id),
  INDEX idx_log_time (created_at)
);

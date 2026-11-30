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

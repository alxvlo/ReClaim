# ReClaim — Project Documentation & Flow

> **Current state, 2026-11-29:** Milestone 2 (MySQL, roles, claims, staff and admin pages), the Final (Smart Match and Smart Search), the UI pass (criteria U1 to U7) and the simplification pass (P1 to P4: no service layer, one AI client class, no evaluation run in the app). Acceptance criteria: `docs/superpowers/specs/2026-11-08-m2-final-design.md`. Setup: `README.md` (local) and `docs/demo-setup.md` (server and live demo). The Milestone 1 version of this file is in git history.

This document gives an overview of the website's structure, including a general description of each JSP, Servlet, Filter, Model, DAO and utility file, the test accounts, and the page-by-page flow of the site.

## 1. Project Overview

ReClaim is a campus lost & found web application for IT1311L (UA&P). Students report items they lost or found and search a shared board; they claim a found item by describing something only the owner would know. Staff check that a found item is physically at the custody desk, review claims next to the report, approve or reject them, and mark items returned. Administrators manage accounts and read every report, claim and the activity log, but never decide claims. Core flow: **report → search → claim → verify → resolve**, and every state change is logged.

The emerging-technology feature is **AI Smart Match**: when a report is filed or edited, a background worker compares it with open reports of the other kind (embeddings and cosine similarity, then a ranking model) and shows likely matches on the item page. **Smart Search** lets anyone describe an item in their own words and get the closest open reports. Both call a remote API (Gemini, OpenAI-compatible REST) through one rate governor; no AI model runs on our server, and no name, email or user id is ever sent.

The application is built with JSP, Servlets and Ant (NetBeans Web Application). It runs on Apache Tomcat 9 (Servlet 4.0, `javax.servlet`) with MySQL 8 and follows MVC the way the course samples and RateMyProfessor do: JSPs are the view, servlets are the controllers and check the business rules, and DAOs hold the SQL. JSPs use JSTL 1.2 and EL only, with no scriptlets. Styling is Bootstrap 5 (CDN) plus a navy and gold theme in `css/reclaim.css`.

```
Browser → AuthFilter → Servlet → DAO → MySQL
                          │
                          └→ JSP (the page you see)

Smart Match:  report saved → background worker (SmartMatchService) → GeminiClient → Gemini (remote) → suggestions saved
```

## 2. Test Accounts

Loaded by `db/seed.sql`, all with the password `password123`:

| Email | Role | Can do |
| :---- | :---- | :---- |
| `student@reclaim.test` | Student | File, edit and remove own reports; search; claim found items; Smart Search |
| `staff@reclaim.test` | Staff | Everything a student can except claim; verify items at the desk; claims queue; approve or reject; mark returned; clear flags; re-run Smart Match |
| `admin@reclaim.test` | Admin | Accounts (create, edit, suspend); read-only reports, claims and activity log; Smart Match status. Cannot file reports or decide claims |

Anyone can register at `/register` with a well-formed email, a first and last name, and a password of at least 8 characters; every self-registered account is a Student. Staff and Admin accounts are created by an admin. Optional demo data: `db/seed-demo.sql` adds the 120 Smart Match sample reports.

Application URL once deployed: `http://localhost:8080/ReClaim/`

## 3. JSP Pages

All views except `index.jsp` sit under `WEB-INF/pages/`, so a browser cannot request them directly; they are reachable only through a servlet forward. User-entered text and AI text always go through `<c:out>`.

| File | Description |
| :---- | :---- |
| `index.jsp` | Entry point. Redirects to the board (`/app/board`), which sends logged-out visitors on to the login page. |
| `login.jsp` | Email and password form. Shows "Invalid email or password." on failure, or a suspension message once the password was right. |
| `register.jsp` | Account creation form: email, first name, last name, password, confirm password. Re-displays what was typed together with the errors. |
| `board.jsp` | The lost & found board. A "describe it" box that opens Smart Search, keyword search, filters (lost/found, category, academic term, status) and 10 cards per page. Each card is drawn as an accession tag: LOST or FOUND in words, "No. 0123", a two-letter category mark and a dashed red (lost) or solid navy (found) edge. An empty search offers "Ask Smart Search" and a pre-filled report instead of a dead end. |
| `search.jsp` | Smart Search: "I lost / I found something", what it looks like, where, when. Lists the 10 closest open reports of the other kind with a % match, or keyword matches under a note when the AI is unavailable. Offers "File it as a report" with the form pre-filled (not to admins). |
| `report_form.jsp` | File or edit a report: lost or found, item name, category, description, optional location, date, academic term (filled in from the date when left blank). |
| `item.jsp` | One report: badges, description, date, location, term, "Reported by" (short name for students, full name for staff and admin). Shows the removal reason or flag when there is one, a "What happens next" card on the first view after filing, the custody rail for found items, the Smart Match panel, and the remove and report-abuse forms. |
| `match_panel.jsp` | "Possible matches": each suggestion with its type, category, AI confidence (or text similarity when the ranking call failed) and the AI's reason. Shown only to the report's owner, staff and admin. Also served alone at `/app/matches`. |
| `my_reports.jsp` | The signed-in user's own reports, paged and sortable. |
| `claim_form.jsp` | Submit or edit a claim: "How do you know this is yours?" (at least 20 characters, private to the claimant and staff). |
| `my_claims.jsp` | The student's claims with status and staff note; edit or cancel while pending. An approved claim shows "Where to go" (the custody desk) until the item is returned. |
| `staff_reports.jsp` | All reports for staff (and read-only for admin at `/admin/reports`), including removed ones; filter by text, type, status and flagged only. |
| `claims_queue.jsp` | Staff claims queue, pending by default, filterable by status. |
| `claim_review.jsp` | The claim next to the report it is for, with Approve and Reject and a note to the claimant. |
| `admin_accounts.jsp` | Accounts list with filters; Suspend or Reactivate per account. |
| `account_form.jsp` | Create or edit an account: email, names, role, temporary password. |
| `admin_claims.jsp` | Every claim, read-only ("Administrators can see every claim but cannot approve or reject one."). |
| `admin_logs.jsp` | Activity log, filterable by text, action and entity type. |
| `admin_smartmatch.jsp` | Smart Match status, read-only: on or off, models, calls today against the daily cap, cool-down, queue high-water mark, finished, failed and dropped jobs. Never the key. |
| `error.jsp` | One friendly page for 403, 404, 500 and 503 (database unreachable). |
| `includes/header.jsp` | Shared head and navigation bar. Links depend on the role; the current tab is marked; below the `lg` width the links fold behind a menu button. Shows "Signed in as *name* *role*", Log out, the one-time toast and the error list. |
| `includes/footer.jsp` | Closes the page and loads the Bootstrap script that shows the toast. |
| `includes/pager.jsp` | The pager under every table and the board. |
| `includes/custody_rail.jsp` | For a found item: four steps (Reported, At the desk, Claimed, Returned) with the current one marked, each action on the step it completes (staff verify, student "Claim this item", staff "Mark as returned"), and "Where to go" until the item is returned. |

## 4. Servlets

All servlets use `@WebServlet`. Several URLs share one servlet and switch on the servlet path. As in RateMyProfessor, a servlet calls the DAOs itself; there is no service layer in between. A servlet that changes data writes its transaction out the way the course's bobbit `PostThread` does: `c = Db.connect()`, `c.setAutoCommit(false)`, the change and its `activity_logs` row, `c.commit()`; in `catch`, `Db.rollback(c)`; in `finally`, `Db.close(c)`. So a change and its log row are saved together or not at all. A broken rule throws a `RuleException`: the servlet rolls back and shows its message. A database error (`SQLException`) also rolls back and is passed on as a `ServletException`, which `AuthFilter` turns into the 503 page. Reads use try-with-resources (`try (Connection c = Db.connect()) { ... }`), which closes the connection by itself.

| File | URL | Description and rules |
| :---- | :---- | :---- |
| `LoginServlet.java` | `/login` | GET shows the form (or sends a signed-in user to the board). POST checks the password hash, refuses a suspended account (said only once the password was right), changes the session id (against session fixation) and stores the `SessionUser`. Unknown email and wrong password get the same message. |
| `RegisterServlet.java` | `/register` | GET shows the form. POST validates it, refuses a taken email, creates a Student account (sign-ups are always students), logs the user in and opens the board with a welcome message. |
| `LogoutServlet.java` | `/logout` | POST only. Ends the session and returns to the login page. |
| `BoardServlet.java` | `/app/board` | Reads the search text and filters, asks for one page of reports (never REMOVED ones) and forwards to `board.jsp`. |
| `SearchServlet.java` | `/app/search` | Smart Search. One embedding call per new description (repeats are cached); falls back to keyword matches when the AI is off, failing, refused or saving its daily budget. |
| `ItemViewServlet.java` | `/app/items/view?id=` | Loads one report (404 if missing, or removed and the viewer is a student) and decides which buttons apply: edit, remove, flag, verify, claim, return, find matches again. Each POST handler checks the same rules again. |
| `ReportFormServlet.java` | `/app/reports/new`, `/app/reports/edit?id=` | File a report, or edit your own while it is OPEN (the rule is in the `UPDATE`'s `WHERE`; the type cannot change). Admins get 403. The same user cannot file the same report twice. `new` accepts `type`, `description`, `location` and `dateLostFound` to pre-fill the form (used by Smart Search and the empty board). After saving, Smart Match is queued. |
| `ReportActionServlet.java` | `/app/reports/mine`, `/app/reports/delete`, `/app/reports/flag` | My Reports; remove a report with a reason of 5 to 255 characters (soft delete: the owner while OPEN, or staff and admin); flag a report as abusive. |
| `ClaimServlet.java` | `/app/claims/new`, `/edit`, `/cancel`, `/mine` | The student's side of claims (staff and admin get 403). Submit: not your own report, found items only, item still OPEN (the item row is locked while checking), one claim per user per item. Edit or cancel your own claim while PENDING. |
| `MatchesServlet.java` | `/app/matches?itemId=` | The match panel as an HTML fragment, for the owner, staff and admin only. |
| `StaffServlet.java` | `/staff/reports`, `/staff/reports/verify`, `/status`, `/unflag`, `/rematch`, `/staff/claims`, `/staff/claims/review`, `/staff/claims/decide`, and `/admin/reports` | Staff work: report list, verify or unverify (found items only), mark returned (claimed items only), clear a flag, "Find matches again", claims queue, side-by-side review, approve or reject. Approving needs the item verified at the desk; it locks the item row and then the claim row (so two staff deciding at once queue instead of deadlocking), marks the item CLAIMED and rejects the other pending claims, all in one transaction. `/admin/reports` is the same list, read-only. |
| `AdminServlet.java` | `/admin/accounts`, `/new`, `/edit`, `/toggle`, `/admin/claims`, `/admin/logs` | Accounts (create, edit, suspend or reactivate; an admin cannot change their own role or suspend themselves; users are never deleted), read-only claims list, activity log. |
| `SmartMatchAdminServlet.java` | `/admin/smartmatch` | Smart Match status page, read-only (a POST is 405). |

Every POST ends in a redirect (Post/Redirect/Get), so refreshing a page never resubmits a form; a form with errors is re-rendered instead.

## 5. Filters

`AuthFilter.java` — the only filter, mapped to `/*`. In order, it:

1. sets UTF-8 on the request;
2. checks the CSRF token (`_csrf`) on every POST; a missing or wrong token is a 403;
3. for `/app/*`, `/staff/*` and `/admin/*`, sends a visitor without a session user to `/login`;
4. re-reads the user's role and suspension state from MySQL on every request, so a role change or a suspension takes effect on the next click;
5. allows `/staff/*` to STAFF only and `/admin/*` to ADMIN only, else 403;
6. turns a database failure anywhere below it (an `SQLException`, on its own or inside a `ServletException`) into the 503 page.

## 6. Background job: `service/SmartMatchService.java`

The one class left in `service`. Smart Match runs as a background job: one worker thread and a queue of 50, so saving a report never waits for the AI (a full queue drops the job; staff can press "Find matches again"). Filing or editing a report only enqueues it. It also runs Smart Search and the match panel rule (owner, staff and admin only), and reads `<tomcat>\conf\smartmatch.properties` (re-read when it changes). Without a usable key it reports itself off and nothing else changes.

## 7. Models

| File | Description |
| :---- | :---- |
| `User.java` | An account: id, email, first and last name, PBKDF2 password hash, role, active flag. |
| `SessionUser.java` | What the session keeps: id, name, short name ("Demo S."), role. Never the password hash. |
| `ItemReport.java` | A report: type, item name, category, description, location, date, academic term, status (OPEN, CLAIMED, RETURNED, REMOVED), removal reason, verification, flag, and the reporter's short and full name. |
| `Claim.java` | A claim: item, claimant, explanation, status (PENDING, APPROVED, REJECTED), decision note, who decided, the item's status. |
| `LogEntry.java` | One activity-log row as displayed: actor name, action, entity, details, time. |
| `ReportType.java` | Enum `LOST`, `FOUND`. |
| `RegisterForm.java` | The registration as typed, and its rules (valid email up to 120 characters, names required and at most 60, password at least 8 and matching the confirmation). |
| `ReportForm.java` | The report as typed, and its rules (type chosen, item name up to 100, category from the fixed list of 14, description up to 1000, location up to 150, date given and not in the future, term from the list or derived from the date). |
| `ClaimForm.java` | The claim explanation as typed (20 to 1000 characters). |

Validation lives in the form models, not in the servlets. A servlet builds the form, calls `validate()`, and either re-renders the page with the errors or saves.

## 8. Data Access (DAO)

DAOs are stateless; every method takes the caller's `Connection`, so it runs inside the servlet's transaction. All SQL uses prepared statements, and sort columns come from a whitelist.

| File | Description |
| :---- | :---- |
| `UserDAO.java` | Insert, find by email (case-insensitive) or id, update, suspend or reactivate, paged search. |
| `ItemReportDAO.java` | Insert, find (and lock with `FOR UPDATE`), owner-only update (the rule is in the `WHERE`), duplicate check, soft remove, verify, status, flag, and the paged board search (MySQL FULLTEXT, falling back to `LIKE` for words under 3 characters). |
| `ClaimDAO.java` | Insert, find (and lock), edit and delete own pending claim, decide, list the other pending claims on an item, paged search. A cancelled claim is deleted; approved and rejected ones are kept. |
| `ActivityLogDAO.java` | Insert a log row on the caller's connection; paged search for the admin log. |
| `MatchDAO.java` | Smart Match storage: reads reports as item attributes only (no user id, name or email is selected), stores embeddings with their model and text hash, loads candidates, upserts suggestions for both reports of a pair, reads the panel. |
| `Sql.java` | Small JDBC helpers shared by the DAOs. |

## 9. Utilities and Smart Match package

| File | Description |
| :---- | :---- |
| `util/Db.java` | `connect()` gets a connection from the Tomcat JNDI pool `jdbc/reclaim` (a missing pool is reported as an `SQLException`, like a database that is down); `rollback(c)` and `close(c)` are the null-safe calls a servlet makes in `catch` and `finally`. |
| `util/Passwords.java` | PBKDF2-HMAC-SHA256 with a random salt, stored as `iterations:salt:hash` (JDK only). |
| `util/TableParams.java`, `util/Page.java` | Page, sort and direction from the query string (sort keys through a whitelist), and one page of rows for the pager. |
| `util/Web.java` | Request helpers: trimmed parameters, ids, the session user, the report as this user may see it, flash messages, redirects. |
| `util/RuleException.java` | A broken business rule. Its message is shown to the user, and the servlet rolls the transaction back. |
| `smartmatch/` | The AI pipeline, with no servlet or database imports. `GeminiClient` is the one class that talks to the AI (like RateMyProfessor's single AI client): embeddings and the ranking call, over Gemini's OpenAI-compatible REST API. `AiGovernor` sits in front of every call: spacing, daily cap, cool-down after a 429 or 503. `MatchService` shortlists by cosine similarity, asks the ranking model and throws away anything the model invented. `Report` is the PII boundary (item attributes only). `LiveEval` measures the pipeline on `pairs.json` and `distractors.json` (120 sample reports) from the command line. `FakeAiServer` and the `*SelfTest` classes are test infrastructure. |

## 10. Storage

- **MySQL** (`db/schema.sql`): `users`, `item_reports`, `claims`, `match_suggestions`, `activity_logs`. Reached through the Tomcat pool `jdbc/reclaim`, which is defined in Tomcat's own `conf\context.xml` (by `scripts/configure-tomcat.ps1`), so neither the repo nor the WAR holds the database password.
- **Nothing is deleted.** Users are suspended; reports are removed with a reason (status REMOVED) and stay visible to staff and admin. Only a cancelled pending claim is deleted, and its log row remains.
- **Session.** Only the `SessionUser`, the CSRF token and one-shot flash messages. Cookie-only tracking, 30-minute timeout. Nothing is stored in the `ServletContext`.
- **Smart Match config.** `<tomcat>\conf\smartmatch.properties` (`baseUrl`, `apiKey`, the two models, `call.delay.ms`, `daily.cap`), outside the repo and the WAR; the template is `smartmatch.properties.example`. The governor's call counts are kept in memory.
- **Custody desk text.** The `reclaim.desk` context-param in `web.xml` (currently "Custody desk, ACB 1.5 · Monday to Friday, 8:00 am to 4:30 pm"). An empty value hides every "Where to go" line.

## 11. Website Flow

1. The user opens the site (`index.jsp`), which redirects to `/app/board`. Not logged in, so `AuthFilter` redirects to the login page.
2. A new user registers (`register.jsp` → `RegisterServlet`) and lands on the board, logged in as a Student. An existing user logs in (`login.jsp` → `LoginServlet`).
3. On the board the user searches by keyword and filters, or types a description into the Smart Search box. Smart Search (`SearchServlet` → `search.jsp`) lists the closest open reports of the other kind; if nothing fits, "File it as a report" opens the form pre-filled.
4. The user files a report (`report_form.jsp` → `ReportFormServlet`). It is saved, logged and queued for Smart Match, and the item page opens with a "What happens next" card: bring a found item to the custody desk, watch for matches, follow it under My reports.
5. In the background, Smart Match embeds the report, shortlists the closest open reports of the other kind and asks the ranking model to rank them and give a reason. Suggestions appear in "Possible matches" on the item pages of both reports, for their owners, staff and admin.
6. A staff member brings a found item to the desk and, on its item page, presses "Item is at the desk: verify". The custody rail moves to "At the desk".
7. The owner opens the found item and presses "Claim this item" (`claim_form.jsp` → `ClaimServlet`), explaining something only the owner would know. They can edit or cancel it under My claims while it is pending.
8. Staff open the claims queue (`claims_queue.jsp`), review the claim next to the report (`claim_review.jsp`) and approve or reject it with a note. Approval marks the item CLAIMED and rejects any other pending claims, in one transaction. The student's My claims shows the decision and "Where to go".
9. When the owner collects the item, staff press "Mark as returned"; the rail reaches "Returned".
10. Anyone can report an abusive report (flag); staff clear the flag or remove the report with a reason. An owner can remove their own open report.
11. Admins manage accounts, read reports, claims and the activity log, and check Smart Match on `/admin/smartmatch`.
12. The user logs out with the navigation bar button (a POST to `LogoutServlet`).

Throughout: every request passes `AuthFilter`; every form carries the CSRF token; every state change writes an activity-log row in the same transaction.

## 12. Build and Run

Requirements: JDK 17 or newer (21 recommended), Apache Tomcat 9, MySQL 8 or newer, Apache NetBeans (Ant web application).

- **Database (once):** as MySQL root, run `db/setup-local.sql`, `db/schema.sql`, `db/seed.sql` (details in `README.md`).
- **Tomcat (once):** `pwsh scripts\configure-tomcat.ps1` installs the MySQL driver and the `jdbc/reclaim` pool.
- **Smart Match (optional):** copy `smartmatch.properties.example` to `<tomcat>\conf\smartmatch.properties` and put the key in `apiKey`. Without it, everything except Smart Match works.
- **OpenShift (bonus):** `Dockerfile` builds the site from source on Tomcat 9; `openshift/context.xml` defines the `jdbc/reclaim` pool from the `DB_*` environment variables, and `openshift/setenv.sh` checks that they are set and lets Tomcat read them (the password never goes on the Java command line, where Tomcat would log it). None of it is used when running locally. Steps: `docs/openshift-setup.md`.
- **NetBeans:** right-click → Run. The app opens at `http://localhost:8080/ReClaim/`.
- **Command line:** `ant clean dist` builds `dist\ReClaim.war`; copy it to `<tomcat>\webapps\`.
- **Check:** with the app and MySQL running, `pwsh scripts\smoke-m2.ps1` runs the acceptance checks (`-FilesOnly` for the source-tree checks alone). `pwsh scripts\selftest-smartmatch.ps1` tests the Smart Match pipeline against a fake AI server, with no Tomcat or MySQL.

# ReClaim — Project Documentation & Flow

> **Current state, 2026-12-01:** Milestone 2 (MySQL, roles, claims, staff and admin pages), the Final (Smart Match and Smart Search), the UI pass (criteria U1 to U7), the simplification pass (P1 to P4: no service layer, one AI client class, no evaluation run in the app) and the fixes after the instructor's Milestone 2 feedback (R1 to R6: the WAR carries its own database pool, dates in Manila time, a board of open items only, no academic term, several claims on one item explained, no lost and found work for admins). Acceptance criteria: `docs/superpowers/specs/2026-11-08-m2-final-design.md` and `docs/superpowers/specs/2026-11-30-prof-feedback-fixes.md`. Setup: `README.md` (local), `docs/demo-setup.md` (server and live demo) and `docs/openshift-setup.md` (OpenShift, bonus). The Milestone 1 version of this file is in git history.

This document gives an overview of the website's structure, including a general description of each JSP, Servlet, Filter, Model, DAO and utility file, the test accounts, and the page-by-page flow of the site.

## 1. Project Overview

ReClaim is a campus lost & found web application for IT1311L (UA&P). Students report items they lost or found and search a shared board; they claim a found item by describing something only the owner would know. Staff check that a found item is physically at the custody desk, review claims next to the report, approve or reject them, and mark items returned. Administrators manage accounts, read the activity log and check the Smart Match status page; they do no lost and found work. Core flow: **report → search → claim → verify → resolve**, and every state change is logged.

The emerging-technology feature is **AI Smart Match**: when a report is filed or edited, a background worker compares it with open reports of the other kind (embeddings and cosine similarity, then a ranking model) and shows likely matches on the item page. **Smart Search** lets a student or staff member describe an item in their own words and get the closest open reports. Both call a remote API (Gemini, OpenAI-compatible REST) through one rate governor; no AI model runs on our server, and no name, email or user id is ever sent.

The application is built with JSP, Servlets and Ant (NetBeans Web Application). It runs on Apache Tomcat 9 (Servlet 4.0, `javax.servlet`) with MySQL 8 and follows MVC the way the course samples and RateMyProfessor do: JSPs are the view, servlets are the controllers and check the business rules, and DAOs hold the SQL. JSPs use JSTL 1.2 and EL only, with no scriptlets. Styling is Bootstrap 5 (CDN) plus a navy and gold theme in `css/reclaim.css`.

```
Browser → AuthFilter → Servlet → DAO → MySQL
                          │
                          └→ JSP (the page you see)

Smart Match:  report saved → background worker (SmartMatchService) → GeminiClient → Gemini (remote) → suggestions saved
```

## 2. Test Accounts

Loaded by `db/install.sql`, all with the password `password123`:

| Email | Role | Can do |
| :---- | :---- | :---- |
| `student@reclaim.test` | Student | File, edit and remove own reports; search; claim found items; flag; Smart Search |
| `staff@reclaim.test` | Staff | Everything a student can except claim; verify items at the desk; claims queue; approve or reject; mark returned; remove any report; clear flags; re-run Smart Match |
| `admin@reclaim.test` | Admin | Accounts (create, edit, suspend); activity log; Smart Match status. Nothing under `/app/`: no board, search, reports or claims (403) |

Anyone can register at `/register` with a well-formed email, a first and last name, and a password of at least 8 characters; every self-registered account is a Student. Staff and Admin accounts are created by an admin. Optional demo data: `db/seed-demo.sql` adds the 120 Smart Match sample reports.

Application URL once deployed: `http://localhost:8080/ReClaim/`

## 3. JSP Pages

All views except `index.jsp` sit under `WEB-INF/pages/`, so a browser cannot request them directly; they are reachable only through a servlet forward. User-entered text and AI text always go through `<c:out>`.

| File | Description |
| :---- | :---- |
| `index.jsp` | Entry point. Redirects to the signed-in user's home page (`SessionUser.getHome`: the board for students and staff, Accounts for an admin). A visitor who is not logged in goes to the board, which sends them on to the login page. |
| `login.jsp` | Email and password form. Shows "Invalid email or password." on failure, or a suspension message once the password was right. |
| `register.jsp` | Account creation form: email, first name, last name, password, confirm password. Re-displays what was typed together with the errors. |
| `board.jsp` | The lost & found board, which lists OPEN reports only (claimed, returned and removed items are not on it, and there is no status filter). A "describe it" box that opens Smart Search, keyword search, filters (lost/found, category) and 10 cards per page. Each card is drawn as an accession tag: LOST or FOUND in words, "No. 0123", a two-letter category mark and a dashed red (lost) or solid navy (found) edge. An empty search offers "Ask Smart Search" and a pre-filled report instead of a dead end. |
| `search.jsp` | Smart Search: "I lost / I found something", what it looks like, where, when. Lists the 10 closest open reports of the other kind with a % match, or keyword matches under a note when the AI is unavailable. Offers "File it as a report" with the form pre-filled. |
| `report_form.jsp` | File or edit a report: lost or found, item name, category, description, optional location, date (the default and the latest allowed are today in Manila). |
| `item.jsp` | One report: badges, description, date, location, "Reported by" (short name for students, full name for staff). Shows the removal reason or flag when there is one, a "What happens next" card on the first view after filing, the custody rail for found items, the Smart Match panel, and the remove and report-abuse forms. |
| `match_panel.jsp` | "Possible matches": each suggestion with its type, category, AI confidence (or text similarity when the ranking call failed) and the AI's reason. Shown only to the report's owner and staff. Also served alone at `/app/matches`. |
| `my_reports.jsp` | The signed-in user's own reports, paged and sortable. |
| `claim_form.jsp` | Submit or edit a claim: "How do you know this is yours?" (at least 20 characters, private to the claimant and staff). |
| `my_claims.jsp` | The student's claims with status and staff note; edit or cancel while pending. An approved claim shows "Where to go" (the custody desk) until the item is returned. |
| `staff_reports.jsp` | All reports for staff, whatever their status and including removed ones; filter by text, type, status and flagged only. |
| `claims_queue.jsp` | Staff claims queue, pending by default, filterable by status. |
| `claim_review.jsp` | The claim next to the report it is for. When the item has other claims, a table under them lists each (claimant, time, status, their explanation, a link to its own review page). Approve and Reject with a note to the claimant; next to them, "Approving this claim rejects N other pending claims." when there are any. |
| `admin_accounts.jsp` | Accounts list with filters; Suspend or Reactivate per account. |
| `account_form.jsp` | Create or edit an account: email, names, role, temporary password. |
| `admin_logs.jsp` | Activity log, filterable by text, action and entity type. Reports and claims appear as text (for example "REPORT #12" and the item's name), not as links, because an admin cannot open those pages. |
| `admin_smartmatch.jsp` | Smart Match status, read-only: on or off, models, calls today against the daily cap, cool-down, queue high-water mark, finished, failed and dropped jobs. Never the key. |
| `error.jsp` | One friendly page for 403, 404, 500 and 503 (database unreachable). Its button goes back to the board, or to Accounts for an admin. |
| `includes/header.jsp` | Shared head and navigation bar. Links depend on the role (students and staff: Board, Smart Search, Report an item, My reports, then My claims or Reports and Claims queue; an admin: Accounts, Activity log and Smart Match only, and the brand link goes to Accounts); the current tab is marked; below the `lg` width the links fold behind a menu button. Shows "Signed in as *name* *role*", Log out, the one-time toast and the error list. |
| `includes/footer.jsp` | Closes the page and loads the Bootstrap script that shows the toast. |
| `includes/pager.jsp` | The pager under every table and the board. |
| `includes/custody_rail.jsp` | For a found item: four steps (Reported, At the desk, Claimed, Returned) with the current one marked, each action on the step it completes (staff verify, student "Claim this item", staff "Mark as returned"), and "Where to go" until the item is returned. |

## 4. Servlets

All servlets use `@WebServlet`. Several URLs share one servlet and switch on the servlet path. As in RateMyProfessor, a servlet calls the DAOs itself; there is no service layer in between. A servlet that changes data writes its transaction out the way the course's bobbit `PostThread` does: `c = Db.connect()`, `c.setAutoCommit(false)`, the change and its `activity_logs` row, `c.commit()`; in `catch`, `Db.rollback(c)`; in `finally`, `Db.close(c)`. So a change and its log row are saved together or not at all. A broken rule throws a `RuleException`: the servlet rolls back and shows its message. A database error (`SQLException`) also rolls back and is passed on as a `ServletException`, which `AuthFilter` turns into the 503 page. Reads use try-with-resources (`try (Connection c = Db.connect()) { ... }`), which closes the connection by itself.

| File | URL | Description and rules |
| :---- | :---- | :---- |
| `LoginServlet.java` | `/login` | GET shows the form (or sends a signed-in user to their home page). POST checks the password hash, refuses a suspended account (said only once the password was right), changes the session id (against session fixation), stores the `SessionUser` and sends the user to `SessionUser.getHome()`: the board, or Accounts for an admin. Unknown email and wrong password get the same message. |
| `RegisterServlet.java` | `/register` | GET shows the form. POST validates it, refuses a taken email, creates a Student account (sign-ups are always students), logs the user in and opens the board with a welcome message. |
| `LogoutServlet.java` | `/logout` | POST only. Ends the session and returns to the login page. |
| `BoardServlet.java` | `/app/board` | Reads the search text and the lost/found and category filters, asks for one page of OPEN reports only (a `status` parameter is ignored) and forwards to `board.jsp`. |
| `SearchServlet.java` | `/app/search` | Smart Search, for students and staff. One embedding call per new description (repeats are cached); falls back to keyword matches when the AI is off, failing, refused or saving its daily budget. |
| `ItemViewServlet.java` | `/app/items/view?id=` | Loads one report (404 if missing, or removed and the viewer is a student) and decides which buttons apply: edit, remove, flag, verify, claim, return, find matches again. Each POST handler checks the same rules again. |
| `ReportFormServlet.java` | `/app/reports/new`, `/app/reports/edit?id=` | File a report, or edit your own while it is OPEN (the rule is in the `UPDATE`'s `WHERE`; the type cannot change). The same user cannot file the same report twice. The date must not be after today in Manila (`ManilaTime`), and the form's default date and latest allowed date are that day too. `new` accepts `type`, `description`, `location` and `dateLostFound` to pre-fill the form (used by Smart Search and the empty board). After saving, Smart Match is queued. |
| `ReportActionServlet.java` | `/app/reports/mine`, `/app/reports/delete`, `/app/reports/flag` | My Reports; remove a report with a reason of 5 to 255 characters (soft delete: the owner while OPEN, or staff); flag a report as abusive. |
| `ClaimServlet.java` | `/app/claims/new`, `/edit`, `/cancel`, `/mine` | The student's side of claims (staff get 403). Submit: not your own report, found items only, item still OPEN (the item row is locked while checking), one claim per user per item; other students may claim the same item. Edit or cancel your own claim while PENDING. |
| `MatchesServlet.java` | `/app/matches?itemId=` | The match panel as an HTML fragment, for the owner and staff only. |
| `StaffServlet.java` | `/staff/reports`, `/staff/reports/verify`, `/status`, `/unflag`, `/rematch`, `/staff/claims`, `/staff/claims/review`, `/staff/claims/decide` | Staff work: report list, verify or unverify (found items only), mark returned (claimed items only), clear a flag, "Find matches again", claims queue, review of one claim (with the item's other claims and how many pending ones approval would reject), approve or reject. Approving needs the item verified at the desk; it locks the item row and then the claim row (so two staff deciding at once queue instead of deadlocking), marks the item CLAIMED and rejects the other pending claims ("Another claim was approved."), all in one transaction. |
| `AdminServlet.java` | `/admin/accounts`, `/new`, `/edit`, `/toggle`, `/admin/logs` | Accounts (create, edit, suspend or reactivate; an admin cannot change their own role or suspend themselves; users are never deleted) and the activity log. There are no report or claim pages for admins. |
| `SmartMatchAdminServlet.java` | `/admin/smartmatch` | Smart Match status page, read-only (a POST is 405). |

Every POST ends in a redirect (Post/Redirect/Get), so refreshing a page never resubmits a form; a form with errors is re-rendered instead.

## 5. Filters

`AuthFilter.java` — the only filter, mapped to `/*`. In order, it:

1. sets UTF-8 on the request;
2. checks the CSRF token (`_csrf`) on every POST; a missing or wrong token is a 403;
3. for `/app/*`, `/staff/*` and `/admin/*`, sends a visitor without a session user to `/login`;
4. re-reads the user's role and suspension state from MySQL on every request, so a role change or a suspension takes effect on the next click;
5. allows `/staff/*` to STAFF only and `/admin/*` to ADMIN only, and keeps an ADMIN out of `/app/*` (admins do no lost and found work), else 403;
6. turns a database failure anywhere below it (an `SQLException`, on its own or inside a `ServletException`) into the 503 page, and writes the cause (the exception and the URL it happened on) to Tomcat's log first.

## 6. Background job: `service/SmartMatchService.java`

The one class left in `service`. Smart Match runs as a background job: one worker thread and a queue of 50, so saving a report never waits for the AI (a full queue drops the job; staff can press "Find matches again"). Filing or editing a report only enqueues it. It also runs Smart Search and the match panel rule (owner and staff only), and reads `<tomcat>\conf\smartmatch.properties` (re-read when it changes). Without a usable key it reports itself off and nothing else changes.

## 7. Models

| File | Description |
| :---- | :---- |
| `User.java` | An account: id, email, first and last name, PBKDF2 password hash, role, active flag. |
| `SessionUser.java` | What the session keeps: id, name, short name ("Demo S."), role. Never the password hash. `getHome()` is the first page after login and the target of `/` and the brand link: `/admin/accounts` for an admin, `/app/board` for everyone else. |
| `ItemReport.java` | A report: type, item name, category, description, location, date, status (OPEN, CLAIMED, RETURNED, REMOVED), removal reason, verification, flag, and the reporter's short and full name. |
| `Claim.java` | A claim: item, claimant, explanation, status (PENDING, APPROVED, REJECTED), decision note, who decided, the item's status. |
| `LogEntry.java` | One activity-log row as displayed: actor name, action, entity, details, time. |
| `ReportType.java` | Enum `LOST`, `FOUND`. |
| `RegisterForm.java` | The registration as typed, and its rules (valid email up to 120 characters, names required and at most 60, password at least 8 and matching the confirmation). |
| `ReportForm.java` | The report as typed, and its rules (type chosen, item name up to 100, category from the fixed list of 14, description up to 1000, location up to 150, date given and not after today in Manila). |
| `ClaimForm.java` | The claim explanation as typed (20 to 1000 characters). |

Validation lives in the form models, not in the servlets. A servlet builds the form, calls `validate()`, and either re-renders the page with the errors or saves.

## 8. Data Access (DAO)

DAOs are stateless; every method takes the caller's `Connection`, so it runs inside the servlet's transaction. All SQL uses prepared statements, and sort columns come from a whitelist.

| File | Description |
| :---- | :---- |
| `UserDAO.java` | Insert, find by email (case-insensitive) or id, update, suspend or reactivate, paged search. |
| `ItemReportDAO.java` | Insert, find (and lock with `FOR UPDATE`), owner-only update (the rule is in the `WHERE`), duplicate check, soft remove, verify, status, flag, and the paged board search (MySQL FULLTEXT, falling back to `LIKE` for words under 3 characters). |
| `ClaimDAO.java` | Insert, find (and lock), edit and delete own pending claim, decide, list the other claims on an item (`others`, for the review page) and the other pending ones (`pendingIds`, for approval), paged search. A cancelled claim is deleted; approved and rejected ones are kept. |
| `ActivityLogDAO.java` | Insert a log row on the caller's connection; paged search for the admin log. |
| `MatchDAO.java` | Smart Match storage: reads reports as item attributes only (no user id, name or email is selected), stores embeddings with their model and text hash, loads candidates, upserts suggestions for both reports of a pair, reads the panel. |
| `Sql.java` | Small JDBC helpers shared by the DAOs. |

## 9. Utilities and Smart Match package

| File | Description |
| :---- | :---- |
| `util/Db.java` | `connect()` gets a connection from the JNDI pool `jdbc/reclaim` (a missing pool is reported as an `SQLException`, like a database that is down); `rollback(c)` and `close(c)` are the null-safe calls a servlet makes in `catch` and `finally`. |
| `util/ManilaTime.java` | `today()` is today's date in `Asia/Manila` (UTC+8), whatever zone the server or its JVM is set to. The report form's date rule and its default and latest date, and Smart Search's date field, use it; nothing outside `smartmatch/` calls `LocalDate.now()` without a zone. |
| `util/Passwords.java` | PBKDF2-HMAC-SHA256 with a random salt, stored as `iterations:salt:hash` (JDK only). |
| `util/TableParams.java`, `util/Page.java` | Page, sort and direction from the query string (sort keys through a whitelist), and one page of rows for the pager. |
| `util/Web.java` | Request helpers: trimmed parameters, ids, the session user, the report as this user may see it, flash messages, redirects. |
| `util/RuleException.java` | A broken business rule. Its message is shown to the user, and the servlet rolls the transaction back. |
| `smartmatch/` | The AI pipeline, with no servlet or database imports. `GeminiClient` is the one class that talks to the AI (like RateMyProfessor's single AI client): embeddings and the ranking call, over Gemini's OpenAI-compatible REST API. `AiGovernor` sits in front of every call: spacing, daily cap, cool-down after a 429 or 503. `MatchService` shortlists by cosine similarity, asks the ranking model and throws away anything the model invented. `Report` is the PII boundary (item attributes only). `LiveEval` measures the pipeline on `pairs.json` and `distractors.json` (120 sample reports) from the command line. `FakeAiServer` and the `*SelfTest` classes are test infrastructure. |

## 10. Storage

- **MySQL** (`db/schema.sql`): `users`, `item_reports`, `claims`, `match_suggestions`, `activity_logs`. `db/install.sql` is the one file to import: it makes the `reclaim` database, a `reclaim_app` login that can use only that database (read and write rows, no table changes), the tables (`schema.sql` word for word) and the three demo accounts (`seed.sql` word for word). A database made before 2026-11-30 runs `db/migrate-2026-11-30.sql` once instead; it drops the old academic term column.
- **The pool is inside the WAR.** `web/META-INF/context.xml` defines `jdbc/reclaim` (login `reclaim_app`, `localhost:3306`, MySQL's session zone set to +08:00), `web.xml` declares it with a `<resource-ref>`, and the MySQL driver is in `web/WEB-INF/lib`. So Tomcat needs nothing set up, and MySQL must be on the same machine. The password is in `context.xml` and `install.sql` (the same value) and is committed on purpose, with the owner's approval of 2026-11-30. The Smart Match API key is not: it stays in `smartmatch.properties`. On OpenShift the pool comes from `DB_*` environment variables instead (section 15).
- **Nothing is deleted.** Users are suspended; reports are removed with a reason (status REMOVED) and stay visible to staff. Only a cancelled pending claim is deleted, and its log row remains.
- **Session.** Only the `SessionUser`, the CSRF token and one-shot flash messages. Cookie-only tracking, 30-minute timeout. Nothing is stored in the `ServletContext`.
- **Smart Match config.** `<tomcat>\conf\smartmatch.properties` (`baseUrl`, `apiKey`, the two models, `call.delay.ms`, `daily.cap`), outside the repo and the WAR; the template is `smartmatch.properties.example`. The governor's call counts are kept in memory.
- **Custody desk text.** The `reclaim.desk` context-param in `web.xml` (currently "Custody desk, ACB 1.5 · Monday to Friday, 8:00 am to 4:30 pm"). An empty value hides every "Where to go" line.

## 11. Website Flow

1. The user opens the site (`index.jsp`), which redirects to their home page: the board for students and staff, Accounts for an admin. A visitor who is not logged in is sent to the board, so `AuthFilter` redirects to the login page.
2. A new user registers (`register.jsp` → `RegisterServlet`) and lands on the board, logged in as a Student. An existing user logs in (`login.jsp` → `LoginServlet`) and lands on the board, or on Accounts for an admin.
3. On the board, which lists open reports only, the user searches by keyword and filters, or types a description into the Smart Search box. Smart Search (`SearchServlet` → `search.jsp`) lists the closest open reports of the other kind; if nothing fits, "File it as a report" opens the form pre-filled.
4. The user files a report (`report_form.jsp` → `ReportFormServlet`). It is saved, logged and queued for Smart Match, and the item page opens with a "What happens next" card: bring a found item to the custody desk, watch for matches, follow it under My reports.
5. In the background, Smart Match embeds the report, shortlists the closest open reports of the other kind and asks the ranking model to rank them and give a reason. Suggestions appear in "Possible matches" on the item pages of both reports, for their owners and staff.
6. A staff member brings a found item to the desk and, on its item page, presses "Item is at the desk: verify". The custody rail moves to "At the desk".
7. The owner opens the found item and presses "Claim this item" (`claim_form.jsp` → `ClaimServlet`), explaining something only the owner would know. They can edit or cancel it under My claims while it is pending.
8. Staff open the claims queue (`claims_queue.jsp`), review the claim next to the report and the item's other claims (`claim_review.jsp`) and approve or reject it with a note. Approval marks the item CLAIMED, so it leaves the board, and rejects any other pending claims, in one transaction (section 12). The student's My claims shows the decision and "Where to go".
9. When the owner collects the item, staff press "Mark as returned"; the rail reaches "Returned".
10. A student or staff member can flag an abusive report; staff clear the flag or remove the report with a reason. An owner can remove their own open report.
11. Admins manage accounts, read the activity log and check Smart Match on `/admin/smartmatch`. They have no board, report or claim pages.
12. The user logs out with the navigation bar button (a POST to `LogoutServlet`).

Throughout: every request passes `AuthFilter`; every form carries the CSRF token; every state change writes an activity-log row in the same transaction.

## 12. Several claims on one item

Any number of students can claim the same open, found item. Each student claims it once, with an explanation of at least 20 characters, and never on their own report. Nothing happens to the item until staff decide.

Staff open one claim at a time (`/staff/claims/review`). The page shows the finder's report, this claimant's explanation and, under them, the item's other claims: who, when, status, what they wrote, and a link to each. Next to Approve it says how many other pending claims approving will reject. Approving needs the item to be verified at the custody desk first.

Approving one claim does three things in one transaction. That claim becomes APPROVED, the item becomes CLAIMED (so it leaves the board), and every other pending claim on the item becomes REJECTED with the note "Another claim was approved." Each change writes an activity-log row. The servlet locks the item row and then the claim row, so if two staff approve different claims at the same moment, one wins and the other is told the claim is no longer pending. Rejecting a claim changes only that claim. A claimant sees only their own claim and explanation under My claims, with the status and note. Staff mark the item RETURNED when it is handed over.

## 13. What each role can do

| | Student | Staff | Admin |
| :---- | :---- | :---- | :---- |
| Board, Smart Search, item pages | Yes (open items on the board) | Yes | No (403) |
| File a report, edit own while OPEN, My reports | Yes | Yes | No |
| Remove a report | Own, while OPEN | Any | No |
| Flag a report | Yes | Yes | No |
| Claim a found item, My claims | Yes | No | No |
| Verify at the desk, claims queue, approve or reject, mark returned, clear flags, all reports including removed ones | No | Yes | No |
| Match panel on an item page | Own reports | Yes | No |
| Accounts (create, edit, suspend) | No | No | Yes |
| Activity log, Smart Match status page | No | No | Yes |

An admin lands on Accounts after login, and the brand link goes there too. The rules are enforced in `AuthFilter` and the servlets, not only by hiding links.

## 14. Build and Run

Requirements: JDK 17 or newer (21 recommended), Apache Tomcat 9, MySQL 8 or newer on the same machine as Tomcat, Apache NetBeans (Ant web application). An installation is two files, `ReClaim.war` and `db/install.sql`.

- **Database (once):** as MySQL root (or the school server's admin login), import `db/install.sql` (commands in `README.md`). Optional: `db/seed-demo.sql` adds the 120 sample reports. A database made before 2026-11-30 runs `db/migrate-2026-11-30.sql` once instead.
- **Tomcat:** nothing to set up. The WAR carries the `jdbc/reclaim` pool and the MySQL driver. A leftover `<tomcat>\conf\Catalina\localhost\ReClaim.xml` overrides the WAR's `context.xml`; delete it if the app says the database is not reachable. The cause of that page is in Tomcat's `catalina.<date>.log`.
- **Smart Match (optional):** copy `smartmatch.properties.example` to `<tomcat>\conf\smartmatch.properties` and put the key in `apiKey`. Without it, everything except Smart Match works.
- **OpenShift (bonus):** the same source, built from the `Dockerfile` instead of a WAR. None of it is used when running locally. Files, comparison and status are in section 15; steps are in `docs/openshift-setup.md`.
- **NetBeans:** right-click → Run. The app opens at `http://localhost:8080/ReClaim/`.
- **Command line:** `ant clean dist` builds `dist\ReClaim.war`; copy it to `<tomcat>\webapps\`.
- **Check:** with the app and MySQL running, `pwsh scripts\smoke-m2.ps1` runs the acceptance checks (`-FilesOnly` for the source-tree checks alone). `pwsh scripts\selftest-smartmatch.ps1` tests the Smart Match pipeline against a fake AI server, with no Tomcat or MySQL. `pwsh scripts\gate-fresh-tomcat.ps1` (after `ant clean dist`) runs the WAR on a throwaway MySQL (port 13306, only `install.sql` and `seed-demo.sql`) and a throwaway Tomcat (port 18080, no pool, no driver) and checks login, the board and the date rules; `-Smoke` runs the whole smoke script on that stack, and `-DbDown` checks the 503 page and the log line. `scripts/TimeZoneCheck.java` checks the date rule alone in any JVM zone (its comment shows the command).

## 15. Deployment options

There are two ways to run ReClaim. Both run the same source and the same tables. Only where the database settings come from differs.

| | WAR on Tomcat 9 | OpenShift Developer Sandbox (bonus) |
| :---- | :---- | :---- |
| What you deploy | `ReClaim.war`, built by `ant clean dist` or NetBeans | Nothing to upload. OpenShift builds the `Dockerfile` from the Git repo |
| Database | MySQL 8 or newer on the same machine as Tomcat, loaded once with `db/install.sql` (database, `reclaim_app` login, tables, demo accounts) | The Sandbox's own MySQL (catalog card with persistent storage), loaded with `db/schema.sql` and `db/seed.sql` pasted into the pod's terminal. OpenShift makes the database login, so there is no `reclaim_app` |
| What you need | JDK 17 or newer, Tomcat 9, MySQL 8 or newer | A free Red Hat account (phone check, no card) and a Git repo OpenShift can read; about 45 minutes the first time |
| Database settings live in | The WAR: the pool in `web/META-INF/context.xml` (`localhost:3306`, `reclaim_app`) and the driver in `web/WEB-INF/lib`. The password is also in `db/install.sql` | Environment variables `DB_HOST`, `DB_USER`, `DB_PASSWORD` (required) and `DB_PORT`, `DB_NAME` (optional), read by `openshift/context.xml`. The user and password come from OpenShift's MySQL secret |
| AI key | `<tomcat>\conf\smartmatch.properties`, copied by hand from the `.example` | The variable `GEMINI_API_KEY`, from a secret; `openshift/setenv.sh` writes the file at start-up. Optional |
| Time zone | The pool sets MySQL's session zone to +08:00; dates use `ManilaTime` | The same, and the image also sets the JVM to `Asia/Manila` |
| Address | `http://localhost:8080/ReClaim/` | A public `https://` address from the OpenShift route, at the site root |
| Limits | None beyond the machine | 30 days, then everything is deleted; pods can be switched off, so check before a defense |

The OpenShift pieces:

| File | Description |
| :---- | :---- |
| `Dockerfile` | The image recipe. Starts from the official Tomcat 9 on JDK 17, adds the MySQL driver, copies `web/` to `webapps/ROOT` and deletes the WAR's own `META-INF/context.xml` and driver jar there, compiles `src/java` with `javac` (release 17, against Tomcat's servlet API and Gson), copies in the two files below and `smartmatch.properties.example`, and lets group 0 write to Tomcat's folders (OpenShift runs the container as a random non-root user). No WAR is copied in or committed. |
| `openshift/context.xml` | Becomes Tomcat's `conf/context.xml` in the image. Defines `jdbc/reclaim` from `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER` and `DB_PASSWORD` with `connectionTimeZone=+08:00`, and a `RemoteIpValve` so the session cookie is Secure behind OpenShift's https router. It holds no password. |
| `openshift/setenv.sh` | Runs when Tomcat starts. Stops with a message naming the variable if `DB_HOST`, `DB_USER` or `DB_PASSWORD` is empty, defaults `DB_PORT` to 3306 and `DB_NAME` to `reclaim`, lets Tomcat read `${...}` from the environment (so the password never goes on the Java command line, where Tomcat would log it), and sets `-Duser.timezone=Asia/Manila`. If `GEMINI_API_KEY` is set it writes `conf/smartmatch.properties` from the example plus the key, and never prints the key. With no key no file is made and Smart Match stays off. |
| `docs/openshift-setup.md` | The click-by-click guide (Steps A to H), the before-the-defense check, updating an older Sandbox install and troubleshooting. Its design is `docs/superpowers/specs/2026-11-30-openshift-deploy-design.md`. |

Smoke checks OS1 to OS11 in `scripts/smoke-m2.ps1` guard these files and the guide. The guide records what has been tried: on 2026-11-30 the site came up on a real Sandbox over https, the three demo logins worked and Smart Match ran. That run came before the image stopped using the WAR's own pool and the term column was dropped, and neither change has been tried on the Sandbox. An existing OpenShift database needs `db/migrate-2026-11-30.sql` run once before the new image starts, because the new code no longer writes the term column.

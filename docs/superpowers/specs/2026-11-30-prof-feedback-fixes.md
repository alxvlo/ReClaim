# Instructor feedback on Milestone 2: acceptance criteria

Written 2026-11-30, before any code changed. The criteria come from the instructor's comments and from what would make each fix wrong, not from how the fix is written. If one changes later, say so here with the date.

**The comments (verbatim):**

1. "The date should take into account timezone."
2. "Used database pools but the code is incomplete: Unavailable. The database is not reachable right now. Please try again in a moment. Code doesn't even work!"
3. "Why are the claimed and returned items still appearing on the front page search?"
4. "The academic term of where the item is missing seems strange. I don't know what is the significance of this."
5. "What happens when there's multiple claims to an item?"
6. "I highly doubt that admins should be able to do lost and found activities."

**Decisions made with the user on 2026-11-30:**

- An installation is two files: `ReClaim.war` and `db/install.sql`. Nothing is set up in Tomcat and no script is run. The pool and the MySQL driver are inside the WAR (`web/META-INF/context.xml`, `web/WEB-INF/lib`), and a committed password is accepted for it (the user's words: "the program should work with just the war and the sql dump").
- The pool's login is `reclaim_app`, made by `db/install.sql`, limited to the `reclaim` database (read and write rows, no table changes). First plan was the course login `faculty` / `pass88`; dropped because the dump can make its own login and a shared one might not have the right password or rights. The school server's `webdevsql` login (root rights) is only for importing the dump. It is not in the repo, the WAR or these docs.
- `db/setup-local.sql` and `scripts/configure-tomcat.ps1` are deleted: the dump and the WAR replace them.
- The academic term is removed everywhere, including the database column. Its origin was my own reading of an M1 comment ("subject and school year"); it was never in proposal v2.
- Admins do no lost and found work: accounts, activity log and the Smart Match status page only.
- Time is Manila time (`Asia/Manila`, UTC+8, no daylight saving). That is my assumption about the campus; the user did not contradict it.

## Root causes found (so the criteria test the cause, not the symptom)

| # | Cause |
| :-- | :-- |
| 2 | `web/META-INF/context.xml` was an empty `<Context>`. The `jdbc/reclaim` pool and the MySQL driver existed only in the author's Tomcat (written by `scripts/configure-tomcat.ps1`). On any other Tomcat `Db.connect()` threw a `NamingException`, `AuthFilter` turned it into the 503 page, and nothing was logged. |
| 3 | `ItemReportDAO.search` hides only REMOVED. `BoardServlet` set no status, and the board even offered Claimed and Returned in a filter. Smart Search already forced OPEN. |
| 1 | `LocalDate.now()` in `ReportForm.validate`, `ReportFormServlet` and `SearchServlet` uses the JVM's zone. Only the OpenShift image forced Manila (`-Duser.timezone`). Anywhere else the "not in the future" rule and the form's default date follow the machine, so a report filed in the morning in Manila can be refused on a UTC server. |
| 4 | A guessed requirement (see above). |
| 5 | Competing claims were handled (approve one, the others are auto-rejected in the same transaction) but the review page showed one claim at a time, so staff could not compare, and no document explained the rule. |
| 6 | Admins could browse the board, flag and remove any report, and read report and claim lists. |

## Criteria

**R1. The WAR carries its own database pool.** (comment 2)

- R1a. On a fresh Tomcat 9 base with no `jdbc/reclaim` in its `conf/context.xml` and no MySQL driver in its `lib`, `dist/ReClaim.war` deployed with MySQL running and `db/install.sql` imported: `GET /login` is 200, and logging in as `student@reclaim.test` is a 302 to the board, which is 200 and lists reports. (End to end; this is the check that matters.)
- R1b. Source check (`-FilesOnly`): `web/META-INF/context.xml` defines `jdbc/reclaim` for `reclaim_app` on the `reclaim` database with `connectionTimeZone=%2B08:00`; `web.xml` declares a `<resource-ref>` for it; `web/WEB-INF/lib` holds the `mysql-connector-j` jar; `db/install.sql` is one self-contained file (no `SOURCE` line) that creates the database, the `reclaim_app` login with the same password as `context.xml`, the tables and the demo accounts, and holds `schema.sql` and `seed.sql` word for word.
- R1c. When the database cannot be reached, the visitor still sees the 503 page (criterion 4 of M2 stays), and the Tomcat log now holds the cause (the `SQLException` message). Checked on a base whose pool points at a closed port.
- R1d. The OpenShift image has exactly one `jdbc/reclaim`: its Dockerfile removes `webapps/ROOT/META-INF/context.xml`, so the environment-variable pool in `conf/context.xml` is the only one. Source check. Not tested on the Sandbox in this task.
- R1e. Setup in `README.md` is two steps: import `db/install.sql`, then deploy `ReClaim.war` (NetBeans Run, or copy it into `webapps`). No other step.

**R2. Dates use Manila time.** (comment 1)

- R2a. With the JVM forced to a zone whose date differs from Manila's right now (Honolulu from 00:00 to 18:00 Manila time, Kiritimati from 18:00), the report form's `max=` and default date equal today's date in Manila, computed independently as UTC plus 8 hours.
- R2b. In that same run, filing a report dated today (Manila) is accepted (302), and a report dated tomorrow (Manila) is refused with "Date cannot be in the future."
- R2c. Source check: no `LocalDate.now()` without a zone in `src/java` outside `smartmatch/` (the AI governor's day is its own counter, see README "Known limits").

**R3. The board shows open items only.** (comment 3)

- R3a. A found report that was approved (CLAIMED) and then marked RETURNED is not on `/app/board`, not with `?q=`, and not with `?status=CLAIMED` or `?status=RETURNED` (the parameter is ignored). Before approval (OPEN) it is.
- R3b. The board has no status filter.
- R3c. The same report is still listed on My Reports for its owner, and on staff Reports; its item page still opens for the owner, the claimant and staff.

**R4. No academic term.** (comment 4)

- R4a. Source check: the words `academic_term`, `getTerm`, `termFor` and "Academic term" appear nowhere in `src/java`, `web/`, `db/*.sql` or `scripts/`.
- R4b. The report form, the item page, the board, My Reports and the staff list show no term. Filing a report without a term works. A `term` parameter in the request is ignored.
- R4c. `db/migrate-2026-11-30.sql` drops the column from an existing database; it is the only file that names it.

**R5. Multiple claims are visible and explained.** (comment 5)

- R5a. When an item has three claims (two PENDING, one other), the review page of one claim lists the item's other claims: claimant, time, status and explanation, each with a link to its own review page. With a single claim it shows no such list.
- R5b. Next to Approve, the page says how many other pending claims approving will reject ("Approving this claim rejects 2 other pending claims."). With none, it says nothing.
- R5c. After approval, each other claimant's My claims shows REJECTED with the note "Another claim was approved." (already true; keep it covered.) A claimant never sees another claimant's explanation (criterion 17 stays).
- R5d. `README.md` and `docs/documentation-and-flow.md` answer "what happens with several claims" in plain words.

**R6. Admins do no lost and found work.** (comment 6)

- R6a. Admin gets 403 on `GET /app/board`, `/app/search`, `/app/items/view?id=`, `/app/reports/mine`, `/app/reports/new`, `/app/claims/mine`, `/app/matches?itemId=`, and on `POST /app/reports/delete` and `/app/reports/flag`.
- R6b. `/admin/reports` and `/admin/claims` no longer exist (404 for an admin).
- R6c. After login an admin lands on `/admin/accounts` (302). `/` and the brand link take an admin there too, never to a 403 page.
- R6d. The admin navbar has Accounts, Activity log and Smart Match only. The admin never sees the Smart Search tab, the board, or any link into `/app/`.
- R6e. Students and staff are unchanged: staff still remove any report, clear flags, verify, decide claims and return items; students still flag.
- R6f. The activity log shows items and claims as text, with no link an admin cannot open.

## Changes to earlier criteria

The M2 spec (`2026-11-08-m2-final-design.md`) keeps its text. Where a criterion changes, it says so in one line pointing here.

| Earlier criterion | Now |
| :-- | :-- |
| 7 (admins cannot file reports; role-based links) | Stays, and is widened by R6. |
| 11 (removed reports "still show to staff and admin") | Staff only. |
| 12 (academic term) | Retired by R4. Smoke check M2-12 is replaced by R4. |
| 14 (`status` filter on the board) | Retired for the board by R3. Staff and My Reports keep status filters. |
| 22 (a student cannot open the review page) | Unchanged. |
| 24 (admin account list, report list and activity log) | The report list is retired by R6. Accounts and log stay. |
| S1 (every role sees Smart Search) | Students and staff. |
| S7 (admins are not offered "File it as a report") | Moot: admins cannot open Smart Search. Check removed. |
| F11 (admin sees any match panel) | Staff only. |
| M2-4 / criterion 4 (503 page when MySQL is down) | Stays; R1c adds the log line. |

## How each criterion is checked (before the code exists)

- R1a, R1c, R2a, R2b: `scripts/gate-fresh-tomcat.ps1`, a new script. It starts a throwaway MySQL (port 13306, empty except `db/install.sql` and the optional `db/seed-demo.sql`) and a throwaway Tomcat (port 18080, no pool, no driver), drops the WAR in, starts the JVM in a zone whose date differs from Manila's, and runs the HTTP checks. With `-Smoke` it also runs the whole smoke script on that stack, so a full gate adds nothing to the laptop's own database. `-DbDown` points the pool at a closed port for R1c. `scripts/TimeZoneCheck.java` checks R2 alone, with no server. Both failed against the build that was submitted before any code changed (the old build, given a pool by hand, got a 503 on a clean Tomcat and refused today's date in Honolulu).
- A check was wrong once: the first R3a checks looked for the item's name on the board page, but the search box repeats the search text, so the name was always there. They now look for the item's own link. Said openly because the rule is that a check is changed only with the reason on record (2026-12-01).
- R1b, R1d, R2c, R4a, R6b (source part): `scripts/smoke-m2.ps1 -FilesOnly`.
- R3, R4b, R5, R6a, R6c to R6f: `scripts/smoke-m2.ps1` against the running app, with the old checks that these criteria change edited in the same commit (none dropped quietly).

## Outside the checks

- The instructor's machine was not available. R1a stands in for it: a Tomcat with nothing set up, plus a MySQL holding only what `db/install.sql` made. What it cannot show is a MySQL on another host (the pool says `localhost:3306`) or one that refuses to create logins; then the import fails with an error and nothing else is touched.
- Comment wording (2026-12-01): the user asked for short, plain comments in every source, SQL, script and config file, and none added where a file had none. Checked by stripping comments from a before-copy and the current files and comparing what is left.
- OpenShift is not retested here. Its change (R1d) is one line and is flagged in `docs/openshift-setup.md`.
- The `.docx` Defense Guide cannot be rendered on this laptop, so its layout is unseen.

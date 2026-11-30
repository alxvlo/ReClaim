# ReClaim: Campus Lost & Found

A lost-and-found website for UA&P (IT1311L): students report what they lost or found, claim a found item by describing something only the owner would know, staff check the item at the custody desk and decide the claim, and admins manage accounts and read the activity log. Core flow: **report → search → claim → verify → resolve**. The emerging-technology feature is **AI Smart Match** (suggested matches between lost and found reports) and **Smart Search** (describe an item in your own words), both on Google's Gemini API, called remotely.

JSP and Servlets on Tomcat 9, MySQL, Ant/NetBeans. How the code is organised and how a request flows: `docs/documentation-and-flow.md`. Acceptance criteria: `docs/superpowers/specs/2026-11-08-m2-final-design.md`, and for the changes after the instructor's Milestone 2 feedback `docs/superpowers/specs/2026-11-30-prof-feedback-fixes.md`. Deploying to Escriva and the live demo: `docs/demo-setup.md` and `docs/demo-script.md`. Putting it on the OpenShift Developer Sandbox (course bonus): `docs/openshift-setup.md`. This README replaces the old `docs/milestone-2.md` and `docs/final.md` (2026-11-29; removed on 2026-12-01, they are in git history). The other project documents are in this repo too: the proposal `docs/ReClaim-Project-Details-v2.md`, the defense guide in `docs/defense-guide/` and the proof of concept in `docs/poc/`.

## Demo accounts

Loaded by `db/install.sql`, all with the password `password123`:

| Email | Role |
| :---- | :---- |
| `student@reclaim.test` | Student |
| `staff@reclaim.test` | Staff |
| `admin@reclaim.test` | Admin |

## Setup (first time)

Requirements: JDK 17 or newer, Apache Tomcat 9, MySQL 8 or newer on the same machine as Tomcat, Apache NetBeans (or Ant, to build the WAR).

An installation is two files, `ReClaim.war` and `db/install.sql`. Nothing is set up in Tomcat and no script is run.

1. **Import the database.** Run `db/install.sql` once, as MySQL root (or the school server's admin login). From the project folder:
   ```
   mysql -u root -p < db/install.sql
   ```
   PowerShell has no `<`, so there use:
   ```powershell
   mysql --commands -u root -p -e "source db/install.sql"
   ```
   It creates the `reclaim` database, a `reclaim_app` login that can only use that database, the tables and the three demo accounts. Optional: `db/seed-demo.sql` adds 120 sample reports (60 LOST under the demo student, 60 FOUND under the demo staff user); run it the same way. It calls no AI.

   A database made before 2026-11-30 already has the tables, so do not import `install.sql` over it. Back it up and run `db/migrate-2026-11-30.sql` once instead; it drops the old academic term column. That database's `reclaim_app` login also has the password you chose then, and the WAR's pool needs the one in `web/META-INF/context.xml`; run the `CREATE USER`, `ALTER USER` and `GRANT` lines at the top of `db/install.sql` as root to set it.
2. **Deploy the WAR.** In NetBeans open the project, **Clean and Build**, then right-click → **Run**. Or run `ant clean dist` and copy `dist\ReClaim.war` into `<tomcat>\webapps`. The app opens at `http://localhost:8080/ReClaim/`.

   The WAR carries its own connection pool (`web/META-INF/context.xml`) and the MySQL driver (`web/WEB-INF/lib`), so Tomcat needs nothing added. The pool logs in as `reclaim_app`. Its password is written in `web/META-INF/context.xml` and in `db/install.sql` (the same value; change both together). It is committed on purpose, with the owner's approval of 2026-11-30, so the program works from the WAR and the SQL file alone. That login can read and write rows but cannot change tables.
3. **Optional: turn on the AI.** Copy `smartmatch.properties.example` to `<tomcat>\conf\smartmatch.properties` and put your Gemini key (free, from aistudio.google.com) in `apiKey`. The file is outside the repo and the WAR, and the app re-reads it when it changes, so no restart is needed. Without a key, Smart Match is simply off: no match panel, and Smart Search answers with keyword matches. Nothing else changes.

If the site says "The database is not reachable right now", the cause is written to Tomcat's log (`<tomcat>\logs\catalina.<date>.log`, look for "ReClaim cannot reach its database"). The usual causes are that MySQL is not running, that `db/install.sql` was not imported, or that MySQL is on another machine (the pool points at `localhost:3306`). A leftover `<tomcat>\conf\Catalina\localhost\ReClaim.xml` (NetBeans can leave one) overrides the WAR's own `context.xml`, so the pool is ignored; delete it and deploy again.

## Putting it on OpenShift (course bonus)

The same app can run on the free Red Hat OpenShift Developer Sandbox, at a public `https://` address a student can open from anywhere. OpenShift builds it from the `Dockerfile` in the Git repo. The click-by-click steps are in `docs/openshift-setup.md`. How it differs from the normal install:

- There is no WAR to upload. The image compiles `src/java` itself and deletes the WAR's own `META-INF/context.xml` and MySQL driver.
- The database address and login come from the environment variables `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER` and `DB_PASSWORD` (port and name are optional), which OpenShift fills in from its MySQL secret. `openshift/context.xml` builds the pool from them.
- The AI key is one optional variable, `GEMINI_API_KEY`, kept in an OpenShift secret. Without it Smart Match is off, as in the normal install.
- Manila time is set in the image. MySQL runs in the Sandbox, and its tables come from `db/schema.sql` and `db/seed.sql` (not `db/install.sql`).

The Sandbox lasts 30 days and then Red Hat deletes the app and its database. Pods can also be switched off, so check that both are running before a defense.

Tried on a real Sandbox on 2026-11-30: the site came up over https, the three demo logins worked, and Smart Match ran with a Gemini key. That run came before the image stopped using the WAR's own pool, and that change, filing a report, restarting the pods and the Manila-time check are not yet tried there.

## What it does

| Area | Behaviour |
| :---- | :---- |
| Roles | Student, Staff, Admin. Every request passes `AuthFilter`, which checks the login, the role by URL (`/staff/*` Staff only, `/admin/*` Admin only, `/app/*` not Admin) and the suspension state, re-read from MySQL each time. Admins do no lost and found work: every `/app/*` page is a 403 for them, and after login they land on Accounts. |
| Reports | File (type, item name, category, description, optional location, date), edit your own while OPEN, remove with a reason (soft delete: the row stays, status REMOVED), My Reports, abuse flag. The board shows OPEN reports only, with FULLTEXT search, a lost or found filter, a category filter and 10-per-page paging. A claimed or returned item leaves the board but stays on its owner's My Reports, on staff Reports and on the claimant's My claims. |
| Claims | A student claims an OPEN found item they did not file, with an explanation of at least 20 characters that only the claimant and staff can read. Edit or cancel while PENDING; one claim per student per item, but any number of students can claim the same item (see below). |
| Staff | Verify that a found item is at the custody desk, claims queue, review of one claim next to the report and the item's other claims, approve or reject, mark RETURNED, clear flags, remove any report. A claim can't be approved before the item is verified. Approving rejects the item's other pending claims in the same transaction. |
| Admin | Create, edit and suspend accounts (never delete), the activity log and the Smart Match status page. No board, reports or claims. Every table is paged, sortable and filterable. |
| Audit | Every change writes an `activity_logs` row in the same transaction, so a change never exists without its record. |
| Security | PBKDF2 password hashes, a CSRF token on every form, user text escaped on every page, and a 503 page instead of a stack trace when MySQL is down (the cause goes to Tomcat's log). |
| Smart Match | Filing or editing a report queues it for one background worker: it embeds the report, takes the 10 closest open reports of the other kind by cosine similarity, and asks the ranking model which are the same object. Suggestions are shown to the report's owner and to staff. |
| Smart Search | `/app/search` (students and staff): describe an item, get the 10 closest open reports of the other kind with a % match. One embedding call per new description, none for a repeat. Falls back to keyword matches when the AI is off or saving its budget. |
| AI rules | No AI model runs on our server (adviser's rule): Gemini is called remotely. Only item details are sent, never a name, email or user id. Every call goes through `AiGovernor`: one call per `call.delay.ms`, a daily cap, and a pause after a 429/503. `/admin/smartmatch` shows the calls used today and the queue. |

## What happens when several people claim the same item

Any number of students can claim the same open, found item. Each student claims it once, with an explanation of at least 20 characters, and never on their own report. Staff open one claim at a time. The review page shows the finder's report, this claimant's explanation and, under them, the item's other claims: who, when, status, what they wrote, and a link to each. Next to Approve it says how many other pending claims approving will reject, for example "Approving this claim rejects 2 other pending claims."

Staff can't approve until the item has been verified at the custody desk. Approving one claim does three things in one transaction. That claim becomes APPROVED, the item becomes CLAIMED (so it leaves the board), and every other pending claim on the item becomes REJECTED with the note "Another claim was approved." Each change is written to the activity log. If two staff approve different claims at the same moment, the item row is locked, so one approval wins and the other staff member is told the claim is no longer pending. Rejecting a claim changes nothing else. Each claimant sees only their own claim and explanation under My claims. When the item is handed over, staff mark it RETURNED.

## Checking it

```powershell
pwsh scripts\smoke-m2.ps1              # every acceptance check, against the RUNNING app (needs MySQL); adds throwaway users and reports
pwsh scripts\smoke-m2.ps1 -FilesOnly   # source-tree checks only, no server needed
pwsh scripts\selftest-smartmatch.ps1   # the AI governor and failure handling against a fake AI server (JDK only)
ant clean dist                         # first: the next line deploys dist\ReClaim.war
pwsh scripts\gate-fresh-tomcat.ps1     # the WAR on a throwaway MySQL and a throwaway Tomcat; add -Smoke or -DbDown
java -Duser.timezone=Pacific/Kiritimati -cp build\web\WEB-INF\classes scripts\TimeZoneCheck.java <today> <tomorrow>
```

`gate-fresh-tomcat.ps1` is the check that the WAR and `db/install.sql` are enough on their own. It starts a MySQL on port 13306 that holds only `install.sql` and `seed-demo.sql`, and a Tomcat on port 18080 with no pool and no driver, drops the WAR in, and checks login, the board and the report date rules with the JVM set to a time zone whose date differs from Manila's. With `-Smoke` it runs the whole smoke script on that stack, so nothing is added to your own database. With `-DbDown` it points the pool at a closed port and checks the 503 page and the log line. Its defaults for `-TomcatHome`, `-JavaHome` and `-MysqlBin` are the author's paths; pass your own. `TimeZoneCheck.java` checks the date rule alone, after a build, in any JVM zone; the two dates are today and tomorrow in Manila (`YYYY-MM-DD`).

The smoke script points the app at a fake AI server for its Smart Match checks: it moves your real `<tomcat>\conf\smartmatch.properties` aside first and puts it back at the end. Don't stop it part-way; if you do, rename `smartmatch.properties.smoke-backup` back by hand.

**Measuring the AI on real data (F14).** `LiveEval` runs 120 sample reports (`src/java/asia/uap/reclaim/smartmatch/pairs.json` and `distractors.json`) through the real provider from the command line and prints Recall@10, Recall@3, precision and latency. It needs about 180 calls of the day's budget and takes about 18 minutes at one call per 6 seconds; the command is in the class comment. The clean run of 2026-11-09: Recall@10 100%, Recall@3 78.3% (target 90%, missed), precision 100% (47 of 47). Its latency numbers were the governor's spacing, not the model, so latency is still to be measured.

## Known limits

- The duplicate-report rule is check-then-insert, so two identical submits at the same instant could both pass.
- A cancelled claim is deleted (its log row stays). A rejected claim blocks the same student from claiming that item again.
- Search words under 3 characters are below MySQL's FULLTEXT minimum, so a query containing one falls back to `LIKE`.
- Smart Search shows the 10 closest reports with no minimum similarity, so a search with no real match still lists the least-bad ones, each with its % match.
- MySQL must run on the same machine as Tomcat: the pool in the WAR points at `localhost:3306`. For another host, change the `url` in `web/META-INF/context.xml`, rebuild the WAR and give `reclaim_app` a login for the Tomcat machine; `docs/demo-setup.md` has the steps (unverified there).
- Report dates use Manila time (`Asia/Manila`, UTC+8) for the "not in the future" rule, the form's default date and the date picker's limit, whatever zone the server is set to; the pool also sets MySQL's session zone to +08:00. That Manila is the campus's zone is an assumption. The AI governor's day below is the exception.
- The AI counters (calls today, cool-down, queue) are in memory and reset when Tomcat restarts. The governor's day is the server's calendar day; Gemini's free quota resets at midnight Pacific time.
- Bootstrap comes from a CDN, so a machine without internet shows unstyled (but working) pages.
- Checked by hand rather than by the script: data surviving a Tomcat restart, the PBKDF2 hash in the table, the log rolling back with its change, phone layout and colour contrast.

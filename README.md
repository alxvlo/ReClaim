# ReClaim: Campus Lost & Found

A lost-and-found website for UA&P (IT1311L): students report what they lost or found, claim a found item by describing something only the owner would know, staff check the item at the custody desk and decide the claim, and admins manage accounts and read the activity log. Core flow: **report → search → claim → verify → resolve**. The emerging-technology feature is **AI Smart Match** (suggested matches between lost and found reports) and **Smart Search** (describe an item in your own words), both on Google's Gemini API, called remotely.

JSP and Servlets on Tomcat 9, MySQL, Ant/NetBeans. How the code is organised and how a request flows: `docs/documentation-and-flow.md`. Acceptance criteria: `docs/superpowers/specs/2026-11-08-m2-final-design.md`. Deploying to Escriva and the live demo: `docs/demo-setup.md` and `docs/demo-script.md`. Putting it on the OpenShift Developer Sandbox (course bonus): `docs/openshift-setup.md`. This README replaces `docs/milestone-2.md` and `docs/final.md` (2026-11-29; both are in `docs/archive/`).

## Demo accounts

Loaded by `db/seed.sql`, all with the password `password123`:

| Email | Role |
| :---- | :---- |
| `student@reclaim.test` | Student |
| `staff@reclaim.test` | Staff |
| `admin@reclaim.test` | Admin |

## Setup (first time)

Requirements: JDK 17 or newer, Apache Tomcat 9, MySQL 8 or newer, Apache NetBeans.

1. **Create the database and its login.** Open `db/setup-local.sql` and change `'Password'` to a password of your choice. Then run it as MySQL root. It creates an empty `reclaim` database and a `reclaim_app` login for the website.
2. **Create the tables.** Run `db/schema.sql` as root.
3. **Add the demo accounts.** Run `db/seed.sql` as root. Optional: `db/seed-demo.sql` adds 120 sample reports (60 LOST under the demo student, 60 FOUND under the demo staff user). It calls no AI.

   In PowerShell, `<` does not work. Run each file from the project folder like this:
   ```powershell
   mysql --commands -u root -p -e "source db/setup-local.sql"
   ```
4. **Connect Tomcat to the database.** Run this with the path to your own Tomcat:
   ```powershell
   pwsh scripts\configure-tomcat.ps1 -TomcatHome "C:\path\to\apache-tomcat-9.x"
   ```
   When it asks for a password, enter the one from step 1. The script puts the MySQL driver in `<tomcat>\lib` and adds the `jdbc/reclaim` connection pool to `<tomcat>\conf\context.xml`, so neither the repo nor the WAR contains a password. Without `pwsh`, use `powershell -ExecutionPolicy Bypass -File scripts\configure-tomcat.ps1 -TomcatHome "..."`.
5. **Optional: turn on the AI.** Copy `smartmatch.properties.example` to `<tomcat>\conf\smartmatch.properties` and put your Gemini key (free, from aistudio.google.com) in `apiKey`. The file is outside the repo and the WAR, and the app re-reads it when it changes, so no restart is needed. Without a key, Smart Match is simply off: no match panel, and Smart Search answers with keyword matches. Nothing else changes.
6. **Restart Tomcat**, then in NetBeans open the project, **Clean and Build**, and right-click → **Run**. The app opens at `http://localhost:8080/ReClaim/`. The submission artifact is `dist\ReClaim.war` (`ant clean dist`).

If the site says "The database is not reachable right now", check that MySQL is running, that step 4 was done with the same password as step 1, and that Tomcat was restarted afterwards.

## What it does

| Area | Behaviour |
| :---- | :---- |
| Roles | Student, Staff, Admin. Every request passes `AuthFilter`, which checks the login, the role by URL (`/staff/*` Staff only, `/admin/*` Admin only) and the suspension state, re-read from MySQL each time. Admins never file reports or decide claims. |
| Reports | File, edit your own while OPEN, remove with a reason (soft delete: the row stays, status REMOVED), My Reports, academic term, abuse flag. The board has FULLTEXT search, filters and 10-per-page paging. |
| Claims | A student claims an OPEN found item they did not file, with an explanation of at least 20 characters that only the claimant and staff can read. Edit or cancel while PENDING; one claim per student per item. |
| Staff | Verify that a found item is at the custody desk, claims queue, side-by-side review, approve or reject, mark RETURNED, clear flags. A claim can't be approved before the item is verified. Approving rejects the item's other pending claims in the same transaction. |
| Admin | Create, edit and suspend accounts (never delete), read-only claims and reports lists, activity log. Every table is paged, sortable and filterable. |
| Audit | Every change writes an `activity_logs` row in the same transaction, so a change never exists without its record. |
| Security | PBKDF2 password hashes, a CSRF token on every form, user text escaped on every page, and a 503 page instead of a stack trace when MySQL is down. |
| Smart Match | Filing or editing a report queues it for one background worker: it embeds the report, takes the 10 closest open reports of the other kind by cosine similarity, and asks the ranking model which are the same object. Suggestions are shown to the report's owner, staff and admin. |
| Smart Search | `/app/search`: describe an item, get the 10 closest open reports of the other kind with a % match. One embedding call per new description, none for a repeat. Falls back to keyword matches when the AI is off or saving its budget. |
| AI rules | No AI model runs on our server (adviser's rule): Gemini is called remotely. Only item details are sent, never a name, email or user id. Every call goes through `AiGovernor`: one call per `call.delay.ms`, a daily cap, and a pause after a 429/503. `/admin/smartmatch` shows the calls used today and the queue. |

## Checking it

```powershell
pwsh scripts\smoke-m2.ps1              # every acceptance check, against the RUNNING app (needs MySQL); adds throwaway users and reports
pwsh scripts\smoke-m2.ps1 -FilesOnly   # source-tree checks only, no server needed
pwsh scripts\selftest-smartmatch.ps1   # the AI governor and failure handling against a fake AI server (JDK only)
```

The smoke script points the app at a fake AI server for its Smart Match checks: it moves your real `<tomcat>\conf\smartmatch.properties` aside first and puts it back at the end. Don't stop it part-way; if you do, rename `smartmatch.properties.smoke-backup` back by hand.

**Measuring the AI on real data (F14).** `LiveEval` runs 120 sample reports (`src/java/asia/uap/reclaim/smartmatch/pairs.json` and `distractors.json`) through the real provider from the command line and prints Recall@10, Recall@3, precision and latency. It needs about 180 calls of the day's budget and takes about 18 minutes at one call per 6 seconds; the command is in the class comment. The clean run of 2026-11-09: Recall@10 100%, Recall@3 78.3% (target 90%, missed), precision 100% (47 of 47). Its latency numbers were the governor's spacing, not the model, so latency is still to be measured.

## Known limits

- The duplicate-report rule is check-then-insert, so two identical submits at the same instant could both pass.
- A cancelled claim is deleted (its log row stays). A rejected claim blocks the same student from claiming that item again.
- Search words under 3 characters are below MySQL's FULLTEXT minimum, so a query containing one falls back to `LIKE`.
- Smart Search shows the 10 closest reports with no minimum similarity, so a search with no real match still lists the least-bad ones, each with its % match.
- The AI counters (calls today, cool-down, queue) are in memory and reset when Tomcat restarts. The governor's day is the server's calendar day; Gemini's free quota resets at midnight Pacific time.
- Bootstrap comes from a CDN, so a machine without internet shows unstyled (but working) pages.
- Checked by hand rather than by the script: data surviving a Tomcat restart, the PBKDF2 hash in the table, the log rolling back with its change, phone layout and colour contrast.

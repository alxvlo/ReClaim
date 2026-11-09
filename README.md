# ReClaim: Campus Lost & Found (Milestone 2)

IT1311L: Web and Applications Development and Emerging Technologies, UA&P.

A JSP/Servlet web app on Tomcat 9 and MySQL where students report lost and found items, search a board and claim items,
staff verify items and decide claims, and administrators manage accounts and read the activity log.
Milestone 1 was the core report-and-search flow; Milestone 2 (this version) adds the database, claims and the staff and admin sides.
The AI Smart Match feature comes in the final submission. Setup and details: `docs/milestone-2.md`; criteria: `docs/superpowers/specs/2026-11-08-m2-final-design.md`.

## What works

- Register (any well-formed email), log in, log out. Passwords are hashed with PBKDF2. Three roles: Student, Staff, Admin.
- Reports: file a lost or found report (with an academic term), edit your own while it is open, remove it with a reason (soft delete), My Reports, flag abuse.
- Board: keyword search (MySQL FULLTEXT), type, category, term and status filters, 10 per page.
- Claims: a student claims a found item with a private explanation; staff verify the item is at the custody desk, review the claim next to the report, then approve or reject. Approval marks the item claimed and rejects competing claims in one transaction.
- Admin: create, edit and suspend accounts, read-only reports and claims, activity log. Tables are paged, sortable and filterable.
- Every state change is written to the activity log; every form carries a CSRF token; role checks happen in the filter, the servlet and the service.

## Data storage

MySQL, through the Tomcat connection pool `jdbc/reclaim`. Schema and demo data are in `db/`. The pool (with the database password) is configured in
Tomcat's own `conf/context.xml` by `scripts/configure-tomcat.ps1`, so neither the repo nor the WAR contains a password.
If the database is unreachable, pages that need it show a 503 message.

## Demo accounts

Loaded by `db/seed.sql`, all with the password `password123`:

| Email | Role |
| :---- | :---- |
| `student@reclaim.test` | Student |
| `staff@reclaim.test` | Staff |
| `admin@reclaim.test` | Admin |

## Build and run

Requirements: JDK 17 or newer (21 recommended), Apache Tomcat 9, MySQL 8 or newer, Apache NetBeans. Set up the database first (`docs/milestone-2.md`).

- **NetBeans:** open the project, then right-click → **Run**. The app opens at `http://localhost:8080/ReClaim/`.
- **Command line:** run `ant dist` (or Clean and Build in NetBeans), then copy `dist/ReClaim.war` into `<tomcat>/webapps/`.

## Tech

JSP + JSTL 1.2 + EL (no scriptlets), Servlets 4.0 (`javax.servlet`), Bootstrap 5 via CDN, Ant (NetBeans Web Application), Tomcat 9.

## Project layout

```
src/java/asia/uap/reclaim/
  model/        User, SessionUser, ItemReport, Claim, LogEntry, ReportType, RegisterForm, ReportForm, ClaimForm
  dao/          UserDAO, ItemReportDAO, ClaimDAO, ActivityLogDAO (JDBC, stateless)
  service/      AccountService, ReportService, ClaimService (the rules; one transaction per method)
  util/         Db (pool + transactions), Passwords (PBKDF2), Page, TableParams, Web, RuleException, DbException
  filter/       AuthFilter (UTF-8, CSRF, login, role by URL prefix)
  controller/   Login, Register, Logout, Board, ItemView, ReportForm, ReportAction, Claim, Staff, Admin servlets
web/WEB-INF/pages/               one JSP per screen, plus error.jsp
web/WEB-INF/includes/            header, footer, pager
db/                              setup-local.sql, schema.sql, seed.sql
scripts/                         smoke-m2.ps1 (acceptance), configure-tomcat.ps1 (one-time Tomcat setup)
```

## Checking it

With the app running: `pwsh scripts/smoke-m2.ps1`. The script runs the checks against the criteria in `docs/milestone-2.md`; add `-FilesOnly` for the source-tree ones, which need no server.

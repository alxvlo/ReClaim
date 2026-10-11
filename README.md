# ReClaim — Campus Lost & Found (Milestone 1)

IT1311L — Web and Applications Development and Emerging Technologies, UA&P.

A JSP/Servlet web app where students report lost and found items and search a board.
Milestone 1 is the MVP: the core report-and-search flow. Claims, staff verification, admin tools and
the AI Smart Match feature come in Milestone 2 and the final submission
(see `docs/milestone-1.md` for the acceptance criteria and what is deferred).

## What works in Milestone 1

- Register (any well-formed email), log in, log out. Passwords are hashed with PBKDF2.
- File a **lost** or **found** report: item name, category, description, location, date.
- Board: every report, newest first, with keyword search (name, description, location) and a Lost/Found filter.
- Item detail page.
- Every page under `/app/*` requires login. JSPs live in `WEB-INF/pages`, so you can only reach them through a servlet.

## Data storage

As the assignment allows, data is kept in **sessions and cookies**, with no database yet:

- The logged-in user and each browser session's own users and reports are stored in the `HttpSession` (cookie `JSESSIONID`, 30-minute timeout). The board is therefore **per browser**: two browsers do not see each other's reports.
- The demo account and four sample reports are constants in the code, shown to everyone.
- Registering also sets an HttpOnly cookie `reclaim_acct` (30 days) that holds that one account, so a returning user can log in after the session expires. It holds the password hash, never a role. A second registration in the same browser replaces it.

Milestone 2 replaces the DAO internals with MySQL. The servlets and JSPs don't change.

## Demo account

Built into the app, together with four sample reports:

| Email | Password |
| :---- | :---- |
| `student@reclaim.test` | `password123` |

## Build and run

Requirements: JDK 17 or newer (21 recommended), Apache Tomcat 9, Apache NetBeans.

- **NetBeans:** open the project, then right-click → **Run**. The app opens at `http://localhost:8080/ReClaim/`.
- **Command line:** run `ant dist` (or Clean and Build in NetBeans), then copy `dist/ReClaim.war` into `<tomcat>/webapps/`.

## Tech

JSP + JSTL 1.2 + EL (no scriptlets), Servlets 4.0 (`javax.servlet`), Bootstrap 5 via CDN, Ant (NetBeans Web Application), Tomcat 9.

## Project layout

```
src/java/asia/uap/reclaim/
  model/        User, SessionUser, ItemReport, ReportType, RegisterForm, ReportForm
  dao/          UserDAO, ItemReportDAO (per-session, in-memory for M1), SeedData
  util/         Passwords (PBKDF2), SessionData
  filter/       AuthFilter (UTF-8 + login check)
  controller/   Login, Register, Logout, Board, ReportForm, ItemView servlets
web/WEB-INF/pages/               login, register, board, report_form, item
web/WEB-INF/includes/            header, footer
web/css/reclaim.css              theme on top of Bootstrap
scripts/smoke-m1.ps1             acceptance check against a running Tomcat
```

## Checking it

With the app running: `pwsh scripts/smoke-m1.ps1`. The script runs the checks against the criteria in `docs/milestone-1.md`; add `-FilesOnly` for the source-tree ones, which need no server.

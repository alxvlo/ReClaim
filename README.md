# ReClaim — Campus Lost & Found (Milestone 1)

IT1311L — Web and Applications Development and Emerging Technologies, UA&P.

A JSP/Servlet web app where students report lost and found items and search one shared board.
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

As the assignment allows, data is kept in **sessions and application scope**, with no database yet:

- The logged-in user is stored in the `HttpSession`. The session uses a cookie (`JSESSIONID`) and times out after 30 minutes.
- Users and reports are kept in DAO objects stored in application scope (`ServletContext`) by `AppContextListener`.
  They reset whenever Tomcat restarts or the app is redeployed.

Milestone 2 replaces the DAO internals with MySQL. The servlets and JSPs don't change.

## Demo account

Seeded on every start, together with four sample reports:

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
  model/        User, SessionUser, ItemReport, ReportType
  dao/          UserDAO, ItemReportDAO (in-memory for M1)
  util/         Passwords (PBKDF2)
  filter/       AuthFilter (UTF-8 + login check)
  listener/     AppContextListener (seeds data)
  controller/   Login, Register, Logout, Board, ReportForm, ItemView servlets
web/WEB-INF/pages/               login, register, board, report_form, item
web/WEB-INF/includes/            header, footer
scripts/smoke-m1.ps1             acceptance check against a running Tomcat
```

## Checking it

With the app running: `pwsh scripts/smoke-m1.ps1`. The script runs 20 checks against the criteria in `docs/milestone-1.md`.

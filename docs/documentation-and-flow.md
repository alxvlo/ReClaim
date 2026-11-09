# ReClaim — Project Documentation & Flow (Milestone 1)

> **Milestone 1 snapshot.** Storage, accounts and URLs changed in Milestone 2 (MySQL, roles, claims, staff and admin pages). See `docs/milestone-2.md` and `CLAUDE.md` for the current structure; this file is kept as the M1 description.

This document gives an overview of the website's structure, including a general description of each JSP, Servlet, Filter, Model, DAO and utility file, the test account, and the page-by-page flow of the site. For the acceptance criteria and the list of deferred features see `docs/milestone-1.md`.

## 1. Project Overview

ReClaim is a campus lost & found web application for IT1311L (UA&P). Students report items they lost or found, then search a shared board. Milestone 1 covers the core flow only: register, log in, file a report, search the board, view an item.

The application is built with JSP, Servlets and Ant as the build system. It runs on Apache Tomcat 9 (Servlet 4.0, `javax.servlet`) and uses a standard MVC pattern. JSP pages are the view layer, Servlets are the controllers, and plain Java classes (models, DAOs, utilities) hold the backend logic and the data. JSPs use JSTL 1.2 and EL only, with no scriptlets. Styling is Bootstrap 5 (CDN) plus a navy and gold theme in `css/reclaim.css`.

Data is kept in sessions and cookies, with no database yet, as the assignment allows (see section 9). Milestone 2 replaces the DAO internals with MySQL; the servlets and JSPs are meant to stay unchanged.

## 2. Test Account

A demo account is built into the app, so the site can be tried without registering. It is shown together with four sample reports (a blue tumbler, keys on a red lanyard, a student ID, a black folding umbrella).

| Email | Password | Role |
| :---- | :---- | :---- |
| `student@reclaim.test` | `password123` | Student |

Anyone can also create their own account at `/register` with any well-formed email, a first and last name, and a password of at least 8 characters. Every self-registered account is a Student. Staff and Admin roles do not exist until Milestone 2.

Application URL once deployed: `http://localhost:8080/ReClaim/`

## 3. JSP Pages

All views except `index.jsp` sit under `WEB-INF/pages/`, so a browser cannot request them directly; they are reachable only through a servlet forward.

| File | Description |
| :---- | :---- |
| `index.jsp` | Entry point of the site. Redirects to the board (`/app/board`), which sends logged-out visitors on to the login page. |
| `login.jsp` | Login page: email and password form, shows "Invalid email or password." on failure. |
| `register.jsp` | Account creation form: email, first name, last name, password, confirm password. Re-displays what was typed together with the validation errors. |
| `board.jsp` | The lost & found board. Search box (name, description, location), a Lost/Found filter, and a card for each matching report. |
| `report_form.jsp` | Form for filing a lost or found report: type, item name, category, description, optional location, date. |
| `item.jsp` | Detail page for one report: type/category/status badges, description, date, location and "Reported by". |
| `includes/header.jsp` | Under `WEB-INF`. Shared head and navigation bar (shows "Signed in as *name* *role*" and a Log out button, or Log in / Register links), the one-time toast message, and the error list. |
| `includes/footer.jsp` | Under `WEB-INF`. Shared footer and the Bootstrap script that shows the toast. |

## 4. Servlets

| File | URL | Description |
| :---- | :---- | :---- |
| `LoginServlet.java` | `/login` | GET shows the login form (or redirects an already logged-in user to the board). POST checks the email and password and starts the logged-in session. An unknown email and a wrong password get the same message, so the page does not reveal which accounts exist. |
| `RegisterServlet.java` | `/register` | GET shows the form. POST validates it, rejects an email that is already registered, creates the Student account, writes the account cookie, and logs the new user in. |
| `LogoutServlet.java` | `/logout` | POST only. Removes the logged-in user from the session and redirects to the login page with a "logged out" message. |
| `BoardServlet.java` | `/app/board` | Reads the search text and the type filter, asks the DAO for the matching reports, and forwards to `board.jsp`. |
| `ReportFormServlet.java` | `/app/reports/new` | GET shows the report form. POST validates the report, refuses a duplicate the same user already filed, saves it, and redirects to the new item page with a "Report filed" message. |
| `ItemViewServlet.java` | `/app/items/view?id=` | Looks up one report by id and forwards to `item.jsp`. A missing or non-numeric id returns 404. |

Every POST ends in a redirect (Post/Redirect/Get), so refreshing a page never resubmits a form.

## 5. Filters

`AuthFilter.java` — A Java Filter mapped to `/*`. It sets the request encoding to UTF-8 for every request, and it guards everything under `/app/`: a request without a logged-in user in the session is redirected to `/login`. There is only this one filter, so there are no ordering issues between filters.

## 6. Models

| File | Description |
| :---- | :---- |
| `User.java` | Bean for an account: id, email, first and last name, PBKDF2 password hash, role. |
| `SessionUser.java` | The small copy of the user kept in the session: id, name, short name, role. It never holds the password hash. |
| `ItemReport.java` | Bean for a lost or found report: id, reporter, type, item name, category, description, location, date, status (always `OPEN` in Milestone 1). |
| `ReportType.java` | Enum with the two report types, `LOST` and `FOUND`. |
| `RegisterForm.java` | The registration as typed, and its validation rules (valid email up to 120 characters, names required and at most 60 characters, password of at least 8 characters that matches the confirmation). |
| `ReportForm.java` | The report as typed, and its validation rules (type chosen, item name required and at most 100 characters, category from the fixed list, description required and at most 1000 characters, location at most 150, date given and not in the future). |

Validation lives in the two form models, not in the servlets. A servlet builds the form, calls `validate()`, and either re-renders the page with the errors or saves.

## 7. Data Access (DAO)

| File | Description |
| :---- | :---- |
| `UserDAO.java` | Stores and finds accounts by email (case-insensitive). The demo email always counts as taken. |
| `ItemReportDAO.java` | Stores reports, finds one by id, detects a duplicate report, and searches by keyword and type, newest first. |
| `SeedData.java` | The demo account and the four sample reports, kept as constants in code and shown to every session. |

## 8. Utilities

| File | Description |
| :---- | :---- |
| `Passwords.java` | Password hashing with PBKDF2-HMAC-SHA256 and a random salt (JDK only, no library). Rejects a malformed stored hash or an absurd iteration count, because a hash can arrive from a client cookie. |
| `SessionData.java` | Gives each browser session its own `UserDAO` and `ItemReportDAO`, and reads and writes the account cookie described below. |

## 9. Storage: Sessions and Cookies

- **Session.** The logged-in user, and each browser session's own accounts and reports, are held in the `HttpSession` (cookie `JSESSIONID`, 30-minute timeout, cookie-only tracking). Nothing is shared between browsers and nothing is stored in the `ServletContext`. The board is therefore per browser: two browsers do not see each other's reports.
- **Seed data.** The demo account and the four sample reports are constants in code, so every session sees them.
- **Account cookie.** Registering also sets an HttpOnly cookie, `reclaim_acct` (30 days), holding that one account (email, names, password hash). When a new session starts the account is loaded from the cookie, so a returning user can log in after the session has expired. The cookie never holds a role, so an account read from it is always a Student.
- **Limits.** Reports are lost when the session ends. A different browser cannot see another browser's reports. Registering again in the same browser replaces the cookie account. These go away in Milestone 2 with MySQL.

## 10. Website Flow

1. The user opens the site (`index.jsp`), which redirects to `/app/board`. Because the user is not logged in, `AuthFilter` redirects to the login page.
2. A new user opens `register.jsp`, fills in the form, and submits it to `RegisterServlet`. On success the account is created, the account cookie is set, the user is logged in, and the board opens with a welcome message. On a validation error the form is shown again with the errors.
3. An existing user logs in on `login.jsp`; `LoginServlet` checks the credentials, starts the session, and redirects to the board with a "Welcome back" message. On failure the page shows "Invalid email or password."
4. On the board (`BoardServlet` → `board.jsp`) the user searches by keyword and filters by Lost or Found. Each card links to the item page.
5. The user chooses "Report an item" (`report_form.jsp`) and submits the form to `ReportFormServlet`. If valid and not a duplicate, the report is saved and the user is redirected to the item page with a "Report filed" message. Otherwise the form is shown again with the errors.
6. The item page (`ItemViewServlet` → `item.jsp`) shows the full report. An unknown id gives a 404.
7. Every request under `/app/*` passes through `AuthFilter`; if the session has no logged-in user, the filter redirects to `login.jsp`.
8. The user logs out with the navigation bar button (a POST to `LogoutServlet`). The session user is removed and the login page opens with a "logged out" message.

## 11. Build and Run

- **NetBeans:** open the project and choose Run (deploys to the registered Tomcat 9). The app opens at `http://localhost:8080/ReClaim/`.
- **Command line:** `ant clean dist` builds `dist\ReClaim.war`; copy it to `<tomcat>\webapps\`.
- **Check:** with the app running, `pwsh scripts\smoke-m1.ps1` runs the acceptance checks from `docs/milestone-1.md`.

Requirements: JDK 17 or newer, Apache Tomcat 9, Apache NetBeans (Ant web application).

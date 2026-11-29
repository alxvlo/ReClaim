> **Archived 2026-11-29.** The Milestone 1 professor-feedback design and criteria, carried out in October 2026. Kept as history.

# M1 professor-feedback pass: design

Date: 2026-10-11. Status: approved 2026-10-11 ("proceed with the spec"); amended by docs/superpowers/plans/2026-10-11-m1-professor-feedback.md, amendments A to F. Targets Milestone 1 (due 2026-10-11 23:59).

## Purpose

The instructor's general comments from past projects (written about a RateMyProfessor site, so translated to ReClaim here) are applied to the M1 codebase where they fit what already exists. The larger items (claims, admin portal, audit trail) need features that do not exist yet and go to an M2 spec.

Success: the M1 app stores nothing in `ServletContext`, shows who is logged in and in what role, confirms actions with a toast, keeps validation out of the servlets, splits names into first and last, refuses an accidental duplicate report, and looks academic rather than default Bootstrap. `ant clean dist` builds and the smoke script passes.

## Decisions already made with the user

| Decision | Choice | Why |
| :---- | :---- | :---- |
| Target | Small M1 subset now, M2 items listed not built | M1 is due tonight |
| Storage | Move off `ServletContext` to session + cookie | Instructor: "servletcontext is never the place to store data" |
| Split | Reports and users in the session; the registered account in an HttpOnly cookie | A returning user can still log in after the 30-minute session expires |

## Consequences the user accepted

The board is **no longer shared between users**. Each browser session sees the four seeded demo reports plus its own. This is inherent to session storage, not a defect to fix. The demo account (`student@reclaim.test` / `password123`) and the four seeded reports become read-only constants in code, not stored state.

## Design

### Storage

`AppContextListener` is deleted. `UserDAO` and `ItemReportDAO` keep their public method signatures (M2 swaps the bodies for JDBC), but one instance of each now lives per session. A small helper, `SessionData`, returns them from the session, creating them on first use. Servlets call `SessionData.users(req)` and `SessionData.reports(req)` where they call `getServletContext().getAttribute(...)` today. The DAOs, `User` and `ItemReport` become `Serializable` so Tomcat can persist sessions across a clean restart.

`SeedData` holds the demo user and the four seed reports. `ItemReportDAO.search` merges the seeds with the session's own reports. Seed ids are 1-4 and session report ids start at 100, so ids never collide.

Logout stops invalidating the session. It removes only the `currentUser` attribute, so a user's reports survive a logout. Data is lost only when the session times out.

The account cookie `reclaim_acct` holds the base64url encoding of `email`, `firstName`, `lastName` and the PBKDF2 hash. It is set at registration with `HttpOnly`, the context path, and a 30-day lifetime. When `SessionData` first creates the user store for a session, it reads the cookie and preloads that account. The cookie has no role field and an account read from it is always `STUDENT`, because the cookie is client-controlled and must never confer privileges. A malformed cookie is ignored. Each field is base64url-encoded separately and the four are joined with ".". It holds one account, so registering a second account in the same browser replaces it. That limit goes in the docs.

Duplicate-email detection covers the demo email, the session store and the cookie account. A different browser with no cookie can still register an email already used elsewhere. That is inherent to the storage choice and is documented.

`Passwords.verify` returns false for malformed hashes and for iteration counts above the 210,000 that `hash()` produces, because the hash now arrives from a client-controlled cookie.

### Names

`User`, `SessionUser` and the register form use `firstName` and `lastName` (60 characters each, both required). `SessionUser.getName()` returns "First Last" for the navbar. `SessionUser.getShortName()` returns "First L." and is stored as the reporter name on a report, so the item page shows "Reported by Smoke T." and not the full surname.

### Validation in beans

`RegisterForm` and `ReportForm` are JavaBeans built from the trimmed request strings, each with a `validate()` method that returns the error list. `ReportForm` also owns the category list that currently sits in `ReportFormServlet`. The servlets build the bean, call `validate()`, and either re-render or save. The JSPs read `${form.itemName}` and so on, in place of the separate request attributes. Validation rules and messages do not change.

### Who is logged in, and in what mode

The navbar on every page shows "Signed in as First Last" with a role badge (Student, Staff or Admin). No nav links are hidden by role in M1, because every current link is valid for the only role that exists. Role-based link filtering moves to the M2 list.

### Confirmations

Flash messages render as a Bootstrap toast in `header.jsp`, loaded with `bootstrap.bundle.min.js` from the existing CDN. Login sets "Welcome back, First.", logout sets "You have been logged out.", and the existing registration and report-filed messages stay. A flash shows once and is removed. Validation errors stay as inline alerts.

### Duplicate report

`ItemReportDAO` gains `existsDuplicate(reporterId, type, itemName, date)`, comparing the item name case-insensitively. `ReportFormServlet` rejects a match with "You already filed this report." A different date or type is allowed. Post/Redirect/Get already covers an accidental double-click.

### Theme

A new `web/css/reclaim.css` sits on top of Bootstrap: serif headings (`Georgia` stack, no web-font dependency), a navy primary, a gold accent, a parchment page background, quieter cards, and an uppercase small-caps navbar brand. The navy and gold choice is a guess, not an official UA&P palette. Gold text on navy must reach 4.5:1 contrast (`#c9a45c` on `#1b2a49`).

### Docs and scripts

`docs/milestone-1.md` and `CLAUDE.md` currently say "in-memory DAOs in application scope" and describe `AppContextListener`. Both are updated, and the decisions table in `docs/milestone-1.md` records that this storage row supersedes the 2026-10-10 one. The deferred list gains the M2 items below. `scripts/smoke-m1.ps1` is updated, and its check 13 is fixed to scan `web\` instead of `src\main\webapp`.

## Deferred to the M2 spec

Claim button on the item page, a separate admin portal look and feel, administrator and user management with suspension, soft delete with a required reason plus the activity log, edit own report, pagination, sort and filter on admin tables with names shown rather than ids, abuse flagging, one active claim per user per item, "admins cannot file reports", role-based link filtering, an academic term on reports (the "subject and school year" comment, my reading of it), and a decision on whether the account cookie goes away when MySQL arrives.

## Acceptance criteria

Written from the requirements, before implementation. Criteria 1 to 13 are the existing M1 list with the edits noted. 3, 5, 11 and 13 changed. 14 onward are new. "Jar A" and "jar B" are separate cookie jars, meaning separate browsers.

1. Logged out, `GET /app/board` is a 302 to `/login`.
2. `GET /login` is 200 with a login form.
3. *(changed)* In one jar: a wrong password and an unknown email both give 200 and "Invalid email or password."; the correct password gives 302 to the board.
4. Registering with a valid email, first name, last name and matching 8+ character passwords is a 302 to the board, logged in.
5. *(changed)* Registering an email already used **in the same jar** is 200 with "already registered" and creates no second account. Registering `student@reclaim.test` is rejected the same way in a fresh jar.
6. A valid `POST /app/reports/new` is a 302, and `GET /app/board?q=casio` then contains the item name.
7. `GET /app/board?q=zzzz-nothing` does not contain it.
8. A report with a missing item name is 200 with a validation error and nothing is saved.
9. `GET /app/items/view?id=<new id>` is 200 with the description; an unknown id is 404.
10. A description containing `<script>alert(1)</script>` renders escaped.
11. *(changed)* `POST /logout` is a 302, and `GET /app/board` afterwards is a 302 to `/login`.
12. `GET /WEB-INF/pages/board.jsp` is 404.
13. *(changed)* No JSP under `web\` contains `<%` other than `<%@` or `<%--`. The check must fail if the path is wrong, so it asserts the file count is above zero.
14. No Java file under `src\java` calls `getServletContext().getAttribute` or `setAttribute`, and no class with `ServletContextListener` remains. The check flags any use of ServletContext or getServletContext(.
15. Jar A files a report. Jar B's board does not show it but does show the four seeded reports.
16. Jar A registers, files a report, logs out and logs in again in the same jar. The report is still on the board.
17. A new jar holding only the `reclaim_acct` cookie from jar A can log in with the registered password, and the earlier report is not on its board. This stands in for an expired session.
18. A jar holding a garbage `reclaim_acct` value gets a normal 200 login page, not a 500, and cannot log in with it.
19. The `Set-Cookie` header for `reclaim_acct` contains `HttpOnly`.
20. Registering with a blank last name is 200 with "Last name is required." and no account is created. After a valid registration the page contains the full name and a "Student" role badge.
21. The item page for a report filed by "Smoke Tester" shows "Smoke T." as its Reported by value.
22. A password of 7 characters is rejected and 8 is accepted. An item name of 101 characters is rejected and 100 is accepted. A future date is rejected. A first name of 61 characters is rejected and a last name of 60 accepted.
23. Structural: no `errors.add(` appears in `RegisterServlet.java` or `ReportFormServlet.java`.
24. Every `/app/*` page contains "Signed in as" followed by the user's name and role label.
25. The response after a successful login contains "Welcome back"; after logout, the login page contains "logged out"; after filing a report, the item page contains "Report filed". Each message is gone from the next request. The login message is rendered as a Bootstrap toast.
26. Filing the same report twice (same type, item name differing only in case, same date) gives a 200 with "already filed" the second time, and the board has one copy. The same report with a different date is accepted.
27. `GET /css/reclaim.css` is 200 and every page links to it.
28. `CLAUDE.md`, `README.md`, `docs/milestone-1.md` and the Java sources no longer say storage is in application scope (a line that says the old wording was superseded is exempt), and `scripts/smoke-m1.ps1` passes against a running deployment.

**Not checked by the script:** visual layout and the 4.5:1 contrast ratio (a manual look at each page in a browser), toast timing and keyboard behaviour, the claim that a cookie-sourced account can never gain a role (true by construction since the cookie has no role field, confirmed only by reading `SessionData`), and behaviour inside NetBeans' own deploy.

## Verification method

There are no unit tests, and the smoke script needs a running Tomcat. The order is: rewrite the criteria in `docs/milestone-1.md`, extend the smoke script, deploy the **current** build and run the script, then confirm each new check fails with an assertion mismatch and not a crash (some will fail only because the page text differs, which is the right reason). Only then implement. Criteria 14, 23 and 28 are file checks and can run without Tomcat.

## Risks

- Reworking storage and validation on the day of submission leaves little slack. If the build or smoke run is not green by the evening, the fallback is to submit the previous commit (`6f79831`), which is a clean tree.
- The 30-day account cookie holds a password hash in the user's own browser. This is acceptable for a course project and is noted in the docs. It goes away when MySQL arrives.
- A serialization mistake in the DAOs would only show on a Tomcat restart, which the smoke script does not exercise.

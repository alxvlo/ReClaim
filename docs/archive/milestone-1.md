> **Archived 2026-11-29.** Milestone 1 history (submitted 2026-10-11). Current setup: `README.md`; current criteria: `docs/superpowers/specs/2026-11-08-m2-final-design.md`.

# Milestone 1 — MVP (due 2026-10-11 23:59)

> **Superseded in part by Milestone 2 (2026-11-08).** Criteria 15 to 19 and the `ServletContext` wording of 28 describe session and cookie
> storage, which Milestone 2 deleted when the data moved to MySQL; they are retired (not weakened) and replaced by M2-1 and M2-2 in
> `docs/superpowers/specs/2026-11-08-m2-final-design.md`. The other criteria still hold and are checked as "M1-n" by `scripts/smoke-m2.ps1`;
> `scripts/smoke-m1.ps1` was removed because its requests carry no CSRF token. The "Known limits" below describe M1 only.

Assignment: "Build an HTML driven website project using JSP and Servlets. You can use sessions and
cookies as data storage. Submit your war file and your source code export and relevant documentation."

## Decisions (2026-10-10)

| Decision | Choice |
| :---- | :---- |
| Storage | ~~In-memory DAOs in application scope~~ **Superseded 2026-10-11** (instructor: "servletcontext is never the place to store data"): per-session DAOs, seed data as constants, one account mirrored in an HttpOnly cookie. Login in `HttpSession`. MySQL comes in M2: only DAO method bodies change. |
| Scope | Core flow only: register / login / logout, file a lost or found report, board with keyword search + type filter, item view. |
| Project | Package `asia.uap.reclaim` (follows the course sample projects and RateMyProfessor; `DEVELOPMENT-GUIDE.md` updated to match), `javax.servlet` 4.0 + JSTL 1.2, Tomcat 9. |
| Styling | Bootstrap 5 via CDN. |
| Layers | Servlet → DAO for M1 (no service layer yet; no business rules beyond validation). |
| Deferred | Edit/delete own report, My Reports, claims, staff/admin, role filter, CSRF, activity log, Smart Match. Added 2026-10-11 from the instructor's comments: claim button on the item page, a separate admin portal look and feel, administrator and user management with suspension, soft delete with a required reason plus the activity log, pagination, sort and filter on admin tables with names shown rather than ids, abuse flagging, one active claim per user per item, "admins cannot file reports", role-based link filtering, an academic term on reports, and whether the account cookie goes away with MySQL. |

## Acceptance criteria

Written before implementation (original list 2026-10-10, extended 2026-10-11 after instructor feedback; see
`docs/superpowers/specs/2026-10-11-m1-professor-feedback-design.md`). Checked by `scripts/smoke-m1.ps1`
against a running Tomcat; the source-tree checks (13, 14, 23, 28) also run with `-FilesOnly`.
"Jar A" and "jar B" are separate cookie jars, meaning separate browsers.

1. Logged out, `GET /app/board` is a 302 to `/login`.
2. `GET /login` is 200 with a login form.
3. In one jar: a wrong password and an unknown email both give 200 and "Invalid email or password."; the correct password gives 302 to the board.
4. Registering with a valid email, first name, last name and matching 8+ character passwords is a 302 to the board, logged in.
5. Registering an email already used in the same jar (any letter case) is 200 with "already registered" and creates no second account. Registering `student@reclaim.test` is rejected the same way in a fresh jar.
6. A valid `POST /app/reports/new` is a 302, and `GET /app/board?q=casio` then contains the item name.
7. `GET /app/board?q=zzzz-nothing` does not contain it.
8. A report with a missing item name is 200 with a validation error and nothing is saved.
9. `GET /app/items/view?id=<new id>` is 200 with the description; an unknown id is 404.
10. A description containing `<script>alert(1)</script>` renders escaped.
11. `POST /logout` is a 302, and `GET /app/board` afterwards is a 302 to `/login`.
12. `GET /WEB-INF/pages/board.jsp` is 404.
13. No JSP under `web\` contains `<%` other than `<%@` or `<%--`. The check asserts the file count is above zero, so a wrong path fails.
14. No Java file under `src\java` uses `ServletContext` or `getServletContext(`.
15. Jar A files a report. Jar B (logged in as the demo account) does not see it but does see the four seeded reports.
16. Jar A registers, files a report, logs out and logs in again in the same jar. The report is still on the board.
17. A new jar holding only the `reclaim_acct` cookie from jar A can log in with the registered password, and the earlier report is not on its board. This stands in for an expired session.
18. A jar holding a garbage `reclaim_acct` value gets a normal 200 login page, not a 500, and cannot log in with it. This includes a well-formed cookie whose hash is not PBKDF2 and one claiming 1,999,999,999 iterations (which must not hang the server).
19. The `Set-Cookie` header for `reclaim_acct` contains `HttpOnly`.
20. Registering with a blank last name is 200 with "Last name is required." and no account is created. After a valid registration the page contains the full name and a "Student" role badge.
21. The item page for a report filed by "Smoke Tester" shows "Smoke T." as its **Reported by** value.
22. A password of 7 characters is rejected and 8 is accepted. A first name of 61 characters is rejected and a last name of 60 accepted. An item name of 101 characters is rejected and 100 is accepted. A future date is rejected.
23. No `errors.add(` appears in `RegisterServlet.java` or `ReportFormServlet.java`.
24. Every `/app/*` page contains "Signed in as" followed by the user's name and role label.
25. After a successful login the next page contains "Welcome back" in a Bootstrap toast; after logout the login page contains "logged out"; after filing a report the item page contains "Report filed". Each message is gone from the request after.
26. Filing the same report twice (same type, item name differing only in case, same date) gives a 200 with "already filed" the second time, and the board has one copy. The same report with a different date, or as the other type, is accepted.
27. `GET /css/reclaim.css` is 200 and every page links to it.
28. `CLAUDE.md`, `README.md`, `docs/milestone-1.md` and the Java sources no longer say storage is in application scope (a line that says the old wording was superseded is exempt), and `scripts/smoke-m1.ps1` passes against a running deployment.
29. *(added 2026-10-12, a bug found in the 2026-10-11 review)* A password registered with leading and trailing spaces can log in with the same text typed again, and with the spaces left off. Registration and login treat the password the same way (both trim).

Not checked by the script: visual layout and the 4.5:1 contrast ratio (a manual look at each page in a browser), toast timing and
keyboard behaviour, accented names surviving the cookie round trip (manual), the claim that a cookie-sourced account can never gain a
role (true by construction: the cookie has no role field; confirmed by reading `SessionData`), a clean Tomcat restart keeping sessions
(manual, Task 3), and behaviour inside NetBeans' own deploy.

## Known limits of the M1 storage

- The board is per browser session. A different browser sees the four seeded reports and its own, nothing else.
- Logout keeps the session, so a second account that logs in on the same browser session sees the first account's reports.
- The account cookie holds one account; registering again in the same browser replaces it. It holds the PBKDF2 hash (acceptable for a course project, gone with MySQL). It has no `Secure` or `SameSite` attribute because the app runs on plain `http://localhost`.
- A different browser with no cookie can register an email already used elsewhere.
- Sessions survive a clean Tomcat restart only if Tomcat shuts down gracefully; a crash loses them (the cookie account still lets the user log in, but their reports are gone).
- Passwords are trimmed at registration and at login (fixed 2026-10-12; before that a password with leading or trailing spaces registered but could not log in), so a password cannot begin or end with a space.

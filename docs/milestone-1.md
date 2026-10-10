# Milestone 1 — MVP (due 2026-10-11 23:59)

Assignment: "Build an HTML driven website project using JSP and Servlets. You can use sessions and
cookies as data storage. Submit your war file and your source code export and relevant documentation."

## Decisions (2026-10-10)

| Decision | Choice |
| :---- | :---- |
| Storage | In-memory DAOs in application scope (lost on restart) + login in `HttpSession`. MySQL comes in M2: only DAO method bodies change. |
| Scope | Core flow only: register / login / logout, file a lost or found report, board with keyword search + type filter, item view. |
| Project | Package `asia.uap.reclaim` (follows the course sample projects and RateMyProfessor; `DEVELOPMENT-GUIDE.md` updated to match), `javax.servlet` 4.0 + JSTL 1.2, Tomcat 9. |
| Styling | Bootstrap 5 via CDN. |
| Layers | Servlet → DAO for M1 (no service layer yet; no business rules beyond validation). |
| Deferred | Edit/delete own report, My Reports, claims, staff/admin, role filter, CSRF, activity log, Smart Match. |

## Acceptance criteria

Written before implementation. Checked by `scripts/smoke-m1.ps1` against a running Tomcat.

1. Logged out, `GET /app/board` → 302 redirect to `/login`.
2. `GET /login` → 200 with a login form.
3. Login with a wrong password → 200 and "Invalid email or password." The same message for an unknown email.
4. Register with a valid email, a name, and matching passwords of 8+ characters → 302 to the board, now logged in.
5. Register with an already-used email → 200 with an error. No second account is created.
6. Logged in, `POST /app/reports/new` with all required fields → 302 (Post/Redirect/Get). Then `GET /app/board?q=casio` contains the item name.
7. `GET /app/board?q=zzzz-nothing` does not contain it.
8. Report with a missing item name → 200 with a validation error. Nothing is saved.
9. `GET /app/items/view?id=<new id>` → 200 with the description. An unknown id → 404.
10. A description containing `<script>alert(1)</script>` renders escaped (`&lt;script&gt;`).
11. `POST /logout`, then `GET /app/board` → 302 to `/login`.
12. JSPs live only under `WEB-INF/pages`. `GET /WEB-INF/pages/board.jsp` → 404.
13. No scriptlets: no `<%` other than `<%@` directives in any JSP.

Unchecked by the script: visual layout, behaviour inside NetBeans' own deploy.

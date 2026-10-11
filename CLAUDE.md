# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## What this is

ReClaim: campus lost & found web app for IT1311L (UA&P), JSP/Servlet on Tomcat 9. Three submissions: Milestone 1 (current, due 2026-10-11), Milestone 2, Final. Roles: Student, Staff, Admin. Core flow: report → search → claim → verify → resolve.

**Project docs live outside this repo** in `C:\Users\alxvlo\Documents\NetBeansProjects\ReClaim-Project-Details\`. Read them before designing anything beyond M1:

- `HANDOVER.md`: start here (constraints, decisions and why, what's next).
- `DEVELOPMENT-GUIDE.md`: canonical for *how*. Planned schema, URL map (§8), security (§9), business rules and where each is enforced (§10), Smart Match integration (§11).
- `ReClaim-Project-Details-v2.md`: canonical for *what/why*. The original `ReClaim-Project-Details.md` is frozen; don't edit it.
- `smartmatch-poc/`: working AI Smart Match proof of concept (Java package `asia.uap.reclaim.smartmatch`, Gson only), to be copied in for the final submission.

When the guide and proposal disagree, the proposal wins on features, the guide wins on implementation.

## Commands

```powershell
ant clean dist                         # builds dist\ReClaim.war (the submission artifact); NetBeans: Clean and Build
copy dist\ReClaim.war <tomcat>\webapps\
pwsh scripts\smoke-m1.ps1              # acceptance checks against a RUNNING app at http://localhost:8080/ReClaim
pwsh scripts\smoke-m1.ps1 -BaseUrl http://localhost:8080/ReClaim
pwsh scripts\smoke-m1.ps1 -FilesOnly   # source-tree checks only, no server needed
```

In NetBeans: right-click → Run (deploys to the registered Tomcat 9). There are no unit tests and no linter; `smoke-m1.ps1` is the only check, and it needs the app already deployed and running. It registers a throwaway user per run.

## Hard constraints

- **`javax.servlet.*`, never `jakarta.*`.** Tomcat 9 = Servlet 4.0. A `jakarta` import or a JSTL 3.0 JAR breaks the app.
- JSTL 1.2 (`http://java.sun.com/jsp/jstl/core` URIs). JSTL is bundled in the WAR via `web/WEB-INF/lib`; the servlet API comes from Tomcat.
- JSPs: JSTL + EL only, **no scriptlets** (`<%@` directives are fine). User text goes through `<c:out>`/`fn:escapeXml`.
- JDK 17+ (`javac.source`/`javac.target` 17 in `nbproject/project.properties`). Ant (NetBeans Web Application) is canonical; this project superseded `ReClaim-Maven` on 2026-10-11.
- No dependency manager: JARs live in `web/WEB-INF/lib/` (currently only `jstl-1.2.jar`). The servlet API comes from the Tomcat 9 server library, so never add it there.
- No paid services or credit cards. AI calls (later) are server-side only and must never send personal data.
- Never commit `META-INF/context.xml` once it holds a DB password, or `smartmatch.properties` (API key); commit `.example` versions.

## Naming (follows the course samples and RateMyProfessor, not the guide)

Root package `asia.uap.reclaim` with `controller` (servlets), `dao`, `model`, `filter`, `util`. JSPs in `WEB-INF/pages/` named snake_case (`report_form.jsp`); shared header/footer in `WEB-INF/includes/`. Classes are noun + role (`UserDAO`, `LoginServlet`, `AuthFilter`), models have no `Bean` suffix.

## Architecture (M1 as built)

Request path: `AuthFilter` (`/*`, sets UTF-8; `/app/*` requires a `currentUser` session attribute else redirects to `/login`) → servlet → DAO → forward to a JSP under `WEB-INF/pages/` (so JSPs are only reachable via a servlet). All servlets use `@WebServlet`; `web.xml` only sets the 30-minute cookie-only session.

- **Servlet → DAO directly in M1.** There is no service layer yet. The guide's target is Servlet → Service → DAO, with business rules and the activity-log write in the service on one transaction; introduce services in M2 when claims arrive.
- **Storage is per browser session, never shared and never in `ServletContext`.** `SessionData` (util) gives each session its own `UserDAO` / `ItemReportDAO` (created on first use, `Serializable`). The demo account (`student@reclaim.test` / `password123`) and four reports are constants in `SeedData`, merged into every search; session report ids start at 100, session user ids at 100. Registration also sets an HttpOnly `reclaim_acct` cookie (30 days) holding that one account (email, names, PBKDF2 hash, never a role: an account read from it is always STUDENT), preloaded when a new session starts so a returning user can log in after the session expires. Logout removes only `currentUser`; data is lost when the session times out. M2 replaces DAO method bodies with MySQL/JDBC (JNDI pool via `META-INF/context.xml`) and the cookie goes away; servlets and JSPs are meant to stay unchanged, so keep DAO signatures stable.
- **Validation lives in `RegisterForm` / `ReportForm`** (model), not in servlets. A servlet builds the bean, calls `validate()`, and re-renders with `${form.*}` or saves.
- `SessionUser` (id, name, role) is what goes into the session, never the full `User` with the password hash. Passwords use PBKDF2 in `util/Passwords`.
- Every `doPost` ends in `sendRedirect` (Post/Redirect/Get).
- Layout is shared via `WEB-INF/includes/header.jsp` and `footer.jsp`.

## Conventions and traps

- `docs/milestone-1.md` holds the written acceptance criteria and the deferred list (edit/delete report, My Reports, claims, staff/admin, roles, CSRF, activity log, Smart Match). Update it, and the smoke script, when criteria change; don't quietly drop a check.
- `fmt:formatDate` doesn't handle `java.time` types. Format in the servlet or via a getter.
- Planned URL prefixes: `/app/*` any user, `/staff/*` STAFF, `/admin/*` ADMIN. Admins don't decide claims. Enforce in the servlet/service as well as hiding buttons.
- Planned claim approval locks the item row, then the claim row (`FOR UPDATE`) in that order to avoid deadlocks.
- Conventional Commits; branches `<type>/<short-desc>`. Don't push or open PRs without asking.

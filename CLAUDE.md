# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## What this is

ReClaim: campus lost & found web app for IT1311L (UA&P), JSP/Servlet on Tomcat 9 with MySQL. Three submissions: Milestone 1 (submitted 2026-10-11), Milestone 2 (submitted 2026-11-08), Final (Smart Match). Roles: Student, Staff, Admin. Core flow: report → search → claim → verify → resolve.

**Project docs outside this repo** are in `C:\Users\alxvlo\Documents\NetBeansProjects\ReClaim-Project-Details\`:

- `ReClaim-Project-Details-v2.md`: canonical for *what/why* (features, Smart Match design, evaluation numbers in §6.10 D and §6.12). The original `ReClaim-Project-Details.md` is frozen; don't edit it.
- `References\`: the course material and **the model for how code should look**: `sampleCode\` (bobbit, database-basics, cookieproject), `Lectures\` (no scriptlets, filters, sessions, JDBC) and `RateMyProfessor\` (an earlier class project: controller/dao/model/filter/util packages, servlets that call DAOs directly, one AI client class). Prefer their patterns over new abstractions.
- `smartmatch-poc\`: the original Smart Match proof of concept (copied into `src/java/asia/uap/reclaim/smartmatch` and since simplified).
- `HANDOVER.md` and `DEVELOPMENT-GUIDE.md` were no longer in that folder on 2026-11-29; older docs and commits still mention them.

## Commands

```powershell
ant clean dist                         # builds dist\ReClaim.war (the submission artifact); NetBeans: Clean and Build
pwsh scripts\smoke-m2.ps1              # acceptance checks against a RUNNING app at http://localhost:8080/ReClaim (needs MySQL)
pwsh scripts\smoke-m2.ps1 -FilesOnly   # source-tree checks only, no server needed
pwsh scripts\selftest-smartmatch.ps1   # Smart Match F2-F6, F8 and LiveEval's E6/E10 against a fake AI server (JDK only, no Tomcat or MySQL)
pwsh scripts\configure-tomcat.ps1      # one-time: MySQL driver into <tomcat>\lib + jdbc/reclaim pool in <tomcat>\conf\context.xml (hidden password prompt)
```

Setup (database, Tomcat, AI key) is in `README.md`; deploying to Escriva and the live demo are `docs/demo-setup.md` and `docs/demo-script.md`. In NetBeans: right-click → Run (deploys to the registered Tomcat 9). There are no unit tests and no linter; `smoke-m2.ps1` is the gate (it includes the surviving M1 checks as "M1-n"), and it needs the app deployed and running with the database up. It registers throwaway users and files throwaway reports in the database on every run, and moves the real `<tomcat>\conf\smartmatch.properties` aside while it runs (never stop it part-way).

## Hard constraints

- **`javax.servlet.*`, never `jakarta.*`.** Tomcat 9 = Servlet 4.0. A `jakarta` import or a JSTL 3.0 JAR breaks the app.
- JSTL 1.2 (`http://java.sun.com/jsp/jstl/core` URIs). JSTL is bundled in the WAR via `web/WEB-INF/lib`; the servlet API comes from Tomcat.
- JSPs: JSTL + EL only, **no scriptlets** (`<%@` directives are fine). User text goes through `<c:out>`/`fn:escapeXml`.
- JDK 17+ (`javac.source`/`javac.target` 17 in `nbproject/project.properties`). Ant (NetBeans Web Application) is canonical; this project superseded `ReClaim-Maven` on 2026-10-11.
- No dependency manager: JARs live in `web/WEB-INF/lib/` (`jstl-1.2.jar`, `gson-2.13.1.jar`; Gson is also on the Ant compile classpath via `file.reference` in `nbproject/project.properties`). The servlet API comes from the Tomcat 9 server library, so never add it there.
- No paid services or credit cards. **Adviser rule: no AI model runs inside Java or on our server.** Smart Match calls a remote API (Gemini, OpenAI-compatible REST) and every call goes through `AiGovernor`. Calls are server-side only and never carry a name, email or user id (`Report` and `MatchDAO` hold item attributes only). Never add LangChain4j, ONNX, DJL or Ollama (smoke check F1).
- Never commit `META-INF/context.xml` once it holds a DB password, or `smartmatch.properties` (API key); commit `.example` versions.
- A backslash followed by `u` in a Java comment (for example a Windows path `src\java\asia\uap`) is read as a unicode escape and breaks the build. Use forward slashes in comments.

## Naming (follows the course samples and RateMyProfessor)

Root package `asia.uap.reclaim` with `controller` (servlets), `dao`, `model`, `filter`, `util`, `smartmatch` (the AI pipeline) and `service` (only `SmartMatchService`, the background matcher). JSPs in `WEB-INF/pages/` named snake_case (`report_form.jsp`); shared header/footer in `WEB-INF/includes/`. Classes are noun + role (`UserDAO`, `LoginServlet`, `AuthFilter`), models have no `Bean` suffix.

## Architecture (as built, after the 2026-11-29 simplification pass)

Request path: `AuthFilter` (`/*`: UTF-8, then a CSRF token check on every POST, then for `/app/*`, `/staff/*`, `/admin/*` a login check and a per-request read of the user's role and suspension state from MySQL; `/staff/*` needs STAFF, `/admin/*` needs ADMIN, else 403; an `SQLException` anywhere below, alone or inside a `ServletException`, becomes a 503 page) → servlet (`controller`), which checks the rules and calls the stateless DAOs (`dao`, every method takes the `Connection`) → forward to a JSP under `WEB-INF/pages/` (so JSPs are only reachable via a servlet). There is no service layer for the core (criterion P1, as in RateMyProfessor). All servlets use `@WebServlet`; several URLs share one servlet and switch on `getServletPath()` (`ClaimServlet`, `StaffServlet`, `AdminServlet`). `web.xml` sets the 30-minute cookie-only session and the 403/404/500/503 error pages (`pages/error.jsp`).

- **Storage is MySQL** (schema in `db/schema.sql`), reached through the Tomcat JNDI pool `jdbc/reclaim`. The pool is defined in `<tomcat>\conf\context.xml` by `scripts/configure-tomcat.ps1`, never in the repo or the WAR, and the MySQL driver lives in `<tomcat>\lib`. Nothing per-user is kept in the session except `currentUser` (`SessionUser`), the CSRF token and one-shot flash messages. Nothing is stored in `ServletContext`. Users are suspended, never deleted; reports are soft-deleted (status REMOVED plus a reason); there is no `DELETE FROM item_reports` or `users` anywhere.
- **Servlets own the rules, and write their transactions out in the course style** (criterion P5, the bobbit `PostThread` pattern): `c = Db.connect(); c.setAutoCommit(false);` the change and its `activity_logs` row, `c.commit();` then `catch (RuleException e) { Db.rollback(c); ...show the message }`, `catch (SQLException e) { Db.rollback(c); throw new ServletException(e); }`, `finally { Db.close(c); }`. Reads use `try (Connection c = Db.connect()) { ... }`. No lambdas, no `Db.tx` (it was removed on 2026-11-29 at the user's request: "code that's more explainable and closer to the course-style"). Owner-only edits put the rule in the SQL `WHERE` (`reporter_id = ? AND status = 'OPEN'`). `Web.item(c, req, id)` loads a report as the current user may see it (removed reports are hidden from students).
- **Claim approval locks the item row, then the claim row** (`FOR UPDATE`, in `StaffServlet.lock`), so two staff on one item queue instead of deadlocking.
- **Validation lives in the form beans** (`RegisterForm`, `ReportForm`, `ClaimForm`), not in servlets. A servlet builds the bean, calls `validate()`, and re-renders with `${form.*}` or saves.
- `SessionUser` (id, name, role, `isStudent/isStaff/isAdmin`) is what goes into the session, never the full `User` with the password hash. Passwords use PBKDF2 in `util/Passwords`.
- Tables (accounts, reports, claims, logs) are paged, sorted and filtered through `util/TableParams` (sort keys are a whitelist map, never request text in SQL) and `util/Page`; `includes/pager.jsp` renders the pager.
- Every `doPost` ends in `sendRedirect` (Post/Redirect/Get), except a failed form, which re-renders. Every form needs `<input type="hidden" name="_csrf" value="${sessionScope.csrf}">`.
- Layout is shared via `WEB-INF/includes/header.jsp` (role-based nav links) and `footer.jsp`.

## Conventions and traps

- `README.md` says how to set up and what exists; `docs/documentation-and-flow.md` describes every file and the page flow; the criteria are in `docs/superpowers/specs/2026-11-08-m2-final-design.md`. Superseded docs are in `docs/archive/`. Update the spec and `scripts/smoke-m2.ps1` together when criteria change; don't quietly drop a check.
- `fmt:formatDate` doesn't handle `java.time` types, and `fmt:formatNumber` only pads (`minIntegerDigits`) when the request sends `Accept-Language`. Format in a getter instead (`getDateDisplay`, `getRef`).
- Admins don't file reports and don't decide claims: enforced in `AuthFilter` (URL prefix) and the servlet, not only by hiding buttons.
- The custody desk text ("Where to go") is the `reclaim.desk` context-param in `web.xml`; an empty value hides it. `item.jsp` shows its "What happens next" card by reading the flash `Report filed.` before `header.jsp` removes it, so keep that wording. Item-page text must never say "Verified at" unless the item is verified, nor "Possible matches" outside the AI panel: smoke M2-18 and F11/F13 grep for those (case-insensitive).
- MySQL FULLTEXT: words under 3 characters are not indexed, so `ItemReportDAO.search` falls back to `LIKE` for those queries.
- A `conf\Catalina\localhost\ReClaim.xml` descriptor left by NetBeans overrides the WAR in `webapps`. Its docBase should be this project's `build\web`.
- Conventional Commits; branches `<type>/<short-desc>`. Don't push or open PRs without asking.

## Smart Match (Final, as built)

Filing or editing a report calls `SmartMatchService.submit(id)` after the commit; that only enqueues. One daemon worker (queue of 50, a full queue drops the job, staff press "Find matches again" on the item page) embeds the report, shortlists by cosine and asks the ranking model, then upserts suggestions for both reports of the pair (`match_suggestions`, `uq_pair`). The pure pipeline is `smartmatch/`: `GeminiClient` is the only class that makes HTTP requests (criterion P2), `AiGovernor` is in front of every call, `MatchService` shortlists and validates, `Report` is the PII boundary. DB access is `MatchDAO`; the panel is `match_panel.jsp` (AI text goes through `<c:out>`). Nothing in `smartmatch` imports `dao`/`Db` (smoke E5).

- **Config is `<tomcat>\conf\smartmatch.properties`**, outside the repo (copy `smartmatch.properties.example`): one `baseUrl` and one `apiKey` for both models, `embed.model`, `embed.dimensions`, `rank.model`, the governor settings and `search.reserve` (criterion P4). It is re-read when its modification time changes, so adding or removing a key needs no restart (editing it resets the governor's counters). No usable key means Smart Match is off: no panel, nothing else changes (F13).
- **`AiGovernor`** is shared by embedding and ranking: one call per `call.delay.ms`, a daily cap (`daily.cap`), a cool-down after a 429/503 (the `Retry-After`, else `cool.default.ms`). A refused call makes no request and takes the same path as a failed one. Counters are in memory.
- Embedding is skipped when `embedding_hash` (SHA-256 of the canonical text) is unchanged; ranking is skipped when there are no candidates with a vector.
- **Smart Search** (`/app/search`, `SearchServlet`, `search.jsp`; navbar tab for every role plus a "describe it" box on the board; criteria S1 to S8): a student describes an item (text, lost/found, where, when) and gets the 10 closest OPEN reports of the other kind. `SmartMatchService.embedSearch` makes ONE embedding call per new text before any database connection is taken (`Report.searchText` builds it; an in-memory LRU of 200 makes repeats free); `SmartMatchService.closest` then compares it by cosine with the stored vectors, no ranking call; "when" keeps reports within 14 days. It returns null, and the servlet shows keyword matches (`ItemReportDAO.Query.anyWord`, FULLTEXT any word, by relevance) under a note, when the AI is off, refused, failing, or `daily.cap - used <= search.reserve` (default 20). "File it as a report" pre-fills `/app/reports/new`.
- `/app/matches?itemId=` (panel fragment) and the panel on the item page are for the owner, staff and admin only. `/admin/smartmatch` is a read-only status page (calls today, cool-down, queue high-water mark, dropped); POST is 405 (P3).
- `smartmatch/FakeAiServer` is test infrastructure for `smoke-m2.ps1`, which writes a temporary `smartmatch.properties` into `-TomcatConf` and puts the real one back afterwards.
- **Evaluation** is `LiveEval`, command line only (the in-browser run was removed on 2026-11-29; criteria E1 to E4, E9 and F15 retired): 120 sample reports (`smartmatch/pairs.json`, `distractors.json`), about 180 calls through the same `AiGovernor`, waits out a cool-down and retries that query once. It never reads `item_reports`. `db/seed-demo.sql` loads the same 120 reports as optional demo data.
- F14 clean run done 2026-11-09: Recall@10 100%, Recall@3 78.3% (target 90%, missed), precision 100% (47/47), 0 fallbacks; recorded in proposal v2 §6.10 D/§6.12. All 13 Recall@3 misses were ranker abstentions (no row ≥ 60 confidence). **Latency still needs a run:** that run's p50/p95 were the governor's spacing. `LiveEval` now records `AiGovernor.lastCallMs()`, the request alone (E10). The run needs a day with about 180 calls left.

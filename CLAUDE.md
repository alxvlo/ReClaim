# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## What this is

ReClaim: campus lost & found web app for IT1311L (UA&P), JSP/Servlet on Tomcat 9 with MySQL. Three submissions: Milestone 1 (submitted 2026-10-11), Milestone 2 (current, due 2026-11-08), Final (Smart Match, see `docs/superpowers/specs/2026-11-08-m2-final-design.md`). Roles: Student, Staff, Admin. Core flow: report → search → claim → verify → resolve.

**Project docs live outside this repo** in `C:\Users\alxvlo\Documents\NetBeansProjects\ReClaim-Project-Details\`. Read them before designing anything beyond M1:

- `HANDOVER.md`: start here (constraints, decisions and why, what's next).
- `DEVELOPMENT-GUIDE.md`: canonical for *how*. Planned schema, URL map (§8), security (§9), business rules and where each is enforced (§10), Smart Match integration (§11).
- `ReClaim-Project-Details-v2.md`: canonical for *what/why*. The original `ReClaim-Project-Details.md` is frozen; don't edit it.
- `smartmatch-poc/`: working AI Smart Match proof of concept (Java package `asia.uap.reclaim.smartmatch`, Gson only), now copied into this repo (`src/java/asia/uap/reclaim/smartmatch`).

When the guide and proposal disagree, the proposal wins on features, the guide wins on implementation.

## Commands

```powershell
ant clean dist                         # builds dist\ReClaim.war (the submission artifact); NetBeans: Clean and Build
copy dist\ReClaim.war <tomcat>\webapps\
pwsh scripts\smoke-m2.ps1              # acceptance checks against a RUNNING app at http://localhost:8080/ReClaim (needs MySQL)
pwsh scripts\smoke-m2.ps1 -BaseUrl http://localhost:8080/ReClaim
pwsh scripts\smoke-m2.ps1 -FilesOnly   # source-tree checks only, no server needed
pwsh scripts\selftest-smartmatch.ps1   # Smart Match F2-F8 and evaluation run E1-E4/E6 against a fake AI server: governor, no-wasted-calls rules, failure handling (JDK only, no Tomcat or MySQL)
pwsh scripts\configure-tomcat.ps1      # one-time: MySQL driver into <tomcat>\lib + jdbc/reclaim pool in <tomcat>\conf\context.xml (hidden password prompt)
```

Database setup is in `docs/milestone-2.md` (`db/setup-local.sql`, `db/schema.sql`, `db/seed.sql`, run as MySQL root). In NetBeans: right-click → Run (deploys to the registered Tomcat 9). There are no unit tests and no linter; `smoke-m2.ps1` is the only check (it includes the surviving M1 checks as "M1-n"), and it needs the app deployed and running with the database up. It registers throwaway users and files throwaway reports in the database on every run.

## Hard constraints

- **`javax.servlet.*`, never `jakarta.*`.** Tomcat 9 = Servlet 4.0. A `jakarta` import or a JSTL 3.0 JAR breaks the app.
- JSTL 1.2 (`http://java.sun.com/jsp/jstl/core` URIs). JSTL is bundled in the WAR via `web/WEB-INF/lib`; the servlet API comes from Tomcat.
- JSPs: JSTL + EL only, **no scriptlets** (`<%@` directives are fine). User text goes through `<c:out>`/`fn:escapeXml`.
- JDK 17+ (`javac.source`/`javac.target` 17 in `nbproject/project.properties`). Ant (NetBeans Web Application) is canonical; this project superseded `ReClaim-Maven` on 2026-10-11.
- No dependency manager: JARs live in `web/WEB-INF/lib/` (`jstl-1.2.jar`, `gson-2.13.1.jar`; Gson is also on the Ant compile classpath via `file.reference` in `nbproject/project.properties`). The servlet API comes from the Tomcat 9 server library, so never add it there.
- No paid services or credit cards. **Adviser rule: no AI model runs inside Java or on our server.** Smart Match calls a remote API (Gemini, OpenAI-compatible REST) and every call goes through `AiGovernor`. Calls are server-side only and never carry a name, email or user id (`Report` and `MatchDAO` hold item attributes only). Never add LangChain4j, ONNX, DJL or Ollama (smoke check F1).
- Never commit `META-INF/context.xml` once it holds a DB password, or `smartmatch.properties` (API key); commit `.example` versions.

## Naming (follows the course samples and RateMyProfessor, not the guide)

Root package `asia.uap.reclaim` with `controller` (servlets), `service`, `dao`, `model`, `filter`, `util`. JSPs in `WEB-INF/pages/` named snake_case (`report_form.jsp`); shared header/footer in `WEB-INF/includes/`. Classes are noun + role (`UserDAO`, `LoginServlet`, `AuthFilter`), models have no `Bean` suffix.

## Architecture (M2 as built)

Request path: `AuthFilter` (`/*`: UTF-8, then a CSRF token check on every POST, then for `/app/*`, `/staff/*`, `/admin/*` a login check and a per-request read of the user's role and suspension state from MySQL; `/staff/*` needs STAFF, `/admin/*` needs ADMIN, else 403; a `DbException` anywhere below becomes a 503 page) → servlet (`controller`) → service (`service`) → stateless DAOs (`dao`, every method takes the `Connection`) → forward to a JSP under `WEB-INF/pages/` (so JSPs are only reachable via a servlet). All servlets use `@WebServlet`; several URLs share one servlet and switch on `getServletPath()` (`ClaimServlet`, `StaffServlet`, `AdminServlet`). `web.xml` sets the 30-minute cookie-only session and the 403/404/500/503 error pages (`pages/error.jsp`).

- **Storage is MySQL** (schema in `db/schema.sql`), reached through the Tomcat JNDI pool `jdbc/reclaim`. The pool is defined in `<tomcat>\conf\context.xml` by `scripts/configure-tomcat.ps1`, never in the repo or the WAR, and the MySQL driver lives in `<tomcat>\lib`. Nothing per-user is kept in the session except `currentUser` (`SessionUser`), the CSRF token and one-shot flash messages. Nothing is stored in `ServletContext`. Users are suspended, never deleted; reports are soft-deleted (status REMOVED plus a reason); there is no `DELETE FROM item_reports` or `users` anywhere.
- **Services own the rules** (`ReportService`, `ClaimService`, `AccountService`). Each public method is one `Db.tx(...)`: the change and its `activity_logs` row use the same connection, so they commit or roll back together. A rule failure is a `RuleException` (message is for the user); servlets catch it and re-render the form or flash an error. Owner-only edits put the rule in the SQL `WHERE` (`reporter_id = ? AND status = 'OPEN'`).
- **Claim approval locks the item row, then the claim row** (`FOR UPDATE`, in `ClaimService.lock`), so two staff on one item queue instead of deadlocking.
- **Validation lives in the form beans** (`RegisterForm`, `ReportForm`, `ClaimForm`), not in servlets. A servlet builds the bean, calls `validate()`, and re-renders with `${form.*}` or saves.
- `SessionUser` (id, name, role) is what goes into the session, never the full `User` with the password hash. Passwords use PBKDF2 in `util/Passwords`.
- Tables (accounts, reports, claims, logs) are paged, sorted and filtered through `util/TableParams` (sort keys are a whitelist map, never request text in SQL) and `util/Page`; `includes/pager.jsp` renders the pager.
- Every `doPost` ends in `sendRedirect` (Post/Redirect/Get), except a failed form, which re-renders. Every form needs `<input type="hidden" name="_csrf" value="${sessionScope.csrf}">`.
- Layout is shared via `WEB-INF/includes/header.jsp` (role-based nav links) and `footer.jsp`.

## Conventions and traps

- `docs/milestone-2.md` says how to set up and what exists; the criteria are in `docs/superpowers/specs/2026-11-08-m2-final-design.md`. `docs/milestone-1.md` is kept as history (its storage criteria 15 to 19 are retired). Update the spec and `scripts/smoke-m2.ps1` together when criteria change; don't quietly drop a check.
- `fmt:formatDate` doesn't handle `java.time` types. Format in the servlet or via a getter.
- Admins don't file reports and don't decide claims: enforced in `AuthFilter` (URL prefix), the servlet and the service, not only by hiding buttons.
- The custody desk text ("Where to go") is the `reclaim.desk` context-param in `web.xml`; an empty value hides it. `item.jsp` shows its "What happens next" card by reading the flash `Report filed.` before `header.jsp` removes it, so keep that wording. Item-page text must never say "Verified at" unless the item is verified, nor "Possible matches" outside the AI panel: smoke M2-18 and F11/F13 grep for those (case-insensitive).
- MySQL FULLTEXT: words under 3 characters are not indexed, so `ItemReportDAO.search` falls back to `LIKE` for those queries.
- A `conf\Catalina\localhost\ReClaim.xml` descriptor left by NetBeans overrides the WAR in `webapps`. Its docBase should be this project's `build\web`.
- Conventional Commits; branches `<type>/<short-desc>`. Don't push or open PRs without asking.

## Smart Match (Final, as built)

Filing or editing a report calls `SmartMatchService.submit(id)` after the commit; that only enqueues. One daemon worker (queue of 50, a full queue drops the job, staff press "Find matches again" on the item page) embeds the report, shortlists by cosine and asks the ranking model, then upserts suggestions for both reports of the pair (`match_suggestions`, `uq_pair`). The pure pipeline is `smartmatch/` (`MatchService`, `AiGovernor`, `OpenAiCompat`, `Compat*Provider`, `Report` is the PII boundary); DB access is `MatchDAO`; the panel is `match_panel.jsp` (AI text goes through `<c:out>`).

- **Config is `<tomcat>\conf\smartmatch.properties`**, outside the repo (copy `smartmatch.properties.example`). It is re-read when its modification time changes, so adding or removing a key needs no restart (editing it resets the governor's counters). No usable key means Smart Match is off: no panel, nothing else changes (F13).
- **`AiGovernor`** is shared by embedding and ranking: one call per `call.delay.ms`, a daily cap (`daily.cap`), a cool-down after a 429/503 (the `Retry-After`, else `cool.default.ms`). A refused call makes no request and takes the same path as a failed one. Counters are in memory.
- Embedding is skipped when `embedding_hash` (SHA-256 of the canonical text) is unchanged; ranking is skipped when there are no candidates with a vector.
- **Smart Search** (`/app/search`, `SearchServlet`, `search.jsp`; navbar tab for every role plus a "describe it" box on the board; criteria S1 to S8): a student describes an item (text, lost/found, where, when) and gets the 10 closest OPEN reports of the other kind. `SmartMatchService.search` makes ONE embedding call per new text (`Report.searchText` builds it; an in-memory LRU of 200 makes repeats free), cosine against the stored vectors, no ranking call; "when" keeps reports within 14 days. It returns null, and the servlet shows keyword matches (`ItemReportDAO.Query.anyWord`, FULLTEXT any word, by relevance) under a note, when the AI is off, refused, failing, or `daily.cap - used <= search.reserve` (default 20). "File it as a report" pre-fills `/app/reports/new`.
- `/app/matches?itemId=` (panel fragment) and the panel on the item page are for the owner, staff and admin only. `/admin/smartmatch` is a read-only status page (calls today, cool-down, queue high-water mark, dropped).
- `smartmatch/FakeAiServer` is test infrastructure for `smoke-m2.ps1`, which writes a temporary `smartmatch.properties` into `-TomcatConf` and removes it afterwards. `LiveEval` (needs a real key) is for F14/F15.
- **Evaluation run** (`/admin/smartmatch`, admin only): Start runs `EvalRunner.run` (the same code as the `LiveEval` command line) on one daemon thread (`EvalRun`, one run at a time) over the 120 sample reports shipped in the WAR (`smartmatch/pairs.json`, `distractors.json`); it never reads `item_reports`, and nothing in the `smartmatch` package may import `dao`/`Db` (smoke E5). It uses the same `AiGovernor`, so it is refused unless `daily.cap - used - eval.live.reserve` (default 10) covers the calls it still needs (180 for a first run), and it ends ABORTED with partial numbers labelled "incomplete (n of 60 queries)" on Stop, a 429, the daily cap or the reserve; it never retries by itself, but the next Start resumes: embeddings are kept in memory per embedding model id (`EvalRun.vectors`, E9) and only the missing ones plus the 60 rankings are called. `db/seed-demo.sql` loads the same 120 reports as optional demo data. Details: `docs/final.md`.
- F14 clean run done 2026-11-09 from `/admin/smartmatch` (`call.delay.ms=6000`, `timeout.ms=20000`): Recall@10 100%, Recall@3 78.3% (target 90%, missed), precision 100% (47/47), 0 fallbacks; recorded in proposal v2 §6.10 D/§6.12 and HANDOVER. **Latency still needs a re-run:** that run timed `svc.match`, which included the `AiGovernor` slot wait, so its p50/p95 equalled `call.delay.ms`. Fixed (E10): the runner now records `AiGovernor.lastCallMs()`, the request alone (per thread). The re-run needs a day with 190 calls left: the kept embeddings are in memory only and were lost when Tomcat stopped, so it is a full 180-call run again. The proposal/guide/HANDOVER/presentation edits that remove MiniLM and Ollama are already done (outside this repo).

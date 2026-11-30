# Milestone 2 and Final: design and acceptance criteria

Date: 2026-11-08. Status: **approved 2026-11-08** ("approve"). M2 is due tonight (2026-11-08); the Final date is not yet known.

Sources: `DEVELOPMENT-GUIDE.md` §6 to §12, proposal v2 §2 to §6, the deferred list in `docs/milestone-1.md`, and the adviser's comment on the Smart Match activity (2026-11-08, below).

## Adviser constraint (new, applies to the Final)

> "Make sure you don't run an AI model inside Java. Our server doesn't have capacity to run AI models. Remotely querying Gemini is fine but I suppose you'll run into its limits very quickly if you don't control it."

Two consequences, both designed in rather than patched later.

**1. Remote APIs only.** The in-process `all-MiniLM-L6-v2` (LangChain4j) fallback and the Ollama fallback are removed from the design: proposal §6.5, §6.9, §6.10, guide §4 pom and §11, `smartmatch.properties.example`, HANDOVER, and the presentation script (slide 6 and the "Is it really free?" answer). The offline fallback becomes the non-AI path: FULLTEXT search on the board, Smart Match panel hidden. Stage 1 numbers in §6.10 B were measured with MiniLM, so after the change they describe a model we no longer ship. They stay in the proposal labelled as "benchmark with a local model, for comparison" and are replaced by the Gemini numbers from `LiveEval` once it runs.

**2. A call governor in front of every outbound AI request.** One small class (`AiGovernor`, in the `smartmatch` package, no dependencies):

| Control | Behaviour |
| :---- | :---- |
| Spacing | At most one outbound call per `call.delay.ms` (default 4000), shared by all threads. |
| Daily budget | Hard cap `daily.cap` calls per calendar day (default 200, set from the project's AI Studio limit). Past it, calls are refused locally, no request is made. In memory; resets at midnight and on restart. |
| Cool-down | A 429 or 503 opens the circuit for `Retry-After` seconds (default 60). Calls during cool-down are refused locally. |
| Single worker | One matching thread and a bounded queue (50). A full queue drops the job; the report is still saved and staff can press Retry. |
| No wasted calls | Embedding is skipped when the canonical text is unchanged since the last embedding; ranking is skipped when there are no candidates. |
| Refusal is not an error | A refused call takes the same path as a failed one: similarity-only suggestions, or no panel. |

## Scope

**M2** replaces the in-memory DAO bodies with MySQL/JDBC (JNDI pool, MySQL service `MySQL267` is already running here) and adds the workflow: claims, staff verification, claim decisions, admin accounts, activity log, and the instructor items deferred from M1. A service layer is introduced (Servlet to Service to DAO), the activity-log write sharing the transaction. The session store, `SeedData`, `SessionData` and the `reclaim_acct` cookie are deleted. The academic term replaces nothing; it is a new field on reports.

**Final** adds Smart Match (Stage 0 to 2, panel, retry, `/admin/smartmatch`), seed data from `smartmatch-poc/data`, error pages and the demo script.

**Out of scope, on purpose:** CSRF tokens are in the guide (§9.1) and not in the M1 or instructor lists; they go in at M2 as a filter because every POST form is touched anyway. Email sending of any kind (confirmation, reset) is not built. Photos are not built (the proposal is text-only).

## Acceptance criteria: Milestone 2

Written before implementation. "Jar A/B" are separate cookie jars. Roles are seeded as `student@reclaim.test`, `staff@reclaim.test`, `admin@reclaim.test`, all `password123`.

**Persistence and storage**
1. A report filed by Jar A is visible to Jar B (a different user) on the board, and is still there after Tomcat restarts.
2. No servlet, filter or JSP reads or writes `reclaim_acct`; no response sets it. `SessionData` and `SeedData` no longer exist. Source check, runs with `-FilesOnly`.
3. Passwords are stored as PBKDF2 strings in `users.password_hash`; the plain password appears nowhere in the DB.
4. With MySQL stopped, `GET /login` is 200 and a login attempt shows a friendly error page, not a stack trace (status 503).
   Changed on 2026-11-30, see 2026-11-30-prof-feedback-fixes.md.

**Access control**
5. Logged out, `/app/*`, `/staff/*` and `/admin/*` are 302 to `/login`.
6. A Student gets 403 on every `/staff/*` and `/admin/*` URL. Staff gets 403 on `/admin/*`. Admin gets 403 on `/staff/claims/decide` and on `/staff/reports/verify` (admins do not decide claims).
7. Admin gets 403 on `POST /app/reports/new` (admins do not file reports). The navbar and each page show only links the role may use (Student sees no Staff or Admin links, and so on).
   Changed on 2026-11-30, see 2026-11-30-prof-feedback-fixes.md.
8. A suspended account cannot log in ("account suspended"), and an already logged-in session of a user suspended mid-session is redirected to `/login` on its next request.
9. Every POST without a valid `_csrf` token is 403 and changes nothing.

**Reports**
10. The owner can edit their own report while OPEN; another student gets 403 or "not found" for the same URL. After the report is CLAIMED the owner cannot edit it.
11. Deleting a report is a soft delete: it requires a reason of at least 5 characters, sets `REMOVED`, disappears from the board, still shows to staff and admin, and writes an activity-log row with the reason. No `DELETE FROM item_reports` exists in the code.
   Changed on 2026-11-30, see 2026-11-30-prof-feedback-fixes.md.
12. A report has an academic term (for example `2026-2027 Term 1`), shown on the item page and filterable on the board.
   Changed on 2026-11-30, see 2026-11-30-prof-feedback-fixes.md.
13. "My Reports" lists only the signed-in user's reports.
14. Board: `?q=`, `type`, `category`, `status` and `page` combine; pagination shows 10 per page; keyword search uses FULLTEXT, not `LIKE '%x%'`. A search for a word in the description (not the name) finds the item.
   Changed on 2026-11-30, see 2026-11-30-prof-feedback-fixes.md.
14a. (Added 2026-11-09 after the user saw the board scroll sideways: 1,134 reports gave a pager row of 114 links.) Every pager stays one short row however many pages there are: at most 11 entries (Previous, page 1, a gap, the current page and two on each side, a gap, the last page, Next). From any page, the first, the last and the neighbouring pages are one click away. On a narrow screen the row wraps instead of scrolling sideways.

**Claims**
15. A student can claim a FOUND, OPEN report they did not file, with an explanation of at least 20 characters. A claim on their own report, on a LOST report, or on a non-OPEN item is refused with a message.
16. A student has at most one active (PENDING) claim per item. A second submit is refused; after cancelling, a new claim is allowed.
17. A student edits or cancels their own claim only while PENDING. Another student's claim explanation is never rendered to them.
18. Staff `verify` marks a FOUND report as at the custody desk; `unverify` undoes it. Students cannot.
19. Approving a claim on an unverified item is refused. Approving a verified item's claim sets the claim APPROVED, the item CLAIMED, and every other PENDING claim on that item REJECTED, all or nothing.
20. Two staff approving two different claims on the same item at the same moment: exactly one succeeds, the other is told the claim is no longer pending, and no deadlock error occurs. (Run as two parallel requests.)
21. A staff user can mark a CLAIMED item RETURNED. A RETURNED item cannot be claimed again.
22. The claim review page shows the claim explanation next to the finder's description side by side; a student cannot open it.

**Admin and audit**
23. Admin can create a Staff or Admin account, edit names and role, and suspend and reactivate any account except their own. No `DELETE FROM users` exists in the code.
24. Admin account list, report list and activity log are paginated (10 per page), sortable by clicking column headers, filterable, and show names, not ids.
   Changed on 2026-11-30, see 2026-11-30-prof-feedback-fixes.md.
25. Every state change writes one activity-log row on the same transaction: register, create/update/remove report, create/update/cancel claim, verify/unverify, approve/reject (including auto-reject), suspend/reactivate. If the log insert fails the change rolls back.
26. Any signed-in student can flag a report as abusive with a reason; staff see flagged reports first in their list and can clear the flag. A flag is logged.

**Carried over from M1 (must still hold with MySQL)**
27. M1 criteria 1 to 14, 20 to 27 and 29 pass unchanged (login errors, validation lengths, escaping, 404 on unknown id, `WEB-INF` not reachable, no scriptlets, toasts, duplicate-report rule, CSS).
28. M1 criteria 15 to 19 and the `ServletContext` wording in 28 describe session and cookie storage, which M2 deletes. They are **retired**, not weakened: criteria 1 and 2 above replace them. This change is recorded in `docs/milestone-1.md` and `scripts/smoke-m1.ps1` when M2 lands.

## Acceptance criteria: Final

Fake-server tests need no key and run first; live checks need the Gemini key in `<tomcat>\conf\smartmatch.properties` (outside the repo, gitignored).

**Remote-only and governed**
F1. No dependency on LangChain4j, ONNX, DJL or any model runtime exists in `web\WEB-INF\lib` or the source tree, and `smartmatch.properties.example` has no `localhost` AI endpoint. Source check, runs with `-FilesOnly`.
F2. With a fake server, 20 calls requested at once reach it no faster than one per `call.delay.ms`. (Measured on arrival timestamps.)
F3. With `daily.cap=3`, the fourth call makes no network request and takes the fallback path.
F4. After a 429 with `Retry-After: 2`, calls in the next 2 seconds make no request; the call after that does.
F5. Editing a report without changing name, description, category or location makes zero embedding calls. Changing the description makes one.
F6. A report with no candidates of the opposite type makes zero ranking calls.
F7. 100 reports submitted in a burst: every report row is saved, the submit requests each return in under 1 second, and the queue never exceeds 50.

**Pipeline correctness (the 10 existing failure tests, as JUnit-free self-test, plus)**
F8. All 10 `FailureSelfTest` checks still pass against the copied code.
F9. The outbound request body contains no user name, email or id: capture a request from a report filed by "Smoke Tester" and assert none of those strings appears.
F10. Suggestions are written for both reports of a pair; re-running match for the same pair leaves one row, not two.
F11. A student sees suggestions only for their own reports; staff see any. A student requesting another student's `/app/matches?itemId=` gets 403.
Changed on 2026-11-30, see 2026-11-30-prof-feedback-fixes.md.
F12. The match panel renders an AI reason of `<img src=x onerror=alert(1)>` as text. (Fake server returns it.)
F13. With the AI key missing or invalid, filing a report, searching, claiming and deciding all work, and the item page has no match panel and no error.

**Live (needs the key; recorded, not asserted)**
F14. `LiveEval` Stage 1 Recall@10 on the 120-report dataset, end-to-end Recall@3, precision above the 60 threshold, p95 latency. Targets from proposal §6.12: top-3 at least 90%, precision at least 70%, under 5 s per match. Reported honestly even if a target is missed, and written into §6.10 D and §6.12.
F15. The whole `/admin/smartmatch` evaluation runs to completion on the free tier without tripping the governor's daily cap (the cap is sized for it: about 180 calls).

**Evaluation run on `/admin/smartmatch` (added 2026-11-09, approved in chat; design chosen by an ADHD pass: gate, single-flight background job, shared runner)**

The run is the in-browser form of `LiveEval` (F14/F15). It goes through the same `AiGovernor` as live matching, so it shares the daily cap. Sample data is the two shipped JSON files (60 pairs, 60 distractors = 120 reports, 60 queries, 180 calls); it never reads or writes `item_reports`.

E1. The page shows "need N, only M available" and the Start button is disabled when `daily.cap - callsToday - eval.live.reserve` (default **10**; my first plan said 40, which is wrong: with `daily.cap=200` and 180 calls needed any reserve above 20 could never start; corrected 2026-11-09) is below the 180 calls needed, or a cool-down is active; a forced `POST action=start` in that state is refused with a message and starts nothing.
E2. While a run is RUNNING a second Start is refused and no second run begins.
E3. Stop ends the run before the next call (never mid-call) and keeps the partial numbers.
E4. A 429 or cool-down, the daily cap, or the live reserve being reached ends the run as ABORTED with the partial numbers labelled "incomplete (n of 60 queries)" and the reason; the web run never retries on its own.
E5. The eval classes import nothing from `asia.uap.reclaim.dao` and call no `Db`; the runner takes a list of `Report`. Source check, runs with `-FilesOnly`.
E6. `LiveEval` (CLI) and the web run call the same `EvalRunner.run`, so they cannot report different numbers. Source check (`-FilesOnly`) that both call it; `EvalSelfTest` checks its Recall@10, Recall@3, precision and degraded counts against hand-calculated values on a 3-pair corpus; the live smoke check shows a web run makes exactly 120 embedding and 60 ranking calls.
E7. `db/seed-demo.sql` loads the 120 sample reports (OPEN, 60 LOST and 60 FOUND, no duplicates of the 4 in `seed.sql`), so the board, search and Smart Match have realistic data; it embeds nothing and calls no API.
E8. `CLAUDE.md`, `docs/milestone-2.md` and `docs/final.md` describe the Final as built; nothing says "not built yet" about a feature that exists. (2026-11-29: those two docs are archived in `docs/archive/`; their content moved to `README.md` and `docs/documentation-and-flow.md`, and the check reads those three files instead, plus the existence of the merged `docs/demo-script.md`.)
E9 (added 2026-11-09, approved in chat: "build around the provider's rate limits so no free-tier usage is wasted"). A run keeps every embedding it got, in memory only (never on disk or in the DB), tied to the embedding model id. The next Start reuses them and makes only the missing embedding calls plus the 60 rankings, and the pre-flight ("need N, only M") counts only those calls. A changed embedding model id starts from nothing. A failed embedding is not kept, so it is tried again. Check (`EvalSelfTest`, 3-pair corpus): a 429 on request 4 ends the first web run with 3 embeddings kept and 12 calls left (6 embeddings + 6 rankings, down from 15); after the cool-down the second run makes exactly 6 embedding and 6 ranking requests and reaches the clean-run numbers (6 queries, Stage-1 6/6, top-3 5/6, complete), so the cut-off cost one wasted request. Rankings are not resumed: a run cut off during ranking repeats them.
E10 (added 2026-11-09, approved in chat: "proceed with both fixes"). The latency an evaluation reports is the time of the ranking request to the provider only, never the time spent waiting for the governor's next slot. The clean live run of 2026-11-09 reported p50 5997 ms and p95 6496 ms with `call.delay.ms=6000`, i.e. the spacing. Check (`EvalSelfTest`, 3-pair corpus): with 500 ms spacing and a fake ranker that answers after 100 ms, p50 is at least 100 ms and p95 is under 300 ms (it was about 500 ms with the wait included); the counts of E6 are unchanged.

**Smart Search tab (added 2026-11-09, option A approved in chat: "do A")**

The user asked for the AI to be an obvious feature with its own tab, not hidden in menus: a student describes an item (what, where, when) and gets the reports that match. It must not run into the usage limit. Option A: one embedding call per search, compared locally with the vectors already stored for each report, and no ranking call. The text sent to the AI is built in `Report` (the PII boundary) from what the student typed.

S1. Every signed-in role sees a "Smart Search" tab in the navbar that links to `/app/search`, and the board has a "describe it" box that submits to `/app/search`. This holds with or without an AI key.
Changed on 2026-11-30, see 2026-11-30-prof-feedback-fixes.md.
S2. With AI on, `/app/search?text=…&type=LOST` makes exactly one embedding request and no ranking request. It lists OPEN reports of the opposite type that have a vector, closest first, each with a "% match". A report of the searcher's own type is never listed.
S3. Repeating the same search (same text and place) makes no AI request and gives the same first result (an in-memory cache keyed by embedding model and text).
S4. With no AI key, an invalid key, a refused call or a failed call, the page is still 200 with no error text. It shows keyword matches for the description (any word, best first) under a note that says they are keyword matches.
S5. The search uses AI only while `daily.cap - callsToday` is above `search.reserve` (default 20), so searches cannot use up the budget that matching new reports needs. At or below that it falls back as in S4 and makes no AI request.
S6. A date ("when") keeps only reports dated within 14 days either side. An empty description shows the form and makes no AI request. A description over 500 characters is refused with a message and makes no AI request.
S7. The results page offers "File it as a report" (not for admins), which opens the report form with the type, description, place and date already filled in.
Changed on 2026-11-30, see 2026-11-30-prof-feedback-fixes.md.
S8. F9 covers the search too: no searcher's name or email appears in any outbound AI request.

**UI pass (added 2026-11-10, chosen by an ADHD pass; user picked "all four" in chat)**

The user asked for better UI/UX for function and looks, keeping Bootstrap. Custody desk details given by the user in chat: ACB 1.5, Monday to Friday, 8:00 am to 4:30 pm (no ID rule was given, so none is shown). All of it is JSP, CSS and one `web.xml` value; no Java, schema or servlet change.

U1. On every signed-in page the navbar has a `navbar-toggler` button whose `data-bs-target` names the id of a `collapse navbar-collapse` element, and the Smart Search link and the "Signed in as" line are inside that element (so on a phone the links fold behind one button instead of stacking above the page).
U2. A FOUND item's page shows a custody rail of four steps, Reported, At the desk, Claimed, Returned, with exactly the current step marked `aria-current="step"`: OPEN and not verified is Reported, OPEN and verified is At the desk, CLAIMED is Claimed, RETURNED is Returned. The order follows the rules: `ClaimService.approve` needs the desk check first. A LOST item and a REMOVED item show no rail. The status badge stays (M2-19, M2-21). No rail text contains "Verified at" (M2-18 checks that it is gone after an unverify).
U3. The actions that move an item along sit on the rail: the staff verify button on the desk step and the student's "Claim this item" button on the claim step.
U4. A board search with a query and no results still says "No reports match" and, for a student or staff, also links to `/app/reports/new` with `type=LOST` (or `FOUND` when the board was filtered to lost items: someone browsing lost reports has found something) and `description=` the query, and to `/app/search` with `text=` the query. (Corrected 2026-11-10 before any code: the first draft said FOUND for a found-only board, which is backwards.) An admin gets neither link (admins do not file reports).
U5. The first item page after filing a report shows a "What happens next" card; the next load of the same page does not (the same one-shot rule as M1-25). For a FOUND report the card names the custody desk (ACB 1.5).
U6. "Where to go" (ACB 1.5, the days and 4:30 pm) shows on every FOUND item page until the item is returned (and not on a removed one), never on a LOST item page, and on My claims beside an APPROVED claim whose item is not yet returned (never beside a PENDING or REJECTED one). The text comes from one `web.xml` context-param, `reclaim.desk`; an empty value hides the line.
U7. Each board card shows a reference "No. " plus the report id padded to at least 4 digits, and prints LOST or FOUND as text, so the LOST/FOUND edge colour is never the only cue.

Not checked by the script for U1 to U7: how it looks at phone width and the contrast of the new colours (computed by hand from the CSS, see `docs/archive/final.md`).

**Simplification pass (added 2026-11-29, before any code; chosen in chat: "Trim scaffolding", "Restyle like RateMyProfessor", "Consolidate", "Straight to main")**

The user asked to finalize the project and to cut as much complexity as possible, with the course samples and RateMyProfessor (`ReClaim-Project-Details\References`) as the model for how the code should look. Nothing a student, staff member or admin can do changes, except that the evaluation run leaves the admin page. The proof: every check in `scripts/smoke-m2.ps1` and `scripts/selftest-smartmatch.ps1` still passes unchanged, apart from the ones retired below. Each new check, P1 to P4, is written first and seen failing.

*Retired along with the feature they tested (the in-browser evaluation run is removed; these checks are not weakened, they lose their subject):* E1, E2, E3, E4 and E9; the web half of E6 (the "exactly 180 calls" run on the page, and the source check that the page and the command line share one loop); smoke's "E5 board unchanged by the run"; and F15 (the run on `/admin/smartmatch`). F14 is still measured by `LiveEval` from the command line. E5's source check stays as it was: nothing in `smartmatch` imports `dao`, `Db` or `java.sql`. E6's hand-calculated numbers and E10's latency rule stay, checked against `LiveEval` in `EvalSelfTest`. `LiveEval` no longer stops itself part-way, so its result has no "complete" flag, and the two E6 assertions lose that one conjunct.

P1. The core has no service layer: `ReportService`, `ClaimService` and `AccountService` do not exist, and nothing imports them. Servlets call the DAOs themselves and run each change and its activity-log row in one `Db.tx` (criteria 19, 20 and 25 keep holding: M2-19 and M2-20 check them, and the transaction code moves unchanged). `SmartMatchService`, the background matcher, is the only class left in `service`. Source check, runs with `-FilesOnly`. (P5 later replaces `Db.tx` with transactions written out by hand.)
P2. One class talks to the AI, as in RateMyProfessor: `smartmatch/GeminiClient`. `EmbeddingProvider`, `RankingProvider`, `OpenAiCompat`, `CompatEmbeddingProvider` and `CompatRankingProvider` do not exist. Every request still goes through `AiGovernor` (F2 to F6 prove it). Source check, runs with `-FilesOnly`.
P3. `/admin/smartmatch` is a read-only status page with no Start or Stop button, and `EvalRun` does not exist. An admin's `POST /admin/smartmatch` with a valid CSRF token gets 405 and changes nothing. A student, a staff user, and a POST without a token are still refused with 403 (the existing E-access checks).
P4. `smartmatch.properties` has one `baseUrl` and one `apiKey`, shared by both models (`embed.model`, `embed.dimensions`, `rank.model`). The example file has no `embed.baseUrl`, `embed.apiKey`, `rank.baseUrl`, `rank.apiKey`, `rank.jsonMode` or `eval.live.reserve`. Every Smart Match check in the smoke script runs on a config written in the new form, so the checks that need a suggestion or an AI request (F9, F10, F12, S2) fail until the app reads it. (Corrected before the first run: an earlier line here said F7, F9 to F13 and S2 to S7, but F7, F11, F13 and S3 to S7 give the same answer with the AI off.)
P5 (added 2026-11-29, before any code; user in chat: "do the course style, we want code thats more explainable and is closer to the course-style"). Transactions are written out as in the course's bobbit `PostThread`, with no `Db.tx` helper and no lambda. A servlet that changes data gets a connection with `Db.connect()`, calls `setAutoCommit(false)`, makes the change and its activity-log row, calls `commit()`, and in its `catch` calls `Db.rollback(c)` (a broken rule is a `RuleException`, a database error an `SQLException`), then `Db.close(c)` in `finally`. Reads use try-with-resources, as RateMyProfessor's DAOs do. `DbException` is gone: `Db.connect()` reports a missing pool as an `SQLException`, and `AuthFilter` turns any `SQLException` it meets, directly or as a cause, into the 503 page (M2-4). Source check (`-FilesOnly`): no `Db.tx` or `DbException` anywhere in the source, and every servlet that writes an activity-log row contains `setAutoCommit(false)`, `.commit()` and `Db.rollback(`. Behaviour: every existing check still passes. M2-4 is checked by hand on a second Tomcat base that has no pool. M2-25 (a failing log insert rolls the change back) needs a temporary trigger on the local database, so it waits for the user's go.

**Not checked by the script:** visual layout and contrast, the real defence-day network, and Gemini's actual free-tier quota at the time (read it in AI Studio and record it in the slides).

## Plan outline (after approval)

1. Branch `feat/m2-mysql-workflow`. Write `db/schema.sql` and `db/seed.sql`, extend `scripts/smoke-m1.ps1` into `smoke-m2.ps1` with the checks above, watch them fail for the right reason.
2. Services and JDBC DAOs behind the existing DAO signatures; delete the session store and cookie. Then access control and CSRF filters, then claims, staff, admin, in that order, each ending green.
3. Branch `feat/final-smart-match`. Copy the POC package, remove local-model references, add `AiGovernor` test-first (F2 to F7), then the job, panel, retry and eval page.
4. Update docs in the same task as each change: `CLAUDE.md`, `docs/milestone-*.md`, proposal v2, guide, HANDOVER, presentation script. Stale local-model wording is fixed in v2 only; the original proposal stays frozen.

## Open questions

- Final due date (M2 is tonight).
- DB access: the user runs `db/setup-local.sql` once as root, choosing the `reclaim_app` password. The password goes only into `web/META-INF/context.xml` locally, which is never committed; `context.xml.example` is.

## Decisions (2026-11-08)

- Email domain: **any address** is accepted at registration (as in M1). The guide's "institutional domain only" rule is not enforced.

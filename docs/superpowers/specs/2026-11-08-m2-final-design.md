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

**Access control**
5. Logged out, `/app/*`, `/staff/*` and `/admin/*` are 302 to `/login`.
6. A Student gets 403 on every `/staff/*` and `/admin/*` URL. Staff gets 403 on `/admin/*`. Admin gets 403 on `/staff/claims/decide` and on `/staff/reports/verify` (admins do not decide claims).
7. Admin gets 403 on `POST /app/reports/new` (admins do not file reports). The navbar and each page show only links the role may use (Student sees no Staff or Admin links, and so on).
8. A suspended account cannot log in ("account suspended"), and an already logged-in session of a user suspended mid-session is redirected to `/login` on its next request.
9. Every POST without a valid `_csrf` token is 403 and changes nothing.

**Reports**
10. The owner can edit their own report while OPEN; another student gets 403 or "not found" for the same URL. After the report is CLAIMED the owner cannot edit it.
11. Deleting a report is a soft delete: it requires a reason of at least 5 characters, sets `REMOVED`, disappears from the board, still shows to staff and admin, and writes an activity-log row with the reason. No `DELETE FROM item_reports` exists in the code.
12. A report has an academic term (for example `2026-2027 Term 1`), shown on the item page and filterable on the board.
13. "My Reports" lists only the signed-in user's reports.
14. Board: `?q=`, `type`, `category`, `status` and `page` combine; pagination shows 10 per page; keyword search uses FULLTEXT, not `LIKE '%x%'`. A search for a word in the description (not the name) finds the item.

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
F12. The match panel renders an AI reason of `<img src=x onerror=alert(1)>` as text. (Fake server returns it.)
F13. With the AI key missing or invalid, filing a report, searching, claiming and deciding all work, and the item page has no match panel and no error.

**Live (needs the key; recorded, not asserted)**
F14. `LiveEval` Stage 1 Recall@10 on the 120-report dataset, end-to-end Recall@3, precision above the 60 threshold, p95 latency. Targets from proposal §6.12: top-3 at least 90%, precision at least 70%, under 5 s per match. Reported honestly even if a target is missed, and written into §6.10 D and §6.12.
F15. The whole `/admin/smartmatch` evaluation runs to completion on the free tier without tripping the governor's daily cap (the cap is sized for it: about 180 calls).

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

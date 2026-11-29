> **Superseded 2026-11-29** by `README.md` (setup, Smart Match, LiveEval, known limits) and `docs/documentation-and-flow.md`. Kept as history: it still describes the in-browser evaluation run and the `embed.*`/`rank.*` keys, both removed on 2026-11-29. Its "UI pass" section keeps the hand-computed contrast numbers.

# Final: Smart Match

Criteria and design: `docs/superpowers/specs/2026-11-08-m2-final-design.md` (F1 to F15 and E1 to E8). Milestone 2 setup comes first (`docs/milestone-2.md`).

## Turn it on

Copy `smartmatch.properties.example` to `<tomcat>\conf\smartmatch.properties` and put your Gemini key in `embed.apiKey` and `rank.apiKey`. The file lives outside the repo and the WAR and is gitignored. It is re-read when its modification time changes, so no restart is needed (editing it resets the governor's in-memory counters). With no usable key Smart Match is off: no match panel, nothing else changes. Deploying to a server, and what happens when the AI fails: `docs/demo-setup.md` (Step 3, Appendix B and "When the AI doesn't work").

Optional demo data: as MySQL root, after `db/seed.sql`, run `db/seed-demo.sql` (the command is in its first lines). It adds the 120 sample reports (60 LOST under the demo student, 60 FOUND under the demo staff user). It embeds nothing and calls no API; open a report as staff and press "Find matches again", or file one, to start matching.

## What exists

| Area | Behaviour |
| :---- | :---- |
| Matching | Filing or editing a report queues a job (queue of 50, one worker). Embed, shortlist by cosine, rank with the model, write suggestions for both reports of the pair. Remote API only; every call goes through `AiGovernor` (spacing, daily cap, cool-down). |
| Smart Search | A navbar tab for every role (`/app/search`) and a "describe it" box at the top of the board. A student describes an item (what it looks like, lost or found, where, when) and gets the 10 closest open reports of the other kind with a % match. One embedding call per new description, compared with the vectors already stored, no ranking call; the same description again costs nothing (in-memory cache of 200). A date keeps reports within 14 days. When the AI is off, refused, failing, or today's calls have reached `daily.cap - search.reserve` (reserve default 20), it answers with keyword matches under a note instead of an error. "File it as a report" opens the report form already filled in. Criteria S1 to S8. |
| Panel | `/app/matches?itemId=` and the item page show suggestions to the owner, staff and admin only. AI text is escaped. |
| Status | `/admin/smartmatch` shows the models, calls today against the cap, cool-down, queue, finished, failed and dropped jobs. No key is shown. |
| Evaluation run | Same page. Start is refused, with the arithmetic shown, unless `daily.cap - calls used today - eval.live.reserve` covers the calls still needed (180 for a first run: 120 embeddings, 60 rankings) and no cool-down is active. The run happens on a background thread; the page refreshes every 5 seconds. Stop takes effect before the next AI call. The result lists Recall@10, Recall@3, precision and latency next to the proposal's targets. Latency is the ranking request alone, not the wait for the governor's next slot (E10). A run that is stopped, rate-limited, or out of budget shows its numbers as "incomplete (n of 60 queries)" with the reason; it never retries on its own. |
| Sample data | `src/java/asia/uap/reclaim/smartmatch/pairs.json` and `distractors.json`, shipped in the WAR. The evaluation reads only these; it cannot touch `item_reports` (the package imports nothing from `dao` or `Db`, checked by smoke E5). |
| Command line | `LiveEval` runs the same `EvalRunner.run` but waits out a cool-down instead of stopping (see its header for the command). |

## Checking it

`pwsh scripts\selftest-smartmatch.ps1` (no Tomcat or MySQL): F2 to F6, F8 and E1 to E4, E6, E9 against a fake server, with hand-calculated expected numbers for the evaluation. `pwsh scripts\smoke-m2.ps1` (running app, MySQL): F7, F9 to F13 and the evaluation run end to end against a fake AI server, which moves your real `<tomcat>\conf\smartmatch.properties` aside before the first request (so no throwaway report ever reaches a real provider), uses a temporary one pointing at the fake server, and puts yours back at the end. If a run is interrupted the real file stays as `smartmatch.properties.smoke-backup` and the next run refuses to start until you rename it back. `pwsh scripts\smoke-m2.ps1 -FilesOnly`: source checks, including E5 to E8.

## Recording F14 and F15 (needs the real key)

The two real runs of 2026-11-09 were throttled by the free tier part-way through (a 429, then silent failures and 8 s timeouts), so only Stage 1 recall and precision are valid so far. For a clean run keep `call.delay.ms=6000` (the example default since 2026-11-09; 4000 is exactly Gemini's 15-per-minute limit for the ranking model) and set `timeout.ms=20000` in `<tomcat>\conf\smartmatch.properties` (no restart needed), pick a day with at least 190 free calls left, sign in as an admin, open `/admin/smartmatch` and press Start evaluation. About 18 minutes at one call per 6 seconds. A run that gets rate-limited now stops and says so instead of recording invalid numbers; wait out the cool-down and press Start again, and it resumes from the embeddings it already has. Copy the table into proposal section 6.10 D and 6.12 (replacing "pending a clean run"), including any target that is missed, and read the free-tier quota in AI Studio at the same time for the slides.

## UI pass (2026-11-10)

Criteria U1 to U7 in the spec; chosen by an ADHD pass, all JSP and CSS plus one `web.xml` value, Bootstrap kept. The navbar folds behind a menu button below the `lg` breakpoint and marks the current tab. A FOUND item's page has a custody rail (Reported, At the desk, Claimed, Returned) with the verify, claim and return buttons on the step they complete (`includes/custody_rail.jsp`). The first view after filing shows a "What happens next" card; `item.jsp` reads the one-shot flash `Report filed.` before `header.jsp` removes it, so rewording that flash in `ReportFormServlet` hides the card (smoke U5 would catch it). An empty board search offers Smart Search and a pre-filled report. Board cards are drawn as accession tags: LOST or FOUND in words, "No. 0123", a two-letter category mark (CSS only, hidden from screen readers) and a dashed red (lost) or solid navy (found) edge.

The custody desk text is the `reclaim.desk` context-param in `web/WEB-INF/web.xml` (given by the user: ACB 1.5, Monday to Friday, 8:00 am to 4:30 pm; no ID rule was given). An empty value hides every "Where to go" line. Contrast of the new colours, computed with the WCAG formula from the CSS values: red `#9b2226` text on the card 7.8:1, navy on gold (current step) 6.1:1, muted text 6.2:1, the to-do circle border 3.8:1 (non-text, needs 3:1). Phone layout was not checked by the script.

## Known limits

- Smart Search lists the 10 closest reports with no minimum similarity, so a search with no real match still shows the least-bad ones (labelled with their % match). A floor needs numbers from real reports first. The search waits for the governor's next slot, so with `call.delay.ms=6000` and the background worker busy a new description can take up to about 12 seconds.

- Counters (calls today, cool-down, job counts) are in memory and reset on a restart. A run is not resumed after a restart or redeploy; a redeploy mid-run lets the old run finish.
- `daily.cap` is shared by live matching and the evaluation. With the default 200, the evaluation can only start on a day when it has used at most 10 calls, and the reserve can be at most 20. Raise `daily.cap` (if your AI Studio limit allows) to keep more for students during a run.
- A run that is cut off (429, 503, cap, reserve, Stop) keeps the embeddings it got, in memory only and tied to the embedding model id. The next Start after the cool-down reuses them and makes only the missing embeddings plus the 60 rankings; the page shows that smaller number. Rankings are not kept, so a run cut off during ranking repeats them. A restart, or a different `embed.model`, starts from nothing (criterion E9).
- Suggestion quality is whatever the configured model gives; the numbers on the evaluation page are for the sample set, not for your real reports.

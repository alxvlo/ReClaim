# Deploy ReClaim to the Red Hat OpenShift Developer Sandbox (bonus)

Written 2026-11-30. Status: **approved and built (2026-11-30); one review fix pass applied the same day.** Nothing here has been tried on a real Sandbox (no Docker or `oc` on the laptop, no Sandbox account used yet). Anything that relies on a guess is marked *(unverified)*.

## Intent

The course gives bonus points for putting the site on OpenShift or Render. We do OpenShift: the same ReClaim, running on a public https address that anyone can open, so the panel can see it without the campus network. It must stay simple enough for a beginner to explain.

## Goals

- A public `https://...` address shows the ReClaim login page, backed by a real MySQL database.
- The setup is a short written guide (`docs/openshift-setup.md`) that a beginner can follow click by click.
- The Defense Guide gets a section on this, so the team can explain it.
- No Java or JSP change. The local Tomcat and NetBeans way of running the app keeps working unchanged.

## Non-goals and anti-goals

- No Docker on the laptop, no CI, no autoscaling, no custom domain, no Render.
- Not a production system. The Sandbox is deleted after 30 days.
- Anti-goal: a secret (DB password, Gemini key) ending up in git, the image, or a log. A deploy that works but leaks one is a failure.
- Anti-goal: a committed build output. The WAR is built inside the OpenShift build, never committed.

## Constraints

- `javax.servlet.*` and Tomcat 9 stay as they are (`CLAUDE.md` hard constraints).
- The DB pool `jdbc/reclaim` is defined in Tomcat's `conf/context.xml`, not in the repo's `web/META-INF/context.xml`. The container needs its own copy that reads the password from OpenShift.
- OpenShift runs containers as a random non-root user (group 0) *(from Red Hat's docs)*, so Tomcat's folders must be group-writable.
- `git push` needs the owner's approval each time. OpenShift builds from GitHub, so the new files must be pushed before it can build.
- Sandbox facts from the official FAQ: free, no credit card, Red Hat account plus phone check; active 30 days; "pods are automatically deleted after running for 12 consecutive hours" (an app restarts, but a database on ephemeral storage would lose its data). Quotas, persistent-storage availability and idling are **not stated** there and must be checked in the console.

## Approaches considered

| Approach | Verdict |
| :-- | :-- |
| **A. A `Dockerfile` in the repo; OpenShift "Import from Git" builds it** | **Chosen.** Nothing installed on the laptop; the WAR is compiled in the build; every step is visible. |
| B. Build the WAR locally and upload it with `oc start-build --from-file` | Fallback. Needs the `oc` tool and a login token, and the uploaded WAR can drift from the code. |
| C. OpenShift's ready-made Tomcat builder (Source-to-Image) | Rejected. It expects Maven or a committed WAR; ReClaim uses Ant and may not commit a WAR. Availability in the Sandbox is unconfirmed. |
| D. Render | Rejected. It needs Postgres; the board search uses MySQL `FULLTEXT ... MATCH AGAINST` (smoke M2-14). |

## Design (approach A)

New files, all plain text:

1. `Dockerfile`: starts from the official Tomcat 9 + JDK 17 image, adds the MySQL driver (the same jar `scripts/configure-tomcat.ps1` downloads), compiles `src/java` with `javac` (release 17, UTF-8, classpath = Tomcat's `servlet-api.jar` + `gson-2.13.1.jar`, the same inputs as the Ant build), copies `web/` to `webapps/ROOT`, copies the two config files below, and makes Tomcat's folders group-writable.
2. `openshift/context.xml`: the `jdbc/reclaim` pool with host, port, database name, user and password read from the `DB_*` environment variables; `connectionTimeZone=+08:00` so MySQL's `NOW()` is Manila time *(unverified on a real MySQL pod)*; and a `RemoteIpValve` so Tomcat knows the request arrived over https (it makes the session cookie Secure; Tomcat's redirects are relative, so they stay on https anyway).
3. `openshift/setenv.sh`: stops Tomcat with a clear message if `DB_HOST`, `DB_USER` or `DB_PASSWORD` is empty, defaults `DB_PORT` (3306) and `DB_NAME` (reclaim), makes Tomcat read `${...}` from the environment, and sets `-Duser.timezone=Asia/Manila`. **The password is never a Java option**: Tomcat prints its Java options in its log (found in review and confirmed locally; the first design used `-Ddb.password=...`). If `GEMINI_API_KEY` is set it also writes `conf/smartmatch.properties` from the image's copy of `smartmatch.properties.example` plus the key (never printed); with no key no file is made and Smart Match stays off. Checked in Docker with a fake key as a random user: the admin status page says "on" with the variable and "off" without, the file keeps the other settings with exactly one `apiKey` line, and the key is not in the log.
4. `docs/openshift-setup.md`: the click-by-click guide, in the style of `docs/demo-setup.md`.
5. A new section in `ReClaim Defense Guide.docx` (what and why, a short Q&A, glossary rows, a Taglish recap).

In the OpenShift console (done by the owner, by hand):

- Add a MySQL database from the catalog. **Prefer the persistent one; first check that the Sandbox offers it.** If only ephemeral is offered, the guide says so and gives the reload steps.
- Create the tables by running `db/schema.sql` and `db/seed.sql` in the database pod's Terminal tab.
- Create a Secret with the DB password. The app reads it as an environment variable.
- Add the app with Import from Git, strategy Dockerfile, with a secure route (Edge TLS, insecure traffic redirected). If the address starts with `http://`, edit the route.
- Before the defense, check that no circle is at 0 pods; if one is, scale `mysql` up first, then `reclaim`. Red Hat says pods are deleted after 12 hours in a row and "you simply need to start a new pod", so the site may be off when you come back.
- Smart Match is optional and off by default (the site works without it: smoke F13). To turn it on, put a Gemini key (a separate one for this site) in a Secret named `reclaim-ai`, key `GEMINI_API_KEY`, and add it to the app as the variable `GEMINI_API_KEY` (the same "Add from ConfigMap or Secret" the database settings use). No YAML editing and no file mount.

Left to the builder: exact base image tag (Docker Hub rate limits could affect pulls from a shared cluster; a mirror is the fallback *(unverified)*), the exact `setenv.sh` wording, and how to load `seed-demo.sql` with its embeddings (the guide may skip the 120-report demo data and say so).

## Acceptance criteria (written before the files)

Each is judged from outside, on the live Sandbox URL, not from how the files are written.

1. **Opens.** The public `https://` address returns the login page, HTTP 200.
2. **Roles work.** Logging in as the student, staff and admin test accounts works. A student opening `/staff/claims` gets 403.
3. **Writes persist.** A student files a report; it shows on the board.
4. **Survives the app restarting.** Delete the app pod. When it comes back, the report from check 3 and the accounts are still there.
5. **Survives the database restarting.** Delete the database pod. The data is still there. If the Sandbox only has ephemeral storage, this check is expected to fail, and the guide must say so plainly and give the reload steps instead.
6. **No secrets in git or the image.** Searching the repo for the DB password and any Gemini key finds nothing. `smartmatch.properties` is not in the repo. The password also does not appear anywhere in the app pod's Logs tab.
7. **No AI key, still works.** With no key set, the site works and no "Possible matches" panel shows.
8. **Stays on https.** After login and after filing a report, the browser address bar still starts with `https://`.
9. **Wrong DB password fails politely.** With a wrong password the user sees the friendly 503 page, not a stack trace.
10. **Nothing local breaks.** `ant clean dist` succeeds and `pwsh scripts\smoke-m2.ps1 -FilesOnly` passes after the new files are added, and the bytecode of `src/java` is unchanged.
11. **A beginner can follow the guide.** Someone who has never used OpenShift follows `docs/openshift-setup.md` and reaches check 1 without help. *Only the owner can run this one; until then it stays unchecked.*

12. **Manila time.** A report filed now shows a created time in Manila time (not 8 hours behind), and the report form accepts today's date at any hour of the day. *(Added after review: the container and MySQL run in UTC.)*

Checks 1 to 9 and 12 can only be run once the owner has a Sandbox and has pushed the files. Until then the report says "written, not independently verified."

## Open items for the owner

- *Answered 2026-11-30:* the repo is **private**. OpenShift downloads it with a read-only, 30-day, fine-grained GitHub token stored as a Source Secret (guide Steps A and E). The OpenShift files live on branch `feat/openshift-deploy`; the Sandbox builds that branch.
- *Answered 2026-11-30:* the owner chose to start the Sandbox now. Its 30 days end around 2026-12-30; if the defense is later, a new Sandbox is needed (guide, "When the Sandbox expires").
- *Local Docker run, 2026-11-30 (the owner's laptop has Docker Desktop; an earlier note here saying it had none was wrong):* the real image was built and run against `mysql:8.0` as uid 1000620000 / group 0 with all capabilities dropped. Seen: the three demo logins, a 403 for a student on `/staff/claims`, a write stored at +08:00, the friendly 503 for a wrong password, a clear stop for missing settings, a `Secure` cookie behind `X-Forwarded-Proto: https`, no password in the log. That covers acceptance checks 2, 3, 6 (log), 7 (partly), 9 and 12 on the laptop; the Sandbox checks remain.
- *Real Sandbox run, 2026-11-30* (a browser session driving the owner's console, with the owner's consent): MySQL from the catalog card **MySQL** (the persistent one) and tables and seed loaded through the pod's Terminal; the app imported from Git on branch `feat/openshift-deploy` with the Dockerfile strategy (build `reclaim-1` **Complete** in 51 s); the four `DB_*` variables set from the `mysql` secret; the app **Running 1/1**. From the laptop against the public address: login page 200 over https, `http://` redirected to `https://`, `Secure` session cookie (so `RemoteIpValve` accepts the OpenShift router), three demo logins (302 to `/app/board`), student 403 on `/staff/claims`, sample reports on the board, no match panel. The pod log (44 lines, Tomcat 9.0.124) lists only the `PROPERTY_SOURCE` and `user.timezone` options and no password. That covers acceptance checks 1, 2, 6, 8 (https part) and 9 (the 503 was seen on the laptop, not on the Sandbox) on the real thing. **Still not run on the Sandbox:** 3 (filing a report), 4 and 5 (deleting the pods), 7 (item page), 11, and 12 (Manila time on the real MySQL pod).
- *AI on the real Sandbox, 2026-11-30:* the owner created the secret `reclaim-ai` (key `GEMINI_API_KEY`) in the console and typed the key themselves (the assistant does not enter API keys); the variable was added to the app from that secret (a 5th row in the Environment tab) and the app restarted. The admin Smart Match page then said "on" (embeddings `gemini-embedding-001`, ranking `gemini-3.5-flash-lite`). **Find matches again** on the four sample reports made 7 real Gemini calls: AI calls today 7 of 200, matches finished 4, failed 0, no cool-down. The key was never read, logged or stored by the assistant (checked: not in the repo, the scratchpad or git history). Spec check 7 (the AI side) is therefore proven on the real thing. The sample reports are not a true match for each other, so no "Possible matches" panel was expected.
- *Found on the real Sandbox:* (a) the console is the new unified one (4.22): no Developer view, no +Add, Topology is under Workloads, "+" is **Quick create**; (b) the persistent card is named **MySQL**, not "MySQL (Persistent)", and it creates a **DeploymentConfig**; (c) Import from Git defaults to **Builder Image** and **Serverless Deployment**, both wrong for this app; (d) the Secure Route is on by default; (e) the Environment form wipes itself while the app crash-loops, so the app is scaled to 0 first; (f) **the repo was public**, although the owner believed it private, so no token was needed. The guide was corrected for all six.
- If the course slides (`02-openshift.pdf`, `docker-compose-openshift.yml`) prescribe another method, put them in the project folder and this design changes.

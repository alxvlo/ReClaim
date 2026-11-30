# OpenShift Deploy Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Put ReClaim on the Red Hat OpenShift Developer Sandbox from a `Dockerfile` that builds from source, with a beginner's setup guide and a Defense Guide section.

**Architecture:** OpenShift's "Import from Git" builds the `Dockerfile` (Tomcat 9 + JDK 17 base, compile `src/java` with `javac`, copy `web/` to `ROOT`). Two small config files turn OpenShift environment variables into the `jdbc/reclaim` pool. MySQL comes from the console catalog. No Java or JSP changes.

**Tech Stack:** Docker image `tomcat:9.0-jdk17-temurin` *(tag unverified)*, MySQL Connector/J 9.4.0 (same jar as `scripts/configure-tomcat.ps1`), POSIX `sh`, PowerShell, `.docx`.

**Spec:** `docs/superpowers/specs/2026-11-30-openshift-deploy-design.md` (acceptance checks 1 to 11 are numbered there; this plan uses the same numbers).

> **Amended 2026-11-30, after the final review.** The `db.*` system properties and the "password may only use letters, digits, `_` and `-`" rule below were replaced: the pool now reads the `DB_*` environment variables directly (Tomcat's `EnvironmentPropertySource`), because the review found that Tomcat prints Java options, including `-Ddb.password=...`, in its log. The spec's Design section is the current description; this plan is kept as the record of what was first built. Smoke checks OS6 to OS8 and the stricter OS1 to OS3 were added in the same pass. Later the same day OS9 was added (private repo: a read-only GitHub token as a Source Secret, on branch `feat/openshift-deploy`), and `docs/openshift-setup.md` was rewritten as a single A-to-H checklist, so the guide's old Steps 0 to 7 are now Steps A to H.

## Global Constraints

- `javax.servlet.*`, never `jakarta.*`; Tomcat 9; JDK 17 (`--release 17`, UTF-8); JSTL 1.2 and Gson stay in `web/WEB-INF/lib`.
- No Java or JSP change; the bytecode of `src/java` must stay identical to the baseline.
- No secret in git or the image: no DB password, no Gemini key, no `smartmatch.properties`. Commit nothing generated (no `.war`).
- OpenShift runs the container as a random user in group 0, so Tomcat's folders need `chgrp -R 0` and `chmod -R g=u`.
- The env vars are `DB_HOST`, `DB_USER`, `DB_PASSWORD` (required) and `DB_PORT` (default `3306`), `DB_NAME` (default `reclaim`) (optional). The system properties are `db.host`, `db.port`, `db.name`, `db.user`, `db.password`. Every file and the guide must use these exact names.
- The JDBC URL keeps `useSSL=false&allowPublicKeyRetrieval=true&characterEncoding=UTF-8`, as in `scripts/configure-tomcat.ps1`.
- Do not commit, push, or touch the owner's Red Hat account. Leave the diff uncommitted (the owner's rule). Say "written, not independently verified" for anything that needs the Sandbox.
- Docs voice: plain, short, beginner-friendly, dates `YYYY-MM-DD`, steps marked *(unverified)* when they rely on a guess.

## Review Focus

1. A missing `DB_HOST`, `DB_USER` or `DB_PASSWORD` must stop Tomcat at start with a clear message, not start with a pool that fails later.
2. A password with spaces, quotes or `$` would be split or mangled by `catalina.sh`; `setenv.sh` must refuse it with a clear message.
3. Behind OpenShift's https router, redirects must not send the user to `http://`.
4. Wrong DB credentials must show the friendly 503 page, not a stack trace (check 9).
5. The Sandbox is deleted at day 30; the guide must say what to do then.

---

### Task 1: Container files (`Dockerfile`, `openshift/context.xml`, `openshift/setenv.sh`)

**Files:**
- Modify: `scripts/smoke-m2.ps1` (add three checks before `if ($FilesOnly) { Finish }`)
- Create: `Dockerfile`, `openshift/context.xml`, `openshift/setenv.sh`

**Interfaces:**
- Produces: the env var and property names in Global Constraints; `docs/openshift-setup.md` (Task 2) and the Defense Guide (Task 3) read them.

- [ ] **Step 1: Write the checks first.** In `scripts/smoke-m2.ps1`, add after the P4 check, using `Check "<name>" <bool> "<detail>"`:
  - `OS1 Dockerfile builds from source and no .war is tracked`: `Dockerfile` exists, contains `javac` and `--release 17`, has no line starting `COPY` or `ADD` that names `.war`, and `git ls-files "*.war"` is empty.
  - `OS2 openshift/context.xml reads the pool from properties and holds no password`: file exists, contains `${db.host}`, `${db.user}` and `${db.password}`, contains `jdbc/reclaim`, and has no `password="` followed by anything other than `$`.
  - `OS3 openshift/setenv.sh requires DB_HOST, DB_USER and DB_PASSWORD`: file exists and mentions all three.

- [ ] **Step 2: Run them and watch them fail.** `pwsh scripts\smoke-m2.ps1 -FilesOnly`. Expected: OS1, OS2 and OS3 FAIL with "missing" (the files don't exist yet); every other check PASS. A crash or a PASS here means the check is wrong; fix it before going on.

- [ ] **Step 3: Create `openshift/setenv.sh`** (POSIX `sh`, sourced by `catalina.sh`). It must: for each of `DB_HOST`, `DB_USER`, `DB_PASSWORD`, if unset or empty, print `ReClaim: <NAME> is not set (see docs/openshift-setup.md)` to stderr and `exit 1`; if `DB_PASSWORD` does not match only letters, digits, `_` and `-`, print `ReClaim: DB_PASSWORD may only use letters, digits, _ and -` and `exit 1`; otherwise set `CATALINA_OPTS` to the existing value plus `-Ddb.host=… -Ddb.port=${DB_PORT:-3306} -Ddb.name=${DB_NAME:-reclaim} -Ddb.user=… -Ddb.password=…`.

- [ ] **Step 4: Create `openshift/context.xml`**: Tomcat's default `<Context>` (copy from the Tomcat 9.0.121 `conf/context.xml`: `WatchedResource` lines) plus the `jdbc/reclaim` `Resource` from `scripts/configure-tomcat.ps1`, with `url="jdbc:mysql://${db.host}:${db.port}/${db.name}?useSSL=false&amp;allowPublicKeyRetrieval=true&amp;characterEncoding=UTF-8"`, `username="${db.user}"`, `password="${db.password}"`, and the same `maxTotal/maxIdle/maxWaitMillis/validationQuery/testOnBorrow`. Add `<Valve className="org.apache.catalina.valves.RemoteIpValve" />` so the router's `X-Forwarded-Proto` is honored.

- [ ] **Step 5: Create `Dockerfile`:**

```dockerfile
FROM tomcat:9.0-jdk17-temurin
# 1. MySQL driver, in Tomcat's lib folder (the pool is created by Tomcat, not by the app)
ADD https://repo1.maven.org/maven2/com/mysql/mysql-connector-j/9.4.0/mysql-connector-j-9.4.0.jar /usr/local/tomcat/lib/
# 2. The site, then compile the Java with the same settings as the Ant build
COPY web /usr/local/tomcat/webapps/ROOT
COPY src/java /build/src
RUN javac -encoding UTF-8 --release 17 \
    -cp "/usr/local/tomcat/lib/servlet-api.jar:/usr/local/tomcat/webapps/ROOT/WEB-INF/lib/gson-2.13.1.jar" \
    -d /usr/local/tomcat/webapps/ROOT/WEB-INF/classes $(find /build/src -name '*.java') \
 && rm -rf /build
# 3. Database settings, read from OpenShift environment variables
COPY openshift/context.xml /usr/local/tomcat/conf/context.xml
COPY openshift/setenv.sh /usr/local/tomcat/bin/setenv.sh
# 4. OpenShift runs us as a random user in group 0, so let group 0 write
RUN chgrp -R 0 /usr/local/tomcat && chmod -R g=u /usr/local/tomcat
EXPOSE 8080
```

- [ ] **Step 6: Run the checks.** `pwsh scripts\smoke-m2.ps1 -FilesOnly`. Expected: OS1 to OS3 PASS, all others still PASS.

- [ ] **Step 7: Local dry runs** (no Docker, no Sandbox; scratch files go in the scratchpad, never the repo). Record each result:
  - **javac line.** Run the Step 5 `javac` against `<tomcat>\lib\servlet-api.jar` into a scratch dir; dump with `javap -c -p -constants` and compare with the baseline in the scratchpad (`dump.ps1`). Expected: identical bytecode, so the container's compile equals the Ant build.
  - **`setenv.sh` (Review Focus 1, 2).** In Git Bash, with each of `DB_HOST`, `DB_USER`, `DB_PASSWORD` unset in turn, with `DB_PASSWORD='a b'`, `'a"b'` and `'a$b'`, then with all valid: `sh -c '. openshift/setenv.sh; echo "rc=$? opts=$CATALINA_OPTS"'`. Expected: the five bad cases print the matching message and fail; the valid case prints the five `-D` properties.
  - **Pool substitution, https, 503 (Review Focus 3, 4).** Copy the local Tomcat's `conf` to a scratch `CATALINA_BASE`, replace `context.xml` with `openshift/context.xml`, change the HTTP port to 18080 and the shutdown port to -1, put the dry-run `web/` and classes in `webapps/ROOT`, and start it with `CATALINA_OPTS` set to the five properties, `db.host=localhost`, `db.user=reclaim_app`, `db.password=wrong`. Then: (a) `curl -sI -H "X-Forwarded-Proto: https" http://localhost:18080/app/reports/new` must give a redirect to the login page that does not start with `http://`; (b) a login `POST` (GET `/login` first for the session cookie and `_csrf` field) must return HTTP 503, and `logs\catalina.*.log` must show `Access denied for user 'reclaim_app'` (this proves the properties reached MySQL). Stop the scratch Tomcat afterwards. This uses a deliberately wrong password, so no real password is read.

### Task 2: Setup guide and the file index

**Files:**
- Create: `docs/openshift-setup.md`
- Modify: `docs/documentation-and-flow.md` (one entry each for `Dockerfile` and `openshift/`), `README.md` (one line linking the guide), `scripts/smoke-m2.ps1` (two checks)

**Interfaces:**
- Consumes: the names in Global Constraints.

- [ ] **Step 1: Write the checks first.** Add to `scripts/smoke-m2.ps1`:
  - `OS4 the setup guide names every variable setenv.sh reads`: `docs/openshift-setup.md` exists and contains `DB_HOST`, `DB_USER`, `DB_PASSWORD`, `DB_PORT` and `DB_NAME`.
  - `OS5 the setup guide says what happens at day 30`: the guide contains a heading line matching `^#+ .*(expire|30 days)` (case-insensitive).

- [ ] **Step 2: Run and watch them fail.** `pwsh scripts\smoke-m2.ps1 -FilesOnly`. Expected: OS4 and OS5 FAIL (guide missing); OS1 to OS3 and all others PASS.

- [ ] **Step 3: Write `docs/openshift-setup.md`** in the style of `docs/demo-setup.md` (what you end up with, why each step exists, who does what). Sections in order: *What you'll have*; *Before you begin* (Red Hat account, phone check, **start only a few days before the defense because the clock is 30 days**, repo must be public or a source secret is needed, push the new files first, which the owner approves); *Step 1 Start the Sandbox*; *Step 2 Add MySQL* (check the catalog for the **persistent** template first; if only ephemeral exists, say what that means and how to reload); *Step 3 Create the tables* (database pod, Terminal tab, run `db/schema.sql` then `db/seed.sql`); *Step 4 Add the app* (Import from Git, Dockerfile strategy, then Environment: `DB_HOST=mysql`, and `DB_USER`, `DB_PASSWORD`, `DB_NAME` taken from the MySQL secret keys `database-user`, `database-password`, `database-name`); *Step 5 Make it public* (Route, TLS edge, redirect insecure traffic); *Step 6 Check it works* (the checks 1 to 9 as a short list, plain words); *Step 7 Turn on Smart Match (optional)* (separate Gemini key as a Secret mounted at `conf/smartmatch.properties`); *If something goes wrong* (build fails, 503 page, pod restarting, database empty after a restart); *When the Sandbox expires at day 30* (it is deleted; start a new one and repeat; export first). Mark console wording *(unverified)* since the console text is from memory, and say plainly that nothing in the guide has been run on a real Sandbox.

- [ ] **Step 4: Index lines.** In `docs/documentation-and-flow.md` add one line for `Dockerfile` and one for `openshift/context.xml` and `openshift/setenv.sh`; in `README.md` add one line pointing to `docs/openshift-setup.md`.

- [ ] **Step 5: Run the checks.** `pwsh scripts\smoke-m2.ps1 -FilesOnly`. Expected: OS1 to OS5 PASS and all others PASS.

### Task 3: Defense Guide section

**Files:**
- Modify: `docs/defense-guide/ReClaim Defense Guide.docx` (it was in `ReClaim-Project-Details\` when this plan was written; moved on 2026-12-01)

**Interfaces:**
- Consumes: the design in the spec and the final names from Tasks 1 and 2. Follow the guide's own shape: a Context line, short details, a Taglish quote.

- [ ] **Step 1: Back up and record the baseline.** Ask the owner to close the file in Word. Copy it to the scratchpad. Extract the paragraph list (style plus text) from `word\document.xml`; this is the "before".

- [ ] **Step 2: Edit it** (load `anthropic-skills:docx`; keep the existing styles, tables, numbering and the image). Add: a section *Deploying it (OpenShift)* after *Tech stack* (Context; what a container, Dockerfile, Route and Secret are in one line each; the 4-step Dockerfile in plain words; where the database password lives; what the 30-day Sandbox means; a Taglish quote); three Q&A items under *About the tech* (why OpenShift, where the password is kept, what happens when it expires); a row in *Honest limits* (Sandbox lasts 30 days; not production); a row in *Where things are in the code* for `Dockerfile` and `openshift/`; glossary rows for *Container*, *Dockerfile*, *OpenShift*, *Route*, *Secret* (plain English plus Taglish). Say the deployment is *written, not yet run on a real Sandbox* until the owner has run it, and give the date.

- [ ] **Step 3: Check it.** Extract the paragraphs again and compare with the baseline. Expected: the only differences are the added items above, and no existing paragraph changed. The `.docx` must open (valid zip; convert it to PDF if LibreOffice is available and look at the new pages). Report the new headings.

### Task 4: Final gate and handoff

**Files:** none changed.

- [ ] **Step 1: Gate.** `ant clean dist` succeeds (`JAVA_HOME` and the NetBeans Ant path as in the earlier build); `pwsh scripts\smoke-m2.ps1 -FilesOnly` passes OS1 to OS5 and everything else; the bytecode dump (`dump.ps1 -Tag final3`) equals the baseline (check 10); `git grep -n -i -E "password *= *\"?[^$\" ]"` over the new files (`Dockerfile`, `openshift/`, `docs/openshift-setup.md`) finds no literal password, and `git ls-files` shows no `smartmatch.properties` and no `.war` (check 6).
- [ ] **Step 2: Report, with criteria and outcome separate.** List each spec check 1 to 11 with: what was run, what happened, or "needs the Sandbox, not run". Say what the local dry runs showed and what they cannot show. Leave everything uncommitted. Give the owner the list of what they do next: `git add` and push (their approval), make the repo public if it isn't, start the Sandbox, follow the guide.

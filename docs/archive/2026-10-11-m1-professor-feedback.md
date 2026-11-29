> **Archived 2026-11-29.** The Milestone 1 professor-feedback plan, carried out and submitted in October 2026. Kept as history.

# M1 professor-feedback pass: implementation plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Apply the instructor's feedback to the M1 app: no `ServletContext` storage, visible signed-in user and role, toast confirmations, validation in beans, first/last names, duplicate-report refusal, academic theme.

**Architecture:** Per-session DAOs handed out by one helper (`SessionData`), seed data as code constants (`SeedData`), one account mirrored into an HttpOnly cookie for returning users. Validation moves into two request beans. Everything else (JSP layout, servlets, DAO signatures) stays as it is.

**Tech Stack:** Java 17+ source level, `javax.servlet` 4.0 (Tomcat 9), JSTL 1.2, Bootstrap 5.3.3 via CDN, Ant (NetBeans), PowerShell smoke script with `curl.exe`.

**Spec:** `docs/superpowers/specs/2026-10-11-m1-professor-feedback-design.md`

## Global Constraints

- `javax.servlet.*`, never `jakarta.*`. No new JARs; `web/WEB-INF/lib/` stays `jstl-1.2.jar` only.
- JSPs: JSTL + EL only. No `<%` other than `<%@` and `<%--`. User text goes through `<c:out>`.
- DAO public method signatures stay stable for M2 (`UserDAO.insert/findByEmail`, `ItemReportDAO.insert/findById/search`); `existsDuplicate` is the only addition.
- Every `doPost` ends in `sendRedirect` on success (Post/Redirect/Get).
- Session ids: seeded reports 1 to 4, session reports from 100; demo user id 1, session users from 100.
- The cookie `reclaim_acct`: HttpOnly, path = context path, 30 days, no role field, an account read from it is always `STUDENT`, malformed values are ignored.
- Names: first and last, 60 characters each, both required. Navbar shows "First Last"; reports store "First L.".
- Theme: gold text on navy must reach 4.5:1 (`#c9a45c` on `#1b2a49`). The palette is a guess, not an official UA&P one.
- Conventional Commits, branch `feat/m1-professor-feedback`. **No `git push`, no PR.** Never commit `.env*`, `META-INF/context.xml` with a password, or `smartmatch.properties`.
- **Every commit message in this plan ends with the session's attribution trailers**, a blank line after the body then:
  `Co-Authored-By: Claude Sonnet 5.5 <noreply@anthropic.com>` and `Claude-Session: https://claude.ai/code/session_01CFWW3zXRYneGm7WDVknwwT`
  (use the trailers the executing session specifies if it is a different one). The commit commands below show the subject line only; pass the body and trailers with extra `-m` arguments.
- Fallback if the build or smoke run is not green by the evening: submit commit `6f79831` (clean tree).

## Spec amendments found while planning

These differ from the spec text. They are applied to the spec in Task 1 step 8 so no two documents disagree. **Reviewer: please confirm or reject each.**

| # | Spec says | Plan does | Why |
| :---- | :---- | :---- | :---- |
| A | Criterion 21: item page "does not show `Tester`" | The **Reported by** value equals `Smoke T.`; the check is scoped to that field | The navbar legitimately shows the viewer's own full name, and the report can only be viewed from the jar that filed it, so a page-wide "no Tester" is impossible to satisfy |
| B | Criterion 14: no `getServletContext().getAttribute/setAttribute` | Any `ServletContext` or `getServletContext(` in `src\java` fails | The narrow pattern passes after `ServletContext c = getServletContext(); c.setAttribute(...)`. Same intent, harder to dodge |
| C | Criterion 28: `CLAUDE.md`, `docs/milestone-1.md` | Also `README.md` and Java comments; lines containing "supersed" are exempt | `README.md` has the same stale sentence; the decisions table must be able to say the old row is superseded |
| D | Criterion 25 | The flash message must be rendered as a Bootstrap toast | The spec's Design section asks for a toast; no numbered criterion checked it |
| E | Cookie holds "the base64url encoding of email, firstName, lastName and the hash" | Each field encoded separately, joined with `.` | Names can contain any character; a separator outside the base64url alphabet keeps parsing unambiguous |
| F | Not in spec | `Passwords.verify` returns `false` for malformed hashes and for iteration counts above 210,000 (what `hash()` produces) | The hash now round-trips through a client-controlled cookie. Without this, a garbage cookie gives a 500 at login and a forged `1999999999:...` hash pins a Tomcat thread for minutes. Criterion 18 ("not a 500") cannot hold without it |

**Found, not changed:** `RegisterServlet` trims the password, `LoginServlet` does not, so a password with leading or trailing spaces registers but cannot log in. Pre-existing; the spec says validation rules do not change. Say if you want it fixed (one line in each servlet).

**Consequence not in the spec's "accepted" list:** logout keeps the session, so a second account logging in on the same browser session sees the first account's reports on the board. It follows from "reports survive logout" and is documented in Task 7.

## Review Focus

Failure modes the spec implies but its numbered criteria do not exercise, most likely first. Each has a test in the task that owns the code.

1. **Forged or garbage `reclaim_acct`**, including a hash claiming 1,999,999,999 iterations: expect the normal login page, "Invalid email or password.", no 500, returns in seconds. Smoke check 18 (written Task 1, made green Task 3).
2. **Email case**: `SMOKE…@EXAMPLE.COM` after `smoke…@example.com`, and `STUDENT@reclaim.test`, must count as already registered. Smoke check 5 (Task 1, green from baseline, guards Task 3's rewrite of `UserDAO`).
3. **Accented names** (`Zoë Ñoño`) must survive form → session → cookie → new session without turning into `Ã«`. Manual browser step, Task 3 (smoke cannot pass non-ASCII through `curl.exe` arguments reliably).
4. **Name length boundaries**: 61-character first name rejected, 60-character last name accepted. Smoke check 22 (Task 1, green Task 2).
5. **Same item, other type or other date is allowed**; same type, name differing only in case, same date is refused. Smoke check 26 (Task 1, green Task 5).

Not testable by the smoke script, covered by inspection: two simultaneous identical POSTs. Task 5 serialises check-and-insert on the per-session DAO.

## File structure

| File | Change | Responsibility |
| :---- | :---- | :---- |
| `scripts/smoke-m1.ps1` | rewrite | All 28 criteria; `-FilesOnly` for the source-tree ones |
| `docs/milestone-1.md` | edit | Criteria, decisions, deferred list, known limits |
| `CLAUDE.md`, `README.md` | edit | Storage description, layout, package list |
| `src/java/.../model/User.java`, `SessionUser.java` | edit | First/last names, short name, role label, `Serializable` |
| `src/java/.../model/ItemReport.java` | edit | `Serializable` |
| `src/java/.../model/ReportType.java` | edit | `parse(String)` moved here from `BoardServlet` |
| `src/java/.../model/RegisterForm.java`, `ReportForm.java` | create | Request beans, own `validate()` |
| `src/java/.../dao/SeedData.java` | create | Demo user and four seed reports as constants |
| `src/java/.../dao/UserDAO.java`, `ItemReportDAO.java` | edit | Per-session, `Serializable`, seeds merged, `existsDuplicate` |
| `src/java/.../util/SessionData.java` | create | Hands out per-session DAOs; reads and writes the account cookie |
| `src/java/.../util/Passwords.java` | edit | `verify` hardened (amendment F) |
| `src/java/.../controller/*Servlet.java` (6) | edit | Use `SessionData` and the beans; flashes; logout keeps session |
| `src/java/.../listener/AppContextListener.java` | delete | |
| `web/WEB-INF/includes/header.jsp`, `footer.jsp` | edit | Signed-in line, role badge, toast, stylesheet link, Bootstrap JS |
| `web/WEB-INF/pages/register.jsp`, `report_form.jsp` | edit | First/last name fields; read from `${form.*}` |
| `web/css/reclaim.css` | create | Theme |

Paths below abbreviate `src/java/asia/uap/reclaim/` as `…/`.

## How "red then green" works here

The smoke script is the check. Task 1 writes it and runs it against the **unchanged** app, and the exact set of failures is predicted below before the run. Every later task starts from the previous task's run (its remaining FAIL list is that task's red state) and ends with a run whose FAIL list must equal the prediction. A check that fails with a status code or a body mismatch is the right reason. A check that fails with `got 0` (curl error), a PowerShell exception, or a 500 is a broken script or broken app, not progress.

| After | Expected remaining FAIL checks | Count |
| :---- | :---- | :---- |
| Task 1 (baseline, old code) | 14 no ServletContext · 23 no errors.add · 28 no application-scope wording · 19 account cookie is HttpOnly · 20 page after registering shows full name and Student badge · 20 blank last name rejected · 20 no account created for blank last name · 24 board / item page / report form (3) · 21 reporter shown as short name · 25 login toast · 25 logout message · 26 same report again rejected · 26 board has one copy · 17 jar A holds the account cookie · 17 cookie-only jar does not see jar A's report · 15 fresh jar does not see jar A's report · 22 first name of 61 characters rejected · 27 stylesheet is served · 27 every page links the stylesheet | 21 |
| Task 2 | drops: 23, 21, 20 blank ×2, 22 first name | 16 |
| Task 3 | drops: 14, 19, 17 ×2, 15, 25 logout | 10 |
| Task 4 | drops: 20 page, 24 ×3, 25 login | 5 |
| Task 5 | drops: 26 ×2 | 3 |
| Task 6 | drops: 27 ×2 | 1 (28) |
| Task 7 | drops: 28 | 0 |

---

### Task 1: Criteria, smoke script, baseline run

**Files:**
- Create: `docs/superpowers/plans/2026-10-11-m1-professor-feedback.md` (this file, already written), scratch `%TEMP%\reclaim-deploy.ps1`
- Modify: `docs/milestone-1.md` (criteria section only), `scripts/smoke-m1.ps1` (rewrite), `docs/superpowers/specs/2026-10-11-m1-professor-feedback-design.md` (amendments)

**Interfaces:**
- Produces: `scripts/smoke-m1.ps1 [-BaseUrl <url>] [-FilesOnly]`, exit code 1 if any check fails. Check names are stable; the table above refers to them.
- Produces: `%TEMP%\reclaim-deploy.ps1`, which builds, redeploys and waits for `/login` to answer 200.

- [ ] **Step 1: Branch**

```powershell
cd C:\Users\alxvlo\Documents\NetBeansProjects\ReClaim
git switch -c feat/m1-professor-feedback
git status --short
```
Expected: `?? docs/superpowers/` only.

- [ ] **Step 2: Write the deploy helper (scratch, not committed)**

Ant is not on `PATH` and the default `java` is a JRE; NetBeans bundles Ant and an Adoptium JDK 21 is installed. Tomcat 9.0.121 is in `Downloads` (that is the server NetBeans registered, per `nbproject\private\private.properties`).

Save as `$env:TEMP\reclaim-deploy.ps1`:

```powershell
$ErrorActionPreference = "Stop"
$env:JAVA_HOME = "C:\Program Files\Eclipse Adoptium\jdk-21.0.12.101-hotspot"
$env:CATALINA_HOME = "C:\Users\alxvlo\Downloads\apache-tomcat-9.0.121"
$proj = "C:\Users\alxvlo\Documents\NetBeansProjects\ReClaim"

& "C:\Program Files\Apache NetBeans\extide\ant\bin\ant.bat" -f "$proj\build.xml" clean dist
if ($LASTEXITCODE) { throw "ant failed ($LASTEXITCODE)" }

if (Get-NetTCPConnection -LocalPort 8080 -State Listen -ErrorAction SilentlyContinue) {
    & "$env:CATALINA_HOME\bin\shutdown.bat" | Out-Null
    while (Get-NetTCPConnection -LocalPort 8080 -State Listen -ErrorAction SilentlyContinue) { Start-Sleep 1 }
}
Remove-Item "$env:CATALINA_HOME\webapps\ReClaim*", "$env:CATALINA_HOME\work\Catalina\localhost\ReClaim" -Recurse -Force -ErrorAction SilentlyContinue
Copy-Item "$proj\dist\ReClaim.war" "$env:CATALINA_HOME\webapps\"
Start-Process "$env:CATALINA_HOME\bin\startup.bat" -WindowStyle Minimized

for ($i = 0; $i -lt 90; $i++) {
    if ((& curl.exe -s -o NUL -w "%{http_code}" http://localhost:8080/ReClaim/login) -eq "200") { "Deployed, /login answers 200"; return }
    Start-Sleep 1
}
throw "ReClaim did not come up within 90 s; see $env:CATALINA_HOME\logs\catalina.*.log"
```

- [ ] **Step 3: Deploy the unchanged app (proves the toolchain before anything changes)**

```powershell
pwsh $env:TEMP\reclaim-deploy.ps1
```
Expected: `BUILD SUCCESSFUL` from Ant, then `Deployed, /login answers 200`. If Ant cannot find the servlet API, `nbproject\private\private.properties` (`j2ee.server.home`) is the cause; do not add a servlet JAR to `web/WEB-INF/lib`.

- [ ] **Step 4: Write the acceptance criteria into `docs/milestone-1.md`**

Replace everything from `## Acceptance criteria` to the end of the file with the text below (the Decisions table and deferred row are updated in Task 7). "Jar A" and "jar B" are separate cookie jars, meaning separate browsers.

````markdown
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

Not checked by the script: visual layout and the 4.5:1 contrast ratio (a manual look at each page in a browser), toast timing and
keyboard behaviour, accented names surviving the cookie round trip (manual), the claim that a cookie-sourced account can never gain a
role (true by construction: the cookie has no role field; confirmed by reading `SessionData`), a clean Tomcat restart keeping sessions
(manual, Task 3), and behaviour inside NetBeans' own deploy.
````

- [ ] **Step 5: Write the smoke script**

Replace `scripts/smoke-m1.ps1` entirely. The `TEMP-BASELINE` line in `Register` lets the **old** build register an account (it only reads `fullName`), so the baseline run shows each check failing on its own merits instead of everything cascading from one failed registration. Task 7 deletes it.

```powershell
# Milestone 1 smoke check: docs/milestone-1.md acceptance criteria against a running Tomcat.
# Usage: pwsh scripts/smoke-m1.ps1 [-BaseUrl http://localhost:8080/ReClaim] [-FilesOnly]
# -FilesOnly runs only the source-tree checks (13, 14, 23, 28), which need no server.
param([string]$BaseUrl = "http://localhost:8080/ReClaim", [switch]$FilesOnly)

$root = (Resolve-Path (Join-Path $PSScriptRoot "..")).Path
$tmp = Join-Path ([IO.Path]::GetTempPath()) "reclaim-smoke"
New-Item -ItemType Directory -Force $tmp | Out-Null
$script:fails = 0

function Req([string]$jar, [string]$method, [string]$path, [hashtable]$form = @{}) {
    $bodyFile = Join-Path $tmp "body.html"
    $headFile = Join-Path $tmp "headers.txt"
    Remove-Item $bodyFile, $headFile -ErrorAction SilentlyContinue   # a failed curl must not return the previous page
    $cargs = @("-s", "--max-time", "30", "-o", $bodyFile, "-D", $headFile, "-w", "%{http_code} %{redirect_url}",
               "-c", $jar, "-b", $jar, "-X", $method)
    foreach ($k in $form.Keys) { $cargs += @("--data-urlencode", "$k=$($form[$k])") }
    $out = (& curl.exe @cargs "$BaseUrl$path") -split " ", 2
    [pscustomobject]@{
        Code = [int]$out[0]; Location = $out[1]
        Body = (Get-Content $bodyFile -Raw -ErrorAction SilentlyContinue) + ""
        Headers = (Get-Content $headFile -Raw -ErrorAction SilentlyContinue) + ""
    }
}

function Check([string]$name, [bool]$ok, [string]$detail = "") {
    if ($ok) { Write-Host "PASS  $name" -ForegroundColor Green }
    else { Write-Host "FAIL  $name  $detail" -ForegroundColor Red; $script:fails++ }
}

function Finish {
    Write-Host ""
    if ($script:fails) { Write-Host "$script:fails check(s) failed" -ForegroundColor Red; exit 1 }
    Write-Host "All checks passed" -ForegroundColor Green
    exit 0
}

function Jar([string]$name) {
    $p = Join-Path $tmp "jar-$name.txt"
    Remove-Item $p -ErrorAction SilentlyContinue
    $p
}

function Register([string]$jar, [string]$mail, [string]$first, [string]$last, [string]$pw, [string]$confirm = $pw) {
    Req $jar POST "/register" @{
        email = $mail; firstName = $first; lastName = $last; password = $pw; confirm = $confirm
        fullName = "$first $last".Trim()   # TEMP-BASELINE: lets the pre-change build register; deleted in Task 7
    }
}

function FileReport([string]$jar, [string]$name, [string]$date, [string]$type = "LOST") {
    Req $jar POST "/app/reports/new" @{ type = $type; itemName = $name; category = "Bags"
        description = "smoke $name"; location = "Gate"; dateLostFound = $date }
}

function B64u([string]$s) {
    [Convert]::ToBase64String([Text.Encoding]::UTF8.GetBytes($s)).TrimEnd("=").Replace("+", "-").Replace("/", "_")
}

function HitList($hits) { ($hits | ForEach-Object { "$($_.Filename):$($_.LineNumber)" }) -join ", " }

# ---- Source-tree checks (no server needed) ------------------------------------------------------

# 13. No scriptlets (directives <%@ and comments <%-- allowed). The count guards against a wrong path.
$jsps = @(Get-ChildItem (Join-Path $root "web") -Recurse -Filter *.jsp)
Check "13 found JSPs to scan" ($jsps.Count -gt 0) "scanned 0 files"
$hits = $jsps | Select-String -Pattern '<%(?![@-])'
Check "13 no scriptlets in JSPs" (-not $hits) (HitList $hits)

# 14. Nothing stored in ServletContext. Stricter than the old wording: any use of the type or accessor fails.
$java = @(Get-ChildItem (Join-Path $root "src\java") -Recurse -Filter *.java)
Check "14 found Java sources" ($java.Count -gt 0) "scanned 0 files"
$hits = $java | Select-String -Pattern 'ServletContext|getServletContext\('
Check "14 no ServletContext in Java sources" (-not $hits) (HitList $hits)

# 23. Validation lives in the beans, not the servlets.
$servlets = @($java | Where-Object { $_.Name -in "RegisterServlet.java", "ReportFormServlet.java" })
Check "23 found both servlets" ($servlets.Count -eq 2) "found $($servlets.Count)"
$hits = $servlets | Select-String -Pattern 'errors\.add\('
Check "23 no errors.add in Register/ReportForm servlets" (-not $hits) (HitList $hits)

# 28. Docs and comments no longer describe application-scope storage (a line saying it was superseded is fine).
$docs = "CLAUDE.md", "README.md", "docs\milestone-1.md" | ForEach-Object { Join-Path $root $_ }
$hits = Select-String -Path ($docs + $java.FullName) -Pattern 'application scope|AppContextListener' |
    Where-Object { $_.Line -notmatch 'supersed' }
Check "28 no application-scope wording left" (-not $hits) (HitList $hits)

if ($FilesOnly) { Finish }

# ---- HTTP checks --------------------------------------------------------------------------------
Remove-Item (Join-Path $tmp "jar-*.txt") -ErrorAction SilentlyContinue
$a = Jar "a"; $b = Jar "b"; $c = Jar "c"; $d = Jar "d"; $e = Jar "e"; $f = Jar "f"
$stamp = [DateTime]::Now.Ticks
$email = "smoke$stamp@example.com"
$pw = "password123"
$today = (Get-Date).ToString("yyyy-MM-dd")
$yesterday = (Get-Date).AddDays(-1).ToString("yyyy-MM-dd")
$tomorrow = (Get-Date).AddDays(1).ToString("yyyy-MM-dd")
$signedIn = 'Signed in as[\s\S]{0,200}Smoke Tester[\s\S]{0,200}Student'
$pages = [ordered]@{}   # page name -> body, for the "every page links the stylesheet" check

# 1, 2. Logged out
$r = Req $a GET "/app/board"
Check "1 logged-out board redirects to login" ($r.Code -eq 302 -and $r.Location -match "/ReClaim/login") "got $($r.Code) $($r.Location)"
$r = Req $a GET "/login"
$pages["login"] = $r.Body
Check "2 login page has form" ($r.Code -eq 200 -and $r.Body -match 'name="password"') "got $($r.Code)"
$pages["register"] = (Req (Jar "x") GET "/register").Body

# 4, 19, 20, 24. Register, cookie, signed-in line
$r = Register $a $email "Smoke" "Tester" $pw
Check "4 register redirects to board" ($r.Code -eq 302 -and $r.Location -match "/app/board") "got $($r.Code) $($r.Location)"
Check "19 account cookie is HttpOnly" ($r.Headers -match '(?im)^Set-Cookie:\s*reclaim_acct=[^\r\n]*HttpOnly') "no HttpOnly reclaim_acct Set-Cookie"
$r = Req $a GET "/app/board"
$pages["board"] = $r.Body
Check "4 board reachable after register" ($r.Code -eq 200) "got $($r.Code)"
Check "20 page after registering shows full name and Student badge" `
    ($r.Body -match 'Smoke Tester' -and $r.Body -match 'class="badge[^"]*"[^>]*>\s*Student\s*<') "no Student badge"
Check "24 board shows Signed in as, name and role" ($r.Body -match $signedIn) "pattern not found"

# 6, 25, 9, 10, 21, 24. File a report (PRG), then view it
$r = Req $a POST "/app/reports/new" @{ type = "LOST"; itemName = "Casio scientific calculator"; category = "Electronics"
    description = "Silver, name in marker <script>alert(1)</script>"; location = "Room 304"; dateLostFound = $today }
Check "6 report POST redirects (PRG)" ($r.Code -eq 302 -and $r.Location -match "items/view\?id=(\d+)") "got $($r.Code) $($r.Location)"
$id = if ($r.Location -match "id=(\d+)") { $Matches[1] } else { "0" }
$first = Req $a GET "/app/items/view?id=$id"
$item = Req $a GET "/app/items/view?id=$id"
$pages["item"] = $item.Body
Check "25 report-filed message shows once" ($first.Body -match "Report filed" -and $item.Body -notmatch "Report filed") ""
Check "9 item view shows details" ($item.Code -eq 200 -and $item.Body -match "Room 304") "got $($item.Code)"
Check "10 user text is escaped" ($item.Body -match "&lt;script&gt;alert\(1\)" -and $item.Body -notmatch "<script>alert\(1\)") ""
$by = if ($item.Body -match '(?s)Reported by</dt>\s*<dd[^>]*>(.*?)</dd>') { $Matches[1].Trim() } else { "<no Reported-by field>" }
Check "21 reporter shown as short name" ($by -eq "Smoke T.") "Reported by was '$by'"
Check "24 item page shows Signed in as, name and role" ($item.Body -match $signedIn) "pattern not found"
$r = Req $a GET "/app/items/view?id=999999"
Check "9 unknown item is 404" ($r.Code -eq 404) "got $($r.Code)"

# 6, 7, 8. Search and validation
$r = Req $a GET "/app/board?q=casio"
Check "6 board search finds report" ($r.Body -match "Casio scientific calculator") "not found"
$r = Req $a GET "/app/board?q=zzzz-nothing"
Check "7 non-matching search excludes it" ($r.Body -notmatch "Casio scientific calculator" -and $r.Body -match "No reports match") ""
$token = "nosave$stamp"
$r = Req $a POST "/app/reports/new" @{ type = "FOUND"; itemName = ""; category = "Keys"; description = $token; location = ""; dateLostFound = $today }
Check "8 missing item name shows error" ($r.Code -eq 200 -and $r.Body -match "Item name is required") "got $($r.Code)"
$r = Req $a GET "/app/board?q=$token"
Check "8 invalid report not saved" ($r.Body -match "No reports match") ""
$r = Req $a GET "/app/reports/new"
$pages["report form"] = $r.Body
Check "24 report form shows Signed in as, name and role" ($r.Body -match $signedIn) "pattern not found"

# 22. Report boundaries
$r = FileReport $a ("x" * 101) $today
Check "22 item name of 101 characters rejected" ($r.Code -eq 200 -and $r.Body -match "100 characters or fewer") "got $($r.Code)"
$r = FileReport $a ("y" * 100) $today
Check "22 item name of 100 characters accepted" ($r.Code -eq 302) "got $($r.Code)"
$r = FileReport $a "Future$stamp" $tomorrow
Check "22 future date rejected" ($r.Code -eq 200 -and $r.Body -match "future") "got $($r.Code)"

# 26. Duplicate reports
$dup = "Dupe$stamp"
$r = FileReport $a $dup $today
Check "26 first filing accepted" ($r.Code -eq 302) "got $($r.Code)"
$r = FileReport $a $dup.ToUpper() $today   # differs only by case
Check "26 same report again rejected" ($r.Code -eq 200 -and $r.Body -match "already filed") "got $($r.Code)"
$r = Req $a GET "/app/board?q=$dup"
Check "26 board has one copy" (([regex]::Matches($r.Body, 'items/view\?id=')).Count -eq 1) "copies: $(([regex]::Matches($r.Body, 'items/view\?id=')).Count)"
$r = FileReport $a $dup $yesterday
Check "26 same report on another date accepted" ($r.Code -eq 302) "got $($r.Code)"
$r = FileReport $a $dup $today "FOUND"
Check "26 same item filed as the other type accepted" ($r.Code -eq 302) "got $($r.Code)"

# 11, 25. Logout
$r = Req $a POST "/logout"
Check "11 logout redirects" ($r.Code -eq 302) "got $($r.Code)"
$r = Req $a GET "/app/board"
Check "11 board after logout redirects to login" ($r.Code -eq 302 -and $r.Location -match "/ReClaim/login") "got $($r.Code) $($r.Location)"
$r = Req $a GET "/login"; $r2 = Req $a GET "/login"
Check "25 logout message shows once" ($r.Body -match "logged out" -and $r2.Body -notmatch "logged out") ""

# 3, 25, 16. Log back in, same jar
$r = Req $a POST "/login" @{ email = $email; password = "wrong-password" }
Check "3 wrong password shows generic error" ($r.Code -eq 200 -and $r.Body -match "Invalid email or password\.") "got $($r.Code)"
$r = Req $a POST "/login" @{ email = "nobody$stamp@example.com"; password = $pw }
Check "3 unknown email shows same error" ($r.Code -eq 200 -and $r.Body -match "Invalid email or password\.") "got $($r.Code)"
$r = Req $a POST "/login" @{ email = $email; password = $pw }
Check "3 correct password logs in" ($r.Code -eq 302 -and $r.Location -match "/app/board") "got $($r.Code) $($r.Location)"
$r = Req $a GET "/app/board"; $r2 = Req $a GET "/app/board"
Check "25 login shows a Welcome back toast once" `
    ($r.Body -match 'class="toast [^"]*"[\s\S]{0,400}Welcome back' -and $r2.Body -notmatch "Welcome back") ""
$r = Req $a GET "/app/board?q=casio"
Check "16 report survives logout and login in the same jar" ($r.Body -match "Casio scientific calculator") "not on board"

# 5. Duplicate accounts
$r = Register $a $email "Dup" "Licate" $pw
Check "5 duplicate email rejected in the same jar" ($r.Code -eq 200 -and $r.Body -match "already registered") "got $($r.Code)"
Check "5 rejected duplicate sets no account cookie" ($r.Headers -notmatch 'reclaim_acct=') "a cookie was set"
$r = Register $a $email.ToUpper() "Dup" "Licate" $pw
Check "5 duplicate email differing in case rejected" ($r.Code -eq 200 -and $r.Body -match "already registered") "got $($r.Code)"
$r = Register $c "STUDENT@reclaim.test" "Dup" "Demo" $pw
Check "5 demo email rejected in a fresh jar" ($r.Code -eq 200 -and $r.Body -match "already registered") "got $($r.Code)"

# 15. A second browser
$r = Req $b POST "/login" @{ email = "student@reclaim.test"; password = "password123" }
Check "15 demo account logs in from a fresh jar" ($r.Code -eq 302 -and $r.Location -match "/app/board") "got $($r.Code) $($r.Location)"
$r = Req $b GET "/app/board"
$seeds = "blue tumbler", "Keys on a red lanyard", "Student ID", "Black folding umbrella"
Check "15 fresh jar sees the four seeded reports" (@($seeds | Where-Object { $r.Body -notmatch [regex]::Escape($_) }).Count -eq 0) "missing seeds"
Check "15 fresh jar does not see jar A's report" ($r.Body -notmatch "Casio scientific calculator") "jar A's report is visible"
$r = Req $b GET "/app/items/view?id=1"
Check "9 seeded item opens by id" ($r.Code -eq 200 -and $r.Body -match "blue tumbler") "got $($r.Code)"

# 17. Expired session stand-in: a jar holding only the account cookie
Check "17 jar A holds the account cookie" ((Get-Content $a -Raw) -match "reclaim_acct") "no reclaim_acct in jar A"
Set-Content $d (@("# Netscape HTTP Cookie File") + @(Get-Content $a | Where-Object { $_ -match "reclaim_acct" }))
$r = Req $d POST "/login" @{ email = $email; password = $pw }
Check "17 cookie-only jar logs in with the registered password" ($r.Code -eq 302 -and $r.Location -match "/app/board") "got $($r.Code) $($r.Location)"
$r = Req $d GET "/app/board?q=casio"
Check "17 cookie-only jar does not see jar A's report" `
    ($r.Code -eq 200 -and $r.Body -notmatch "Casio scientific calculator" -and $r.Body -match "No reports match") "got $($r.Code)"

# 18. Garbage account cookies
$uri = [uri]$BaseUrl
$cookiePath = $uri.AbsolutePath.TrimEnd("/")
$bad = [ordered]@{
    "not one we wrote"                = "garbage"
    "right shape, hash is not PBKDF2" = "$(B64u 'ghost@example.com').$(B64u 'G').$(B64u 'H').$(B64u 'nothash')"
    "forged 1,999,999,999 iterations" = "$(B64u 'ghost@example.com').$(B64u 'G').$(B64u 'H').$(B64u '1999999999:AAAA:AAAA')"
}
$n = 0
foreach ($label in $bad.Keys) {
    $j = Jar "garbage$((++$n))"
    Set-Content $j @("# Netscape HTTP Cookie File", "$($uri.Host)`tFALSE`t$cookiePath`tFALSE`t4102444800`treclaim_acct`t$($bad[$label])")
    $r1 = Req $j GET "/login"
    $sw = [Diagnostics.Stopwatch]::StartNew()
    $r2 = Req $j POST "/login" @{ email = "ghost@example.com"; password = $pw }
    $sw.Stop()
    Check "18 [$label] login page loads" ($r1.Code -eq 200 -and $r1.Body -match 'name="password"') "got $($r1.Code)"
    Check "18 [$label] cannot log in with it" `
        ($r2.Code -eq 200 -and $r2.Body -match "Invalid email or password\." -and $sw.Elapsed.TotalSeconds -lt 10) `
        "got $($r2.Code) after $([int]$sw.Elapsed.TotalSeconds) s"
}

# 20, 22. Name and password rules, in fresh jars
$blank = "blank$stamp@example.com"
$r = Register $f $blank "Blank" "" $pw
Check "20 blank last name rejected" ($r.Code -eq 200 -and $r.Body -match "Last name is required\.") "got $($r.Code)"
$r = Req $f POST "/login" @{ email = $blank; password = $pw }
Check "20 no account created for blank last name" ($r.Code -eq 200 -and $r.Body -match "Invalid email or password\.") "got $($r.Code)"
$r = Register (Jar "e1") "e1$stamp@example.com" ("f" * 61) "Name" $pw
Check "22 first name of 61 characters rejected" ($r.Code -eq 200 -and $r.Body -match "60 characters or fewer") "got $($r.Code)"
$r = Register (Jar "e2") "e2$stamp@example.com" "Name" ("l" * 60) $pw
Check "22 last name of 60 characters accepted" ($r.Code -eq 302) "got $($r.Code)"
$r = Register (Jar "e3") "e3$stamp@example.com" "Pw" "Seven" "1234567"
Check "22 password of 7 characters rejected" ($r.Code -eq 200 -and $r.Body -match "at least 8") "got $($r.Code)"
$r = Register (Jar "e4") "e4$stamp@example.com" "Pw" "Eight" "12345678"
Check "22 password of 8 characters accepted" ($r.Code -eq 302) "got $($r.Code)"

# 27. Stylesheet
$r = Req $a GET "/css/reclaim.css"
Check "27 stylesheet is served" ($r.Code -eq 200) "got $($r.Code)"
$unlinked = @($pages.Keys | Where-Object { $pages[$_] -notmatch 'css/reclaim\.css' })
Check "27 every page links the stylesheet" ($unlinked.Count -eq 0) "not linked: $($unlinked -join ', ')"

# 12. JSPs not directly reachable
$r = Req $a GET "/WEB-INF/pages/board.jsp"
Check "12 WEB-INF JSP not reachable" ($r.Code -eq 404) "got $($r.Code)"

Finish
```

- [ ] **Step 6: Run the file checks only; predict, then run**

Prediction (from reading the code, before running): `13 ×2` PASS, `14 found` PASS, `14 no ServletContext` FAIL (controllers and `AppContextListener`), `23 found` PASS, `23 no errors.add` FAIL (both servlets), `28` FAIL (`README.md`, `CLAUDE.md`, `docs/milestone-1.md`, two DAO comments, the listener).

```powershell
pwsh scripts\smoke-m1.ps1 -FilesOnly
```
Expected: exactly those three FAIL lines, each with a `File.java:line` list, exit code 1.

- [ ] **Step 7: Run the full script against the unchanged deployment, compare to the prediction**

```powershell
pwsh scripts\smoke-m1.ps1 *>&1 | Tee-Object $env:TEMP\reclaim-smoke-baseline.txt | Select-String '^FAIL'
```
Expected: exactly the 21 FAIL checks in the table above ("After Task 1"), and `21 check(s) failed`. For each FAIL, read the detail text: it must be a status or body mismatch (`got 200`, `pattern not found`, `Reported by was 'Smoke Tester'`, `copies: 2`). If a check outside the 21 fails, or one of the 21 passes, or any detail says `got 0`, **stop and fix the script** (never the app) and re-run. Record the baseline output in the final report.

- [ ] **Step 8: Apply the amendments to the spec**

In `docs/superpowers/specs/2026-10-11-m1-professor-feedback-design.md`:
1. Status line: `Status: draft, awaiting review.` becomes `Status: approved 2026-10-11 ("proceed with the spec"); amended by docs/superpowers/plans/2026-10-11-m1-professor-feedback.md, amendments A to F.`
2. Criterion 14: append ` The check flags any use of ServletContext or getServletContext(.`
3. Criterion 21: replace with `The item page for a report filed by "Smoke Tester" shows "Smoke T." as its Reported by value.`
4. Criterion 25: append ` The login message is rendered as a Bootstrap toast.`
5. Criterion 28: replace with the text of criterion 28 in `docs/milestone-1.md` (Step 4).
6. Names section: after the `getShortName()` sentence add nothing; in the Storage section, after "A malformed cookie is ignored." add ` Each field is base64url-encoded separately and the four are joined with ".".`
7. Storage section, end: add `Passwords.verify returns false for malformed hashes and for iteration counts above the 210,000 that hash() produces, because the hash now arrives from a client-controlled cookie.`
8. Criterion 22: append ` A first name of 61 characters is rejected and a last name of 60 accepted.`

- [ ] **Step 9: Save the machine facts as auto memory**

Write `C:\Users\alxvlo\.claude\projects\C--Users-alxvlo-Documents-NetBeansProjects-ReClaim\memory\reclaim-build-env.md`:

```markdown
---
name: reclaim-build-env
description: How to build and deploy ReClaim on this machine (Ant, JDK and Tomcat are not on PATH)
metadata:
  type: reference
---

`ant` is not on PATH and the default `java` is a JRE. Use NetBeans' bundled Ant
(`C:\Program Files\Apache NetBeans\extide\ant\bin\ant.bat`) with
`JAVA_HOME=C:\Program Files\Eclipse Adoptium\jdk-21.0.12.101-hotspot`.
Tomcat 9.0.121 is at `C:\Users\alxvlo\Downloads\apache-tomcat-9.0.121` (the server NetBeans registered).
`nbproject\private\private.properties` supplies `j2ee.server.home`, which is where the servlet API comes from.
Redeploy: delete `webapps\ReClaim*` and `work\Catalina\localhost\ReClaim`, copy `dist\ReClaim.war`, restart.
A helper lived in `%TEMP%\reclaim-deploy.ps1`; the plan in `docs/superpowers/plans/` has its text.

**Why:** found on 2026-10-11 while planning the M1 professor-feedback pass.
**How to apply:** use these paths instead of searching again; re-check them if a command says not found.
```

Add to `MEMORY.md`: `- [ReClaim build env](reclaim-build-env.md) — Ant/JDK/Tomcat paths; none are on PATH`

- [ ] **Step 10: Commit**

```powershell
git add docs/superpowers docs/milestone-1.md scripts/smoke-m1.ps1
git commit -m "test: write M1 feedback acceptance criteria and extend smoke script"
```
Body: criteria 14 to 28 written before implementation; baseline run fails 21 checks on the unchanged build (see plan Task 1).

---

### Task 2: Names and validation beans

Makes green: `23 no errors.add`, `21 reporter shown as short name`, `20 blank last name rejected`, `20 no account created for blank last name`, `22 first name of 61 characters rejected`. Covers spec sections "Names" and "Validation in beans". Review Focus 4.

**Files:**
- Modify: `…/model/ReportType.java`, `…/model/User.java`, `…/model/SessionUser.java`, `…/controller/BoardServlet.java`, `…/controller/RegisterServlet.java`, `…/controller/ReportFormServlet.java`, `…/listener/AppContextListener.java` (constructor change only; deleted in Task 3), `web/WEB-INF/pages/register.jsp`, `web/WEB-INF/pages/report_form.jsp`
- Create: `…/model/RegisterForm.java`, `…/model/ReportForm.java`

**Interfaces:**
- Produces: `ReportType.parse(String) : ReportType` (null for blank or unknown).
- Produces: `User(String email, String firstName, String lastName, String passwordHash, String role)`; `getFirstName()`, `getLastName()`, `getFullName()` ("First Last"), `getShortName()` ("First L.").
- Produces: `SessionUser`: `getId()`, `getFirstName()`, `getName()` ("First Last"), `getShortName()`, `getRole()`, `getRoleLabel()` ("Student").
- Produces: `RegisterForm(String email, String firstName, String lastName, String password, String confirm)` with `validate() : List<String>`, getters `getEmail/getFirstName/getLastName/getPassword`.
- Produces: `ReportForm(String type, String itemName, String category, String description, String location, String dateLostFound)` with `validate() : List<String>`, getters `getType() : ReportType`, `getItemName/getCategory/getDescription/getLocation/getDateLostFound() : String`, `getDate() : LocalDate` (null if unparseable), `getCategories() : List<String>`.

- [ ] **Step 1: Confirm the red state**

The remaining FAIL list from Task 1 step 7 is the red state: the five checks above fail with `got 302`, `pattern not found`, `Reported by was 'Smoke Tester'`, `got 302` respectively. Nothing to run.

- [ ] **Step 2: `ReportType` gets `parse`**

```java
package asia.uap.reclaim.model;

public enum ReportType {
    LOST, FOUND;

    /** @return null for blank or unknown text */
    public static ReportType parse(String s) {
        try {
            return s == null || s.isEmpty() ? null : valueOf(s);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
```

- [ ] **Step 3: `User` and `SessionUser`**

`…/model/User.java`:

```java
package asia.uap.reclaim.model;

import java.io.Serializable;

public class User implements Serializable {

    private int id;
    private final String email;
    private final String firstName;
    private final String lastName;
    private final String passwordHash;
    private final String role;

    public User(String email, String firstName, String lastName, String passwordHash, String role) {
        this.email = email;
        this.firstName = firstName;
        this.lastName = lastName;
        this.passwordHash = passwordHash;
        this.role = role;
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }
    public String getEmail() { return email; }
    public String getFirstName() { return firstName; }
    public String getLastName() { return lastName; }
    public String getFullName() { return firstName + " " + lastName; }
    public String getPasswordHash() { return passwordHash; }
    public String getRole() { return role; }

    /** "First L.": what other users see. Cut by code point so an initial outside the BMP is not split. */
    public String getShortName() {
        return firstName + " " + lastName.substring(0, lastName.offsetByCodePoints(0, 1)) + ".";
    }
}
```

`…/model/SessionUser.java`:

```java
package asia.uap.reclaim.model;

/** What the session keeps about the logged-in user: never the password hash. */
public class SessionUser implements java.io.Serializable {

    private final int id;
    private final String firstName;
    private final String name;
    private final String shortName;
    private final String role;

    public SessionUser(User user) {
        this.id = user.getId();
        this.firstName = user.getFirstName();
        this.name = user.getFullName();
        this.shortName = user.getShortName();
        this.role = user.getRole();
    }

    public int getId() { return id; }
    public String getFirstName() { return firstName; }
    public String getName() { return name; }
    public String getShortName() { return shortName; }
    public String getRole() { return role; }

    /** "STUDENT" becomes "Student" */
    public String getRoleLabel() { return role.charAt(0) + role.substring(1).toLowerCase(); }
}
```

- [ ] **Step 4: The two beans**

`…/model/RegisterForm.java`:

```java
package asia.uap.reclaim.model;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/** A registration as typed. Fields arrive trimmed; validate() is the only place the rules live. */
public class RegisterForm {

    private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    private final String email;
    private final String firstName;
    private final String lastName;
    private final String password;
    private final String confirm;

    public RegisterForm(String email, String firstName, String lastName, String password, String confirm) {
        this.email = email;
        this.firstName = firstName;
        this.lastName = lastName;
        this.password = password;
        this.confirm = confirm;
    }

    public String getEmail() { return email; }
    public String getFirstName() { return firstName; }
    public String getLastName() { return lastName; }
    public String getPassword() { return password; }

    public List<String> validate() {
        List<String> errors = new ArrayList<>();
        if (email.length() > 120 || !EMAIL.matcher(email).matches()) errors.add("Enter a valid email address.");
        if (firstName.isEmpty()) errors.add("First name is required.");
        if (firstName.length() > 60) errors.add("First name must be 60 characters or fewer.");
        if (lastName.isEmpty()) errors.add("Last name is required.");
        if (lastName.length() > 60) errors.add("Last name must be 60 characters or fewer.");
        if (password.length() < 8) errors.add("Password must be at least 8 characters.");
        if (!password.equals(confirm)) errors.add("Passwords do not match.");
        return errors;
    }
}
```

`…/model/ReportForm.java`:

```java
package asia.uap.reclaim.model;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;

/** A report as typed. Fields arrive trimmed; validate() is the only place the rules live. */
public class ReportForm {

    // Categories used in smartmatch-poc/data, so seed data lines up later
    private static final List<String> CATEGORIES = List.of("Electronics", "Bottles", "Keys", "Accessories", "IDs",
            "Umbrellas", "Wallets", "Clothing", "Books", "School supplies", "Food containers", "Bags", "Jewelry", "Others");

    private final ReportType type;
    private final String itemName;
    private final String category;
    private final String description;
    private final String location;
    private final String dateLostFound;
    private final LocalDate date;

    public ReportForm(String type, String itemName, String category, String description, String location,
                      String dateLostFound) {
        this.type = ReportType.parse(type);
        this.itemName = itemName;
        this.category = category;
        this.description = description;
        this.location = location;
        this.dateLostFound = dateLostFound;
        LocalDate parsed = null;
        try {
            parsed = LocalDate.parse(dateLostFound);
        } catch (DateTimeParseException e) {
            // validate() reports it
        }
        this.date = parsed;
    }

    public ReportType getType() { return type; }
    public String getItemName() { return itemName; }
    public String getCategory() { return category; }
    public String getDescription() { return description; }
    public String getLocation() { return location; }
    public String getDateLostFound() { return dateLostFound; }
    public LocalDate getDate() { return date; }
    public List<String> getCategories() { return CATEGORIES; }

    public List<String> validate() {
        List<String> errors = new ArrayList<>();
        if (type == null) errors.add("Choose Lost or Found.");
        if (itemName.isEmpty()) errors.add("Item name is required.");
        if (itemName.length() > 100) errors.add("Item name must be 100 characters or fewer.");
        if (!CATEGORIES.contains(category)) errors.add("Choose a category.");
        if (description.isEmpty()) errors.add("Description is required.");
        if (description.length() > 1000) errors.add("Description must be 1000 characters or fewer.");
        if (location.length() > 150) errors.add("Location must be 150 characters or fewer.");
        if (date == null) errors.add("Enter the date it was lost or found.");
        else if (date.isAfter(LocalDate.now())) errors.add("Date cannot be in the future.");
        return errors;
    }
}
```

- [ ] **Step 5: Servlets use the beans**

`BoardServlet.java`: replace `ReportType type = parseType(req.getParameter("type"));` with `ReportType type = ReportType.parse(req.getParameter("type"));` and delete the `parseType` method (lines 28 to 34 of the original). Keep the `ReportType` import.

`RegisterServlet.java` (whole file; no `errors.add(` may appear):

```java
package asia.uap.reclaim.controller;

import asia.uap.reclaim.dao.UserDAO;
import asia.uap.reclaim.model.RegisterForm;
import asia.uap.reclaim.model.User;
import asia.uap.reclaim.util.Passwords;
import java.io.IOException;
import java.util.List;
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

@WebServlet("/register")
public class RegisterServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        req.getRequestDispatcher("/WEB-INF/pages/register.jsp").forward(req, resp);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        RegisterForm form = new RegisterForm(LoginServlet.trim(req.getParameter("email")),
                LoginServlet.trim(req.getParameter("firstName")), LoginServlet.trim(req.getParameter("lastName")),
                LoginServlet.trim(req.getParameter("password")), LoginServlet.trim(req.getParameter("confirm")));

        List<String> errors = form.validate();
        User user = null;
        if (errors.isEmpty()) {
            user = new User(form.getEmail(), form.getFirstName(), form.getLastName(),
                    Passwords.hash(form.getPassword()), "STUDENT");
            UserDAO users = (UserDAO) getServletContext().getAttribute("userDao");
            if (!users.insert(user)) errors = List.of("That email is already registered.");
        }

        if (!errors.isEmpty()) {
            req.setAttribute("errors", errors);
            req.setAttribute("form", form);
            req.getRequestDispatcher("/WEB-INF/pages/register.jsp").forward(req, resp);
            return;
        }
        LoginServlet.logIn(req, user);
        req.getSession().setAttribute("flash", "Welcome to ReClaim, " + user.getFullName() + "!");
        resp.sendRedirect(req.getContextPath() + "/app/board");
    }
}
```

`ReportFormServlet.java` (whole file):

```java
package asia.uap.reclaim.controller;

import asia.uap.reclaim.dao.ItemReportDAO;
import asia.uap.reclaim.model.ItemReport;
import asia.uap.reclaim.model.ReportForm;
import asia.uap.reclaim.model.SessionUser;
import java.io.IOException;
import java.time.LocalDate;
import java.util.List;
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

@WebServlet("/app/reports/new")
public class ReportFormServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        showForm(req, resp, new ReportForm(req.getParameter("type"), "", "", "", "", ""));
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        ReportForm form = new ReportForm(req.getParameter("type"),
                LoginServlet.trim(req.getParameter("itemName")), LoginServlet.trim(req.getParameter("category")),
                LoginServlet.trim(req.getParameter("description")), LoginServlet.trim(req.getParameter("location")),
                LoginServlet.trim(req.getParameter("dateLostFound")));

        List<String> errors = form.validate();
        if (!errors.isEmpty()) {
            req.setAttribute("errors", errors);
            showForm(req, resp, form);
            return;
        }

        SessionUser user = (SessionUser) req.getSession().getAttribute("currentUser");
        ItemReportDAO reports = (ItemReportDAO) getServletContext().getAttribute("reportDao");
        int id = reports.insert(new ItemReport(user.getId(), user.getShortName(), form.getType(), form.getItemName(),
                form.getCategory(), form.getDescription(),
                form.getLocation().isEmpty() ? null : form.getLocation(), form.getDate()));
        req.getSession().setAttribute("flash", "Report filed.");
        resp.sendRedirect(req.getContextPath() + "/app/items/view?id=" + id);
    }

    private void showForm(HttpServletRequest req, HttpServletResponse resp, ReportForm form)
            throws ServletException, IOException {
        req.setAttribute("form", form);
        req.setAttribute("today", LocalDate.now().toString());
        req.getRequestDispatcher("/WEB-INF/pages/report_form.jsp").forward(req, resp);
    }
}
```

`AppContextListener.java` (still alive until Task 3): change the demo user line to
`User demo = new User("student@reclaim.test", "Demo", "Student", Passwords.hash("password123"), "STUDENT");` and every `demo.getFullName()` to `demo.getShortName()`.

- [ ] **Step 6: JSPs read `${form.*}`**

`register.jsp`: the email input's `value="<c:out value='${email}'/>"` becomes `value="<c:out value='${form.email}'/>"`. Replace the whole "Full name" `<div class="mb-3">…</div>` block with:

```jsp
            <div class="row">
                <div class="col-md-6 mb-3">
                    <label for="firstName" class="form-label">First name</label>
                    <input type="text" class="form-control" id="firstName" name="firstName" maxlength="60" value="<c:out value='${form.firstName}'/>" required>
                </div>
                <div class="col-md-6 mb-3">
                    <label for="lastName" class="form-label">Last name</label>
                    <input type="text" class="form-control" id="lastName" name="lastName" maxlength="60" value="<c:out value='${form.lastName}'/>" required>
                </div>
            </div>
```

`report_form.jsp`, five edits:
- `${type != 'FOUND' ? 'checked' : ''}` becomes `${form.type != 'FOUND' ? 'checked' : ''}`; `${type == 'FOUND' ? 'checked' : ''}` becomes `${form.type == 'FOUND' ? 'checked' : ''}`.
- `value="<c:out value='${itemName}'/>"` becomes `value="<c:out value='${form.itemName}'/>"`.
- `<c:forEach var="cat" items="${categories}">` becomes `items="${form.categories}"`, and `${cat == category ? 'selected' : ''}` becomes `${cat == form.category ? 'selected' : ''}`.
- `<c:out value="${description}"/>` becomes `<c:out value="${form.description}"/>`.
- `value="<c:out value='${location}'/>"` becomes `value="<c:out value='${form.location}'/>"`, and the date input's `value="<c:out value='${empty dateLostFound ? today : dateLostFound}'/>"` becomes `value="<c:out value='${empty form.dateLostFound ? today : form.dateLostFound}'/>"`.

- [ ] **Step 7: Build, deploy, run**

```powershell
pwsh $env:TEMP\reclaim-deploy.ps1
pwsh scripts\smoke-m1.ps1 *>&1 | Tee-Object $env:TEMP\reclaim-smoke-t2.txt | Select-String '^FAIL'
```
Expected: `BUILD SUCCESSFUL`, then exactly the 16 FAIL checks in the table ("After Task 2"). A compile error, a 500 on `/register`, or any check outside the list means stop and fix.

- [ ] **Step 8: Commit**

```powershell
git add -A src web
git commit -m "refactor: split names and move validation into request beans"
```

---

### Task 3: Session storage and the account cookie

Makes green: `14 no ServletContext`, `19 account cookie is HttpOnly`, `17 ×2`, `15 fresh jar does not see jar A's report`, `25 logout message`. Keeps green: 3, 5, 16, 18. Covers spec "Storage". Review Focus 1, 2, 3.

**Files:**
- Create: `…/dao/SeedData.java`, `…/util/SessionData.java`
- Modify: `…/dao/UserDAO.java`, `…/dao/ItemReportDAO.java`, `…/model/ItemReport.java`, `…/util/Passwords.java`, `…/controller/BoardServlet.java`, `ItemViewServlet.java`, `LoginServlet.java`, `LogoutServlet.java`, `RegisterServlet.java`, `ReportFormServlet.java`
- Delete: `…/listener/AppContextListener.java` (the `listener` directory goes with it)

**Interfaces:**
- Consumes: `User`, `SessionUser`, `ItemReport`, `ReportType` from Task 2.
- Produces: `SeedData.DEMO_EMAIL : String`, `SeedData.DEMO : User` (id 1, `STUDENT`), `SeedData.reports() : List<ItemReport>` (ids 1 to 4, fresh each call).
- Produces: `SessionData.users(HttpServletRequest) : UserDAO`, `SessionData.reports(HttpServletRequest) : ItemReportDAO`, `SessionData.accountCookie(HttpServletRequest, User) : Cookie`.
- Produces: `Passwords.verify` never throws on a malformed stored hash.

- [ ] **Step 1: Confirm the red state**

Remaining FAIL list from Task 2 step 7 (16 checks). Nothing to run.

- [ ] **Step 2: `SeedData`**

`…/dao/SeedData.java`:

```java
package asia.uap.reclaim.dao;

import asia.uap.reclaim.model.ItemReport;
import asia.uap.reclaim.model.ReportType;
import asia.uap.reclaim.model.User;
import asia.uap.reclaim.util.Passwords;
import java.time.LocalDate;
import java.util.List;

/** The demo account and four sample reports. Constants in code, not stored state: every session sees them. */
public final class SeedData {

    public static final String DEMO_EMAIL = "student@reclaim.test";
    public static final User DEMO = demoUser();

    private SeedData() {}

    private static User demoUser() {
        User demo = new User(DEMO_EMAIL, "Demo", "Student", Passwords.hash("password123"), "STUDENT");
        demo.setId(1);
        return demo;
    }

    /** Ids 1 to 4. Built per call so the dates stay relative to today. */
    static List<ItemReport> reports() {
        // Wording from smartmatch-poc/data/pairs.json
        LocalDate today = LocalDate.now();
        String by = DEMO.getShortName();
        List<ItemReport> seeds = List.of(
                new ItemReport(DEMO.getId(), by, ReportType.LOST, "blue tumbler", "Bottles",
                        "blue tumbler, lost near the cafeteria", "Cafeteria", today.minusDays(3)),
                new ItemReport(DEMO.getId(), by, ReportType.FOUND, "Keys on a red lanyard", "Keys",
                        "three keys on a red lanyard", "Stairs near the library", today.minusDays(2)),
                new ItemReport(DEMO.getId(), by, ReportType.FOUND, "Student ID", "IDs",
                        "student ID card with a green lanyard", "Library turnstile", today.minusDays(1)),
                new ItemReport(DEMO.getId(), by, ReportType.LOST, "Black folding umbrella", "Umbrellas",
                        "black folding umbrella, lost during the rain on Monday", "Guard house", today));
        for (int i = 0; i < seeds.size(); i++) seeds.get(i).setId(i + 1);
        return seeds;
    }
}
```

- [ ] **Step 3: DAOs**

`…/model/ItemReport.java`: add `import java.io.Serializable;` and change the declaration to `public class ItemReport implements Serializable {`.

`…/dao/UserDAO.java`:

```java
package asia.uap.reclaim.dao;

import asia.uap.reclaim.model.User;
import java.io.Serializable;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/** Milestone 1: in-memory, one instance per HTTP session. M2 swaps the bodies for JDBC. */
public class UserDAO implements Serializable {

    private final Map<String, User> byEmail = new ConcurrentHashMap<>();
    private final AtomicInteger nextId = new AtomicInteger(100); // 1 is the demo user

    /** @return false if the email is already registered (the demo email counts) */
    public boolean insert(User user) {
        String key = user.getEmail().toLowerCase(Locale.ROOT);
        if (key.equals(SeedData.DEMO_EMAIL) || byEmail.containsKey(key)) return false;
        user.setId(nextId.getAndIncrement());
        return byEmail.putIfAbsent(key, user) == null;
    }

    public User findByEmail(String email) {
        String key = email.toLowerCase(Locale.ROOT);
        return key.equals(SeedData.DEMO_EMAIL) ? SeedData.DEMO : byEmail.get(key);
    }
}
```

`…/dao/ItemReportDAO.java`:

```java
package asia.uap.reclaim.dao;

import asia.uap.reclaim.model.ItemReport;
import asia.uap.reclaim.model.ReportType;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

/** Milestone 1: in-memory, one instance per HTTP session, merged with the seed reports. M2 swaps the bodies for JDBC + FULLTEXT. */
public class ItemReportDAO implements Serializable {

    private final Map<Integer, ItemReport> byId = new ConcurrentHashMap<>();
    private final AtomicInteger nextId = new AtomicInteger(100); // seed reports are 1 to 4

    public int insert(ItemReport report) {
        report.setId(nextId.getAndIncrement());
        byId.put(report.getId(), report);
        return report.getId();
    }

    public ItemReport findById(int id) {
        return all().stream().filter(r -> r.getId() == id).findFirst().orElse(null);
    }

    /** Newest first. q matches name, description or location (case-insensitive); null type = both. */
    public List<ItemReport> search(String q, ReportType type) {
        String needle = q == null ? "" : q.trim().toLowerCase();
        return all().stream()
                .filter(r -> type == null || r.getType() == type)
                .filter(r -> needle.isEmpty() || contains(r.getItemName(), needle)
                        || contains(r.getDescription(), needle) || contains(r.getLocation(), needle))
                .sorted(Comparator.comparingInt(ItemReport::getId).reversed())
                .collect(Collectors.toList());
    }

    private List<ItemReport> all() {
        List<ItemReport> all = new ArrayList<>(SeedData.reports());
        all.addAll(byId.values());
        return all;
    }

    private static boolean contains(String field, String needle) {
        return field != null && field.toLowerCase().contains(needle);
    }
}
```

- [ ] **Step 4: Harden `Passwords.verify` (amendment F)**

Replace the `verify` method in `…/util/Passwords.java` with:

```java
    public static boolean verify(String password, String stored) {
        try {
            String[] parts = stored.split(":");
            int iterations = Integer.parseInt(parts[0]);
            // The hash can arrive in a client cookie, so its cost factor is not trusted: a forged huge one would pin a thread.
            if (iterations < 1 || iterations > ITER) return false;
            Base64.Decoder b64 = Base64.getDecoder();
            byte[] expected = b64.decode(parts[2]);
            byte[] actual = derive(password, b64.decode(parts[1]), iterations);
            return MessageDigest.isEqual(expected, actual);
        } catch (IllegalArgumentException | ArrayIndexOutOfBoundsException e) {
            return false; // malformed stored hash
        }
    }
```

- [ ] **Step 5: `SessionData`**

`…/util/SessionData.java`:

```java
package asia.uap.reclaim.util;

import asia.uap.reclaim.dao.ItemReportDAO;
import asia.uap.reclaim.dao.UserDAO;
import asia.uap.reclaim.model.User;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import javax.servlet.http.Cookie;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;

/**
 * Per-session data: nothing is shared between browsers. Also owns the account cookie: it lets a returning user log in after the
 * session expired. The cookie is client-controlled, so it carries no role and anything read from it is a STUDENT.
 */
public final class SessionData {

    private static final String COOKIE = "reclaim_acct";
    private static final int COOKIE_SECONDS = 30 * 24 * 60 * 60;
    private static final Base64.Encoder ENC = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder DEC = Base64.getUrlDecoder();

    private SessionData() {}

    // ponytail: one lock for lazy creation, so two first requests cannot each build a store. Per-session lock if it ever matters.
    public static synchronized UserDAO users(HttpServletRequest req) {
        HttpSession session = req.getSession();
        UserDAO users = (UserDAO) session.getAttribute("userDao");
        if (users == null) {
            users = new UserDAO();
            preload(users, req.getCookies());
            session.setAttribute("userDao", users);
        }
        return users;
    }

    public static synchronized ItemReportDAO reports(HttpServletRequest req) {
        HttpSession session = req.getSession();
        ItemReportDAO reports = (ItemReportDAO) session.getAttribute("reportDao");
        if (reports == null) {
            reports = new ItemReportDAO();
            session.setAttribute("reportDao", reports);
        }
        return reports;
    }

    /** Fields are base64url-encoded one by one and joined with "."; "." is not in the base64url alphabet. */
    public static Cookie accountCookie(HttpServletRequest req, User user) {
        Cookie cookie = new Cookie(COOKIE, String.join(".", enc(user.getEmail()), enc(user.getFirstName()),
                enc(user.getLastName()), enc(user.getPasswordHash())));
        cookie.setHttpOnly(true);
        cookie.setPath(req.getContextPath().isEmpty() ? "/" : req.getContextPath());
        cookie.setMaxAge(COOKIE_SECONDS);
        return cookie;
    }

    private static void preload(UserDAO users, Cookie[] cookies) {
        if (cookies == null) return;
        for (Cookie cookie : cookies) {
            if (!COOKIE.equals(cookie.getName())) continue;
            try {
                String[] p = cookie.getValue().split("\\.", -1);
                if (p.length != 4) return;
                String email = dec(p[0]), first = dec(p[1]), last = dec(p[2]), hash = dec(p[3]);
                if (!email.isEmpty() && email.length() <= 120 && !first.isEmpty() && first.length() <= 60
                        && !last.isEmpty() && last.length() <= 60) {
                    users.insert(new User(email, first, last, hash, "STUDENT"));
                }
            } catch (IllegalArgumentException e) {
                // malformed cookie: ignore it
            }
            return;
        }
    }

    private static String enc(String s) {
        return ENC.encodeToString(s.getBytes(StandardCharsets.UTF_8));
    }

    private static String dec(String s) {
        return new String(DEC.decode(s), StandardCharsets.UTF_8);
    }
}
```

- [ ] **Step 6: Servlets switch to `SessionData`; logout keeps the session**

- `BoardServlet`: replace the `ItemReportDAO reports = (ItemReportDAO) getServletContext()…` line with `ItemReportDAO reports = SessionData.reports(req);` and import `asia.uap.reclaim.util.SessionData`.
- `ItemViewServlet`: same replacement, same import.
- `LoginServlet.doPost`: `UserDAO users = SessionData.users(req);` (import it); after `logIn(req, user);` add
  `req.getSession().setAttribute("flash", "Welcome back, " + user.getFirstName() + ".");`
- `RegisterServlet.doPost`: `UserDAO users = SessionData.users(req);` (import it); after the `if (!errors.isEmpty()) {…}` block and before `LoginServlet.logIn(req, user);` add `resp.addCookie(SessionData.accountCookie(req, user));`
- `ReportFormServlet.doPost`: `ItemReportDAO reports = SessionData.reports(req);` (import it).
- `LogoutServlet.doPost` body becomes:

```java
        HttpSession session = req.getSession();
        session.removeAttribute("currentUser"); // keep the session: this user's reports live in it
        session.setAttribute("flash", "You have been logged out.");
        resp.sendRedirect(req.getContextPath() + "/login");
```

- [ ] **Step 7: Delete the listener**

```powershell
git rm src/java/asia/uap/reclaim/listener/AppContextListener.java
```

- [ ] **Step 8: Build, deploy, run**

```powershell
pwsh $env:TEMP\reclaim-deploy.ps1
pwsh scripts\smoke-m1.ps1 *>&1 | Tee-Object $env:TEMP\reclaim-smoke-t3.txt | Select-String '^FAIL'
```
Expected: exactly the 10 FAIL checks in the table ("After Task 3"). Check 18 must be PASS for all three cases and the 1,999,999,999-iteration case must finish in seconds. **If it hangs or a `[forged …]` check fails, stop Tomcat (`shutdown.bat`) before debugging**: the thread keeps burning CPU after curl gives up.

- [ ] **Step 9: Manual check, clean restart keeps sessions (spec risk 3)**

```powershell
$jar = "$env:TEMP\restart-jar.txt"; Remove-Item $jar -ErrorAction SilentlyContinue
$u = "http://localhost:8080/ReClaim"; $mail = "restart$([DateTime]::Now.Ticks)@example.com"
curl.exe -s -o NUL -c $jar -b $jar --data-urlencode "email=$mail" --data-urlencode "firstName=Re" --data-urlencode "lastName=Start" --data-urlencode "password=password123" --data-urlencode "confirm=password123" "$u/register"
curl.exe -s -o NUL -c $jar -b $jar --data-urlencode "type=LOST" --data-urlencode "itemName=Survives restart" --data-urlencode "category=Bags" --data-urlencode "description=d" --data-urlencode "dateLostFound=$((Get-Date).ToString('yyyy-MM-dd'))" "$u/app/reports/new"
$env:JAVA_HOME = "C:\Program Files\Eclipse Adoptium\jdk-21.0.12.101-hotspot"; $env:CATALINA_HOME = "C:\Users\alxvlo\Downloads\apache-tomcat-9.0.121"
& "$env:CATALINA_HOME\bin\shutdown.bat" | Out-Null
while (Get-NetTCPConnection -LocalPort 8080 -State Listen -ErrorAction SilentlyContinue) { Start-Sleep 1 }
Start-Process "$env:CATALINA_HOME\bin\startup.bat" -WindowStyle Minimized
do { Start-Sleep 2 } until ((curl.exe -s -o NUL -w "%{http_code}" "$u/login") -eq "200")
curl.exe -s -b $jar "$u/app/board?q=survives" | Select-String "Survives restart"
```
Expected: the last command prints a line containing `Survives restart` (session restored, user still logged in, DAO deserialised). Prints nothing, or the earlier steps redirect to `/login`: the DAOs or models are not `Serializable`, or Tomcat discarded the session; check `logs\catalina.*.log` for `NotSerializableException`. Record the result in the final report as a manual check.

- [ ] **Step 10: Manual check, accented names (Review Focus 3)**

In a browser at `http://localhost:8080/ReClaim/register`: register `Zoë` / `Ñoño` with any new email. Expect the navbar to read `Zoë Ñoño`, not `ZoÃ«`. Open devtools → Application → Cookies, delete only `JSESSIONID`, reload `/login`, log in with that email and password. Expect the navbar to read `Zoë Ñoño` again, and the "Welcome back, Zoë." message. Record the result.

- [ ] **Step 11: Commit**

```powershell
git add -A src
git commit -m "refactor: keep users and reports per session, mirror one account in an HttpOnly cookie"
```

---

### Task 4: Signed-in line, role badge and toast

Makes green: `20 page after registering shows full name and Student badge`, `24 ×3`, `25 login shows a Welcome back toast once`. Covers spec "Who is logged in" and "Confirmations".

**Files:**
- Modify: `web/WEB-INF/includes/header.jsp`, `web/WEB-INF/includes/footer.jsp`

**Interfaces:**
- Consumes: `SessionUser.getName()`, `getRoleLabel()`; the `flash` session attribute set by servlets.
- Produces: `.role-badge` class on the badge (styled in Task 6); the stylesheet `<link>` is added in Task 6.

- [ ] **Step 1: Confirm the red state**

Remaining FAIL list from Task 3 step 8 (10 checks). Nothing to run.

- [ ] **Step 2: `header.jsp`, replace the signed-in `<span>` and the flash block**

Replace

```jsp
                <span class="navbar-text me-3"><c:out value="${sessionScope.currentUser.name}"/></span>
```

with

```jsp
                <span class="navbar-text me-3">Signed in as <strong><c:out value="${sessionScope.currentUser.name}"/></strong>
                    <span class="badge role-badge bg-secondary"><c:out value="${sessionScope.currentUser.roleLabel}"/></span></span>
```

and replace

```jsp
<c:if test="${not empty sessionScope.flash}">
    <div class="alert alert-success"><c:out value="${sessionScope.flash}"/></div>
    <c:remove var="flash" scope="session"/>
</c:if>
```

with

```jsp
<c:if test="${not empty sessionScope.flash}">
    <%-- Already "show" so the message is readable even if the Bootstrap script fails to load; footer.jsp starts the auto-hide timer (no animation, so it does not blink in). --%>
    <div class="toast-container position-fixed top-0 end-0 p-3">
        <div class="toast show text-bg-success border-0" role="status" aria-live="polite" aria-atomic="true" data-bs-delay="4000">
            <div class="d-flex">
                <div class="toast-body"><c:out value="${sessionScope.flash}"/></div>
                <button type="button" class="btn-close btn-close-white me-2 m-auto" data-bs-dismiss="toast" aria-label="Close"></button>
            </div>
        </div>
    </div>
    <c:remove var="flash" scope="session"/>
</c:if>
```

Validation errors (`error`, `errors`) keep their inline alerts.

- [ ] **Step 3: `footer.jsp`**

```jsp
</main>
<footer class="container text-muted small py-4">ReClaim &middot; Campus Lost &amp; Found &middot; Milestone 1</footer>
<script src="https://cdn.jsdelivr.net/npm/bootstrap@5.3.3/dist/js/bootstrap.bundle.min.js"></script>
<script>document.querySelectorAll('.toast').forEach(function (t) { new bootstrap.Toast(t, { animation: false }).show(); });</script>
</body>
</html>
```

- [ ] **Step 4: Build, deploy, run**

```powershell
pwsh $env:TEMP\reclaim-deploy.ps1
pwsh scripts\smoke-m1.ps1 *>&1 | Tee-Object $env:TEMP\reclaim-smoke-t4.txt | Select-String '^FAIL'
```
Expected: exactly the 5 FAIL checks ("After Task 4"): `28`, `26 ×2`, `27 ×2`. Check `13 no scriptlets` stays PASS (the JSP comment uses `<%--`).

- [ ] **Step 5: Manual check, toast behaviour (not scriptable)**

In a browser: log in, confirm the green toast top-right disappears after about 4 seconds, the × closes it at once, and a reload does not show it again. Confirm tabbing to the × works. Record the result.

- [ ] **Step 6: Commit**

```powershell
git add -A web
git commit -m "feat: show signed-in user and role, confirm actions with a toast"
```

---

### Task 5: Duplicate report refusal

Makes green: `26 same report again rejected`, `26 board has one copy`. Keeps green: `26 first filing accepted`, `26 … another date accepted`, `26 … other type accepted`. Covers spec "Duplicate report". Review Focus 5.

**Files:**
- Modify: `…/dao/ItemReportDAO.java`, `…/controller/ReportFormServlet.java`

**Interfaces:**
- Consumes: `ItemReportDAO.all()` (private, Task 3), `ReportForm.getType/getItemName/getDate` (Task 2).
- Produces: `ItemReportDAO.existsDuplicate(int reporterId, ReportType type, String itemName, LocalDate date) : boolean`.

- [ ] **Step 1: Confirm the red state**

Remaining FAIL list from Task 4 (5 checks); the two `26` failures read `got 302` and `copies: 2`.

- [ ] **Step 2: DAO method**

In `ItemReportDAO.java` add `import java.time.LocalDate;` and, after `findById`:

```java
    /** Same reporter, type and date, item name equal ignoring case. */
    public boolean existsDuplicate(int reporterId, ReportType type, String itemName, LocalDate date) {
        return all().stream().anyMatch(r -> r.getReporterId() == reporterId && r.getType() == type
                && r.getItemName().equalsIgnoreCase(itemName) && r.getDateLostFound().equals(date));
    }
```

- [ ] **Step 3: Servlet**

In `ReportFormServlet.doPost`, move the `user` and `reports` lookups above the validation, so the method reads:

```java
        ReportForm form = new ReportForm(…);   // unchanged

        SessionUser user = (SessionUser) req.getSession().getAttribute("currentUser");
        ItemReportDAO reports = SessionData.reports(req);
        int id;
        // Check and insert under one lock: the DAO is per session, so two quick submits of the same form cannot both pass.
        synchronized (reports) {
            List<String> errors = form.validate();
            if (errors.isEmpty() && reports.existsDuplicate(user.getId(), form.getType(), form.getItemName(), form.getDate())) {
                errors = List.of("You already filed this report.");
            }
            if (!errors.isEmpty()) {
                req.setAttribute("errors", errors);
                showForm(req, resp, form);
                return;
            }
            id = reports.insert(new ItemReport(user.getId(), user.getShortName(), form.getType(), form.getItemName(),
                    form.getCategory(), form.getDescription(),
                    form.getLocation().isEmpty() ? null : form.getLocation(), form.getDate()));
        }
        req.getSession().setAttribute("flash", "Report filed.");
        resp.sendRedirect(req.getContextPath() + "/app/items/view?id=" + id);
```

(`showForm` forwards while holding the lock; harmless, the lock is per session.) No `errors.add(` may appear in this file (check 23).

- [ ] **Step 4: Build, deploy, run**

```powershell
pwsh $env:TEMP\reclaim-deploy.ps1
pwsh scripts\smoke-m1.ps1 *>&1 | Tee-Object $env:TEMP\reclaim-smoke-t5.txt | Select-String '^FAIL'
```
Expected: exactly 3 FAIL checks ("After Task 5"): `28`, `27 ×2`.

- [ ] **Step 5: Commit**

```powershell
git add -A src
git commit -m "feat: refuse a report the same user already filed"
```

---

### Task 6: Academic theme

Makes green: `27 stylesheet is served`, `27 every page links the stylesheet`. Covers spec "Theme". The 4.5:1 requirement is checked by calculation here, not by the smoke script.

**Files:**
- Create: `web/css/reclaim.css`
- Modify: `web/WEB-INF/includes/header.jsp` (three small edits)

**Interfaces:**
- Consumes: `.role-badge` (Task 4), Bootstrap 5.3.3 CSS variables.

- [ ] **Step 1: Confirm the red state**

Remaining FAIL list from Task 5 (3 checks); `27` fails with `got 404` and `not linked: login, register, board, report form, item`.

- [ ] **Step 2: Contrast check first (expected values are a hand calculation, not read from the CSS)**

```powershell
function Lum([string]$hex) {
    $c = 1..3 | ForEach-Object {
        $v = [Convert]::ToInt32($hex.Substring(2 * $_ - 1, 2), 16) / 255
        if ($v -le 0.03928) { $v / 12.92 } else { [Math]::Pow(($v + 0.055) / 1.055, 2.4) }
    }
    0.2126 * $c[0] + 0.7152 * $c[1] + 0.0722 * $c[2]
}
function Ratio($a, $b) { $l = (Lum $a), (Lum $b) | Sort-Object -Descending; [Math]::Round(($l[0] + 0.05) / ($l[1] + 0.05), 2) }
"gold on navy        {0}  (hand calc 6.07, need 4.5)" -f (Ratio "#c9a45c" "#1b2a49")
"muted on parchment  {0}  (hand calc 5.56, need 4.5)" -f (Ratio "#5a6169" "#f6f1e4")
"bootstrap muted     {0}  (hand calc 4.16: why the override exists)" -f (Ratio "#6c757d" "#f6f1e4")
"navy on gold (badge){0}  (same as gold on navy)" -f (Ratio "#1b2a49" "#c9a45c")
"nav text on navy    {0}  (need 4.5)" -f (Ratio "#e8e2d0" "#1b2a49")
"white on toast green{0}  (need 4.5)" -f (Ratio "#ffffff" "#198754")
```
Expected: values within ±0.05 of the hand calculations, all pairs except "bootstrap muted" at or above 4.5. If one is below 4.5, fix the colour in the CSS below before writing it, and say which one changed.

- [ ] **Step 3: `web/css/reclaim.css`**

```css
/* ReClaim theme over Bootstrap 5.3. Navy and gold are a guess, not an official UA&P palette. */
:root {
    --rc-navy: #1b2a49;
    --rc-navy-dark: #121c33;
    --rc-gold: #c9a45c;
    --rc-parchment: #f6f1e4;
    --rc-paper: #fffdf7;
    --bs-body-bg: var(--rc-parchment);
    --bs-primary: var(--rc-navy);
    --bs-primary-rgb: 27, 42, 73;
    --bs-link-color: var(--rc-navy);
    --bs-link-color-rgb: 27, 42, 73;
    --bs-link-hover-color: var(--rc-navy-dark);
    --bs-link-hover-color-rgb: 18, 28, 51;
    --bs-secondary-color: #5a6169; /* muted text: Bootstrap's default is 4.2:1 on parchment, this is 5.5:1 */
}

h1, h2, h3, h4, h5, h6, .navbar-brand { font-family: Georgia, "Times New Roman", serif; }

.navbar-reclaim {
    --bs-navbar-color: #e8e2d0;
    --bs-navbar-hover-color: var(--rc-gold);
    --bs-navbar-active-color: var(--rc-gold);
    --bs-navbar-brand-color: var(--rc-gold);
    --bs-navbar-brand-hover-color: #e0c283;
    background-color: var(--rc-navy);
    border-bottom: 3px solid var(--rc-gold);
}
.navbar-reclaim .navbar-brand { text-transform: uppercase; letter-spacing: .12em; font-size: 1.05rem; }

.role-badge { background-color: var(--rc-gold) !important; color: var(--rc-navy); }

.card { background-color: var(--rc-paper); border-color: #ddd3bb; box-shadow: none; }
.card-footer { background-color: transparent; border-top-color: #ddd3bb; }

.btn-primary {
    --bs-btn-bg: var(--rc-navy);
    --bs-btn-border-color: var(--rc-navy);
    --bs-btn-hover-bg: var(--rc-navy-dark);
    --bs-btn-hover-border-color: var(--rc-navy-dark);
    --bs-btn-active-bg: var(--rc-navy-dark);
    --bs-btn-active-border-color: var(--rc-navy-dark);
    --bs-btn-disabled-bg: var(--rc-navy);
    --bs-btn-disabled-border-color: var(--rc-navy);
    --bs-btn-focus-shadow-rgb: 27, 42, 73;
}

.form-control:focus, .form-select:focus {
    border-color: var(--rc-gold);
    box-shadow: 0 0 0 .2rem rgba(201, 164, 92, .35);
}
```

- [ ] **Step 4: `header.jsp`, three edits**

1. After the Bootstrap `<link>` add: `    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/reclaim.css">`
2. `<body class="bg-light">` becomes `<body>`.
3. `<nav class="navbar navbar-expand navbar-dark bg-dark mb-4">` becomes `<nav class="navbar navbar-expand navbar-dark navbar-reclaim mb-4">`.

- [ ] **Step 5: Build, deploy, run**

```powershell
pwsh $env:TEMP\reclaim-deploy.ps1
pwsh scripts\smoke-m1.ps1 *>&1 | Tee-Object $env:TEMP\reclaim-smoke-t6.txt | Select-String '^FAIL'
```
Expected: exactly 1 FAIL, `28`.

- [ ] **Step 6: Manual check, look at every page (not scriptable)**

In a browser (Claude-in-Chrome is fine for screenshots): login, register, board, report form, item page, the validation-error state, and the toast. Look for: serif headings, navy bar with gold rule, gold role badge readable, parchment background, no white-on-white or grey-on-parchment text that is hard to read, the `Report an item` button navy not Bootstrap blue, the outline buttons visible on navy. Record what was looked at and anything found.

- [ ] **Step 7: Commit**

```powershell
git add -A web
git commit -m "feat: add navy and gold academic theme"
```

---

### Task 7: Docs, cleanup and final run

Makes green: `28`. Removes the `TEMP-BASELINE` line. Covers spec "Docs and scripts".

**Files:**
- Modify: `CLAUDE.md`, `README.md`, `docs/milestone-1.md`, `scripts/smoke-m1.ps1`

- [ ] **Step 1: Confirm the red state**

`pwsh scripts\smoke-m1.ps1 -FilesOnly` fails only check `28`, listing `CLAUDE.md`, `README.md`, `docs/milestone-1.md` lines.

- [ ] **Step 2: `CLAUDE.md`**

- Package sentence: remove `` `listener`, `` so it reads ``…with `controller` (servlets), `dao`, `model`, `filter`, `util`.``
- Replace the **Storage is in-memory** bullet with:

```markdown
- **Storage is per browser session, never shared and never in `ServletContext`.** `SessionData` (util) gives each session its own `UserDAO` / `ItemReportDAO` (created on first use, `Serializable`). The demo account (`student@reclaim.test` / `password123`) and four reports are constants in `SeedData`, merged into every search; session report ids start at 100, session user ids at 100. Registration also sets an HttpOnly `reclaim_acct` cookie (30 days) holding that one account (email, names, PBKDF2 hash, never a role: an account read from it is always STUDENT), preloaded when a new session starts so a returning user can log in after the session expires. Logout removes only `currentUser`; data is lost when the session times out. M2 replaces DAO method bodies with MySQL/JDBC (JNDI pool via `META-INF/context.xml`) and the cookie goes away; servlets and JSPs are meant to stay unchanged, so keep DAO signatures stable.
- **Validation lives in `RegisterForm` / `ReportForm`** (model), not in servlets. A servlet builds the bean, calls `validate()`, and re-renders with `${form.*}` or saves.
```

- Commands block: in the `pwsh scripts\smoke-m1.ps1` line change the comment `# 20 acceptance checks against a RUNNING app…` to `# acceptance checks against a RUNNING app…` (the count is stale), and below the `-BaseUrl` line add `pwsh scripts\smoke-m1.ps1 -FilesOnly   # source-tree checks only, no server needed`.

- [ ] **Step 3: `README.md`**

- Line 5: `search one shared board` becomes `search a board`.
- Replace the "Data storage" section body with:

```markdown
As the assignment allows, data is kept in **sessions and cookies**, with no database yet:

- The logged-in user and each browser session's own users and reports are stored in the `HttpSession` (cookie `JSESSIONID`, 30-minute timeout). The board is therefore **per browser**: two browsers do not see each other's reports.
- The demo account and four sample reports are constants in the code, shown to everyone.
- Registering also sets an HttpOnly cookie `reclaim_acct` (30 days) that holds that one account, so a returning user can log in after the session expires. It holds the password hash, never a role. A second registration in the same browser replaces it.

Milestone 2 replaces the DAO internals with MySQL. The servlets and JSPs don't change.
```

- "Demo account" section: `Seeded on every start, together with four sample reports:` becomes `Built into the app, together with four sample reports:`.
- Layout block: change the `model/` line to `User, SessionUser, ItemReport, ReportType, RegisterForm, ReportForm`; the `dao/` line to `UserDAO, ItemReportDAO (per-session, in-memory for M1), SeedData`; the `util/` line to `Passwords (PBKDF2), SessionData`; delete the `listener/` line; add `web/css/reclaim.css              theme on top of Bootstrap`.
- "Checking it": `The script runs 20 checks against…` becomes `The script runs the checks against the criteria in docs/milestone-1.md; add -FilesOnly for the source-tree ones, which need no server.`

- [ ] **Step 4: `docs/milestone-1.md`**

Decisions table: replace the Storage row with

```markdown
| Storage | ~~In-memory DAOs in application scope~~ **Superseded 2026-10-11** (instructor: "servletcontext is never the place to store data"): per-session DAOs, seed data as constants, one account mirrored in an HttpOnly cookie. Login in `HttpSession`. MySQL comes in M2: only DAO method bodies change. |
```

Replace the Deferred row with:

```markdown
| Deferred | Edit/delete own report, My Reports, claims, staff/admin, role filter, CSRF, activity log, Smart Match. Added 2026-10-11 from the instructor's comments: claim button on the item page, a separate admin portal look and feel, administrator and user management with suspension, soft delete with a required reason plus the activity log, pagination, sort and filter on admin tables with names shown rather than ids, abuse flagging, one active claim per user per item, "admins cannot file reports", role-based link filtering, an academic term on reports, and whether the account cookie goes away with MySQL. |
```

Append a section at the end:

```markdown
## Known limits of the M1 storage

- The board is per browser session. A different browser sees the four seeded reports and its own, nothing else.
- Logout keeps the session, so a second account that logs in on the same browser session sees the first account's reports.
- The account cookie holds one account; registering again in the same browser replaces it. It holds the PBKDF2 hash (acceptable for a course project, gone with MySQL). It has no `Secure` or `SameSite` attribute because the app runs on plain `http://localhost`.
- A different browser with no cookie can register an email already used elsewhere.
- Sessions survive a clean Tomcat restart only if Tomcat shuts down gracefully; a crash loses them (the cookie account still lets the user log in, but their reports are gone).
- Not fixed: a password with leading or trailing spaces is trimmed at registration but not at login, so such a password cannot log in.
```

- [ ] **Step 5: Remove the baseline crutch**

In `scripts/smoke-m1.ps1`, delete the line containing `TEMP-BASELINE` (the `fullName = …` line inside `Register`), leaving the hashtable as `email = $mail; firstName = $first; lastName = $last; password = $pw; confirm = $confirm`.

```powershell
Select-String -Path scripts\smoke-m1.ps1 -Pattern 'TEMP-BASELINE'
```
Expected: no output.

- [ ] **Step 6: Final run, from a clean build**

```powershell
pwsh scripts\smoke-m1.ps1 -FilesOnly
pwsh $env:TEMP\reclaim-deploy.ps1
pwsh scripts\smoke-m1.ps1 *>&1 | Tee-Object $env:TEMP\reclaim-smoke-final.txt | Select-Object -Last 3
git status --short
git diff main --stat
```
Expected: `-FilesOnly` all PASS (exit 0); `BUILD SUCCESSFUL`; the full run ends with `All checks passed` and zero FAIL lines; `git status` clean apart from this commit's files; `git diff main --stat` shows no `.env`, no `META-INF/context.xml` password, no `smartmatch.properties`, no `build/` or `dist/`.

Also build the WAR the way the instructor will: `dist\ReClaim.war` exists, and `jar tf dist\ReClaim.war` lists `WEB-INF/lib/jstl-1.2.jar`, `css/reclaim.css`, and no `servlet-api` JAR.

- [ ] **Step 7: Commit**

```powershell
git add CLAUDE.md README.md docs/milestone-1.md scripts/smoke-m1.ps1
git commit -m "docs: describe session storage, record known limits, drop baseline crutch"
```

- [ ] **Step 8: Final report (what to tell the user)**

Report criteria and outcome separately, per `CLAUDE.md`: the 28 criteria; what was run (baseline run with 21 predicted FAILs observed, the per-task runs, the final run, the clean-restart manual check, the accented-name manual check, the toast and theme looks, the contrast table); what is still unchecked (NetBeans' own deploy, concurrent double-submit, graceful vs crashed Tomcat shutdown); the amendments A to F; the password-trim bug left alone; and that nothing was pushed.

---

## Self-review

**Spec coverage.** Storage → Task 3. Names → Task 2. Validation in beans → Task 2. Signed-in line → Task 4. Confirmations → Tasks 3 (messages) and 4 (toast). Duplicate report → Task 5. Theme → Task 6. Docs and scripts → Tasks 1 and 7. Deferred list → Task 7 step 4. Criteria 1 to 28: 1 to 13 pre-existing checks kept (13's path fixed); 14, 23, 28 file checks; 15 to 19 Task 3; 20 Tasks 2 and 4; 21, 22 Task 2; 24, 25 Tasks 3 and 4; 26 Task 5; 27 Task 6. The spec's "Risks" are covered: fallback commit in Global Constraints, cookie hash in Known limits, serialisation by Task 3 step 9.

**Placeholder scan.** No TBD or "similar to". Every changed file has full code or an exact old/new snippet.

**Type consistency.** `User(email, first, last, hash, role)` is used by `SeedData`, `SessionData` and `RegisterServlet` with that order. `SessionUser.getShortName()` feeds `ItemReport.reporterName` in `ReportFormServlet`. `ReportType.parse` replaces `BoardServlet.parseType` in both servlets (Board in Task 2 step 5, ReportForm via the bean). `existsDuplicate` argument order matches the call. `SessionData.users/reports` are the only accessors the servlets use after Task 3.

**Known soft spot.** Task 1's check 17 builds a cookie-only jar by filtering curl's jar file for the string `reclaim_acct`; if curl's jar format differs from what I expect (the `#HttpOnly_` prefix on the line), Step 7's baseline will show `17 jar A holds the account cookie` failing for the expected reason but the later 17 checks will only prove themselves in Task 3. If Task 3 shows `17 cookie-only jar logs in…` failing with `got 200`, inspect `jar-d.txt` before touching the app.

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

# 29. Password with surrounding spaces: registration and login must treat it the same way
$sp = "sp$stamp@example.com"
$j = Jar "sp"
$r = Register $j $sp "Space" "Pass" "  spaced123  "
Check "29 register with a spaced password" ($r.Code -eq 302) "got $($r.Code)"
Req $j POST "/logout" | Out-Null
$r = Req $j POST "/login" @{ email = $sp; password = "  spaced123  " }
Check "29 login with the spaced password as typed" ($r.Code -eq 302 -and $r.Location -match "/app/board") "got $($r.Code) $($r.Location)"
Req $j POST "/logout" | Out-Null
$r = Req $j POST "/login" @{ email = $sp; password = "spaced123" }
Check "29 login with the spaces left off" ($r.Code -eq 302 -and $r.Location -match "/app/board") "got $($r.Code) $($r.Location)"

# 27. Stylesheet
$r = Req $a GET "/css/reclaim.css"
Check "27 stylesheet is served" ($r.Code -eq 200) "got $($r.Code)"
$unlinked = @($pages.Keys | Where-Object { $pages[$_] -notmatch 'css/reclaim\.css' })
Check "27 every page links the stylesheet" ($unlinked.Count -eq 0) "not linked: $($unlinked -join ', ')"

# 12. JSPs not directly reachable
$r = Req $a GET "/WEB-INF/pages/board.jsp"
Check "12 WEB-INF JSP not reachable" ($r.Code -eq 404) "got $($r.Code)"

Finish

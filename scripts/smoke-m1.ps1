# Milestone 1 smoke check: docs/milestone-1.md acceptance criteria against a running Tomcat.
# Usage: pwsh scripts/smoke-m1.ps1 [-BaseUrl http://localhost:8080/ReClaim]
param([string]$BaseUrl = "http://localhost:8080/ReClaim")

$tmp = Join-Path ([IO.Path]::GetTempPath()) "reclaim-smoke"
New-Item -ItemType Directory -Force $tmp | Out-Null
$script:fails = 0

function Req([string]$jar, [string]$method, [string]$path, [hashtable]$form = @{}) {
    $bodyFile = Join-Path $tmp "body.html"
    $cargs = @("-s", "-o", $bodyFile, "-w", "%{http_code} %{redirect_url}", "-c", $jar, "-b", $jar, "-X", $method)
    foreach ($k in $form.Keys) { $cargs += @("--data-urlencode", "$k=$($form[$k])") }
    $out = (& curl.exe @cargs "$BaseUrl$path") -split " ", 2
    [pscustomobject]@{ Code = [int]$out[0]; Location = $out[1]; Body = (Get-Content $bodyFile -Raw -ErrorAction SilentlyContinue) + "" }
}

function Check([string]$name, [bool]$ok, [string]$detail = "") {
    if ($ok) { Write-Host "PASS  $name" -ForegroundColor Green }
    else { Write-Host "FAIL  $name  $detail" -ForegroundColor Red; $script:fails++ }
}

$a = Join-Path $tmp "a.txt"; $b = Join-Path $tmp "b.txt"
Remove-Item $a, $b -ErrorAction SilentlyContinue
$stamp = [DateTime]::Now.Ticks
$email = "smoke$stamp@example.com"
$today = (Get-Date).ToString("yyyy-MM-dd")

# 1. Logged out -> login
$r = Req $a GET "/app/board"
Check "1 logged-out board redirects to login" ($r.Code -eq 302 -and $r.Location -match "/ReClaim/login") "got $($r.Code) $($r.Location)"

# 2. Login form
$r = Req $a GET "/login"
Check "2 login page has form" ($r.Code -eq 200 -and $r.Body -match 'name="password"') "got $($r.Code)"

# 4. Register -> logged in
$r = Req $a POST "/register" @{ email = $email; fullName = "Smoke Tester"; password = "password123"; confirm = "password123" }
Check "4 register redirects to board" ($r.Code -eq 302 -and $r.Location -match "/app/board") "got $($r.Code) $($r.Location)"
$r = Req $a GET "/app/board"
Check "4 board reachable after register" ($r.Code -eq 200) "got $($r.Code)"

# 5. Duplicate email
$r = Req $b POST "/register" @{ email = $email; fullName = "Dup"; password = "password123"; confirm = "password123" }
Check "5 duplicate email rejected" ($r.Code -eq 200 -and $r.Body -match "already registered") "got $($r.Code)"

# 3. Wrong password / unknown email -> same message
$r = Req $b POST "/login" @{ email = $email; password = "wrong-password" }
Check "3 wrong password shows generic error" ($r.Code -eq 200 -and $r.Body -match "Invalid email or password\.") "got $($r.Code)"
$r = Req $b POST "/login" @{ email = "nobody$stamp@example.com"; password = "password123" }
Check "3 unknown email shows same error" ($r.Code -eq 200 -and $r.Body -match "Invalid email or password\.") "got $($r.Code)"
$r = Req $b POST "/login" @{ email = $email; password = "password123" }
Check "3 correct password logs in" ($r.Code -eq 302 -and $r.Location -match "/app/board") "got $($r.Code) $($r.Location)"

# 6. File a report (PRG) and find it
$r = Req $a POST "/app/reports/new" @{ type = "LOST"; itemName = "Casio scientific calculator"; category = "Electronics"
    description = "Silver, name in marker <script>alert(1)</script>"; location = "Room 304"; dateLostFound = $today }
Check "6 report POST redirects (PRG)" ($r.Code -eq 302 -and $r.Location -match "items/view\?id=(\d+)") "got $($r.Code) $($r.Location)"
$id = if ($r.Location -match "id=(\d+)") { $Matches[1] } else { "0" }
$r = Req $a GET "/app/board?q=casio"
Check "6 board search finds report" ($r.Body -match "Casio scientific calculator") "not found"

# 7. Non-matching search
$r = Req $a GET "/app/board?q=zzzz-nothing"
Check "7 non-matching search excludes it" ($r.Body -notmatch "Casio scientific calculator" -and $r.Body -match "No reports match") ""

# 8. Validation
$token = "nosave$stamp"
$r = Req $a POST "/app/reports/new" @{ type = "FOUND"; itemName = ""; category = "Keys"; description = $token; location = ""; dateLostFound = $today }
Check "8 missing item name shows error" ($r.Code -eq 200 -and $r.Body -match "Item name is required") "got $($r.Code)"
$r = Req $a GET "/app/board?q=$token"
Check "8 invalid report not saved" ($r.Body -match "No reports match") ""

# 9 + 10. Item view, escaping, 404
$r = Req $a GET "/app/items/view?id=$id"
Check "9 item view shows details" ($r.Code -eq 200 -and $r.Body -match "Room 304") "got $($r.Code)"
Check "10 user text is escaped" ($r.Body -match "&lt;script&gt;alert\(1\)" -and $r.Body -notmatch "<script>alert\(1\)") ""
$r = Req $a GET "/app/items/view?id=999999"
Check "9 unknown item is 404" ($r.Code -eq 404) "got $($r.Code)"

# 11. Logout
$r = Req $a POST "/logout"
Check "11 logout redirects" ($r.Code -eq 302) "got $($r.Code)"
$r = Req $a GET "/app/board"
Check "11 board after logout redirects to login" ($r.Code -eq 302 -and $r.Location -match "/ReClaim/login") "got $($r.Code) $($r.Location)"

# 12. JSPs not directly reachable
$r = Req $a GET "/WEB-INF/views/board.jsp"
Check "12 WEB-INF JSP not reachable" ($r.Code -eq 404) "got $($r.Code)"

# 13. No scriptlets (directives <%@ and comments <%-- allowed)
$webapp = Join-Path $PSScriptRoot "..\src\main\webapp"
$hits = Get-ChildItem $webapp -Recurse -Include *.jsp, *.jspf | Select-String -Pattern '<%(?![@-])'
Check "13 no scriptlets in JSPs" (-not $hits) (($hits | ForEach-Object { "$($_.Filename):$($_.LineNumber)" }) -join ", ")

Write-Host ""
if ($script:fails) { Write-Host "$script:fails check(s) failed" -ForegroundColor Red; exit 1 }
Write-Host "All checks passed" -ForegroundColor Green

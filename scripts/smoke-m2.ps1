# Smoke checks against a running Tomcat and MySQL
# Usage: pwsh scripts/smoke-m2.ps1 [-BaseUrl http://localhost:8080/ReClaim] [-FilesOnly]
# -FilesOnly runs only the source checks, no server needed
param([string]$BaseUrl = "http://localhost:8080/ReClaim", [switch]$FilesOnly,
      [string]$TomcatConf = "C:\Users\alxvlo\Downloads\apache-tomcat-9.0.121\conf")

$root = (Resolve-Path (Join-Path $PSScriptRoot "..")).Path
$tmp = Join-Path ([IO.Path]::GetTempPath()) "reclaim-smoke"
New-Item -ItemType Directory -Force $tmp | Out-Null
$script:fails = 0
$script:tokens = @{}

function Req([string]$jar, [string]$method, [string]$path, [hashtable]$form = @{}) {
    if ($method -eq "POST" -and -not $form.ContainsKey("_csrf")) {
        if (-not $script:tokens.ContainsKey($jar)) { $script:tokens[$jar] = Token $jar }
        $form = $form.Clone(); $form["_csrf"] = $script:tokens[$jar]
    }
    if ($method -eq "POST" -and $path -eq "/logout") { $script:tokens.Remove($jar) }
    Raw $jar $method $path $form
}

function Raw([string]$jar, [string]$method, [string]$path, [hashtable]$form = @{}) {
    $bodyFile = Join-Path $tmp "body-$([IO.Path]::GetFileName($jar)).html"
    $headFile = Join-Path $tmp "headers-$([IO.Path]::GetFileName($jar)).txt"
    Remove-Item $bodyFile, $headFile -ErrorAction SilentlyContinue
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

function Token([string]$jar) {
    foreach ($p in "/login", "/app/board") {
        $r = Raw $jar GET $p
        if ($r.Body -match 'name="_csrf" value="([^"]+)"') { return $Matches[1] }
    }
    "no-token-found"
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
    $script:tokens.Remove($p)
    $p
}

function Register([string]$jar, [string]$mail, [string]$first, [string]$last, [string]$pw, [string]$confirm = $pw) {
    Req $jar POST "/register" @{ email = $mail; firstName = $first; lastName = $last; password = $pw; confirm = $confirm }
}

function Login([string]$jar, [string]$mail, [string]$pw = "password123") {
    Req $jar POST "/login" @{ email = $mail; password = $pw }
}

# Registers a new student
function Student([string]$tag, [string]$first = "Smoke", [string]$last = "Tester") {
    $j = Jar $tag
    $mail = "$tag$stamp@example.com"
    Register $j $mail $first $last "password123" | Out-Null
    [pscustomobject]@{ Jar = $j; Email = $mail }
}

function FileReport([string]$jar, [string]$name, [string]$date, [string]$type = "LOST", [string]$desc = "") {
    Req $jar POST "/app/reports/new" @{ type = $type; itemName = $name; category = "Bags"; description = $(if ($desc) { $desc } else { "smoke $name" })
            location = "Gate"; dateLostFound = $date }
}

function ItemId($r) { if ($r.Location -match "id=(\d+)") { [int]$Matches[1] } else { 0 } }

function HitList($hits) { ($hits | ForEach-Object { "$($_.Filename):$($_.LineNumber)" }) -join ", " }

# navbar link order
function NavCollapses([string]$body) {
    if ($body -notmatch '(?s)<nav\b.*?</nav>') { return $false }
    $nav = $Matches[0]
    if ($nav -notmatch 'class="navbar-toggler[^"]*"[^>]*data-bs-target="#([\w-]+)"') { return $false }
    $tid = $Matches[1]
    $m = [regex]::Match($nav, "<\w+[^>]*\bid=""$tid""[^>]*>")
    if (-not $m.Success -or $m.Value -notmatch 'class="[^"]*\bcollapse navbar-collapse\b') { return $false }
    $at = $m.Index
    ($nav.IndexOf("/app/search") -gt $at) -and ($nav.IndexOf("Signed in as") -gt $at)
}
# current step in the progress rail
function RailStep([string]$body) {
    $n = ([regex]::Matches($body, 'aria-current="step"')).Count
    if ($n -ne 1) { return "<$n current steps>" }
    if ($body -match 'aria-current="step"[^>]*>\s*<span[^>]*>\s*([^<]+?)\s*<') { $Matches[1] } else { "<no label>" }
}
function InRail([string]$body, [string]$text) { ($body -match '(?s)<ol class="custody-rail.*?</ol>') -and $Matches[0].Contains($text) }

# ---- Source checks ----
$jsps = @(Get-ChildItem (Join-Path $root "web") -Recurse -Filter *.jsp)
$java = @(Get-ChildItem (Join-Path $root "src\java") -Recurse -Filter *.java)
$webAndSrc = @($jsps) + @($java)

Check "M1-13 found JSPs to scan" ($jsps.Count -gt 0) "scanned 0 files"
$hits = $jsps | Select-String -Pattern '<%(?![@-])'
Check "M1-13 no scriptlets in JSPs" (-not $hits) (HitList $hits)
Check "M1-14 found Java sources" ($java.Count -gt 0) "scanned 0 files"
$hits = $java | Select-String -Pattern 'ServletContext|getServletContext\('
Check "M1-14 no ServletContext in Java sources" (-not $hits) (HitList $hits)
$servlets = @($java | Where-Object { $_.Name -in "RegisterServlet.java", "ReportFormServlet.java" })
Check "M1-23 found both servlets" ($servlets.Count -eq 2) "found $($servlets.Count)"
$hits = $servlets | Select-String -Pattern 'errors\.add\('
Check "M1-23 no errors.add in Register/ReportForm servlets" (-not $hits) (HitList $hits)

# no session storage
$hits = $webAndSrc | Select-String -Pattern 'reclaim_acct|SessionData|SeedData'
Check "M2-2 no reclaim_acct, SessionData or SeedData left" (-not $hits) (HitList $hits)
# no hard deletes
$hits = $java | Select-String -Pattern 'DELETE\s+FROM\s+(item_reports|users)\b' -CaseSensitive:$false
Check "M2-11/23 no DELETE FROM item_reports or users" (-not $hits) (HitList $hits)
# board search uses FULLTEXT
$hits = $java | Select-String -Pattern '\bMATCH\s*\([^)]*\)\s*AGAINST' -CaseSensitive:$false
Check "M2-14 board search uses FULLTEXT MATCH ... AGAINST" ([bool]$hits) "no MATCH(...) AGAINST found"

# no local AI model
$runtime = 'langchain4j|onnx|\bdjl\b|minilm|ollama|llama\.cpp|tensorflow'
$libHits = Get-ChildItem (Join-Path $root "web\WEB-INF\lib") -Filter *.jar | Where-Object { $_.Name -match $runtime }
$srcHits = $java | Select-String -Pattern $runtime -CaseSensitive:$false
Check "F1 no model runtime in web\WEB-INF\lib or the Java source" (-not $libHits -and -not $srcHits) (($libHits.Name + $srcHits.Line) -join "; ")
$exFile = Join-Path $root "smartmatch.properties.example"
$exLines = if (Test-Path $exFile) { Get-Content $exFile | Where-Object { $_ -notmatch '^\s*#' } } else { @() }
Check "F1 smartmatch.properties.example exists, with no localhost AI endpoint" ((Test-Path $exFile) -and -not ($exLines -match 'localhost|127\.0\.0\.1|ollama')) "missing or points at localhost"

# smartmatch stays away from the database layer
$pipe = @($java | Where-Object { $_.DirectoryName -like '*\smartmatch' })
$hits = $pipe | Select-String -Pattern 'reclaim\.dao|\bDb\.|java\.sql'
Check "E5 the smartmatch package (evaluation included) imports nothing from dao, Db or java.sql" ($pipe.Count -gt 0 -and -not $hits) (HitList $hits)
# only GeminiClient makes HTTP requests
$gone = @("EmbeddingProvider", "RankingProvider", "OpenAiCompat", "CompatEmbeddingProvider", "CompatRankingProvider", "EvalRunner", "EvalRun") |
    Where-Object { Test-Path (Join-Path $root "src\java\asia\uap\reclaim\smartmatch\$_.java") }
Check "P2/P3 the provider interfaces, their Compat classes, EvalRunner and EvalRun are gone" (-not $gone) ($gone -join ", ")
$http = @($java | Select-String -Pattern 'java\.net\.http|HttpURLConnection' -List | ForEach-Object { $_.Path | Split-Path -Leaf })
Check "P2 GeminiClient.java is the only source file that makes HTTP requests" ($http.Count -eq 1 -and $http[0] -eq "GeminiClient.java") ($http -join ", ")
# servlets call the DAOs, no service layer
$svcFiles = @(Get-ChildItem (Join-Path $root "src\java\asia\uap\reclaim\service") -Filter *.java | ForEach-Object Name)
$hits = $java | Select-String -Pattern '\b(ReportService|ClaimService|AccountService)\b'
Check "P1 service holds only SmartMatchService.java, and no source mentions ReportService, ClaimService or AccountService" `
    (($svcFiles -join ",") -eq "SmartMatchService.java" -and -not $hits) "service: $($svcFiles -join ', '); $(HitList $hits)"
# servlets write their own transactions
$hits = $java | Select-String -Pattern '\bDb\.tx\b|\bDbException\b'
$writers = @($java | Where-Object { $_.DirectoryName -like '*\controller' -and (Select-String -Path $_.FullName -Pattern 'log\.insert\(' -Quiet) })
$missing = @($writers | Where-Object { -not ((Select-String -Path $_.FullName -Pattern 'setAutoCommit\(false\)' -Quiet) -and
    (Select-String -Path $_.FullName -Pattern '\.commit\(\)' -Quiet) -and (Select-String -Path $_.FullName -Pattern 'Db\.rollback\(' -Quiet)) })
Check "P5 no Db.tx or DbException; each of the $($writers.Count) servlets that write a log row calls setAutoCommit(false), commit() and Db.rollback() itself" `
    (-not $hits -and $writers.Count -ge 6 -and -not $missing) "$(HitList $hits) missing in: $($missing.Name -join ', ')"
# one baseUrl and one apiKey
Check "P4 the example config has baseUrl= and apiKey=, and no embed/rank baseUrl or apiKey, rank.jsonMode or eval.live.reserve" `
    (($exLines -match '^baseUrl=') -and ($exLines -match '^apiKey=') -and -not ($exLines -match '^(embed|rank)\.(baseUrl|apiKey)=|^rank\.jsonMode=|^eval\.live\.reserve=')) ""
# OpenShift deploy
$dockerfile = Join-Path $root "Dockerfile"
$dockerText = if (Test-Path $dockerfile) { Get-Content $dockerfile -Raw } else { "" }
$wars = @(git -C $root ls-files "*.war")
Check "OS1 Dockerfile starts from a fully named Tomcat image, compiles the source (javac, release 17); no .war is copied in or tracked" `
    ($dockerText -match '(?m)^FROM\s+docker\.io/library/tomcat:' -and $dockerText -match 'javac' -and $dockerText -match '--release 17' -and $dockerText -notmatch '(?im)^\s*(COPY|ADD)\b.*\.war' -and -not $wars) "Dockerfile missing or wrong; tracked: $($wars -join ', ')"
$ctxFile = Join-Path $root "openshift\context.xml"
$ctxText = if (Test-Path $ctxFile) { Get-Content $ctxFile -Raw } else { "" }
Check "OS2 openshift/context.xml builds the jdbc/reclaim pool from the DB_* environment variables, in Manila time, with no literal password" `
    ($ctxText -match 'jdbc/reclaim' -and @("DB_HOST", "DB_PORT", "DB_NAME", "DB_USER", "DB_PASSWORD" | Where-Object { $ctxText -notmatch ('\$\{' + $_ + '\}') }).Count -eq 0 -and
     $ctxText -match 'connectionTimeZone=%2B08:00' -and $ctxText -match 'forceConnectionTimeZoneToSession=true' -and $ctxText -notmatch '\$\{db\.' -and $ctxText -notmatch 'password="(?!\$\{)') "missing, still uses db.* properties, no Manila time zone, or a literal password"
$setenvFile = Join-Path $root "openshift\setenv.sh"
$setenvText = if (Test-Path $setenvFile) { Get-Content $setenvFile -Raw } else { "" }
Check "OS3 openshift/setenv.sh stops Tomcat when DB_HOST, DB_USER or DB_PASSWORD is empty" `
    (@("DB_HOST", "DB_USER", "DB_PASSWORD" | Where-Object { $setenvText -notmatch ('\[ -n "\$' + $_ + '" \]\s*\|\|') }).Count -eq 0) "missing, or a guard line is gone"
Check "OS6 openshift/setenv.sh keeps the password off the java command line and sets Manila time" `
    ($setenvText -match 'org\.apache\.tomcat\.util\.digester\.PROPERTY_SOURCE=org\.apache\.tomcat\.util\.digester\.EnvironmentPropertySource' -and
     $setenvText -match '-Duser\.timezone=Asia/Manila' -and $setenvText -notmatch '-Ddb\.' -and $setenvText -notmatch 'CATALINA_OPTS=.*DB_PASSWORD') "password may reach CATALINA_OPTS (Tomcat logs it), or no time zone"
# OpenShift setup guide
$osGuide = Join-Path $root "docs\openshift-setup.md"
$osGuideText = if (Test-Path $osGuide) { Get-Content $osGuide -Raw } else { "" }
$osVars = "DB_HOST", "DB_USER", "DB_PASSWORD", "DB_PORT", "DB_NAME"
Check "OS4 docs/openshift-setup.md names every variable setenv.sh reads" `
    (@($osVars | Where-Object { $osGuideText -notmatch $_ }).Count -eq 0 -and $osGuideText -ne "") "guide missing, or lacks: $(($osVars | Where-Object { $osGuideText -notmatch $_ }) -join ', ')"
Check "OS5 docs/openshift-setup.md has a heading about the 30-day limit" `
    ($osGuideText -match '(?im)^#+ .*(expire|30 days)') "no heading mentioning expire or 30 days"
Check "OS7 docs/openshift-setup.md makes the route https in Step E and says what to do if it starts with http://" `
    ($osGuideText -match 'Secure [Rr]oute' -and $osGuideText -match '(?i)edge' -and $osGuideText -match 'starts with `http://`') "route may be plain http and the guide would not notice"
Check "OS8 docs/openshift-setup.md has a before-the-defense check that no circle is at 0 pods" `
    ($osGuideText -match '(?im)^#+ .*before the defen[sc]e' -and $osGuideText -match '(?i)scale') "no pre-defense check for idled pods"
Check "OS9 docs/openshift-setup.md covers a private repo: a read-only GitHub token as a Source Secret, and the branch to build" `
    ($osGuideText -match 'Source Secret' -and $osGuideText -match '(?i)fine-grained' -and $osGuideText -match 'feat/openshift-deploy' -and $osGuideText -notmatch '(?i)must be \*\*public\*\*') "the guide still assumes a public repo, or names no branch"
Check "OS10 the image builds smartmatch.properties from GEMINI_API_KEY and never echoes the key" `
    ($dockerText -match '(?m)^COPY\s+smartmatch\.properties\.example\s' -and $setenvText -match 'GEMINI_API_KEY' -and $setenvText -match '(?m)\}\s*>\s*"?\$\{?CATALINA_BASE[^\r\n]*smartmatch\.properties"?\s*$' -and $setenvText -notmatch '(?m)echo[^\r\n]*GEMINI_API_KEY') "no GEMINI_API_KEY handling, or the key could be echoed"
Check "OS11 docs/openshift-setup.md puts the AI key in a secret called reclaim-ai, read as GEMINI_API_KEY" `
    ($osGuideText -match 'GEMINI_API_KEY' -and $osGuideText -match 'reclaim-ai' -and $osGuideText -notmatch 'mountPath') "the guide still uses the old file-mount way, or does not name GEMINI_API_KEY"
# demo data
$seedFile = Join-Path $root "db\seed-demo.sql"
$seedText = if (Test-Path $seedFile) { Get-Content $seedFile -Raw } else { "" }
$lostRows = [regex]::Matches($seedText, "(?m)^ \(\d+, 'LOST', ").Count
$foundRows = [regex]::Matches($seedText, "(?m)^ \(\d+, 'FOUND', ").Count
Check "E7 db/seed-demo.sql inserts 60 LOST and 60 FOUND reports and changes nothing else" `
    ($lostRows -eq 60 -and $foundRows -eq 60 -and $seedText -notmatch '(?im)^\s*(DELETE|DROP|TRUNCATE|UPDATE|ALTER)\b') "lost $lostRows, found $foundRows"
# docs
$docFiles = @("CLAUDE.md", "README.md", "docs\documentation-and-flow.md") | ForEach-Object { Join-Path $root $_ } | Where-Object { Test-Path $_ }
$stale = Select-String -Path $docFiles -Pattern 'not built yet|not yet built' -CaseSensitive:$false
Check "E8 CLAUDE.md, README.md and docs/documentation-and-flow.md do not say the Final is not built" ($docFiles.Count -eq 3 -and -not $stale) (HitList $stale)
Check "E8 docs/demo-script.md exists (the one stage script)" (Test-Path (Join-Path $root "docs\demo-script.md")) "missing"

# setup is the WAR plus one SQL file
$wctxFile = Join-Path $root "web\META-INF\context.xml"
$wctx = if (Test-Path $wctxFile) { Get-Content $wctxFile -Raw } else { "" }
$appPw = if ($wctx -match 'username="reclaim_app"\s+password="([^"]+)"') { $Matches[1] } else { "" }
Check "R1b web/META-INF/context.xml defines the jdbc/reclaim pool for reclaim_app, in Manila time" `
    ($wctx -match 'name="jdbc/reclaim"' -and $wctx -match 'com\.mysql\.cj\.jdbc\.Driver' -and $appPw -ne "" -and $wctx -match 'connectionTimeZone=%2B08:00' -and $wctx -match 'forceConnectionTimeZoneToSession=true') "empty <Context>, or a setting is missing"
$webXmlText = Get-Content (Join-Path $root "web\WEB-INF\web.xml") -Raw
Check "R1b web.xml declares the jdbc/reclaim resource-ref" ($webXmlText -match '(?s)<resource-ref>.*?<res-ref-name>jdbc/reclaim</res-ref-name>.*?javax\.sql\.DataSource.*?</resource-ref>') "no <resource-ref> for jdbc/reclaim"
Check "R1b the MySQL driver jar is inside the WAR (web\WEB-INF\lib)" ([bool](Get-ChildItem (Join-Path $root "web\WEB-INF\lib") -Filter "mysql-connector-j-*.jar")) "no mysql-connector-j jar in web\WEB-INF\lib"
$installFile = Join-Path $root "db\install.sql"
$install = if (Test-Path $installFile) { (Get-Content $installFile -Raw) -replace "`r", "" } else { "" }
$schemaText = (Get-Content (Join-Path $root "db\schema.sql") -Raw) -replace "`r", ""
$seedMain = (Get-Content (Join-Path $root "db\seed.sql") -Raw) -replace "`r", ""
Check "R1b db\install.sql is one self-contained file: creates the database and the pool's login with the password context.xml uses, has no SOURCE line, and holds schema.sql and seed.sql word for word" `
    ($install -match '(?i)CREATE DATABASE IF NOT EXISTS reclaim' -and $install -match "(?i)CREATE USER IF NOT EXISTS 'reclaim_app'" -and $appPw -ne "" -and $install.Contains("'$appPw'") -and
     $install -match "(?i)GRANT [A-Z, ]+ ON reclaim\.\* TO 'reclaim_app'" -and $install -notmatch '(?im)^\s*(source|\\\.)\s' -and $install.Contains($schemaText.Trim()) -and $install.Contains($seedMain.Trim())) `
    "missing, out of date with schema.sql or seed.sql (rebuild: setup lines + schema.sql + seed.sql), or the password differs from context.xml"
Check "R1d the Dockerfile removes the WAR's own META-INF/context.xml, so OpenShift keeps exactly one jdbc/reclaim (its environment-variable pool)" `
    ($dockerText -match 'rm\s+[^\r\n]*webapps/ROOT/META-INF/context\.xml') "OpenShift would get two pools with the same name"

# dates use the Manila clock
$hits = $java | Where-Object { $_.DirectoryName -notlike '*\smartmatch' } | Select-String -Pattern 'LocalDate(Time)?\.now\(\s*\)|new Date\(\)|System\.currentTimeMillis'
Check "R2c no LocalDate.now() without a zone in the site code (outside smartmatch)" (-not $hits) (HitList $hits)

# no academic term
$termFiles = @($java) + @($jsps) + @(Get-ChildItem (Join-Path $root "db") -Filter *.sql | Where-Object { $_.Name -notlike "migrate-*" })
$hits = $termFiles | Select-String -Pattern 'academic[_ ]term|getTerms?\b|termFor|defaultTerm|\bterm\b\s*[=,)]' -CaseSensitive:$false
Check "R4a no academic term in the Java, JSPs or db\*.sql (only db\migrate-*.sql may name the column)" (-not $hits) (HitList $hits)
Check "R4c db\migrate-2026-11-30.sql drops the column from an existing database" `
    ((Test-Path (Join-Path $root "db\migrate-2026-11-30.sql")) -and (Get-Content (Join-Path $root "db\migrate-2026-11-30.sql") -Raw) -match '(?i)ALTER TABLE item_reports DROP COLUMN academic_term') "missing"

# admin has no lost and found pages
$hits = @($java) + @($jsps) | Select-String -Pattern '/admin/(reports|claims)\b'
$gonePages = @("admin_claims.jsp") | Where-Object { Test-Path (Join-Path $root "web\WEB-INF\pages\$_") }
Check "R6b no /admin/reports or /admin/claims URL in the code, and admin_claims.jsp is gone" (-not $hits -and -not $gonePages) "$(HitList $hits) $($gonePages -join ', ')"

if ($FilesOnly) { Finish }

# ---- HTTP checks ----
# real smartmatch.properties is moved aside during the run
$aiConf = Join-Path $TomcatConf "smartmatch.properties"
$aiBackup = "$aiConf.smoke-backup"
if (Test-Path $aiBackup) {
    Write-Host "REFUSING TO RUN: $aiBackup exists, left by an interrupted run. It may be your real config. Restore it by hand (rename it to smartmatch.properties) and run again." -ForegroundColor Red
    exit 2
}
if (Test-Path $aiConf) { Move-Item $aiConf $aiBackup -Force }
try {
Remove-Item (Join-Path $tmp "jar-*.txt") -ErrorAction SilentlyContinue
$stamp = [DateTime]::Now.Ticks
$pw = "password123"
$today = (Get-Date).ToString("yyyy-MM-dd")
$yesterday = (Get-Date).AddDays(-1).ToString("yyyy-MM-dd")
$tomorrow = (Get-Date).AddDays(1).ToString("yyyy-MM-dd")
$signedIn = 'Signed in as[\s\S]{0,200}Smoke Tester[\s\S]{0,200}Student'
$pages = [ordered]@{}

# Logged out
$a = Jar "a"
$r = Req $a GET "/app/board"
Check "M1-1 logged-out board redirects to login" ($r.Code -eq 302 -and $r.Location -match "/ReClaim/login") "got $($r.Code) $($r.Location)"
foreach ($p in "/staff/reports", "/admin/accounts") {
    $r = Req $a GET $p
    Check "M2-5 logged-out $p redirects to login" ($r.Code -eq 302 -and $r.Location -match "/ReClaim/login") "got $($r.Code) $($r.Location)"
}
$r = Req $a GET "/login"
$pages["login"] = $r.Body
Check "M1-2 login page has form" ($r.Code -eq 200 -and $r.Body -match 'name="password"') "got $($r.Code)"
$pages["register"] = (Req (Jar "x") GET "/register").Body

# Register, signed-in line
$email = "smoke$stamp@example.com"
$r = Register $a $email "Smoke" "Tester" $pw
Check "M1-4 register redirects to board" ($r.Code -eq 302 -and $r.Location -match "/app/board") "got $($r.Code) $($r.Location)"
$r = Req $a GET "/app/board"
$pages["board"] = $r.Body
Check "M1-4 board reachable after register" ($r.Code -eq 200) "got $($r.Code)"
Check "M1-20 page after registering shows full name and Student badge" `
    ($r.Body -match 'Smoke Tester' -and $r.Body -match 'class="badge[^"]*"[^>]*>\s*Student\s*<') "no Student badge"
Check "M1-24 board shows Signed in as, name and role" ($r.Body -match $signedIn) "pattern not found"
Check "U1 navbar links fold behind a toggler (collapse element holds Smart Search and Signed in as)" (NavCollapses $r.Body) ""

# File a report, then view it
$r = Req $a POST "/app/reports/new" @{ type = "LOST"; itemName = "Casio scientific calculator"; category = "Electronics"
    description = "Silver, name in marker <script>alert(1)</script>"; location = "Room 304"; dateLostFound = $today }
Check "M1-6 report POST redirects (PRG)" ($r.Code -eq 302 -and $r.Location -match "items/view\?id=(\d+)") "got $($r.Code) $($r.Location)"
$id = ItemId $r
$first = Req $a GET "/app/items/view?id=$id"
$item = Req $a GET "/app/items/view?id=$id"
$pages["item"] = $item.Body
Check "M1-25 report-filed message shows once" ($first.Body -match "Report filed" -and $item.Body -notmatch "Report filed") ""
Check "U5 What happens next card on the first load after filing only" ($first.Body -match "What happens next" -and $item.Body -notmatch "What happens next") ""
Check "U6 no Where to go and no desk on a LOST item page" ($item.Body -notmatch "Where to go" -and $item.Body -notmatch "ACB 1\.5") ""
Check "U2 no custody rail on a LOST item" ($item.Body -notmatch "custody-rail") ""
Check "U1 item page navbar folds behind a toggler" (NavCollapses $item.Body) ""
Check "M1-9 item view shows details" ($item.Code -eq 200 -and $item.Body -match "Room 304") "got $($item.Code)"
Check "M1-10 user text is escaped" ($item.Body -match "&lt;script&gt;alert\(1\)" -and $item.Body -notmatch "<script>alert\(1\)") ""
$by = if ($item.Body -match '(?s)Reported by</dt>\s*<dd[^>]*>(.*?)</dd>') { $Matches[1].Trim() } else { "<no Reported-by field>" }
Check "M1-21 reporter shown as short name" ($by -eq "Smoke T.") "Reported by was '$by'"
Check "M1-24 item page shows Signed in as, name and role" ($item.Body -match $signedIn) "pattern not found"
$r = Req $a GET "/app/items/view?id=999999"
Check "M1-9 unknown item is 404" ($r.Code -eq 404) "got $($r.Code)"

# Search and validation
$r = Req $a GET "/app/board?q=casio"
Check "M1-6 board search finds report" ($r.Body -match "Casio scientific calculator") "not found"
$ref = $id.ToString("0000")
Check "U7 board card shows the reference No. $ref" ($r.Body -match "No\.(?:&nbsp;|\s)+$ref(?!\d)") ""
$r = Req $a GET "/app/board?q=zzzz-nothing"
Check "M1-7 non-matching search excludes it" ($r.Body -notmatch "Casio scientific calculator" -and $r.Body -match "No reports match") ""
# empty search offers to file a report
function Href([string]$body, [string]$path) { if ($body -match "href=""([^""]*$([regex]::Escape($path))\?[^""]*)""") { $Matches[1] -replace '&amp;', '&' } else { "" } }
$nq = "zzqnothing$stamp"
$r = Req $a GET "/app/board?q=$nq"
$fileHref = Href $r.Body "/app/reports/new"; $askHref = Href $r.Body "/app/search"
Check "U4 empty board still says No reports match" ($r.Body -match "No reports match") ""
Check "U4 empty board links to a LOST report with the words" ($fileHref -match "[?&]type=LOST(&|$)" -and $fileHref -match "[?&]description=$nq(&|$)") "href='$fileHref'"
Check "U4 empty board links to Smart Search with the words" ($askHref -match "[?&]text=$nq(&|$)") "href='$askHref'"
$fileHref = Href (Req $a GET "/app/board?q=$nq&type=LOST").Body "/app/reports/new"
Check "U4 on a lost-only board the link files a FOUND report" ($fileHref -match "[?&]type=FOUND(&|$)" -and $fileHref -match "[?&]description=$nq(&|$)") "href='$fileHref'"
$token = "nosave$stamp"
$r = Req $a POST "/app/reports/new" @{ type = "FOUND"; itemName = ""; category = "Keys"; description = $token; location = ""; dateLostFound = $today }
Check "M1-8 missing item name shows error" ($r.Code -eq 200 -and $r.Body -match "Item name is required") "got $($r.Code)"
$r = Req $a GET "/app/board?q=$token"
Check "M1-8 invalid report not saved" ($r.Body -match "No reports match") ""
$r = Req $a GET "/app/reports/new"
$pages["report form"] = $r.Body
Check "M1-24 report form shows Signed in as, name and role" ($r.Body -match $signedIn) "pattern not found"

# Boundaries
$r = FileReport $a ("x" * 101) $today
Check "M1-22 item name of 101 characters rejected" ($r.Code -eq 200 -and $r.Body -match "100 characters or fewer") "got $($r.Code)"
$r = FileReport $a ("y" * 100) $today
Check "M1-22 item name of 100 characters accepted" ($r.Code -eq 302) "got $($r.Code)"
$r = FileReport $a "Future$stamp" $tomorrow
Check "M1-22 future date rejected" ($r.Code -eq 200 -and $r.Body -match "future") "got $($r.Code)"

# Duplicate reports
$dup = "Dupe$stamp"
$r = FileReport $a $dup $today
Check "M1-26 first filing accepted" ($r.Code -eq 302) "got $($r.Code)"
$r = FileReport $a $dup.ToUpper() $today
Check "M1-26 same report again rejected" ($r.Code -eq 200 -and $r.Body -match "already filed") "got $($r.Code)"
$r = Req $a GET "/app/board?q=$dup"
Check "M1-26 board has one copy" (([regex]::Matches($r.Body, 'items/view\?id=')).Count -eq 1) "copies: $(([regex]::Matches($r.Body, 'items/view\?id=')).Count)"
$r = FileReport $a $dup $yesterday
Check "M1-26 same report on another date accepted" ($r.Code -eq 302) "got $($r.Code)"
$r = FileReport $a $dup $today "FOUND"
Check "M1-26 same item filed as the other type accepted" ($r.Code -eq 302) "got $($r.Code)"

# Logout and back in
$r = Req $a POST "/logout"
Check "M1-11 logout redirects" ($r.Code -eq 302) "got $($r.Code)"
$r = Req $a GET "/app/board"
Check "M1-11 board after logout redirects to login" ($r.Code -eq 302 -and $r.Location -match "/ReClaim/login") "got $($r.Code) $($r.Location)"
$r = Req $a GET "/login"; $r2 = Req $a GET "/login"
Check "M1-25 logout message shows once" ($r.Body -match "logged out" -and $r2.Body -notmatch "logged out") ""
$r = Login $a $email "wrong-password"
Check "M1-3 wrong password shows generic error" ($r.Code -eq 200 -and $r.Body -match "Invalid email or password\.") "got $($r.Code)"
$r = Login $a "nobody$stamp@example.com" $pw
Check "M1-3 unknown email shows same error" ($r.Code -eq 200 -and $r.Body -match "Invalid email or password\.") "got $($r.Code)"
$r = Login $a $email $pw
Check "M1-3 correct password logs in" ($r.Code -eq 302 -and $r.Location -match "/app/board") "got $($r.Code) $($r.Location)"
$r = Req $a GET "/app/board"; $r2 = Req $a GET "/app/board"
Check "M1-25 login shows a Welcome back toast once" `
    ($r.Body -match 'class="toast [^"]*"[\s\S]{0,400}Welcome back' -and $r2.Body -notmatch "Welcome back") ""
$r = Req $a GET "/app/board?q=casio"
Check "M1-16 report survives logout and login" ($r.Body -match "Casio scientific calculator") "not on board"

# Duplicate accounts
$r = Register (Jar "dup1") $email "Dup" "Licate" $pw
Check "M1-5 duplicate email rejected" ($r.Code -eq 200 -and $r.Body -match "already registered") "got $($r.Code)"
$r = Register (Jar "dup2") $email.ToUpper() "Dup" "Licate" $pw
Check "M1-5 duplicate email differing in case rejected" ($r.Code -eq 200 -and $r.Body -match "already registered") "got $($r.Code)"
$r = Register (Jar "dup3") "STUDENT@reclaim.test" "Dup" "Demo" $pw
Check "M1-5 demo email rejected" ($r.Code -eq 200 -and $r.Body -match "already registered") "got $($r.Code)"

# Name and password rules
$f = Jar "f"
$blank = "blank$stamp@example.com"
$r = Register $f $blank "Blank" "" $pw
Check "M1-20 blank last name rejected" ($r.Code -eq 200 -and $r.Body -match "Last name is required\.") "got $($r.Code)"
$r = Login $f $blank $pw
Check "M1-20 no account created for blank last name" ($r.Code -eq 200 -and $r.Body -match "Invalid email or password\.") "got $($r.Code)"
$r = Register (Jar "e1") "e1$stamp@example.com" ("f" * 61) "Name" $pw
Check "M1-22 first name of 61 characters rejected" ($r.Code -eq 200 -and $r.Body -match "60 characters or fewer") "got $($r.Code)"
$r = Register (Jar "e2") "e2$stamp@example.com" "Name" ("l" * 60) $pw
Check "M1-22 last name of 60 characters accepted" ($r.Code -eq 302) "got $($r.Code)"
$r = Register (Jar "e3") "e3$stamp@example.com" "Pw" "Seven" "1234567"
Check "M1-22 password of 7 characters rejected" ($r.Code -eq 200 -and $r.Body -match "at least 8") "got $($r.Code)"
$r = Register (Jar "e4") "e4$stamp@example.com" "Pw" "Eight" "12345678"
Check "M1-22 password of 8 characters accepted" ($r.Code -eq 302) "got $($r.Code)"
$sp = "sp$stamp@example.com"; $j = Jar "sp"
$r = Register $j $sp "Space" "Pass" "  spaced123  "
Check "M1-29 register with a spaced password" ($r.Code -eq 302) "got $($r.Code)"
Req $j POST "/logout" | Out-Null
$r = Login $j $sp "  spaced123  "
Check "M1-29 login with the spaced password as typed" ($r.Code -eq 302) "got $($r.Code)"
Req $j POST "/logout" | Out-Null
$r = Login $j $sp "spaced123"
Check "M1-29 login with the spaces left off" ($r.Code -eq 302) "got $($r.Code)"

# Stylesheet and page access
$r = Req $a GET "/css/reclaim.css"
Check "M1-27 stylesheet is served" ($r.Code -eq 200) "got $($r.Code)"
$unlinked = @($pages.Keys | Where-Object { $pages[$_] -notmatch 'css/reclaim\.css' })
Check "M1-27 every page links the stylesheet" ($unlinked.Count -eq 0) "not linked: $($unlinked -join ', ')"
$r = Req $a GET "/WEB-INF/pages/board.jsp"
Check "M1-12 WEB-INF JSP not reachable" ($r.Code -eq 404) "got $($r.Code)"
$r = Req $a GET "/app/items/view?id=1"
Check "M1-9 seeded item 1 opens by id" ($r.Code -eq 200 -and $r.Body -match "blue tumbler") "got $($r.Code)"

# ================= Milestone 2 =================
$sj = Jar "staff"; $dj = Jar "admin"
Login $sj "staff@reclaim.test" | Out-Null
$adminLogin = Login $dj "admin@reclaim.test"

# User B sees user A's report
$b = Student "b"
$r = Req $b.Jar GET "/app/board?q=casio"
Check "M2-1 another user sees jar A's report" ($r.Body -match "Casio scientific calculator") "not visible to user B"

# Roles and links
$r = Req $b.Jar GET "/staff/reports";  Check "M2-6 student gets 403 on /staff/reports" ($r.Code -eq 403) "got $($r.Code)"
$r = Req $b.Jar GET "/admin/accounts"; Check "M2-6 student gets 403 on /admin/accounts" ($r.Code -eq 403) "got $($r.Code)"
$r = Req $sj GET "/admin/accounts";    Check "M2-6 staff gets 403 on /admin/accounts" ($r.Code -eq 403) "got $($r.Code)"
$r = Req $dj POST "/staff/claims/decide" @{ id = 1; decision = "approve" }
Check "M2-6 admin gets 403 on claim decide" ($r.Code -eq 403) "got $($r.Code)"
$r = Req $dj POST "/staff/reports/verify" @{ id = 1; action = "verify" }
Check "M2-6 admin gets 403 on verify" ($r.Code -eq 403) "got $($r.Code)"
$r = Req $dj POST "/app/reports/new" @{ type = "LOST"; itemName = "Admin$stamp"; category = "Bags"; description = "x"; dateLostFound = $today }
Check "M2-7 admin cannot file a report (POST 403)" ($r.Code -eq 403) "got $($r.Code)"
$r = Req $dj GET "/app/reports/new";   Check "M2-7 admin cannot open the report form (403)" ($r.Code -eq 403) "got $($r.Code)"
$sb = (Req $b.Jar GET "/app/board").Body; $ss = (Req $sj GET "/app/board").Body; $sd = (Req $dj GET "/admin/accounts").Body
Check "M2-7 student sees no Staff or Admin links" ($sb -notmatch '/staff/' -and $sb -notmatch '/admin/') ""
Check "M2-7 staff sees Staff links, no Admin links" ($ss -match '/staff/' -and $ss -notmatch '/admin/') ""
# Admin does no lost and found work
Check "R6c after login an admin lands on /admin/accounts" ($adminLogin.Code -eq 302 -and $adminLogin.Location -match '/admin/accounts$') "got $($adminLogin.Code) $($adminLogin.Location)"
$front = Req $dj GET "/"
Check "R6c the site's front door sends an admin to /admin/accounts too, never to a 403 page" ($front.Code -eq 302 -and $front.Location -match '/admin/accounts$') "got $($front.Code) $($front.Location)"
$nav = if ($sd -match '(?s)<nav\b.*?</nav>') { $Matches[0] } else { "" }
Check "R6d the admin navbar has Accounts, Activity log and Smart Match, and no link into /app/ (no board, Smart Search or reports)" `
    ($nav -match '/admin/accounts' -and $nav -match '/admin/logs' -and $nav -match '/admin/smartmatch' -and $nav -notmatch 'href="[^"]*/app/') "nav: $(([regex]::Matches($nav, 'href=""([^""]*)""') | ForEach-Object { $_.Groups[1].Value }) -join ' ')"
foreach ($p in "/app/board", "/app/board?q=Casio", "/app/search", "/app/items/view?id=1", "/app/reports/mine", "/app/claims/mine", "/app/matches?itemId=1") {
    $r = Req $dj GET $p
    Check "R6a admin gets 403 on GET $p" ($r.Code -eq 403) "got $($r.Code)"
}
foreach ($p in "/app/reports/delete", "/app/reports/flag") {
    $r = Req $dj POST $p @{ id = 1; reason = "an admin should not be able to do this" }
    Check "R6a admin gets 403 on POST $p" ($r.Code -eq 403) "got $($r.Code)"
}
foreach ($p in "/admin/reports", "/admin/claims") {
    $r = Req $dj GET $p
    Check "R6b $p no longer exists (404 for an admin)" ($r.Code -eq 404) "got $($r.Code)"
}
$r = Req $b.Jar GET "/"
Check "R6c a student's front door still goes to the board" ($r.Code -eq 302 -and $r.Location -match '/app/board$') "got $($r.Code) $($r.Location)"

# CSRF
$csrfName = "csrf$stamp"
$r = Raw $b.Jar POST "/app/reports/new" @{ _csrf = "bad"; type = "LOST"; itemName = $csrfName; category = "Bags"; description = "x"; dateLostFound = $today }
Check "M2-9 POST with a bad CSRF token is 403" ($r.Code -eq 403) "got $($r.Code)"
Check "M2-9 and saves nothing" ((Req $b.Jar GET "/app/board?q=$csrfName").Body -match "No reports match") ""

# no academic term on reports
$rf = Req $b.Jar GET "/app/reports/new"
Check "R4b the report form has no term field" ($rf.Code -eq 200 -and $rf.Body -notmatch '(?i)academic term|name="term"') "got $($rf.Code)"
$r = FileReport $b.Jar "Probe$stamp" $today "LOST" "plain probe"
$tid = ItemId $r
Check "R4b a report is filed without a term" ($tid -gt 0) "got $($r.Code)"
Check "R4b the item page shows no term" ((Req $b.Jar GET "/app/items/view?id=$tid").Body -notmatch '(?i)academic term|Term \d') ""
$bd = Req $b.Jar GET ("/app/board?q=Probe$stamp&term=" + [uri]::EscapeDataString("2026-2027 Term 3"))
Check "R4b the board shows no term filter or term text, and ignores a term in the request" ($bd.Body -match "Probe$stamp" -and $bd.Body -notmatch '(?i)academic term|name="term"|Term \d') ""
$word = "zorblax$stamp"
$r = FileReport $b.Jar "Plain name $stamp" $today "LOST" "contains the word $word only here"
Check "M2-14 FULLTEXT finds a word that is only in the description" ((Req $b.Jar GET "/app/board?q=$word").Body -match "Plain name $stamp") ""
$pg = "pgtoken$stamp"
1..12 | ForEach-Object { FileReport $b.Jar "Pager $_ $pg" $today "FOUND" "paging $pg" | Out-Null }
$p1 = Req $b.Jar GET "/app/board?q=$pg"; $p2 = Req $b.Jar GET "/app/board?q=$pg&page=2"
$n1 = ([regex]::Matches($p1.Body, 'items/view\?id=')).Count; $n2 = ([regex]::Matches($p2.Body, 'items/view\?id=')).Count
Check "M2-14 board shows 10 per page, then the rest" ($n1 -eq 10 -and $n2 -eq 2) "page1=$n1 page2=$n2"
# pager stays short
$all = Req $b.Jar GET "/app/board"
$total = if ($all.Body -match '(\d+) results') { [int]$Matches[1] } else { 0 }
$last = [math]::Ceiling($total / 10); $mid = [math]::Max(1, [math]::Floor($last / 2))
$pm = Req $b.Jar GET "/app/board?page=$mid"
function PagerLinks($body) { ([regex]::Matches($body, 'class="page-item')).Count }
function Links($body, [int[]]$ns) { -not ($ns | Where-Object { $body -notmatch "[?&;]page=$_&" }) }
Check "M2-14a board pager stays short (at most 11 entries) with 1, last, and neighbours one click away" `
    ($last -ge 8 -and (PagerLinks $all.Body) -le 11 -and (PagerLinks $pm.Body) -le 11 -and (Links $all.Body @(2, $last)) -and (Links $pm.Body @(1, ($mid - 1), ($mid + 1), $last))) `
    "pages=$last entries(p1)=$(PagerLinks $all.Body) entries(p$mid)=$(PagerLinks $pm.Body)"
Check "M2-14a pager row wraps instead of scrolling sideways" ($all.Body -match 'class="pagination[^"]*flex-wrap') ""
$r = Req $b.Jar GET "/app/board?q=$pg&type=LOST"
Check "M2-14 q and type filters combine" ($r.Body -match "No reports match") ""
$r = Req $b.Jar GET "/app/reports/mine"
# the probe report is on page 2
$m2 = Req $b.Jar GET "/app/reports/mine?page=2"
$mn1 = ([regex]::Matches($r.Body, 'items/view\?id=')).Count
Check "M2-13 My Reports lists own reports only, paged" ($r.Code -eq 200 -and $mn1 -eq 10 -and $m2.Body -match "Probe$stamp" -and $r.Body -notmatch "Casio scientific" -and $m2.Body -notmatch "Casio scientific") "code=$($r.Code) page1rows=$mn1"

# Edit and soft delete
$c = Student "c"
$r = Req $c.Jar GET "/app/reports/edit?id=$tid"
Check "M2-10 another student cannot open the edit page" ($r.Code -in 403, 404) "got $($r.Code)"
$r = Req $b.Jar POST "/app/reports/edit" @{ id = $tid; type = "LOST"; itemName = "Edited$stamp"; category = "Bags"; description = "edited"
    location = "Gate"; dateLostFound = $today }
Check "M2-10 owner can edit while OPEN" ($r.Code -eq 302) "got $($r.Code)"
Check "M2-10 and the edit shows" ((Req $b.Jar GET "/app/items/view?id=$tid").Body -match "Edited$stamp") ""
$r = Req $b.Jar POST "/app/reports/delete" @{ id = $tid; reason = "abc" }
Check "M2-11 delete with a 3-character reason is refused" ($r.Code -ne 302 -or $r.Location -notmatch "board") "got $($r.Code) $($r.Location)"
Check "M2-11 and the report is still visible" ((Req $b.Jar GET "/app/board?q=Edited$stamp").Body -match "Edited$stamp") ""
$r = Req $b.Jar POST "/app/reports/delete" @{ id = $tid; reason = "posted by mistake" }
Check "M2-11 delete with a reason succeeds" ($r.Code -eq 302) "got $($r.Code)"
Check "M2-11 removed report is off the board" ((Req $b.Jar GET "/app/board?q=Edited$stamp").Body -match "No reports match") ""
Check "M2-11 staff still see the removed report" ((Req $sj GET "/staff/reports?q=Edited$stamp").Body -match "Edited$stamp") ""

# Claim rules
$fa = Student "fa" "Finder" "Alpha"
$r = FileReport $fa.Jar "Wallet$stamp" $today "FOUND" "brown leather wallet found near the gym"
$wid = ItemId $r
$wf1 = Req $fa.Jar GET "/app/items/view?id=$wid"; $wf2 = Req $fa.Jar GET "/app/items/view?id=$wid"
$desk1 = ([regex]::Matches($wf1.Body, "ACB 1\.5")).Count; $desk2 = ([regex]::Matches($wf2.Body, "ACB 1\.5")).Count
Check "U5 a FOUND report's What happens next card also names the desk" ($wf1.Body -match "What happens next" -and $desk1 -ge 2 -and $desk2 -eq 1) "desk mentions: first=$desk1 second=$desk2"
Check "U6 a FOUND item page shows Where to go with the desk and hours" ($wf2.Body -match "Where to go" -and $wf2.Body -match "ACB 1\.5" -and $wf2.Body -match "4:30") ""
Check "U2 a new FOUND item's rail is on Reported" ((RailStep $wf2.Body) -eq "Reported") "current: $(RailStep $wf2.Body)"
$r = FileReport $fa.Jar "Lost cap $stamp" $today "LOST" "navy cap"
$lostId = ItemId $r
$r = FileReport $fa.Jar "Gone$stamp" $today "FOUND" "found, then removed"
$gid = ItemId $r
Req $fa.Jar POST "/app/reports/delete" @{ id = $gid; reason = "posted by mistake" } | Out-Null
$r = Req $sj GET "/app/items/view?id=$gid"
Check "U2 no custody rail on a REMOVED FOUND item" ($r.Body -match "Removed from the board" -and $r.Body -notmatch "custody-rail") ""
$r = Req $c.Jar GET "/app/items/view?id=$wid"
Check "U3 a student's Claim button sits on the rail" ((InRail $r.Body "Claim this item") -and (RailStep $r.Body) -eq "Reported") "current: $(RailStep $r.Body)"
$r = Req $fa.Jar POST "/app/claims/new" @{ itemId = $wid; explanation = "this is my own report and I claim it" }
Check "M2-15 cannot claim your own report" ($r.Code -eq 200 -and $r.Body -match "your own") "got $($r.Code)"
$r = Req $c.Jar POST "/app/claims/new" @{ itemId = $lostId; explanation = "this cap is mine, it has my initials" }
Check "M2-15 cannot claim a LOST report" ($r.Code -eq 200 -and $r.Body -match "Only found items can be claimed") "got $($r.Code)"
$r = Req $c.Jar POST "/app/claims/new" @{ itemId = $wid; explanation = "too short" }
Check "M2-15 explanation under 20 characters refused" ($r.Code -eq 200 -and $r.Body -match "20 characters") "got $($r.Code)"
$secretC = "inside pocket has a library card of C$stamp"
$r = Req $c.Jar POST "/app/claims/new" @{ itemId = $wid; explanation = $secretC }
Check "M2-15 valid claim accepted" ($r.Code -eq 302) "got $($r.Code)"
$r = Req $c.Jar POST "/app/claims/new" @{ itemId = $wid; explanation = "a second try on the same wallet" }
Check "M2-16 second claim on the same item refused" ($r.Code -eq 200 -and $r.Body -match "already") "got $($r.Code)"
$mine = Req $c.Jar GET "/app/claims/mine"
$cid = if ($mine.Body -match 'claims/edit\?id=(\d+)') { [int]$Matches[1] } else { 0 }
Check "M2-17 claim is listed under My Claims" ($cid -gt 0 -and $mine.Body -match "Wallet$stamp") "no claim found"
$d = Student "d"
Check "M2-17 another student never sees the explanation" ((Req $d.Jar GET "/app/items/view?id=$wid").Body -notmatch "library card") ""
$r = Req $d.Jar GET "/app/claims/edit?id=$cid"
Check "M2-17 another student cannot open the claim" ($r.Code -in 403, 404) "got $($r.Code)"
$r = Req $c.Jar POST "/app/claims/edit" @{ id = $cid; explanation = "$secretC, plus a green keychain" }
Check "M2-17 claimant can edit while PENDING" ($r.Code -eq 302) "got $($r.Code)"
$r = Req $c.Jar POST "/app/claims/cancel" @{ id = $cid }
Check "M2-16 claimant can cancel while PENDING" ($r.Code -eq 302) "got $($r.Code)"
$r = Req $c.Jar POST "/app/claims/new" @{ itemId = $wid; explanation = $secretC }
Check "M2-16 a new claim is allowed after cancelling" ($r.Code -eq 302) "got $($r.Code)"
$r = Req $d.Jar POST "/app/claims/new" @{ itemId = $wid; explanation = "I describe the wallet's lining as red" }
Check "M2-15 second student can also claim" ($r.Code -eq 302) "got $($r.Code)"

# Verify, review, approve
$q = Req $sj GET "/staff/claims?q=Wallet$stamp"
Check "M2-22 staff see the claims queue" ($q.Code -eq 200 -and $q.Body -match "Wallet$stamp") "got $($q.Code)"
$cids = @([regex]::Matches((Req $sj GET "/staff/claims?q=Wallet$stamp").Body, 'claims/review\?id=(\d+)') | ForEach-Object { [int]$_.Groups[1].Value } | Sort-Object -Unique)
Check "M2-22 queue has both claims" ($cids.Count -eq 2) "found $($cids.Count)"
$cC = $cids[0]; $cD = $cids[1]
$rv = Req $sj GET "/staff/claims/review?id=$cC"
Check "M2-22 review shows explanation next to the finder's description" `
    ($rv.Code -eq 200 -and $rv.Body -match "library card" -and $rv.Body -match "brown leather wallet") "got $($rv.Code)"
# review page shows the item's other claims
Check "R5a the review page lists the item's other claim (claimant and explanation), with a link to its own review" `
    ($rv.Body -match "Other claims on this item" -and $rv.Body -match "lining as red" -and $rv.Body -match "claims/review\?id=$cD\b") "other claim not listed"
Check "R5b next to Approve it says how many other pending claims approving rejects" ($rv.Body -match "Approving this claim rejects 1 other pending claim\b") ""
$r = FileReport $fa.Jar "Solo$stamp" $today "FOUND" "single claim probe"
$soloId = ItemId $r
Req $c.Jar POST "/app/claims/new" @{ itemId = $soloId; explanation = "the only claim on this item, with my name inside" } | Out-Null
$soloRv = if ((Req $sj GET "/staff/claims?q=Solo$stamp").Body -match 'claims/review\?id=(\d+)') { (Req $sj GET "/staff/claims/review?id=$($Matches[1])").Body } else { "" }
Check "R5a/R5b a claim that is alone on its item shows no other-claims list and no 'rejects' line" `
    ($soloRv -match "only claim on this item" -and $soloRv -notmatch "Other claims on this item" -and $soloRv -notmatch "Approving this claim rejects") "page not found or shows them"
# an OPEN item is on the board
Check "R3a an OPEN found report is on the board (its card links to it)" ((Req $b.Jar GET "/app/board?q=Wallet$stamp").Body -match "items/view\?id=$wid\b") ""
$r = Req $c.Jar GET "/staff/claims/review?id=$cC"
Check "M2-22 a student cannot open the review" ($r.Code -eq 403) "got $($r.Code)"
$r = Req $c.Jar POST "/staff/reports/verify" @{ id = $wid; action = "verify" }
Check "M2-18 a student cannot verify" ($r.Code -eq 403) "got $($r.Code)"
$r = Req $sj POST "/staff/claims/decide" @{ id = $cC; decision = "approve"; note = "" }
Check "M2-19 approving an unverified item is refused" ($r.Code -eq 302) "got $($r.Code)"
Check "M2-19 and says to verify first" ((Req $sj GET "/staff/claims/review?id=$cC").Body -match "Verify the item") ""
Check "M2-19 and the item is still OPEN" ((Req $sj GET "/app/items/view?id=$wid").Body -match 'badge[^>]*>\s*OPEN') ""
$r = Req $sj GET "/app/items/view?id=$wid"
Check "U3 the staff verify button sits on the rail" ((InRail $r.Body "Item is at the desk: verify") -and (RailStep $r.Body) -eq "Reported") "current: $(RailStep $r.Body)"
$r = Req $sj POST "/staff/reports/verify" @{ id = $wid; action = "verify" }
Check "M2-18 staff can verify" ($r.Code -eq 302 -and (Req $sj GET "/app/items/view?id=$wid").Body -match "Verified") "got $($r.Code)"
$r = Req $sj POST "/staff/reports/verify" @{ id = $wid; action = "unverify" }
Check "M2-18 staff can unverify" ($r.Code -eq 302 -and (Req $sj GET "/app/items/view?id=$wid").Body -notmatch "Verified at") "got $($r.Code)"
Req $sj POST "/staff/reports/verify" @{ id = $wid; action = "verify" } | Out-Null
$r = Req $sj GET "/app/items/view?id=$wid"
Check "U2 a verified OPEN item's rail is on At the desk" ((RailStep $r.Body) -eq "At the desk") "current: $(RailStep $r.Body)"

# Two staff approve different claims at once
$sj2 = Jar "staff2"; Login $sj2 "staff@reclaim.test" | Out-Null
$t1 = Token $sj; $t2 = Token $sj2
$res = @(@{ jar = $sj; tok = $t1; id = $cC }, @{ jar = $sj2; tok = $t2; id = $cD }) | ForEach-Object -Parallel {
    $o = & curl.exe -s -o NUL -w "%{http_code}" -b $_.jar -c $_.jar -X POST --data-urlencode "_csrf=$($_.tok)" `
        --data-urlencode "id=$($_.id)" --data-urlencode "decision=approve" --data-urlencode "note=" "$using:BaseUrl/staff/claims/decide"
    $o
}
Check "M2-20 both parallel approvals answered without a server error" (@($res | Where-Object { $_ -ge 500 }).Count -eq 0) "codes: $($res -join ',')"
$statuses = @($cC, $cD | ForEach-Object { $x = (Req $sj GET "/staff/claims/review?id=$_").Body; if ($x -match 'claim-status">\s*(\w+)') { $Matches[1] } })
Check "M2-20 exactly one claim ends APPROVED and the other REJECTED" `
    (@($statuses | Where-Object { $_ -eq "APPROVED" }).Count -eq 1 -and @($statuses | Where-Object { $_ -eq "REJECTED" }).Count -eq 1) "statuses: $($statuses -join ',')"
Check "M2-19 the item is now CLAIMED" ((Req $sj GET "/app/items/view?id=$wid").Body -match 'badge[^>]*>\s*CLAIMED') ""
$r = Req $sj GET "/app/items/view?id=$wid"
Check "U2 a CLAIMED item's rail is on Claimed" ((RailStep $r.Body) -eq "Claimed") "current: $(RailStep $r.Body)"
# only the approved claim shows Where to go
$okC = (Req $c.Jar GET "/app/claims/mine").Body; $okD = (Req $d.Jar GET "/app/claims/mine").Body
$won = if ($statuses[0] -eq "APPROVED") { $okC } else { $okD }; $lost = if ($statuses[0] -eq "APPROVED") { $okD } else { $okC }
Check "U6 My claims shows Where to go beside the APPROVED claim only" ($won -match "ACB 1\.5" -and $lost -notmatch "ACB 1\.5") ""
Check "R5c the claimant who lost out sees REJECTED and the note 'Another claim was approved.'" ($lost -match "REJECTED" -and $lost -match "Another claim was approved\.") ""
# claimed and returned items leave the board
function OnBoard([string]$query) { (Req $b.Jar GET $query).Body -match "items/view\?id=$wid\b" }
Check "R3a a CLAIMED report is not on the board, with or without a search" `
    (-not (OnBoard "/app/board?q=Wallet$stamp") -and -not (OnBoard "/app/board?q=Wallet$stamp&type=FOUND&category=Bags")) ""
Check "R3a and a status in the request cannot bring it back" (-not (OnBoard "/app/board?q=Wallet$stamp&status=CLAIMED") -and -not (OnBoard "/app/board?q=Wallet$stamp&status=RETURNED")) ""
Check "R3b the board has no status filter" ((Req $b.Jar GET "/app/board").Body -notmatch 'name="status"') ""
Check "R3c a CLAIMED report is still on its owner's My Reports and on staff Reports, and its page still opens for the claimant" `
    ((Req $fa.Jar GET "/app/reports/mine").Body -match "Wallet$stamp" -and (Req $sj GET "/staff/reports?q=Wallet$stamp").Body -match "Wallet$stamp" -and (Req $c.Jar GET "/app/items/view?id=$wid").Code -eq 200) ""

# Returned
$r = Req $sj POST "/staff/reports/status" @{ id = $wid; status = "RETURNED" }
Check "M2-21 staff mark a CLAIMED item RETURNED" ($r.Code -eq 302 -and (Req $sj GET "/app/items/view?id=$wid").Body -match 'badge[^>]*>\s*RETURNED') "got $($r.Code)"
$r = Req $sj GET "/app/items/view?id=$wid"
Check "U2 a RETURNED item's rail is on Returned" ((RailStep $r.Body) -eq "Returned") "current: $(RailStep $r.Body)"
$okW = (Req $(if ($statuses[0] -eq "APPROVED") { $c.Jar } else { $d.Jar }) GET "/app/claims/mine").Body
Check "U6 no Where to go once the claimed item is returned" ($okW -notmatch "ACB 1\.5") ""
Check "R3a a RETURNED report is not on the board either" (-not (OnBoard "/app/board?q=Wallet$stamp") -and -not (OnBoard "/app/board?q=Wallet$stamp&status=RETURNED")) ""
$e = Student "e"
$r = Req $e.Jar POST "/app/claims/new" @{ itemId = $wid; explanation = "I would like to claim this wallet again" }
Check "M2-21 a RETURNED item cannot be claimed" ($r.Code -eq 200 -and $r.Body -match "no longer open") "got $($r.Code)"

# Flag
$flagId = $lostId
$r = Req $d.Jar POST "/app/reports/flag" @{ id = $flagId; reason = "looks like spam" }
Check "M2-26 a student can flag a report" ($r.Code -eq 302) "got $($r.Code)"
# flagged reports sort first
$sl = (Req $sj GET "/staff/reports").Body
Check "M2-26 staff see the flagged report on page 1, with its reason" ($sl -match "looks like spam") ""
$fl = (Req $sj GET "/staff/reports?flagged=1").Body
Check "M2-26 the flagged-only filter shows it and nothing unflagged" `
    ($fl -match "Lost cap $stamp" -and $fl -notmatch "Wallet$stamp") ""
$r = Req $sj POST "/staff/reports/unflag" @{ id = $flagId }
Check "M2-26 staff can clear the flag" ($r.Code -eq 302 -and (Req $sj GET "/staff/reports").Body -notmatch "looks like spam") "got $($r.Code)"

# Admin accounts and suspension
$newStaff = "newstaff$stamp@example.com"
$r = Req $dj POST "/admin/accounts/new" @{ email = $newStaff; firstName = "Nina"; lastName = "Staffer"; role = "STAFF"; password = "password123" }
Check "M2-23 admin creates a staff account" ($r.Code -eq 302) "got $($r.Code)"
$ns = Jar "ns"
$r = Login $ns $newStaff
Check "M2-23 the new staff account can log in and use /staff" ($r.Code -eq 302 -and (Req $ns GET "/staff/reports").Code -eq 200) "got $($r.Code)"
$accts = Req $dj GET "/admin/accounts?q=newstaff$stamp"
$nsId = if ($accts.Body -match 'accounts/edit\?id=(\d+)') { [int]$Matches[1] } else { 0 }
Check "M2-23 admin account list shows names" ($accts.Body -match "Nina Staffer") "name not shown"
$r = Req $dj POST "/admin/accounts/edit" @{ id = $nsId; firstName = "Nina"; lastName = "Renamed"; role = "STAFF" }
Check "M2-23 admin edits a name" ($r.Code -eq 302 -and (Req $dj GET "/admin/accounts?q=newstaff$stamp").Body -match "Nina Renamed") "got $($r.Code)"
$r = Req $dj POST "/admin/accounts/toggle" @{ id = $nsId }
Check "M2-23 admin suspends an account" ($r.Code -eq 302) "got $($r.Code)"
$r = Req $ns GET "/staff/reports"
Check "M2-8 a logged-in user suspended mid-session is sent to login" ($r.Code -eq 302 -and $r.Location -match "/login") "got $($r.Code) $($r.Location)"
$r = Login (Jar "ns2") $newStaff
Check "M2-8 a suspended account cannot log in" ($r.Code -eq 200 -and $r.Body -match "suspended") "got $($r.Code)"
Req $dj POST "/admin/accounts/toggle" @{ id = $nsId } | Out-Null
$r = Login (Jar "ns3") $newStaff
Check "M2-23 admin reactivates the account" ($r.Code -eq 302) "got $($r.Code)"
$meId = if ((Req $dj GET "/admin/accounts?q=admin@reclaim.test").Body -match 'accounts/edit\?id=(\d+)') { [int]$Matches[1] } else { 0 }
$r = Req $dj POST "/admin/accounts/toggle" @{ id = $meId }
Check "M2-23 admin cannot suspend their own account" ((Req $dj GET "/admin/accounts").Code -eq 200 -and $r.Code -eq 302) "got $($r.Code)"
Check "M2-23 and is still able to use the admin pages" ((Req $dj GET "/admin/accounts").Code -eq 200) ""

# Admin tables
$p1 = Req $dj GET "/admin/accounts?sort=email&dir=desc"
$p2 = Req $dj GET "/admin/accounts?sort=email&dir=desc&page=2"
$rows1 = ([regex]::Matches($p1.Body, 'accounts/edit\?id=')).Count
Check "M2-24 accounts: 10 per page and a page 2" ($rows1 -eq 10 -and $p2.Code -eq 200 -and $p2.Body -match 'accounts/edit\?id=') "rows on page 1: $rows1"
$asc = Req $dj GET "/admin/accounts?sort=email&dir=asc"
Check "M2-24 accounts: column sort changes the order" ($asc.Body -ne $p1.Body) "same page for asc and desc"
# sorted by email, descending
$r = Req $dj GET "/admin/accounts?role=STAFF&sort=email&dir=desc"
Check "M2-24 accounts: role filter" ($r.Body -match "staff@reclaim.test" -and $r.Body -notmatch "student@reclaim.test") ""

# Activity log
$lg = (Req $dj GET "/admin/logs?q=Wallet$stamp").Body
$all = (Req $dj GET "/admin/logs?size=100").Body
Check "M2-25 log page loads with names, not ids" ((Req $dj GET "/admin/logs").Code -eq 200 -and $all -match "Smoke Tester") ""
foreach ($act in "USER_REGISTERED", "REPORT_CREATED", "REPORT_UPDATED", "REPORT_REMOVED", "CLAIM_CREATED", "CLAIM_UPDATED", "CLAIM_CANCELLED",
                 "CLAIM_APPROVED", "CLAIM_AUTO_REJECTED", "REPORT_VERIFIED", "REPORT_UNVERIFIED", "REPORT_STATUS_CHANGED",
                 "REPORT_FLAGGED", "REPORT_UNFLAGGED", "USER_CREATED", "USER_UPDATED", "USER_SUSPENDED", "USER_REACTIVATED") {
    # match the table row, not the dropdown
    Check "M2-25 log has a $act row" ((Req $dj GET "/admin/logs?action=$act").Body -match "<code>$act</code>") ""
}
Check "M2-11 the removal reason is in the log" ((Req $dj GET "/admin/logs?action=REPORT_REMOVED").Body -match "posted by mistake") ""

# ---- Smart Match against a fake AI server ----
$aiPort = 18089
$aiLog = Join-Path $tmp "fake-ai-requests.log"
$jdkJava = if ($env:JAVA_HOME) { "$env:JAVA_HOME\bin\java.exe" } else { 'C:\Program Files\Eclipse Adoptium\jdk-21.0.12.101-hotspot\bin\java.exe' }
$gsonJar = (Get-ChildItem (Join-Path $root "web\WEB-INF\lib") -Filter "gson-*.jar" | Select-Object -First 1).FullName
$aiProc = $null
function WaitFor([scriptblock]$cond, [int]$seconds = 20) {
    $end = (Get-Date).AddSeconds($seconds)
    while ((Get-Date) -lt $end) { if (& $cond) { return $true }; Start-Sleep -Milliseconds 300 }
    [bool](& $cond)
}
function AiMode([string]$m) { Invoke-RestMethod "http://127.0.0.1:$aiPort/mode?m=$m" | Out-Null }
# config pointing at the fake server
function AiConf([int]$cap) {
    @("baseUrl=http://127.0.0.1:$aiPort/v1/", "apiKey=test", "embed.model=fake-embed-$stamp", "rank.model=fake-rank",
      "timeout.ms=3000", "call.delay.ms=50", "daily.cap=$cap", "cool.default.ms=1000") | Set-Content $aiConf
}
try {
    if (Test-Path $aiConf) { Move-Item $aiConf $aiBackup -Force }

    # no key configured
    $na = Student "smn"
    $r = FileReport $na.Jar "NoKey$stamp" $today "LOST" "no ai configured"
    $nid = ItemId $r
    $r = Req $na.Jar GET "/app/items/view?id=$nid"
    Check "F13 no AI key: filing works and the item page has no match panel and no error" `
        ($nid -gt 0 -and $r.Code -eq 200 -and $r.Body -notmatch "Possible matches" -and $r.Body -notmatch "(?i)exception|stack trace") "id=$nid code=$($r.Code)"
    Check "F13 no AI key: board search still finds the report" ((Req $na.Jar GET "/app/board?q=NoKey$stamp").Body -match "NoKey$stamp") ""

    # Smart Search tab for every role
    $tab = 'href="[^"]*/app/search"[^>]*>\s*Smart Search'
    $bd = (Req $na.Jar GET "/app/board").Body
    Check "S1 students and staff see the Smart Search tab (admins do not: R6), and the board has a describe-it box that submits to /app/search" `
        ($bd -match $tab -and $bd -match '<form[^>]*action="[^"]*/app/search"' -and (Req $sj GET "/app/board").Body -match $tab -and (Req $dj GET "/admin/accounts").Body -notmatch $tab) ""
    $r = Req $na.Jar GET ("/app/search?type=FOUND&text=" + [uri]::EscapeDataString("someone lost NoKey$stamp maybe"))
    Check "S4 no AI key: Smart Search is 200 with keyword matches (any word, best first) under a 'keyword matches' note, no error" `
        ($r.Code -eq 200 -and $r.Body -match "items/view\?id=$nid\b" -and ([regex]::Match($r.Body, 'items/view\?id=(\d+)').Groups[1].Value -eq "$nid") -and $r.Body -match "keyword matches" -and $r.Body -notmatch "(?i)exception|stack trace") `
        "code=$($r.Code) nid=$nid first=$([regex]::Match($r.Body, 'items/view\?id=(\d+)').Groups[1].Value) note=$($r.Body -match 'keyword matches') err=$([regex]::Match($r.Body, '(?i).{60}(exception|stack trace).{30}').Value)"

    # start the fake AI server
    Remove-Item $aiLog -ErrorAction SilentlyContinue
    $aiProc = Start-Process $jdkJava -ArgumentList "-cp", "`"$(Join-Path $root 'build\web\WEB-INF\classes');$gsonJar`"", "asia.uap.reclaim.smartmatch.FakeAiServer", $aiPort, "`"$aiLog`"" -PassThru -WindowStyle Hidden
    $up = WaitFor { try { (Invoke-RestMethod "http://127.0.0.1:$aiPort/stats") -match "embed=" } catch { $false } } 15
    Check "F-setup fake AI server is up on port $aiPort" $up "the server did not start (is build\web\WEB-INF\classes built?)"
    AiConf 100000

    # invalid key
    AiMode "401"
    $r = FileReport $na.Jar "BadKey$stamp" $today "LOST" "provider rejects the key"
    $bid = ItemId $r
    Start-Sleep -Seconds 2
    $r = Req $na.Jar GET "/app/items/view?id=$bid"
    Check "F13 invalid AI key: report saved, item page has no match panel and no error" `
        ($bid -gt 0 -and $r.Code -eq 200 -and $r.Body -notmatch "Possible matches" -and $r.Body -notmatch "(?i)exception|stack trace") "id=$bid code=$($r.Code)"
    AiMode "ok"

    # a LOST and a FOUND report get matched
    $sa = Student "sma" "Quentin" "Zorrow"
    $sb = Student "smb" "Imelda" "Vantage"
    $sc = Student "smc"
    $rA = FileReport $sa.Jar "Zebra$stamp calculator" $today "LOST" "silver zebra$stamp scientific calculator"
    $rB = FileReport $sb.Jar "Zebra$stamp calculator" $today "FOUND" "found zebra$stamp silver calculator near the gate"
    $idA = ItemId $rA; $idB = ItemId $rB
    $okA = WaitFor { (Req $sa.Jar GET "/app/items/view?id=$idA").Body -match "Possible matches" }
    $okB = WaitFor { (Req $sb.Jar GET "/app/items/view?id=$idB").Body -match "Possible matches" }
    $pageA = (Req $sa.Jar GET "/app/items/view?id=$idA").Body; $pageB = (Req $sb.Jar GET "/app/items/view?id=$idB").Body
    Check "F10 suggestions appear on both reports of the pair" ($okA -and $okB -and $pageA -match "items/view\?id=$idB" -and $pageB -match "items/view\?id=$idA") "A=$okA B=$okB idA=$idA idB=$idB codeA=$($rA.Code) locA=$($rA.Location) codeB=$($rB.Code)"
    $before = ([regex]::Matches($pageA, "items/view\?id=$idB")).Count
    $r1 = Req $sj POST "/staff/reports/rematch" @{ id = $idA }
    $r2 = Req $sj POST "/staff/reports/rematch" @{ id = $idA }
    Start-Sleep -Seconds 3
    $after = ([regex]::Matches((Req $sa.Jar GET "/app/items/view?id=$idA").Body, "items/view\?id=$idB")).Count
    Check "F10 re-running the match for the same pair leaves one suggestion, not two" ($r1.Code -eq 302 -and $r2.Code -eq 302 -and $before -ge 1 -and $after -eq $before) "before=$before after=$after codes=$($r1.Code),$($r2.Code)"

    # who can see suggestions
    Check "F11 owner can open their match panel (200)" ((Req $sa.Jar GET "/app/matches?itemId=$idA").Code -eq 200) ""
    Check "F11 another student gets 403 for it" ((Req $sc.Jar GET "/app/matches?itemId=$idA").Code -eq 403) ""
    Check "F11 a student cannot read the panel of the report they were matched with either (403)" ((Req $sa.Jar GET "/app/matches?itemId=$idB").Code -eq 403) ""
    Check "F11 staff can open any panel (200)" ((Req $sj GET "/app/matches?itemId=$idA").Code -eq 200) ""

    # Smart Search with the fake AI
    function Calls { $s = Invoke-RestMethod "http://127.0.0.1:$aiPort/stats"; if ($s -match 'embed=(\d+) chat=(\d+)') { [pscustomobject]@{ E = [int]$Matches[1]; C = [int]$Matches[2] } } }
    function FirstHit($body) { if ($body -match 'items/view\?id=(\d+)') { [int]$Matches[1] } else { 0 } }
    $sq = "/app/search?type=LOST&where=gate&text=" + [uri]::EscapeDataString("silver zebra$stamp calculator")
    $k0 = Calls; $s1 = Req $sc.Jar GET $sq; $k1 = Calls
    Check "S2 one search makes exactly one embedding request and no ranking request; the FOUND match is first with a % match; the LOST report is not listed" `
        ($s1.Code -eq 200 -and ($k1.E - $k0.E) -eq 1 -and ($k1.C - $k0.C) -eq 0 -and (FirstHit $s1.Body) -eq $idB -and $s1.Body -match '\d+% match' -and $s1.Body -notmatch "items/view\?id=$idA\b" -and $s1.Body -notmatch "keyword matches") `
        "embeds=$($k1.E - $k0.E) chats=$($k1.C - $k0.C) first=$(FirstHit $s1.Body) idB=$idB"
    $k2 = Calls; $s2 = Req $sc.Jar GET $sq; $k3 = Calls
    Check "S3 the same search again makes no AI request and gives the same first result" (($k3.E - $k2.E) -eq 0 -and ($k3.C - $k2.C) -eq 0 -and (FirstHit $s2.Body) -eq $idB) "embeds=$($k3.E - $k2.E) first=$(FirstHit $s2.Body)"
    $k4 = Calls
    $sw1 = Req $sc.Jar GET ("$sq&when=" + (Get-Date).AddDays(-30).ToString("yyyy-MM-dd")); $sw2 = Req $sc.Jar GET "$sq&when=$today"
    $se = Req $sc.Jar GET "/app/search?type=LOST&text="
    $sl = Req $sc.Jar GET ("/app/search?type=LOST&text=" + ("x" * 501))
    $k5 = Calls
    Check "S6 a date 30 days away hides the match and the report's own date keeps it" ($sw1.Code -eq 200 -and $sw1.Body -notmatch "items/view\?id=$idB\b" -and (FirstHit $sw2.Body) -eq $idB) ""
    Check "S6 an empty description shows the form, one over 500 characters is refused with a message, and none of these calls the AI" `
        ($se.Code -eq 200 -and $se.Body -match 'name="text"' -and $se.Body -notmatch '% match' -and $sl.Code -eq 200 -and $sl.Body -match "500 characters" -and ($k5.E - $k4.E) -eq 0 -and ($k5.C - $k4.C) -eq 0) "calls=$($k5.E - $k4.E)"
    $fileLink = if ($s1.Body -match 'href="([^"]*/app/reports/new\?[^"]*)"') { [Net.WebUtility]::HtmlDecode($Matches[1]) -replace '^.*?/app/', '/app/' } else { "" }
    $pf = if ($fileLink) { (Req $sc.Jar GET $fileLink).Body } else { "" }
    Check "S7 'File it as a report' opens the report form with the description and place filled in" `
        ($pf -match "silver zebra$stamp calculator</textarea>" -and $pf -match 'name="location"[^>]*value="gate"' -and $pf -match 'value="LOST" checked') "link=$fileLink"
    # low daily cap falls back to keywords
    AiConf 15
    $k6 = Calls
    $s5 = Req $sc.Jar GET ("/app/search?type=LOST&text=" + [uri]::EscapeDataString("zebra$stamp silver"))
    $k7 = Calls
    Check "S5 at or below search.reserve the search falls back to keyword matches and makes no AI request" `
        (($k7.E - $k6.E) -eq 0 -and ($k7.C - $k6.C) -eq 0 -and $s5.Body -match "keyword matches" -and (FirstHit $s5.Body) -eq $idB) "calls=$($k7.E - $k6.E) first=$(FirstHit $s5.Body)"
    AiConf 100000

    # nothing identifying is sent out
    $sent = (Get-Content $aiLog -Raw) + ""
    $leaks = @("Quentin", "Zorrow", "Imelda", "Vantage", $sa.Email, $sb.Email, "Smoke Tester") | Where-Object { $sent -match [regex]::Escape($_) }
    Check "F9 no user name or email appears in any outbound AI request" ($sent.Length -gt 0 -and -not $leaks) "captured $($sent.Length) bytes; leaked: $($leaks -join ', ')"

    # AI reason is shown as text
    AiMode "xss"
    Req $sj POST "/staff/reports/rematch" @{ id = $idA } | Out-Null
    $okX = WaitFor { (Req $sa.Jar GET "/app/items/view?id=$idA").Body -match "onerror=alert\(1\)" }
    $px = (Req $sa.Jar GET "/app/items/view?id=$idA").Body
    Check "F12 the reason <img src=x onerror=alert(1)> is shown escaped, not as an element" ($okX -and $px -match "&lt;img src=x onerror=alert\(1\)&gt;" -and $px -notmatch "<img src=x") "found=$okX"
    AiMode "ok"

    # 100 reports in a burst
    $bs = Student "smq"
    $slow = 0; $notSaved = 0; $sw = [Diagnostics.Stopwatch]::new()
    1..100 | ForEach-Object {
        $sw.Restart(); $r = FileReport $bs.Jar "Burst $_ $stamp" $today "FOUND" "burst number $_ token$stamp"; $sw.Stop()
        if ($sw.ElapsedMilliseconds -ge 1000) { $slow++ }
        if ($r.Code -ne 302) { $notSaved++ }
    }
    $saved = 0
    1..11 | ForEach-Object { $saved += ([regex]::Matches((Req $bs.Jar GET "/app/reports/mine?page=$_").Body, "Burst \d+ $stamp")).Count }
    Check "F7 100 reports in a burst: all saved, every submit under 1 s (saved $saved, slow $slow, refused $notSaved)" ($saved -eq 100 -and $slow -eq 0 -and $notSaved -eq 0) ""
    $st = (Req $dj GET "/admin/smartmatch").Body
    $hw = if ($st -match 'Queue high-water mark</dt>\s*<dd[^>]*>(\d+)') { [int]$Matches[1] } else { -1 }
    Check "F7 the match queue never exceeded 50 (high-water $hw)" ($hw -ge 0 -and $hw -le 50) "admin page: /admin/smartmatch missing or has no 'Queue high-water'"

    # admin status page is read-only
    $pg = (Req $dj GET "/admin/smartmatch").Body
    Check "P3 the status page has no Start or Stop button" ($pg -match "Queue high-water mark" -and $pg -notmatch "(?i)<button[^>]*>\s*(Start|Stop)") ""
    Check "P3 an admin's POST /admin/smartmatch with a valid CSRF token is 405" ((Req $dj POST "/admin/smartmatch" @{ action = "start" }).Code -eq 405) ""
    # POST without a token is refused
    Check "E-access POST /admin/smartmatch without a CSRF token is 403" ((Raw $dj POST "/admin/smartmatch" @{ action = "start" }).Code -eq 403) ""
    Check "E-access a student and a staff user get 403 on POST /admin/smartmatch" `
        ((Req $sa.Jar POST "/admin/smartmatch" @{ action = "start" }).Code -eq 403 -and (Req $sj POST "/admin/smartmatch" @{ action = "start" }).Code -eq 403) ""
} finally {
    if ($aiProc -and -not $aiProc.HasExited) { Stop-Process -Id $aiProc.Id -Force }
    Remove-Item $aiConf -ErrorAction SilentlyContinue
    if (Test-Path $aiBackup) { Move-Item $aiBackup $aiConf -Force }
}
} finally {
    # put the real config back
    if (Test-Path $aiBackup) { Remove-Item $aiConf -ErrorAction SilentlyContinue; Move-Item $aiBackup $aiConf -Force }
}

Finish

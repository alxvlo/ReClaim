# Runs the WAR on a throwaway MySQL and Tomcat with only install.sql loaded
#   pwsh scripts\gate-fresh-tomcat.ps1 [-War dist\ReClaim.war] [-Smoke] [-DbDown]
# -Smoke also runs smoke-m2.ps1, -DbDown points the pool at a closed port
param([string]$War = "", [string]$TomcatHome = "C:\Users\alxvlo\Downloads\apache-tomcat-9.0.121",
      [string]$JavaHome = "C:\Program Files\Eclipse Adoptium\jdk-21.0.12.101-hotspot",
      [string]$MysqlBin = "C:\Program Files\MySQL\MySQL Server 26.7\bin",
      [int]$Port = 18080, [int]$DbPort = 13306, [string]$Zone = "", [string]$Sql = "", [string]$DemoSql = "", [switch]$Smoke, [switch]$DbDown)

$root = (Resolve-Path (Join-Path $PSScriptRoot "..")).Path
if (-not $War) { $War = Join-Path $root "dist\ReClaim.war" }
if (-not (Test-Path $War)) { throw "No WAR at $War (run ant clean dist first)" }
$sql = if ($Sql) { $Sql } else { Join-Path $root "db\install.sql" }
if (-not (Test-Path $sql)) { throw "No db\install.sql: the instructor's setup is the WAR plus that one file" }
$tmp = [IO.Path]::GetTempPath()
$base = Join-Path $tmp "reclaim-fresh-tomcat"
$data = Join-Path $tmp "reclaim-fresh-mysql"
$url = "http://localhost:$Port/ReClaim"
$jar = Join-Path $tmp "reclaim-fresh-jar.txt"
$script:fails = 0

function Check([string]$name, [bool]$ok, [string]$detail = "") {
    if ($ok) { Write-Host "PASS  $name" -ForegroundColor Green }
    else { Write-Host "FAIL  $name  $detail" -ForegroundColor Red; $script:fails++ }
}
function Stop-Fresh {
    Get-CimInstance Win32_Process | Where-Object { $_.Name -in "java.exe", "mysqld.exe" -and $_.CommandLine -match "reclaim-fresh" } |
        ForEach-Object { Stop-Process -Id $_.ProcessId -Force }
    Start-Sleep -Seconds 2
}
function Http([string]$method, [string]$path, [hashtable]$form = @{}) {
    $body = Join-Path $tmp "reclaim-fresh-body.html"
    Remove-Item $body -ErrorAction SilentlyContinue
    $a = @("-s", "--max-time", "30", "-o", $body, "-w", "%{http_code} %{redirect_url}", "-c", $jar, "-b", $jar, "-X", $method)
    foreach ($k in $form.Keys) { $a += @("--data-urlencode", "$k=$($form[$k])") }
    $out = (& curl.exe @a "$url$path") -split " ", 2
    [pscustomobject]@{ Code = [int]$out[0]; Location = $out[1]; Body = (Get-Content $body -Raw -ErrorAction SilentlyContinue) + "" }
}
function Csrf { if ((Http GET "/login").Body -match 'name="_csrf" value="([^"]+)"') { $Matches[1] } else { "none" } }

Stop-Fresh
Remove-Item $base, $data -Recurse -Force -ErrorAction SilentlyContinue

# 1. MySQL
& (Join-Path $MysqlBin "mysqld.exe") --initialize-insecure "--datadir=$($data -replace '\\','/')" --console 2>&1 | Out-Null
Start-Process (Join-Path $MysqlBin "mysqld.exe") -WindowStyle Hidden `
    -ArgumentList "--datadir=$($data -replace '\\','/')", "--port=$DbPort", "--mysqlx=OFF", "--bind-address=127.0.0.1", "--console"
$mysql = Join-Path $MysqlBin "mysql.exe"
$ready = $false
for ($i = 0; $i -lt 60 -and -not $ready; $i++) {
    Start-Sleep -Seconds 1
    & $mysql -h 127.0.0.1 -P $DbPort -u root -e "SELECT 1" 2>$null | Out-Null
    $ready = ($LASTEXITCODE -eq 0)
}
Check "a throwaway MySQL starts on port $DbPort" $ready "no answer after 60 s (data folder $data)"
if (-not $ready) { Stop-Fresh; exit 1 }
$imp = & $mysql --commands -h 127.0.0.1 -P $DbPort -u root -e ("source " + ($sql -replace '\\', '/')) 2>&1
Check "db\install.sql imports into the empty server with no error" ($LASTEXITCODE -eq 0) ($imp -join " ")
# sample reports
$demo = if ($DemoSql) { $DemoSql } else { Join-Path $root "db\seed-demo.sql" }
$imp = & $mysql --commands -h 127.0.0.1 -P $DbPort -u root -D reclaim -e ("source " + ($demo -replace '\\', '/')) 2>&1
Check "db\seed-demo.sql (the optional 120 sample reports) imports on top with no error" ($LASTEXITCODE -eq 0) ($imp -join " ")

# 2. Tomcat
foreach ($d in "bin", "lib", "conf") { Copy-Item (Join-Path $TomcatHome $d) (Join-Path $base $d) -Recurse }
foreach ($d in "webapps", "logs", "temp", "work") { New-Item -ItemType Directory -Force (Join-Path $base $d) | Out-Null }
Get-ChildItem (Join-Path $base "lib") -Filter "mysql*" | Remove-Item
Remove-Item (Join-Path $base "conf\Catalina"), (Join-Path $base "conf\smartmatch.properties*") -Recurse -Force -ErrorAction SilentlyContinue
$ctx = Join-Path $base "conf\context.xml"
if (Test-Path "$ctx.before-reclaim") { Copy-Item "$ctx.before-reclaim" $ctx -Force }
else { Set-Content $ctx ([regex]::Replace((Get-Content $ctx -Raw), '(?s)\s*<!-- ReClaim database pool.*?/>', '')) -NoNewline }
if ((Get-Content $ctx -Raw) -match 'jdbc/reclaim') { throw "The fresh Tomcat still has a jdbc/reclaim pool in conf\context.xml" }
$srv = Join-Path $base "conf\server.xml"
Set-Content $srv ((Get-Content $srv -Raw) -replace 'port="8005"', 'port="18005"' -replace 'port="8080"', "port=`"$Port`"") -NoNewline

# 3. The WAR
$dir = Join-Path $base "webapps\ReClaim"
New-Item -ItemType Directory $dir | Out-Null
Add-Type -AssemblyName System.IO.Compression.FileSystem
[IO.Compression.ZipFile]::ExtractToDirectory($War, $dir)
$wc = Join-Path $dir "META-INF\context.xml"
if (Test-Path $wc) { Set-Content $wc ((Get-Content $wc -Raw) -replace 'localhost:3306', $(if ($DbDown) { "localhost:1" } else { "localhost:$DbPort" })) -NoNewline }

# 4. A JVM time zone that is on a different date than Manila
$manila = [DateTimeOffset]::UtcNow.ToOffset([TimeSpan]::FromHours(8))
if (-not $Zone) { $Zone = if ($manila.Hour -lt 18) { "Pacific/Honolulu" } else { "Pacific/Kiritimati" } }
$today = $manila.ToString("yyyy-MM-dd")
$tomorrow = $manila.AddDays(1).ToString("yyyy-MM-dd")
Write-Host "Fresh Tomcat on port $Port, JVM zone $Zone; it is $today $($manila.ToString('HH:mm')) in Manila" -ForegroundColor Cyan

$env:JAVA_HOME = $JavaHome; $env:CATALINA_HOME = $base; $env:CATALINA_BASE = $base; $env:CATALINA_OPTS = "-Duser.timezone=$Zone"
Start-Process (Join-Path $base "bin\catalina.bat") -ArgumentList "start" -WindowStyle Hidden
$up = $false
for ($i = 0; $i -lt 90 -and -not $up; $i++) {
    Start-Sleep -Seconds 2
    try { $up = (Http GET "/login").Code -eq 200 } catch { }
}
Check "the WAR starts on a Tomcat with no pool and no MySQL driver" $up "no 200 from $url/login after 3 minutes (see $base\logs)"

if ($up -and $DbDown) {
    Remove-Item $jar -ErrorAction SilentlyContinue
    $r = Http POST "/login" @{ email = "student@reclaim.test"; password = "password123"; _csrf = (Csrf) }
    Check "R1c with the database unreachable the visitor gets the 503 page" ($r.Code -eq 503 -and $r.Body -match "not reachable") "got $($r.Code)"
    Start-Sleep -Seconds 2
    $log = (Get-ChildItem (Join-Path $base "logs") -Filter "*.log" | Get-Content -Raw -ErrorAction SilentlyContinue) + ""
    Check "R1c and the Tomcat log names the cause (an SQLException)" ($log -match "SQLException|Communications link failure") "nothing about the database in logs\*.log"
} elseif ($up) {
    Remove-Item $jar -ErrorAction SilentlyContinue
    $r = Http POST "/login" @{ email = "student@reclaim.test"; password = "password123"; _csrf = (Csrf) }
    Check "R1a student login on the fresh Tomcat is a 302" ($r.Code -eq 302) "got $($r.Code) (503 = the pool, the driver or the database login is missing)"
    $r = Http GET "/app/board"
    Check "R1a the board is 200 and lists reports" ($r.Code -eq 200 -and $r.Body -match "Lost &amp; Found Board") "got $($r.Code)"
    if ($r.Code -eq 200) {
        $f = Http GET "/app/reports/new"
        $max = if ($f.Body -match 'id="dateLostFound"[^>]*max="([\d-]+)"') { $Matches[1] } else { "none" }
        $val = if ($f.Body -match 'id="dateLostFound"[^>]*value="([\d-]+)"') { $Matches[1] } else { "none" }
        Check "R2a the date field's max is today in Manila ($today), not in the JVM's zone ($Zone)" ($max -eq $today) "max=$max"
        Check "R2a and its default value is today in Manila" ($val -eq $today) "value=$val"
        $stamp = Get-Date -Format "HHmmss"
        $tok = if ($f.Body -match 'name="_csrf" value="([^"]+)"') { $Matches[1] } else { "none" }
        $new = @{ type = "LOST"; category = "Bags"; description = "time zone gate $stamp"; location = "Gate"; _csrf = $tok }
        $r = Http POST "/app/reports/new" ($new + @{ itemName = "GateTZ$stamp"; dateLostFound = $today })
        Check "R2b a report dated today in Manila is accepted" ($r.Code -eq 302) "got $($r.Code)"
        $r = Http POST "/app/reports/new" ($new + @{ itemName = "GateTZb$stamp"; dateLostFound = $tomorrow })
        Check "R2b a report dated tomorrow in Manila is refused as in the future" ($r.Code -eq 200 -and $r.Body -match "cannot be in the future") "got $($r.Code)"
    }
    if ($Smoke) {
        Write-Host "`nRunning smoke-m2.ps1 against the fresh Tomcat..." -ForegroundColor Cyan
        & pwsh (Join-Path $PSScriptRoot "smoke-m2.ps1") -BaseUrl $url -TomcatConf (Join-Path $base "conf")
        Check "smoke-m2.ps1 passes on the fresh Tomcat" ($LASTEXITCODE -eq 0) "exit code $LASTEXITCODE"
    }
}

Stop-Fresh
Remove-Item $jar -ErrorAction SilentlyContinue
if ($script:fails -eq 0) { Remove-Item $base, $data -Recurse -Force -ErrorAction SilentlyContinue }
Write-Host ""
if ($script:fails) { Write-Host "$script:fails check(s) failed (logs kept in $base\logs)" -ForegroundColor Red; exit 1 }
Write-Host "All checks passed" -ForegroundColor Green

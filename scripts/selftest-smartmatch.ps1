# Smart Match self-tests: F2 to F6 (GovernorSelfTest), F8 (FailureSelfTest), E1 to E4, E6, E9 and E10 (EvalSelfTest). Fake server on localhost, no key, no Tomcat, no MySQL.
# Needs a JDK (javac); JAVA_HOME is used when set, else the Adoptium 21 install on this machine.
$root = Split-Path $PSScriptRoot -Parent
$jdk = if ($env:JAVA_HOME) { $env:JAVA_HOME } else { 'C:\Program Files\Eclipse Adoptium\jdk-21.0.12.101-hotspot' }
$out = Join-Path ([IO.Path]::GetTempPath()) 'reclaim-smartmatch-selftest'
if (Test-Path $out) { Remove-Item $out -Recurse -Force }
New-Item -ItemType Directory $out | Out-Null
$gson = Get-ChildItem (Join-Path $root 'web\WEB-INF\lib') -Filter 'gson-*.jar' | Select-Object -First 1
$src = Get-ChildItem (Join-Path $root 'src\java\asia\uap\reclaim\smartmatch') -Filter '*.java' | ForEach-Object FullName
& "$jdk\bin\javac.exe" -encoding UTF-8 -cp $gson.FullName -d $out $src
if ($LASTEXITCODE -ne 0) { Write-Host 'COMPILE FAILED'; exit 2 }
$bad = 0
foreach ($t in 'GovernorSelfTest', 'FailureSelfTest', 'EvalSelfTest') {
    Write-Host "== $t"
    & "$jdk\bin\java.exe" -cp "$out;$($gson.FullName)" "asia.uap.reclaim.smartmatch.$t"
    if ($LASTEXITCODE -ne 0) { $bad++ }
}
exit $bad

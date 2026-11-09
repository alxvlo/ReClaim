# One-time Tomcat setup for ReClaim's database. Run it yourself so the password never leaves your machine:
#   pwsh scripts\configure-tomcat.ps1 [-TomcatHome C:\Users\alxvlo\Downloads\apache-tomcat-9.0.121]
# It (1) puts the MySQL JDBC driver in <tomcat>\lib (the pool is created by Tomcat, not by the app), and
# (2) adds the jdbc/reclaim pool to <tomcat>\conf\context.xml, asking for the reclaim_app password with a hidden prompt.
# The password therefore lives only in Tomcat's conf, never in the repo or in the WAR. Re-running replaces the pool entry.
param([string]$TomcatHome = "C:\Users\alxvlo\Downloads\apache-tomcat-9.0.121")

$ErrorActionPreference = "Stop"
if (-not (Test-Path "$TomcatHome\conf\context.xml")) { throw "No Tomcat at $TomcatHome" }

# 1. Driver
if (-not (Get-ChildItem "$TomcatHome\lib" -Filter "mysql-connector-j-*.jar")) {
    foreach ($v in "9.4.0", "9.3.0", "9.2.0") {
        $jar = "mysql-connector-j-$v.jar"
        try {
            Invoke-WebRequest "https://repo1.maven.org/maven2/com/mysql/mysql-connector-j/$v/$jar" -OutFile "$TomcatHome\lib\$jar"
            Write-Host "Installed $jar"
            break
        } catch { Remove-Item "$TomcatHome\lib\$jar" -ErrorAction SilentlyContinue }
    }
    if (-not (Get-ChildItem "$TomcatHome\lib" -Filter "mysql-connector-j-*.jar")) { throw "Could not download the MySQL driver" }
} else { Write-Host "MySQL driver already present" }

# 2. Pool
$secure = Read-Host "Password for MySQL user reclaim_app" -AsSecureString
$plain = [Runtime.InteropServices.Marshal]::PtrToStringBSTR([Runtime.InteropServices.Marshal]::SecureStringToBSTR($secure))
$pw = [Security.SecurityElement]::Escape($plain)
$resource = @"
    <!-- ReClaim database pool (scripts/configure-tomcat.ps1) -->
    <Resource name="jdbc/reclaim" auth="Container" type="javax.sql.DataSource"
              driverClassName="com.mysql.cj.jdbc.Driver"
              url="jdbc:mysql://localhost:3306/reclaim?useSSL=false&amp;allowPublicKeyRetrieval=true&amp;characterEncoding=UTF-8"
              username="reclaim_app" password="$pw"
              maxTotal="20" maxIdle="5" maxWaitMillis="10000" validationQuery="SELECT 1" testOnBorrow="true"/>
"@
$file = "$TomcatHome\conf\context.xml"
if (-not (Test-Path "$file.before-reclaim")) { Copy-Item $file "$file.before-reclaim" }
$xml = Get-Content $file -Raw
$xml = [regex]::Replace($xml, '(?s)\s*<!-- ReClaim database pool.*?/>', '')
$xml = $xml -replace '</Context>', "$resource</Context>"
Set-Content $file $xml -NoNewline
Write-Host "Pool added to $file (original saved as context.xml.before-reclaim). Restart Tomcat."

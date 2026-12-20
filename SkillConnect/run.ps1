$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $MyInvocation.MyCommand.Path
Set-Location $root
$jar = Get-ChildItem "$root\\lib" -Filter "mysql-connector-j*.jar" | Select-Object -First 1
if (-not $jar) { Write-Host "Add MySQL Connector/J JAR to lib folder." -ForegroundColor Yellow; exit 1 }
New-Item -ItemType Directory -Force "$root\\out" | Out-Null
$sources = Get-ChildItem "$root\\src\\main\\java" -Recurse -Filter "*.java" | ForEach-Object FullName
javac -encoding UTF-8 -cp $jar.FullName -d "$root\\out" $sources
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
java -cp "$root\\out;$($jar.FullName)" com.skillconnect.Main

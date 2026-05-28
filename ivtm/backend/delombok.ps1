$ErrorActionPreference = "Stop"
$backendRoot = $PSScriptRoot
Set-Location $backendRoot

$lombokUrl = "https://projectlombok.org/downloads/lombok.jar"
$lombokJar = "lombok.jar"

Write-Host "Downloading official lombok.jar..."
[Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12
Invoke-WebRequest -Uri $lombokUrl -OutFile $lombokJar -UseBasicParsing

Write-Host "Running Delombok on src\main\java..."
# Find java executable
$javaHomeLine = (cmd /c "java -XshowSettings:properties -version 2>&1" | Select-String "java\.home\s*=\s*(.+)" | Select-Object -First 1).Line
if (-not $javaHomeLine) { Write-Error "Java not found on PATH." }
$env:JAVA_HOME = ($javaHomeLine -replace ".*=\s*", "").Trim()
$javaExe = Join-Path $env:JAVA_HOME "bin\java.exe"

& $javaExe -jar $lombokJar delombok src\main\java -d src\main\java-delomboked

if (Test-Path "src\main\java-delomboked") {
    Write-Host "Swapping old code with fully expanded standard Java code..."
    Remove-Item -Recurse -Force src\main\java
    Rename-Item src\main\java-delomboked java
    Write-Host "Delombok complete! All annotations have been replaced with standard Java code."
} else {
    Write-Error "Delombok failed to generate the directory."
}

if (Test-Path $lombokJar) {
    Remove-Item -Force $lombokJar
}

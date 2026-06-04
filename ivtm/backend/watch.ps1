#Requires -Version 5.1
<#
.SYNOPSIS
    IVTMS Development Auto-Restart Script
.DESCRIPTION
    Monitors the 'src' directory for changes. When a file is modified, it cleanly 
    terminates the running Spring Boot instance on port 8081 and restarts it.
#>

$ErrorActionPreference = "Stop"
$backendRoot = $PSScriptRoot
$srcFolder = Join-Path $backendRoot "src"

Write-Host "=========================================================" -ForegroundColor Cyan
Write-Host " IVTMS Auto-Restart Watcher Started" -ForegroundColor Cyan
Write-Host "=========================================================" -ForegroundColor Cyan
Write-Host "Watching for changes in: $srcFolder" -ForegroundColor DarkGray

if (-not (Test-Path $srcFolder)) {
    Write-Error "Source folder not found: $srcFolder"
}

# Initial state
$lastMod = (Get-ChildItem -Path $srcFolder -Recurse -File | Measure-Object -Property LastWriteTime -Maximum).Maximum
$global:serverProcess = $null

function Kill-Port-8081 {
    $conns = Get-NetTCPConnection -LocalPort 8081 -ErrorAction SilentlyContinue
    foreach ($conn in $conns) {
        if ($conn.OwningProcess -gt 0 -and $conn.State -eq "Listen") {
            Write-Host "Killing Java process $($conn.OwningProcess) on port 8081 to prevent conflicts..." -ForegroundColor Yellow
            Stop-Process -Id $conn.OwningProcess -Force -ErrorAction SilentlyContinue
        }
    }
}

function Start-Server {
    Kill-Port-8081
    Write-Host "Starting server..." -ForegroundColor Green
    
    # Run in the same console so output is visible, but as a spawned process so we can kill it
    $global:serverProcess = Start-Process -FilePath "powershell.exe" -ArgumentList "-NoProfile -ExecutionPolicy Bypass -Command `"& '$backendRoot\run.ps1'`"" -NoNewWindow -PassThru
}

# Trap Ctrl+C to clean up child processes
[console]::TreatControlCAsInput = $false
# Register event instead of modifying static event handlers to be safe in all PS hosts
Register-EngineEvent -SourceIdentifier ([System.Management.Automation.PsEngineEvent]::Exiting) -Action {
    if ($global:serverProcess -and -not $global:serverProcess.HasExited) {
        Stop-Process -Id $global:serverProcess.Id -Force -ErrorAction SilentlyContinue
    }
    Kill-Port-8081
} | Out-Null

Start-Server

try {
    while ($true) {
        Start-Sleep -Seconds 2
        $currentMod = (Get-ChildItem -Path $srcFolder -Recurse -File | Measure-Object -Property LastWriteTime -Maximum).Maximum
        
        if ($currentMod -gt $lastMod) {
            Write-Host "`n=========================================================" -ForegroundColor Cyan
            Write-Host "[!] File change detected! Restarting server..." -ForegroundColor Cyan
            Write-Host "=========================================================" -ForegroundColor Cyan
            $lastMod = $currentMod
            
            # Terminate wrapper powershell
            if ($global:serverProcess -and -not $global:serverProcess.HasExited) {
                Stop-Process -Id $global:serverProcess.Id -Force -ErrorAction SilentlyContinue
            }
            # Terminate actual java server
            Kill-Port-8081
            
            # Restart
            Start-Server
        }
    }
}
finally {
    if ($global:serverProcess -and -not $global:serverProcess.HasExited) {
        Stop-Process -Id $global:serverProcess.Id -Force -ErrorAction SilentlyContinue
    }
    Kill-Port-8081
}

<#
========================================================================
ANTIGRAVITY SKILL CHEAT CODES
========================================================================
Drop these keywords into your prompts to instantly trigger sub-agents:

[ Backend & Architecture ]
* backend-architect  : Design scalable APIs or microservices.
* database-design    : Schema creation and indexing strategies.
* security_audit     : Rigorously scan codebase for OWASP vulnerabilities.
* optimize_codebase  : Refactor monolithic files (>2k lines) into modular components.
* scaffold_tests     : Generates Happy Path, Edge Case, and Error unit tests.

[ Frontend & UI/UX ]
* ui_ux_pro_max      : High-end design intelligence for layouts and visual harmony.
* frontend-design    : Generate code with modern, premium aesthetics.
* ui-a11y            : Strict Web Content Accessibility Guidelines (WCAG) audit.
* page-cro           : Conversion Rate Optimization (CRO) analysis for a page layout.

[ DevOps & Workflow ]
* git-pr-review      : Generate structured PR descriptions from commit history.
* docker-expert      : Optimized Dockerfiles or docker-compose.yml setups.
* debug_issue        : Scientific debugging protocol (find root cause before fixing).

[ Multi-Agent & Orchestration ]
* subagent-orchestrator : Spin up parallel agents to work on multiple files simultaneously.
* deep-research      : Autonomous mode to search, read, and synthesize a report.
========================================================================
#>
# Changed target directory to the global Antigravity 2.0 location: ~/.agents/skills
$targetDir = Join-Path $env:USERPROFILE ".agents\skills"

if (!(Test-Path $targetDir)) {
    New-Item -ItemType Directory -Force -Path $targetDir
    Write-Host "Created global directory: $targetDir"
}

$tempDir = Join-Path $env:TEMP "awesome-skills-temp-$(Get-Random)"

Write-Host "Cloning the krishnakanthb13/antigravity_global_skills repository..."
git clone https://github.com/krishnakanthb13/antigravity_global_skills.git $tempDir

Write-Host "Copying skills into $targetDir..."

# Find all directories in the cloned repository
$subDirs = Get-ChildItem -Path $tempDir -Directory

foreach ($dir in $subDirs) {
    # Check if this folder contains a SKILL.md file
    $skillMdPath = Join-Path $dir.FullName "SKILL.md"
    if (Test-Path $skillMdPath) {
        # Copy the entire folder into ~/.agents/skills/
        Copy-Item -Path $dir.FullName -Destination $targetDir -Recurse -Force
        Write-Host "Copied skill: $($dir.Name)"
    }
}

Write-Host "Cleaning up temporary files..."
Remove-Item -Recurse -Force $tempDir

Write-Host "Successfully downloaded and copied all skills to the global Antigravity 2.0 directory!"

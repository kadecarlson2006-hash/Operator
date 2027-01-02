<#
.SYNOPSIS
  Starts Operator on this computer. Leave the window open while you use the glasses.

.DESCRIPTION
  Checks the settings, starts the database when Docker is running, prints the address the phone
  should use, and then runs the backend in this window. Ctrl+C stops it.

  Without Docker, memories are kept in .operator-memory.json beside .env.

.EXAMPLE
  .\start-operator.ps1
  .\start-operator.ps1 -CheckOnly
#>
# ASCII ONLY - Windows PowerShell 5.1 reads a .ps1 without a BOM as ANSI.
[CmdletBinding()]
param(
    # Look, and say what would happen, without starting anything.
    [switch]$CheckOnly
)

$ErrorActionPreference = "Stop"
Set-Location $PSScriptRoot
function Ok   ($m) { Write-Host "  [ ok ] $m" -ForegroundColor Green }
function Warn ($m) { Write-Host "  [warn] $m" -ForegroundColor Yellow }
function Bad  ($m) { Write-Host "  [FAIL] $m" -ForegroundColor Red }

# --- Settings. Only whether each is set is ever shown. ---
if (-not (Test-Path ".env")) {
    Bad "There is no .env here. Copy .env.example to .env and fill it in."
    exit 1
}
$settings = @{}
foreach ($line in Get-Content ".env") {
    if ($line -match '^\s*([A-Z0-9_]+)\s*=\s*(.*?)\s*$') { $settings[$Matches[1]] = $Matches[2] }
}
$missing = @("OPENROUTER_API_KEY", "ELEVENLABS_API_KEY", "TRANSCRIPTION_API_KEY") | Where-Object { -not $settings[$_] }
if ($missing) {
    Bad ("Not set in .env: " + ($missing -join ", "))
    exit 1
}
Ok "The keys are set"
$port = 8080
if ($settings["OPERATOR_BACKEND_PORT"]) { $port = [int]$settings["OPERATOR_BACKEND_PORT"] }

# --- Already running? ---
$inUse = $false
$probe = New-Object System.Net.Sockets.TcpClient
try { $probe.Connect("127.0.0.1", $port); $inUse = $true } catch { } finally { $probe.Dispose() }
if ($inUse) {
    Bad "Something is already using port $port. If that is Operator in another window, it is already running."
    exit 1
}

# --- Database, when there is one ---
$docker = Get-Command docker -ErrorAction SilentlyContinue
$dockerUp = $false
if ($docker) {
    # Windows PowerShell turns anything a program prints as an error into a failure of its own.
    $ErrorActionPreference = "Continue"
    docker info *> $null
    $dockerUp = ($LASTEXITCODE -eq 0)
    if ($dockerUp -and $settings["DATABASE_URL"] -and -not $CheckOnly) {
        docker compose -f backend/docker-compose.yml up -d --wait *> $null
        if ($LASTEXITCODE -ne 0) { Warn "The database did not start." }
    }
    $ErrorActionPreference = "Stop"
}
if ($dockerUp -and $settings["DATABASE_URL"]) { Ok "Memories are kept in the database" }
else { Ok "Memories are kept in .operator-memory.json (no database running)" }

# --- What speech is counted at ---
$speech = $settings["OPERATOR_SPEECH_USD_PER_1000_CHARACTERS"]
if ($speech) { Ok "Speech is counted at `$$speech per 1,000 characters (your figure in .env)" }
else { Ok "Speech is counted at `$0.10 per 1,000 characters: a guess. Set OPERATOR_SPEECH_USD_PER_1000_CHARACTERS for your own." }

# --- Where the phone should look ---
if (-not (Test-Path ".operator-token")) {
    Warn "First start. When this is running, build and install the app from this folder to pair the phone."
}
$addresses = [System.Net.NetworkInformation.NetworkInterface]::GetAllNetworkInterfaces() |
    Where-Object { $_.OperationalStatus -eq "Up" -and $_.NetworkInterfaceType -ne "Loopback" -and $_.GetIPProperties().GatewayAddresses.Count -gt 0 } |
    ForEach-Object { $_.GetIPProperties().UnicastAddresses } |
    Where-Object { $_.Address.AddressFamily -eq "InterNetwork" } |
    ForEach-Object { $_.Address.ToString() }
if ($addresses) {
    foreach ($a in $addresses) { Ok "Address for the phone: http://${a}:$port" }
    Write-Host "         The app finds this by itself. Type it in only if it cannot."
} else {
    Warn "This computer does not seem to be on a network."
}

# --- Away from home (docs/AWAY_FROM_HOME.md). Only looked at; nothing is changed here. ---
$tailscale = Get-Command tailscale -ErrorAction SilentlyContinue | Select-Object -First 1 -ExpandProperty Source
if (-not $tailscale -and $env:ProgramFiles) {
    $usual = Join-Path $env:ProgramFiles "Tailscale\tailscale.exe"
    if (Test-Path $usual) { $tailscale = $usual }
}
if (-not $tailscale) {
    Write-Host "         This works on your home Wi-Fi. To use Operator elsewhere, see docs\AWAY_FROM_HOME.md."
} else {
    $ErrorActionPreference = "Continue"
    $tail = $null
    try { $tail = (& $tailscale status --json 2>$null | Out-String) | ConvertFrom-Json } catch { }
    $shared = (& $tailscale serve status 2>$null | Out-String)
    $ErrorActionPreference = "Stop"
    if (-not $tail -or $tail.BackendState -ne "Running") {
        Warn "Tailscale is not connected on this computer. Open it and sign in, or Operator works at home only."
    } else {
        $name = "$($tail.Self.DNSName)".TrimEnd(".")
        if ($shared -match "Funnel on") {
            Bad "Tailscale Funnel is on, which opens a door to the whole internet. Turn it off: tailscale funnel reset"
        } elseif (-not $tail.CertDomains) {
            Warn "HTTPS is not switched on in Tailscale yet. See step 3 in docs\AWAY_FROM_HOME.md."
        } elseif ($shared -match ":$port\b") {
            Ok "Away from home: https://$name"
            Write-Host "         Type that once in Operator on the phone: Settings, Connection."
        } else {
            Warn "Operator is not shared through Tailscale yet. Run this once: tailscale serve --bg $port"
        }
        if ($tail.Self.KeyExpiry) {
            Warn "This computer's Tailscale sign-in will run out, and Operator with it. Step 2 in docs\AWAY_FROM_HOME.md stops that."
        }
    }
}
Write-Host "         If Windows asks whether to allow Java on private networks, choose Allow."

if ($CheckOnly) { exit 0 }

Write-Host ""
Write-Host "Starting. Leave this window open; Ctrl+C stops Operator." -ForegroundColor Cyan
if ($env:OS -eq "Windows_NT") { .\gradlew.bat -q --console=plain :backend:run "-Poperator.skipAndroid=true" }
else { ./gradlew -q --console=plain :backend:run "-Poperator.skipAndroid=true" }

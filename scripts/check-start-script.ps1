# Runs start-operator.ps1 -CheckOnly against a stand-in for Tailscale. For CI, on a machine that can run sh.
# What the stand-in prints is how Tailscale is documented to answer, and not a recording of it.
# ASCII ONLY - Windows PowerShell 5.1 reads a .ps1 without a BOM as ANSI.
$ErrorActionPreference = "Stop"
$root = Split-Path $PSScriptRoot -Parent
$work = Join-Path ([System.IO.Path]::GetTempPath()) "operator-start-check"
if (Test-Path $work) { Remove-Item -Recurse -Force $work }
New-Item -ItemType Directory "$work/bin" | Out-Null
Copy-Item "$root/start-operator.ps1" $work
Set-Content "$work/.env" "OPENROUTER_API_KEY=x`nELEVENLABS_API_KEY=x`nTRANSCRIPTION_API_KEY=x`nOPERATOR_BACKEND_PORT=18080"
$path = $env:PATH

function Check($what, $json, $serve, $wanted, $unwanted) {
    if ($null -ne $json) {
        Set-Content "$work/bin/status.json" $json
        Set-Content "$work/bin/serve.txt" $serve
        Set-Content "$work/bin/tailscale" "#!/bin/sh`nif [ `"`$1`" = serve ]; then cat '$work/bin/serve.txt'; else cat '$work/bin/status.json'; fi"
        chmod +x "$work/bin/tailscale"
        $env:PATH = "$work/bin:$path"
    }
    $said = (pwsh -NoProfile -File "$work/start-operator.ps1" -CheckOnly *>&1 | Out-String)
    $code = $LASTEXITCODE
    $env:PATH = $path
    if ($code -ne 0) { throw "${what}: exit $code`n$said" }
    foreach ($w in $wanted) { if (-not $said.Contains($w)) { throw "${what}: '$w' is missing from`n$said" } }
    foreach ($u in $unwanted) { if ($said.Contains($u)) { throw "${what}: '$u' should not be in`n$said" } }
    Write-Host "ok: $what"
}

$share = "https://desk.tail1234.ts.net (tailnet only)`n|-- / proxy http://127.0.0.1:18080"
$self = '"DNSName":"desk.tail1234.ts.net."'
Check "not installed" $null $null @("home Wi-Fi") @("Tailscale is not connected")
Check "signed out" '{"BackendState":"NeedsLogin"}' "" @("Tailscale is not connected") @("Away from home: ")
Check "all well" "{`"BackendState`":`"Running`",`"CertDomains`":[`"desk.tail1234.ts.net`"],`"Self`":{$self}}" $share @("Away from home: https://desk.tail1234.ts.net") @("run out", "Funnel", "[warn] HTTPS", "not shared")
Check "key expiry on" "{`"BackendState`":`"Running`",`"CertDomains`":[`"desk.tail1234.ts.net`"],`"Self`":{$self,`"KeyExpiry`":`"2027-06-01T00:00:00Z`"}}" $share @("will run out", "Away from home: ") @()
Check "nothing shared" "{`"BackendState`":`"Running`",`"CertDomains`":[`"desk.tail1234.ts.net`"],`"Self`":{$self}}" "No serve config" @("tailscale serve --bg 18080") @("Away from home: ")
Check "no HTTPS" "{`"BackendState`":`"Running`",`"CertDomains`":null,`"Self`":{$self}}" "No serve config" @("HTTPS is not switched on") @("Away from home: ")
Check "open to everybody" "{`"BackendState`":`"Running`",`"CertDomains`":[`"desk.tail1234.ts.net`"],`"Self`":{$self}}" ($share -replace "tailnet only", "Funnel on") @("Funnel is on") @("Away from home: ")
Check "nonsense" "oops" "" @("Tailscale is not connected") @()

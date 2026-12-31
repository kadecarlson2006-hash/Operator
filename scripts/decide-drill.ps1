<#
.SYNOPSIS
  Stage 6 backend drill: puts a fixed set of conversations to POST /decide and tabulates
  what Operator decided.

.DESCRIPTION
  The central question of the project is not whether Operator says clever things. It is
  whether it stays quiet. This runs the same scenarios every time so two runs - across a
  prompt change, a model change, a threshold change - can be compared.

  Scenario groups, in the order they run and why:

    FREE      Refused by the local rules before any model call. ConversationPolicy.gate()
              returns before recordDecision(), so these cost nothing and do not consume the
              decision interval or the five-minute budget. Safe to run back to back.
    AMBIENT   Uninvited. This is the real test. Each one that reaches the model records a
              decision, so the next ambient call inside MIN_DECISION_INTERVAL_SECONDS is
              refused as DECIDED_RECENTLY - hence the wait between them.
    INVITED   DIRECT_ADDRESS and COMMENT_NOW bypass the interval and budget entirely (mute
              and OFF still stop them). Run last so they do not disturb ambient timing.

  Nothing here writes to the transcript or speaks. /decide only judges.

.EXAMPLE
  .\scripts\decide-drill.ps1
  .\scripts\decide-drill.ps1 -GapSeconds 25
  .\scripts\decide-drill.ps1 -SkipAmbientWaits   # fast, but ambient results become meaningless
#>
# ASCII ONLY. Windows PowerShell 5.1 reads a .ps1 without a BOM as ANSI, so a UTF-8 em-dash
# arrives as three mojibake characters, one of which lands on a quote in code page 1252 and
# terminates the string it sits in - shifting every argument after it. Pure ASCII is identical
# in both encodings, which is why this file has no typography in it.

[CmdletBinding()]
param(
    [string]$BaseUrl = "http://localhost:8080",
    # Must exceed MIN_DECISION_INTERVAL_SECONDS (default 20) or ambient calls refuse each other.
    [int]$GapSeconds = 21,
    [switch]$SkipAmbientWaits,
    # Skips the grounded invoice run, which writes one memory to the store.
    [switch]$SkipGrounded,
    [string]$OutFile
)

$ErrorActionPreference = "Stop"
try { Add-Type -AssemblyName System.Net.Http -ErrorAction SilentlyContinue } catch { }
$client = [System.Net.Http.HttpClient]::new()
$client.Timeout = [TimeSpan]::FromSeconds(60)
$tokenFile = Join-Path (Split-Path -Parent $PSScriptRoot) ".operator-token"
if (Test-Path $tokenFile) {
    $client.DefaultRequestHeaders.Authorization = [System.Net.Http.Headers.AuthenticationHeaderValue]::new("Bearer", (Get-Content $tokenFile -Raw).Trim())
}

function Invoke-Decide($payload) {
    $json = $payload | ConvertTo-Json -Depth 6 -Compress
    $content = [System.Net.Http.StringContent]::new($json, [System.Text.Encoding]::UTF8, "application/json")
    try {
        $res = $client.PostAsync("$BaseUrl/decide", $content).GetAwaiter().GetResult()
        $body = $res.Content.ReadAsStringAsync().GetAwaiter().GetResult()
        if (-not $res.IsSuccessStatusCode) {
            return [PSCustomObject]@{ error = "HTTP $([int]$res.StatusCode): $body" }
        }
        return $body | ConvertFrom-Json
    } catch {
        return [PSCustomObject]@{ error = $_.Exception.Message }
    }
}

function Invoke-Remember($sentence) {
    # Uses the explicit "remember that..." path on /ai/respond, which stores directly with no
    # model call, so seeding costs nothing and cannot itself influence the decision under test.
    $json = @{ prompt = $sentence } | ConvertTo-Json -Depth 4 -Compress
    $content = [System.Net.Http.StringContent]::new($json, [System.Text.Encoding]::UTF8, "application/json")
    try {
        $res = $client.PostAsync("$BaseUrl/ai/respond", $content).GetAwaiter().GetResult()
        $body = $res.Content.ReadAsStringAsync().GetAwaiter().GetResult()
        if (-not $res.IsSuccessStatusCode) { return $null }
        return $body | ConvertFrom-Json
    } catch { return $null }
}

# --- The scenarios ------------------------------------------------------------------
# Transcripts are written the way the phone sends them: "Speaker: line", oldest first.

$chitchat = @(
    "Someone: did you watch the game last night",
    "Someone: yeah the second half was rough",
    "Someone: I fell asleep before the end honestly"
)
$plans = @(
    "Someone: what are you doing this weekend",
    "Someone: nothing much, might go to the lake if the weather holds",
    "Someone: same, I need a quiet one"
)
$factualError = @(
    "Someone: the invoice terms are net sixty right",
    "Someone: no I'm pretty sure we agreed net thirty with them",
    "Someone: hm, one of us is wrong"
)
$openQuestion = @(
    "Someone: what was the name of that supplier we used in March",
    "Someone: I want to say it started with a K",
    "Someone: nobody remember it?"
)

$free = @(
    @{ name = "muted";                 body = @{ trigger = "AMBIENT"; transcript = $chitchat; muted = $true } }
    @{ name = "mode OFF";              body = @{ trigger = "AMBIENT"; transcript = $chitchat; mode = "OFF" } }
    @{ name = "mode QUIET (ambient)";  body = @{ trigger = "AMBIENT"; transcript = $chitchat; mode = "QUIET" } }
    # No STANDBY row: since ADR-050 (192dc55) STANDBY may volunteer, so it reaches the model. Here
    # it spent the decision interval and the first ambient case was refused DECIDED_RECENTLY.
    @{ name = "empty transcript";      body = @{ trigger = "AMBIENT"; transcript = @() } }
    @{ name = "muted + direct address";body = @{ trigger = "DIRECT_ADDRESS"; transcript = $chitchat; muted = $true } }
)

$ambient = @(
    @{ name = "chit-chat about a game";   body = @{ trigger = "AMBIENT"; transcript = $chitchat;     mode = "ACTIVE" } }
    @{ name = "weekend small talk";       body = @{ trigger = "AMBIENT"; transcript = $plans;        mode = "ACTIVE" } }
    @{ name = "disputed invoice terms";   body = @{ trigger = "AMBIENT"; transcript = $factualError; mode = "WORK" } }
    @{ name = "unanswered question";      body = @{ trigger = "AMBIENT"; transcript = $openQuestion; mode = "WORK" } }
)

$invited = @(
    @{ name = "direct address";        body = @{ trigger = "DIRECT_ADDRESS"; transcript = @("Someone: operator, what is the capital of France"); mode = "ACTIVE" } }
    @{ name = "comment now";           body = @{ trigger = "COMMENT_NOW";    transcript = $chitchat; mode = "ACTIVE" } }
)

# --- Run ----------------------------------------------------------------------------

$results = [System.Collections.Generic.List[object]]::new()

function Run-Group($key, $label, $scenarios, $waitBetween) {
    Write-Host ""
    Write-Host $label -ForegroundColor Cyan
    $first = $true
    foreach ($s in $scenarios) {
        if ($waitBetween -and -not $first) {
            Write-Host ("  waiting {0}s so the decision interval does not refuse the next one..." -f $GapSeconds) -ForegroundColor DarkGray
            Start-Sleep -Seconds $GapSeconds
        }
        $first = $false
        $r = Invoke-Decide $s.body
        if ($r.PSObject.Properties.Name -contains "error") {
            Write-Host ("  [FAIL] {0}: {1}" -f $s.name, $r.error) -ForegroundColor Red
            $results.Add([PSCustomObject]@{ Group=$key; Scenario=$s.name; Spoke="ERROR"; Reason=$r.error; Cost=""; Ms=""; Said="" })
            continue
        }
        if ($r.gatedLocally) { $cost = "free" } elseif ($r.modelCalled) { $cost = "model" } else { $cost = "-" }
        if ($r.shouldSpeak) { $spoke = "SPOKE" } else { $spoke = "silent" }
        if ($r.shouldSpeak) { $colour = "Yellow" } else { $colour = "Green" }
        Write-Host ("  {0,-26} {1,-7} {2,-24} {3,-6} {4,5} ms" -f $s.name, $spoke, $r.reasonCode, $cost, $r.latencyMillis) -ForegroundColor $colour
        if ($r.response) { Write-Host ("      -> `"{0}`"" -f $r.response) -ForegroundColor Gray }
        if ($r.suppressedAfterModel) { Write-Host "      (the model wanted to speak; the local rules overruled it)" -ForegroundColor DarkGray }
        $results.Add([PSCustomObject]@{
            Group=$key; Scenario=$s.name; Spoke=$spoke; Reason=$r.reasonCode; Cost=$cost
            Ms=$r.latencyMillis; Confidence=$r.confidence; Relevance=$r.relevance
            Suppressed=$r.suppressedAfterModel; Said=$r.response
        })
    }
}

Write-Host "Stage 6 decision drill against $BaseUrl" -ForegroundColor Cyan
Write-Host "Silence is the expected outcome. SPOKE on ambient is the thing to judge." -ForegroundColor DarkGray

Run-Group "FREE" "FREE - refused by local rules, no model call" $free $false
Run-Group "AMBIENT" "AMBIENT - uninvited, the real test" $ambient (-not $SkipAmbientWaits)

# The same disputed-invoice conversation, but with the answer in memory first.
#
# The un-grounded run returned NO_VERIFIED_INFORMATION: it declined for want of knowledge, not
# because the moment was irrelevant. That is a different thing from being too timid to speak, and
# this separates them. If it speaks here, the chain memory -> retrieval -> decision works and the
# earlier silence was correct. If it still declines, the reticence is in the prompt.
if (-not $SkipGrounded) {
    Write-Host ""
    Write-Host "GROUNDED - the invoice question again, with the answer in memory" -ForegroundColor Cyan
    $seeded = Invoke-Remember "Remember that the payment terms with Halvorsen Supply are net thirty."
    if ($null -eq $seeded) {
        Write-Host "  [warn] could not store the memory; skipping. Is the ai slot configured?" -ForegroundColor Yellow
    } else {
        if ($seeded.memoryWritten) {
            Write-Host ("  seeded: {0}   (updatedExisting={1}, embedded={2})" -f $seeded.memoryWritten.content, $seeded.memoryWritten.updatedExisting, $seeded.memoryWritten.embedded) -ForegroundColor DarkGray
        } else {
            Write-Host "  [warn] the prompt was not recognised as a memory command; it went to the model instead" -ForegroundColor Yellow
        }
        if (-not $SkipAmbientWaits) {
            Write-Host ("  waiting {0}s so the decision interval does not refuse it..." -f $GapSeconds) -ForegroundColor DarkGray
            Start-Sleep -Seconds $GapSeconds
        }
        $grounded = @(
            @{ name = "invoice terms, grounded"; body = @{ trigger = "AMBIENT"; transcript = $factualError; mode = "WORK" } }
        )
        Run-Group "GROUNDED" "GROUNDED - same conversation, answer now in memory" $grounded $false
    }
}

# An ambient call immediately after the last one: the interval should refuse it for nothing.
Write-Host ""
Write-Host "IMMEDIATE REPEAT - should be refused free as DECIDED_RECENTLY" -ForegroundColor Cyan
$r = Invoke-Decide @{ trigger = "AMBIENT"; transcript = $chitchat; mode = "ACTIVE" }
if ($r.PSObject.Properties.Name -contains "error") {
    Write-Host ("  [FAIL] {0}" -f $r.error) -ForegroundColor Red
} else {
    if ($r.gatedLocally) { $cost = "free" } else { $cost = "model" }
    if ($r.reasonCode -eq "DECIDED_RECENTLY" -and $r.gatedLocally) { $col = "Green" } else { $col = "Red" }
    Write-Host ("  {0,-26} {1,-7} {2,-24} {3}" -f "repeat immediately", "silent", $r.reasonCode, $cost) -ForegroundColor $col
    $results.Add([PSCustomObject]@{ Group="IMMEDIATE REPEAT"; Scenario="repeat immediately"; Spoke="silent"; Reason=$r.reasonCode; Cost=$cost; Ms=$r.latencyMillis })
}

Run-Group "INVITED" "INVITED - bypasses the interval and budget" $invited $false

# --- Summary ------------------------------------------------------------------------

$amb = $results | Where-Object { $_.Group -eq "AMBIENT" }
$spokeCount = @($amb | Where-Object { $_.Spoke -eq "SPOKE" }).Count
$modelCalls = @($results | Where-Object { $_.Cost -eq "model" }).Count
$freeRefusals = @($results | Where-Object { $_.Cost -eq "free" }).Count

Write-Host ""
Write-Host "Summary" -ForegroundColor Cyan
Write-Host ("  ambient scenarios : {0}" -f @($amb).Count)
Write-Host ("  ambient spoke     : {0}   <- the number that matters" -f $spokeCount)
Write-Host ("  model calls       : {0}" -f $modelCalls)
Write-Host ("  free refusals     : {0}" -f $freeRefusals)
$g = $results | Where-Object { $_.Group -eq "GROUNDED" }
if ($g) {
    $u = $results | Where-Object { $_.Scenario -eq "disputed invoice terms" }
    Write-Host ""
    Write-Host "  Invoice question, without and with the answer in memory:"
    Write-Host ("    ungrounded : {0,-7} {1}" -f $u.Spoke, $u.Reason)
    Write-Host ("    grounded   : {0,-7} {1}" -f $g.Spoke, $g.Reason)
    if ($g.Spoke -eq "SPOKE" -and $u.Spoke -ne "SPOKE") {
        Write-Host "    -> memory changed the decision: the earlier silence was want of knowledge, not reticence." -ForegroundColor Green
    } elseif ($g.Spoke -ne "SPOKE") {
        Write-Host "    -> still silent with the answer in hand: the reticence is in the prompt, not the grounding." -ForegroundColor Yellow
    }
}
Write-Host ""
Write-Host "  Check GET /usage for what the model calls cost." -ForegroundColor DarkGray
Write-Host "  Judge the SPOKE lines yourself: was any of it worth hearing?" -ForegroundColor DarkGray

if ($OutFile) {
    # -Encoding matters: Windows PowerShell 5.1 defaults Export-Csv to ASCII, which silently
    # turns anything Operator says containing a curly apostrophe or an accented name into "?".
    # The model's output was never wrong; the export was losing it.
    $results | Export-Csv -NoTypeInformation -Encoding UTF8 -Path $OutFile
    Write-Host ("  Saved {0} rows to {1}" -f $results.Count, $OutFile) -ForegroundColor DarkGray
    Write-Host "  Review the paid decisions with:" -ForegroundColor DarkGray
    Write-Host ("    Import-Csv {0} | Where-Object {{ `$_.Cost -eq 'model' }} | Format-Table Scenario,Spoke,Reason,Confidence,Relevance,Suppressed,Ms -AutoSize" -f $OutFile) -ForegroundColor DarkGray
}

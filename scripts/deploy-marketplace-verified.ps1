[CmdletBinding()]
param(
  [switch]$Preflight,
  [switch]$VerifyOnly,
  [string]$ProjectRef = "bndavxvdlrmfumiywbcs",
  [string]$HealthOrigin = "https://bndavxvdlrmfumiywbcs.supabase.co"
)

$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$buildId = 'marketplace-security-v8-d14d4fa'
$deno = if ($env:BOOKAMIGO_DENO) { $env:BOOKAMIGO_DENO } else { 'C:\Users\venuc\AppData\Local\npm-cache\_npx\05b6ef7b13673c57\node_modules\deno\deno.exe' }

function Resolve-Node24 {
  $candidates = @($env:BOOKAMIGO_NODE24,'C:\Program Files\nodejs\node.exe','C:\Program Files\nodejs24\node.exe','C:\Users\venuc\AppData\Roaming\fnm\node-versions\v24.14.0\installation\node.exe') | Where-Object { $_ }
  foreach ($candidate in $candidates) {
    if (Test-Path $candidate) {
      $version = (& $candidate --version).Trim()
      if ($LASTEXITCODE -ne 0) { throw "Node runtime probe failed: $candidate" }
      if ($version -notmatch '^v24\.') { continue }
      $script:NodeExe = $candidate
      $nodeDir = Split-Path $candidate
      $env:PATH = "$nodeDir;" + (($env:PATH -split ';' | Where-Object { $_ -and $_ -notmatch 'fnm_multishells' -and $_ -notmatch '\\nodejs' }) -join ';')
      $script:NpmCmd = Join-Path $nodeDir 'npm.cmd'
      if (-not (Test-Path $script:NpmCmd)) { throw "Node 24 found but npm.cmd is missing beside $candidate" }
      Write-Host "[marketplace] Node runtime: $candidate ($version)"
      return
    }
  }
  throw 'BookAmigo requires Node 24. Set BOOKAMIGO_NODE24 to an existing Node 24 node.exe.'
}

function Invoke-NativeChecked([string]$FilePath, [string[]]$Arguments, [string]$Label) {
  # Windows PowerShell can promote native stderr records to terminating errors.
  # Capture stdout/stderr through Process instead; exit code remains authoritative.
  $start = New-Object System.Diagnostics.ProcessStartInfo
  $start.FileName = $FilePath
  $start.UseShellExecute = $false
  $start.CreateNoWindow = $true
  $start.RedirectStandardOutput = $true
  $start.RedirectStandardError = $true
  $start.Arguments = (($Arguments | ForEach-Object { '"' + ([string]$_).Replace('"', '\"') + '"' }) -join ' ')
  $process = New-Object System.Diagnostics.Process
  $process.StartInfo = $start
  try {
    [void]$process.Start()
    $stdout = $process.StandardOutput.ReadToEnd()
    $stderr = $process.StandardError.ReadToEnd()
    $process.WaitForExit()
    $exitCode = $process.ExitCode
  } finally {
    $process.Dispose()
  }
  if ($stderr) { Write-Verbose "$Label stderr received ($($stderr.Trim().Length) chars); exitCode=$exitCode" }
  if ($exitCode -ne 0) { throw "$Label failed with exit code $exitCode." }
  return ($stdout -split "`r?`n" | Where-Object { $_ -ne '' })
}

function Invoke-Supabase([string[]]$Arguments) { return Invoke-NativeChecked $script:NpxCmd $Arguments 'Supabase CLI' }

function Get-RemoteMarketplace {
  $json = Invoke-Supabase @('--yes','supabase@3.5.0','functions','list','--project-ref',$ProjectRef,'--output','json')
  try { return @($json | ConvertFrom-Json | Where-Object { $_.name -eq 'marketplace' }) } catch { throw 'Supabase function-list response was not valid JSON.' }
}

function Assert-Health {
  $lastResponses = @()
  for ($attempt = 1; $attempt -le 3; $attempt++) {
    $responses = @()
    foreach ($route in @('/functions/v1/marketplace/health','/functions/v1/marketplace')) {
      try {
        $response = Invoke-WebRequest -Uri ($HealthOrigin.TrimEnd('/') + $route) -Method Get -TimeoutSec 20 -UseBasicParsing
        $body = $null
        try { $body = $response.Content | ConvertFrom-Json } catch { }
        $actual = if ($body -and $body.buildId) { [string]$body.buildId } elseif ($response.Headers['x-bookamigo-build']) { [string]$response.Headers['x-bookamigo-build'] } else { '<missing>' }
        $item = [pscustomobject]@{ Route=$route; Status=[int]$response.StatusCode; BuildId=$actual }
        $responses += $item
        if ($response.StatusCode -eq 200 -and $actual -ne $buildId) {
          throw "Marketplace hosted verification failed: expectedBuild=$buildId; route=$route; status=$($response.StatusCode); actualBuild=$actual"
        }
        if ($response.StatusCode -eq 200 -and $actual -eq $buildId) { Write-Host "Marketplace health passed: route=$route status=200 build=$actual"; return }
      } catch {
        if ($_.Exception.Message -like 'Marketplace hosted verification failed:*') { throw }
        $responses += [pscustomobject]@{ Route=$route; Status='request-failed'; BuildId='<unavailable>' }
      }
    }
    $lastResponses = $responses
    if ($attempt -lt 3) { Start-Sleep -Seconds (2 * $attempt) }
  }
  $diagnostics = ($lastResponses | ForEach-Object { "route=$($_.Route); status=$($_.Status); actualBuild=$($_.BuildId)" }) -join ' | '
  throw "Marketplace hosted verification failed: expectedBuild=$buildId; $diagnostics"
}

Push-Location $root
try {
  if ([string]::IsNullOrWhiteSpace($env:SUPABASE_ACCESS_TOKEN)) { throw 'SUPABASE_ACCESS_TOKEN is required. It is never printed or persisted by this script.' }
  if (-not (Test-Path $deno)) { throw 'Deno 2.9.9 is required. Set BOOKAMIGO_DENO to its absolute path.' }
  Resolve-Node24
  $script:NpmCmd = if ($env:BOOKAMIGO_NPM) { $env:BOOKAMIGO_NPM } else { $script:NpmCmd }
  $script:NpxCmd = if ($env:BOOKAMIGO_NPX) { $env:BOOKAMIGO_NPX } else { Join-Path (Split-Path $script:NpmCmd) 'npx.cmd' }
  if (-not (Test-Path $script:NpxCmd)) { throw 'Pinned npx.cmd was not found beside Node 24.' }
  Invoke-Supabase @('--yes','supabase@3.5.0','--version') | Out-Null
  $deployHelp = (Invoke-Supabase @('--yes','supabase@3.5.0','functions','deploy','--help')) -join "`n"
  foreach ($requiredOption in @('--project-ref','--use-api','--no-verify-jwt')) {
    if ($deployHelp -notmatch [regex]::Escape($requiredOption)) { throw "Pinned Supabase CLI does not support required deploy option $requiredOption; deployment stopped." }
  }
  $before = Get-RemoteMarketplace
  if (-not $before) { throw "Marketplace function is not present in project $ProjectRef." }
  Write-Host '[marketplace] Deno checks'
  Invoke-NativeChecked $deno @('check','--no-config','supabase/functions/marketplace/index.ts') 'Deno type check' | Out-Host
  Invoke-NativeChecked $deno @('test','--no-config','--allow-env','supabase/functions/marketplace/index_test.ts') 'Deno behavioral tests' | Out-Host
  if ($Preflight) { Write-Host "Preflight passed: project=$ProjectRef build=$buildId"; exit 0 }
  if (-not $VerifyOnly) {
    Write-Host '[marketplace] Node regression'
    Invoke-NativeChecked $script:NpmCmd @('test') 'Node regression tests' | Out-Host
    Write-Host "[marketplace] Deploying to $ProjectRef"
    Invoke-Supabase @('--yes','supabase@3.5.0','functions','deploy','marketplace','--project-ref',$ProjectRef,'--use-api','--no-verify-jwt') | Out-Host
  }
  $after = Get-RemoteMarketplace
  if (-not $after) { throw 'Marketplace function is not listed after deployment verification.' }
  Assert-Health
  Write-Host "Marketplace verification passed: project=$ProjectRef build=$buildId"
  exit 0
} catch {
  Write-Error ("Marketplace deployment stopped: " + $_.Exception.Message)
  exit 1
} finally { Pop-Location }

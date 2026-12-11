param([switch]$Preflight, [switch]$VerifyOnly, [string]$ProjectRef = "bndavxvdlrmfumiywbcs", [string]$HealthOrigin = "https://bndavxvdlrmfumiywbcs.supabase.co")
$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $PSScriptRoot
$deno = if ($env:BOOKAMIGO_DENO) { $env:BOOKAMIGO_DENO } else { "C:\Users\venuc\AppData\Local\npm-cache\_npx\05b6ef7b13673c57\node_modules\deno\deno.exe" }
if (-not (Test-Path $deno)) { throw "Deno 2.9.9 is required. Set BOOKAMIGO_DENO to its absolute path." }
$buildId = "marketplace-package-d-v6-availability-5ad0f6b"
Push-Location $root
try {
  if ([string]::IsNullOrWhiteSpace($env:SUPABASE_ACCESS_TOKEN)) { throw "SUPABASE_ACCESS_TOKEN is required before marketplace preflight/deployment." }
  function Invoke-Supabase([string[]]$Arguments) {
    & npx.cmd --yes supabase@3.5.0 @Arguments
    if ($LASTEXITCODE -ne 0) { throw "Supabase CLI failed with exit code ${LASTEXITCODE}: $($Arguments -join ' ')" }
  }
  function Get-RemoteMarketplace() {
    $json = & npx.cmd --yes supabase@3.5.0 functions list --project-ref $ProjectRef --output json
    if ($LASTEXITCODE -ne 0) { throw "Supabase project access failed with exit code ${LASTEXITCODE}." }
    return @($json | ConvertFrom-Json | Where-Object { $_.name -eq 'marketplace' })
  }
  Write-Host "[marketplace] Verifying project access: $ProjectRef"
  $before = Get-RemoteMarketplace
  Write-Host "[marketplace] Deno checks"
  & $deno check --no-config supabase/functions/marketplace/index.ts
  & $deno test --no-config --allow-env supabase/functions/marketplace/index_test.ts
  if ($Preflight) { Write-Host "Preflight passed: project=$ProjectRef build=$buildId"; return }
  if (-not $VerifyOnly) {
    Write-Host "[marketplace] Node regression"
    & npm test
    Write-Host "[marketplace] Deploying to $ProjectRef"
    Invoke-Supabase @('functions','deploy','marketplace','--project-ref',$ProjectRef,'--use-api','--no-verify-jwt')
  }
  $after = Get-RemoteMarketplace
  if (-not $after) { throw "Remote marketplace function is not listed after verification." }
  $health = Invoke-WebRequest -Uri "$HealthOrigin/functions/v1/marketplace/health" -Method Get -TimeoutSec 20 -UseBasicParsing
  if ($health.StatusCode -ne 200 -or $health.Headers["x-bookamigo-build"] -ne $buildId) { throw "Marketplace health/build verification failed." }
  Write-Host "Marketplace verification passed: $buildId"
} finally { Pop-Location }

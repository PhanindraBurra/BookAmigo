param([switch]$VerifyOnly, [string]$ProjectRef = "bndavxvdlrmfumiywbcs", [string]$HealthOrigin = "https://bndavxvdlrmfumiywbcs.supabase.co")
$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $PSScriptRoot
$deno = if ($env:BOOKAMIGO_DENO) { $env:BOOKAMIGO_DENO } else { "C:\Users\venuc\AppData\Local\npm-cache\_npx\05b6ef7b13673c57\node_modules\deno\deno.exe" }
if (-not (Test-Path $deno)) { throw "Deno 2.9.9 is required. Set BOOKAMIGO_DENO to its absolute path." }
$buildId = "marketplace-package-b-v2-05cf593"
Push-Location $root
try {
  Write-Host "[marketplace] Deno checks"
  & $deno check --no-config supabase/functions/marketplace/index.ts
  & $deno test --no-config --allow-env supabase/functions/marketplace/index_test.ts
  if (-not $VerifyOnly) {
    Write-Host "[marketplace] Node regression"
    & npm test
    Write-Host "[marketplace] Deploying to $ProjectRef"
    & npx supabase functions deploy marketplace --project-ref $ProjectRef --use-api --no-verify-jwt
  }
  $health = Invoke-WebRequest -Uri "$HealthOrigin/functions/v1/marketplace/health" -Method Get -TimeoutSec 20 -UseBasicParsing
  if ($health.StatusCode -ne 200 -or $health.Headers["x-bookamigo-build"] -ne $buildId) { throw "Marketplace health/build verification failed." }
  Write-Host "Marketplace verification passed: $buildId"
} finally { Pop-Location }

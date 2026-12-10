param(
    [string]$ProjectRef = 'bndavxvdlrmfumiywbcs',
    [string]$ExpectedBaseCommit = '438ff05',
    [string]$ExpectedBuildId = 'auth-route-v2-438ff05',
    [switch]$Preflight
)
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
Push-Location $root
try {
    $branch = (git branch --show-current).Trim()
    $head = (git rev-parse HEAD).Trim()
    if ($branch -ne 'codex/supabase-edge-auth') { throw "Unexpected branch: $branch" }
    git merge-base --is-ancestor $ExpectedBaseCommit $head
    if ($LASTEXITCODE -ne 0) { throw "HEAD $head does not contain expected checkpoint $ExpectedBaseCommit" }
    if ((git status --porcelain)) { throw 'Working tree must be clean before deployment.' }
    if (-not (Test-Path 'supabase/functions/auth/index.ts')) { throw 'Auth function entrypoint is missing.' }
    if (-not (Select-String -Path 'supabase/config.toml' -Pattern 'project_id = "bndavxvdlrmfumiywbcs"')) { throw 'Supabase project configuration mismatch.' }
    if (-not (Select-String -Path 'supabase/config.toml' -Pattern 'verify_jwt = false')) { throw 'Auth gateway configuration mismatch.' }

    npx deno test --no-config supabase/functions/auth/index_test.ts
    if ($LASTEXITCODE -ne 0) { throw 'Deno auth behavioral tests failed.' }
    & .\scripts\verify-bookamigo.ps1 -Scope backend
    if ($LASTEXITCODE -ne 0) { throw 'Backend quality gate failed.' }

    if ($Preflight) {
        Write-Host "Preflight passed: branch=$branch head=$head base=$ExpectedBaseCommit build=$ExpectedBuildId"
        return
    }

    $before = npx supabase functions list --project-ref $ProjectRef --output json | ConvertFrom-Json
    $beforeAuth = @($before | Where-Object { $_.name -eq 'auth' })
    Write-Host "Remote auth version before deploy: $($beforeAuth.version)"
    npx supabase functions deploy auth --project-ref $ProjectRef --use-api --no-verify-jwt
    if ($LASTEXITCODE -ne 0) { throw 'Supabase deployment failed.' }
    $after = npx supabase functions list --project-ref $ProjectRef --output json | ConvertFrom-Json
    $afterAuth = @($after | Where-Object { $_.name -eq 'auth' })
    if (-not $afterAuth) { throw 'Remote auth function is not listed after deployment.' }
    Write-Host "Remote auth version after deploy: $($afterAuth.version)"
    $health = Invoke-WebRequest -Uri "https://$ProjectRef.supabase.co/functions/v1/auth/health" -Method GET -TimeoutSec 20 -SkipHttpErrorCheck
    $payload = $health.Content | ConvertFrom-Json
    if ([int]$health.StatusCode -ne 200 -or $payload.buildId -ne $ExpectedBuildId) {
        throw "Hosted health mismatch: HTTP $($health.StatusCode), build $($payload.buildId), expected $ExpectedBuildId"
    }
    Write-Host "Hosted auth health verified: $ExpectedBuildId"
} finally { Pop-Location }

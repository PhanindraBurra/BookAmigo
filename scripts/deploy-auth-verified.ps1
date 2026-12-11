param(
    [string]$ProjectRef = 'bndavxvdlrmfumiywbcs',
    [string]$ExpectedBaseCommit = '438ff05',
    [string]$ExpectedBuildId = 'auth-route-v5-firebase-otp-9489ad1',
    [int]$ExpectedRemoteVersion = 3,
    [switch]$Preflight,
    [switch]$VerifyOnly
)
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
Push-Location $root
try {
    function Invoke-HttpCapture([string]$Uri, [string]$Method = 'GET', [string]$Body = $null, [hashtable]$Headers = @{}) {
        $request = [System.Net.HttpWebRequest]::Create($Uri)
        $request.Method = $Method
        $request.Timeout = 20000
        foreach ($key in $Headers.Keys) { $request.Headers[$key] = $Headers[$key] }
        if ($null -ne $Body) {
            $bytes = [System.Text.Encoding]::UTF8.GetBytes($Body)
            $request.ContentType = 'application/json'
            $request.ContentLength = $bytes.Length
            $stream = $request.GetRequestStream(); $stream.Write($bytes, 0, $bytes.Length); $stream.Dispose()
        }
        try { $response = [System.Net.HttpWebResponse]$request.GetResponse() }
        catch [System.Net.WebException] { $response = [System.Net.HttpWebResponse]$_.Exception.Response }
        if ($null -eq $response) { return [pscustomobject]@{ Status = 0; Body = ''; Headers = @{} } }
        $reader = New-Object System.IO.StreamReader($response.GetResponseStream())
        $bodyText = $reader.ReadToEnd(); $reader.Dispose()
        return [pscustomobject]@{ Status = [int]$response.StatusCode; Body = $bodyText; Headers = $response.Headers }
    }
    function Get-FunctionList([string]$Ref) {
        $help = (npx supabase functions list --help | Out-String)
        if ($help -match '--remote') { return (npx supabase functions list --remote $Ref --output json | ConvertFrom-Json) }
        return (npx supabase functions list --project-ref $Ref --output json | ConvertFrom-Json)
    }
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

    $before = Get-FunctionList $ProjectRef
    $beforeAuth = @($before | Where-Object { $_.name -eq 'auth' })
    if (-not $beforeAuth) { throw 'Remote auth function is not listed.' }
    Write-Host "Remote auth version: $($beforeAuth.version)"
    if (-not $VerifyOnly) {
        npx supabase functions deploy auth --project-ref $ProjectRef --use-api --no-verify-jwt
        if ($LASTEXITCODE -ne 0) { throw 'Supabase deployment failed.' }
    }
    $after = Get-FunctionList $ProjectRef
    $afterAuth = @($after | Where-Object { $_.name -eq 'auth' })
    if (-not $afterAuth) { throw 'Remote auth function is not listed after deployment.' }
    Write-Host "Remote auth version verified: $($afterAuth.version)"
    if ([int]$afterAuth.version -lt $ExpectedRemoteVersion) { throw "Remote auth version $($afterAuth.version) is below expected $ExpectedRemoteVersion." }
    $health = Invoke-HttpCapture "https://$ProjectRef.supabase.co/functions/v1/auth/health"
    $payload = $health.Body | ConvertFrom-Json
    if ($health.Status -ne 200 -or $payload.buildId -ne $ExpectedBuildId) {
        throw "Hosted health mismatch: HTTP $($health.Status), build $($payload.buildId), expected $ExpectedBuildId"
    }
    Write-Host "Hosted auth health verified: $ExpectedBuildId"
} finally { Pop-Location }

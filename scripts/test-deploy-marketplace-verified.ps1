$ErrorActionPreference = 'Continue'
$root = Split-Path -Parent $PSScriptRoot
$temp = Join-Path ([IO.Path]::GetTempPath()) ('bookamigo-deploy-mocks-' + [guid]::NewGuid())
New-Item -ItemType Directory -Path $temp | Out-Null
$scriptPath = Join-Path $root 'scripts/deploy-marketplace-verified.ps1'
$marker = Join-Path $temp 'deploy.marker'
$deno = Join-Path $temp 'deno.cmd'
$npx = Join-Path $temp 'npx.cmd'
$npm = Join-Path $temp 'npm.cmd'

function Invoke-Case([string]$Name, [scriptblock]$Body) {
  & $Body
  if ($LASTEXITCODE -ne 0) { throw "$Name failed" }
  Write-Host "PASS $Name"
}

try {
  Set-Content $deno "@echo off`necho Deno informational notice 1>&2`nif `"%BOOKAMIGO_MOCK_DENO_FAIL%`"==`"1`" exit /b 9`nexit /b 0" -Encoding ascii
  Set-Content $npx "@echo off`necho Supabase CLI update available 1>&2`nif `"%BOOKAMIGO_MOCK_CLI_FAIL%`"==`"1`" exit /b 8`necho [{`"name`":`"marketplace`",`"options`":`"--project-ref --use-api --no-verify-jwt`"}]`nexit /b 0" -Encoding ascii
  Set-Content $npm "@echo off`nif `"%BOOKAMIGO_MOCK_NODE_FAIL%`"==`"1`" exit /b 7`necho Node regression passed`nexit /b 0" -Encoding ascii
  $env:SUPABASE_ACCESS_TOKEN = 'mock-token-redacted'
  $env:BOOKAMIGO_NODE24 = 'C:\Program Files\nodejs\node.exe'
  $env:BOOKAMIGO_DENO = $deno
  $env:BOOKAMIGO_NPX = $npx
  $env:BOOKAMIGO_NPM = $npm
  $env:BOOKAMIGO_MOCK_DENO_FAIL = '0'
  $env:BOOKAMIGO_MOCK_CLI_FAIL = '0'
  $env:BOOKAMIGO_MOCK_NODE_FAIL = '0'

  Remove-Item $marker -Force -ErrorAction SilentlyContinue
  & powershell.exe -NoProfile -ExecutionPolicy Bypass -File $scriptPath -Preflight -ProjectRef mock-project -HealthOrigin http://127.0.0.1:1 2>$null
  if ($LASTEXITCODE -ne 0) { throw 'informational stderr should not fail Preflight' }
  if (Test-Path $marker) { throw 'Preflight attempted deployment' }
  Write-Host 'PASS exit-0 informational stderr and Preflight no-deploy'

  $env:BOOKAMIGO_MOCK_CLI_FAIL = '1'
  & powershell.exe -NoProfile -ExecutionPolicy Bypass -File $scriptPath -Preflight -ProjectRef mock-project -HealthOrigin http://127.0.0.1:1 2>$null
  if ($LASTEXITCODE -eq 0) { throw 'CLI nonzero was not rejected' }
  Write-Host 'PASS CLI nonzero failure'
  $env:BOOKAMIGO_MOCK_CLI_FAIL = '0'

  $env:BOOKAMIGO_MOCK_DENO_FAIL = '1'
  & powershell.exe -NoProfile -ExecutionPolicy Bypass -File $scriptPath -Preflight -ProjectRef mock-project -HealthOrigin http://127.0.0.1:1 2>$null
  if ($LASTEXITCODE -eq 0) { throw 'Deno nonzero was not rejected' }
  Write-Host 'PASS Deno failure prohibits deployment'
  $env:BOOKAMIGO_MOCK_DENO_FAIL = '0'

  $env:BOOKAMIGO_MOCK_NODE_FAIL = '1'
  & powershell.exe -NoProfile -ExecutionPolicy Bypass -File $scriptPath -ProjectRef mock-project -HealthOrigin http://127.0.0.1:1 2>$null
  if ($LASTEXITCODE -eq 0) { throw 'Node nonzero was not rejected' }
  if (Test-Path $marker) { throw 'Node failure reached deployment' }
  Write-Host 'PASS Node failure prohibits deployment'
  exit 0
} finally {
  Remove-Item -LiteralPath $temp -Recurse -Force -ErrorAction SilentlyContinue
  foreach ($name in 'SUPABASE_ACCESS_TOKEN','BOOKAMIGO_NODE24','BOOKAMIGO_DENO','BOOKAMIGO_NPX','BOOKAMIGO_NPM','BOOKAMIGO_MOCK_DENO_FAIL','BOOKAMIGO_MOCK_CLI_FAIL','BOOKAMIGO_MOCK_NODE_FAIL') { Remove-Item "Env:$name" -ErrorAction SilentlyContinue }
}

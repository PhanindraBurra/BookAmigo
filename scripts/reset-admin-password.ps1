[CmdletBinding()]
param(
  [string]$Node = 'C:\Program Files\nodejs\node.exe',
  [switch]$Approve
)

$ErrorActionPreference = 'Stop'
$projectRef = 'bndavxvdlrmfumiywbcs'
$adminEmail = 'admin@bookamigo.dev'

if (-not $Approve) { throw 'Run again with -Approve only after reviewing the target project and confirmed administrator account.' }
if (-not (Test-Path -LiteralPath $Node)) { throw "Node executable not found: $Node" }
$databaseUrl = $env:DATABASE_URL
if ([string]::IsNullOrWhiteSpace($databaseUrl) -or -not $databaseUrl.Contains($projectRef)) {
  throw 'DATABASE_URL is missing or does not target the approved BOOKAMIGO project.'
}

$first = Read-Host 'Enter a new strong administrator password (12+ chars, upper/lower/number)' -AsSecureString
$second = Read-Host 'Re-enter administrator password' -AsSecureString
$a = [System.Net.NetworkCredential]::new('', $first).Password
$b = [System.Net.NetworkCredential]::new('', $second).Password
if ($a -cne $b) { throw 'Passwords do not match.' }

$previous = @{
  BOOKAMIGO_ADMIN_PASSWORD = [Environment]::GetEnvironmentVariable('BOOKAMIGO_ADMIN_PASSWORD', 'Process')
  BOOKAMIGO_ADMIN_PASSWORD_CONFIRM = [Environment]::GetEnvironmentVariable('BOOKAMIGO_ADMIN_PASSWORD_CONFIRM', 'Process')
  BOOKAMIGO_ADMIN_EMAIL = [Environment]::GetEnvironmentVariable('BOOKAMIGO_ADMIN_EMAIL', 'Process')
  BOOKAMIGO_PROJECT_REF = [Environment]::GetEnvironmentVariable('BOOKAMIGO_PROJECT_REF', 'Process')
}
try {
  $env:BOOKAMIGO_ADMIN_PASSWORD = $a
  $env:BOOKAMIGO_ADMIN_PASSWORD_CONFIRM = $b
  $env:BOOKAMIGO_ADMIN_EMAIL = $adminEmail
  $env:BOOKAMIGO_PROJECT_REF = $projectRef
  & $Node '--experimental-strip-types' (Join-Path $PSScriptRoot 'reset-admin-password.mjs')
  if ($LASTEXITCODE -ne 0) { throw 'Administrator password reset failed.' }
} finally {
  $a = $null
  $b = $null
  foreach ($name in $previous.Keys) {
    if ($null -eq $previous[$name]) { Remove-Item "Env:$name" -ErrorAction SilentlyContinue }
    else { Set-Item "Env:$name" $previous[$name] }
  }
}

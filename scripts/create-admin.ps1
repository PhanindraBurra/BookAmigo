[CmdletBinding()]
param(
  [string]$Node = 'C:\Program Files\nodejs\node.exe',
  [switch]$Approve
)
$ErrorActionPreference = 'Stop'
if (-not $Approve) { throw 'Run again with -Approve after reviewing the target project and account email.' }
if (-not (Test-Path $Node)) { throw "Node executable not found: $Node" }
$projectRef = 'bndavxvdlrmfumiywbcs'
$db = $env:DATABASE_URL
if ([string]::IsNullOrWhiteSpace($db) -or -not $db.Contains($projectRef)) { throw 'DATABASE_URL is missing or does not target the approved BOOKAMIGO project.' }
$first = Read-Host 'Enter a strong administrator password (12+ characters)' -AsSecureString
$second = Read-Host 'Re-enter administrator password' -AsSecureString
$a = [System.Net.NetworkCredential]::new('', $first).Password
$b = [System.Net.NetworkCredential]::new('', $second).Password
if ($a -ne $b) { throw 'Passwords do not match.' }
try {
  $env:BOOKAMIGO_ADMIN_PASSWORD = $a
  $env:BOOKAMIGO_ADMIN_EMAIL = 'admin@bookamigo.dev'
  $env:BOOKAMIGO_PROJECT_REF = $projectRef
  & $Node '--experimental-strip-types' (Join-Path $PSScriptRoot 'create-admin.mjs')
  if ($LASTEXITCODE -ne 0) { throw 'Administrator provisioning failed.' }
} finally {
  Remove-Item Env:BOOKAMIGO_ADMIN_PASSWORD -ErrorAction SilentlyContinue
  Remove-Item Env:BOOKAMIGO_ADMIN_EMAIL -ErrorAction SilentlyContinue
  Remove-Item Env:BOOKAMIGO_PROJECT_REF -ErrorAction SilentlyContinue
}

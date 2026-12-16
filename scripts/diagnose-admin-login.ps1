[CmdletBinding()]
param(
  [string]$Node = 'C:\Program Files\nodejs\node.exe'
)

$ErrorActionPreference = 'Stop'
if (-not (Test-Path -LiteralPath $Node)) { throw "Node executable not found: $Node" }

$first = Read-Host 'Enter the administrator password for comparison only' -AsSecureString
$password = [System.Net.NetworkCredential]::new('', $first).Password
$previous = [Environment]::GetEnvironmentVariable('BOOKAMIGO_ADMIN_PASSWORD', 'Process')
try {
  $env:BOOKAMIGO_ADMIN_PASSWORD = $password
  & $Node '--experimental-strip-types' (Join-Path $PSScriptRoot 'diagnose-admin-login.mjs')
  if ($LASTEXITCODE -ne 0) { throw 'Administrator login diagnostic failed.' }
} finally {
  $password = $null
  if ($null -eq $previous) { Remove-Item Env:BOOKAMIGO_ADMIN_PASSWORD -ErrorAction SilentlyContinue }
  else { $env:BOOKAMIGO_ADMIN_PASSWORD = $previous }
}

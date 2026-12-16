[CmdletBinding()]
param([string]$Node = 'C:\Program Files\nodejs\node.exe')
$ErrorActionPreference = 'Stop'
if (-not (Test-Path -LiteralPath $Node)) { throw "Node executable not found: $Node" }
& $Node (Join-Path $PSScriptRoot 'diagnose-admin-performance.mjs')
if ($LASTEXITCODE -ne 0) { throw 'Admin performance diagnostic failed.' }

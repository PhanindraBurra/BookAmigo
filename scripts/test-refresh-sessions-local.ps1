[CmdletBinding()]
param(
  [string]$PgBin = 'C:\Program Files\PostgreSQL\16\bin',
  [string]$HostName = $(if ($env:PGHOST) { $env:PGHOST } else { '127.0.0.1' }),
  [int]$Port = $(if ($env:PGPORT) { [int]$env:PGPORT } else { 5432 }),
  [string]$UserName = $(if ($env:PGUSER) { $env:PGUSER } else { 'postgres' })
)
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$psql = Join-Path $PgBin 'psql.exe'
$migration = Join-Path $root 'supabase\migrations\20261220_refresh_sessions.sql'
$rollback = Join-Path $root 'supabase\migrations\rollback\20261220_refresh_sessions.sql'
$tempDb = "bookamigo_refresh_test_$([Guid]::NewGuid().ToString('N').Substring(0, 12))"
$tempFiles = [System.Collections.Generic.List[string]]::new()
$passed = [System.Collections.Generic.List[string]]::new()
function Assert-LocalTarget {
  if ($HostName -notin @('127.0.0.1','localhost','::1')) { throw "Refusing non-local PostgreSQL target: $HostName" }
  if ($Port -ne 5432) { Write-Warning "Using local non-default port $Port" }
}
function Invoke-Psql([string]$Database, [string]$Sql, [switch]$AllowFailure) {
  $file = Join-Path ([IO.Path]::GetTempPath()) "bookamigo-refresh-$([Guid]::NewGuid().ToString('N')).sql"
  $tempFiles.Add($file)
  Set-Content -LiteralPath $file -Value $Sql -Encoding utf8NoBOM
  $output = & $psql -w -X -q -h $HostName -p $Port -U $UserName -d $Database -v ON_ERROR_STOP=1 -f $file 2>&1
  if ($LASTEXITCODE -ne 0 -and -not $AllowFailure) { throw (($output | Out-String).Trim()) }
  return ,$output
}
try {
  if (-not (Test-Path $psql) -or -not (Test-Path $migration) -or -not (Test-Path $rollback)) { throw 'Required PostgreSQL executable or migration file is missing.' }
  if ([string]::IsNullOrWhiteSpace($env:PGPASSWORD)) { throw 'PGPASSWORD must be supplied by the authenticated owner PowerShell session.' }
  Assert-LocalTarget
  Invoke-Psql 'postgres' 'select 1;' | Out-Null
  Invoke-Psql 'postgres' "create database `"$tempDb`";" | Out-Null
  Invoke-Psql $tempDb @'
create table public."User" ("id" text primary key, "email" text);
insert into public."User" ("id", "email") values ('test-user-1', 'synthetic@example.invalid');
'@ | Out-Null
  Invoke-Psql $tempDb (Get-Content -LiteralPath $migration -Raw) | Out-Null
  $passed.Add('migration applied')
  Invoke-Psql $tempDb @'
do $$
declare r jsonb; ok boolean;
begin
  perform public.bookamigo_create_refresh_session('s1','test-user-1','family-1','hash-1',now()+interval '30 days');
  select public.bookamigo_rotate_refresh_session('hash-1','s2','hash-2',now()+interval '30 days') into r;
  if (r->>'ok' <> 'true') then raise exception 'rotation failed'; end if;
  select public.bookamigo_rotate_refresh_session('hash-1','s3','hash-3',now()+interval '30 days') into r;
  if r->>'code' <> 'REFRESH_REPLAY' then raise exception 'replay was not rejected'; end if;
  select exists(select 1 from public."BookAmigoRefreshSession" where "familyId"='family-1' and "revokedAt" is not null) into ok;
  if not ok then raise exception 'family was not revoked'; end if;
  perform public.bookamigo_create_refresh_session('s4','test-user-1','family-2','hash-4',now()+interval '30 days');
  if not public.bookamigo_revoke_refresh_session('hash-4','LOGOUT') then raise exception 'logout revoke failed'; end if;
  perform public.bookamigo_create_refresh_session('s5','test-user-1','family-3','hash-5',now()-interval '1 minute');
  select public.bookamigo_rotate_refresh_session('hash-5','s6','hash-6',now()+interval '30 days') into r;
  if r->>'code' <> 'REFRESH_REPLAY' then raise exception 'expired session was not rejected'; end if;
end $$;
'@ | Out-Null
  $passed.Add('creation, rotation, replay, family revocation, logout and expiry')
  Invoke-Psql $tempDb "select public.bookamigo_create_refresh_session('race','test-user-1','race-family','race-hash',now()+interval '30 days');" | Out-Null
  $raceSql = @'
select public.bookamigo_rotate_refresh_session('race-hash', 'race-success', 'race-success-hash', now()+interval '30 days');
'@
  $raceFiles = @()
  $raceProcesses = @()
  foreach ($n in 1..2) {
    $sqlFile = Join-Path ([IO.Path]::GetTempPath()) "bookamigo-race-$([Guid]::NewGuid().ToString('N')).sql"
    $outFile = Join-Path ([IO.Path]::GetTempPath()) "bookamigo-race-$([Guid]::NewGuid().ToString('N')).out"
    $errFile = Join-Path ([IO.Path]::GetTempPath()) "bookamigo-race-$([Guid]::NewGuid().ToString('N')).err"
    $raceFiles += $sqlFile; $raceFiles += $outFile; $raceFiles += $errFile
    Set-Content -LiteralPath $sqlFile -Value $raceSql -Encoding utf8NoBOM
    $raceProcesses += Start-Process -FilePath $psql -ArgumentList @('-w','-X','-q','-A','-h',$HostName,'-p',$Port,'-U',$UserName,'-d',$tempDb,'-f',$sqlFile) -RedirectStandardOutput $outFile -RedirectStandardError $errFile -PassThru
  }
  $raceProcesses | ForEach-Object { $_.WaitForExit() }
  $raceText = ($raceFiles | Where-Object { $_ -like '*.out' } | ForEach-Object { Get-Content -LiteralPath $_ -Raw }) -join "`n"
  $resultCount = (($raceText -split 'ok') | Measure-Object | Select-Object -ExpandProperty Count) - 1
  if ($resultCount -ne 2) { throw 'Concurrent rotation did not produce two RPC results.' }
  if (($raceText -split 'true').Count -ne 2 -or ($raceText -split 'false').Count -ne 2) { throw 'Concurrent rotation did not produce exactly one success and one rejection.' }
  $passed.Add('concurrent rotation: one success and one rejection')
  $priv = Invoke-Psql $tempDb "select has_function_privilege('anon','public.bookamigo_create_refresh_session(text,text,text,text,timestamptz)','execute') as anon_execute, has_function_privilege('authenticated','public.bookamigo_create_refresh_session(text,text,text,text,timestamptz)','execute') as authenticated_execute, has_function_privilege('service_role','public.bookamigo_create_refresh_session(text,text,text,text,timestamptz)','execute') as service_execute;"
  $privText = $priv -join "`n"
  if ($privText -match 't\s*\|\s*t') { throw 'RPC execution privilege is too broad.' }
  $passed.Add('RPC privilege restriction')
  Invoke-Psql $tempDb (Get-Content -LiteralPath $rollback -Raw) | Out-Null
  $rollbackCheck = Invoke-Psql $tempDb "select to_regclass('public.\"BookAmigoRefreshSession\"');"
  if (($rollbackCheck -join "`n") -match 'BookAmigoRefreshSession') { throw 'Rollback did not remove refresh-session state.' }
  $passed.Add('rollback migration')
  foreach ($f in $raceFiles) { Remove-Item -LiteralPath $f -Force -ErrorAction SilentlyContinue }
  Invoke-Psql $tempDb @'
do $$ begin
  perform public.bookamigo_create_refresh_session('rollback-check','test-user-1','rollback-family','rollback-hash',now()+interval '1 day');
end $$;
'@ | Out-Null
  Invoke-Psql 'postgres' "drop database `"$tempDb`";" | Out-Null
  $passed.Add('rollback cleanup')
  Write-Output ('PASS: ' + ($passed -join '; '))
} catch {
  Write-Error ('FAIL: ' + $_.Exception.Message)
  exit 1
} finally {
  foreach ($file in $tempFiles) { Remove-Item -LiteralPath $file -Force -ErrorAction SilentlyContinue }
  if ($tempDb) {
    try { & $psql -w -X -q -h $HostName -p $Port -U $UserName -d postgres -c "drop database if exists `"$tempDb`";" *> $null } catch {}
  }
}

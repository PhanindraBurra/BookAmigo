param(
    [ValidateSet('mobile','backend','admin','all')]
    [string]$Scope = 'mobile',
    [string]$Avd = 'Medium_Phone',
    [string]$ScreenshotDir = 'qa\runtime'
)
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$defaultGradleHome = Join-Path $root '.gradle-quality-cache'
$env:GRADLE_USER_HOME = if ($env:BOOKAMIGO_GRADLE_USER_HOME) { $env:BOOKAMIGO_GRADLE_USER_HOME } else { $defaultGradleHome }
$adb = 'C:\Users\venuc\AppData\Local\Android\Sdk\platform-tools\adb.exe'
$emu = 'C:\Users\venuc\AppData\Local\Android\Sdk\emulator\emulator.exe'
$apk = Join-Path $root 'mobile\android\build\outputs\apk\debug\android-debug.apk'
New-Item -ItemType Directory -Force (Join-Path $root $ScreenshotDir) | Out-Null
function Use-BookAmigoNode24 {
    $candidates = @(
        $env:BOOKAMIGO_NODE24,
        'C:\Program Files\nodejs',
        'C:\Program Files\nodejs24',
        'C:\Users\venuc\AppData\Roaming\fnm\node-versions\v24.14.0\installation',
        'C:\Users\venuc\AppData\Roaming\fnm\node-versions\v24.\installation'
    ) | Where-Object { $_ }
    $nodePath = $null
    foreach ($candidate in $candidates) {
        if (Test-Path (Join-Path $candidate 'node.exe')) { $nodePath = $candidate; break }
    }
    if (-not $nodePath) { throw 'BookAmigo quality gate requires an installed Node 24 runtime. Set BOOKAMIGO_NODE24 to its existing installation directory; refusing to fall back to Node 20/22.' }
    $env:PATH = "$nodePath;" + (($env:PATH -split ';' | Where-Object { $_ -notmatch 'fnm_multishells|nodejs' }) -join ';')
    $version = (& (Join-Path $nodePath 'node.exe') -v).Trim()
    if (-not $version.StartsWith('v24.')) { throw "BookAmigo requires Node 24; resolved $nodePath but found $version." }
    $env:BOOKAMIGO_NODE24_RESOLVED = $nodePath
}

function Invoke-BookAmigoGradle([string[]]$Arguments) {
    $journalLock = Join-Path $env:GRADLE_USER_HOME 'caches\journal-1\journal-1.lock'
    if (-not $env:BOOKAMIGO_GRADLE_USER_HOME -and (Test-Path $journalLock)) {
        $age = ((Get-Date) - (Get-Item $journalLock).LastWriteTime).TotalSeconds
        if ($age -gt 120) {
            $recoveryHome = Join-Path $root '.gradle-quality-cache-recovery'
            New-Item -ItemType Directory -Force $recoveryHome | Out-Null
            $env:GRADLE_USER_HOME = $recoveryHome
            Write-Host "[mobile] Stale Gradle journal lock detected; preserving $defaultGradleHome and using $recoveryHome"
        }
    }
    Write-Host "[mobile] Gradle cache: $env:GRADLE_USER_HOME"
    $installed = 'C:\Users\venuc\.gradle\wrapper\dists\gradle-8.9-bin\90cnw93cvbtalezasaz0blq0a\gradle-8.9\bin\gradle.bat'
    if (Test-Path $installed) { & $installed @Arguments } else { & .\gradlew.bat @Arguments }
    if ($LASTEXITCODE -ne 0) { throw 'Android build failed.' }
}

function Invoke-BookAmigoAdb([string[]]$Arguments) {
    $job = Start-Job -ScriptBlock { param($path, $args) & $path @args 2>&1 } -ArgumentList $adb, $Arguments
    if (-not (Wait-Job $job -Timeout 20)) {
        Stop-Job $job -Force -ErrorAction SilentlyContinue
        Remove-Job $job -Force -ErrorAction SilentlyContinue
        throw "ADB command timed out after 20s: $($Arguments -join ' ')"
    }
    $result = Receive-Job $job -ErrorAction SilentlyContinue
    $state = $job.State
    Remove-Job $job -Force -ErrorAction SilentlyContinue
    if ($state -ne 'Completed') { throw "ADB command failed: $($Arguments -join ' ')" }
    $result
}

if ($Scope -in @('backend','all')) { Use-BookAmigoNode24; Push-Location $root; try { & npx deno check --no-config supabase/functions/auth/index.ts; if ($LASTEXITCODE -ne 0) { throw 'Deno Edge type check failed.' }; & npx deno test --no-config supabase/functions/auth/index_test.ts; if ($LASTEXITCODE -ne 0) { throw 'Deno Edge behavioral tests failed.' }; & npm test; if ($LASTEXITCODE -ne 0) { throw 'Backend tests failed.' } } finally { Pop-Location } }
if ($Scope -eq 'admin') { Use-BookAmigoNode24; Push-Location $root; try { & npx next build --webpack; if ($LASTEXITCODE -ne 0) { throw 'Next.js build failed.' } } finally { Pop-Location } }
if ($Scope -in @('mobile','all')) {
    Push-Location (Join-Path $root 'mobile'); try { Invoke-BookAmigoGradle @(':android:assembleDebug') } finally { Pop-Location }
    & (Join-Path $root 'mobile\scripts\verify-apk.ps1') -ApkPath $apk
    if (-not (Test-Path $adb)) { throw "ADB not found at $adb" }
    & $adb kill-server | Out-Null
    & $adb start-server | Out-Null
    if ((Invoke-BookAmigoAdb @('get-state')).Trim() -ne 'device') {
        $avdProcess = @(Get-CimInstance Win32_Process -Filter "Name = 'emulator.exe'" -ErrorAction SilentlyContinue | Where-Object { $_.CommandLine -match "-avd\s+$Avd(\s|$)" })
        if ($avdProcess.Count -gt 0) { $avdProcess | ForEach-Object { Stop-Process -Id $_.ProcessId -Force }; Start-Sleep -Seconds 2 }
        Start-Process $emu -ArgumentList '-avd',$Avd,'-no-snapshot-save','-no-boot-anim' -WindowStyle Hidden
        $ready = $false
        1..45 | ForEach-Object {
            if ((& $adb get-state 2>$null) -eq 'device' -and (& $adb shell getprop sys.boot_completed 2>$null).Trim() -eq '1') { $ready = $true; return }
            Start-Sleep -Seconds 2
        }
        if (-not $ready) { throw "AVD $Avd did not reach device state within 90 seconds." }
    }
    $packageReady = $false
    1..30 | ForEach-Object {
        if ((& $adb shell cmd package list packages 2>$null) -match 'com.bookamigo') { $packageReady = $true; return }
        Start-Sleep -Seconds 2
    }
    if (-not $packageReady) { throw "AVD $Avd reached transport state but Android package service is not ready." }
    Invoke-BookAmigoAdb @('install', '-r', $apk)
    Invoke-BookAmigoAdb @('shell', 'am', 'force-stop', 'com.bookamigo.app')
    Invoke-BookAmigoAdb @('shell', 'am', 'start', '-n', 'com.bookamigo.app/com.bookamigo.android.MainActivity')
    Start-Sleep 8
    $initialShot = Join-Path $root "$ScreenshotDir\auth-initial.png"
    cmd.exe /c "`"$adb`" exec-out screencap -p > `"$initialShot`""
    if ($LASTEXITCODE -ne 0) { throw 'Initial screenshot capture failed.' }
    & $adb shell input swipe 500 1800 500 350 800
    Start-Sleep 2
    $scrolledShot = Join-Path $root "$ScreenshotDir\auth-scrolled.png"
    cmd.exe /c "`"$adb`" exec-out screencap -p > `"$scrolledShot`""
    if ($LASTEXITCODE -ne 0) { throw 'Scrolled screenshot capture failed.' }
    Write-Host "Runtime screenshots: $ScreenshotDir"
}
Write-Host 'BookAmigo quality gate passed for requested scope.'

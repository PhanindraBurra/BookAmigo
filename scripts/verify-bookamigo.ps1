param(
    [ValidateSet('mobile','backend','admin','all')]
    [string]$Scope = 'mobile',
    [string]$Avd = 'Medium_Phone',
    [string]$ScreenshotDir = 'qa\runtime'
)
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$adb = 'C:\Users\venuc\AppData\Local\Android\Sdk\platform-tools\adb.exe'
$emu = 'C:\Users\venuc\AppData\Local\Android\Sdk\emulator\emulator.exe'
$apk = Join-Path $root 'mobile\android\build\outputs\apk\debug\android-debug.apk'
New-Item -ItemType Directory -Force (Join-Path $root $ScreenshotDir) | Out-Null
function Use-BookAmigoNode24 {
    $node24 = 'C:\Program Files\nodejs'
    if (Test-Path (Join-Path $node24 'node.exe')) {
        $env:PATH = "$node24;" + (($env:PATH -split ';' | Where-Object { $_ -notmatch 'fnm_multishells' }) -join ';')
    }
    $version = (& node -v).Trim()
    if (-not $version.StartsWith('v24.')) { throw "BookAmigo requires Node 24; found $version." }
}

if ($Scope -in @('backend','all')) { Use-BookAmigoNode24; Push-Location $root; try { & npm test; if ($LASTEXITCODE -ne 0) { throw 'Backend tests failed.' } } finally { Pop-Location } }
if ($Scope -eq 'admin') { Use-BookAmigoNode24; Push-Location $root; try { & npx next build --webpack; if ($LASTEXITCODE -ne 0) { throw 'Next.js build failed.' } } finally { Pop-Location } }
if ($Scope -in @('mobile','all')) {
    Push-Location (Join-Path $root 'mobile'); try { & .\gradlew.bat :android:assembleDebug; if ($LASTEXITCODE -ne 0) { throw 'Android build failed.' } } finally { Pop-Location }
    & (Join-Path $root 'mobile\scripts\verify-apk.ps1') -ApkPath $apk
    if (-not (Test-Path $adb)) { throw "ADB not found at $adb" }
    & $adb kill-server | Out-Null
    & $adb start-server | Out-Null
    if ((& $adb get-state 2>$null) -ne 'device') {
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
    & $adb install -r $apk; if ($LASTEXITCODE -ne 0) { throw 'APK install failed.' }
    & $adb shell am force-stop com.bookamigo.app
    & $adb shell am start -n com.bookamigo.app/com.bookamigo.android.MainActivity
    Start-Sleep 8
    & $adb exec-out screencap -p > (Join-Path $root "$ScreenshotDir\auth-initial.png")
    & $adb shell input swipe 500 1800 500 350 800
    Start-Sleep 2
    & $adb exec-out screencap -p > (Join-Path $root "$ScreenshotDir\auth-scrolled.png")
    Write-Host "Runtime screenshots: $ScreenshotDir"
}
Write-Host 'BookAmigo quality gate passed for requested scope.'

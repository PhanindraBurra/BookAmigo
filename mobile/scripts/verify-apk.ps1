param(
    [string]$ApkPath = "mobile\android\build\outputs\apk\debug\android-debug.apk"
)

if (-not (Test-Path $ApkPath)) {
    Write-Error "APK not found at $ApkPath"
    exit 1
}

$hash = (Get-FileHash $ApkPath -Algorithm SHA256).Hash
Write-Host "APK: $ApkPath"
Write-Host "SHA256: $hash"

$result = python -c "
import sys, zipfile
with zipfile.ZipFile(sys.argv[1]) as z:
    dex_files = [n for n in z.namelist() if n.endswith('.dex')]
    found = [n for n in dex_files if b'Lcom/bookamigo/android/MainActivity;' in z.read(n)]
    print(f'DEX_COUNT={len(dex_files)} MAIN_ACTIVITY_IN_DEX={found}')
    sys.exit(0 if found else 1)
" $ApkPath

if ($LASTEXITCODE -ne 0) {
    Write-Error "FAIL: com.bookamigo.android.MainActivity is missing from DEX!"
    exit 1
}
Write-Host "PASS: com.bookamigo.android.MainActivity verified in DEX."

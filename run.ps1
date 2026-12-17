$ErrorActionPreference = "Stop"
Set-Location $PSScriptRoot
$sdk = $env:ANDROID_HOME
if (-not $sdk) { $sdk = $env:ANDROID_SDK_ROOT }
if (-not $sdk) { throw "Set ANDROID_HOME to your Android SDK directory." }
$adb = Join-Path $sdk "platform-tools/adb.exe"
if (-not (Test-Path $adb)) { throw "adb not found at $adb" }
& .\gradlew.bat :app:assembleDebug
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
& $adb install -r "app/build/outputs/apk/debug/app-debug.apk"
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
& $adb shell am start -n dev.fieldbook/.MainActivity
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

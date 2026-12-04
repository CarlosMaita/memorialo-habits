param(
    [string]$Device = "192.168.0.220:44819",
    [switch]$Logs,
    [switch]$TestOnly
)

$ErrorActionPreference = "Stop"
$androidRoot = "$env:LOCALAPPDATA\Android"
$env:JAVA_HOME = "$androidRoot\jdk17"
$env:ANDROID_HOME = "$androidRoot\Sdk"
$env:ANDROID_SDK_ROOT = "$androidRoot\Sdk"
$env:PATH = "$env:JAVA_HOME\bin;$env:ANDROID_HOME\platform-tools;$env:PATH"

$appDir = Join-Path $PSScriptRoot "..\android-app"
Set-Location $appDir

if ($TestOnly) {
    .\gradlew.bat testDebugUnitTest
    exit $LASTEXITCODE
}

Write-Host "Compilando Memorialo (debug)..." -ForegroundColor Cyan
.\gradlew.bat assembleDebug
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

if ($Device) {
    adb connect $Device | Out-Null
    Write-Host "Instalando en $Device..." -ForegroundColor Cyan
    adb -s $Device install -r "app\build\outputs\apk\debug\app-debug.apk"
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
    Write-Host "Abriendo Memorialo en $Device..." -ForegroundColor Green
    adb -s $Device shell am start -n com.memorialo.app/.MainActivity
    if ($Logs) {
        Write-Host "Mostrando logs de Memorialo (Ctrl+C para salir)..." -ForegroundColor Yellow
        adb -s $Device logcat --pid=(adb -s $Device shell pidof -s com.memorialo.app)
    }
} else {
    .\gradlew.bat installDebug
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
    adb shell am start -n com.memorialo.app/.MainActivity
}

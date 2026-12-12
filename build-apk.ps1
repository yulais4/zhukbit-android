# Сборка APK ZhukBit для Android.
# Запуск из корня репозитория:  powershell -ExecutionPolicy Bypass -File build-apk.ps1
# Результат в dist\ рядом со скриптом:
#   ZhukBit-<версия>.apk          — release, если есть keystore.properties (см. README);
#   ZhukBit-<версия>-debug.apk    — иначе debug-сборка (ставится на телефон так же, но без оптимизаций).
# Нужны Android SDK (ставится вместе с Android Studio) и JDK 17–23.

$ErrorActionPreference = 'Stop'

function Get-JavaMajor([string]$javaHome) {
    # cmd /c: в Windows PowerShell 5.1 вывод java в stderr иначе считается ошибкой
    $line = cmd /c "`"$javaHome\bin\java.exe`" -version 2>&1" | Select-Object -First 1
    if ("$line" -match '"(\d+)') { [int]$Matches[1] } else { 0 }
}

# Gradle 8.11 работает на Java 17–23. Ищем подходящую: JAVA_HOME → JBR из ~/.jdks → JBR Android Studio
$candidates = @($env:JAVA_HOME) +
    (Get-ChildItem "$env:USERPROFILE\.jdks" -Directory -ErrorAction SilentlyContinue | ForEach-Object FullName) +
    @('C:\Program Files\Android\Android Studio\jbr')
$java = $candidates | Where-Object { $_ -and (Test-Path "$_\bin\javac.exe") } |
    Where-Object { $v = Get-JavaMajor $_; $v -ge 17 -and $v -le 23 } | Select-Object -First 1
if (-not $java) { throw 'Не найден JDK 17–23. Установите Temurin 17 JDK или откройте проект в Android Studio.' }
$env:JAVA_HOME = $java
Write-Host "JDK: $java" -ForegroundColor Cyan

$version = (Select-String -Path "$PSScriptRoot\app\build.gradle.kts" -Pattern 'versionName\s*=\s*"([^"]+)"').Matches[0].Groups[1].Value
$release = Test-Path "$PSScriptRoot\keystore.properties"
$task = if ($release) { 'assembleRelease' } else { 'assembleDebug' }

Push-Location $PSScriptRoot
try {
    & .\gradlew.bat test $task --console=plain
    if ($LASTEXITCODE -ne 0) { throw 'Ошибка сборки Gradle' }
} finally { Pop-Location }

$dist = "$PSScriptRoot\dist"
New-Item -ItemType Directory -Force $dist | Out-Null
if ($release) {
    $out = "$dist\ZhukBit-$version.apk"
    Copy-Item "$PSScriptRoot\app\build\outputs\apk\release\app-release.apk" $out -Force
} else {
    $out = "$dist\ZhukBit-$version-debug.apk"
    Copy-Item "$PSScriptRoot\app\build\outputs\apk\debug\app-debug.apk" $out -Force
}
Write-Host "Готово: $out" -ForegroundColor Green

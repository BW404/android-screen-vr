# Screen VR build environment: dot-source with `. .toolchain\env.ps1` before Gradle/adb work.
# Idempotent: discovers the tools each run rather than assuming fixed paths.

# JDK 17 (Temurin: winget MSI under Program Files, or zip under %USERPROFILE%\tools\jdk-17)
if (-not $env:JAVA_HOME) {
    $candidates = @()
    $candidates += (Get-ChildItem "C:\Program Files\Eclipse Adoptium" -Directory -ErrorAction SilentlyContinue |
        Where-Object { $_.Name -like "jdk-17*" }).FullName
    $candidates += (Get-ChildItem "$env:USERPROFILE\tools\jdk-17" -Directory -ErrorAction SilentlyContinue |
        Where-Object { $_.Name -like "jdk-17*" }).FullName
    $jdk = $candidates | Where-Object { $_ } | Sort-Object -Descending | Select-Object -First 1
    if ($jdk) { $env:JAVA_HOME = $jdk }
}

# Android SDK
if (-not $env:ANDROID_HOME) {
    $sdk = "$env:LOCALAPPDATA\Android\Sdk"
    if (Test-Path $sdk) { $env:ANDROID_HOME = $sdk }
}

# Gradle (downloaded zip, %USERPROFILE%\tools\gradle-8.7)
$gradleHome = "$env:USERPROFILE\tools\gradle-8.7"
if (Test-Path "$gradleHome\bin") { $env:GRADLE_HOME = $gradleHome }

# Prepend everything to PATH (deduped)
$front = @()
if ($env:JAVA_HOME)     { $front += "$env:JAVA_HOME\bin" }
if ($env:ANDROID_HOME)  { $front += "$env:ANDROID_HOME\platform-tools"; $front += "$env:ANDROID_HOME\cmdline-tools\latest\bin" }
if ($env:GRADLE_HOME)   { $front += "$env:GRADLE_HOME\bin" }
if ($front.Count -gt 0) { $env:PATH = (($front + ($env:PATH -split ';' | Where-Object { $_ -and $front -notcontains $_ })) -join ';') }

# Report
"JAVA_HOME    = $env:JAVA_HOME"
"ANDROID_HOME = $env:ANDROID_HOME"
"GRADLE_HOME  = $env:GRADLE_HOME"

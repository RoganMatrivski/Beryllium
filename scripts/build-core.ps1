# Builds beryllium-core for Android and copies the outputs into the :core module.
# Usage: pwsh scripts/build-core.ps1 [-CorePath <path to beryllium-core checkout>]
param(
    [string]$CorePath = $(if ($env:BERYLLIUM_CORE) { $env:BERYLLIUM_CORE } else { 'C:\gitrepos\rust\beryllium-core-sync' })
)
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot

if (-not (Test-Path (Join-Path $CorePath 'boltffi.toml'))) { throw "No boltffi.toml in '$CorePath'. Pass -CorePath or set BERYLLIUM_CORE." }
if (-not (Get-Command boltffi -ErrorAction SilentlyContinue)) { throw "boltffi CLI not on PATH; install the version matching the core crate's boltffi dependency." }

# Android SDK + NDK: from the environment when set (CI), else local.properties + newest NDK.
if ($env:ANDROID_HOME -and $env:ANDROID_NDK_HOME) {
    $sdk = $env:ANDROID_HOME
    $ndk = Get-Item $env:ANDROID_NDK_HOME
} else {
    $props = Join-Path $root 'local.properties'
    if (-not (Test-Path $props)) { throw "local.properties not found; open the project in Android Studio once, or set ANDROID_HOME and ANDROID_NDK_HOME." }
    $sdkLine = Select-String -Path $props -Pattern '^sdk\.dir=' | Select-Object -First 1
    if (-not $sdkLine) { throw "sdk.dir missing from local.properties." }
    $sdk = ($sdkLine.Line -replace '^sdk\.dir=', '') -replace '\\\\', '\' -replace '\\:', ':'
    $ndk = Get-ChildItem (Join-Path $sdk 'ndk') -Directory -ErrorAction SilentlyContinue |
        Sort-Object { [version]$_.Name } | Select-Object -Last 1
    if (-not $ndk) { throw "No NDK under '$sdk/ndk'. Install one via SDK Manager." }
    $env:ANDROID_HOME = $sdk
    $env:ANDROID_NDK_HOME = $ndk.FullName
}
Write-Host "SDK: $sdk`nNDK: $($ndk.Name)`nCore: $CorePath"

Push-Location $CorePath
try {
    # The app supplies OkHttp as the transport, so the core's own reqwest client is left out.
    boltffi pack android --release --cargo-arg=--no-default-features
    if ($LASTEXITCODE -ne 0) { throw "boltffi pack android failed ($LASTEXITCODE)." }
} finally { Pop-Location }

$dist = Join-Path $CorePath 'dist/android'
$pkgDir = 'id/my/rgmtrv/beryllium/core'
$srcKt = Join-Path $dist "kotlin/$pkgDir"
if (-not (Get-ChildItem $srcKt -Filter *.kt -ErrorAction SilentlyContinue)) { throw "No generated Kotlin in '$srcKt'; check [targets.android.kotlin] package in boltffi.toml." }

$jniDst = Join-Path $root 'core/src/main/jniLibs'
$ktDst = Join-Path $root "core/src/main/java/$pkgDir"
foreach ($d in $jniDst, $ktDst) {
    if (Test-Path $d) { Remove-Item -Recurse -Force $d }
    New-Item -ItemType Directory -Force $d | Out-Null
}
Copy-Item -Recurse (Join-Path $dist 'jniLibs/*') $jniDst
Copy-Item (Join-Path $srcKt '*.kt') $ktDst

$abis = (Get-ChildItem $jniDst -Recurse -Filter *.so).Directory.Name -join ', '
Write-Host "Copied jniLibs ($abis) and bindings into :core."

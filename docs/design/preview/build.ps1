#requires -Version 7.3
param(
    [string]$Sdk = $(if ($env:ANDROID_HOME) { $env:ANDROID_HOME } else { "$env:LOCALAPPDATA/Android/Sdk" }),
    [string]$Output = "$PSScriptRoot/../../../build/LoopLog-Preview.apk"
)
$ErrorActionPreference = 'Stop'
$PSNativeCommandUseErrorActionPreference = $true
$bt = "$Sdk/build-tools/36.0.0"
$jar = "$Sdk/platforms/android-36/android.jar"
$key = "$HOME/.android/debug.keystore"
if (!(Test-Path $key)) { throw "Missing Android debug keystore at $key" }
$Output = [IO.Path]::GetFullPath($Output, $PWD.Path)
New-Item -ItemType Directory -Force (Split-Path $Output) | Out-Null
$work = New-Item -ItemType Directory -Path (Join-Path ([IO.Path]::GetTempPath()) ([guid]::NewGuid()))
Push-Location $work.FullName
try {
    New-Item -ItemType Directory assets,classes | Out-Null
    Copy-Item "$PSScriptRoot/../loop-demo.html" assets/index.html
    javac -encoding UTF-8 -classpath $jar -d classes "$PSScriptRoot/Preview.java"
    $classes = (Get-ChildItem classes -Filter *.class -Recurse).FullName
    & "$bt/d8.bat" --min-api 30 --lib $jar --output . @classes
    & "$bt/aapt2.exe" link -o preview.zip --manifest "$PSScriptRoot/AndroidManifest.xml" -I $jar -A assets
    jar uf preview.zip classes.dex
    & "$bt/zipalign.exe" -f 4 preview.zip aligned.apk
    & "$bt/apksigner.bat" sign --ks $key --ks-pass pass:android --out $Output aligned.apk
    & "$bt/apksigner.bat" verify $Output
    Write-Output $Output
} finally {
    Pop-Location
}

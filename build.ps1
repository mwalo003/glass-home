# Builds GlassHome.apk without Gradle: aapt2 -> javac -> d8 -> zipalign -> apksigner
$ErrorActionPreference = 'Continue'   # native tools write progress to stderr; exit codes are checked instead
$here  = $PSScriptRoot
# Point these at your own Android build-tools, android.jar (API 35) and JDK 17, or set the environment variables.
$tools = if ($env:GLASSHOME_TOOLS) { $env:GLASSHOME_TOOLS } else { 'C:\Users\Admin\.gemini\antigravity\scratch\android-build-tools' }
$bt    = if ($env:GLASSHOME_BUILD_TOOLS) { $env:GLASSHOME_BUILD_TOOLS } else { "$tools\android-15" }
$jar   = if ($env:GLASSHOME_ANDROID_JAR) { $env:GLASSHOME_ANDROID_JAR } else { "$tools\android-35\android.jar" }
$env:JAVA_HOME = if ($env:GLASSHOME_JDK) { $env:GLASSHOME_JDK } else { "$tools\jdk-17.0.21.1+2" }
$env:PATH = "$env:JAVA_HOME\bin;$bt;$env:PATH"

$out = "$here\out"
if (Test-Path $out) { Remove-Item -Recurse -Force $out }
New-Item -ItemType Directory -Force "$out\classes", "$out\dex" | Out-Null

function Invoke-Step($name, [scriptblock]$cmd) {
    & $cmd
    if ($LASTEXITCODE -ne 0) { throw "$name failed (exit $LASTEXITCODE)" }
}

Invoke-Step 'aapt2 compile' { & "$bt\aapt2.exe" compile --dir "$here\res" -o "$out\res.zip" }
Invoke-Step 'aapt2 link' { & "$bt\aapt2.exe" link -o "$out\unsigned.apk" -I $jar --manifest "$here\AndroidManifest.xml" `
    --min-sdk-version 26 --target-sdk-version 35 --version-code 2 --version-name 2.0 "$out\res.zip" }

$src = Get-ChildItem "$here\src" -Recurse -Filter *.java | ForEach-Object FullName
Invoke-Step 'javac' { & javac --release 11 -nowarn -encoding UTF-8 -cp $jar -d "$out\classes" $src }

$classes = Get-ChildItem "$out\classes" -Recurse -Filter *.class | ForEach-Object FullName
Invoke-Step 'd8' { & "$bt\d8.bat" --release --min-api 26 --lib $jar --output "$out\dex" $classes }

Push-Location "$out\dex"
Invoke-Step 'aapt add' { & "$bt\aapt.exe" add "$out\unsigned.apk" classes.dex | Out-Null }
Pop-Location

Invoke-Step 'zipalign' { & "$bt\zipalign.exe" -p -f 4 "$out\unsigned.apk" "$out\aligned.apk" }

$ks = "$here\glasshome.jks"
if (-not (Test-Path $ks)) {
    Invoke-Step 'keytool' { & keytool -genkeypair -keystore $ks -storepass glasshome -keypass glasshome -alias glasshome `
        -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Glass Home" 2>$null }
}
Invoke-Step 'apksigner' { & "$bt\apksigner.bat" sign --ks $ks --ks-pass pass:glasshome --key-pass pass:glasshome `
    --out "$here\GlassHome.apk" "$out\aligned.apk" }
Invoke-Step 'verify' { & "$bt\apksigner.bat" verify "$here\GlassHome.apk" }
Write-Host "Built $here\GlassHome.apk ($((Get-Item "$here\GlassHome.apk").Length) bytes)"

# Optional one-time TV setup for Glass Home over adb.
# Usage: ./setup-tv.ps1 -Tv 192.168.1.50:5555 [-Install] [-RaiseCvteScreensaverTimer]
param(
    [Parameter(Mandatory = $true)][string]$Tv,
    [switch]$Install,
    [switch]$RaiseCvteScreensaverTimer
)
$pkg = 'com.maxwel.glasshome'
adb connect $Tv | Out-Null
if ($Install) { adb -s $Tv install -r "$PSScriptRoot\GlassHome.apk" }

adb -s $Tv shell appops set $pkg SYSTEM_ALERT_WINDOW allow
adb -s $Tv shell pm grant $pkg android.permission.READ_MEDIA_IMAGES
adb -s $Tv shell mkdir -p /sdcard/Pictures/Screensaver
adb -s $Tv shell settings put secure screensaver_components "$pkg/.GlassDream"
adb -s $Tv shell settings put secure screensaver_default_component "$pkg/.GlassDream"
if ($RaiseCvteScreensaverTimer) { adb -s $Tv shell settings put system screen_saver_time 86400 }

Write-Host "Done. Press Home on the remote and pick Glass Home."

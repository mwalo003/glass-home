# Glass Home

A clean, minimal home-screen launcher for Android TV, with a rotating quote on the home screen and a photo screensaver. It's built without Gradle and the APK is about 50 KB.

![Home screen](docs/screenshots/home.png)

## Features

- **Home screen**: a greeting, a large clock and the date. A dock row and an app grid change the background colour to match the focused app. Pills at the top open Inputs, Wi-Fi/Ethernet and Settings.
- **Rotating quotes**: a new quote appears every 45 seconds, from a built-in list of about 40.
- **App management**: long-press a tile to move it or hide it. Hidden apps can be restored from the menu, and the order is saved.
- **Photo screensaver**: starts after 2 minutes idle on the home screen.
  - Full-screen photos with a slow zoom ("Ken Burns" effect), changing every 20 seconds.
  - The clock, date and a quote sit over a darkened corner so the text stays readable.
  - Photos come from any folder named `Screensaver`, on the TV's storage or a USB drive. Without one, it uses free landscape photos from [Picsum](https://picsum.photos).
  - Offline with no photos, it falls back to drifting colour glows.
  - It's also registered as a system Daydream/screensaver.
- **Opens on boot**: a boot receiver brings Glass Home up after a cold start. This is for TVs whose firmware opens its own launcher instead of the default home app.
- D-pad navigation throughout, with a launcher menu: long-press the **Settings** pill.

| Launcher menu | Screensaver |
|---|---|
| ![Menu](docs/screenshots/menu.png) | ![Screensaver](docs/screenshots/screensaver-1.jpg) |

![Screensaver](docs/screenshots/screensaver-2.jpg)

## Install

1. Build the APK (see below), or download it from the Releases page.
2. Turn on **Developer options → USB/Network debugging** on the TV, then:

```powershell
adb connect <tv-ip>:5555
adb install -r GlassHome.apk
```

3. Press **Home** and choose Glass Home, or open it from the app list. Then use the menu's *Choose Default Home*.

### Optional TV setup

`setup-tv.ps1` runs these steps for you: `./setup-tv.ps1 -Tv 192.168.1.50:5555`.

```powershell
# Allow Glass Home to come to the front after boot (needed on firmware that launches its own home app)
adb shell appops set com.maxwel.glasshome SYSTEM_ALERT_WINDOW allow
# Let the screensaver read your own photos
adb shell pm grant com.maxwel.glasshome android.permission.READ_MEDIA_IMAGES
adb shell mkdir -p /sdcard/Pictures/Screensaver
# Register Glass Home as the system screensaver
adb shell settings put secure screensaver_components com.maxwel.glasshome/.GlassDream
```

Some TVs (e.g. CVTE-based models) run their own screensaver on a timer. If it covers Glass Home's screensaver, raise that timer:

```powershell
adb shell settings put system screen_saver_time 86400
```

> ⚠️ **Don't disable the TV's firmware or system apps** (`pm disable-user`) to get rid of the stock launcher. On some TVs this stops the TV booting past its logo. Use the boot receiver and the appop above instead.

### Adding your own photos

Copy pictures into a folder called `Screensaver`, either on the TV's storage or on a USB drive plugged into the TV:

```powershell
adb push my-photo.jpg /sdcard/Pictures/Screensaver/
```

## Build

There's no Gradle. `build.ps1` runs `aapt2 → javac → d8 → zipalign → apksigner` directly. You need:

- Android **build-tools** (aapt2, aapt, d8, zipalign, apksigner)
- `android.jar` for **API 35**
- **JDK 17**

Point the script at them with environment variables, then run it:

```powershell
$env:GLASSHOME_BUILD_TOOLS = "C:\Android\build-tools\35.0.0"
$env:GLASSHOME_ANDROID_JAR = "C:\Android\platforms\android-35\android.jar"
$env:GLASSHOME_JDK         = "C:\Program Files\Eclipse Adoptium\jdk-17"
./build.ps1
```

On the first build the script generates a local signing key (`glasshome.jks`). The key is git-ignored; keep it, because updates must be signed with the same key.

## Project layout

```
AndroidManifest.xml
build.ps1                     build script (no Gradle)
setup-tv.ps1                  optional adb setup for a TV
src/com/maxwel/glasshome/
  MainActivity.java           launcher UI: header, quotes, dock, grid, menu, idle timer
  ScreensaverView.java        photo slideshow + clock + quote
  ScreensaverActivity.java    full-screen screensaver host
  GlassDream.java             system DreamService wrapper
  BootReceiver.java           brings the launcher up after boot
res/                          vector icons, banner, theme
```

## Compatibility

- Android 8.0+ (minSdk 26), targets Android 15 (API 35)
- Tested on a 1080p CVTE/HiSilicon Android 15 TV

## Credits

- The layout is inspired by [CleanYourTV](https://github.com/Gathin23/cleanyourtv).
- Online screensaver photos come from [Lorem Picsum](https://picsum.photos) (Unsplash images).

## License

[MIT](LICENSE)

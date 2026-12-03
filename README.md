# Blnd TV launcher

A light, fast home screen for Android TV / Google TV (made for a TCL TV).

- Clock and date at the top, Settings button on the right
- Favorites row with big tiles (uses each app's TV banner when it has one)
- All apps grid
- Hold OK on any app to add it to or remove it from Favorites
- MyTV, YouTube, Netflix, Shahid and Prime Video go into Favorites automatically the first time

## Build (free, on GitHub)
1. Create a new repository on github.com and upload everything in this folder,
   including the hidden `.github` folder (on a Mac press Cmd+Shift+. in Finder to see it).
2. Open the repository's **Actions** tab and wait for "Build launcher APK" to finish (about 3 minutes).
3. Open the finished run and download **BlndTV-launcher** (a zip with `app-debug.apk` inside).

## Install on the TV
    adb install app-debug.apk

## Make it the home screen (Google TV / Android TV)
Android TV keeps its own home screen, so turn the stock one off:

    adb shell pm list packages | grep -i launcher
    adb shell pm disable-user --user 0 <stock launcher package>

To undo at any time:

    adb shell pm enable <stock launcher package>

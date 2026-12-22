# SpeedMate AU — Android app (Kotlin + Jetpack Compose)

A standalone Android replica of the **SpeedMate AU** driving companion (modeled on firmware 1.5.3 / device 2.1.0). This is an Android app you install on a phone. It is not a website.

## Download the APK

1. Open the **Actions** tab of this repository.
2. Run **Build SpeedMate AU Android APK** (it also runs on every push to `main`).
3. Download the **SpeedMateAU-debug-apk** artifact and unzip `app-debug.apk`.
4. On the phone, allow installs from your browser or file manager, then open the APK.

You can also open this folder in Android Studio (JDK 17) and use **Build → Build APK(s)**. The debug APK lands at `app/build/outputs/apk/debug/app-debug.apk`.

## What it does

- **Drive screen**: Australian speed-limit sign (the limit, not your speed), GPS speed, light bar, school-zone and camera cards. Material 3, and it follows the system light/dark theme (or a forced Light / Dark choice in Settings).
- **Sounds**: modes All sounds / Speeding alerts / Dangerous only. Alert styles are Chime, Double beep, Radar pulse, Bell, Tone, and Spoken — not only a frequency slider. **Test** on the drive screen and **Test sound** in Settings play the current style. Camera speeding warnings still play at full alarm volume.
- **Battery**: GPS does not start just because location permission was granted. In Settings, turn on **Wake with** for a paired car. Connecting that Bluetooth device starts GPS and alerts; disconnecting stops them. **Demo** still runs the Hornsby sample route with no car.
- **Cameras**: 22 December 2026 database in `nsw_geodb.json`. Fixed, red-light and average-speed points from OpenStreetMap (ODbL) plus Transport for NSW GPS lists (CC BY). Mobile sites published only as a street name are not plotted.

Driver aid only. Posted signs, roadworks limits, and police directions always win.

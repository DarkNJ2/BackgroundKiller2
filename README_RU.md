# Background Killer — alpha source project

Android Studio project (Kotlin) using Shizuku UserService and `am force-stop`.

## Important status

This is an **alpha implementation scaffold**, not a tested APK. It must be built and tested on the target Xiaomi 13 / HyperOS version before daily use.

## Build

1. Open this folder in Android Studio (Jellyfish or newer).
2. Allow Gradle sync and install Android SDK 35.
3. Build > Build APK(s).
4. Install the debug APK.
5. Install and start Shizuku; on Android 11+ start it using Wireless debugging.
6. Open Background Killer and grant Shizuku permission.

## Current limitations to resolve before release

- The app list currently displays non-system apps and lets you select them, but persistent selection storage and the automatic screen-off selection UI still need to be connected. Manual stop works from the current selection.
- `AutoStopService` is a foreground service and displays a permanent notification while enabled. HyperOS may still restrict it; allow Background Killer autostart and set its battery mode to unrestricted.
- ADB/Shizuku permissions vary by Android build. `am force-stop` should be verified on this phone.
- Force-stop blocks ordinary package self-start until the package is explicitly launched, but system/OEM privileged actions and user-visible notification delivery are affected. Do not select messengers, alarms, health, navigation, VPN, banking or security apps if you rely on their background work.
- The protected package list is a conservative starter list, not a complete universal system-package classifier. Expand it and add a confirmation screen before public release.

## Shizuku dependency

Uses Shizuku API/provider 13.1.5. See https://github.com/RikkaApps/Shizuku-API

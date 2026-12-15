# DroidLauncher

A minimalist, text-first Android home screen for personal use (sideloaded, not on the Play Store).
Scope and decisions live in the project's scope doc.

## Status

First skeleton:

- Registers as a home app (`HOME` intent filter) and offers to become the default through `RoleManager`.
- Home screen with a large clock (tap opens alarms) and the date.
- Weather: condition symbol and temperature from Open-Meteo (no key, the launcher's only network
  request), refreshed every 30 minutes while the line is on. Uses approximate location rounded
  to about 1 km, or a fixed city searched in settings. °C or °F.
- Next event: the next timed event left today from the system calendar (tap opens it). Needs
  calendar access, asked for when the line is turned on in settings.
- Notification preview: the single most recent notification (app, age, sender, first line).
  Tap opens it, swipe sideways dismisses it. Needs Notification access, opened from settings.
  On a sideloaded install Android may first ask you to "Allow restricted settings" in App info.
- Up to 9 favorite apps, added and removed by long press.
- A–Z rail on the right edge: touching it swaps the favorites for the full app list in place,
  dragging jumps between letters with a haptic tick, and the star returns to favorites.
- Long press on an app: add or remove favorite, app info, uninstall.
- Long press on empty space opens settings: show or hide each home element, 12 or 24 hour clock.

## Stack

Kotlin, Jetpack Compose (Material 3), Preferences DataStore, Gradle version catalog.
Minimum Android 15 (API 35), target Android 16 (API 36), package `com.xuyuanlah.droidlauncher`.

## Build

Needs JDK 17 or newer and the Android SDK (Android Studio sets this up).

```sh
./gradlew assembleDebug          # APK in app/build/outputs/apk/debug/
./gradlew installDebug           # install on a connected phone
./gradlew testDebugUnitTest      # unit tests
```

GitHub Actions builds every pull request and uploads the debug APK as a workflow artifact.

After installing, press Home and pick DroidLauncher, or open it and long press empty space,
then "Set DroidLauncher as the default home app".

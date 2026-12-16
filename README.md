# DroidLauncher

A minimalist, text-first Android home screen for personal use (sideloaded, not on the Play Store).
Scope and decisions live in the project's scope doc.

## Status

First skeleton:

- Registers as a home app (`HOME` intent filter) and offers to become the default through `RoleManager`.
- Home screen with a large clock (tap opens alarms) and the date.
- Weather: condition symbol and temperature from Open-Meteo (no key, the launcher's only network
  request), refreshed every 30 minutes while the line is on. Uses approximate location rounded
  to about 1 km, or a fixed city searched in settings. °C or °F. Tapping it opens the forecast in
  your weather app (picked automatically by name, or chosen in Settings > Weather), or a web
  forecast when no weather app is installed.
- Next event: the next timed event left today from the system calendar (tap opens it). Needs
  calendar access, asked for when the line is turned on in settings.
- Notification preview: the single most recent notification (app, age, sender, first line), from
  the apps you allow in settings.
  Tap opens it, swipe sideways dismisses it. Needs Notification access, opened from settings.
  On a sideloaded install Android may first ask you to "Allow restricted settings" in App info.
- Up to 9 favorite apps, added and removed by long press.
- A–Z rail on the right edge: touching it swaps the favorites for the full app list in place,
  dragging jumps between letters with a haptic tick, and the star returns to favorites. The gear
  under # opens settings when you lift your finger on it. While you drag, the letters near your
  finger swell and bow out in a wave and a bubble shows the current letter (Settings > A-Z rail).
- Motion: the clock and favorites fade and rise in when you come back home, rows press in softly
  when tapped, and long lists fade out at the edges.
- Long press on an app: favorite, move up or down (favorites), rename, hide, app info, uninstall.
- Reorder favorites: hold an app or folder on the home screen and drag it up or down; let go to
  save. Holding without moving opens the menu as before.
- Music player (off by default, Settings > Music player): a card with the blurred album cover
  behind it, cover, title, artist and album, a progress bar (tap to seek), and previous,
  play/pause and next. Tap the title to open the music app. Uses the same Notification access as
  the preview.
- Lyrics (off by default): synced lyrics from LRCLIB (lrclib.net), looked up by title, artist,
  album and length, scroll line by line under the player; tap them for the full lyrics and tap a
  line to jump there. Coverage is good for popular songs and patchy for obscure or new ones.
- Folders: long press an app, Add to folder. Folders sit at the top of the A-Z list, open as a
  popup, and can be added to favorites. Manage them in Settings, Folders.
- Screen time nudges (off by default, Settings > Screen time nudges): mark apps as distracting
  (there or by long press). Opening one shows a short pause with a breathing circle and your time
  in it today (from Usage access), then Go back, or Open once the pause ends (1 to 15 seconds).
- App widget (Settings > App widget): one optional home screen widget from any installed app, such as a
  calendar or to-do list, under the favorites. Change its height or remove it there.
- Custom widgets (Settings > Custom widgets): design your own clock (digital, stacked, analog),
  weather, battery (ring, bar, number), calendar (today, agenda, month) and note widgets: font,
  text size, alignment, color, card or outline background, corners. They sit on a 4-column grid
  where Custom widgets is in Home screen > Order. Long press one on the home screen to arrange:
  drag to move, pull the corner dot to resize (others slide out of the way), tap to design.
- Hidden apps leave the A-Z list but still come up in search, and open from Settings, Hidden apps.
- Swipe up opens app search (accent-insensitive, Enter launches the top match); swipe down opens
  the notification shade; double tap locks once the accessibility service is on.
- Themes (first entry in settings): create a theme step by step (wallpaper, app icons including
  per-app icons from any installed pack or a photo, clock preset, font, colors, global settings
  like hiding the status bar and dimming), save it with a name, and apply, edit, rename or delete
  saved themes. Clock presets live in `data/ClockPresets.kt`; append one there to add more.
  - Gallery: ten built-in themes with live previews (apply, or copy into your themes to edit).
    They live in `data/BuiltInThemes.kt`; append one there to add more.
  - Theme files: share a saved theme through the share sheet or save it as a `.dltheme` file, and
    import one with "Import a theme file". The file (a zip, format in `data/ThemeArchive.kt`) holds
    the look, its picture, per-app icons and any imported or Google fonts it uses; never favorites,
    layout or gestures.
- Long press on empty space opens settings, one page per section:
  - Home screen: show, hide and reorder elements; left, center or right; distance from top; row spacing.
  - Clock and date: 12 or 24 hour, seconds, single line or stacked, date format.
  - Fonts: 3 system and 9 bundled fonts (SIL OFL, licenses in `assets/font_licenses.txt`), plus
    your own .ttf or .otf files; separate font, size and weight for clock, info lines and labels.
  - Colors and theme: light, dark or follow system; text and accent colors; accent from wallpaper.
  - Background: system wallpaper, a picked image (blur, dim), a solid color or a gradient. The dim
    is glossy by default (a sheen across the top, deeper at the bottom) or flat.
  - Favorites and app list: 1 to 9 slots, labels and icons on or off, A-Z or most-used order, hidden apps.
  - A-Z rail: left or right, letter size, wave effect, a soft haptic tick and an optional quiet
    click per letter, always visible or only while touched.
  - App icons: system, monochrome (each app's themed layer in the text color), an installed Nova or
    ADW icon pack, or none; size and shape. Long press an app, Change icon, to use your own picture.
  - Gestures: swipe up, down, left, right and double tap can each search, open the A-Z list, open
    notifications, lock the screen, open settings, open an app, or do nothing. Locking uses the
    optional "DroidLauncher gestures" accessibility service, which reads nothing on screen.
  - Backup and restore: every setting saved to or restored from a text file you choose.

## Stack

Kotlin, Jetpack Compose (Material 3), Preferences DataStore, Gradle version catalog. No other libraries:
weather uses `HttpURLConnection` and `org.json`; the look is stored as `key=value` lines (`StyleCodec`).
Minimum Android 15 (API 35), target Android 16 (API 36), package `com.xuyuanlah.droidlauncher`.

## Build

Needs JDK 17 or newer and the Android SDK (Android Studio sets this up).

```sh
./gradlew assembleDebug          # APK in app/build/outputs/apk/debug/
./gradlew installDebug           # install on a connected phone
./gradlew testDebugUnitTest      # unit tests
```

GitHub Actions builds every pull request and uploads the debug APK as a workflow artifact.

After installing, open DroidLauncher: a welcome card offers to make it your home app. You can also
press Home and pick it, or long press empty space and use the button at the top of settings.

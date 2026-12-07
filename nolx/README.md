# NOLX Launcher

A home screen for Android 10 and newer, built for the Pixel 9 Pro (Android 16/17).
Almost everything can be changed: themes, layout, the app drawer, icons and gestures.

## Install

There are two editions of the same app. They share one ID and signing key, so either installs over the other and your settings carry over.

| | Standard: `NOLX-v1.x.apk` | Full: `NOLX-v1.x-full.apk` |
|---|---|---|
| Installs straight from the download | Yes | No, Play Protect blocks it (see below) |
| Themes, home blocks, drawer layouts, icons, search, widgets, hide/rename | Yes | Yes |
| Swipe gestures (drawer, notifications, quick settings, search, apps, flashlight…) | Yes | Yes |
| Music card and notification dots | No | Yes |
| Double-tap to lock, recent apps, screenshot, power menu | No | Yes |

Why: Google Play Protect blocks any downloaded app that includes an **accessibility service** or a **notification listener** ("App blocked to protect your device"). Full needs both. Standard leaves them out.

1. On your phone, open the repo's **Releases** page (signed in to GitHub, since the repo is private) and download the newest `NOLX-v1.x.apk`.
   It's also on the branch as `nolx/release/NOLX.apk`, with `NOLX-full.apk` next to it.
2. Open the APK. If Android asks, allow your browser (or Files) to **install unknown apps**.
3. Press the **Home** button. When asked, pick **NOLX** and choose **Always**.
   You can also open NOLX and tap **Make NOLX your home screen**. If no prompt appears, go to Settings, then Apps, then Default apps, then Home app.

New versions install over the old one and keep your settings.
The `-debug` APK on each release is a slower fallback of the standard edition. Use it only if the main APK doesn't open.

### Installing the Full edition

1. Open the **Play Store**, tap your profile picture, then **Play Protect**, then the **gear** icon (top right).
2. Turn off **Scan apps with Play Protect**.
3. Install `NOLX-v1.x-full.apk`. It goes over the standard edition, and your settings stay.
4. Turn **Scan apps with Play Protect** back on.

Or, from a computer: `adb install -r NOLX-v1.x-full.apk`.

Then open the **NOLX** app (settings), go to **Permissions & setup**, and turn on:

| Feature | Needs |
|---|---|
| Music card (play/pause/skip, album art), notification dots | **Notification access** for NOLX |
| Double-tap to lock, recents, screenshot, power menu gestures | **Accessibility**: NOLX Gestures |

Android blocks these settings for sideloaded apps at first. If a switch is greyed out:
Settings, then Apps, then NOLX, then the **⋮** menu (top right), then **Allow restricted settings**.
Then turn the switch on again.

## What you can change

**Design styles** (NOLX settings, then **Design style**)
Complete looks that switch the theme, home layout, icons, app drawer and wallpaper in one tap. Your previous setup is saved, and Backup can bring it back.

| Style | Look |
|---|---|
| Neon HUD | Cyberpunk dashboard with live system stats |
| Island | iPhone style: date/time widget card, 4×4 app grid, small search pill, frosted glass dock, App Library-style folders |
| Pixel | Material You: date at a glance, app row, dock, search bar with mic |
| Dot Matrix | Black and white, dot-matrix clock, text app list, one red dot |
| Metro | Flat colour tiles in big and small sizes |
| Tactical | Amber military display with brackets |
| Retro Wave | 80s sunset and neon grid |
| Frosted | Soft glass panels over colour |
| Carbon | Race dashboard: big clock, gauge rings, red accents |
| Minimal | Just text |
| Light | Bright paper look with black type |

**Wallpapers** (NOLX settings, then **Wallpapers**)
- 23 wallpapers drawn for NOLX, two or three for each theme, at the Pixel 9 Pro's full resolution.
- With **Match wallpaper to theme** on (the default), changing the theme or style also changes the wallpaper. Turn it off to keep your own.
- Optionally set them on the lock screen too, or use your own picture.


**Look**
- 8 themes: Neon Cyberpunk, Tactical HUD, Frosted Glass, Retro Wave, Crimson Carbon, Minimal Mono, Minimal Light, and Material You (colours from your wallpaper).
- Any accent colour, a choice of fonts, wallpaper dimming, and animated backgrounds: scanlines, grid, aurora, particles, rain.
- UI scale and screen margins.

**Home screen**
- Built from blocks you can add, remove, reorder and style: clock (7 styles, including analog, words and 7-segment), date, greeting, search bar, system stats, music (Full), favourites, quick actions, note, any Android widget, dock, and spacers.
- 5 starting presets: HUD, Minimal, Classic, Focus, Music.
- Long-press empty space to edit the home screen. Long-press a block to change or move it.

**App drawer**
There's no endless vertical list unless you want one:
- **Horizontal pages**: swipe sideways through pages of apps (default).
- **Category folders**: smart folders such as Social, Games and Media.
- **Category tabs**: one swipeable page per category.
- **A–Z columns**: alphabetical, scrolling sideways.
- **Vertical grid** and **Text list**, if you want those after all.

Every layout has fuzzy search (type initials like `ig` for Instagram), a calculator (`12*8`), web and Play Store search, and suggested apps.

**Apps**
- Long-press any app for its shortcuts, plus: add to dock or favourites, rename, change category, hide, app info, uninstall.
- Hidden apps can be shown again in NOLX settings under **Hidden & renamed apps**.

**Icons**
- Styles: original, themed (tinted), neon outline, mono.
- Shapes: system, squircle, circle, rounded, square, hexagon, teardrop.
- Adjustable size, notification dots (Full), and support for icon packs from the Play Store.

**Gestures**
Swipe up, down, left, right, and double-tap can each do any of these: open the drawer, search, notifications, quick settings, flashlight, camera, assistant, any app, and more. The Full edition adds lock, recents, screenshot and power menu.

**Backup**
Save and restore all settings as a file, and undo the last big change (such as a preset or reset).

## Safety net

If NOLX crashes twice right after starting, it resets to default settings, keeps your old settings as a backup, and tells you.
The crash report is shown in NOLX settings under **About & crash reports**.

## Build it yourself

```
cd nolx
./gradlew assembleStandardRelease   # app/build/outputs/apk/standard/release/
./gradlew assembleFullRelease       # app/build/outputs/apk/full/release/
./gradlew testStandardDebugUnitTest testFullDebugUnitTest
```

Needs JDK 21 and Android SDK platform 37.2.
Each push to `nolx/**` builds a GitHub release automatically (`.github/workflows/nolx.yml`).

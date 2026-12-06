# NOLX Launcher

A home screen for Android 10 and newer, built for the Pixel 9 Pro (Android 16/17).
Almost everything can be changed: themes, layout, the app drawer, icons and gestures.

## Install

1. On your phone, open the repo's **Releases** page (signed in to GitHub, since the repo is private) and download the newest `NOLX-v1.x.apk`.
   You can also download `nolx/release/NOLX.apk` straight from the branch.
2. Open the APK. If Android asks, allow your browser (or Files) to **install unknown apps**.
3. Press the **Home** button. When asked, pick **NOLX** and choose **Always**.
   You can also open NOLX and tap **Make NOLX your home screen**. If no prompt appears, go to Settings, then Apps, then Default apps, then Home app.

New versions install over the old one and keep your settings.
The `-debug` APK on each release is a slower fallback. Use it only if the main APK doesn't open.

## Turn on the extra features (optional)

Open the **NOLX** app (settings), then **Permissions & setup**:

| Feature | Needs |
|---|---|
| Music card (play/pause/skip, album art), notification dots | **Notification access** for NOLX |
| Double-tap to lock, recents, quick settings, screenshot, power menu gestures | **Accessibility**: NOLX Gestures |

Android blocks accessibility for sideloaded apps at first. If the switch is greyed out:
Settings, then Apps, then NOLX, then the **⋮** menu (top right), then **Allow restricted settings**.
Then turn on the accessibility switch again.

## What you can change

**Look**
- 8 themes: Neon Cyberpunk, Tactical HUD, Frosted Glass, Retro Wave, Crimson Carbon, Minimal Mono, Minimal Light, and Material You (colours from your wallpaper).
- Any accent colour, a choice of fonts, wallpaper dimming, and animated backgrounds: scanlines, grid, aurora, particles, rain.
- UI scale and screen margins.

**Home screen**
- Built from blocks you can add, remove, reorder and style: clock (7 styles, including analog, words and 7-segment), date, greeting, search bar, system stats, music, favourites, quick actions, note, any Android widget, dock, and spacers.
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
- Adjustable size, notification dots, and support for icon packs from the Play Store.

**Gestures**
Swipe up, down, left, right, and double-tap can each do any of these: open the drawer, search, notifications, quick settings, lock, recents, screenshot, power menu, flashlight, camera, assistant, any app, and more.

**Backup**
Save and restore all settings as a file, and undo the last big change (such as a preset or reset).

## Safety net

If NOLX crashes twice right after starting, it resets to default settings, keeps your old settings as a backup, and tells you.
The crash report is shown in NOLX settings under **About & crash reports**.

## Build it yourself

```
cd nolx
./gradlew assembleRelease        # app/build/outputs/apk/release/app-release.apk
./gradlew testDebugUnitTest      # logic tests and screenshot smoke tests (Robolectric)
```

Needs JDK 21 and Android SDK platform 37.2.
Each push to `nolx/**` builds a GitHub release automatically (`.github/workflows/nolx.yml`).

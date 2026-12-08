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
| Island, edge panel, camera ring, edge lighting over other apps | Yes | Yes, and the small island can be tapped |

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
| iPhone | Dynamic Island around the camera, Calendar and Clock widgets, 4-wide app grid with Liquid Glass icons, sideways pages (Today view on the left, pages of apps, App Library on the right), a Search pill that turns into page dots while you swipe, and a frosted dock |
| Galaxy | Samsung One UI: big light clock and date, a row of apps, Google-style search bar, page dots, a dock on every page, sideways app pages, and a frosted app drawer with search at the bottom |
| Pixel | Material You: date at a glance, app row, dock, search bar with mic, sideways pages |
| Dot Matrix | Black and white, dot-matrix clock, text app list, one red dot |
| Metro | Flat colour tiles in big and small sizes |
| Tactical | Amber military display with brackets |
| Retro Wave | 80s sunset and neon grid |
| Frosted | Soft glass panels over colour |
| Carbon | Race dashboard: big clock, gauge rings, red accents |
| Minimal | Just text |
| Light | Bright paper look with black type |

**Wallpapers** (NOLX settings, then **Wallpapers**)
- 25 wallpapers drawn for NOLX, two or three for each theme, at the Pixel 9 Pro's full resolution.
- With **Match wallpaper to theme** on (the default), changing the theme or style also changes the wallpaper. Turn it off to keep your own.
- **Lock screen matches** (on by default) puts the same wallpaper on the lock screen. The Pixel's lock screen clock then takes its colours from it. Android doesn't let any app change the lock screen clock or layout itself, so the wallpaper is the part a launcher can match.
- After updating from v1.3, NOLX copies your current NOLX wallpaper to the lock screen once by itself.

**Home pages** (NOLX settings, then **Home pages**)
- Swipe sideways between home pages before swiping up for all apps. On by default in the iPhone, Galaxy and Pixel styles, and available in every style.
- Pages: an optional **Today** page on the left for widgets, your main page, up to 8 pages filled with the rest of your apps (most used, A–Z or newest first), and an optional iPhone-style **App Library** at the end.
- Any block can be kept on every page (like the dock or search pill) with **Keep on every page**.
- Long-press an app on a page and choose **Remove from home pages** to keep it in the drawer only.
- Pressing Home takes you back to the main page.

**Dynamic Island** (NOLX settings, then **Look**)
- A black pill around the front camera, like the iPhone's. It grows for music (album art and sound bars in Full, a "playing" pill in Standard), "Charging" when you plug in, low battery, silent/vibrate/ring changes, headphones connecting, and the torch. Tap it to expand: music gets play, pause and skip. A new song opens it for a few seconds.

**Control panel** (NOLX settings, then **Show in other apps**)

The iPhone and Galaxy styles replace Android's pull-down panel with their own, drawn like the real phones and sized from them:

| | iPhone | Galaxy |
|---|---|---|
| Swipe down near the top-right corner | **Control Center**: connectivity group, Now Playing, rotation lock, silent mode, tall brightness and volume sliders, Focus, flashlight, timer, calculator, camera, screen mirroring | **Quick panel**: Wi-Fi and Bluetooth buttons, 8 round toggles, brightness and volume sliders, media, Nearby devices, Home, Smart View, Modes |
| Swipe down anywhere else | **Notification Center**: date, big clock, your notifications, flashlight and camera | **Notifications**: time and date, your notifications, Clear (swipe sideways to switch to the Quick panel) |

- On the home screen it works in both editions. In other apps it needs NOLX Full with NOLX gestures (accessibility) on, because only that can draw over the status bar. A swipe right at the camera still opens Android's own panel.
- Tap a notification to open it, swipe it sideways to clear it. Listing notifications needs notification access (Full); Standard shows a button to Android's notifications instead.
- Flashlight, volume, silent mode and media controls work straight away. Brightness and rotation ask once for **Modify system settings**, and Do Not Disturb asks for its own access.
- Android only lets the system switch Wi-Fi, Bluetooth, mobile data, airplane mode and location, so those buttons show their state and open Android's small panel for them.
- Pick **Android's own** to keep the normal Pixel panel.

**Show in other apps** (NOLX settings, then **Show in other apps**)

Your theme keeps going after you open an app. Each style switches on its own features, in its theme's colours. You can turn each one on or off:

| Feature | What it does | Styles that use it |
|---|---|---|
| Dynamic Island | The island above, in every app | iPhone |
| Edge panel | A slim handle on the side of the screen. Tap it or swipe in for up to 10 favourite apps. Pick the side, height and apps | Galaxy, Metro |
| Camera ring | A battery ring around the front camera: glowing for neon themes, dots for Dot Matrix, tick marks for Tactical. Spins while charging, red when low | Neon HUD, Dot Matrix, Tactical, Retro Wave, Carbon |
| Edge lighting | The screen edges glow when you plug in, and for new notifications (Full) | Neon HUD, Galaxy, Retro Wave, Carbon |

They need one permission, **Display over other apps**, in both editions. Play Protect doesn't block it. NOLX asks when you pick a style that uses these features. If the switch is greyed out ("Restricted setting"): open NOLX's app info, tap ⋮ (top right), then **Allow restricted settings**, and try again.

They hide in landscape and (optional) in full-screen apps such as videos and games.

On Android, apps can't draw over the status bar, so in Standard the small island can't be tapped: tapping there pulls down notifications. It opens by itself when something happens, and the open island can be tapped. In Full, with **NOLX gestures** (accessibility) on, everything is drawn above the status bar and can be tapped.


**Look**
- 12 themes: Neon Cyberpunk, Island (iPhone), One UI (Samsung), Dot Matrix, Metro Tiles, Tactical HUD, Frosted Glass, Retro Wave, Crimson Carbon, Minimal Mono, Minimal Light, and Material You (colours from your wallpaper).
- Any accent colour, a choice of fonts, wallpaper dimming, and animated backgrounds: scanlines, grid, aurora, particles, rain.
- UI scale and screen margins.

**Home screen**
- Built from blocks you can add, remove, reorder and style: clock (10 styles, including analog, words, 7-segment, iPhone Calendar + Clock widgets and the Samsung big clock), date, greeting, search bar, system stats, music (Full), favourites, quick actions, note, any Android widget, dock, and spacers.
- Starting presets: HUD, Minimal, Classic, Focus, Music, Island (iPhone), One UI (Samsung), Pixel, Dot matrix, Metro and Race.
- Long-press empty space to edit the home screen. Long-press a block to change or move it.

**App drawer**
There's no endless vertical list unless you want one:
- **Horizontal pages**: swipe sideways through pages of apps (default).
- **Category folders**: smart folders such as Social, Games and Media.
- **Category tabs**: one swipeable page per category.
- **A–Z columns**: alphabetical, scrolling sideways.
- **App Library**: iPhone-style smart groups. Tap a big icon to open the app, or the small ones to see the whole group.
- **Vertical grid** and **Text list**, if you want those after all.

Every layout has fuzzy search (type initials like `ig` for Instagram), a calculator (`12*8`), web and Play Store search, and suggested apps.

**Apps**
- Long-press any app for its shortcuts, plus: add to dock or favourites, rename, change category, hide, app info, uninstall.
- Hidden apps can be shown again in NOLX settings under **Hidden & renamed apps**.

**Icons**
- Styles: original, themed (tinted), neon outline, mono, and iPhone-style Liquid Glass and Clear glass.
- Shapes: system, iPhone, Galaxy, squircle, circle, rounded, square, hexagon, teardrop.
  - **iPhone** is Apple's smooth "continuous" corner, with the corner taking up 26.2% of the icon, as on iOS 26.
  - **Galaxy** is Samsung's One UI rounded square (a superellipse with exponent 2.71).
- Adjustable size, notification dots (Full), and support for icon packs from the Play Store.
- **Real phone proportions** (Settings → Icons): the iPhone and Galaxy styles size and space everything as a share of your screen width, using measurements from real phones. You can turn it off to set the size yourself.

  | | iPhone (iOS 26) | Galaxy (One UI 8.5) |
  |---|---|---|
  | Icon width | 15.9% of the screen | 16% of the screen |
  | Grid | 4 columns, 25.2% row spacing | 4 columns, 26% row spacing |
  | Labels | 12 sp | 11.5 sp |
  | Widgets | Two small square widgets, each 2 rows tall, names underneath | Big clock and date |
  | Dock | Frosted panel, 27.8% tall, rounded corners | No panel, icons in line with the grid |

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

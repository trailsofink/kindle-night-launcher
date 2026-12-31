# Night Launcher (Kindle Fire HD 3rd Gen / Android 4.4)

A tiny, dark, low-glare Android 4.4 (API 19) launcher with **zero external dependencies** and **no background services**, built for the 2013 Kindle Fire HD 7" (1280x800, 1 GB RAM).

## Features
- **Dark low-glare night palette** (`#0A0D12` background, muted slate tiles, soft blue accents).
- **Primary KOReader tile** — automatically detects both F-Droid (`org.koreader.launcher.fdroid`) and GitHub (`org.koreader.launcher`) installs.
- **Pin more apps anytime** — tap **All Apps**, choose any installed app, and pick **Pin to Home**. Long-press any pinned tile to unpin it.
- **Live clock, date & battery percentage** plus quick **Wi-Fi** and **Display** buttons.

## Build the APK automatically (no Android Studio needed)
1. Create a new GitHub repository and upload all files from this folder (including `.github/workflows/build-apk.yml`).
2. Open the **Actions** tab on GitHub and wait ~2 minutes for **Build Android APK** to finish.
3. Download **`NightLauncher-debug-apk`** from the completed run and unzip it to get `app-debug.apk`.

## Sideload onto your Kindle Fire HD
1. Enable **Apps from Unknown Sources** in Fire OS settings.
2. Copy `app-debug.apk` to your Kindle (or run `adb install app-debug.apk`).
3. To make the Home button open Night Launcher instead of Amazon's home screen, install **LauncherHijack**, enable it in **Settings → Accessibility**, and select **Night Launcher**.

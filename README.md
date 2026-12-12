# Lumina TV

A sleek 10-foot Android TV launcher with D-pad and touch navigation, pinned favorites, an always-alphabetical app grid, instant search, weather, and customizable ambient cinema wallpapers.

## Download

Grab the latest debug APK from the rolling release:

**https://github.com/yvp1205/LumiaTv/releases/tag/latest**

Sideload it on your TV (`adb install -r LuminaTV-debug.apk`) or install it from a file manager.

## Features

- **Home launcher** designed for a 10-foot screen: big clock, date, weather widget, frosted-glass dock and A–Z app grid.
- **Dock** with a custom order you control; everything below the dock is always sorted A–Z.
- **Long-press menu** on any card: Move (dock cards only), App Info, Add/Remove from Top Dock, Select (open), Hide App, Uninstall.
- **Move mode:** pick *Move*, then use ◀ / ▶ to reorder dock cards, OK to drop, Back to cancel.
- **Weather** updates automatically: device location when permitted, otherwise IP-based geolocation. No permission prompt is required.
- **Wallpapers:**
  - built-in ambient themes,
  - a device image,
  - a remote URL (direct image or JSON endpoint),
  - Unsplash (fresh scenic photo, refreshes on start and every 30 minutes),
  - 3rd-party Projectivy wallpaper provider plugins (images or video, e.g. Aerial Views).
- **Search**, app hiding, grid column sizing, 12/24-hour clock, °C/°F, and a customization screen for all of it.

## Requirements

- Android TV / Android 7.0+ (API 24), targeted at API 36
- JDK 17 and Android SDK 36.1 (build tools 36.1.0) for building from source

## Build

```bash
# 1. Point Gradle at your SDK
echo "sdk.dir=/path/to/android-sdk" > local.properties

# 2. Optional: create .env from .env.example and set the Unsplash key
cp .env.example .env
# UNSPLASH_ACCESS_KEY=...

# 3. Build
./gradlew assembleDebug
```

The APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

`UNSPLASH_ACCESS_KEY` is injected via the Secrets Gradle Plugin (`.env` locally, or a GitHub Actions secret in CI). Without it the Unsplash wallpaper source is unavailable, but everything else works.

## CI / Releases

`.github/workflows/build-apk.yml` runs on every push to `main` (and on demand):

1. builds the debug APK on Ubuntu with JDK 17,
2. uploads it as a workflow artifact,
3. publishes it to the rolling `latest` GitHub Release.

To have the Unsplash source work in released builds, add `UNSPLASH_ACCESS_KEY` under **Settings → Secrets and variables → Actions**.

## Tech Stack

Kotlin, Jetpack Compose for TV, Media3/ExoPlayer (video wallpapers), Coil, DataStore, Open-Meteo (weather), Unsplash API.

# iOS Launcher for Android

Lightweight iOS-style Android launcher written in Kotlin with pure Android Views (no Jetpack Compose, no heavy dependencies), designed to run smoothly on older and low-RAM Android devices such as the **Vsmart Joy 3** (`minSdk = 26` / Android 8.0+, `targetSdk = 34`).

## Features

- **4-Layer Icon Engine (Smart Borderless Squircle)**
  1. **System Icons + Auto Squircle**: Automatically extracts dominant edge colors for filled/round icons (no ugly white borders) and picks dark/light tiles for transparent silhouettes.
  2. **Built-in Vector Icons & Dynamic Icons**: 16 lightweight vector icons for common system apps plus real-time **Dynamic Calendar** (Vietnamese day-of-week & date) and **Dynamic Clock** (live hour/minute hands, optional second hand).
  3. **External Icon Pack Support**: Reads standard `appfilter.xml` icon packs (Nova / ADW / Lawnchair / GO).
  4. **Per-App Customization**: Rename any app and pick a custom image icon from your gallery.
- **Home Screen, Dock & Folders**: Customizable grid (`4×5`, `4×6`, `5×6`), fixed 4-icon Dock, drag-and-drop reordering, edge-to-page dragging, and drag-to-merge **iOS Folders**.
- **Built-in iOS 17 Widgets & Android Widgets**: Includes **Clock 2×2**, **Calendar 2×2**, **Battery & RAM 2×2**, and editable **Quick Notes 4×2** alongside standard Android `AppWidget` support.
- **Control Center**: Swipe down from the top-right corner for connectivity shortcuts, media controls, brightness & volume sliders, flashlight, ringer mode, camera, calculator, wallpaper picker, and settings.
- **Notification Badges**: iOS-style red circular badge counts on Home screen icons, Dock icons, and Folders via `NotificationListenerService`.
- **Haptic Touch Context Menu**: Styled iOS 17 action sheet with haptic feedback and native Android App Shortcuts.
- **Today View**: Optional leftmost page with Spotlight search bar, large clock & Vietnamese date, Calendar, Battery & RAM, Quick Notes, and Suggested Apps.
- **Dark Glass Theme & Wallpaper Shortcut**: Toggle between light and dark frosted glass styling for Dock, Folders, Search pill, and built-in widgets.
- **Spotlight Search**: Swipe down on the home screen (or tap the Search pill) for instant Vietnamese accent-insensitive search with initial-letter matching (e.g., `cd` → *Cài đặt*).
- **App Library**: Rightmost page featuring both auto-grouped **Category Folders** (including popular Vietnamese apps) and an **A–Z List**.
- **Android Widgets**: Supports adding and removing standard `AppWidget` items directly on home pages.
- **Low-RAM Mode**: Automatically enabled on devices with ≤ 3.5 GB RAM — disables heavy jiggle animations and caps the icon `LruCache` to 10 MB.
- **App Hiding & Layout Lock**: Hide apps from the home screen/search/library, unhide anytime from Settings, and lock the layout to prevent accidental drags.

## Build & Install

Requirements: **JDK 17+**, **Android SDK** (`android-34`, build-tools `35.0.0`).

```bash
# Run unit tests
./gradlew testDebugUnitTest

# Build debug APK
./gradlew assembleDebug

# Install on a connected device
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

On Windows PowerShell, use `.\gradlew.bat` instead of `./gradlew`.

After installing, long-press the home screen → **Cài đặt Launcher** → **Đặt làm Launcher mặc định**.

## Tech Stack

- Kotlin + Android Views (XML / programmatic layouts)
- Gradle 8.11.1 + AGP 8.7.3 + Kotlin 2.0.21
- AndroidX Core, AppCompat, Material, ViewPager2, RecyclerView, ConstraintLayout, Kotlin Coroutines

## Disclaimer

This is an independent personal open-source project inspired by the iOS home screen design. It is **not** affiliated with, endorsed by, or associated with Apple Inc.

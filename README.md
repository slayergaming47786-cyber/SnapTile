# SnapTile

Ultra-lightweight 1-tap Screenshot Tile for **Android 5.0 (API 21)** through **Android 17+**.

## Features

- **Quick Settings Tile (Android 7.0 – 17+):** Native **Screenshot** tile alongside Wi-Fi, Mobile Data, and Bluetooth. Tap to capture, **long-press** to open SnapTile preferences (`QS_TILE_PREFERENCES`), and 1-tap add on Android 13+.
- **1-Tap Silent Native Capture (Android 9.0 – 17+):** Minimal `AccessibilityService` (`GLOBAL_ACTION_TAKE_SCREENSHOT`, `canRetrieveWindowContent="false"`) for native screenshots with near-zero idle RAM.
- **Root Mode (Android 5.0 – 17+, Safe During Screen Recording):** Executes collapse + delay + capture in a **single `su` call** so active screen recording never stops and Magisk superuser toasts don't double-fire:
  - **System Key (`input keyevent 120`):** Triggers Android's native `Power + Volume Down` screenshot flow.
  - **Root Screencap (`screencap -p`):** Captures directly from SurfaceFlinger with automatic root save fallback if storage permission isn't granted on Android 5–9.
- **Screen-Recording Guard:** Warns before starting `MediaProjection` on Android 5–8 if Root Mode is off, preventing accidental interruption of active screen recordings.
- **Capture & Feedback Options:** Choose **PNG / JPEG / WebP**, **40 ms Haptic Vibration**, **Silent / Gaming Mode** (no overlay toast/notification), and **Share / Delete** action buttons directly on the saved screenshot notification.
- **Tiny Minified Release APK:** Built with R8 minification & resource shrinking (`isMinifyEnabled = true`, `isShrinkResources = true`).

## Setup

1. Download `SnapTile-v1.2.0.apk` from **GitHub Releases** and install it.
2. Open **SnapTile**:
   - **Rooted phones (Android 5–17+, recommended for Android 8.1 while screen recording):** Turn ON **Root Mode (No Screen-Rec Conflict)** and grant superuser access.
   - **Non-root Android 9–17+:** Tap **Enable 1-Tap Mode (Accessibility)**. *(Android 13+ sideload tip: App Info → 3-dot menu → **Allow restricted settings**.)*
   - **Android 7–17+:** Tap **Add Quick Settings Tile** (or drag *Screenshot* from Quick Settings Edit mode on Android 7–12).
   - **Android 5–6:** Enable **Notification Quick Button** and/or add the **Home Screen Shortcut** / 1x1 widget.

## Build Locally

```bash
gradle testDebugUnitTest lintDebug assembleRelease
```

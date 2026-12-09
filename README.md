# SnapTile

Ultra-lightweight 1-tap Screenshot Tile for **Android 5.0 (API 21)** through **Android 17+**.

## Features

- **Quick Settings Tile (Android 7.0 – 17+):** Adds a native **Screenshot** tile right alongside Wi-Fi, Mobile Data, and Bluetooth. Includes 1-tap tile addition on Android 13+.
- **1-Tap Silent Native Capture (Android 9.0 – 17+):** Uses a minimal `AccessibilityService` (`GLOBAL_ACTION_TAKE_SCREENSHOT`, no window content access) so screenshots capture with native OS animation/preview, save directly to Gallery (`Pictures/Screenshots`), and use near-zero idle RAM.
- **Root Mode (Android 5.0 – 17+, Safe During Screen Recording):** Uses root (`su`) so taking a screenshot never touches `MediaProjection` and never interrupts an active screen recorder (ideal for rooted Android 5–8.1 phones):
  - **System Key (`input keyevent 120`):** Triggers Android's native `Power + Volume Down` screenshot pipeline directly.
  - **Root Screencap (`screencap -p`):** Captures raw PNG bytes from SurfaceFlinger and saves straight to `Pictures/Screenshots` in Gallery (works on all ROMs).
- **Automatic Compatibility Fallback (Android 5.0 – 8.1 & non-Accessibility/non-Root mode):** Uses an on-demand `MediaProjection` capture service that grabs one frame, saves the PNG to `Pictures/Screenshots` in Gallery, and immediately stops itself (`stopSelf()`).
- **Android 5–6 Trigger Options:** Optional zero-service persistent **Notification Quick Button**, **1x1 Home Screen Widget**, and **Pinned Home Screen Shortcut**.
- **Near-Zero RAM:** Zero heavy UI libraries (`AppCompat`, `Compose`, `Material` omitted), no background polling services, and no view-tree inspection.

## Setup

1. Download `app-debug.apk` from **GitHub Actions** artifacts (`SnapTile-Debug-APK`) and install it.
2. Open **SnapTile**:
   - **Android 7–17+:** Tap **Add Quick Settings Tile** (on Android 7–12, drag the *Screenshot* tile from Quick Settings Edit mode).
   - **Android 9–17+:** Tap **Enable 1-Tap Mode (Accessibility)** once for silent 1-tap screenshots without OS projection popups.
     - *Android 13+ sideload note:* If the Accessibility toggle is greyed out, tap **Open App Info** → 3-dot menu (top-right) → **Allow restricted settings**.
   - **Android 5–6:** Enable **Notification Quick Button** and/or tap **Add Home Screen Shortcut** (or place the 1x1 **Screenshot** widget).

## Build Locally

```bash
gradle testDebugUnitTest lintDebug assembleDebug
```

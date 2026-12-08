# PogoQuicky — AGENTS.md

## Project Goal
Native Android (Kotlin) non-root overlay & accessibility helper for one-handed Pokémon GO Quick Catch (Hybrid: Manual-Aim Replay + Preset Auto-Throw + Visual Calibration).

## Architecture Rules
- **No root required**: Use `AccessibilityService.dispatchGesture()` with simultaneous multi-stroke `GestureDescription` + `SYSTEM_ALERT_WINDOW` (`TYPE_APPLICATION_OVERLAY`).
- **Keep it lean & dependency-light**: Standard AndroidX (`appcompat`, `core-ktx`, `material`) — avoid heavy UI frameworks so APK size stays tiny and build stays fast.
- **Coordinate storage**: Always store calibrated points as normalized screen ratios (`0f..1f`) so they survive resolution/DPI changes, converting to pixels via `WindowManager.currentWindowMetrics` (API 30+) / `DisplayMetrics` (API 26–29).
- **Humanization**: Apply subtle randomized pixel & timing jitter to automated strokes.
- **Overlay safety**: Always hide or set `FLAG_NOT_TOUCHABLE` on the throw capture overlay *before* calling `dispatchGesture()`, otherwise the overlay intercepts its own injected gesture.
- **Foreground awareness**: Support auto-showing the floating dock only when `com.nianticlabs.pokemongo` is active (with an option to keep always visible for testing/calibration).

## Build & Toolchain
- Min SDK: 26 (Android 8.0), Target/Compile SDK: 35 (Android 15).
- Build debug APK: `./gradlew assembleDebug` → output at `app/build/outputs/apk/debug/app-debug.apk`.

# PogoQuicky

Native Android (Kotlin) non-root overlay & accessibility helper for one-handed Pokémon GO Quick Catch.

## Features
- **Manual-Aim Replay (`AIM`)**: Flick naturally with one thumb on a transparent capture pad; replays your exact throw simultaneously with the Ball-icon hold-drag and auto-dismisses the ball tray.
- **1-Tap Curveball Presets (`C` / `M` / `F`)**: Close, Mid, and Far curveball quick catches. Long-press any preset to record and save your own custom throw.
- **1-Tap `RUN` Macro**: Thumb-height button on the floating dock that taps the top-left walk/run icon once the Pokémon enters the ball.
- **Visual Calibration (`CAL`)**: Drag crosshairs directly over Pokémon GO to align Ball Icon, Poké Ball start, Dismiss tap, and Run Icon.
- **Foreground Awareness & Humanization**: Optional auto-show only inside Pokémon GO + subtle coordinate/timing jitter.

## Build
```bash
gradle assembleDebug
```
Output APK: `app/build/outputs/apk/debug/app-debug.apk`

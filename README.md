<div align="center">

# ⚡ PogoQuicky

**One-Handed Pokémon GO Quick Catch Controller for Android (No Root)**

[![Platform](https://img.shields.io/badge/Android-8.0%2B%20(API%2026--35)-3DDC84?style=for-the-badge&logo=android&logoColor=white)](https://developer.android.com)
[![Language](https://img.shields.io/badge/Kotlin-2.0-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![Root](https://img.shields.io/badge/Root-Not%20Required-22D3EE?style=for-the-badge)](#how-it-works)
[![Version](https://img.shields.io/badge/Version-1.3.0-06B6D4?style=for-the-badge)](#)
[![Studio](https://img.shields.io/badge/Kakshu%20Labs-kakshulabs.com-0F172A?style=for-the-badge)](https://kakshulabs.com)

*Execute two-finger Pokémon GO Quick Catches effortlessly with one thumb using a sleek floating glass dock, manual-aim gesture replay, configurable 1–7 distance presets, and visual calibration.*

</div>

---

## 🎯 Why PogoQuicky?

The Pokémon GO **Quick Catch** technique dramatically speeds up catching by holding and dragging the bottom-right Ball menu icon while throwing with a second finger, then exiting as soon as the ball lands. Pulling that off **one-handed** on modern tall phones is awkward — and on non-rooted Android, `AccessibilityService` cannot hold a synthetic touch down while your physical finger simultaneously touches the screen.

**PogoQuicky solves this cleanly without root** by combining a lightweight floating controller with a two-stroke simultaneous `GestureDescription` replay engine:

```mermaid
flowchart LR
    A["1. Flick in AIM mode<br/>or tap Preset 1–7"] --> B["2. Overlay steps aside<br/>(zero touch interception)"]
    B --> C["3. Simultaneous 2-Stroke Replay<br/>Stroke 1: Hold & drag Ball icon<br/>Stroke 2: Exact throw path"]
    C --> D["4. Auto-Dismiss Ball Tray<br/>(~360ms after release)"]
    D --> E["5. Tap RUN on dock<br/>(or top-left Walk icon)"]
```

---

## ✨ Features

| Feature | Description |
| :--- | :--- |
| **🎯 Manual-Aim Replay (`AIM`)** | Flick naturally with one thumb on a transparent viewfinder pad. On release, PogoQuicky replays your exact throw simultaneously with the Ball-icon hold-drag while preserving your real flick velocity via chained `continueStroke()`. |
| **🔢 Configurable Distance Slots (`1`–`7`)** | Shows **`1, 2, 3, 4, 5`** by default — adjust from **1 to 7 slots** live in Settings to balance precision and zero screen clutter. Long-press any slot to record and save your own custom curveball (`1•`, `2•`, …). |
| **⭕ Draggable & Resizable Target Ring** | Concentric catch-ring guide (Outer, Great, Excellent bullseye + `START HERE` Poké Ball marker) that you can **drag** onto any Pokémon and resize with **`−` / `+`** while recording or aiming. |
| **🏃 1-Tap `RUN` Macro** | Thumb-height `RUN` button on the floating dock that taps Pokémon GO's top-left walk/run icon once you confirm the ball hits (plus an optional *Auto-Run* toggle in Settings). |
| **⚙️ Visual Calibration (`CAL`)** | Drag 4 precision reticles (`BALL ICON`, `POKE BALL`, `DISMISS`, `RUN ICON`) directly over a live Pokémon GO catch screen. Stored as normalized `0..1` screen ratios so they survive DPI/resolution changes. |
| **🧲 Glass Floating Dock** | Dark translucent pill with edge-snapping drag, haptic feedback, 1-tap collapse into a mini Pokéball icon, and optional **Pokémon GO Only** auto-show/hide. |
| **🎲 Humanization Jitter** | Optional subtle randomized coordinate and timing offsets so automated strokes aren't pixel-identical. |

---

## 🕹️ Floating Dock Controls

| Control | Tap Action | Long-Press / Drag |
| :---: | :--- | :--- |
| **`━` Handle** | Collapse / expand dock into a compact Pokéball icon | Drag anywhere — snaps smoothly to left or right edge |
| **`AIM`** | Toggle transparent Manual-Aim Replay pad (`ON` / `AIM`) | — |
| **`1` – `7`** | Fire 1-tap Quick Catch for that distance slot | **Long-press** to enter `REC` mode and record your own custom throw |
| **`RUN`** | Tap the calibrated top-left walk/run icon | — |
| **`⚙` Calibrate** | Open full-screen crosshair calibration over Pokémon GO | — |

> **Tip:** The top 13% of the screen stays uncovered even while Aim Mode is armed, so Pokémon GO's native top-left Run icon and Android's notification shade always remain accessible.

---

## 📲 Installation & First-Time Setup

1. **Install the APK** on Android 8.0+ (enable *Install unknown apps* if prompted).
2. Open **PogoQuicky** and grant the two required permissions:
   - **Display Over Apps** (`SYSTEM_ALERT_WINDOW`)
   - **Accessibility Engine** (`PogoQuicky Quick Catch`)
3. **Android 13–15 Sideload Note:**
   > If the Accessibility toggle is greyed out for a sideloaded APK, tap **Open App Info →** inside PogoQuicky, tap **⋮** (top-right) → **Allow restricted settings**, then return and enable **PogoQuicky Quick Catch**.
4. Tap **Launch Floating Dock**, open **Pokémon GO** on any catch screen, tap **`⚙` (Calibrate)** once to align the crosshairs, and tap **Save**.

---

## 🛠️ Build From Source

### Requirements
- **JDK 17**
- **Android SDK** (`compileSdk = 35`, `minSdk = 26`, Build-Tools `35.0.0`)
- **Gradle 8.9+**

### Build Debug APK
```bash
git clone https://github.com/kakshulabs/PogoQuicky.git
cd PogoQuicky
gradle assembleDebug
```
The compiled APK is generated at:
```text
app/build/outputs/apk/debug/app-debug.apk
```

---

## 📁 Project Structure

```text
app/src/main/
├── AndroidManifest.xml
├── java/com/kakshulabs/pogoquicky/
│   ├── data/
│   │   └── QuickyPrefs.kt                  # Normalized coordinates, settings & custom throw JSON storage
│   ├── gesture/
│   │   ├── ThrowPath.kt                    # Touch sampling, downsampling & graduated 1–7 curveball generator
│   │   └── QuickCatchEngine.kt             # Simultaneous 2-stroke GestureDescription + chained flick + auto-dismiss
│   ├── overlay/
│   │   ├── OverlayController.kt            # Glass floating dock, edge-snapping, dynamic 1–7 presets & overlays
│   │   ├── ThrowCaptureView.kt             # Viewfinder capture pad, draggable/resizable target ring & neon trail
│   │   └── CalibrationOverlayView.kt       # 4-target visual crosshair calibration overlay
│   ├── service/
│   │   └── QuickCatchAccessibilityService.kt # AccessibilityService host & Pokémon GO foreground awareness
│   └── ui/
│       └── MainActivity.kt                 # Dark Material 3 dashboard, permission checklist & tuning controls
└── res/
    ├── drawable/                           # Custom vector icons & glassmorphic pill backgrounds
    ├── layout/                             # activity_main.xml & overlay_dock.xml
    ├── values/                             # Dark obsidian-navy palette, strings & Material 3 theme
    └── xml/accessibility_service_config.xml
```

---

## ⚠️ Disclaimer

PogoQuicky is an independent Android accessibility & overlay project built for educational and one-handed ergonomics purposes. It does **not** modify the Pokémon GO binary, inject code, or require root. However, automated input overlays may violate Niantic's Terms of Service — use responsibly and at your own discretion.

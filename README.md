<div align="center">

# ⚡ PogoQuicky

**One-Handed Accessibility Controller for Pokémon GO on Android (No Root · 100% Offline)**

[![Platform](https://img.shields.io/badge/Android-8.0%2B%20(API%2026--35)-3DDC84?style=for-the-badge&logo=android&logoColor=white)](https://developer.android.com)
[![Accessibility](https://img.shields.io/badge/Built%20For-One--Handed%20Accessibility-2563EB?style=for-the-badge)](#why-pogoquicky)
[![Language](https://img.shields.io/badge/Kotlin-2.0-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![Offline](https://img.shields.io/badge/Network-100%25%20Offline%20(No%20Internet%20Perm)-16A34A?style=for-the-badge)](#security-privacy--authenticity)
[![VirusTotal](https://img.shields.io/badge/VirusTotal-0%20Detections%20%E2%9C%93-16A34A?style=for-the-badge&logo=virustotal&logoColor=white)](https://www.virustotal.com/gui/file/180e63e85b0cfab6d1e2a4b2e5b7a226efa5e7ae10bf2e995c3d784bf274e1c9)
[![Version](https://img.shields.io/badge/Version-1.3.3-0A0A0A?style=for-the-badge)](#)

*Built for specially abled players, players with limited hand mobility, and anyone playing one-handed — convert two-finger Quick Catch gestures into effortless single-thumb actions using a sleek monochrome Light/Dark floating dock, manual-aim gesture replay, configurable 1–7 recorded slots, and visual calibration.*

</div>

---

## ♿ Why PogoQuicky?

Pokémon GO's **Quick Catch** gesture requires simultaneously holding and dragging the bottom-right Ball menu icon with one hand while throwing a curveball with the other. For **specially abled players, people with limited hand mobility, limb differences, wrist/hand pain, or anyone playing one-handed**, that two-finger simultaneous gesture is difficult or impossible to perform — and on non-rooted Android, `AccessibilityService` cannot hold a synthetic touch down while your physical finger simultaneously touches the screen.

**PogoQuicky bridges that accessibility gap cleanly without root, game modification, or cheating** by combining a lightweight floating controller with a two-stroke simultaneous `GestureDescription` replay engine:

```mermaid
flowchart LR
    A["1. Flick in AIM mode<br/>or tap recorded slot 1–7"] --> B["2. Overlay steps aside<br/>(zero touch interception)"]
    B --> C["3. Simultaneous 2-Stroke Replay<br/>Stroke 1: Hold & drag Ball icon<br/>Stroke 2: Exact throw path"]
    C --> D["4. Auto-Dismiss Ball Tray<br/>(~360ms after release)"]
    D --> E["5. Tap RUN on dock<br/>(or top-left Walk icon)"]
```

---

## ✨ Features

| Feature | Description |
| :--- | :--- |
| **🎯 Manual-Aim Replay (`AIM`)** | Flick naturally with one thumb on a transparent viewfinder pad. On release, PogoQuicky replays your exact throw simultaneously with the Ball-icon hold-drag while preserving real flick velocity via chained `continueStroke()`. |
| **🔢 Configurable Distance Slots (`1`–`7`)** | Shows **`1–5`** by default — adjust from **1 to 7 slots** live in Settings. Long-press any slot to record and save your own custom curveball; tapping an unset slot warns instead of wasting a ball. |
| **⭕ Draggable & Resizable Target Ring** | Concentric catch-ring guide (Outer, Great, Excellent bullseye + `START HERE` Poké Ball marker) that you can **drag** onto any Pokémon and resize with **`−` / `+`** while recording or aiming. |
| **🏃 1-Tap `RUN` Macro** | Thumb-height `RUN` button on the floating dock that taps Pokémon GO's top-left flee/run icon once you confirm the ball hits (plus an optional *Auto-Run* toggle in Settings). |
| **🔧 Visual Calibration (`🔧`)** | Drag 3 precision reticles (`BALL ICON`, `POKE BALL`, `RUN ICON`) directly over a live Pokémon GO catch screen. Stored as normalized `0..1` screen ratios so they survive DPI/resolution changes. |
| **🌗 Pure Monochrome Light & Dark Modes** | Switch instantly between **Light (Pure White)** and **Dark (Pure OLED Black)** themes — both the main app and the matte floating dock sync seamlessly. |
| **🧲 Hardware-Style Floating Dock** | Matte dual-stroke pill with edge-snapping drag, breathing status LED, haptic feedback, 1-tap collapse into a compact puck, Accessibility shortcut ON/OFF toggle, and optional **Pokémon GO Only** auto-show/hide. |
| **🎲 Humanization Jitter** | Optional subtle randomized coordinate and timing offsets so automated strokes aren't pixel-identical. |

---

## 🔒 Security, Privacy & Authenticity

Because PogoQuicky is distributed as a sideloaded APK and uses Android's Overlay + Accessibility APIs, **transparency comes first**:

### 1. OS-Enforced 100% Offline Guarantee
Inspect [`app/src/main/AndroidManifest.xml`](app/src/main/AndroidManifest.xml) yourself — PogoQuicky does **not** request `INTERNET` or `ACCESS_NETWORK_STATE`. Android's OS sandbox makes it **physically impossible** for this app to transmit any data, analytics, keystrokes, or screen content off your device.

### 2. Full Permission Audit (`AndroidManifest.xml`)
| Permission | Requested? | Why It's Used |
| :--- | :---: | :--- |
| `SYSTEM_ALERT_WINDOW` | ✅ Yes | Draws the floating controller dock and transparent Aim/Calibration overlays |
| `BIND_ACCESSIBILITY_SERVICE` | ✅ Yes | Dispatches simultaneous 2-stroke Quick Catch gestures & detects when Pokémon GO is in the foreground |
| `INTERNET` / `ACCESS_NETWORK_STATE` | ❌ **No** | App is 100% offline |
| Storage / Photos / Contacts / SMS / Location / Camera / Mic | ❌ **No** | Never requested, never accessed |

### 3. Verify APK Authenticity on VirusTotal
Before installing, you can check the APK's SHA-256 hash or upload the APK directly to **VirusTotal**:

- **Latest APK (`v1.3.3`, `com.pogoquicky.app`) SHA-256:**
  ```text
  180e63e85b0cfab6d1e2a4b2e5b7a226efa5e7ae10bf2e995c3d784bf274e1c9
  ```
- **Live VirusTotal Report:** [View VirusTotal Scan →](https://www.virustotal.com/gui/file/180e63e85b0cfab6d1e2a4b2e5b7a226efa5e7ae10bf2e995c3d784bf274e1c9) *(or upload `PogoQuicky.apk` yourself at [virustotal.com](https://www.virustotal.com/gui/home/upload))*
- **Independent Code Audit:** The entire codebase is ~11 small, readable Kotlin files with zero obfuscation, zero third-party SDKs, and zero native `.so` binaries — you can paste the repo URL into any AI code reviewer or build the APK yourself from source below.

---

## ⚠️ What Android Warnings to Expect (And Why They're Normal)

When installing and setting up PogoQuicky, Android will show **3 standard system security prompts**. Seeing these is completely normal and expected for any overlay + gesture utility:

| Android Prompt | Why It Appears | Is It Safe? |
| :--- | :--- | :--- |
| **1. "Install unknown apps" / Play Protect scan** | Shown for any APK installed outside Google Play (GitHub Releases / file manager). | ✅ Normal for sideloaded open-source APKs. Verify via the SHA-256 / VirusTotal link above or build from source. |
| **2. "Restricted setting" (greyed-out Accessibility on Android 13–15)** | Android locks Accessibility for all sideloaded APKs by default until you explicitly unlock it in App Info → `⋮` → **Allow restricted settings**. | ✅ Standard Android 13+ sideload protection. |
| **3. Accessibility "Full control / View & perform actions" dialog** | Android shows this identical dialog for *every* Accessibility gesture app (including Play Store apps like Tasker, MacroDroid, and Auto Clicker) because `canPerformGestures` is required to throw Poké Balls. | ✅ PogoQuicky has **zero internet permission** and only reads the active window package name when *Pokémon GO Only* is enabled. |

---

## 🕹️ Floating Dock Controls

| Control | Tap Action | Long-Press / Drag |
| :---: | :--- | :--- |
| **`━` Handle** | Collapse / expand dock into a compact squircle puck | Drag anywhere — snaps smoothly to left or right edge |
| **`AIM`** | Toggle transparent Manual-Aim Replay pad (`ON` / `AIM`) with live status LED | — |
| **`1` – `7`** | Fire 1-tap Quick Catch for a recorded slot (warns if slot is unset) | **Long-press** to enter `REC` mode and record your own custom throw |
| **`RUN`** | Tap the calibrated top-left flee/run icon | — |
| **`🔧` Calibrate** | Open 3-target crosshair calibration over Pokémon GO | — |
| **`⚙` Settings** | Open PogoQuicky controls, Light/Dark theme & permissions | — |
| **`✕` Close** | Permanently close the floating dock until re-enabled in the app (or via Accessibility shortcut) | — |
| **Android Accessibility Shortcut** *(optional)* | Toggle the floating dock ON / OFF from anywhere | Turn off in *Android Settings → Accessibility → PogoQuicky* if not needed |

> **Tip:** The top 13% of the screen stays uncovered even while Aim Mode is armed, so Pokémon GO's native top-left Run icon and Android's notification shade always remain accessible.

---

## 📲 Installation & First-Time Setup

1. **Install the APK** on Android 8.0+ (enable *Install unknown apps* if prompted).
2. Open **PogoQuicky** and grant the two required permissions:
   - **Display over apps** (`SYSTEM_ALERT_WINDOW`)
   - **Accessibility engine** (`PogoQuicky Quick Catch`)
3. **Android 13–15 Sideload Note:**
   > If the Accessibility toggle is greyed out, expand **Greyed out on Android 13+?** inside PogoQuicky, tap **Open App Info ↗**, tap **⋮** (top-right) → **Allow restricted settings**, then return and enable **PogoQuicky Quick Catch**.
4. Tap **Launch Floating Dock**, open **Pokémon GO** on any catch screen, tap **`⚙` (Calibrate)** once to align the crosshairs, and tap **Save**.
5. Long-press any slot **`1`–`5`** (up to `7`) to record your favorite distance curveballs, or tap **`AIM`** for freehand one-handed quick catches.

---

## 🛠️ Build From Source

### Requirements
- **JDK 17**
- **Android SDK** (`compileSdk = 35`, `minSdk = 26`, Build-Tools `35.0.0`)
- **Gradle 8.9+**

### Build Debug APK
```bash
git clone https://github.com/lightninGod100/PogoQuicky.git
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
├── java/com/pogoquicky/app/
│   ├── data/
│   │   └── QuickyPrefs.kt                  # Normalized coordinates, settings & custom throw JSON storage
│   ├── gesture/
│   │   ├── ThrowPath.kt                    # Touch sampling, downsampling & throw serialization
│   │   └── QuickCatchEngine.kt             # Simultaneous 2-stroke GestureDescription + chained flick + auto-dismiss
│   ├── overlay/
│   │   ├── OverlayController.kt            # Matte floating dock, LED states, edge-snapping & 1–7 presets
│   │   ├── ThrowCaptureView.kt             # Viewfinder capture pad, draggable/resizable target ring & glow trail
│   │   └── CalibrationOverlayView.kt       # 4-target visual crosshair calibration overlay
│   ├── service/
│   │   └── QuickCatchAccessibilityService.kt # AccessibilityService host, PoGo detection & shortcut toggle
│   └── ui/
│       ├── MainActivity.kt                 # Pure monochrome Light/Dark dashboard, hero card & inset-grouped controls
│       └── kit/                            # PqRow, SegmentedControl, Motion & API-gated Haptics
└── res/
    ├── drawable/                           # Unified monochrome vector icon set & dual-stroke dock shell
    ├── font/                               # Bundled Manrope & JetBrains Mono fonts
    ├── layout/                             # activity_main.xml, overlay_dock.xml & view_pq_row.xml
    ├── values/ & values-night/             # Pure White (Light) & Pure OLED Black (Dark) tokens
    └── xml/accessibility_service_config.xml
```

---

## 💬 Feedback & Bug Reports

Found a glitch or have a feature idea?
- **Quick Form (no account needed):** [Submit Bug / Feedback](https://forms.gle/YxY2P2dcY131Ky7o7)
- **GitHub:** [Open an Issue](https://github.com/lightninGod100/PogoQuicky/issues/new/choose)

---

## ⚠️ Disclaimer

PogoQuicky is an independent, open-source Android accessibility & one-handed ergonomics helper built to assist specially abled players and players with limited hand mobility. It is **not** a cheat tool: it does **not** modify Pokémon GO files, read or manipulate game memory/data, spoof GPS, inject code, collect user data, or require root. It relies solely on Android's standard `AccessibilityService` touch gesture API and operates 100% offline. Please use responsibly and at your own discretion.

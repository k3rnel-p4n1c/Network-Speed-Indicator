<div align="right">

🌐 **[🇮🇹 IT](README.it.md)** | **[🇬🇧 ENG](README.md)**

</div>

# Network Speed Indicator

A lightweight, native Android app (Android 14–17) that displays live upload and download speeds directly inside the **top-right corner of the status bar**, positioned cleanly to the left of the existing system icons (Wi-Fi, cellular signal, and battery).

Built with **Jetpack Compose**, **Material 3**, and **Material You** dynamic theming so its UI blends naturally with modern Android.

---

## Key Features

- **Native Status Bar Placement** — Uses `TYPE_ACCESSIBILITY_OVERLAY` (`FLAG_LAYOUT_IN_SCREEN | FLAG_LAYOUT_NO_LIMITS` + `LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS`) to render inside the status bar band instead of adding a persistent notification icon on the left.
- **Zero-Jitter Tabular Numbers** — Uses `tnum` font features so digit changes never shift text width horizontally.
- **Units & Scaling**
  - **Bits** (`bps`, `Kbps`, `Mbps`, `Gbps`) or **Bytes** (`B/s`, `KB/s`, `MB/s`, `GB/s`)
  - **Decimal (`1000` SI)** or **Binary (`1024` IEC)** base
  - Optional **compact unit suffix** (e.g., `12.4M` instead of `12.4 MB/s`)
- **Flexible Layout & Arrows**
  - **Both stacked** (Upload above Download by default, or Download above Upload), **Download only**, or **Upload only**
  - Toggleable directional arrows with **Filled (`▼` `▲`, default)** or **Thin (`↓` `↑`)** styles
- **Status Bar Alignment & Adaptive Styling**
  - **Auto** color mode (adapts to system Light/Dark theme and launcher `WallpaperColors`), plus **White**, **Dark**, and **Dynamic Accent**
  - Configurable font weight (`Regular`, `Medium`, `Semi-bold`), text size (`7.5–14 sp`, default `8.5 sp`), horizontal spacing/offset, and vertical alignment (`-8..+8 dp`)
  - **Adapt to status bar icons** (enabled by default): dynamically shifts horizontal placement in real time as system icons (vibrate/silent, Wi-Fi, cellular, VPN, etc.) appear or disappear, with configurable spacing (`0–24 dp`, default `6 dp`) and a manual right-edge offset fallback (`0–200 dp`)
  - Interactive **Live Status Bar Preview** inside the app
- **Smart Visibility & Quick Settings Tile**
  - Automatically hides when the **notification shade or Quick Settings** are pulled down (status bar only)
  - **Show on lock screen** toggle (disabled by default)
  - **Hide when offline** (enabled by default): hides the indicator when there is no validated Wi-Fi or mobile internet connection
  - **Hide when idle** (`< 1 KB/s`)
  - Automatically hides in **fullscreen** (when the system status bar disappears)
  - Configurable refresh interval (`1 s`, `2 s`, `3 s`)
  - Built-in Android **Quick Settings tile** (`Net speed`) to pause/resume the indicator on demand

---

## Tech Stack & Requirements

| Property | Value |
| :--- | :--- |
| **Package ID** | `com.networkspeed.indicator` |
| **Min SDK** | `34` (Android 14) |
| **Compile / Target SDK** | `37.2` / `37` (Android 17) |
| **UI** | Jetpack Compose + Material 3 (`1.5.0`) + Material You Dynamic Color |
| **Build Toolchain** | Gradle `9.9.4`, AGP `9.5.3`, JDK `21` |

---

## Installation

### Option A — Via ADB (Recommended, unlocks Restricted Settings cleanly)

With **USB Debugging** enabled on your Android device, connect via USB and run from the folder containing your downloaded APK (replace `app.apk` with the APK filename):

```bash
# 1. Install the APK
adb install -r app.apk

# 2. Unlock Android's Restricted Settings for Accessibility
adb shell appops set com.networkspeed.indicator ACCESS_RESTRICTED_SETTINGS allow
```

Then open **Network Speed Indicator**, tap **Open accessibility**, and enable **Network Speed Indicator**.

### Option B — Directly from Phone File Manager (Play Protect & Restricted Settings)

If you download and install the APK directly on your device:

1. **Google Play Protect (only if Play Protect blocks installation):**
   - If a Play Protect prompt appears, tap **More details → Install anyway**, **or** temporarily disable Play Protect scanning:
     1. Open **Google Play Store** → tap your **profile icon** (top right) → **Play Protect**.
     2. Tap the **Settings gear (⚙️)** (top right).
     3. Turn off **Scan apps with Play Protect**.
     4. Install the APK from your device's File Manager, then **turn Play Protect back on** right away.
2. **Unlock Restricted Settings (Android 13+ security lock on sideloaded APKs):**
   - Open **Network Speed Indicator** → tap **Open accessibility** → tap **Network Speed Indicator** once so Android registers the request and shows *"Restricted setting"*.
   - Return to **Network Speed Indicator** and tap **App info** (or open **Settings → Apps → Network Speed Indicator**).
   - Tap the **`⋮`** menu in the top-right corner → **Allow restricted settings** and confirm with your PIN or biometrics.
   - Return to **Settings → Accessibility** and enable **Network Speed Indicator**.
3. Adjust **Spacing from system icons** (or disable auto-alignment to adjust **Distance from right edge**) in **Network Speed Indicator** if needed.

---

## Building from Source

```bash
./gradlew :app:assembleRelease
```

The compiled release APK is generated under `app/build/outputs/apk/release/`.

---

## Permissions & Privacy

- `ACCESS_NETWORK_STATE` — Checks network state alongside kernel `TrafficStats` byte counters.
- `BIND_ACCESSIBILITY_SERVICE` — Used **solely** to render the `TYPE_ACCESSIBILITY_OVERLAY` window inside the status bar and detect fullscreen/shade system windows. Network Speed Indicator does **not** read, store, or transmit screen text or user activity, and does not request `INTERNET` permission.
- `BIND_QUICK_SETTINGS_TILE` — Provides the Quick Settings toggle tile.

---

## Project Structure

```text
Network-Speed-Indicator/
├── app/
│   ├── build.gradle.kts
│   ├── proguard-rules.pro
│   └── src/main/
│       ├── AndroidManifest.xml
│       ├── res/                               # Adaptive icons, IT/EN strings, accessibility XML
│       └── java/com/networkspeed/indicator/
│           ├── data/SpeedPreferences.kt       # Typed settings & SharedPreferences StateFlow
│           ├── model/
│           │   ├── NetworkSpeedMonitor.kt     # TrafficStats delta sampler
│           │   └── SpeedFormatter.kt          # Bit/Byte & arrow formatting
│           ├── service/
│           │   ├── NetworkSpeedAccessibilityService.kt  # Status bar overlay & auto-contrast
│           │   └── NetworkSpeedTileService.kt           # Quick Settings tile
│           └── ui/
│               ├── MainActivity.kt            # Material 3 settings UI
│               ├── components/StatusBarPreviewCard.kt   # Live status bar simulator
│               └── theme/Theme.kt             # Dynamic Material You theme
├── gradle/                                    # Version catalog & Gradle wrapper
├── .github/workflows/android.yml              # GitHub Actions CI build
├── build.gradle.kts
├── settings.gradle.kts
├── gradle.properties
├── LICENSE
├── README.md
└── README.it.md
```

---

## License

Licensed under the [MIT License](LICENSE).

---

*All code in this project was created using **Gemini 4 Hydrogen**.*

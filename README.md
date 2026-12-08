<div align="center">

# KodeBalok

### Visual Block Programming IDE for ESP32 — Drag, Drop, Compile & Flash OTA from Android

<p>
  <img src="https://img.shields.io/badge/Kotlin-2.4.21-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white" alt="Kotlin 2.4.21" />
  <img src="https://img.shields.io/badge/Jetpack_Compose-Material_3-4285F4?style=for-the-badge&logo=jetpackcompose&logoColor=white" alt="Jetpack Compose M3" />
  <img src="https://img.shields.io/badge/ESP32-Arduino_C++-E7352C?style=for-the-badge&logo=espressif&logoColor=white" alt="ESP32 Arduino C++" />
  <img src="https://img.shields.io/badge/Compiler-arduino--cli_Server-00979D?style=for-the-badge&logo=arduino&logoColor=white" alt="arduino-cli Server" />
  <img src="https://img.shields.io/badge/Android-SDK_24--36-3DDC84?style=for-the-badge&logo=android&logoColor=white" alt="Android SDK 24-36" />
  <img src="https://img.shields.io/badge/CI%2FCD-GitHub_Actions-2088FF?style=for-the-badge&logo=githubactions&logoColor=white" alt="GitHub Actions CI" />
</p>

<p>
  <code>Visual Geras Blocks</code> · <code>Live C++ Codegen</code> · <code>Local Pin/AST Check</code> · <code>arduino-cli .bin Backend</code> · <code>USB / TCP / WebSocket Serial</code> · <code>ArduinoOTA &amp; WebOTA</code>
</p>

</div>

---

## Overview

**KodeBalok** is a full-stack visual programming IDE for **ESP32** (`ESP32 DevKit v1`, `ESP32-S3`, `ESP32-C3`), consisting of:

1. **KodeBalok Android App** (`app/`) — A landscape-first Jetpack Compose visual block editor with Blockly Geras rendering, live Arduino ESP32 C++ transpilation, local hardware/pin static verification, multi-transport Serial Monitor & real-time GPIO control, and wireless OTA flashing.
2. **ESP32 Compile Server** (`compile-server/`) — A containerized `arduino-cli` + `esp32:esp32` HTTP build backend (`POST /compile`) that compiles generated `.ino` sketches into real `.ino.bin` firmware binaries with MD5 checksums for direct OTA flashing from Android.

### Key Capabilities

| Layer | Capability | Details |
| --- | --- | --- |
| **Android Visual IDE** | Blockly Geras Workspace | Puzzle notches, C-mouth loops/conditionals, mutator gears (`If/Else`, `Text Join`), pan/zoom, undo/redo, trash zone |
| **Android Transpiler** | Real-Time C++ Codegen | Deterministic `setup()` / `loop()` Arduino C++ generation with automatic `#include` & `pinMode()` emission |
| **Local Pre-Check** | ESP32 Hardware Guard | Validates input-only pins (`34–39`), `GPIO 12` strapping, `ADC2 + WiFi` conflicts, initializer blocks, and `{}`/`()` balance |
| **Build Backend** | `arduino-cli` Compiler | Compiles sketches for `esp32:esp32:esp32`, `esp32s3`, and `esp32c3` with pre-installed Servo, NeoPixel, DHT, LCD, TM1637, LedControl libs |
| **Hardware & OTA** | Serial, GPIO & Flashing | USB OTG (`CP210x`, `CH340`, `FTDI`, `Espressif JTAG`), TCP, Wi-Fi HTTP/WebSocket, mDNS discovery, ArduinoOTA & WebOTA (`/update`) |

---

## Screenshots

<table>
  <tr>
    <td align="center" width="33%">
      <img src="docs/01-splash-screen.jpg" alt="KodeBalok Splash Screen" width="100%" /><br />
      <sub><b>Splash &amp; Brand Identity</b></sub>
    </td>
    <td align="center" width="33%">
      <img src="docs/02-nickname-onboarding.jpg" alt="Nickname Onboarding" width="100%" /><br />
      <sub><b>Onboarding Setup</b></sub>
    </td>
    <td align="center" width="33%">
      <img src="docs/03-sketch-list-home.jpg" alt="Sketch List Home" width="100%" /><br />
      <sub><b>Sketch Manager (Room DB)</b></sub>
    </td>
  </tr>
  <tr>
    <td align="center" width="33%">
      <img src="docs/04-block-flyout-conditionals.jpg" alt="Block Flyout Drawer" width="100%" /><br />
      <sub><b>Category Palette &amp; Flyout</b></sub>
    </td>
    <td align="center" width="33%">
      <img src="docs/05-visual-block-workspace.jpg" alt="Visual Block Workspace" width="100%" /><br />
      <sub><b>Drag-and-Drop Block Canvas</b></sub>
    </td>
    <td align="center" width="33%">
      <img src="docs/06-split-cpp-code-preview.jpg" alt="Split Arduino C++ Preview" width="100%" /><br />
      <sub><b>Live ESP32 C++ Split View</b></sub>
    </td>
  </tr>
  <tr>
    <td align="center" width="33%">
      <img src="docs/07-compile-progress-log.jpg" alt="Compiler Progress & Log" width="100%" /><br />
      <sub><b>Verification &amp; Build Log Console</b></sub>
    </td>
    <td align="center" width="33%">
      <img src="docs/08-serial-monitor-gpio.jpg" alt="Serial Monitor & Real-Time GPIO" width="100%" /><br />
      <sub><b>Serial Monitor &amp; Live GPIO</b></sub>
    </td>
    <td align="center" width="33%">
      <img src="docs/09-wifi-ota-blocks.jpg" alt="ESP32 WiFi and OTA Blocks" width="100%" /><br />
      <sub><b>ESP32 Wi-Fi &amp; OTA Blocks</b></sub>
    </td>
  </tr>
</table>

---

## Project Structure

```text
KodeBalok/
├── .github/
│   └── workflows/
│       └── build-apk.yml                # CI/CD: Unit tests, Debug & Signed Release APK/AAB
├── app/                                 # Android Kotlin + Jetpack Compose Application
│   ├── build.gradle.kts                 # Dependencies, signingConfigs, SDK 24-36 setup
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml      # Landscape lock, Wi-Fi/Multicast/USB Host permissions
│       │   ├── res/                     # Adaptive icons, XML configs, strings, themes
│       │   └── java/com/example/
│       │       ├── MainActivity.kt      # Edge-to-edge host & screen routing
│       │       ├── data/
│       │       │   ├── AppDatabase.kt           # Room DB definition
│       │       │   ├── SketchDao.kt             # Sketch CRUD queries
│       │       │   ├── SketchEntity.kt          # Persisted block graph JSON
│       │       │   ├── SketchRepository.kt      # Local sketch persistence & .blockoli.json I/O
│       │       │   └── PreferencesRepository.kt # DataStore (nickname, board, compiler URL, IP/ports)
│       │       ├── engine/
│       │       │   ├── CppGenerator.kt          # Block AST -> Arduino ESP32 C++ (.ino)
│       │       │   └── Esp32Compiler.kt         # Local AST/GPIO checks + remote /compile HTTP client
│       │       ├── hardware/
│       │       │   └── Esp32DeviceManager.kt    # USB Serial, TCP, WebSocket, mDNS & OTA flashing
│       │       ├── model/
│       │       │   ├── BlockCatalog.kt          # Full categorized block toolbox
│       │       │   └── BlockModels.kt           # AST nodes, pins & Esp32Board FQBN targets
│       │       ├── ui/
│       │       │   ├── components/              # Mascot & onboarding illustrations
│       │       │   ├── screens/                 # Splash, Nickname, Home, Workspace screens
│       │       │   ├── theme/                   # Peach & Rose Material 3 theme
│       │       │   └── workspace/               # Geras canvas, flyout, C++ split, Monitor & OTA dialogs
│       │       └── viewmodel/
│       │           └── BlockoliViewModel.kt     # Unidirectional MVVM StateFlow & undo/redo stack
│       └── test/java/com/example/       # Unit & Robolectric tests
├── compile-server/                      # Real ESP32 arduino-cli Firmware Build & Lifecycle Backend
│   ├── Dockerfile                       # Node 20 + arduino-cli + esp32:esp32 core + 7 Arduino libs
│   ├── docker-compose.yml               # Local / VPS deployment with persistent library & cache volumes
│   ├── openapi.mjs                      # OpenAPI 3.0.3 spec & interactive Swagger UI (/docs)
│   ├── package.json
│   ├── server.mjs                       # Authenticated HTTP API (Compile, Libraries, Cores, Jobs)
│   └── test/server.test.mjs             # Node test suite for auth, Swagger, lifecycle & binary picking
├── docs/                                # App screenshots used in README
├── gradle/libs.versions.toml            # Centralized version catalog
└── README.md
```

---

## System Architecture

Because Android devices cannot bundle the desktop `xtensa-esp32-elf-gcc` / `riscv32` cross-compiler toolchain inside a lightweight APK, **KodeBalok** uses a **hybrid client-server architecture**:

- **Offline / Local Mode (Compiler URL blank):** Transpiles blocks to Arduino C++, validates ESP32 hardware pin constraints locally, estimates static footprint, and lets you export `.ino` source.
- **Full Binary Mode (Compiler URL configured):** Sends the generated C++ and target `fqbn` to `compile-server/`, which compiles a real `.ino.bin` via `arduino-cli` and returns the binary + MD5 for immediate **ArduinoOTA / WebOTA** flashing onto the ESP32.

```mermaid
flowchart LR
    subgraph Android["KodeBalok Android App (Kotlin + Jetpack Compose)"]
        UI["Visual Block Canvas & Split C++ View"]
        VM["BlockoliViewModel (MVVM)"]
        Cpp["CppGenerator (.ino AST Transpiler)"]
        LocalCheck["Esp32Compiler (Pin / ADC2 / Syntax Validator)"]
        Storage["Room DB + DataStore"]
        DevMgr["Esp32DeviceManager"]
    end

    subgraph Backend["compile-server (Docker · Node 20 · arduino-cli)"]
        API["Authenticated HTTP API (:8080)<br/>Swagger /docs · /compile · /libraries · /cores · /jobs"]
        CLI["arduino-cli + esp32:esp32 Core<br/>(xtensa/riscv32 GCC + Persistent Libraries)"]
    end

    subgraph Device["ESP32 Hardware"]
        ESP["ESP32 / ESP32-S3 / ESP32-C3<br/>Serial · Live GPIO · ArduinoOTA / WebOTA"]
    end

    UI --> VM
    VM --> Storage
    VM --> Cpp
    Cpp --> LocalCheck
    LocalCheck -- "1. X-API-Key + POST /compile<br/>(auto-installs missing libs)" --> API
    API --> CLI
    CLI -- "2. Compiled .ino.bin + MD5 + GCC logs" --> LocalCheck
    LocalCheck -- "3. Firmware bytes" --> DevMgr
    LocalCheck -. "Or Export .ino (Offline)" .-> UI
    DevMgr -- "USB OTG Serial / TCP / WebSocket" --> ESP
    DevMgr -- "ArduinoOTA (UDP+TCP 3232) / HTTP /update" --> ESP
```

---

## Tech Stack

| Component | Technology | Version | Role |
| --- | --- | --- | --- |
| **Android UI** | Kotlin + Jetpack Compose + Material 3 | Kotlin `2.4.21` / BOM `2024.09.00` | Landscape-locked visual IDE & custom Geras block renderer |
| **Android Architecture** | MVVM + StateFlow + Coroutines | `1.10.2` | Reactive workspace state, undo/redo, streaming logs |
| **Local Persistence** | Room + KSP + DataStore | Room `2.7.0` / DataStore `1.1.7` | Offline sketch storage & endpoint/board preferences |
| **Networking & USB** | OkHttp + Java Sockets + NSD + `UsbManager` | OkHttp `4.10.0` | Compiler HTTP calls, mDNS, WebSocket/TCP serial & OTA |
| **Backend Runtime** | Node.js (zero-dependency `node:http`) | `20 LTS` | Request validation, concurrency queue & temp sandbox management |
| **Firmware Toolchain** | `arduino-cli` + `esp32:esp32` Core | Latest | Real GCC compilation for `esp32`, `esp32s3`, `esp32c3` |
| **Pre-installed Libs** | Arduino Library Manager | — | `ESP32Servo`, `Adafruit NeoPixel`, `DHT`, `LiquidCrystal I2C`, `TM1637`, `LedControl` |
| **CI/CD** | GitHub Actions + `apksigner` + `zipalign` | JDK `21` / AGP `9.1.1` | Automated tests, v2/v3 signed Debug & Release APK/AAB |

---

## How to Build

### 1. Build the Android App

**Prerequisites:** JDK 21, Android SDK (`compileSdk 36`, `minSdk 24`), Gradle Wrapper (`./gradlew`).

```bash
git clone <your-repo-url>
cd KodeBalok
chmod +x gradlew

# Decode included debug keystore
base64 -d debug.keystore.base64 > debug.keystore

# Run unit tests
./gradlew :app:testDebugUnitTest

# Build Debug APK -> app/build/outputs/apk/debug/app-debug.apk
./gradlew :app:assembleDebug

# Optional: Build Signed Release APK & AAB (requires upload keystore with alias "upload")
export KEYSTORE_PATH="/path/to/my-upload-key.jks"
export STORE_PASSWORD="your_store_password"
export KEY_PASSWORD="your_key_password"
./gradlew :app:assembleRelease :app:bundleRelease
```

### 2. Run the ESP32 Compile Server (`compile-server/`)

```bash
cd compile-server

# Run backend unit tests
npm test

# Optional: enable API Key authentication
export API_KEY="your-strong-api-key"

# Build and start the real arduino-cli ESP32 compiler via Docker Compose
docker compose up -d --build

# Verify server health & open interactive Swagger UI
curl http://localhost:8080/health
# Browser: http://localhost:8080/docs (OpenAPI JSON: /openapi.json)
```

> **Note:** First Docker image build downloads the `esp32:esp32` toolchain (~1 GB) and pre-warms the core cache so subsequent sketch compiles run in seconds. Missing `#include` libraries are also auto-installed at runtime and persisted in Docker volumes (`arduino_user`, `arduino_cache`).

---

## How to Deploy

### A. Deploy the Android APK (GitHub Actions CI/CD)

1. Push to `main`/`master` or trigger **KodeBalok Android CI Build** manually via `workflow_dispatch`.
2. Download **`kodebalok-release-apk`** or **`kodebalok-debug-apk`** from **Actions → Artifacts** (both signed with `apksigner` v2/v3 and verified via `zipalign`).
3. *(Optional)* Add GitHub repository secrets:
   - `RELEASE_KEYSTORE_BASE64` (base64-encoded `.jks` with `keyAlias = "upload"`), `STORE_PASSWORD`, `KEY_PASSWORD` — for production APK signing.
   - `COMPILER_SERVER_URL` & `COMPILER_API_KEY` — baked into `BuildConfig` as default backend URL & API key so users don't have to enter them manually.
4. Push a version tag (`git tag v1.0.0 && git push origin v1.0.0`) to automatically publish `.apk` & `.aab` to **GitHub Releases**.

### B. Deploy the ESP32 Compile Backend (Local LAN, VPS, or Cloud Run)

- **Local PC / Raspberry Pi / VPS (Docker):**
  ```bash
  cd compile-server
  API_KEY=your-strong-api-key docker compose up -d --build
  ```
  Then open **Settings** in KodeBalok, enter **Server URL** (e.g., `http://192.168.1.50:8080`) + **API Key**, and tap **Test Connection** to verify auth and manage installed Arduino libraries.

- **Interactive API Docs (Swagger UI):** Visit `http://<host>:8080/docs` (spec at `/openapi.json`) to inspect and test `/compile`, `/libraries`, `/libraries/search`, `/libraries/install`, `/cores`, `/cores/update`, and `/jobs/{id}`.

- **Google Cloud Run:**
  ```bash
  cd compile-server
  gcloud run deploy kodebalok-compiler \
    --source . \
    --port 8080 \
    --memory 2Gi \
    --cpu 2 \
    --timeout 120 \
    --allow-unauthenticated
  ```
  Paste the deployed `https://...run.app` URL into **Compiler URL** in KodeBalok's Settings dialog.

### C. Flash Firmware to ESP32 Hardware

1. **With Compile Server:** Tap **Compile** → wait for `Compile Successful (.bin Ready)` → tap **Flash via OTA** → scan mDNS or enter ESP32 IP (`3232` for ArduinoOTA, `80` for WebOTA `/update`).
2. **Without Compile Server:** Tap **Compile** (runs local pin/AST validation) → tap **Export `.ino`** → compile & upload from Arduino IDE / PlatformIO, or pick an existing `.bin` inside **Upload OTA**.

---

<div align="center">
  <sub>Built with Kotlin, Jetpack Compose, and arduino-cli for the ESP32 Maker Community.</sub>
</div>

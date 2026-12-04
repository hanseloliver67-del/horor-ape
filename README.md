# Hollow Ape

A **3D first-person survival horror** Android game built with **Kotlin**, **Jetpack Compose**, and a custom **OpenGL ES 2.0** engine—inspired by Gorilla Tag horror fangames.

You are trapped inside **Sector 09**, a pitch-dark abandoned concrete bunker and dead pine forest. Your only light is a flickering flashlight with limited battery. Restore all **5 emergency fuses** to unlock the north blast gate while evading **Subject-09**—a legless, knuckle-walking ape monstrosity with glowing crimson eyes, snapping jaws, and oversized bloodied claws.

---

## Key Features

- **Real-Time 3D First-Person Engine (`OpenGL ES 2.0`)**
  - Dynamic spotlight flashlight with battery drain, proximity horror flicker, and exponential pitch-black distance fog.
  - Emissive glowing crimson eyes, fuse relays, battery cells, and exit gate beacons that pierce through the darkness.
  - First-person Gorilla-Tag-style viewmodel arms gripping your flashlight with walk bobbing and lunge animations.
- **Gorilla-Tag-Inspired Monster AI (`Subject-09`)**
  - Articulated 3D creature with hunched torso, hinged snapping jaw, blood-stained claws, and alternating knuckle-walk / savage double-arm gallop animations.
  - Grid-based BFS pathfinding around bunker walls, pillars, crates, and trees.
  - Stealth & awareness mechanics: running or leaving your flashlight on increases detection range.
  - **Brutal First-Person Jumpscare Kill**: Getting caught snaps the camera into Subject-09's face with thrashing claws, screen-slash blood overlays, vibration, and a synthesized horror shriek.
- **Procedural Horror Audio Engine (`AudioTrack`)**
  - Zero external sound files—synthesizes dark ambient drone, proximity-reactive heartbeat (`64–172 BPM`), heavy knuckle-slam footsteps, monster roars, and kill shrieks in real time.
- **Two Threat Modes**
  - **Stalker**: Balanced chase speed and battery drain.
  - **Nightmare**: Thicker darkness fog, faster creature, and harsher battery drain.

---

## Controls

| Action | Control |
| --- | --- |
| **Move** | Left virtual thumbstick |
| **Look Around (360°)** | Drag anywhere on the open viewport |
| **Flashlight** | Flashlight button (turns light on/off to save battery or hide) |
| **Sprint** | Hold Sprint button (uses stamina; louder footsteps) |
| **Gorilla Lunge / Jump** | Hand/Lunge button (forward hop burst to juke corners) |
| **Activate Fuse / Open Gate** | Context-sensitive **ACTIVATE / OPEN** prompt when near |

---

## Tech Stack

- **Language**: Kotlin
- **UI & HUD**: Jetpack Compose + Material 3
- **3D Rendering**: Custom OpenGL ES 2.0 (`GLSurfaceView` + GLSL shaders)
- **Audio**: Real-time PCM synthesis via `android.media.AudioTrack`
- **Build System**: Gradle Kotlin DSL (`agp` + Version Catalog `gradle/libs.versions.toml`)

---

## Getting Started

### Prerequisites

- **Android Studio** (Meerkat / Narwhal or newer) with **JDK 17+**
- **Android SDK 36** (`minSdk = 24`, `targetSdk = 36`)

### Build & Run Locally

1. Clone the repository:
   ```bash
   git clone https://github.com/<your-username>/hollow-ape.git
   cd hollow-ape
   ```
2. Ensure `.env` exists (if not present, copy `.env.example`):
   ```bash
   cp .env.example .env
   ```
3. Build the debug or release APK using the Gradle wrapper:
   ```bash
   ./gradlew assembleDebug
   ./gradlew assembleRelease
   ```
   Or open the root folder directly in **Android Studio** and click **Run**.

### Release APK & GitHub Releases

- Every push to `main`/`master` via GitHub Actions builds and uploads both `hollow-ape-debug-apk` and `hollow-ape-release-apk` artifacts.
- Pushing a version tag (e.g., `git tag v1.0.0 && git push origin v1.0.0`) automatically creates a **GitHub Release** with the signed `app-release.apk` attached.
- Optionally add `KEYSTORE_BASE64`, `STORE_PASSWORD`, and `KEY_PASSWORD` under **Settings → Secrets and variables → Actions** to sign releases with your own upload key.

---

## License

This project is licensed under the MIT License — see the [LICENSE](LICENSE) file for details.

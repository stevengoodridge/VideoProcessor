# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Commands

```bash
./gradlew assembleDebug          # Build debug APK
./gradlew assembleRelease        # Build release APK
./gradlew build                  # Full build
./gradlew clean                  # Clean build outputs
./gradlew installDebug           # Install on connected device/emulator
```

No tests are configured in this project.

## Architecture

**Entry point:** `MainActivity.kt` → sets Material theme → launches `MainScreen` composable.

**`MainScreen.kt`** owns all state and camera lifecycle:
- Manages CameraX `ImageAnalysis` on a background `ExecutorService`
- Holds UI state: `processingMode`, `alpha`, `beta` as `mutableStateOf`
- Renders a control bar (dropdown + text fields) and a `Canvas` displaying processed frames
- Camera permission is requested inline via `rememberLauncherForActivityResult`

**`FrameProcessor.kt`** is a stateless processing object:
- Receives `ImageProxy` frames from CameraX on the background thread
- Converts YUV → Bitmap, applies a `ColorMatrix` transformation based on mode, returns an `ImageBitmap`
- The result is posted back to the main thread via `Handler(Looper.getMainLooper())`

Processing modes: contrast/brightness (alpha/beta params), grayscale, invert.

## Key Config
- `compileSdk 34`, `minSdk 21`, `targetSdk 34`
- Kotlin 1.9.22, AGP 8.2.2, Gradle 8.4
- Android SDK path defined in `local.properties` (`/home/sggoodri/Android/Sdk`)
- App requires `CAMERA` permission; forces landscape orientation

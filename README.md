# VideoProcessor

A sample Android app for exploring real-time camera video display with live processing effects, built with CameraX and Jetpack Compose.

## Purpose

This project demonstrates how to use the Android CameraX library to capture a live camera feed and apply per-frame visual effects in real time. It serves as a testbed for understanding CameraX's `ImageAnalysis` use case and Android's built-in color transformation APIs.

## Video Processing

Effects are applied using Android's **`android.graphics.ColorMatrix` / `ColorMatrixColorFilter`** API — part of the Android SDK's standard graphics library (no third-party dependencies required).

A `ColorMatrix` is a 4×5 matrix applied to each pixel's RGBA channels. It is attached to a `Paint` object as a `ColorMatrixColorFilter`, which is then used when drawing each camera frame to a `Canvas`. Three modes are supported:

| Mode | Description | Parameters |
|---|---|---|
| Contrast/Brightness | Scales (multiplies) and shifts (adds) all color channels | `Multiply` (contrast), `Add` (brightness) |
| Grayscale | Desaturates the image to remove all color | — |
| Invert | Inverts all color channels (negative image) | — |

## Architecture

- **CameraX `ImageAnalysis`** captures frames on a background thread and delivers them as `ImageProxy` objects.
- **`FrameProcessor`** converts each frame to a `Bitmap`, builds the appropriate `ColorMatrix`, and applies it via `Canvas` + `Paint`.
- **Jetpack Compose `Canvas`** displays the processed `ImageBitmap` on the main thread.
- Processing parameters are passed thread-safely via an `AtomicReference`.

## Requirements

- Android device or emulator with a camera
- Android SDK 21+
- Camera permission granted at runtime

## Building

```bash
./gradlew assembleDebug       # Build debug APK
./gradlew installDebug        # Build and install on connected device
```

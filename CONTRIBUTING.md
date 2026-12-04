# Contributing to Hollow Ape

Thank you for your interest in contributing to **Hollow Ape**!

## Development Setup

1. Fork this repository and clone your fork locally.
2. Copy `.env.example` to `.env` before running Gradle locally.
3. Open the project in Android Studio or build via CLI:
   ```bash
   ./gradlew testDebugUnitTest assembleDebug
   ```

## Guidelines

- Follow standard Kotlin and Jetpack Compose conventions.
- Keep OpenGL ES shaders compatible with `GLES20` so the game runs across a wide range of Android devices and emulators.
- Never commit `.env`, `local.properties`, `*.keystore`, or `*.jks` files.
- Verify `./gradlew testDebugUnitTest assembleDebug` passes before opening a Pull Request.

# UCHIHA VPN — Batch 1

This project contains only the UCHIHA VPN launch experience: a native Kotlin + Jetpack Compose splash screen with an original eye mark, restrained crimson atmosphere, awakening animation, brand lockup, and indeterminate loading indicator.

## Scope boundary

- No VPN engine, connection state, backend, permissions, registration, login, or post-splash screen is included.
- `LaunchedEffect` in `UchihaSplashScreen` is the intentional initialization boundary for later batches. It exposes no fake percentage and does not claim a connected state.
- The visual animation uses Compose `Canvas`, deterministic low-volume particles, and hardware-friendly property animation rather than a large asset or continuous high-volume particle system.

## Build and run

Open this directory in Android Studio with an Android SDK installed, then run the `app` configuration on an API 26+ device or emulator.

Command-line equivalent:

```bash
./gradlew :app:assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

The current Manus sandbox has Java but does not have the Android SDK, Gradle, emulator, or ADB installed, so build/run verification must be completed in Android Studio or another Android-equipped environment.

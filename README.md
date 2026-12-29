# Nexora VPN

Nexora VPN is a native Android VPN client using the official Xray/libXray engine. It is not a website. The application includes a branded loading experience, organization approval flow, secure configuration import, Android VPN permission handling, real Xray tunnel startup, Home, Usage, and Settings screens, and foreground connection status.

## Current product flow

Open Nexora VPN → load organization settings → request access → wait for approval → receive administrator-controlled configuration → grant Android VPN permission → connect through Xray-core.

The admin dashboard is intentionally not part of this version. Users cannot create, edit, import, or choose VPN configuration files. Configuration is reserved for an administrator-controlled delivery mechanism that will be connected in the next backend phase. The app refuses to claim a connection without an approved configuration and reports real engine failures to the UI.

## Supported Android ABIs

The release is configured for both ARM64 and ARM32 Android phones:

- `arm64-v8a`
- `armeabi-v7a`

The bundled `app/libs/libXray.aar` contains native libraries for both ABIs.

## Build

Open the project in Android Studio with Android SDK 35, Android NDK 27.2.12479018, and JDK 17+. The release artifact is produced with:

```bash
./gradlew :app:assembleRelease
```

The output is `app/build/outputs/apk/release/app-release.apk`. A signed Play Store bundle requires the owner’s release keystore and signing credentials, which must not be committed to the repository.

## Live VPN requirement

A real connection test requires a reachable Xray server and an administrator-issued configuration with valid credentials, routing, and TLS/REALITY settings. No server credentials are stored in this public repository.

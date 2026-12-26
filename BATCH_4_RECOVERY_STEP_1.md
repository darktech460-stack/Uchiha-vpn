# UCHIHA VPN — Batch 4 Recovery, Step 1

## Outcome

The Android build toolchain was installed and configured user-scoped. The existing UCHIHA VPN app now builds successfully. The official libXray AAR could not be generated because the sandbox host is Linux ARM64 and the official gomobile/NDK host tooling does not support this host architecture.

No fake library, fake VLESS credentials, fake server, VPN connection, or UI redesign was added.

## Installed and verified

- Go `go1.27.5 linux/arm64` — already present
- Java `OpenJDK 21.0.13.1` — already present
- gomobile and gobind — installed in `/home/ubuntu/.local/bin`
- Gradle `8.9` — installed in `/home/ubuntu/.local/gradle/gradle-8.9`
- Android command-line tools — installed in `/home/ubuntu/android-sdk/cmdline-tools/latest`
- Android SDK Platform 35
- Android SDK Build-Tools `35.0.0`
- Android Platform-Tools / ADB `37.0.3`
- Android NDK `27.2.12479018`

The environment is reproducible through `/home/ubuntu/.android-build-env`, sourced from `/home/ubuntu/.bashrc`.

## Commands executed

```bash
GOBIN=/home/ubuntu/.local/bin go install golang.org/x/mobile/cmd/gomobile@latest
GOBIN=/home/ubuntu/.local/bin go install golang.org/x/mobile/cmd/gobind@latest

sdkmanager "platform-tools" "platforms;android-35" \
  "build-tools;35.0.0" "ndk;27.2.12479018"

/home/ubuntu/.local/gradle/gradle-8.9/bin/gradle \
  :app:assembleDebug --no-daemon

cd third_party/libXray
python3 build/main.py android
```

## Existing app build result

The existing Android project builds successfully after fixing two project configuration issues found during the recovery:

1. Added `android.useAndroidX=true` to `gradle.properties`.
2. Aligned Java compilation with the existing Kotlin JVM target using Java 17.
3. Removed an invalid explicit Compose `weight` import exposed by Kotlin compilation.

Generated artifact:

```text
app/build/outputs/apk/debug/app-debug.apk
```

The APK size is approximately 9.7 MB.

## Official libXray result

The official libXray builder downloaded and resolved Go dependencies, then failed during `gomobile init` with:

```text
panic: unsupported GOARCH: arm64
```

The host is:

```text
Linux aarch64
```

The installed Android NDK provides Linux host tools under `linux-x86_64`, not Linux ARM64. No `libXray.aar` or `libXray-sources.jar` was generated.

ADB is installed and starts correctly, but no Android device or emulator is attached, so there was no APK install or runtime test.

## Exact next step

Run the official libXray Android build on a Linux x86_64 or other supported host architecture with the Android SDK/NDK and gomobile available:

```bash
cd third_party/libXray
python3 build/main.py android
```

Then copy the generated official `libXray.aar` into the Android project’s reviewed native dependency path and continue with the separate Xray/VpnService integration work only after the AAR is successfully generated and inspected.

Step 1 is complete and stopped here. No Batch 5 work was started.

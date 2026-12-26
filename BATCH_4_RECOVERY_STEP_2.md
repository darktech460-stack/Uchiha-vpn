# UCHIHA VPN — Batch 4 Recovery, Step 2

## Outcome

No `libXray.aar` was generated in this ARM64 sandbox. The environment has FEX x86/x86_64 ELF emulation, but it is not stable enough to serve as a supported x86_64 Go/Android build host.

The existing UCHIHA VPN app and UI were preserved. No native library was fabricated and no Xray integration was added.

## Environment options inspected

The host is Linux ARM64 (`aarch64`). Docker, Podman, nerdctl, qemu-x86_64, and qemu-x86_64-static are not installed. FEX is registered through binfmt and `/usr/local/bin/FEX-static`; the Android NDK contains only `linux-x86_64` host tools.

The official sources remain pinned:

- Xray-core: `cb0b20ee851d7fd68a903756b0c6ae3cd6486349`
- libXray: `8c213f5d626af7df39b0878773c4fc960dbf28e4`

## FEX attempt

An official x86_64 Go 1.27.5 toolchain was downloaded to `/home/ubuntu/go-amd64`. The x86_64 Go binary starts under FEX and reports:

```text
go version go1.27.5 linux/amd64
```

However, normal Go operations are unstable under this emulation. `go env` and `go install golang.org/x/mobile/cmd/gomobile@latest` terminate with SIGSEGVs inside Go runtime and standard-library code, including `os`, `sync`, and `crypto/x509`. Setting `GOENV=off` did not resolve the crash.

The native ARM64 gomobile binary also remains blocked at:

```text
panic: unsupported GOARCH: arm64
```

Therefore FEX cannot be treated as a genuine supported x86_64 build environment for this native artifact.

## Artifact result

No file was generated at:

```text
third_party/libXray/libXray.aar
```

No `libXray-sources.jar` or native Android libraries were generated either.

## Exact external build procedure

Use a genuine Linux x86_64 host or CI runner. Do not use this ARM64/FEX environment for the native build.

Install Go 1.27.5 x86_64, JDK 21, Python 3, Android command-line tools, Android Platform 35, Build-Tools 35.0.0, Android NDK 27.2.12479018, and gomobile:

```bash
export ANDROID_SDK_ROOT="$HOME/android-sdk"
export ANDROID_HOME="$ANDROID_SDK_ROOT"
export ANDROID_NDK_HOME="$ANDROID_SDK_ROOT/ndk/27.2.12479018"
export PATH="$HOME/go/bin:$ANDROID_SDK_ROOT/cmdline-tools/latest/bin:$ANDROID_SDK_ROOT/platform-tools:$PATH"

GOBIN="$HOME/go/bin" go install golang.org/x/mobile/cmd/gomobile@latest
GOBIN="$HOME/go/bin" go install golang.org/x/mobile/cmd/gobind@latest
gomobile init
```

Use the existing pinned source trees, then run the official command exactly:

```bash
cd third_party/libXray
python3 build/main.py android
```

The official builder should produce:

```text
third_party/libXray/libXray.aar
third_party/libXray/libXray-sources.jar
```

Verify the result before any integration:

```bash
sha256sum libXray.aar libXray-sources.jar
unzip -l libXray.aar | grep -E 'classes.jar|jni/.+/(libXray|libgojni)\.so'
unzip -l libXray.aar | grep -E 'jni/(arm64-v8a|armeabi-v7a|x86_64|x86)/'
```

## Existing app build status

The existing app still builds successfully with the recovered local Gradle/Android toolchain and produces:

```text
app/build/outputs/apk/debug/app-debug.apk
```

No Android device or emulator is attached, so no install or runtime test was performed.

Step 2 is complete and stopped. No library integration and no Batch 5 work were started.

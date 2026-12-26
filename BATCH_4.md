# UCHIHA VPN — Batch 4: Xray-core Integration Audit

## Result

The official Xray sources were obtained and pinned locally, but native Android integration could not be completed in this sandbox. No fake engine, fake VLESS credentials, fake tunnel, or false connected state was added.

## Official sources used

- Xray-core: https://github.com/XTLS/Xray-core
  - Checked-out revision: `cb0b20ee851d7fd68a903756b0c6ae3cd6486349`
  - License: Mozilla Public License 2.0
- libXray: https://github.com/XTLS/libXray
  - Checked-out revision: `8c213f5d626af7df39b0878773c4fc960dbf28e4`
  - License: MIT

The official libXray wrapper is the appropriate Android route. Its documented Android build uses `gomobile bind -target android`, supports Android API 21+, and exposes the structured `Invoke` API. Xray-core's own README also documents Android builds with Go and the Android NDK toolchain.

## Why native integration is blocked

The sandbox has Go, but it does not have `gomobile`, Gradle, the Android SDK, Android NDK, or ADB. Running the official command:

```bash
cd third_party/libXray
python3 build/main.py android
```

resolved Go dependencies and then failed at the official builder's `gomobile init` step with `FileNotFoundError: gomobile`.

Because the native AAR/shared library cannot be produced and loaded, this batch does not add an unverified JNI bridge or claim that Xray-core starts on Android.

## Configuration and security boundary

The future approved-configuration path must accept administrator-issued VLESS + TLS JSON or a validated VLESS share link, then validate the Xray configuration before starting the core. TLS verification must remain enabled; Xray's official TLS documentation warns that disabling certificate verification is insecure. UUIDs, server addresses, SNI, certificates, and any administrator secrets must be supplied at runtime through protected storage or an approved backend, never committed to public source.

A real connection test also requires an administrator-provided VLESS + TLS server configuration and an Android device/emulator with the generated native artifact. None was available, so no tunnel, connection status, or server health is claimed.

## Preserved application state

Batch 1, Batch 2, and Batch 3 UI and routing remain unchanged. The existing Home screen continues to show `WAITING FOR ADMIN APPROVAL`, `DISCONNECTED`, and unavailable metrics. No Android VPN permission or service was added without a verified engine path.

## Remaining work

Install the Android toolchain and gomobile, build the official libXray AAR for the supported ABIs, add the generated artifact through a reviewed Gradle dependency path, implement the Android `VpnService`/protect-fd bridge, validate administrator-issued configuration, and test start, stop, failure, and termination behavior against a real approved VLESS + TLS server.

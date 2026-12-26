# UCHIHA VPN — Batch 4 Recovery, Step 3

## Result

No external GitHub Actions run was dispatched because this session has no enabled GitHub connector, no repository remote, and no authorized `gh` session. A complete workflow was prepared locally instead.

## Workflow created

```text
.github/workflows/build-libxray-android.yml
```

The workflow uses a genuine GitHub-hosted `ubuntu-24.04` x86_64 runner and performs the following steps:

- Checks out the application repository.
- Removes any stale native source copies in CI.
- Checks out official XTLS/Xray-core at `cb0b20ee851d7fd68a903756b0c6ae3cd6486349`.
- Checks out official XTLS/libXray at `8c213f5d626af7df39b0878773c4fc960dbf28e4`.
- Configures JDK 21 and Go 1.27.5.
- Installs Android Platform 35, Build-Tools 35.0.0, Platform-Tools, and NDK 27.2.12479018.
- Installs and initializes gomobile/gobind.
- Runs the official command exactly:

```bash
python3 build/main.py android
```

- Verifies both `libXray.aar` and `libXray-sources.jar` are non-empty and valid archives.
- Verifies native library entries for `arm64-v8a`, `armeabi-v7a`, `x86_64`, and `x86`.
- Records SHA-256 hashes, archive contents, and the complete build log.
- Uploads the verified artifacts and logs as a workflow artifact.

The workflow has read-only repository permissions and does not use signing keys, credentials, VLESS secrets, or private server configuration.

## Local validation

The workflow file was checked for required pinned revisions, official repositories, exact build command, artifact verification, and no secret references. It was not dispatched because GitHub access is not configured in this session.

## Exact action required

1. Create or open the GitHub repository containing the UCHIHA VPN project.
2. Add `.github/workflows/build-libxray-android.yml` from this project.
3. Push the workflow and project source to GitHub.
4. Open the repository’s **Actions** tab.
5. Select **Build official libXray Android artifact**.
6. Select **Run workflow**.
7. After completion, download the `libxray-android-<commit>` artifact and inspect the uploaded build log, SHA-256 file, and AAR contents.

The expected generated paths inside the runner are:

```text
third_party/libXray/libXray.aar
third_party/libXray/libXray-sources.jar
```

## Current result

- Genuine x86_64 runner provisioned: **No; workflow prepared only**
- GitHub Actions run executed: **No; GitHub connector unavailable**
- `libXray.aar` generated: **No local artifact**
- Existing UCHIHA VPN UI modified: **No**
- Batch 5 started: **No**

Step 3 is complete and stopped for approval.

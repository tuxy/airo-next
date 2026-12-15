# Airo 2.0.0 builds

These are local development builds. Official GitHub Releases are built and
signed by `.github/workflows/main.yml` using the release JKS; they use the
version in [`../version.properties`](../version.properties) and are published on
the repository's Releases page. Both APKs here are built from the source in this
directory.

| File | Package | Notes |
|---|---|---|
| `airo-2.0.0-release-debugkey.apk` | `com.tuxy.airo` | Minified with R8, signed with the Android debug key. For local testing only — **not** a store-ready signature. |
| `airo-2.0.0-debug.apk` | `com.tuxy.airo.debug` | Debug build, no R8. Opens the same UI. |

Install with:

```bash
adb install -r airo-2.0.0-release-debugkey.apk
```

The release build is the one that can replace an existing Airo 1 install and
import its old `flight_database` through Settings → Data & privacy. A real
release should be signed with the project release keystore (see
[`../docs/RELEASING.md`](../docs/RELEASING.md)); the signed artifacts are produced
by the `main` branch workflow, not by these local files.

The release APK is signed with:

```
C=US, O=Android, CN=Android Debug
SHA-256: 482109b0cb4368ea6b61bd3b34b84cc47e6ab1ccfec200bc42da7a44657dd452
```

`SHA256SUMS` contains the APK checksums. `airo-2.0.0-release-mapping.txt.gz` is
the R8 mapping for crash triage.

Debug-only visual fixture (not available in release):

```bash
adb shell am start -n com.tuxy.airo.debug/com.tuxy.airo.MainActivity --ez demo true
```

This inserts a sample SQ318 with a demo boarding pass and two past flights; it
is useful for screenshots and manual layout checks.

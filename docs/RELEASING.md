# Releasing Airo

Airo has two branch roles:

| Branch | Trigger | What runs |
|---|---|---|
| `dev` | push to `dev`, pull requests to `dev`/`main` | Standard CI: unit tests and lint only. No release build, no signing, no publishing. |
| `main` | every push to `main` | Tests/lint, signed release APK build, artifact upload, and a GitHub Release when the version has not been released yet. |

The workflows are:

- [`.github/workflows/ci.yml`](../.github/workflows/ci.yml) — dev/PR CI
- [`.github/workflows/main.yml`](../.github/workflows/main.yml) — main rebuild + release

Do feature work on `dev`. Merge to `main` when the change should ship.

## Versioning

`version.properties` at the repository root is the single source of truth:

```properties
VERSION_NAME=2.0.0
VERSION_CODE=20000
```

- `VERSION_NAME` must be semver: `MAJOR.MINOR.PATCH`, optionally with a
  pre-release suffix such as `2.1.0-rc.1`.
- `VERSION_CODE` must be a positive integer greater than every previously
  released APK.
- `app/build.gradle.kts` reads the file and fails configuration if either value
  is missing or invalid.
- The main workflow reads the same file. It will not release a version whose
  `VERSION_NAME` is not proper semver.

### Main-branch release semantics

Every push to `main` rebuilds the signed release APK. It publishes a GitHub
Release only when the release **does not already exist**:

1. Read `VERSION_NAME` / `VERSION_CODE`.
2. Look for the GitHub Release `v<VERSION_NAME>`.
3. If that release exists, rebuild and upload the release files to the workflow
   run, but do not overwrite the existing GitHub Release. Bump the version to
   publish again.
4. If no release exists and no tag with that name exists, build, verify and
   create the release. The release action creates tag `v<VERSION_NAME>` at the
   pushed `main` commit.
5. If a tag exists without a matching release, the workflow fails rather than
   guessing which commit the tag belongs to. Bump the version or delete the
   stale tag.

A manual **Actions → Main → Run workflow** follows the same logic. Publishing
does not require pushing tags by hand.

### Releasing a new version

1. Bump both values in `version.properties` (for example `2.1.0` / `20100`).
2. Commit on `dev`, then merge/push to `main`.
3. The main workflow builds the signed artifacts and creates
   `v2.1.0` + GitHub Release.
4. Never reuse or force-move a published tag. If a release is wrong, publish a
   new version.

## Release history

| Version | Published | Signing certificate SHA-256 | Notes |
| --- | --- | --- | --- |
| `2.0.0` | 2026-12-15 | `32:EC:3F:AC:AA:78:D5:83:3E:E4:33:30:74:68:E7:DA:6F:B3:49:30:5F:EB:FD:F2:5A:54:8A:1F:D4:D8:65:AD` | First GitHub Actions release from `main`; APK and checksums attached; release title is the version number. |

Verify a downloaded release APK against the key fingerprint:

```bash
bash "$ANDROID_HOME/build-tools/37.0.0/apksigner" verify --print-certs airo-2.0.0.apk
```

## Release signing

The GitHub Actions secrets are:

- `ANDROID_KEYSTORE_BASE64` — base64 encoding of the JKS file
- `ANDROID_KEYSTORE_PASSWORD` — keystore password
- `ANDROID_KEY_ALIAS` — key alias (currently `airo`)
- `ANDROID_KEY_PASSWORD` — key password

Keep the keystore and passwords out of git. The repository `.gitignore` excludes
`*.jks`, `*.keystore`, `*.p12`, `*.jks.b64` and `.secrets`.

### Generate a release key

The Airo release key for this repository was generated at
`~/.config/airo-release/airo-release.jks` (keep a secure backup; losing it
means future releases cannot update installed APKs). To generate a replacement:

```bash
mkdir -p ~/.config/airo-release && chmod 700 ~/.config/airo-release

PASSWORD="$(python3 -c 'import os, binascii; print(binascii.hexlify(os.urandom(24)).decode())')"
keytool -genkeypair -v \
  -keystore ~/.config/airo-release/airo-release.jks \
  -storetype JKS \
  -alias airo \
  -keyalg RSA \
  -keysize 4096 \
  -validity 10000 \
  -storepass "$PASSWORD" \
  -keypass "$PASSWORD" \
  -dname "CN=Airo, OU=Android, O=Airo, L=Ho Chi Minh City, C=VN"

base64 -w0 ~/.config/airo-release/airo-release.jks \
  > ~/.config/airo-release/airo-release.jks.b64
```

Store the passwords in a password manager. On macOS use
`base64 -i file | tr -d '\n' > file.b64`.

### Set the GitHub secrets

With an authenticated `gh` (or `GH_TOKEN` with repo admin access):

```bash
gh secret set ANDROID_KEYSTORE_BASE64 --repo tuxy/airo-next \
  < ~/.config/airo-release/airo-release.jks.b64
gh secret set ANDROID_KEYSTORE_PASSWORD --repo tuxy/airo-next
gh secret set ANDROID_KEY_ALIAS --repo tuxy/airo-next
gh secret set ANDROID_KEY_PASSWORD --repo tuxy/airo-next
```

The workflow fails before building if any of the four secrets is missing. It
also passes `-PrequireReleaseSigning=true` so a debug-signed build can never be
published as a release.

## Local release build

```bash
export ANDROID_KEYSTORE_BASE64="$(cat ~/.config/airo-release/airo-release.jks.b64)"
export ANDROID_KEYSTORE_PASSWORD='...'
export ANDROID_KEY_ALIAS=airo
export ANDROID_KEY_PASSWORD='...'

./gradlew --no-configuration-cache -PrequireReleaseSigning=true \
  :app:assembleRelease :app:bundleRelease
```

`--no-configuration-cache` is required for the base64 keystore path because the
keystore is materialised during configuration at `build/signing/airo-release.keystore`
(owner-only, ignored by git, deleted by CI after the build). The legacy
`RELEASE_STORE_FILE` / `RELEASE_STORE_PASSWORD` / `RELEASE_KEY_ALIAS` /
`RELEASE_KEY_PASSWORD` path is still supported for a keystore file already on
disk.

Without any signing input, local release builds still fall back to the debug
key for smoke testing; only the main workflow passes
`-PrequireReleaseSigning=true`.

## Release outputs

The main workflow stages and uploads:

- `airo-<version>.apk` — minified, release-signed APK
- `SHA256SUMS`

The GitHub Release title is just the version number (for example `2.0.0`),
and the tag is `v2.0.0`. AAB and R8 mapping files are intentionally not
published as release assets.

It verifies the APK with `apksigner verify --verbose --print-certs` before upload.
The run's **Actions → Main** page keeps the files as a workflow artifact, and
the GitHub Release attaches the same set.

## Local validation with act

`act` comes from nixpkgs; Docker is required for non-dry-run execution.

```bash
nix shell nixpkgs#act -c act --version
nix shell nixpkgs#act nixpkgs#actionlint -c actionlint .github/workflows/*.yml
nix shell nixpkgs#act -c act -l
nix shell nixpkgs#act -c act --validate -W .github/workflows/main.yml
nix shell nixpkgs#act -c act --validate -W .github/workflows/ci.yml
```

To dry-run the main workflow locally:

```bash
nix shell nixpkgs#act -c act workflow_dispatch \
  --dryrun \
  -P ubuntu-latest=catthehacker/ubuntu:act-latest \
  -W .github/workflows/main.yml
```

A full local run needs the repository remote, a real `GITHUB_TOKEN` for the
release API, and the four signing secrets. That would create a real GitHub
Release, so point it at a scratch repository unless you intend to publish. The
first actual release is expected to be produced by GitHub Actions after a push
to `main`, not by a local `act` run.

## What is deliberately not covered

- No instrumented device tests in CI yet.
- No push/PR APK build on `dev`; dev CI is tests + lint only by design.
- No automatic version bump; the version is explicit in `version.properties`.
- No Play Store upload.

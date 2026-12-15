# Releasing Airo

Airo releases are built and published by
[`.github/workflows/release.yml`](../.github/workflows/release.yml).
Pushing a version tag (`v*`) runs the pipeline; it can also be started by hand
with **Actions → Release → Run workflow** and an existing tag.

The pipeline:

1. checks out the tag and verifies that the tag matches `versionName` in
   `app/build.gradle.kts`;
2. checks that all release-signing secrets are configured;
3. installs JDK 21, Android SDK platform 37.0, build-tools 37.0.0 and Gradle;
4. runs `:app:testDebugUnitTest` and `:app:lintDebug`;
5. builds the minified, release-signed APK and AAB;
6. uploads the APK, AAB, R8 mapping and `SHA256SUMS` to the workflow run;
7. creates or updates the GitHub Release for the tag and attaches the same
   files.

The workflow token only has `contents: write`, which is what the Release API and
asset upload need.

## Versioning

`versionName` and `versionCode` live in `app/build.gradle.kts`. The tag must
equal the `versionName` exactly, with a leading `v` in the tag:

| `versionName` | Tag |
| --- | --- |
| `2.0.0` | `v2.0.0` |
| `2.1.0-rc.1` | `v2.1.0-rc.1` |

Bump `versionCode` to a value greater than every previously released APK. The
workflow fails with an explicit error if the tag and `versionName` disagree, so
a tag can never publish an APK whose reported version is different.

## One-time setup

### 1. Create the release keystore

Keep the keystore outside the repository. Use a long random password and store
a backup somewhere safe: an APK signed with a different key cannot update an
installed Airo release.

```bash
mkdir -p ~/keys/airo && chmod 700 ~/keys/airo

keytool -genkeypair -v \
  -keystore ~/keys/airo/airo-release.jks \
  -storetype JKS \
  -alias airo \
  -keyalg RSA \
  -keysize 4096 \
  -validity 10000
```

`keytool` prompts for the keystore password and the key password. For JKS they
can differ; remember both. (A PKCS12 keystore also works with the same
environment variables, but there the key password must equal the keystore
password.) The alias above is `airo`; use the alias you chose.

Verify the alias and that the passwords work:

```bash
keytool -list -keystore ~/keys/airo/airo-release.jks -alias airo
```

### 2. Base64-encode the keystore

```bash
base64 -w0 ~/keys/airo/airo-release.jks > ~/keys/airo/airo-release.jks.b64
```

On macOS:

```bash
base64 -i ~/keys/airo/airo-release.jks | tr -d '\n' > ~/keys/airo/airo-release.jks.b64
```

Confirm the round trip:

```bash
base64 -d ~/keys/airo/airo-release.jks.b64 > /tmp/airo-check.jks
cmp ~/keys/airo/airo-release.jks /tmp/airo-check.jks
rm /tmp/airo-check.jks
```

A single line without trailing whitespace is safest. The Gradle build strips
whitespace before decoding, so wrapped base64 is accepted too, but do not add
shell quotes to the secret value.

### 3. Add GitHub Actions secrets

In the repository: **Settings → Secrets and variables → Actions → New repository
secret**, or with the GitHub CLI:

```bash
gh secret set ANDROID_KEYSTORE_BASE64   < ~/keys/airo/airo-release.jks.b64
gh secret set ANDROID_KEYSTORE_PASSWORD   # paste the keystore password
gh secret set ANDROID_KEY_ALIAS           # e.g. airo
gh secret set ANDROID_KEY_PASSWORD        # paste the key password
```

Passing the base64 secret through stdin avoids putting it in your shell history.
`gh secret set` prompts for the three plain values.

The workflow reads exactly these four names:

| Secret | Value |
| --- | --- |
| `ANDROID_KEYSTORE_BASE64` | base64 of the JKS file |
| `ANDROID_KEYSTORE_PASSWORD` | keystore password |
| `ANDROID_KEY_ALIAS` | key alias inside the keystore |
| `ANDROID_KEY_PASSWORD` | key password |

Never commit `airo-release.jks`, its base64 export, passwords or `.secrets`.
`.gitignore` already excludes `*.jks`, `*.keystore`, `*.p12`, `*.jks.b64` and
`.secrets`. Repository secrets are masked in logs, but fork pull requests do
not receive them; the release workflow only runs on tags/manual dispatches.

## Local builds

Local release builds work with either the base64 environment variables or the
older file-path variables:

```bash
export ANDROID_KEYSTORE_BASE64="$(base64 -w0 ~/keys/airo/airo-release.jks)"
export ANDROID_KEYSTORE_PASSWORD='…'
export ANDROID_KEY_ALIAS='airo'
export ANDROID_KEY_PASSWORD='…'

./gradlew --no-configuration-cache :app:assembleRelease :app:bundleRelease
```

Or, with a keystore that is already on disk:

```bash
export RELEASE_STORE_FILE="$HOME/keys/airo/airo-release.jks"
export RELEASE_STORE_PASSWORD='…'
export RELEASE_KEY_ALIAS='airo'
export RELEASE_KEY_PASSWORD='…'

./gradlew :app:assembleRelease
```

Outputs:

- `app/build/outputs/apk/release/app-release.apk`
- `app/build/outputs/bundle/release/app-release.aab`
- `app/build/outputs/mapping/release/mapping.txt`

If no signing variables are present, release builds intentionally fall back to
the debug key so local smoke tests still work. That APK is **not** distributable.
Pass `-PrequireReleaseSigning=true` to make an unsigned or partially configured
release fail instead:

```bash
./gradlew --no-configuration-cache -PrequireReleaseSigning=true :app:assembleRelease
```

With the base64 variables, the keystore is decoded during configuration to
`build/signing/airo-release.keystore` (git-ignored, owner-readable only). Pass
`--no-configuration-cache` for that path: otherwise a cached configuration can
skip decoding after `./gradlew clean`. The workflow also deletes the decoded
file immediately after the build. Delete it yourself after local signing:

```bash
rm -rf build/signing
```

Check the signature before shipping:

```bash
~/Android/Sdk/build-tools/37.0.0/apksigner verify --print-certs \
  app/build/outputs/apk/release/app-release.apk
```

The certificate fingerprint should match your release keystore, not
`CN=Android Debug`.

## Tag and release

1. Bump `versionName` and `versionCode` in `app/build.gradle.kts` (and update
   `CHANGELOG.md`).
2. Commit the release state.
3. Create an annotated tag on **that commit** and push both:

```bash
git add app/build.gradle.kts CHANGELOG.md
git commit -m "Release 2.0.1"
git tag -a v2.0.1 -m "Airo 2.0.1"
git push origin main
git push origin v2.0.1
```

Pushing the tag starts the workflow. Once it is green, the release at
`https://github.com/<owner>/<repo>/releases/tag/v2.0.1` contains:

| Asset | Description |
| --- | --- |
| `airo-2.0.1.apk` | minified, release-signed APK |
| `airo-2.0.1.aab` | release-signed Android App Bundle |
| `airo-2.0.1-mapping.txt.gz` | R8 mapping for crash deobfuscation |
| `SHA256SUMS` | SHA-256 of the three files above |

Verify the downloads:

```bash
sha256sum -c SHA256SUMS
```

To rebuild or republish an existing tag without moving it, run the workflow
manually:

```bash
gh workflow run release.yml -f version=v2.0.1
```

or use **Actions → Release → Run workflow**. The tag must already exist. The
manual run checks out that tag and creates or updates its release, replacing
assets with the same names. A tag containing `-` (for example
`v2.1.0-rc.1`) is marked as a prerelease.

Do not move or force-push a tag that has already been published: the release
assets no longer match the tag contents. Delete the release and tag, bump the
version, and publish a new tag instead.

## Validating the workflow locally with act

`act` comes from nixpkgs; nothing needs to be installed globally. Docker is
required for non-dry-run execution.

```bash
nix shell nixpkgs#act -c act --version
nix shell nixpkgs#act -c act -l
nix shell nixpkgs#act -c act --validate -W .github/workflows/release.yml
nix shell nixpkgs#actionlint -c actionlint .github/workflows/release.yml
```

Dry-run the manual-dispatch path (validates expressions and the job graph
without creating containers):

```bash
nix shell nixpkgs#act -c act workflow_dispatch \
  --input version=v2.0.1 \
  --dryrun \
  -P ubuntu-latest=catthehacker/ubuntu:act-latest \
  -W .github/workflows/release.yml
```

`-P` pins the runner image and avoids `act`'s interactive image picker on a
fresh machine (the first dry-run also downloads the actions' sources).

A real local run with the release secrets kept in an untracked `.secrets` file:

```bash
umask 077
cat > .secrets <<'EOF'
ANDROID_KEYSTORE_BASE64=<single-line base64 from airo-release.jks.b64>
ANDROID_KEYSTORE_PASSWORD=<keystore password>
ANDROID_KEY_ALIAS=airo
ANDROID_KEY_PASSWORD=<key password>
EOF
chmod 600 .secrets

nix shell nixpkgs#act -c act workflow_dispatch \
  --input version=v2.0.1 \
  --secret-file .secrets \
  --container-architecture linux/amd64 \
  -P ubuntu-latest=catthehacker/ubuntu:act-latest \
  -W .github/workflows/release.yml
```

Notes and limitations:

- The tag named by `--input version=...` must exist in the repository because
  the workflow checks out `refs/tags/<tag>`. `act` may substitute the local
  working copy for `actions/checkout`, so a local run can differ from GitHub
  here; to exercise the real checkout and the release step you need a GitHub
  remote (`origin`) and the tag pushed to it.
- The release step uses `secrets.GITHUB_TOKEN`. `act` does not provide that
  automatically: pass `--secret GITHUB_TOKEN=<token>` with a token that can write
  contents if you want a full run. That run will create or update a real GitHub
  Release on the remote repository, so point it at a scratch repository unless
  you intend to publish.
- `act` executes in its own container. The workflow downloads the JDK, Android
  SDK and Gradle dependencies inside it, so a cold run is large and slow even
  though a native local build is already warm.
- `.secrets` is ignored by git; delete it when finished (`rm -f .secrets`).

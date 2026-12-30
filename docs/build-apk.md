# Building the CalendarX native Android APK yourself

The Android app is **native** (`apps/android`): Kotlin + Jetpack Compose, a Room
snapshot cache for offline reads, and a native UnifiedPush connector for
reminders. There is no Capacitor/WebView wrapper. The app talks to a CalendarX
server over the bearer-token **`/api/v1`** API (the reference server is live at
`https://calendar.xeroneon.dev`).

On first launch the app asks for your server URL, checks it, then lets you sign
in or create an account. Agenda / Month / Week / Day / Tasks, create/edit/delete,
recurring events, offline cache, and UnifiedPush reminders all live in the
native UI.

## Latest release — v1.5.0 Paper/Carbon appearance + Paper Daylight Rail app logo (2026-12-29)

- Tag `android-v1.5.0`, release id `256`, asset id `227`, `calendarx-native-v1.5.0.apk`, **10,329,799 bytes**, SHA-256 `025b3dc02078a2c6e761c07e7cf04607cccdbdd7264f93deee92064548effa69`, versionCode `10500`, versionName `1.5.0`, 252/252 JVM tests, source `9f0674e`.
- Adds **Settings → Appearance → System / Paper / Carbon** (same three-way control as MailX and DriveX). Carbon is the dark carbon-paper theme (`#11120E` field, `#1A1C16` cards, `#F2F0E7` ink) with the full-strength accent (lime or Material You); semantic surfaces across Agenda, Month, Week, Reminders, Detail, Editor and Settings. Persisted in app prefs; system bars follow the active theme.
- Updates the in-app top-bar brand mark (`CxBrandMark`) to the current **Paper Daylight Rail** mark; web app adds the same persisted Auto/Paper/Carbon toggle, pre-paint theme script, logo mark and favicons. Option B app assets are exported by `docs/icon-concepts/paper-signal-agenda/generate_options.py` to `assets/icon.svg` (T3 Code project icon) and `apps/web/public/`.
- Previous: `android-v1.4.0` (release 247, source `832871b`); `android-v1.3.2` (release 246, source `9c75089`); `android-v1.3.1` (release 244, source `fbc8ae8`); initial Paper Signal redesign `android-v1.3.0` (release 242, source `8af5fb6`).

## Latest release — v1.4.0 Paper Daylight Rail icon + Material You accent (2026-12-29)

- Tag `android-v1.4.0`, release id `247`, asset id `219`, `calendarx-native-v1.4.0.apk`, **10,313,415 bytes**, SHA-256 `70ecafac7d71cc618643e242638aad44d8476a52ab665971ea166ff8e4701843`, versionCode `10400`, versionName `1.4.0`, 252/252 JVM tests, source `832871b`.
- Ships approved launcher icon **Option B — Paper Daylight Rail** (paper + lime wedge plate, ink rail/ticks, paper event card with ink shadow + lime tab, ink now-line/paper dot; monochrome layer; safe circle r=32.48).
- Adds **Settings → Appearance → Material You accent** on Android 12+: wallpaper primary hue lifted to an accessible bright accent (luminance ≥ 0.30, ~6.5:1 against ink), replacing the lime signal accent while paper/ink/type/layout stay Paper Signal. On by default on API 31+; pref `dynamic_accent`; turn off for lime.
- Previous: `android-v1.3.2` (release 246, source `9c75089`); `android-v1.3.1` (release 244, source `fbc8ae8`); initial redesign `android-v1.3.0` (release 242, source `8af5fb6`).

## Latest release — v1.3.2 Paper Signal review nits (2026-12-29)

- Tag `android-v1.3.2`, release id `246`, asset id `218`, `calendarx-native-v1.3.2.apk`, **10,312,899 bytes**, SHA-256 `d5077e3be8e05b82ef8bb50d97ab5b8ed17881c4ad6d191bee9ccb6dcc2a5ccb`, versionCode `10302`, versionName `1.3.2`, 252/252 JVM tests, source `9c75089`.
- Review-nit pass: Week ink edges + now-line on top; Reminders NO DUE DATE header-only; Detail title casing; Settings server-row gap. Icon unchanged pending approval; agenda icon mockups A/B/C live in `docs/icon-concepts/paper-signal-agenda/`.
- Previous: `android-v1.3.1` (release 244, source `fbc8ae8`); initial redesign `android-v1.3.0` (release 242, source `8af5fb6`).

## Latest release — v1.3.1 Paper Signal readability + icon (2026-12-29)

- Tag `android-v1.3.1`, release id `244`, asset id `217`, `calendarx-native-v1.3.1.apk`, **10,312,895 bytes**, SHA-256 `352a681e569f5bde2c0984f6e8fab987f693842a7a71a087897a3f4d55007de8`, versionCode `10301`, versionName `1.3.1`, 252/252 JVM tests, release cert `5bea7ce9…3d4c9`.
- Source commit `fbc8ae8` (`fix(android): Paper Signal readability pass, Week stacking and launcher icon`); built from detached worktree `~/calx-v1.3.1-wk`; release page `https://git.xeroneon.dev/xeroneon/calendarx-releases/releases/tag/android-v1.3.1`.
- Adds the Paper Signal adaptive launcher icon, raises micro-label sizes/contrast, stacks Week overlaps with `+N` and compact times, separates Settings cards/badges, and adds ON/OFF to All Day. Independently reviewed by Mac Hermes (PASS / SHIP; no blocking issues). Screenshots: `docs/screenshots/paper-signal/android/`.
- Previous visual overhaul: `android-v1.3.0` (release id `242`, source `8af5fb6`).

## Prerequisites

- **JDK 21** (AGP 8.13 / Kotlin 2.0.21; `java -version` should report 21)
- **Android SDK** with **platform 36** and **build-tools 36.0.0**
  - `ANDROID_HOME` pointing at it (e.g. `~/android-sdk`)
  - SDK path: `~/android-sdk/platforms/android-36`,
    `~/android-sdk/build-tools/36.0.0`
- A Java **JKS keystore** containing your Android signing key. The repo's
  existing keystore is gitignored at `~/calendarx/.keystore/calendarx.keystore`
  (alias `calendarx`, certificate SHA-256 `5B:EA:7C:E9:…`). **Never regenerate
  it** for an existing applicationId (`dev.calendarx.app`) or existing installs
  can no longer update in place.
- `flock` (used to serialize local Gradle builds)

The Gradle wrapper (`apps/android/gradlew`, Gradle 8.14.3) downloads/caches the
distribution itself.

## 1. Signing configuration

`apps/android/app/build.gradle.kts` defines `signingConfigs.create("release")`
and reads the keystore values at build time only — from Gradle `-P` properties
or the environment. Nothing is hardcoded, logged, or committed.

| Gradle `-P` property | Environment variable | Meaning |
|---|---|---|
| `signingStoreFile` | `CALENDARX_KEYSTORE_PATH` | Path to the JKS keystore |
| `signingStorePassword` | `CALENDARX_KEYSTORE_PASSWORD` | Keystore password |
| `signingKeyAlias` | `CALENDARX_KEY_ALIAS` | Key alias (`calendarx`) |
| `signingKeyPassword` | `CALENDARX_KEY_PASSWORD` | Key password |

Local credentials live outside the repo in
`~/.secrets/xeroneon-calendarx-android-signing.env` (chmod 600, keys
`ANDROID_SIGNING_KEYSTORE_PASSWORD`, `ANDROID_SIGNING_KEY_ALIAS`,
`ANDROID_SIGNING_KEY_PASSWORD`). Never put these values in a Gradle file, the
repo, docs, or a build log. Prefer the environment form so passwords are not on
the process command line.

## 2. Version gate

Version identity is injected at build time with `-PversionCode` /
`-PversionName` (do not hardcode a bump in the build file):

- `versionName` = semantic version (`1.0.0`)
- `versionCode` = `major*10000 + minor*100 + patch` (`1.0.0` → `10000`)

```bash
cd apps/android
./gradlew --no-daemon :app:assembleRelease :app:testDebugUnitTest \
  -PversionCode=10000 -PversionName=1.0.0
```

The signed APK lands at:

```
apps/android/app/build/outputs/apk/release/app-release.apk
```

## 3. Reproducible release build (local)

```bash
set -euo pipefail
set -a; . ~/.secrets/xeroneon-calendarx-android-signing.env; set +a
export ANDROID_HOME="$HOME/android-sdk"
export CALENDARX_KEYSTORE_PATH="$HOME/calendarx/.keystore/calendarx.keystore"
export CALENDARX_KEYSTORE_PASSWORD="$ANDROID_SIGNING_KEYSTORE_PASSWORD"
export CALENDARX_KEY_ALIAS="$ANDROID_SIGNING_KEY_ALIAS"
export CALENDARX_KEY_PASSWORD="$ANDROID_SIGNING_KEY_PASSWORD"

cd apps/android
flock /tmp/orb-gradle.lock bash -c \
  './gradlew --no-daemon :app:assembleRelease :app:testDebugUnitTest \
    -PversionCode=10000 -PversionName=1.0.0'
```

The unit-test suite (154 JVM tests) lives in `apps/android/app/src/test`; it must
stay green. A release is not delivered until the signed artifact has been
verified with both `aapt2` and `apksigner`:

```bash
APK=apps/android/app/build/outputs/apk/release/app-release.apk
~/android-sdk/build-tools/36.0.0/aapt2 dump badging "$APK" | head -4
~/android-sdk/build-tools/36.0.0/apksigner verify --print-certs "$APK"
sha256sum "$APK"
```

`aapt2 dump badging` must show `package: name='dev.calendarx.app'
versionCode='10000' versionName='1.0.0'`, `minSdkVersion:'26'`,
`targetSdkVersion:'36'`; `apksigner` must show the release certificate
(`5bea7ce9d2f9cc631b74d5e46c93b84dc12001dfbd90908649113166dc93d4c9`), not the
debug certificate.

## 4. Release channel and publishing

Public downloads live in the **`xeroneon/calendarx-releases`** repository on
`git.xeroneon.dev` (code stays in `xeroneon/calendarx`). The contract is:

- Tag: `android-v<semver>` — e.g. `android-v1.0.0`
- Release title: `CalendarX Native v<semver>`
- Asset name: `calendarx-native-v<semver>.apk`
- Published **non-draft** and **non-prerelease**

Publishing uses the Forgejo API with a token that has write access to that
repository (kept outside the repo; e.g. the credential in the `origin` remote
on the build host):

```bash
API=https://git.xeroneon.dev/api/v1/repos/xeroneon/calendarx-releases
TOKEN=... # never echo or commit

# 1. Create the release
curl -sS -X POST "$API/releases" \
  -H "Authorization: token $TOKEN" -H 'Content-Type: application/json' \
  -d '{"tag_name":"android-v1.0.0","name":"CalendarX Native v1.0.0","body":"<release notes>","draft":false,"prerelease":false}'

# 2. Upload the APK as a RAW request body (not multipart: multipart stores the
#    boundary bytes inside the asset and breaks the download)
RELEASE_ID=<id from step 1>
curl -sS -X POST "$API/releases/$RELEASE_ID/assets?name=calendarx-native-v1.0.0.apk" \
  -H "Authorization: token $TOKEN" \
  -H 'Content-Type: application/octet-stream' \
  --data-binary @apps/android/app/build/outputs/apk/release/app-release.apk
```

Release notes must state what the app does, the server requirement (`/api/v1`,
live on `calendar.xeroneon.dev`), the upgrade note (this build is signed with
the release key — installing over the old debug/wrapper build needs one
uninstall first; after that Obtainium updates in place), and the APK's SHA-256.

### Verification like a recipient (anonymous)

```bash
curl -sS https://git.xeroneon.dev/api/v1/repos/xeroneon/calendarx-releases/releases
curl -sS -o /tmp/calendarx-native-v1.0.0.apk \
  https://git.xeroneon.dev/xeroneon/calendarx-releases/releases/download/android-v1.0.0/calendarx-native-v1.0.0.apk
sha256sum /tmp/calendarx-native-v1.0.0.apk
```

The anonymous listing must show `android-v1.0.0`, the asset, `draft: false`,
`prerelease: false`; the downloaded APK's SHA-256 must match the local build.
Also scan the APK entries/dex strings for secrets (provider keys, bearer
tokens, keystore passwords, CalDAV credentials) before publishing.

## 5. Installing / Obtainium

Add the public channel as an Obtainium source:

```
https://git.xeroneon.dev/xeroneon/calendarx-releases
```

Obtainium reads the releases API and updates the app in place. Installing
`calendarx-native-v1.0.0.apk` over an older build signed with a different key
(the Capacitor/debug wrapper) requires **one uninstall first**; once the native
release-key build is installed, updates are in place. You can also sideload the
APK directly (enable "Install unknown apps" for your file manager/browser).

The legacy GitHub `v*` releases on `xeroneon/calendarx` are left untouched as a
rollback path; the old Capacitor wrapper and its `v*` release workflow have been
retired from this repo.
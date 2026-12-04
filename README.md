# AsaLife

Vietnamese life-companion app with Asa, a Live2D character. Kotlin Multiplatform, Android first; iOS is a placeholder.

## What is in the app

- **Tabs:** Hôm nay · Việc nhỏ · Góc Asa · Lịch, in the Cozy Clay look (Nunito headings, Be Vietnam Pro body).
- **Hôm nay:** Live2D Asa in her room, with a HUD for xu and today's tasks, tap motions and chat.
- **Việc nhỏ:** self-confirmed daily tasks, a day streak and a goal. Xu come only from a transaction ledger.
- **Góc Asa:** shop, fitting room, outfits on Asa (Live2D), food and room decoration.
- **Lịch:** a weekly schedule (day list and week grid) and schedule reminders.
- **Báo thức:** exact alarms after consent, snooze, a stop challenge, a Cozy Clay ringing screen and Asa's wake-up briefing.
- **Chat:** online through the project server, with an on-device script when the server fails. Asa can propose alarms and schedule items as cards that the user saves. What Asa remembers stays on the phone. Replies can be read aloud by an offline Vietnamese voice (ONNX).
- **More:** focus timer, nudges, a home-screen widget, a Live2D lock-screen wallpaper, Android Auto Backup and Asa nổi (an overlay through `SYSTEM_ALERT_WINDOW` only, no Accessibility Service).
- **Cài đặt:** one hub page with categories, including Asa's personality.

Status of the UI/UX V2 acceptance: [`docs/ACCEPTANCE_UIUX_V2.md`](docs/ACCEPTANCE_UIUX_V2.md) (phone checks and the user study are still PENDING). Device and emulator evidence: [`docs/KNOWN_ISSUES.md`](docs/KNOWN_ISSUES.md). The old per-sprint and per-WP README notes are in [`docs/HISTORY.md`](docs/HISTORY.md).

## Modules

- `androidApp`: the Android app, id `io.github.tavantuan24.asalife`. Activity, manual DI, alarms, overlay, Live2D renderer, wallpaper, widget, TTS, Firebase (release only).
- `shared`: Kotlin Multiplatform library (`commonMain`, `androidMain`, `iosMain`, `commonTest`, `androidHostTest`). UI, view models, Room database, chat client (Ktor).
- `server`: Ktor chat server. See [`server/README.md`](server/README.md) and the contract [`docs/api/chat-v1.yaml`](docs/api/chat-v1.yaml).
- `live2d-framework`: vendored Cubism SDK for Java 5-r.5. See [`docs/live2d.md`](docs/live2d.md) and [`third_party/live2d/NOTICE.md`](third_party/live2d/NOTICE.md).
- `iosApp`: a README and a Swift placeholder. Not built. iOS targets compile only on a Mac; `createIosDatabase()` returns `DatabaseOpenResult.Unsupported`.

## Build

Requirements:

- JDK 21 (`JAVA_HOME`). Bytecode targets 17.
- Android SDK with `platforms;android-37.0` and `build-tools;36.0.0`.
- `local.properties` at the repo root (git-ignored):
  - `sdk.dir`: the SDK path.
  - `asalife.chat.appKey`: the app key sent as `X-Asa-Key`. Blank sends no header. Never commit it; the repo is public.
  - `asalife.chat.backendUrl` (optional): debug server URL. Default `http://13.237.70.220:8080`; use `http://10.0.2.2:8080` for a local server on the emulator.
  - `asalife.chat.releaseUrl` (optional): must be `https://`. Default `https://13-237-70-220.sslip.io`.

```bash
./gradlew --no-daemon :androidApp:assembleDebug
bash scripts/verify.sh
```

APKs are split per ABI (`arm64-v8a`, `x86_64`) plus a universal APK, because ONNX Runtime alone is over 30 MiB per ABI. 32-bit devices are not supported.

On Windows:

- Set `core.autocrlf=false` for this clone, or the bundled `OFL.txt` stops matching its pinned hash.
- `shared/src/androidHostTest/assets` is a Git symlink to `../../schemas`. Without symlink support, replace it with a directory junction (`mklink /J`) and mark it `git update-index --skip-worktree`.
- `scripts/verify.sh` needs `python3` on PATH.

## Tests

`bash scripts/verify.sh` runs `./gradlew build`, the server tests, the debug and release builds and both APK content checks, then repeats the host tests in UTC, Asia/Saigon and America/Los_Angeles. It fails below 586 shared tests or 616 androidApp tests, or when a test listed in `scripts/required-tests.txt` is missing. Reports are copied under `build/verification/`.

Every test task reads `-PtestTz=<zone>` (default UTC). Host persistence tests use a real file database, not an in-memory one. Robolectric's `android-all` jars come through Gradle with `robolectric.offline`; after a Robolectric bump, update the jar names in the root `build.gradle.kts`.

Roborazzi goldens live in `androidApp/src/test/screenshots/` and are verified by default. Record only on purpose and look at every changed PNG before committing:

```bash
./gradlew --no-daemon :androidApp:testDebugUnitTest -PtestTz=UTC -Proborazzi.test.record=true --rerun-tasks
```

`scripts/verify.sh` and CI (`.github/workflows/android.yml`) never pass the record flag.

## Data

Room database `AsaLifeDatabase`, schema version 24. Every version from 1 to 24 is exported under `shared/schemas/` and has a migration test. There is no destructive fallback.

- There is no balance column: xu are `SUM(amountSigned)` over `wallet_transactions`.
- Daily rewards use the local calendar date from an injectable `TimeEnvironment`, with the key `reward:<userId>:<questId>:<yyyy-MM-dd>:1`.
- Purchases use `purchase:<userId>:<operationId>` and grant inventory in the same writer transaction.
- The first launch writes one profile and one +50 gift (`gift:<profileId>:new-user-v1`). Repeated launches and upgrades do not mint another gift.

## Chat server

Release builds call `https://13-237-70-220.sslip.io` (Caddy in front of the Ktor server) and block cleartext. Debug builds may use plain HTTP to `10.0.2.2` and `13.237.70.220`. The server is stateless: the phone sends recent turns, memories and a summary with each request. Environment, deploy and rate limits are in [`server/README.md`](server/README.md).

## Assets

`scripts/sync-assets.sh` copies runtime WebP and OGG files and the launcher mipmaps from `art/asalife_assets_v3/`; `--check` fails when they drift. `./gradlew :androidApp:checkApkContents` and `:androidApp:checkApkContentsRelease` fail if an APK contains a WAV, a `master/` or `previews/` path, a `*_1024*` file, or a PNG outside `res/mipmap-*` (AndroidX notification 9-patches excepted). The asset ignore tokens are in `scripts/apk-ignore-assets.txt`. Licences: [`docs/ART_LICENSE.md`](docs/ART_LICENSE.md), [`docs/THIRD_PARTY_NOTICES.md`](docs/THIRD_PARTY_NOTICES.md).

## Signing

Release signing is attached only when `key.properties` exists at the repo root, with `storeFile`, `storePassword`, `keyAlias` and `keyPassword`. A relative `storeFile` is resolved from the repo root. Without it the release stays unsigned. Do not commit `key.properties`, `keys/` or `*.jks`.

## Firebase for the Android release

`androidApp/google-services.json` is git-ignored: download it from the Firebase project settings. Without it the build skips the Firebase Gradle plugins, so CI and fresh checkouts still build, but the release has no Analytics or Crashlytics.

Crashlytics and Analytics collect data automatically in `release`. Advertising ID collection is off. `debug` excludes both SDKs. After publishing the signed AAB to Internal testing, link the app under Firebase **Project settings → Integrations → Google Play**. The privacy policy is [`docs/privacy-policy.html`](docs/privacy-policy.html); keep it and the Play Data safety form in step with the release's data flows.

## Version matrix

| Piece | Version |
| --- | --- |
| Kotlin | 2.4.21 |
| Compose Multiplatform | 1.12.2 (Jetpack Compose 1.12.1 in tests) |
| Material3 | 1.12.0-alpha03 |
| AGP | 9.3.1 |
| Gradle | 9.6.1 (wrapper) |
| compileSdk / targetSdk / minSdk | 37 / 36 / 26 |
| KSP | 2.3.13 |
| Room / SQLite bundled | 2.8.5 / 2.6.2 |
| Navigation / Lifecycle | 2.10.0 / 2.11.0 |
| Coroutines / Serialization / Datetime | 1.11.0 / 1.12.0 / 0.8.0 |
| Ktor | 3.6.1 |
| WorkManager | 2.10.1 |
| ONNX Runtime | 1.31.1 |
| Firebase BoM | 35.2.0 |
| Robolectric / Roborazzi | 4.17 / 1.77.0 |

## Rules that stay

- No `USE_EXACT_ALARM` and no Accessibility Service.
- Asa nổi uses only the consented `SYSTEM_ALERT_WINDOW` path and never starts from a boot receiver.
- No secrets in git: `local.properties`, `key.properties`, `google-services.json` and server `.env` stay local.

# AsaLife

Vietnamese life-companion app. Sprint 0 is the Android foundation: Compose Multiplatform shell, Room database, and a placeholder Asa. There is no quest, shop, alarm, or chat behavior yet.

## Open and build

Requirements on this machine:

- JDK 21. The verifier uses JAVA_HOME if it is already set, otherwise `$HOME/.local/opt/jdk21`.
- Android SDK with `platforms;android-37.0` and `build-tools;36.0.0`. The verifier uses ANDROID_HOME if it is already set, otherwise `$HOME/android-sdk`.
- `local.properties` at the repo root with `sdk.dir` set to the SDK path. That file is gitignored.

```bash
./gradlew --no-daemon build :androidApp:assembleDebug
bash scripts/verify.sh
```

`./gradlew build` runs both modules, `:androidApp:lint`, and the host unit tests. `scripts/verify.sh` repeats the host tests under UTC, Asia/Saigon, and America/Los_Angeles.

Debug APK: `androidApp/build/outputs/apk/debug/androidApp-debug.apk`.

There is no emulator or device in this environment. Installation, launcher appearance, system Back, and screen-reader checks are pending hardware.

## Modules

- `androidApp` — Android application (`com.android.application`), id `io.github.tavantuan24.asalife`. Activity, manual DI, adaptive icon.
- `shared` — Kotlin Multiplatform library. Android target uses `com.android.kotlin.multiplatform.library` inside `kotlin { android { } }`. Namespace `io.github.tavantuan24.asalife.shared`.
- `iosApp` — README and a Swift placeholder. Not an Xcode project and not built here.

Source sets in `shared`: `commonMain`, `androidMain`, `iosMain`, `commonTest`, `androidHostTest`. Host tests (`:shared:testAndroidHostTest`) run `commonTest` and `androidHostTest` on the JVM. iOS targets `iosArm64` and `iosSimulatorArm64` are registered on every OS. `iosX64` is omitted because Compose Multiplatform 1.12.2 UI and Navigation 2.10.0 publish no Intel iOS variant.

On Linux, `kotlin.native.enableKlibsCrossCompilation=false` and Apple compile/link/cinterop/test/KSP tasks are disabled. They must not run here. A Mac with Xcode is required before any iOS binary exists. `createIosDatabase()` returns `DatabaseOpenResult.Unsupported`.

## Version matrix

| Piece | Version | Why |
| --- | --- | --- |
| Kotlin | 2.4.21 | [Kotlin/Gradle/AGP compatibility](https://kotlinlang.org/docs/gradle-configure-project.html): Gradle through 9.7.0, AGP through 9.3.1 |
| Compose Multiplatform | 1.12.2 | [CMP compatibility](https://kotlinlang.org/docs/multiplatform/compose-compatibility-and-versioning.html) maps this to Jetpack Compose 1.12.1 |
| Jetpack Compose (tests) | 1.12.1 | CMP 1.12.2's Android Compose version, not 1.12.2 |
| Material3 | 1.12.0-alpha03 | CMP's published Material3 pairing |
| AGP | 9.3.1 | [AGP 9.3 notes](https://developer.android.com/build/releases/agp-9-3-0-release-notes): API 37, Gradle >= 9.5.0, build-tools 36.0.0 |
| Gradle | 9.6.1 | Wrapper binary, checksum `9c0f7faeeb306cb14e4279a3e084ca6b596894089a0638e68a07c945a32c9e14` |
| compileSdk / targetSdk / minSdk | 37 / 36 / 26 | compileSdk 37 required by Compose 1.12; targetSdk stays 36 |
| JDK / bytecode | 21 / 17 | Toolchain 21; Java and Kotlin bytecode target 17 |
| KSP | 2.3.13 | [KSP 2.3.13](https://github.com/google/ksp/releases/tag/2.3.13) |
| Room | 2.8.5 | Room 2.x KMP (`androidx.room`), not Room 3 |
| SQLite bundled | 2.6.2 | `sqlite-bundled` plus the JVM jar's Linux JNI for host tests |
| Navigation | 2.10.0 | Navigation 2 typed routes |
| Lifecycle | 2.11.0 | Required by Navigation 2.10.0 |
| Coroutines | 1.11.0 | Matches the Ktor 3.6.1 POM |
| Serialization | 1.12.0 | [kotlinx.serialization 1.12.0](https://github.com/Kotlin/kotlinx.serialization/releases/tag/v1.12.0) |
| kotlinx-datetime | 0.8.0 | Clock and Instant come from kotlin.time |
| Ktor | 3.6.1 | Catalog aliases only. Not on any source-set classpath in Sprint 0 |
| Activity / core-ktx | 1.13.0 / 1.18.0 | Android entry |
| Robolectric | 4.17 | Host UI tests at SDK 36 |
| Roborazzi | 1.77.0 | Golden checks on `testDebugUnitTest` |

## Data

Room database `AsaLifeDatabase`, schema version 1, exported to `shared/schemas/io.github.tavantuan24.asalife.data.local.AsaLifeDatabase/1.json`.

Two tables: `user_profiles` and `wallet_transactions`. There is no balance column. The Home coin total is `SUM(amountSigned)`. The first launch inserts one profile named Bạn and one +50 gift with key `gift:<profileId>:new-user-v1`, in a single immediate writer transaction. Later launches keep the same profile id, gift id, and timestamp.

Android opens `asalife.db` under the app databases directory with `BundledSQLiteDriver`. Daily dates are not used yet. `TimeEnvironment` snapshots `kotlin.time.Clock` and `kotlinx.datetime.TimeZone` together so later quest logic can be tested without the wall clock.

## Signing

Release signing is attached only when `key.properties` exists at the repo root, with `storeFile`, `storePassword`, `keyAlias`, and `keyPassword`. A relative `storeFile` is resolved from the repo root. If the file is absent, release stays unsigned. Do not commit `key.properties`, `keys/`, or `*.jks`.

## Tests

Every Test task reads `-PtestTz=<zone>` (default UTC), sets `user.timezone` and `asalife.expectedTestTz`, and records the zone as a task input.

Host persistence tests use a real file database and the Linux `libsqliteJni.so` extracted from `androidx.sqlite:sqlite-bundled-jvm`. They are not in-memory.

Goldens live in `androidApp/src/test/screenshots/` and are verified by default. Record only on purpose, then look at the PNGs before committing them:

```bash
./gradlew --no-daemon :androidApp:testDebugUnitTest -PtestTz=UTC -Proborazzi.test.record=true --rerun-tasks
```

`scripts/verify.sh` and CI never pass the record flag.

Per-zone copies of JUnit XML, HTML reports, and render output are written under `build/verification/`.

## Sprint 0 checklist

- Gradle wrapper 9.6.1, `androidApp`, `shared`, `iosApp` skeleton
- Vietnamese Material3 shell: Trang chủ, Nhiệm vụ, Cửa hàng, Trò chuyện, plus Báo thức and Cài đặt
- Profile plus one idempotent newbie gift, shown on Home
- Original Asa with five expressions and a separate outfit layer
- `scripts/verify.sh` and `.github/workflows/android.yml`

Not in this sprint: onboarding, quests, wallet commands, shop, inventory, alarms, overlay, chat, network, or API keys.

## Next

Sprint 1 adds schema v2 (settings, companion, quests, shop, inventory) with a migration that keeps the Sprint 0 profile and gift. Then the core loop: quest claim, purchase, and equip.


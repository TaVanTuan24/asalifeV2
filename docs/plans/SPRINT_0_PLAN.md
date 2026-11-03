# Sprint 0 implementation plan — AsaLife foundation

Planning date: 2026-11-03. Scope: **S0-01 through S0-07 only**. This is a handoff to the implementation model; none of the builds or tests described below have been run by this planning task.

## 1. Starting point, authority, and scope

Work in `/workspace/asalife`, branch `main`. The repository inspected for this plan is clean at `352a14b` (`docs: ASALIFE_PLAN.md (master plan)`), preceded by `7826465` (PRD/backlog/coding prompt). It contains `.gitignore`, `ASALIFE_PLAN.md`, and the three specification documents; there is no Gradle project, application code, wrapper, CI, or test suite to preserve. Existing ignores already protect `local.properties`, `key.properties`, `keys/`, `*.jks`, `*.keystore`, and build output.

Before implementation, read the current repository instructions, `ASALIFE_PLAN.md`, and all of `docs/01_ASALIFE_PRD_MVP.md`, `docs/02_ASALIFE_BACKLOG.md`, and `docs/03_ASALIFE_CODING_PROMPT.md`. The current user's fixed decisions and Sprint 0 limit override the older coding prompt's Sprint 0 + 1 instruction.

The accompanying master-plan edits reconcile these specific differences:

- Sprint 0 seeds only a profile and its once-only +50 gift. Quest definitions/progress, settings, companion persistence, catalog, inventory, reward/completion/purchase/equipment logic, onboarding, interactive chat, alarms, and platform services start in their authorized later sprints.
- Initial Room schema v1 has **two tables**. Sprint 1 adds the remaining core tables in v2; alarms become v3, overlay preferences v4, and chat/config v5. Preserve existing profile and ledger rows in those future migrations.
- Use the exact tab label **“Trang chủ”**, replacing the master plan's “Nhà”. Name the database `AsaLifeDatabase`, as requested. An iOS database opener returns typed Unsupported in Sprint 0.
- Configure conditional release signing in Sprint 0; Sprint 6 verifies packaging again. The original launcher icon is also Sprint 0 work.

Only create the code and infrastructure listed here during implementation. No login, backend, business use cases, spend button, reward button, editable settings, onboarding screen, recurring timers, animation state machine, receivers, services, network client, or API-key input belongs in this sprint. Pin Ktor for later use without adding it to an active source-set dependency. Platform contracts and explicit unsupported adapters are scaffolding, never simulated service success.

## 2. Exact dependency and toolchain decisions

Keep the master plan's pins. During this planning run, the relevant publisher POMs, CMP/Navigation variant metadata, AGP 9.3.1 API sources, SQLite Android-loader sources and JVM native archive, and Gradle checksum were fetched successfully. Publication and documented compatibility do **not** prove a combined build; Step 2 and Gate 0 supply that evidence. Transitive compatibility without an explicit publisher matrix is an engineering inference to verify through compilation and tests.

Put every direct dependency/plugin version in `gradle/libs.versions.toml`; SDK levels may be catalog version strings converted to integers. No dynamic version, Compose BOM overriding CMP, extra Maven repository, or automatic toolchain downgrade.

| Catalog version key | Exact version | Plugin IDs or Maven coordinates / use |
| --- | --- | --- |
| `kotlin` | `2.4.21` | `org.jetbrains.kotlin.multiplatform`, `org.jetbrains.kotlin.plugin.compose`, `org.jetbrains.kotlin.plugin.serialization`; `org.jetbrains.kotlin:kotlin-test`, `kotlin-test-junit` |
| `compose` | `1.12.2` | `org.jetbrains.compose`; `org.jetbrains.compose.runtime:runtime`, `runtime-saveable`; `org.jetbrains.compose.foundation:foundation`, `foundation-layout`; `org.jetbrains.compose.ui:ui`, `ui-tooling-preview`; `org.jetbrains.compose.components:components-resources` |
| `agp` | `9.3.1` | `com.android.application`, `com.android.kotlin.multiplatform.library` |
| `material3` | `1.12.0-alpha03` | `org.jetbrains.compose.material3:material3`; explicit alpha exception matching CMP's published pairing |
| `ksp` | `2.3.13` | `com.google.devtools.ksp` (KSP2, independently versioned) |
| `room` | `2.8.5` | Plugin `androidx.room`; `androidx.room:room-runtime`, `room-compiler`, `room-testing` (testing alias reserved; ordinary file tests need not consume it) |
| `sqlite` | `2.6.2` | `androidx.sqlite:sqlite-bundled`; host extraction only: `androidx.sqlite:sqlite-bundled-jvm:2.6.2@jar` |
| `navigation` | `2.10.0` | `org.jetbrains.androidx.navigation:navigation-compose` (Navigation 2 typed routes, not Navigation3) |
| `lifecycle` | `2.11.0` | `org.jetbrains.androidx.lifecycle:lifecycle-viewmodel`, `lifecycle-viewmodel-compose`, `lifecycle-runtime-compose` |
| `coroutines` | `1.11.0` | `org.jetbrains.kotlinx:kotlinx-coroutines-core`, `kotlinx-coroutines-android`, `kotlinx-coroutines-test` |
| `serialization` | `1.12.0` | `org.jetbrains.kotlinx:kotlinx-serialization-core`, `kotlinx-serialization-json` |
| `datetime` | `0.8.0` | `org.jetbrains.kotlinx:kotlinx-datetime`; use `kotlin.time.Clock` / `Instant` with `kotlinx.datetime.TimeZone` / `LocalDate` |
| `ktor` | `3.6.1` | Reserve aliases for `io.ktor:ktor-client-core`, `ktor-client-content-negotiation`, `ktor-serialization-kotlinx-json`, `ktor-client-okhttp`, `ktor-client-darwin`, `ktor-client-mock`; **no active dependency or request in S0** |
| `activity` / `core` | `1.13.0` / `1.18.0` | `androidx.activity:activity-compose`, `androidx.core:core-ktx`; Android entry only |
| `junit` / `androidxTestCore` | `4.13.2` / `1.7.0` | `junit:junit`, `androidx.test:core`; host tests |
| `robolectric` | `4.17` | `org.robolectric:robolectric`; supports the selected SDK 36 host-render configuration |
| `androidCompose` | `1.12.1` | `androidx.compose.ui:ui-test-junit4-android`, `ui-test-manifest` for Android host tests; not `1.12.2` |
| `roborazzi` | `1.77.0` | Plugin `io.github.takahirom.roborazzi`; `io.github.takahirom.roborazzi:roborazzi`, `roborazzi-compose`; Android app tests only |
| `compileSdk` / `targetSdk` / `minSdk` | `37` / `36` / `26` | Both modules compile against 37; targetSdk belongs to `androidApp` |

Gradle wrapper: **9.6.1**, binary distribution `https://services.gradle.org/distributions/gradle-9.6.1-bin.zip`; SHA-256 **`9c0f7faeeb306cb14e4279a3e084ca6b596894089a0638e68a07c945a32c9e14`**. Tooling JDK: **21**. Java/Kotlin bytecode target: **17**, consistently in both modules. Build tools: **36.0.0**, the AGP 9.3 default; no NDK requirement.

Sources to reproduce the decisions and carry into README:

- [Kotlin/Gradle/AGP compatibility](https://kotlinlang.org/docs/gradle-configure-project.html): Kotlin 2.4.21 supports Gradle through 9.7.0 and AGP through 9.3.1. [CMP compatibility](https://kotlinlang.org/docs/multiplatform/compose-compatibility-and-versioning.html) maps CMP 1.12.2 to Android Compose 1.12.1.
- [AGP 9.3 requirements](https://developer.android.com/build/releases/agp-9-3-0-release-notes): API 37, Gradle >=9.5.0, build-tools 36.0.0; JDK 21 avoids the documented 9.3 lint/JDK 17 issue. [Official wrapper checksum](https://services.gradle.org/distributions/gradle-9.6.1-bin.zip.sha256).
- [CMP component pairing](https://kotlinlang.org/docs/multiplatform/whats-new-compose-112.html), [Navigation 2.10.0 POM](https://repo.maven.apache.org/maven2/org/jetbrains/androidx/navigation/navigation-compose/2.10.0/navigation-compose-2.10.0.pom), and [Lifecycle metadata](https://repo.maven.apache.org/maven2/org/jetbrains/androidx/lifecycle/lifecycle-viewmodel-compose/2.11.0/lifecycle-viewmodel-compose-2.11.0.module). Navigation stable publication supersedes the CMP page's rc01 example. Its actual Lifecycle requirement is 2.11.0.
- [KSP 2.3.13 release](https://github.com/google/ksp/releases/tag/2.3.13), [Room releases](https://developer.android.com/jetpack/androidx/releases/room), [Room runtime POM](https://dl.google.com/dl/android/maven2/androidx/room/room-runtime/2.8.5/room-runtime-2.8.5.pom), and [Room compiler POM](https://dl.google.com/dl/android/maven2/androidx/room/room-compiler/2.8.5/room-compiler-2.8.5.pom). Use Room **2.x** APIs, not the Room3 APIs now illustrated by some documentation.
- [Ktor POM](https://repo.maven.apache.org/maven2/io/ktor/ktor-client-core/3.6.1/ktor-client-core-3.6.1.pom) declares Kotlin 2.3.21 and coroutines 1.11.0. [Serialization release](https://github.com/Kotlin/kotlinx.serialization/releases/tag/v1.12.0), [Coroutines release](https://github.com/Kotlin/kotlinx.coroutines/releases/tag/1.11.0), [Datetime POM](https://repo.maven.apache.org/maven2/org/jetbrains/kotlinx/kotlinx-datetime/0.8.0/kotlinx-datetime-0.8.0.pom).
- [Activity POM](https://dl.google.com/dl/android/maven2/androidx/activity/activity-compose/1.13.0/activity-compose-1.13.0.pom), [Core POM](https://dl.google.com/dl/android/maven2/androidx/core/core-ktx/1.18.0/core-ktx-1.18.0.pom), [AndroidX test-core POM](https://dl.google.com/dl/android/maven2/androidx/test/core/1.7.0/core-1.7.0.pom), [Robolectric setup](https://robolectric.org/getting-started/), and [Roborazzi release](https://github.com/takahirom/roborazzi/releases/tag/1.77.0).

If an ancillary pin actually fails, save the failing command and concise error, choose the nearest published compatible version using publisher evidence, document the replacement in README, and update the master matrix. Retain fixed Kotlin/CMP/AGP/Gradle/SDK decisions. A publisher's `createdBy.gradle` metadata describes its own build, not a required consumer Gradle version.

## 3. Ordered implementation

Complete steps in order, checking the build foundation before investing in UI. Paths below are exact; `C/`, `A/`, `AM/`, `I/`, `CT/`, `HT/`, and `AT/` expand as follows:

```text
C/  = shared/src/commonMain/kotlin/io/github/tavantuan24/asalife/
A/  = androidApp/src/main/kotlin/io/github/tavantuan24/asalife/
AM/ = shared/src/androidMain/kotlin/io/github/tavantuan24/asalife/
I/  = shared/src/iosMain/kotlin/io/github/tavantuan24/asalife/
CT/ = shared/src/commonTest/kotlin/io/github/tavantuan24/asalife/
HT/ = shared/src/androidHostTest/kotlin/io/github/tavantuan24/asalife/
AT/ = androidApp/src/test/kotlin/io/github/tavantuan24/asalife/
```

### Step 1 — environment and genuine Gradle bootstrap (S0-01, S0-04)

1. Inspect `git status --short` and current instructions; preserve unrelated changes. Set `JAVA_HOME="$HOME/.local/opt/jdk21"`, `ANDROID_HOME="$HOME/android-sdk"`, and prepend `$JAVA_HOME/bin` to PATH. Check Java 21 and installed SDK package metadata without reading credentials. Keep all project changes under this repository.
2. Write gitignored `local.properties` with the absolute `sdk.dir`; never literal `$HOME`. Verify installed `platforms;android-37.0` is the API 37 platform. Install build-tools 36.0.0 only if absent. Do not start/install an emulator or Xcode toolchain.
3. Download the official 9.6.1 binary ZIP into ignored build output, verify the checksum, and use that distribution's real `gradle wrapper --gradle-version 9.6.1 --distribution-type bin --gradle-distribution-sha256-sum <checksum>` task. A minimal bootstrap project may live under this repo's ignored `build/` until root configuration exists. Copy only the generated wrapper files if bootstrapping there. Run `./gradlew wrapper` after configuring the root to regenerate/validate the wrapper with itself.
4. Commit these actual generated artifacts later: `gradlew` (executable), `gradlew.bat`, `gradle/wrapper/gradle-wrapper.jar`, `gradle/wrapper/gradle-wrapper.properties`. Do not handcraft the JAR or replace `gradlew` with a shell downloader.
5. Create `settings.gradle.kts`: `rootProject.name = "AsaLife"`; plugin repositories `google()`, `mavenCentral()`, `gradlePluginPortal()`; dependency repositories only `google()`, `mavenCentral()` with `FAIL_ON_PROJECT_REPOS`; include exactly `:androidApp` and `:shared`.
6. Create `gradle/libs.versions.toml` from §2 and root `build.gradle.kts` with the listed plugin aliases `apply false` plus `base` for root lifecycle tasks. Create `gradle.properties` with `android.useAndroidX=true`, `kotlin.code.style=official`, and `kotlin.native.enableKlibsCrossCompilation=false`. Keep built-in Kotlin enabled. Start without configuration-cache or parallelism tuning that makes failures harder to diagnose.

Evidence: `./gradlew --version` reports Gradle 9.6.1 / JDK 21; `./gradlew projects` reports only the two modules once their build files exist. Preserve `.gitignore`; append only newly needed local-output patterns.

### Step 2 — modules, iOS registration, host-test/lint wiring (S0-01, S0-02, S0-04, S0-06)

Create `shared/build.gradle.kts`:

- Apply Kotlin multiplatform, Android KMP library, CMP, Kotlin Compose compiler, serialization, KSP, and Room plugins from the catalog. Configure Android only inside `kotlin { android { ... } }`, with namespace `io.github.tavantuan24.asalife.shared`, compileSdk 37, minSdk 26, Android resources enabled, JVM target 17, and JDK toolchain 21.
- Use the **AGP 9.3.1 builder API**, whose source was inspected: `withHostTestBuilder { sourceSetTreeName = "test" }.configure { isIncludeAndroidResources = true }`. This creates `androidHostTest` and `:shared:testAndroidHostTest`, inheriting `commonTest`. Do not also call `withHostTest`, which would create a second host compilation. No device-test compilation is necessary.
- Register `iosArm64()` and `iosSimulatorArm64()` unconditionally and retain the default hierarchy's `iosMain`. Do not wrap registrations in a macOS condition. Omit `iosX64()` because [CMP UI](https://repo.maven.apache.org/maven2/org/jetbrains/compose/ui/ui/1.12.2/ui-1.12.2.module) and [Navigation](https://repo.maven.apache.org/maven2/org/jetbrains/androidx/navigation/navigation-compose/2.10.0/navigation-compose-2.10.0.module) publish no Intel iOS variant. Record the fixed decision's “if supported” exception in README.
- On Linux, keep native cross-compilation disabled. Inspect the build task graph; if necessary, disable remaining Apple compilation/link/test tasks through those targets' task providers, and Apple KSP tasks by their exact target-specific names. Exclude native commonization requiring Apple tooling. Never disable Android KSP, all compilation, all tests, or `check`. Apple target registration must remain inspectable. A disabled Apple task appearing as SKIPPED is not an Apple build; no Apple compilation/KSP/link/test action may execute.
- `commonMain` consumes CMP UI/runtime/foundation/resources/Material3, Navigation, lifecycle family, Room runtime, bundled SQLite, coroutines core, serialization JSON, and datetime. `androidMain` consumes coroutines Android. `commonTest` consumes Kotlin test and coroutines test; `androidHostTest` consumes Kotlin test JUnit4, JUnit4, Robolectric, and AndroidX test core. Do not add Ktor, screenshot libraries, or Android test frameworks to `commonMain`.
- Configure `compose.resources` with a stable generated class package `io.github.tavantuan24.asalife.resources`, class generation always enabled, and public access if needed by Android callers. Enable `androidResources` in the KMP Android block; otherwise generated common string resources may compile but fail to package.
- `room { schemaDirectory("$projectDir/schemas") }`. Add `androidx.room:room-compiler:2.8.5` to `kspAndroid`, `kspIosArm64`, and `kspIosSimulatorArm64`. Do not also process common metadata or write hand-authored `actual` Room constructors. Mac target compiler dependencies remain configured although their tasks never execute here.

Create `androidApp/build.gradle.kts`:

- Apply `com.android.application` and Kotlin Compose compiler only, plus the Roborazzi plugin for Step 8. Use AGP 9's built-in Kotlin; no `org.jetbrains.kotlin.android`, `android.builtInKotlin=false`, KMP plugin, or legacy Kotlin Android DSL in this module. Root Kotlin plugin classpath pins 2.4.21; check actual compiler resolution.
- Namespace and applicationId `io.github.tavantuan24.asalife`; SDKs 37/36/26; `versionCode=1`, `versionName="0.1.0"`; Compose build feature enabled, JDK 21 toolchain and Java/Kotlin target 17. Depend on `project(":shared")`, activity-compose, core-ktx, and Android coroutines as needed. Add Compose UI host-test dependencies from §2 and `debugImplementation` of `ui-test-manifest`.
- Enable Android resources for unit tests. Keep `lint.abortOnError=true`; fix actual errors. No baseline for app errors, global lint suppression, or missing device checks wired into Linux builds.
- Configure root `key.properties` loading **only inside** an `if (rootProject.file("key.properties").isFile)` branch. Read `storeFile`, `storePassword`, `keyAlias`, `keyPassword`; resolve relative keystore paths against root. Missing values fail with the property name only, never a value. Create/attach the release signing config solely in that branch; absent file means unsigned release. Use ordinary AGP debug signing; create no release key or sample secret file.

Configure root lifecycle and structural checks in `build.gradle.kts`, with module-specific inspection in `shared/build.gradle.kts`:

- Make plain `./gradlew build` depend on both modules' builds, `:androidApp:lint`, `:shared:testAndroidHostTest`, and `:androidApp:testDebugUnitTest`. Use providers and avoid lifecycle dependency cycles; do not make `check` depend on `build`.
- Register `:shared:verifySprint0Structure` and attach it to `check`. Assert exactly the Android and two ARM iOS targets (besides metadata), source sets `commonMain/androidMain/iosMain/commonTest/androidHostTest`, and distinct Android namespaces. Scan common Kotlin imports and reject Android framework imports/`Context` references. Assert exported v1 contains only the two expected tables after Android main KSP generation; wire the check to the actual Android main processing task shown by `:shared:tasks --all`. `kspAndroid` above is a dependency configuration, not an assumed task name. Do not generate placeholder schema JSON to satisfy this check.
- Inspect the Linux execution graph with `./gradlew --no-daemon build :androidApp:assembleDebug --dry-run`; add a Linux graph assertion for enabled Apple compilation/link/test/KSP tasks before task actions execute. If these tasks are present but disabled, report them as skipped. Check Android lint/host-test tasks are present. Avoid matching all tasks containing “ios”: resource generation alone does not compile an Apple binary.
- Configure **all projects' `Test` tasks** using `configureEach`: read `providers.gradleProperty("testTz").getOrElse("UTC")`, validate the ID, set `systemProperty("user.timezone", selectedZone)`, also pass `asalife.expectedTestTz`, and declare `inputs.property("testTz", selectedZone)`. Do not shadow this in module code, hardcode another UTC property, or change the JVM default zone inside tests.
- JDK module opens needed by Robolectric belong only on test JVMs, following its current documented requirements; do not change global runtime JVM options. The tests must fail for missing classes/resources instead of using `isReturnDefaultValues=true` to hide problems.

Create `iosApp/README.md` and `iosApp/AsaLifeApp.swift.placeholder` (documentation/text, not an Xcode target). Explain registered ARM targets, unsupported Intel artifacts, unimplemented database opening, and required later macOS/Xcode work. No framework binary or Apple compile is required in S0.

Early checkpoint: complete empty module compilation and dependency resolution, then inspect `:androidApp:dependencies --configuration debugRuntimeClasspath` and targeted `dependencyInsight` for Kotlin, Compose, Room, SQLite, lifecycle, and datetime. AAR metadata must accept compileSdk 37. Save the selected versions in README; do not assert compatibility from POM existence alone.

### Step 3 — injectable time and explicit platform capabilities (S0-02)

Create these small contracts before wiring the database and UI:

| Path | Required API and responsibility |
| --- | --- |
| `C/domain/time/TimeEnvironment.kt` | `fun interface TimeZoneProvider { fun current(): TimeZone }`; `data class TimeSnapshot(val instant: Instant, val zone: TimeZone, val localDate: LocalDate)`; `class TimeEnvironment(val clock: Clock, val timeZoneProvider: TimeZoneProvider) { fun snapshot(): TimeSnapshot }`. Capture the clock and zone once per snapshot, then convert that instant in that zone. |
| `AM/domain/time/AndroidTimeEnvironment.kt` | `AndroidTimeZoneProvider.current()` calls `TimeZone.currentSystemDefault()` on every call; factory constructs `TimeEnvironment(Clock.System, provider)`. No cached installation-time zone or `LocalDate.now()` in shared code. |
| `C/platform/PlatformModels.kt` | Small immutable request DTOs for the PRD contracts (`AlarmRule`, `ChatMessage`, `CompanionContext`) and sealed `ScheduleResult`, `AlarmCapability`, `OverlayResult`, `SpeechResult`, `ChatResult`. Include explicit Unsupported reason codes `PLATFORM_UNSUPPORTED` and `NOT_IN_SPRINT`; preserve a place for success/missing-consent/failure without implementing those actions. No Room entities or service behavior here. |
| `C/platform/AlarmScheduler.kt` | Exact PRD methods: `suspend fun schedule(rule: AlarmRule): ScheduleResult`, `suspend fun cancel(alarmId: String)`, `fun capability(): AlarmCapability`. |
| `C/platform/OverlayController.kt` | `fun isAvailable(): Boolean`, `suspend fun enable(): OverlayResult`, `suspend fun disable()`. |
| `C/platform/SpeechEngine.kt` | `suspend fun speak(text: String): SpeechResult`, `fun stop()`. |
| `C/platform/CompanionChatGateway.kt` | `suspend fun reply(messages: List<ChatMessage>, context: CompanionContext): ChatResult`. |
| `C/platform/UnsupportedPlatformAdapters.kt` | Shared tested implementations parameterized by unsupported reason: unavailable alarm/overlay capability; commands return Unsupported; cancel/disable/stop safely do nothing. Never return simulated success, throw `TODO()`, or access a platform API. |
| `I/platform/IosPlatformAdapters.kt` | `IosUnsupportedAlarmScheduler`, `IosUnsupportedOverlayController`, `IosUnsupportedSpeechEngine`, `IosUnsupportedRemoteChatGateway`, delegating to common unsupported implementations with `PLATFORM_UNSUPPORTED`. |
| `A/di/AndroidPlatformAdapters.kt` | Bind the same four seams with `NOT_IN_SPRINT`. Real AlarmManager/overlay/TTS adapters replace these in Sprints 3–5. No manifest permission request or OS side effect occurs in S0. |

The DTOs mirror PRD fields only: alarm ID/time/weekdays/enabled/speech asset key, message ID/role/content/time, and context display name/coin balance/equipped asset/today's summary. They are contract scaffolding, not functional alarm/chat features. Do not build scripted or remote chat now; the future chat implementation must always supply its offline fallback.

Tests in `CT/domain/time/TimeEnvironmentTest.kt` and `CT/platform/UnsupportedPlatformAdaptersTest.kt` are specified in §5. No daily reset, quest date key generation, timer, time broadcast receiver, or rollover observer is needed in S0. The injected seam and date conversion are needed now; the future daily policy uses them.

### Step 4 — Room v1 schema and transactional seed (S0-05)

Create `C/data/local/AsaLifeDatabase.kt` and `C/data/local/AsaDatabaseConstructor.kt`:

```kotlin
@Database(
    entities = [UserProfileEntity::class, WalletTransactionEntity::class],
    version = 1,
    exportSchema = true,
)
@ConstructedBy(AsaDatabaseConstructor::class)
abstract class AsaLifeDatabase : RoomDatabase() {
    abstract fun profileDao(): ProfileDao
    abstract fun walletDao(): WalletDao
}

@Suppress("NO_ACTUAL_FOR_EXPECT")
expect object AsaDatabaseConstructor : RoomDatabaseConstructor<AsaLifeDatabase> {
    override fun initialize(): AsaLifeDatabase
}
```

Use `androidx.room` imports for **2.8.5**, not `androidx.room3`. Let KSP create actual implementations. [Official Room 2.x sample pattern](https://github.com/android/kotlin-multiplatform-samples/blob/main/Fruitties/shared/src/commonMain/kotlin/com/example/fruitties/database/AppDatabase.kt).

Initial schema (explicit stable table/column names; no converters required):

| Entity file | v1 columns and constraints |
| --- | --- |
| `C/data/local/entity/UserProfileEntity.kt` | Table `user_profiles`; `id: String` PK, `displayName: String`, `preferredMode: String`, `createdAt: Long`. Initial values: UUID, `Bạn`, stable code `UNSET`, injected epoch milliseconds. Single local profile is established by reading/creating inside the sole seed writer transaction; do not generate a new profile on every launch. |
| `C/data/local/entity/WalletTransactionEntity.kt` | Table `wallet_transactions`; `id: String` UUID PK; `userId: String` non-null FK to `user_profiles.id`, NO_ACTION on update/delete; `type: String`, `amountSigned: Long`, `sourceType: String`, `sourceId: String`, `createdAt: Long`, `idempotencyKey: String` non-null; nullable `questId: String?`, `localDate: String?`, `attempt: Int?`, `zoneAtAward: String?` audit columns reserved from the master ledger schema. Unique index `index_wallet_transactions_idempotencyKey`; index `(userId,createdAt)` covers the FK and balance/history lookup. No wallet/balance table and no stored balance column. |

Create DAOs:

- `C/data/local/dao/ProfileDao.kt`: `suspend fun findProfile(): UserProfileEntity?`, `suspend fun profileCount(): Int`, insert with conflict ABORT, and `fun observeHome(): Flow<HomeSnapshotRow?>`. The Home projection is **one SQL query** joining the profile to the ledger with `LEFT JOIN`, `COALESCE(SUM(amountSigned), 0)`, grouping profile columns. It returns profile ID/name and a `Long` balance; no join row means nullable profile, never a fictitious default user.
- `C/data/local/dao/WalletDao.kt`: `suspend fun findByIdempotencyKey(key: String): WalletTransactionEntity?`, `suspend fun balance(userId: String): Long`, append with conflict ABORT, and read/count queries needed to verify persisted initialization. Keep mutation access within data/initialization code; no public credit/debit/use-case API. A separate wallet repository is unnecessary before Sprint 1.
- `C/data/local/dao/HomeSnapshotRow.kt`: SQL projection mapped to `C/domain/model/HomeSnapshot.kt`, containing domain `UserProfile` and `coinBalance: Long`. `C/domain/model/UserProfile.kt` has PRD profile fields without Room annotations or platform imports.

Create `C/data/local/SeedData.kt` with constructor dependencies `(database: AsaLifeDatabase, time: TimeEnvironment)` and `suspend fun initialize(): UserProfile`. Algorithm:

1. Enter Room `database.useWriterConnection { connection -> connection.immediateTransaction { ... } }`. Keep all profile lookup, count validation, inserts, gift lookup, and return mapping inside this transaction. Do not launch another coroutine or change coroutine context inside the writer block.
2. If the profile count exceeds one, fail initialization as corrupted state; do not choose a random row, delete data, or generate another gift.
3. Reuse the existing profile or insert one UUID profile with display name `Bạn`, preferred mode `UNSET`, and the captured injected timestamp. Use Kotlin UUID generation, not `java.util.UUID` in common code.
4. Build canonical key **`gift:<profileId>:new-user-v1`**. If absent, append one transaction: a new immutable UUID ID, same `userId`, `type="GIFT"`, `amountSigned=50L`, `sourceType="NEW_USER"`, `sourceId="new-user-v1"`, injected creation timestamp, that key, and null quest audit values. If present, verify it represents the same gift instead of overwriting it. Keep its ID and timestamp unchanged across launches.
5. Commit and return the persisted profile. A failure or cancellation before commit rolls back both profile and gift. Rethrow cancellation; map a genuine error to a retryable UI state above the data layer. Never catch all constraint errors and claim successful initialization. The IMMEDIATE writer transaction handles concurrent initializers; a process mutex or SharedPreferences flag is not proof of idempotency.

The ledger remains append-only. Only the +50 seed writer exists in S0; no negative balance path is exposed. The balance query must sum valid signed history, without `coerceAtLeast(0)` hiding corruption. Reward keys and purchase atomicity remain fixed future requirements, not functionality to add now.

Create `C/domain/repository/ProfileRepository.kt` with `suspend fun initialize(): UserProfile` and `fun observeHome(): Flow<HomeSnapshot?>`. `C/data/repository/RoomProfileRepository.kt` delegates initialization to SeedData and maps the Room flow. Do not introduce one interface per DAO or pass-through use cases.

Factories and lifetime:

- `AM/data/local/AndroidDatabaseFactory.kt`: `fun createAndroidDatabase(context: Context, databaseFile: File = context.applicationContext.getDatabasePath("asalife.db"), queryContext: CoroutineContext = Dispatchers.IO): AsaLifeDatabase`. Use application context, create the parent directory if needed, and pass the absolute file path to Room's Android builder. Set `BundledSQLiteDriver()` and the injected query coroutine context. The default is in the application's private **databases** directory, not cache or a relative working directory. The explicit file parameter supports production-equivalent temporary-file tests.
- `C/data/local/DatabaseOpenResult.kt`: typed Ready(database) / Unsupported(reason), for future iOS startup integration; no nullable “successful” DB.
- `I/data/local/IosDatabaseFactory.kt`: `fun createIosDatabase(): DatabaseOpenResult` returns Unsupported with a stable reason for S0. No `TODO()`, throw, in-memory substitute, Foundation/Xcode work, or fake persistence claim.
- One application-owned Android container opens one DB. ViewModels do not close it on screen departure or rotation; tests explicitly close their owned instances after canceling observers.

Commit generated schema at **`shared/schemas/io.github.tavantuan24.asalife.data.local.AsaLifeDatabase/1.json`**. Schema v1 is fresh installation, so no v0→v1 migration and no fabricated migration test are needed. Never enable destructive migration. Future S1 must add v2 with an explicit tested `Migration1To2` retaining profile IDs, gift IDs/keys/timestamps and the derived balance; S3 uses 2→3, S4 3→4, S5 4→5. Do not implement any of those future migrations in S0.

### Step 5 — Linux bundled SQLite and persistence tests (S0-05, S0-06)

Make the real Android driver usable on the Linux JVM before building higher-level tests. Android AAR native libraries target Android/Bionic and cannot serve as Linux host JNI libraries.

1. In each module build script needing Room host tests, create a resolvable **non-transitive** extraction-only configuration for catalog alias `androidx.sqlite:sqlite-bundled-jvm:2.6.2@jar`. It must not be added to normal test/runtime classpaths, which would duplicate bundled-driver JVM/Android classes.
2. Register `extractHostSqlite` (`Sync`/copy task): choose `natives/linux_x64/libsqliteJni.so` on this Linux x86_64 host, or `linux_arm64` on Linux arm64, extract/flatten into that module's `build/host-sqlite/`. Fail clearly on an unsupported host instead of silently choosing the wrong architecture. For macOS development, add the equivalent published host resource only when needed; Apple-target compilation remains outside this environment.
3. Wire relevant `Test` tasks to extraction; set `androidx.sqlite.driver.bundled.path` to the extraction directory and `androidx.sqlite.driver.bundled.name` to **`libsqliteJni.so`** before any driver class initializes. These exact properties exist in the [2.6.2 Android loader source archive](https://dl.google.com/dl/android/maven2/androidx/sqlite/sqlite-bundled-android/2.6.2/sqlite-bundled-android-2.6.2-sources.jar). The [JVM archive](https://dl.google.com/dl/android/maven2/androidx/sqlite/sqlite-bundled-jvm/2.6.2/sqlite-bundled-jvm-2.6.2.jar) contains those Linux resource paths.
4. Use Robolectric SDK 36, JUnit4, and a fresh real temporary database file per test. Configure a consistent Robolectric classloader for the real SQLite classes across DB tests if needed; do not repeatedly load the same native library into incompatible sandboxes. Never shadow driver reads/writes or replace Room with a map to get green tests.
5. Create `HT/data/local/FileDatabaseFixture.kt`: owns temp directory/path, creates fresh builders/repositories with injected time, cancels collectors, closes all DB instances, then deletes files. Reopen tests must reuse **the same path** with a new builder, database, SeedData, and repository after the previous database is fully closed. WAL sidecars belong to the fixture too.
6. Implement the eight `SeedPersistenceTest` methods and two timezone contract tests in §5. Use a test-created SQLite trigger raising ABORT on gift insertion to demonstrate seed rollback, then drop the trigger and retry. There is no need for a production failure-injection interface.

Checkpoint command: `./gradlew --no-daemon :shared:testAndroidHostTest -PtestTz=UTC --rerun-tasks`. Check JUnit XML for named common tests as well as host tests, not just a successful Gradle exit or compiled test classes.

### Step 6 — application entry, dependency ownership, startup state (S0-02, S0-05)

Create:

- `C/app/AppContainer.kt`: exposes only `ProfileRepository`, `TimeEnvironment`, and the four platform seams. Manual DI; no Hilt/Koin/service locator framework.
- `A/di/AndroidAppContainer.kt`: constructs the real Android database, time provider, SeedData, RoomProfileRepository, and unsupported S0 platform bindings. Accept an explicit database path/time dependencies for host fixtures; production uses defaults. It owns any process-lived scope/DB and can be closed explicitly by tests.
- `A/AsaLifeApplication.kt`: application-owned lazy container; one protected overridable container factory is enough for a host test Application to inject a temporary database. Avoid a mutable global test override or rebuilding a DB on every recomposition.
- `A/MainActivity.kt`: `ComponentActivity`, edge-to-edge setup, `setContent { App(container) }`; no DAO calls, seeding, or disk I/O directly in composition.
- `C/feature/home/HomeUiState.kt`: sealed Loading, Empty, Error, Content(profile, coinBalance) plus retry progress if needed. Error is a stable localized state; never show `Throwable.message` to a user.
- `C/feature/home/HomeViewModel.kt`: accepts `ProfileRepository`; exposes immutable `StateFlow<HomeUiState>`, starts `initialize()` in `viewModelScope`, then observes Room. `fun retry()` cancels/replaces a failed attempt while preventing concurrent retries. Null profile maps to Empty, initialization/read errors to Error, cancellation propagates. All content values come from the DB flow; no remembered +50 or fake default content.
- `C/app/App.kt`: `AsaTheme` and nav host. Obtain HomeViewModel with lifecycle ViewModel APIs/factory scoped to Home's back-stack entry; collect with `collectAsStateWithLifecycle`. StateFlow isn't persistence. Near-empty feature screens need no ViewModels with no state/responsibility.

Manifest/resources:

- `androidApp/src/main/AndroidManifest.xml`: application name `.AsaLifeApplication`, label `@string/app_name`, launcher icon, `.MainActivity` exported with MAIN/LAUNCHER, ordinary Android theme suitable for Compose. No service/receiver, INTERNET, exact-alarm, overlay, microphone, Accessibility, or notification permission in S0.
- Set `allowBackup=false`, and point to `androidApp/src/main/res/xml/backup_rules.xml` / `data_extraction_rules.xml` excluding database/config file/sharedpref domains for cloud backup and device transfer. Future local API settings must not leak through backup; no credentials exist now.
- `androidApp/src/main/res/values/strings.xml`: `app_name=AsaLife`. Shared screen copy lives in Compose resources below. Define an Android launch theme in `values/themes.xml` / `values-night/themes.xml` with safe light/dark window colors and no extra unpinned Material Android dependency.
- Original adaptive icon: `res/drawable/ic_launcher_foreground.xml` (self-made Asa/star motif), `res/values/colors.xml`, `res/mipmap-anydpi-v26/ic_launcher.xml`, `ic_launcher_round.xml`. Supply a monochrome layer via `mipmap-anydpi-v33` variants for API 33+ if using that API's XML. minSdk 26 means a raster legacy icon is unnecessary. Keep artwork original and document sources in ART_LICENSE.

### Step 7 — Vietnamese theme, navigation, placeholder screens (S0-03)

Create `C/app/theme/Color.kt`, `Typography.kt`, `AsaTheme.kt`. Use Material3 explicit light/dark color schemes (lavender primary, blush secondary, cream/light surfaces; deep plum/dark surfaces with light text). Derive foreground colors from the scheme, not fixed dark text on pastel. System theme selects default; no persisted setting/toggle in S0. Use common `isSystemInDarkTheme`, scalable Material typography, safe drawing insets, and 48dp interactive hit areas.

`C/app/Routes.kt` contains only `@Serializable data object Home`, `Quests`, `Shop`, `Chat`, `Alarms`, `Settings`. `C/app/AppNavGraph.kt` exposes `@Composable fun AppNavGraph(container: AppContainer, navController: NavHostController = rememberNavController())`, with one controller, `NavHost(startDestination=Home)`, and the Material3 Scaffold. The optional controller allows direct back-stack assertions in host tests. Four bottom destinations show exactly **Trang chủ / Nhiệm vụ / Cửa hàng / Trò chuyện**. Use route-based selection and `launchSingleTop`, `restoreState=true`, `popUpTo(findStartDestination().id) { saveState=true }` when switching tabs. Do not accumulate repeated tab entries.

Create screens at:

- `C/feature/home/HomeScreen.kt`: `@Composable fun HomeScreen(state: HomeUiState, onRetry: () -> Unit, onOpenAlarms: () -> Unit, onOpenSettings: () -> Unit, modifier: Modifier = Modifier)`. Loading/progress, recoverable Empty/Error, or persisted display name + derived coin balance + static Asa. Show two functional navigation buttons **Báo thức**, **Cài đặt**. The +50 is a DB value; showing this value is S0-05, not implementing a wallet feature. The fixed greeting `Xin chào, %1$s!` avoids premature time-of-day logic.
- `C/feature/quest/QuestsScreen.kt`, `C/feature/shop/ShopScreen.kt`, `C/feature/chat/ChatScreen.kt`: title, short Vietnamese empty copy, one visibly disabled future action with explanatory copy. No seeded quest listing, prices/catalog, text input/replies, fake loading network request, or functioning feature command.
- `C/feature/alarm/AlarmsScreen.kt`, `C/feature/settings/SettingsScreen.kt`: near-empty detail destinations with Vietnamese heading and back action. Hide bottom navigation on these destinations; system Back and top back arrow both pop to the existing Home entry. Use standard NavHost Back handling. Back from another top-level tab returns Home; Back on Home exits through the activity normally. Do not intercept all Back presses or navigate to a second Home instance.

Material icons can be self-made simple vector paths or text-assisted basic icons; avoid a large extra icon dependency. Labelled tab icons are decorative (`contentDescription=null`); unique unlabelled actions and the meaningful Asa image have Vietnamese descriptions. Clear decorative background/layer semantics so a screen reader hears one coherent character description. Disabled controls explain unavailability in adjacent text rather than silently doing nothing.

Create `shared/src/commonMain/composeResources/values/strings.xml` with the following Vietnamese defaults. Use generated `Res.string.*` and formatted resources, never hardcoded English UI. Add further labels only if actually needed by the implementation.

| Resource key | Value |
| --- | --- |
| `tab_home` / `tab_quests` / `tab_shop` / `tab_chat` | `Trang chủ` / `Nhiệm vụ` / `Cửa hàng` / `Trò chuyện` |
| `title_alarms` / `title_settings` | `Báo thức` / `Cài đặt` |
| `home_greeting` | `Xin chào, %1$s!` |
| `coin_balance` | `Số dư: %1$s xu` (format the integral Long as text before substitution if necessary) |
| `loading_data` | `Đang tải dữ liệu…` |
| `empty_profile` | `Chưa có hồ sơ. Hãy thử khởi tạo lại.` |
| `data_error` | `Không thể tải dữ liệu. Vui lòng thử lại.` |
| `retry` / `back` | `Thử lại` / `Quay lại` |
| `quests_empty` | `Nhiệm vụ sẽ có trong bản cập nhật sau.` |
| `shop_empty` | `Cửa hàng sẽ sớm mở cửa.` |
| `chat_empty` | `Asa sẽ trò chuyện cùng bạn trong bản cập nhật sau.` |
| `alarms_empty` | `Tính năng báo thức đang được chuẩn bị.` |
| `settings_empty` | `Các tùy chọn cài đặt sẽ có trong bản cập nhật sau.` |
| `not_available_yet` | `Tính năng chưa khả dụng trong phiên bản này.` |
| `quest_action` / `shop_action` / `chat_action` | `Xem nhiệm vụ` / `Xem vật phẩm` / `Bắt đầu trò chuyện` |
| `asa_idle_description` | `Asa đang mỉm cười nhẹ.` |
| `asa_happy_description` | `Asa đang vui vẻ.` |
| `asa_sleepy_description` | `Asa đang buồn ngủ.` |
| `asa_talking_description` | `Asa đang trò chuyện.` |
| `asa_celebrating_description` | `Asa đang ăn mừng.` |
| `unsupported_platform` | `Tính năng chưa được hỗ trợ trên nền tảng này.` |

Default display name `Bạn` is original seeded product data, not a translation fallback. Keep Vietnamese diacritics in all errors, image labels, and empty copy. The name can become user-editable later.

### Step 8 — original Asa and layer API (S0-07)

Create:

- `C/art/AsaExpression.kt`: enum `IDLE`, `HAPPY`, `SLEEPY`, `TALKING`, `CELEBRATING`, each with stable key `asa.pose.idle.v1`, `asa.pose.happy.v1`, `asa.pose.sleepy.v1`, `asa.pose.talking.v1`, `asa.pose.celebrating.v1`.
- `C/art/AssetCatalog.kt`: pure `expressionFor(assetKey: String): AsaExpression`, defaulting safely to IDLE for unknown keys; `resolveOutfitKey(assetKey: String): String`, falling back to `outfit.default.v1`; `resolveAccessoryKey(assetKey: String?): String?`, returning null for unsupported keys in S0. Include constants for `asa.base.v1` and `outfit.default.v1`. Asset keys are stable data, never Android resource IDs/file paths. No item catalog or room-decoration system in S0.
- `C/art/AsaCharacter.kt`: `@Composable fun AsaCharacter(expression: AsaExpression, modifier: Modifier = Modifier, outfitAssetKey: String = AssetCatalog.DEFAULT_OUTFIT, accessoryAssetKey: String? = null, contentDescription: String)`. Internally use separate drawing layers/functions for base body/hair, outfit, face, and optional accessory. Unknown outfit/accessory keys use the default outfit/no accessory. Do not flatten outfit pixels into the base character or put game inventory logic into the renderer.
- Draw original chibi proportions with Compose Canvas paths/ellipses: idle small smile; happy curved eyes/broad smile; sleepy half-closed eyes; talking open mouth; celebrating raised hands/star accents. Expressions must be distinguishable in real rendered output, including dark mode. Use normalized coordinates and preserve aspect ratio. Static selectable expressions meet this sprint; no motion timer or animation state machine.
- Home selects IDLE through the asset mapping and renders Asa on a simple theme surface. There is no equip UI, DB equipment record, reward for tapping, or expression selector feature.
- `docs/ART_LICENSE.md`: state “The placeholder artwork is original work created for the AsaLife project.” List all five expression keys, base/outfit keys, Compose source files, adaptive icon paths and authorship/provenance. No downloaded anime references or third-party art; future replacements must record their own license. Do not claim a generated alarm audio file exists in S0.

Use genuine Robolectric/Roborazzi renders for the three render test methods in §5. Pin SDK 36, native graphics, `vi-VN`, fixed device size/density and font scale, deterministic seeded name/data, no animations or wall-clock UI. Commit four actually rendered/reviewed goldens under `androidApp/src/test/screenshots/`: `home_light.png`, `home_dark_large_font.png`, `asa_expressions_light.png`, `asa_expressions_dark.png`. The sheets contain all five poses and demonstrate their separate layers. Test unknown-layer fallback by rendering a known safe fallback, not by crashing.

Configure Roborazzi's normal `testDebugUnitTest` path to verify goldens by default; explicit `-Proborazzi.test.record=true` selects recording and disables verification for that deliberate run. Goldens must never be created/updated implicitly in `verify.sh` or CI. Document the exact recording command and inspect images before accepting them. [Roborazzi mode documentation](https://github.com/takahirom/roborazzi/blob/1.77.0/README.md). Actual/diff PNGs go to build output, not reference-image directories. Rendering failure requires an actual fix or a documented nearest compatible ancillary version; never fabricate a screenshot.

### Step 9 — test suite, executable verification, CI and README (S0-06)

Implement §5's tests while doing their owning steps, then finish automation:

1. Add `HT/TestTimezoneContractTest.kt` and `AT/TestTimezoneContractTest.kt`. The shared test checks both configured JVM property and Java default zone; the app test also checks the production provider's current zone. Compare equivalent IANA aliases by canonical rules as needed (`Asia/Saigon` may canonicalize), while asserting the original requested property exactly. Avoid mutating JVM timezone in any test. Include a common-test class name in parsed results so losing commonTest inheritance cannot pass silently.
2. Create executable `scripts/verify.sh` with `set -euo pipefail` and `cd` to the root determined from the script's own directory. Validate environment, then execute **this exact Gradle sequence**:

   ```bash
   ./gradlew --no-daemon build :androidApp:assembleDebug
   for TZ in UTC Asia/Saigon America/Los_Angeles; do
     ./gradlew --no-daemon :shared:testAndroidHostTest :androidApp:testDebugUnitTest \
       "-PtestTz=$TZ" --rerun-tasks
   done
   ```

   Per-zone report collection happens inside the loop after each successful test invocation; do not literally defer all copies until after the loop. First preserve build/lint evidence, then preserve each zone's JUnit XML, HTML and render artifacts under ignored `build/verification/UTC/`, `Asia_Saigon/`, `America_Los_Angeles/`. Failed runs exit nonzero; an EXIT trap may preserve partial evidence without converting failure to success. No `|| true`, test exclusion, lint exclusion, or reuse of cached results from another zone.

3. Parse JUnit XML with Python's standard library (available here and on CI); fail if files are missing, any failure/error/skip occurs in required suites, either required module reports zero tests, or the shared results omit common tests. Clear current test-result directories before each zone invocation so stale XML cannot satisfy checks. Count leaf `<testsuite>` data without double-counting enclosing `<testsuites>`. Required baseline is **25 shared + 11 app = 36 test methods per zone** (§5); if tests are deliberately consolidated/expanded, update the documented inventory and actual count, while retaining every assertion. Echo concise actual counts; never preprint success before parsing reports.
4. At success, print measured summary lines in this stable format (`<N>/<M>` are parsed integers, not hardcoded claims):

   ```text
   BUILD + LINT + ASSEMBLE DEBUG: PASS
   TZ UTC: shared=<N>, androidApp=<M>, failures=0, errors=0, skipped=0
   TZ Asia/Saigon: shared=<N>, androidApp=<M>, failures=0, errors=0, skipped=0
   TZ America/Los_Angeles: shared=<N>, androidApp=<M>, failures=0, errors=0, skipped=0
   VERIFY: PASS
   ```

5. Create `.github/workflows/android.yml`: push/pull_request triggers, ubuntu-24.04, read-only contents permission, checkout, Temurin JDK 21, Android SDK setup and explicit API 37/build-tools 36.0.0 installation, Gradle dependency cache, then `bash scripts/verify.sh`. Available action release majors include [checkout v4](https://github.com/actions/checkout/tree/v4), [setup-java v4](https://github.com/actions/setup-java/tree/v4), [gradle/actions/setup-gradle v4](https://github.com/gradle/actions/tree/v4), [setup-android v3](https://github.com/android-actions/setup-android/tree/v3), and upload-artifact v4; no signing secret. CI uses the JDK/SDK paths supplied by those actions; the verifier must honor existing JAVA_HOME/ANDROID_HOME rather than overwrite them with this workstation's paths. The script performs the required build command and all host runs. Upload JUnit, lint, per-zone evidence, debug APK and render diffs with `if: always()`. Workflow creation is local; do not push or claim hosted CI has run.
6. README documents setup/opening/build commands, exact versions and evidence links, source-set/module structure, generated schema location, seed/derived balance policy, conditional signing and ignored inputs, test tasks/TZ matrix, genuine golden update command, APK/report paths, S0 checklist, ARM iOS registration and Linux limitations, unavailable Sprint 1+ features, next step Sprint 1, and pending device checks. English README is allowed; product UI stays Vietnamese.
7. Validate the script itself with `bash -n scripts/verify.sh`, then run the real complete script. Preserve its terminal summary verbatim and actual report counts in the implementation handoff. `./gradlew build` must contain lint even when invoked without the script.

### Step 10 — gate audit and local implementation commit (all S0 IDs)

1. Run `bash scripts/verify.sh` to completion (zero exit status), inspect lint report and real rendered goldens, and confirm actual APK exists at `androidApp/build/outputs/apk/debug/androidApp-debug.apk`.
2. Check clean bootstrap reproducibility and build graph. Confirm registered targets, executed common/host tests, no native Apple build actions, only two Gradle modules, correct package/namespace/SDKs, proper launcher entry/icon, and no Android framework imports in commonMain.
3. Check `git diff --check` and staged files; ensure keys/local.properties/build output/database files/test temp files are untracked/ignored. Do not inspect unrelated credentials or any directory under `~/.opencodex`. If desired, verify unsigned release assembly with no `key.properties`; do not create credentials to test the signed branch.
4. Mark Gate 0 **host-verified; device launch pending** only after the evidence below exists. Do not mark Sprint 1 or full MVP complete. Commit locally with a clear implementation message only when the implementation gate passes. Never push, create a GitHub repo/release, or publish artifacts remotely.
5. Final implementation report: files/modules created, chosen version table, actual test counts, exact verification summary, local commit ID, and manual/device/iOS limitations. Do not copy the illustrative summary here as if executed.

## 4. Schema evolution and scope boundaries

| Delivery | Database schema | Implement now? |
| --- | --- | --- |
| Sprint 0 | v1: profile + append-only ledger with unique gift key; generated `1.json` | Yes |
| Sprint 1 | v2: settings/companion/quests/progress/shop/inventory; `Migration1To2` preserves v1 data; idempotent catalog/quest seeds and business transactions | No |
| Sprint 3 | v3: alarm rule/occurrence tables; `Migration2To3` | No |
| Sprint 4 | v4: overlay preference columns; `Migration3To4` | No |
| Sprint 5 | v5: chat/config/TTS settings; `Migration4To5` | No |

Keep all released schema JSON files forever; no destructive fallback or renumbering v1 after installation. Adding nullable quest audit fields to the v1 ledger does not implement a reward system. Use Long epoch milliseconds/coins, stable string codes/keys, ISO dates only when needed, and FK indexes. Future rewards use `reward:<userId>:<questId>:<localDate>:<attempt>` without a timezone segment; future purchase + inventory writes occupy one writer transaction. They require future tests, not mock “completed” features in Sprint 0.

## 5. Required automated evidence: 36 named test methods

Use real databases wherever persistence is the assertion. Fake repositories/flows are appropriate only for presentation failure-state tests. Avoid a second JVM Gradle target/module solely for tests: Android host tests execute common tests on Linux.

### Shared common tests — 15 methods, executed by testAndroidHostTest

| Exact test file/class | Method names and assertions |
| --- | --- |
| `CT/domain/time/TimeEnvironmentTest.kt` | `snapshot_mapsInstantToEachLocalCalendarDate`: table checks UTC/Saigon/Los Angeles for a UTC instant near midnight. `snapshot_usesNewZoneAfterProviderChanges`: same instant, changed provider, changed local date where expected. `snapshot_handlesLeapDayAndYearBoundary`: explicit 2024 leap-day and New Year cases. `snapshot_handlesDstTransitionWithoutAdding24Hours`: fixed instants around Los Angeles DST with correct local dates. `snapshot_readsClockAndZoneExactlyOnce`: counting providers prove one internally consistent snapshot. **5** |
| `CT/art/AssetCatalogTest.kt` | `allFiveExpressions_haveDistinctStableKeys`: exact enum/key coverage. `unknownExpressionKey_fallsBackToIdle`: unknown/empty key safety. `unknownOutfitAndAccessory_useSafeLayers`: default outfit/no accessory resolution, independent base/face remains selected. **3** |
| `CT/platform/UnsupportedPlatformAdaptersTest.kt` | `alarm_returnsUnsupportedAndCancelIsSafe`; `overlay_isUnavailableAndDisableIsSafe`; `speech_returnsUnsupportedAndStopIsSafe`; `chat_returnsUnsupportedWithoutNetwork`. Each tests both unsupported reason bindings. iOS concrete source is inspected but not Apple-compiled on Linux. **4** |
| `CT/feature/home/HomeViewModelTest.kt` | `loading_thenShowsRepositoryProfileAndBalance`: controllable repository emits values and a subsequent balance; UI follows the flow rather than a hardcoded 50. `initializationFailure_thenRetryRecovers`: error→retry/loading→content without simultaneous initialization. `missingProfile_showsEmptyAndCancellationIsNotAnError`: null flow is Empty and cancellation never becomes a visible failure. Use coroutines-test Main dispatcher replacement and restore it. **3** |

### Shared Android host tests — 10 methods

| Exact test file/class | Method names and assertions |
| --- | --- |
| `HT/data/local/SeedPersistenceTest.kt` | `freshDatabase_seedsProfileAndFiftyCoinGift`: real driver/file, one profile/ledger row, UUID IDs, exact key/types/amount, fixed timestamp. `initializingTenTimes_keepsGiftIdTimestampAndBalance`: same IDs/time/count, +50. `closeAndReopen_preservesProfileGiftAndDerivedBalance`: test writes a distinct display name, closes all owners/DB, reopens same file with new objects and later time, reseeds, asserts name/IDs/timestamps/history/balance unchanged. `concurrentInitializers_createOneProfileAndOneGift`: ten competing initializers share the writer and yield one durable result. `giftInsertFailure_rollsBackProfileAndRetrySeedsOnce`: real SQLite trigger abort proves neither partial profile nor gift remains; dropping trigger permits exactly one successful seed. `ledger_rejectsDuplicateGiftKeyAndUnknownUser`: unique constraint and FK fail without changing balance/history. `homeBalance_isSumOfPersistedHistory`: test fixtures append signed ledger rows and assert SUM/Flow after commit, no cached field/clamping. `schemaV1_containsTwoTablesAndNoBalanceColumn`: actual user_version, profile/ledger table/columns/index/FK metadata, Room schema identity; exactly two game tables excluding Room/Android/SQLite system tables, no quest/catalog/inventory tables. **8** |
| `HT/TestTimezoneContractTest.kt` | `testProcess_honorsRequestedTimezone`: expected property equals user.timezone and Java default-zone rules. `productionProvider_tracksProcessTimezone`: production TimeZoneProvider and a known instant yield the expected local date for the supplied host zone, allowing IANA aliases. **2** |

### Android app host tests — 11 methods

Use `AT/fixtures/TestAsaLifeApplication.kt` and per-test real temporary Room files for activity/navigation integration. Tests close the injected container and DB after composition/activity cleanup. A repository fake in a ViewModel unit test is not the activity's persistence evidence.

| Exact test file/class | Method names and assertions |
| --- | --- |
| `AT/MainActivityTest.kt` | `launch_showsPersistedProfileFiftyCoinsAndAsa`: real entry/Application/DI/resources, successful seeded content and meaningful Vietnamese character semantics. `activityRecreation_keepsProfileAndSingleGift`: recreate Activity, same persisted name/balance and only one gift (separate file-reopen test proves DB lifetime independence). **2** |
| `AT/NavigationTest.kt` | `fourTabs_showVietnameseScreensWithoutDuplicateEntries`: select each tab twice, correct route/title, placeholder/disabled action semantics, no duplicate tab stack. `tabSwitch_restoresSavedDestinationState`: use back-stack entry SavedStateHandle marker and standard restore, no artificial product control. `alarmBack_returnsToExistingHome`: top arrow and system Back in the same method, no duplicate Home, bottom bar hidden on detail. `settingsBack_returnsToExistingHome`: equivalent settings behavior. `backFromOtherTab_returnsHomeThenExits`: system Back transitions and Activity finishing on Home. **5** |
| `AT/AsaRenderTest.kt` | `home_light_matchesGolden`; `home_darkLargeFont_matchesGolden`; `fiveExpressions_lightAndDark_matchGoldens`. Actual native renders, fixed locale/dimensions/injected data, four image files; validate meaningful character description and action target bounds in the rendered composition. Review light/dark readability, 48dp targets, inset handling and 1.5× text for clipping. **3** |
| `AT/TestTimezoneContractTest.kt` | `appTestProcessAndProductionProvider_honorRequestedTimezone`: independently catches app Test-task overrides and provider caching. **1** |

Planned baseline per forced timezone run: **25 shared (15 common + 10 host), 11 app, 36 total; 108 test executions across three zones**, plus tests exercised by the initial `build`. These are planning counts, not results. XML and executed method names determine actual evidence. If runner parameterization changes reported counts, state that explicitly and reconcile the inventory; do not assert an invented exact count.

## 6. Gate 0, backlog traceability, and remaining manual checks

Gate 0 is passed for this environment only when **`bash scripts/verify.sh` exits 0**, root build includes Android lint, the Android debug APK exists, Room/KSP exported v1 is committed, actual file close/reopen tests pass, common tests execute in all three host zones, genuine golden verification passes, and the registered iOS targets perform no Apple build action on Linux.

| Backlog ID | Implementation steps | Concrete acceptance evidence |
| --- | --- | --- |
| S0-01 | 1–2, 6 | Genuine wrapper/version output, projects/target inspection, Android assemble, Robolectric entry launch; physical Android run pending |
| S0-02 | 2–3, 6 | Separate application/KMP plugins and namespaces, common import scan, manual DI entry test, unsupported capability contract tests |
| S0-03 | 6–8 | Six reachable routes, exact four tab labels, five navigation tests, Home state tests, light/dark/large-font real renders |
| S0-04 | 1–2 | Pinned catalog + README sources, resolved dependency/AAR metadata, JDK/SDK settings, successful compilation/lint |
| S0-05 | 3–6 | Room v1/schema, atomic once-only +50 gift, DB Home flow, eight real-file seed/schema tests including reopen/concurrency/rollback |
| S0-06 | 2, 5, 9–10 | Executable verifier, root lint inclusion, CI workflow, README, both modules' timezone contracts, archived nonzero per-zone results |
| S0-07 | 8 | Original Canvas character with five asset keys/separate outfit layer, icon, ART_LICENSE ownership statement, asset tests and reviewed genuine expression/Home renders |

Evidence paths: `shared/build/test-results/testAndroidHostTest/`, `androidApp/build/test-results/testDebugUnitTest/`, each module's HTML test reports, `androidApp/build/reports/lint-results*.html`/XML, debug APK path above, goldens under `androidApp/src/test/screenshots/`, and copied per-zone evidence under `build/verification/`. Record actual lint/report filenames if AGP names differ.

There is no emulator/device here. Mark the following **pending**, not failed or fabricated: installation/launcher icon appearance; real system Back/exit and process kill/relaunch; screen reader traversal; touch comfort, Vietnamese font rendering and dark/large-font appearance on actual devices; edge-to-edge/system bars and rotation on API 26/33/36/37 hardware. Host recreation, semantics and rendering tests establish host behavior only. Android Studio IDE sync is manual unless actually performed; CLI configuration/build is its automated proxy. iOS source/registration is inspected, never described as compiled or run.

Alarm timing/lock-screen/audio/reboot/permission delivery, floating-overlay visibility and revocation, live remote chat, TTS, full core-loop acceptance, and release-signing with real user keys belong to later sprints; they are not Gate 0 blockers and must not be implemented to make this sprint appear complete.

## 7. Sprint-specific pitfalls for the coding model

- **AGP 9 split:** the shared plugin has no top-level Android extension or build types. The app uses built-in Kotlin; shared still requires KMP. `androidTarget()`, `androidLibrary {}`, old `androidUnitTest` paths, and applying `kotlin-android` break this matrix.
- **Host tests are opt-in:** use the host builder with test hierarchy and resource inclusion. Merely having `commonTest` files or an `allTests` task is not execution evidence; XML must contain their cases. Every Test task gets `testTz` from the root.
- **Registered iOS ≠ compiled iOS:** Linux can configure both ARM targets; no Xcode, simulator, native framework binary, or native KSP processing should run. Missing Intel variants are a published dependency constraint, not a reason to drop all iOS registration.
- **Room 2.x versus Room3:** current generic documentation illustrates newer packages. Use pinned 2.8.5 annotations/constructor/plugin together. Let KSP generate constructors per platform once; schema export must come from the compiler.
- **Real SQLite on host:** extract only the matching Linux JNI resource, not Android .so files or an entire second JVM implementation on the runtime classpath. Set loader properties before first use and manage Robolectric sandbox ownership. A mocked DB or an in-memory reopen cannot prove persistence.
- **Seed races and errors:** acquire the writer before reading profile/key; no gift per launch, local-date gift key, REPLACE, or catch-and-ignore database failure. Seed is atomic, ledger IDs immutable, sums integral. Do not issue economy transactions from UI state.
- **Time:** datetime 0.8 moved Clock/Instant to Kotlin stdlib; do not mix old types. Read zone dynamically and use an injected instant. Future daily boundaries are calendar operations, never midnight UTC or a fixed +24 hours. IANA aliases must not break Asia/Saigon host assertions.
- **Compose versions/resources:** CMP 1.12.2 Android tests use Jetpack 1.12.1. Material3 has its own alpha version. Enable KMP Android resource processing, use generated Compose strings, and check actual AAR requirements. Don't add broad version forces that conceal a mismatch.
- **State/back stack:** a lifecycle ViewModel survives rotation but cannot stand in for Room. On retry preserve cancellation, on tab switches restore state, and on detail Back pop the existing Home. Keep nonfunctional feature pages honest with Vietnamese empty/disabled states.
- **Visual evidence:** actual Roborazzi output is host rendering, not a device screenshot. Recording is explicit; missing golden/diff fails verification. No downloaded artwork, AI-produced mock screenshots, or silently accepted baselines.
- **Signing/security:** missing key.properties means unsigned release, not a new signing key. Never log loaded properties, track database/build files, read credentials, or push. S0 has no remote key setting and needs no network permission in the APK.

The planner's own acceptance is documentation consistency and a local `docs: Sprint 0 plan` commit. The implementation gate remains unexecuted until the separate coding model builds the project and runs the required verifier.

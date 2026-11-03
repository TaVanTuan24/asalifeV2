# Sprint 1 implementation plan — persistent AsaLife core loop

Planning date: 2026-11-03. Handoff to the separate coding model. Implement **S1-01–S1-06 and the three named Gate 0 P2 fixes only**. This document is a plan; it does not report an implemented Sprint 1 or a successful verification run.

## 1. Starting point and scope decisions

Work in `/workspace/asalife`, branch `main`. The inspected starting commit is `1be221c52bde4d1ccc1d1859d957839a36be4602`, `feat: Sprint 0 AsaLife foundation`; the working tree was clean. Earlier commits are `89e1d6c` (Sprint 0 plan), `352a14b` (master plan), and `7826465` (specifications). Read current repository instructions and these files completely before editing:

- `docs/01_ASALIFE_PRD_MVP.md`, especially §§6, 8–10.
- `docs/02_ASALIFE_BACKLOG.md`, especially S1-01–S1-06 and Gate 1.
- `docs/03_ASALIFE_CODING_PROMPT.md`, `ASALIFE_PLAN.md`, and this plan. The current user's narrower sprint instruction overrides the old coding prompt.

Existing implementation to extend:

| Area | Current behavior and consequences |
| --- | --- |
| Build | Two Gradle modules, AGP 9 Android KMP `android {}` target, ARM iOS targets registered but disabled for Linux compilation, real wrapper, host SQLite extraction, lint attached to root `build`, all-Test TZ configuration. Preserve these. |
| Persistence | `AsaLifeDatabase` v1 has `user_profiles` and `wallet_transactions`; exported `1.json` includes the unique idempotency index and nullable quest audit fields already. Add v2; never rewrite v1. |
| Initialization | `SeedData.initialize()` creates/reuses one profile and the unique +50 gift in an IMMEDIATE writer transaction. Extend this initialization; retain the gift key, IDs, amount, timestamp and profile data. |
| Home | `ProfileDao.observeHome()` derives balance from the ledger; `RoomProfileRepository` maps it; `HomeViewModel` initializes/observes it. Extend this projection to observe equipment. |
| UI | Home is functional; Quests/Shop are placeholders; Chat/Alarms/Settings remain placeholders in S1. `AsaCharacter` already has separate outfit/accessory drawing functions, but every outfit currently resolves to the default and accessories resolve to null. |
| Tests | Existing archived XML shows **25 shared + 11 app** methods for each of UTC, Asia/Saigon, America/Los_Angeles. These are inspected historical results, not a planner rerun. The archive is subject to the reported stale-file bug. |
| Test traps | `SeedPersistenceTest.schemaV1_containsTwoTablesAndNoBalanceColumn` currently opens the current database factory; it must explicitly open a v1 fixture after v2 exists. `homeBalance_isSumOfPersistedHistory` currently inserts a deliberately negative aggregate directly; adapt its fixture to a valid signed history. Navigation tests currently assert Quests/Shop placeholder copy and disabled buttons. |

The accompanying master-plan changes reconcile these scope differences, without changing the version matrix or migration sequence:

1. Seed exactly **three self-confirmed quests**: `wake`, `start_day`, `personal_goal`. Focus, its actual timer, and `daily_review` are deferred to the later character/quest expansion in Sprint 2; do not seed a clickable focus quest or pay for an unmeasured timer. Onboarding UI/routing remains Sprint 6 (S6-02). Home initialization remains the entry flow.
2. Retain the master plan's v2 settings/companion/catalog schema and idempotent seeds. Seed its ten catalog records, but enable only `accessory_bow` and `outfit_sakura` for S1. The other eight are disabled data awaiting S2, with no purchase button or full catalog polish now. Do not change prices to make the demo easier.
3. Use an inline **Kho đồ** section in Shop for the two owned wearables, with equip actions. A separate Inventory destination and full inventory/category UI are S2 work. Keep the four existing tabs and existing Back behavior.
4. No animation state machine, timer service, onboarding, alarms, overlay, editable settings, AI/network/chat implementation, consumable-use action, decoration renderer, or new Gradle module. The four platform interfaces and typed Android/iOS unsupported adapters remain intact. Generic atomic purchase quantity handling is allowed; no food-use UI is needed.

## 2. Toolchain and exact dependency changes

**No new dependency or version upgrade is required.** Reuse every relevant catalog alias below. Do not add Room KTX, SQLDelight, DataStore, a DI framework, another test runner, Compose BOM, or a JVM target. `room-testing` already has a reserved catalog alias but is unnecessary for the schema-driven migration fixture in Step 2.

| Existing catalog key | Exact pin | Plugin IDs / coordinates |
| --- | --- | --- |
| `kotlin` | `2.4.21` | `org.jetbrains.kotlin.multiplatform`, `org.jetbrains.kotlin.plugin.compose`, `org.jetbrains.kotlin.plugin.serialization`; `org.jetbrains.kotlin:kotlin-test`, `kotlin-test-junit` |
| `compose` | `1.12.2` | `org.jetbrains.compose`; `org.jetbrains.compose.runtime:runtime`, `runtime-saveable`; `org.jetbrains.compose.foundation:foundation`, `foundation-layout`; `org.jetbrains.compose.ui:ui`, `ui-tooling-preview`; `org.jetbrains.compose.components:components-resources` |
| `agp` | `9.3.1` | `com.android.application`, `com.android.kotlin.multiplatform.library` |
| `ksp` | `2.3.13` | `com.google.devtools.ksp` |
| `room` | `2.8.5` | Plugin `androidx.room`; `androidx.room:room-runtime`, `room-compiler`; reserved `room-testing` |
| `sqlite` | `2.6.2` | `androidx.sqlite:sqlite-bundled`; extraction only: `androidx.sqlite:sqlite-bundled-jvm:2.6.2@jar` |
| `navigation` | `2.10.0` | `org.jetbrains.androidx.navigation:navigation-compose` |
| `lifecycle` | `2.11.0` | `org.jetbrains.androidx.lifecycle:lifecycle-viewmodel`, `lifecycle-viewmodel-compose`, `lifecycle-runtime-compose` |
| `material3` | `1.12.0-alpha03` | `org.jetbrains.compose.material3:material3` (existing explicit alpha pairing) |
| `coroutines` | `1.11.0` | `org.jetbrains.kotlinx:kotlinx-coroutines-core`, `kotlinx-coroutines-android`, `kotlinx-coroutines-test` |
| `serialization` | `1.12.0` | `org.jetbrains.kotlinx:kotlinx-serialization-core`, `kotlinx-serialization-json` |
| `datetime` | `0.8.0` | `org.jetbrains.kotlinx:kotlinx-datetime`; `Clock` and `Instant` are from `kotlin.time` |
| `ktor` | `3.6.1` | Existing aliases `io.ktor:ktor-client-core`, `ktor-client-content-negotiation`, `ktor-serialization-kotlinx-json`, `ktor-client-okhttp`, `ktor-client-darwin`, `ktor-client-mock`; keep off active classpaths in S1 |
| `activity` / `core` | `1.13.0` / `1.18.0` | `androidx.activity:activity-compose`, `androidx.core:core-ktx` |
| `junit` / `androidxTestCore` | `4.13.2` / `1.7.0` | `junit:junit`, `androidx.test:core` |
| `robolectric` | `4.17` | `org.robolectric:robolectric` |
| `androidCompose` | `1.12.1` | `androidx.compose.ui:ui-test-junit4-android`, `ui-test-manifest`; Android test version differs from CMP |
| `roborazzi` | `1.77.0` | Plugin `io.github.takahirom.roborazzi`; `io.github.takahirom.roborazzi:roborazzi`, `roborazzi-compose` |

Wrapper stays **9.6.1**, checksum `9c0f7faeeb306cb14e4279a3e084ca6b596894089a0638e68a07c945a32c9e14`. JDK 21, Java/Kotlin bytecode 17, compileSdk 37, targetSdk 36, minSdk 26, build-tools 36.0.0. Existing `gradle/libs.versions.toml`, root/module plugins, wrapper and signing logic need no version changes. Preserve conditional release signing and ignores; create/read/print no signing credentials.

Publication checks performed for this plan fetched the exact publisher POMs for [KSP 2.3.13](https://repo.maven.apache.org/maven2/com/google/devtools/ksp/symbol-processing-gradle-plugin/2.3.13/symbol-processing-gradle-plugin-2.3.13.pom), [Room 2.8.5](https://dl.google.com/dl/android/maven2/androidx/room/room-runtime/2.8.5/room-runtime-2.8.5.pom), [SQLite 2.6.2](https://dl.google.com/dl/android/maven2/androidx/sqlite/sqlite-bundled/2.6.2/sqlite-bundled-2.6.2.pom), [Navigation 2.10.0](https://repo.maven.apache.org/maven2/org/jetbrains/androidx/navigation/navigation-compose/2.10.0/navigation-compose-2.10.0.pom), [Lifecycle 2.11.0](https://repo.maven.apache.org/maven2/org/jetbrains/androidx/lifecycle/lifecycle-viewmodel-compose/2.11.0/lifecycle-viewmodel-compose-2.11.0.pom), [datetime 0.8.0](https://repo.maven.apache.org/maven2/org/jetbrains/kotlinx/kotlinx-datetime/0.8.0/kotlinx-datetime-0.8.0.pom), [serialization 1.12.0](https://repo.maven.apache.org/maven2/org/jetbrains/kotlinx/kotlinx-serialization-json/1.12.0/kotlinx-serialization-json-1.12.0.pom), and [Ktor 3.6.1](https://repo.maven.apache.org/maven2/io/ktor/ktor-client-core/3.6.1/ktor-client-core-3.6.1.pom). Navigation requires Lifecycle 2.11.0, Room's SQLite baseline is 2.6.2, and Ktor requires coroutines 1.11.0. Retaining these published requirements is an engineering compatibility inference; the implementation build is the combined compatibility check. Other matrix evidence remains in `ASALIFE_PLAN.md` §2. Change an ancillary pin only after a real resolution/build failure, documenting the command, error, nearest compatible replacement and primary source in README and the master matrix. Never silently change fixed toolchain pins.

Gradle edits actually expected: extend `shared/build.gradle.kts` structural schema verification for v2, keep the historical v1 check, and package committed schemas as host-test resources for the migration fixture (Step 2). No other Gradle changes should be necessary.

## 3. Ordered implementation

Use these exact path expansions throughout this document:

```text
C/  = shared/src/commonMain/kotlin/io/github/tavantuan24/asalife/
AM/ = shared/src/androidMain/kotlin/io/github/tavantuan24/asalife/
A/  = androidApp/src/main/kotlin/io/github/tavantuan24/asalife/
CT/ = shared/src/commonTest/kotlin/io/github/tavantuan24/asalife/
HT/ = shared/src/androidHostTest/kotlin/io/github/tavantuan24/asalife/
AT/ = androidApp/src/test/kotlin/io/github/tavantuan24/asalife/
```

### Step 1 — preserve the baseline and fix Gate 0 P2 findings

1. Check `git status --short`, current branch/instructions, and the baseline commit. Use `JAVA_HOME="$HOME/.local/opt/jdk21"`, `ANDROID_HOME="$HOME/android-sdk"`, and prepend the JDK bin directory to PATH. Ensure ignored `local.properties` contains the absolute `sdk.dir`. Do not inspect credential directories or other `/workspace` projects.
2. In `scripts/verify.sh`, change `preserve_zone()` to delete its **current zone destination** after computing the fixed zone slug and before copying anything: `rm -rf -- "$dest"`, then `mkdir -p "$dest"`. The destination must stay under this repo's `build/verification/` and come only from the three fixed zone IDs. Preserve other zones. Retain `clear_test_results()` before every forced run. Deleting only the current live Gradle reports does not fix the archive bug.
3. Clear the current zone archive before starting its run as well, so an early Gradle failure cannot leave an old success archive. On failure, copy only current reports for the active zone before returning the original nonzero exit code; never parse partial results as a pass. An EXIT trap may collect evidence best-effort while preserving failure status. Preserve build/lint/APK evidence as today.
4. In `C/app/AppNavGraph.kt`, import `androidx.compose.foundation.layout.consumeWindowInsets` and set the NavHost modifier to `Modifier.padding(innerPadding).consumeWindowInsets(innerPadding)`. The nested Alarms/Settings `TopAppBar` then sees those insets as consumed. Keep outer Scaffold padding; do not hardcode a zero-height status bar or alter system edge-to-edge settings.
5. Keep `.github/workflows/android.yml` at that exact path. Its existing artifact step already has `if: always()` and test/report paths. Add `androidApp/build/outputs/roborazzi` to its `path: |` list; retain `androidApp/build/test-results`, `shared/build/test-results`, both reports directories, per-zone evidence and APK paths.
6. Add `AT/NavigationTest.detailTopBar_consumesSystemInsetsOnce`: render the graph with a controlled nonzero top inset (24dp), navigate to Alarms and Settings, and assert each top app bar has its standard content height (64dp for the existing small TopAppBar) with no extra 24dp internal gap. Dispatch a WindowInsetsCompat containing that status-bar inset through ViewCompat to the host view, idle the looper, then use real Compose bounds/test tags on the bar; compare to the same bar with zero remaining insets. Use existing core-ktx APIs, with no new dependency or product inset setting. Also exercise Back. Retain the existing five navigation tests.
7. Validate the archive fix with a controlled stale XML sentinel under the current zone archive, rerun verification, and confirm it disappears while the next zone's previous archive survives until that zone runs. The final real run must contain no sentinel. Document this script check; do not add a broad shell-test framework. Run `bash -n scripts/verify.sh` and the baseline verifier before feature work if the starting checkout has not been verified in this implementation session.

### Step 2 — Room schema v2 and tested migration (S1-01, S1-04, S1-05, S1-06)

Update `C/data/local/AsaLifeDatabase.kt` to version **2**, keeping `@ConstructedBy(AsaDatabaseConstructor::class)` and the two existing entities unchanged. Add six entity files and DAOs. Use Kotlin `Long` / SQL `INTEGER` for amounts and instants, `String` / SQL `TEXT` for stable codes, IDs and ISO dates; Boolean is INTEGER in Room. Every column is NOT NULL unless marked `?` below. No converter is necessary.

| Exact new file / table | Columns, keys, and indexes |
| --- | --- |
| `C/data/local/entity/AppSettingsEntity.kt` / `app_settings` | `userId: String` PK/FK user_profiles.id; `onboardingComplete: Boolean`, `soundEnabled: Boolean`, `themeChoice: String`. Initial values false, true, `SYSTEM`. Reserve the persisted settings contract; no settings editing/onboarding behavior in S1. |
| `C/data/local/entity/CompanionStateEntity.kt` / `companion_states` | `userId: String` PK/FK user_profiles.id; `mood: String`, `currentPose: String`, `equippedOutfitId: String?`, `equippedAccessoryId: String?`, `equippedDecorationId: String?`, `updatedAt: Long`. Each item reference is FK shop_items.id with a single-column index. Initial `IDLE`, `asa.pose.idle.v1`, null equipment, injected timestamp. This is the sole stored equipment selection. |
| `C/data/local/entity/QuestDefinitionEntity.kt` / `quest_definitions` | `id: String` PK; `title: String`, `kind: String`, `rewardAmount: Long`, `dailyLimit: Int`, `enabled: Boolean`. Stable IDs and values in Step 3. |
| `C/data/local/entity/QuestProgressEntity.kt` / `quest_progress` | `id: String` UUID PK; `userId: String` FK user_profiles.id, `questId: String` FK quest_definitions.id, `localDate: String`, `attempt: Int`, `zoneAtStart: String`, `status: String`, `elapsedMillis: Long`, `runningSinceElapsedMillis: Long?`, `bootSessionId: String?`, `updatedAt: Long`. Unique named index `index_quest_progress_userId_questId_localDate_attempt`; indexes on `questId` and `(userId,localDate)`. S1 uses attempt 1, status `AVAILABLE`/`CLAIMED`, elapsed 0, nullable anchors null; timer columns merely preserve the master schema and have no timer implementation. |
| `C/data/local/entity/ShopItemEntity.kt` / `shop_items` | `id: String` PK; `type: String` (`OUTFIT`, `ACCESSORY`, `FOOD`, `DECORATION`), `name: String`, `price: Long`, `assetKey: String`, `isConsumable: Boolean`, `enabled: Boolean`. Equipment slot follows type, not a second editable field. |
| `C/data/local/entity/InventoryEntryEntity.kt` / `inventory_entries` | Composite PK `(userId,itemId)`; both String FKs to user_profiles.id / shop_items.id; `quantity: Long`; index on `itemId` (PK already covers userId). No persisted `isEquipped` flag. Writes enforce nonnegative quantity, and exactly 1 for an owned non-consumable. |

All new foreign keys use NO ACTION on update/delete, matching v1 and avoiding accidental cascaded loss. Use explicit index names matching the field lists and Room defaults (`index_<table>_<columns>`). Settings/companion PKs cover their user FK indexes. Do not add production triggers, a mutable balance column, an ownership flag on catalog items, or a second claimed-count counter. The inventory composite PK plus writer-transaction ownership guard prevents duplicate non-consumable grants.

Create `C/data/local/migration/Migration1To2.kt`:

```kotlin
object Migration1To2 : Migration(1, 2) {
    override fun migrate(connection: SQLiteConnection) { /* explicit v2 DDL */ }
}
```

Import `androidx.room.migration.Migration`, `androidx.sqlite.SQLiteConnection`, `androidx.sqlite.execSQL`. Implement explicit CREATE TABLE/CREATE INDEX statements matching the generated v2 entity definitions exactly. Create quest definitions and shop catalog tables before their dependent tables, then settings, progress, inventory and companion. Do not rename/recreate either v1 table, write gifts, fabricate an identity hash, read a clock, or seed user data inside the migration. Room wraps migration/version update in its transaction and validates the resulting schema. Seeds run afterward through `SeedData`, preserving existing values.

In `AM/data/local/AndroidDatabaseFactory.kt`, append `.addMigrations(Migration1To2)` to the existing bundled-driver builder. Keep its injectable file/query-context signature and no destructive fallback. The iOS opener remains typed Unsupported; do not start an iOS builder or compile its targets.

Add abstract `settingsDao()`, `companionDao()`, `questDao()`, `shopDao()`, `inventoryDao()` to `AsaLifeDatabase`; keep `profileDao()`/`walletDao()`. DAOs are specified in the owning steps below. Keep the existing generated-code-compatible visibility; only repositories/seed code invoke production writes, and AppContainer exposes repositories/use cases rather than DAOs.

Generate and commit `shared/schemas/io.github.tavantuan24.asalife.data.local.AsaLifeDatabase/2.json` through Android KSP. Retain `1.json` byte-for-byte. In `shared/build.gradle.kts`, keep `verifySprint0Structure` checking the historical two-table v1 artifact and add v2 assertions: version 2; exactly the eight game tables; no `balance` column; required unique/FK indexes. Wire to Android main KSP as already done, with no Apple generation. The live database is v2; do not assert that every current database still has two tables.

For old-version tests, add `kotlin.sourceSets.getByName("androidHostTest").resources.srcDir("schemas")` in `shared/build.gradle.kts` (the directory contains the class-qualified subdirectory and both JSON files). Create `HT/data/local/SchemaDatabaseFixture.kt`: read `/<database-class>/1.json` from the test classloader, parse with existing Android `org.json`, execute each exported createSql/index createSql replacing `${TABLE_NAME}`, execute setupQueries, set PRAGMA user_version=1, enable foreign keys, insert a known profile and gift with bound SQL, close the real `BundledSQLiteDriver` connection. No copied/handcrafted identity hash or generated v1 Room class. Reopen that same file through the production v2 factory to invoke/validate migration. Compare fresh/migrated v2 tables, columns, FKs and indexes; ignore only SQLite system tables, Room internal tables and Android metadata. Use the raw v1 fixture for the retained `schemaV1_containsTwoTablesAndNoBalanceColumn` method so its original assertion remains meaningful.

Write the three `Migration1To2Test` and three `CoreSeedTest` methods listed in §5 while completing Steps 2–3. For a failing migration test, use a test-only failing Migration(1,2) on a separate builder that executes some v2 DDL then throws; verify raw v1 rows/user_version remain and the production migration succeeds on retry. Do not introduce a production failure-injection callback.

### Step 3 — extend initialization and pin the economy (S1-01, S1-02)

Extend `C/data/local/SeedData.kt` without changing `suspend fun initialize(): UserProfile` or the existing `gift:<userId>:new-user-v1` contract. Seed profile, gift, settings, companion and catalog/quest definitions in the **same** existing IMMEDIATE transaction. Read the timestamp from injected time once after acquiring the writer. Insert missing profile/settings/companion records; never overwrite existing name, settings, equipment, creation time or ledger data. Catalog definitions use stable IDs; repeated initialization is idempotent. ABORT unexpected conflicts; a known existing seed is verified, not REPLACEd. Do not initialize a daily claim or inventory purchase as a startup gift.

Add `C/data/local/QuestSeeds.kt` and `C/data/local/ShopSeeds.kt` containing these versioned product definitions, keeping UI resource text identical:

| Quest ID / kind | Vietnamese title | Reward | Local daily limit |
| --- | --- | ---: | ---: |
| `wake` / `WAKE` | `Thức dậy` | 30 | 1 |
| `start_day` / `START_DAY` | `Bắt đầu ngày làm việc hoặc học tập` | 20 | 1 |
| `personal_goal` / `PERSONAL_GOAL` | `Hoàn thành mục tiêu cá nhân` | 50 | 1 |

All three are enabled and self-confirmed. Show `Tự xác nhận` for work/study and clearly explain that completion is the user's confirmation. The **reward budget is 100 xu/local date** (30+20+50); it is the sum of these per-quest PRD caps, not a new independent PRD-wide cap. The newbie gift adds 50 once and is excluded from daily earnings. Spending does not replenish a cap. The future complete five-quest configuration permits 240/day, including three focus attempts; do not implement that expansion now.

| Item ID | Vietnamese name | Type / price | assetKey | Enabled in S1 |
| --- | --- | --- | --- | --- |
| `outfit_sakura` | `Váy hoa anh đào` | OUTFIT / 150 | `outfit.sakura.v1` | Yes |
| `outfit_evening` | `Váy buổi tối` | OUTFIT / 250 | `outfit.evening.v1` | No |
| `accessory_bow` | `Nơ hồng` | ACCESSORY / 80 | `accessory.bow.v1` | Yes |
| `accessory_star` | `Kẹp sao` | ACCESSORY / 120 | `accessory.star.v1` | No |
| `food_cookie` | `Bánh quy` | FOOD / 30 | `food.cookie.v1` | No |
| `food_onigiri` | `Cơm nắm` | FOOD / 45 | `food.onigiri.v1` | No |
| `food_tea` | `Trà ấm` | FOOD / 60 | `food.tea.v1` | No |
| `decor_plant` | `Chậu cây nhỏ` | DECORATION / 100 | `decor.plant.v1` | No |
| `decor_lamp` | `Đèn bàn` | DECORATION / 150 | `decor.lamp.v1` | No |
| `decor_wallpaper` | `Giấy dán tường` | DECORATION / 200 | `decor.wallpaper.v1` | No |

Only FOOD rows are consumable. Empty inventory is correct for a fresh user; the default outfit is a renderer fallback, not an owned eleventh sale item. Seed other eight rows without UI/asset polish. Future enablement uses an explicit catalog-seed update in S2, not a schema bump or overwriting user inventory.

### Step 4 — domain contracts, wallet reads and calendar policy (S1-01, S1-02, S1-06)

Create the following small domain files without Compose, Room, Java time, or Android imports:

- `C/domain/model/Quest.kt`: `QuestDefinition(id, title, kind, rewardAmount: Long, dailyLimit: Int, enabled)`, `QuestAttempt(id, questId, localDate: LocalDate, attempt: Int, status)`, and `DailyQuest(definition, attempt, claimedCount: Int, earnedAmount: Long)`. earnedAmount is the actual sum of this quest/date's reward ledger rows, not a mutable counter or today's definition multiplied by old claims. Computed presentation facts: `completedToday = claimedCount > 0`, `limitReached = claimedCount >= dailyLimit`, `canComplete = !limitReached && attempt.status == AVAILABLE`. With all S1 limits 1, completed and cap facts are both true after one claim: display **Đã hoàn thành hôm nay** plus **Đạt giới hạn**; never lose the completion label by choosing only the cap label.
- `C/domain/model/WalletTransaction.kt`: immutable domain counterpart of the ledger, including source, timestamp, idempotency and optional quest audit fields; no running balance property persisted as a source of truth.
- `C/domain/model/ShopItem.kt`, `InventoryItem.kt`, `CompanionEquipment.kt`, `ShopSnapshot.kt`: integral price/quantity and stable type/slot codes; inventory selection is projected from the canonical companion row. ShopSnapshot contains `balance: Long`, `items: List<ShopItem>`, `inventory: List<InventoryItem>`, and `equipment: CompanionEquipment`, each from committed database reads. Include equipped names and asset keys in read models.
- `C/domain/model/EconomyResult.kt`: sealed `CompleteQuestResult` (`Awarded(transactionId, amount)`, `AlreadyClaimed(transactionId)`, `DailyLimitReached`, `DayChanged`, `InvalidQuest`, `InvalidAttempt`); `PurchaseResult` (`Purchased(transactionId,itemId)`, `AlreadyPurchased(transactionId,itemId)`, `AlreadyOwned`, `InsufficientFunds(required,available)`, `InvalidItem`, `InvalidOperation`); `EquipResult` (`Equipped`, `AlreadyEquipped`, `NotOwned`, `UnsupportedSlot`, `InvalidItem`). Persistence exceptions are handled as retryable UI errors outside successful transaction results; cancellation is always rethrown.
- `C/domain/repository/QuestRepository.kt`: `suspend fun prepareDay(userId: String): TimeSnapshot`, `fun observeDay(userId: String, date: LocalDate): Flow<List<DailyQuest>>`, `suspend fun complete(userId: String, questId: String, displayedDate: LocalDate, attemptId: String): CompleteQuestResult`.
- `C/domain/repository/WalletRepository.kt`: read-only `fun observeBalance(userId: String): Flow<Long>`, `fun observeHistory(userId: String): Flow<List<WalletTransaction>>`. No public arbitrary `credit`, `debit`, or setBalance command.
- `C/domain/repository/ShopRepository.kt`: `fun observeShop(userId: String): Flow<ShopSnapshot>` (catalog, ownership, equipment and derived balance), `suspend fun purchase(userId: String, itemId: String, operationId: String): PurchaseResult`. Snapshot includes only enabled sale items and owned inventory, with no duplicate mutable balance source.
- `C/domain/repository/CompanionRepository.kt`: `fun observeEquipment(userId: String): Flow<CompanionEquipment>`, `suspend fun equip(userId: String, itemId: String): EquipResult`.
- `C/domain/usecase/ObserveWalletUseCase.kt`: `operator fun invoke(userId: String): Flow<Long>` delegates the read-only wallet repository. Keep the existing one-query Home projection; this use case supports quest/shop balance observation without creating a cached wallet.
- `C/domain/usecase/CompleteQuestUseCase.kt`: suspend `operator fun invoke(userId: String, questId: String, displayedDate: LocalDate, attemptId: String): CompleteQuestResult`; delegates the repository's full transaction. Purchase/equip signatures are in Steps 6–7.
- `C/domain/usecase/DailyQuestPolicy.kt`: pure validation/state helpers and canonical `rewardKey(userId, questId, localDate, attempt)`; S1 attempt is always 1. Never accept an amount or select a new reward date from UI input.

Extend `C/data/local/dao/WalletDao.kt` with `observeBalance(userId): Flow<Long>` and `observeHistory(userId): Flow<List<WalletTransactionEntity>>`, retaining suspend `balance`, key lookup, ABORT insert and ordered history. Balance SQL is **`SELECT COALESCE(SUM(amountSigned), 0) FROM wallet_transactions WHERE userId = :userId`**. Map in `C/data/repository/RoomWalletRepository.kt`; do not clamp negative results or maintain optimistic money in a ViewModel.

Use checked positive amounts/prices and `Long` bounds before writes: before a reward ensure `balance <= Long.MAX_VALUE - reward`, before debit require `balance >= price > 0`, before quantity addition check capacity. SQLite SUM overflow is a read/persistence error, never a made-up zero or clamped balance. The only production credit paths are validated quest claims and the fixed once-only gift. Repair the old direct-DAO fixture in `homeBalance_isSumOfPersistedHistory` to use gift 50, debit -10 and credit +7, asserting 47 and the complete signed history; direct invalid DAO inserts are not an application economy API.

Extend existing `C/domain/time/TimeEnvironment.kt` only as needed. Add `C/domain/time/LocalDayObserver.kt` with `fun nextLocalMidnight(snapshot: TimeSnapshot): Instant` and `fun observe(refreshEvents: Flow<Unit>): Flow<TimeSnapshot>` using injected `TimeEnvironment`. Compute tomorrow with `snapshot.localDate.plus(1, DateTimeUnit.DAY).atStartOfDayIn(snapshot.zone)`. Delay to that instant, then resample; refresh events interrupt/reschedule the delay. Never add 86,400,000 ms to a previous day or use the host default zone inside pure tests.

Drive observation only while Quests is resumed; cancel its delay/subscriptions on pause/disposal and resample on resume. Refresh after Android time/timezone changes even if the tab stays visible. Add `A/di/AndroidTimeChanges.kt`, a small Activity-owned dynamic receiver for `Intent.ACTION_TIME_CHANGED` / `ACTION_TIMEZONE_CHANGED`, registered/unregistered with MainActivity's started lifecycle using the appropriate API-safe receiver flags. It calls `AppContainer.notifyTimeChanged()`; it performs no DB writes. In `C/app/AppContainer.kt`, expose a bounded SharedFlow of refresh events and that notification method; no Android type crosses the boundary. Common lifecycle observer callbacks call `QuestsViewModel.onResume()`/`onPause()`. No manifest receiver, alarm permission, background polling or timer service is required.

`prepareDay` acquires the IMMEDIATE writer, samples time inside it, and inserts exactly one AVAILABLE attempt (UUID, attempt=1) per enabled quest for that local date if absent. Returning to a previously visited date reuses its persisted attempt and reward history. Old unclaimed rows need no daily-reset deletion; a stale attempt is rejected on completion. Observe day rows with `flatMapLatest` after preparation so the previous day's flow cannot overwrite today's UI. Query claimed counts per user/quest/date from persisted claims joined to their reward rows, not from device uptime or a ViewModel counter.

Tests: the calendar/key and ViewModel methods in §5, real-file wallet tests, and day-boundary repository tests. Tests control clock and zone independently; timezone contract tests retain the actual `-PtestTz` process checks.

### Step 5 — atomic, idempotent quest completion (S1-03)

Create `C/data/local/dao/QuestDao.kt` with definition reads, `observeDay(userId,date)`, attempt lookup by ID, attempt lookup by `(userId,questId,localDate,attempt)`, ABORT insert, claimed count, and guarded `markClaimed(id,updatedAt): Int` (`WHERE status='AVAILABLE'`). `prepareDay` serializes allocation; observe queries never allocate another attempt on a click.

Implement `C/data/repository/RoomQuestRepository.kt` using the existing Room **2.8.5** APIs:

```kotlin
database.useWriterConnection { connection ->
    connection.immediateTransaction {
        // Every cap/key/date read and both writes stay here.
    }
}
```

The [published Room 2.8.5 sources](https://dl.google.com/dl/android/maven2/androidx/room/room-runtime/2.8.5/room-runtime-2.8.5-sources.jar) were inspected: the common APIs include `useWriterConnection`, `immediateTransaction` and `Migration.migrate(SQLiteConnection)`. Writer connection use also schedules invalidation refresh. Keep DAOs in the same suspending transaction context; do not dispatch child coroutines or call Android-only `withTransaction` from common code.

Completion transaction order:

1. Acquire writer **before** sampling `time.snapshot()` and checking date/cap/balance. A command waiting across midnight must see the new date. Require displayedDate=current localDate and an existing enabled known quest; reject a stale click as `DayChanged` without payment. A retry after a day change refreshes the UI; it cannot silently claim the new date.
2. Load the supplied durable attempt; verify its user/quest/date and `attempt == 1` match the requested operation. Reject fabricated/foreign/old IDs. Do not allocate an attempt in `complete()`.
3. Form `reward:<userId>:<questId>:<yyyy-MM-dd>:1`. Zone is **audit only**, deliberately excluded from uniqueness. Existing matching reward plus matching CLAIMED attempt returns `AlreadyClaimed` without any write. Verify source/amount/user/attempt consistency; an unrelated conflict/corrupt pair is an error, never successful completion.
4. Read the persisted claim count and definition daily limit (1). If exhausted return `DailyLimitReached`. Validate the reward against the versioned quest definition and positive/overflow rules. There is no free-form completion amount and no wallet-balance-based daily limit.
5. Append one ABORT-on-conflict ledger row: UUID id, `type="REWARD"`, positive amount, `sourceType="QUEST"`, `sourceId=attempt.id`, current timestamp, canonical key, questId/localDate/attempt/zoneAtAward. Guardedly update the attempt to CLAIMED with the same timestamp; require exactly one affected row. Any failure throws out of the entire transaction and rolls back both writes.
6. Return `Awarded` only after commit; observed balances/quest rows update from Room. If a unique conflict must be reconciled, allow the failed transaction to roll back first, then look up and verify that exact operation. Do not swallow arbitrary constraint/I/O exceptions as AlreadyClaimed. Cancellation must roll back and propagate.

The writer transaction and database uniqueness are authoritative. A per-screen busy flag is additional UX; a mutex, debounce or disabled button alone does not establish correctness. Test ten sequential calls, ten competing coroutines, and two independently opened database connections to the same file. The full three-quest daily budget is 100 regardless of later purchases, app/container recreation, repeated clock hours, or revisits to the same date.

### Step 6 — atomic purchase and minimal shop reads (S1-04)

Create `C/data/local/dao/ShopDao.kt` for catalog observations/lookups and idempotent seed inserts; `InventoryDao.kt` for owned item/quantity reads, ABORT insert and guarded quantity updates. Create `C/data/local/dao/ShopSnapshotRow.kt`. `ShopDao.observeShopRows(userId: String): Flow<List<ShopSnapshotRow>>` uses one SQL query over enabled catalog items OR owned rows, joining one user's inventory/companion and referenced equipment. Include actual quantity, enabled flag, equipment IDs/names/keys, and balance from a correlated ledger SUM subquery in each row. Map enabled rows to sale items and positive quantities to inventory. This avoids mixing separate balance/ownership emissions around a purchase; do not SUM ledger rows across an inventory fan-out join. If there are no rows, show Empty and obtain its balance through ObserveWalletUseCase; no commands are enabled.

Create `C/domain/usecase/PurchaseItemUseCase.kt` with suspend `operator fun invoke(userId: String, itemId: String, operationId: String): PurchaseResult`, and `C/data/repository/RoomShopRepository.kt`. In **one IMMEDIATE writer transaction**:

1. Validate nonblank UUID operationId and existing user. Form `purchase:<userId>:<operationId>`; if found, verify `sourceId == itemId`, `sourceType == "SHOP_ITEM"`, user and purchase type. Matching committed operation returns `AlreadyPurchased`; replaying the ID for another item returns `InvalidOperation`. Check replay before enabled/funds/ownership so a successful retry is stable after catalog changes.
2. Load the catalog row, require enabled=true, supported known type and price >0, reject overflow/invalid data. Do not accept a price from UI. Read owned quantity; non-consumable ownership returns `AlreadyOwned` even under a different operation ID.
3. Read `WalletDao.balance(userId)` **after** writer acquisition. Require balance >= price; exact balance is allowed. Otherwise return `InsufficientFunds` with no ledger/inventory write.
4. Insert one signed negative transaction: UUID, `type="PURCHASE"`, `amountSigned=-price`, source SHOP_ITEM/itemId, timestamp and canonical key; quest audit columns stay null. Insert quantity 1 or guardedly increment an existing consumable quantity after checking Long overflow. Non-consumable quantity is always 1.
5. Commit both changes or roll both back. An inventory failure/cancellation after debit must leave neither debit nor grant. No code catches an exception inside the transaction and then commits a partial result. Do not auto-equip during purchase.

Generic consumable purchase handling may be tested by enabling a seeded food row **only inside a disposable test fixture**. Production S1 exposes just the two enabled wearables. A deliberate new food operation increments once; replay of the same operation never increments again. No consumption/food animation is part of this sprint.

In `ShopViewModel`, allocate the UUID once when a buy action begins, bind it to that item, and reuse it for retries until a definite outcome; guard the first tap synchronously before launching. Preserve a pending ID/item in the navigation entry's SavedStateHandle for Activity recreation. Never retry an uncertain purchase under a new ID. If the process dies without saved UI state, re-read Room ownership before allowing another S1 non-consumable purchase. Durable money/ownership always comes from Room.

Tests: all seven `PurchaseAtomicityTest` methods in §5. Synchronize concurrent starts with deferred barriers; do not rely on sleep timing. Trigger actual SQLite ABORT on inventory INSERT/UPDATE, remove the trigger, retry with the **same** operation ID, and assert one successful debit/grant. For cancellation, hold the coroutine inside a real writer transaction after a test-written debit and cancel it; production cancellation propagation is also exercised through repository/UI lifecycle cancellation. Never add a production hook just to force a failure.

### Step 7 — equipment, Home projection and original art (S1-05)

Create `C/data/local/dao/CompanionDao.kt`: observe joined equipment names/keys, find state, seed missing state, update outfit/accessory by user/expected slot. Create `SettingsDao.kt` for seed lookup/ABORT insertion only; no settings screen actions. Create `C/domain/usecase/EquipItemUseCase.kt` with suspend `operator fun invoke(userId: String, itemId: String): EquipResult`, and `C/data/repository/RoomCompanionRepository.kt`.

Equip acquires the writer, verifies the item exists, type is OUTFIT/ACCESSORY, and inventory quantity >=1, then updates only its matching companion field and updatedAt. Food/decoration is UnsupportedSlot in S1; unowned items are NotOwned. Re-equipping returns AlreadyEquipped without duplicate state. Changing outfit does not erase the accessory and vice versa. No money transaction, second inventory isEquipped flag or transient animation is created.

Extend `C/data/local/dao/HomeSnapshotRow.kt`, `ProfileDao.observeHome()`, `C/domain/model/HomeSnapshot.kt`, `C/data/repository/RoomProfileRepository.kt`, `C/feature/home/HomeUiState.kt` and `HomeViewModel.kt` with nullable `equippedOutfitId`, `equippedOutfitName`, `equippedOutfitAssetKey`, `equippedAccessoryId`, `equippedAccessoryName`, `equippedAccessoryAssetKey` (String fields). Default new nullable domain/presentation fields to null for simple presentation fixtures. Keep a **single SQL Home read**: profile + one companion + the referenced catalog rows, with the wallet SUM as a correlated subquery. It must observe `wallet_transactions`, `companion_states` and `shop_items` changes. Avoid combining separate mutable copies of balance/equipment or multiplying SUM through joins.

In `C/feature/home/HomeScreen.kt`, feed the observed keys to existing `AsaCharacter(outfitAssetKey=..., accessoryAssetKey=...)`, falling back only when no/unknown key exists. Keep all expression behavior static. Show the equipped name and a Vietnamese character description when equipped; retain `Asa đang mỉm cười nhẹ.` for the default idle character so existing launch tests remain valid.

In `C/art/AssetCatalog.kt`, add `SAKURA_OUTFIT = "outfit.sakura.v1"` and `BOW_ACCESSORY = "accessory.bow.v1"`; recognize them in the existing resolvers while keeping unknown fallback behavior. In `C/art/AsaCharacter.kt`, implement an original visibly different sakura dress layer (e.g. pink dress with simple self-drawn flower trim) and bow layer. Keep the base/face independent and the same Canvas API. Other seeded keys use safe placeholders until S2. Update `docs/ART_LICENSE.md` with these two original keys, source and authorship; no downloaded art or screenshots stand in for rendered output.

Tests must observe an already-subscribed Home flow updating after equip without refresh/navigation/recreation, switch outfits in a fixture where both are owned, then close all DB owners and rebuild against the same file. Verify the selected IDs/keys, quantity, claim, gift count and ledger-derived balance. A ViewModel surviving rotation is additional coverage, not the restart proof.

### Step 8 — Vietnamese UI and manual DI (S1-01–S1-05)

Extend `C/app/AppContainer.kt` and `A/di/AndroidAppContainer.kt` with one shared set of RoomQuestRepository, RoomWalletRepository, RoomShopRepository, RoomCompanionRepository and the four use cases (observe wallet / complete / purchase / equip). Keep one owned database/time environment and manual constructor injection. Retain the existing platform adapters. Update all container construction sites, particularly `AT/fixtures/TestAsaLifeApplication.kt` and `AT/AsaRenderTest.kt`; there is no in-memory business repository in application/integration paths.

Repository constructor contracts: `RoomWalletRepository(database)`, `RoomQuestRepository(database, time)`, `RoomShopRepository(database, time)`, `RoomCompanionRepository(database, time)`; each use case takes its corresponding repository. LocalDayObserver takes TimeEnvironment. QuestsViewModel takes ProfileRepository, QuestRepository, CompleteQuestUseCase, ObserveWalletUseCase, LocalDayObserver and `timeChanges: Flow<Unit>`. ShopViewModel takes ProfileRepository, ShopRepository, PurchaseItemUseCase, EquipItemUseCase and SavedStateHandle. Keep HomeViewModel's ProfileRepository dependency: its expanded Home flow already contains equipment and money. No ViewModel needs a database or Android Context.

Create `C/feature/quest/QuestsUiState.kt`, `QuestsViewModel.kt`; extend `QuestsScreen.kt`. Create `C/feature/shop/ShopUiState.kt`, `ShopViewModel.kt`; extend `ShopScreen.kt`. Use sealed Loading/Empty/Error/Content, immutable StateFlow, lifecycle-aware collection, per-action busy flags and stable result-to-Vietnamese messages. Commands run in viewModelScope; initialize through ProfileRepository before observing the current user's data (safe repeated seed). Expose retry and typed action events, and rethrow cancellation. UI never increments balance, marks a durable claim, grants an item, or equips using remember alone.

Required member/function signatures (API declarations below; supply implementations and constructor dependencies as described above):

```kotlin
// Members of QuestsViewModel:
val state: StateFlow<QuestsUiState>
fun onComplete(questId: String, attemptId: String, displayedDate: LocalDate)
fun onResume()
fun onPause()
fun retry()
// Members of ShopViewModel:
val state: StateFlow<ShopUiState>
fun buy(itemId: String)
fun equip(itemId: String)
fun retry()

@Composable fun QuestsScreen(
    state: QuestsUiState,
    onComplete: (questId: String, attemptId: String, displayedDate: LocalDate) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
)
@Composable fun ShopScreen(
    state: ShopUiState,
    onBuy: (String) -> Unit,
    onEquip: (String) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
)
```

`C/app/AppNavGraph.kt` constructs navigation-entry-scoped ViewModels using existing `viewModel(viewModelStoreOwner=entry)` factories; Shop also receives entry.savedStateHandle. Keep tab restoration and the consumed inset fix. `Routes.kt` needs no new destination; Shop includes an inline owned-items section. Preserve Settings/Alarms/Chat placeholders and disabled chat action.

Quests Content shows local date and zone, derived balance, daily earned/maximum 100 and the three rows with title, reward, completion status/limit and >=48dp completion buttons. Sum DailyQuest.earnedAmount for the displayed day's earnings; exclude gifts and purchases. A complete call always uses the displayed persisted attempt/date. Completed rows disable the action but show both completion and cap facts. DayChanged shows the message then refreshes; it never automatically retries the user's action against a new date.

Shop Content shows derived balance and simple cards for the two enabled catalog items, price, owned/busy/insufficient state; a **Kho đồ** section contains owned wearables with **Trang bị / Đang trang bị**. Buy disables for owned/non-consumable or insufficient balance; communicate the reason in adjacent text. Equip disables for the selected item or during its action. Observe fresh ownership/balance after commit, including after returning from another tab. An empty inventory displays explanatory copy. Loading/empty/error screens allow retry where meaningful and must not silently enable commands without data.

Use Material colors, readable dark mode, wrapping/scrolled lists at large font, distinct stable test tags (`quest_<id>`, `complete_<id>`, `buy_<id>`, `equip_<id>`, `asa_character`, `coin_balance`). Use Vietnamese accessible action labels that include the quest/item name when buttons otherwise repeat. Technical IDs/asset keys belong in data/test tags, not visible text or spoken descriptions. The character is one meaningful image; decorative layers/icons do not duplicate spoken labels.

Update `shared/src/commonMain/composeResources/values/strings.xml` with the following exact default text; use formatted Compose resources and proper diacritics. Keep existing Home/navigation/errors/resources and replace only obsolete Quests/Shop placeholder copy. Seed titles/names in Step 3 are persisted Vietnamese content, not Android resource IDs.

| Resource key | Vietnamese text |
| --- | --- |
| `quests_today` / `quests_local_day` | `Nhiệm vụ hôm nay` / `Ngày %1$s · %2$s` |
| `quest_wake_title` / `quest_start_day_title` / `quest_personal_goal_title` | `Thức dậy` / `Bắt đầu ngày làm việc hoặc học tập` / `Hoàn thành mục tiêu cá nhân` |
| `quest_self_report` / `quest_self_report_explanation` | `Tự xác nhận` / `Bạn tự xác nhận việc hoàn thành; ứng dụng không kiểm chứng hoạt động của bạn.` |
| `quest_not_started` / `quest_completed_today` / `quest_limit_reached` | `Chưa làm` / `Đã hoàn thành hôm nay` / `Đạt giới hạn` |
| `quest_complete` / `quest_complete_description` | `Hoàn thành` / `Hoàn thành nhiệm vụ %1$s` |
| `quest_reward` / `quest_daily_earnings` | `Thưởng %1$s xu` / `Hôm nay đã nhận %1$s/%2$s xu` |
| `quest_awarded` / `quest_already_claimed` | `Bạn nhận được %1$s xu.` / `Bạn đã nhận thưởng nhiệm vụ này hôm nay.` |
| `quest_day_changed` | `Ngày đã thay đổi. Danh sách nhiệm vụ đã được làm mới.` |
| `quests_empty` / `quests_error` | `Chưa có nhiệm vụ khả dụng.` / `Không thể tải nhiệm vụ. Vui lòng thử lại.` |
| `action_processing` / `action_error` | `Đang xử lý…` / `Chưa thể hoàn tất thao tác. Vui lòng thử lại.` |
| `shop_price` / `shop_buy` / `shop_buy_description` | `%1$s xu` / `Mua` / `Mua %1$s với giá %2$s xu` |
| `shop_owned` / `shop_insufficient` | `Đã sở hữu` / `Chưa đủ xu` |
| `shop_insufficient_detail` | `Cần %1$s xu; bạn đang có %2$s xu.` |
| `shop_purchased` / `shop_invalid_item` / `shop_invalid_operation` | `Đã mua %1$s.` / `Vật phẩm này hiện không khả dụng.` / `Không thể xác nhận giao dịch. Vui lòng tải lại cửa hàng.` |
| `shop_empty` / `shop_error` | `Chưa có vật phẩm đang bán.` / `Không thể tải cửa hàng. Vui lòng thử lại.` |
| `inventory_title` / `inventory_empty` | `Kho đồ` / `Bạn chưa sở hữu vật phẩm nào. Hãy hoàn thành nhiệm vụ để nhận xu.` |
| `item_equip` / `item_equipped` / `item_equip_description` | `Trang bị` / `Đang trang bị` / `Trang bị %1$s cho Asa` |
| `item_not_owned` / `item_unsupported_slot` | `Bạn chưa sở hữu vật phẩm này.` / `Chưa thể trang bị loại vật phẩm này.` |
| `item_equipped_message` / `home_outfit` / `home_accessory` | `Asa đã trang bị %1$s.` / `Trang phục: %1$s` / `Phụ kiện: %1$s` |
| `asa_equipped_description` | `Asa đang mặc %1$s.` |
| `asa_accessory_description` / `asa_outfit_accessory_description` | `Asa đang đeo %1$s.` / `Asa đang mặc %1$s và đeo %2$s.` |

Unknown/invalid quest or attempt maps to `action_error` plus refresh, never raw exception text. Reuse `loading_data`, `retry`, `coin_balance`, `back` and existing tab strings. Do not add any English user-facing error or permission request.

### Step 9 — host integration, rendered screenshots, and verification (S1-06)

1. Extend `HT/data/local/FileDatabaseFixture.kt` with a mutable injected zone/clock, ability to reopen the same path through distinct DB instances, and cancellation/close ownership. Keep real BundledSQLiteDriver file I/O. Add `CT/fixtures/TestTimeEnvironment.kt` for pure tests only. Do not change JVM default TZ in tests; the runner owns it.
2. Extend `AT/fixtures/TestAsaLifeApplication.kt` so its temporary directory/path and controlled clock/zone can be reused by a **new** AndroidAppContainer after close. Today `createContainer()` always creates a new directory, which would silently defeat reopen testing. Cleanup deletes the directory only at final teardown. Stop/close the old Activity and its ViewModels/collectors **before** closing DB; launch a new Activity with the fresh container/same path. `scenario.recreate()` alone is insufficient: Application/container survives it.
3. Keep all real Room UI tests at SDK 36 with the same application, qualifiers/graphics configuration and compatible Robolectric sandbox to avoid loading the same JNI library in incompatible classloaders. Reuse the existing Linux extraction properties in both modules. UI test waits must advance/idle the Robolectric main looper as existing tests do, then wait for semantic state with a bounded timeout; arbitrary sleeps are not completion evidence.
4. Add the §5 named test inventory. Keep existing Gate 0 method names and every relevant assertion. Adapt NavigationTest's Quests/Shop expectations to real content and per-row disabled states; Chat's placeholder checks remain. Adapt the schema-v1 fixture as Step 2 specifies. The parser must require the old and new class-qualified test identities, not silently drop original regressions.
5. Add `AT/CoreLoopComposeTest.kt` with both full flows below. All initial product actions use Compose buttons against real Room repositories, not direct balance/ownership setup. Direct DB reads only verify persisted outcomes. Assert intermediate states, IDs/counts and the final reopened UI. After reopening, assert completed/owned buttons stay disabled, then deliberately replay captured original commands through the real use cases to simulate delivery retries; this replay check is separate from the button-driven flow and must not seed or repair state.

   - **Bow flow:** fresh gift=50; complete wake (+30) → 80; buy bow (-80) → 0; equip bow → character accessory/name changes; Activity recreation retains it; fully close owners/DB and launch a fresh container/Activity against the same file → 0 balance, quantity 1, same gift/reward/purchase IDs, same selected bow. Repeated wake attempt does not pay again.
   - **Outfit flow:** fresh 50; wake → 80; start_day → 100; personal_goal → 150; daily earned=100 and all rows completed/capped; buy sakura (-150) → 0; equip → visible sakura description and renderer key; close/reopen as above → sakura still equipped, inventory quantity 1 and exactly five ledger rows (gift, three rewards, one purchase). Retry the original attempts/operation and assert unchanged ledger/balance.

6. Add `AT/Sprint1RenderTest.kt` and six genuinely rendered goldens under `androidApp/src/test/screenshots/`: `quests_light.png`, `quests_dark.png`, `shop_light.png`, `shop_dark_large_font.png`, `home_outfit_light.png`, `home_outfit_dark.png`. Use SDK 36, native graphics, `vi-VN`, fixed date `2026-11-03`, injected zone UTC, existing `w411dp-h1200dp-xxhdpi` dimensions, fontScale 1 except shop dark at 1.5. Freeze all animations (S1 has none). Quests depicts one completed/capped quest plus available rows; Shop depicts a coherent owned/equipped bow with 0 balance and disabled sakura; Home depicts sakura with 0 balance. Render real composables with deterministic immutable presentation data; these screenshot fixtures need no second DB or fake business implementation.
7. Preserve `RenderHostApplication`'s no-SQLite screenshot strategy, updating constructor dependencies through presentation-only stubs where needed. Keep those stubs confined to render tests; integration tests must use real repositories. Reuse stateless QuestsScreen/ShopScreen and HomeScreen/AsaTheme for screenshots; no need to drive real purchase code in a different native-render sandbox. Keep the existing four Gate 0 goldens; refresh the two Home goldens only if intentional visible layout changes require it, and inspect actual/diff images. Expression goldens should remain unchanged.
8. Record only with the explicit command below, inspect produced PNGs with an image viewer, then run normal verification with recording disabled. Missing goldens must fail. Add assertions for visible Vietnamese status text, equipped name/character description, and >=48dp interactive bounds; inspect real images for clipping/contrast. Do not fabricate app screenshots using external drawings or AI.

   ```bash
   ./gradlew --no-daemon :androidApp:testDebugUnitTest \
     --tests 'io.github.tavantuan24.asalife.Sprint1RenderTest' \
     -PtestTz=UTC -Proborazzi.test.record=true --rerun-tasks
   ```

9. In `scripts/verify.sh`, extend the required test inventory to §5 and parse `(classname,name)` pairs so duplicate method names in different classes cannot satisfy missing coverage. Require retained common test classes and all new common classes, no failures/errors/skips, nonzero counts and inventory completeness. Counts are read from fresh XML, never printed from constants as proof. Planned minimum is **64 shared + 19 app per zone**; update the inventory and explain any intentional parameterization/count difference, never lower it to hide missing tests.
10. Preserve the first command and all three forced runs exactly as §6. Avoid global test filtering in verification. Check `bash -n scripts/verify.sh`, `git diff --check`, dry-run task graph, schemas and rendered output; run the full script to zero exit status. Update README with v2/migration, three-quest budget, enabled catalog, core-loop steps, host evidence/counts, screenshot commands/paths, Sprint 0/1 checklist, and pending device tests. Do not mark S2 functionality complete.

## 4. Database invariants and boundary examples

- Gift/reward/purchase ledger rows are append-only and have globally unique non-null canonical keys. No REPLACE/UPDATE of transactions, balance column, integer truncation, floating-point coins, or optimistic balance-as-truth.
- Every monetary mutation holds the SQLite writer before reading eligibility/funds and commits all associated progress/inventory writes atomically. Independent connections share the database constraint/locking rules. Cancellation or real SQLite ABORT must leave no partial success.
- Day and zone come from one injected snapshot per operation **inside the writer transaction**. The UI's displayed day is validation input, not an authority for payment. Queries and reward keys use ISO dates, never UTC truncation or formatted locale dates. Zone strings are audit/presentation only.
- Asia/Saigon local midnight `2026-11-04T00:00:00` is `2026-11-03T17:00:00Z`; check just before/at that instant. A 23-hour/25-hour Los Angeles day still has exactly one wake/start_day/personal_goal claim per local date.
- For Los Angeles spring DST, `2026-03-08T09:59:59Z` → 01:59:59, then `10:00:00Z` → 03:00:00: same March 8 claims. Fall `2026-11-01T08:30:00Z` and `09:30:00Z` both map to 01:30: same November 1 claims. Test midnight-to-midnight durations of 23/25 hours with calendar calculations.
- At `2026-11-03T18:00:00Z`, UTC/Los Angeles are November 3 while Saigon is November 4. New date gets its own cap; moving back to a claimed November 3 or November 4 cannot pay again. Clock rollback behaves identically; this is offline daily bookkeeping, not anti-cheat verification.
- Home 50→80→0 for bow and 50→80→100→150→0 for sakura must be explained by the actual ledger. Successful equip changes no money and persists the canonical selection. Reopening a file with fresh owners is the required persistence proof.

## 5. Exact automated test inventory

Preserve the existing **25 shared + 11 app** methods identified by `scripts/verify.sh`. Add the methods below as ordinary tests (table-driven cases inside a method are fine). Each row specifies the exact file/class and method names. Do not implement fake repositories to establish economy, migration or persistence correctness; fakes are limited to presentation/error tests and deterministic render inputs.

### New shared common tests — 12 methods

| Exact path / class | Methods and assertions |
| --- | --- |
| `CT/domain/usecase/DailyQuestPolicyTest.kt` | `seededQuests_havePrdRewardsAndOneClaimPerDay`: exact three IDs/rewards/limits, daily 100, gift excluded; all-five future 240 is documentation only. `singleClaim_projectsAvailableCompletedAndDailyLimit`: available versus completed+cap facts, correct disabled eligibility. `rewardKey_includesUserQuestDateAttemptButNotZone`: canonical distinct identity dimensions, same date across zones same key. `nextMidnight_usesCalendarAcrossDstAndSaigon`: 23/25-hour LA days and Saigon boundary. `calendarBoundaries_handleMonthYearAndLeapDay`: local month/year/2024 leap transition cases. **5** |
| `CT/feature/quest/QuestsViewModelTest.kt` | `loadingEmptyAndRetry_followRepositoryAndCancelSafely`: loading/empty/error/retry, no raw error/cancellation message. `tenTaps_reuseDisplayedAttemptAndRefreshFromRoom`: synchronous busy guard, same command identity, durable content only from observations. `dayAndZoneChanges_refreshWhileVisibleAndOnResume`: injected refresh/midnight/resume switches observed date, old flow cannot overwrite it, pause cancels timer. Use `runCurrent`/bounded virtual advance rather than advanceUntilIdle on an infinite midnight loop. **3** |
| `CT/feature/shop/ShopViewModelTest.kt` | `busyAndRetry_reusePurchaseOperationAndShowTypedFailures`: one pending item/UUID through retry/recreation state, Vietnamese result mapping, cancellation. `ownershipAndFunds_disableBuyAndEnableEquipFromObservedState`: no optimistic coins/ownership, correct owned/funds/equipped interlocks and empty state. **2** |
| Existing `CT/feature/home/HomeViewModelTest.kt` | Add `equipmentEmission_updatesOutfitWithoutReinitializing`: a new equipment snapshot changes Content immediately with unchanged balance, and no extra initialize/gift call. **1** |
| Existing `CT/art/AssetCatalogTest.kt` | Add `wearableKeys_resolveWithoutChangingUnknownFallbacks`: real sakura/bow resolve; null/unknown/default behavior and independent expression remain. **1** |

### New shared Android host tests — 27 methods

All tests use temporary file-backed Room/bundled SQLite, SDK 36, and deterministic injected time. Include rollback/concurrency checks on the **complete final ledger and inventory**, not only a returned result.

| Exact path / class | Methods and assertions |
| --- | --- |
| `HT/data/local/Migration1To2Test.kt` | `migrateV1_preservesProfileGiftAndBalanceAndAddsV2Tables`: real exported-v1 fixture, unchanged custom profile/gift IDs/key/time/history, v2 user_version and seeded tables. `migratedAndFreshV2_haveSameSchemaAndForeignKeys`: Room validation, exact columns/indexes/FKs, both JSONs retained and no balance column. `migrationFailure_keepsV1DataAndRetrySucceeds`: injected failing test migration rolls back DDL/version; production retry preserves original data. **3** |
| `HT/data/local/CoreSeedTest.kt` | `v2Seed_repeatedAndConcurrent_keepsCatalogCompanionAndGiftOnce`: ten sequential/concurrent initializations, exact 3 quests/10 items/2 enabled, one settings/companion/gift. `v2Seed_doesNotResetOwnedEquippedOrClaimedState`: alter settings/name, earn/buy/equip, repeat initialize/reopen and compare persisted values. `v2Seed_failureRollsBackOnlyNewDataAndRetries`: abort new companion/catalog insert on migrated file, no partial v2 seed, old v1 data intact, retry seeds once. **3** |
| `HT/data/repository/WalletLedgerTest.kt` | `balanceAndHistory_areCommittedSumIncludingEmptyLedger`: zero for no entries, signed Long history/reasons/times, no cached mutable balance. `balanceFlow_emitsCommittedRewardsAndDebitsAndSurvivesReopen`: real claim/debit/equip observation, rolled-back debit never becomes a persisted balance, fresh repository computes same sum. **2** |
| `HT/data/repository/RewardIdempotencyTest.kt` | `tenSequentialAndConcurrentCalls_payOneRewardPerQuestAndDate`: each scenario has exactly one +30 row/key and one CLAIMED attempt, balance 80. `differentConnections_racingSameClaim_payOnce`: independent Room instances/same file, at most one Awarded and one reward. `allThreeQuests_stopAtHundredDailyAndGiftIsSeparate`: 30/20/50, daily earnings 100, total 150; spend and repeat cannot refill claims. `rewardInsertOrProgressFailure_rollsBackAndRetryPaysOnce`: real abort triggers on each write phase; no partial claim/reward; same attempt retry succeeds once. `invalidOrDisabledQuestAndStaleAttempt_awardNothing`: wrong user/quest/date/ID, disabled definition, corrupted reward amount, nonpositive and overflow credit all leave complete ledger unchanged; stale-date result DayChanged. **5** |
| `HT/data/repository/DailyQuestBoundaryTest.kt` | `midnightInEachZone_oldAttemptIsRejectedNewDateCanClaim`: just-before/exact midnight in all three zones, preserved old claims and fresh row. `dstSpringAndFall_doNotResetWithinSameLocalDate`: explicit instants in §4, one reward across gaps/repeated hour; next midnight resets once. `zoneRevisitAndClockRollback_doNotPayClaimedDateAgain`: move between two dates with dynamic zone/clock, canonical key reuse after reopen. `waitingWriterAcrossMidnight_usesSnapshotAfterLock`: hold another writer, begin completion, advance clock past midnight, release writer; DayChanged and no old/new credit. **4** |
| `HT/data/repository/PurchaseAtomicityTest.kt` | `exactBalance_commitsOneDebitAndOneOwnedItem`: 80 buys bow leaving zero, proper source/key. `insufficientFunds_unknownDisabledAndInvalidPrice_leaveStateUnchanged`: 79/unknown/disabled/zero/negative price and quantity overflow cases, no debit/grant; fixture changes remain test-only. `sameOperationRetryAfterReopen_isIdempotentAndBoundToItem`: same ID returns existing purchase after reopen; mismatched item invalid, no second grant. `sameItemDifferentOperations_andTenConcurrentTaps_grantNonConsumableOnce`: one debit, one row quantity 1 across repeated/new UUIDs. `differentItemsCompeteAcrossConnections_neverOverspend`: two connections, funds enough for either but not both, exactly one successful purchase and nonnegative sum. `inventoryInsertOrUpdateFailure_andCancellation_rollBackDebit`: abort real insert/update and cancel a real money transaction, verify full rollback then same-operation retry. `consumableOperations_replayOnceAndExplicitNewOperationIncrements`: test-enabled food row, same ID quantity 1, different deliberate operation quantity 2, correct two debits; no consumption UI. **7** |
| `HT/data/repository/EquipmentPersistenceTest.kt` | `equipUnownedWrongSlotAndConsumable_rejectedWithoutStateChange`: typed errors, no money/selection changes. `equipAndSwitchOutfit_updatesHomeFlowAndSurvivesFileReopen`: real Home collector changes immediately, accessory retained, fresh DB/repositories same selection/quantity/balance. `completePurchaseEquip_closeReopen_keepsEverythingAndRejectsRewardReplay`: full three-quest/sakura loop, exact history, fresh owners, repeated old claim/purchase do not mutate it. **3** |

### New Android app host tests — 8 methods

| Exact path / class | Methods and assertions |
| --- | --- |
| `AT/CoreLoopComposeTest.kt` | `questToBow_purchaseEquipThenNewContainerRetainsState`: real button flow 50→80→0, bow selection, Activity recreation and full DB/container reopen, IDs/counts preserved, repeated claim no reward. `threeQuestsToOutfit_reopenKeepsSpriteAndZeroBalance`: real three claims to 150, buy/equip sakura to 0, real renderer selected, all five ledger rows and equipment after fresh app state, replay unchanged. **2** |
| `AT/QuestShopUiTest.kt` | `commands_showVietnameseBusyInsufficientAndOwnedStates`: stateless/presentation-driven loading/empty/error/retry/busy/funds/owned/equipped semantics, disabled actions, meaningful labels and >=48dp bounds. `dayChangesWhileVisible_refreshQuestRowsWithoutRestart`: real Room/control time, visible Quests crosses midnight or receives zone/time refresh; old completion labels clear only for new date and old stale event pays nothing; return to claimed date restores capped state. **2** |
| Existing `AT/NavigationTest.kt` | Add `detailTopBar_consumesSystemInsetsOnce`: controlled 24dp top inset, nested Alarms/Settings bars consume once; Back and existing Home remain correct. **1** |
| `AT/Sprint1RenderTest.kt` | `quests_lightAndDark_matchGoldens`; `shop_lightAndDarkLargeFont_matchGoldens`; `homeWithOutfit_lightAndDark_matchGoldens`: six actual PNG comparisons, visible text/equipment and bounds; no record mode in verification. **3** |

Planned inventory: **64 shared = 27 common + 37 host; 19 app; 83 total per zone; 249 executions across the three forced zones**, in addition to the initial build's tests. This is a plan count, not an execution result. If methods are split or runner parameterization changes counts, preserve these assertions, update the inventory/parser, and report measured XML counts. Keep the two shared and one app timezone contract methods proving actual process properties/production provider behavior.

## 6. Gate 1 and exact evidence collection

Gate 1 is **host-verified** only after all of the following hold: required verifier exits 0; root build includes lint; debug APK exists; exported v1/v2 and tested migration preserve existing data; all named old/new methods execute without failure/error/skip in each zone; real core-loop UI tests and genuine screenshot comparisons pass. Hardware installation/process-death acceptance is separately pending.

Run exactly this required Gradle sequence from executable `scripts/verify.sh`:

```bash
./gradlew --no-daemon build :androidApp:assembleDebug
for TZ in UTC Asia/Saigon America/Los_Angeles; do
  ./gradlew --no-daemon :shared:testAndroidHostTest :androidApp:testDebugUnitTest \
    "-PtestTz=$TZ" --rerun-tasks
done
```

Preserve root all-Test `user.timezone`/expectedTestTz/task inputs (default UTC), commonTest inheritance, lint abort-on-error and Linux native exclusions. No `-x`, ignored failures, baselines for app lint errors, `--continue` masking script failure, cached-zone reuse, recording mode, emulator tasks or iOS builds.

| Backlog / gate step | Required evidence |
| --- | --- |
| S1-01 — correct local quest state | DailyQuestPolicyTest, DailyQuestBoundaryTest, real visible-rollover QuestShopUiTest and Quests goldens; three seeded definitions and persistent attempts. |
| S1-02 — coins from transactions | WalletLedgerTest, retained homeBalance test and each UI intermediate balance; schema checks prohibit balance columns. |
| S1-03 — reward once / daily cap | RewardIdempotencyTest sequential/concurrent/two-connection/rollback cases; 100 daily budget, no spending reset; stale-date/DST/zone revisit tests. |
| S1-04 — atomic buy | PurchaseAtomicityTest exact/insufficient/replay/ownership/competition/rollback; CoreLoopComposeTest observes one matching debit/grant. |
| S1-05 — equip and restart | EquipmentPersistenceTest live Home flow and file reopen; both full CoreLoopComposeTest methods; Home-with-outfit rendered PNGs establish actual visible layer. |
| S1-06 — reliable evidence | Complete §5 inventory in all three forced TZ runs; v1→v2 migration tests; fresh archived XML and real screenshot verification; actual counts from XML. |
| Gate 1: complete quest → coins | CoreLoopComposeTest checks 50→80 and 50→80→100→150 through UI and persistent rows. |
| Gate 1: buy → equip → reopen | Bow flow checks 80→0/accessory; outfit flow checks 150→0/sakura; both destroy old owners and reuse the same file with a new container/Activity, then verify ledger/selection. |
| Gate 0 retained / P2 corrections | Existing 36 methods adapted without losing assertions, historical v1 fixture, current v2 structure, original goldens, Navigation inset regression, stale archive sentinel check and unchanged workflow path with always-uploaded render/report paths. |

Evidence locations:

- Current XML/HTML: `shared/build/test-results/testAndroidHostTest/`, `shared/build/reports/tests/testAndroidHostTest/`, `androidApp/build/test-results/testDebugUnitTest/`, `androidApp/build/reports/tests/testDebugUnitTest/`.
- Fresh per-zone archives: `build/verification/UTC/`, `build/verification/Asia_Saigon/`, `build/verification/America_Los_Angeles/` with shared-junit/androidApp-junit, HTML and Roborazzi outputs. Delete the current zone's old archive before copying.
- Lint: `androidApp/build/reports/lint-results*.html`/XML plus `build/verification/build/lint/`; debug APK: `androidApp/build/outputs/apk/debug/androidApp-debug.apk`.
- Reference images: `androidApp/src/test/screenshots/`; actual/diff/report artifacts: `androidApp/build/outputs/roborazzi/`, `androidApp/build/test-results/roborazzi/`. Upload these with test reports under the existing workflow's `if: always()` step.

The implementation final answer must include local commit ID, changed files, **measured** counts per zone, the named Gate 1 tests for each step, image/report/APK paths, and the real verifier summary in this format (placeholders below are not results):

```text
BUILD + LINT + ASSEMBLE DEBUG: PASS
TZ UTC: shared=<actual>, androidApp=<actual>, failures=0, errors=0, skipped=0
TZ Asia/Saigon: shared=<actual>, androidApp=<actual>, failures=0, errors=0, skipped=0
TZ America/Los_Angeles: shared=<actual>, androidApp=<actual>, failures=0, errors=0, skipped=0
VERIFY: PASS
```

If verification fails, fix within scope and rerun; do not substitute the planned counts/example summary. Only commit implementation after Gate 1 host criteria pass and staged diff/secret/output checks are clean. Use a clear local implementation commit such as `feat: Sprint 1 persistent core loop`; no push, GitHub repository/release creation, or publishing. The separate planning commit is `docs: Sprint 1 plan` and establishes documentation completion only.

## 7. Remaining manual checks and sprint pitfalls

With no emulator/device, leave these **pending**: actual APK installation/launcher entry, offline interaction on API 26/33/36/37 as available, rapid physical taps, real OS process kill/relaunch and force-stop differences, device timezone/time-setting changes, system bars/rotation/gesture Back, TalkBack traversal, touch comfort, dark/large-font rendering on hardware. Host file reopen and Activity recreation cover their stated boundaries only. No Apple target is compiled or run; IDE sync is not claimed without actually opening the IDE. Later alarm/overlay/TTS/remote-chat acceptance belongs to later sprints.

- **AGP 9/KMP:** shared keeps `com.android.kotlin.multiplatform.library` and `kotlin { android { ... } }`; app uses built-in Kotlin, no kotlin-android plugin. Host source set is `androidHostTest`, task `testAndroidHostTest`; retain sourceSetTreeName=test and resources inclusion. SDK 37 is compile-only requirement; do not raise targetSdk 36 to match it.
- **Room 2, not Room 3:** [current generic Room KMP guidance](https://developer.android.com/kotlin/multiplatform/room) now shows Room3 packages. Keep pinned `androidx.room` 2.8.5 and its published signatures. Generate constructors/schema once per platform via existing KSP configurations, never common-metadata plus platform duplicates.
- **Migration versus seeds:** generated v2 DDL, explicit non-destructive 1→2 migration, byte-for-byte v1 schema retention. Seed only after migration, atomically; catalog/profile seed must never reset owned/equipped/claimed data or reissue gifts. A failed migration must leave a recoverable database and original data.
- **SQLite on Linux:** retain extracted Linux JNI from the JVM artifact, not Android ABI libraries or duplicate JVM classes. Uniform Robolectric DB sandboxes prevent native-loader conflicts; stateless native screenshot fixtures do not open SQLite.
- **Transaction timing:** writer first, then time/funds/caps reads. Never split debit/grant or reward/claim across calls/transactions. Never launch concurrent children within a Room connection. Let failure/cancellation escape the transaction before mapping an error.
- **Calendar versus elapsed time:** datetime 0.8 uses stdlib Clock/Instant. No fixed 24-hour reset, UTC date, cached launch timezone, zone in the reward key, or clearing history on a new day. Test process TZ remains independent of injected product TZ; accept Asia/Saigon alias equivalence in production-provider tests.
- **UI state versus durability:** saved tab state/StateFlow/Activity recreation do not establish file persistence. The restart test must replace DB/repositories/container/Activity. Re-read committed state rather than optimistically paying/granting/equipping.
- **Compose/resource fidelity:** CMP 1.12.2 maps to Android Compose test 1.12.1; keep Material3 pairing. Use Compose resource defaults in Vietnamese, distinct descriptions for repeated actions, and consume scaffold padding before nested bars. Screenshot verification never records automatically.
- **Scope/security:** the dynamic time refresh needs no new permission or service. No Accessibility, chat key input or network dependency, generated signing key, reading credential stores or other workspace projects, or push. Preserve iOS registration and typed unsupported capabilities without claiming an iOS build.

The planner completes only this document, the necessary scope reconciliation in `ASALIFE_PLAN.md`, documentation checks and the requested local documentation commit. Sprint 1 build/test/Gate 1 results remain unexecuted until the implementation model follows this plan.

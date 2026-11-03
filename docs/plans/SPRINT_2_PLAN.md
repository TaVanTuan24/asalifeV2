# Sprint 2 implementation plan — Asa, shop and inventory

Planning date: 2026-11-03. Handoff to a separate coding model. Implement **S2-01–S2-04, including P1 food consumption, and the five specified Gate 1 P2 corrections**. This document reports repository inspection and implementation instructions; it does not report a Sprint 2 build, new screenshots, or a passed Gate 2.

## 1. Starting point and scope

Work in `/workspace/asalife`, branch `main`. Inspected HEAD: `105c620babcb03248cb749b99b9982c31aa27093`, `fix: restore shop purchases and roll back cancelled debits`, following Sprint 1 implementation `b755d0c`, Sprint 1 plan `7abe16b`, and Sprint 0 implementation `1be221c`. The working tree was clean. Read the current instructions, `ASALIFE_PLAN.md`, all three specification documents in `docs/`, and this plan before implementation. The user's current Sprint 2 scope overrides the older coding prompt and earlier plans.

| Existing area | Inspected behavior to preserve or extend |
| --- | --- |
| Tooling | Working two-module configuration, AGP 9 Android KMP `kotlin { android { } }`, Kotlin built into the app plugin, two registered ARM iOS targets, disabled Apple build actions on Linux, JDK 21, extracted Linux SQLite JNI, root lint dependency, and all-Test TZ properties. |
| Database | `AsaLifeDatabase` is v2, eight game tables; exported `1.json` and `2.json` exist. Equipment already includes a nullable decoration slot. Food quantities and idempotent purchases already work at repository level. No consumption receipts or use action exist. |
| Catalog | `ShopSeeds.all` already has the exact ten intended IDs/prices/keys. Only bow and sakura are enabled. `SeedData.seedShop()` currently checks enabled equality and would reject an old installation if only seed constants were changed. |
| Presentation | Shop has two sale rows and inline inventory without item images. Home hardcodes IDLE. Five static character drawings, sakura and bow layers exist. Inventory has no route. Quests already have a clock-driven midnight observer, but stale-action recovery and its tests need correction. |
| Evidence | Existing **archived**, inspected JUnit XML contains 65 shared + 19 app tests, zero failure/error/skip in each of UTC, Asia/Saigon, America/Los_Angeles. This is historical evidence, not a new planner run. README/verifier minima still say 64 shared; do not mistake that minimum for the actual baseline. |

The master-plan refinement accompanying this document makes two necessary changes:

1. Defer the earlier proposed S2 `focus` timer and `daily_review` expansion to a separately authorized quest increment. Neither belongs to S2-01–S2-04. Keep exactly three quests and their 100 xu daily reward budget, plus the once-only 50 gift; no timer, onboarding or new reward path. The future five-quest configuration remains 240/day when implemented.
2. Add schema **v3 in Sprint 2** for durable food-consumption operation receipts. A conditional decrement alone cannot distinguish a retry after a committed-but-unacknowledged use from a new use. Consequently future alarm/overlay/chat schemas become v4/v5/v6 respectively. Catalog enablement itself is an idempotent data update, not the reason for this schema bump. Never renumber released v1/v2.

Keep Chat/Alarms/Settings placeholders and all four typed unsupported platform adapters. Character bubbles are local scripted reactions, not an implementation of CompanionChatGateway. No alarms, overlay/floating Asa, TTS, API settings, network client, service, permission, backend, extra Gradle module, or iOS build is authorized. Equipment, inventory, receipts, claims and money stay in Room; only transient character poses/bubbles may live in memory.

Exact path abbreviations used below:

```text
C/  = shared/src/commonMain/kotlin/io/github/tavantuan24/asalife/
AM/ = shared/src/androidMain/kotlin/io/github/tavantuan24/asalife/
CT/ = shared/src/commonTest/kotlin/io/github/tavantuan24/asalife/
HT/ = shared/src/androidHostTest/kotlin/io/github/tavantuan24/asalife/
A/  = androidApp/src/main/kotlin/io/github/tavantuan24/asalife/
AT/ = androidApp/src/test/kotlin/io/github/tavantuan24/asalife/
R   = shared/src/commonMain/composeResources/values/strings.xml
S   = shared/schemas/io.github.tavantuan24.asalife.data.local.AsaLifeDatabase/
```

## 2. Dependency and Gradle decisions

**No new artifact or version change is needed.** Reuse the following exact existing pins in `gradle/libs.versions.toml`. Canvas drawing, frame-clock animation, Room, navigation and the complete host rendering stack are already available. Do not add Lottie, Coil, sprite libraries, a DI framework, DataStore, Room KTX, a new JVM target, Compose BOM, or another screenshot runner.

| Version key | Pin | Existing plugin IDs / Maven coordinates |
| --- | --- | --- |
| `kotlin` | `2.4.21` | `org.jetbrains.kotlin.multiplatform`, `org.jetbrains.kotlin.plugin.compose`, `org.jetbrains.kotlin.plugin.serialization`; `org.jetbrains.kotlin:kotlin-test`, `kotlin-test-junit` |
| `compose` | `1.12.2` | Plugin `org.jetbrains.compose`; `org.jetbrains.compose.runtime:runtime`, `runtime-saveable`; `org.jetbrains.compose.foundation:foundation`, `foundation-layout`; `org.jetbrains.compose.ui:ui`, `ui-tooling-preview`; `org.jetbrains.compose.components:components-resources` |
| `agp` / `ksp` | `9.3.1` / `2.3.13` | `com.android.application`, `com.android.kotlin.multiplatform.library`; `com.google.devtools.ksp` |
| `room` | `2.8.5` | Plugin `androidx.room`; `androidx.room:room-runtime`, `room-compiler`; existing reserved `room-testing` alias need not be used |
| `sqlite` | `2.6.2` | `androidx.sqlite:sqlite-bundled`; extraction only `androidx.sqlite:sqlite-bundled-jvm:2.6.2@jar` |
| `navigation` | `2.10.0` | `org.jetbrains.androidx.navigation:navigation-compose` |
| `lifecycle` | `2.11.0` | `org.jetbrains.androidx.lifecycle:lifecycle-viewmodel`, `lifecycle-viewmodel-compose`, `lifecycle-runtime-compose` |
| `material3` | `1.12.0-alpha03` | `org.jetbrains.compose.material3:material3`, existing explicit alpha pairing |
| `coroutines` | `1.11.0` | `org.jetbrains.kotlinx:kotlinx-coroutines-core`, `kotlinx-coroutines-android`, `kotlinx-coroutines-test` |
| `serialization` / `datetime` | `1.12.0` / `0.8.0` | `org.jetbrains.kotlinx:kotlinx-serialization-json` and core; `org.jetbrains.kotlinx:kotlinx-datetime` |
| `ktor` | `3.6.1` | Reserved `io.ktor:ktor-client-core`, `ktor-client-content-negotiation`, `ktor-serialization-kotlinx-json`, `ktor-client-okhttp`, `ktor-client-darwin`, `ktor-client-mock`; keep off active classpaths |
| `activity` / `core` | `1.13.0` / `1.18.0` | `androidx.activity:activity-compose`, `androidx.core:core-ktx` |
| `junit` / `androidxTestCore` | `4.13.2` / `1.7.0` | `junit:junit`, `androidx.test:core` |
| `robolectric` / `roborazzi` | `4.17` / `1.77.0` | `org.robolectric:robolectric`; plugin `io.github.takahirom.roborazzi`, libraries `io.github.takahirom.roborazzi:roborazzi`, `roborazzi-compose` |
| `androidCompose` | `1.12.1` | `androidx.compose.ui:ui-test-junit4-android`, `ui-test-manifest`; distinguish Android tests from CMP 1.12.2 |

Wrapper stays **9.6.1**, SHA-256 `9c0f7faeeb306cb14e4279a3e084ca6b596894089a0638e68a07c945a32c9e14`. Retain compileSdk/targetSdk/minSdk **37/36/26**, JDK **21**, Java/Kotlin bytecode **17**, AGP default build tools **36.0.0**, application ID `io.github.tavantuan24.asalife`, shared namespace `io.github.tavantuan24.asalife.shared`. Preserve conditional release signing, ignored `key.properties`, `keys/`, `*.jks`, and ignored `local.properties`; create no signing material.

For this plan the exact publisher POMs were fetched directly: [KSP](https://repo.maven.apache.org/maven2/com/google/devtools/ksp/symbol-processing-gradle-plugin/2.3.13/symbol-processing-gradle-plugin-2.3.13.pom), [Room](https://dl.google.com/dl/android/maven2/androidx/room/room-runtime/2.8.5/room-runtime-2.8.5.pom), [Navigation](https://repo.maven.apache.org/maven2/org/jetbrains/androidx/navigation/navigation-compose/2.10.0/navigation-compose-2.10.0.pom), [Lifecycle](https://repo.maven.apache.org/maven2/org/jetbrains/androidx/lifecycle/lifecycle-viewmodel-compose/2.11.0/lifecycle-viewmodel-compose-2.11.0.pom), [Ktor](https://repo.maven.apache.org/maven2/io/ktor/ktor-client-core/3.6.1/ktor-client-core-3.6.1.pom), [serialization](https://repo.maven.apache.org/maven2/org/jetbrains/kotlinx/kotlinx-serialization-json/1.12.0/kotlinx-serialization-json-1.12.0.pom), and [datetime](https://repo.maven.apache.org/maven2/org/jetbrains/kotlinx/kotlinx-datetime/0.8.0/kotlinx-datetime-0.8.0.pom). Navigation requires Lifecycle 2.11.0; Room declares SQLite 2.6.2; Ktor declares coroutines 1.11.0. Retention of these requirements is an engineering compatibility inference; the combined build remains the verification. Full toolchain evidence is in `ASALIFE_PLAN.md` §2. Change an ancillary pin only after a real failure, recording the failing command, error, compatible replacement and primary-source evidence in README.

Expected Gradle edit: extend `shared/build.gradle.kts`'s `verifySprint0Structure` with current v3 schema assertions while retaining historical v1/v2 assertions. Expect nine game tables, including `item_consumptions`, its composite PK/FKs/index, and no balance column. Existing `androidHostTest.resources.srcDir("schemas")` packages v3 automatically. Keep KSP on `kspAndroid`, `kspIosArm64`, `kspIosSimulatorArm64` and all Linux exclusions. No root/app plugin or dependency edit is expected. Root `build` must still run Android lint and both host test tasks.

## 3. Ordered step 1 — repair the five Gate 1 findings first

1. Check branch/status/instructions. Use `JAVA_HOME="$HOME/.local/opt/jdk21"`, `ANDROID_HOME="$HOME/android-sdk"`, prepend the JDK bin to PATH, and ensure the gitignored `local.properties` has the absolute SDK path. Do not inspect credentials or another `/workspace` project. Run the existing verifier as a baseline in the implementation session; keep its logs separately from final S2 evidence.
2. **Finding 1 — unresolved purchase:** in `C/feature/shop/ShopViewModel.kt`, remove the `buy(otherItem)` branch that starts the pending item's purchase. `buy(itemId)` returns immediately whenever any saved pending operation exists, as well as while busy/not loaded. Only a new eligible action with no pending operation may allocate a UUID. In `ShopUiState.Content.canBuy`, include `pendingPurchase` in the disabled condition. Show the pending explanation and Retry. Repeated taps on either the original item or another item must make no command call while unresolved.
3. Remove `maybeReconcilePending()`/`autoReconciledOp`. A restored pending operation is displayed and reconciled **only through explicit Retry**. Preserve `KEY_ITEM`/`KEY_OP` and their meanings, including through Activity recreation. Existing test `restoredCommittedPurchase_reconcilesOriginalOperationAndAllowsAnotherItem` must press Retry before its reconciliation assertions; preserve its original one-debit/next-item guarantees.
4. **Finding 2 — failed observation:** catch observation failure by setting `loaded=false`, dropping the cached actionable snapshot, and publishing Error. Command `finally` must not republish stale Content over Error. `retry()` always cancels/restarts initialization and both observations, retaining the saved item/UUID. Mark a one-shot reconcile request for this explicit Retry; execute `startPurchase(userId, savedItem, savedOperation)` only after the restarted combined observation emits its first successful snapshot. Do not call public `buy()` to reconcile, since it now rejects pending operations. Clear the reconcile request before launch; repeated emissions/retries cannot duplicate the command. If subscription fails again, retain pending identity and show Error with no purchase call. Normal loading with restored pending state must not auto-execute it.
5. Keep busy guards synchronous before `viewModelScope.launch`. Preserve all typed definite outcomes and cancellation propagation. Clear pending only on a definite result; exceptions retain it. On success, equipment/coins/ownership still update from Room. Restrict stale load/action callbacks to the current load generation so canceled observations cannot overwrite a new screen state. Equip can also stay disabled while a purchase is unresolved to avoid ambiguous UI actions.
6. **Finding 3 — stale quest click:** in `C/feature/quest/QuestsViewModel.kt`, explicitly handle `CompleteQuestResult.DayChanged`: invalidate the old loaded day, cancel its subscription, and restart `startDayLoop()` when resumed (otherwise the next resume prepares it). Run `prepareDay` and observe the new date; preserve the day-change message after fresh rows arrive. Never replay `completeQuest` for the new date. Reset loaded state on observation errors as well so the action's `finally` cannot overwrite Error. Use the `TimeSnapshot` returned by `prepareDay(id)` for `observeDay`, date and zone; the observer's preliminary snapshot may have crossed midnight while awaiting the writer.
7. **Finding 4 — tests:** retain the existing refresh/resume test and add genuinely independent automatic-midnight and timezone-change cases in `CT/feature/quest/QuestsViewModelTest.kt`. For midnight, use a Clock derived from `testScheduler.currentTime`, begin just before local midnight, emit **no refresh event**, advance virtual time exactly over the boundary and `runCurrent()`. For timezone, hold the instant fixed at `2026-11-03T18:00:00Z`, change the provider from UTC to Asia/Saigon, emit a refresh, and verify November 4/zone; change back and verify the old claimed date restores. Do not use `advanceUntilIdle()` with a perpetual midnight loop. Cancel scopes/observers in teardown and restore Dispatchers.Main.
8. **Finding 5 — production hook:** remove `RoomShopRepository.afterDebit` and its invocation entirely. Keep `PurchaseAtomicityTest.inventoryInsertOrUpdateFailure_andCancellation_rollBackDebit` and its real ABORT/cancellation assertions. Add test-only `HT/data/local/GatedSQLiteDriver.kt` and a fixture-only `FileDatabaseFixture.openWithDriver(driver: SQLiteDriver)` builder. Delegate to the real bundled driver/connection/statement; arm a one-shot gate after seeding, on the actual purchase wallet INSERT statement's `step()` **after** the delegated step succeeded. Signal `entered`, wait on a bounded test-only latch on the IO worker, cancel the purchase job from the test, then release the latch in `finally`. Cancellation must escape the real repository/transaction; close all owners, reopen the same file, assert unchanged full ledger/balance/no item, then retry the same UUID once. Never block the main thread, use arbitrary sleeps, replace the repository algorithm with test logic, or add another production callback. Propagate driver capabilities and all statement operations through delegation. Timeouts must fail the test and always release the worker. The [SQLiteDriver interface](https://developer.android.com/reference/kotlin/androidx/sqlite/SQLiteDriver) permits this test-owned driver boundary; use the pinned 2.6.2 signatures.

Write the six new P2 common tests listed in §10 before expanding Shop. Run the shared host task in UTC; fix these regressions before adding features. Existing cancellation coverage must remain green with zero production test hooks.

## 4. Ordered step 2 — schema v3, non-destructive migration, full catalog

Add `C/data/local/entity/ItemConsumptionEntity.kt`, table `item_consumptions`:

| Column | Kotlin / SQL | Constraint |
| --- | --- | --- |
| `userId` | String / TEXT NOT NULL | Composite PK first column; FK `user_profiles(id)`, NO ACTION update/delete |
| `operationId` | String / TEXT NOT NULL | Composite PK second column; canonical caller operation UUID |
| `itemId` | String / TEXT NOT NULL | FK `shop_items(id)`, NO ACTION update/delete; index `index_item_consumptions_itemId` |
| `createdAt` | Long / INTEGER NOT NULL | Injected commit-operation timestamp, epoch milliseconds |

The PK `(userId,operationId)` binds the receipt to one item; replay with another item is invalid. It already indexes the user FK. Receipt rows are append-only. Do not add a wallet debit/zero-value transaction for eating, a mutable balance, `InventoryEntry.isEquipped`, food-hunger values, or transient animation columns. The eight existing entities/columns remain unchanged.

Add `C/data/local/dao/ItemConsumptionDao.kt`: `suspend fun find(userId: String, operationId: String): ItemConsumptionEntity?`, ABORT `suspend fun insert(receipt: ItemConsumptionEntity)`, and test-readable count/list as needed. Extend `AsaLifeDatabase` entities/version to **3** and add `abstract fun itemConsumptionDao(): ItemConsumptionDao`.

Add `C/data/local/migration/Migration2To3.kt`, `object Migration2To3 : Migration(2, 3)` overriding `migrate(connection: androidx.sqlite.SQLiteConnection)`. Execute exactly the new table and index DDL matching KSP output:

```sql
CREATE TABLE IF NOT EXISTS `item_consumptions` (
  `userId` TEXT NOT NULL, `operationId` TEXT NOT NULL,
  `itemId` TEXT NOT NULL, `createdAt` INTEGER NOT NULL,
  PRIMARY KEY(`userId`, `operationId`),
  FOREIGN KEY(`userId`) REFERENCES `user_profiles`(`id`) ON UPDATE NO ACTION ON DELETE NO ACTION,
  FOREIGN KEY(`itemId`) REFERENCES `shop_items`(`id`) ON UPDATE NO ACTION ON DELETE NO ACTION
);
CREATE INDEX IF NOT EXISTS `index_item_consumptions_itemId` ON `item_consumptions` (`itemId`);
```

Register `.addMigrations(Migration1To2, Migration2To3)` in `AM/data/local/AndroidDatabaseFactory.kt` and every test-owned builder. Keep the Android factory's production signature and driver unchanged. The iOS opener stays typed Unsupported. Migrations do DDL only; no seed, gift, clock reads, destructive fallback, hand-authored Room hash, or future alarm tables. Generate/commit `S/3.json` via Android KSP, retaining `S/1.json` and `S/2.json` byte-for-byte.

Extend `HT/data/local/SchemaDatabaseFixture.kt` to `createVersion(file: File, version: Int)` using the actual exported createSql/indices/setupQueries and `PRAGMA user_version` for that version. Preserve `createV1` as a wrapper for existing tests. Add a v2 fixture containing a custom profile/settings, gift + claimed rewards + purchase rows, owned/equipped wearables/decoration and food quantity 2. Use bound SQL and coherent keys/FKs, not the current factory to create an allegedly old database. Test 2→3 and the entire 1→2→3 chain, raw rollback of failing migration, foreign-key check, equivalent fresh/migrated v3 structure, and file reopen. A failing test migration must be registered alongside the other required chain link so Room actually reaches the injected failure.

Historical `Migration1To2Test` names/assertions still matter: when opening through the current factory, expect user_version **3** and compare full current fresh/migrated schemas; additionally exercise `Migration1To2` directly on a raw v1 fixture inside a transaction and compare its eight-table structure to exported v2. This retains proof of the historical step without generating a second production Room database or modifying v2 JSON. Document current-target assertions despite legacy method names, and register 2→3 in its failing-builder test. Existing CoreSeed/Purchase tests must stop relying on the eight disabled S1 items: explicitly disable a row in a disposable fixture when testing disabled purchases, and update full-catalog counts to 10. Keep their money, idempotency, rollback and equipment assertions.

Enable all ten entries in `C/data/local/ShopSeeds.kt`. In `ShopDao`, add `suspend fun enableItem(id: String): Int`, SQL `UPDATE shop_items SET enabled=1 WHERE id=:id AND enabled=0`. In `SeedData.seedShop()`, keep immutable-field validation; for a recognized existing seed with only `enabled=false`, intentionally update it to true instead of failing the old equality check. Missing entries insert enabled=true; enabled entries stay unchanged. Do this inside the existing IMMEDIATE seed transaction. Never REPLACE catalog rows, recreate inventory, overwrite companion/settings/claims, issue another gift or reset prices to make the demo easier. No version bump is needed just to enable rows.

Exact catalog and drawing contract (all enabled; exactly these ten sale entries):

| ID / Vietnamese name | Type / price | assetKey | Original thumbnail and applied layer |
| --- | --- | --- | --- |
| `outfit_sakura` / Váy hoa anh đào | OUTFIT / 150 | `outfit.sakura.v1` | Pink dress with flower trim; preserve existing character layer |
| `outfit_evening` / Váy buổi tối | OUTFIT / 250 | `outfit.evening.v1` | Indigo dress with small gold trim; new outfit layer |
| `accessory_bow` / Nơ hồng | ACCESSORY / 80 | `accessory.bow.v1` | Pink hair bow; preserve existing layer |
| `accessory_star` / Kẹp sao | ACCESSORY / 120 | `accessory.star.v1` | Gold star hair clip, distinct from bow |
| `food_cookie` / Bánh quy | FOOD / 30 | `food.cookie.v1` | Brown round cookie with self-drawn chips |
| `food_onigiri` / Cơm nắm | FOOD / 45 | `food.onigiri.v1` | White rice triangle with dark seaweed rectangle |
| `food_tea` / Trà ấm | FOOD / 60 | `food.tea.v1` | Teacup and simple steam curves |
| `decor_plant` / Chậu cây nhỏ | DECORATION / 100 | `decor.plant.v1` | Potted green plant; room foreground layer |
| `decor_lamp` / Đèn bàn | DECORATION / 150 | `decor.lamp.v1` | Table lamp; room foreground layer |
| `decor_wallpaper` / Giấy dán tường | DECORATION / 200 | `decor.wallpaper.v1` | Lavender repeating geometric wallpaper; room background layer |

Categories: **Tất cả / Trang phục và phụ kiện / Đồ ăn / Trang trí**; wearables group is four, food three, decoration three. Free default outfit and default room are asset fallbacks, not eleventh/twelfth sale items.

## 5. Ordered step 3 — atomic consumption and decoration persistence

Extend `C/domain/model/EconomyResult.kt` with `sealed interface ConsumeResult`: `Consumed(operationId: String, itemId: String)`, `AlreadyConsumed(operationId: String, itemId: String)`, `OutOfStock`, `NotConsumable`, `InvalidItem`, `InvalidOperation`. Do not return an optimistic remaining quantity; observation owns that value.

Extend the existing `C/domain/repository/ShopRepository.kt` with `suspend fun consume(userId: String, itemId: String, operationId: String): ConsumeResult`. Keep `observeShop` as the one authoritative inventory/catalog/balance projection; no parallel InventoryRepository or cached inventory is needed. Add `C/domain/usecase/ConsumeItemUseCase.kt`, constructor `(shopRepository: ShopRepository)`, suspend `operator fun invoke(userId: String, itemId: String, operationId: String): ConsumeResult`. Extend all test fakes implementing ShopRepository explicitly.

In `C/data/local/dao/InventoryDao.kt`, add `suspend fun decrementOne(userId: String, itemId: String): Int`:

```sql
UPDATE inventory_entries SET quantity = quantity - 1
WHERE userId = :userId AND itemId = :itemId AND quantity > 0
```

Implement `RoomShopRepository.consume` with the existing `database.inImmediate` writer boundary:

1. Validate a canonical UUID operation and the actual local profile. Acquire the writer before eligibility reads. Read the existing receipt first; same user/operation/item returns AlreadyConsumed even if quantity is now zero or catalog enablement changed. Same user/operation with a different item is InvalidOperation.
2. Require an existing FOOD item with `isConsumable=true`. Return InvalidItem for unknown item, NotConsumable for an outfit/accessory/decoration or inconsistent consumability. Owned food remains usable if later disabled for sale; do not make the sale-enabled flag the ownership authority.
3. Execute `decrementOne`; 0 affected rows returns OutOfStock without writes. Exactly 1 permits an ABORT receipt insertion with injected timestamp. Keep a zero-quantity inventory row. If receipt insertion/SQLite/cancellation fails, let it leave the entire transaction so the decrement rolls back. Do not catch-and-return success inside the transaction.
4. Return Consumed only after commit. On a genuine unique conflict, reconcile the exact receipt after rollback, verifying user/item binding; unrelated constraints remain retryable errors. Use no process mutex as the atomicity mechanism. Neither success, replay, failure nor cancellation touches the wallet or quest history.

Two operations on quantity 1 yield exactly one Consumed and one OutOfStock across independent DB connections. Ten same-operation calls on quantity 2 yield one Consumed, nine AlreadyConsumed and quantity 1. Retrying after close/reopen with the same operation still yields AlreadyConsumed. A deliberate later use must allocate a new operation UUID. These are separate tests; a UI debounce alone proves none of them.

Complete decoration equip using the existing slot: extend `CompanionDao` with `updateDecoration(userId, itemId, updatedAt): Int`; allow DECORATION in `RoomCompanionRepository.equip` after the same ownership guard. Preserve independent outfit/accessory/decoration selection; only food is unsupported as equipment. One decoration slot is sufficient; plant, lamp or wallpaper replaces the previous selection. No new persisted slot or table is needed.

Extend the complete read/mapping chain with nullable decoration name/key (and Home decoration ID): `C/domain/model/Shop.kt` (`CompanionEquipment`), `domain/model/HomeSnapshot.kt`, `data/local/dao/EquipmentRow.kt`, `CompanionDao.kt`, `ShopSnapshotRow.kt`, `ShopDao.kt`, `HomeSnapshotRow.kt`, `ProfileDao.kt`, `data/repository/RoomCompanionRepository.kt`, `RoomShopRepository.kt`, `RoomProfileRepository.kt`, `feature/home/HomeUiState.kt`, `HomeViewModel.kt`. Join the selected `shop_items` row just as outfit/accessory do; retain the correlated wallet SUM and one SQL snapshot so item joins never multiply money. New nullable domain fields default to null for existing presentation fixtures.

Write the migration/catalog/consumption/decoration host tests in §10 now, using actual files/bundled SQLite. Run the host task before UI integration. No animation is a transaction precondition or substitute for a persisted use.

## 6. Ordered step 4 — asset registry and deterministic character behavior (S2-01)

Extend `C/art/AssetCatalog.kt` as a pure registry of stable keys and a small `ItemArtwork` enum. Add `fun itemArtworkFor(assetKey: String): ItemArtwork?`, resolvers for all outfit/accessory/decoration keys, and `room.default.v1`. Unknown item keys render a distinct original neutral placeholder; known catalog keys must resolve to their actual artwork, never the unknown fallback. Unknown outfit still means default outfit, unknown accessory/decoration means no extra layer. Preserve all five expression keys and existing public constants.

Add `C/art/ShopItemArtwork.kt` with `@Composable fun ShopItemArtwork(assetKey: String, contentDescription: String?, modifier: Modifier = Modifier)` and shared DrawScope drawing functions for the ten thumbnails. Add `C/art/AsaRoom.kt` with `@Composable fun AsaRoom(decorationAssetKey: String?, modifier: Modifier = Modifier, content: @Composable () -> Unit)`. Draw wallpaper/background first, selected plant/lamp next at a fixed room position, then Asa/foreground and bubble. Keep each item recognizably different at 64–80dp. Reuse the food shape for eating and the same dress/clip shapes or shared drawing helpers for thumbnails/layers; do not put DAO or catalog-price logic in artwork. No downloaded asset, image-generation dependency, bitmap mock screenshot, or Android Drawable API is required: “resolves to a drawable” here means a registered Compose renderer exercised by real rendering tests.

Extend `C/art/AsaCharacter.kt` for evening outfit/star clip plus optional `motionFrame: AsaMotionFrame = AsaMotionFrame.Still` and `eatingAssetKey: String? = null`. Preserve its existing expression/outfit/accessory arguments and stable default rendering so callers can migrate incrementally. Apply breath translation/scale to the complete character, including clothing/accessories, in one drawing transform. Face blink can affect open eyes without erasing a sleepy/happy expression. Draw held food after outfit/hands, anchored near the mouth even in the static eating frame; allowed motion adds only a small displacement. Keep base/body, outfit, face, accessory and food as separate functions; room decoration belongs to AsaRoom. Art source keys in Room must remain unchanged when drawings are later replaced.

Add these pure Kotlin files in `C/art/`; none imports Compose, Android, Room, Java time, or starts a coroutine:

- `AsaAnimationState.kt`: immutable `AsaAnimationState` containing expression, reaction phase, phase start/deadlines, last interaction instant and optional eating asset key. Reuse `AsaExpression` for the five basic states. Eating is a bounded **HAPPY + food layer** phase, not a replacement for one of the required five states. Include a `nextWakeAt: Instant?` projection so scheduling need not poll.
- `AsaAnimationStateMachine.kt`: `class AsaAnimationStateMachine(private val time: TimeEnvironment)`; `fun initial(): AsaAnimationState`; `fun reduce(state: AsaAnimationState, event: AsaEvent): AsaAnimationState`. `AsaEvent` has Tap, QuestCompleted, Purchased, FoodConsumed(assetKey), Tick, Resumed, ClockChanged. Sample injected clock/zone once per reduction. The result is deterministic for state/event/snapshot. Returning to a rest state re-evaluates local time. Expose deadline behavior in state rather than using an internal system clock, randomness, animation callback, or timer thread.
- `AsaMotion.kt`: `data class AsaMotionFrame(...)` with static `Still`; `fun frame(elapsedMillis: Long, expression: AsaExpression, eatingAssetKey: String?, motionAllowed: Boolean): AsaMotionFrame`. This only computes bounded draw parameters; no state mutation or frame-time persistence.

Implement these exact transition rules, including exact-boundary tests:

| Trigger / condition | Immediate visible state | Deadline / next state |
| --- | --- | --- |
| Initial / resume with no pending event | IDLE in 06:00–21:59; SLEEPY in 22:00–05:59, using local hour from the injected zone | Next local 06:00/22:00 boundary or idle deadline; no UTC-hour check |
| Tap in rest/tap/talking/purchase | HAPPY immediately; bubble selected synchronously | At +180ms TALKING, at +3,180ms clear bubble and return to rest |
| New quest Awarded result | CELEBRATING + quest line | +2,000ms rest; no coins created by the character |
| New Purchased result | HAPPY + purchase line | +1,500ms rest; equip remains a separate explicit action |
| New Consumed result | HAPPY, held food/eating motion + food line | +1,800ms clear food/bubble, rest; quantity already committed |
| No interaction for 60,000ms in daytime rest | SLEEPY, with no guilt/hunger text | Tap or new event wakes Asa; there is no repeated idle wake-up loop |
| Tick | Advance due phases, including all already-expired phases after a late tick | Never extend reaction duration merely because a callback was late |
| Local hour/zone changes | Keep a current bounded reaction; recompute rest at its end | ClockChanged recomputes the next local deadline immediately |

Priority: eating > quest celebration > purchase > tap > idle/time. Lower-priority taps during eating/celebration are ignored rather than canceling a committed action's feedback; other accepted taps rotate their bubble and replace the previous tap deadlines, with no queued tap backlog. A new higher-priority event replaces a lower one. Equal-priority committed events replace with the newest event. Do not queue unbounded animations. On a backward wall-clock jump, clear the transient phase/bubble, reset idle anchors to the new snapshot and compute rest; do not leave a transient stuck until an obsolete future timestamp. Forward jumps settle expired phases. Handle user time/timezone changes without changing quest keys or awarding coins.

For motion use a 4,000ms breathing cycle with at most 1.2% scale/2dp vertical shift, a 120ms blink every 5,000ms, and a small bounded food/hand movement during eating. Parameters are deterministic and testable; motion progress uses Compose's monotonic frame time, independently of local calendar state. Semantic deadlines and bubble readability do not depend on animator-duration scaling.

Update `docs/ART_LICENSE.md` after creating the drawings: retain the existing originality statement, character/launcher attribution, list all ten item keys, default room, source files and food/layer ownership. State that these placeholders are original works created for this project. Do not add a claim about alarm audio, remote art, or an asset that does not exist.

## 7. Ordered step 5 — offline dialogue, immediate input and visible-only motion (S2-02)

Add `C/feature/home/LocalAsaDialogue.kt`: pure `DialogueKind`/`DialogueLineId` identifiers and a deterministic rotating cursor per kind, plus the last returned line. `fun next(kind: DialogueKind): DialogueLineId` returns the next line, skipping the last line if necessary. Every pool has at least two distinct lines; pool order and initial cursor are fixed. Keep displayed text in R and map identifiers to resources in `DialogueBubble.kt`. No resource objects or English text enter the pure state machine. Do not allocate a random generator, call a service, read the database, or launch work to select a tap line.

Add `C/feature/home/AsaInteractionController.kt`, a small character-specific coordinator, constructor `(time: TimeEnvironment)`, owning the pure machine, dialogue cursor and `StateFlow<AsaPresentationState>`. `AsaPresentationState` contains `animation: AsaAnimationState` and `bubbleLine: DialogueLineId?`. It contains no money, inventory or claim data. Use these entry points:

```kotlin
val state: StateFlow<AsaPresentationState>
fun onTap()
fun onQuestAwarded(transactionId: String)
fun onPurchased(transactionId: String)
fun onConsumed(operationId: String, assetKey: String)
suspend fun runVisible(owner: AsaSurface, timeChanges: Flow<Unit>)
// AsaSurface: HOME or INVENTORY
```

`onTap` reduces/publishes synchronously on the UI thread, before any suspend work. This path has no DB, initialization, I/O, lock, delay, debounce, TTS, or network call. The coordinator selects a line only for an accepted event; ignored lower-priority taps do not advance the dialogue cursor. It clears the line when the reducer returns to a rest phase, including clock rollback, expiry and last-owner pause. Committed-action callbacks are invoked by the relevant ViewModel only after the real use case returns its newly committed success. Do not trigger reactions from balance/quantity differences, first Room emissions, AlreadyClaimed/AlreadyPurchased/AlreadyConsumed, or observation resubscription; those can be historical/replayed data. Retain the most recent handled ID for each committed event kind to avoid repeating that event in one session.

One coordinator instance belongs to `AppContainer`, shared by Home/Quests/Shop/Inventory. This is direct character state ownership, not a generic application event bus. If no character surface is resumed, retain only the latest new committed reaction as a pending transient event; on the next visible surface, play it once starting at that time. Do not keep running timers while hidden, serialize this transient to Room, or replay old ledger/receipt history after a new process/container. Inventory includes a compact Asa stage so consumption feedback is immediately visible without navigation.

`runVisible` is a suspending, lifecycle-owned loop: add this owner to the active set, apply resume/pending behavior, observe state changes/timeChanges, suspend until the next semantic deadline, and reduce Tick. Cancel/reschedule a waiting deadline whenever a new event/time refresh arrives. Use the existing injected Clock to calculate the remaining delay; scheduler-driven tests must advance that Clock with virtual time. In `finally`, remove only this owner. When the last owner leaves, stop waiting and clear the active transient; preserve any new event arriving while hidden for the next resume. Do not let Home's pause clear Inventory's active ownership during navigation. No process-owned scope or wake-up service is needed. A rest SLEEPY state with no upcoming time boundary must not spin at a past idle deadline.

Extend `HomeViewModel` with controller/timeChanges dependencies, `val character: StateFlow<AsaPresentationState>`, `onTapAsa()`, `onResume()`, `onPause()`. The latter launch/cancel `runVisible(HOME, timeChanges)` in viewModelScope; do not cancel the independent Room Home observation on tap. Inventory follows the same lifecycle pattern with owner INVENTORY. Update tests/callers explicitly; do not hide missing DI behind production fake defaults.

Add `C/feature/home/DialogueBubble.kt`, `@Composable fun DialogueBubble(line: DialogueLineId, modifier: Modifier = Modifier)`, accessible Vietnamese text and a bounded wrapping surface. Use `liveRegion = Polite` for a new line and stable tag `asa_bubble`. Avoid duplicate announcements from decorative tails. No typewriter animation is required; the full short line appears immediately.

Add `C/feature/home/AsaCharacterStage.kt`, a Compose component with explicit inputs `presentation: AsaPresentationState`, observed outfit/accessory/decoration keys and their localized names, `onTap: () -> Unit`, `motionAllowed: Boolean`, and modifier. Business/semantic state is supplied by its caller; local frame progress is presentation only. It composes AsaRoom, AsaCharacter and DialogueBubble. Make Asa a single accessible Button-role interaction, with label `Chạm để chào Asa`, current Vietnamese state description and equipment names; remove the conflicting image role on the clickable wrapper or clear child semantics. Keep the old noninteractive AsaCharacter image API for static renders. Use at least 48dp hit area (the full character is larger). Use stable tags `asa_character`, `asa_bubble`, `asa_eating`, and a state semantics/test tag; never show internal keys/phase codes to users.

Reduced motion: use common Compose `MotionDurationScale` from the effect coroutine context. Its [official contract](https://developer.android.com/reference/kotlin/androidx/compose/ui/MotionDurationScale) defines scaleFactor=0 and test injection via effectContext. Observe scale changes, combine with `motionAllowed`, and start the `withFrameNanos` loop only when visible and allowed with scale >0. For scale=0 or reduced motion, draw a stable frame immediately and create **no repeating frame loop**, blink, breath, bounce or eating displacement; keep state/food image/line changes and normal bubble timeout. For positive scales, scale motion elapsed time accordingly. Cancel frame work on pause/disposal, even if navigation saves the composition. Keep platform Settings/Context imports out of commonMain; no new Android permission or settings toggle is needed. The platform duration-scale preference is the production reduced-motion source; the explicit Boolean supports tests/embedding. Never divide by zero or run an instant infiniteRepeatable loop at scale 0.

Extend `HomeScreen` with explicit `character`, `onTapAsa`, `onOpenInventory`, and `motionAllowed` inputs, keeping state/retry/alarm/settings behavior and supporting stateless screenshot fixtures. Screen composition displays no DB-loading gate for an already-loaded character tap. Preserve the greeting `Xin chào, %1$s!` so Gate 0 semantics remain valid; local-hour behavior is evidenced by Asa's rest state. Show observed decoration name if selected. Add `Kho đồ` access from Home and Shop; tab/quest access remains the existing bottom navigation.

## 8. Ordered step 6 — Shop, Inventory and DI (S2-03, S2-04)

Update `C/feature/shop/ShopScreen.kt`: full catalog, category controls, each image rendered by its assetKey, Vietnamese name/price and ownership/equipment/quantity. Keep Shop's simple scroll container for ten items; no pagination, remote loading or generic list framework is needed. Define `enum class ShopCategory { ALL, WEARABLES, FOOD, DECORATION }` in `ShopUiState.kt`, reused by Inventory. Content exposes selected category and filters the existing immutable catalog. Add `ShopViewModel.selectCategory(code: String)` and persist the enum name under SavedStateHandle key `shop_category`; Inventory uses `inventory_category`. Unknown restored values fall back to ALL; invalid action codes are ignored. Add `onOpenInventory` and category callback. Retain existing `item_<id>`, `buy_<id>`, `coin_balance`, `shop_pending_retry` tags and add `art_<id>`, `category_<code>` and `open_inventory`.

Each non-consumable sale row shows **Chưa mua / Đã sở hữu / Đang mặc** for clothing/accessories, **Đang trang trí** for selected decoration. Food always shows **Số lượng: N** including zero and can be purchased repeatedly through distinct deliberate operations. Funds, busy and unresolved status disable buying with adjacent explanatory copy. Resolve `isEquipped` through `state.equipment`, never a stored inventory flag. Keep an inline owned-items summary/equip entry so existing S1 flows still work, plus the explicit full Inventory link; share row rendering with Inventory where useful. Update `canEquip` to allow decorations and reject food. Preserve S1 command tags and its economic assertions when adapting tests.

Create these exact files:

- `C/feature/inventory/InventoryUiState.kt`: sealed Loading, Error, Empty, Content with observed inventory/equipment, busy item/action, message, pending-consumption flag and selected category. Empty retains the last observed equipment, result message and pending identity/Retry availability; Error also exposes whether reconciliation remains pending. Keep observed zero quantities out of the owned list; Empty is valid after consuming the last food. Render the result/bubble stage outside the list-state branch so it survives the transition to Empty. `canConsume` requires FOOD, quantity >0, no busy/pending operation and no current eating phase. `canEquip` requires owned non-food, unselected item, no busy/unresolved operation. Screen/category state never mutates inventory quantities optimistically.
- `C/feature/inventory/InventoryViewModel.kt`: dependencies ProfileRepository, ShopRepository, EquipItemUseCase, ConsumeItemUseCase, AsaInteractionController, `timeChanges: Flow<Unit>`, SavedStateHandle. Expose `state`, `character`, `consume(itemId: String)`, `equip(itemId: String)`, `retry()`, `onTapAsa()`, `onResume()`, `onPause()`, `selectCategory(code: String)`. Initialize/observe committed shop snapshot for this user. Equip success updates via Room. Allocate/save consumption item/UUID synchronously before launch with keys `inventory_pending_item` / `inventory_pending_operation`; one pending use at a time. Retain identity on error/cancellation/recreation. Block new uses/equipment while unresolved; only explicit Retry resubscribes successfully and reconciles that original operation. Reuse the corrected Shop algorithm's behavior without introducing a generic operation framework. On definite ConsumeResult clear pending and map a resource message. Only Consumed triggers `onConsumed` with the verified observed item's assetKey. Keep consume disabled for the entire 1,800ms eating phase, including after the quick DB call finishes, so a physical double-tap cannot allocate a second operation. On a later explicit use after feedback completes, allocate a new UUID. In reduced motion the logical eating phase still supplies this interlock. Retry AlreadyConsumed reports success without replaying the eating animation.
- `C/feature/inventory/InventoryScreen.kt`: `@Composable fun InventoryScreen(state: InventoryUiState, character: AsaPresentationState, onConsume: (String) -> Unit, onEquip: (String) -> Unit, onRetry: () -> Unit, onTapAsa: () -> Unit, onSelectCategory: (String) -> Unit, onBack: () -> Unit, motionAllowed: Boolean, modifier: Modifier = Modifier)`. Include a standard top bar/Back, compact shared Asa stage, categories, owned thumbnails/quantity, clothing equip/selected status, decoration **Đặt trong phòng**, and food **Cho Asa dùng**. Empty/Error/Loading preserve understandable Vietnamese copy and Retry where applicable. No enabled “equip food” button. Use `owned_<id>`, `equip_<id>`, `consume_<id>`, `inventory_pending_retry` tags and 48dp actions.

Keep schema/transaction defenses authoritative even if a programmatic caller bypasses ViewModel guards. A lost SavedStateHandle after a real process kill does not undo a committed receipt/quantity; restarting re-reads Room and never automatically retries an unknown use. A restored handle reconciles the same UUID only via Retry.

In `C/app/Routes.kt`, add `@Serializable data object Inventory`. In `AppNavGraph.kt`, add its detail destination, construct entry-scoped InventoryViewModel with entry.savedStateHandle, wire Home/Shop links with `launchSingleTop`, and retain four tabs. Inventory hides the bottom bar; top/system Back pops to the actual invoking Home or Shop, without creating another Home. Keep consumed scaffold insets and the existing detail-bar test. Wire Home/Inventory lifecycle to ON_RESUME/ON_PAUSE exactly as Quests does; collect UI/character StateFlow with `collectAsStateWithLifecycle`. Observe lifecycle state reactively with `currentStateAsState` and pass motionAllowed=false whenever that entry is not RESUMED; reading a nonreactive currentState once or retaining composition does not establish visibility.

In `C/app/AppContainer.kt` and `A/di/AndroidAppContainer.kt`, add one ConsumeItemUseCase and one AsaInteractionController built with the already-injected TimeEnvironment. Inject the controller into QuestsViewModel/ShopViewModel, calling it only for new Awarded/Purchased results after commit. Keep Room ownership and platform adapters unchanged. Update every factory/fake/constructor call, especially `AT/fixtures/TestAsaLifeApplication.kt`, `presentationContainer`, existing Home/Shop/Quests common tests and existing render tests. Presentation-only containers may stub new repository methods but must not replace Room in integration/economy/migration tests. `RenderHostApplication` still opens no database in its native-graphics sandbox.

## 9. Vietnamese string resource additions

Add the following exact defaults in R; reuse existing loading/retry/back/coin_balance/action_error/shop-owned/funds labels. Persisted names/prices stay as §4; formatted values use strings for Long substitution as existing resources do. Keep resource mapping in UI, not Android resources or the pure machine. Existing hardcoded Vietnamese result helpers may remain, but new consumption/pending messages should map typed results to these resources, never display exceptions or IDs.

| Resource key | Vietnamese text |
| --- | --- |
| `asa_tap_action` / `asa_tap_hint` | `Chạm để chào Asa` / `Chạm vào Asa để chào nhé!` |
| `asa_eating_description` / `asa_food_description` | `Asa đang thưởng thức %1$s.` / `%1$s của Asa` |
| `asa_bubble_description` | `Asa nói: %1$s` |
| `asa_line_tap_1` / `asa_line_tap_2` / `asa_line_tap_3` | `Mình ở đây, cùng bạn nhé!` / `Hôm nay mình cùng cố gắng từng chút nhé!` / `Rất vui được gặp bạn!` |
| `asa_line_quest_1` / `asa_line_quest_2` | `Bạn đã hoàn thành một việc rồi, giỏi lắm!` / `Một bước nhỏ cũng đáng để vui mà!` |
| `asa_line_purchase_1` / `asa_line_purchase_2` | `Món đồ mới đáng yêu quá!` / `Cảm ơn bạn đã chọn món này!` |
| `asa_line_eat_1` / `asa_line_eat_2` / `asa_line_eat_3` | `Ngon quá, cảm ơn bạn nhé!` / `Mình cùng nghỉ một chút nhé!` / `Một chút ấm áp cho ngày hôm nay!` |
| `shop_category_all` / `shop_category_wearables` | `Tất cả` / `Trang phục và phụ kiện` |
| `shop_category_food` / `shop_category_decor` | `Đồ ăn` / `Trang trí` |
| `shop_not_owned` / `item_worn` / `decor_selected` | `Chưa mua` / `Đang mặc` / `Đang trang trí` |
| `item_quantity` / `item_image_description` | `Số lượng: %1$s` / `Hình %1$s` |
| `open_inventory` / `inventory_error` | `Mở kho đồ` / `Không thể tải kho đồ. Vui lòng thử lại.` |
| `inventory_category_empty` | `Bạn chưa có vật phẩm trong danh mục này.` |
| `shop_pending_explanation` | `Giao dịch trước chưa được xác nhận. Chọn Thử lại để kiểm tra trước khi mua tiếp.` |
| `consume_pending_explanation` | `Lần dùng trước chưa được xác nhận. Chọn Thử lại để kiểm tra.` |
| `item_consume` / `item_consume_description` | `Cho Asa dùng` / `Cho Asa dùng một %1$s` |
| `item_consumed` / `item_out_of_stock` | `Asa đã dùng một %1$s.` / `Bạn đã dùng hết vật phẩm này.` |
| `item_not_consumable` / `consume_invalid_operation` | `Vật phẩm này không dùng một lần.` / `Không thể xác nhận lần dùng này. Vui lòng thử lại.` |
| `decor_equip` / `decor_equip_description` | `Đặt trong phòng` / `Đặt %1$s trong phòng của Asa` |
| `home_decoration` | `Trang trí: %1$s` |

Map `DialogueLineId` exhaustively to the ten script resources. Read the actual line in a normal Text, using the description wrapper only if it avoids duplicate speech; do not have TalkBack read both. Character descriptions must include current state plus worn names even during eating/celebrating. Decorations and thumbnails adjacent to their visible name may use cleared decorative semantics; an otherwise unlabeled image needs the item description. Never expose missing artwork keys as fallback text.

## 10. Ordered step 7 — exact automated test inventory

Write these tests as their owning steps are implemented. Preserve the existing **65 shared + 19 app** methods and meaningful assertions; adapt old expected versions/catalog counts/new localized clothing labels explicitly. Retain the current five-findings regression tests, TZ contracts, unsupported adapters, wallet/reward invariants, two S1 core-loop tests, old migration/v1 tests, navigation and existing goldens. Fakes are appropriate for ViewModel/error and stateless rendering tests; persistence/economy/migration/concurrency/restart assertions require the actual Room/bundled driver and temporary files.

### New shared common methods — 30

| Exact file/class | New method names and required assertions |
| --- | --- |
| `CT/feature/shop/ShopViewModelTest.kt` | `unresolvedPurchase_disablesAllBuyButtonsAndOtherItemDoesNotRetry`: first purchase throws; direct original/other-item taps and UI eligibility cause zero further calls, original ID retained; only Retry calls it again. `observationFailure_retryResubscribesBeforeReconcilingSameOperation`: first stream emits then fails with a pending operation; Error remains after command finally; Retry subscribes afresh, waits for first emission then uses original item/ID exactly once. `restoredPending_waitsForRetryAndRepeatedObservationFailureMakesNoPurchase`: restored handle makes no automatic call; repeated subscribe failure keeps pending and disabled commands; later successful Retry resolves. **3** |
| `CT/feature/quest/QuestsViewModelTest.kt` | `staleCompletion_refreshesPreparedDayWithoutReplayingCommand`: DayChanged after midnight restarts prepare/observe, one completion call only, no automatic new-day claim; also cover prepared snapshot differing from preliminary observer snapshot. `automaticMidnight_withoutRefreshEvent_advancesVisibleDay`: scheduler-linked Clock at local 23:59:59, no refresh signal, advance 1s, new rows/date and old collector canceled. `timezoneChange_sameInstant_refreshesDateAndRestoresClaimsWhenReturning`: dynamic zone at fixed instant changes date, then returns to the already-claimed date without a second reward. **3** |
| `CT/art/AsaAnimationStateMachineTest.kt` | `initialState_usesLocalDayAndNightHoursInEachZone`; `tap_reactsImmediatelyThenTalksAndExpiresAtExactDeadlines`; `questAndPurchase_haveBoundedCelebrationAndHappyStates`; `eating_keepsFoodLayerAndRejectsLowerPriorityTapsUntilExpiry`; `idleTimeout_entersSleepyOnceAndTapWakesIt`; `timezoneAndHourChange_recomputeRestWithoutResettingActiveReaction`; `lateTick_settlesEveryExpiredPhaseWithoutExtendingIt`; `backwardClockJump_resetsTransientWithoutNegativeDelay`; `sameClockAndEvents_produceIdenticalStateAndNoExternalEffects`. Table-drive 06:00/22:00, 59,999/60,000ms idle and both priority directions; all five basic expressions reachable; no money/service side effect. **9** |
| `CT/feature/home/LocalAsaDialogueTest.kt` | `tapLines_rotateThroughFixedOrderAndWrap`; `repeatedInteractions_neverRepeatThePreviousLine`; `switchingKinds_keepsDeterministicCursorsAndNoImmediateRepeat`; `everyKind_hasAtLeastTwoDistinctLineIdentifiers`. Include many cycles and all kinds, not only the first two taps. **4** |
| `CT/art/AsaMotionTest.kt` | `disabledMotion_returnsStillForEveryExpressionAndFood`; `breathingAndBlink_areBoundedAndPeriodic`; `eatingFrames_areBoundedAndReturnToStillWhenDisabled`. Compare exact stable disabled parameters, period boundaries and sample bounds; no screenshot-only assertion for motion policy. **3** |
| Existing `CT/art/AssetCatalogTest.kt` | `tenCatalogKeys_matchFixedPricesAndEveryArtworkIsRegistered`: exact ten IDs/prices/types/consumable flags, unique IDs and keys, 4/3/3 groups, enabled=true and nonfallback renderer for every key. `allNewLayers_resolveAndUnknownKeysKeepSafeFallbacks`: evening/star/decor/default and unknown/null behavior, five original pose keys unchanged. Existing four asset tests remain. **2** |
| `CT/feature/inventory/InventoryViewModelTest.kt` | `loadingEmptyErrorAndRetry_followObservedInventoryWithoutOptimisticChanges`; `doubleTapAndEatingPhase_issueOneUseAndReactOnlyAfterCommit`: hold consume result, repeated taps call once; no early line/quantity change; after Consumed, Room emission supplies quantity, eating interlock persists until deadline including disabled-motion case. `unresolvedUse_blocksOtherItemsAndRetryResubscribesWithOriginalId`: thrown command + stream failure, no new ID/actions, no stale Content, first successful renewed observation before same-operation retry. `recreatedPendingAlreadyConsumed_clearsWithoutSecondAnimationOrQuantityChange`: restored SavedStateHandle waits for Retry; AlreadyConsumed reports success/clears pending, no new reaction, later explicit use creates a different ID. **4** |
| Existing `CT/feature/home/HomeViewModelTest.kt` | `roomEmission_preservesCurrentBubbleAndDoesNotPlayHistoricalReactions`: equipment/balance/decoration updates leave current transient intact; initial persisted rows cannot celebrate/eat. `hiddenCommittedEvent_playsOnceOnResumeAndPauseStopsDeadlines`: direct shared coordinator wired through Home, hidden quest/purchase pending replaces rather than queues, resume plays once, pause has no scheduled ticks, new surface ownership is respected, cancellation is not Error. Existing four Home methods remain. **2** |

### New shared Android host methods — 17

| Exact file/class | New method names and required assertions |
| --- | --- |
| `HT/data/local/Migration2To3Test.kt` | `v2ToV3_preservesAllGameRowsAndAddsEmptyConsumptionReceipts`: actual exported-v2 fixture with custom profile/settings/claim/ledger/inventory/equipment, compare every existing row/value and derived balance after migration and reopen; seed separately. `v1ToV3_chainPreservesGiftAndCreatesCurrentSchema`: v1→2→3, unchanged gift/profile IDs/time, one gift after initialization. `freshAndMigratedV3_matchColumnsIndicesAndForeignKeys`: current Room schema validation, equivalent SQL metadata, `foreign_key_check` empty, exactly nine game tables, receipt PK/FKs/index, no balance column, historical JSON unchanged. `failedV2ToV3_keepsV2DataAndProductionRetrySucceeds`: test migration creates new DDL then throws, raw version=2/data intact/no partial table, current real migration succeeds on same file. **4** |
| `HT/data/local/CatalogSeedTest.kt` | `oldV2Catalog_isEnabledIdempotentlyWithoutResettingUserState`: old two-enabled catalog becomes all ten after initialization with same IDs/keys/prices, ownership/equipment/settings/claims/history retained; repeated/reopened init unchanged. `tenConcurrentInitializers_keepExactlyTenItemsAndOneGift`: fresh real file, one profile/settings/companion/gift, 3 quests, 10 enabled items, no inventory gifts. `catalogEnableFailure_rollsBackAndRetryPreservesLedger`: test trigger abort on enable update, no partially enabled subset or user-data reset; remove trigger, retry, all ten once. **3** |
| `HT/data/repository/ConsumeItemTest.kt` | `oneUse_decrementsExactlyOneAndLeavesWalletAndClaimsUnchanged`: quantity 2→1, one receipt with bound item/user/op/timestamp, complete ledger/progress unchanged. `zeroMissingNonFoodAndInvalidOperations_neverMutateAnything`: quantity0/no inventory/unknown item/invalid UUID/wrong user/nonconsumable, no receipt/debit/negative count; owned food disabled for sale still usable. `tenSameOperationCalls_consumeOnceWithMatchingReceipt`: barrier-start concurrent calls, one Consumed/nine AlreadyConsumed, quantity2→1; replay ID for another item is InvalidOperation. `twoConnectionsCompetingForLastItem_neverGoBelowZero`: two fresh Room owners same file/different operations, quantity1→0, one Consumed/one OutOfStock, one receipt. `receiptFailureAndCancellation_rollBackDecrementAndRetryOnce`: ABORT receipt insertion after decrement and test-driver cancellation after uncommitted receipt step, close/reopen shows both changes rolled back; same UUID later succeeds once. `twoDeliberateUses_haveDistinctReceiptsAndThirdIsOutOfStock`: quantity2→1→0, two UUIDs/receipts, third no write, retained zero row. `purchaseAndUseAcrossConnections_preserveQuantityAndLedger`: existing food1 + one new paid purchase + one use race, final food1, one added purchase debit and one use receipt, no lost update or extra reward. `closeReopenAndLostAcknowledgement_sameOperationCannotConsumeAgain`: fully close old owners after committed use from quantity2, new DB/repository same file, original operation AlreadyConsumed and quantity1; deliberate new UUID consumes to0; receipt and ledger IDs unchanged. **8** |
| Existing `HT/data/repository/EquipmentPersistenceTest.kt` | `decorations_switchSingleSlotAndHomeFlowKeepsOtherLayers`: owned plant/lamp/wallpaper select the same slot, live Home sees ID/name/key, outfits/accessory untouched and no money change; disabled sale does not erase ownership. `allEquipmentAndFoodQuantity_surviveNewDatabaseOwners`: outfit+accessory+decoration, purchased/used food, claims/settings/ledger/receipts through full close/reopen, no reward or consumption replay. Existing three methods remain; update the old “decoration unsupported” case because it is now supported when owned. **2** |

The existing `PurchaseAtomicityTest.inventoryInsertOrUpdateFailure_andCancellation_rollBackDebit` is amended to use the test-only driver gate; it is not replaced or counted as a new method. Its disabled-item fixture explicitly disables an item now that all production items are enabled. Keep barriers/Deferred/latches bounded, release them in finally, use distinct file owners for cross-connection tests, cancel collectors before closing, and never sleep to manufacture a race.

### New Android app host methods — 16

Use the current `TestAsaLifeApplication` real temporary file for integration, SDK 36 and compatible Robolectric DB sandbox. Presentation/render tests use the existing no-SQLite RenderHostApplication. `ActivityScenario.recreate()` alone is not the restart proof.

| Exact file/class | New method names and required assertions |
| --- | --- |
| `AT/CharacterInteractionUiTest.kt` | `tapAsa_showsVietnameseBubbleByNextFrameWhileWriterIsHeld`: load Home, hold an unrelated DB writer on IO with a Deferred, tap Asa, advance one main frame, assert reaction and full Vietnamese bubble before releasing writer; complete ledger/quantity unchanged. This proves the input path is independent of DB, not device latency. `successiveTaps_rotateVisibleLinesWithoutImmediateRepeat`: actual resource text changes over cycles; no tap reward. `zeroScaleAndReducedMotion_keepStaticArtAndImmediateBubble`: injected MotionDurationScale=0 and explicit motionAllowed=false cases, frame bounds/parameters remain stable over advanced frames, bubble/food visible and semantic deadlines expire; exercise a live scale change too. `leavingCharacterSurface_stopsMotionAndResumeUsesCurrentTime`: switch tab/background while animating, frame scheduling stops; resume at changed hour/zone resamples and no completed historical event replays. **4** |
| `AT/ShopInventoryUiTest.kt` | `tenItemCatalog_categoriesShowCorrectImagesPricesAndStatuses`: all ten IDs/art semantics/prices, categories 4/3/3, default All10, original real registered artwork; scrolling reaches every row. `inventory_showsOwnedWornDecoratedFoodAndEmptyStates`: real Room owned/equipped states; food quantity/action, decoration selection, empty/category-empty; presentation-only failure/loading fixtures cover Retry and >=48dp controls/large text. `unresolvedPurchase_disablesOtherButtonsUntilExplicitRetry`: UI driven with controlled command failure/flow failure, press another row causes no call, only renewed observation+Retry resolves original. `consumeRapidTaps_andPendingRetryUseOnePersistedOperation`: real food quantity2, rapid UI taps consume one, show eating+line/quantity1; controlled lost acknowledgement/Retry same UUID adds no second receipt; zero quantity disables or removes use action and is explained. **4** |
| `AT/Sprint2CoreLoopComposeTest.kt` | `freshGift_buyCookieUseThenNewContainerKeepsReceiptAndZeroQuantity`: through real UI 50→buy cookie30→20, Inventory use→quantity0 while balance20, immediate eating/line, stop Activity/collectors/container/DB, fresh container same file shows20 and no owned food; original use replay cannot reduce below0 or append receipt. `questPurchaseEquipDecorate_reopenRetainsLayersWithoutHistoricalReactions`: day1 three UI quests →150, bow80→70, equip; next local day wake30→100, plant100→0, decorate, live Home layers change; full close/reopen preserves gift/claims/debits/equipment and zero balance, no historical celebration. Date advancement uses injected time/refresh, not changed quest rewards or free fixture money. **2** |
| Existing `AT/NavigationTest.kt` | `inventoryFromHomeAndShop_backReturnsToInvokingScreen`: typed Inventory route, single-top, hidden bottom tabs, top/system Back, caller restored, repeated open no duplicate entry, detail inset contract retained. **1** |
| `AT/Sprint2RenderTest.kt` | `homeWithBubble_lightAndDarkLargeFont_matchGoldens`; `eachAsaState_lightAndDark_matchGoldens`; `shopAllTen_lightAndDark_matchGoldens`; `inventory_lightAndDark_matchGoldens`; `eating_lightAndDark_matchGoldens`. Exact real images/configurations in §11; assertion and comparison happen for every requested state/item/theme. **5** |

Planned additions are **47 shared (30 common + 17 host) and 16 app**, giving a planned minimum **112 shared + 35 app = 147 methods per zone**, 441 executions across three forced zones, plus the initial build's tests. These are plan counts, **not executed results**. If a runner adds parameterized executions or implementation adds necessary cases, preserve all assertions and reconcile actual XML counts. Do not lower coverage or print the planned count as evidence.

## 11. Ordered step 8 — real Roborazzi rendering and regression goldens

Add `AT/Sprint2RenderTest.kt` using `@GraphicsMode(NATIVE)`, SDK36, `RenderHostApplication`, vi-VN, deterministic presentation fixtures, frozen clock at `2026-11-03T12:00:00Z`/UTC and explicit light/dark theme. Default device `w411dp-h1200dp-xxhdpi`, fontScale1. Freeze motion with motionAllowed=false (`AsaMotionFrame.Still`) and no live coordinator/scheduler in these stateless fixtures; state-transition tests separately prove how these states are reached. Do not open SQLite in this native-render sandbox. Actual integration tests establish persistence and reaction wiring.

Generate these **18 new PNGs** under `androidApp/src/test/screenshots/`:

| Test method | Filenames / fixture assertions |
| --- | --- |
| `homeWithBubble_lightAndDarkLargeFont_matchGoldens` | `s2_home_bubble_light.png`, `s2_home_bubble_dark_large_font.png`; actual Home/Asa stage and tap line, coherent worn bow/balance, readable bubble and 48dp access actions. Dark fixture fontScale1.5; scroll as necessary to verify important controls separately from the image. |
| `eachAsaState_lightAndDark_matchGoldens` | `s2_asa_idle_light.png`, `s2_asa_idle_dark.png`, and the same pair for `happy`, `sleepy`, `talking`, `celebrating` (**10** files). Use the production Asa stage/renderer with fixed outfit+accessory and each deterministic state; assert Vietnamese state semantics. No debug expression picker in production. |
| `shopAllTen_lightAndDark_matchGoldens` | `s2_shop_all_ten_light.png`, `s2_shop_all_ten_dark.png`; actual Shop composable with All selected and exactly ten items, every name/image/price/status visible in full. Use a deliberate tall host viewport `w411dp-h2600dp-xxhdpi`, fontScale1 to capture the complete real catalog; label this as a full-height host render, not a phone/device screenshot. Assert every `item_<id>` and `art_<id>` is fully inside root bounds **before capture**, so offscreen rows cannot satisfy it. Keep interactive tests at normal height and verify scrolling. |
| `inventory_lightAndDark_matchGoldens` | `s2_inventory_light.png`, `s2_inventory_dark.png`; worn sakura, owned star, selected plant, cookie quantity2, unselected lamp, meaningful use/equip states and compact Asa stage, coherent owned fixture. |
| `eating_lightAndDark_matchGoldens` | `s2_eating_light.png`, `s2_eating_dark.png`; Inventory with HAPPY eating phase, actual cookie anchored at the mouth in the static reduced-motion frame, food line and observed quantity1, use disabled during the phase. |

Do not stitch, paint, AI-generate, or copy preexisting art into an alleged app screenshot. If a catalog row clips at the specified tall configuration, fix layout/row size or explicitly increase and document the render viewport with all ten bounds assertions; do not silently omit items. Inspect produced images with an image viewer, checking distinct item art, all five expressions, decoration/outfit layering, Vietnamese glyphs, dark contrast and large-font wrapping.

Keep existing Gate 0/1 tests and goldens. Deliberately refresh affected Home/Shop references only after examining actual/diff images; new navigation/button/art changes justify a golden update, not removal of its test. Existing default image-only Asa renders can remain static and must preserve unknown-key fallbacks. Update text assertions for the requested `Đang mặc` presentation while keeping the same named core-loop tests and their database guarantees.

Record explicitly, then verify without recording:

```bash
./gradlew --no-daemon :androidApp:testDebugUnitTest \
  --tests io.github.tavantuan24.asalife.Sprint2RenderTest \
  -PtestTz=UTC -Proborazzi.test.record=true --rerun-tasks
```

Use the same explicit record flag and a targeted test class if an old golden intentionally changes. Normal `testDebugUnitTest`, `build`, `scripts/verify.sh` and CI must verify existing files, fail if a golden is missing, and never auto-record. Keep the current app test `doFirst` mode logic and plugin **1.77.0**; [Roborazzi's pinned README](https://github.com/takahirom/roborazzi/blob/1.77.0/README.md) documents separate record/verify modes. Real actual/diff/report output belongs in build directories and existing always-uploaded CI artifacts.

## 12. Ordered step 9 — verifier, Gate 2 evidence and local implementation commit

Extend `scripts/required-tests.txt` with the **class-qualified** new methods in §10; retain all existing required pairs, including `restoredCommittedPurchase_reconcilesOriginalOperationAndAllowsAnotherItem` (currently omitted by the old 64-method ledger). Keep `scripts/verify.sh`'s XML parser, clearing of live results/current zone archives, common-test requirements and nonzero failure/error/skip checks. Raise planned minima to 112 shared/35 app once this inventory exists. Required identity coverage is stronger than a bare count. Require the new common classes too, so losing commonTest inheritance cannot pass. Never accept stale XML/another zone's results or hide a failure while preserving evidence.

Keep `.github/workflows/android.yml` working at the same path, JDK/SDK setup, `bash scripts/verify.sh`, `if: always()` upload of reports/lint/APK/Roborazzi/per-zone archives. No hosted run is claimed without one. Update README during implementation with schema v3/migration chain, ten-item table/categories, three-quest budget retained, character transition/tap/motion behavior, consume/receipt/retry rules, screenshot commands/paths, host results and manual limitations. Correct its stale “Next: Sprint 1” and 64-shared count without rewriting earlier history as new verification. Update ART_LICENSE after actual artwork exists.

Run `bash -n scripts/verify.sh`, `git diff --check`, structural schema checks and the dry-run build graph. Then complete the required verifier from repo root, with no test filtering/record flag/lint exclusions/Apple build:

```bash
bash scripts/verify.sh
# Required sequence inside that script:
./gradlew --no-daemon build :androidApp:assembleDebug
for TZ in UTC Asia/Saigon America/Los_Angeles; do
  ./gradlew --no-daemon :shared:testAndroidHostTest :androidApp:testDebugUnitTest \
    "-PtestTz=$TZ" --rerun-tasks
done
```

All Test tasks still receive `user.timezone` and `asalife.expectedTestTz` from `-PtestTz` (default UTC), and the zone as a task input. Preserve process-zone contract tests separately from injected product clocks. Root `./gradlew build` includes Android lint independently of the script, aborts on errors and uses no baseline for fixable app errors. Debug APK must exist. Only the current zone's fresh reports can satisfy its evidence.

**Gate 2 is “Demo nhân vật đủ hấp dẫn mà không cần AI.”** On this box mark its objective implementation criteria **host-verified** only when the full script exits0, all requested real renders are reviewed and the following evidence is present. Subjective appeal and physical responsiveness remain manual; do not claim automated tests establish user enjoyment.

| Scope / criterion | Exact automated proof |
| --- | --- |
| S2-01: five states, triggers, layers, deterministic clock | AsaAnimationStateMachineTest + AsaMotionTest; item/asset registration tests; ten state PNGs; live Home equipment/decoration file-reopen tests. |
| S2-02: immediate offline reaction, Vietnamese nonrepeating bubbles, idle/reduced motion | LocalAsaDialogueTest; CharacterInteractionUiTest next-frame input while a writer is held, repeated real resource lines, motion scale0/live change and hidden lifecycle; Home bubble PNG pair. No gateway/network/TTS required. |
| S2-03: full catalog, correct originals/prices/status, inventory/persistence | CatalogSeedTest, asset test, ShopInventoryUiTest, two all-ten catalog PNGs, Inventory PNGs, equipment/core-loop tests; v1/v2→v3 migration and non-destructive failure recovery. |
| S2-04 included: food works and is exactly once per operation | ConsumeItemTest quantity0/1/2, concurrent same/different operations/two connections/rollback/reopen; real UI rapid taps/Retry, fresh-gift food loop, eating PNG pair. No wallet mutation for consumption. |
| Five Gate 1 P2 findings resolved | Six new Shop/Quests common regressions; no production afterDebit; retained purchase cancellation test now gated in the test driver; required-test inventory includes all of them. |
| Gates 0 and 1 retained | All original named tests and meaningful assertions, old schema artifacts and core-loop goldens; bow50→80→0 and sakura50→80→100→150→0 still work, three-quest cap100 and canonical keys unchanged; unsupported platform contracts, namespace/iOS structure and lint still pass. |
| Truthful deliverable | Debug APK, current schemas, reviewed real images, fresh per-zone JUnit/HTML, exact measured counts and original verifier exit status; no fabricated device or Apple result. |

Evidence locations:

- `build/verification/UTC/`, `build/verification/Asia_Saigon/`, `build/verification/America_Los_Angeles/`: `shared-junit`, `androidApp-junit`, HTML, Roborazzi output/results.
- Current reports: `shared/build/test-results/testAndroidHostTest/`, `shared/build/reports/tests/testAndroidHostTest/`, `androidApp/build/test-results/testDebugUnitTest/`, `androidApp/build/reports/tests/testDebugUnitTest/`.
- Lint: `androidApp/build/reports/lint-results*` and `build/verification/build/lint/`.
- APK: `androidApp/build/outputs/apk/debug/androidApp-debug.apk`; schema artifacts S/1.json, S/2.json, S/3.json.
- Goldens: `androidApp/src/test/screenshots/`; actual/diff/report artifacts: `androidApp/build/outputs/roborazzi/`, `androidApp/build/test-results/roborazzi/` and archived zone copies.

Before committing implementation, inspect staged diff for scope, secrets and accidental generated/build/temp/database files; old schema files must be unchanged. Do not read credential stores, create keys, touch other `/workspace` directories, push, create a remote repository/release or publish. Commit locally only when the host gate passes, e.g. `feat: Sprint 2 Asa character and inventory`. The final implementation response must end with changed files, **measured** test counts per zone, named Gate 2 evidence/image paths, and actual verifier summary, including any remaining physical limits. This illustrative template is not a result:

```text
BUILD + LINT + ASSEMBLE DEBUG: PASS
TZ UTC: shared=<actual>, androidApp=<actual>, failures=0, errors=0, skipped=0
TZ Asia/Saigon: shared=<actual>, androidApp=<actual>, failures=0, errors=0, skipped=0
TZ America/Los_Angeles: shared=<actual>, androidApp=<actual>, failures=0, errors=0, skipped=0
VERIFY: PASS
```

## 13. Manual remainder and sprint-specific pitfalls

Leave these **pending hardware**: APK install/launcher, physical tap latency and motion smoothness on low-end/API26+ hardware, TalkBack focus/announcements and touch comfort, actual animator-duration-scale changes and background/resume, large font/dark contrast/system insets on a device, actual process kill/force-stop/relaunch with owned/equipped/consumed data, system timezone changes. Host rendering, controlled frame tests, Activity recreation and file reopen establish only their stated boundaries. No emulator/device or Xcode is present. iOS targets are registered, not compiled; iOS platform/database implementations remain typed Unsupported. Alarm/overlay/TTS/remote-chat/manual policy checks belong to their later authorized sprints.

- **AGP 9/KMP:** keep Android library configuration in `kotlin.android`, Android entry separate with built-in Kotlin, host builder/sourceSetTreeName=test and test task `:shared:testAndroidHostTest`. Do not change to androidTarget/androidLibrary, add kotlin-android, disable all checks, or accidentally execute native KSP/Apple compilation on Linux.
- **Room 2.x API fidelity:** the [current generic KMP guide](https://developer.android.com/kotlin/multiplatform/room) now illustrates Room3. Keep `androidx.room` 2.8.5, common SQLiteConnection migration overload and `useWriterConnection`/`immediateTransaction`. Generated constructor/schema comes from existing platform KSP only. Never dispatch a child coroutine inside a confined writer transaction, use Android-only withTransaction in commonMain, or catch cancellation into apparent success.
- **Migrations versus seeds:** v3 is justified by consumption receipts, not by eight enable flags. Migration DDL must match generated schema; seed changes must accept the shipped S1 disabled rows intentionally. A current factory cannot create a historical-v2 fixture. A failing builder without the full migration chain may fail before testing the intended failure. Preserve old IDs, prices, settings, ledger/claims/equipment and old JSON bytes.
- **Idempotency:** conditional quantity decrement prevents negatives but not a second consume of quantity2 after an uncertain result. Receipt + decrement share one writer transaction. UI pending state retains the item/UUID, not a mutable quantity; normal item taps never retry someone else's pending operation. Replays do not generate new character events or money.
- **Clock/TZ:** datetime0.8 uses `kotlin.time.Clock`/Instant and kotlinx.datetime date/zone conversions. Clock/zone are injected and dynamic. Calendar midnight and 06:00/22:00 are local calendar boundaries, not fixed +24h/UTC-hour rules. Use `atStartOfDayIn`/local date-time conversion across DST. Test process TZ is independent of injected character/reward TZ; Asia/Saigon aliases are permitted only by zone-equivalence assertions, never by skipping a zone. Scheduler time and fake Clock must advance together for the no-refresh midnight test.
- **Motion/lifecycle:** generic delay loops ignore Compose animator scale. Read MotionDurationScale, explicitly stop frame loops at0/reduced motion and offscreen, and keep finite readable feedback. Transient expiry uses the injected wall clock, while pixel motion uses monotonic frame time. Handle clock rollback/late ticks without negative delay or a busy loop. Rotation/recomposition must not replay committed reactions or persist every frame/tap to Room.
- **Compose fidelity:** CMP1.12.2 is Android Compose1.12.1; keep test artifacts aligned. Stable keys must reach independent body/outfit/accessory/food/room renderers. All ten known sale keys must render their own art; a noncrashing generic fallback for every item is not acceptance. State/resource identifiers stay out of product text. Keep wrapping text, 48dp controls and one coherent accessible character action.
- **Host truth:** use extracted Linux SQLite JNI, uniform DB sandboxes, real files and fresh owners. Stateless render fixtures may use deterministic presentation data; they do not prove persistence. Long-viewport Shop goldens are actual host rendering with bounds assertions, not a device capture. Missing goldens fail, explicit record runs require inspection, and skipped/absent XML methods cannot count as passing.

The planner's acceptance is this detailed handoff, the necessary master-plan reconciliation, documentation checks and local commit **`docs: Sprint 2 plan`**. The planner changes no app/build/test code, runs no Sprint 2 implementation gate and creates no screenshot. Its final report must identify build/three-TZ/Gate2 results as **not run for this documentation change**, while distinguishing the inspected historical 65+19 results from future planned 112+35 minima.

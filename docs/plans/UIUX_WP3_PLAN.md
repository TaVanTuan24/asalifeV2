# WP3 — Navigation, Hôm nay và Việc nhỏ

Status: implementation specification; no application changes or verification runs are claimed by this document. Prepared 2026-11-10 against the current repository.

Authority: [approved overhaul](UIUX_V2_PLAN.md), especially §§3, 4.5–4.6, 6.3, 6.5, 7.3–7.4, 7.7 and 8.5; [owner decisions](UIUX_V2_DECISIONS.md). All recommended decisions are approved. Implementation must preserve the `io.github.tavantuan24.asalife` package, Vietnamese UI, and mình–bạn voice.

## 1. Goal and boundaries

Deliver the actual WP3 defined in §7.7: four labelled tabs, a useful Today surface, and compact self-confirmed daily tasks. A person can open the app, find alarms with one tap, return, and complete an existing task without instructions. Existing destinations remain usable throughout migration.

**Scope clarification:** design tokens, bundled fonts and generic controls belong to WP1, which is already implemented here; WP2 is also present. WP3 consumes those APIs. The token and asset specifications below document the exact inherited contract rather than authorizing a second design-system rewrite. The older overall plan describes Room 12 and floors of 324/162; the current code has Room 13 and stronger verifier floors of **362 shared / 213 app**. Preserve the newer baseline.

| In scope | Out of scope / owning package |
| --- | --- |
| Hôm nay · Việc nhỏ · Lịch · Góc Asa navigation; selection, state restoration, Back, old route adapters | New navigation library, framework replacement, new permissions |
| Home greeting, bounded existing character, labelled chat/settings, one existing task, next alarm and today's schedule summary | New task types, free-text personal goals, focus timer, streaks, economic changes |
| Compact task rows, Vietnamese date, saving/error/completed presentation | Rewriting quest transactions, IDs, daily policies or seeds |
| Small Lịch host with Lịch trình/Báo thức selectors, rendering existing content | WP4 day/week redesign, time picker, alarm/permission UI, scheduler changes |
| Small Góc Asa host with Đồ của mình/Cửa hàng selectors; House redirects to owned decorations | WP5 new item details, purchasing/equipment/food UX, renderer/equipment compatibility policy |
| Chat entry opens the existing Home sheet, including legacy Chat route and notification drafts | WP6 chat/composer/consent/payload/TTS/settings redesign |
| Bound the existing sprite/Live2D slot; stop unnecessary work behind sheets and off Home | WP7 GL/Cubism internals, overlay panel redesign, new room-night art or room dimming |
| Focused host tests, screenshots, and WP3 device/task gate | Whole-overhaul WP8 research or claiming the full eight-person study has happened |

Product invariants: gift remains 50; rewards remain `wake=30`, `start_day=20`, `personal_goal=50`; daily quest budget remains 100. Preserve existing attempt IDs and `reward:<userId>:<questId>:<yyyy-MM-dd>:1` keys, ledger-derived balances, alarm wake-claim coordination, owned inventory and user preferences. No schema change, destructive migration, network request, automatic opt-in, Accessibility Service, `USE_EXACT_ALARM`, secret, public deployment or release is needed for WP3. Existing exact-alarm and overlay flows retain their consented permissions and behavior.

## 2. Current implementation and migration seam

Verified by reading source, not by running the build:

- `app/App.kt` uses legacy `AsaTheme`; `AsaV2Theme(darkTheme, useSystemFont, content)` is opt-in. Welcome/startup already opt in independently.
- The graph currently exposes Home/Quests/Shop/House tabs. Home uses full-room art, `HomeOverflowMenu` and `ChatFab`; its status/profile/equipment data comes from `HomeViewModel`.
- `QuestsViewModel` already handles local-day changes, duplicate taps, displayed attempt/date, confirmed results and character feedback. Reuse it from both WP3 surfaces.
- `AlarmRepository.observe()` and `ScheduleRepository.observe(userId)` already expose persisted data. `NextTriggerCalculator` and `segmentsOn` provide the necessary time rules.
- All three font files, pinned provenance, both OFL copies, WP1 component fixtures and contrast tests already exist.
- Many legacy tests still wait for `home_menu`, `chat_fab`, old titles and Shop/House tabs. Updating these callers is part of WP3, even when their business assertions are otherwise unchanged.

Keep `App.kt`, `AsaTheme`, `AsaV2Theme`, palettes, existing typography and generic controls unchanged. Apply `AsaV2Theme` at the Home and Quests destination boundary, and separately around the new tab bar and host selectors. Render existing alarm/schedule/shop/inventory content under the outer legacy theme. Do not wrap the entire NavHost or entire host in V2. Render the existing `ChatSheet` in a nested legacy `AsaTheme` so moving its entry button does not restyle chat early. A V2 surface must explicitly paint its background; inheriting the legacy scaffold background is insufficient.

Production and screenshot callers must use the same boundaries. Direct `HomeScreen`/`QuestsScreen` fixture callers explicitly wrap those surfaces with `AsaV2Theme(darkTheme = fixtureDark)`; production graph does the equivalent. Do not make a reusable screen infer a dark flag from a partially migrated palette.

## 3. File manifest

Paths below are repository-relative. For compact tables only, `C` means `shared/src/commonMain/kotlin/io/github/tavantuan24/asalife`, `U` means `shared/src/commonTest/kotlin/io/github/tavantuan24/asalife`, `H` means `shared/src/androidHostTest/kotlin/io/github/tavantuan24/asalife`, and `A` means `androidApp/src/test/kotlin/io/github/tavantuan24/asalife`. These are literal prefix substitutions, not new directories.

### 3.1. Application files

| Operation | Exact path | Responsibility |
| --- | --- | --- |
| Modify | `C/app/Routes.kt` | Add serializable Planner and AsaCorner roots; retain all old route objects as adapters |
| Create | `C/app/TabNavigation.kt` | Canonical tab/section enums, one tab navigation helper, compatibility mapping |
| Create | `C/app/AsaBottomBar.kt` | Four standard Material navigation items, visible labels and non-color selection |
| Modify | `C/app/AppNavGraph.kt` | New roots/hosts, theme boundaries, shared quest owner, shortcuts/adapters, lifecycle, stable insets |
| Create | `C/app/PlannerHost.kt` | Saveable Lịch trình/Báo thức selection; mount current Schedule/Alarms content |
| Create | `C/app/AsaCornerHost.kt` | Saveable owned/shop selection and category request; mount current Inventory/Shop content |
| Create | `C/app/theme/Wp3Layout.kt` | Only the layout constants/formula below; no palette fork |
| Modify | `C/feature/home/HomeScreen.kt` | Scrollable Today layout and additional task/summary inputs; retain renderer and chat callbacks |
| Create | `C/feature/home/HomeSummary.kt` | Typed independent utility states and pure projections |
| Create | `C/feature/home/HomeSummaryViewModel.kt` | Read-only observations, clock refresh, isolated retry and cancellation |
| Create | `C/feature/home/HomeUtilityCard.kt` | One labelled alarm/schedule summary with explicit state and action |
| Modify | `C/feature/home/AsaCharacterStage.kt` | Optional bounded room height and dialogue visibility; defaults preserve Inventory and other callers |
| Modify | `C/feature/quest/QuestsScreen.kt` | Compact rows, progress-first summary, local Vietnamese date; keep callback contract |
| Create | `C/feature/quest/QuestPresentation.kt` | Seed-ID-to-display-copy mapping and deterministic suggestion selection |
| Create | `C/feature/quest/QuestRow.kt` | Reused Home/list task presentation; explicit save/error/completed states |
| Modify | `C/feature/quest/QuestsUiState.kt` | Add nullable action-error quest ID; approved result copy, preserve existing fields |
| Modify | `C/feature/quest/QuestsViewModel.kt` | Publish/clear row error identity; retain command guard, attempts, generation and reward behavior |
| Create | `C/feature/home/VietnameseDate.kt` | Pure local-date/relative-date labels; no JVM-only date formatter |
| Modify | `shared/src/commonMain/composeResources/values/strings.xml` | New WP3-prefixed strings; change only root tab labels intentionally |

`HomeOverflowMenu.kt`, `ChatFab.kt`, `QuestProgressRing.kt`, `feature/house/HouseScreen.kt` and `feature/chat/ChatScreen.kt` become unreachable from the app. Leave these legacy definitions in place during WP3; no new caller may use them. This avoids mixing deletion of public helpers with the IA migration. Their old app behavior tests are replaced as specified below. Do not keep invisible menu/FAB nodes solely to satisfy tests.

Move the existing Schedule, Alarms, Shop and Inventory destination wiring out of the graph into the two host files without changing their feature-screen APIs. Supply explicit `viewModelStoreOwner` and distinct keys (`wp3.schedule`, `wp3.shop`, `wp3.inventory`) at their owning root. `AlarmsRoute` retains its existing internal AlarmsViewModel initializer/default key, under the Planner entry's ViewModel owner; it does not need a new public parameter. Each manually wired stateful ViewModel gets its own normal SavedStateHandle through the keyed ViewModel initializer's `createSavedStateHandle()`; do not pass one common root-entry handle to Shop and Inventory, whose pending operations must stay separate. This is graph wiring, not a feature redesign.

### 3.2. Test and verification files

Create these exact files:

| Path | Purpose |
| --- | --- |
| `U/feature/home/HomeSummaryTest.kt` | Alarm/schedule projection rules, nine methods |
| `U/feature/home/HomeSummaryViewModelTest.kt` | Isolation, clock and cancellation, seven methods |
| `U/feature/home/VietnameseDateTest.kt` | Four date/copy methods |
| `U/feature/quest/QuestPresentationTest.kt` | Four selection/copy methods |
| `A/Wp3NavigationUiTest.kt` | Ten new navigation/state/compatibility methods |
| `A/Wp3TodayUiTest.kt` | Seven Home behavior/accessibility methods |
| `A/Wp3QuestsUiTest.kt` | Six list/shared-command methods |
| `A/Wp3GoldenTest.kt` | Fourteen screenshot methods listed in §9 |
| `A/fixtures/Wp3Fixtures.kt` | Fixed states, viewport host and production bar/host samples |

Modify `U/app/theme/AsaColorContrastTest.kt` with two real-combination tests and `U/feature/quest/QuestsViewModelTest.kt` for the new result copy/error identity, retaining its existing behavioral coverage. Add any necessary new assertions to the existing file-database reward tests in `H/data/repository/RewardIdempotencyTest.kt`; do not replace them with in-memory doubles.

Modify each of the following existing app test files to replace Home readiness/menu helpers, tab routes/copy or direct V2 screen fixtures as applicable. Preserve each unrelated business assertion:

```text
androidApp/src/test/kotlin/io/github/tavantuan24/asalife/AlarmFlowUiTest.kt
androidApp/src/test/kotlin/io/github/tavantuan24/asalife/AsaRenderTest.kt
androidApp/src/test/kotlin/io/github/tavantuan24/asalife/CharacterInteractionUiTest.kt
androidApp/src/test/kotlin/io/github/tavantuan24/asalife/CoreLoopComposeTest.kt
androidApp/src/test/kotlin/io/github/tavantuan24/asalife/HomeLive2DSlotUiTest.kt
androidApp/src/test/kotlin/io/github/tavantuan24/asalife/MainActivityTest.kt
androidApp/src/test/kotlin/io/github/tavantuan24/asalife/NavigationTest.kt
androidApp/src/test/kotlin/io/github/tavantuan24/asalife/OnboardingNavigationTest.kt
androidApp/src/test/kotlin/io/github/tavantuan24/asalife/OptionalProfileUiTest.kt
androidApp/src/test/kotlin/io/github/tavantuan24/asalife/QuestShopUiTest.kt
androidApp/src/test/kotlin/io/github/tavantuan24/asalife/RoomDecorUiTest.kt
androidApp/src/test/kotlin/io/github/tavantuan24/asalife/ScheduleNavigationTest.kt
androidApp/src/test/kotlin/io/github/tavantuan24/asalife/SettingsPrivacyUiTest.kt
androidApp/src/test/kotlin/io/github/tavantuan24/asalife/ShopInventoryUiTest.kt
androidApp/src/test/kotlin/io/github/tavantuan24/asalife/ShopNoEquipUiTest.kt
androidApp/src/test/kotlin/io/github/tavantuan24/asalife/Sprint1RenderTest.kt
androidApp/src/test/kotlin/io/github/tavantuan24/asalife/Sprint2CoreLoopComposeTest.kt
androidApp/src/test/kotlin/io/github/tavantuan24/asalife/Sprint2RenderTest.kt
androidApp/src/test/kotlin/io/github/tavantuan24/asalife/Sprint5GoldenTest.kt
androidApp/src/test/kotlin/io/github/tavantuan24/asalife/Sprint5UiTest.kt
androidApp/src/test/kotlin/io/github/tavantuan24/asalife/Sprint6GoldenTest.kt
androidApp/src/test/kotlin/io/github/tavantuan24/asalife/StartupUiTest.kt
androidApp/src/test/kotlin/io/github/tavantuan24/asalife/WelcomeUiTest.kt
androidApp/src/test/kotlin/io/github/tavantuan24/asalife/WearAndRoomRenderTest.kt
androidApp/src/test/kotlin/io/github/tavantuan24/asalife/fixtures/ComposeActions.kt
```

Also modify `scripts/required-tests.txt` and `scripts/verify.sh` together for required-name replacements, new required methods and higher count floors; update the current-IA/WP3 paragraphs in `README.md` during implementation. Historical sprint notes may stay historical. PNG operations are exhaustively defined in §8 and §9 under `androidApp/src/test/screenshots/`.

Read-only dependencies, with no edits planned: theme `Color.kt`, `Typography.kt`, `Dimensions.kt`, `Shapes.kt`, `Motion.kt`, `LegacyTheme.kt`, `AsaTheme.kt`; all existing `app/components/Asa*.kt`; `App.kt`, `AppContainer.kt`; Room entities/migrations/seeds; all domain use cases; Android notification/intent producers, MainActivity, overlay services; font binaries/notices; Gradle/version catalog. Existing `BubbleRoutes` values and notification extras remain valid and are normalized in the graph. No new dependency is needed.

## 4. API and behavior contracts

New implementation helpers are `internal`. The two serializable route objects and the four Home summary model types are public: the latter appear in the existing public HomeScreen API. Compose types come from the installed Compose/Material3; dates from kotlinx-datetime, Instant/Clock from kotlin.time. No new DI/service layer.

### 4.1. Navigation and hosts

```kotlin
// app/Routes.kt; append to existing objects
@Serializable data object Planner
@Serializable data object AsaCorner

// app/TabNavigation.kt
internal enum class AppTab { Today, SmallTasks, Planner, Corner }
internal enum class PlannerSection { Schedule, Alarms }
internal enum class CornerSection { Owned, Shop }

internal fun NavHostController.openTab(
    tab: AppTab,
    plannerSection: PlannerSection? = null,
    cornerSection: CornerSection? = null,
    inventoryCategory: ShopCategory? = null,
)

// app/AsaBottomBar.kt
@Composable internal fun AsaBottomBar(
    selected: AppTab,
    onSelect: (AppTab) -> Unit,
    modifier: Modifier = Modifier,
)

// app/PlannerHost.kt
@Composable internal fun PlannerHost(
    section: PlannerSection,
    onSectionChange: (PlannerSection) -> Unit,
    modifier: Modifier = Modifier,
    schedule: @Composable () -> Unit,
    alarms: @Composable () -> Unit,
)

// app/AsaCornerHost.kt
@Composable internal fun AsaCornerHost(
    section: CornerSection,
    onSectionChange: (CornerSection) -> Unit,
    modifier: Modifier = Modifier,
    owned: @Composable () -> Unit,
    shop: @Composable () -> Unit,
)
```

Canonical roots are existing `Home`, existing `Quests`, new `Planner`, new `AsaCorner`. Keep the existing `popUpTo<Home> { saveState = true }`, `launchSingleTop = true`, `restoreState = true` pattern in `openTab`. Selecting the current tab with no explicit section is a no-op. Saved back stacks retain scroll, section, filter and ViewModel state. This follows the existing Navigation 2 approach and [Android's multiple-back-stack APIs](https://developer.android.com/guide/navigation/backstack/multi-back-stacks); do not introduce another nav controller or a custom stack.

Store host choices in their root entry SavedStateHandle (`wp3.planner.section`, `wp3.corner.section`) with defaults Schedule and Owned. Unknown restored enum strings fall back safely. Retain the last selection across tab changes and activity/process saved-state recreation; no new Room setting is necessary. Host content gets separate `rememberSaveableStateHolder` keys for its sections so removing a section from composition preserves its scroll. Keep the existing native saveable scroll controls inside the legacy screens. Home and Quests each use `rememberScrollState`, which participates in the destination's saveable state.

Explicit shortcut/alias requests must override a previously restored section. `openTab` first navigates/restores the canonical root, then writes the requested section to that root's handle. For decorations, write a one-shot `wp3.corner.categoryRequest = ShopCategory.DECORATION.name`; when Inventory's ViewModel exists, call `selectCategory(code)` and remove the request. Do not confuse that request with an Inventory purchase/consume operation. Plain tab selection must not reset the section or category.

| Old route / caller | Canonical result |
| --- | --- |
| Home / `BubbleRoutes.HOME` | Existing Home; no duplicate entry |
| Quests / `BubbleRoutes.QUESTS` | Existing Quests, now Việc nhỏ |
| Schedule / Home `open_schedule` | Planner, Schedule section |
| Alarms / Home `open_alarms` / `BubbleRoutes.ALARMS` / existing alarm-list PendingIntent | Planner, Alarms section |
| Shop | AsaCorner, Shop section |
| Inventory / old `onOpenInventory` | AsaCorner, Owned section |
| House | AsaCorner, Owned, DECORATION filter; never HouseScreen |
| Chat | Existing Home and one existing sheet-open request |
| Settings / ProfileWizard / ProfileEditor / OverlayConsent | Preserve their current destinations and behavior |
| Ringing notification/full-screen entry | Existing ringing Activity/session; does not pass through the tab host |

Keep the legacy serializable destinations registered. An adapter uses `LaunchedEffect(entry.id)`, removes its own entry inclusively, and calls `openTab` with the explicit section; it must not remain beneath the destination and re-run on Back. If a cold/restored adapter has no Home base, retain its target as a saveable pending request in the graph and pass through the existing Startup/welcome decision before opening that root. Never create Home directly to bypass WP2's welcome gate. Internal callers use canonical helpers directly; adapters cover restored/external callers. Inspect every `navigate(Shop|Inventory|House|Schedule|Alarms|Chat)` and all bubble/notification requests before changing wiring.

The existing pending-request gate waits until Home exists after startup/welcome. Preserve this gate, consume a request only after its target is applied, and keep unknown bubble strings ignored. A Chat alias enqueues a `ChatOpenRequest` using the existing token mechanism; `chatLaunchToken` opens the sheet and consumes it once. Use `HomeChatViewModelKey` and the existing Home owner, preserving notification drafts and Settings' chat ViewModel lookup.

Back order: IME and sheet handlers first; legacy editor/consent Back next; at any canonical non-Home root, navigate to the existing Home with state saving; the next Back at Home exits. Register the root handler with the existing common `CloseOnBack` only while its root lifecycle is RESUMED, so a child dialog can win. Detail Settings Back returns to its invoking root. Embedded legacy top-bar Back goes to Home at its root; its existing editor/back-to-list behavior remains local. Thus Home → Alarms → Back returns directly Home; it does not require another intermediate empty hub.

Keep `app_nav_host` full-size and stationary as it is today. Every canonical root consumes scaffold content/system insets exactly once inside the destination, including Home. The opaque bottom bar takes physical space; remove Home's old additional bottom-chrome padding at the graph call. Existing detail destinations retain their single-inset `TabContent` behavior. Root bar state is determined by the canonical root, including either mounted host section; detail routes hide the bar as before. Test overlap and bounds, not just entry counts.

### 4.2. Shared quest state and presentation

Create exactly **one** `QuestsViewModel` scoped to the retained Home entry, keyed `wp3.dailyQuests`. Both Home and Quests obtain that same owner/key. The graph calls its `onResume` once when the app lifecycle is resumed and either Home or Quests is the visible root; `onPause` otherwise. Manage this with one graph-level effect, not competing destination effects. Keep the instance and command guard across tab switches and in-flight writes. This shares busy state, local date, attempt, confirmed results and error identity without another reward implementation.

```kotlin
// feature/quest/QuestPresentation.kt
internal fun questTitleResource(questId: String): StringResource?
@Composable internal fun questDisplayTitle(definition: QuestDefinition): String
internal fun suggestedQuest(
    quests: List<DailyQuest>,
    busyQuestId: String? = null,
    actionErrorQuestId: String? = null,
): DailyQuest?

// feature/quest/QuestRow.kt
@Composable internal fun QuestRow(
    quest: DailyQuest,
    busy: Boolean,
    enabled: Boolean,
    errorMessage: String?,
    onComplete: () -> Unit,
    modifier: Modifier = Modifier,
)
```

`questTitleResource` is the pure ID-to-Compose-StringResource lookup, returning null for unknown IDs, and is directly unit-testable. `questDisplayTitle` resolves `wake`, `start_day`, `personal_goal` to those approved resource strings; unknown IDs display their stored title safely. Do not rewrite `QuestSeeds`, persisted titles or chat context to change these two UI surfaces. `suggestedQuest` retains a busy/failed unfinished row first, then chooses the first incomplete, completable task in fixed order wake → start_day → personal_goal; unknown IDs follow by ID. Exclude completed/unclaimable tasks; a missing/invalid task is not invented. All-completed is distinct from empty or load failure.

Append `val actionErrorQuestId: String? = null` to `QuestsUiState.Content`. Keep `message`, busyQuestId, dailyEarned/dailyMaximum and the existing compatibility fields. Set error ID on a definite command failure, clear it when retrying that task or changing date, and clear stale messages on day/zone generation change. Keep the displayed attempt/date and `actionBusy` behavior intact. A result classified as an invalid command has the same inline error treatment; cancellation propagates. No string parsing decides whether a message is an error.

`QuestRow` uses `AsaCard`, `AsaPrimaryButton`, `AsaStatusMessage` and existing small glyph patterns. It contains a 24dp decorative task icon, title, one short explanation, subordinate reward and one action. At large fonts place the action below the text at full available width; titles and actions wrap without ellipsis. In a list, each row is its own decision region; Home presents only one such primary action. Completed rows have a check plus “Đã xong hôm nay”, with no large disabled CTA and no ring/“Đạt giới hạn” duplication. A genuine unclaimable-but-incomplete state explains “Việc này hiện chưa thể đánh dấu.” and offers no fake action.

Saving keeps the same button width and says “Đang lưu…”. Disable all competing task actions while a shared command is in flight. Failure leaves the row incomplete, shows “Chưa lưu được. Thử lại nhé.”, and an explicit “Thử lại” action invokes the same displayed quest/attempt/date contract. Definite success says “Xong rồi · +%1$s xu” only after the existing use case returns Awarded. AlreadyClaimed/DailyLimitReached synchronizes from Room and says “Đã xong hôm nay”; it never triggers another celebration. Use one polite result announcement; avoid announcing a static summary again on every recompose.

Quests heading is “Việc nhỏ hôm nay”; first summary is “Bạn đã làm %1$s/%2$s việc”, then the Vietnamese date, then rows. Keep `quest_today_coins` for the smaller earned/max text; do not add wallet balance to Home or Quests. Self-confirmation copy remains visible below the list. `QuestsScreen` keeps its existing Kotlin signature and callbacks.

### 4.3. Home summaries

```kotlin
// feature/home/HomeSummary.kt
sealed interface HomeUtilityState<out T> {
    data object Loading : HomeUtilityState<Nothing>
    data class Ready<T>(val value: T?) : HomeUtilityState<T>
    data object Error : HomeUtilityState<Nothing>
    data object Unsupported : HomeUtilityState<Nothing>
}
data class NextHomeAlarm(val alarmId: String, val triggerAt: Instant)
data class UpcomingHomeSchedule(
    val intervalId: String,
    val title: String,
    val startMinute: Int,
    val endMinute: Int,
    val happeningNow: Boolean,
)
data class HomeSummaryState(
    val snapshot: TimeSnapshot,
    val alarm: HomeUtilityState<NextHomeAlarm> = HomeUtilityState.Loading,
    val schedule: HomeUtilityState<UpcomingHomeSchedule> = HomeUtilityState.Loading,
)
internal fun nextHomeAlarm(alarms: List<Alarm>, snapshot: TimeSnapshot): NextHomeAlarm?
internal fun upcomingHomeSchedule(
    rules: List<ScheduleInterval>,
    snapshot: TimeSnapshot,
): UpcomingHomeSchedule?

// feature/home/HomeSummaryViewModel.kt
internal class HomeSummaryViewModel(
    profiles: ProfileRepository,
    alarms: AlarmRepository?,
    schedules: ScheduleRepository,
    time: TimeEnvironment,
    timeChanges: Flow<Unit>,
) : ViewModel() {
    val state: StateFlow<HomeSummaryState>
    fun onResume()
    fun onPause()
    fun retryAlarms()
    fun retrySchedule()
}

// feature/home/HomeUtilityCard.kt
@Composable internal fun HomeUtilityCard(
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    loading: Boolean = false,
    error: Boolean = false,
    onRetry: (() -> Unit)? = null,
)

// feature/home/VietnameseDate.kt
internal fun vietnameseDate(date: LocalDate): String
internal fun relativeVietnameseDate(date: LocalDate, today: LocalDate): String
```

`nextHomeAlarm` uses the same `NextTriggerCalculator.nextTrigger(hour, minute, weekdays, enabled, now, zone)` as the existing alarm list, chooses the earliest strictly future result, breaks ties by alarm ID, and ignores disabled/invalid alarms. It is a preview, not an exact-permission claim; do not write `scheduledTriggerAt`, invoke the scheduler or show “Đã đặt chính xác”. Missing alarm support in optional test/iOS containers returns Unsupported, not an eternal spinner or invented alarm.

`upcomingHomeSchedule` calls existing `segmentsOn(snapshot.localDate, rules)` including legacy dated/out-of-window/overnight rows; it must not apply `isFixedWeeklyTemplate` filtering. Pick the first still-running segment, otherwise the earliest segment starting later today; tie-break by start time and interval ID. End == current minute is finished, start == current minute is running. A segment ending 24:00 uses the existing `formatMinute`. An empty result says there is no upcoming schedule today; it does not pretend tomorrow is today. This is a read-only summary, not a change to the 06:00–22:00 creation rule.

The summary ViewModel observes alarms independently from profile-dependent schedules. Failure to initialize a schedule user or observe schedules must not erase an available alarm, and vice versa. Seed only through existing idempotent profile initialization if needed. Each retry restarts only its failed branch and is idempotent while loading. Never catch CancellationException as an error.

While Home is resumed, refresh one shared time snapshot on resume, a `timeChanges` event and each next civil-minute boundary using the injected clock and coroutine delay. Recompute against cached rows; do not restart database observations every minute. On pause cancel observers/ticker, retaining last state; resume takes a fresh snapshot immediately. No WorkManager, background timer, network or notification is added. Schedule and alarm updates each reproject against the latest snapshot. Quest dates continue to come from the existing LocalDayObserver/prepareDay path, not from a UTC display formatter.

`vietnameseDate(2026-11-10)` is “Thứ Ba, 10 tháng 11”; relative labels are “hôm nay”, “ngày mai”, otherwise weekday plus `dd/MM/yyyy`. All seven weekdays are fixed Vietnamese labels independent of host Locale. Compare LocalDates via calendar arithmetic, never instant + 24 hours. Format `HH:mm` with existing helpers. Keep zone IDs out of the default UI while all business calculations use the actual TimeEnvironment zone.

### 4.4. Home screen and character integration

Retain the existing public `HomeScreen` parameter list and append these parameters after `onChatLaunch`, preserving positional callers. The defaults are for source compatibility; graph and golden fixtures pass explicit loaded/error states.

```kotlin
// appended HomeScreen parameters
questsState: QuestsUiState = QuestsUiState.Loading,
onCompleteQuest: (String, String, LocalDate) -> Unit = { _, _, _ -> },
onRetryQuests: () -> Unit = {},
summaryState: HomeSummaryState? = null,
onRetryAlarmSummary: () -> Unit = {},
onRetryScheduleSummary: () -> Unit = {},
onOpenCorner: () -> Unit = {},

// appended AsaCharacterStage parameters; existing defaults/callers unchanged
stageHeight: Dp? = null,
showDialogue: Boolean = true,
```

The four summary model types are public so this additive HomeScreen API compiles across modules. Keep projection functions and the summary ViewModel internal; do not reduce HomeScreen visibility or expose navigation internals.

Home layout is one vertical scroll container: greeting/settings → bounded character → dialogue on an opaque surface → “Nhắn Asa” secondary action → suggested task/all-done message → alarm shortcut → schedule shortcut. Keep shortcuts separate rows at both target widths, avoiding two cramped cards. On the normal 411dp fixture the character starts around 40% of useful content height; it can shrink when viewport or font size demands. At 360×640 and/or 200%, put task and utilities before the reduced character region so useful controls come first; chat stays near the reduced region and remains reachable by scrolling. The compact condition is `fontScale >= 1.6f || usefulHeight < 600.dp`, where usefulHeight excludes status/navigation/tab chrome. Do not shrink type to fit artwork.

Normal region height is `(usefulHeight * 0.40f).coerceIn(200.dp, 320.dp)`; compact is `120.dp`. The original character is fitted inside that region with an 8dp bottom safe gap and no negative offset into the tab bar. Retain existing equipment/decorations and sprite scaling helpers. Pass `stageHeight` to the current non-immersive sprite stage and `showDialogue = false`; its default 420/220dp behavior and dialogue remain unchanged for non-Home callers. Draw exactly one external `DialogueBubble` or the short greeting line on an opaque surface, rather than also drawing its stage copy. No important text overlays room art.

Keep the current `CharacterSlot` availability, session-failure guard, failure callback and renderer preference. Bound the Live2D lambda in the same region and preserve aspect ratio via its existing implementation. On a failure, show the existing sprite path immediately. No shader/model/rig change. Evaluate motion as app/root RESUMED, not reduced-motion, region actually visible, and chat closed. Scroll visibility can use `onGloballyPositioned` bounds intersected with the viewport; a wholly off-screen stage must not animate. Feed that result to both sprite and `Live2DHomeRequest`. Reuse `rememberReducedMotion` and existing duration-scale behavior, without introducing a motion library.

Keep settings labelled and visible in the header (`open_settings`). For an unnamed profile say “Chào bạn”; a confirmed name says “Chào %1$s”, wraps and preserves combining characters. Remove the obsolete profile-incomplete banner from Home presentation; Settings/ProfileEditor continue to provide optional editing. Keep existing Home parameters for source compatibility but do not use profile incompleteness to interrupt WP3.

`HomeUtilityCard` has readable title/body and a single labelled secondary/text action; errors add a separate retry button with a non-overlapping target. Its container has no additional click action. Enforce paired presence of actionLabel/onAction, as AsaEmptyState already does; an unsupported utility supplies neither. Loading keeps the title/action available and uses “Đang đọc báo thức…” or “Đang đọc lịch…”, without fabricating a time. Empty alarm copy/action is “Chưa có báo thức” / “Đặt báo thức”; empty schedule is “Hôm nay chưa có lịch sắp tới” / “Thêm lịch”. These actions open the correct existing section in one tap; opening a particular editor remains WP4. Ready alarm text is “Báo thức tiếp theo · 07:00 ngày mai”; schedule is “Sắp tới · 08:30 — Học” or “Đang diễn ra · …”. Summary failure stays in its card and never replaces the whole Home.

Preserve `home_root`, `asa_character`, `asa_motion`, expression/decor/equipment tags, `asa_bubble`, `open_alarms`, `open_schedule`, `open_settings`, `quest_<id>`, `complete_<id>` and `quest_today_coins`. New tags are `home_scroll`, `home_greeting`, `home_character_region`, `home_chat`, `home_suggestion`, `home_all_done`, `home_alarm_summary`, `home_schedule_summary`, `tab_schedule`, `tab_corner`, `planner_schedule`, `planner_alarms`, `corner_owned`, `corner_shop`, `quest_error_<id>` and `quest_done_<id>`. Retain `tab_home`/`tab_quests`; remove app use of `tab_shop`, `tab_house`, `home_menu` and `chat_fab`. Home need not retain a direct Inventory shortcut: `onOpenInventory` stays compatible, while the all-done secondary CTA calls `onOpenCorner`.

## 5. Tokens, dimensions and strings

### 5.1. Colors: reuse the WP1 values exactly

Read normal Material roles from `MaterialTheme.colorScheme`, extensions from `AsaDesign.colors`. All listed values are opaque RGB unless alpha is stated. The status tuple is **foreground / onForeground / container / onContainer**.

| Role | Light | Dark |
| --- | --- | --- |
| background | `#FAF8FC` | `#17131D` |
| surface | `#FFFFFF` | `#211B29` |
| surfaceRaised / surfaceVariant | `#F0EBF6` | `#2C2535` |
| onBackground / onSurface | `#292332` | `#F5EFF8` |
| onSurfaceVariant | `#655C70` | `#C4B9CE` |
| outline | `#887B96` | `#988BA5` |
| divider / outlineVariant | `#DED7E6` | `#483F52` |
| primary / onPrimary | `#6F5AA8` / `#FFFFFF` | `#D4C4FF` / `#351F63` |
| primaryContainer / onPrimaryContainer | `#E6DEFF` / `#241448` | `#493769` / `#EDE4FF` |
| secondary / onSecondary | `#9A4565` / `#FFFFFF` | `#F2B7CE` / `#52243A` |
| secondaryContainer / onSecondaryContainer | `#F8E2EC` / `#54233A` | `#512F40` / `#FFDCE9` |
| success tuple | `#256C51 / #FFFFFF / #E2F2E9 / #256C51` | `#9CDBB8 / #123828 / #193D2D / #9CDBB8` |
| warning tuple | `#805200 / #FFFFFF / #FFF0CF / #805200` | `#F0CC83 / #3D2C0B / #43331A / #F0CC83` |
| error tuple | `#AA3346 / #FFFFFF / #FCE4E8 / #631D2A` | `#FFB2BD / #601422 / #4B2330 / #FFD9DE` |
| info / Material tertiary tuple | `#285C90 / #FFFFFF / #E4EFFB / #285C90` | `#ACCDF5 / #10324F / #23374D / #ACCDF5` |
| semantic scrim | black, alpha `0.32` | black, alpha `0.48` |

The semantic scrim differs from the Material ColorScheme's opaque `scrim`; do not interchange them. WP3 does not add a room scrim. Navigation is opaque surface, selected indicator primaryContainer with primary check/border, selected label onSurface, unselected label/icon onSurfaceVariant. Host selectors reuse AsaChoiceChip's primaryContainer/onPrimaryContainer, surface/onSurface, outline and 2dp selected border. No translucent navigation background.

Error uses the error tuple, completion the success tuple, loading/neutral guidance the info tuple. Pink remains the dialogue/accent family, not an error signal. Divider is decorative, never the sole control boundary. Reuse existing black primary ripple / white neutral ripple and WP1 focus/disabled compositing; do not add an untested default white ripple over the light primary button.

### 5.2. Type and geometry

These values are identical in light and dark. Font size and line height are sp, and must honor actual platform font scaling.

| Use / existing Material role | Size / line | Weight |
| --- | --- | --- |
| Page / headlineMedium | 26 / 34sp | 600 |
| Section / titleLarge | 20 / 28sp | 600 |
| Task title / titleMedium | 18 / 26sp | 600 |
| Minor title / titleSmall | 16 / 24sp | 500 |
| Body / bodyLarge | 16 / 24sp | 400 |
| Supporting / bodyMedium | 14 / 21sp | 400 |
| CTA / labelLarge | 15 / 22sp | 600 |
| Tab label / labelMedium; caption / bodySmall | 12 / 18sp | 500 |
| Existing clock role, unchanged | 56 / 64sp | 500 |

Letter spacing remains 0sp; no synthetic weight; no all-caps labels, text auto-shrink or critical-action ellipsis. Do not enable tabular numerals without checking glyph support; WP1 deliberately leaves unsupported font features off.

Reuse `AsaSpacing` 4/8/12/16/24/32dp, `AsaSizes` touch 48dp, primary min-height 56dp, control min-height 48dp, icon 24dp, check 18dp, border 1dp, selected/focus border 2dp. Reuse button padding 20×12dp, chip padding 12×8dp, screen/card padding 16dp, group gap 24dp, related-row gap 8–12dp. Shapes remain button 16dp, field 14dp, card 20dp, sheet top 28dp, pill chip. Elevations remain card 0dp, raised 1dp, floating 3dp, sheet 8dp; WP3 navigation/hosts use 0dp and zero tonal elevation.

New `app/theme/Wp3Layout.kt` API (same values in both modes):

```kotlin
internal object Wp3Layout {
    val tabMinHeight: Dp = 80.dp
    val tabChromeHeight: Dp = 44.dp // icon plus vertical space
    val tabLabelTwoLines: TextUnit = 36.sp
    val heroMinHeight: Dp = 200.dp
    val heroMaxHeight: Dp = 320.dp
    val compactHeroHeight: Dp = 120.dp
    val compactUsefulHeight: Dp = 600.dp
    val heroBottomGap: Dp = 8.dp
    const val heroFraction: Float = 0.40f
    const val compactFontScale: Float = 1.6f
}
```

Navigation item content min-height is `max(80.dp, 44.dp + with(density) { 36.sp.toDp() })`, plus the system bottom inset once. Labels have up to two natural lines, no ellipsis, always visible. At 200% the line budget grows with actual scaled sp; do not cap fontScale. Retain 48dp minimum width/height for each hit region even in a short viewport. Use Material NavigationBarItem semantics with selected state plus a visible check on the selected icon. Decorative glyphs have no separate spoken description; the label names the tab once. Host chips wrap in a FlowRow rather than forcing a fixed-height horizontal strip.

Motion tokens already exist at 100/140/180/220/260/800ms with cubic bezier `(0.2, 0, 0, 1)`. WP3 adds no new motion effect; reuse the existing navigation/character behavior, suppressing transitions when reduced motion is enabled. No coin-flight effect or mandatory celebration delay.

### 5.3. Exact Vietnamese copy

Add resources with the `wp3_` prefix; placeholders use Compose resource formatting. Keep existing unrelated strings intact.

| Key | Value |
| --- | --- |
| existing `tab_home`, existing `tab_quests` | `Hôm nay`, `Việc nhỏ` |
| `wp3_tab_schedule`, `wp3_tab_corner` | `Lịch`, `Góc Asa` |
| `wp3_planner_schedule`, `wp3_planner_alarms` | `Lịch trình`, `Báo thức` |
| `wp3_corner_owned`, `wp3_corner_shop` | `Đồ của mình`, `Cửa hàng` |
| `wp3_greeting`, `wp3_greeting_named` | `Chào bạn`, `Chào %1$s` |
| `wp3_chat`, `wp3_settings` | `Nhắn Asa`, `Cài đặt` |
| `wp3_suggestion`, `wp3_complete` | `Một việc nhỏ cho hôm nay.`, `Mình làm xong rồi` |
| `wp3_quests_title`, `wp3_quests_progress` | `Việc nhỏ hôm nay`, `Bạn đã làm %1$s/%2$s việc` |
| `wp3_quest_wake`, `wp3_quest_start_day`, `wp3_quest_personal_goal` | `Bắt đầu ngày mới`, `Bắt đầu buổi học hoặc làm`, `Xong một mục tiêu của bạn` |
| `wp3_quest_wake_hint`, `wp3_quest_start_day_hint`, `wp3_quest_personal_goal_hint` | `Đánh dấu khi bạn đã thức dậy.`, `Bắt đầu một chút cũng được.`, `Một mục tiêu do bạn tự chọn.` |
| `wp3_reward`, `wp3_saving`, `wp3_awarded` | `+%1$s xu`, `Đang lưu…`, `Xong rồi · +%1$s xu` |
| `wp3_done`, `wp3_action_error`, `wp3_unavailable` | `Đã xong hôm nay`, `Chưa lưu được. Thử lại nhé.`, `Việc này hiện chưa thể đánh dấu.` |
| `wp3_self_report` | `Bạn tự đánh dấu khi đã làm xong. AsaLife không theo dõi hoạt động của bạn.` |
| `wp3_all_done`, `wp3_open_corner` | `Hôm nay xong rồi. Bạn nghỉ một chút cũng được.`, `Xem Góc Asa` |
| `wp3_day_changed` | `Sang ngày mới rồi. Việc nhỏ đã được làm mới.` |
| `wp3_tasks_empty`, `wp3_tasks_load_error` | `Chưa đọc được danh sách việc nhỏ.`, `Chưa đọc được việc nhỏ trên máy.` |
| `wp3_alarm_loading`, `wp3_schedule_loading` | `Đang đọc báo thức…`, `Đang đọc lịch…` |
| `wp3_alarm_empty`, `wp3_alarm_create` | `Chưa có báo thức`, `Đặt báo thức` |
| `wp3_schedule_empty`, `wp3_schedule_create` | `Hôm nay chưa có lịch sắp tới`, `Thêm lịch` |
| `wp3_alarm_next`, `wp3_schedule_next`, `wp3_schedule_now` | `Báo thức tiếp theo · %1$s %2$s`, `Sắp tới · %1$s — %2$s`, `Đang diễn ra · %1$s — %2$s` |
| `wp3_alarm_error`, `wp3_schedule_error` | `Chưa đọc được báo thức trên máy.`, `Chưa đọc được lịch trên máy.` |
| `wp3_alarm_unsupported` | `Thiết bị này chưa hỗ trợ báo thức.` |
| `wp3_open_alarms`, `wp3_open_schedule` | `Xem báo thức`, `Xem lịch` |
| `wp3_tab_selected`, `wp3_tab_unselected` | `Đang chọn`, `Chưa chọn` |

Reuse the existing “Thử lại” resource. Do not change dialogue pools outside this WP; new Home static text uses the approved tone. Unsupported alarm summary has no misleading “Đặt báo thức” action; show neutral explanation and retain other utilities. No unrelated notification/bubble copy refresh is included.

## 6. Assets and size

Reuse, do not download again during normal implementation/build. [Pinned upstream metadata](https://raw.githubusercontent.com/google/fonts/c13390277dfb1fcc7415d84ef7ef9cfc1e52f8c1/ofl/bevietnampro/METADATA.pb) identifies Be Vietnam Pro, OFL and the selected 400/500/600 faces. The authoritative local inventory is [SOURCE.md](../../third_party/fonts/be-vietnam-pro/SOURCE.md).

Recovery source base: `https://raw.githubusercontent.com/google/fonts/c13390277dfb1fcc7415d84ef7ef9cfc1e52f8c1/ofl/bevietnampro/`. If a file is missing, fetch that exact revision outside the build, with `curl --fail --location`, and verify the following bytes/hash before restoring it. Do not use Google Fonts CSS/network font loading, moving main, variable fonts, new weights, or subsetting that drops Vietnamese combining marks.

| Upstream suffix → local path | Bytes | SHA-256 |
| --- | ---: | --- |
| `BeVietnamPro-Regular.ttf` → `shared/src/commonMain/composeResources/font/be_vietnam_pro_regular.ttf` | 132948 | `cd1ef6e9d7db28ad5cdb88a65ccbe693870e60d340b791f349d248342b4fe4c3` |
| `BeVietnamPro-Medium.ttf` → `shared/src/commonMain/composeResources/font/be_vietnam_pro_medium.ttf` | 135980 | `b60832bfa0fcd015158112c64d7e3fdad3b0c6287d1823f85a3103636e845268` |
| `BeVietnamPro-SemiBold.ttf` → `shared/src/commonMain/composeResources/font/be_vietnam_pro_semibold.ttf` | 136736 | `bd8e27eb02720b9d91e59e4f10a90878643219f25ce6a8d9a4f06a8a88d3bb71` |
| `OFL.txt` → `third_party/fonts/be-vietnam-pro/OFL.txt` and `shared/src/commonMain/composeResources/files/licenses/be_vietnam_pro/OFL.txt` | 4397 each | `6b7f8f73609a25ea78c891e34cf37b06f8a676b7ea986e941e43b009110f2a85` |

The runtime font payload is 405664 bytes (~396.2 KiB), plus one packaged 4397-byte OFL: 410061 bytes (~400.5 KiB) before ZIP compression. These bytes already ship after WP1, so **WP3 adds zero font-asset bytes**. Actual compressed APK delta is measured from before/after APKs and recorded separately; do not claim raw size equals compressed increase. New goldens affect repository size, not APK size.

Existing `rememberBeVietnamProFontFamily()` loads `Res.font` weights; `createAsaTypography(fontFamily)` maps all Material roles. Keep `AsaV2Theme(useSystemFont = true)` as the explicit diagnostic/platform fallback and the platform font resolver's missing-glyph fallback. Test NFC/NFD Vietnamese and mixed Việt–English. Do not silently swap font files or add an online downloader to recover a broken bundled resource.

Reuse room, sprite, equipment and icon assets. Reuse Home/Quests/Shop art for the corresponding roots, `CalendarGlyph` for Lịch, and the existing public `CheckGlyph` from `HomeGlyphs.kt` for selected/completed marks. No image generation, new icon pack or UI library. Keep original art/Live2D/font notices and APK whitelist checks.

## 7. Accessibility and observable behavior

- Every action has a real minimum 48×48dp layout region, including settings, chat, utility/retry buttons, host chips and all tabs. Avoid depending on invisible hit slop, which can overlap neighbors. Measure unclipped bounds and adjacent intersections. This matches [Compose accessibility defaults](https://developer.android.com/develop/ui/compose/accessibility/api-defaults).
- Navigation/host selection has semantics and a visible check/shape difference in addition to color. Task completion has check plus text. Errors have icon plus text. Decorative room/glyphs do not become separate TalkBack stops.
- The character remains one actionable semantics node using the existing action-oriented `asa_tap_action` plus equipment/state description, not a collection of duplicated image announcements. Preserve meaningful decoration descriptions used by existing tests.
- Headings use heading semantics. Read order follows layout order, including compact Home order. One result/error uses one polite announcement; art frames never announce repeatedly. Moving to another suggestion after a successful save must leave focus at a stable task-result location rather than dropping to the top of the screen.
- Check font scales 100/130/160/200%; at both widths no tab/CTA is ellipsized, clipped or off the horizontal viewport. Vertical content may scroll, and every action must scroll fully above the fixed bar. A screenshot of the top alone cannot prove lower controls work.
- Maintain existing chat keyboard/Back/inset mechanism, explicit close, retained draft and stop-speech callback. Open only on the user's action or an existing valid pending request. No send/network/permission side effect from merely displaying Home or its summaries.
- Keep text on opaque surfaces. Test ordinary text at ≥4.5:1, control boundaries/check/focus at ≥3:1. Use the stricter text ratio even for large Home titles. Existing disabled controls are an explicit inactive-state exception; never style an enabled action like disabled text.

## 8. Existing tests and golden migration

Start implementation with a clean pre-change `bash scripts/verify.sh` run and save its three-zone counts/evidence. Record that baseline before changing required method names or images. No build is required for this planning-only run.

### 8.1. Behavior assertions that intentionally change

Replace old Home readiness with `home_root` plus `home_greeting`/loaded suggestion. Use `home_chat`, not `chat_fab`; use labelled direct utility/settings actions without opening `home_menu`. Task titles resolve from IDs even when fixtures contain old seeded text. Keep gift, balance, ownership, equipment, idempotency, consent, alarm and lifecycle assertions.

Rename the obsolete specifications below and update their fully-qualified `class|method` entries in `scripts/required-tests.txt` and any bare names in `scripts/verify.sh` in the same commit. Other stable method names can remain when they still describe their behavior.

| Class | Old method | Replacement method |
| --- | --- | --- |
| ScheduleNavigationTest | `overflow_opensTheFixedWeek_andTheBottomBarHasNoScheduleTab` | `homeShortcut_opensScheduleInsideTheLabelledPlannerTab` |
| Sprint5UiTest | `home_hasNoGreetingOrBalance_andChatFabOpensALocalSheet` | `home_hasGreetingAndLabelledChat_andOpensTheExistingSheet` |
| Sprint5UiTest | `homeMenu_opensInventoryAlarmsAndSettingsByDescription` | `homeLabelledActions_openPlannerCornerAndSettings` |
| Sprint5UiTest | `balance_isOnShopAndInventory_andAbsentFromHomeQuestsAndHouse` | `balance_isOnCornerContent_andAbsentFromTodayAndSmallTasks` |
| Sprint5UiTest | `questRing_isOnlyEmptyOrDone_andNeverShowsAPercent` | `completedQuest_usesOneCheckAndLabel_withoutRingOrDisabledCta` |
| HomeLive2DSlotUiTest | `live2dBranch_keepsMenuFabAndCharacterTag` | `live2dBranch_keepsLabelledActionsAndBoundedCharacter` |
| NavigationTest | `inventoryFromHomeAndShop_backReturnsToInvokingScreen` | `ownedAndShop_shareCornerRoot_andBackReturnsHome` |
| Sprint5GoldenTest | `homeMenuOpen_matchesGolden` | `homeLabelledUtilities_matchesGolden` |
| Sprint5GoldenTest | `housePlaceholder_matchesGolden` | `houseCompatibilityRoute_showsOwnedDecorationsGolden` |

Do not retain names claiming “no Schedule tab”, “no greeting” or placeholder behavior while asserting the opposite. The two replacement golden methods verify the actual replacement surface and continue to exist; do not just delete tests to raise counts elsewhere. Existing `NavigationTest.fourTabs_showVietnameseScreensWithoutDuplicateEntries`, state/Back/insets tests, core-loop flows and bubble route tests now traverse canonical roots. Settings/alarms tests still exercise their original product behavior through the new entry points. Existing WP2 tests prove welcome/profile behavior remains intact with the new Home readiness marker.

### 8.2. Existing PNGs expected to change

Re-record **only these existing images**, after reviewing the intentional V2 Home/Quests layout and fixture theme changes. Keep their existing fixture dimensions; new realistic fixtures supplement them.

| Owner | PNG paths relative to `androidApp/src/test/screenshots/` |
| --- | --- |
| AsaRenderTest | `home_light.png`, `home_light_large_font.png`, `home_dark_large_font.png` |
| Sprint1RenderTest | `quests_light.png`, `quests_dark.png`, `home_outfit_light.png`, `home_outfit_dark.png` |
| Sprint2RenderTest | `s2_home_bubble_light.png`, `s2_home_bubble_dark_large_font.png`; `s2_asa_{idle,happy,sleepy,talking,celebrating}_{light,dark}.png` (all ten) |
| WearAndRoomRenderTest | `s2_glasses_only_{light,dark}.png`, `s2_beret_glasses_{light,dark}.png`; `s2_room_decor_{0,3,5}.png` and `s2_room_decor_{0,3,5}_dark.png` (all six) |
| Sprint5GoldenTest | `s5_home_collapsed_light.png`, `s5_home_collapsed_dark.png`, `s5_home_large_font.png`, `s5_home_chat_sheet.png`, `s5_quests_cards_light.png`, `s5_quests_cards_dark.png`, `s5_quests_cards_large.png` |
| Sprint6GoldenTest | `s6_home_live2d_placeholder.png` |

Brace lists above denote exactly those expanded filenames, not arbitrary globs. This is **37 existing PNGs**. The s5 chat image changes the underlying Home/bar only; its sheet keeps legacy theme/layout. Remove the duplicated test-only `TranslucentTabs` fixture and use the production AsaBottomBar in those Home samples.

Retire `s5_home_menu_open.png` and `s5_house_placeholder.png` because their behavior is intentionally removed. The replacement methods capture `wp3_home_utilities_411x891_light_fs100.png` and `wp3_house_alias_411x891_light_fs100.png`, respectively; there is no live fixture of a removed menu/placeholder. Keep traceability in the implementation review so the absence is intentional.

All other existing PNGs must remain byte-identical, including WP1/WP2, standalone expression sheets (`asa_expressions_*`), Shop/Inventory/Eating, alarm/consent/ringing, schedule/AI sheet, overlay/bubble and Settings goldens. `AsaCharacterStage` additive defaults must not restyle Inventory. RoomDecorUiTest is behavioral; it has no additional golden to refresh. If any image outside this allowlist changes, diagnose theme/inset/resource leakage before considering another baseline. Do not bulk-accept the full recording output.

## 9. New tests and screenshot fixtures

### 9.1. Shared unit tests: 26 additional methods

All new unit tests use the existing coroutine-test and fake-clock patterns. Keep the existing real-file reward tests as the transaction authority.

| File/class | Exact new method names and assertions |
| --- | --- |
| HomeSummaryTest (9) | `nextAlarm_ignoresDisabledAndInvalidRows`; `nextAlarm_choosesEarliestAndBreaksTiesById`; `nextAlarm_usesExistingDstAndWeekdayRules`; `schedule_prefersRunningThenUpcomingToday`; `schedule_exactStartAndEndHaveDefinedBoundaries`; `schedule_preservesDatedOutsideWindowAndOvernightRows`; `schedule_honorsExceptionsAndDoesNotInventTomorrow`; `sameInstant_usesEachActualLocalDay`; `summaryProjection_neverWritesOrSchedules` |
| HomeSummaryViewModelTest (7) | `alarmFailure_doesNotEraseScheduleOrProfile`; `scheduleFailure_doesNotEraseAlarm`; `retry_restartsOnlyFailedBranchOnce`; `resumeAndMinuteBoundary_recomputeCachedRows`; `timeZoneChangeAndMidnight_refreshWithoutRecreatingHome`; `pauseAndCancellation_stopWorkWithoutShowingError`; `unsupportedAlarm_doesNotBlockOtherContent` |
| VietnameseDateTest (4) | `weekdays_areVietnameseRegardlessOfHostLocale`; `relativeDate_usesLocalCalendarAcrossDst`; `yearAndMonthBoundaries_keepUnambiguousLabels`; `clockLabel_keepsLeadingZeros` |
| QuestPresentationTest (4) | `seededIds_showApprovedCopyWithoutChangingDefinitions`; `suggestion_keepsBusyOrFailedTaskThenUsesStableOrder`; `completedAndUnclaimableTasks_areNotSuggested`; `unknownIds_keepStoredTitleAndStableFallbackOrder` |
| AsaColorContrastTest additions (2) | `wp3NavigationAndUtilityPairs_lightAndDark_meetContrast`; `wp3TaskErrorAndCompletionPairs_lightAndDark_meetContrast` |

Contrast additions use existing `contrastRatio`/`composite` helpers and the actual palette fields: tab labels/icons on opaque surface; selected check/border on primaryContainer; chip states; utility body/action on surface and raised surface; task reward/supporting text, success/error text/glyphs and their containers; pressed/focused composites with installed ripple alpha. Assert ≥4.5 for text, ≥3 for checks/borders. Existing tests already cover most base tokens; add actual WP3 combinations rather than another copied palette table. Assert bar/background alpha is 1 in UI tests. Screenshots alone do not establish contrast.

Add assertions to existing QuestsViewModel tests for row error attribution, clear-on-new-day and no success/celebration before a confirmed write; preserve tests for held writer, rapid taps, DST/local-midnight and generation changes. File-database tests verify a claim made from either UI remains single on reopen and when an alarm has already claimed wake; do not change domain behavior to meet a UI expectation.

### 9.2. New app/UI tests: 23 additional methods

Use Robolectric SDK 36, the existing test application/database fixtures, real Compose semantics and the production graph where navigation is under test. Do not simulate navigation by swapping local enum state in a screenshot fixture.

| Class | Exact method names |
| --- | --- |
| Wp3NavigationUiTest (10) | `fourRoots_haveAlwaysVisibleVietnameseLabelsAndSelection`; `repeatedTabAndShortcutTaps_keepOneCanonicalEntry`; `tabSwitch_restoresRealScrollAndHostSections`; `rootBack_returnsHomeThenExits`; `homeAlarmAndScheduleShortcuts_overrideRestoredSectionInOneTap`; `legacyShopInventoryAndHouse_routesSelectCorrectCornerContent`; `legacyChat_opensHomeSheetOnceAndPreservesDraft`; `bubbleAndNotificationEntries_waitForWelcomeAndConsumeOnce`; `activityAndSavedStateRecreation_restoreRootSectionAndScroll`; `hostBoundsAndSystemInsets_remainStableWithoutCharacterOverlap` |
| Wp3TodayUiTest (7) | `sharedTaskCommand_blocksRapidHomeAndListClaims`; `utilityFailure_keepsOtherCardsAndCharacterUsable`; `loadingAndAllDone_doNotInventRewardsOrTimes`; `fontScalesAndLongNames_keepActionsInsideViewport`; `touchTargets_are48DpAndDoNotOverlap`; `reducedMotionOffscreenAndChat_pauseCharacterButKeepFeedback`; `homeDisplayAndChatOpen_doNotRequestPermissionsOrSendNetwork` |
| Wp3QuestsUiTest (6) | `progressAndVietnameseDate_precedeSubordinateCoins`; `saving_keepsWidthAndExposesOneBusyState`; `completedRow_hasCheckTextAndNoLargeDisabledAction`; `saveFailure_keepsAttemptAndOffersExplicitRetry`; `midnightAndZoneChange_refreshBothSurfacesWithoutDuplicateReward`; `largeTextAndTalkBackSemantics_keepAllRowsAndActionsReachable` |

Real-scroll restoration assertions compare scroll offsets or a tagged visible row before/after switching, not just an arbitrary SavedStateHandle marker. Repeated route tests check the active stack and restored state after several cycles, not only one click. Recreation tests restore a captured saved-state owner as well as activity recreation; do not call activity recreation proof of an OS process kill. Device QA covers the latter.

Geometry/text assertions iterate 360×640 and 411×891, light/dark, fontScale 1.0/1.3/1.6/2.0 where relevant. Use GetTextLayoutResult to check every critical label has no ellipsized line, no horizontal overflow and no clipped height; use the existing WP1 test helpers/patterns. Inspect unmerged semantics and actual paint bounds for the WP1 loading label, which uses drawn text, rather than assuming a Text node always exists. Scroll each below-fold action into view and assert its unclipped bounds above the bar. Assert `Role.Tab`/selected, chip role/selected, a visible check node, heading semantics and one action label. Actual TalkBack traversal remains a device check.

### 9.3. New Roborazzi matrix: 14 additional methods

`Wp3Fixtures.kt` follows WP1/WP2 render-host conventions: SDK 36, `@GraphicsMode(NATIVE)`, `RenderHostApplication`, explicit `vi-VN`, mdpi and exact-size captured root `wp3_sample`. Restore locale, qualifiers, font scale and animator settings after every test. Re-key content for each case to reset scroll and remembered failures. Use an injected fixed clock/zone for pixels, no live Room/network/GL or random IDs, sprites synchronously loaded by the existing render fixture. Native GL is represented by an explicitly labelled fake slot only in the fallback test; never treat it as a Cubism capture.

Define `Wp3Viewport(widthDp: Int, heightDp: Int)`, `Wp3Compact = (360,640)` and `Wp3Wide = (411,891)`. Each capture validates decoded pixel dimensions; at mdpi they equal dp dimensions. Reserve simulated status bar 24dp and system bottom inset 24dp, and draw the production bar. The captured root is the whole fixed viewport; measure usable content after these insets/bar. No 1200/1600dp fixture substitutes for the new cases.

Frozen data: `2026-11-10T00:00:00Z` in `Asia/Saigon` (Tuesday 07:00), user `wp3-user`, confirmed name “Nguyễn Thảo Uyên”, initial wallet 50, attempts `wp3-wake-1`/`wp3-start-1`/`wp3-goal-1`, date `2026-11-10`; titles map by seed ID. Enabled next alarm 07:00 on Wednesday and one disabled earlier alarm; schedule Study “Học” 08:30–11:30 Tuesday, plus a later Work row. All-done wallet 150 and claims 30/20/50 are persisted-result fixture values, not an extra gift. Error fixture keeps the unclaimed attempt and original balance; saving fixture keeps that attempt, busy ID wake and unchanged coins. Midnight fixture advances to Wednesday via the injected local date. Also test NFD name `Nguye\u0302\u0303n Tha\u0309o Uye\u0302n` and long mixed “Nguyễn Thảo Uyên · Design review” in UI assertions.

Filename grammar is `wp3_<specimen>_<width>x<height>_<light|dark>_fs<100|200>_<top|action|bottom>.png`, except the two exact replacement PNG names in §8.2. A screenshot of an action/bottom anchor is captured **after** scrolling it fully into view. Reuse production components; no separate fake tab implementation.

| Method | Cases captured |
| --- | --- |
| `home_360_100_lightAndDark` | first_day at top and suggestion action; both themes |
| `home_360_200_lightAndDark` | first_day at top and suggestion action; both themes |
| `home_411_100_lightAndDark` | first_day at top and suggestion action; both themes |
| `home_411_200_lightAndDark` | first_day at top and suggestion action; both themes |
| `homeAllDone_360And411_200_lightAndDark` | all_done with recognition and secondary Corner action |
| `homeUtilityStates_360And411_200_lightAndDark` | utilities_empty, alarm_error, schedule_error; each utility/bottom anchor |
| `homeTaskError_360And411_200_lightAndDark` | task_error at retry action; other utility remains loaded |
| `quests_360_100_lightAndDark` | pending list top and bottom/self-confirmation |
| `quests_360_200_lightAndDark` | pending list top and bottom/self-confirmation |
| `quests_411_100_lightAndDark` | pending list top and bottom/self-confirmation |
| `quests_411_200_lightAndDark` | pending list top and bottom/self-confirmation |
| `questStates_360And411_200_lightAndDark` | saving, completed, save_error, empty, load_error, day_changed; anchor relevant action/result |
| `navigationHosts_360And411_200_lightAndDark` | production bottom bar for all four selected roots; planner Alarms selected; Corner Owned/DECORATION selected; existing body content stays legacy |
| `fallbackAndReducedMotion_360_200_lightAndDark` | system_font and sprite_after_live2d_failure, motion disabled, visible result and actionable controls |

Home's base suite also checks loaded data/error states through behavior tests, and a deterministic loading panel is included in `homeUtilityStates` as `utilities_loading` at both widths/themes. In matrix rows containing several states, every named state has a distinct filename. Fixture loops must not overwrite one image with another. Inspect image metadata and compare counts against the matrix before review.

### 9.4. Counts and commands

The named new suites add **26 shared + 37 app methods** (23 UI + 14 golden), independent of additional assertions/methods in old suites. Old behavior replacements are one-for-one. Therefore the minimum increase over the current enforced floor is **388 shared / 250 app per zone**. At preflight, record actual totals; implementation acceptance requires at least preflight actual +26/+37, with no removed/skipped coverage. Raise `verify.sh` floors to those measured totals when higher than 388/250. Never reduce a current floor, the original ≥324/≥162 guarantee, the three zones, required pair checks, or zero failures/errors/skips. Add all named new methods to `required-tests.txt` using exact class/method pairs.

After source/fixture/behavior assertions pass, deliberately record using the exact README procedure:

```bash
./gradlew --no-daemon :androidApp:testDebugUnitTest -PtestTz=UTC -Proborazzi.test.record=true --rerun-tasks
```

Review the PNG diffs visually, check changed names against §8.2, and run verification without record mode:

```bash
./gradlew --no-daemon :androidApp:testDebugUnitTest -PtestTz=UTC --rerun-tasks
bash scripts/verify.sh
```

The full verifier builds/tests, runs server tests and Android lint, assembles debug/release, checks assets/APK contents, and repeats host tests for UTC, Asia/Saigon and America/Los_Angeles. Inspect each fresh archive under `build/verification/{UTC,Asia_Saigon,America_Los_Angeles}/`, plus build/lint/APK evidence. CI and verifier must never receive a record flag. Pixel fixtures stay in their explicit fixed zone across all three test processes; separate time tests exercise actual process zones. Do not record a different golden set per timezone.

## 10. Acceptance mapping and reviewer gate

Every item below maps directly to §7.7. A passing golden comparison alone is not acceptance.

| §7.7 acceptance criterion | Evidence required |
| --- | --- |
| [ ] Four always-labelled tabs | Production AsaBottomBar at both widths/themes, 100/200%; selection semantics/check and no ellipsis |
| [ ] No placeholder tab | Corner defaults to actual owned content; House alias opens decorations; no app route mounts HouseScreen |
| [ ] No duplicated screens on tab taps | Existing NavigationTest plus repeated canonical/alias/shortcut tests |
| [ ] Scroll position retained | Real-scroll and section/filter restore assertions across all roots and saved-state recreation |
| [ ] Back goes Home before exit | Root handler, legacy child Back/IME/sheet tests and device system Back |
| [ ] Alarm and schedule one tap from Home | Direct visible labelled actions selecting the correct restored host section |
| [ ] Home text contrast over art | Opaque surfaces/bar, measured actual text/control pairs, visual inspection |
| [ ] Asa feet clear the tab bar | Bounded region geometry in both renderer branches plus real-device GL inspection |
| [ ] Short screens prioritize content/CTA | Compact order, 120dp art, 360×640 top/action/bottom evidence at 200% |
| [ ] Completion keeps IDs/transactions | No seed/domain/schema changes; same displayed attempt/date/use case; existing file DB tests |
| [ ] No repeat coins on fast taps/reopen | Shared VM command guard; Home↔Quests rapid taps, alarm wake overlap and persisted ledger/reopen tests |
| [ ] Vietnamese date, actual timezone rules | Date tests; local-midnight/DST/process-zone tests; no default UTC zone label |
| [ ] Bubble/notifications reach new targets | Existing extras preserved; queued welcome gate, one-time chat draft, alias/root counts; device launch test |
| [ ] Home first-day/done/error/large/dark goldens | Named Home matrix and both lower-action anchors |
| [ ] Task pending/saving/done goldens | Named task state matrix, plus failure and local-day state |
| [ ] `bash scripts/verify.sh` green | Fresh three-zone archives, raised counts, no failures/errors/skips or missing required methods |

Reviewer GO checklist, in order:

1. [ ] WP1/WP2 and owner decisions are available; diff stays inside the application/test/file manifest and explicitly listed images. No scope borrowed from WP4–WP7 beyond host/navigation compatibility.
2. [ ] New APIs match this plan or a review-documented equivalent; one quest owner/guard, independent utility errors, exact route mapping and restored sections are demonstrated. No hidden compatibility menu/FAB is left in the semantics tree.
3. [ ] All 37 changed existing PNGs and every new state are inspected at native resolution; the two retired files have replacement evidence; all unrelated legacy/WP1/WP2 goldens remain unchanged.
4. [ ] Contrast, 48dp non-overlapping targets, visible selected checks, long Vietnamese/NFD names and 200% actions pass; review readable output rather than merely green hashes.
5. [ ] Verifier succeeds in all three zones at raised measured floors; required test manifests remain synchronized. Existing gift, purchase, reward, alarm, consent, schema-upgrade and offline tests remain green.
6. [ ] APK font count/license paths and size delta are checked; no dependency, permission, backend or product-rule expansion appears in the diff.
7. [ ] On an Android device run “mở app → tìm báo thức → về → hoàn thành việc” without coaching; note completion, taps and any hesitation. Repeat system Back, tab/scroll restore, bubble alarm/quest entry, chat notification draft, rotation, sheet open/close, font 200%, TalkBack and reduced motion. Inspect real sprite and Live2D feet/aspect/lifecycle; fake GL screenshots do not satisfy this check.
8. [ ] Record evidence locations, before/after test totals, device model/API, observed results and remaining limitations in the implementation review. GO only when the WP3 gate is met. With no device, mark **host checks passed / device gate pending for WP8**, rather than claiming device behavior. Owner decision 2026-11-11: this environment has no emulator or device, so checklist item 7 is waived for the WP3 merge gate and carried to WP8. Missing device model, API, and observations are not a WP3 NO-GO. Do not invent those results. The pre-change test totals and the before/after APK sizes are in the README Today (WP3) section. The deferred checks are listed in docs/KNOWN_ISSUES.md. The full eight-person overall study stays WP8.

## 11. Risks and mitigations

| Risk | Containment and check |
| --- | --- |
| Global theme/font changes churn unrelated screens | Preserve root legacy theme; opt in only WP3 boundaries; enforce the PNG allowlist |
| Root/alias restoration creates loops or wrong host section | One canonical helper, remove adapter entries, explicit saved-section override, repeated/cold/restored entry tests |
| Two quest owners allow duplicate or stale UI commands | Home-scoped shared key and one lifecycle effect; preserve repository idempotency; held-writer/cross-surface tests |
| Mid-command day/zone switch shows stale success | Preserve generation/date validation; clear row message on generation change; test midnight, DST and resume |
| Header/CTA cut off at 200% or short height | One scroll container, compact content-first order, computed bar height, actual text and unclipped-bound assertions |
| Smaller Live2D region crops model or leaks work | Reuse renderer; bounded safe region and visibility/motion gates; real-device resize/rotation/tab/sheet checks |
| Legacy host content has duplicate headers/back affordances | Keep the wrapper small: section selectors plus existing body, no redundant second large title; preserve child navigation; redesign body only in its owning WP |
| Restored hosts share pending shop/food operation state | Separate keyed ViewModels/handles and saveable content sections; retain existing retry/reconciliation tests |
| Alarm summary implies reliability or modifies scheduling | Read-only existing next-trigger calculation, neutral preview copy, no scheduler call/permission request |
| Updated task labels corrupt persisted or chat terminology | Map only display by stable seed ID; leave DB/seeds/chat payload untouched |
| Host screenshots hide actual GL, TalkBack or system Back issues | Keep the separate WP3 device/task gate explicit |

## 12. Ordered implementation steps / small commits

These are future implementation commits, not instructions to commit during this planning-only run. Keep every commit reviewable; attach verification evidence to the final implementation review. Avoid knowingly leaving required tests describing the previous behavior.

1. **Baseline evidence.** Run current verify, record actual zone totals/APK size and font hashes, inventory the old entry callers and 37+2 image changes. No behavior change.
2. **Pure presentation and summary logic.** Add VietnameseDate, QuestPresentation, HomeSummary projection/models and unit tests; extend actual contrast combinations. No screen/route change.
3. **Read-only summary observation and row state.** Add HomeSummaryViewModel with isolation/cancellation tests; append quest error identity and approved result copy with old ViewModel tests updated. Keep all reward/use-case/storage code intact.
4. **Canonical tabs and compatibility hosts.** Add routes/helper/bar/hosts and graph wiring as one coherent change; update every former Shop/House tab and Inventory/Schedule/Alarms route caller in the listed tests, plus navigation/bubble assertions and required names, together. Route Home's existing entry callbacks through the new helper. Replace House placeholder golden/test with actual decorations evidence. Verify all four roots remain useful through the legacy bodies.
5. **Compact Việc nhỏ.** Add QuestRow and rewrite QuestsScreen using V2 locally; update task-title assertions, old ring specification and its required entry; add shared-command/list UI tests and list goldens. Preserve transaction tests.
6. **Today and bounded character.** Integrate Home greeting/task/utility cards, shared quest owner, summary observer, explicit chat/settings and bounded stage; retain legacy chat sheet theme. Update every remaining menu/FAB readiness caller, old method name and Home fixture together. Replace old menu PNG, refresh only listed Home/Quests images, and add Home/renderer accessibility tests.
7. **Complete state/size/accessibility evidence.** Add all realistic viewport and selected-host screenshots; run geometry/font/contrast checks, review new/changed PNGs, and ensure unrelated images stay byte-identical. Finish README's WP3/current-IA paragraph and required test entries. Raise floors using the measured net test increase; never lower current floors.
8. **Verification and gate.** Record with the exact UTC command, visually approve the allowlisted diff, then run non-record verification including all three zones. Complete the WP3 device/task gate and record any limitations. Request implementation review only with concrete diffs, report paths and a clear GO/NO-GO status; no push, deployment or release is implied by this plan.

This planning run creates only `docs/plans/UIUX_WP3_PLAN.md`. It changes no source, assets, tests, goldens, gates or product behavior, and runs no Gradle build, commit or push.

# WP4 implementation plan — Lịch, báo thức và consent

Status: implementation specification; no application changes made by this planning task.

Baseline inspected: `432c94b`, 2026-11-11.

Authority: [approved overhaul](UIUX_V2_PLAN.md), especially §§3, 4.4–4.9, 6.6–6.17, 7.3–7.4, 7.8 and 8.5, and [owner decisions](UIUX_V2_DECISIONS.md).

## 1. Goal, scope and starting point

WP4 is the calendar/alarm package in §7.8. The design-system package was **WP1** and is already implemented. Reuse its tokens, components and bundled Be Vietnam Pro; do not repeat WP1 or switch the application root theme. The result is an accessible, offline-first place to read a weekly schedule and manage alarms without changing alarm scheduling or reward rules.

### In scope

- Complete the existing `Planner` destination with Lịch trình/Báo thức, remembered content selection, Ngày as the first schedule view and an explicit Tuần alternative.
- One calendar add action, manual editor, explicit destructive-action confirmations, preserved legacy data and recoverable errors.
- A closed production gate for phrase interpretation; implement/test its entry, request-specific consent, draft preview and whole-rule replacement confirmation using fakes.
- Alarm list, dial/numeric time entry, next occurrence, editor save/error states, exact/full-screen consent, one expandable capability card and a compact ringing screen.
- WP4-specific component APIs, appearance, accessibility, incremental UI-preference storage, regression tests, screenshots and verification evidence.

### Out of scope

- Reworking welcome/startup, Home, Việc nhỏ, the four-tab IA, shop/inventory/room, chat, general Settings or overlay surfaces. These belong to WP2/3/5/6/7. Only their **existing callers/tests** are adjusted when a WP4 API or destination changes.
- New calendar reminders, calendar navigation to arbitrary weeks, syncing, gesture zoom, overnight schedule creation, extending new entries beyond 06:00–22:00, splitting existing repeat rules, changing reward amounts or alarm limits.
- Scheduler, receivers, ring service, Direct Boot storage, alarm audio, reward/session state machine, manifest permissions, Cubism, server implementation/deployment, account/auth infrastructure or chat consent changes.
- New fonts, illustrations, UI/animation dependencies, dependency upgrades, Accessibility Service, API keys, destructive migration, release publishing. Existing Compose/Material3/Room/Ktor are sufficient.

### Observed baseline that constrains implementation

| Current implementation | WP4 consequence |
| --- | --- |
| `AsaTheme` is legacy; WP2/3 explicitly use `AsaV2Theme` | Apply V2 only within Planner and the ringing activity; retain legacy root and overlay scaffold |
| `PlannerHost` themes only its two chips; bodies remain legacy | Theme the entire Planner subtree, including its dialogs/sheets |
| `ScheduleScreen.kt` contains grid, agenda, editor and phrase/preview overlays in 748 lines | Extract the specified surfaces; keep one state owner and one repository |
| Normal schedule view is a seven-column grid; font scale ≥1.3 or TalkBack selects agenda | Replace the phone grid with explicit Day/Week lists; both remain accessible |
| Manual add and a plus-shaped AI FAB have different meanings | Remove the AI FAB; use one labelled add action |
| `ScheduleViewModel.interpret()` can call HTTP without schedule consent | Guard the command as well as the UI; opening a surface never sends |
| `RoomScheduleRepository.confirm()` deletes **entire** `replaceIds` in one transaction | Copy and confirmation must describe whole repeat rules; do not implement partial replacement |
| Alarm editor uses four steppers; consent goes back to LIST | Replace time entry and preserve the editor/return destination |
| Alarm list exposes delete beside edit; several permission actions are filled buttons | Move delete into editor; group secondary capability actions |
| `clockTextStyle()` caps effective scaling at 160%; ringing has a fixed 220×260dp image | Remove that cap from WP4 callers; reserve space for clock and stop before artwork |
| Room is **13**, notwithstanding historical README sections | Persist the two presentation choices with additive 13→14 migration |
| Verifier currently requires **391 shared / 261 app**; required-pair file has 375 / 259 entries | Preserve all current checks; the historical 324 / 162 minimum is not the working floor |

No test/build/device result is claimed by this document. README records the earlier WP3 verification; implementation must establish its own baseline and final evidence.

## 2. Exact implementation file manifest

Paths below are relative to the repo root. For readability, these exact roots are used in the tables and API sections:

- `C = shared/src/commonMain/kotlin/io/github/tavantuan24/asalife/`
- `T = shared/src/commonTest/kotlin/io/github/tavantuan24/asalife/`
- `H = shared/src/androidHostTest/kotlin/io/github/tavantuan24/asalife/`
- `A = androidApp/src/main/kotlin/io/github/tavantuan24/asalife/`
- `U = androidApp/src/test/kotlin/io/github/tavantuan24/asalife/`

Thus `C/feature/schedule/ScheduleScreen.kt` means `shared/src/commonMain/kotlin/io/github/tavantuan24/asalife/feature/schedule/ScheduleScreen.kt`; these are path abbreviations, not proposed directories or package names. All new common UI stays in the existing `io.github.tavantuan24.asalife` package tree.

### Production files to create

| Exact path, with root expansion above | Responsibility and API section |
| --- | --- |
| `C/app/theme/Wp4Layout.kt` | Internal dimensions, §3.3 |
| `C/app/components/TimeScreenScaffold.kt` | Adaptive WP4 header/content/action layout; does not replace legacy `AlarmScaffold`; §4.1 |
| `C/app/components/AsaWeekdayPicker.kt` | Wrapping multi-select weekday chips shared by the two editors; §4.1 |
| `C/feature/schedule/ScheduleCategoryColors.kt` | Named category color pairs; §3.2 |
| `C/feature/schedule/SchedulePresentation.kt` | Day/Week projection and legacy grouping; §4.2 |
| `C/feature/schedule/ScheduleLists.kt` | Day list, grouped week list and legacy rows; §4.2 |
| `C/feature/schedule/ScheduleEditorScreen.kt` | Full-size manual editor; §4.3 |
| `C/feature/schedule/SchedulePhraseSheet.kt` | Add-method sheet, phrase composer and request consent; §4.4 |
| `C/feature/schedule/SchedulePreviewScreen.kt` | Editable draft rows, ambiguity confirmation, replacement confirmation; §4.4 |
| `C/feature/alarm/AlarmTimePicker.kt` | Existing Material3 dial/input adapter; §4.5 |
| `C/feature/alarm/AlarmCapabilityCard.kt` | Expandable status summary; §4.5 |
| `C/data/local/migration/Migration13To14.kt` | Only two new presentation-choice columns; §5 |

### Production files to modify

| Exact path | Change |
| --- | --- |
| `C/app/PlannerHost.kt` | Enclose both section chips **and body** in one `AsaV2Theme`; selectable group, scroll-state preservation |
| `C/app/AppNavGraph.kt` | Bind new state/actions, settings choices, saved editor state and lifecycle refresh; keep route aliases and Home shortcuts |
| `C/app/AppContainer.kt` | Add `scheduleInterpretationAvailable: Boolean = false` at the end of the constructor |
| `C/feature/schedule/ScheduleViewModel.kt` | Extend existing states/commands as specified in §4; observation retry, save locks, restore and consent guard |
| `C/feature/schedule/ScheduleScreen.kt` | Compose the extracted surfaces; remove old grid, duplicated plus action and private color table |
| `C/feature/alarm/AlarmUiState.kt` | Editor/busy/error/return state additions, §4.5 |
| `C/feature/alarm/AlarmsViewModel.kt` | Keep domain calls; handle operation errors, consent origins, draft restoration and fresh next-trigger projections |
| `C/feature/alarm/AlarmsRoute.kt` | Wire new editor/delete/consent actions; give VM a saved-state handle; refresh on resume |
| `C/feature/alarm/AlarmsScreen.kt` | Next alarm, data rows, one add action and capability card; remove list delete |
| `C/feature/alarm/AlarmEditScreen.kt` | Numeric/dial time entry, wrapping days, next-trigger summary, pinned save and confirmed delete |
| `C/feature/alarm/AlarmChrome.kt` | Remove unused `WeekdayRow`/clock-scaling helper after all their alarm callers migrate; **leave `AlarmScaffold` unchanged** because overlay uses it |
| `C/feature/alarm/ExactAlarmConsentScreen.kt` | New copy, primary/secondary hierarchy, scrollable text and preserved return context |
| `C/feature/alarm/FullScreenIntentConsentScreen.kt` | Separate consent, accurate fallback copy and accessible actions |
| `C/feature/alarm/AlarmRingingScreen.kt` | Adaptive static artwork, full-scale clock, always visible stop/snooze and ended-session surface |
| `C/domain/repository/SettingsRepository.kt` | Four presentation-preference methods, §5 |
| `C/data/repository/RoomSettingsRepository.kt` | Implement those methods using existing settings row |
| `C/data/repository/RoomAlarmRepository.kt` | Honor a supplied nonblank create ID in `upsert`, so an explicit retry can reuse one alarm; retain validation/transaction/reward behavior; §4.5 |
| `C/data/local/entity/AppSettingsEntity.kt` | Two defaulted string columns |
| `C/data/local/dao/SettingsDao.kt` | Four matching query/update methods |
| `C/data/local/AsaLifeDatabase.kt` | Version 14, export schema; keep entities and constructors otherwise intact |
| `shared/src/androidMain/kotlin/io/github/tavantuan24/asalife/data/local/AndroidDatabaseFactory.kt` | Append migration to `asaLifeMigrations()` |
| `A/di/AndroidAppContainer.kt` | Explicit false production gate; keep override injection for deterministic test interpreter |
| `A/alarm/AlarmRingingActivity.kt` | V2 theme and background Surface only; preserve command/session/privacy loading logic |
| `shared/src/commonMain/composeResources/values/strings.xml` | Add WP4 strings and replace only schedule/alarm-specific copy; see §6 |
| `shared/schemas/io.github.tavantuan24.asalife.data.local.AsaLifeDatabase/14.json` | Newly generated Room schema; retain 1–13 unmodified |

`Color.kt`, `Typography.kt`, `AsaTheme.kt`, `Dimensions.kt`, `Shapes.kt`, existing generic buttons/chips/status components, `gradle/libs.versions.toml` and both module build files need **no changes**. Existing CMP resources and Material3 already provide everything required. `createIosDatabase()` remains unsupported; common code must not gain Android imports.

### Test, fixture and documentation files

Create:

| Exact path | Content |
| --- | --- |
| `T/feature/schedule/SchedulePresentationTest.kt` | Projection/parity/legacy/timezone cases |
| `T/feature/schedule/Wp4ScheduleViewModelTest.kt` | New state, error, consent, cancellation and replacement cases |
| `T/feature/alarm/AlarmsViewModelTest.kt` | Permission origins, save errors, draft restore and next occurrence |
| `H/data/local/Migration13To14Test.kt` | Helper validation, preservation, fresh/migrated equality and rollback |
| `H/data/repository/PlannerPreferencesTest.kt` | Persist/reopen, defaults, invalid values, failure isolation |
| `U/Wp4ScheduleUiTest.kt` | Calendar interactions/accessibility |
| `U/Wp4AlarmUiTest.kt` | Alarm interactions/accessibility |
| `U/Wp4ScheduleGoldenTest.kt` | Calendar/editor/phrase/preview PNGs |
| `U/Wp4AlarmGoldenTest.kt` | Alarm/editor/consent/ringing PNGs |
| `U/fixtures/Wp4Fixtures.kt` | Deterministic rendering, fixtures and capture helper |
| `U/fixtures/Wp4EntryApplications.kt` | Counting/failing interpreter and permission/repository probes for entry tests |

Modify:

- `T/app/theme/AsaColorContrastTest.kt`: add three meaningful WP4 contrast methods; reuse its existing luminance/compositing helpers.
- `T/feature/schedule/ScheduleViewModelTest.kt`: retain all four existing cases; explicitly enable fake interpretation and perform consent before requests. Update ambiguity/replacement actions without weakening their no-write assertions.
- `H/data/repository/AlarmRepositoryTest.kt`: add the real-database supplied-create-ID retry/reopen contract in §7.
- `U/ScheduleNavigationTest.kt`: assert Day by default, labelled add-method entry, production unavailable state and Back. Keep explicit Week and large-text coverage; rename `largeText_usesTheAgendaInsteadOfTheGrid` to `largeText_keepsExplicitDayAndWeekListsAccessible` and update its existing required pair.
- `U/AlarmFlowUiTest.kt`: create → choose inexact → save → edit → confirm delete; status-origin consent Back remains covered.
- `U/AlarmGoldenTest.kt`, `U/ScheduleGoldenTest.kt`, `U/Wp3GoldenTest.kt`: update APIs, intentional fixtures and the exact affected goldens in §8.
- `U/Wp3NavigationUiTest.kt`, `U/NavigationTest.kt`, `U/Sprint5UiTest.kt`: update WP4 selectors/copy/expanded status access only where their Planner assertions require it; retain navigation and no-duplicate checks.
- `U/fixtures/TestAsaLifeApplication.kt`: expose a default-false interpretation gate override for the new fake applications; existing fixtures keep their current behavior.
- `H/data/local/Migration1To2Test.kt`, `Migration2To3Test.kt`, `MigrationV3ToV4Test.kt`, `Migration4To5Test.kt`, `Migration11To12Test.kt`, `Migration12To13Test.kt`: update **production-current-version** assertions from 13 to 14 and explicit complete migration chains. Historical helper targets 2/3/4/5/12/13 remain unchanged. In `Migration12To13Test`, compare its before/after product snapshots using the old explicit settings columns so the newly appended columns do not invalidate preservation assertions; rename `fresh13AndEmptyLegacyDatabase_keepWelcomeUncompleted` to `freshCurrentAndEmptyLegacyDatabase_keepWelcomeUncompleted` and update the required pair.
- `scripts/required-tests.txt`: append all new test pairs and update any names explicitly changed below; preserve unrelated pairs.
- `scripts/verify.sh`: add required classes/methods and raise count floors to observed final counts; keep three zones, skipped-test rejection, build/lint/APK checks and no-record behavior.
- `README.md`: WP4 behavior, Room 14/preferences, new screenshot prefixes, final observed counts and APK delta; preserve the exact record procedure.
- `docs/KNOWN_ISSUES.md`: separate WP4 hardware gate status, observed limitations and reproduction steps.

Only `docs/plans/UIUX_WP4_PLAN.md` is written during this planning run. The manifest above is for subsequent implementation, including any commits mentioned in §11.

## 3. Visual contract and exact tokens

### 3.1 Reuse the approved V2 palette and typography

No global token changes. All values here are the same in both render fixtures and production. No dynamic color or wallpaper-dependent colors in WP4.

| Existing role/API | Light | Dark |
| --- | --- | --- |
| `MaterialTheme.colorScheme.background` | `#FAF8FC` | `#17131D` |
| `surface` | `#FFFFFF` | `#211B29` |
| `AsaDesign.colors.surfaceRaised` | `#F0EBF6` | `#2C2535` |
| `onSurface` / `onBackground` | `#292332` | `#F5EFF8` |
| `onSurfaceVariant` | `#655C70` | `#C4B9CE` |
| `outline` | `#887B96` | `#988BA5` |
| `AsaDesign.colors.divider` | `#DED7E6` | `#483F52` |
| `primary` / `onPrimary` | `#6F5AA8` / `#FFFFFF` | `#D4C4FF` / `#351F63` |
| `primaryContainer` / `onPrimaryContainer` | `#E6DEFF` / `#241448` | `#493769` / `#EDE4FF` |
| `secondary` / `onSecondary` | `#9A4565` / `#FFFFFF` | `#F2B7CE` / `#52243A` |
| `secondaryContainer` / `onSecondaryContainer` | `#F8E2EC` / `#54233A` | `#512F40` / `#FFDCE9` |
| `success.container` / `.onContainer` | `#E2F2E9` / `#256C51` | `#193D2D` / `#9CDBB8` |
| `warning.container` / `.onContainer` | `#FFF0CF` / `#805200` | `#43331A` / `#F0CC83` |
| `error.container` / `.onContainer` | `#FCE4E8` / `#631D2A` | `#4B2330` / `#FFD9DE` |
| `info.container` / `.onContainer` | `#E4EFFB` / `#285C90` | `#23374D` / `#ACCDF5` |
| `error` / `onError` | `#AA3346` / `#FFFFFF` | `#FFB2BD` / `#601422` |
| `AsaDesign.colors.scrim` | `#52000000` (32% black) | `#7A000000` (48% black) |

Use warning for capability limitations, error for failed operations, info for offline availability and success only after confirmed writes. Every state has text and a distinct existing status glyph. Decorative dividers do not serve as control outlines.

| Existing typography role | Size / line height | Weight | WP4 use |
| --- | --- | --- | --- |
| `displayLarge` | 56 / 64sp | 500 | Ringing clock, with `fontFeatureSettings = "tnum"` if supported |
| `headlineLarge` | 26 / 34sp | 600 | Page/editor heading; alarm row clock |
| `titleLarge` | 20 / 28sp | 600 | Section/next alarm heading |
| `titleMedium` | 18 / 26sp | 600 | Event/alarm label |
| `bodyLarge` | 16 / 24sp | 400 | Body, input and consent |
| `bodyMedium` | 14 / 21sp | 400 | Repeat/next occurrence/category |
| `labelLarge` | 15 / 22sp | 600 | Buttons and selectable chips |
| `labelMedium` / `bodySmall` | 12 / 18sp | 500 | Nonessential short captions only |

Typography and dimensions do not change by theme. Respect user scaling at 100%, 130%, 160%, 200%; no `LocalDensity` font-scale override, clock scale cap, text auto-shrinking or ellipsized essential actions. Use wrap-content height and multiline labels.

### 3.2 Schedule category tokens

Move the existing category table out of `ScheduleScreen.kt`; keep its values to avoid introducing a second visual change. Class and functions in `C/feature/schedule/ScheduleCategoryColors.kt`:

```kotlin
@Immutable
internal data class ScheduleCategoryColors(val container: Color, val content: Color)

internal fun scheduleCategoryColors(
    category: ScheduleCategory,
    darkTheme: Boolean,
): ScheduleCategoryColors

@Composable
internal fun scheduleCategoryColors(category: ScheduleCategory): ScheduleCategoryColors
```

The composable selects using the current V2 background's luminance, matching the existing deterministic light/dark distinction; the pure overload allows contrast tests. These colors are category labels, never warning/success indicators.

| Category | Visible label / spoken label | Light container / content | Dark container / content |
| --- | --- | --- | --- |
| WORK | Công việc / Công việc | `#E6DEFF` / `#241448` | `#4C3A7A` / `#E6DEFF` |
| STUDY | Học tập / Học tập | `#D9ECFF` / `#102033` | `#1E3A5F` / `#D9ECFF` |
| HEALTH | Sức khỏe / Sức khỏe | `#DDF5E4` / `#10301A` | `#1C4A32` / `#DDF5E4` |
| MEAL | Ăn uống / Ăn uống | `#FFE6CC` / `#3F2410` | `#5C3A1E` / `#FFE6CC` |
| MEETING | Cuộc họp / Cuộc họp | `#F3D9FF` / `#2A1848` | `#4A2A62` / `#F3D9FF` |
| REST | Nghỉ ngơi / Nghỉ ngơi | `#FFF3C4` / `#3A3010` | `#4A3E16` / `#FFF3C4` |

Display the full category word on event rows, not just a colored dot. Category selection uses existing `AsaChoiceChip`, with checkmark, selected semantics and 2dp selected outline; it does not depend on category hue.

### 3.3 Layout tokens

Reuse `AsaSpacing` = 4/8/12/16/24/32dp; `AsaSizes.minTouchTarget=48dp`, primary minimum 56dp, control minimum 48dp, icon 24dp, check 18dp, border 1dp, selected/focus border 2dp. Reuse button padding 20dp horizontal/12dp vertical and chip padding 12dp/8dp. Shapes: field 14dp, button 16dp, card 20dp, sheet top corners 28dp, pill chips. Elevations: card 0dp, raised 1dp, floating 3dp, sheet 8dp; use 0dp tonal elevation on explicit status/category fills.

New `C/app/theme/Wp4Layout.kt` contains only these additional values:

```kotlin
internal object Wp4Layout {
    val actionInset: Dp = 16.dp
    val actionGap: Dp = 8.dp
    val rowPadding: Dp = 16.dp
    val rowGap: Dp = 12.dp
    val sectionGap: Dp = 24.dp
    val titleGap: Dp = 8.dp
    val compactHeight: Dp = 600.dp
    val ringingArtWidth: Dp = 120.dp
    val ringingArtHeight: Dp = 144.dp
    val ringingClockInset: Dp = 4.dp
    val stopMinHeight: Dp = 64.dp
    val phraseMinHeight: Dp = 96.dp
    const val compactFontScale: Float = 1.6f
}
```

All values apply in light and dark. `compactHeight` uses **remaining content height after insets/actions**, not the physical display size. Artwork is omitted when usable height <600dp or font scale ≥1.6. Content/action bars grow with text; 48/56/64dp are minima, not fixed heights.

Ringing clock gets the width of the safe content area minus only 4dp at each edge, independently of the 16dp text/action gutter. A local font advance check found the existing medium face's `00:00` at 112px about 340px wide before tabular shaping; a 360dp clock in a conventional 16dp gutter could clip. Verify final Compose shaping for all hour/minute pairs at 200%, including `00:00`; do not solve a failure by restoring the old 160% cap.

## 4. Kotlin APIs and interaction contracts

Signatures here specify the new or changed interface. Composables use the existing Compose imports; domain types retain their present packages. Helpers may be private to the named file unless marked internal/public. No new repository abstraction or general component framework is needed.

### 4.1 Shared WP4 layout and weekday control

`C/app/components/TimeScreenScaffold.kt`:

```kotlin
@Composable
internal fun TimeScreenScaffold(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    actions: @Composable ColumnScope.() -> Unit,
    content: @Composable (PaddingValues) -> Unit,
)
```

Use an adaptive header row with a 48dp labelled back target and a multiline 26/34sp heading, a bounded content area, and bottom actions. Content receives padding for header/action space; callers own a single `LazyColumn`/scroll container. Consume parent Scaffold padding exactly once. The action area uses navigation/IME insets once, remains above the keyboard and can wrap vertically. At short landscape heights the header/body scroll before actions disappear. A sheet has an explicit 48dp “Đóng” action; no surface requires a swipe to close.

`C/app/components/AsaWeekdayPicker.kt`:

```kotlin
@Composable
internal fun AsaWeekdayPicker(
    mask: Int,
    onChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    dayTagPrefix: String = "weekday",
)
```

Use `FlowRow` + existing `AsaChoiceChip(selection = AsaChipSelection.Multiple)`, Monday bit 0 through Sunday bit 6. Labels T2/T3/T4/T5/T6/T7/CN; full Vietnamese weekday in accessible label. Each chip ≥48×48dp, 8dp gaps, no forced seven-across row. Zero is permitted by the control: alarm interprets zero as Một lần; schedule validation reports “Chọn ít nhất một ngày trong tuần.” Add a separate text/secondary “T2–T6” preset in each editor, never auto-submit.

### 4.2 Schedule state, projection and lists

Keep `ScheduleUiState`, `ScheduleEditor` and `SchedulePreview` in `ScheduleViewModel.kt`, preserving existing constructor fields and appending defaulted fields so fixtures can migrate in small steps:

```kotlin
enum class ScheduleView { Day, Week }

// Append to ScheduleUiState:
// view: ScheduleView = ScheduleView.Day
// selectedDay: ScheduleWeekday = ScheduleWeekday.MONDAY
// loadError: Boolean = false
// saving: Boolean = false
// deleting: Boolean = false
// interpretationAvailable: Boolean = false
// addMethodsOpen: Boolean = false
// phraseConsentOpen: Boolean = false
// replaceConfirmationOpen: Boolean = false

// Append to SchedulePreview:
// confirmedAmbiguities: Set<Int> = emptySet()
// Append to ScheduleEditor:
// creating: Boolean = true
// Its initial baseline is kept in SavedStateHandle, not reconstructed from edited text.
```

Production replaces the default selected weekday using `time.snapshot().localDate` on first load; tests set it explicitly. User selection survives tab switches and recreation. On midnight/zone change, update the selected weekday only if it was following today; an explicitly selected weekday stays selected. Reuse `TimeEnvironment`/`timeChanges` and existing Vietnamese date helpers, not the host default locale/timezone.

`C/feature/schedule/SchedulePresentation.kt`:

```kotlin
internal data class ScheduleDayUi(
    val day: ScheduleWeekday,
    val segments: List<DaySegment>,
)

internal data class ScheduleContentUi(
    val days: List<ScheduleDayUi>,
    val outsideWindow: List<ScheduleInterval>,
    val dated: List<ScheduleInterval>,
)

internal fun scheduleContent(rules: List<ScheduleInterval>): ScheduleContentUi
```

`days` always contains Monday–Sunday in order. Build it with the existing `templateSegments(day, rules)` and existing `isFixedWeeklyTemplate` predicate. Both Day and Week read this **same projection** of the same observed `rules`; this is a weekly-template surface, not a new occurrence/reminder engine. Keep exception sets and other stored data unchanged. Put every non-template recurring row into `outsideWindow`, and every dated row into `dated`, stably ordered by date/start/title/id. Never drop a row just because it does not fit the new template view.

`C/feature/schedule/ScheduleLists.kt`:

```kotlin
@Composable internal fun ScheduleDayList(
    content: ScheduleContentUi,
    selectedDay: ScheduleWeekday,
    onEdit: (String) -> Unit,
    modifier: Modifier = Modifier,
)

@Composable internal fun ScheduleWeekList(
    content: ScheduleContentUi,
    onEdit: (String) -> Unit,
    modifier: Modifier = Modifier,
)

@Composable internal fun ScheduleIntervalRow(
    segment: DaySegment,
    day: ScheduleWeekday,
    onEdit: (String) -> Unit,
    modifier: Modifier = Modifier,
)

@Composable internal fun LegacyScheduleSection(
    outsideWindow: List<ScheduleInterval>,
    dated: List<ScheduleInterval>,
    onEdit: (String) -> Unit,
)
```

On phone widths, **Tuần is a grouped weekly list**, Monday–Sunday, with compact empty-day lines and all time/title/category labels. This implements §6.8's compact overview option; there is no seven-column time-scaled phone grid. It also avoids adjacent five-minute events having overlapping expanded touch targets. Day shows one weekday's rows; Week shows all seven. Always offer the explicit Ngày/Tuần choice. TalkBack uses the same ordered list with day headings; do not silently change the saved choice when TalkBack or font scale changes.

Both lists append the same always discoverable legacy sections in their main scroll container, replacing the old 120dp nested scroll panel. Dated rows say “Chỉ ngày 12/11/2026”; recurring outside-window rows show full times/repeat days and “Lịch cũ ngoài 06:00–22:00”. Overnight legacy rows include “qua ngày hôm sau”. Opening one edits its original ID and preserves `localDate`, mask and exceptions.

The existing public `ScheduleScreen` callback API stays intact; append these **after its existing `modifier` parameter**, with defaults for source compatibility:

```kotlin
// onViewChange: (ScheduleView) -> Unit = {}
// onDayChange: (ScheduleWeekday) -> Unit = {}
// onRetry: () -> Unit = {}
// onShowAddMethods: () -> Unit = {}
// onCloseAddMethods: () -> Unit = {}
// onAcceptPhraseConsent: () -> Unit = {}
// onDeclinePhraseConsent: () -> Unit = {}
// onConfirmAmbiguity: (Int) -> Unit = {}
// onRequestReplace: () -> Unit = {}
// onCancelReplace: () -> Unit = {}
```

Wire all callbacks in production; empty defaults exist only to keep old static call sites compilable during migration. The original `onConfirmPreview(true)` is called **only** by the confirmed replacement surface, never directly by a row button. Remove the old `schedule_ai` plus FAB. Use stable item keys, preserve separate Day/Week `LazyListState`, and include header controls in the scrollable content so they cannot consume the entire 200% viewport.

### 4.3 Manual calendar editor and state owner

`C/feature/schedule/ScheduleEditorScreen.kt`:

```kotlin
@Composable internal fun ScheduleEditorScreen(
    editor: ScheduleEditor,
    saving: Boolean,
    deleting: Boolean,
    onEdit: (ScheduleEditor) -> Unit,
    onSave: () -> Unit,
    onBack: () -> Unit,
    onDelete: (String) -> Unit,
    modifier: Modifier = Modifier,
)
```

Replace the small manual `AlertDialog` with this bounded full-size surface inside Planner. Fields: tên, bắt đầu, kết thúc, weekdays or fixed legacy date, category; information “Lặp mỗi tuần · 06:00–22:00”. Save is a pinned primary button; delete is a secondary destructive text action in the editor body. Existing `parseMinute`, validators, title maximum 40 and template window remain the authority. Distinguish malformed `HH:mm`, reversed endpoints and window errors in the UI without changing repository rules.

For an existing legacy row, allow title/category changes with unchanged times as today. If its times change, require the supported 06:00–22:00 interval; do not force it to change, convert a dated row into weekly, or clear exceptions. Show this rule before editing. Confirmation says whether deleting removes an entire weekly rule or only a dated row. Cancel is the default. Failed delete keeps the editor and original row.

Keep raw start/end strings, including incomplete input, in saved state; only construct an interval at validation/submit. `beginAdd()` allocates one `ChatIds.new()` ID and sets `creating=true`; `beginEdit()` sets it false. The existing schedule repository already honors a supplied new ID. Retain that ID across retries/recreation so a committed write with a lost response cannot become a second rule. Editor title/delete availability uses `creating` and actual persisted-row existence, not an empty-ID check. On Back with a dirty draft, show “Bỏ thay đổi?” with “Tiếp tục sửa” and explicit “Bỏ thay đổi”. Back with IME first dismisses IME. Switching section/tab must retain, not discard, drafts. Save failure stays in editor and says the draft remains. Set `saving=true` synchronously **before** launching the coroutine; one command in flight, no double create.

Use this constructor for the existing ViewModel; update every production/test caller with the required `time` dependency:

```kotlin
class ScheduleViewModel(
    userId: suspend () -> String,
    repository: ScheduleRepository,
    interpreter: ScheduleInterpreter,
    time: TimeEnvironment,
    settings: SettingsRepository? = null,
    timeChanges: Flow<Unit> = emptyFlow(),
    interpretationAvailable: Boolean = false,
    savedStateHandle: SavedStateHandle = SavedStateHandle(),
) : ViewModel()

// New public commands in addition to existing beginAdd/beginEdit/edit/save/delete:
fun setView(view: ScheduleView)
fun selectDay(day: ScheduleWeekday)
fun retry()
fun refreshTime()
fun showAddMethods()
fun closeAddMethods()
fun acceptPhraseConsent()
fun declinePhraseConsent()
fun confirmAmbiguity(index: Int)
fun requestReplace()
fun cancelReplace()
```

Update every constructor caller with `time`; do not silently use a different clock. Observe failures are caught without swallowing `CancellationException`; retry restarts one observer. Preserve last good rules on refresh error, distinguish initial loading from empty, and keep manual use independent of network. Stable `wp4.schedule.*` primitive saved-state keys hold view, chosen day/follow-today, editor raw fields/baseline, phrase and dirty flags. Save busy/network busy/consent authorization are not restored as completed or active work. Restored drafts require an explicit action; no HTTP request or rule write runs during restoration.

### 4.4 Phrase input and destructive preview

Keep production `scheduleInterpretationAvailable=false` in both generic container and Android DI. Append `scheduleInterpretationAvailable: Boolean = false` to `AndroidAppContainer`'s constructor and forward it to the shared container; only explicit test application construction passes true in WP4. The existing HTTP debug URL is **not** evidence of auth/TLS readiness. Do not enable the gate from URL presence, `BuildConfig.DEBUG`, a successful request or stored chat consent. Enabling it later requires a separately reviewed operational change (WP6 coordination); WP4 creates no server configuration/auth system.

`C/feature/schedule/SchedulePhraseSheet.kt`:

```kotlin
@Composable internal fun ScheduleAddMethodSheet(
    interpretationAvailable: Boolean,
    onManual: () -> Unit,
    onPhrase: () -> Unit,
    onClose: () -> Unit,
)

@Composable internal fun SchedulePhraseSheet(
    phrase: String,
    asking: Boolean,
    error: String?,
    onPhrase: (String) -> Unit,
    onInterpret: () -> Unit,
    onManual: () -> Unit,
    onClose: () -> Unit,
)

@Composable internal fun SchedulePhraseConsent(
    onAccept: () -> Unit,
    onDecline: () -> Unit,
    onBack: () -> Unit,
)
```

One “Thêm lịch” opens the add-method sheet. “Tự thêm lịch” always works offline. When unavailable, show only manual action plus the informational sentence in §6; **omit** the runnable phrase option. When available in a fake/approved future configuration, “Viết một câu” opens the composer without a request. Example selection only fills input; no initial focus/automatic keyboard or network.

Pressing “Tạo bản xem trước” captures the current nonblank phrase and opens request-specific consent. It states the actual `InterpretRequest` fields: the sentence and installation identifier go to the AsaLife server to create a draft; if processed by an AI provider, the sentence can be forwarded there. It sends neither the existing weekly rules nor demographic/profile context. Do not claim encryption unless the operational gate provides it.

Use explicit **“Đồng ý và tạo bản xem trước”** and **“Tự thêm lịch”**. Consent applies to this captured request only, is not persisted, and is not borrowed from chat. This deliberately avoids adding a second versioned persistent privacy system before WP6. Retry after a failed request asks again. Editing the phrase invalidates the captured request. `interpret()` without a matching accepted request must open consent and make zero interpreter calls; `acceptPhraseConsent()` consumes that authorization and issues exactly one call if the gate still permits it. A false gate blocks even programmatic calls.

Store the request Job and a generation ID. Close, decline, switch to manual or cancel preview cancels/invalidate outstanding work; a late result cannot reopen an overlay, show stale preview or save anything. Preserve the sentence for an explicit retry. All responses go to preview, never directly to the repository. Keep existing 500-character phrase, draft-size/response validation and HTTP error mapping.

`C/feature/schedule/SchedulePreviewScreen.kt`:

```kotlin
@Composable internal fun SchedulePreviewScreen(
    preview: SchedulePreview,
    existingRules: List<ScheduleInterval>,
    saving: Boolean,
    error: String?,
    onEdit: (Int, ScheduleInterval) -> Unit,
    onConfirmAmbiguity: (Int) -> Unit,
    onSaveKeepingExisting: () -> Unit,
    onRequestReplace: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
)

@Composable internal fun ScheduleReplaceConfirmation(
    affectedRules: List<ScheduleInterval>,
    saving: Boolean,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
)
```

For editable preview times, keep raw temporary strings per row and validate at field completion; do not reject every intermediate keystroke because it is not yet `HH:mm`. Each ambiguous row requires an explicit “Giờ này đúng” check or a valid committed edit. Disable save/replacement until all ambiguity flags and template validation pass. A mere render does not clear ambiguity.

With conflicts, the primary/default action is “Lưu thêm, giữ lịch cũ”, using the existing allowed-overlap semantics `confirm(..., emptySet())`. No replacement is preselected. Secondary “Xem lịch sẽ thay” lists each affected rule's title, full weekday mask/date and times, and says **toàn bộ quy tắc**. The final action “Thay toàn bộ các lịch đã liệt kê” is explicit. Do not promise trimming overlap or splitting masks. Recompute conflict IDs against the latest observed rules before confirmation; if affected IDs/content changed, invalidate the confirmation and show the updated list. Guard `confirmPreview(true)` against bypassing confirmation. Keep the repository's existing atomic confirm transaction unchanged.

### 4.5 Alarm list, editor, permissions and state owner

Reuse `AlarmDraft`, `AlarmRowUi`, `RingingUiState`, `NextTriggerCalculator`, `AlarmLimits`, existing permission monitor, repository and reschedule use case. Append defaulted state in `AlarmUiState.kt`:

```kotlin
enum class AlarmConsentOrigin { List, Editor }

// Append to AlarmsUiState:
// saving: Boolean = false
// deleting: Boolean = false
// busyAlarmIds: Set<String> = emptySet()
// loadError: Boolean = false
// supported: Boolean = true
// creating: Boolean = true
// timeInput: AlarmTimeInput = AlarmTimeInput()
// draftNextTrigger: String? = null
// nextAlarmId: String? = null
// consentOrigin: AlarmConsentOrigin = AlarmConsentOrigin.List
// awaitingSystemReturn: Boolean = false
// deleteConfirmationOpen: Boolean = false
// discardConfirmationOpen: Boolean = false
// inexactAcknowledged: Boolean = false
```

`C/feature/alarm/AlarmCapabilityCard.kt`:

```kotlin
@Composable internal fun AlarmCapabilityCard(
    permissions: AlarmPermissionSnapshot,
    onExact: () -> Unit,
    onNotifications: () -> Unit,
    onFullScreen: () -> Unit,
    onBattery: () -> Unit,
    modifier: Modifier = Modifier,
)
```

Initially collapse to one neutral/success summary or warning when limited. Tap “Xem trạng thái báo thức” expands four labelled rows with their real Boolean-derived states and secondary actions. Save expanded state with `rememberSaveable`. Missing exact/full-screen/notification capability is not a generic red failure; battery state is guidance, not “four mandatory permissions”. No runtime/OEM detection framework is introduced. Use a generic statement tied to the actual battery snapshot; no unverified OEM-specific instructions.

The list's next-alarm summary comes from the minimum `NextTriggerCalculator` instant among enabled rows, with ID as tie-break. Display localized calendar-relative day and full time; disabled rows say “Đang tắt”. Each row is one edit region plus a separate switch: no switch action bubbling into edit, no parent semantics merging the switch away. Switch label: “Bật báo thức 07:00, Dậy đi học”; checked semantics plus visible Bật/Tắt state. Use row clock 26/34sp; move a switch to its own line at 200% if needed.

Keep the public `AlarmsScreen` callback signature during transition, including `onDelete`; stop rendering or invoking list delete, then remove that parameter and its named arguments in the manifest's callers within the same implementation commit. New deletion lives only in the editor.

`C/feature/alarm/AlarmTimePicker.kt`:

```kotlin
data class AlarmTimeInput(
    val hourText: String = "07",
    val minuteText: String = "00",
)

@Composable internal fun AlarmTimePicker(
    value: AlarmTimeInput,
    onValueChange: (AlarmTimeInput) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
)
```

Use installed Material3 `rememberTimePickerState(initialHour, initialMinute, is24Hour=true)` and `TimePicker` for the dial, and two Material3 `OutlinedTextField`s for numeric Giờ/Phút input. This keeps raw partial/invalid text explicitly owned by the editor; no new dependency or platform-only picker. Provide visible “Mặt đồng hồ”/“Nhập số” controls. Start in numeric mode at font scale ≥1.6, short height or TalkBack; preserve explicit mode changes with `rememberSaveable`. Opening the dial initializes from valid raw values, or 07:00 when raw input is invalid; cancel leaves the raw values untouched. Confirming the dial emits zero-padded `AlarmTimeInput` values. Numeric mode accepts one or two ASCII digits, hour 0–23 and minute 0–59; empty, longer and nonnumeric input is invalid and never clamped. Preserve the raw values in VM saved state. `updateTimeInput()` updates `AlarmDraft.hour/minute` only when both fields are valid; the editor and `save()` independently enforce validity. An invalid time shows no invented next occurrence.

Official component basis: [Compose time pickers](https://developer.android.com/develop/ui/compose/components/time-pickers). Scope experimental opt-ins to the adapter, keeping the pinned Material3 version.

Replace the old editor API with:

```kotlin
@Composable fun AlarmEditScreen(
    state: AlarmsUiState,
    onChange: (AlarmDraft) -> Unit,
    onTimeInput: (AlarmTimeInput) -> Unit,
    onSave: () -> Unit,
    onBack: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
)
```

“Một lần” explicitly sets mask 0; weekday chips set repeat days; preset T2–T6 sets 31. The label remains optional, with existing repository fallback “Báo thức” and existing 40-character storage limit exposed in UI. Never create another enabled switch with a dummy callback. Show `draftNextTrigger` using the existing calculator, including tomorrow/week wrap/DST resolution, recalculated from the real time snapshot after edits/resume/time changes.

Append to `AlarmsViewModel` constructor `timeChanges: Flow<Unit> = emptyFlow()` and `savedStateHandle: SavedStateHandle = SavedStateHandle()`; existing dependencies remain. New commands:

```kotlin
fun onResume()
fun retry()
fun updateTimeInput(value: AlarmTimeInput)
fun requestBack()
fun discardDraft()
fun keepEditing()
fun returnFromConsent()
fun requestDelete()
fun cancelDelete()
fun confirmDelete()
```

Keep existing `save`, `toggle`, `allowExact`, `declineExact`, `openExactConsent`, `allowFullScreen`, `declineFullScreen` methods, changing their state transitions as follows:

1. Visiting a list/editor never launches system settings or permission requests.
2. First save of an enabled draft without exact capability opens exact explanation **after preserving the complete draft**; no write yet. `consentOrigin=Editor`.
3. “Dùng gần đúng” returns to the same editor and sets `inexactAcknowledged=true` for that draft. The next explicit “Lưu báo thức” saves through the existing fallback. A disabled draft needs no exact explanation.
4. “Mở cài đặt” sets `awaitingSystemReturn=true` and invokes only `openExactAlarmSettings()`. On resume, refresh the real permission snapshot; only when that flag was set, clear it and return to the preserved origin. If still denied in an editor, show the inexact explanation/acknowledgement. An ordinary resume while reading consent does not dismiss it. No auto-save during resume. Returning through Back also preserves the draft. Subsequent visits to the app do not open consent automatically.
5. An explicit status-card exact action uses `consentOrigin=List`; decline/Back/resume returns to list. Full-screen explanation is a separate List-origin surface and never opens exact/notification/battery settings as a side effect.
6. Enabling an **existing** alarm while exact is denied uses existing inexact scheduling, plus the visible limitation/card action. Do not block that switch on a new permission wizard or claim it was scheduled exactly. This preserves pre-WP4 alarm behavior; creating an enabled draft has the contextual explanation above.
7. Save/delete/toggle set busy state synchronously, catch operation errors while propagating cancellation, and publish only after repository results. Failed saves retain raw editor input and ID; failed toggles display the observed persisted switch value. At limit 10, creation reports the limit and offers editing existing alarms; no repository limit change. When the route has no alarm repository/reschedule support, set `supported=false`, explain “Báo thức chưa được hỗ trợ trên thiết bị này.” and omit runnable add/toggle actions instead of exposing no-op controls.
8. Allocate one `Uuid.random().toString()` when starting a new draft, store it in `draft.id` and saved state, and mark `creating=true`; do not infer new/edit from a null ID. **Current `RoomAlarmRepository.upsert()` ignores a supplied ID for a new row**, so its sole required behavior change is to choose `existing?.id ?: draft.id?.takeIf { it.isNotBlank() } ?: Uuid.random().toString()` for the inserted ID. Keep the same writer transaction, owner checks, count limit, label fallback and created/edited timestamps; do not touch scheduling/reward code. A retry with that ID finds and updates the same row. If upsert committed but rescheduling failed, save the returned ID immediately and show a scheduling retry, never a second create. On recreation reconcile `find(id)` before an explicit retry; a missing **existing-edit** target reports deletion instead of resurrecting the row. Restoration itself never calls upsert, reschedule or a permission launcher. Only an existing persisted row offers Delete.
9. `onResume()` and `timeChanges` refresh permissions and row/draft next-trigger values from the same calculator, even if repository rows did not emit. Do not mark exact=true based on the user tapping Allow. Do not rewrite scheduler internals or reschedule on every recomposition.

Use primitive `wp4.alarm.*` saved-state keys for raw editor fields, original baseline, existing/stable create ID, page, consent origin and inexact acknowledgement. Do not serialize Android objects or a live Job. Persisted alarms stay in Room; drafts stay in SavedStateHandle for process recreation. A force-stop/new task is not promised to restore an unsaved draft.

`requestBack()` handles non-list pages before root navigation: consent returns to its origin, dirty editor sets `discardConfirmationOpen`, unchanged editor returns to List. List uses the route's existing `onBack` callback for Home/root navigation. Compare raw time/label/mask fields with the saved baseline, including incomplete input. The route's `CloseOnBack`, enabled only for non-list pages, must use this command rather than calling `backToList()` directly; IME Back is consumed first. Render the discard dialog in `AlarmsRoute` using the same §6 copy; `keepEditing()` closes it, `discardDraft()` explicitly leaves the editor. Section/tab switching retains the editor instead of triggering a discard. Cover this path in the editor/consent recreation UI test.

Exact/full-screen composable signatures remain unchanged. Update layout/copy only, using primary “Mở cài đặt” and secondary decline; keep existing tags `consent_allow`, `consent_decline`, `consent_back`, `fullscreen_allow`, `fullscreen_decline`. They must remain reachable in a 360×640dp, 200% viewport.

### 4.6 Ringing screen

Keep the existing `AlarmRingingScreen(state, onDismiss, onSnooze, onClose, modifier)` signature and all `RingingUiState` fields. Only the activity's theme/Surface and screen composition change.

- Full-area background; system safe insets once. No Planner navigation chrome on the ringing activity.
- Clock uses displayLarge at the real font scale. At 200%, its 4dp horizontal inset is independent of action/body gutters; verify `00:00`, `07:00`, `23:59` without ellipsis.
- Pin full-width “Tắt báo thức” ≥64dp, with “Báo lại 5 phút” ≥48dp below when allowed. Both must be fully inside the first viewport without scrolling at 360×640 and 640×360, at 200%. The stop button remains first in traversal of the action group and invokes the existing callback once.
- Place optional label and static Asa in remaining scrollable content. Omit artwork under the §3.3 compact conditions; long labels may scroll, essential actions may not. Do not animate or wait for Live2D, fonts over network, image load or a reward to dismiss.
- Keep private-label decisions in the existing activity/Direct Boot loader. Render exactly its label; never load a private label from the screen. A generic locked fixture must not contain its stored private title in text or semantics.
- Ended/stale session: “Báo thức này đã dừng” and “Đóng”; no dismiss/snooze callbacks. Preserve no-session safety and the existing activity command extras.
- No reward screen, auto-chat or new session logic. Snooze remains 5 minutes, max 3; timeout 10 minutes; existing lead-time and daily idempotency rules remain untouched.

## 5. Presentation preferences and safe migration

Remember content/view across cold reopen using the existing settings row; SavedStateHandle alone would cover recreation but not a new launch. Add **only**:

```kotlin
// AppSettingsEntity, appended fields:
@ColumnInfo(defaultValue = "'Schedule'")
val plannerSection: String = "Schedule"

@ColumnInfo(defaultValue = "'Day'")
val scheduleView: String = "Day"
```

`SettingsRepository` additions, with default implementations (`flowOf(null)` / no-op) so presentation-only/fake containers remain compatible:

```kotlin
fun observePlannerSection(userId: String): Flow<String?>
suspend fun setPlannerSection(userId: String, section: String)
fun observeScheduleView(userId: String): Flow<String?>
suspend fun setScheduleView(userId: String, view: String)
```

`SettingsDao` uses the same signatures, with setters returning `Int` affected rows, SELECT for the single column, and UPDATE by `userId`. `RoomSettingsRepository` validates `Schedule`/`Alarms` and `Day`/`Week`, and treats zero updated rows as failure. Read unknown/null values as Schedule/Day in the UI without overwriting other settings. Preference failure leaves the user's current in-memory choice usable and shows “Chưa nhớ được lựa chọn. Bạn vẫn dùng lịch được.” Do not block manual schedule/alarm operations on preference writes.

`object Migration13To14 : Migration(13, 14)` implements `override fun migrate(connection: SQLiteConnection)` with exactly:

```sql
ALTER TABLE app_settings ADD COLUMN plannerSection TEXT NOT NULL DEFAULT 'Schedule';
ALTER TABLE app_settings ADD COLUMN scheduleView TEXT NOT NULL DEFAULT 'Day';
```

No updates to product rows or previous settings, no reset/reseed/refund, no change to IDs, timestamps, repeat masks, exceptions, installed ID or chat privacy. Export `14.json` with KSP; never edit old schema JSON to make comparisons pass. Test 13→14 and the existing 12→13→14 upgrade, using a real file database, close/reopen and foreign-key checks. Keep direct helper tests of 12→13 targeting schema 13.

Planner restoration order is explicit destination request/Home shortcut/bubble alias > existing SavedStateHandle section > persisted preference > Schedule. Read persisted preference only while the handle has no selection; an asynchronous settings emission must not override a newer user action. Keep the existing `wp3.planner.section` key and route types. Persist a section only after intentional selection/explicit navigation, never a temporary default emitted before settings load. Schedule view uses restored handle > persisted choice > Day. Each preference write is serialized/coalesced so the last tap wins. Keep local selections on write failure and allow another explicit selection to retry.

## 6. Vietnamese copy and asset contract

### Copy inventory

Put all new visible and accessibility copy in `shared/src/commonMain/composeResources/values/strings.xml`, with `wp4_` keys; reuse existing common Back/Close/Retry keys. Format dates/times from data, not raw ISO dates or zone IDs. Existing alarm-only resource keys may be updated where all their callers are WP4; do not change shared overlay/chat copy.

| New key stem | Required Vietnamese text / formatting |
| --- | --- |
| `wp4_day`, `wp4_week`, `wp4_repeat_weekly` | “Ngày”, “Tuần”, “Lặp mỗi tuần” |
| `wp4_window` | “Hiện lịch hỗ trợ từ 06:00 đến 22:00.” |
| `wp4_day_empty` | “%1$s chưa có lịch. Thêm một việc thường lặp để dễ nhìn nhịp ngày.” |
| `wp4_add_schedule`, `wp4_manual`, `wp4_phrase` | “Thêm lịch”, “Tự thêm lịch”, “Viết một câu” |
| `wp4_phrase_unavailable` | “Nhập bằng câu cần kết nối máy chủ. Bạn vẫn có thể tự thêm lịch.” |
| `wp4_phrase_example` | “Học từ thứ Hai đến thứ Sáu, 08:30–11:30.” |
| `wp4_phrase_title`, `wp4_preview_action` | “Viết lịch bằng một câu”, “Tạo bản xem trước” |
| `wp4_phrase_consent_title` | “Gửi câu này để tạo lịch?” |
| `wp4_phrase_consent_body` | “Câu bạn viết và mã cài đặt sẽ được gửi đến máy chủ AsaLife để tạo bản nháp. Câu có thể được chuyển đến nhà cung cấp AI để xử lý. Lịch chỉ được lưu khi bạn xác nhận.” |
| `wp4_phrase_consent_allow` | “Đồng ý và tạo bản xem trước” |
| `wp4_interpreting` | “Đang tạo bản xem trước…” |
| `wp4_preview_title`, `wp4_ambiguous` | “Kiểm tra lịch trước khi lưu”, “Giờ này cần bạn xác nhận.” |
| `wp4_keep_existing`, `wp4_review_replace` | “Lưu thêm, giữ lịch cũ”, “Xem lịch sẽ thay” |
| `wp4_replace_body` | “Các lịch dưới đây sẽ bị thay toàn bộ, gồm tất cả ngày lặp đã liệt kê.” |
| `wp4_replace_confirm` | “Thay toàn bộ các lịch đã liệt kê” |
| `wp4_save_schedule`, `wp4_save_alarm` | “Lưu lịch”, “Lưu báo thức” |
| `wp4_invalid_time`, `wp4_reversed_time` | “Nhập giờ theo dạng 08:30.”, “Giờ kết thúc cần sau giờ bắt đầu.” |
| `wp4_missing_title`, `wp4_missing_day` | “Đặt tên để dễ nhận ra việc này.”, “Chọn ít nhất một ngày trong tuần.” |
| `wp4_save_failed` | “Chưa lưu được. Nội dung bạn nhập vẫn được giữ.” |
| `wp4_load_failed` | “Chưa đọc được lịch trên máy.” |
| `wp4_alarm_empty` | “Chưa có báo thức. Đặt một giờ để bắt đầu ngày cùng Asa.” |
| `wp4_alarm_first` | “Đặt báo thức đầu tiên” |
| `wp4_alarm_limited` | “Báo thức hiện có thể trễ.” |
| `wp4_alarm_exact_help` | “Xem cách bật đúng giờ” |
| `wp4_alarm_status` | “Xem trạng thái báo thức” |
| `wp4_alarm_limit` | “Bạn đã có 10 báo thức. Sửa hoặc xóa một báo thức để thêm giờ mới.” |
| `wp4_time_dial`, `wp4_time_input` | “Mặt đồng hồ”, “Nhập số” |
| `wp4_exact_title` | “Cho phép báo thức đúng giờ” |
| `wp4_exact_body` | “Quyền này giúp AsaLife đặt báo thức vào giờ bạn chọn. Bạn sẽ chọn quyền trong Cài đặt của điện thoại.” |
| `wp4_exact_limit` | “Nếu chưa bật, báo thức có thể trễ và khả năng hiển thị phụ thuộc cài đặt máy.” |
| `wp4_open_settings`, `wp4_inexact` | “Mở cài đặt”, “Dùng gần đúng” |
| `wp4_fullscreen_title` | “Hiện báo thức trên màn khóa?” |
| `wp4_fullscreen_body` | “Bạn có thể cho AsaLife mở màn báo thức khi máy đang khóa. Nếu chưa bật, việc hiện thông báo và phát chuông còn phụ thuộc cài đặt máy.” |
| `wp4_later` | “Để sau” |
| `wp4_alarm_ended` | “Báo thức này đã dừng” |
| `wp4_delete_alarm`, `wp4_delete_rule` | “Xóa báo thức”, “Xóa toàn bộ lịch lặp” |
| `wp4_delete_dated` | “Xóa lịch chỉ ngày %1$s” |
| `wp4_discard_title`, `wp4_keep_editing`, `wp4_discard` | “Bỏ thay đổi?”, “Tiếp tục sửa”, “Bỏ thay đổi” |

Use “mình–bạn” only where Asa speaks; utility/permission/destructive copy stays concise and neutral. No guilt, slang, excessive emoji or guarantees of exact operation on every OEM.

### Fonts and other assets

The approved fonts already exist. **Reuse them unchanged**, not another copy under Android `res/font` or assets. Canonical provenance is [third_party/fonts/be-vietnam-pro/SOURCE.md](../../third_party/fonts/be-vietnam-pro/SOURCE.md). Upstream is pinned to Google Fonts revision `c13390277dfb1fcc7415d84ef7ef9cfc1e52f8c1`; [pinned metadata](https://raw.githubusercontent.com/google/fonts/c13390277dfb1fcc7415d84ef7ef9cfc1e52f8c1/ofl/bevietnampro/METADATA.pb) identifies the family, weights and OFL.

| Obtain from this exact URL if the checkout needs restoration | Existing bundled path | Bytes |
| --- | --- | ---: |
| `https://raw.githubusercontent.com/google/fonts/c13390277dfb1fcc7415d84ef7ef9cfc1e52f8c1/ofl/bevietnampro/BeVietnamPro-Regular.ttf` | `shared/src/commonMain/composeResources/font/be_vietnam_pro_regular.ttf` | 132,948 |
| `https://raw.githubusercontent.com/google/fonts/c13390277dfb1fcc7415d84ef7ef9cfc1e52f8c1/ofl/bevietnampro/BeVietnamPro-Medium.ttf` | `shared/src/commonMain/composeResources/font/be_vietnam_pro_medium.ttf` | 135,980 |
| `https://raw.githubusercontent.com/google/fonts/c13390277dfb1fcc7415d84ef7ef9cfc1e52f8c1/ofl/bevietnampro/BeVietnamPro-SemiBold.ttf` | `shared/src/commonMain/composeResources/font/be_vietnam_pro_semibold.ttf` | 136,736 |
| `https://raw.githubusercontent.com/google/fonts/c13390277dfb1fcc7415d84ef7ef9cfc1e52f8c1/ofl/bevietnampro/OFL.txt` | `shared/src/commonMain/composeResources/files/licenses/be_vietnam_pro/OFL.txt` | 4,397 |

The identical source-side license remains `third_party/fonts/be-vietnam-pro/OFL.txt` (SIL OFL 1.1, Be Vietnam Pro Project Authors). Retain existing notices/license access. Restore only from pinned URLs and compare SHA-256 to SOURCE.md; do not download fonts at build time or runtime. No subsetting, italics, synthesized bold or font updater in WP4.

Font loading remains existing `rememberBeVietnamProFontFamily()` → `createAsaTypography()` → `AsaV2Theme`. Weights are 400/500/600; `FontSynthesis.None`. Use existing `AsaV2Theme(useSystemFont=true)` for the deterministic system-font fallback and verify missing-glyph system fallback on device. No user font setting is added.

Total uncompressed bundled fonts: **405,664 bytes**; fonts plus one packaged OFL: **410,061 bytes ≈400.45KiB**. WP4 font/illustration/audio **increment is 0 bytes**. Compression and compiled UI can change APK size; compare like-for-like debug/release builds from the implementation baseline rather than calling these raw bytes an APK increase. Keep one packaged copy of each file and record actual compressed entry sizes and total APK delta. Reuse the existing static `AsaCharacter` for ringing; no new artwork/audio.

## 7. Accessibility and deterministic tests

### Test harness

- Existing JUnit4/Robolectric SDK 36 and Roborazzi native graphics; use `RenderHostApplication` for static shots, new probe application only for flows.
- New `Wp4Fixtures.kt` reuses `Wp3Viewport`, `Wp3Compact` (360×640dp), `Wp3Wide` (411×891dp), and the existing capture conventions. Add a WP4 capture function rather than changing how WP1–WP3 captures render.
- Locale `vi-VN`; mdpi for new PNGs so expected pixel dimensions equal dp. Set actual Robolectric qualifiers and font scale **before composition**, keyed by fixture/theme/size; restore locale, qualifiers/font scale and activity/application state after each case.
- Fixed `TimeEnvironment`: `2026-11-11T00:00:00Z`, explicit `Asia/Saigon` for image fixtures. No PNG depends on the JVM's three test-zone settings. Separate behavior tests assert actual UTC/Saigon/Los Angeles mappings, midnight and DST.
- Default assets: normal static Asa, default outfit; no live GL, motion, real interpreter/HTTP, real permission launchers or ambient clock. Blank-loading states do not invent rows or times.
- Hosted fixtures include Planner selection controls, actual bottom bar and 24dp top/bottom inset reservations as in WP3. Ringing fixtures use the independent full-screen activity content with safe insets, without bottom tabs. Editor/consent overlays render inside the same bounded host they use at runtime.

Fixture data is fixed:

| Fixture name | Data |
| --- | --- |
| `scheduleEmpty` | Ready, no rows; Wednesday selected; gate false |
| `schedulePopulated` | `study-am`: Học, STUDY, mask31, 08:30–11:30; `meal`: Ăn trưa, MEAL, mask31, 12:00–13:00; `work-pm`: Công việc, WORK, mask31, 14:00–18:00; Wednesday `short-a`/`short-b`: 18:00–18:05 and 18:05–18:10 |
| `scheduleLegacy` | Above plus `late`: Ca đêm, WORK, Sunday mask64, 22:30–02:00; `dated`: Khám sức khỏe, HEALTH, localDate 2026-11-12, 09:00–10:00; preserve an exception date on a repeat rule |
| `scheduleEditError` | Title “Học tiếng Việt và English”, start raw `8:`, end raw `07:00`, mask0; distinct malformed/reversed/no-day error variants |
| `phraseReady` | Fake gate true; exact §6 example; zero interpreter calls before accept |
| `previewConflict` | Incoming Wednesday Học 09:00–10:00 conflicts with existing `study-am` mask31; replacement names all five weekdays; ambiguous variant requires explicit check |
| `alarmsReady` | `school`: Dậy đi học, 07:00, mask31, enabled; `rest`: Nghỉ cuối tuần, 08:30, mask96, disabled; first next occurrence is the calculator result for the fixed clock |
| `alarmsLimited` | Same rows; all permission booleans false; both collapsed and expanded card |
| `alarmEditError` | Raw numeric hour `24`, minute `6x`, optional 40-character Vietnamese label; retain draft/error |
| `ringingActive` | Session `wp4-ring`, 07:00, label “Dậy đi học”, snoozeCount1, allowed=true; additional 00:00/23:59 clock fixtures |
| `ringingLocked` | Same time/count, generic “Báo thức”; private source title “Khám riêng tư” must be absent everywhere |
| `ringingEnded` | empty=true; only ended text/close; no active commands |

### New shared tests: exact methods and assertions

Each semicolon-separated method below is a separate test. Loops through zones/colors do not count as additional JUnit tests.

| Class/path from §2 | New methods (minimum) |
| --- | --- |
| `SchedulePresentationTest` (5) | `dayAndWeek_projectTheSameIdsTimesAndCategories`; `weekOrdersMondayToSunday_andRowsByTime`; `legacyDatedOutsideAndOvernightRows_remainAddressable`; `shortAdjacentRows_keepDistinctStableKeys`; `initialDay_usesActualLocalDateAcrossZonesAndMidnight` |
| `Wp4ScheduleViewModelTest` (12) | `firstViewAndPreferenceRestore_keepExplicitSelection`; `observationFailure_retriesWithoutErasingLastRows`; `saveFailure_keepsRawDraftAndOriginalId`; `rapidSave_writesOnceAndCancellationPropagates`; `restoredDraft_doesNotWriteOrSend`; `unavailableGate_blocksInterpreterAndKeepsManualSave`; `openExampleAndUnconsentedInterpret_makeZeroCalls`; `acceptedRequest_sendsOnceAndAlwaysOpensPreview`; `cancelAndLateResponse_doNotReopenOrWrite`; `ambiguity_requiresExplicitConfirmation`; `replacement_requiresCurrentAffectedRulesAndExplicitConfirm`; `failedConfirm_keepsPreviewAndOriginalRules` |
| `AlarmsViewModelTest` (10) | `saveWithoutExact_opensConsentAndKeepsDraft`; `declineExact_returnsToEditorAndExplicitSaveUsesFallback`; `settingsResume_rechecksPermissionWithoutAutoSaving`; `listConsent_returnsToListAndNeverPromptsOnVisit`; `failedSaveAndToggle_keepDraftAndPersistedRows`; `rapidSaveAndPostCommitRescheduleFailure_reuseOneAlarmId`; `restoredEditorAndConsent_doNotLaunchOrWrite`; `draftAndListNextTrigger_refreshOnTimeZoneChangeAndResume`; `deleteRequiresConfirm_andFailureKeepsRow`; `limitAndUnsupportedRepository_doNotOfferFakeSuccess` |
| `Migration13To14Test` (4) | `helper_validates14AndAddsOnlyPresentationColumns`; `room12And13_upgradePreservesEveryProductRowAndPreference`; `freshAndMigrated14_haveMatchingSchemaAndDefaults`; `failedMigration_rollsBackAndRetryKeepsOriginalRows` |
| `PlannerPreferencesTest` (3) | `sectionAndView_roundTripAcrossFileReopen`; `defaultsAndUnknownValues_useScheduleAndDayWithoutProductWrites`; `failedPreferenceWrite_keepsOtherSettingsAndLedger` |
| existing `AlarmRepositoryTest` (+1) | `suppliedCreateId_retriesSameAlarmAcrossReopen`: same ID across repeated/concurrent upserts and file reopen, one row, original creation/unchanged-time edit timestamp retained, existing ownership and ten-alarm limit still enforced |
| existing `AsaColorContrastTest` (+3) | `wp4CategoryPairs_lightAndDark_meetTextContrast`; `wp4ControlsStatusAndTimeInput_meetContrast`; `wp4PressedFocusedAndSelectedPairs_meetContrast` |

Minimum **38 additional shared tests**, preserving the existing count. Include fake coroutine dispatchers, held operations and counting interpreter/permission monitor, not sleeps. Add cancellation assertions to request/write tests. Preserve existing alarm scheduler/session/reward, calendar parsing/HTTP/transaction and timezone tests; do not duplicate those algorithms in the UI tests.

Contrast assertions use the actual production token functions and the existing sRGB relative-luminance helper: ≥4.5:1 for all text pairs (also the large clock as a conservative rule), ≥3:1 for meaningful icon/check/border/focus pairs against their actual background. Composite pressed/focused ripple and scrim layers first; do not compare uncomposited alpha colors. Check all six category pairs and status/control states in both themes. Disabled-control contrast is documented separately, not misreported as an active-control pass. This extends the existing test approach and follows [WCAG text contrast](https://www.w3.org/WAI/WCAG22/Understanding/contrast-minimum.html). Pixel antialiasing, complete TalkBack traversal and OEM behavior still require visual/device checks.

### New app UI tests: exact methods and assertions

`Wp4ScheduleUiTest` adds 9 methods:

1. `dayIsDefault_andWeekAndDayRemainUserSelectable`: same rows, explicit selected semantics; Week restores after tab/recreation and cold reopen preference.
2. `oneAddAction_keepsManualAvailableWithInterpretationOff`: one root add target, no AI plus or runnable phrase item, manual save offline.
3. `manualEditor_errorsKeepDraft_andDirtyBackAsksBeforeDiscard`: invalid time/window/mask, correction, save failure and IME Back.
4. `legacyRows_showDatesFullTimesAndWholeRuleDeleteConfirmation`: open each stored ID; deny delete leaves storage unchanged.
5. `phraseConsent_exampleAndRetryNeverSendImplicitly`: count zero on entry/example/decline, one after accept; accepted chat privacy has no effect.
6. `previewAmbiguityAndReplacement_requireSeparateConfirmation`: default keep-existing, all-day scope visible, cancel no write.
7. `calendarChoices_haveChecksRolesAnd48DpNonoverlappingTargets`: view/day/category/method/close/save, selected not hue-only.
8. `calendarAtFontScales_keepsActionsAndErrorsReachable`: 360/411, 1.0/1.3/1.6/2.0, light/dark; raw input/long Vietnamese/combining marks; no essential text overflow.
9. `talkBackOrderAndRecreation_keepDayHeadingsDraftAndSelection`: heading/list/row reading order; no auto interpretation on restore.

`Wp4AlarmUiTest` adds 10 methods:

1. `dialAndNumericInput_editTheSame24HourDraft`: switch modes, valid/invalid partial input, weekdays/once; save blocked while invalid.
2. `createDeclineExact_saveEditAndConfirmedDelete_preserveOneRow`: complete actual flow with permission fake and stored ID.
3. `editorConsentAndSystemReturn_keepDraftAndActualPermission`: grant/deny/cancel/resume origins; zero automatic save/launcher calls.
4. `capabilityCard_hasFourTruthfulRowsAndSecondaryActions`: no prompts on visit, separate exact/full-screen/notification/battery targets, collapsed/expanded semantics.
5. `rowSwitch_doesNotOpenEditor_andStateIsNotColorOnly`: checked semantics, Bật/Tắt, ≥48dp separate targets, no delete on list.
6. `alarmErrorsAndLimit_keepDraftAndStoredData`: read failure/retry, failed save/delete/toggle and ten-row limit; no false completion.
7. `ringingCompactAt200_hasVisibleStopSnoozeAndFullClock`: both widths plus 640×360; all valid clock pairs measured in Compose, explicit screenshot checks for widest digits; stop without scroll.
8. `lockedAndEndedRinging_hidePrivateLabelAndUnsafeCommands`: generic label, absent private semantics, ended state only close.
9. `alarmAndConsentAtFontScales_have48DpTargetsAndUncutActions`: both widths/themes, four scales; focus and touch tests for consent/back/picker/delete/actions.
10. `plannerShortcutsAndColdRestore_keepCorrectSectionAndSingleEntry`: explicit shortcut beats persisted Alarms/Week, cold selection restore, no duplicate routes.

For actionable bounds, measure actual laid-out bounds in dp (and touch bounds where Compose exposes them), not only a hardcoded `heightIn`. Assert width/height ≥48dp and no overlapping hit regions between unrelated actions, using 1dp rounding tolerance. Full-width event rows and chips include short labels. After scroll-to, assert complete target and text are inside the visible content area; root `assertIsDisplayed()` alone is insufficient. For critical Text nodes collect `TextLayoutResult` and assert no visual overflow/ellipsis. Check roles, `selected`/toggle state, visible checkmarks (`asa_chip_check`) and Vietnamese labels. Decorative art has null/cleared semantics. Busy/error announcement uses one polite live region per result, not duplicate labels.

Use these test tags as the production-to-fixture contract; tags supplement visible Vietnamese labels and do not replace accessibility names:

| Region | Exact tags |
| --- | --- |
| Host/selection | Keep `planner_schedule`, `planner_alarms`, `schedule_root`; add `schedule_view_day`, `schedule_view_week`, `schedule_day_list`, `schedule_week_list` |
| Day/event/legacy rows | Keep `schedule_day_<DAY>`, `schedule_event_<id>_<DAY>`, `schedule_legacy_<id>`; DAY is enum name such as `MONDAY`; new `schedule_legacy_section` anchors the legacy group |
| Calendar add | Keep `schedule_add` on the single root CTA; add `schedule_add_methods`, `schedule_manual`, `schedule_phrase_method` (last absent when unavailable) |
| Calendar editor | Keep `schedule_editor_title`, `schedule_editor_start`, `schedule_editor_end`, `schedule_weekday_<DAY>`, `schedule_category_<CATEGORY>`, `schedule_save`, `schedule_delete`, `schedule_editor_error`; add `schedule_save_error` |
| Phrase/preview | Keep `schedule_ai_sheet`, `schedule_phrase`, `schedule_interpret`, `schedule_ai_cancel`, `schedule_preview_<index>`; add `schedule_phrase_consent`, `schedule_phrase_allow`, `schedule_phrase_decline`, `schedule_ambiguity_<index>`, `schedule_replace_review`, `schedule_replace_confirm`, `schedule_replace_cancel` |
| Alarm list/status | Keep `add_alarm`, `alarm_<id>`, `toggle_<id>`, `alarm_status`, `open_exact_consent`, `open_fullscreen_consent`; add `alarm_status_toggle`, `alarm_notifications_action`, `alarm_battery_action` |
| Alarm editor | Keep `alarm_label`, `save_alarm`; add `alarm_hour_input`, `alarm_minute_input`, `alarm_time_dial_mode`, `alarm_time_numeric_mode`, `alarm_next_trigger`, `alarm_save_error`, `delete_alarm`, `confirm_delete_alarm`, `cancel_delete_alarm` |
| Ringing/consent | Keep `ringing_clock`, `dismiss_alarm`, `snooze_alarm` and all consent tags in §4.5; add `ringing_ended`, `ringing_close` |

Remove assumptions that the normal schedule has `schedule_grid` or an AI `schedule_ai` plus. Preserve their original behaviors through the named Day/Week and method-sheet assertions. Use these same tags for screenshot scroll anchors and assert an intended anchor exists before capture.

Add new class/method pairs to `required-tests.txt` and appropriate sets/classes in `verify.sh`. The 19 new UI methods plus the 9 new screenshot methods below raise app test counts by at least **28**. Retained tests can change selectors/specification but cannot disappear to offset these increases.

## 8. Roborazzi additions and controlled golden migration

### New screenshot APIs and naming

`U/fixtures/Wp4Fixtures.kt` defines:

```kotlin
internal enum class Wp4Frame { Planner, Ringing }

internal fun AndroidComposeTestRule<ActivityScenarioRule<MainActivity>, MainActivity>.captureWp4(
    viewport: Wp3Viewport,
    dark: Boolean,
    fontScale: Float,
    specimen: String,
    anchor: String = "top",
    scrollTo: String? = null,
    frame: Wp4Frame = Wp4Frame.Planner,
    useSystemFont: Boolean = false,
    content: @Composable () -> Unit,
)
```

Output: `androidApp/src/test/screenshots/wp4_<specimen>_<width>x<height>_<light|dark>_fs<100|200>_<anchor>.png`. Capture the bounded fixture node after fonts/composition settle; inspect decoded PNG dimensions. `_top` is initial viewport, `_action`/`_error`/`_legacy` is a deliberate scroll anchor; take both when necessary. Never use only a 1400dp fixture to claim a phone layout fits. Ringing `_top` must already include its stop/snooze without a scroll.

### Exact new screenshot test names and matrix

Use these fixed coverage sets: **B** = 360×640 and 411×891, light/dark, font scale 100% and 200% (eight variants); **R** = both sizes/themes at 200% (four variants); **E** = 360×640 light at 200% and 411×891 dark at 200% (two variants). B covers the main surfaces; R/E focus state-specific risk without multiplying every state by the full matrix. Each method iterates exactly the specimens/sets below; one method is one JUnit test.

| Class / test method | Specimens and required anchors |
| --- | --- |
| `Wp4ScheduleGoldenTest.dayEmptyAndPopulated_360And411_lightDark_100And200` | `day_empty` B, `day_populated` B; top + primary action at 200% |
| `Wp4ScheduleGoldenTest.weekAndLegacy_360And411_lightDark_100And200` | `week` B, `legacy` R; week top + final day and legacy rows by scroll anchor |
| `Wp4ScheduleGoldenTest.manualEditorAndErrors_360And411_lightDark_100And200` | `schedule_editor` B, `schedule_time_error` R, `schedule_save_error` E; field/error + action |
| `Wp4ScheduleGoldenTest.phraseUnavailableConsentPreviewAndConflict_360And411_200` | `add_unavailable`, `phrase_consent` R; `phrase`, `preview_ambiguous`, `preview_conflict`, `replace_confirm` E; top + long action/affected-rules anchor |
| `Wp4AlarmGoldenTest.listEmptyReadyAndLimited_360And411_lightDark_100And200` | `alarms_ready` B, `alarms_empty` R, `alarms_limited` R, `capabilities_expanded` R; top + actions/last status row |
| `Wp4AlarmGoldenTest.editorDialNumericAndFailure_360And411_lightDark_100And200` | `alarm_numeric` B; `alarm_dial` at both sizes/themes, 100%; `alarm_invalid` R; `alarm_save_error`, `alarm_delete_confirm` E; picker/error + save/confirmation |
| `Wp4AlarmGoldenTest.exactAndFullScreenConsent_360And411_lightDark_100And200` | `exact_consent` B, `fullscreen_consent` R; top + both decisions |
| `Wp4AlarmGoldenTest.ringingAndEnded_360And411_lightDark_100And200` | `ringing` B, `ringing_midnight` R, `ringing_locked` R, `ringing_ended` E; all critical actions in initial viewport |
| `Wp4AlarmGoldenTest.shortLandscapeImeAndSystemFont_200_lightAndDark` | `ringing_landscape` at 640×360; `alarm_numeric_ime` and `schedule_editor_ime` at 360×640 and 411×891 with a 280dp IME inset; `system_font` at 360×640 for both editor and ringing, using distinct specimen suffixes |

The last method also captures a schedule phrase composer with the IME at 200% (`phrase_ime`) and confirms close/submit remain accessible. Share the fixture machinery only; do not add production preview screens or an app debug gallery. Avoid duplicate captures when an anchor is already fully visible. Save any approved matrix reduction as a documented risk decision, not a silent omitted test.

### Existing goldens expected to change

Re-record these existing PNGs in place; preserve their required test methods. Their filenames reflect historical fixtures, not a mandate to keep the old design.

| Existing test owner | Exact existing PNG set | Intentional change |
| --- | --- | --- |
| `AlarmGoldenTest` | `s3_alarm_list_{light,dark}.png`, `s3_alarm_list_empty_{light,dark}.png`, `s3_alarm_list_large_{light,dark}.png` | V2 typography/background, next summary/card, one add action and no inline delete |
| `AlarmGoldenTest` | `s3_exact_consent_{light,dark}.png`, `s3_exact_consent_large_{light,dark}.png` | V2, approved concise copy, secondary decline |
| `AlarmGoldenTest` | `s3_ringing_{light,dark}.png`, `s3_ringing_large_{light,dark}.png` | Full-scale clock, smaller/omitted art, pinned stop/snooze |
| `ScheduleGoldenTest` | `s9_schedule_empty_{light,dark}.png`, `s9_schedule_empty_large_{light,dark}.png` | Default Day and new empty/add state |
| `ScheduleGoldenTest` | `s9_schedule_week_{light,dark}.png`, `s9_schedule_week_large_{light,dark}.png` | Explicit `view=Week`; new grouped overview, all seven headings |
| `ScheduleGoldenTest` | `s9_schedule_ai_{light,dark}.png` | Explicit fake availability and approved unambiguous example; composer is pre-consent, no HTTP |
| `Wp3GoldenTest` | `wp3_planner_alarms_{360x640,411x891}_{light,dark}_fs200_top.png` | Entire hosted body now V2/new list |
| `Wp3GoldenTest` | `wp3_planner_sheet_360x640_{light,dark}_fs100_action.png` | New phrase composer inside Planner, fake availability, explicit new callbacks |

This is **30 existing PNGs** (14 alarm + 10 schedule + 6 hosted Planner). Update direct render wrappers from `AsaTheme` to `AsaV2Theme` in these tests; production itself wraps the Planner and ringing entry points. Do not silently render V2 only in tests. `ScheduleGoldenTest.emptyAndPopulatedWeek_lightAndDark` should be renamed to `emptyDayAndPopulatedWeek_lightAndDark` so its new empty-Day fixture is truthfully named; update its required pair. Keep large Week fixtures explicitly Week. Update old large-ring artwork assertions to conditional art/essential clock/action assertions, without deleting the test.

Expected unchanged: all `wp1_*`, `wp2_*`, Home/quests `wp3_*`, `wp3_bar_*`, `wp3_corner_*`, `wp3_alarm_error_*` and `wp3_schedule_error_*` (the latter are **Home utility-card** samples), shop/inventory, GL placeholders, room, chat, Settings, overlay `s4_*`, `s3_character_1080x880.png` and sprite/expression goldens. Shared `AlarmScaffold` must remain stable specifically to protect overlay goldens. Any change outside the allowlist requires root-cause correction or an explicit, explained WP4 dependency; never accept a blanket re-record.

### Record and verify procedure

1. Before implementation, save a clean baseline `bash scripts/verify.sh` result and like-for-like APKs outside the source tree. Record baseline revision, counts and hardware-gate state. Do not assume README's past result is a new run.
2. Add/change behavioral assertions and intentional fixture state before recording. Ensure every removed selector has equivalent new behavior coverage. Update renamed test pairs in the same commit.
3. Record deliberately using the **exact README command**:

   ```bash
   ./gradlew --no-daemon :androidApp:testDebugUnitTest -PtestTz=UTC -Proborazzi.test.record=true --rerun-tasks
   ```

4. Review the changed-PNG list against the 30-file allowlist and new `wp4_` files. View before/after at actual resolution; check both scroll anchors, Việt diacritics, selected checks, time digits, long errors, consent choices and all ringing actions. Correct layout before accepting a golden. Do not increase diff tolerances to hide issues.
5. Run a fresh verification with **no record flag**:

   ```bash
   ./gradlew --no-daemon :shared:testAndroidHostTest :androidApp:testDebugUnitTest -PtestTz=UTC --rerun-tasks
   bash scripts/verify.sh
   ```

6. Preserve verifier output and its JUnit/HTML/render evidence under `build/verification/{UTC,Asia_Saigon,America_Los_Angeles}/`, plus build/lint/APK evidence under `build/verification/build/`. The script clears active test results between zones; retain its per-zone archives.

The implementation's planned minimum final counts are **429 shared (391+38)** and **289 app (261+19+9)** in each timezone, with failures/errors/skips all zero. Set `verify.sh` floors to the actual final counts if higher; never below these retained-test-plus-new-test minima or a higher baseline found when implementing. The original ≥324/≥162 floor is therefore also preserved. PNG count does not count as test count. CI/verifier must never use `roborazzi.test.record=true`.

## 9. Screen migration and compatibility order

1. Land local category/layout APIs and new UI tests without changing the legacy root or existing global tokens.
2. Add preferences/migration and state behavior with existing screens still rendering; keep defaulted constructor additions and exact caller updates. Do not change alarm/reward/schedule domain models to simplify UI.
3. Switch only Planner's complete subtree to V2, then calendar surfaces, alarm list/editor/consents and ringing activity. Update relevant static test wrappers concurrently. Overlay continues to call its unchanged `AlarmScaffold` under legacy `AsaTheme`.
4. Keep canonical `Planner`, section keys, explicit shortcut overrides and legacy Schedule/Alarms aliases. Do not introduce new top-level tabs, duplicate back stacks or call the old screen via a second route.
5. Keep unsaved editor state in the entry-scoped VM and SavedStateHandle. When closing consent, return to its origin before considering root Back. Avoid a global back handler that turns IME Back into draft loss. Existing root Back still returns Home, then exits.
6. New preference schema defaults give existing installs Day/Schedule without rewriting any alarm/calendar data. Existing enabled inexact alarms retain their behavior. Add no startup permission tour or migration-specific reschedule; retain existing process-start rescheduling unchanged.
7. Update golden fixtures in the controlled list, add the bounded WP4 matrix, review images, then run verification across all zones. Global screenshots outside WP4 are a guard against accidental theme spread.

The intended visual differences are WP4 screen typography/palette/layout/copy only. Home summaries must still observe the same persisted alarm/calendar rows after save/delete/toggle. Retain smoke coverage: Home → calendar → save → Home summary; Home → alarms → save → Home next alarm; bubble/next-alarm notification → canonical Planner section; Back without duplicate Home. Other screens should still compile, navigate and preserve their saved state.

## 10. Acceptance checklist and reviewer gates

Every checkbox below maps directly to §7.8. Mark it only with linked test/image or device evidence during implementation.

### Calendar acceptance

- [ ] **S1 — Ngày/Tuần cùng nguồn:** one observed `rules` and `scheduleContent`; parity test plus Day/Week goldens.
- [ ] **S2 — TalkBack có thứ tự:** ordered days/rows, heading/role/labels, device TalkBack task recorded; host semantics alone is not device evidence.
- [ ] **S3 — Chủ động chọn danh sách:** visible Day/Week controls, checks/selected semantics, cold preference restore and no automatic accessibility-mode override.
- [ ] **S4 — Một điểm thêm:** one labelled “Thêm lịch”; method sheet distinguishes manual/phrase; no second plus FAB.
- [ ] **S5 — Nói rõ 06:00–22:00:** visible in list/editor and near invalid input; unchanged validation boundaries.
- [ ] **S6 — Giữ lịch cũ:** dated/outside/overnight original IDs and exceptions still visible/editable; real file upgrade/reopen verified.
- [ ] **S7 — Lỗi giữ bản nháp:** raw text, times, days/category and ID survive failed save, tab switching and supported process recreation.
- [ ] **S8 — Xóa/thay đúng phạm vi:** editor delete and preview replacement explicitly list whole-rule/date scope; Cancel retains rows; changed conflicts invalidate confirmation.
- [ ] **S9 — Không gửi trước consent:** zero calls on entry/example/decline/programmatic unconsented command; one accepted captured request; cancellation invalidates late responses.
- [ ] **S10 — Nhập tay khi server chưa sẵn:** production gate false, runnable phrase action absent, manual create/edit/delete works offline.
- [ ] **S11 — AI luôn xem trước:** ambiguous/invalid drafts blocked; no write before explicit preview confirmation; fake preview/error/conflict images present.

### Alarm acceptance

- [ ] **A1 — Bộ chọn và nhập số:** shared 24-hour draft, dial and numeric alternatives, errors/partial input, TalkBack and 200% flow.
- [ ] **A2 — Lần reo tiếp theo:** list and editor use existing calculator, local Vietnamese day/time, DST/resume/zone cases pass.
- [ ] **A3 — Exact đúng đường:** only `SCHEDULE_EXACT_ALARM` through explicit consent; manifest/scheduler contract tests unchanged; no workaround permission.
- [ ] **A4 — Từ chối dùng gần đúng:** editor draft survives and explicit save succeeds through current fallback; list states limits truthfully.
- [ ] **A5 — Đọc lại quyền:** resume after allow/deny/cancel refreshes actual snapshot and correct origin; tapping Allow is not a grant.
- [ ] **A6 — Giữ báo thức:** IDs, labels, time/mask/enabled and associated sessions/claims survive migration/reopen; no duplicate alarm on retry.
- [ ] **A7 — Dừng ở màn thấp/chữ lớn:** stop/snooze/clock inside initial 360×640 and 640×360 viewports at 200%; no swipe/scroll required to stop.
- [ ] **A8 — Riêng tư màn khóa:** existing loader unchanged; locked fixture/test has generic label, private text absent from semantics; device locked test recorded.
- [ ] **A9 — Báo lại/timeout/chống thưởng lặp:** existing service/session/reward tests retained and green, no UI-domain shortcut; 5min/3/10min and lead-time rules unchanged.
- [ ] **A10 — Không đổi scheduler vì bố cục:** no scheduler/receiver/service/Direct Boot/audio/reward implementation diff; entry theme/layout changes only.

### Reviewer gate checklist

- [ ] **Scope GO:** diff matches this manifest/WP4; WP5–WP7 surfaces and product §8.5 unchanged; no secrets, new permissions/libraries, destructive migration or public server work.
- [ ] **Design GO:** reviewer views both sizes/themes, 100/200% fixture anchors; purple/pink identity, bundled Vietnamese weights and fallback remain correct; contrast tests use rendered pairings.
- [ ] **Interaction GO:** all S1–S11/A1–A10 automated portions demonstrated; 48dp targets do not overlap; checks/text/semantics supplement color; keyboard/Back/dirty-draft paths work.
- [ ] **Data GO:** 13→14 helper, 12→14 chain, fresh/reopen/rollback/product snapshots and one-gift/ledger invariants pass. No old schema deleted; current-version assertions updated without corrupting historical tests.
- [ ] **Golden GO:** all new `wp4_` images reviewed; exactly explained changes to the 30 historical PNGs; no unexplained outside-scope changes or raised image tolerances.
- [ ] **Host GO:** `bash scripts/verify.sh` passes build, server tests, Android lint, both APK checks and all three timezone runs; current/higher floors raised; zero skips/failures/errors; required pairs preserved.
- [ ] **Evidence GO:** README gives observed revision/counts/size delta, verifier archives exist, device matrix lists actual model/API/date/results separately. No stale “passed” statement borrowed from another WP.
- [ ] **Device status explicit:** complete matrix below or mark it **PENDING / NO-GO for device reliability**, with hardware need in `KNOWN_ISSUES.md`. A host pass can be recorded separately; it cannot close the device gate or justify reliability claims.

Required WP4 device matrix (at least one near-stock Android and one OEM with restrictive background behavior when available):

| Device task | Evidence required |
| --- | --- |
| Locked screen, exact allowed/denied, full-screen allowed/revoked | Real ring/notification/sound behavior and visible stop; private-label handling consistent with existing policy |
| Doze and notification denied | Actual delivered behavior/limitations, ability to dismiss/snooze; do not infer from screenshots |
| Reboot including before first unlock | Direct Boot re-arm, generic UI and post-unlock persistence/reward behavior |
| Exact permission revoke and return from Settings | Correct capability warning/fallback after fresh snapshot; alarm rows retained |
| Three snoozes, dismiss, timeout | Existing rules and no repeat payment; record actual service behavior |
| TalkBack, 200%, IME, portrait/short landscape | Complete manual schedule and alarm edit, decline consent and stop ring; no unreachable essential actions |

No model/API has been observed in this planning task. The broader eight-person user study and final integration acceptance remain WP8; this document only defines the WP4 device tasks and evidence to carry forward.

## 11. Risks and ordered small commits

| Risk | Mitigation / stop condition |
| --- | --- |
| Global theme change silently rewrites unrelated screens | Keep legacy root/tokens/overlay scaffold; exact golden allowlist; investigate any outside change before re-record approval |
| Typography clips clock/actions at 200% | Full-width clock strip, measured valid time strings, scalable content, omitted art and pinned actions; fail UI bounds test rather than shrink type |
| Body/IME/system insets applied twice | Host-bounded fixtures and one inset owner per edge; real device keyboard/landscape task |
| Consent detour loses draft or writes on resume | Saved primitive fields/origin and explicit post-return save; fake launcher counts and recreation tests |
| Late network response restores closed sheet or stale replacement | Job cancellation + generation token + current affected-rule confirmation guard |
| URL presence accidentally enables unauthenticated interpretation | Constant false production gate and command-level enforcement; fake-only active fixtures until separate operational review |
| Preference emission overrides a shortcut/user tap | Explicit precedence and initialize-once rule; serialize writes; cold/warm entry tests |
| Adding Room columns breaks historical migration snapshots | Preserve old helper targets/schema JSON; explicit-column snapshot comparisons, full chain and rollback checks |
| Retry creates a second alarm after committed save/reschedule failure | Stable create ID, persist returned ID immediately, reconcile repository before retry; held/failing operation test |
| Host green mistaken for OEM alarm reliability | Separate host/device gates and actual task logs; pending hardware remains pending |

Implementation sequence; each commit should compile and keep relevant tests passing, and none is a request to commit during this planning run:

1. **`wp4: lock regression baseline and fixtures`** — capture baseline verify/APK evidence; add deterministic fake/probe and capture helpers, existing-golden inventory and regression assertions. No new production surface yet.
2. **`wp4: remember planner presentation choices`** — two settings columns, 13→14 migration/schema, repository/DAO APIs, preservation/reopen/failure tests; update complete chains/current-version assertions and required-pair rename together.
3. **`wp4: define local time UI primitives`** — category token extraction, layout tokens, scaffold and wrapping weekday picker; contrast/target semantics; retain existing global components/tokens.
4. **`wp4: make calendar day-first`** — shared projection, Day/Week/legacy lists, explicit selected state/preferences and navigation binding. Update schedule default/navigation assertions and affected list goldens.
5. **`wp4: preserve calendar drafts and explain destructive actions`** — manual editor, validation/errors, busy lock, restore/dirty Back and confirmed whole-rule/date deletion; bounded IME/error images.
6. **`wp4: gate phrase drafts behind explicit consent`** — single add-method surface, production off gate, captured-request consent, cancellable fake preview, ambiguity and replacement guards; update existing interpreter tests/phrase goldens and add new ones.
7. **`wp4: simplify alarm management and permission returns`** — list/card, dial/input editor, next occurrence, failures/stable save ID, consent origins; bind lifecycle and saved state; keep scheduler untouched. Update flow assertions/required names in the same commit.
8. **`wp4: keep ringing actions visible`** — activity V2 Surface, responsive ringing layout/clock, locked/ended/short landscape cases; preserve activity command and privacy loaders; re-record only ringing goldens.
9. **`wp4: review goldens and close host gate`** — finalize matrix, inspect all intended PNG differences, full three-zone verifier, raise floors to observed counts, save evidence and APK deltas; update README/known issues and record device status honestly.

Reviewer returns GO/NO-GO for each applicable gate in §10. If device access or future online readiness is absent, record those facts explicitly; keep phrase interpretation off and leave the device reliability gate open. WP4 completion is never inferred from regenerated PNGs alone.

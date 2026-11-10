# AsaLife v2 — WP2 implementation plan

Status: implementation specification; no application changes or verification runs are claimed by this document. Prepared against the checkout on 2026-11-09.

Authority: [approved overhaul](UIUX_V2_PLAN.md), especially §3, §5.4, §6.1–6.2, §7.3–7.4, **§7.6**, §8.4–8.5, and [owner decisions](UIUX_V2_DECISIONS.md). All recommended decisions are approved; do not reopen the font, visual direction, optional-name onboarding, or “mình–bạn” voice.

**Scope clarification:** the approved plan assigns the design system to WP1 (§7.5) and **onboarding, startup, and existing data to WP2 (§7.6)**. WP1 is already represented in this checkout by `AsaV2Theme`, bundled fonts, shared controls, and component goldens. WP2 adopts that foundation for startup/welcome. It does not repeat WP1 or adopt the theme globally. The token/API and asset specifications below identify exactly what WP2 consumes and the few screen-local additions it needs.

## 1. Goal and boundaries

A new user can read one short welcome and enter the current Home without supplying name, gender, age, or occupation, without network or system permission requests. A returning user, including someone with an incomplete Room 12 profile, opens Home directly. Completion is acknowledged only after local persistence succeeds. Existing profile, wallet, inventory, equipment, alarms, schedules, consent, and deliberate preferences survive.

In scope:

- A welcome with static Asa artwork, approved introduction, optional name entry, busy/error states, and accessible actions.
- Startup loading/error/retry and destination decisions based on welcome completion rather than profile completeness.
- Removal of the second profile-completeness gate in `AppNavGraph`.
- A data-only Room 12→13 upgrade that grandfathers existing installations into Home, using the existing onboarding flag rather than adding another flag.
- Retaining the existing profile form as an optional editor, removing its mandatory demographic validation, and redirecting its existing callers to that form.
- Saved draft restoration, navigation idempotency, alarm-entry regression coverage, scoped theme adoption, and the tests/goldens below.

Out of scope:

- WP3 tab labels/IA, Home layout, overflow menu, permanent profile-banner removal, quest presentation, and new shortcut surfaces. Home's existing optional banner may still open the editor until WP3 removes it; it must never gate navigation.
- WP4 schedule/alarm redesign, scheduler or reward changes; WP5 shop/inventory/room redesign; WP6 settings regrouping, full profile redesign, chat/consent/payload changes, or new name-removal UX; WP7 overlay/renderer changes; WP8 whole-product/device/user research execution.
- New UI/animation/font libraries, new artwork, Live2D initialization on welcome, animation effects, network-based fonts, product-rule changes, public-server work, secrets, Accessibility Service, or release publishing.
- Switching `App.kt` or `AlarmRingingActivity` to the new theme. Linux still does not build/test Apple binaries.

The future implementation uses the approved `uiux/wp2` branch/PR workflow. This planning run writes only this file and does not create commits or push.

## 2. Current behavior and implementation decisions

| Current evidence | WP2 decision |
| --- | --- |
| `StartupViewModel` ignores its settings dependency, gates on `ProfileCompleteness`, and converts initialization failures into onboarding | Read persisted `onboardingComplete`; expose a retryable error on read/initialization failure; propagate coroutine cancellation. |
| `AppNavGraph` observes profile fields and redirects almost every destination back to onboarding | Delete that observation/effect completely. Completeness remains descriptive data for existing consumers. |
| `OnboardingWizard*` implements four mandatory answers, automatic focus, and step restoration | Replace the first-run wizard with a welcome and optional name. Retire its unreachable mandatory-step implementation/tests rather than retaining assertions for the removed behavior. |
| `RoomProfileRepository.skipOnboarding()` preserves profile data and updates flags transactionally; name-only `saveProfilePatch(..., true)` is already atomic | Reuse both unchanged. Neither path inserts a second gift. |
| `nameProvided` distinguishes an explicit “Bạn” from the seeded fallback | Preserve that distinction. Never infer name intent by comparing display strings. |
| `ProfileFormViewModel.save()` additionally requires gender, age, and occupation although `ProfileValidator` allows those fields to be absent | Remove the view-model-only requirements; retain validation for values actually supplied. |
| Existing Room 12 users can have `onboardingComplete = false`, just like a fresh install | Use an ordered data migration; do not guess from timestamps, name text, wallet balance, or whether a profile happened to exist before an asynchronous initialization. |
| `App.kt` uses legacy `AsaTheme`; shared status components require `AsaV2Theme` | Opt in at startup/welcome destinations only. The retained profile form stays on its existing legacy theme. |
| `AlarmRingingActivity` is a separate entry with a Direct Boot path | Preserve it. Prove it remains usable with an incomplete profile instead of routing a ringing session through onboarding. |
| Verifier floors are already 330 shared / 190 app; existing local XML contains 332 / 191 cases | Preserve the higher current floors and raise them for WP2. Existing XML is inventory evidence, not a fresh verification result. |

## 3. Exact implementation file inventory

For compact, unambiguous paths, concatenate these literal roots with the relative paths in the tables. There are no wildcard production edits:

```text
S = shared/src/commonMain/kotlin/io/github/tavantuan24/asalife/
A = shared/src/androidMain/kotlin/io/github/tavantuan24/asalife/
T = shared/src/commonTest/kotlin/io/github/tavantuan24/asalife/
H = shared/src/androidHostTest/kotlin/io/github/tavantuan24/asalife/
J = androidApp/src/test/kotlin/io/github/tavantuan24/asalife/
R = shared/src/commonMain/composeResources/
G = androidApp/src/test/screenshots/
```

### 3.1. Production changes

| Operation | Exact path relative to its root | Responsibility |
| --- | --- | --- |
| Create | `S/feature/onboarding/WelcomeUiState.kt` | UI state contract in §4; no platform dependencies. |
| Create | `S/feature/onboarding/WelcomeViewModel.kt` | Name intent, initialization/reconciliation, atomic completion, retry, and saved draft. Move the existing `logWizardFailure(stage)` expect declaration here unchanged; its platform actuals remain compatible. |
| Create | `S/feature/onboarding/WelcomeScreen.kt` | Welcome layout, private `WelcomeNameField`, and local `WelcomeLayout` dimensions; existing shared buttons/status. |
| Create | `S/feature/onboarding/StartupScreen.kt` | Stable loading and retryable local-data error. |
| Modify | `S/feature/onboarding/StartupViewModel.kt` | Completion-based decision, `Error`, retry guard, proper cancellation. |
| Modify | `S/app/AppNavGraph.kt` | Remove the global completeness gate; wire startup/welcome, scope theme, retain profile routes, preserve pending entry requests. |
| Modify | `S/feature/onboarding/ProfileFormViewModel.kt` | Optional fields, patch-based save, busy/error exposure, draft restoration and guarded retry. |
| Modify | `S/feature/onboarding/ProfileForm.kt` | Disable edits/save while saving, persistent save error, selected semantics with visible checks on existing choices. Keep existing form layout/type. |
| Modify | `S/feature/onboarding/ProfileFields.kt` | Add a trailing `enabled: Boolean = true` to all four field composables and forward to `OutlinedTextField`; existing callers remain source-compatible. |
| Modify | `S/data/local/AsaLifeDatabase.kt` | Set version 13; same entities and schema shape. |
| Create | `S/data/local/migration/Migration12To13.kt` | Data-only migration in §5. |
| Modify | `A/data/local/AndroidDatabaseFactory.kt` | Append `Migration12To13` to `asaLifeMigrations(time)`; retain all old migrations. |
| Generate | `shared/schemas/io.github.tavantuan24.asalife.data.local.AsaLifeDatabase/13.json` | Export with Room/KSP. Keep 1–12 byte-identical; no hand-authored schema JSON. |
| Modify | `R/values/strings.xml` | New keys in §6; only explicitly listed existing copy changes. |
| Delete | `S/feature/onboarding/OnboardingWizardLogic.kt` | Four-step state/logic replaced by the welcome. |
| Delete | `S/feature/onboarding/OnboardingWizardViewModel.kt` | Mandatory wizard VM replaced by `WelcomeViewModel`. Preserve its logging expect declaration as described above. |
| Delete | `S/feature/onboarding/OnboardingWizardScreen.kt` | Mandatory wizard UI replaced by welcome. |
| Delete | `S/feature/onboarding/WizardMotion.kt` | Step transitions no longer have a caller. |
| Modify | `README.md` | Add a short WP2 entry describing optional-name welcome, existing-user treatment, schema 13, screenshot names and record/verify commands; leave historical sprint narratives alone. |

`Routes.kt` retains `Startup`, `Onboarding`, `Home`, `ProfileWizard`, and `ProfileEditor` typed routes. `ProfileWizard` becomes a compatibility destination rendering the same optional form as `ProfileEditor`. No route rename, new navigation architecture, or schema column is needed.

No modifications to `App.kt`, theme/component production files from WP1, `RoomProfileRepository.kt`, `ProfileValidator`, product use cases, `SeedData.kt`, Gradle dependencies, the manifest, server, Live2D, or font assets are planned. Keep `ReducedMotion.kt`, its actuals, and the logging actuals intact. Welcome's still pose satisfies reduced motion without a new animation mechanism.

### 3.2. Verification changes

| Operation | Exact path | Responsibility |
| --- | --- | --- |
| Replace/rename | `T/feature/onboarding/OnboardingWizardViewModelTest.kt` → `T/feature/onboarding/WelcomeViewModelTest.kt` | 18 behavior cases in §9. |
| Delete/replace coverage | `T/feature/onboarding/OnboardingWizardStateTest.kt` | Nine obsolete step-policy cases replaced by the name-intent, Back, optional-form, and restoration cases below. |
| Modify | `T/feature/onboarding/StartupGateTest.kt` | Replace two old-gate cases with eight startup cases. |
| Create | `T/feature/onboarding/ProfileFormViewModelTest.kt` | Eight optional-editor/persistence cases. |
| Modify | `T/app/theme/AsaColorContrastTest.kt` | Add one test for actual welcome input/error combinations. Reuse its test-only luminance helpers. |
| Create | `H/data/local/Migration12To13Test.kt` | Six real-file migration cases. |
| Create | `H/data/repository/WelcomePersistenceTest.kt` | Six real-file completion/rollback/idempotency cases. |
| Modify | `H/data/local/Migration1To2Test.kt` | Latest-version assertions 12→13 and append 12→13 to its manually assembled failure-test chain, retaining historical data assertions. |
| Modify | `H/data/local/Migration2To3Test.kt` | Latest-version assertions 12→13 and append 12→13 to its manually assembled failure-test chain. |
| Modify | `H/data/local/Migration4To5Test.kt` | Latest-version assertion 12→13 only. |
| Modify | `H/data/local/MigrationV3ToV4Test.kt` | Latest-version assertion 12→13 and append 12→13 to its manually assembled failure-test chain. |
| Modify | `H/data/local/Migration10To11Test.kt` | Full-chain reopen now expects `onboardingComplete = true` for the legacy `exact` row. Direct helper migrations terminating at 11 keep their old assertions. |
| Modify | `H/data/local/Migration11To12Test.kt` | Full-chain assertions 12→13; rename the two full-chain methods as specified in §9.4. Preserve all persistence checks. |
| Replace/rename | `J/OnboardingWizardUiTest.kt` → `J/WelcomeUiTest.kt` | 16 welcome behavior/accessibility cases. |
| Modify | `J/OnboardingNavigationTest.kt` | Six new navigation specifications; no old mandatory-answer assertions. |
| Replace/rename | `J/OnboardingGoldenTest.kt` → `J/Wp2WelcomeGoldenTest.kt` | Nine screenshot tests / 52 explicitly named captures in §10. |
| Create | `J/StartupUiTest.kt` | Three loading/error/retry cases. |
| Create | `J/OptionalProfileUiTest.kt` | Four retained-editor cases. |
| Create | `J/alarm/AlarmOnboardingPriorityTest.kt` | One real ringing-entry regression case. |
| Create | `J/fixtures/Wp2WelcomeFixtures.kt` | Deterministic presentation fixtures and viewport/capture helpers. |
| Create | `J/fixtures/Wp2EntryApplications.kt` | Real-file upgrade fixture and recording/failing repository adapters for entry/UI tests; wrap existing test containers, never production services. |
| Modify | `scripts/required-tests.txt` | Replace retired class/method pairs, rename two migration pairs, add every new pair. Keep all unrelated required entries. |
| Modify | `scripts/verify.sh` | Raise floors to at least 362 shared / 213 app after measured full runs; update numeric checks and error messages together. Keep all existing gates/timezones/embedded required sets. |
| Delete/add PNGs | Exact `G/` filenames defined in §10 | Twelve retired first-run goldens replaced by 52 WP2 captures. No other golden changes are expected. |

Reuse `FileDatabaseFixture`, `SchemaDatabaseFixture`, `RenderHostApplication`, existing test applications, and the IME dispatch approach from `ChatSheetImeTest`; do not alter their general contracts. Existing `GatedSQLiteDriver` covers purchase/consumption inserts, not profile/settings updates: use narrowly scoped SQLite triggers for the new failed-update tests rather than expanding that driver. The new application fixture must build its v12 file **before** constructing/opening `AndroidAppContainer`, so the migration path is real.

## 4. Kotlin contracts and event behavior

All types below live in `io.github.tavantuan24.asalife.feature.onboarding`. Imports are the existing Compose, Lifecycle, coroutines, and domain types. These are signatures/contracts, not code to paste into this planning change.

```kotlin
enum class WelcomeSaveFailure { Named, Unnamed }

data class WelcomeUiState(
    val loading: Boolean = true,
    val nameExpanded: Boolean = false,
    val name: String = "",
    val nameError: ProfileFieldError? = null,
    val saving: Boolean = false,
    val loadFailed: Boolean = false,
    val saveFailure: WelcomeSaveFailure? = null,
    val completed: Boolean = false,
)

class WelcomeViewModel(
    private val profiles: ProfileRepository,
    private val settings: SettingsRepository?,
    private val savedState: SavedStateHandle,
) : ViewModel() {
    val state: StateFlow<WelcomeUiState>
    fun expandName()
    fun collapseName()
    fun onNameChange(value: String)
    fun continueToApp()
    fun continueWithoutName()
    fun retryInitialization()
}

enum class StartDestination { Loading, Onboarding, Home, Error }

// Preserve existing constructor and destination property; add retry().
class StartupViewModel(
    private val profiles: ProfileRepository,
    private val settings: SettingsRepository?,
) : ViewModel() {
    val destination: StateFlow<StartDestination>
    fun retry()
}

@Composable
fun WelcomeScreen(
    state: WelcomeUiState,
    onExpandName: () -> Unit,
    onCollapseName: () -> Unit,
    onNameChange: (String) -> Unit,
    onContinue: () -> Unit,
    onContinueWithoutName: () -> Unit,
    onRetryInitialization: () -> Unit,
    modifier: Modifier = Modifier,
)

@Composable
fun StartupScreen(
    destination: StartDestination,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
)

// Private implementation detail of WelcomeScreen.kt; no reusable field framework.
@Composable
private fun WelcomeNameField(
    value: String,
    error: ProfileFieldError?,
    enabled: Boolean,
    onValueChange: (String) -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
)
```

`WelcomeViewModel` stores only `wp2_name` (raw `String`) and `wp2_name_expanded` (`Boolean`) in the navigation entry's `SavedStateHandle`. Initialize them only when absent; never overwrite restored draft text after loading the profile. Do not persist `saving`, failure, keyboard visibility, or completion as authoritative saved-state flags. On recreation, re-read the existing completion flag; if already committed, set `completed = true` and let navigation remove the welcome. If a write was interrupted before commit, restore the draft with `saving = false` and allow an explicit retry.

Saved state covers system recreation with the task retained, not force-stop, recents dismissal, or reboot. Keep this distinction in evidence; `ActivityScenario.recreate()` alone is not a process-death test. Reconstruct a new VM from a copied saved-state payload and separately run the device restoration procedure. See [Android saved-state guidance](https://developer.android.com/topic/libraries/architecture/viewmodel/viewmodel-savedstate).

Completion rules:

1. Guard actions synchronously before launching a coroutine: ignore while loading, saving, or completed. Set busy before suspension. Disable editing as well as both completion actions.
2. Collapsed name entry, an empty/whitespace-only name, or explicit `continueWithoutName()` calls existing `profiles.skipOnboarding()`. Keep any raw typed draft for recovery while the screen remains mounted. Do not confirm or overwrite a stored name.
3. An expanded, nonblank name calls `saveProfilePatch(ProfilePatch(name = NameEdit.Confirm(name.trim())), finishOnboarding = true)`. Default `FieldEdit.Keep` protects every other field. Deliberately typing “Bạn” is a confirmed name; merely showing the fallback is not.
4. Reuse `ProfileValidator.MAX_NAME = 40` and its current trimmed Kotlin `String.length` interpretation. Do not invent a grapheme limit, normalize away combining marks, strip Telex input, filter punctuation, or silently truncate a paste. A long name shows the existing `profile_error_name` copy and makes no write.
5. Set `completed = true` only on a successful repository return (`Saved` for named save; successful return for skip). Rejected validation retains the draft. Any other failure retains the screen and shows an inline error. Never silently convert a failed named save into skip; the user can explicitly choose the no-name action.
6. Retry invokes the same intended action. Keep buttons sized for their busy label. `CancellationException` is rethrown; it must not become completion or a generic error. Log operation stage only through the existing logger, never names or profile contents.
7. A restored welcome route whose database flag is already true completes without submitting the name again. `settings == null` is the existing presentation/unsupported-container compatibility path: startup opens Home; a deliberately mounted welcome still persists through `profiles` and does not treat absent settings as a write success.

Navigation integration in `AppNavGraph.kt`:

- Startup initializes through `ProfileRepository`, then reads `settings?.onboardingComplete(profile.id) ?: true`. False→`Onboarding`, true→`Home`; thrown read/init failure→`Error`. Completeness is not part of this decision. A single in-flight startup job prevents duplicate retry work.
- Render `StartupScreen` in `AsaV2Theme(darkTheme = isSystemInDarkTheme())`. Navigate only for `Home`/`Onboarding`, never for `Loading`/`Error`. Do not set the existing `routed` guard when displaying an error.
- The `Onboarding` destination owns `WelcomeViewModel` with **that back-stack entry** as owner and `entry.savedStateHandle`. Render welcome in the same scoped theme. Observe `state.completed` in a `LaunchedEffect`; navigate Home with `popUpTo(Onboarding) { inclusive = true }` and `launchSingleTop = true`. Startup is likewise popped inclusively. Completion is state, so a temporarily absent collector cannot lose it.
- Preserve existing tab routes, padding/insets, tab state, and labels. Delete `gateProfile` and its completeness redirect, including the extra initialization call inside that effect.
- Factor the existing profile-form destination body into a private `ProfileEditorDestination(container: AppContainer, savedState: SavedStateHandle, onFinished: () -> Unit, onBack: () -> Unit)` composable if needed for the two retained typed routes. Both use `ProfileFormViewModel(..., finishOnboarding = false, allowSkip = false)`. Settings and the current Home banner always navigate to `ProfileEditor`; `ProfileWizard` is compatibility only. No wizard steps remain reachable.
- Existing bubble/chat requests arriving during startup/error/welcome must remain pending: wait until a Home entry exists, then apply the current routing behavior once and clear the request. Do not allow an early bubble `Alarms` request to obscure welcome or an error. Do not add new route mappings from later WPs.
- `AlarmRingingActivity` stays independent and retains its lock-screen/Direct Boot behavior. It must display/dismiss an existing ring even with an incomplete profile or uncompleted welcome; a future data error in the main app must not become a profile gate on this activity.

Back/focus rules:

- Initial welcome has no text focus request and no keyboard request. “Đặt tên trước” reveals the field; only this explicit event requests focus/keyboard. Restoring expanded state does not itself request the keyboard.
- Back first follows Android's IME dismissal. With IME closed and the name area open, collapse it without losing the draft. From collapsed welcome, system Back closes the activity without marking onboarding complete. No implicit save on Back.
- “Vào không đặt tên” is always available in expanded/error states when not busy. IME Done invokes the same guarded continuation as the main CTA.

### 4.1. Retained optional editor

Preserve the current `ProfileFormViewModel` constructor, draft/revision/error/name-intent members, and callbacks. Add read-only `saving: StateFlow<Boolean>` and `saveFailed: StateFlow<Boolean>`; replace the existing private busy boolean with an internal guard or use the flow value consistently. Add trailing parameters to `ProfileForm` after all current parameters:

```kotlin
// Additions to the existing ProfileForm signature:
saving: Boolean = false,
saveFailed: Boolean = false,

// Addition to ProfileNameField, ProfileAgeField,
// ProfileOccupationField, and ProfileScheduleField:
enabled: Boolean = true,
```

Remove `ProfileFormViewModel`'s three mandatory demographic prechecks. After loading the baseline, build `settingsFormPatch(current, draft, confirmFallbackName)`, with a blank display-name input using `NameEdit.Omit` to retain the existing name/fallback rather than submitting a blank confirmed name. Keep the explicit fallback-confirmation affordance. Save with `saveProfilePatch(..., finishOnboarding = false)`. Unchanged fallback text must not become `nameProvided = true` merely because another field changes.

Empty age/occupation/schedule and null gender remain permitted. Nonblank invalid age (outside 13–120 or not an integer), occupation >80, and work-schedule text >120 retain existing domain rejection. Empty optional fields explicitly clear those fields using the existing patch semantics. Gender rows can deselect on a second tap; use `selectableGroup` and `selectable` with `Role.RadioButton`, `selected`, the existing visible `✓`, and a minimum 48dp height. Give the existing fallback-name toggle a checkbox role/state plus visible `✓`. Do not communicate either selection only by color.

Pass busy/error state into the form; preserve draft on failure, render `onboarding_save_error` inline with error semantics/live region, re-enable for retry, and pop only after a confirmed save. Back from the optional editor returns to its caller without completing onboarding or forcing more answers. Full settings/profile layout/copy/consent redesign remains WP6.

## 5. Existing-data and startup migration

### 5.1. Room 12→13 contract

Use `object Migration12To13 : Migration(12, 13)` with `override fun migrate(connection: SQLiteConnection)`. No new columns or entities. Run these statements within Room's migration transaction:

```sql
-- Only repairs a missing settings row for an already-existing profile.
-- Existing settings rows and their deliberate preferences win.
INSERT OR IGNORE INTO app_settings
    (userId, onboardingComplete, soundEnabled, themeChoice)
SELECT id, 1, 1, 'SYSTEM' FROM user_profiles;

UPDATE app_settings SET onboardingComplete = 1
WHERE onboardingComplete = 0;
```

This reinterprets `onboardingComplete` as “first-run welcome no longer required”; it does not claim demographics were supplied. Preserve `profileIncomplete`, `nameProvided`, profile text/nulls, `installId`, consent, TTS, nudge and overlay choices, theme, sound, timestamps, IDs and all product rows. Missing settings are repaired using existing defaults without opting into permissions/features. A genuinely empty legacy database has no profiles, so these statements create no settings; ordinary seeding then creates an incomplete welcome as usual.

Room must run the migration before normal seeding. New v13 installations do not run this migration and retain `SeedData`'s `onboardingComplete = false`. An unfinished **new v13** welcome remains unfinished on later launches; do not run this UPDATE from startup on every launch. All old migration steps remain registered, no destructive fallback or manual `user_version` mutation in application code.

| Installation/state | Destination | Permitted writes |
| --- | --- | --- |
| Fresh v13, new or returning before welcome completion | Welcome | Normal existing seed once; no completion until user acts. |
| Fresh v13, complete flag true, any incomplete profile | Home | Normal initialization only; no demographic writes. |
| Any populated v12 file, complete flag false or true | Home | Migration updates welcome flag only, plus repair of an absent settings row if necessary. |
| v12 with fallback “Bạn”, `nameProvided = false` | Home | Keep name and `nameProvided = false`. |
| Older supported schema | Home after the existing chain plus 12→13, when it contains a profile | Existing historical migrations retain their own contracts; test final state separately. |
| Local init/read failure | Startup error | No navigation success, no reset, explicit retry only. |
| Separate activity opening an existing ringing session | Ringing surface | Existing alarm command path; no welcome/profile completion. |

The new version is necessary even with unchanged table structure: it records a once-only treatment of legacy users that cannot be inferred reliably from the two existing flags. Compare exported v12/v13 structure and foreign keys; only the version metadata should differ structurally.

### 5.2. Data fixture requirements

Build a real file from exported `12.json`, not by seeding a current-v13 file and toggling a flag. Cover completed, incomplete, skipped/fallback and absent-settings variants. Seed representative rows in every table with caller-supplied IDs/times: original gift, reward and purchase ledger rows, claimed quests, food quantity/consumption receipt, outfit/headwear/eyewear, decoration slots, enabled/disabled alarms and session/miss/reward-claim rows, chat, nudge state, weekly schedules, an out-of-range legacy schedule, and a dated legacy schedule. Keep all foreign keys valid.

Before opening the production builder, snapshot ordered rows/column values. After migrate, initialize, close/reopen, and repeat initialization, assert exact equality of all product rows and settings except the permitted welcome flag. Assert `SUM(amountSigned)` and the gift row's ID, timestamp, amount and `gift:<userId>:new-user-v1` key are unchanged. Do not accept equal balances alone as proof of preserved history. Use current catalog IDs so seeding does not introduce unrelated catalog repair into this fixture.

Test forced migration/completion write failure using the existing SQLite trigger pattern. In a test fixture only, install a `BEFORE UPDATE OF onboardingComplete ON app_settings` trigger with `SELECT RAISE(ABORT, 'wp2 test failure')`; for named completion this fails after the profile update, proving both writes roll back together. For migration it proves the old version and rows survive a failed upgrade. Inspect rollback on raw reopen, drop the test trigger and retry once. A failed write must leave the relevant completion flag/profile/gift unchanged. Test triggers never ship in the generated schema or production migration.

## 6. Visual specification, tokens, and Vietnamese copy

### 6.1. Theme and shared component APIs reused as-is

Existing APIs from `S/app/theme/AsaTheme.kt` and `S/app/components/`:

```kotlin
@Composable
fun AsaV2Theme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    useSystemFont: Boolean = false,
    content: @Composable () -> Unit,
)

@Composable
fun AsaPrimaryButton(
    label: String, onClick: () -> Unit, modifier: Modifier = Modifier,
    enabled: Boolean = true, loading: Boolean = false,
    loadingLabel: String = stringResource(Res.string.ds_saving),
)

@Composable
fun AsaTextButton(
    label: String, onClick: () -> Unit, modifier: Modifier = Modifier,
    enabled: Boolean = true,
)

@Composable
fun AsaStatusMessage(
    text: String, tone: AsaMessageTone, modifier: Modifier = Modifier,
    announce: Boolean = false,
)

@Composable
fun AsaErrorState(
    message: String, onRetry: () -> Unit, modifier: Modifier = Modifier,
    retryLabel: String = stringResource(Res.string.retry),
)
```

`AsaDesign.colors: AsaSemanticColors` is a composable read-only accessor. Material colors/type/shapes come from `MaterialTheme`. No new theme, semantic-color type, shared primitive, or global token is required. `AsaErrorState` internally uses the existing outlined secondary button; keep its 48dp target.

### 6.2. Exact inherited color values

These are the existing WP1 values, not a new palette. Use opaque surfaces for all text; keep dark-mode selection at the destination boundary, and do not introduce dynamic color. Values without an explicit alpha are opaque.

| Token/access | Light | Dark |
| --- | --- | --- |
| `colorScheme.background` | `#FAF8FC` | `#17131D` |
| `onBackground`, `onSurface` | `#292332` | `#F5EFF8` |
| `surface` | `#FFFFFF` | `#211B29` |
| `AsaDesign.colors.surfaceRaised` / `surfaceVariant` | `#F0EBF6` | `#2C2535` |
| `onSurfaceVariant` | `#655C70` | `#C4B9CE` |
| `outline` | `#887B96` | `#988BA5` |
| `AsaDesign.colors.divider` / `outlineVariant` | `#DED7E6` | `#483F52` |
| `primary` | `#6F5AA8` | `#D4C4FF` |
| `onPrimary` | `#FFFFFF` | `#351F63` |
| `primaryContainer` | `#E6DEFF` | `#493769` |
| `onPrimaryContainer` | `#241448` | `#EDE4FF` |
| `secondary` | `#9A4565` | `#F2B7CE` |
| `onSecondary` | `#FFFFFF` | `#52243A` |
| `secondaryContainer` | `#F8E2EC` | `#512F40` |
| `onSecondaryContainer` | `#54233A` | `#FFDCE9` |
| error `foreground` / `error` | `#AA3346` | `#FFB2BD` |
| error `onForeground` / `onError` | `#FFFFFF` | `#601422` |
| error `container` / `errorContainer` | `#FCE4E8` | `#4B2330` |
| error `onContainer` / `onErrorContainer` | `#631D2A` | `#FFD9DE` |
| success `foreground / onForeground` | `#256C51 / #FFFFFF` | `#9CDBB8 / #123828` |
| success `container / onContainer` | `#E2F2E9 / #256C51` | `#193D2D / #9CDBB8` |
| warning `foreground / onForeground` | `#805200 / #FFFFFF` | `#F0CC83 / #3D2C0B` |
| warning `container / onContainer` | `#FFF0CF / #805200` | `#43331A / #F0CC83` |
| info `foreground / onForeground` | `#285C90 / #FFFFFF` | `#ACCDF5 / #10324F` |
| info `container / onContainer` | `#E4EFFB / #285C90` | `#23374D / #ACCDF5` |
| `AsaDesign.colors.scrim` | `#52000000` (black 32%, ARGB rounded) | `#7A000000` (black 48%, ARGB rounded) |

Startup/welcome do not introduce a dialog/scrim or success/warning surface just to use these tokens. Error states use error, not pink. `divider` is decorative; the text field's recognizable border is `outline`.

### 6.3. Typography and dimensions

Same values in light and dark. Be Vietnam Pro, normal style, `letterSpacing = 0.sp`, `FontSynthesis.None`; inherited system font scale remains intact.

| Role | Size / line height | Weight | WP2 usage |
| --- | --- | --- | --- |
| `displayLarge` | 56 / 64sp | 500 | Existing clock role; not used on welcome. |
| `headlineLarge`, `headlineMedium`, `displayMedium`, `displaySmall` | 26 / 34sp | 600 | Main welcome heading via `headlineMedium`. |
| `headlineSmall`, `titleLarge` | 20 / 28sp | 600 | Optional-name heading / error heading. |
| `titleMedium` | 18 / 26sp | 600 | Existing card-title role. |
| `titleSmall` | 16 / 24sp | 500 | AsaLife brand label. |
| `bodyLarge` | 16 / 24sp | 400 | Introduction and name input. |
| `bodyMedium` | 14 / 21sp | 400 | Three value lines and supporting copy. |
| `labelLarge` | 15 / 22sp | 600 | Buttons and field label. |
| `bodySmall`, `labelMedium`, `labelSmall` | 12 / 18sp | 500 | Short caption only; no essential instructions at this size. |

Existing public dimension/shape API:

| API | Values in both themes |
| --- | --- |
| `AsaSpacing.xxs/xs/sm/md/lg/xl: Dp` | 4 / 8 / 12 / 16 / 24 / 32dp |
| `AsaSizes.minTouchTarget`, `controlMinHeight: Dp` | 48dp |
| `AsaSizes.primaryMinHeight: Dp` | 56dp |
| `AsaSizes.icon`, `chipCheck: Dp` | 24 / 18dp |
| `AsaSizes.border`, `selectedBorder`, `focusBorder: Dp` | 1 / 2 / 2dp |
| `AsaSizes.buttonPadding: PaddingValues` | Horizontal 20dp, vertical 12dp |
| `AsaSizes.chipPadding: PaddingValues` | Horizontal 12dp, vertical 8dp; inherited, no welcome chip. |
| `AsaShapes.button/field/card: RoundedCornerShape` | 16 / 14 / 20dp |
| `AsaShapes.sheet: RoundedCornerShape` | Top 28dp, bottom 0dp; unused here. |
| `AsaShapes.chip: RoundedCornerShape` | 50% radius; unused here. |
| `AsaElevation.card/raised/floating/sheet: Dp` | 0 / 1 / 3 / 8dp; welcome surfaces use 0dp tonal/shadow elevation. |

Only new layout tokens, internal to `WelcomeScreen.kt` (not exported as design-system tokens):

```kotlin
internal object WelcomeLayout {
    val illustrationSize: Dp = 160.dp
    val compactIllustrationSize: Dp = 96.dp
    val maxContentWidth: Dp = 480.dp
    val fieldMinHeight: Dp = 56.dp
}
```

Use compact art when font scale is at least 1.6 or IME is visible. These values are identical in both themes. Do not fix the height of text, buttons, content cards, or the total screen. Existing motion constants remain 100/140/180/220/260/800ms for press/chip/snackbar/page/sheet/celebration, with `(0.2, 0, 0, 1)` easing; WP2 adds no content transition or celebration. Material interaction feedback stays in the reused controls.

### 6.4. Layout, field state, and semantics

- One full-screen background, one vertical scroll owner. Apply `safeDrawing` and `imePadding` once at the welcome boundary; the outer NavHost/scaffold must not add a second copy. Center a column up to 480dp wide with 16dp side margins and 16dp top/bottom padding.
- Order: brand; Asa in a subtle pink `secondaryContainer` area with 20dp corners; introduction heading; three value lines; optional name area; inline error if present; primary CTA; secondary text action. Use 24dp between groups and 8/12dp within them. Keep text off the illustration itself.
- Render existing `AsaCharacter(expression = AsaExpression.HAPPY, contentDescription = "", decorative = true, motionAllowed = false)` using the default outfit and still pose. No click target, GL, frame ticker, reward animation, sound, or network load. Asset-loading failure must not prevent reading or continuing.
- All primary/secondary actions fill content width and wrap their labels. Primary minimum height 56dp, text actions minimum 48×48dp. No `maxLines = 1`, ellipsis, fixed CTA height, shrinking fonts, or offscreen pinned footer. At 200%, a user may scroll to actions; they must remain fully readable and clickable.
- Name field: Material3 `OutlinedTextField`, `AsaShapes.field`, minimum 56dp, `bodyLarge`, labeled, `singleLine = true` (horizontal text editing is acceptable), `ImeAction.Done`. No whole-screen focus request. Normal container `surface`; input `onSurface`; supporting/placeholder `onSurfaceVariant`; unfocused border `outline` 1dp; focused label/border/cursor `primary`, border 2dp; error label/border/cursor `error`. Use `error.onContainer` on `error.container` for the separate status message. No alpha-dimmed error text.
- Give introduction/name headings heading semantics, input its standard label/error semantics, and dynamic save error a polite live region once per error event. Busy state exposes “Đang lưu…” alongside the stable action label through the existing button implementation.
- Focus/read order follows layout; decorative art/glyphs are absent from the accessibility tree. Expanded-name state is indicated by the visible field/action label and an accessible state description, not only a color change.
- Tags: `welcome_root`, `welcome_top`, `welcome_bottom`, `welcome_name`, `welcome_expand_name`, `welcome_collapse_name`, `welcome_continue`, `welcome_without_name`, `welcome_name_error`, `welcome_save_error`, `startup_root`, `startup_loading`, `startup_error`, `startup_retry`. Keep existing optional-form tags (`profile_name`, `gender_<ENUM>`, `onboarding_save`, etc.).

### 6.5. Strings

Add these keys to the shared `values/strings.xml`; no UI text hardcoded in Kotlin:

| New key | Vietnamese text |
| --- | --- |
| `welcome_brand` | AsaLife |
| `welcome_intro` | Mình là Asa. Cùng làm ngày hôm nay nhẹ hơn nhé. |
| `welcome_value_time` | Nhìn lịch và báo thức. |
| `welcome_value_task` | Hoàn thành một việc nhỏ. |
| `welcome_value_space` | Có một góc riêng cùng Asa. |
| `welcome_continue` | Vào cùng Asa |
| `welcome_name_first` | Đặt tên trước |
| `welcome_name_heading` | Bạn muốn Asa gọi là gì? |
| `welcome_name_label` | Tên Asa gọi bạn · Không bắt buộc |
| `welcome_name_hint` | Có thể đặt sau hoặc sửa trong Cài đặt. |
| `welcome_name_placeholder` | Tên của bạn |
| `welcome_name_later` | Để tên sau |
| `welcome_without_name` | Vào không đặt tên |
| `welcome_name_expanded` | Đang mở phần đặt tên |
| `welcome_name_collapsed` | Chưa mở phần đặt tên |
| `welcome_save_error` | Chưa lưu được. Tên bạn nhập vẫn được giữ. Thử lại nhé. |
| `welcome_without_name_error` | Chưa lưu được bước bắt đầu. Bạn thử lại nhé. |
| `startup_loading` | Đang mở AsaLife… |
| `startup_read_error` | Chưa đọc được dữ liệu trên máy. Bạn thử lại nhé. |
| `startup_retry` | Thử mở lại |

Reuse `ds_saving`, `profile_error_name`, and `onboarding_save_error`. `WelcomeUiState.saveFailure = Named` selects `welcome_save_error`; `Unnamed` selects `welcome_without_name_error`. Clear it on editing or a new attempt. Keep the attempted mode associated with the suspended operation so an explicit no-name failure cannot be mislabeled as a named failure. This failure state is transient, never persisted as success.

Change only these existing keys: `onboarding_body` → “Thông tin thêm không bắt buộc. Bạn có thể sửa bất kỳ lúc nào.” and `profile_settings_complete` → “Thông tin thêm · Không bắt buộc”. Both now describe the optional editor. Keep `profile_settings_edit` and the existing Home/banner copy for their owning WPs. Remove obsolete wizard-only string keys only after confirming their callers are gone; keeping harmless historical keys is not a reason to rewrite unrelated copy. Do not promise a second 50-xu gift or put technical migration/renderer text in welcome.

## 7. Fonts, artwork, licensing, and size

**Already bundled by WP1; WP2 downloads/adds no fonts.** Reuse these exact bytes. Provenance and checksums are in [SOURCE.md](../../third_party/fonts/be-vietnam-pro/SOURCE.md); planning-time local byte/hash inspection matches it.

Pinned source base URL:

```text
https://raw.githubusercontent.com/google/fonts/c13390277dfb1fcc7415d84ef7ef9cfc1e52f8c1/ofl/bevietnampro/
```

| Weight | Upstream file appended to base URL | Existing runtime file | Bytes | SHA-256 |
| --- | --- | --- | ---: | --- |
| 400 | `BeVietnamPro-Regular.ttf` | `R/font/be_vietnam_pro_regular.ttf` | 132,948 | `cd1ef6e9d7db28ad5cdb88a65ccbe693870e60d340b791f349d248342b4fe4c3` |
| 500 | `BeVietnamPro-Medium.ttf` | `R/font/be_vietnam_pro_medium.ttf` | 135,980 | `b60832bfa0fcd015158112c64d7e3fdad3b0c6287d1823f85a3103636e845268` |
| 600 | `BeVietnamPro-SemiBold.ttf` | `R/font/be_vietnam_pro_semibold.ttf` | 136,736 | `bd8e27eb02720b9d91e59e4f10a90878643219f25ce6a8d9a4f06a8a88d3bb71` |
| License | `OFL.txt` | `R/files/licenses/be_vietnam_pro/OFL.txt` | 4,397 | `6b7f8f73609a25ea78c891e34cf37b06f8a676b7ea986e941e43b009110f2a85` |

The source-side license remains `third_party/fonts/be-vietnam-pro/OFL.txt`, byte-identical to the packaged copy. Preserve the copyright notice and existing attribution in `docs/THIRD_PARTY_NOTICES.md`. [Pinned Google Fonts metadata](https://raw.githubusercontent.com/google/fonts/c13390277dfb1fcc7415d84ef7ef9cfc1e52f8c1/ofl/bevietnampro/METADATA.pb) identifies the family, three normal weights and OFL license.

If restoring a missing asset in a future clean checkout, fetch those four exact HTTPS URLs manually with HTTP failure checking, verify the listed hashes, rename the three resource filenames only, and copy the original OFL to both locations. Never download moving `main` from Gradle, use CSS subsets, subset/convert the font, or add another family/weight/italic. Generated `Res` accessors are build outputs. Existing `rememberBeVietnamProFontFamily()` loads the three Compose resources as documented by [Compose Multiplatform](https://kotlinlang.org/docs/multiplatform/compose-multiplatform-resources-usage.html#fonts).

`AsaV2Theme(useSystemFont = true)` is the explicit system-family path with identical size/line-height metrics; Android's missing-glyph fallback remains available. It is not an automatic catch-all for missing/corrupt packaged files, and no user-facing font setting is added. Do not claim tabular digits: the pinned family has no `tnum` feature; WP2 introduces no clock layout.

Existing payload: fonts 405,664 bytes (396.16KiB), plus one packaged OFL = 410,061 bytes (400.45KiB) before compression. **Incremental WP2 font/art payload: 0 bytes.** Do not report the WP1 payload as a fresh WP2 increase or promise a measured compressed APK delta. At implementation compare debug/unsigned-release APK sizes and entries before/after; font bytes/license must be unchanged, without duplicates under Android `res/font`. Kotlin/resources/schema metadata can cause a small unrelated APK delta; record the measured values. Existing APK-content checks must pass unchanged.

Welcome uses the existing default character sprite selected by `AsaCharacter` (`chibi_default_wave_6f_384.webp` for the current HAPPY mapping), with motion disabled. Check the current registry mapping when implementing; do not introduce an independent asset mapping. Art notices/sync whitelist remain unchanged.

## 8. Screen migration and golden boundary

1. Establish a clean baseline verification **without recording** before implementation. Inventory current PNG hashes and JUnit cases; keep that inventory as review evidence outside tracked source.
2. Land the data/startup behavior and matching contract tests together; the app remains usable between small commits. Delete the global gate in the same commit that switches startup decisions.
3. Add welcome and scope `AsaV2Theme` to startup/welcome destination content. All other screens and their render fixtures stay on `AsaTheme`; do not alter `LegacyTheme.kt` to make differences disappear.
4. Route both profile entry paths to the retained optional form and cover missing fields without forcing fake demographic data into test fixtures.
5. Replace obsolete first-run golden tests/images with the named WP2 fixtures. Review these changed surfaces before recording. A fresh user who continues without a name will have an incomplete profile, which must remain navigable across Home, current tabs, alarms, settings, and after recreation.
6. Run default screenshot verification and the full three-zone verifier. Compare the complete tracked PNG diff against §10; unexpected changes to Home, inventory, settings, schedule, alarm, overlay, or WP1 samples are a regression to investigate, not permission to accept a global re-record.

The sole existing screenshot family expected to be retired/re-recorded is `s9_onboarding_*` (the exact twelve files below). They depict removed four-step first-run UI. New welcome snapshots get `wp2_` names rather than misleading gender/age filenames. No existing PNG is expected to be overwritten in place. The retained optional editor gains its own snapshots; the old wizard is not maintained as an alternate golden-only implementation.

## 9. Behavior tests and count contracts

Use existing `kotlin.test`/coroutine tests in common code, Robolectric SDK 36 and Compose UI tests in `androidApp`, and bundled SQLite real-file tests in `androidHostTest`. New test methods below are literal names for `scripts/required-tests.txt`; do not pad counts with duplicate parametrizations of trivial getters.

### 9.1. Shared tests

`T/feature/onboarding/WelcomeViewModelTest.kt` — 18 methods:

| Name | Required assertion |
| --- | --- |
| `continueWithoutName_marksWelcomeCompleteWithoutConfirmingName` | Skip is called, no named patch or demographic mutation. |
| `expandedBlankName_continuesWithoutProvidingAName` | Empty and whitespace input are valid omission; no blank confirmed name. |
| `namedContinue_trimsAndKeepsAllOtherFields` | Exact named patch, `finishOnboarding = true`, remaining edits Keep. |
| `explicitBan_isAProvidedName` | Typed “Bạn” uses Confirm; fallback display alone does not. |
| `tooLongName_showsValidationWithoutWriting` | Forty accepted / forty-one rejected under existing trimmed-length contract. |
| `vietnameseCombiningAndMixedNames_arePreserved` | NFC, decomposed Vietnamese and mixed Việt–English preserve entered text and repository-boundary trim. |
| `collapsedNameDraft_isNotSubmitted` | Hidden retained draft does not override choosing to enter unnamed. |
| `newViewModel_restoresRawNameAndExpandedState` | New SavedStateHandle/VM, raw Unicode draft retained; no old VM reused. |
| `recreatedInFlightSave_isRetryableWithoutFakeCompletion` | Busy is not restored as stuck state; persisted false stays false. |
| `rapidContinue_callsRepositoryOnce` | Hold a write suspended, press both actions repeatedly, exactly one operation. |
| `namedSaveFailure_keepsDraftAndDoesNotAutoSkip` | Inline error, unchanged draft, no completion and no fallback write. |
| `unnamedSaveFailure_doesNotComplete` | Failed skip keeps the welcome active. |
| `retryNamedSave_reusesTheSameNameIntent` | Explicit retry persists that name; completes only on Saved. |
| `failedName_canExplicitlyContinueWithoutName` | Separate user action successfully calls skip without confirming failed draft. |
| `rejectedPatch_exposesValidationAndStays` | Repository Rejected never emits completion. |
| `cancellation_doesNotBecomeSuccessOrGenericFailure` | Cancel suspended load/save; no success/error event masquerading as cancellation. |
| `committedWelcome_restoresCompletionWithoutAnotherWrite` | Persisted completion true on a restored welcome reconciles without resaving. |
| `initializationFailure_retriesAndPreservesRestoredDraft` | Load failure → explicit retry → usable state; no dropped draft. |

`T/feature/onboarding/StartupGateTest.kt` — replace the old two methods with these eight:

```text
uncompletedWelcome_opensOnboardingRegardlessOfProfileCompleteness
completedWelcome_fallbackNameOpensHome
completedWelcome_missingDemographicsOpensHome
completedWelcome_completeProfileOpensHome
initializationFailure_showsErrorAndRetryRecovers
settingsReadFailure_doesNotNavigateAndRetryRecovers
cancellation_isPropagatedAndRapidRetryStartsOneLoad
absentSettings_keepsPresentationContainersCompatible
```

Exercise both boolean flag values with complete/incomplete profiles. Settings exceptions are distinct from an absent settings dependency. The retry test holds the repository suspended so it can detect concurrent work.

`T/feature/onboarding/ProfileFormViewModelTest.kt` — eight methods:

```text
missingDemographics_canSaveAnOptionalProfile
changingAnotherField_doesNotConfirmFallbackName
explicitFallbackAffordance_andTypedNamePreserveIntent
invalidSuppliedAge_isRejectedButEmptyAgeIsAllowed
clearingOptionalFields_usesExplicitClearEdits
saveFailure_keepsDraftAndAllowsRetry
rapidSave_andCancellation_doNotEmitFalseCompletion
newViewModel_restoresDraftBeforeAndAfterBaselineLoad
```

`H/data/local/Migration12To13Test.kt` — six methods:

```text
migrationHelper_validates13AndOnlyGrandfathersWelcomeFlag
room12IncompleteAndSkippedProfiles_openHomeWithoutDemographicWrites
allProductRowsAndDeliberatePreferences_surviveUpgradeAndReopen
missingLegacySettings_areRepairedWithoutOptingIntoFeatures
fresh13AndEmptyLegacyDatabase_keepWelcomeUncompleted
failedMigration_rollsBackAndRetryPreservesOriginalRows
```

Use both `MigrationTestHelper.runMigrationsAndValidate(13, ...)` and production `createAndroidDatabase` reopen paths. Assert foreign keys, all rows in §5.2, flags and no extra gift.

`H/data/repository/WelcomePersistenceTest.kt` — six methods:

```text
unnamedCompletionAndReopen_keepFallbackUnprovidedAndOneGift
namedCompletionAndReopen_saveOnlyConfirmedNameAndWelcomeFlag
repeatAndConcurrentCompletion_doNotChangeLedgerOrOtherProductRows
failedNamedWrite_rollsBackProfileAndCompletionFlag
failedSkipWrite_doesNotClaimCompletion
optionalProfilePatch_retainsPrivacyAndValidatesOnlySuppliedFields
```

`T/app/theme/AsaColorContrastTest.kt` — add:

```text
welcomeInputAndErrorStates_lightAndDark_meetContrastRequirements
```

Check exact pairs actually rendered: input/body `onSurface` on `surface` and `background`, placeholder/support `onSurfaceVariant` on those surfaces, floating focused label `primary` on `surface`, error field label `error` on `surface`/`background`, and inline `error.onContainer` on `error.container`: **≥4.5:1**. Field outline/focus/error boundaries against adjacent surface/background and the error glyph: **≥3:1**. Reuse compositing helpers if a tested state has alpha; do not judge anti-aliased screenshot edge pixels as the WCAG foreground color. Keep existing brand/semantic/ripple/typography/font tests unchanged. Disabled controls are not counted as active controls passing contrast.

### 9.2. App UI and navigation tests

`J/WelcomeUiTest.kt` — 16 methods:

```text
firstWelcome_hasApprovedCopyAndNoFocusedInput
enterWithoutName_reachesHomeWithOneGift
explicitName_reachesHomeWithoutOtherAnswers
explicitBan_isStoredAsProvided
nameAction_revealsInputAndRequestsFocusOnlyAfterTap
imeDone_submitsVietnameseNameOnce
backFromExpandedName_keepsDraftThenBackCanExit
activityRecreation_restoresExpandedNameAndText
saveFailure_keepsTextAndOffersExplicitNoNameAction
busyState_blocksDuplicateSubmitAndEdits
largeFont360_keepsBothActionsReachableAndUntruncated
largeFont411_keepsBothActionsReachableAndUntruncated
touchTargets_are48DpAndDoNotOverlap
headingsErrorAndExpandedState_haveAccessibleSemantics
reducedMotionAndSystemFont_keepWelcomeUsable
firstRun_requestsNoPermissionsAndMakesNoNetworkCalls
```

Use recording fakes for chat/schedule gateways, notification/overlay/exact permission launchers, speech, and schedulers: assert zero invocations while opening/completing welcome. Keep existing manifest tests proving no Accessibility Service/`USE_EXACT_ALARM`. This test must observe behavior, not merely search source text.

`J/OnboardingNavigationTest.kt` — six methods:

```text
freshInstall_backFromCollapsedWelcome_exitsWithoutCompleting
completedIncompleteProfile_visitsTabsAndSettingsWithoutRedirect
room12User_withUnfinishedOldWizard_opensHomeDirectly
welcomeCompletionAndRecreation_doNotDuplicateHomeOrRestoreWelcome
profileWizardCompatibilityRoute_opensOptionalEditorAndReturns
pendingBubbleAndChatEntry_waitForHomeAndConsumeOnce
```

Retain existing navigation idempotency, saved-tab-state, bounds/insets and Back tests unchanged. Test both early and already-open-app requests in the last case; current route labels/mappings remain unchanged.

`J/StartupUiTest.kt` — three methods:

```text
loading_doesNotFlashWelcomeOrHome
readError_exposesRetryAndDoesNotNavigate
repeatedRetry_recoversWithOneDestinationAndNoExtraGift
```

`J/OptionalProfileUiTest.kt` — four methods:

```text
settingsFromIncompleteProfile_opensOptionalFormAndBackReturns
saveWithMissingDemographics_keepsUnprovidedFallback
selectedGenderAndFallbackIntent_haveChecksSemanticsAnd48DpTargets
invalidSuppliedAgeAndStorageFailure_keepDraftForRetry
```

The selected-state case asserts role plus selected/toggle state and a visible check independently of fill color. The size assertion inspects each clickable semantic/layout node in dp, not a smaller child glyph or expanded invisible hit slop. Test 100%, 130%, 160%, and 200% via loops inside the meaningful layout cases; new goldens focus on 100%/200%.

`J/alarm/AlarmOnboardingPriorityTest.kt` — one method:

```text
ringingActivity_withIncompleteProfileAndUncompletedWelcome_canDismiss
```

Seed an existing ringing session through the current alarm fixture/service path, launch `AlarmRingingActivity`, assert ringing clock/dismiss action and absence of welcome, dismiss through the normal command, and assert the session finishes once. Also retain existing Direct Boot, locked-label privacy, snooze, timeout and reward-idempotency tests. A screenshot of a fake ring alone does not prove this contract.

Bounds/text assertions: after `performScrollTo`, compare unclipped control bounds to the root viewport and to one another. Get `TextLayoutResult` for ordinary CTA/error `Text` nodes; assert no overflow height or ellipsized line and no line wider than the layout constraint. The existing busy button draws its label on Canvas, so validate that state through control bounds, stable width, busy semantics and its reviewed screenshot rather than expecting a `GetTextLayoutResult` action it does not expose. Check IME displacement is applied once and CTA can be scrolled above it. Semantics assertions cannot certify TalkBack spoken order; that remains a device gate.

### 9.3. Count floors and required-test manifest

Retired cohorts: 17 shared methods (9 wizard-state + 6 wizard-VM + 2 startup-gate) and 17 app methods (13 wizard-UI + 2 navigation + 2 golden). Replacement/addition cohorts: **47 shared** (18 welcome VM + 8 startup + 8 editor VM + 6 migration + 6 persistence + 1 contrast) and **39 app** (16 welcome UI + 6 navigation + 9 golden + 3 startup UI + 4 editor UI + 1 alarm). Net increase: **+30 shared / +22 app**; screenshot PNG count is not test-case count.

Against the observed 332/191 XML inventory this gives an expected minimum of **362 shared / 213 app per timezone**. Set verifier checks/error messages to those floors, or a higher measured count if additional meaningful tests are added. Never reduce the current 330/190 floors, the approved minimum 324/162, or any other unrelated required coverage. If the baseline changes before implementation, recompute upward from its actual non-skipped case inventory; do not silently delete cases to hit these numbers.

Update `scripts/required-tests.txt` in the same commits as each replacement. Every class/method listed in §9–§10 gets an explicit entry using the existing `shared|app fully.qualified.Class|method` format. Remove all entries for retired wizard classes, replace the old StartupGate/OnboardingNavigation pairs, and replace the retired golden pairs. Keep domain `ProfileCompletenessTest`, validator, name-patch and profile-store tests: their descriptive/data contracts remain valid even though completeness no longer gates entry.

### 9.4. Existing migration-test naming

In `Migration11To12Test`, the two methods using the production latest-version builder must become:

```text
v11ToCurrent_keepsProfileChatCoinsInventorySettingsAndNudges
v10ToCurrent_keepsTheFreeTextScheduleAndName
```

Update their two required-test pairs. Do not rename `offlineCrud_savesEditsAndDeletesOnDevice`. Other historical migration helpers that explicitly stop at versions 5/6/11 continue asserting those versions and historical flags. Only assertions opening the production latest database become 13; do not mechanically replace every `12` literal, age, timestamp, fixture schema source, or old spec assertion.

`Migration1To2Test`, `Migration2To3Test`, and `MigrationV3ToV4Test` each hand-assemble an `.addMigrations(...)` chain for failure injection. Append/import `Migration12To13` in each one while retaining its intentionally failing historical step. Otherwise Room reports a missing path to 13 before executing the failure being tested, invalidating the rollback evidence.

## 10. Roborazzi fixture and golden contract

### 10.1. Determinism and viewports

Create `Wp2WelcomeGoldenTest` with the existing JUnit4 Robolectric runner, `@GraphicsMode(NATIVE)`, SDK 36, and `RenderHostApplication`. Render real production composables with explicit state; no network, Room, GL, time-dependent content, random IDs, or real keyboard pixels. Follow the existing WP1 host pattern:

- Qualifiers `w360dp-h640dp-mdpi` and `w411dp-h891dp-mdpi`; set font scale with `RuntimeEnvironment.setFontScale(1f/2f)` before composition. At mdpi captures are exactly 360×640 or 411×891 pixels.
- Locale `vi-VN`, deterministic still sprite, animator scale zero; restore locale, font scale, qualifiers, animator scale and dispatched insets after each case.
- Fixture root `wp2_capture_root` occupies exactly the viewport; capture that node, not an unbounded column or a tall scroll-content bitmap. Recreate/key composition by fixture, size, theme and scale to reset scroll/focus.
- Welcome/startup use real `AsaV2Theme(darkTheme = ...)`. Optional-profile snapshots intentionally use existing `AsaTheme(darkTheme = ...)` and the real retained form. The fallback fixture sets `AsaV2Theme(useSystemFont = true)` explicitly.
- Default top capture is scroll position zero. Bottom capture uses `performScrollTo` on the action group; assert the CTA/error is wholly within visible bounds before capture. Top/bottom images may match at 100%; they remain separate anchors with distinct assertions.
- `name` fixture text: `Nguyễn Minh Anh`; `name_error`: `Nguyễn` repeated seven times (42 code units, over 40); `save_error`: same valid name and `saveFailure = WelcomeSaveFailure.Named`; `saving`: valid name, held transaction and busy label. Optional-profile fixture has fallback name unprovided, no age/occupation, one selected gender, and selected explicit fallback-confirmation affordance; its error variant adds a failed save without changing the draft. Anchor `profile_selected` on `gender_FEMALE` so the actual selected mark is visible; anchor `profile_error` on its error/save region.
- `name_ime` uses the same inset dispatch mechanism as `ChatSheetImeTest`, with a deterministic **240dp** visible IME inset applied to the host decor view and one consumed `imePadding`. It proves available-space/layout response, not keyboard rendering. Never draw a fake keyboard and describe it as device evidence. Verify actual Vietnamese IME behavior on device.

For welcome top/bottom captures, tags `welcome_top` and `welcome_bottom` anchor the production content. Fixtures must not inject a replacement layout or extra in-product instructions. Production code gets no test-only palette/font/inset API.

### 10.2. Exact new test names and files

All output paths use `G/` and this filename grammar:

```text
wp2_<specimen>_<width>x<height>_<light|dark>_fs<100|200>.png
```

The following table defines the entire expected set (52 PNGs); braces mean enumerate each literal value, not a wildcard permission to re-record unrelated files.

| Literal test method in `Wp2WelcomeGoldenTest` | Specimen(s) | Size | Font scale | Themes | PNGs |
| --- | --- | --- | --- | --- | ---: |
| `welcome_360_100_lightAndDark` | `welcome_top`, `welcome_bottom` | 360x640 | 100 | light, dark | 4 |
| `welcome_360_200_lightAndDark` | `welcome_top`, `welcome_bottom` | 360x640 | 200 | light, dark | 4 |
| `welcome_411_100_lightAndDark` | `welcome_top`, `welcome_bottom` | 411x891 | 100 | light, dark | 4 |
| `welcome_411_200_lightAndDark` | `welcome_top`, `welcome_bottom` | 411x891 | 200 | light, dark | 4 |
| `nameStates_360_200_lightAndDark` | `name`, `name_error`, `saving`, `save_error`, `name_ime` (bottom anchor) | 360x640 | 200 | light, dark | 10 |
| `nameStates_411_200_lightAndDark` | `name`, `name_error`, `saving`, `save_error` (bottom anchor) | 411x891 | 200 | light, dark | 8 |
| `startupStates_360And411_200_lightAndDark` | `loading`, `startup_error` | 360x640, 411x891 | 200 | light, dark | 8 |
| `optionalProfile_360And411_200_lightAndDark` | `profile_selected` (gender selection anchor), `profile_error` (bottom anchor) | 360x640, 411x891 | 200 | light, dark | 8 |
| `systemFallbackAndReducedMotion_360_200_lightAndDark` | `fallback` (welcome bottom anchor) | 360x640 | 200 | light, dark | 2 |

Examples: `wp2_welcome_top_360x640_light_fs100.png`, `wp2_save_error_411x891_dark_fs200.png`, `wp2_name_ime_360x640_light_fs200.png`. The fixtures cover no name, provided name, field validation, failed save, in-flight save, read failure, theme, fallback, selected semantics and large type; behavioral tests provide the rest of the state combinations.

### 10.3. Exact old golden disposition

Retire these twelve files alongside deletion of their old two test methods:

```text
androidApp/src/test/screenshots/s9_onboarding_name_light.png
androidApp/src/test/screenshots/s9_onboarding_name_dark.png
androidApp/src/test/screenshots/s9_onboarding_name_large_light.png
androidApp/src/test/screenshots/s9_onboarding_name_large_dark.png
androidApp/src/test/screenshots/s9_onboarding_gender_light.png
androidApp/src/test/screenshots/s9_onboarding_gender_dark.png
androidApp/src/test/screenshots/s9_onboarding_gender_large_light.png
androidApp/src/test/screenshots/s9_onboarding_gender_large_dark.png
androidApp/src/test/screenshots/s9_onboarding_age_light.png
androidApp/src/test/screenshots/s9_onboarding_age_dark.png
androidApp/src/test/screenshots/s9_onboarding_occupation_light.png
androidApp/src/test/screenshots/s9_onboarding_occupation_dark.png
```

Re-record their first-run coverage under the WP2 filenames above. There are no existing profile-form goldens to repaint. All other tracked goldens, including every `wp1_*`, `s9_schedule_*`, Home, inventory, settings, alarm and overlay fixture, must remain byte-identical. Route behavior changes in integration tests do not justify restyling their presentation fixtures.

### 10.4. Recording and verification procedure

Before recording, get review of new fixture renders and functional assertions; inspect the expected failures/diffs with the record flag absent. Then intentionally record using the exact README command:

```bash
./gradlew --no-daemon :androidApp:testDebugUnitTest -PtestTz=UTC -Proborazzi.test.record=true --rerun-tasks
```

This intentionally runs all app tests and may rewrite existing goldens. Inspect every changed PNG, compare changed paths/hashes with the old/new manifest above, and restore/investigate any unrelated changes rather than accepting them. New images must have the specified pixel dimensions; open both themes and both scroll anchors, checking Vietnamese accents, busy text, wrapping, error visibility, focus/selected marks, clipping, and CTA position above the simulated inset.

Follow with verification **without** record flags:

```bash
./gradlew --no-daemon :shared:testAndroidHostTest :androidApp:testDebugUnitTest -PtestTz=UTC --rerun-tasks
bash scripts/verify.sh
git diff --check
git diff --name-status
```

The verifier already performs asset-sync checks, packaging-check tests, build/server tests/lint, debug and release assembly/APK-content checks, then fresh host tests and parsed nonzero/non-skipped counts in **UTC, Asia/Saigon, America/Los_Angeles**. Preserve its reports under `build/verification/<zone-slug>/` (JUnit XML, HTML, Roborazzi) and build evidence. CI/verify must never receive record flags. A record pass is not the acceptance gate; default verification and visual approval are both required.

## 11. Acceptance criteria mapped to approved WP2

All checkboxes are implementation/review gates, not claims this planning run has passed them.

| §7.6 criterion | Required evidence / acceptance |
| --- | --- |
| [ ] Home without name/gender/age/occupation | `enterWithoutName...`, optional-profile tests, real fresh install; no fake demographic values inserted. |
| [ ] No automatic keyboard on welcome | Initial unfocused-input assertion plus device cold launch; focus only after “Đặt tên trước”. |
| [ ] No system permissions | Recording adapters see zero requests; device first-run prompts absent. |
| [ ] No network | Recording gateways see zero calls; airplane-mode first run completes. |
| [ ] No false `nameProvided` | Omission/explicit “Bạn” VM + real-file tests; inspect persisted row after reopen. |
| [ ] No second gift | Row-level gift/ledger assertions after named/unnamed completion, retry, recreation, upgrade and concurrency. |
| [ ] Process recreation retains name | Fresh VM/SavedStateHandle test, activity recreation UI test, system process-restoration device check. |
| [ ] Existing profiles preserved | Real Room12→13 ordered row snapshots and reopen; no re-normalization/fake demographics. |
| [ ] Existing users avoid four forced steps | Legacy complete/incomplete/false-flag fixtures reach Home; compatibility profile route is optional form. |
| [ ] Alarm session not gated | `AlarmOnboardingPriorityTest` plus retained Direct Boot/privacy/command tests and device ring entry. |
| [ ] Save error never claims completion | Injected named/skip failures and rollback tests; no navigation on failed commit. |
| [ ] Old startup-gate tests replaced | Named manifest diff, no obsolete mandatory-step assertions or contradictory method names. |
| [ ] Roborazzi: unnamed/named/error/light/dark/large | Nine tests / 52 captures in §10, inspected and approved at 360dp and 411dp. |
| [ ] `bash scripts/verify.sh` green | Full preserved output/XML for all three zones at raised floors, zero failures/errors/skips. |

Inherited §3/WP1 usability requirements for the changed surfaces: preserve purple/pink identity, correct Vietnamese at 400/500/600, no primary CTA truncation at 200%, ≥48×48dp targets without overlap, selected state with visible marks and semantics, defined semantic color pairs/contrast tests, and no added UI/animation dependency. Existing WP1 tests remain required; WP2 field/form tests prove adoption does not undo them.

### Reviewer GO / NO-GO checklist

- [ ] Diff follows the file/surface boundary; no global theme switch, later-WP redesign, product/economy change, destructive migration, secret, new UI dependency, Accessibility Service or `USE_EXACT_ALARM`.
- [ ] Both completeness gates are gone; `profileIncomplete` remains descriptive. Error paths do not default into welcome/Home. Pending non-ring entry events survive until Home is ready and consume once.
- [ ] Fresh v13 and populated v12 upgrade both reach the correct destination; unfinished new-v13 welcome is not silently grandfathered on its next launch. Data migration runs once, transactionally, with all historical steps intact.
- [ ] Persisted row comparisons include ledger keys/timestamps, inventory/equipment, alarms/sessions and legacy schedules, consent and deliberate settings. No second gift or forced profile changes.
- [ ] Optional form saves incomplete profiles, rejects supplied invalid values, keeps draft on failure, exposes selection with marks and semantics, and leaves on Back without gating Home.
- [ ] Screens/fixtures reviewed at 360×640 and 411×891, both themes, 100%/200%; input tested at 130%/160% too. CTA/error bounds, contrast and 48dp target assertions pass.
- [ ] Exactly the twelve obsolete PNGs retire and the 52 specified captures appear; all unrelated PNG hashes remain stable. Render pass is followed by default verification, never a blanket golden acceptance.
- [ ] Verifier retains all three timezones, existing required tests/build/packaging/permission gates, and raises floors to ≥362/213 (or the higher recomputed baseline). Test-count arithmetic and renamed pairs are reviewed.
- [ ] Device evidence covers cold install and Room12 upgrade, real Vietnamese IME/Back, 200% type, TalkBack order/actions, animator scale 0, system process restoration with task retained, and direct ringing entry. Record model/API, result and any limitation.
- [ ] Host evidence and device evidence are separately labeled. Without device evidence, report host-ready but **WP2 device gate pending**, not fully complete. No full-product reliability, iOS, user-study, or release claim is inferred.

The explicit WP2 gate is **fresh install and upgrade from Room 12 reach the correct surface**. Reviewer records GO only when the mapped criteria and applicable device checks have evidence; otherwise record NO-GO with the concrete failing/pending item. Owner review is of these results, not another request to choose already-approved product options.

## 12. Risks and mitigations

| Risk | Mitigation / stop condition |
| --- | --- |
| Theme/font adoption alters unrelated screens | Nested theme only at startup/welcome, unchanged app root/legacy fixtures, PNG-hash boundary. Any unrelated golden diff requires investigation. |
| Existing incomplete users look identical to fresh users | One data-only 12→13 migration, not a heuristic in startup; test false-flag upgrade and unfinished fresh-v13 reopen separately. |
| Schema bump breaks historical migration tests | Separate fixed-target helper assertions from latest-builder assertions; update only the listed latest-version checks and two method names. |
| Save commits just before process death/navigation | Atomic existing repository methods; reconcile persisted completion on restoration, no saved “success” shortcut or lost one-shot event. |
| Cancellation swallowed by `runCatching` | Explicit cancellation rethrow in new startup/welcome paths, held-operation tests, no completion from `finally`. |
| “Bạn” becomes a fake provided name | Name intent uses Confirm/Omit and the stored boolean; keep existing name-patch tests and add row-level welcome/editor checks. |
| Large type and IME hide actions | Natural-height controls, one scroll owner, compact decorative art, bottom-anchor bounds/text assertions and real IME device gate. |
| Optional-form fixes expand into WP6 | Keep its layout/type/theme, change only entry/requiredness/busy/errors/semantics; defer settings regrouping, complete profile UX and network consent. |
| Early bubble/chat entry races startup | Keep requests pending until Home exists; test startup/error/completion delivery and recreation without duplicating Home. |
| Host screenshots imply device certainty | Real ringing-entry test plus separate hardware gate; synthetic inset is explicitly not a keyboard/device capture. |
| Test replacement accidentally weakens CI | Explicit old/new cohorts, upward floors, required-pair diff, zero-skip parsing in every timezone. |

## 13. Ordered implementation commits

These are proposed future commits; this planning task does not create them.

1. **Baseline and data migration.** Preserve baseline verification/counts/PNG inventory; add migration 12→13, registration and generated schema, six migration tests, and narrowly update latest-version assertions. Keep old exported schemas. Run relevant migration/reopen tests and default goldens.
2. **Startup decision and welcome persistence.** Add state/VM and 18 VM/eight startup tests; switch startup to completion, expose retry error, remove the navigation completeness effect in the same change. Add the minimum welcome/error rendering needed for a usable intermediate commit; keep themes local. Update replaced required-test pairs together.
3. **Welcome presentation and restoration.** Finish approved copy, scoped tokens, static art, field/IME/Back, busy/inline errors, focus, saved state and pending-entry handling. Retire the old wizard implementation/state tests and replace its UI/navigation cohort. Add six real-file persistence tests and the actual field contrast case. Verify named/unnamed/retry/recreation flows before screenshots.
4. **Optional profile compatibility.** Route both old profile callers/destinations to the existing form, remove mandatory demographic prechecks, add save-state/selection semantics and enable guards, and the eight VM/four UI cases. Add the ringing-priority regression and three startup UI cases. Check unrelated navigation/alarm tests unchanged.
5. **Phone-sized visual evidence.** Add the deterministic fixtures and nine golden tests; retire twelve obsolete images and intentionally record the 52 WP2 captures with the README command. Inspect all images/path hashes, fix actual clipping/contrast defects, then verify without recording.
6. **Gate evidence and counts.** Update README and finalize required pairs/floors after measured net counts; run `bash scripts/verify.sh` with all three zones, inspect packaging/size and diff checks. Attach preserved host evidence and record fresh-install/Room12-upgrade/device outcomes and pending limitations for reviewer GO/NO-GO. Do not merge or claim full WP2 completion while its required gate is pending.

Commit boundaries may keep closely coupled production/test edits together so every intermediate commit builds and keeps its applicable tests truthful. Do not leave a mandatory-profile test passing by changing only its assertion while retaining a name that promises the opposite behavior.

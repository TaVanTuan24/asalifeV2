# UI/UX V2 second fixes plan

Implementer: **xai/grok-4.7**. Baseline: `30a8eed38f8b60a14296fa1f56b98ae60e8bac78`, reviewed **2026-11-23 UTC**. Authority: [final review](../reviews/UIUX_V2_FINAL_REVIEW.md), approved product specs and owner instructions. This is a plan; its verification commands were **not run** during the static review.

## Global constraints

- Priority order below; each **FIX2-N is one bounded session, branch `uiux/fix2-N`, one PR**, based on the latest integrated predecessor. Do not deploy, publish a release, rewrite merged history, or touch unrelated code.
- No API keys in APK/repo or key-entry UI; no AccessibilityService or USE_EXACT_ALARM. Keep overlay and SCHEDULE_EXACT_ALARM optional with explicit consent/system permission and usable fallback. Release online chat/phrase interpretation stays disabled until its separate operational gate.
- Never print/commit secrets, signing properties, keystores or tokens. Keep credentials outside git.
- Current Room schema is **20**. Preserve migrations, user IDs, ledger/idempotency keys, item IDs/prices, gifts/rewards, slots, saved choices and existing user data. No destructive migration, database reset, or accidental mutation replay.
- **Enforced floors must be shared ≥554 / androidApp ≥523 in every zone.** Current script incorrectly checks 533/505: FIX2-1 corrects these minima as part of the first mandatory PR; FIX2-8 reconciles counts after intervening packages. Raise further by actual additional discovered methods. Register each added `Class|method` in `scripts/required-tests.txt`; retain existing meaningful business tests, font hashes and golden tolerances.
- Every package's final verification command is **`bash scripts/verify.sh`**, serially, covering **UTC / Asia/Saigon / America/Los_Angeles**. The script already loops these zones: do not multiply concurrent runs. Retain actual per-zone JUnit/required-method totals and failures/errors/skips = 0. No blanket golden recording or tolerance increase.
- Only behavior/geometry changes justify targeted golden updates. Review affected 360×640/411×891, light/dark, 100/200%, IME and short-landscape specimens; never record clipping as expected.
- **R-P1-03 remains owner-WAIVED/DEFERRED to FIX10–12/WP8.** No FIX2 package requires physical devices, Vietnamese IME, interactive TalkBack or eight study participants. Keep existing acceptance pending; do not fabricate or replace that evidence with host assertions.
- Common allowed verification files for every package: `scripts/required-tests.txt`, `scripts/verify.sh`. Otherwise use only the exact files listed below. Document a narrowly necessary extension in that package's PR; do not bundle an unrelated cleanup.

## FIX2-1 — Recover ordinary chat persistence failures (P0)

**Branch/PR:** `uiux/fix2-1`. **Finding:** F-P0-01. **Goal:** offline/online chat storage faults never terminate the process or consume a draft before it is saved.

**Files:**

- `shared/src/commonMain/kotlin/io/github/tavantuan24/asalife/feature/chat/ChatViewModel.kt`
- `shared/src/commonMain/kotlin/io/github/tavantuan24/asalife/feature/chat/ChatPanelState.kt`
- `shared/src/commonMain/kotlin/io/github/tavantuan24/asalife/feature/home/ChatSheet.kt`
- `shared/src/commonMain/kotlin/io/github/tavantuan24/asalife/feature/settings/SettingsScreen.kt`
- `shared/src/commonMain/composeResources/values/strings.xml`
- `shared/src/commonTest/kotlin/io/github/tavantuan24/asalife/feature/chat/ChatViewModelTest.kt`
- `androidApp/src/test/kotlin/io/github/tavantuan24/asalife/Wp6SettingsUiTest.kt`

**Steps:**

1. Add narrow expected-storage failure handling for initial user append, initial assistant append, and local clear. Re-throw CancellationException; do not swallow arbitrary fatal errors. Preserve FIX5 authorization narrowing and FIX6's transactional replacement.
2. Mark a send busy synchronously, but persist its captured user ID/text before clearing that submitted draft. If typing changes while the write is held, retain the next draft; a failed append makes zero gateway calls. Settle sending/error state on every outcome.
3. Retain a failed reply write/turn identity so retry cannot duplicate the saved user message or overwrite unrelated history. Keep a next draft intact.
4. On local clear failure keep the transcript, stop/readout state safely and show a local deletion failure with retry. Do not claim LOCAL_ONLY/LOCAL_AND_REMOTE success or call remote deletion before the intended local step succeeds.
5. Raise verifier thresholds/diagnostics to at least 554/523 immediately, then increase for actual added methods.

**Tests:** add `ChatViewModelTest.userAppendFailure_keepsSubmittedDraftAndDoesNotDispatch`, `heldUserAppend_keepsReplacementDraft`, `assistantAppendFailure_retriesPersistenceWithoutDuplicateUser`, `localClearFailure_preservesHistoryAndDoesNotDeleteRemote`, and `chatPersistenceCancellation_doesNotPublishSuccess`. Inject exceptions/deferred storage operations, not disk permissions. Add `Wp6SettingsUiTest.localDeleteFailure_showsFailureWithoutSuccess`. Preserve fallback-replacement and preference fault tests.

**Acceptance:** each injected storage failure is handled without an uncaught coroutine; draft/transcript match the last confirmed persistence; no duplicate user row or unsolicited network call; failed clear never claims deletion; retry recovers. Existing offline, consent, next-draft and cancellation tests remain meaningful.

**Risks:** consuming a replacement draft, retrying a backend turn unnecessarily, and changing confirmed delete scope. Assert exact row IDs/call counts and held-operation ordering. **Goldens:** only a new/changed local-delete error specimen if visible copy changes. **Verify:** `bash scripts/verify.sh` in all three zones.

## FIX2-2 — Bind ringing UI and service actions to the current occurrence (P1/P2)

**Branch/PR:** `uiux/fix2-2`. **Findings:** F-P1-01, F-P2-01, G2-02. **Goal:** the reused ringing activity and actual playback always obey occurrence identity; queued launches remain unique.

**Files:**

- `androidApp/src/main/kotlin/io/github/tavantuan24/asalife/MainActivity.kt`
- `androidApp/src/main/kotlin/io/github/tavantuan24/asalife/alarm/AlarmRingingActivity.kt`
- `androidApp/src/main/kotlin/io/github/tavantuan24/asalife/alarm/AlarmRingService.kt`
- `androidApp/src/main/kotlin/io/github/tavantuan24/asalife/alarm/AlarmActions.kt`
- `shared/src/commonMain/kotlin/io/github/tavantuan24/asalife/feature/alarm/AlarmRingingScreen.kt`
- `androidApp/src/test/kotlin/io/github/tavantuan24/asalife/alarm/AlarmRingingNowTest.kt`
- `androidApp/src/test/kotlin/io/github/tavantuan24/asalife/alarm/AlarmRingServiceTest.kt` (new)
- `docs/alarms.md`

**Steps:** (1) handle new intents as observable `(alarmId, scheduledAt)` state, reload the correct session and bind actions to it; key challenge progress by occurrence so A's taps cannot carry into B; (2) validate live/persisted occurrence before cancelling/replacing jobs, cancelling current timeout/snooze schedules or stopping audio, preserving valid notification-only fallback commands; (3) add a generation/token for each posted offer; invalidate on superseding current session, null, and pause; (4) require the token plus current occurrence/lifecycle match at execution; retain posted-after-resume launch; (5) extend the overlap regression through valid A/B sessions, the actual B dismiss/service command, and then A dismissal with notifications denied.

**Tests:** add `AlarmRingingNowTest.reusedActivity_newIntentRetargetsDisplayAndDismiss`, `reusedActivity_newOccurrenceResetsChallengeProgress`, and `AlarmRingServiceTest.staleDismissSnoozeAndTimeout_leaveNewOccurrencePlaying`; retain a valid notification-only fallback command test. Add `AlarmRingingNowTest.queuedAThenBThenA_launchesCurrentOnce`, `queuedOfferAcrossPauseResume_doesNotReviveOldCallback`, and strengthen `dismissingLatestOfTwoRings_keepsEarlierControlsReachable` to assert service/tracker/control state, not a direct clear substitute.

**Acceptance:** activity A→new intent B shows B and dismisses only B; stale A1 stop/snooze/timeout leaves A2's job/audio/tracker intact; challenge resets only for a new occurrence; valid fallback actions still work. Queued A→B→A launches exactly one A; stale callbacks launch nothing after pause; resume offers the still-current ring once; real B dismissal leaves A controllable and final dismissal leaves none. **Risks:** breaking API37 safe launch timing or stale-occurrence protection. **Goldens:** none. **Verify:** `bash scripts/verify.sh`, all three zones.

## FIX2-3 — Preserve voice pause and strengthen its fault checks (P2)

**Branch/PR:** `uiux/fix2-3`. **Findings:** F-P2-02, F-P2-10; include F-P3-01 while touching admission. **Goal:** zero-byte pauses retain Resume and storage assertions prove what they claim.

**Files:**

- `androidApp/src/main/kotlin/io/github/tavantuan24/asalife/tts/ami/AmiVoiceController.kt`
- `androidApp/src/test/kotlin/io/github/tavantuan24/asalife/tts/ami/AmiPackTest.kt`
- `androidApp/src/test/kotlin/io/github/tavantuan24/asalife/AmiVoiceSettingsThemeTest.kt`

**Steps:** (1) preserve explicit normal PAUSED independently of incoming byte count, clearing it only for explicit resume/cancel/delete/completion; retain old installation readiness; (2) compute validated allocation before reading current connectivity/policy/free space; (3) move marker-test byte/version snapshot before enabling the read fault and compare after every controller operation; (4) replace/add real-height paused UI fixtures at 360×640/411×891, both themes and 200%, scrolling each action into full view.

**Tests:** add `AmiPackTest.zeroByteNormalPause_keepsResumeAfterWifiRecoveryAndPolicyChange`, `normalAndFastGate_wifiRecoveryDuringProjection_usesLatestConnectivity`; strengthen `controller_persistentMarkerRead_skipsPreloadAndKeepsStorageFailure` and `AmiVoiceSettingsThemeTest.pausedFastPack_atWidthsThemesAnd200Percent_isReachable`; add `zeroByteNormalPause_resumeAndCancelAreReachableAtPhoneHeights`.

**Acceptance:** explicit pause and Resume survive Wi-Fi return/restriction change with zero bytes; no automatic restart; cancel/delete clear state; faulted calls preserve the pre-fault installed bytes/version; admission uses fresh policy; all pause actions fully visible with ≥48dp targets. **Risks:** suppressing READY after successful replacement or allowing cellular requests; retain all policy/hash/private-prefix tests. **Goldens:** none unless reason copy changes. **Verify:** `bash scripts/verify.sh`, all three zones.

## FIX2-4 — Restore normal chat after IME dismissal (P2)

**Branch/PR:** `uiux/fix2-4`. **Finding:** F-P2-03. **Goal:** cramped layout is temporary and transcript position remains stable.

**Files:**

- `shared/src/commonMain/kotlin/io/github/tavantuan24/asalife/feature/home/ChatSheet.kt`
- `androidApp/src/test/kotlin/io/github/tavantuan24/asalife/Wp6ChatUiTest.kt`

**Steps:** (1) derive enter/exit conditions from natural header/footer needs and current safe height; avoid measuring the compact header as the full-header requirement; (2) reset when sufficient space returns, without alternating on consecutive frames; (3) preserve transcript position when switching layout paths and preserve Close/Retry/Send above the IME.

**Tests:** `Wp6ChatUiTest.imeShowHide_restoresNaturalHeaderAndLazyTranscript` and `imeShowHide_keepsTranscriptPositionAndNextDraft`; extend the existing native-font compact/expanded matrix with an inset-removal phase and short-landscape/rotation-equivalent fixture.

**Acceptance:** IME show may compact; hide at sufficient height restores natural header/lazy transcript without closing/reopening, lost draft or scroll jump; narrow/200% controls remain fully visible. **Risks:** feedback loops in measurement and loss of scroll state between lazy/eager branches. **Goldens:** targeted chat images only if intended final pixels change. **Verify:** `bash scripts/verify.sh`, all three zones.

## FIX2-5 — Make every schedule rule accessible and targets unambiguous (P2)

**Branch/PR:** `uiux/fix2-5`. **Finding:** F-P2-04. **Goal:** all current rules have reachable, nonoverlapping ≥48dp edit actions.

**Files:**

- `shared/src/commonMain/kotlin/io/github/tavantuan24/asalife/feature/schedule/ScheduleWeekGrid.kt`
- `shared/src/commonMain/kotlin/io/github/tavantuan24/asalife/feature/schedule/ScheduleGrid.kt`
- `shared/src/commonMain/kotlin/io/github/tavantuan24/asalife/feature/schedule/ScheduleScreen.kt`
- `shared/src/commonMain/kotlin/io/github/tavantuan24/asalife/feature/schedule/ScheduleLists.kt`
- `androidApp/src/test/kotlin/io/github/tavantuan24/asalife/Wp4ScheduleUiTest.kt`
- `androidApp/src/test/kotlin/io/github/tavantuan24/asalife/ScheduleNavigationTest.kt`
- `androidApp/src/test/kotlin/io/github/tavantuan24/asalife/Wp4ScheduleGoldenTest.kt`
- `shared/src/commonTest/kotlin/io/github/tavantuan24/asalife/feature/schedule/ScheduleGridTest.kt`

**Steps:**

1. Preserve the approved seven-day grid and rule data. Add/reuse an ordered list access path covering **all** current weekly rules, not only legacy/out-of-window ones; label time/day/title and edit actions.
2. Give interactive grid columns adequate horizontal space (a synchronized horizontally scrollable header/body is acceptable). Do not expand short event hit boxes across neighboring events. Route short/dense blocks through explicit list actions when a distinct 48dp grid action cannot fit.
3. Keep empty-slot add, legacy rule access, draft preview and editor navigation correct. Avoid a global time-scale rewrite or new dependency.

**Tests:** `Wp4ScheduleUiTest.adjacentShortRules_haveDistinctReachableEditActions`, `allWeeklyRules_areAvailableAsOrdered48DpListActions_at200Percent`, `ScheduleNavigationTest.narrowWeekGrid_headerAndBodyStayAligned`, and `ScheduleGridTest.adjacentShortBlocks_doNotCreateOverlappingHitRegions` if hit-region policy needs pure logic. Assert actual 360/411dp bounds, dense lanes, 08:00–08:15/08:15–08:30, exact edited IDs and all seven days.

**Acceptance:** every rule can be opened by a uniquely labelled ≥48dp action at 360dp/200%; active targets do not overlap; no rule disappears or changes; horizontal header/body remain aligned; legacy rules and add still work. **Risks:** confusing drawing bounds with hit bounds, duplicating traversal and hiding a rule in one path. **Goldens:** only affected schedule/preview specimens, both themes/scales; preserve tolerances. **Verify:** `bash scripts/verify.sh`, all three zones.

## FIX2-6 — Preserve personal-goal drafts until save succeeds (P2)

**Branch/PR:** `uiux/fix2-6`. **Finding:** F-P2-05. **Goal:** failed/held goal writes keep the editor text and show a recoverable error.

**Files:**

- `shared/src/commonMain/kotlin/io/github/tavantuan24/asalife/feature/quest/QuestsScreen.kt`
- `shared/src/commonMain/kotlin/io/github/tavantuan24/asalife/feature/quest/QuestsViewModel.kt`
- `shared/src/commonMain/kotlin/io/github/tavantuan24/asalife/feature/quest/QuestsUiState.kt`
- `shared/src/commonTest/kotlin/io/github/tavantuan24/asalife/feature/quest/QuestsViewModelTest.kt`
- `androidApp/src/test/kotlin/io/github/tavantuan24/asalife/PersonalGoalUiTest.kt`

**Steps:** (1) make draft/saving/error/confirmed-success state explicit with a small request identity; (2) close only the editor whose submitted save succeeded; (3) preserve current draft on failure/cancellation and keep retry available; (4) save the editor draft using the existing saved-state pattern if it moves to the VM, preserving current recreation behavior and disallowing duplicate save actions.

**Tests:** `PersonalGoalUiTest.failedGoalSave_keepsEditorTextAndRetry`, `heldGoalSave_doesNotCloseReplacementDraft`, `recreation_duringFailedGoalSave_keepsDraft`, and `QuestsViewModelTest.goalSaveFailure_isReportedWithoutPublishingSuccess`.

**Acceptance:** failed save shows the same entered text/editor; successful retry updates only personal_goal and closes once; held old completion cannot clear a new draft; no reward/ledger behavior changes. **Risks:** retaining state across a day change or closing the wrong editor. **Goldens:** one targeted error specimen only if needed. **Verify:** `bash scripts/verify.sh`, all three zones.

## FIX2-7 — Keep schedule reminders observing after background startup (P2)

**Branch/PR:** `uiux/fix2-7`. **Finding:** F-P2-11. **Goal:** opening the app after boot/alarm startup still tracks schedule changes.

**Files:**

- `androidApp/src/main/kotlin/io/github/tavantuan24/asalife/AsaLifeApplication.kt`
- `androidApp/src/test/kotlin/io/github/tavantuan24/asalife/schedule/ScheduleReminderAlarmTest.kt`
- `androidApp/src/test/kotlin/io/github/tavantuan24/asalife/alarm/AlarmBootTest.kt`

**Steps:** install the single long-lived reminder-rule collector outside the early return that suppresses initial alarm miss detection for a receiver-owned startup. Keep receiver responsibility and unlocked-storage guards; do not reset the background flag just to bypass the guard. Ensure repeated Main/USER_UNLOCKED entry cannot create duplicate collectors.

**Tests:** `ScheduleReminderAlarmTest.backgroundColdStart_thenForegroundRuleEdit_replacesPendingReminder`, `backgroundColdStart_thenRuleDelete_cancelsOldReminder`, and `repeatedUnlockedStartup_installsOneRuleObserver`. Drive real repository emissions and inspect pending alarm identity/time/payload; reset process-start test state in teardown.

**Acceptance:** background cold start followed by foreground edit moves the pending reminder to the new rule; deleting the last rule cancels it; exactly one collector exists; firing alarm is not incorrectly recorded as missed; no pre-unlock Room access. **Risks:** moving the initial full reschedule above its intentional receiver guard and introducing duplicate collectors. **Goldens:** none. **Verify:** `bash scripts/verify.sh`, all three zones.

## FIX2-8 — Reconcile enforced test totals (P2)

**Branch/PR:** `uiux/fix2-8`. **Finding:** F-P2-06; historical G6-02/G7-01/G8-01. **Goal:** aggregate thresholds protect the actual integrated test baseline.

**Files:** `scripts/verify.sh`, `scripts/required-tests.txt`.

**Steps:** inspect the current discovered JUnit methods and required pairs after FIX2-1–7. Keep the minimum already corrected in FIX2-1; set thresholds and matching diagnostics to the resulting real totals, never below **554/523**. Reconcile renamed methods with equal behavioral coverage; do not count loops or screenshots as tests.

**Tests/goldens:** no new synthetic test or golden. The required-method manifest plus actual per-zone discovery is the objective check.

**Acceptance:** all three zone archives meet raised thresholds and contain every required pair with zero failures/errors/skips. No assertion is removed to meet counts. **Risks:** counting parameterized/loop iterations as independent methods or accepting mixed stale archives. **Verify:** `bash scripts/verify.sh`, all three zones.

## FIX2-9 — Complete actual layout and consent regression assertions (P2)

**Branch/PR:** `uiux/fix2-9`. **Finding:** F-P2-07; G4-01/G7-02/G9-01/G9-02. **Goal:** host assertions cover visible text and real controls without overstating device evidence.

**Files:**

- `androidApp/src/test/kotlin/io/github/tavantuan24/asalife/Wp4HostSupport.kt`
- `androidApp/src/test/kotlin/io/github/tavantuan24/asalife/Wp4ScheduleUiTest.kt`
- `androidApp/src/test/kotlin/io/github/tavantuan24/asalife/Wp4AlarmUiTest.kt`
- `androidApp/src/test/kotlin/io/github/tavantuan24/asalife/Wp5CornerNavigationTest.kt`
- `androidApp/src/test/kotlin/io/github/tavantuan24/asalife/Wp6SettingsUiTest.kt`
- `docs/ACCEPTANCE_UIUX_V2.md`
- `docs/KNOWN_ISSUES.md`

**Steps:** (1) compare positioned unmerged descendant text/layout bounds to the control's visible content and intersect against actual pinned headers/action bars in the same window coordinate space; keep no-ellipsis/overflow checks and the icon-only allowlist; (2) open start/end schedule pickers, both numeric/dial modes and all weekday chips in 360/411dp 200%, IME and landscape fixtures; (3) assert Shift-Tab moves as well as stays contained, and separately tap a known scrim point then check dismissal/focus return; (4) add the real Settings empty-draft consent path with zero gateway calls, unchanged transcript and persisted consent; (5) record exact host coverage, leaving device waiver untouched.

**Tests:** strengthen `Wp4ScheduleUiTest.operationalLabels_haveNoOverflow_at200PercentAnd411Ime` and `Wp4AlarmUiTest.operationalLabels_haveNoOverflow_inPlannerAndIme`; add `Wp5CornerNavigationTest.reverseTraversal_movesAndScrimDismiss_restoresFocus`, `Wp6SettingsUiTest.onlineConsent_withEmptyChatDraft_doesNotSend`. A helper regression with a deliberately offset text descendant must fail the containment assertion; keep it bounded to helper behavior, not implementation mirroring.

**Acceptance:** offset/covered text is detected; each opened picker/weekday action is fully visible after user-reachable scrolling, ≥48dp and correctly labelled; both traversal directions move; scrim closes/restores focus; Settings enable-only is proven with empty and nonempty drafts. **Risks:** mixing dialog/root coordinates or treating intentionally offscreen content as always-visible. **Goldens:** none for assertions; any demonstrated pixel fix gets only its targeted specimen and a narrowly documented source allowlist extension. **Verify:** `bash scripts/verify.sh`, all three zones.

## FIX2-10 — Stop Room collectors before teardown (P2)

**Branch/PR:** `uiux/fix2-10`. **Finding:** teardown portion of F-P2-08, G6-01; G9-04 scope accounting. **Goal:** native-close safety and clean lifecycle completion without suppressed errors or looper resets.

**Files:**

- `androidApp/src/test/kotlin/io/github/tavantuan24/asalife/fixtures/TestAsaLifeApplication.kt`
- `androidApp/src/test/kotlin/io/github/tavantuan24/asalife/fixtures/HostSqliteDriver.kt`
- `androidApp/src/test/kotlin/io/github/tavantuan24/asalife/DatabaseShutdownTest.kt`
- `androidApp/src/main/kotlin/io/github/tavantuan24/asalife/AsaLifeApplication.kt`
- `androidApp/src/main/kotlin/io/github/tavantuan24/asalife/di/AndroidAppContainer.kt`
- `shared/src/androidMain/kotlin/io/github/tavantuan24/asalife/data/local/AndroidDatabaseFactory.kt`
- `docs/plans/UIUX_V2_FIXES_PLAN.md`

**Steps:** (1) identify/cancel/join owned query scopes before database close; ensure Activity/VM collectors are disposed before fixture deletion; (2) retain host-only close/step serialization if still required, keeping production BundledSQLiteDriver defaults; (3) remove closed-pool absorption and looper reset after the lifetime ordering is fixed; (4) document the narrow FIX9 driver-injection/harness extension retrospectively—do not rewrite old commits or change production driver to justify it.

**Tests:** strengthen `DatabaseShutdownTest.deleteDatabaseDir_doesNotLeakClosedPoolIntoTheNextIdle` so cancellation/join occurs **before** close, every collector finishes, a held query completes/cancels in the asserted order, and an unexpected query failure is observed rather than suppressed.

**Acceptance:** no closed-pool errors or discarded main-looper work; close does not race an in-flight step; every owned job finishes before DB disposal; production driver remains unchanged. **Risks:** joining on the main thread while work needs that thread; avoid blocking joins/deadlocks and unnecessary production wrappers. **Goldens:** none. **Verify:** `bash scripts/verify.sh`, all three zones.

## FIX2-11 — Make host navigation and broadcast failures visible (P2)

**Branch/PR:** `uiux/fix2-11`. **Findings:** retry portion of F-P2-08, F-P2-09; historical idle carry-forwards. **Goal:** expected idle waits are bounded and unexpected failures cannot pass through retry/suppression.

**Files:**

- `androidApp/src/test/kotlin/io/github/tavantuan24/asalife/Wp4HostSupport.kt`
- `androidApp/src/test/kotlin/io/github/tavantuan24/asalife/AlarmFlowUiTest.kt`
- `androidApp/src/test/kotlin/io/github/tavantuan24/asalife/alarm/AlarmBootTest.kt`
- `androidApp/src/test/kotlin/io/github/tavantuan24/asalife/OptionalProfileUiTest.kt`
- `androidApp/src/test/kotlin/io/github/tavantuan24/asalife/Wp3GoldenTest.kt`
- `androidApp/src/test/kotlin/io/github/tavantuan24/asalife/Wp4AlarmGoldenTest.kt`
- `androidApp/src/test/kotlin/io/github/tavantuan24/asalife/fixtures/PausedCharacterMotion.kt`

**Steps:** (1) narrow navigation retries to the established AppNotIdleException, propagate assertions and other errors, and wait for the actual expected route/control; (2) deliver boot/time/unlock broadcasts through Robolectric's framework path and await PendingResult/expected scheduler state; (3) inspect current three-zone output for historical OptionalProfile/WP3/WP4 idle failures; fix only a demonstrated synchronization source, reusing the scoped reduced-motion fixture where appropriate and retaining motion-on coverage. If stabilization cannot be established, record the exact residual instead of treating a retry as proof.

**Tests:** strengthen existing boot/upgrade/re-arm methods using the shared delivery helper, plus `AlarmBootTest.frameworkBroadcast_finishesWithoutUncaughtException`; retain all navigation assertions. Add `OptionalProfileUiTest.optionalFormWait_completesWithScopedMotionAndRealDestination` only if it covers the diagnosed flake. No arbitrary sleeps, error-string suppression, reduced floors or timeout inflation as the fix.

**Acceptance:** real broadcast completion has no null PendingResult exception; unexpected click/assertion failures fail immediately; all original navigation/restore assertions remain; current evidence either demonstrates stabilization or accurately retains a qualified open item. **Risks:** accidentally disabling the motion-on regression or making all broadcasts implicit/unrestricted. **Goldens:** none unless an actual intended pixel change is separately justified. **Verify:** `bash scripts/verify.sh`, all three zones.

## Optional backlog and deferred evidence

- **F-P3-01** is optional alone; include it in FIX2-3 because that method is already in scope.
- Historical G1-02 allowlist accounting for early test hardening can be clarified in a documentation-only follow-up; no source rollback/history rewrite is needed.
- Overlay following the in-app theme, legacy chat typography, the stale historical greeting sentence and Windows/Linux raster portability remain explicitly separate follow-ups. No broad visual rewrite is authorized by this plan.
- **R-P1-03 stays WAIVED/DEFERRED to FIX10–12/WP8.** Physical phone/OEM, Vietnamese IME, TalkBack and eight-person evidence remain pending without blocking FIX2 merges. A concrete future device defect should get its own code finding; absent evidence alone must not become a new P1.


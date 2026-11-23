# UI/UX V2 final full-project static review

- Scope: FIX1–FIX9 (PRs #37, #38, #44, #45, #53, #56, #63, #69, #70), plus the current app, Android services, database, tests and security configuration.
- Branch: `uiux/review-final`; range `02dfa62b54fd40549590ef037c89e828b4890fa7..30a8eed38f8b60a14296fa1f56b98ae60e8bac78` (172 commits). Full diff: 1,301 files, +34,748/−56,026 lines. This includes intervening product/design work, not just nine fixes.
- Requested reviewer model: **Claude Opus 5.5**. Completed source review/report: **Codex**. Two parallel Opus review workers were requested but returned no reports; no completed Opus review or findings are claimed.
- Date: **2026-11-23 UTC**.
- Method: static source/caller/test inspection, git history/diffs, approved plans, previous review and final gate outputs. No Gradle, verifier, builds, tests, emulator/device operations or PNG/binary inspection. Only this report and the companion plan were created. Statements about archived passes are attributed claims, not renewed verification.
- Authority: previous [review](UIUX_V2_WP5-8_REVIEW.md), [fix plan](../plans/UIUX_V2_FIXES_PLAN.md), master plan/decisions, handoff, acceptance, known issues and alarm/voice documentation. Later approved feature specs explain the seven-day grid, focus timer and optional alarm challenge; their intentional product changes are not treated as accidental FIX scope changes.

## Verdict: NO-GO

The original installer, privacy, speech-stop and active-ring findings have substantive fixes. The whole-app pass nevertheless identifies an uncaught chat-storage failure path that can terminate the app and lose an unpersisted draft, including in offline release builds; stale ringing controls/commands can also target the wrong occurrence. Remaining P2s concern alarm launch deduplication, download/chat recovery, schedule access, draft preservation and verification quality. **R-P1-03 is WAIVED/DEFERRED to FIX10–12/WP8 and contributes nothing to NO-GO.**

**Current findings: P0 1 · P1 1 · P2 11 · P3 1.** Crash severity follows the owner's explicit P0 rubric; no crash, ANR, visual clipping or device failure was reproduced during this static review.

Path abbreviations: **S** = `shared/src/commonMain/kotlin/io/github/tavantuan24/asalife`; **A** = `androidApp/src/main/kotlin/io/github/tavantuan24/asalife`; **ST** = `shared/src/commonTest/kotlin/io/github/tavantuan24/asalife`; **AT** = `androidApp/src/test/kotlin/io/github/tavantuan24/asalife`. Other paths are repository-relative. Line numbers refer to HEAD. These roots also apply to the carry-forward table.

## Findings

### P0 — crash, data loss or security breach

**F-P0-01 — Chat database writes can escape the ViewModel and terminate the app.**  
**Location:** `S/feature/chat/ChatViewModel.kt:131`, `:322`, `:363`, `:365`, `:408`; `S/data/repository/RoomChatHistoryStore.kt:27`, `:51`.

**Evidence:** ordinary Send clears the draft and publishes `sending=true` before `history.append(user)`. The launch has only `finally`, so a Room/SQLite storage exception escapes. Initial assistant insertion and local-history deletion likewise have no storage-error boundary; only replacement of an existing fallback has the new handler. Production injects the Room store at `A/di/AndroidAppContainer.kt:259`; no application/ViewModel uncaught-coroutine handler changes this outcome.

**Trigger/impact:** a full disk or failed SQLite write during offline or online chat can crash the process. A failed initial insert has already consumed the only in-memory draft; after recreation neither the message nor draft is durable. A failed local deletion can also crash instead of displaying a failure. This path **predates 02dfa62** and is reported under the requested whole-app scope, not as a FIX regression. Actual fault incidence needs verification.

**Suggested fix:** handle expected persistence exceptions at every chat mutation boundary, propagate cancellation, and distinguish failed local deletion from successful scoped deletion. Preserve the submitted text/identity and any next draft; commit the user row before consuming its draft, and make reply-persistence retry avoid duplicate user rows. Add failing/held append and clear regressions, including offline release behavior. See FIX2-1.

### P1 — must fix before release

**F-P1-01 — Ringing controls can retain an old occurrence and stop a newer ring.**  
**Location:** `A/alarm/AlarmRingingActivity.kt:42`, `:47`, `:54`; `androidApp/src/main/AndroidManifest.xml:44`; `A/alarm/AlarmRingService.kt:103`, `:125`, `:195`; `A/alarm/AlarmActions.kt:99`, `:118`.

**Evidence:** AlarmRingingActivity is `singleInstance`, reads alarm ID/time into local values only in `onCreate`, and has no `onNewIntent` handler. A new notification/full-screen intent for B while the A activity exists reuses that activity; its display and callbacks remain bound to A. Separately, the service indexes jobs/ringers by alarm ID: any dismiss/snooze/timeout cancels that ID's current job before repository occurrence validation, and `stopRinger` stops current audio even when `AlarmRingingNow.clear(id, oldTime)` correctly rejects the stale occurrence.

**Impact:** tapping B's notification can show/dismiss A. A stale command for occurrence A1 can cancel/stop a newer A2 even when the repository rejects the old session, leaving A2 recorded as ringing but silenced; AlarmActions also cancels the ID's timeout before session validation. This is a verified source/lifecycle path; actual lock-screen delivery needs verification and is not the basis for severity. The activity limitation predates this range; FIX2's tracker identity protection does not protect the actual service ownership.

**Suggested fix:** consume new intents into observable occurrence state, retarget load/actions to that identity, and key challenge progress by occurrence. Validate the command occurrence before replacing/cancelling a current job or stopping audio; preserve legitimate commands for persisted notification-only fallback sessions when no live ringer exists. Add real reused-activity and stale-command service regressions. See FIX2-2. R-P1-03 remains waived/deferred.

### P2 — should fix

| ID | Title and file:line | Evidence / impact | Suggested fix |
| --- | --- | --- | --- |
| F-P2-01 | Queued ringing offers are not invalidated — `A/MainActivity.kt:150`, `:159` | Queue A→B→A before posted callbacks run: both A callbacks see current A and pass. A callback posted before pause can also survive a later resume. `singleInstance` limits duplication, but does not prevent redundant launches/onNewIntent. Final FIX2 gate already identified this. | Add an offer generation invalidated on superseding offers and pause; assert one launch for queued A→B→A and pause/resume. Exercise actual B dismissal/service playback, rather than only clearing the tracker. |
| F-P2-02 | A zero-byte normal voice pause loses Resume — `A/tts/ami/AmiVoiceController.kt:402`, `:481` | Pause before the first byte, then restore Wi-Fi or disable Wi-Fi-only. `publish()` infers phase from incoming bytes and returns IDLE (or READY for a retained installation), discarding explicit PAUSED. Download remains restartable, so this is a recovery/UI defect, not lost installed data. | Retain explicit normal pause until resume/cancel/delete/completion. Extend the blocked-first-read test through recovery; check Resume at real phone heights. |
| F-P2-03 | Chat remains cramped after the keyboard closes — `S/feature/home/ChatSheet.kt:175`, `:311`, `:320` | `cramped` is only assigned true. After space returns, the natural header/lazy transcript remain replaced by the compact header and eagerly composed scrolling transcript until the dialog closes. | Re-evaluate using natural header/footer requirements and available space, with stable hysteresis; restore normal layout and transcript position after IME hide/rotation. Add a show/hide regression. |
| F-P2-04 | Schedule event targets are narrow and overlap — `S/feature/schedule/ScheduleWeekGrid.kt:141`, `:147`, `:176`; `S/feature/schedule/ScheduleGrid.kt:51` | At 360dp, 32dp outer padding and 32dp time rail leave about 42.3dp per day, before overlapping-event lanes. Two valid adjacent 15-minute events start 14dp apart, but each target is expanded to 48dp; `gridLanes` separates temporal overlaps only. Targets overlap by 34dp. Current weekly events have no full list alternative (`ScheduleScreen.kt:203`); only legacy/out-of-window rules get rows. | Provide an ordered, accessible list of all rules with ≥48dp actions. Keep grid hit regions nonoverlapping; use a wider scrollable grid or route dense/short events through list actions. Test widths, short adjacent blocks, dense lanes and 200% text. This is a source-level defect, independent of waived phone QA. |
| F-P2-05 | Failed personal-goal save discards its draft — `S/feature/quest/QuestsScreen.kt:140`; `S/feature/quest/QuestsViewModel.kt:136` | Save invokes an asynchronous write and immediately sets `editingGoal=null`. Failure displays a generic banner but stores no submitted editor text. Reopening uses the previous database value. | Keep the editor/draft until confirmed success, expose saving/error state, and prevent an older result closing a replacement draft. Cover held/failing saves and recreation. |
| F-P2-06 | Aggregate test floors lag the required baseline — `scripts/verify.sh:309`, `:311` | Actual thresholds are **533 shared / 505 app**, despite the final gate's archived **554 / 523** discovery counts and the owner's required minimum. Required-method registration is valuable but does not replace aggregate floors. | Raise both thresholds and diagnostics to at least 554/523; retain every required method and raise again for newly discovered tests. Verify in all three zones. |
| F-P2-07 | FIX9 still does not prove positioned text containment — `AT/Wp4HostSupport.kt:393`; `AT/Wp4ScheduleUiTest.kt:311`; `AT/AmiVoiceSettingsThemeTest.kt:379` | Local paragraph metrics are compared with their own constraints, not positioned descendant bounds versus visible control content; covering headers are untested. The schedule matrix never opens either time picker or checks all weekday targets. Paused voice fixtures still use 1400dp height. No actual glyph clipping is established by these gaps. | Add positioned descendant containment/header intersection assertions, exercise both pickers/weekdays and use 360×640/411×891 paused settings. Retain native-font and IME cases; do not refresh images to conceal failures. |
| F-P2-08 | Test retries/teardown can hide unexpected failures — `AT/fixtures/TestAsaLifeApplication.kt:138`; `AT/Wp4HostSupport.kt:80`; `AT/AlarmFlowUiTest.kt:95` | Teardown suppresses closed-pool exceptions and resets the main looper, discarding pending work. Navigation retries catch every exception from clicks. A later successful attempt can conceal an unexpected assertion/lifecycle failure. `HostSqliteDriver` serializes native close but leaves this suppression in place. | Cancel and join owned collectors before closing Room, then remove closed-pool suppression/looper reset. Retry only known idle failures; propagate unexpected interaction errors. Keep a meaningful teardown regression. |
| F-P2-09 | Boot tests bypass framework broadcast delivery — `AT/alarm/AlarmBootTest.kt:249`; `A/alarm/AlarmEventReceiver.kt:17`, `:22` | Direct `onReceive()` invocation does not supply the framework PendingResult that `goAsync()`/finally expect. The final FIX6 gate reports uncaught null-PendingResult errors despite green JUnit totals; the same fixture remains. Current stderr was not rerun. | Deliver via Robolectric's broadcast machinery and await completion with a bounded condition. Assert no asynchronous exception and the intended re-arming result. |
| F-P2-10 | Marker-fault preservation test snapshots after the fault — `AT/tts/ami/AmiPackTest.kt:723`, `:758` | `controller_persistentMarkerRead_skipsPreloadAndKeepsStorageFailure` captures installed bytes only after construction and faulted calls, then compares immediately after removing the read fault. Damage during those calls could pass. Other installer preservation tests are meaningful; this narrow assertion is not. | Snapshot bytes/version immediately after successful install, before enabling the fault; compare after construction and each faulted operation, plus after recovery. |
| F-P2-11 | Background-started processes never watch schedule edits — `A/AsaLifeApplication.kt:75`, `:83`, `:87` | Boot/alarm receiver startup sets the sticky background-component flag. `startUnlockedWork()` marks work started, then returns before installing the reminder-rule collector; later Main entry cannot install it because the started flag is already true. Editing/deleting a rule in that process leaves the old pending reminder/payload until another reschedule. | Install the long-lived rule observer independently of the guarded initial alarm miss-detection reschedule. Add a background-start→foreground→edit/delete regression asserting the pending reminder follows the current rules. |

### P3 — optional polish

**F-P3-01 — Download admission can display an obsolete Wi-Fi denial.** `A/tts/ami/AmiVoiceController.kt:394` samples Wi-Fi/free space before potentially lengthy retained-file hashing at `:399`. Recovery during hashing can therefore leave a stale refusal until another attempt; live transfer checks still prevent disallowed requests. Calculate allocation first, then sample connectivity/policy and free space; use the held-projection seam to cover both packs. This is the final FIX8 gate's P3 and fits the voice package if already touching that method.

## Carry-forward status

**64 distinct items: 31 RESOLVED · 6 PARTIAL · 22 OPEN · 5 WAIVED/DEFERRED.** Counts include the 13 numbered previous-review findings, its 28 earlier/later carry-forwards and ancillary observations, and 23 distinct final-gate observations. Repeated OptionalProfile observations share one row; repeated device waivers, FIX8 references to R-P2-05/06, and final FIX9's theme/portability notes refer to the existing rows, not duplicate findings. OPEN test gaps are not allegations of a demonstrated production failure.

Final gate sources are read-only `/workspace/asalifeV2-notes/run/fixN/gate_rR.out`: **1/r4, 2/r0, 3/r5, 4/r0, 5/r3, 6/r3, 7/r2, 8/r6, 9/r4**. Every final verdict is GO-WITH-NOTES. Both P3s (FIX6 floor and FIX8 connectivity snapshot) are included. Historical branch/allowlist observations remain process notes, not demands to rewrite merged history.

| Previous finding / gate note | Current status | Evidence / disposition |
| --- | --- | --- |
| R-P0-01 | **RESOLVED** | FIX1: installation-wide IOException boundary and rollback; A/tts/ami/PackInstaller.kt:134,178; AT/tts/ami/AmiPackTest.kt:465,470,475. G1-03 remains a narrower test weakness. |
| R-P1-01 | **RESOLVED** | FIX4: enable-only Settings acceptance; S/feature/chat/ChatViewModel.kt:145,161; AT/Wp6SettingsUiTest.kt:308. |
| R-P1-02 | **RESOLVED** | FIX5: desired/confirmed preferences, serialized writes and conservative dispatch; S/feature/chat/ChatViewModel.kt:492,530,554; ST/feature/chat/ChatViewModelTest.kt:558,596,656,739. |
| R-P1-03 | **WAIVED/DEFERRED** | Owner waiver: physical devices, Vietnamese IME, TalkBack and eight-person study stay in FIX10–12/WP8. docs/ACCEPTANCE_UIUX_V2.md:3,64. Excluded from release blocker counts. |
| R-P1-04 | **RESOLVED** | FIX3: stop bypasses writer lock; A/tts/ami/AndroidPcmPlayer.kt:51,65,126; generation/admission regressions in AndroidPcmPlayerTest, SelectingSpeechEngineTest and AndroidSpeechEngineTest. |
| R-P1-05 | **RESOLVED** | FIX2 preserves earlier sessions and observes foreground starts: A/alarm/AlarmRingingNow.kt:34,50; A/MainActivity.kt:124. Duplicate callback/test gaps tracked separately as G2-01/02. |
| R-P2-01 | **RESOLVED** | FIX6 separates legacy deletion scope from send consent: S/feature/chat/ChatViewModel.kt:294,530; ST/feature/chat/ChatViewModelTest.kt:1255; AT/Wp6SettingsUiTest.kt:423. |
| R-P2-02 | **RESOLVED** | FIX6 retains retry turn and replaces one saved reply: S/feature/chat/ChatViewModel.kt:249,369,394; S/data/repository/RoomChatHistoryStore.kt:38; ST/feature/chat/ChatViewModelTest.kt:1354,1427. |
| R-P2-03 | **RESOLVED** | FIX7 uses Dialog and restores invoking-item focus: S/feature/corner/ItemDetailSheet.kt:96; S/app/AsaCornerHost.kt:125,226. Reverse traversal/scrim test gap remains G7-02. |
| R-P2-04 | **RESOLVED** | FIX7 waits for settled catalog without timeout and protects pending position: S/app/AsaCornerHost.kt:163,169,212; AT/Wp8RestoreUiTest.kt:93,148,175. |
| R-P2-05 | **RESOLVED** | FIX8 validates reusable content and peak/private-copy allocation: A/tts/ami/PackInstaller.kt:92,556,581; AT/tts/ami/AmiPackTest.kt:843. Remaining UI pause gap is G8-02. |
| R-P2-06 | **RESOLVED** | FIX8 enforces policy at transfer/request/redirect/read and disconnects on change: A/tts/ami/PackTransport.kt:69,75,92; A/tts/ami/AmiVoiceController.kt:402; AT/tts/ami/AmiPackTest.kt:1028,1085,1254. |
| R-P2-07 | **PARTIAL** | FIX9 adds real text layouts and IME/combined panels, but misses positioned descendant containment, header coverage and opened schedule pickers: AT/Wp4HostSupport.kt:393; AT/Wp4ScheduleUiTest.kt:311. |
| WP1-1 JDK fallback | **RESOLVED** | scripts/verify.sh:10 explicitly handles empty JAVA_HOME. |
| WP1-2 common reflection | **RESOLVED** | ST/app/theme/AsaColorContrastTest.kt:288 reads public RippleAlpha. |
| WP1-3 draft/order assertions | **RESOLVED** | AT/AsaComponentsUiTest.kt:329,369 exercises typed draft and ordered geometry (unchanged in range). |
| WP1-4 APK size evidence | **RESOLVED** | docs/KNOWN_ISSUES.md:148 retains before/after size comparison; later ONNX size separately documented. |
| WP1-5 phone inventory/a11y | **WAIVED/DEFERRED** | Same owner waiver as R-P1-03; docs/ACCEPTANCE_UIUX_V2.md:64. |
| WP2-1 profile load retry | **RESOLVED** | S/feature/onboarding/ProfileFormViewModel.kt:58; fallback retry tests retained. |
| WP2-2 early chat during welcome | **RESOLVED** | AT/OnboardingNavigationTest.kt:166 chatRequestDuringWelcome_waitsForHome_thenOpensOnceWithDraft. |
| WP2-3 IME geometry | **RESOLVED** | AT/Wp2WelcomeGoldenTest.kt:130,152 checks controls above keyboard. |
| WP2-4 phone evidence | **WAIVED/DEFERRED** | R-P1-03; emulator evidence remains honestly labeled in docs/KNOWN_ISSUES.md. |
| WP3-1 double announcement | **RESOLVED** | S/feature/home/DialogueBubble.kt:52 suppresses quest live region; Wp8FixesUiTest retained. |
| WP3-2 completed palette | **RESOLVED** | S/feature/quest/QuestRow.kt:78,88 uses success text/check colors in current Clay redesign. |
| WP3-3 fresh-owner real scroll | **RESOLVED** | AT/Wp8RestoreUiTest.kt:68,93 uses a fresh ViewModelStore and real scroll; FIX7 also closes R-P2-04. |
| WP3-4 phone/GPU/TalkBack | **WAIVED/DEFERRED** | R-P1-03; no hardware outcome inferred from host fixtures. |
| WP4-1 Planner write cancellation | **RESOLVED** | S/app/PlannerSectionWrite.kt:14 keeps serialized write NonCancellable; S/app/AppNavGraph.kt:875. |
| WP4-2 consent return/decline restore | **RESOLVED** | S/feature/alarm/AlarmsViewModel.kt:257,507 retains decline page and restore state; existing restored-state tests retained. |
| WP4-3 restored raw-time validation | **RESOLVED** | S/feature/schedule/SchedulePreviewScreen.kt:65,129 derives invalid fields; restoration tests retained. |
| WP4-4 full geometry/text matrix | **PARTIAL** | Planner bar, 411dp IME and local text metrics exist; G9-01/02 still prevent full closure. |
| WP4-5 phone alarm gate | **WAIVED/DEFERRED** | R-P1-03; secure lock screen, Doze, Direct Boot and physical-device matrix stay deferred. |
| Older P3: OFL link | **RESOLVED** | docs/THIRD_PARTY_NOTICES.md:22 uses ../third_party/. |
| Older P3: trailing blank line | **RESOLVED** | d7e475e; no new whitespace error in reviewed Kotlin/XML/shell diff. |
| Later: Asa Coin wording | **RESOLVED** | S/platform/ScriptedCompanionChatGateway.kt:24 says xu; server prompt updated by 5bbedb9. |
| Later: overlay greeting shift | **RESOLVED** | S/feature/overlay/FloatingAsaBubble.kt preserves side anchoring; Wp8FixesUiTest regression retained. KNOWN_ISSUES historical Open P2 sentence is stale. |
| Later: overlay theme mismatch | **OPEN** | Explicitly deferred: A/overlay/OverlayWindowHost.kt:283 still uses system theme; docs/ACCEPTANCE_UIUX_V2.md:58. |
| Later: Windows/Linux goldens | **OPEN** | Portability needs verification; docs/KNOWN_ISSUES.md:286. PNG contents excluded and cross-host comparison not run. |
| Earlier: balance during read errors | **OPEN** | S/app/AsaCornerHost.kt:141 derives balance only from current Content/Empty states; retained equipment has no last-confirmed balance label. Minor presentation limit noted in prior review, not a new mutation defect. |
| Earlier: legacy chat typography | **OPEN** | S/feature/home/HomeScreen.kt:260 still wraps chat in AsaTheme; production/golden agree, but approved V2 font follow-up remains. |
| Earlier: stale greeting issue text | **OPEN** | docs/KNOWN_ISSUES.md:138 still says Open P2 although greeting displacement itself was resolved; historical documentation cleanup only. |
| Earlier: READY size-only re-attestation | **OPEN** | A/tts/ami/PackInstaller.kt:55 checks READY/version/file sizes after installation, not fresh hashes. Existing limitation; later same-size corruption impact needs verification, not a proven breach. |
| G1-01 broad retry catches | **OPEN** | AT/Wp4HostSupport.kt:80 and AT/AlarmFlowUiTest.kt:95 still catch arbitrary click failures; only outer idle catch narrowed. |
| G1-02 FIX1 allowlist overrun | **PARTIAL** | FIX3 explicitly adds ScheduleNavigationTest in fixes plan:84; Wp4HostSupport/AlarmFlowUiTest hardening still lacks explicit retrospective scope accounting. Historical process issue; no code rollback required. |
| G1-03 marker preservation assertion | **OPEN** | AT/tts/ami/AmiPackTest.kt:758 takes snapshot after faulted controller calls, so comparison cannot prove preservation during them. |
| G1-04 WP3 animation/idle timeout | **PARTIAL** | FIX8 adds frame yielding S/feature/home/AsaCharacterStage.kt:264 and AT/Wp3NavigationUiTest.kt:349 unbounded-idle regression. Current historical golden timeout not rerun; needs verification. |
| G1-05 WP4 landscape/IME idle timeout | **PARTIAL** | Same FIX8 frame change plus expanded AT/Wp4AlarmGoldenTest.kt:127 assertions. No fresh execution; needs verification. |
| G2-01 queued A→B→A launches | **OPEN** | A/MainActivity.kt:150,159 compares only target/current, with no offer generation or callback invalidation on pause. |
| G2-02 actual overlap dismissal test | **OPEN** | AT/alarm/AlarmRingingNowTest.kt:119,132 directly clears tracker; no real service/dismiss path. |
| G3/G5 OptionalProfile idle flake | **OPEN** | AT/OptionalProfileUiTest.kt:46 remains unchanged; FIX8 frame yielding may help but stabilization needs verification. One shared item, both final gates covered. |
| G4-01 empty-draft Settings case | **OPEN** | AT/Wp6SettingsUiTest.kt:308 covers retained draft only; direct empty-draft real navigation case absent. |
| G6-01 teardown suppression | **OPEN** | AT/fixtures/TestAsaLifeApplication.kt:138,143 swallows closed-pool errors and resets looper; HostSqliteDriver does not remove suppression. |
| G6-02 P3 floor 535/478 | **PARTIAL** | scripts/verify.sh:309,311 is 533/505: app minimum overtaken, shared requested increase absent; latest required 554/523 also unmet. |
| G6-03 weekend-grid wait | **RESOLVED** | AT/Wp4ScheduleUiTest.kt:96 waits for schedule_event_sat_SATURDAY, introduced 1586a6d. |
| G6-04 goAsync test delivery | **OPEN** | AT/alarm/AlarmBootTest.kt:249 calls onReceive directly; A/alarm/AlarmEventReceiver.kt:17,22 assumes framework PendingResult. |
| G7-01 app floor 482 | **RESOLVED** | scripts/verify.sh:311 now 505 ≥482; current aggregate shortfall tracked separately. |
| G7-02 reverse focus/scrim test | **OPEN** | AT/Wp5CornerNavigationTest.kt:250 checks movement only when !shift; tab-coordinate test tolerates either dismissal outcome instead of dedicated scrim assertion. |
| G8-01 app floor 503 | **RESOLVED** | scripts/verify.sh:311 now 505 ≥503; owner/current 523 still requires correction. |
| G8-02 zero-byte normal pause | **OPEN** | A/tts/ami/AmiVoiceController.kt:481 loses PAUSED when incoming=0 and policy recovery calls publish; fresh Download remains possible. |
| G8-03 P3 stale Wi-Fi snapshot | **OPEN** | A/tts/ami/AmiVoiceController.kt:394 evaluates connectivity/free space before hashing retained bytes at :399. |
| G8-04 real-height paused settings | **OPEN** | AT/AmiVoiceSettingsThemeTest.kt:379 uses h1400dp; no 360×640/411×891 pause matrix. |
| G9-01 positioned text/header coverage | **OPEN** | AT/Wp4HostSupport.kt:393 checks metrics against text constraints, not positioned descendants/control content or header intersections. |
| G9-02 schedule picker/weekdays matrix | **OPEN** | AT/Wp4ScheduleUiTest.kt:311 checks closed time selectors/preset, without opening both pickers or all weekday controls in this matrix. |
| G9-03 cramped chat reset | **OPEN** | S/feature/home/ChatSheet.kt:175,313 latches true; no reset on larger viewport/IME hiding. |
| G9-04 database seam allowlist | **OPEN** | shared/src/androidMain/kotlin/io/github/tavantuan24/asalife/data/local/AndroidDatabaseFactory.kt:38 adds driver injection outside FIX9 layout exception; plan:264 lacks extension. Defaults stay BundledSQLiteDriver. |

## FIX1–FIX9 compliance

“Met” means the source behavior and meaningful regression exist on inspection; it is not a new test pass. Device clauses are excluded by the owner waiver. Final gate round names above are the evidence boundary.

| Fix / acceptance criteria | Status | Current evidence and remaining limit |
| --- | --- | --- |
| FIX1 — typed storage failures, normal/fast recovery, old installation intact, retry | **MET** | PackInstaller installation-wide boundary/rollback; controller STORAGE state; assembly/metadata/READY fault tests and retry/theme tests. G1-03 weak marker assertion remains; no new uncaught installer I/O path established. |
| FIX2 — active-session collection, foreground observation, safe posted launch, no duplicates, stop all overlaps | **PARTIAL** | Tracker preserves A on clear B; Main observes resumed changes; service/activity clear occurrence identity. F-P2-01 violates queued deduplication; F-P1-01 exposes stale UI/service occurrence ownership beyond tracker checks. End-to-end concurrent dismissal coverage is still absent. Original R-P1-05 is resolved. |
| FIX3 — prompt stop, no in-use release, fresh playback, stale generation/system handoff rejected | **MET** | AndroidPcmPlayer writer/ownership separation, deferred release and selector/system-TTS epoch checks; latch-based concurrency regressions. Phone latency stays waived, not failed. |
| FIX4 — Settings enable-only, explicit send once, decline/draft preservation | **MET** | Separate Settings acceptance; real retained-Home-VM navigation regression and explicit-send common tests. Empty-draft direct navigation case remains G4-01. |
| FIX5 — ordered durable privacy state, load/save/retry feedback, conservative dispatch/cancellation | **MET** | Desired/confirmed model with mutex, Room preference transaction and held/read/write/recreation tests. Unrelated ordinary transcript persistence remains F-P0-01. |
| FIX6 — legacy delete without new sending consent; retry original fallback turn, preserve history/next draft | **MET** | Legacy scope known/resolution state, migration flag/identity coverage, one-row transactional fallback replacement and production gateway failure tests. Ordinary append/clear failure handling is still F-P0-01. |
| FIX7 — genuine modal/focus return; >5s/error/shorter catalog restore; deliberate scroll wins | **MET** | Dialog, restored-item requester, catalog-settled pending restoration and fresh-owner tests. Reverse movement/scrim assertions remain G7-02; hardware traversal is waived. |
| FIX8 — validated remaining peak space; Wi-Fi enforced across requests/redirects/read/retry; retained resume/fallback | **PARTIAL** | Core disk accounting, hard-link protection and active transfer policy are implemented with small fake-pack tests. F-P2-02 loses zero-byte PAUSED; F-P3-01 can stale admission copy; real-height paused UI coverage remains incomplete. |
| FIX9 — full operational text/geometry, 360/411dp 200%, IME, landscape, combined bubble/panel | **PARTIAL** | Expanded Planner/editor/ringing/consent/Corner/chat/overlay assertions and nonvacuous text-layout requirement exist. F-P2-07 remains; F-P2-03 is a new layout-recovery defect. Acceptance's full host-closure claim is stronger than these checks. |

## Whole-app assessment and verification limits

**Data/migrations:** current schema is **20**, not the old plan's 15. Migrations 15→16→17→18→19→20 only add personal goal, nudge frequency, focus session, challenge flag and reminder lead columns with compatible defaults; all are registered at `shared/src/androidMain/kotlin/io/github/tavantuan24/asalife/data/local/AndroidDatabaseFactory.kt:53`. Per-step schema/preservation tests and existing old-version-to-current tests are present. No destructive fallback or new economy-table rewrite was found. Purchase debit/grant, food receipts and daily rewards retain their transaction/idempotency boundaries; the extra outfit gift is idempotent. Backup is scoped to the database/WAL/SHM; voice packs/preferences and device-protected alarm journal are excluded. Transfer intentionally shares the chat install identity, documented at `docs/KNOWN_ISSUES.md:275`.

**Alarms/voice/overlay:** current source contains exact/inexact fallback, notification-only ringing fallback, timeout/snooze, boot/time-change re-arming and device-protected generic ringing data. FIX2 preserves the active-session collection, but F-P1-01 leaves UI/service occurrence ownership unsafe; F-P2-01 also permits redundant launch. F-P2-11 leaves schedule reminders stale after a background-started process enters the UI. Model publication checks embedded part/final hashes and protects replacement; same-size corruption of an already READY pack is not re-attested by `verifiedInstalled()`, an existing limitation rather than a newly demonstrated security breach. Overlay remains explicitly enabled with permission checks/revocation and in-app fallback; it does not start from boot and follows the system theme by documented deferral. Native ONNX/GPU execution, alarm delivery timing and real interaction remain outside static proof.

**UI/a11y:** shared controls declare 48dp minima, selected/owned/done states have text/glyph/border cues, and contrast tests cover light/dark text/status/control pairs at 4.5:1 and meaningful graphics at 3:1. No new numerical contrast failure was established. The grid is the verified target-size exception; text containment/IME recovery limits are listed above. Chat deliberately retains the legacy AsaTheme typography; its production and golden fixture agree. Vietnamese consent, offline/fallback, Hide/Stop and xu copy remain concrete; no new copy defect beyond recovery-state descriptions was verified.

**Tests/goldens:** 824 tracked files under `androidApp/src/test/screenshots`, including 193 `wp4`, 196 `wp5`, 56 `wp6` and 48 `wp7` PNG paths. Required FIX behavioral methods exist, including held preference writes, storage faults, audio generations, delayed restore and policy transitions. Time-policy tests use explicit instants/zones or injected clocks. Existing real-time host polling and idle flakes are not certified stable by a static read; the historical failures remain qualified in the carry table. Final FIX9 gate reports 554 shared/523 app, zero failures/errors/skips and 824 unchanged comparisons per zone; **this review did not inspect/reproduce those JUnit runs or image pixels**. Actual floor checks contradict treating those discovered totals as enforced minima.

## Security checklist

PASS below is bounded source-level evidence, not APK/runtime certification.

| Check | Result | Evidence / limit |
| --- | --- | --- |
| No app API keys or API-key entry | **PASS (static)** | BuildConfig contains flags/backend URL; release URL is empty (`androidApp/build.gradle.kts:68`). No key-entry UI; provider credentials are server environment inputs. |
| No committed signing credentials / recognizable secrets | **PASS (bounded scan)** | Tracked signing/private-key filename/history checks and filename-only recognizable-token/private-key scans of Android/shared/server across all 172 reviewed revisions returned no matches. No secret values printed; entropy/binary audit and external credential stores excluded. |
| Release signing configuration | **PASS (static)** | `androidApp/build.gradle.kts:120` loads external properties when present; no embedded passwords or committed keystore found. Actual signing/installed APK not checked. |
| No AccessibilityService / no USE_EXACT_ALARM | **PASS** | No implementation or declaration in production source/manifests. |
| Overlay explicit consent and fallback | **PASS (static)** | Default off, special-permission consent, recheck/revocation, Hide/Stop and in-app routes; no boot auto-start. Phone/OEM behavior waived. |
| Exact alarm explicit consent and fallback | **PASS (static)** | SCHEDULE_EXACT_ALARM consent/system grant paths; inexact/notification fallback and honest denied-alert warning retained. Focus/reminder scheduling uses available grant and inexact fallback. Delivery reliability waived. |
| Manifest permissions/components | **PASS (static)** | Network for optional backend/model; boot/alarm/full-screen/wake/vibrate/media FGS for alarms; special-use FGS/overlay for opt-in sprite. Non-launcher app components non-exported. Database backup is deliberately enabled and scoped. |
| Release HTTPS / server exposure | **PASS for disabled release backend** | Release cleartext disabled; debug exceptions remain development-only. Server lacks production auth/TLS as already documented (`server/README.md:7`); enabling/deploying online is not cleared by this review. |
| Model integrity and download policy | **PASS at publication (static), recovery notes** | Embedded HTTPS sources, safe names and SHA-256 for parts/final files; per-request/redirect/read Wi-Fi policy. Post-install re-attestation/runtime need verification; F-P2-02/F-P3-01 affect state recovery. |
| Durable chat consent / legacy deletion scope | **PASS (static)** | FIX4–FIX6 enforce explicit intent, ordered durable consent and independent historic deletion scope. |
| Ringing occurrence/control safety | **FAIL** | F-P1-01: reused activity ignores new occurrence; stale commands can stop current audio before occurrence validation. |
| Recoverable local mutation failures | **FAIL** | F-P0-01: ordinary transcript insertion/deletion can escape uncaught and consume a draft before persistence. |
| Physical-device / IME / TalkBack / study evidence | **WAIVED/DEFERRED** | R-P1-03, FIX10–12/WP8. It is not a failed security check or a NO-GO reason. |

Implementation follow-up: [UIUX_V2_FIXES2_PLAN.md](../plans/UIUX_V2_FIXES2_PLAN.md).


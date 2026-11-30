# UI/UX V2 fixes for xai/grok-4.7

Baseline: `02dfa62b54fd40549590ef037c89e828b4890fa7`, reviewed 2026-11-13 UTC. Implementer: **xai/grok-4.7**. Authority: [review](../reviews/UIUX_V2_WP5-8_REVIEW.md), approved V2/WP plans and owner decisions. This document is an implementation plan; no source edits or verification runs were performed by its author.

## Global constraints and workflow

- No API keys in app/repo, no API-key UI, no AccessibilityService, no `USE_EXACT_ALARM`. Keep overlay and `SCHEDULE_EXACT_ALARM` explicitly consented, optional, and usable with documented fallbacks. Keep release chat/phrase interpretation disabled until their existing auth/TLS/operational gates are satisfied.
- Never print/commit credentials, keystores, signing properties or tokens. Keep private deployment and release policies. Do not deploy the server or create a GitHub Release for these fixes.
- Keep schema15, ledger/idempotency keys, item IDs/prices, slots, gifts/rewards and saved user data intact. Do not use destructive migration, clear a database, change a transaction contract, or overwrite a saved renderer preference to fix presentation.
- Preserve current floors **shared ≥478 / app ≥419**, every existing required test, zero failures/errors/skips, golden tolerances and font hashes. Append each new `Class|method` to `scripts/required-tests.txt`; raise floors by actual additional discovered methods after a successful run. Do not count loop iterations or PNGs as methods.
- Verification command for **every FIX PR** is **`bash scripts/verify.sh`**, covering **UTC, Asia/Saigon, America/Los_Angeles**. Keep zone archives and actual counts. The checkout had an active verifier during review: wait for it to finish before starting any Gradle/verifier command, and never run conflicting builds concurrently. Targeted tests may precede the full verifier after that run ends.
- Do not blindly record goldens, increase tolerance, or update unrelated screenshots. Check changed images at real 360×640/411×891 sizes, both themes and 200% text; retain short-landscape/IME cases. Test-only behavior fixes normally need no re-recording.
- Work in the priority order below. Each FIX is one bounded session, a branch **`uiux/fixN`**, and its own PR, based on the latest integrated predecessor. Touch only listed files plus the common verification manifest/floors when adding tests. Do not refactor unrelated code or introduce a framework/dependency for these fixes.
- FIX10–FIX12 require actual hardware/people. The model prepares/runs what the environment permits and records supplied observations; it must never replace missing evidence with host tests or invented passes. If an owner session cannot occur, the evidence PR can record the open matrix, but **R-P1-03 remains OPEN and final acceptance stays PENDING**. New failures get concrete regressions/follow-up fixes before acceptance.

## FIX1 — Handle installation-wide storage faults

**Branch/PR:** `uiux/fix1`. **Goal:** recover from file I/O failure without an uncaught download coroutine or damage to an existing voice installation. **Finding:** R-P0-01.

**Exact files:**

- `androidApp/src/main/kotlin/io/github/tavantuan24/asalife/tts/ami/PackInstaller.kt`
- `androidApp/src/main/kotlin/io/github/tavantuan24/asalife/tts/ami/AmiVoiceController.kt`
- `shared/src/commonMain/kotlin/io/github/tavantuan24/asalife/feature/settings/AmiVoiceSettings.kt`
- `shared/src/commonMain/kotlin/io/github/tavantuan24/asalife/feature/settings/AmiVoiceSettingsSection.kt`
- `shared/src/commonMain/composeResources/values/strings.xml`
- `androidApp/src/test/kotlin/io/github/tavantuan24/asalife/tts/ami/AmiPackTest.kt`
- `androidApp/src/test/kotlin/io/github/tavantuan24/asalife/AmiVoiceSettingsThemeTest.kt`

**Implementation:**

1. Trace normal and fast `install()` callers. Put all installation file I/O—including seeding, assembly, hashing, part metadata, READY and publication—inside a typed I/O failure boundary. Preserve explicit pause/cancel outcomes; do not swallow cancellation or programmer errors with a blanket `Throwable` catch.
2. Return `InstallResult.Failed` for storage faults. Add one storage-specific problem/copy (“Chưa lưu được gói giọng. Kiểm tra dung lượng rồi thử lại.”) instead of labelling a local write failure as a network outage. Both jobs must leave DOWNLOADING/VERIFYING and publish FAILED.
3. Keep verified old installation/backup until new publication is complete. On a publication failure restore the old installation and remove only unusable new state. Do not let a secondary snapshot/marker read error escape while rendering the failure state.
4. Make failure injection portable with temporary-path obstructions or one narrow file-write seam; chmod-only fixtures are unreliable when tests run as root. Do not change checksum requirements or download URLs.

**Tests:** extend `AmiPackTest` with `assemblyWriteFailure_reportsFailedAndPreservesInstall`, `partMetadataWriteFailure_reportsFailedAndPreservesInstall`, `readyMarkerWriteFailure_reportsFailedAndPreservesInstall`, and `controller_installIoFailure_reportsFailedForNormalAndFastPacks`. Assert the returned/state error, no uncaught exception and byte-identical old installed files. Extend `AmiVoiceSettingsThemeTest` with `storageFailure_showsRetryableExplanation` to assert readable copy under the app theme. No new golden is necessary unless the rendered error specimen changes; review only that specimen if re-recorded.

**Acceptance:** every injected I/O failure yields FAILED; normal and fast paths are covered; old pack remains selectable/readable; no half-installed READY directory is accepted; retry can finish after the obstruction is removed.

**Risks:** publication rollback and test injection can accidentally delete good data. Assert previous installed bytes/version before and after every failure stage; retain existing failed-replacement tests.

**Verify:** `bash scripts/verify.sh`.

## FIX2 — Keep every ringing alarm reachable

**Branch/PR:** `uiux/fix2`. **Goal:** show controls for active audio, including overlapping alarms and rings that begin while the app is already visible. **Finding:** R-P1-05; also closes its explicitly preexisting foreground gap.

**Exact files:**

- `androidApp/src/main/kotlin/io/github/tavantuan24/asalife/alarm/AlarmRingingNow.kt`
- `androidApp/src/main/kotlin/io/github/tavantuan24/asalife/alarm/AlarmRingService.kt`
- `androidApp/src/main/kotlin/io/github/tavantuan24/asalife/alarm/AlarmRingingActivity.kt`
- `androidApp/src/main/kotlin/io/github/tavantuan24/asalife/MainActivity.kt`
- `androidApp/src/test/kotlin/io/github/tavantuan24/asalife/alarm/AlarmRingingNowTest.kt`
- `docs/alarms.md`

**Implementation:**

1. Replace the single volatile pointer with a small synchronized active-session collection and an observable current-session flow. Identify sessions with alarm ID and scheduled time. Set/update one session without forgetting others; clearing a stale session must not clear a newer occurrence. Choose the newest remaining active session deterministically.
2. Publish set/clear only alongside the service's real start/stop paths; clear all on service destruction. Preserve Direct Boot privacy and storage separation. Do not add labels to this tracker or read Room before unlock.
3. Observe changes while Main is RESUMED. Keep the launch posted until after resume; check lifecycle/activity validity at execution and suppress duplicate launches of the same session. Observe rings beginning after the initial resume as well as rings already active on entry.
4. On B dismissal while A continues, return to controls for A through the current-session path. Keep notifications, snooze/reward/timeout behavior unchanged. Document the fallback precisely.

**Tests:** extend `AlarmRingingNowTest` with `clearingLatestRing_restoresEarlierActiveRing`, `clearingStaleOccurrence_keepsNewerSession`, `ringStartingAfterResume_opensRingingScreen`, `sameActiveSession_doesNotLaunchTwice`, and `dismissingLatestOfTwoRings_keepsEarlierControlsReachable`. Use queued lifecycle/looper control, not sleeps; assert exact alarm ID/scheduledAt and activity launch counts. Keep existing no-ring and wrong-alarm-clear tests. No pixel changes/goldens expected.

**Acceptance:** A→B→clear B leaves current A; clear A finally leaves none; an already resumed Main opens controls for a new ring once; no launch occurs after Main stops or with no ring; notifications-denied testing can stop every concurrent ringer.

**Risks:** lifecycle reentrancy (the earlier API37 crash), stale clears and repeated activity launches. Complete API37 posted-launch and secure lock-screen checks in FIX10; do not move the launch back into `onStart`.

**Verify:** `bash scripts/verify.sh`.

## FIX3 — Interrupt PCM playback without blocking the UI

**Branch/PR:** `uiux/fix3`. **Goal:** stop reading immediately without waiting for a blocking audio write. **Finding:** R-P1-04.

**Exact files:**

- `androidApp/src/main/kotlin/io/github/tavantuan24/asalife/tts/ami/AndroidPcmPlayer.kt`
- `androidApp/src/main/kotlin/io/github/tavantuan24/asalife/tts/ami/SelectingSpeechEngine.kt`
- `androidApp/src/test/kotlin/io/github/tavantuan24/asalife/tts/ami/AndroidPcmPlayerTest.kt` (new)
- `androidApp/src/test/kotlin/io/github/tavantuan24/asalife/tts/ami/SelectingSpeechEngineTest.kt`

**Allowlist extensions.** Stopping system speech, and keeping host tests able to idle, required these paths in addition to the four above. They are part of this FIX. `scripts/required-tests.txt` and `scripts/verify.sh` stay the shared verification manifest; floors only move up.

- `androidApp/src/main/kotlin/io/github/tavantuan24/asalife/tts/AndroidSpeechEngine.kt` — reject a system utterance at enqueue when the selector already stopped it, including when stop returns before the engine captures an epoch
- `androidApp/src/main/kotlin/io/github/tavantuan24/asalife/tts/ami/AmiSpeechPipeline.kt` — write PCM with the generation captured for that utterance
- `androidApp/src/test/kotlin/io/github/tavantuan24/asalife/tts/AndroidSpeechEngineTest.kt`
- `androidApp/src/test/kotlin/io/github/tavantuan24/asalife/fixtures/PausedCharacterMotion.kt` — animator scale 0 so a Home frame cannot block Robolectric idle. Schedule navigation, alarm ringing, restore, and nudge chat run under that rule and therefore cover reduced motion; motion-on navigation stays in `NavigationTest` and `Wp3NavigationUiTest`
- `androidApp/src/test/kotlin/io/github/tavantuan24/asalife/ScheduleNavigationTest.kt`
- `androidApp/src/test/kotlin/io/github/tavantuan24/asalife/Wp8RestoreUiTest.kt`
- `androidApp/src/test/kotlin/io/github/tavantuan24/asalife/alarm/AlarmRingingNowTest.kt`
- `androidApp/src/test/kotlin/io/github/tavantuan24/asalife/nudge/NudgeChatIntentTest.kt`

**Implementation:**

1. Keep track ownership/state under a short lock; do not hold it throughout blocking `AudioTrack.write`. Use a generation/active-writer flag so stop invalidates queued writes and the writer exits cooperatively.
2. Let stop pause/flush the active track promptly to interrupt blocked output. Defer native track release until its writer has exited; never call write on a released track. Keep stop safe/idempotent during creation, rate changes and replacement.
3. Ensure stop reaches system TTS too and prevents queued sentences from reviving old playback. Retain `ExclusiveEngine`'s ONNX serialization; this is an audio-output fix, not an engine redesign.

**Tests:** new `AndroidPcmPlayerTest.stop_interruptsBlockedWrite`, `stop_doesNotReleaseTrackUntilWriterExits`, and `newPlayback_afterStop_usesFreshTrack`. Use latches/barriers or a narrow injected audio-track adapter/shadow: the fake write waits for pause, and assertions establish ordering without real audio or arbitrary sleeps. Extend `SelectingSpeechEngineTest` with `stop_cancelsQueuedAudioAndReturnsBeforeWriterDrain`. Add `AndroidSpeechEngineTest.stop_duringSystemVoiceHandoff_doesNotEnqueue` and `stop_duringFallbackHandoff_doesNotEnqueue`: hold each handoff until `stop()` returns, then assert the retired utterance is not enqueued and the next one is. No goldens.

**Acceptance:** stop returns before the test permits the old write to finish; pause/flush occurs; release occurs once after writer exit; new playback works; closing chat during phone speech stops it without a visible UI freeze.

**Risks:** use-after-release, old generation restarting after stop, or moving a long wait to another UI cleanup call. Assert ownership/order; do not treat moving `stop()` wholesale to an unjoined coroutine as sufficient.

**Verify:** `bash scripts/verify.sh`.

## FIX4 — Separate online enablement from sending a draft

**Branch/PR:** `uiux/fix4`. **Goal:** Settings changes never transmit a retained chat draft. **Finding:** R-P1-01.

**Exact files:**

- `shared/src/commonMain/kotlin/io/github/tavantuan24/asalife/feature/chat/ChatViewModel.kt`
- `shared/src/commonMain/kotlin/io/github/tavantuan24/asalife/feature/chat/ChatPanelState.kt`
- `shared/src/commonMain/kotlin/io/github/tavantuan24/asalife/app/AppNavGraph.kt`
- `shared/src/commonMain/kotlin/io/github/tavantuan24/asalife/feature/home/ChatSheet.kt`
- `shared/src/commonMain/kotlin/io/github/tavantuan24/asalife/feature/settings/SettingsScreen.kt`
- `shared/src/commonTest/kotlin/io/github/tavantuan24/asalife/feature/chat/ChatViewModelTest.kt`
- `androidApp/src/test/kotlin/io/github/tavantuan24/asalife/Wp6SettingsUiTest.kt`

**Implementation:**

1. Give `requestOnline` an explicit send-after-consent intent (or separate two narrowly named methods). Settings always requests enable-only. Never infer send intent from a nonblank draft.
2. If preserving chat's explicit “Đồng ý và gửi” flow, only the chat action passes send intent and its button must match it. Otherwise require Gửi after enablement in both paths and update the one affected expectation/copy. Preserve offline plain-send behavior.
3. Clear pending send intent on decline/dismiss; never send on settings acceptance, opening chat, reopening a prompt or process restoration. Leave retained draft/history untouched until an actual send.

**Tests:** add `ChatViewModelTest.enablingOnlineFromSettings_keepsDraftAndDoesNotSend` and `ChatViewModelTest.explicitConsentAndSend_sendsExactlyOnce`. Extend `Wp6SettingsUiTest` with `onlineConsent_withRetainedChatDraft_doesNotSend`: navigate through the real Home chat, type without sending, close, enable online in Settings, accept, then reopen chat. Assert zero gateway calls, unchanged draft/transcript and correct consent state. Keep current offline/legacy-consent tests; do not weaken them to hide a new auto-send. Update only the consent golden if its intentional CTA changes.

**Acceptance:** Settings acceptance makes zero network calls with/without a draft; explicit send makes exactly one; decline leaves offline and preserves draft; release still exposes no online control.

**Risks:** accidentally disabling legitimate explicit send or retaining a stale send intent across entry points. Exercise chat→Settings→chat with the same Home-scoped VM.

**Verify:** `bash scripts/verify.sh`.

## FIX5 — Make privacy preference state truthful and ordered

**Branch/PR:** `uiux/fix5`, after FIX4. **Goal:** no late load or failed write silently changes the user's effective/durable privacy choice. **Finding:** R-P1-02.

**Exact files:**

- `shared/src/commonMain/kotlin/io/github/tavantuan24/asalife/feature/chat/ChatViewModel.kt`
- `shared/src/commonMain/kotlin/io/github/tavantuan24/asalife/feature/chat/ChatPanelState.kt`
- `shared/src/commonMain/kotlin/io/github/tavantuan24/asalife/data/repository/RoomChatHistoryStore.kt`
- `shared/src/commonMain/kotlin/io/github/tavantuan24/asalife/feature/settings/SettingsScreen.kt`
- `shared/src/commonMain/kotlin/io/github/tavantuan24/asalife/feature/home/ChatSheet.kt`
- `shared/src/commonMain/kotlin/io/github/tavantuan24/asalife/app/AppNavGraph.kt`
- `shared/src/commonMain/composeResources/values/strings.xml`
- `shared/src/commonTest/kotlin/io/github/tavantuan24/asalife/feature/chat/ChatViewModelTest.kt`
- `shared/src/androidHostTest/kotlin/io/github/tavantuan24/asalife/data/repository/ChatPreferencesStoreTest.kt`
- `androidApp/src/test/kotlin/io/github/tavantuan24/asalife/Wp6SettingsUiTest.kt`

**Implementation:**

1. Introduce explicit preferences-loading/saving/error state. Keep online/share controls unavailable until the initial snapshot is loaded; a late read must not overwrite a later accepted intent.
2. Serialize read-modify-write operations in invocation order, applying changes to the latest desired preferences rather than writing independently captured whole snapshots. Do not regress offline/consent defaults or treat the legacy flag as new sending consent.
3. Publish saved state only after confirmation. For an unresolved opt-out, keep effective sending/sharing conservative, clearly show that saving failed and offer retry. Never silently present an unpersisted value as durable. Recreate from actual stored state rather than a fabricated success.
4. Propagate `CancellationException`; handle storage errors with visible feedback. When offline or profile sharing is turned off before dispatch, re-evaluate the current permitted context immediately before the gateway call. Do not reinterpret an earlier local-only draft as permission to send it online.

**Tests:** add `ChatViewModelTest.preferenceLoad_doesNotOverwriteLaterIntent`, `preferenceWrites_preserveLatestOnlineAndShareChoices`, `failedPrivacyOptOut_isVisibleAndKeepsSendingConservative`, `failedConsentWrite_doesNotSendUntilSaved`, and `profileOptOutBeforeDispatch_omitsOptionalFields`. Add `ChatPreferencesStoreTest.savedPrivacyChoice_survivesNewStoreAndViewModel` with a real file DB. Add `Wp6SettingsUiTest.failedChatPreferenceSave_showsUnsavedStateAndRetry`. Hold reads/writes with deferreds and explicitly control failure/release order. No broad golden refresh; add one error-state fixture only if needed for visible copy.

**Acceptance:** a failed save has visible error/retry and no false success; last successful desired choice survives recreation; held reads cannot undo it; failed/unconfirmed consent never authorizes a gateway call; optional fields stay omitted while opt-out is unresolved.

**Risks:** whole-snapshot writes losing unrelated toggles, keeping the UI permanently loading after a read error, and consent being applied before storage. Keep offline chat usable throughout and allow preference load retry.

**Verify:** `bash scripts/verify.sh`.

## FIX6 — Restore legacy delete scope and real fallback retry

**Branch/PR:** `uiux/fix6`, after FIX5. **Goal:** allow historical server-data deletion without new send consent and provide the recovery promised by online fallback copy. **Findings:** R-P2-01, R-P2-02.

**Exact files:**

- `shared/src/commonMain/kotlin/io/github/tavantuan24/asalife/feature/chat/ChatViewModel.kt`
- `shared/src/commonMain/kotlin/io/github/tavantuan24/asalife/feature/chat/ChatPanelState.kt`
- `shared/src/commonMain/kotlin/io/github/tavantuan24/asalife/feature/settings/SettingsScreen.kt`
- `shared/src/commonMain/kotlin/io/github/tavantuan24/asalife/feature/home/ChatSheet.kt`
- `shared/src/commonMain/kotlin/io/github/tavantuan24/asalife/app/AppNavGraph.kt`
- `shared/src/commonTest/kotlin/io/github/tavantuan24/asalife/feature/chat/ChatViewModelTest.kt`
- `shared/src/androidHostTest/kotlin/io/github/tavantuan24/asalife/data/local/Migration14To15Test.kt`
- `androidApp/src/test/kotlin/io/github/tavantuan24/asalife/Wp6SettingsUiTest.kt`
- `androidApp/src/test/kotlin/io/github/tavantuan24/asalife/Wp6ChatUiTest.kt`

**Implementation:**

1. Derive a separate `serverHistoryMayExist` value from previous consent versions or legacy `privacyAccepted`, with the configured backend's availability. Use it for delete confirmation/outcomes; never use it to enable sending. Keep schema15/defaults and existing install ID unchanged.
2. For an offline-only build that may retain historical remote data, state the local scope honestly; do not claim to have deleted unavailable server data. For a configured build, allow delete even while current mode is offline and new consent is absent.
3. Retain the original user-turn identity when an online attempt yields a scripted fallback. Expose Thử lại, retry that user message, and replace/update the same turn's fallback result rather than append duplicate user or assistant fallback entries. Preserve any next-message draft.
4. Make retry single-flight, including repeated failure; honor a subsequent offline choice and existing stop/delete cancellation behavior.

**Tests:** add `Migration14To15Test.legacyChatIdentityAndConsent_surviveWithoutNewSendConsent` (old install ID and flag survive, new version remains zero); `ChatViewModelTest.legacyConsent_allowsRemoteDeleteWithoutEnablingOnline`; `legacyRemoteDeleteFailure_reportsLocalOnlyCompletionAndRemoteFailure`; `onlineFallbackRetry_keepsOneUserTurnAndNextDraft`; and `onlineFallbackRetry_thenSuccess_replacesFallbackForSameTurn`. Add `Wp6SettingsUiTest.legacyServerHistory_isMentionedAndDeletedWithoutNewConsent` and `Wp6ChatUiTest.onlineFallback_showsWorkingRetry`. Use the real backend gateway with a failing fake HTTP response plus normal scripted fallback, not two deliberately failing gateways. Update only fallback/delete specimens if their pixels change.

**Acceptance:** upgraded users can delete remote history without agreeing to send; failed deletion never claims full success; fresh offline-only users make no remote calls; fallback retry is actionable, single-flight and preserves one user line plus the next draft.

**Risks:** accidentally treating legacy consent as current send permission, deleting the wrong install's history, or resending the fallback assistant as the user message. Assert the exact install ID/message and unchanged consent version.

**Verify:** `bash scripts/verify.sh`.

## FIX7 — Complete Corner modality and delayed restoration

**Branch/PR:** `uiux/fix7`. **Goal:** the details sheet contains app interaction/focus, and saved scroll survives slow reloads. **Findings:** R-P2-03, R-P2-04.

**Exact files:**

- `shared/src/commonMain/kotlin/io/github/tavantuan24/asalife/feature/corner/ItemDetailSheet.kt`
- `shared/src/commonMain/kotlin/io/github/tavantuan24/asalife/app/AsaCornerHost.kt`
- `shared/src/commonMain/kotlin/io/github/tavantuan24/asalife/app/AppNavGraph.kt`
- `androidApp/src/test/kotlin/io/github/tavantuan24/asalife/Wp5CornerNavigationTest.kt`
- `androidApp/src/test/kotlin/io/github/tavantuan24/asalife/Wp5CornerUiTest.kt`
- `androidApp/src/test/kotlin/io/github/tavantuan24/asalife/Wp8RestoreUiTest.kt`
- `androidApp/src/test/kotlin/io/github/tavantuan24/asalife/Wp5CornerGoldenTest.kt`

**Implementation:**

1. Host details in a genuine modal window (`Dialog` or the project's existing modal pattern), covering the Scaffold bottom bar as well as the Corner list. Retain visible close, outside/back dismissal, scrollable body and accessible action footer with correct insets.
2. Set initial focus to the modal heading/close action and restore the invoking item's focus after dismissal. Keep keyboard traversal within the window; avoid merely hiding the underlying list semantics. Preserve purchase feedback/locks and restored detail ID.
3. Remove the five-second success timeout from restoration. Keep a pending saved index/offset while content is loading. Apply it once matching content is available; if settled content is shorter, clamp deliberately then. Cancel restoration when the user actually scrolls, not when a loading layout clamps itself.
4. Do not persist the temporary loading/clamped zero over the pending position. Preserve independent section/category positions and stable row keys.

**Tests:** add `Wp5CornerNavigationTest.detailsModal_blocksTabsAndTrapsFocus` using the real app/Scaffold, including physical tab-coordinate taps, Tab/Shift-Tab traversal and focus restoration; strengthen `Wp5CornerUiTest` close/footer geometry with modal-window coordinates. Add `Wp8RestoreUiTest.slowCatalogRestore_keepsSavedIndexAndOffset`, holding rows for more than 5,000 virtual ms with a fresh owner; assert the saved value stays intact before release. Add `userScrollDuringRestore_winsWithoutLaterJump` and `shorterSettledCatalog_clampsRestoredPositionOnce`. Keep the existing fast-load restore test. Re-record only affected `wp5_detail_*`, buying/pending/result sheet images if the real modal's scrim/insets alter them; review both widths/themes/200%.

**Acceptance:** tapping the visible tab area cannot navigate while modal is open; focus stays within it and returns on close; Back closes details first; a >5s reload restores original nonzero position; a deliberate user scroll wins; no mutation is replayed on restore.

**Risks:** dialog-window bounds changing old screenshot helpers, focus restoration to a lazy item no longer composed, and retry/restore effects fighting user scroll. Test with both restored and manually opened details.

**Verify:** `bash scripts/verify.sh`.

## FIX8 — Enforce Wi-Fi policy and resume disk accounting

**Branch/PR:** `uiux/fix8`, after FIX1. **Goal:** keep resumable downloads usable and honor the user's network restriction for the whole job. **Findings:** R-P2-05, R-P2-06.

**Exact files:**

- `androidApp/src/main/kotlin/io/github/tavantuan24/asalife/tts/ami/AmiVoiceController.kt`
- `androidApp/src/main/kotlin/io/github/tavantuan24/asalife/tts/ami/PackInstaller.kt`
- `androidApp/src/main/kotlin/io/github/tavantuan24/asalife/tts/ami/PackTransport.kt`
- `shared/src/commonMain/kotlin/io/github/tavantuan24/asalife/feature/settings/AmiVoiceSettings.kt`
- `shared/src/commonMain/kotlin/io/github/tavantuan24/asalife/feature/settings/AmiVoiceSettingsSection.kt`
- `shared/src/commonMain/composeResources/values/strings.xml`
- `androidApp/src/test/kotlin/io/github/tavantuan24/asalife/tts/ami/AmiPackTest.kt`
- `androidApp/src/test/kotlin/io/github/tavantuan24/asalife/AmiVoiceSettingsThemeTest.kt`
- `docs/ami-offline-voice.md`

**Allowlist extensions.** Keeping host tests able to idle required one production path in addition to the files above. It is part of this FIX. `scripts/required-tests.txt` and `scripts/verify.sh` stay the shared verification manifest; floors only move up.

- `shared/src/commonMain/kotlin/io/github/tavantuan24/asalife/feature/home/AsaCharacterStage.kt` — an overdue vsync waits one interval before posting the next frame, so Robolectric unbounded idle can return. `Wp3NavigationUiTest.runningMotion_returnsFromUnboundedIdle` covers that return and the quest navigation that used to time out.

**Implementation:**

1. Add a small installer projection of remaining peak disk allocation: credit valid retained whole files/assembled prefixes and reusable sibling files, distinguish hard links from copies, and budget temporary part assembly plus safety headroom. Invalid/oversized leftovers must not falsely count as valid progress.
2. Use it for both initial start and resume of normal/fast packs. Do not subtract all `incomingBytes()` blindly, because corrupt files and duplicated temporary parts may overstate useful progress. Preserve enough space for old+new installation replacement.
3. Enforce Wi-Fi-only before every request/retry and while transferring. Observe network/policy changes to pause/close active transfer promptly; never continue new default-network requests on cellular after Wi-Fi loss. Turning Wi-Fi-only on during a mobile download must apply immediately.
4. Keep partial files resumable and publish PAUSED with an accurate Wi-Fi reason. Allow explicit resume after Wi-Fi returns, or after the user disables the restriction. Clean up callbacks/connections when the controller closes; apply policy to both jobs without cancelling unrelated app networking.

**Tests:** extend `AmiPackTest` with `resume_requiresOnlyRemainingSpace`, `corruptIncoming_isNotCreditedAsRemainingSpace`, `replacement_budgetPreservesOldPackAndAssemblyHeadroom`, `wifiLoss_pausesBeforeNextRequest`, `wifiOnlyEnabledDuringDownload_pausesCellularTransfer`, and `fastPack_wifiLossAndResume_obeySamePolicy`. Use fake free-space snapshots, transport and connectivity; verify requested ranges, byte counts, no requests after denial and byte-identical old installation. No live Drive request or 497MB fixture in CI. Existing ready/error golden fixtures only change if visible reason copy changes.

**Acceptance:** a paused download resumes with sufficient remaining additional space even if less than full pack space is free; invalid progress cannot bypass the space gate; no subsequent file/retry request uses disallowed connectivity; both packs preserve resume progress and system-voice fallback.

**Risks:** undercounting assembly/copy overhead and mistakenly destroying retained progress on network pause. Keep replacement/part-hash tests and specify additional peak bytes separately from progress/display bytes.

**Verify:** `bash scripts/verify.sh`.

## FIX9 — Finish actionable text, IME and combined-layout assertions

**Branch/PR:** `uiux/fix9`, after FIX7. **Goal:** close the remaining WP4 test carry-forward and establish meaningful geometry coverage for changed surfaces. **Finding:** R-P2-07; supports final large-text/accessibility evidence.

**Exact files (tests only unless a test proves a layout bug):**

- `androidApp/src/test/kotlin/io/github/tavantuan24/asalife/Wp4HostSupport.kt`
- `androidApp/src/test/kotlin/io/github/tavantuan24/asalife/Wp4AlarmUiTest.kt`
- `androidApp/src/test/kotlin/io/github/tavantuan24/asalife/Wp4ScheduleUiTest.kt`
- `androidApp/src/test/kotlin/io/github/tavantuan24/asalife/Wp4AlarmGoldenTest.kt`
- `androidApp/src/test/kotlin/io/github/tavantuan24/asalife/fixtures/Wp4Fixtures.kt`
- `androidApp/src/test/kotlin/io/github/tavantuan24/asalife/Wp5CornerUiTest.kt`
- `androidApp/src/test/kotlin/io/github/tavantuan24/asalife/Wp6ChatUiTest.kt`
- `androidApp/src/test/kotlin/io/github/tavantuan24/asalife/Wp7OverlayUiTest.kt`
- `docs/ACCEPTANCE_UIUX_V2.md`
- `docs/KNOWN_ISSUES.md`

**Implementation:**

1. Extend existing geometry helpers to compare full/clipped control bounds, actual content bounds and covering action bars. Query descendant `TextLayoutResult` for every operational label and assert no width/height overflow or ellipsis of essential CTA text.
2. Exercise real Planner bars plus alarm/schedule editors, ringing stop/snooze and consent actions at 360/411dp, 200%, including 411dp IME and short landscape. Scroll actions into view as a user can; do not assert an intentionally offscreen row is always visible.
3. Expand WP5's existing width/font test beyond the shortage sentence to action labels. Add chat IME variants for compact/expanded, online/offline and waiting/error with a multiline next draft. Combine WP7 small/medium/large bubbles, both edges, narrow width and 200% with the actual panel, rather than testing those dimensions separately.
4. If a test exposes a layout bug, make the smallest change in the exact failing feature's screen/layout file, list that path in the PR, and retain its new regression. Do not record a clipped layout as the new expected image. Update the carry-forward record only once the assertion exists and passes.

**Tests:** add `Wp4AlarmUiTest.operationalLabels_haveNoOverflow_inPlannerAndIme`, `Wp4ScheduleUiTest.operationalLabels_haveNoOverflow_at200PercentAnd411Ime`, `Wp6ChatUiTest.compactAndExpanded_actionsStayAboveIme_at200Percent`, and `Wp7OverlayUiTest.panelAllSizesAndEdges_at200Percent_staysInsideSafeViewport`; strengthen `Wp5CornerUiTest.allActions_atWidthsAndFontScales_areReachableUncutAndNonoverlapping`. Assert the actual text layouts/actions, not screenshot dimensions alone. No new PNGs are required for test-only changes; targeted goldens only for an exposed/fixed pixel defect.

**Acceptance:** all essential actions have ≥48×48dp nonoverlapping targets, complete readable labels and full visible bounds when brought into view; IME never covers required chat/editor actions; combined bubble/panel stays within safe bounds; WP4-4 becomes RESOLVED with test evidence.

**Risks:** confusing decorative/truncated item titles with essential actions, mixing modal/root coordinates, or making broad tests falsely claim every runtime combination. Name/assert each actual fixture and retain pending hardware status.

**Verify:** `bash scripts/verify.sh`.

**Retrospective scope note (recorded in FIX2-10, 2026-11-27).** FIX9 went outside the file list above with a host-test harness change, `5eb48aa9`. That commit is not rewritten. It changed:
- `AndroidAppContainer` and `createAndroidDatabase` take an injectable `driver: SQLiteDriver`. It defaults to `BundledSQLiteDriver()`, so production is unchanged.
- Host fixtures (`TestAsaLifeApplication`, `Wp2EntryApplications`) pass the test-only `fixtures/HostSqliteDriver`. That driver serializes `close()` with an in-flight `step()` and fails later calls, so closing the pool never frees native SQLite under a running statement.

FIX6 (`c6459f09`) had earlier added a closed-pool absorber and a main-looper reset to `TestAsaLifeApplication.closeContainer`. FIX2-10 removes those: owned collectors are now cancelled and joined before the database closes. The driver injection and the host-only serialization stay.

## FIX10 — Near-stock phone acceptance session

**Branch/PR:** `uiux/fix10`, after FIX1–FIX9. **Goal:** collect the stock-device portion of final acceptance on the final candidate. **Finding:** R-P1-03 (partial closure only).

**Exact files:** `docs/KNOWN_ISSUES.md`, `docs/ACCEPTANCE_UIUX_V2.md`.

**Implementation/session:**

1. Record model, API, final commit, APK variant/SHA-256/signature identity, date/timezone and settings. Use the arm64 split on the phone; retain an x86_64/universal install check on the matching environment. Do not expose signing secrets. Note absent hardware or signing capability honestly.
2. Run fresh install (one gift, optional profile, first-run timing), Room12 upgrade with before/after ledger/items/alarms/schedule checks, navigation/Back/bubble/chat entries, saved tab/scroll/draft and process restoration, and all three item loops/rapid taps/reopen/airplane mode.
3. Run exact allowed/denied × full-screen allowed/revoked with a secure lock screen, notifications enabled/disabled, permission revocation, real deep Doze, reboot before first unlock/Direct Boot, snooze three times/dismiss/10-minute timeout without repeat rewards. Exercise overlapping alarms and a ring starting while Main is already visible, especially with notifications off.
4. Run real-GPU Live2D start/tap/leave/chat/rotate and sprite fallback, animator scale zero, Vietnamese IME, absent Vietnamese system voice, close-while-reading, and optional Ami download/pause/resume/stop/failure on device. Measure the new audio-stop response; report limits if the large pack cannot be tested.
5. Complete a TalkBack walk and 200%/short-landscape tasks: onboarding, find/set/stop an alarm, add schedule, complete a task, buy/use item, inspect/close details, chat and turn overlay off. Record observed failures, completion and focus behavior rather than “looks fine”.

**Tests/goldens:** manual case names `STOCK-01 FirstRunUpgrade`, `STOCK-02 RestoreAndItemLoops`, `STOCK-03 AlarmPermissionMatrix`, `STOCK-04 DozeDirectBootSnooze`, `STOCK-05 RendererVoice`, `STOCK-06 TalkBackImeLargeText`. Retain targeted screenshots/log excerpts as linked private evidence when available; do not relabel host goldens as phone evidence. Automated regression test classes from FIX1–FIX9 remain required; no tests that merely assert a documentation string.

**Acceptance:** each case has build/model/API/date/result/limits; alarm audio can always be stopped in supported granted states; refused capabilities remain honest and usable; remaining failures are explicitly OPEN. Do not mark final acceptance complete before FIX11/FIX12.

**Risks:** evidence collected on an obsolete APK or changing security settings on an owner's phone. The owner performs device-only security setup; the model cannot invent results. One prepared device session is the scope.

**Verify:** `bash scripts/verify.sh` on the final candidate; documentation-only PR may link the unchanged candidate's completed three-zone run and rerun serially if required by repository gates.

## FIX11 — Restrictive-OEM acceptance session

**Branch/PR:** `uiux/fix11`, after FIX10 or on the identical candidate. **Goal:** collect OEM background/overlay/alarm evidence. **Finding:** R-P1-03 (partial closure only).

**Exact files:** `docs/KNOWN_ISSUES.md`, `docs/ACCEPTANCE_UIUX_V2.md`.

**Implementation/session:** record the same artifact/device metadata, then test ordinary default battery settings and any documented restriction separately. Exercise locked-screen exact/inexact alerts and dismiss/snooze; sleep/Doze/background/reboot/revocation; overlay grant/deny/drag/rotation/cutout/Hide/Show/Stop and outside touches. Confirm Stop persists and overlay does not restart after reboot. Include large bubble plus 200% text and TalkBack access to turn it off. Record needed OEM actions without claiming the app bypasses platform restrictions.

**Tests/goldens:** manual cases `OEM-01 AlarmBackgroundAndRevocation`, `OEM-02 OverlayConsentHideShowStop`, `OEM-03 RotationCutoutsAndOutsideTouches`, `OEM-04 RebootAndBatteryRestrictions`. Link observed screenshots/logs privately; add an automated regression in the relevant existing alarm/overlay test class only when a concrete code defect is found. No synthetic “phone passed” test or blanket golden update.

**Acceptance:** a real restrictive-OEM model/API/build/date and result/limits for every case; explicit residual failures. Both device sessions and any resulting fixes must pass before that portion of R-P1-03 closes.

**Risks:** OEM-specific timing and user battery configuration. Do not generalize one OEM result to all devices or compensate with hidden permission requests.

**Verify:** `bash scripts/verify.sh` (same serial, three-zone evidence rule as FIX10).

## FIX12 — Eight-person study and final acceptance decision

**Branch/PR:** `uiux/fix12`, after software fixes and device sessions. **Goal:** execute the already approved study protocol and make a supported final decision. **Finding:** R-P1-03 (remaining closure).

**Exact files:** `docs/ACCEPTANCE_UIUX_V2.md`, `docs/KNOWN_ISSUES.md`.

**Implementation/session:**

1. Use the existing acceptance §5 protocol with eight actual participants across the three target groups and the tested release candidate. Schedule one prepared moderation session/block; a model-only session without participants cannot complete this WP.
2. For all eight tasks, record participant pseudonym/group, unaided completion, elapsed time where relevant, taps, hesitation and brief observations. Do not commit personal identifying data or recordings without participant permission.
3. Summarize task blockers separately from preferences, with actual counts and limits of the small sample. Do not call eight people representative of all Vietnamese Gen Z. Fix task blockers before accepting.
4. Reconcile every pending row in acceptance/known issues with FIX10/FIX11 and study evidence. Link exact candidate and successful three-zone verification. Change final PENDING only when all mandatory criteria and resulting must-fix defects are closed; otherwise retain NO-GO/PENDING with the precise remaining items.

**Tests/goldens:** manual cases `STUDY-01 FirstRun`, `02 OptionalProfile`, `03 FindAlarm`, `04 WeeklySchedule`, `05 SmallTask`, `06 BuyAndUse`, `07 OfflineChat`, `08 StopOverlay`, executed by each of eight participants. No automated test or golden substitutes for people completing these tasks. Add a targeted feature regression if a blocker exposes a code bug; cosmetics alone do not trigger blanket re-recording.

**Acceptance:** anonymized results exist for all eight participants/tasks; first-run timing and unaided completion are recorded; all blockers resolved or acceptance remains pending; final decision explicitly distinguishes implementation, host, device and user evidence.

**Risks:** incomplete recruitment, leading participants, collecting evidence on a stale build, or accepting unresolved task blockers. Do not mark this WP done because a protocol already exists.

**Verify:** `bash scripts/verify.sh` (same serial, three-zone evidence rule as FIX10); no GitHub Release is part of this WP.

## Optional backlog

No new P3 finding was raised. Do not reopen the resolved OFL-link/trailing-blank nits. Optional presentation follow-ups, outside the must-fix sessions unless already touching the exact surface: retain a labelled last-confirmed Corner balance during read errors; migrate chat's intentionally retained legacy typography to the approved V2 font with targeted goldens; reconcile the stale “Open P2” greeting sentence. Overlay following the system theme is an explicitly deferred P2, and Windows/Linux golden antialiasing remains a verification concern; neither authorizes an unrelated theme or rendering rewrite.

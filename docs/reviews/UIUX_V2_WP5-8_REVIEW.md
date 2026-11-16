# UI/UX V2 WP5–WP8 static review

- Scope: WP5 (#28), WP6 (#29), WP7 (#30), WP8 (#31), and correctness/security review of #32, #33, #34, #35 and #25.
- Range: `0b98ef21e50c7805bb0743510e42d66acd604ea0..02dfa62b54fd40549590ef037c89e828b4890fa7`; branch `uiux/review-wp5-8`, 58 commits, 786 changed files. The baseline is an ancestor, so the two-dot and merge-base diffs agree.
- Reviewer: gpt-6.1-sol (reasoning xhigh) via Codex CLI, with parallel Standards and Spec review passes.
- Date: 2026-11-13 UTC.
- Method: source, plans, commit history, diffs and tracked golden filenames only. No Gradle, verifier, tests, APK execution or device operations. An existing verification run was left alone. PNG/binary contents were excluded as requested.

## Verdict: NO-GO

The implementation preserves atomic economy operations and adds substantial host coverage, but the voice installer has an uncaught storage-error crash path, audio stop can block the UI, and the new ringing-screen fallback loses overlapping alarms. Settings can also transmit an unfinished chat draft and silently fail to save privacy choices in backend-enabled builds; release chat currently remains offline-only. Required phone QA and the eight-person study are expressly still pending. This is a release verdict, not a retrospective rejection of the explicitly waived WP5–WP7 merge gates.

**Finding counts: P0 1 · P1 5 · P2 7 · P3 0.** The P0 designation follows the requested crash rubric: an installation I/O fault escapes a root coroutine; no normal-download crash or device ANR was reproduced in this static review.

Paths below use these exact roots: **S** = `shared/src/commonMain/kotlin/io/github/tavantuan24/asalife`; **A** = `androidApp/src/main/kotlin/io/github/tavantuan24/asalife`; **ST** = `shared/src/commonTest/kotlin/io/github/tavantuan24/asalife`; **AT** = `androidApp/src/test/kotlin/io/github/tavantuan24/asalife`. Line numbers refer to the reviewed HEAD.

## Findings

### P0 — crash, data loss, security breach

| ID | Title | File:line | Evidence and trigger | Impact | Suggested fix |
| --- | --- | --- | --- | --- | --- |
| R-P0-01 | Installer storage errors escape into an uncaught app coroutine | `A/tts/ami/PackInstaller.kt:294`, `:333`, `:144`; `A/tts/ami/AmiVoiceController.kt:129`, `:231`, `:440` | Download writes catch `IOException`, but split-file assembly, part-count metadata and READY writes are outside that handler. A full disk or failed write propagates through `withContext` into `scope.launch`; the production scope has `SupervisorJob + Main.immediate` and no exception handler. The `create()` catch does not catch later coroutine failures. | Recoverable storage failure has a process-crash path instead of FAILED/fallback. The static exception path is verified; fault frequency on a phone needs verification. | Convert installation-wide I/O failures to a typed failure and publish it for normal/fast downloads. Keep the previous installed pack intact; add assembly/metadata/marker failure-injection tests. |

### P1 — must fix before the affected release/acceptance

| ID | Title | File:line | Evidence and trigger | Impact | Suggested fix |
| --- | --- | --- | --- | --- | --- |
| R-P1-01 | Settings consent sends a retained draft | `S/feature/chat/ChatViewModel.kt:102`, `:113`; `S/app/AppNavGraph.kt:455`; `S/feature/settings/SettingsScreen.kt:540` | Type a draft, close chat, enable online in Settings, accept. Both entry points call `requestOnline()`, which sets `pendingSend` from the draft; `acceptPrivacy()` calls `send()`. Settings labels its button only “Đồng ý”, unlike chat's “Đồng ý và gửi”. | An unfinished message is transmitted when the user only enabled a setting. The retained Home-scoped VM makes this a concrete production code path in backend-enabled builds. | Separate enable-online intent from explicit send intent. Settings must always enable without sending; preserve the draft. Test the full Settings navigation path. |
| R-P1-02 | Privacy setting writes fail silently | `S/feature/chat/ChatViewModel.kt:54`, `:137`; `S/feature/settings/SettingsScreen.kt:552` | `savePreferences()` changes the effective online/profile-sharing state immediately, starts independent writes, and discards every failure. With previously persisted online/profile-sharing enabled, fail an opt-out write and recreate the VM: the old enabled values return without any save warning. Initial preference loading can also overwrite changes made before it finishes. | The displayed privacy choice can disagree with durable state; later sends can use settings the user believed disabled. This violates master plan §6.25's explicit save-failure rule. Current offline-only releases limit exposure. | Load before enabling controls, serialize preference mutations, expose unsaved/error/retry state, and keep outbound behavior conservative while a privacy change is unresolved. Propagate cancellation. Add held-read, held-write, failing-write and recreation cases. |
| R-P1-03 | Final WP8 device and user evidence is absent | `docs/ACCEPTANCE_UIUX_V2.md:3`, `:64`, `:78`; `docs/KNOWN_ISSUES.md:222`; `docs/HANDOFF_UIUX_V2.md:350` | The acceptance record says phone QA and the eight-person study are not done. Emulator evidence does not cover secure lock-screen combinations, deep Doze, Direct Boot before unlock, OEM limits, real GPU behavior, Vietnamese IME or interactive TalkBack. Handoff §10.9 moves the waived gates to WP8. | Final acceptance cannot be closed. Hardware behavior **needs verification**; no device defect or fabricated evidence is alleged. | Complete and record the required stock/OEM phone matrix and study on the final candidate, with model/API/build/date/results/limits. Keep final acceptance PENDING until then. |
| R-P1-04 | Stopping on-device speech waits behind blocking audio output | `A/tts/ami/AndroidPcmPlayer.kt:18`, `:29`; `A/tts/ami/SelectingSpeechEngine.kt:70`; `S/feature/chat/ChatViewModel.kt:171` | `write()` holds the monitor throughout blocking `AudioTrack.write` calls. UI stop, closing chat and lifecycle cleanup call `stop()` synchronously and need the same monitor before pause/flush. The jitter buffer can merge held slices (`A/tts/ami/AmiSpeechPipeline.kt:233`). | Stop cannot interrupt the current write, so the main thread can freeze until queued audio drains. Actual ANR timing **needs verification**, but lock contention and delayed stop are explicit in code. | Interrupt/pause/flush without waiting behind the write; defer track release until its active writer exits. Test a write held until pause and ensure stop completes without draining it or releasing an in-use track. |
| R-P1-05 | Ringing fallback forgets an alarm that is still playing | `A/alarm/AlarmRingingNow.kt:19`; `A/alarm/AlarmRingService.kt:158`, `:195`; `A/MainActivity.kt:119` | Service supports multiple concurrent `jobs`/`ringers`, but `set(B)` replaces A in the singleton. Dismissing B clears the only pointer while A continues ringing; reopening Main finds no ring. Separately, the new hook only checks on resume, so a ring beginning after Main is already resumed is not observed. That foreground-start gap predates this range. | With notifications denied, remaining audio can have no reachable dismiss/snooze screen until timeout. The overlap defect is new in #35's fallback; the foreground gap is an explicitly identified preexisting limitation. | Maintain an observable set of active ring sessions; removing B must reveal A. Observe while Main is resumed and retain posted/safe lifecycle launch timing, with duplicate-launch suppression. |

### P2 — should fix

| ID | Title | File:line | Evidence and trigger | Impact | Suggested fix |
| --- | --- | --- | --- | --- | --- |
| R-P2-01 | Legacy server history is excluded from deletion | `S/feature/chat/ChatViewModel.kt:189`; `S/data/local/migration/Migration14To15.kt:14`; `S/feature/settings/SettingsScreen.kt:579` | Migration retains `installId` and legacy `chatPrivacyAccepted=1`, but initializes `chatConsentVersion=0`. An upgraded, previously online user in a configured build therefore takes `LOCAL_ONLY`; remote delete is never called, and confirmation omits server scope. Before WP6 deletion used the install ID. | Existing server history cannot be removed through this action until the user accepts the new sending consent. Old sending consent must not authorize new payloads, but it remains relevant to historical data deletion. | Track “server history may exist” separately from current send consent, including the legacy flag. Preserve offline defaults; permit scoped deletion without requiring new sending consent. Cover migration plus VM/UI behavior. |
| R-P2-02 | Normal online fallback offers a retry that is unavailable | `S/feature/chat/ChatViewModel.kt:224`, `:236`; `S/feature/home/ChatSheet.kt:308`; `shared/src/commonMain/composeResources/values/strings.xml:571` | A normal backend failure returns `OfflineFallback`; `appendAssistant()` shows the “Bạn có thể thử lại” notice but always sets `canRetry=false`. `onlineFailureRetry_keepsOneUserLine` instead makes both online and scripted gateways fail, so it does not cover the normal fallback path. | A promised recovery action is missing. Users must type/send the message again, creating another user line. | Keep a retryable turn for online fallback, expose the action, and retry the original user message without duplicating its transcript entries. Test a real `BackendChatGateway` failure with the normal scripted fallback. |
| R-P2-03 | Item details are not modal across the app | `S/feature/corner/ItemDetailSheet.kt:79`; `S/app/AsaCornerHost.kt:184`; `S/app/AppNavGraph.kt:144` | Details are a plain in-layout Box. Only the Corner list's semantics are hidden; the actionable Scaffold bottom bar stays outside the overlay. There is no modal-window boundary or initial focus containment. The existing focus test renders without that bottom bar. | Tab touches can navigate away while details are open; keyboard/accessibility focus is not contained as WP5 plan §3.1 requires. Exact TalkBack traversal **needs verification**; the unblocked navigation and missing modal boundary are verified. | Use an app-covering modal window, set initial focus, and restore the invoking item on dismissal. Test through the real Scaffold with tab touches and keyboard traversal. |
| R-P2-04 | Slow data loading destroys restored Corner scroll | `S/app/AsaCornerHost.kt:149`, `:159`, `:164`, `:446` | Restore waits at most 5,000ms for the saved row, then sets `restored=true` even on timeout. The persistence collector can then save the loading list's clamped zero position. Rows arriving later never reapply the original target. | Process restore loses position whenever catalog loading exceeds five seconds; tab/category state can survive while scroll does not. Frequency **needs verification**. | Retain the pending target until content settles or the user deliberately scrolls. Do not persist transient loading positions. Cover a fresh-owner restore with catalog emission held beyond five seconds. |
| R-P2-05 | Resume space gate charges for bytes already downloaded | `A/tts/ami/AmiVoiceController.kt:121`, `:155`, `:217`; `S/feature/settings/AmiVoiceSettings.kt:89` | Resume calls `startDownload()` and again requires full upload bytes minus sibling seeds plus 96MiB. It does not credit the partial incoming pack that already consumed free space. The fast-pack gate has the same pattern. | A download that initially fitted can be blocked from resuming after a pause; the user may have to delete progress or unnecessarily free another pack's worth of storage. | Compute additional peak disk allocation from validated retained files/parts, reusable seeds and assembly headroom. Keep initial-install and replacement safety margins. |
| R-P2-06 | Wi-Fi-only preference is checked only at start | `A/tts/ami/AmiVoiceController.kt:110`, `:117`, `:218`; `A/tts/ami/PackInstaller.kt:196`, `:252`; `A/tts/ami/PackTransport.kt:39` | Connectivity is checked once before launching either job. Later files/retries open ordinary default-network connections; copy loops and preference changes do not enforce Wi-Fi policy. | A roughly 497MB pack can continue with new requests over mobile data after Wi-Fi loss despite “Chỉ Wi-Fi”. | Pause/close active downloads when the allowed network disappears; enforce the policy before reads/connections/retries for both pack types. Resume only when allowed or the user explicitly disables Wi-Fi-only. |
| R-P2-07 | WP4 bounds fix still does not test text overflow | `AT/Wp4HostSupport.kt:128`; `AT/Wp4AlarmGoldenTest.kt:59`, `:124`; `docs/HANDOFF_UIUX_V2.md:184` | Bounds checks now detect parent clipping, and golden helpers avoid the overlaid action bar, but these WP4 suites do not query text layout overflow. That was an explicit part of the fourth WP4 carry-forward. WP5's broad reachability test likewise explicitly checks overflow only for the shortage sentence (`AT/Wp5CornerUiTest.kt:356`). | The carry-forward cannot be marked fully closed: a button can occupy 48dp and still contain clipped text. Actual clipping is **not alleged** and needs verification. | Assert layout overflow and complete operational labels in the real Planner/editor/ringing/consent matrix, including 411dp IME and 200% text; extend existing geometry helpers rather than adding screenshots alone. |

### P3 — nits

None newly raised. The two handoff P3s are checked below; speculative style findings are omitted.

## Carry-forward P2 status

These are the individual handoff §5 entries, including each of the four WP4 code/test P2s and its separate device entry. RESOLVED means the specified code/test change is present, not that this review ran it.

| Handoff item | Status | Evidence at HEAD |
| --- | --- | --- |
| WP1-1: empty/unset `JAVA_HOME` skips fallback | RESOLVED | `scripts/verify.sh:10` explicitly checks empty `JAVA_HOME` before executable lookup. |
| WP1-2: JVM reflection in common contrast tests | RESOLVED | `ST/app/theme/AsaColorContrastTest.kt:286` reads public `RippleDefaults.RippleAlpha`; no JVM reflection remains there. |
| WP1-3: constant draft assertion / presence-only reading order | RESOLVED | `AT/AsaComponentsUiTest.kt:329` types into a real field and asserts retained text; `:369` checks distinct, ordered bounds. This does not replace TalkBack QA. |
| WP1-4: APK before/after size evidence | RESOLVED | `docs/KNOWN_ISSUES.md:148` records pre-WP1/WP7 unsigned release and debug byte counts and explains growth. This closes the historical UI comparison; later ONNX size is separately disclosed at `:240`. |
| WP1-5: inventory filters with TalkBack/200% on a phone | OPEN | `docs/ACCEPTANCE_UIUX_V2.md:76`; host semantics and font fixtures exist, but no phone walk. R-P1-03. |
| WP2-1: failed profile load permanently locks controls | RESOLVED | `S/feature/onboarding/ProfileFormViewModel.kt:58` adds retry/error state; `S/app/AppNavGraph.kt:637` renders the retry; `ST/feature/onboarding/ProfileFormViewModelTest.kt:58` exercises both failing loads then recovery. |
| WP2-2: chat request arrives during welcome | RESOLVED | `AT/OnboardingNavigationTest.kt:166`, `chatRequestDuringWelcome_waitsForHome_thenOpensOnceWithDraft`. |
| WP2-3: IME geometry only checks whole viewport | RESOLVED | `AT/Wp2WelcomeGoldenTest.kt:151` explicitly checks the controls above the IME boundary. |
| WP2-4: device evidence | PARTIAL | Emulator first run, upgrade and text checks are documented at `docs/KNOWN_ISSUES.md:161`, `:185`; Vietnamese IME/TalkBack and phone results remain OPEN. R-P1-03. |
| WP3-1: suggested-task result announced twice | RESOLVED | `S/feature/home/DialogueBubble.kt:52` excludes quest lines from the live region; `AT/Wp8FixesUiTest.kt:65` retains live announcements for non-quest lines. |
| WP3-2: completed task uses wrong palette | RESOLVED | `S/feature/quest/QuestRow.kt:72` uses the success container/on-container with checkmark and text. |
| WP3-3: restore test only activity recreation / no real scroll | PARTIAL | `AT/Wp8RestoreUiTest.kt:45` now checks a fresh VM store and actual nonzero scroll. The original test gap is resolved, but the new five-second timeout leaves a slow-load restoration defect, R-P2-04. |
| WP3-4: device evidence | PARTIAL | Emulator process restore/landscape/text evidence at `docs/KNOWN_ISSUES.md:188`; native GPU, interactive TalkBack and OEM/phone scenarios remain OPEN. R-P1-03. |
| WP4-1: pending Planner section write cancelled on leave | RESOLVED | `S/app/PlannerSectionWrite.kt:14` enters `NonCancellable` around the serialized write; invoked at `S/app/AppNavGraph.kt:891`; `ST/app/PlannerSectionWriteTest.kt:15` holds then cancels the writer. |
| WP4-2: consent return flag / full-screen decline lost | RESOLVED | `S/feature/alarm/AlarmsViewModel.kt:218`, `:240`, `:513`, `:535` persist/restore return and page state; tests at `ST/feature/alarm/AlarmsViewModelTest.kt:294`, `:315`. |
| WP4-3: restored invalid raw preview time enables save | RESOLVED | `S/feature/schedule/SchedulePreviewScreen.kt:135` revalidates restored raw values through effects; save derives from `invalidFields` at `:58`. Restoration coverage is in `AT/Wp4ScheduleUiTest.kt`. Production phrase interpretation remains off. |
| WP4-4: missing Planner bar / insufficient bounds / 411dp IME | PARTIAL | Real Planner capture at `AT/Wp4AlarmGoldenTest.kt:59`, clipped/unclipped checks at `AT/Wp4HostSupport.kt:144`, 411dp editor IME at `AT/Wp4AlarmGoldenTest.kt:130`, and covering-action-bar handling at `AT/fixtures/Wp4Fixtures.kt:183` are present. Required text-overflow assertions remain absent, R-P2-07. Eight corrected occluded captures are documented at `docs/KNOWN_ISSUES.md:204`. |
| WP4-5: alarm device gate | PARTIAL | Inexact fallback, exact ringing, stop, and unlocked reboot have emulator results (`docs/KNOWN_ISSUES.md:191`). Secure lock-screen matrix, deep Doze, pre-unlock Direct Boot and phone snooze/timeout remain OPEN (`:224`). R-P1-03. |

The older P3s are RESOLVED: OFL link now uses `../third_party/` (`docs/THIRD_PARTY_NOTICES.md:22`), and the extra trailing blank line in `AT/fixtures/WelcomePrivacyProbes.kt` was removed in `d7e475e`. Later carry-forwards: “Asa Coin” is RESOLVED to “xu” in `S/platform/ScriptedCompanionChatGateway.kt:24`; greeting edge displacement is RESOLVED in `S/feature/overlay/FloatingAsaBubble.kt:73` with `AT/Wp8FixesUiTest.kt:80` (the earlier KNOWN_ISSUES “Open P2” sentence is stale). Overlay following system theme is OPEN but explicitly deferred by WP8 §1; Windows/Linux raster differences remain an OPEN, unverified portability risk (`docs/ACCEPTANCE_UIUX_V2.md:58`).

## Plan compliance

“Met” below means the implementation/evidence exists on static inspection. “Partial” separates code/host fixtures from execution and hardware evidence. Verification claims are not renewed by this review.

### WP5 — master §7.9 and detailed WP5-01…16

| Criterion | Status | Evidence |
| --- | --- | --- |
| 01 Consistent Owned/Shop categories | Met | `S/feature/corner/CornerPresentation.kt:45`; both sections use `CornerCategoryFilter`. |
| 02 Visible/readable selected chips | Met, device pending | `CornerComponents.kt:138`, `:168`; shared choice chip semantics/check/border; WP5 UI matrix. |
| 03 No height derived from grid row count | Met | `S/app/AsaCornerHost.kt:179` uses one lazy list; old fixed grid removed. |
| 04 Large-text layout | Partial | Stacked cards, wrapping filters, adaptive preview and pinned detail footer; 360/411dp 100/200% goldens and UI intermediate-scale checks exist; phone pending. |
| 05 Explicit item/price purchase decision | Met | `ItemDetailSheet.kt:268`; opening details allocates no purchase operation. |
| 06 Exact shortfall and task link | Met | `S/feature/corner/CornerPresentation.kt:67`; `S/feature/corner/ItemDetailSheet.kt:279`; task navigation wired in `S/app/AppNavGraph.kt:1105`. |
| 07 Rapid taps do not duplicate purchase | Met statically | Synchronous VM guards and unchanged `RoomShopRepository.kt:49` immediate transaction/idempotency; `Wp5CornerFlowTest` uses a real file DB. |
| 08 No success before definite result | Met | `ShopViewModel.kt:189`; typed Buying/Checking/Resolved; owned link requires observed ownership (`ItemDetailSheet.kt:288`). |
| 09 Equipment matches preview/Home | Met, native pending | Observed equipment in `CornerPreview` and `HomeScreen.wornEquipment`; real-file outfit/accessory/decor flow tests. |
| 10 Explain unsupported Live2D before applying | Met | `S/feature/corner/CornerComponents.kt:480`, `S/feature/corner/ItemDetailSheet.kt:191`; shared equipment predicate. |
| 11 Keep saved renderer preference | Met | `platform/CharacterRenderer.kt:48` computes effective mode without writing settings. |
| 12 Food decreases once | Met statically | `RoomShopRepository.kt:178` receipt and decrement in one transaction; pending operation is retained for explicit replay. |
| 13 Five room slots / old data retained | Met | Repository/slot data contracts unchanged; `Wp5CornerFlowTest.earnBuyDecorAndReopen_keepsOtherFourSlotsAndHomeRoom`. |
| 14 House alias / no placeholder | Met | `TabNavigation` maps to Corner/Owned/DECORATION; unused House screen removed. |
| 15 Required purchase/owned/use/error goldens | Met for existence | 196 tracked `wp5_*.png`, eight golden test methods; no PNG contents reviewed here. |
| 16 Verifier green | Partial — claimed only; needs verification | Required methods/floors present; no execution in this audit. Historical documentation is not the current concurrent run's result. |
| Detailed modal focus and saved scroll contract | Unmet in specified cases | R-P2-03 and R-P2-04. On read failure preview is retained but balance has no retained fallback (`AsaCornerHost.kt:137`), a minor additional presentation limit. |
| Three item loops on a phone | Unmet | `docs/KNOWN_ISSUES.md:76` explicitly says emulator purchasing loops were not done; host DB loops are not phone evidence. R-P1-03. |

### WP6 — master §7.10 and detailed plan §6

| Criterion | Status | Evidence |
| --- | --- | --- |
| Opening chat sends nothing | Met | VM initialization only reads; ordinary sheet open has no gateway call. |
| Offline needs no server consent | Met | `ChatViewModel.kt:225`, `:264` directly uses scripted replies in offline mode. |
| Consent only after choosing online / correct intent | Partial | Versioned opt-in exists; Settings can also send a draft, R-P1-01. |
| Starters only fill composer | Met | `ChatSheet.kt:313`, starter callbacks call `onDraftChange`. |
| Retry does not duplicate user line | Partial | Explicit failure case tested, normal online fallback has no retry, R-P2-02. |
| Compose while waiting / no concurrent sends | Met statically | Editable composer; `send()` checks `sending`; held-gateway test exists. |
| Closing sheet stops speech / preserves draft | Met within retained VM | Home dismiss calls stop; draft stays in Home-scoped VM; lifecycle stop also disarms late auto-speech. |
| Auto-read default off | Met | Existing `ttsAutoRead` default stays off; new-install real-file test. |
| Scoped local/server deletion | Partial | Modern-consent outcomes handled, legacy history excluded, R-P2-01. |
| Missing profile does not gate | Met | WP2 upgrade/optional-profile navigation retained. |
| Settings has no placeholder | Met | Ordered groups in `SettingsScreen`; unreachable placeholder destinations deleted. |
| Nudges default off | Met | Existing setting default and new-install/settings tests retained. |
| No API-key entry | Met | Source and Settings controls contain no API-key UI. |
| Consent lists actual payload / reduced profile sharing | Partial | `ChatWire` and context redaction match listed fields; saving the opt-out is unreliable, R-P1-02. Phrase interpretation is still disabled in production. |
| Keyboard / compact and expanded sheet tests | Partial | Host inset/UI tests exist; Vietnamese IME and phone interaction pending. |
| Required golden states and widths/themes/scales | Met for existence | 56 tracked `wp6_*.png`: chat empty/waiting/fallback/error/consent and Settings top/lower groups. |
| Verifier green | Partial — claimed only; needs verification | Plan/README claims; current run not inspected or rerun. |
| App-wide theme / honest save controls | Partial | App theme flow and V2 Settings exist; chat intentionally still uses legacy `AsaTheme`; chat preference failure behavior violates §6.25. |
| Online auth/TLS operational gate | Met for release disabled path | `androidApp/build.gradle.kts:68` hardcodes empty release backend; no public deployment in this change. Enabling production online remains a separate gate. |

### WP7 — master §7.11 and detailed plan §6

| Criterion | Status | Evidence |
| --- | --- | --- |
| No AccessibilityService | Met statically | Manifest/source scan; matches are only prohibitions/assertions in docs/tests. |
| Overlay only via special permission and consent | Met | Consent destination, explicit system-settings action and permission recheck. |
| No fake enabled switch before grant | Met | Existing `FloatingAsaViewModel` consent state; WP7 UI test. |
| Revocation corrects UI | Met, phone pending | Resume/AppOps paths plus emulator revocation record. |
| Five actions and panel close | Met | `QuickActionsPanel.kt:83` splits navigation and display controls; close button at `:113`. |
| Hide versus Stop accurately explained | Met | Copy matches `UserHide`/startup show and persistent user stop. |
| Outside touches reach other apps | Partial | Existing nonmodal window flags retained; launcher tap documented on emulator; OEM/phone pending. |
| Safe area after rotation | Partial | Position clamp tests retained; real panel/cutout/rotation checks pending. |
| No overlay restart after boot | Met statically | Boot receivers contain alarm logic; overlay startup remains activity-driven. |
| No Live2D in overlay | Met | Bubble renders sprite `AsaCharacter`. |
| Renderer stops unnecessary work off Home | Partial | Pause/cache lifecycle code and tests exist; native GPU lifecycle remains unverified here. |
| GL failure leaves usable sprite | Partial | Failure gate/callback and host fallback tests retained; native failure needs phone QA. |
| Reduced motion keeps feedback | Met statically, phone pending | Static presentation and text feedback paths/tests retained. |
| Consent/panel/size/state goldens | Met for existence | 48 tracked `wp7_*.png`; dark-room changes affect earlier Home/Corner captures. |
| Verifier green | Partial — claimed only; needs verification | No execution during review. |
| P1 scope: size preview / dark room / finger feel / character tuning | Partial | Preview and dark room scrim implemented. Finger anchoring and character-size tuning explicitly await phone QA. |
| Near-stock and restrictive-OEM gate | Unmet | No such phone evidence is present. R-P1-03. |

### WP8 — master §7.12…15 and detailed plan

| Criterion | Status | Evidence |
| --- | --- | --- |
| First run under 60 seconds | Partial | Emulator cold start 2.6s and welcome-to-Home ≈12s documented; user understanding/study not measured. |
| Owner decisions recorded | Met | `UIUX_V2_DECISIONS.md` and acceptance §2 map the approved choices. |
| No main-flow placeholder destination | Met | Chat/House placeholder bodies removed; Settings grouped. |
| No wrong offline/online copy | Partial | Scripted replies now say offline and xu; normal fallback promises unavailable retry, R-P2-02. |
| Upgrade preserves coins/items/alarms/schedule | Met statically + documented emulator | Additive migration and real-file tests; Room12→15 ledger/ownership/alarm/schedule comparison at `KNOWN_ISSUES.md:161`. |
| No duplicate new-user gift | Met statically + documented emulator | Idempotent initialization unchanged; upgrade record retains exactly one GIFT row. |
| No onboarding re-prompt for missing profile | Met | Room12 unfinished-wizard test and upgrade record. |
| Denied permissions keep app usable | Partial | Overlay/manual scheduling/offline paths remain usable; #32 now honestly explains silent alarm state. Secure-lock/OEM cases pending. |
| 200% keeps main actions | Partial | Host/golden matrix and emulator Home/chat evidence; complete phone pass pending and text-overflow proof incomplete, R-P2-07. |
| TalkBack completes main tasks | Unmet | Semantics tests exist, interactive task completion absent. R-P1-03. |
| Device QA results and limits | Partial | Detailed emulator records are present and honestly labelled; required phone records absent. R-P1-03. |
| Goldens reviewed visually / no blind refresh | Partial — claimed only | Per-WP documentation says reviewed; this audit checks filenames and test scopes, not image pixels. |
| README/navigation docs current | Met for IA | Four tabs, optional onboarding, Corner and schema15 documented; handoff remains a dated historical snapshot. |
| Verifier green | Partial — claimed only; needs verification | Floor now ≥478 shared / ≥419 app per zone; current concurrent run remains outside this review. |
| No GitHub Release required | Met in plan/diff | No release action was performed in this review; remote release state was not queried. |
| Eight-person study | Unmet | Acceptance §5 contains a protocol, no results. R-P1-03. |

## Data safety, tests and review limits

`Migration14To15` uses three additive `ALTER TABLE` statements with zero defaults, preserves the old consent/install ID and registers in the complete Android migration chain. No destructive fallback or table rewrite was added. There is no reverse 15→14 migration: upgrading is non-destructive, but installing an old APK over schema15 is not an evidenced rollback procedure.

Purchase debit/grant and food decrement/receipt remain in existing immediate transactions (`S/data/repository/RoomShopRepository.kt:49`, `:78`), with unique operation keys and cancellation rollback checks. WP5 adds cross-section guards and retains pending IDs for explicit retries. New UI does not change seed IDs/prices, gift keys, rewards or the ledger. Optional-profile drafts use saved state; chat draft retention is limited to the retained VM, not a newly promised process-death guarantee.

The floor increased from **437/289** to **478/419**; unique required manifest pairs increased from **417/287** to **458/416**. `scripts/required-tests.txt` adds WP5–WP8, voice, cache and ring tests. These distinct added methods justify raising floors; screenshots/loop iterations are not extra tests. Real-file transaction/restore tests and held-operation tests are meaningful. Missing regressions correspond to the findings: storage faults, interrupting audio writes, overlapping/live rings, retained-draft consent, failed privacy saves, legacy delete, normal fallback retry, slow restore, Wi-Fi transitions and remaining-space resume. Existing time-bounded polling is not evidence of a flaky failure; no flaky test is alleged without execution. Windows-specific AtomicFile replacement is confined to test code. Cross-host golden antialiasing remains a documented limitation.

The geometry matrix is narrower than some method names suggest: WP6's new reachability test injects no IME, while legacy IME tests use the 411dp fixture; WP7 tests the narrow combined bubble/panel at M/default font and the 200% panel separately. Add the combined 360/411dp, short-landscape, IME, large-font and bubble-size/edge cases described in the fixes plan. Chat production and goldens both deliberately use legacy `AsaTheme` (`S/feature/home/HomeScreen.kt:295`, `AT/Wp6GoldenTest.kt:79`), so there is no golden/production mismatch, but approved Be Vietnam Pro typography is still not applied to that surface.

Later merges: #32's silent-state copy and action are present; #35's overlap/live-state gap is R-P1-05. #33's native engine warmup/synthesis/close/swap are serialized by `ExclusiveEngine` and covered by concurrency tests, but PCM stop and installation/downloading defects remain. #34 keeps the same supported ABIs, adds universal output and updates verifier/check paths; actual installs were not exercised. #25 adds only `output/` export/tool/QA artifacts, expressly leaves Android assets alone (`output/asa_hair_v10/README.md:3`), and does not ship the new hair model in the app.

Compose/a11y assessment: changed Corner controls use wrapping choice groups, selected semantics plus checks/borders, adaptive stacked cards, and type-specific action descriptions. Settings uses headings and whole-row switch semantics; overlay actions have labels and minimum targets. The component wrappers specify 48dp minimum touch targets, but complete text/viewport proof is limited as described in R-P2-07 and the IME/panel matrix gaps. The item sheet's missing app-wide modality is R-P2-03. Vietnamese purchase/shortfall, offline mode, consent and Hide/Stop copy is generally concrete and consistent; the false retry affordance and Settings send intent are the verified exceptions. Missing profile does not gate navigation.

Contrast assessment: `ST/app/theme/AsaColorContrastTest.kt:185`, `:222`, `:238`, `:254` covers actual V2 text/surface, status, ownership, selected and pressed/focused token combinations, requiring ≥4.5:1 text and ≥3:1 meaningful UI graphics. Disabled controls are deliberately excluded from active-control claims; selected/owned/error states also have text or glyphs. The room scrim is below the character, preserving character brightness. No new numerical contrast failure was verified. These source assertions were not run, and legacy chat typography/palette, raster output, 200% interaction and interactive TalkBack are not certified by their existence.

The Standards axis found no reason to add speculative refactors or change the economy/data design. The Spec axis distinguishes the individual criteria above from the explicitly postponed device gates. Native ONNX/GL behavior, actual APK contents, installation of every ABI artifact, interactive accessibility, and the in-progress verifier's final result require verification beyond this static review.

## Security checklist

PASS means source-level evidence within the reviewed scope, not binary/runtime certification.

| Check | Result | Evidence / limit |
| --- | --- | --- |
| No API key in app configuration, resources or UI | PASS (static) | Release backend empty; BuildConfig adds flags/URL only; no key-entry control. Server provider key is obtained from environment, not embedded in the app. |
| No committed signing files or recognizable secret tokens | PASS (bounded scan) | Tracked filename/history checks found no `key.properties`, keystore/private-key files; recognizable token/private-key pattern scans of HEAD and reviewed revisions found no matches. No secret contents were printed. This is not an exhaustive entropy audit of every historical binary. |
| No AccessibilityService or `USE_EXACT_ALARM` | PASS | No declaration or implementation; special-permission names appear only in intended manifest/adapter code or negative tests. |
| Overlay explicit consent and fallback | PASS (static); hardware pending | Default off, preview requires no grant, Later leaves app usable, recheck/revocation and explicit hide/stop remain. |
| Exact alarm explicit consent and fallback | PASS (static); hardware pending | `SCHEDULE_EXACT_ALARM`, approximate scheduling and insistent notification fallback retained; #32 warns when exact+notification denial makes alerting unavailable. No functioning alert is claimed in that denied state. |
| Manifest permissions justified | PASS (static) | Internet/network-state: optional chat/model download and Wi-Fi policy; notifications/boot/full-screen/wake/vibrate/media FGS: alarms; overlay/special-use FGS: opt-in floating sprite. Components other than launcher remain non-exported. |
| Release transport configuration | PASS (static) | `usesCleartextTraffic=false`; local cleartext exceptions only in debug network-security resources. Production online remains disabled. |
| Chat send intent and durable privacy controls | FAIL for backend-enabled path | R-P1-01 and R-P1-02. |
| Legacy server-history deletion | FAIL for affected upgrades | R-P2-01; legacy sending consent must stay invalid for new sends. |
| ONNX/model network and byte integrity | PASS at installation (static); reuse/runtime need verification | Embedded manifests use HTTPS; release cleartext is blocked. `AmiPackManifest.kt:145` rejects unsafe names. `PackInstaller.kt:203`, `:221`, `:308` check file/part/final SHA-256 before publish. Redirect transport has no independent HTTPS allowlist, but platform release policy blocks cleartext and pinned hashes protect accepted bytes. `verifiedInstalled()` only rechecks marker/version/sizes, not hashes; later same-size corruption is not re-attested. No external model download was run. |
| ONNX/model installation and download safety | FAIL | Uncaught I/O crash R-P0-01; resume space and Wi-Fi-policy failures R-P2-05/R-P2-06. Existing same-files/rename replacement tests do not cover assembly/metadata write faults. |
| Ringing stop controls / speech interruption | FAIL | R-P1-04 and R-P1-05; exact delay/ANR and phone UI behavior need verification. |
| ABI split install compatibility | PASS for source configuration; install needs verification | Splits and previous filters both support arm64-v8a/x86_64; universal output remains enabled and verifier paths updated. 32-bit support was already absent. Every split's native dependencies/signature/install require the existing verification pipeline/device pass. |
| Final real-device reliability / accessibility evidence | FAIL (release gate) | R-P1-03; documentation is candid, not misleading. |

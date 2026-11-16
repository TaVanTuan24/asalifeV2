# WP8 implementation plan — Kiểm tra tích hợp và nghiệm thu

**Status:** Ready for implementation; no verification is claimed by this document.

**Planning baseline:** `523ad20` (WP7 merged), inspected 2026-11-12.

**Authority:** [approved overhaul](UIUX_V2_PLAN.md) §§7.12–7.15, 8.5, 9.3; [owner decisions](UIUX_V2_DECISIONS.md); [handoff](../HANDOFF_UIUX_V2.md) §§5, 8.

Owner instructions of 2026-11-12:
- Run the device checklist on the Pixel_7a emulator and label the results as emulator evidence.
- Fix every open P2/P3 from handoff §5, plus the P2s left by WP5–WP7.
- Merge the work that can be done here.
- **Final acceptance stays PENDING** until the owner runs the real-phone checklist and the 8-user study (§7.15). Nobody claims those results.

**Branch:** `uiux/wp8` → PR to `main`. No GitHub Release.

## 1. Goal and scope

Prove, with evidence that can be collected on this machine, that the new experience holds together. Close the open defects from earlier gates, and leave a clear, honest record of what still needs a phone and real people.

### In scope

**Open P2/P3 fixes from handoff §5:**

| ID | Item | Fix |
| --- | --- | --- |
| WP1-1 | `verify.sh` skips the JDK fallback when `JAVA_HOME` is empty and `/bin/java` exists | Test for an empty or unset `JAVA_HOME` separately |
| WP1-2 | `AsaColorContrastTest` uses JVM reflection in `commonTest` | Read the public `RippleDefaults.RippleAlpha` |
| WP1-3 | `AsaComponentsUiTest` draft assertion compares a constant; reading-order test only checks presence | Assert the edited draft survives; assert traversal order by bounds |
| WP1-4 | No APK size evidence | Measured against `dce2952` (pre-WP1), recorded in KNOWN_ISSUES |
| WP1-6 (P3) | OFL link in `THIRD_PARTY_NOTICES.md` is relative to the wrong folder | `../third_party/...` |
| WP2-1 | `ProfileFormViewModel` locks every control forever if loading fails | Load error state, “Thử lại” button, test |
| WP2-2 | No test for a chat request arriving while the welcome screen is up | Navigation test |
| WP2-3 | `Wp2WelcomeGoldenTest` IME geometry uses the whole viewport | Assert the actions sit above the IME boundary |
| WP2-5 (P3) | Trailing blank line in `WelcomePrivacyProbes.kt` (and `README.md`) | Remove |
| WP3-1 | Finishing a suggested task is announced twice (result message + Asa's line) | Quest lines are not a live region; the result message announces |
| WP3-2 | Done task row uses primary colours, not the success palette the contrast test covers | Success container/on-container |
| WP3-3 | Restore test only covers Shop through activity recreation | Saved-state test with a fresh owner and view model; real scroll assertion |
| WP4-1 | Leaving Planner can cancel the pending section write | Write in `NonCancellable`; unit test with a held write |
| WP4-2 | Alarm consent flags lost on process restore; `declineFullScreen()` not persisted | Persist both; restore test |
| WP4-3 | Restored invalid raw time in the schedule preview lets Lưu enable | Recompute validity from the restored raw text; restoration test |
| WP4-4 | `wp4Complete` does not prove a control is inside the content area | Compare clipped and unclipped bounds |

**WP5–WP7 leftovers:**
- The scripted chat reply says “Asa Coin” while the UI says “xu”. Use “xu” in every user-visible reply.
- A pending greeting pushes the returning bubble away from its edge. Align the bubble to its edge inside the overlay window.

**Evidence:**
- **Upgrade on the emulator.** Install a debug build of `dce2952` (Room 12, before WP1), create coins, an item, an alarm and a schedule, then install the current build over it. Check that the data is kept, there is no second welcome gift, and no onboarding re-prompt.
- **Emulator device checklist** (§8 of the handoff, §7.14):
  - first run in under 60 s;
  - Back, tabs, rotation, 200% text, animator scale 0, process restore;
  - alarms: lock screen with the exact and full-screen permission combinations, Doze, reboot (Direct Boot), snooze/dismiss/timeout;
  - chat offline / airplane mode;
  - overlay (done in WP7).
  Phone-only items stay PENDING.
- **Acceptance record.** `docs/ACCEPTANCE_UIUX_V2.md` maps every §7.12 criterion and every §9.3 decision to its evidence or to PENDING.
- **README / navigation docs:** remove stale descriptions (old tab names, wizard, House).

### Out of scope

- The 8-user study and real-phone runs. A protocol is written for the owner; no results are claimed.
- Any change to §8.5 rules (prices, rewards, IDs, ledger, idempotency).
- Server, deployment, signing, Release.
- Overlay colours following the in-app theme. It stays a documented P2, because the service would have to read Room on every start.

## 2. Tests

Each fix above gets the named test. New tests go to `scripts/required-tests.txt`, and the floors are raised to the new counts. Goldens change only where a fix changes pixels: the done-task row and the bubble alignment. Every changed image is reviewed.

## 3. Acceptance (master plan §7.12)

| Criterion | Evidence |
| --- | --- |
| First run under 60 s | Emulator timing from install to Home; the user study stays PENDING |
| §9 decisions recorded | `ACCEPTANCE_UIUX_V2.md` table against `UIUX_V2_DECISIONS.md` |
| No placeholder on main flows | Existing tests plus a grep check, recorded |
| No wrong offline/online copy | WP6 tests; “Asa Coin” fixed |
| Upgrade keeps coins, items, alarms, schedule; no repeat gift; no onboarding re-prompt | Room migration tests plus the emulator upgrade from `dce2952` |
| Denied permissions keep the app usable | Existing tests plus an emulator run with everything denied |
| 200% text keeps main actions | Golden matrix plus an emulator run at 200% |
| TalkBack completes main tasks | Semantics tests; the interactive walk is PENDING (phone) |
| Device QA has results and limits | KNOWN_ISSUES emulator sections; phone PENDING |
| Goldens reviewed by eye | Per-WP review records |
| README / nav docs current | Doc diff |
| `verify.sh` green; no Release | Run log; no `gh release` |

## 4. Gate, risks and steps

**Gate.** GO-WITH-NOTES is allowed only for the parts done here. The PR and the report must say that final acceptance is PENDING on phone evidence and the user study.

**Risks.**
- Building the old commit on Windows. Done: it built.
- Emulator reboot flakiness. Use `adb reboot` and wait for `sys.boot_completed`.

**Steps.**
1. Code and test fixes.
2. Goldens.
3. Upgrade test and emulator checklist.
4. Docs and the acceptance record.
5. Verify, self-gate, PR, merge, APKs.

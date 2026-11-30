# UI/UX V2 acceptance record

**Status: PENDING final acceptance.** Everything that can be shown on the development machine is linked below. The real-phone checklist and the 8-person study are not done, and nobody claims their results. The owner closes this record after running them.

Sources: [master plan](plans/UIUX_V2_PLAN.md) §§7.12–7.15 and 9.3, [owner decisions](plans/UIUX_V2_DECISIONS.md), [handoff](HANDOFF_UIUX_V2.md) §§5 and 8, and the device evidence in [KNOWN_ISSUES](KNOWN_ISSUES.md).

## 1. Master plan §7.12 criteria

| Criterion | Status | Evidence |
| --- | --- | --- |
| First run under 60 s | Emulator pass; study PENDING | Cold start 2.6 s; welcome → Home about 12 s with tool overhead (KNOWN_ISSUES, WP8) |
| §9 decisions recorded | Done | Section 2 below |
| No placeholder destination on main flows | Done | WP6 removed the Settings placeholder. WP8 deleted the unreachable `ChatScreen`/`HouseScreen` and their placeholder strings. `groups_inOrder_withoutPlaceholderOrApiKeyField` |
| No wrong offline/online copy | Done | WP6 chat modes and consent tests; the offline reply no longer mentions a server (WP6); replies say xu (WP8) |
| Upgrade keeps xu, items, alarms, schedule | Done | Room migration tests 1→15, plus the emulator upgrade from `dce2952` (Room 12) |
| New install gets no repeat gift | Done | `OnboardingNavigationTest`, WP2 welcome tests; one GIFT row after the upgrade |
| No onboarding re-prompt for a missing profile | Done | `room12User_withUnfinishedOldWizard_opensHomeDirectly`; the emulator upgrade opened Home |
| Denied permissions keep the app usable | Emulator pass | Every screen works with notifications, exact alarm and overlay denied. With exact alarm and notifications both denied an alarm cannot alert at all. The app now says so in red and offers "Bật thông báo" (`Wp9AlarmSilentUiTest`, emulator run in KNOWN_ISSUES) |
| 200% text keeps main actions | Done (host + emulator) | Golden matrix at fs200 in every WP; emulator Home and chat at 200%. Host tests now also check that operational labels do not overflow in Planner, editors, ringing, consent, Corner actions, chat above the IME, and the overlay panel. The phone walk is still pending |
| TalkBack completes main tasks | Host semantics done; phone PENDING | Heading, label, role and merged-switch tests (WP1–WP8); the interactive walk is a phone item |
| Device QA has results and limits | Emulator done; phone PENDING | KNOWN_ISSUES sections for WP2–WP8 |
| Roborazzi reviewed by eye, no blind bulk update | Done | Each WP report lists the changed images it reviewed |
| README and navigation docs current | Done | README intro, schema version and per-WP sections (WP8) |
| `verify.sh` green | Done | See the WP8 PR |
| No GitHub Release | Done | None created |

## 2. Owner decisions (§9.3) and where they landed

| Decision | Implemented as | Where |
| --- | --- | --- |
| Soft, modern, moderately anime look | V2 tokens, Be Vietnam Pro, `AsaV2Theme` | WP1 |
| IA: Hôm nay · Việc nhỏ · Lịch · Góc Asa | Four labelled tabs | WP3 |
| Onboarding: welcome with optional name | One welcome screen; the name is optional | WP2 |
| House merged into Góc Asa, no placeholder | The legacy House route opens owned decorations; the House screen is deleted | WP3, WP5, WP8 |
| Overlay optional, off by default | Asa nổi off on install; consent through `SYSTEM_ALERT_WINDOW` only | WP4/WP7 |
| Asa's tone: mình–bạn, short and warm | Copy keys `wp2_*` … `wp7_*` | All |
| Keep the current coin economy | §8.5 untouched: prices, rewards, ledger, idempotency | All |
| Outfits shown truthfully (sprite when needed) | `equipmentRequiresSprite`, sprite fallback | WP5 |
| Chat fully offline, online behind a gate | Offline by default; versioned consent; release builds offline-only | WP6 |
| Calendar: Day by default, Week optional | Planner Lịch trình / Báo thức with a remembered section | WP4 |
| Keep 06:00–22:00 in P0 | Stated in the schedule editor | WP4 |
| Font: Be Vietnam Pro (body), Nunito (headings, Cozy Clay) | Bundled, with the OFL notices | WP1, Cozy Clay |
| Nudges voluntary, not asked at first launch | Lời nhắn off; permission asked only when turned on | WP6 |
| Acceptance: verify, Roborazzi, device, user test | This record | WP8 |

## 3. Open items from earlier gates (handoff §5)

All "MỞ" items were fixed in WP8 with tests, except the device items (§4):
- **WP1:** 1 JDK fallback, 2 reflection, 3 assertions, 4 APK size, 6 OFL link.
- **WP2:** 1 load retry, 2 early chat request, 3 IME geometry, 5 trailing blank line.
- **WP3:** 1 double announcement, 2 success colours, 3 process-death restore. Testing item 3 also found and fixed a real scroll reset in Góc Asa.
- **WP4:**
  - 1 Planner write cancellation;
  - 2 alarm consent restore;
  - 3 schedule preview validity;
  - 4 bounds check, the Planner bar golden, an IME variant at 411 dp, and text-layout checks for operational labels. Resolved on the host (WP4-4). Phone TalkBack and 200% stay in section 4.

**FIX2-9 host coverage (F-P2-07).** Exactly what Robolectric checks now. It does not replace the phone checks in §4 (R-P1-03 stays waived):
- **Text in operational controls (`wp4LabelFits`).** Each text layout must stay inside the control's visible box. It must also stay clear of the pinned `time_actions`, `detail_top_bar` and schedule week header in the same window. This adds to the earlier checks: no overflow, no ellipsis, the icon-only allowlist. A probe test proves that text moved out of its control, or text under a pinned bar, fails the check.
  - Allowed: text inside a scroller of the control (it is reached by scrolling), and an outlined field's floating label up to half its height above the outline.
  - **Limit:** the default Robolectric graphics measures text with its real height but only a few pixels wide. So vertical containment is real, but horizontal containment and line width only hold for wide faults. Native graphics cannot be used in these Room-backed tests: SQLite's native library is already loaded in the other sandbox.
- **Schedule editor at 360/411 dp, 200% text, an IME variant and landscape.** Covers the start and end pickers in numeric mode (hour and minute fields) and in dial mode, both mode chips, and all seven weekday chips. Each is ≥48 dp, fully visible after scrolling and labelled. The alarm editor also checks its hour and minute fields. One exception: at 360 dp the dial is taller than the editor body, so the test only checks that it scrolls into view. 200% opens in numeric mode (KNOWN_ISSUES, P3).
- **Shop details modal.** Shift-Tab moves focus and keeps it inside the modal. A tap on the scrim above the sheet closes it, and focus returns to the item that opened it.
- **Settings online consent.** Covered with an empty draft and with a kept draft. Accepting stores online and the consent version, makes no `chat.*` gateway call, and adds no transcript line.

Remaining P2s, documented and not fixed:
- Chat at 360 dp, 200% text and an open keyboard with a two-line draft: the cramped body is shorter than one line. The send-failed notice can only be scrolled, not read whole (KNOWN_ISSUES, FIX2-9).
- Asa nổi follows the system light/dark setting, not the in-app theme.
- Windows-recorded goldens may differ by antialiasing on Linux.

## 4. Real-phone checklist (owner)

Use one near-stock Android phone and one OEM phone with strict background limits. Record the model, Android version, date, pass/fail and limits in KNOWN_ISSUES:

- **Alarms:**
  - lock screen with exact allowed/denied × full-screen intent allowed/revoked;
  - Doze;
  - reboot before the first unlock (Direct Boot);
  - snooze ×3, dismiss, and the 10-minute timeout without a repeat reward;
  - revoking the exact permission and coming back.
- **Asa nổi:** grant, drag, Ẩn, Hiện lại from the notification, Tắt, OEM battery limits, and reboot (it must not auto-start).
- **Live2D on a real GPU:** start, tap, leave Home, open chat, rotate; GL failure falls back to the sprite.
- **Chat:** Vietnamese IME, airplane mode, TTS without a Vietnamese voice, closing the sheet while it reads.
- **Góc Asa:** buy, equip and eat loops; rapid taps; process restore.
- **Accessibility:** a TalkBack walk of the tasks in §5; 200% text; animator scale 0.

## 5. User study protocol (§7.15)

Eight people across the three target groups (students, early-career workers, people on shift or irregular schedules). Do not treat the result as representative of all Vietnamese Gen Z.

Use one phone with the release build. Start from a fresh install for the first two tasks, and give no hints. For each task, record whether it was done unaided, the number of taps, where the person hesitated, and what they said.

| # | Task | Observe |
| --- | --- | --- |
| 1 | Open the app for the first time | Do they understand the value before being asked for anything? |
| 2 | Enter without filling a profile | Is the way forward clear? |
| 3 | Find and set an alarm | Do they find Lịch › Báo thức? |
| 4 | Add a weekly schedule item | Do they understand it repeats every week? |
| 5 | Finish one small task | Do they understand self-confirmation and the xu reward? |
| 6 | Buy and use an item | Do they see the result on Hôm nay? |
| 7 | Message Asa offline | Do they understand the replies are built-in? |
| 8 | Turn off Asa nổi | Can they tell Ẩn from Tắt? |

Fix problems that stop people from finishing a task before cosmetic preferences.

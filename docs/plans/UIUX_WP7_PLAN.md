# WP7 implementation plan — Asa nổi và hoàn thiện renderer

**Status:** Ready for implementation; no verification is claimed by this document.

**Planning baseline:** `7d6977b` (WP6 merged), inspected 2026-11-12.

**Authority:** [approved overhaul](UIUX_V2_PLAN.md) §§1.5, 1.12, 6.28–6.30, 7.11, 8.5. Owner instructions of 2026-11-12: real-device gates are waived for WP5–WP7 and replaced by emulator QA; signed APKs are skipped until the keystore is available on this machine.

**Branch:** `uiux/wp7` → PR to `main`.

## 1. Goal and scope

The user understands what Asa nổi does before granting anything, sees an honest status, and can always tell how to hide or turn it off. The renderer work is a check: Home must stay usable on fallback and with reduced motion, and the dark room stops glaring.

### In scope

- **Consent (§6.29).**
  - Copy: title “Cho Asa xuất hiện trên ứng dụng khác?”; body text; the line “Bạn có thể ẩn hoặc tắt ngay từ Asa nổi.”
  - An in-app preview (Asa on an illustrated app background), which needs no permission.
  - Buttons: primary “Mở cài đặt quyền”, secondary outlined “Để sau”. The duplicate text “Quay lại” button is removed; the top-bar back stays.
  - The destination opts into `AsaV2Theme`, like Cài đặt.
- **Cài đặt Asa nổi (§6.28).** In the existing group:
  - The same preview at the chosen size.
  - The switch.
  - Size chips Nhỏ / Vừa / Lớn, visible even while off. The size can be picked first; the preview needs no permission.
  - One status line: waiting for permission, missing, revoked, start failed, notifications blocked, or on.
  - One help line explaining tap, Ẩn and Tắt.
- **Bubble panel (§6.30).**
  - A compact card with a header (“Lối tắt” and a close button).
  - Three navigation rows: Mở AsaLife, Việc nhỏ, Báo thức.
  - A divider, then two display-control rows with one supporting line each. No filled primary buttons.
  - Tapping Asa again closes the panel; the greeting only plays on open.
  - The overlay uses `AsaV2Theme`, following the system light/dark setting.
- **Dark room (P1, §1.5).** In a dark colour scheme, `AsaRoom` draws a translucent scrim over the room and decorations but under the character. Asa keeps full brightness.

### Out of scope

- State machine, service, window flags and position logic (`FloatingAsaStateMachine`, `FloatingAsaService`, `OverlayWindowHost` geometry, `BubblePosition`). They already meet the safety criteria and are kept as they are.
- Character size tuning after device QA (needs a phone, carried to WP8). Live2D in the bubble (forbidden). New permissions. Accessibility Service (forbidden).
- Any change to rewards, ledger or other §8.5 rules. Bubble taps stay reward-free (`BubbleTapNoRewardTest`).

## 2. Current behaviour and decisions

| Area | Today | WP7 decision |
| --- | --- | --- |
| Consent | Title “Asa nổi”, two filled buttons plus a text Back, no preview | §6.29 copy, preview, primary/secondary hierarchy |
| Settings section | Switch; size chips only while on; one banner; no preview or help | Preview + chips always; one status line; help line |
| Switch while not granted | Stays off (`awaitingConsent` keeps `enabled = false`) | Kept; tested |
| Panel | Five filled buttons, same weight, no close | Grouped card, close button, tap toggles |
| “Ẩn” meaning | `UserHide` sets `userHidden`; it is cleared by opening AsaLife (`FloatingAsaStartup` → `UserShow` + `AppForeground`) or by the “Hiện lại” notification action | Copy: “Hiện lại khi bạn mở rồi rời AsaLife, hoặc chạm “Hiện lại” trong thông báo.” |
| “Tắt” meaning | `stopFromUser` writes `enabled = false`, closes the session, stops the service; nothing restarts it | Copy: “Tắt hẳn. Bật lại trong Cài đặt của AsaLife.” |
| Reboot | No overlay start from any boot receiver; startup only from the activity | Kept; documented |
| Outside touches | `WRAP_CONTENT`, `FLAG_NOT_FOCUSABLE or FLAG_NOT_TOUCH_MODAL` | Kept; existing `FloatingAsaServiceTest` |
| Rotation / cutouts | `BubblePosition` clamps to the safe area | Kept; existing `BubblePositionTest` |
| Renderer leaving Home | `Live2DStage` pauses on `ON_PAUSE`; the view releases on detach | Kept; existing `Live2DReleaseCoordinatorTest`, `CharacterInteractionUiTest` |
| GL failure | `Live2DFailureGate` → sprite, retry possible | Kept; existing `HomeLive2DSlotUiTest` |
| Reduced motion | Static art, immediate bubble | Kept; existing `zeroScaleAndReducedMotion_keepStaticArtAndImmediateBubble` |
| Dark room | Full-brightness room in dark theme | Scrim in dark schemes only |

## 3. Code changes

- `feature/overlay/OverlayConsentScreen.kt`: new layout; new `FloatingAsaPreview` composable (shared with Settings) in `feature/overlay/FloatingAsaPreview.kt`.
- `feature/overlay/FloatingAsaSettingsSection.kt`: preview, chips always, status line (`floating_asa_status`), help (`floating_asa_help`). `floating_asa_banner` stays as the tag for problem states, so existing tests keep their meaning.
- `feature/overlay/QuickActionsPanel.kt`: grouped card; new `onClose` (`quick_close`); same five action tags.
- `feature/overlay/FloatingAsaBubble.kt`: passes `onClose`; `AsaV2Theme` in `OverlayWindowHost.overlayContent`.
- `androidApp/.../overlay/FloatingAsaService.kt`: `onBubbleTap` toggles the panel and greets only on open; `OverlayWindowHost` wires close.
- `art/AsaRoom.kt`: dark scrim keyed on `MaterialTheme.colorScheme.background.luminance() < 0.5`.
- `app/AppNavGraph.kt`: consent destination inside `AsaV2Theme(darkTheme = asaDarkTheme())`.
- Strings: new `wp7_*` keys. `overlay_action_*` and `overlay_consent_*` stay for the notification channel and older callers if they are still referenced; unused ones are removed.

## 4. Vietnamese copy (new `wp7_*` keys)

- Consent title: “Cho Asa xuất hiện trên ứng dụng khác?”
- Consent body: “Asa sẽ hiện thành một nhân vật nhỏ khi bạn bật. AsaLife không đọc nội dung màn hình của ứng dụng khác.”
- Consent controls line: “Bạn có thể ẩn hoặc tắt ngay từ Asa nổi.”
- Consent next step: “Bước tiếp theo mở cài đặt của máy. Hãy bật “Hiển thị trên ứng dụng khác” cho AsaLife rồi quay lại.”
- Consent buttons: “Mở cài đặt quyền” / “Để sau”.
- Preview label: “Xem trước”.
- Status lines:
  - “Đang chờ bạn cấp quyền trong cài đặt của máy.”
  - “Đã bật. Asa hiện khi bạn rời AsaLife.”
  - Missing, revoked, start failed and notifications blocked keep their current wording.
- Help: “Chạm Asa để mở lối tắt. Ẩn: Asa hiện lại khi bạn mở rồi rời AsaLife. Tắt: tắt hẳn cho đến khi bạn bật lại ở đây.”
- Panel:
  - Header “Lối tắt”, close “Đóng lối tắt”.
  - Navigation rows: “Mở AsaLife”, “Việc nhỏ”, “Báo thức”.
  - “Ẩn Asa”, with the line “Hiện lại khi bạn mở rồi rời AsaLife, hoặc chạm “Hiện lại” trong thông báo.”
  - “Tắt Asa nổi”, with the line “Tắt hẳn. Bật lại trong Cài đặt của AsaLife.”

## 5. Tests

- `Wp7OverlayUiTest` (app):
  - `consent_copyHierarchyAndPreview`: the title and the “không đọc nội dung màn hình” text are shown; primary and secondary controls are distinct; the preview is shown.
  - `settings_notGranted_neverShowsSwitchOn`: switch off with the waiting status.
  - `settings_revoked_returnsToOffWithStatus`.
  - `settings_sizeChipsAndPreview_workWhileOff`.
  - `settings_onStatus_andHelpExplainHideAndStop`.
  - `panel_groupsNavigationAndControls_withClose`: order, divider, close callback, 48dp targets.
  - `panel_at200PercentFont_staysUsable`.
- `FloatingAsaServiceTest` (app): `tapTogglesPanel_greetingOnlyOnOpen`.
- `Wp7GoldenTest`:
  - Consent, settings section (off / waiting / on / revoked), panel, size previews.
  - Each at 360 and 411 dp, light and dark, font 100% and 200%.
  - Room dark scrim on Home.
- Updated tests:
  - `OverlayConsentUiTest` copy assertion follows the new text.
  - `QuickActionsUiTest` keeps the five-action order.
- Existing safety tests remain required. New entries go to `scripts/required-tests.txt`, and the floors are raised to the new counts.

## 6. Acceptance (master plan §7.11)

| Criterion | Evidence |
| --- | --- |
| No Accessibility Service | Manifest unchanged; existing manifest checks in `verify.sh` |
| Overlay only via `SYSTEM_ALERT_WINDOW` + consent | Unchanged permission set; consent UI test |
| No fake switch while not granted | `settings_notGranted_neverShowsSwitchOn`, `OverlayConsentUiTest` |
| Revocation returns UI to the right state | `settings_revoked_returnsToOffWithStatus`; existing VM `onResume` path |
| Five functions present | `panel_groupsNavigationAndControls_withClose`, `QuickActionsUiTest` |
| Ẩn / Tắt explained per state machine | Copy in §4 checked against §2; UI test |
| Outside bubble does not block other apps | Existing `addView_usesOverlayTypeAndPassesOutsideTouches…` |
| Safe area on rotation | Existing `BubblePositionTest` rotation/cutout cases |
| No auto start after reboot | No overlay code in boot receivers; startup only from activity |
| No Live2D in the bubble | Bubble keeps `AsaCharacter` sprite |
| Renderer stops when leaving Home | Existing lifecycle pause + release tests |
| GL failure → sprite, Home usable | Existing `HomeLive2DSlotUiTest` |
| Reduced motion keeps feedback | Existing `CharacterInteractionUiTest` |
| Roborazzi consent, panel, sizes, states; verify green | `Wp7GoldenTest`, `verify.sh` |

## 7. Gate, risks and steps

**Gate.** The reviewer checks:
- the diff against this plan;
- the Ẩn/Tắt copy against the state machine;
- every changed PNG (including the dark-room images);
- 48dp targets and contrast via the existing tokens;
- no new permissions, dependencies or secrets.

Device checks (overlay on top of other apps, drag feel, OEM background limits, GL on a real GPU) are recorded as emulator results and carried to WP8.

**Risks.**
- The room scrim changes every dark-theme Home or Corner golden. Each changed image is reviewed; light images must stay identical.
- The overlay theme switch changes bubble colours. Reviewed in the goldens.

**Steps.**
1. Preview, consent and settings section, plus tests.
2. Panel, close and tap toggle, plus tests.
3. Room scrim.
4. Goldens, floors, docs.
5. Verify, self-gate, emulator QA, PR.

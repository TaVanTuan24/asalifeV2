# Known issues

## Pending device checks (WP2)

Host tests do not replace a device pass. This environment has no emulator or KVM, so the WP2 device gate stays pending for the final acceptance pass. Record the model, API level, result, and any limitation for each check:

- Fresh install opens welcome, then Home, with one gift and no inserted gender, age, or occupation.
- Upgrade from a Room 12 database opens Home, including an install that never finished the old wizard.
- Vietnamese IME and system Back on welcome and the optional profile editor.
- System font scale 200%.
- TalkBack reading order and actions.
- Animator duration scale 0.
- System process restoration with the task retained.
- Direct ringing entry while welcome is still unfinished.

Until those results are recorded, call WP2 host-ready only. Do not treat it as fully complete.

## Pending device checks (WP3)

Host tests do not replace a device pass. This environment has no emulator or device. On 2026-11-11 the owner waived the WP3 device gate for that reason and carried it to WP8 acceptance. No model, API level, or observed device result is attached, because none was collected. An earlier pixel_api36 emulator stayed adb-offline. Do not invent those results, and do not treat the missing device pass as a WP3 merge failure.

Record the model, API level, result, and any limitation for each check during WP8:

- Uncoached path: open the app, find the alarm, go back, and complete a task. Note completion, taps, and hesitation.
- System Back, including an open schedule sheet.
- Tab and scroll restoration, including process restoration.
- Bubble alarm and quest entry, and a chat notification draft.
- Rotation, the schedule sheet open and close, and font scale 200%.
- TalkBack reading order and actions.
- Animator duration scale 0.
- Real sprite and Live2D feet, aspect, and lifecycle. Host screenshots do not satisfy this.

Until those results are recorded, call WP3 host-ready only. Do not treat the device gate as complete.

## Pending device checks (WP4)

Host tests do not replace a device pass. This environment has no emulator or device. On 2026-11-11 no model, API level, or observed device result was collected. Phrase interpretation stays off in production. The device reliability gate is **PENDING / NO-GO**.

Record the model, API level, date, result, and any limitation for each check:

- Locked screen with exact alarm allowed and denied, and full-screen intent allowed and revoked. Confirm the real ring, notification, sound, and a visible stop. Private labels stay generic while locked.
- Doze, and notifications denied. Record what actually arrives and whether dismiss and snooze still work.
- Reboot, including before the first unlock. Confirm Direct Boot re-arm, the generic locked UI, and post-unlock persistence and reward behavior.
- Revoke exact alarm permission and return from Settings. The capability warning must follow a fresh snapshot, and alarm rows must remain.
- Three snoozes, dismiss, and timeout. Existing 5 minute / 3 snooze / 10 minute rules, with no repeat reward.
- TalkBack, 200% font, IME, portrait, and short landscape. Complete a manual schedule edit, decline alarm consent, and stop a ring without an unreachable essential action.

Until those results are recorded, call WP4 host-ready only. Do not treat the device gate as complete.

## Pending device checks (WP5)

On 2026-11-12 the owner waived real-device gates for WP5–WP7 and asked for emulator testing instead. Real-phone results stay carried to WP8. Emulator runs are labelled as such and do not certify GL rendering, OEM behaviour, or TalkBack on a phone.

Record the model, API level, date, result, and any limitation for each check:

- The three item loops (outfit or accessory, food, decoration): earn, buy from the details sheet, use, return to Hôm nay, reopen.
- Rapid repeated taps on Mua and Mời Asa ăn.
- Process recreation with an unresolved purchase and an unresolved food use.
- Airplane mode (all writes are local; confirm nothing waits on the network).
- System font 200%.
- TalkBack: focus order, reading of price and shortfall, closing the details sheet, focus returning to Xem món.
- Animator duration scale 0 / reduced motion.
- Home switches to the sprite when Live2D is on and an unsupported wearable is equipped, and back to Live2D when it is removed.
- Native renderer startup and fallback, observed separately from fake host content.

Emulator pass, 2026-11-12, Android Studio AVD Pixel_7a (sdk_gphone64_x86_64), Android 17 / API 37, 1080×2400 @ 420 dpi, WP5 debug build installed over the existing emulator profile:

- Upgrade install kept the existing data (owned and equipped Bộ đồ ngủ, today's quests already claimed). Pass.
- Góc Asa list, Cửa hàng, and the Mũ beret details: price, `Bạn có 0 xu, còn thiếu 80 xu.`, disabled Mua, the 2D explanation, and Xem việc nhỏ opening Việc nhỏ. Pass.
- System Back closes the details sheet before leaving Góc Asa. Pass.
- Process death (`am kill` in the background) and relaunch restored the open details sheet for the same item. Pass.
- System font 200%: the preview starts collapsed, the details header stacks, and Mua / Xem việc nhỏ stay reachable. Pass.
- Landscape: the preview starts collapsed and the list scrolls. Pass.
- Animator duration scale 0: the Corner preview renders and nothing crashed. Pass.
- Not covered on the emulator: the three buy-and-use loops (the existing profile had 0 xu and today's rewards were already claimed; a fresh secondary-user profile was abandoned after the emulator hung and had to be restarted), rapid taps on a real purchase, airplane mode, an interactive TalkBack walk (labels were checked in the accessibility tree only), and Live2D switching. These loops are covered by the real-file Room host tests in `Wp5CornerFlowTest`, which is not device evidence.

Until the phone results are recorded, call WP5 host-ready and emulator-checked only.

## Pending device checks (WP6)

Real-phone checks stay carried to WP8. Record the model, API level, date, result, and any limitation:

- Chat with the Vietnamese keyboard: composer above the IME at compact and tall heights, typing while Asa answers.
- No network: offline chat still answers; in a build with a server, the online fallback notice and retry.
- TTS without a Vietnamese voice: the notice appears and nothing hangs; closing the sheet while reading stops speech.
- Theme Theo máy / Sáng / Tối across Home, Việc nhỏ, Lịch, Góc Asa, Cài đặt and the chat sheet.
- Lời nhắn: off on a fresh install; turning it on asks for notification permission at that moment; denial is explained.
- TalkBack through Cài đặt groups and the online consent.

Emulator pass, 2026-11-12 16:24–16:40 UTC+7, Android Studio AVD Pixel_7a (sdk_gphone64_x86_64), Android 17 / API 37, 1080×2400 @ 420 dpi, WP6 debug build on a fresh install (uninstalled first). The debug build has a backend URL, so the online switch is visible; no server was running.

- Fresh install: welcome, then Hôm nay. Chat opens as "Ngoại tuyến · câu trả lời có sẵn trên máy" with the greeting and three starters above the composer. Pass.
- A starter fills the composer and does not send. Sending in offline mode shows no consent and gets the local reply. Pass.
- "Bật trò chuyện trực tuyến" opens the consent with the full list of what is sent; "Dùng ngoại tuyến" keeps offline mode. Pass.
- Cài đặt groups in order: Về bạn, Giao diện, Asa, Âm thanh, Lời nhắn, Asa nổi, Dữ liệu và trò chuyện, Giới thiệu (version 0.1.0, Live2D and font notices). No API key or server field. Pass.
- Tối applies at once and survives an app reinstall-over and relaunch. Pass after the system-bar fix below.
- Lời nhắn and Asa nổi are off on a fresh install. Turning Lời nhắn on asks for notification permission at that moment; "Don't allow" leaves it off with an explanation. Pass.
- Xóa lịch sử trò chuyện with no online consent: the dialog does not mention the server; after Xóa the notice reads "Đã xóa lịch sử trên máy." and the chat is empty. Pass.
- Found and fixed during this pass: the local reply said the server had not answered even in offline mode; status-bar icons stayed dark on the dark theme; the Asa nổi switch row was indented; the label of a Cài đặt switch was not tappable and not read with the switch.
- Not covered on the emulator: an online send and remote delete (no server), the Vietnamese keyboard, TTS without a Vietnamese voice, and an interactive TalkBack walk.

Until the phone results are recorded, call WP6 host-ready and emulator-checked only.

## Pending device checks (WP7)

Real-phone checks stay carried to WP8. Record the model, API level, date, result, and any limitation:

- Overlay on a near-stock phone and on an OEM with strict background limits (Xiaomi, Oppo, Samsung): grant, show over another app, drag, Ẩn, Hiện lại from the notification, Tắt, and a reboot with Asa nổi on (it must not start by itself).
- Drag feel and edge anchoring with a finger; rotation with the panel open; display cutouts.
- Live2D on a real GPU: start, tap, leave Home, open chat, rotate; GL failure falling back to the sprite.
- Character size on Home after device QA (P1 in the plan, not tuned on the emulator).
- TalkBack: the bubble reads “Asa nổi. Chạm để mở lối tắt.” with a click action, and the panel rows read their detail lines.

Emulator pass, 2026-11-12 18:09–18:31 UTC+7, Android Studio AVD Pixel_7a (sdk_gphone64_x86_64), Android 17 / API 37, 1080×2400 @ 420 dpi, WP7 debug build installed over the WP6 emulator profile (dark theme). Setup and permission flow:

- Cài đặt Asa nổi: the preview and size chips work while off; picking Lớn updates the preview label. Pass.
- Turning it on opens the new consent; Mở cài đặt quyền opens the system list (Android 11+ ignores the package and shows the list, which the consent copy explains). After granting AsaLife and returning, the switch reads on with “Đã bật. Asa hiện khi bạn rời AsaLife.” Pass.
- Asa nổi appears over the launcher at size Lớn. Pass.

Panel, Ẩn and Tắt:

- A plain tap opens the panel. Pass after the fix below.
- The panel did not move between 1 s and 6 s after opening: the screenshots are identical. Pass after the fix below.
- The close button closes the panel without opening the app. Pass.
- A tap beside the bubble reached the launcher and opened Phone. Pass.
- Ẩn Asa hides the bubble and the notification switches to the hidden text. Opening AsaLife and leaving again brings Asa back. Pass.
- Tắt Asa nổi stops the service and removes the notification. Reopening the app does not restart it, and Cài đặt shows off with the size kept. Pass.

Revocation:

- Turning it on again with permission already granted starts directly. Revoking `SYSTEM_ALERT_WINDOW` through `appops` (as the system toggle would) and reopening the app shows off plus the revoked line, and the service stops. Pass.

Found and fixed during this pass:
- A plain tap never opened the panel, because the tap handler sat inside a drag detector that only fires past touch slop. Earlier host tests called `onBubbleTap()` directly.
- The greeting disappeared after 3 s while the panel was open, so the rows jumped and a tap aimed at the close button opened AsaLife.
- The consent preview ignored the size already chosen.

Open P2: when Asa returns with a greeting still pending, the wide greeting bubble briefly pushes Asa left of the edge until it fades. This behaviour predates WP7.

Not covered on the emulator: an OEM battery-restricted device, reboot with Asa nổi on, rotation with the panel open, a real GPU, and an interactive TalkBack walk.

Until the phone results are recorded, call WP7 host-ready and emulator-checked only.

## Integration evidence (WP8)

Collected 2026-11-12, 22:00–23:30 UTC+7, on this Windows machine. Emulator runs used Android Studio AVD Pixel_7a (sdk_gphone64_x86_64), Android 17 / API 37, 1080×2400 @ 420 dpi, with the WP8 debug build unless stated otherwise. This is emulator evidence only; it does not replace a phone.

### APK size (WP1 P2)

| Build | `dce2952` (before WP1) | WP7 `main` `523ad20` | Change |
| --- | --- | --- | --- |
| Release, unsigned | 26,943,070 B | 27,357,968 B | +0.40 MiB |
| Debug | 32,273,541 B | 33,283,640 B | +0.96 MiB |

Release grows by less than the 0.5 MiB threshold. The compressed entries account for the growth:
- dex (new Compose screens): +0.23 MiB release, +0.39 MiB debug;
- assets (three Be Vietnam Pro weights, about 400 KiB uncompressed): +0.16 / +0.18 MiB.

The debug build carries unminified code, which is why it grows more.

### Upgrade from Room 12

1. A debug build of `dce2952` was installed on a clean emulator.
2. In that build:
   - finished the old 4-step wizard (Lan, 20);
   - completed two tasks (+30, +20);
   - bought Mũ beret (−80);
   - added an alarm at 08:00 on T2 and T4;
   - added a weekly schedule entry "Hoc Toan", T3 08:30–12:00.
3. The database was pulled through `run-as`.
4. The current build (WP7 debug, schema 15) was installed over it with `adb install -r`, and the database was pulled again.

Results:
- `user_version` 12 → 15.
- Balance 20 xu, from the same four ledger rows (GIFT 50, REWARD 30, PURCHASE −80, REWARD 20). Still exactly one gift.
- `accessory_beret` owned and shown as worn.
- The same alarm row and next trigger (Thứ Hai 08:00).
- The same schedule row.
- Profile kept.
- `onboardingComplete` stays 1. The app opens straight to "Chào Lan", with no welcome and no profile prompt.
- New chat columns default to offline (`chatOnline` 0, `chatConsentVersion` 0).

Pass.

### Emulator checklist

- **First run:** fresh install, cold start 2.6 s (`am start -W`). Welcome to Home was 12 s, including about 2 s of tool polling per step and excluding reading time. Pass against the 60 s target. The user study still measures understanding.
- **Process death:**
  - Góc Asa › Cửa hàng scrolled, then `am kill` in the background, then relaunch. Before WP8 the section came back but the list reset to the top. Fixed in WP8 (`AsaCornerHost`); the list now returns to the same rows. Pass.
  - "Don't keep activities" kept the position before and after the fix.
- **Alarm, exact denied and notifications denied (fresh install defaults):**
  - At fire time Android refused the background foreground-service start (`Background started FGS: Disallowed`).
  - The fallback notification was then dropped because notifications were off, so the alarm made no sound and showed nothing.
  - The app had warned "Báo thức hiện có thể trễ.", and its status lists notifications off.
  - With both permissions denied the alarm cannot alert at all, so "có thể trễ" understated the risk. **Fixed after WP8 (owner chose "Sửa ở đây", 2026-11-13):**
    - The Báo thức status now says in red that the alarm will not ring, with a "Bật thông báo" button right under the warning.
    - The exact-alarm consent screen warns that "Dùng gần đúng" stays silent while notifications are off.
    - On the emulator, with exact denied and notifications revoked, the warning and button appeared. The button opened AsaLife's notification settings, and after allowing notifications the status went back to "Báo thức hiện có thể trễ.". The consent warning appeared too.
    - Android still cannot alert in this state, so the warning can only explain the problem; the app cannot work around it.
    - **Exact allowed, notifications off** (stays "có thể trễ"): with AsaLife in the background (`uidState: RCVR`), the ring service started at 10:04 (`FGS: Allowed`, reason `ALARM_MANAGER_ALARM_CLOCK`) and alarm audio played. An earlier run at 09:51 with the app in front rang and stopped itself after the 10-minute timeout.
    - In that state the ring notification is hidden, and before the fix opening AsaLife showed no ringing screen, so the sound only stopped at the 10-minute timeout. **Fixed 2026-11-13:** opening the app during a ring now opens the ringing screen.
      - Emulator, 13:20, app in the background: the ring started (`FGS: Allowed`), the launcher opened the ringing screen, and "Tắt báo thức" stopped the audio and the service. Opening the app again showed the alarm list, not the ringing screen.
      - The first try launched the screen from `onStart` and crashed the framework (`TopResumedActivityChangeItem`, API 37). The launch now runs after `onResume`.
    - Reviewing those goldens showed that the WP4 capture helper counted rows hidden behind the action bar drawn over a list as visible. The helper now treats the bar as covering. Eight older 411 dp, 200% images (`alarms_limited`, `capabilities_expanded` top, `legacy`, `week`, light and dark) had captured their target behind the bar and were re-recorded; only the scroll position changed. The four `capabilities_expanded` action images also show "Thông báo đang bật", because the limited fixture now has notifications on. All were checked by eye.
- **WP4-4 text overflow (host, 2026-11-21):** the geometry helper now reads descendant text layout for operational labels and rejects width or height overflow and ellipsis. Wp4AlarmUiTest.operationalLabels_haveNoOverflow_inPlannerAndIme and Wp4ScheduleUiTest.operationalLabels_haveNoOverflow_at200PercentAnd411Ime cover the real Planner bar, editors including start and end, alarm time mode and weekday preset, schedule weekday preset and category, ringing stop/snooze, exact-alarm consent, and full-screen consent at 360/411 dp and 200%, including 411 dp IME and short landscape. Corner actions compare unclipped size with the clipped box before the viewport check. Chat close and the mode switch stay fully visible above the IME in both sheet states. The overlay bubble and panel are checked against an inset-safe rectangle at every size and edge. This closes the host part of WP4-4. Phone TalkBack, Vietnamese IME, and a 200% walk remain PENDING.
- **Alarm, exact denied, notifications allowed:**
  - The FGS start was refused, and the fallback notification appeared at 23:12 on the `alarm_fallback` channel (category alarm, insistent) with "Tắt báo thức" and "Báo lại 5 phút".
  - "Tắt báo thức" removed it. Pass.
- **Alarm, exact and full-screen intent allowed:**
  - Scheduled with `setAlarmClock` (window 0). At 23:16:00 the ring service started (`FGS: Allowed`).
  - The notification carried the full-screen intent. The emulator has no secure lock screen, so Android showed it as a heads-up instead of launching the ring screen.
  - The owner stopped the ring from the emulator. Pass for ring and stop. The lock-screen ring screen stays **PENDING**: a PIN was not set on the emulator, because that is a security setting.
- **Doze:** `dumpsys deviceidle force-idle` stopped at INACTIVE on this image, so deep Doze was not reached. **PENDING** (phone).
- **Reboot:** an exact alarm for 23:51 was re-registered after `adb reboot` (`alarm.FIRE`, and listed as the next alarm clock). Pass. Direct Boot before the first unlock needs a secure lock screen and stays **PENDING**.
- **200% text and animator scale 0:**
  - Home shows the suggested task, alarm and schedule cards. "Nhắn Asa" sits below the room and is reached by scrolling.
  - Chat at 200% sends and shows the reply.
  - Pass.
- **Airplane mode:** the offline chat reply arrived ("… đang trả lời ngoại tuyến. Bạn đang có 50 xu …"). Pass.
- **Landscape:** the chat sheet keeps the conversation, the composer and Gửi. Pass.
- **Overlay:** covered by the WP7 emulator pass above.

### Still PENDING on a phone (owner)

The real-phone checklist in handoff §8 is not done. Record the model, API level, date, result and limits for each item:
- lock screen in the 4 exact × full-screen combinations;
- deep Doze;
- Direct Boot before the first unlock;
- the snooze ×3 and 10-minute timeout loop on a device;
- OEM background limits for alarms and Asa nổi;
- real GPU Live2D (start, tap, leave Home, rotate);
- Vietnamese IME;
- TTS without a Vietnamese voice;
- an interactive TalkBack walk of the main tasks;
- the three item loops on a phone.

The 8-person study (§7.15) has a protocol in [`ACCEPTANCE_UIUX_V2.md`](ACCEPTANCE_UIUX_V2.md) and no results.

Final UI/UX V2 acceptance is **PENDING** until those results exist.

## Giọng Asa trên máy (PR #21 and #22, merged 2026-11-13)

- **APK size:** release-unsigned grew from 26.1 MiB to 98.2 MiB, and debug from 31.8 MiB to 103.5 MiB. Almost all of it is `libonnxruntime.so`: 38.9 MiB for x86_64 and 32.6 MiB for arm64, stored uncompressed.
- **ABI split (2026-11-13):** the build now makes one APK per ABI plus a universal APK (`splits.abi`, compression unchanged). Install the arm64 APK on a phone and the x86_64 APK on the emulator. `checkApkContents*` and `verify.sh` look at the universal APK, which still holds both ABIs.

  | APK | release-unsigned | debug |
  |---|---|---|
  | arm64-v8a | 57.8 MiB | 63.2 MiB |
  | x86_64 | 64.0 MiB | 69.4 MiB |
  | universal | 98.2 MiB | 103.5 MiB |
- **Emulator:**
  - Cài đặt › Âm thanh shows the Giọng Asa block under "Tự đọc tin nhắn từ Asa". Auto-read stays off, nothing downloads by itself, and there was no crash.
  - "Nguồn gói (kiểm thử)" appears only in debug builds.
- **Not tested here:** downloading the 497 MB pack from Google Drive, speech quality and speed, and memory use on a real phone. These come from the PR authors' phone runs and are not re-checked.
- **Kept from V2:** auto-read is off for new users. The branch's change that turned it on for everyone was not merged.

## Lịch trình week grid (branch feat/schedule-week-grid, 2026-11-17)

Emulator evidence on Pixel_7a (API 37, x86_64 debug build), not a phone:

- The grid shows T2–T6, 07:00–22:00, and opens scrolled to the current hour with today's column tinted. The day header stays pinned below the title while scrolling (that bug was found here and fixed).
- Tapping an empty T4 15h slot opened the editor prefilled with T4 15:00–16:00. Saving put the block on the grid.
- With no server, "AI điền lịch" is disabled and the notice says manual add still works. The AI fill flow and the preview-on-grid were **not** tried on the emulator because there is no schedule server; host tests cover them.
- Rules at 06:00–07:00 are no longer on the grid. They stay saved and are listed below it.

## Sao lưu dữ liệu (Android Auto Backup, 2026-11-17)

**What is backed up:** only `asalife.db` and its `-wal` and `-shm` files, for both cloud backup and device transfer.
- Not backed up: shared prefs, which hold the Ami voice choice and the device-specific `ort_provider`.
- Not backed up: `files/`, which holds the ~500 MB voice pack.
- Not backed up: device-protected storage. `mirrorDirectBoot` rebuilds the Direct Boot copy on the first launch.

**Alarm misses after a restore:** `AsaBackupAgent.onRestoreFinished` writes `no_backup/restored_from_backup`. On the first reschedule after a restore, past occurrences are recorded in `alarm_misses` without posting "Báo thức bị lỡ". The restored alarms were armed on the other phone, so these are not misses here.

**What carries over:**
- The chat `installId` moves with the database. The new phone continues the same server history.
- If the old phone keeps the app after a device transfer, both phones share that id.

**Emulator evidence:** Pixel_7a, API 37, 2026-11-17.
- **Debuggable builds are refused.** `bmgr backupnow` answers "Backup is not allowed" for a debuggable APK, even with `ALLOW_BACKUP` set. A debug build with `isDebuggable = false` (local only, not committed) backed up 1.6 MB through LocalTransport.
- **Restore matched.** After `pm clear` and `bmgr restore 1`, the restore brought back only `databases/`. `files/` and `shared_prefs/` stayed empty, and the marker was present. Row counts for wallet, alarms, schedule, inventory and chat matched the pre-backup copy.
- **After the restore:** the app opened on Hôm nay without the welcome. The marker was consumed and no notification was posted.
- **Not exercised here:** the profile had no enabled repeating alarm, so the silent-miss path was not exercised on the emulator. `AlarmBootTest.restoredBackup_recordsOldMissesWithoutNotifying` covers it on the host.
- **Still PENDING:** a real Google account backup and a phone-to-phone transfer.

## Cozy Clay UI (PR #64 to #68, emulator QA 2026-11-20)

**Emulator evidence:** Pixel_7a, API 37, debug build of main `917dfff`. Tested in light, dark and font scale 2.0. No crash.

**Works:**
- **Home HUD.** It showed real values: 50 xu, 0/4 việc nhỏ. After one task it read 80 xu, 1/4 without a restart. The chips open Việc nhỏ and Góc Asa.
- **Việc nhỏ.** The ring, the +N xu chips and the done check work. Only the suggested quest has the filled button.
- **Lịch.** The "Bây giờ" card showed "Đang diễn ra" for a 16:00–20:00 block at 17:00. Tapping it opens Sửa việc. Today's header is a pill.
- **Shop.** Two columns in normal text and one column at 2.0.
- **Dark mode.** All five screens read well.

**Fixed after QA:**
- At font scale 2.0 the HUD wraps to two rows and covered Live2D Asa's face.
- Fix: her Live2D box now starts below the HUD. Normal text is unchanged.
- `HomeHudGoldenTest.largeText_live2dAsaStartsBelowTheHud` covers it.

**Fixed in the P3 follow-up:**
- **Việc nhỏ layout.**
  - Quest rows now have a gap between the description and the button.
  - The hero title and coin line use balanced line breaks.
  - The ring's number keeps a fixed size that fits the ring. The number is hidden from TalkBack and repeated in the scalable title.
- **Unselected chips.** The label is centered: the room kept for the check mark is split on both sides. The width is unchanged, so selecting a chip never reflows a row.
- **Schedule time picker (from #58).**
  - Turning the wheel or entering the time applies it immediately, so closing the picker keeps the choice.
  - "Dùng giờ này" and "Giữ giờ đang nhập" are gone from the schedule editor.
  - `Wp4ScheduleUiTest.wheelChoice_survivesClosingThePicker_withoutAConfirmTap` covers it.
- **Large-text bubble.**
  - At large font the HUD wraps and Asa starts lower, so a tall bubble under the HUD covered her face.
  - The bubble now sits on the floor above the chat button whenever the HUD wraps. Normal text keeps it at the top.
  - `HomeHudGoldenTest` checks it stays below the top quarter of the Live2D stage and clear of the chat button.
- **Live2D start-up.**
  - Cause: the GL thread compiles shaders and loads the model before the first frame. That took about 7 s on the emulator (software GL).
  - Fix: when Home pauses, the last Live2D frame is saved to the app cache. A cold start shows that frame until the first GL frame, so Asa is there at once, same pose and place.
  - No saved frame (first launch) or a stage of another size (font scale, rotation): the room shows without Asa until the model loads, as before.
  - `Live2DStillTest` covers it. Checked on the emulator: 8 to 10 s after a cold launch, the room was empty before the fix and showed Asa after it. Live2D took over later with no visible jump.

**Shop cards (follow-up):**
- The price is a gold chip with the coin, like the balance; TalkBack still reads "Giá: N xu".
- When an item can still be bought and costs more than the balance, the card shows "Còn thiếu N xu" with a thin bar. Owned wearables and decor never show it.
- At font scale 2.0 the coin stays 20 dp while the number grows; it still reads fine.

**Nunito headings (Cozy Clay type):**
- Headings, titles, the clock, numbers and buttons (display, headline, title and labelLarge roles) use Nunito Bold/ExtraBold from one variable font (`font/nunito_variable.ttf`, OFL in `files/licenses/nunito`). Body text and small labels stay Be Vietnam Pro. "Dùng phông hệ thống" still switches every role to the system font.
- Sizes and line heights are unchanged; only family and weight moved (title/headline 800, titleMedium/Small and the clock 700).
- Nunito is wider, so "Đồ của mình" now wraps at large text. Two layout fixes came with it:
  - `AsaChoiceChip` weights its label, so a wrapped label reports its real height.
  - The Đồ của mình / Cửa hàng pair splits the width into whole pixels. With weights, one chip lost a pixel after intrinsics, and at 411 dp × 1.6 the label wrapped and overflowed.

**Alarm list and editor (Cozy Clay, mockup "Báo thức Cozy Clay"):**
- **List.**
  - The list drops its own "Quay lại" and title. It sits under the Lịch tab, so system back or the tab bar leaves it.
  - A "Báo thức tiếp theo" card shows the next alarm big, with Asa beside it. Asa hides at font scale ≥ 1.5.
  - Each alarm is a clay card with day dots. At font scale ≥ 1.5, or for a one-shot alarm, the days show as text instead. TalkBack reads the days as text either way.
  - "Bật"/"Tắt" sits under the switch, so the state never relies on colour alone.
  - A capability problem shows right under the next card. An all-clear stays at the end.
  - The list stops above the pinned buttons, so a status row never scrolls under them.
- **Editor.**
  - The dial is replaced by looping hour and minute columns (`AlarmTimeWheel`). A scroll or tap applies at once, so "Dùng giờ này" / "Giữ giờ đang nhập" are gone for alarms. The schedule editor now uses the same wheel.
  - Typed text the columns cannot show (e.g. hour 24) is replaced by what they show when you switch to them.
  - "Nhập số" stays, and is still the default under TalkBack, at large text or on short screens.
  - Repeat, label and challenge each sit in an `AsaCard`. The repeat card adds the presets "Mỗi ngày" and "Cuối tuần" beside "Một lần" and "T2–T6".
  - Delete is an icon button beside "Lưu báo thức" in the pinned bar.
- **Scaffold.** `TimeScreenScaffold` takes `onBack = null` to drop the header. A header-less screen still switches to the scroll-together layout on short landscape windows.
- **Not done.**
  - No live countdown ("còn 8 giờ"). The list only refreshes on load, resume and time changes, so a countdown would go stale.
  - The editor still shows the app's tab bar and the text "Quay lại" header, which the schedule editor shares.
  - The ringing screen is covered in the next entry.

**Ringing screen (Cozy Clay, mockup boards 3–4):**
- **Full layout** (height ≥ 600 dp and font scale < 1.6):
  - Warm `secondaryContainer` ground.
  - The time is centred at 96 sp, with the label as a white chip under it.
  - A short line from Asa ("Đến giờ rồi nè! Dậy thôi nào.") sits above her waving. Her height takes what is left, from 140 to 380 dp.
- **Challenge alarms:** Asa in a ring is the stop button. Its caption says "Chạm vào Asa · còn N lần", over a tap bar that TalkBack skips. There is no one-tap stop.
- **Compact layout** (short screens, large text): the old left-aligned stack, with the compact challenge row. Commands are pinned at the bottom in both layouts. The time, label and art scroll above them.
- **Not done:**
  - No date line: `RingingUiState` has no date, and the locked-boot path would need one too.
  - The greeting is fixed text, not time-of-day aware.

**Open (P3):**
- **Downgrade crash.** An emulator that still held data from an uncommitted Room 21 dev build crashed on launch with "migration from 21 to 20". No branch has schema 21, so users cannot hit this. Cleared with `pm clear`.

## Layout assertions (FIX2-9, 2026-11-27)

**Closed (2026-12-02):** the two layout items found by the stronger text check.
- Chat send failure at 360 dp, 200% text, keyboard open: since the story chat (#116) the failure line sits in the story box right above "Gửi lại". `Wp6ChatUiTest.actions_at360And411_200_withAndWithoutIme_areReachable` now also checks that the line is whole inside the box at 360 and 411 dp, with and without the keyboard.
- Time wheel taller than the editor body: in portrait at 360 dp, 200% it already fit (192 dp wheel in a 444 dp body). Short landscape (body 164 dp) cut it. On a window under 600 dp the wheel now uses 48 dp rows, and its digits are sized from the row instead of the font scale, so they stay inside their rows at 200%. `Wp4ScheduleUiTest.operationalLabels_haveNoOverflow_at200PercentAnd411Ime` requires the whole wheel everywhere.

**Host limit:** the default Robolectric graphics lays text out with its real height but only a few pixels wide. The new containment check therefore catches vertical faults (text pushed below or above its control, under a pinned bar) and only wide horizontal ones. Native graphics would measure real widths, but in the Room-backed Wp4 tests it fails with "sqliteJni.dll already loaded in another classloader".

## Alarm sound in the background (real phone, 2026-12-02)

- On the API 37 emulator, logcat warned "AudioHardening background playback would be muted … USAGE_ALARM" while an alarm rang (#60).
- Checked on the owner's Xiaomi 23049RAD8C, Android 17 (API 37), debug build of main 0e8566e8: an alarm set two minutes ahead, the app left for the launcher. It rang with sound. Result from the owner's ear; the captured logcat did not include the ring.

## Windows host notes

Since 2026-11-12 the project is built and verified on Windows 11 instead of the old Linux box:

- Set `core.autocrlf=false` for this clone. With `true`, Git rewrites text files to CRLF and the bundled `OFL.txt` no longer matches its pinned hash.
- `shared/src/androidHostTest/assets` is a Git symlink to `../../schemas`. Without symlink support it is checked out as a text file and `:shared:mergeAndroidHostTestAssets` fails. Replace it locally with a directory junction (`mklink /J`) and mark it `git update-index --skip-worktree`.
- Robolectric on Windows cannot rename onto an existing file, so a second `AtomicFile` write was silently lost and two Direct Boot tests failed. `ShadowReplacingAtomicFile` (test sources) keeps Android's atomic replace on every host.
- Two `wp4_alarm_dial_*_fs100_action` goldens were re-recorded on Windows. The capture now uses a semantic click, because a touch left a wall-clock ripple fading under the frame and made the image flaky.
- `scripts/verify.sh` needs `python3` on PATH and `JAVA_HOME` pointing at a JDK 21.


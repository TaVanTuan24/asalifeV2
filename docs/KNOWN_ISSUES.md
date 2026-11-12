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

## Windows host notes

Since 2026-11-12 the project is built and verified on Windows 11 instead of the old Linux box:

- Set `core.autocrlf=false` for this clone. With `true`, Git rewrites text files to CRLF and the bundled `OFL.txt` no longer matches its pinned hash.
- `shared/src/androidHostTest/assets` is a Git symlink to `../../schemas`. Without symlink support it is checked out as a text file and `:shared:mergeAndroidHostTestAssets` fails. Replace it locally with a directory junction (`mklink /J`) and mark it `git update-index --skip-worktree`.
- Robolectric on Windows cannot rename onto an existing file, so a second `AtomicFile` write was silently lost and two Direct Boot tests failed. `ShadowReplacingAtomicFile` (test sources) keeps Android's atomic replace on every host.
- Two `wp4_alarm_dial_*_fs100_action` goldens were re-recorded on Windows. The capture now uses a semantic click, because a touch left a wall-clock ripple fading under the frame and made the image flaky.
- `scripts/verify.sh` needs `python3` on PATH and `JAVA_HOME` pointing at a JDK 21.


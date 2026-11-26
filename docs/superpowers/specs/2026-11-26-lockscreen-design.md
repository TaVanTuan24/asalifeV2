# Lock screen: focus countdown, morning card, schedule now

Owner picked 1B, 2B, 3B on 2026-11-26. Mockups: https://claude.ai/artifact/JH5ek9Vj9ebaTzm4XzKuTr (rows 1–3; board "1 · Hết giờ" is shared by 1A/1B).

## Why

The owner's mentor suggested a lock-screen feature. Today only the alarm ringing screen shows over the lock screen; schedule reminders hide titles when locked; a running focus session shows nothing until it ends. The owner wants all three ideas, each shipped as its own PR, in the order **1 → 3 → 2** (1 and 3 are both notifications; 2 touches the alarm ringing screen, the most sensitive code).

## Shared rules (all three)

- **Privacy:** what we draw over the lock screen ourselves (the morning card) never shows quest, schedule-block or alarm names. Notifications carry names only in their private version, with a times-only public version, and the phone's own "lock screen content" setting decides which one shows when locked — the same pattern as schedule reminders (#61). Times, counts and xu are always fine.
- **No wakeups:** nothing in this work wakes the device or turns the screen on by itself (the alarm ring itself excepted). Refreshes use non-wakeup alarms (`RTC`), which the system delivers at the next wake, i.e. when the user looks at the phone.
- **Nothing changes data from the lock screen:** no "stop focus", "complete task" or similar actions. Tapping opens the app (after unlock).
- **Notifications off** (permission or channel blocked): features 1 and 3 show nothing and must not crash; feature 2 does not need notifications.
- **Asa art:** reuse the widget WebP sprites (`widget_asa_wave/celebrate/idle/sleep`). No Live2D on the lock screen.
- Colours and copy style follow the widget (`values/colors.xml` `widget_*`, night variants).

## 1 · Focus countdown (1B "Asa đồng hành")

**Goal:** while a 25-minute focus session runs, an ongoing notification shows Asa, a live countdown and progress, on the lock screen and in the shade.

**What the user sees**
- **Expanded** (mockup 1B): Asa wave tile on the left; "AsaLife · Tập trung"; big countdown `mm:ss`; progress bar; Asa line "Cố lên, mình đợi bạn ở vạch đích nha!".
- **Collapsed** (how most lock screens show it): small Asa avatar, "Đang tập trung · 18:24" with the countdown live. Collapsed and expanded are both required, since the launcher/lock screen decides which one shows.
- **Paused:** "Đang tạm dừng · còn 18:24" (static, no countdown). Not ongoing: the user can swipe it away, because a paused session never expires and must not sit on the lock screen for days.
- **Ends while the app is open** (the focus screen settles the session itself, and the end alarm then finds nothing to do): the ongoing notice is removed quietly; the app shows its own celebration, so no sound on top.
- **Done** (board "1 · Hết giờ", the session ended while the app was not open): the ongoing notice is replaced in place by "Xong 25 phút tập trung rồi!" / "+40 xu đã vào ví. Nghỉ chút đi nè." with Asa celebrate and a full green bar. Tap opens the app. This replaces today's `focus_done_*` notice.
- **Cancelled:** the notice disappears.

**Decided**
- Custom RemoteViews notification (`DecoratedCustomViewStyle`) — that is what makes 1B's big Asa possible. Accepted cost: Android 16's promoted "Live Update" status-bar chip needs a standard style, so 1B does not get it (owner chose 1B over 1A knowing this).
- Countdown: a `Chronometer` in count-down mode inside the RemoteViews, so it ticks without app work.
- Progress bar: refreshed by a repeating non-wakeup alarm about once a minute while running, plus on start/resume. It may be up to a minute stale while the screen is off; it is never wrong when looked at for long.
- Visibility PUBLIC (no private content). Ongoing, silent, own low-importance channel ("Đồng hồ tập trung"); the done notice keeps the existing `asa_focus` channel so it still alerts.
- Same notification id as today's done notice (`FocusDoneReceiver.NOTIFICATION_ID` 8_300), so "done" replaces "running".
- After reboot / clock change: `FocusController.reschedule()` already re-arms the end alarm; it also re-posts the ongoing notice.

**Left to the builder:** where exactly to hook show/update/remove (FocusScheduler only sees schedule/cancel, so pause vs cancel must come from the session state); whether the done notice reads the actual xu credited (it is always 40 today).

## 3 · Schedule now (3B "một dòng")

**Goal:** during a schedule block, one quiet line on the lock screen: "Lịch đến 13:45 · tiếp theo 14:00".

**What the user sees**
- In a block: **"Lịch đến 13:45 · tiếp theo 14:00"**, or "Lịch đến 13:45 · hết lịch hôm nay" when nothing follows today.
- Between blocks, when the next block starts within 60 minutes: "Lịch tiếp theo lúc 14:00". Otherwise no notice.
- Unlocked (shade): the private version adds names: "Học tiếng Anh đến 13:45 · tiếp theo Đi chợ 14:00".
- Tap opens the app on Lịch.
- No progress bar, no sound, no vibration, never turns the screen on.

**Decided**
- **Opt-in, default off:** Cài đặt → Lịch, a switch "Hiện lịch đang diễn ra trên màn hình khóa". Needs a new `app_settings` column (Room 20 → 21) with migration test, same pattern as `scheduleReminderMinutes` (#61). The unmerged AsaHome draft (#40, do-not-merge test build) also uses 21; this work takes 21 and AsaHome renumbers if it ever lands, as it did once before. A phone that has the AsaHome test APK installed must be uninstalled first (already true for any main build).
- Content comes from the same day segments and now/next logic as the "Bây giờ" card (`nowOrNext` in `ScheduleNowCard.kt`), moved somewhere both can use.
- Refresh at each block boundary with a non-wakeup alarm; re-armed on schedule edits, boot, time/zone change and setting change — the same hooks that re-arm schedule reminders.
- Ongoing; if the user swipes it away it comes back at the next boundary. Separate channel and id from schedule reminders (#61); both may show at once.
- Visibility PRIVATE with a PUBLIC version holding times only.

**Risk to check on the emulator:** some Android builds hide low-importance ("silent") notifications on the lock screen. If a low-importance channel does not show there, use default importance with the notice posted silently.

**Left to the builder:** the exact sentence when a block ends exactly when the next starts (treat as "in a block"); the 60-minute look-ahead constant's home.

## 2 · Morning card after the alarm (2B "Asa lớn")

**Goal:** right after the user stops an alarm on the ringing screen, instead of closing, the same screen turns into a card where Asa greets them (mockup 2B).

**What the user sees**
- Asa wave large, lavender background, speech bubble:
  - greeting by time of day — reuse the widget day parts: sáng "Chào buổi sáng!", chiều "Chiều vui nha!", tối "Tối rồi nè!";
  - "Dậy đúng giờ rồi, +30 xu nè." only when this stop actually paid the wake reward;
  - "Hôm nay mình có N việc nhỏ" (today's total), "lịch đầu tiên lúc 08:00" (first block starting after now, today) — each part omitted when unknown or empty.
- Two chips under Asa ("Việc nhỏ x/y", "Lịch 08:00"), same omission rule.
- Buttons: **"Mở khóa để bắt đầu"** → ask the system to unlock, then open the app Home; **"Để sau"** → close.

**Decided**
- Shown only after a **stop** on the ringing screen (challenge or not), never after snooze, never when the alarm is stopped from the notification or elsewhere.
- **Not shown at night** (day part NIGHT, 22:00–04:59): the screen just closes, as today.
- **Before first unlock** (data unreadable): greeting only, no xu/tasks/schedule.
- The ring sound stops first, exactly as today; the card never delays stopping the alarm.
- After stop the screen no longer keeps itself on; the normal screen timeout closes it.
- No names on it (it is over the lock screen).

**Left to the builder:** how the card learns whether the wake reward was paid (the claim happens in the ring service after the stop command); wait at most a short moment for it, else omit the xu line.

## Non-goals

- Lock-screen widgets (few phones support them), Live2D on the lock screen, Android 16 Live Update chip for focus, actions that change data from the lock screen, showing alarm/quest/block names while locked.

## Anti-goals

- Any extra sound, vibration or screen-on. A notice that nags all day by default. Anything that makes the alarm slower or less reliable to stop. Battery drain from wakeups.

## Approaches

**Focus (1):**
1. **Custom RemoteViews ongoing notice (picked, owner chose 1B).** Big Asa; no Live Update chip.
2. Standard ongoing notice with chronometer + `ProgressStyle` (1A) — Live Update on Android 16, small Asa only.
3. Foreground service with a ticking notice — needs a service type and keeps a process alive for nothing; rejected.

**Morning card (2):**
1. **New state of `AlarmRingingActivity` (picked).** Already shows over the lock screen and owns the stop moment.
2. A separate activity launched after stop — a second lock-screen activity to keep in sync with keyguard rules for no gain.
3. A heads-up notification — no big Asa, and needs notifications on.

**Schedule (3):**
1. **One ongoing silent notice refreshed at block boundaries (picked, 3B).**
2. 3A with a progress bar — needs periodic refreshes all day; owner picked the quiet line.
3. Re-using the reminder notice — it is a one-shot alert, a different job.

## Calls made without the owner (check these)

- Focus paused notice can be swiped away; a session finished inside the app removes the notice quietly instead of posting "done".
- Notification names follow the phone's lock-screen content setting (as #61), not an absolute ban; the morning card shows no names at all.
- Schedule setting takes Room 21 ahead of the AsaHome draft.
- No morning card at night (22:00–04:59), after snooze, or when the alarm is stopped from the notification.
- Focus progress bar refreshes about once a minute through a non-wakeup alarm.

## Tests the owner expects

- Unit tests for every new text builder (focus states, schedule lines public/private, morning bubble parts with each omission).
- Room 20 → 21 migration test for the new setting.
- Emulator QA per PR (Pixel_7a): focus notice running/paused/done on the lock screen; schedule line on the lock screen with the setting on, absent with it off; alarm stop → card → "Để sau" and "Mở khóa để bắt đầu"; night alarm → no card.

# Lock screen 1 · Focus countdown (1B) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** While a focus session runs or is paused, an ongoing Asa notification with a live countdown shows on the lock screen and in the shade; at the end it turns into the "done" notice.

**Architecture:** A new shared port `FocusNotice` (next to `FocusScheduler`) that `FocusController` calls after every session change. The Android side, `AndroidFocusNotice`, posts a custom RemoteViews notification (collapsed + expanded) with a count-down `Chronometer`, and keeps the progress bar fresh with a non-wakeup repeating alarm. `FocusDoneReceiver` posts the done notice with the same id and the same layouts.

**Tech Stack:** Kotlin, Compose Multiplatform shared module, Android RemoteViews/NotificationCompat, AlarmManager, Robolectric.

**Spec:** `docs/superpowers/specs/2026-11-26-lockscreen-design.md` (section "1 · Focus countdown", "Shared rules")

## Global Constraints

- minSdk 26; Robolectric tests at `sdk = [36]`.
- No wakeups: the progress refresh alarm is `AlarmManager.RTC` (never `RTC_WAKEUP`).
- No action buttons on the notice; tap opens `MainActivity`.
- Notifications disabled → post nothing, set no refresh alarm, never throw.
- Asa art = existing `R.drawable.widget_asa_wave` (running/paused) and `widget_asa_celebrate` (done). Colours from `values/colors.xml` / `values-night/colors.xml` `widget_*`.
- Running notice: channel `asa_focus_live`, name "Đồng hồ tập trung", `IMPORTANCE_LOW`, `VISIBILITY_PUBLIC`, ongoing, silent. Paused: same channel, NOT ongoing. Done: existing channel `FocusDoneReceiver.CHANNEL_ID` (`asa_focus`), auto-cancel.
- All three use id `FocusDoneReceiver.NOTIFICATION_ID` (8_300).
- Copy (exact):
  - collapsed running: "Đang tập trung" + live countdown
  - paused: "Đang tạm dừng · còn 18:24" (`%1$s` = mm:ss)
  - expanded line: "Cố lên, mình đợi bạn ở vạch đích nha!"
  - done title: "Xong 25 phút tập trung rồi!" (existing `focus_done_title`)
  - done body paid: "+40 xu đã vào ví. Nghỉ chút đi nè." (`+%1$d xu …`)
  - done body when today's focus xu was already claimed: "Hôm nay đã nhận xu tập trung rồi. Nghỉ chút đi nè."
- Gate: `scripts/verify.sh` PASS in 3 zones; floors 525 shared / 473 androidApp.

## Review Focus

1. Session finished inside the app (FocusViewModel settles at 00:00) → the ongoing notice disappears and no done notice follows when the end alarm fires later. Test: Task 1 `settle_clearsTheNotice` + Task 3 `settledInApp_endAlarmPostsNothing`.
2. Second session the same day (no xu) → done body says xu was already claimed, not "+40 xu". Test: Task 3 `done_secondSessionSameDay_saysAlreadyClaimed`.
3. Notifications turned off → no notice, no refresh alarm, no crash. Test: Task 2 `notificationsOff_postsNothingAndSetsNoTick`.
4. Pause then cancel → refresh alarm removed, notice gone; reboot with a paused session → paused notice back, no tick. Test: Task 2 `pause_stopsTicking_cancel_clears` + Task 1 `reschedule_showsPausedSession`.
5. Existing end-alarm test assumes exactly one scheduled alarm; the tick alarm must not break it. Test: Task 2 updates `FocusAlarmTest.start_setsOneAlarmAt25Minutes…` to pick the end alarm by its receiver.

---

### Task 1: `FocusNotice` port wired into `FocusController`

**Files:**
- Modify: `shared/src/commonMain/kotlin/io/github/tavantuan24/asalife/platform/FocusPorts.kt`
- Modify: `shared/src/commonMain/kotlin/io/github/tavantuan24/asalife/feature/focus/FocusController.kt`
- Modify: `androidApp/src/main/kotlin/io/github/tavantuan24/asalife/focus/FocusDoneReceiver.kt` (only the `settle()` call site)
- Test: `shared/src/androidHostTest/kotlin/io/github/tavantuan24/asalife/data/repository/FocusControllerTest.kt`

**Interfaces:**
- Produces:
  - `interface FocusNotice { fun show(session: FocusSession, nowMillis: Long); fun clear() }` and `object NoOpFocusNotice : FocusNotice` in `FocusPorts.kt`.
  - `data class FocusSettled(val paidXu: Long)` in `FocusController.kt`.
  - `FocusController(…, scheduler: FocusScheduler, notice: FocusNotice = NoOpFocusNotice)`.
  - `suspend fun settle(): FocusSettled?` (was `Boolean`; `null` = nothing finished). `paidXu` = the focus quest's `definition.rewardAmount` when this call completed it, else `0`.
  - `suspend fun refreshNotice()`: under the lock, reads the session; non-null → `notice.show(session, now())`, null → `notice.clear()`.

- [ ] **Step 1: Write the failing tests** in `FocusControllerTest` with a recording notice (`val shown = mutableListOf<Pair<Boolean, Long>?>()` — `running` flag and remaining, `null` for clear):

```kotlin
@Test
fun startPauseResumeCancel_showAndClearTheNotice() = runBlocking {
    val (database, _) = fixture.seededDatabase()
    val c = controller(database)
    c.start(); assertEquals(true to FocusPolicy.DURATION_MILLIS, shown.last())
    fixture.epochMillis += 10 * minute
    c.pause(); assertEquals(false to 15 * minute, shown.last())
    c.resume(); assertEquals(true to 15 * minute, shown.last())
    c.cancel(); assertNull(shown.last())
}

@Test
fun settle_clearsTheNotice_andReportsXuOnlyOnce() = runBlocking {
    val (database, _) = fixture.seededDatabase()
    val c = controller(database)
    c.start(); fixture.epochMillis += 25 * minute
    assertEquals(FocusSettled(40L), c.settle()); assertNull(shown.last())
    c.start(); fixture.epochMillis += 25 * minute
    assertEquals(FocusSettled(0L), c.settle())
    assertNull(c.settle())
}

@Test
fun reschedule_showsPausedSession() = runBlocking {
    val (database, _) = fixture.seededDatabase()
    val c = controller(database)
    c.start(); fixture.epochMillis += 5 * minute; c.pause(); shown.clear()
    controller(database).reschedule()
    assertEquals(false to 20 * minute, shown.single())
}
```

Update the two existing tests: `assertFalse(x.settle())` → `assertNull(x.settle())`, `assertTrue(x.settle())` → `assertNotNull(x.settle())`.

- [ ] **Step 2: Run** `./gradlew :shared:testAndroidHostTest --tests '*FocusControllerTest'` — Expected: compile failure on `FocusNotice` / `FocusSettled`.
- [ ] **Step 3: Implement** the port and controller changes. `update(...)` calls `notice.show`/`notice.clear` with the session it saved; `reschedule()` ends by doing what `refreshNotice()` does; `settle()` calls `notice.clear()` before returning non-null. In `FocusDoneReceiver.handle`, `if (!runCatching { focus.settle() }.getOrDefault(false))` becomes `val settled = runCatching { focus.settle() }.getOrNull() ?: return false` (Task 3 uses `settled.paidXu`).
- [ ] **Step 4: Run** the same command — Expected: PASS (all FocusControllerTest tests).
- [ ] **Step 5: Commit** `feat(focus): FocusNotice port; settle reports paid xu`.

### Task 2: `AndroidFocusNotice` — running/paused notice and minute refresh

**Files:**
- Create: `androidApp/src/main/kotlin/io/github/tavantuan24/asalife/focus/AndroidFocusNotice.kt`
- Create: `androidApp/src/main/kotlin/io/github/tavantuan24/asalife/focus/FocusTickReceiver.kt`
- Create: `androidApp/src/main/res/layout/notification_focus_small.xml`, `notification_focus_big.xml`
- Modify: `androidApp/src/main/res/values/strings.xml`, `androidApp/src/main/AndroidManifest.xml` (receiver, `exported="false"`), `androidApp/src/main/kotlin/io/github/tavantuan24/asalife/di/AndroidAppContainer.kt` (new param `focusNotice: FocusNotice = AndroidFocusNotice(context.applicationContext)`, passed to `FocusController(notice = …)`)
- Test: `androidApp/src/test/kotlin/io/github/tavantuan24/asalife/focus/FocusNoticeTest.kt`; modify `FocusAlarmTest.kt`

**Interfaces:**
- Consumes: `FocusNotice`, `FocusController.refreshNotice()` (Task 1).
- Produces:
  - `class AndroidFocusNotice(context: Context) : FocusNotice`; `companion object { const val CHANNEL_ID = "asa_focus_live"; const val TICK_REQUEST_CODE = 8_302; internal fun formatRemaining(millis: Long): String }` — `formatRemaining(1_104_000) == "18:24"`, `formatRemaining(0) == "00:00"`, seconds floored.
  - Layout ids used by Task 3: `focus_asa` (ImageView), `focus_title` (TextView), `focus_chrono` (Chronometer), `focus_progress` (ProgressBar), `focus_progress_done` (ProgressBar, gone by default), `focus_line` (TextView, big layout only).

Layout notes: small = Asa avatar 40dp (lavender `widget_tile` circle) + `focus_title` + `focus_chrono` in one row; big = mockup 1B (Asa tile 96×136dp, chrono 40sp tabular, progress 8dp, `focus_line`). Text uses `TextAppearance.Compat.Notification.*` so dark shades stay readable. Countdown: `setChronometer(id, SystemClock.elapsedRealtime() + remaining, null, running)` + `setChronometerCountDown(id, true)`. Progress: `setProgressBar(id, DURATION_MILLIS.toInt(), elapsed.toInt(), false)`. Builder: `setStyle(DecoratedCustomViewStyle())`, `setCustomContentView(small)`, `setCustomBigContentView(big)`, plus `setContentTitle` / `setContentText` with the same words (accessibility, fallback). Paused: title = paused copy, chronometer stopped and hidden. Tick: running → `setRepeating(RTC, now + 60_000, 60_000, pi)` to `FocusTickReceiver`; paused/clear → cancel it. `FocusTickReceiver.onReceive` → `goAsync` → `container.focus?.refreshNotice()`.

- [ ] **Step 1: Write the failing tests** (`FocusNoticeTest`, Robolectric, `TestAsaLifeApplication`):

```kotlin
@Test fun formatRemaining_mmss() { assertEquals("18:24", AndroidFocusNotice.formatRemaining(1_104_000)); assertEquals("00:00", AndroidFocusNotice.formatRemaining(0)) }

@Test fun start_postsOngoingPublicSilentNotice_withTick() = runBlocking {
    val focus = assertNotNull(app.ownedContainer.container.focus); app.ownedContainer.profileRepository.initialize()
    focus.start()
    val n = notices.getNotification(FocusDoneReceiver.NOTIFICATION_ID)
    assertEquals(AndroidFocusNotice.CHANNEL_ID, n.channelId)
    assertTrue(n.flags and Notification.FLAG_ONGOING_EVENT != 0)
    assertEquals(Notification.VISIBILITY_PUBLIC, n.visibility)
    assertEquals("Đang tập trung", n.extras.getString(Notification.EXTRA_TITLE))
    assertTrue(alarms.scheduledAlarms.any { it.type == AlarmManager.RTC && it.interval == 60_000L })
}

@Test fun pause_stopsTicking_cancel_clears() = runBlocking {
    // start, +5 min, pause → title "Đang tạm dừng · còn 20:00", not ongoing, no RTC repeating alarm; cancel → no notification with id 8_300
}

@Test fun notificationsOff_postsNothingAndSetsNoTick() = runBlocking {
    notices.setNotificationsEnabled(false)
    // start → notices.allNotifications empty, no RTC alarm
}
```

In `FocusAlarmTest.start_setsOneAlarmAt25Minutes…`, replace `alarms.scheduledAlarms.single()` with the single alarm whose `type == AlarmManager.RTC_WAKEUP`.

- [ ] **Step 2: Run** `./gradlew :androidApp:testDebugUnitTest --tests '*Focus*'` — Expected: FAIL (`AndroidFocusNotice` unresolved).
- [ ] **Step 3: Implement** the class, receiver, layouts, strings (`focus_live_channel` "Đồng hồ tập trung", `focus_running_title` "Đang tập trung", `focus_paused_title` "Đang tạm dừng · còn %1$s", `focus_cheer` "Cố lên, mình đợi bạn ở vạch đích nha!"), manifest entry and container wiring.
- [ ] **Step 4: Run** the same command — Expected: PASS, including `FocusAlarmTest`.
- [ ] **Step 5: Commit** `feat(focus): ongoing Asa countdown notice on the lock screen`.

### Task 3: Done notice in the 1B look

**Files:**
- Modify: `androidApp/src/main/kotlin/io/github/tavantuan24/asalife/focus/FocusDoneReceiver.kt`, `AndroidFocusNotice.kt` (add `companion fun postDone(context: Context, paidXu: Long)`), `values/strings.xml` (`focus_done_paid` "+%1$d xu đã vào ví. Nghỉ chút đi nè.", `focus_done_unpaid` "Hôm nay đã nhận xu tập trung rồi. Nghỉ chút đi nè."; drop `focus_done_body` if unused)
- Test: `androidApp/src/test/kotlin/io/github/tavantuan24/asalife/focus/FocusAlarmTest.kt`

**Interfaces:**
- Consumes: `FocusSettled.paidXu` (Task 1), layout ids (Task 2).

Done look: same two layouts, `widget_asa_celebrate`, chronometer gone, `focus_progress` gone, `focus_progress_done` visible (green, full), `focus_title` = done title, `focus_line` = paid/unpaid body. Channel `asa_focus`, auto-cancel, tap opens `MainActivity`, visibility PUBLIC.

- [ ] **Step 1: Write the failing tests** in `FocusAlarmTest`:

```kotlin
@Test fun done_replacesTheRunningNotice_withPaidXu() = runBlocking {
    // start; +25 min; FocusDoneReceiver.handle(app) == true
    val n = notices.getNotification(FocusDoneReceiver.NOTIFICATION_ID)
    assertEquals(FocusDoneReceiver.CHANNEL_ID, n.channelId)
    assertEquals("+40 xu đã vào ví. Nghỉ chút đi nè.", n.extras.getString(Notification.EXTRA_TEXT))
    assertEquals(1, notices.allNotifications.size)
    assertFalse(alarms.scheduledAlarms.any { it.type == AlarmManager.RTC })
}

@Test fun done_secondSessionSameDay_saysAlreadyClaimed() = runBlocking {
    // two full sessions through FocusDoneReceiver.handle; second text == "Hôm nay đã nhận xu tập trung rồi. Nghỉ chút đi nè."
}

@Test fun settledInApp_endAlarmPostsNothing() = runBlocking {
    // start; +25 min; focus.settle() (as FocusViewModel does) → no notification 8_300; FocusDoneReceiver.handle(app) == false; still none
}
```

Keep `alarmFiring_claimsXuAndNotifiesOnce_butNotBeforeTheEnd` passing (at 24 min the running notice exists, so assert "no notification on channel `asa_focus`" instead of "no notifications at all").

- [ ] **Step 2: Run** `./gradlew :androidApp:testDebugUnitTest --tests '*FocusAlarmTest'` — Expected: FAIL on the new texts.
- [ ] **Step 3: Implement** `postDone` and switch `FocusDoneReceiver.post` to it with `settled.paidXu`.
- [ ] **Step 4: Run** the same command — Expected: PASS.
- [ ] **Step 5: Commit** `feat(focus): done notice with Asa celebrate and real xu`.

### Task 4: Gate and emulator QA

- [ ] **Step 1:** `bash scripts/verify.sh` (JAVA_HOME/ANDROID_HOME per memory) — Expected: `VERIFY: PASS`, shared ≥ 525, androidApp ≥ 473 in all 3 zones.
- [ ] **Step 2:** Emulator Pixel_7a: start focus, lock (`input keyevent 26` twice), screenshot lock screen (running, countdown moves); expand in shade (big layout); pause in app → paused notice, swipeable; resume; force end via `cmd alarm` or wait; done notice replaces it; dark mode once. Screenshots to `dist/lockscreen-1/`.
- [ ] **Step 3:** PR "feat(lockscreen): focus countdown on the lock screen (1B)", then merge per owner rule.

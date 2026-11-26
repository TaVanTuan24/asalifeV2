# Lock screen 3 · Schedule now (3B) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** With an opt-in setting, one quiet ongoing line shows the running schedule block's end and the next start ("Lịch đến 13:45 · tiếp theo 14:00") on the lock screen, refreshed at block boundaries without waking the phone.

**Architecture:** A pure domain policy `ScheduleNowPolicy` turns today's `DaySegment`s and the current minute into a line and the next refresh minute. `ScheduleNowController` (shared) reads the new setting and the schedule and hands the result to a `ScheduleNowNotifier` port. `AndroidScheduleNowNotifier` posts the notification (private with names + public with times) and sets one non-wakeup alarm; `ScheduleNowReceiver` refreshes on that alarm. The setting is a new `app_settings` column (Room 21).

**Tech Stack:** Kotlin, Room (KMP), Compose Multiplatform settings screen, Android notifications/AlarmManager, Robolectric.

**Spec:** `docs/superpowers/specs/2026-11-26-lockscreen-design.md` (section "3 · Schedule now", "Shared rules")

## Global Constraints

- Default OFF. Setting row in Cài đặt → group "Lịch" (under the reminder chips): "Hiện lịch đang diễn ra trên màn hình khóa", tag `settings_schedule_now`, uses the existing `ToggleRow`.
- Room 20 → 21: `ALTER TABLE app_settings ADD COLUMN scheduleNowOnLock INTEGER NOT NULL DEFAULT 0`; export schema 21. (Gradle quirk: before verify, delete `shared/build/intermediates/incremental/mergeAndroidHostTestAssets` and `shared/build/intermediates/assets/androidHostTest`.)
- Copy (exact; times `HH:mm`, end minute 1440 shows as "00:00"):
  - public, in a block with a next block today: "Lịch đến 13:45 · tiếp theo 14:00"
  - public, in a block, nothing after today: "Lịch đến 13:45 · hết lịch hôm nay"
  - public, between blocks, next starts within 60 min: "Lịch tiếp theo lúc 14:00"
  - private (unlocked): "Học tiếng Anh đến 13:45 · tiếp theo Đi chợ 14:00", "Học tiếng Anh đến 13:45 · hết lịch hôm nay", "Tiếp theo: Đi chợ lúc 14:00". Several blocks with the same start/end: titles joined with " · " sorted, like reminders.
  - no notice otherwise.
- A block ending exactly when the next starts counts as "in a block" (the next one).
- Notification: channel `asa_schedule_now` "Lịch đang diễn ra", `IMPORTANCE_LOW`, id 8_401, ongoing, silent, only-alert-once, `VISIBILITY_PRIVATE` + public version; tap opens the Lịch tab (route `BubbleRoutes.SCHEDULE`).
- Refresh alarm: `AlarmManager.set(RTC, …)` (never wakeup), request code 8_402, at the next boundary (block start, block end, or next start − 60 min); with nothing left today, at local midnight.
- Notifications disabled → post nothing (alarm still set, so it appears once they are on); never throw.
- Gate: `scripts/verify.sh` PASS in 3 zones; floors 525 / 473.

## Review Focus

1. Overnight block (22:00–06:00) at 23:30 → "Lịch đến 00:00 …" today; after midnight the tail shows "đến 06:00". Test: Task 1 `overnight_headEndsAtMidnight_tailNextDay`.
2. Setting turned off while a notice shows → notice and alarm gone at once. Test: Task 3 `turningOff_clearsNoticeAndAlarm`.
3. Schedule edited to remove the current block → notice updates on the edit, not at the old boundary. Test: Task 3 `scheduleEdit_refreshesNow`.
4. Locked phone with "hide sensitive content" → only times; the private text never in the public version. Test: Task 3 `publicVersion_hasNoTitles`.
5. Clock/zone change or reboot → refreshed via `publishReschedule`. Test: Task 3 `publishReschedule_refreshesScheduleNow`.

---

### Task 1: `ScheduleNowPolicy` (pure)

**Files:**
- Create: `shared/src/commonMain/kotlin/io/github/tavantuan24/asalife/domain/schedule/ScheduleNow.kt`
- Test: `shared/src/commonTest/kotlin/io/github/tavantuan24/asalife/domain/schedule/ScheduleNowPolicyTest.kt`

**Interfaces:**
- Produces:
  - `data class ScheduleNowLine(val endMinute: Int?, val currentTitles: List<String>, val nextStart: Int?, val nextTitles: List<String>)` — `endMinute == null` means "between blocks".
  - `object ScheduleNowPolicy { const val LOOK_AHEAD_MINUTES = 60; fun line(segments: List<DaySegment>, minute: Int): ScheduleNowLine?; fun nextRefreshMinute(segments: List<DaySegment>, minute: Int): Int? }` — `nextRefreshMinute` is the smallest of {current end, next start, next start − 60} that is `> minute`; `null` = nothing more today (caller uses midnight).

- [ ] **Step 1: Write the failing tests** (build segments with a small helper `seg(title, start, end)`):

```kotlin
@Test fun inBlock_withNext() { val s = listOf(seg("Học", 780, 825), seg("Chợ", 840, 900))
    assertEquals(ScheduleNowLine(825, listOf("Học"), 840, listOf("Chợ")), ScheduleNowPolicy.line(s, 800))
    assertEquals(825, ScheduleNowPolicy.nextRefreshMinute(s, 800)) }
@Test fun inBlock_lastOfDay() { assertEquals(ScheduleNowLine(825, listOf("Học"), null, emptyList()), ScheduleNowPolicy.line(listOf(seg("Học", 780, 825)), 800)) }
@Test fun between_withinAnHour_showsNext_elseNothing() { val s = listOf(seg("Chợ", 840, 900))
    assertEquals(ScheduleNowLine(null, emptyList(), 840, listOf("Chợ")), ScheduleNowPolicy.line(s, 790))
    assertNull(ScheduleNowPolicy.line(s, 700)); assertEquals(780, ScheduleNowPolicy.nextRefreshMinute(s, 700)) }
@Test fun backToBack_countsAsTheNextBlock() { val s = listOf(seg("A", 780, 840), seg("B", 840, 900))
    assertEquals(listOf("B"), ScheduleNowPolicy.line(s, 840)!!.currentTitles) }
@Test fun sameTimes_titlesJoinedSorted() { /* two blocks 780–825 "Đọc","Ăn" → currentTitles == listOf("Ăn","Đọc") */ }
@Test fun overnight_headEndsAtMidnight_tailNextDay() { /* head seg 1320–1440 at 1410 → endMinute 1440; tail seg 0–360 overnightTail at 30 → endMinute 360 */ }
@Test fun nothingLeft_refreshIsNull() { assertNull(ScheduleNowPolicy.nextRefreshMinute(listOf(seg("A", 60, 120)), 600)) }
```

- [ ] **Step 2: Run** `./gradlew :shared:testAndroidHostTest --tests '*ScheduleNowPolicyTest'` — Expected: compile failure.
- [ ] **Step 3: Implement** in `ScheduleNow.kt`. Current = segments with `start <= minute < end` (so at a back-to-back boundary the later block is current); next = the segments with the smallest `start > minute`.
- [ ] **Step 4: Run** — Expected: PASS.
- [ ] **Step 5: Commit** `feat(schedule): ScheduleNowPolicy for the lock-screen line`.

### Task 2: Setting (Room 21) and `ScheduleNowController`

**Files:**
- Modify: `shared/.../data/local/entity/AppSettingsEntity.kt` (`val scheduleNowOnLock: Boolean = false`), `shared/.../data/local/dao/SettingsDao.kt` (observe/get/set queries like `scheduleReminderMinutes`), `shared/.../domain/repository/SettingsRepository.kt` (`fun observeScheduleNowOnLock(userId: String): Flow<Boolean>`, `suspend fun scheduleNowOnLock(userId: String): Boolean = false`, `suspend fun setScheduleNowOnLock(userId: String, on: Boolean)` with defaults matching the file's style), `shared/.../data/repository/RoomSettingsRepository.kt`, `shared/.../data/local/AsaLifeDatabase.kt` (`version = 21`), `shared/src/androidMain/.../data/local/AndroidDatabaseFactory.kt` (register migration)
- Create: `shared/.../data/local/migration/Migration20To21.kt`, `shared/schemas/…/21.json` (generated), `shared/.../platform/ScheduleNowPorts.kt`, `shared/.../feature/schedule/ScheduleNowController.kt`
- Test: create `shared/src/androidHostTest/.../data/local/Migration20To21Test.kt` (copy `Migration19To20Test` shape); create `shared/src/androidHostTest/.../data/repository/ScheduleNowControllerTest.kt`; append `Migration20To21` to every test `addMigrations(…, Migration19To20)` chain (5 files: grep `Migration19To20)`).

**Interfaces:**
- Consumes: `ScheduleNowPolicy`, `ScheduleNowLine` (Task 1); `segmentsOn(date, rules)`.
- Produces:
  - `interface ScheduleNowNotifier { fun post(line: ScheduleNowLine?, refreshAt: Instant); fun stop() }` + `object NoOpScheduleNowNotifier` in `ScheduleNowPorts.kt`.
  - `class ScheduleNowController(profiles: ProfileRepository, settings: SettingsRepository, schedule: ScheduleRepository, time: TimeEnvironment, notifier: ScheduleNowNotifier, consent: NotificationConsent? = null)` with `fun observeEnabled(): Flow<Boolean>`, `suspend fun setEnabled(on: Boolean)` (asks consent like `ScheduleReminderController.setLead`, then `refresh()`), `suspend fun refresh()` (off → `notifier.stop()`; on → today's segments in the current zone, `line` + refresh instant = next refresh minute today, else next local midnight → `notifier.post`).

- [ ] **Step 1: Write the failing tests:** `Migration20To21Test.addsScheduleNowOnLock_defaultFalse_keepsRows` (row inserted at 20 reads `scheduleNowOnLock = 0` after migrating). `ScheduleNowControllerTest` with a recording notifier and the file DB fixture:

```kotlin
@Test fun off_stops() = runBlocking { controller(db).refresh(); assertEquals(listOf("stop"), calls) }
@Test fun on_postsLineAndBoundary() = runBlocking {
    // rule 13:00–13:45 today, clock 13:20 local → setEnabled(true)
    // last call == post(ScheduleNowLine(825, listOf("Học"), null, emptyList()), refreshAt = today 13:45 local)
}
@Test fun on_nothingToday_postsNullUntilMidnight() = runBlocking { /* no rules → post(null, next local midnight) */ }
```

- [ ] **Step 2: Run** `./gradlew :shared:testAndroidHostTest --tests '*Migration20To21Test' --tests '*ScheduleNowControllerTest'` — Expected: FAIL (compile).
- [ ] **Step 3: Implement** the column, DAO, repository, migration, version bump, port and controller.
- [ ] **Step 4: Run** the two tests, then `./gradlew :shared:testAndroidHostTest --tests '*Migration*'` — Expected: PASS (all migration chains reach 21).
- [ ] **Step 5: Commit** `feat(schedule): scheduleNowOnLock setting (Room 21) and ScheduleNowController`.

### Task 3: Android notifier, receiver, hooks

**Files:**
- Create: `androidApp/src/main/kotlin/io/github/tavantuan24/asalife/schedule/AndroidScheduleNowNotifier.kt`, `ScheduleNowReceiver.kt`
- Modify: `androidApp/src/main/AndroidManifest.xml` (receiver, `exported="false"`), `androidApp/src/main/res/values/strings.xml`, `androidApp/.../di/AndroidAppContainer.kt` (param `scheduleNowNotifier: ScheduleNowNotifier = AndroidScheduleNowNotifier(context.applicationContext)`, build `ScheduleNowController`, pass `scheduleNow = …` to `AppContainer`), `shared/.../app/AppContainer.kt` (`val scheduleNow: ScheduleNowController? = null`), `androidApp/.../AsaLifeApplication.kt` (in the `observeRules().collect` loop also `container.scheduleNow?.refresh()`; in `publishReschedule()` add `runCatching { container.scheduleNow?.refresh() }`), `shared/.../domain/overlay/BubbleRoutes.kt` (`SCHEDULE = "Schedule"`, in `ALLOWED`), `shared/.../app/AppNavGraph.kt` (`BubbleRoutes.SCHEDULE -> navController.openTab(AppTab.Planner, plannerSection = PlannerSection.Schedule)`)
- Test: create `androidApp/src/test/kotlin/io/github/tavantuan24/asalife/schedule/ScheduleNowNoticeTest.kt`

**Interfaces:**
- Consumes: `ScheduleNowNotifier`, `ScheduleNowLine`, `ScheduleNowController` (Task 2).
- Produces: `internal fun scheduleNowPublicText(context: Context, line: ScheduleNowLine): String`, `internal fun scheduleNowPrivateText(context: Context, line: ScheduleNowLine): String` in `AndroidScheduleNowNotifier.kt`; `AndroidScheduleNowNotifier.NOTIFICATION_ID = 8_401`, `CHANNEL_ID = "asa_schedule_now"`, `REQUEST_CODE = 8_402`.

`post(null, at)` cancels the notification and sets the alarm; `stop()` cancels both. `ScheduleNowReceiver` → `goAsync` → `container.scheduleNow?.refresh()`. Strings: `schedule_now_channel` "Lịch đang diễn ra", `schedule_now_until_next` "Lịch đến %1$s · tiếp theo %2$s", `schedule_now_until_last` "Lịch đến %1$s · hết lịch hôm nay", `schedule_now_next` "Lịch tiếp theo lúc %1$s", private: `schedule_now_p_until_next` "%1$s đến %2$s · tiếp theo %3$s %4$s", `schedule_now_p_until_last` "%1$s đến %2$s · hết lịch hôm nay", `schedule_now_p_next` "Tiếp theo: %1$s lúc %2$s".

- [ ] **Step 1: Write the failing tests** (Robolectric, `TestAsaLifeApplication`):

```kotlin
@Test fun texts_publicAndPrivate() {
    val line = ScheduleNowLine(825, listOf("Học tiếng Anh"), 840, listOf("Đi chợ"))
    assertEquals("Lịch đến 13:45 · tiếp theo 14:00", scheduleNowPublicText(app, line))
    assertEquals("Học tiếng Anh đến 13:45 · tiếp theo Đi chợ 14:00", scheduleNowPrivateText(app, line))
    assertEquals("Lịch đến 00:00 · hết lịch hôm nay", scheduleNowPublicText(app, ScheduleNowLine(1440, listOf("Ngủ"), null, emptyList())))
    assertEquals("Lịch tiếp theo lúc 14:00", scheduleNowPublicText(app, ScheduleNowLine(null, emptyList(), 840, listOf("Đi chợ"))))
}
@Test fun publicVersion_hasNoTitles() { /* post a line; n.publicVersion text == public text; no title substring in publicVersion extras */ }
@Test fun post_isOngoingSilentPrivate_andSetsNonWakeupAlarm() { /* channel, FLAG_ONGOING_EVENT, VISIBILITY_PRIVATE, one alarm type RTC at refreshAt */ }
@Test fun turningOff_clearsNoticeAndAlarm() = runBlocking { /* setEnabled(true) with a running block, then setEnabled(false) → no notification 8_401, no alarm with request 8_402 */ }
@Test fun scheduleEdit_refreshesNow() = runBlocking { /* enabled, delete the current rule via repository → after collect loop runs, notice gone */ }
@Test fun publishReschedule_refreshesScheduleNow() = runBlocking { /* enabled, clear notifications, app.publishReschedule() → notice back */ }
```

- [ ] **Step 2: Run** `./gradlew :androidApp:testDebugUnitTest --tests '*ScheduleNow*'` — Expected: FAIL.
- [ ] **Step 3: Implement** notifier, receiver, strings, manifest, wiring, route.
- [ ] **Step 4: Run** — Expected: PASS.
- [ ] **Step 5: Commit** `feat(schedule): schedule-now line on the lock screen`.

### Task 4: Settings switch

**Files:**
- Modify: `shared/src/commonMain/kotlin/io/github/tavantuan24/asalife/feature/settings/SettingsScreen.kt` (`SettingsViewModel(…, scheduleNow: ScheduleNowController? = null)`, `val scheduleNow: StateFlow<Boolean?>` — `null` hides the row, like `scheduleReminder`; `fun setScheduleNow(on: Boolean)` with the same optimistic save/rollback as `setScheduleReminder`; screen param `scheduleNow: Boolean? = null, onScheduleNow: (Boolean) -> Unit = {}`; `ToggleRow(Res.string.schedule_now_label, checked, "settings_schedule_now", onScheduleNow)` after the reminder chips, inside the same group), `shared/.../app/AppNavGraph.kt` (pass `container.scheduleNow` and wire the callback), `shared/src/commonMain/composeResources/values/strings.xml` (`schedule_now_label` "Hiện lịch đang diễn ra trên màn hình khóa")
- Test: `shared/src/commonTest/kotlin/io/github/tavantuan24/asalife/feature/settings/SettingsViewModelTest.kt`; an androidApp UI test next to the existing settings schedule tests (find with `grep -rl settings_schedule_reminder androidApp/src/test`)

- [ ] **Step 1: Write the failing tests:** VM: `scheduleNow_nullWithoutController_falseByDefault_togglesAndRollsBackOnFailure`. UI: `settings_scheduleNowSwitch_showsUnderLich_andSaves` (click `settings_schedule_now` → stored `scheduleNowOnLock == true`).
- [ ] **Step 2: Run** `./gradlew :shared:testAndroidHostTest --tests '*SettingsViewModelTest'` and the UI test — Expected: FAIL.
- [ ] **Step 3: Implement.** If a screenshot golden of Settings changes, re-record only the affected goldens and say so in the PR.
- [ ] **Step 4: Run** — Expected: PASS.
- [ ] **Step 5: Commit** `feat(settings): switch for the schedule-now lock-screen line`.

### Task 5: Gate and emulator QA

- [ ] **Step 1:** Delete the stale merged-assets folders (Global Constraints), then `bash scripts/verify.sh` — Expected: PASS, ≥ 525 / ≥ 473 in 3 zones.
- [ ] **Step 2:** Emulator: setting off → nothing; on with a block now → lock screen shows the public line (check it is visible on the lock screen at all; if a low-importance notice is hidden there, switch the channel to default importance and post silently, re-run tests); unlocked shade shows names; edit the block → line updates; turn off → gone. Screenshots to `dist/lockscreen-3/`.
- [ ] **Step 3:** PR "feat(lockscreen): schedule-now line (3B)", merge per owner rule.

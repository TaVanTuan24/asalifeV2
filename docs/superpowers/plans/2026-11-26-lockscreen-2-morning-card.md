# Lock screen 2 · Morning card after the alarm (2B) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** After the user stops an alarm on the ringing screen (day or evening), the same lock-screen activity turns into an Asa greeting card instead of closing.

**Architecture:** Pure card model + text builders in `androidApp/.../alarm/MorningCard.kt`; a loader that waits briefly for the dismiss to be recorded and reads the wake reward, today's tasks and the first schedule block; a Compose `MorningCardScreen` in androidApp (it uses the widget WebP art via `painterResource`); `AlarmRingingActivity.onDismiss` switches to the card instead of `finish()`.

**Tech Stack:** Kotlin, Jetpack Compose (androidApp), `AsaV2Theme`, KeyguardManager, Robolectric + Compose UI tests.

**Spec:** `docs/superpowers/specs/2026-11-26-lockscreen-design.md` (section "2 · Morning card", "Shared rules")

## Global Constraints

- The stop command to `AlarmRingService` is sent exactly as today, before anything about the card; the card never delays it.
- Card only after a stop on the ringing screen (challenge or plain stop). Never after snooze, close, timeout, or a stop from the notification.
- Day part from the widget (`io.github.tavantuan24.asalife.widget.dayPart(hour)`): MORNING/AFTERNOON/EVENING → card; NIGHT (22:00–04:59) → `finish()` as today.
- Before first unlock (`deviceUserUnlocked()` false): card with greeting only.
- No names (quest, block, alarm label) on the card.
- Art: `R.drawable.widget_asa_wave`, lavender background `widget_tile`; dark mode follows `values-night`.
- Copy (exact):
  - heading: MORNING "Chào buổi sáng!", AFTERNOON "Chiều vui nha!", EVENING "Tối rồi nè!"
  - bubble parts, joined with a space, each omitted when unknown/zero: "Dậy đúng giờ rồi, +30 xu nè." (`+%1$d`); tasks and block: "Hôm nay mình có 4 việc nhỏ, lịch đầu tiên lúc 08:00."; tasks only: "Hôm nay mình có 4 việc nhỏ."; block only: "Lịch đầu tiên hôm nay lúc 08:00."
  - chips: "Việc nhỏ 1/4", "Lịch 08:00" (same omission rule)
  - buttons: "Mở khóa để bắt đầu", "Để sau"
- "Mở khóa để bắt đầu" → `KeyguardManager.requestDismissKeyguard`; on success start `MainActivity` (route `BubbleRoutes.HOME`) and finish; on cancel stay on the card. "Để sau" → finish. Card showing and the activity stops (screen off) → finish, so it is not found hours later.
- Gate: `scripts/verify.sh` PASS in 3 zones; floors 525 / 473.

## Review Focus

1. Wake reward not paid (already claimed today, timed out, deferred) → no xu sentence, card still shows. Test: Task 2 `load_alreadyClaimedToday_noXu`.
2. Dismiss write slower than the wait → card shows without xu after the wait, never hangs. Test: Task 2 `load_sessionNeverDismissed_givesUpAfterWait`.
3. Night alarm → no card; snooze → no card. Test: Task 4 `stopAtNight_finishes`, `snooze_finishesWithoutCard`.
4. Screen turns off while the card shows → activity finishes. Test: Task 4 `cardShowing_onStop_finishes`.
5. Huge font (fontScale 2.0) → buttons stay reachable (content scrolls, buttons pinned). Test: Task 3 `largeFont_buttonsVisible`.

---

### Task 1: Card model and text builders

**Files:**
- Create: `androidApp/src/main/kotlin/io/github/tavantuan24/asalife/alarm/MorningCard.kt`
- Modify: `androidApp/src/main/res/values/strings.xml`
- Test: `androidApp/src/test/kotlin/io/github/tavantuan24/asalife/alarm/MorningCardTextTest.kt`

**Interfaces:**
- Produces:
  - `enum class MorningHello { MORNING, AFTERNOON, EVENING }`
  - `data class MorningCardState(val hello: MorningHello, val paidXu: Long = 0, val tasksDone: Int? = null, val tasksTotal: Int? = null, val firstBlockMinute: Int? = null)`
  - `internal fun morningHello(localHour: Int): MorningHello?` (null at NIGHT)
  - `internal fun morningHeading(context: Context, hello: MorningHello): String`
  - `internal fun morningBubble(context: Context, state: MorningCardState): String`
  - `internal fun morningChips(context: Context, state: MorningCardState): List<String>`

- [ ] **Step 1: Write the failing tests:**

```kotlin
@Test fun hello_followsWidgetDayParts() { assertEquals(MorningHello.MORNING, morningHello(6)); assertEquals(MorningHello.AFTERNOON, morningHello(14)); assertEquals(MorningHello.EVENING, morningHello(19)); assertNull(morningHello(23)); assertNull(morningHello(3)) }
@Test fun bubble_full() { assertEquals("Dậy đúng giờ rồi, +30 xu nè. Hôm nay mình có 4 việc nhỏ, lịch đầu tiên lúc 08:00.",
    morningBubble(app, MorningCardState(MorningHello.MORNING, 30, 1, 4, 480))) }
@Test fun bubble_omitsWhatIsMissing() {
    assertEquals("Hôm nay mình có 4 việc nhỏ.", morningBubble(app, MorningCardState(MorningHello.MORNING, 0, 1, 4, null)))
    assertEquals("Lịch đầu tiên hôm nay lúc 08:00.", morningBubble(app, MorningCardState(MorningHello.MORNING, firstBlockMinute = 480)))
    assertEquals("", morningBubble(app, MorningCardState(MorningHello.EVENING)))
}
@Test fun chips() { assertEquals(listOf("Việc nhỏ 1/4", "Lịch 08:00"), morningChips(app, MorningCardState(MorningHello.MORNING, 30, 1, 4, 480))); assertEquals(emptyList(), morningChips(app, MorningCardState(MorningHello.MORNING))) }
```

- [ ] **Step 2: Run** `./gradlew :androidApp:testDebugUnitTest --tests '*MorningCardTextTest'` — Expected: compile failure.
- [ ] **Step 3: Implement** with strings `morning_hello_morning`, `morning_hello_afternoon`, `morning_hello_evening`, `morning_paid` "Dậy đúng giờ rồi, +%1$d xu nè.", `morning_tasks_block` "Hôm nay mình có %1$d việc nhỏ, lịch đầu tiên lúc %2$s.", `morning_tasks` "Hôm nay mình có %1$d việc nhỏ.", `morning_block` "Lịch đầu tiên hôm nay lúc %1$s.", `morning_chip_tasks` "Việc nhỏ %1$d/%2$d", `morning_chip_block` "Lịch %1$s", `morning_unlock` "Mở khóa để bắt đầu", `morning_later` "Để sau". Times via `formatMinute` / `formatClock`.
- [ ] **Step 4: Run** — Expected: PASS.
- [ ] **Step 5: Commit** `feat(alarm): morning card texts`.

### Task 2: Loader

**Files:**
- Modify: `androidApp/src/main/kotlin/io/github/tavantuan24/asalife/alarm/MorningCard.kt`
- Test: `androidApp/src/test/kotlin/io/github/tavantuan24/asalife/alarm/MorningCardLoadTest.kt`

**Interfaces:**
- Consumes: `MorningCardState`, `MorningHello` (Task 1); `AppContainer.alarmRepository.findSession(sessionId)` (`AlarmSession.phase`, `.rewardClaimed`); `loadTodayGlance(container)`; `ScheduleRepository.list(userId)` + `segmentsOn(today, rules)`; the wake quest's `definition.rewardAmount` (`AlarmRewardPolicy.WAKE_QUEST_ID`).
- Produces: `internal suspend fun loadMorningCard(container: AppContainer, sessionId: String, hello: MorningHello, waitMillis: Long = 2_000L, pollMillis: Long = 100L): MorningCardState`.

Poll `findSession` until `phase == AlarmPhase.DISMISSED` or `waitMillis` passes; `paidXu` = wake reward amount when `rewardClaimed`, else 0 (also 0 when it never got dismissed in time). Tasks from `loadTodayGlance` (`tasksTotal == 0` → both null). First block = smallest `startMinute` > current local minute among today's non-tail segments. Any failure → that part null; never throws.

- [ ] **Step 1: Write the failing tests** (TestAsaLifeApplication, clock at 06:30 local; create an alarm and a RINGING session the way `AlarmBootTest`/`AlarmRewardAndRescheduleTest` do, then dismiss through `AlarmActions.dismiss`):

```kotlin
@Test fun load_afterDismiss_paidTasksAndFirstBlock() = runBlocking { /* rule 08:00–09:00 today; dismiss → state == MorningCardState(MORNING, 30, 1, 4, 480) (wake now done → 1/4) */ }
@Test fun load_alreadyClaimedToday_noXu() = runBlocking { /* second alarm same day → paidXu == 0 */ }
@Test fun load_sessionNeverDismissed_givesUpAfterWait() = runBlocking { /* no dismiss, waitMillis = 200 → returns with paidXu 0 within ~1 s */ }
@Test fun load_noScheduleNoTasks_nullParts() = runBlocking { /* firstBlockMinute == null when the only block already started */ }
```

- [ ] **Step 2: Run** `./gradlew :androidApp:testDebugUnitTest --tests '*MorningCardLoadTest'` — Expected: FAIL.
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run** — Expected: PASS.
- [ ] **Step 5: Commit** `feat(alarm): load the morning card after a stop`.

### Task 3: `MorningCardScreen` (Compose, mockup 2B)

**Files:**
- Create: `androidApp/src/main/kotlin/io/github/tavantuan24/asalife/alarm/MorningCardScreen.kt`
- Test: `androidApp/src/test/kotlin/io/github/tavantuan24/asalife/alarm/MorningCardScreenTest.kt`

**Interfaces:**
- Consumes: Task 1 builders.
- Produces: `@Composable internal fun MorningCardScreen(state: MorningCardState, onUnlock: () -> Unit, onLater: () -> Unit, modifier: Modifier = Modifier)`; test tags `morning_card`, `morning_bubble`, `morning_unlock`, `morning_later`.

Layout: lavender (`widget_tile`) full screen, safe-drawing insets; top: date line is NOT shown (the lock screen clock is already there); bubble (white, `widget_bubble`, heading + `morningBubble` text, bubble text hidden when empty); Asa wave image filling the middle (`ContentScale.Fit`, decorative); chips row; pinned bottom: primary pill button + text button (≥ 48dp). The middle scrolls, buttons never scroll away.

- [ ] **Step 1: Write the failing tests** (`createComposeRule`, `AsaV2Theme`):

```kotlin
@Test fun showsHeadingBubbleChips_andButtonsCallBack() { /* full state → "Chào buổi sáng!", bubble text, both chips; click unlock/later → callbacks counted */ }
@Test fun emptyParts_hideBubbleTextAndChips() { /* MorningCardState(EVENING) → "Tối rồi nè!" shown, no chip nodes */ }
@Test fun largeFont_buttonsVisible() { /* fontScale 2.0 via LocalDensity, 360×640 → morning_unlock and morning_later isDisplayed */ }
```

- [ ] **Step 2: Run** `./gradlew :androidApp:testDebugUnitTest --tests '*MorningCardScreenTest'` — Expected: FAIL.
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run** — Expected: PASS.
- [ ] **Step 5: Commit** `feat(alarm): morning card screen (2B)`.

### Task 4: Wire into `AlarmRingingActivity`

**Files:**
- Modify: `androidApp/src/main/kotlin/io/github/tavantuan24/asalife/alarm/AlarmRingingActivity.kt`
- Test: `androidApp/src/test/kotlin/io/github/tavantuan24/asalife/alarm/MorningCardFlowTest.kt`

**Interfaces:**
- Consumes: Tasks 1–3.

Change only `onDismiss`: keep `clearThisOccurrence` + `command(ACTION_DISMISS, …)` first; then `val hello = morningHello(localHour)` (container time, or `createAndroidTimeEnvironment()` before first unlock); `null` → `finish()`; else set a `morning: MorningCardState?` state (start with `MorningCardState(hello)` so the card appears at once), and if unlocked and `sessionId` known, `loadMorningCard(...)` in `lifecycleScope` and replace it. While `morning != null`, render `MorningCardScreen` instead of `AlarmRingingScreen`. `onUnlock`: `getSystemService(KeyguardManager::class.java).requestDismissKeyguard(this, callback)`; `onDismissSucceeded` → start `MainActivity` with `BubbleRoutes.EXTRA = BubbleRoutes.HOME`, `FLAG_ACTIVITY_NEW_TASK`, then `finish()`. `onLater` → `finish()`. `onStop()` → if `morning != null` `finish()`. A new ring arriving via `onNewIntent` clears `morning` (the new ring wins).

- [ ] **Step 1: Write the failing tests** (Robolectric, `TestAsaLifeApplication`, start the activity with a RINGING occurrence as `AlarmRingingNowTest` does; set `app.epochMillis`/`zoneId` for the hour):

```kotlin
@Test fun stopInTheMorning_showsCard_andSendsDismissFirst() { /* 06:30 → click stop → next started service intent action == ACTION_DISMISS; node "morning_card" exists; activity not finishing */ }
@Test fun stopAtNight_finishes() { /* 23:30 → stop → isFinishing */ }
@Test fun snooze_finishesWithoutCard() { /* 06:30 → snooze → isFinishing, no morning_card */ }
@Test fun later_finishes() { /* card → click morning_later → isFinishing */ }
@Test fun cardShowing_onStop_finishes() { /* card → controller.pause().stop() → isFinishing */ }
@Test fun newRingWhileCardShows_showsTheRing() { /* card → onNewIntent with another occurrence → no morning_card */ }
```

- [ ] **Step 2: Run** `./gradlew :androidApp:testDebugUnitTest --tests '*MorningCardFlowTest' --tests '*AlarmRinging*'` — Expected: new tests FAIL, existing ones PASS.
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run** the same — Expected: all PASS.
- [ ] **Step 5: Commit** `feat(alarm): show the morning card after stopping an alarm`.

### Task 5: Gate and emulator QA

- [ ] **Step 1:** `bash scripts/verify.sh` — Expected: PASS, ≥ 525 / ≥ 473 in 3 zones.
- [ ] **Step 2:** Emulator: "Thử báo thức sau 2 phút" (#51) with challenge on → 3 taps → card with +30 xu (first today), "Để sau" closes; again → card without xu; "Mở khóa để bắt đầu" opens Home (emulator has no PIN, so unlock succeeds at once); timezone trick (`cmd alarm set-timezone`) for an alarm at 23:xx → no card; snooze → no card; dark mode; font 2.0. Restore timezone/font after. Screenshots to `dist/lockscreen-2/`.
- [ ] **Step 3:** PR "feat(lockscreen): morning card after the alarm (2B)", merge per owner rule.

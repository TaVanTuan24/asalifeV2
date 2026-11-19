# Focus Timer Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** A 25-minute focus quest (+40 xu once a day) with a start/pause/resume/cancel card in Việc nhỏ, counted on the wall clock, with one notification at the end.

**Architecture:** Pure `FocusPolicy` math in `domain/focus`. The session is three nullable/default columns on `app_settings` (Room 18). `FocusController` (shared) owns start/pause/resume/cancel/settle; settle claims the `focus` quest through the existing `QuestRepository.complete` (idempotent reward key). An Android `FocusScheduler` enqueues one WorkManager job that settles and posts the notification.

**Tech Stack:** Kotlin Multiplatform, Room KMP, Compose Multiplatform, WorkManager, Robolectric/Roborazzi.

**Spec:** `docs/superpowers/specs/2026-11-18-focus-timer-design.md`

## Global Constraints

- Duration fixed at `25 * 60_000L` ms. Reward 40 xu, `dailyLimit` 1, quest id `focus`, kind `FOCUS`, title "Tập trung 25 phút".
- `DAILY_BUDGET` / `DAILY_REWARD_BUDGET` 100 → 140.
- Elapsed = `elapsedMs + (now − startedAt if running)`, clamped ≥ 0.
- Reward only via `QuestRepository.complete`; the generic "Hoàn thành" path must never complete `focus`.
- No notification permission → timer still works; notifier returns false.
- Reuse the quest seed at runtime (`QuestSeeds`), no SQL insert for the quest.

## Review Focus

- Pause right after start (elapsed 0) must stay "paused", not look idle → nullable `focusStartedAt` marks a session.
- Clock moved backwards while running → elapsed never negative (FocusPolicyTest).
- Settle twice (worker + screen) → one wallet transaction (FocusControllerTest).
- Session still there after the ViewModel/process is recreated (FocusControllerTest reads from repository).
- Quest already claimed today, second session finishes → session cleared, no second reward.

---

### Task 1: Domain policy + quest seed + budget

**Files:** Create `shared/src/commonMain/.../domain/focus/FocusPolicy.kt`; modify `data/local/QuestSeeds.kt`, `domain/usecase/DailyQuestPolicy.kt`; tests `commonTest/.../domain/focus/FocusPolicyTest.kt`, `DailyQuestPolicyTest.kt`.

**Produces:**
- `data class FocusSession(val startedAtMillis: Long, val elapsedMillis: Long, val running: Boolean)`
- `object FocusPolicy { QUEST_ID = "focus"; DURATION_MILLIS; fun elapsed(s, now): Long; fun remaining(s, now): Long; fun done(s, now): Boolean; fun start(now): FocusSession; fun pause(s, now); fun resume(s, now) }`

- [ ] Test: start→+10 min pause→+1 h resume→+15 min ⇒ elapsed 25 min, done; clock back 5 min while running ⇒ elapsed == accumulated (≥0); remaining never < 0.
- [ ] Implement; add `QuestSeed("focus", "Tập trung 25 phút", "FOCUS", 40L, 1)` to both seed lists, `displayOrder("focus") = 3`, budgets 140.
- [ ] Fix seed/budget/count assertions that expected 3 quests / 100.

### Task 2: Room 18 session columns + repository

**Files:** Create `data/local/migration/Migration17To18.kt`, `androidHostTest/.../Migration17To18Test.kt`; modify `AppSettingsEntity`, `SettingsDao`, `SettingsRepository`, `RoomSettingsRepository`, `AsaLifeDatabase` (17→18), `AndroidDatabaseFactory`, migration-chain tests (17L→18L, append `Migration17To18`, Migration12To13 settings string `+ "||0|0"`).

**Produces:** `SettingsRepository.observeFocusSession(userId): Flow<FocusSession?>`, `focusSession(userId): FocusSession?`, `setFocusSession(userId, session: FocusSession?)` (defaults: `flowOf(null)`, `null`, `Unit`).

- [ ] SQL: `focusStartedAt INTEGER` (nullable), `focusElapsedMs INTEGER NOT NULL DEFAULT 0`, `focusRunning INTEGER NOT NULL DEFAULT 0`.
- [ ] Migration test: v17 row keeps settings, session null.

### Task 3: FocusController

**Files:** Create `feature/focus/FocusController.kt`, `platform/FocusPorts.kt` (`interface FocusScheduler { fun schedule(delayMillis: Long); fun cancel() }`, `NoOpFocusScheduler`); test `commonTest/.../feature/focus/FocusControllerTest.kt`; wire `AppContainer.focus: FocusController?` (null by default) and Android container.

**Produces:** `class FocusController(profiles, settings, quests, time: TimeEnvironment, scheduler)` with `suspend fun start()`, `pause()`, `resume()`, `cancel()`, `settle(): Boolean` (true when this call finished a session), `fun observe(): Flow<FocusSession?>`.

- [ ] Tests: start schedules full duration; pause cancels; resume schedules remaining; settle before 25 min does nothing; settle after ⇒ quest claimed + session null + returns true; settle twice ⇒ one claim; claimed already ⇒ cleared, no second reward.

### Task 4: UI + ViewModel + notification

**Files:** Create `feature/quest/FocusCard.kt`; modify `QuestsScreen.kt` (params `focus: FocusCardState? = null`, `onFocusStart/Pause/Resume/Cancel`), `QuestsViewModel` (ticks every second while running, calls settle at 0), `QuestRow` (no complete button for `focus`), `AppNavGraph`, strings; Android `focus/FocusWorker.kt`, `AndroidFocusScheduler.kt`, `FocusNotifier.kt`, string `focus_channel`; tests `androidApp/src/test/.../FocusCardUiTest.kt`; re-record Việc nhỏ goldens.

- [ ] UI test: idle shows "Bắt đầu"; running shows mm:ss and "Tạm dừng"/"Huỷ"; paused shows "Tiếp tục"; focus quest row has no "Hoàn thành".
- [ ] Run `scripts/verify.sh`; PR; merge when green.

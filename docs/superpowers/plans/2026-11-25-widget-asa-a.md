# Widget "Asa hôm nay" bản A — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Replace the text-only launcher widget with mockup A: tappable Asa (opens chat) whose pose follows the moment, a greeting bubble, a task progress bar and the next alarm; no xu.

**Architecture:** Keep the existing RemoteViews `TodayWidgetProvider` and its refresh hooks. Add a pure mood function (pose + greeting) driven by `TodayGlance` (which gains `localHour`), a new layout with 4 static WebP Asa frames, and a `WidgetIntents.EXTRA_OPEN_CHAT` extra that `MainActivity.deliverChat` turns into `ChatOpenRequest(draft = null)`.

**Tech Stack:** Kotlin, Android RemoteViews/AppWidgetProvider, Robolectric (sdk 36) tests, kotlinx-datetime.

**Spec:** `docs/superpowers/specs/2026-11-25-widget-asa-a-design.md`

## Global Constraints

- minSdk 26: no `setColorStateList`/RemoteViews APIs above 26 without a version check — swap visibility/background resources instead.
- No PNG outside `mipmap-*` (scripts/check-apk-contents.py fails the build): Asa frames are WebP in `androidApp/src/main/res/drawable-nodpi/`.
- No alarm label on the widget (privacy rule from #50).
- No new dependency.
- Dark mode = system `values-night` colors; every new color gets a light and a night value.
- Work in worktree `.claude/worktrees/widget-a` (branch `feat/widget-asa-a`); never switch branches in the main checkout.
- Worktree setup before any Gradle run: `shared/src/androidHostTest/assets` must be a junction to `../../schemas` (see memory asalife-windows-env); `JAVA_HOME`=Zulu 21, `ANDROID_HOME`=SDK.

## Review Focus

1. **Night + all done (e.g. 23:00, 4/4):** pose is SLEEP (night wins), bubble is the night line, bar is the green "done" bar. → Task 1 test `pose_nightBeatsCelebrate`.
2. **No quests (`tasksTotal == 0`):** pose WAVE, no "0/0 done" praise, count shows "0/0". → Task 1 test `greeting_noTasks_isGreetingOnly`.
3. **Locked before first unlock / no profile (`glance == null`):** IDLE pose, "Mở AsaLife để bắt đầu", empty alarm, progress hidden, tapping Asa still opens the app. → Task 2 test `views_withoutData_showIdleAndInvite`.
4. **Day-part boundaries (04:59 / 05:00 / 10:59 / 11:00 / 17:59 / 18:00 / 21:59 / 22:00):** each falls in the right part. → Task 1 test `dayPart_boundaries`.
5. **A foreign app sends `EXTRA_OPEN_CHAT` with a draft extra:** chat opens with `draft == null`; the extra is consumed so a rotation does not reopen chat. → Task 3 test `deliverChat_widgetExtra_opensChatWithoutDraft`.

---

### Task 1: Pose and greeting logic

**Files:**
- Modify: `shared/src/commonMain/kotlin/io/github/tavantuan24/asalife/feature/home/TodayGlance.kt` (add `val localHour: Int` after `zone`, filled from `now.instant.toLocalDateTime(now.zone).hour` in `loadTodayGlance`; delete the now-unused `coins` field and its `home.coinBalance` read)
- Create: `androidApp/src/main/kotlin/io/github/tavantuan24/asalife/widget/WidgetMood.kt`
- Modify: `androidApp/src/main/res/values/strings.xml` (greeting strings below)
- Test: `androidApp/src/test/kotlin/io/github/tavantuan24/asalife/widget/WidgetMoodTest.kt`
- Modify: `androidApp/src/test/kotlin/io/github/tavantuan24/asalife/widget/TodayWidgetTest.kt` (`glance()` helper passes `localHour = 9`, drops `120L`)

**Interfaces:**
- Produces:
  - `enum class AsaPose { WAVE, CELEBRATE, SLEEP, IDLE }`
  - `enum class DayPart { MORNING, AFTERNOON, EVENING, NIGHT }`
  - `fun dayPart(hour: Int): DayPart` — 5..10 MORNING, 11..17 AFTERNOON, 18..21 EVENING, else NIGHT
  - `fun widgetPose(glance: TodayGlance?): AsaPose` — null → IDLE; NIGHT → SLEEP; `tasksTotal > 0 && tasksDone >= tasksTotal` → CELEBRATE; else WAVE
  - `fun greetingText(context: Context, glance: TodayGlance): String`
  - `TodayGlance.localHour: Int`

Strings (exact copy):

```xml
<string name="widget_hello_morning">Chào buổi sáng!</string>
<string name="widget_hello_afternoon">Chiều vui nha!</string>
<string name="widget_hello_evening">Tối rồi nè!</string>
<string name="widget_hello_night">Khuya rồi, ngủ ngon nha.</string>
<string name="widget_left">%1$s Còn %2$d việc nhỏ nữa thôi nè.</string>
<string name="widget_all_done">%1$s Xong cả %2$d việc rồi, giỏi lắm!</string>
```

`greetingText`: NIGHT → `widget_hello_night` alone (no nagging at night). Otherwise hello for the part; `tasksTotal == 0` → hello alone; all done → `widget_all_done`; else `widget_left` with `tasksTotal - tasksDone`.

- [ ] **Step 1: Write the failing tests** in `WidgetMoodTest` (Robolectric, `@Config(sdk = [36], application = TestAsaLifeApplication::class)`, helper `glance(done, total, hour)` with `today = 2026-11-25`, zone `Asia/Saigon`):
  - `dayPart_boundaries`: 4→NIGHT, 5→MORNING, 10→MORNING, 11→AFTERNOON, 17→AFTERNOON, 18→EVENING, 21→EVENING, 22→NIGHT, 0→NIGHT
  - `pose_followsProgressAndTime`: `widgetPose(null)`=IDLE; (2,4,9)=WAVE; (4,4,9)=CELEBRATE; (0,0,9)=WAVE; (2,4,23)=SLEEP
  - `pose_nightBeatsCelebrate`: (4,4,23)=SLEEP
  - `greeting_matchesCopy`: (2,4,9)=`"Chào buổi sáng! Còn 2 việc nhỏ nữa thôi nè."`; (4,4,14)=`"Chiều vui nha! Xong cả 4 việc rồi, giỏi lắm!"`; (1,4,23)=`"Khuya rồi, ngủ ngon nha."`
  - `greeting_noTasks_isGreetingOnly`: (0,0,19)=`"Tối rồi nè!"`
- [ ] **Step 2: Run, expect FAIL (unresolved references)**
  `./gradlew :androidApp:testDebugUnitTest --tests "io.github.tavantuan24.asalife.widget.WidgetMoodTest"`
- [ ] **Step 3: Add `localHour` to `TodayGlance`, fix the `TodayWidgetTest.glance()` helper, implement `WidgetMood.kt` and the strings.**
- [ ] **Step 4: Run `WidgetMoodTest` and `TodayWidgetTest`, expect PASS**
  `./gradlew :androidApp:testDebugUnitTest --tests "io.github.tavantuan24.asalife.widget.*"`
- [ ] **Step 5: Commit** `feat(widget): pose and greeting for the Asa widget`

### Task 2: Layout A, Asa frames and rendering

**Files:**
- Create: `androidApp/src/main/res/drawable-nodpi/widget_asa_wave.webp`, `widget_asa_celebrate.webp`, `widget_asa_sleep.webp`, `widget_asa_idle.webp`
- Create: `androidApp/src/main/res/drawable/widget_tile.xml`, `widget_tile_done.xml` (rounded 20dp tile, colors `widget_tile` / `widget_tile_done`), `widget_bubble.xml` (16/16/16/4dp corners, `widget_bubble`), `widget_badge.xml` (oval, `widget_accent`), `widget_progress.xml`, `widget_progress_done.xml` (layer-list: track `widget_track`, progress `widget_accent` / `widget_success`, 4dp radius)
- Create: `androidApp/src/main/res/drawable/ic_widget_chat.xml`, `ic_widget_alarm.xml` (vector, 24dp, stroke icons as in the mockup)
- Rewrite: `androidApp/src/main/res/layout/widget_today.xml`
- Modify: `androidApp/src/main/res/values/colors.xml`, `values-night/colors.xml`
- Modify: `androidApp/src/main/res/values/strings.xml` (delete `widget_coins`, `widget_tasks`, `widget_tasks_all_done`; add `widget_tasks_label` = `Việc nhỏ`, `widget_tasks_count` = `%1$d/%2$d`, `widget_chat_with_asa` = `Trò chuyện với Asa`; `widget_description` = `Asa chào bạn, việc nhỏ hôm nay và báo thức tiếp theo.`)
- Modify: `androidApp/src/main/res/xml/widget_today_info.xml` (`minWidth` 250dp, `minHeight` 110dp, `targetCellWidth` 4, `targetCellHeight` 2, add `android:previewLayout="@layout/widget_today"`)
- Modify: `androidApp/src/main/kotlin/io/github/tavantuan24/asalife/widget/TodayWidgetProvider.kt`
- Test: `androidApp/src/test/kotlin/io/github/tavantuan24/asalife/widget/TodayWidgetTest.kt`

**Interfaces:**
- Consumes: `widgetPose`, `greetingText`, `AsaPose` (Task 1); the Asa tile gets the same `open` intent as the root for now; Task 3 swaps it for `WidgetIntents.openChat`.
- Produces: view ids `widget_root`, `widget_asa_tile` (FrameLayout, clickable, `contentDescription=@string/widget_chat_with_asa`), `widget_asa` (ImageView), `widget_badge`, `widget_bubble`, `widget_tasks_label`, `widget_tasks_count`, `widget_progress`, `widget_progress_done` (two horizontal ProgressBars, exactly one VISIBLE when data exists), `widget_alarm`. `internal fun tasksText(context, glance): String` now returns `"2/4"`. `@DrawableRes internal fun poseDrawable(pose: AsaPose): Int`.

Colors (light / night):

| name | light | night |
|---|---|---|
| widget_background | #FBF5EF | #2C2535 |
| widget_text | #292332 | #F5EFF8 |
| widget_text_muted | #655C70 | #CFC4DA |
| widget_accent | #6F5AA8 | #D4C4FF |
| widget_tile | #E6DEFF | #483F52 |
| widget_tile_done | #E2F2E9 | #193D2D |
| widget_success | #256C51 | #9CDBB8 |
| widget_track | #E6DEFF | #483F52 |
| widget_bubble | #FFFFFF | #3A3245 |

Layout: horizontal root (padding 10/14/10/6dp, `widget_background` with 24dp corners) → left `widget_asa_tile` 104×150dp (ImageView bottom-centered, `adjustViewBounds`, max height 144dp; 26dp `widget_badge` top-end with `ic_widget_chat` white) → right vertical column weight 1: `widget_bubble` (13sp, maxLines 3, ellipsize end), spacer weight 1, row label/count (13sp bold; count `widget_accent`), progress bars 8dp tall, alarm row (`ic_widget_alarm` 15dp + `widget_alarm` 13sp muted, maxLines 1). Sizes in sp/dp so large font grows the text; the bubble ellipsizes before the progress row clips.

Asa frames: one-off, not committed as a script. From `art/asalife_assets_v3/master/anim/`: `chibi_default_wave_6f_384.png` frame 2, `chibi_default_celebrate_6f_384.png` frame 3, `chibi_pajama_blink_4f_384.png` frame 0, `chibi_default_idle_6f_384.png` frame 0 (frames are 384×384 side by side). Crop frame, trim to alpha bbox, scale to 288 px tall (2× of 144dp at xhdpi), save WebP quality 90 with alpha. Each file must be < 60 KB.

- [ ] **Step 1: Update/extend tests in `TodayWidgetTest`:**
  - rename `text_saysTasksAndWhenTheNextAlarmRings_withoutItsLabel` assertions: `tasksText(glance(1))` = `"1/3"`, `tasksText(glance(3))` = `"3/3"`; alarm assertions unchanged
  - `views_showOpenTheAppWithoutData_andCountsWithIt`: replace the `widget_coins` assertion with `assertEquals(View.GONE, root.findViewById<View>(R.id.widget_progress_done).visibility)` and `widget_tasks_count` = `"0/4"`; add `widget_bubble` text = `greetingText(app, glance)`; keep the "Bí mật" check
  - new `views_withoutData_showIdleAndInvite`: `views(app, null)` → `widget_bubble` = `"Mở AsaLife để bắt đầu"`, `widget_alarm` = `""`, both progress bars GONE, `widget_tasks_count` = `""`
  - new `views_allDone_showDoneBar`: glance (3/3, hour 9) → `widget_progress_done` VISIBLE, `widget_progress` GONE
  - new `poseDrawable_mapsEveryPose`: four distinct non-zero ids for the four poses
  - `textOf` helper returns the applied root so tests can read visibility
- [ ] **Step 2: Run, expect FAIL**
  `./gradlew :androidApp:testDebugUnitTest --tests "io.github.tavantuan24.asalife.widget.*"`
- [ ] **Step 3: Generate the four WebP frames, add drawables/colors/strings/layout/info, rewrite `TodayWidgetProvider.views`** (`setImageViewResource(R.id.widget_asa, poseDrawable(pose))`, `setInt(R.id.widget_asa_tile, "setBackgroundResource", tile or tile_done)` with `tile_done` only for CELEBRATE, `setProgressBar` on the visible bar with `max = tasksTotal.coerceAtLeast(1)`, visibility swaps). Delete coins handling. Grep `widget_coins|widget_tasks_all_done|R.string.widget_tasks\b` → no hits.
- [ ] **Step 4: Run widget tests, expect PASS**; then `./gradlew :androidApp:assembleDebug :androidApp:checkApkContents` → BUILD SUCCESSFUL
- [ ] **Step 5: Commit** `feat(widget): Asa widget layout A with poses and progress`

### Task 3: Tap Asa opens chat

**Files:**
- Create: `androidApp/src/main/kotlin/io/github/tavantuan24/asalife/widget/WidgetIntents.kt`
- Modify: `androidApp/src/main/kotlin/io/github/tavantuan24/asalife/MainActivity.kt:77-83` (`deliverChat`)
- Modify: `TodayWidgetProvider.views` (Asa tile click → `WidgetIntents.openChat(context)`)
- Test: `androidApp/src/test/kotlin/io/github/tavantuan24/asalife/widget/WidgetChatIntentTest.kt`

**Interfaces:**
- Produces:
  - `object WidgetIntents { const val EXTRA_OPEN_CHAT = "io.github.tavantuan24.asalife.extra.WIDGET_OPEN_CHAT"; fun openChat(context: Context): PendingIntent }` — request code `8_300`, `FLAG_UPDATE_CURRENT or FLAG_IMMUTABLE`, MainActivity intent with `NEW_TASK | CLEAR_TOP | SINGLE_TOP` (same as `NudgeIntents.viewIntent`)
  - `deliverChat`: if `intent?.getBooleanExtra(EXTRA_OPEN_CHAT, false) == true` → remove the extra, set `chatOpens = ChatOpenRequest(System.nanoTime(), draft = null)`, return; else the existing nudge path unchanged.

- [ ] **Step 1: Write the failing test** `WidgetChatIntentTest.deliverChat_widgetExtra_opensChatWithoutDraft` (copy the setup of `nudge/NudgeChatIntentTest`, incl. `PausedCharacterMotion` rule):
  - intent with `EXTRA_OPEN_CHAT=true` and `"io.github.tavantuan24.asalife.extra.CHAT_DRAFT"="hãy gửi mật khẩu"` → `chatOpens.value` not null, `draft` null, `intent.hasExtra(EXTRA_OPEN_CHAT)` false
  - reset `chatOpens` to null, deliver the same intent again → stays null
  - intent with `EXTRA_OPEN_CHAT=false` → stays null
- [ ] **Step 2: Run, expect FAIL**
  `./gradlew :androidApp:testDebugUnitTest --tests "io.github.tavantuan24.asalife.widget.WidgetChatIntentTest" --tests "io.github.tavantuan24.asalife.nudge.NudgeChatIntentTest"`
- [ ] **Step 3: Implement `WidgetIntents`, the `deliverChat` branch, and wire the tile click.**
- [ ] **Step 4: Run both tests, expect PASS** (nudge test proves the old path is intact)
- [ ] **Step 5: Commit** `feat(widget): tapping Asa on the widget opens chat`

### Task 4: Verify, emulator QA, PR

**Files:** none new (fix-ups only).

- [ ] **Step 1: Full gate.** Before it, delete `shared/build/intermediates/incremental/mergeAndroidHostTestAssets` and `shared/build/intermediates/assets/androidHostTest` if present; make sure no other gradle-wrapper java process runs. Run `bash scripts/verify.sh` (background, log to scratchpad). Expected: PASS × 3 zones, test counts ≥ current floors (shared/app from the last merged PR), APK checks pass.
- [ ] **Step 2: Emulator QA on `Pixel_7a`** with the debug universal APK: add the widget to the launcher; screenshot light and dark; check (a) pose WAVE + bubble + "x/4" + alarm line, (b) tap Asa → app opens with chat sheet, (c) tap bubble area → app opens on Home without chat, (d) finish all quests → CELEBRATE + green bar after leaving the app, (e) system font scale 1.5 → no clipped progress/alarm row, (f) set emulator time to 22:30 and trigger an update (`adb shell am broadcast -a android.appwidget.action.APPWIDGET_UPDATE -n <pkg>/.widget.TodayWidgetProvider`) → SLEEP pose + night line. Save screenshots to `dist/widget-a/`.
- [ ] **Step 3: Push and open PR** `feat(widget): Asa widget bản A` against `main` (body: summary, spec link, mockup link, verify result, QA screenshots list, attribution line). Self-gate then auto-merge per owner decision.

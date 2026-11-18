# Lịch trình lưới tuần + AI điền cả tuần — kế hoạch triển khai

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Trang Lịch trình hiện lưới T2–T6, 07:00–22:00. Nút "AI điền lịch" nhận một đoạn kể cả tuần (≤ 1000 ký tự) và hiện bản nháp trên lưới trước khi lưu.

**Architecture:** Phần tính toán lưới (khối, làn chồng giờ, ô chạm) là hàm thuần trong `ScheduleGrid.kt`, có test ở `commonTest`. `ScheduleWeekGrid.kt` là composable dùng chung cho màn chính và màn xem trước. Luồng AI, màn đồng ý, xử lý trùng và trình sửa giữ nguyên, chỉ nới giới hạn. Máy chủ nhận thêm tham số `maxTokens` cho riêng lịch.

**Tech Stack:** Kotlin Multiplatform, Compose Multiplatform (Material3), Ktor server, kotlin.test (`commonTest`, `server/src/test`), Robolectric và golden test trong `androidApp/src/test`.

**Spec:** `docs/superpowers/specs/2026-11-17-schedule-week-grid-design.md`

## Global Constraints

- Khung lưới: `TEMPLATE_START_MINUTE = 7 * 60`, `TEMPLATE_END_MINUTE = 22 * 60`. Cột: MONDAY…FRIDAY.
- Giới hạn câu AI là 1000 ký tự ở cả client (`ScheduleViewModel`, `HttpScheduleInterpreter`) và server (`ScheduleInterpret.kt`). `SCHEDULE_DRAFT_MAX` giữ 32.
- Không đổi mô hình dữ liệu, Room hay migration. Không xoá hay sửa ngầm khối T7/CN, khối có ngày cụ thể hoặc khối ngoài khung.
- Giữ testTag cũ nếu còn nghĩa: `schedule_root`, `schedule_event_<intervalId>_<DAY>`, `schedule_legacy_<id>`, `schedule_legacy_section`, `schedule_preview_<i>`, `schedule_confirm_add`, `schedule_replace_review`.
- Mỗi giờ cao 56dp. Cột giờ 40dp. Vùng chạm của khối ≥ 48dp.
- Không commit `gradle/libs.versions.toml` và `gradle/gradle-daemon-jvm.properties`, đây là thay đổi local của owner.
- JDK 21 và SDK theo ghi chú môi trường. Gate là `scripts/verify.sh`.

## Review Focus

1. Khối 06:00–08:00 đã lưu trước đây: không hiện trên lưới, phải hiện ở mục ngoài lưới và vẫn sửa được (Task 3 test).
2. Khối T2–T6 + T7: hiện trên lưới ở T2–T6 **và** trong mục ngoài lưới (Task 3 test).
3. Ba khối chồng giờ cùng ngày: không đè lên nhau, mỗi khối một làn (Task 3 test).
4. Chạm ô trống lúc 21:40: khối mới phải là 21:00–22:00, không phải 21:00–22:40 (Task 3 test, và Task 5 test cho `beginAdd`).
5. Máy chủ AI trả bản nháp dài cho câu cả tuần: phải có đủ token, không bị cắt JSON (Task 1 test ghi lại `maxTokens`).

---

### Task 0: Nhánh và tài liệu

- [ ] **Step 1:** `git switch -c feat/schedule-week-grid main`. Hai file local của owner sẽ đi theo, không commit chúng.
- [ ] **Step 2:** Commit spec và plan.

```bash
git add docs/superpowers/specs/2026-11-17-schedule-week-grid-design.md docs/superpowers/plans/2026-11-17-schedule-week-grid.md
git commit -m "docs: design and plan for the week-grid schedule"
```

### Task 1: Máy chủ nhận câu cả tuần

**Files:**
- Modify: `server/src/main/kotlin/io/github/tavantuan24/asalife/server/LlmProvider.kt` (interface `:25`, `completionRequest` `:90`, `completionRequestJson` `:98`)
- Modify: `server/src/main/kotlin/io/github/tavantuan24/asalife/server/ScheduleInterpret.kt` (`:44`, `:56`, `SCHEDULE_PROMPT` `:78`)
- Modify: `server/src/test/kotlin/io/github/tavantuan24/asalife/server/ChatRouteTest.kt:245` (fake provider override)
- Test: `server/src/test/kotlin/io/github/tavantuan24/asalife/server/ScheduleInterpretTest.kt`

**Interfaces:**
- Produces: `LlmProvider.complete(messages: List<LlmTurn>, maxTokens: Int = OpenAiCompatibleClient.MAX_COMPLETION_TOKENS): String`, `const val SCHEDULE_MAX_TOKENS = 2048`, `const val SCHEDULE_TEXT_MAX = 1000`.

- [ ] **Step 1: Viết test lỗi** trong `ScheduleInterpretTest`:
  - `weekLongSentence_upTo1000Chars_isAccepted`: gửi `"a".repeat(1000)` (hoặc câu mẫu đệm tới 1000) và mong status khác 400.
  - `sentenceOver1000Chars_isRejected`: gửi 1001 ký tự, mong 400.
  - `scheduleCall_asksFor2048Tokens`: `RecordingScheduleProvider` ghi lại `maxTokens` và mong bằng `2048`.
  - `schedulePrompt_asksToGroupSameBlocksAcrossDays`: system turn đã ghi chứa `"weekdays"` và `"one event"`.
- [ ] **Step 2: Chạy** `./gradlew :server:test --tests "*ScheduleInterpretTest*"`. Mong FAIL (chưa có tham số `maxTokens`).
- [ ] **Step 3: Cài đặt**
  - Thêm tham số `maxTokens` vào interface và vào `completionRequest` / `completionRequestJson` (mặc định giữ 256, để `ServerConfigTest` không đổi). `OpenAiCompatibleClient.complete` truyền tham số này xuống.
  - `ScheduleInterpret.kt`: `text.length > SCHEDULE_TEXT_MAX`, gọi `provider.complete(…, maxTokens = SCHEDULE_MAX_TOKENS)`.
  - Nối vào cuối `SCHEDULE_PROMPT`: `" Merge blocks with the same title and times on several days into one event listing all those weekdays."`
  - Cập nhật override trong `ChatRouteTest` và `RecordingScheduleProvider`.
- [ ] **Step 4: Chạy** `./gradlew :server:test`. Mong PASS toàn bộ.
- [ ] **Step 5: Commit** `feat(server): accept a whole-week schedule sentence`.

### Task 2: Client — khung 07:00 và giới hạn 1000 ký tự

**Files:**
- Modify: `shared/src/commonMain/kotlin/io/github/tavantuan24/asalife/domain/schedule/ScheduleModels.kt:207`
- Modify: `shared/src/commonMain/kotlin/io/github/tavantuan24/asalife/feature/schedule/ScheduleViewModel.kt:356`
- Modify: `shared/src/commonMain/kotlin/io/github/tavantuan24/asalife/data/remote/ScheduleInterpreter.kt` (`phrase.length > 500`)
- Modify: `shared/src/commonMain/kotlin/io/github/tavantuan24/asalife/feature/schedule/SchedulePhraseSheet.kt:131` (`minLines = 4, maxLines = 8`)
- Modify: `shared/src/commonMain/composeResources/values/strings.xml` (`wp4_window`, `wp4_phrase_example`, `wp4_outside_note`)
- Test: `shared/src/commonTest/kotlin/io/github/tavantuan24/asalife/feature/schedule/Wp4ScheduleViewModelTest.kt`, cùng một test domain mới trong `SchedulePresentationTest.kt`

**Interfaces:**
- Produces: `const val SCHEDULE_PHRASE_MAX = 1000` trong `ScheduleModels.kt`, dùng ở ViewModel và interpreter.

- [ ] **Step 1: Viết test lỗi**
  - `templateWindow_startsAt7`: `assertFalse(fitsTemplateWindow(6 * 60 + 30, 8 * 60))`, `assertTrue(fitsTemplateWindow(7 * 60, 8 * 60))`, `assertEquals("window", templateBlockReason(interval(6 * 60, 7 * 60, mask = 1)))`.
  - `setPhrase_keepsUpTo1000Chars`: `vm.setPhrase("x".repeat(1200))`, rồi `assertEquals(1000, vm.state.value.phrase.length)`.
- [ ] **Step 2: Chạy** `./gradlew :shared:testAndroidHostTest --tests "*Wp4ScheduleViewModelTest*" --tests "*SchedulePresentationTest*"` (hoặc task `commonTest` tương ứng mà `verify.sh` dùng). Mong FAIL.
- [ ] **Step 3: Cài đặt** các hằng số và giới hạn. Chuỗi mới:
  - `wp4_window`: `Lưới hiện Thứ Hai–Thứ Sáu, 07:00–22:00.`
  - `wp4_phrase_example`: `T2–T6 học 8:00–11:30, ăn trưa 11:30–12:30; chiều T3, T5 làm thêm 14:00–18:00; tối T2, T4, T6 tập gym 19:00–20:00.`
  - `wp4_outside_note`: `Lịch ngoài lưới (T7, CN, ngày cụ thể hoặc ngoài 07:00–22:00)`
- [ ] **Step 4: Chạy** lại lệnh ở Step 2, sau đó chạy toàn bộ test của `:shared`. Mong PASS. Test nào đang khẳng định 06:00 hoặc 500 thì sửa theo giá trị mới.
- [ ] **Step 5: Commit** `feat(schedule): 07:00 window and 1000-char phrases`.

### Task 3: Mô hình lưới (hàm thuần)

**Files:**
- Create: `shared/src/commonMain/kotlin/io/github/tavantuan24/asalife/feature/schedule/ScheduleGrid.kt`
- Modify: `shared/src/commonMain/kotlin/io/github/tavantuan24/asalife/feature/schedule/SchedulePresentation.kt` (bộ lọc `outside` trong `scheduleContent`)
- Test: `shared/src/commonTest/kotlin/io/github/tavantuan24/asalife/feature/schedule/ScheduleGridTest.kt`

**Interfaces:**
- Produces:
  ```kotlin
  internal val GRID_DAYS: List<ScheduleWeekday> // MONDAY..FRIDAY
  internal enum class GridBlockStyle { Saved, Faded, Draft, DraftConflict }
  internal data class GridBlock(
      val key: String,          // "<intervalId>_<DAY>" cho khối đã lưu, "draft<index>_<DAY>" cho bản nháp
      val intervalId: String,   // id đã lưu, hoặc "" cho bản nháp
      val draftIndex: Int?,     // vị trí trong preview.events, null cho khối đã lưu
      val day: ScheduleWeekday,
      val startMinute: Int,
      val endMinute: Int,
      val title: String,
      val category: ScheduleCategory,
      val style: GridBlockStyle,
      val ambiguous: Boolean = false,
  )
  internal data class GridLane(val index: Int, val count: Int)
  internal fun gridBlocks(rules: List<ScheduleInterval>): List<GridBlock>                       // style Saved
  internal fun previewGridBlocks(rules: List<ScheduleInterval>, preview: SchedulePreview): List<GridBlock> // rules → Faded, events → Draft/DraftConflict
  internal fun gridLanes(blocks: List<GridBlock>): Map<String, GridLane>                        // key → lane
  internal fun gridSlot(offsetMinutes: Int): Pair<Int, Int>                                       // (start, end) of the tapped hour
  ```

- [ ] **Step 1: Viết test lỗi** trong `ScheduleGridTest`:
  - `gridBlocks_onlyWeekdaysInsideWindow`: một rule có mask T2|T7, 08:00–09:00, sinh đúng một khối, ngày MONDAY, key `"<id>_MONDAY"`. Rule 06:00–08:00 không sinh khối nào. Rule có `localDate` không sinh khối nào.
  - `scheduleContent_listsWeekendAndEarlyRulesOutsideTheGrid`: rule T2|T7 08:00–09:00 **và** rule T2 06:00–08:00 đều có trong `scheduleContent(rules).outsideWindow`. Rule chỉ T2–T6 08:00–09:00 thì không có.
  - `gridLanes_threeOverlapping_getThreeLanes`: T2 có 08:00–10:00, 08:30–09:30, 09:00–11:00, mỗi khối ra `GridLane(i, 3)` với i khác nhau. Khối 11:00–12:00 cùng ngày ra `GridLane(0, 1)`.
  - `gridLanes_touchingEndpoints_doNotOverlap`: 08:00–09:00 và 09:00–10:00 đều ra `GridLane(0, 1)`.
  - `gridLanes_differentDays_areIndependent`.
  - `gridSlot_snapsToHourAndClamps`: `gridSlot(0) == 420 to 480`, `gridSlot(14 * 60 + 40) == 1260 to 1320` (chạm 21:40), `gridSlot(-5) == 420 to 480`, `gridSlot(15 * 60) == 1260 to 1320`.
  - `previewGridBlocks_marksConflictsAndAmbiguity`: event 0 trùng với rule `r1` (có trong `preview.conflicts`) ra style `DraftConflict`. Event 1 không trùng ra `Draft`, giữ `ambiguous`. Rule `r1` ra style `Faded`. Draft key `"draft0_MONDAY"`, `draftIndex == 0`.
- [ ] **Step 2: Chạy** `./gradlew :shared:testAndroidHostTest --tests "*ScheduleGridTest*"`. Mong FAIL.
- [ ] **Step 3: Cài đặt** trong `ScheduleGrid.kt`.
  - `gridBlocks` dùng `templateSegments(day, rules)` cho từng ngày trong `GRID_DAYS`.
  - Event bản nháp vào lưới khi `isFixedWeeklyTemplate(event)` đúng. Trùng khi `conflictingIds(rules, listOf(event))` giao với `preview.conflicts` khác rỗng.
  - `gridLanes`: theo từng ngày, sắp theo `startMinute`. Gom thành cụm khi khối sau bắt đầu trước `max(end)` của cụm. Trong cụm, gán làn đầu tiên có end cuối ≤ start. `count` = số làn của cụm.
  - `gridSlot`: `start = (TEMPLATE_START_MINUTE + offset.coerceIn(0, 14 * 60 + 59)) / 60 * 60`, `end = minOf(start + 60, TEMPLATE_END_MINUTE)`.
  - `scheduleContent.outside` thêm điều kiện: `|| it.weekdaysMask and (SATURDAY.bit or SUNDAY.bit) != 0` (vẫn chỉ áp cho rule không có `localDate`).
- [ ] **Step 4: Chạy** lại lệnh ở Step 2 cùng `*SchedulePresentationTest*`. Mong PASS.
- [ ] **Step 5: Commit** `feat(schedule): week-grid model with lanes and tap slots`.

### Task 4: Composable `ScheduleWeekGrid`

**Files:**
- Create: `shared/src/commonMain/kotlin/io/github/tavantuan24/asalife/feature/schedule/ScheduleWeekGrid.kt`
- Modify: `strings.xml` (thêm `schedule_grid_block_desc`, `schedule_grid_draft`)
- Test: `androidApp/src/test/kotlin/io/github/tavantuan24/asalife/ScheduleWeekGridUiTest.kt` (Robolectric, theo mẫu `Wp4ScheduleUiTest` / `Wp4HostSupport`)

**Interfaces:**
- Consumes: `GridBlock`, `GridLane`, `gridLanes`, `gridSlot`, `GRID_DAYS` từ Task 3.
- Produces:
  ```kotlin
  @Composable internal fun ScheduleWeekGrid(
      blocks: List<GridBlock>,
      today: ScheduleWeekday?,
      onBlock: (GridBlock) -> Unit,
      onEmpty: ((ScheduleWeekday, Int, Int) -> Unit)?,   // day, start, end; null = read-only
      modifier: Modifier = Modifier,
  )
  @Composable internal fun ScheduleWeekHeader(today: ScheduleWeekday?, modifier: Modifier = Modifier)
  ```
  Header tách riêng để màn chính đặt vào `stickyHeader`.

- [ ] **Step 1: Viết test lỗi**
  - `grid_showsFiveDayHeaders_andNoWeekend`: có node `schedule_grid_header_MONDAY` … `_FRIDAY`, không có `_SATURDAY`.
  - `block_hasSpokenDescription_andOpensOnTap`: khối T2 08:00–11:30 "Học" có contentDescription `"Thứ Hai, 08:00 đến 11:30, Học"`. Chạm vào tag `schedule_event_<id>_MONDAY` gọi `onBlock` với đúng block.
  - `draftBlock_descriptionSaysDraft`: contentDescription kết thúc bằng `", bản nháp"`. Tag là `schedule_draft_<index>_<DAY>`.
  - `tapEmptyArea_reportsDayAndHour`: chạm tại `schedule_grid_day_WEDNESDAY` ở toạ độ y = 2.5 × 56dp gọi `onEmpty(WEDNESDAY, 540, 600)`.
  - `shortBlock_touchTargetIsAtLeast48dp`: khối 15 phút có chiều cao chạm ≥ 48dp (`assertHeightIsAtLeast(48.dp)` hoặc `assertTouchHeightIsAtLeast`).
- [ ] **Step 2: Chạy** `./gradlew :androidApp:testDebugUnitTest --tests "*ScheduleWeekGridUiTest*"`. Mong FAIL.
- [ ] **Step 3: Cài đặt**
  - Bố cục: `Row` gồm cột giờ 40dp (nhãn "07:00"…"21:00") và 5 `Box` cột ngày dùng `weight(1f)`, cao `15 * 56.dp`. Có đường kẻ mỗi giờ. Cột `today` tô nền nhấn nhẹ, header của nó đậm.
  - Khối đặt bằng `offset(y = (start - 420) * 56dp / 60)`, cao theo thời lượng, `x` và bề rộng theo `GridLane`. Màu theo `scheduleCategoryColors`. `Faded` dùng alpha 0.4. `Draft` có viền nét đứt (`drawBehind` với `PathEffect.dashPathEffect`). `DraftConflict` viền màu `colorScheme.error`. Khi `ambiguous` thì thêm "?" trước tiêu đề.
  - Văn bản: tiêu đề `maxLines` theo chiều cao, `TextOverflow.Ellipsis`. Dòng giờ chỉ hiện khi thời lượng ≥ 45 phút.
  - Vùng chạm: `Modifier.sizeIn(minHeight = 48.dp)` trên lớp nhận chạm, không làm đổi phần vẽ.
  - Ô trống: `pointerInput` trên cột ngày (`detectTapGestures`), đổi `y` sang phút rồi gọi `gridSlot`. Bỏ qua khi `onEmpty == null`.
  - Chuỗi: `schedule_grid_block_desc` = `%1$s, %2$s đến %3$s, %4$s`. `schedule_grid_draft` = `bản nháp`.
- [ ] **Step 4: Chạy** lại lệnh ở Step 2. Mong PASS.
- [ ] **Step 5: Commit** `feat(schedule): week-grid composable`.

### Task 5: Màn Lịch trình dùng lưới

**Files:**
- Modify: `shared/src/commonMain/kotlin/io/github/tavantuan24/asalife/feature/schedule/ScheduleScreen.kt` (`ScheduleBody`, các tham số và nhánh `when`)
- Modify: `shared/src/commonMain/kotlin/io/github/tavantuan24/asalife/feature/schedule/ScheduleViewModel.kt` (`beginAdd`, bỏ `showAddMethods`/`closeAddMethods`/`openPhraseComposer`/`addMethodsOpen`; `openAi` khi không khả dụng thì chỉ `return`)
- Modify: `shared/src/commonMain/kotlin/io/github/tavantuan24/asalife/feature/schedule/ScheduleLists.kt` (xoá `ScheduleDayList`, `ScheduleWeekList`, `ScheduleIntervalRow`; giữ `LegacyScheduleSection`)
- Modify: `shared/src/commonMain/kotlin/io/github/tavantuan24/asalife/feature/schedule/SchedulePhraseSheet.kt` (xoá `ScheduleAddMethodSheet`)
- Modify: `shared/src/commonMain/kotlin/io/github/tavantuan24/asalife/app/AppNavGraph.kt:891-910`
- Modify: `strings.xml` (`schedule_ai_fill` = `AI điền lịch`; dùng lại `wp4_manual` cho nút thủ công)
- Test: `shared/src/commonTest/.../Wp4ScheduleViewModelTest.kt`, `androidApp/src/test/.../Wp4ScheduleUiTest.kt`

**Interfaces:**
- Consumes: `ScheduleWeekGrid`, `ScheduleWeekHeader` (Task 4), `gridBlocks` (Task 3).
- Produces: `fun beginAdd(day: ScheduleWeekday? = null, startMinute: Int? = null, endMinute: Int? = null)`. Có `day` thì editor nhận `weekdaysMask = day.bit`, `start/end = formatMinute(...)`. Không có thì giữ mặc định hiện tại.
- `ScheduleScreen` bỏ các tham số `onViewChange`, `onDayChange`, `onShowAddMethods`, `onCloseAddMethods`. `onBeginAdd` đổi kiểu thành `(ScheduleWeekday?, Int?, Int?) -> Unit`.

- [ ] **Step 1: Viết test lỗi**
  - VM `beginAdd_fromGridSlot_prefillsDayAndHour`: `beginAdd(WEDNESDAY, 1260, 1320)` cho editor `weekdaysMask == WEDNESDAY.bit`, `start == "21:00"`, `end == "22:00"`.
  - VM `beginAdd_withoutSlot_keepsWeekdayDefault`: mask = 31, `"08:30"`–`"12:00"`.
  - UI `schedule_showsGrid_andTwoActions`: có `schedule_grid`, `schedule_ai_fill`, `schedule_add_manual`. Không có `schedule_view_day`, `schedule_view_week`.
  - UI `aiButton_disabledWhenServerUnavailable`: `interpretationAvailable = false` thì `schedule_ai_fill` `assertIsNotEnabled()` và có dòng `wp4_phrase_unavailable`.
  - UI `weekendRule_appearsBelowGrid`: rule T7 có node `schedule_legacy_<id>`.
- [ ] **Step 2: Chạy** `./gradlew :androidApp:testDebugUnitTest --tests "*Wp4ScheduleUiTest*"` và test `:shared` của ViewModel. Mong FAIL.
- [ ] **Step 3: Cài đặt**
  - `ScheduleBody`: `LazyColumn` gồm các phần theo thứ tự: `wp4_window`, cảnh báo / lỗi / đang tải (giữ nguyên), `stickyHeader { ScheduleWeekHeader(today) }`, `item { ScheduleWeekGrid(gridBlocks(state.rules), today, onBlock = { onBeginEdit(it.intervalId) }, onEmpty = onBeginAdd) }`, `item { LegacyScheduleSection(...) }`, lỗi lưu.
  - `today = state.selectedDay.takeIf { it in GRID_DAYS }`. `selectedDay` vẫn theo ngày hiện tại vì UI không còn gọi `selectDay`.
  - Lần mở đầu (`LaunchedEffect(Unit)`): nếu giờ hiện tại nằm trong 07:00–22:00 thì `scrollToItem(gridIndex, offsetPx)` tới giờ đó.
  - Actions: `AsaPrimaryButton(schedule_ai_fill, onOpenAi, enabled = state.interpretationAvailable, tag "schedule_ai_fill")`, `AsaSecondaryButton(wp4_manual, { onBeginAdd(null, null, null) }, tag "schedule_add_manual")`. Khi không khả dụng thì thêm `Text(wp4_phrase_unavailable)`.
  - `setView`, `selectDay`, `ScheduleView` và tuỳ chọn trong `PlannerPreferences` giữ lại trong ViewModel. Ghi chú bằng một dòng: `// shortcut: Day/Week view left in the VM after the grid replaced it; drop with the stored preference in a settings cleanup.`
  - Trong `ScheduleScreen`, các chỗ đang truyền `onManual = onBeginAdd` (cho `SchedulePhraseSheet`) và `onDecline = onBeginAdd` (cho `SchedulePhraseConsent`) đổi thành `{ onBeginAdd(null, null, null) }`.
- [ ] **Step 4: Chạy** lại các lệnh ở Step 2, rồi `./gradlew :androidApp:testDebugUnitTest --tests "*ScheduleNavigationTest*"`. Test nào dùng tag hoặc hàm đã bỏ thì sửa theo lưới (`grep -rn "schedule_view_\|schedule_add\"\|showAddMethods\|schedule_day_list\|schedule_week_list" androidApp/src/test shared/src/commonTest`).
- [ ] **Step 5: Commit** `feat(schedule): week grid replaces day and week lists`.

### Task 6: Xem trước bản nháp trên lưới

**Files:**
- Modify: `shared/src/commonMain/kotlin/io/github/tavantuan24/asalife/feature/schedule/SchedulePreviewScreen.kt` (thân `Column` từ `:96`)
- Test: `androidApp/src/test/.../Wp4ScheduleUiTest.kt`

**Interfaces:**
- Consumes: `ScheduleWeekHeader`, `ScheduleWeekGrid` (Task 4), `previewGridBlocks` (Task 3).

- [ ] **Step 1: Viết test lỗi**
  - `preview_showsDraftsOnGrid`: preview có 2 event T2–T6 thì có `schedule_draft_0_MONDAY` và `schedule_draft_1_FRIDAY`. Khối đã lưu hiện dạng `Faded`, kiểm qua contentDescription không có "bản nháp".
  - `tapDraftBlock_bringsItsRowIntoView`: chạm `schedule_draft_1_MONDAY` thì `schedule_preview_1` `assertIsDisplayed()`.
  - `saturdayDraft_staysInRowList_andBlocksSave`: event T7 không có khối trên lưới, có `schedule_preview_<i>`, `schedule_confirm_add` bị vô hiệu (giữ hành vi của `templateBlockReason`).
- [ ] **Step 2: Chạy** `./gradlew :androidApp:testDebugUnitTest --tests "*Wp4ScheduleUiTest*"`. Mong FAIL.
- [ ] **Step 3: Cài đặt:** đặt `ScheduleWeekHeader` + `ScheduleWeekGrid(previewGridBlocks(existingRules, preview), today = null, onBlock = …, onEmpty = null)` ngay dưới `note` / lỗi. Các `PreviewRow` và phần trùng giữ nguyên bên dưới. Mỗi `PreviewRow` có một `BringIntoViewRequester`. `onBlock` với `draftIndex != null` thì gọi `bringIntoView()` của dòng đó trong coroutine. Khối `Faded` không làm gì.
- [ ] **Step 4: Chạy** lại lệnh ở Step 2. Mong PASS.
- [ ] **Step 5: Commit** `feat(schedule): preview AI drafts on the week grid`.

### Task 7: Golden, gate và QA

**Files:**
- Modify: `androidApp/src/test/kotlin/io/github/tavantuan24/asalife/ScheduleGoldenTest.kt`, `Wp4ScheduleGoldenTest.kt`, `fixtures/Wp4Fixtures.kt`; ảnh golden đã ghi lại

- [ ] **Step 1:** Fixture có lịch mẫu cả tuần, gồm một cụm chồng giờ, một khối T7 và một khối 06:30. Ghi lại golden cho: màn lưới (sáng/tối), màn xem trước có nháp và trùng, màn câu AI. Dùng lệnh ghi golden mà các test hiện có dùng.
- [ ] **Step 2:** Xem từng ảnh golden mới. Kiểm khối không tràn cột, chữ không đè, khối nháp có viền nét đứt.
- [ ] **Step 3:** `scripts/verify.sh` (theo ghi chú môi trường Windows). Mong toàn bộ PASS.
- [ ] **Step 4:** QA trên emulator `Pixel_7a`, theo quyết định của owner:
  - Mở tab Lịch, thấy lưới và giờ hiện tại được cuộn tới.
  - Chạm ô trống thì trình thêm có giờ điền sẵn.
  - Gửi câu ví dụ bằng AI (nếu có máy chủ), bản nháp hiện trên lưới, rồi lưu.
  - Bật TalkBack, đọc được một khối.
- [ ] **Step 5: Commit** `test(schedule): goldens for the week grid`, rồi theo quy trình của owner (tự gate rồi merge).

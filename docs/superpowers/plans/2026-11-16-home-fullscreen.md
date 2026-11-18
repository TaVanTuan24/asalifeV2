# Home toàn màn hình — kế hoạch triển khai

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Trang Hôm nay chỉ còn Asa và phông phòng phủ kín trang. Có icon Cài đặt ở góc trên phải và icon chat ở góc dưới phải.

**Architecture:** `HomeContent` đổi từ `Column(verticalScroll)` sang `BoxWithConstraints` với các lớp chồng nhau. Logic `CharacterBlock` giữ nguyên, chỉ đổi kích thước. Các khối việc nhỏ, báo thức và lịch bị gỡ. `HomeSummaryViewModel` không còn ai dùng nên xoá cùng test của nó. `QuestsViewModel` thì vẫn giữ, vì tab Việc nhỏ dùng chung.

**Tech Stack:** Kotlin Multiplatform, Compose Multiplatform (Material3), Robolectric và golden test trong `androidApp/src/test`.

**Spec:** `docs/superpowers/specs/2026-11-16-home-fullscreen-design.md`

## Global Constraints

- Giữ testTag `open_settings`, `home_chat`, `home_root`, `home_character_region`, `asa_character`.
- Icon có vùng chạm ≥ 48dp. Có `contentDescription`: "Cài đặt" (`Res.string.wp3_settings`) và nhãn chat (`Res.string.tab_chat`).
- Không đổi hành vi nhân vật: chọn Live2D/sprite, dự phòng khi GL lỗi, `onTapAsa`, chuỗi `chatLaunchToken` → `onChatLaunch`.
- Không commit `gradle/libs.versions.toml` và `gradle/gradle-daemon-jvm.properties`, đây là thay đổi local của owner.
- JDK 21 và SDK theo ghi chú môi trường. Gate là `scripts/verify.sh`.

## Review Focus

1. **Asa có câu thoại trong lúc chat sheet đang mở.** Bong bóng không được đè lên sheet. Bong bóng nằm trong Box của Home, còn sheet là ModalBottomSheet ở lớp trên, nên chỉ cần kiểm tra trên emulator.
2. **Cỡ chữ lớn (fontScale 2.0).** Hai icon vẫn nằm trong màn hình và không đè lên nhau. Thêm test `Wp3TodayUiTest.largeFont_iconsStayOnScreen`.
3. **Live2D đang hiển thị.** Icon phải nằm trên TextureView: kiểm tra trên emulator ở Task 3. Ngoài ra, test vẫn phải bấm được `open_settings` khi slot Live2D bật (`HomeLive2DSlotUiTest`).
4. **Giao diện tối.** Nền mờ của icon vẫn đủ tương phản trên phông phòng. Kiểm tra bằng golden tối và emulator.
5. **Mở chat từ thông báo hoặc Asa nổi.** Sheet vẫn tự mở. `Wp6ChatUiTest` hiện có phải vẫn xanh.

---

### Task 1: Bố cục Home toàn trang

**Files:**
- Modify: `shared/src/commonMain/kotlin/io/github/tavantuan24/asalife/feature/home/HomeScreen.kt`
  - Viết lại `HomeContent`.
  - Xoá `HomeHeader`, `ChatButton`, `TaskBlock`, `UtilityBlock`, `AlarmCard`, `ScheduleCard`, `DialogueLine`.
- Modify: `shared/src/commonMain/kotlin/io/github/tavantuan24/asalife/feature/home/HomeGlyphs.kt`: thêm `GearGlyph`.
- Modify: `shared/src/commonMain/kotlin/io/github/tavantuan24/asalife/feature/home/ChatFab.kt`: đổi testTag nội bộ `"chat_fab"` thành `"home_chat"`. Hiện chưa ai dùng tag cũ.
- Modify: `shared/src/commonMain/kotlin/io/github/tavantuan24/asalife/app/AppNavGraph.kt`
  - Ở lời gọi `HomeScreen`, bỏ các đối số đã gỡ.
  - Xoá `summaryViewModel`, `homeSummaryViewModel()` và khối `DisposableEffect` của summary trong `Wp3Owners`.
- Delete:
  - `feature/home/HomeSummary.kt`, `feature/home/HomeSummaryViewModel.kt`, `feature/home/HomeUtilityCard.kt`.
  - `shared/src/commonTest/.../feature/home/HomeSummaryTest.kt`, `HomeSummaryViewModelTest.kt`.
  - Trước khi xoá, grep để chắc không còn ai dùng `HomeUtilityState` hoặc `HomeSummaryState`.
- Modify: `shared/src/commonMain/kotlin/io/github/tavantuan24/asalife/app/theme/Wp3Layout.kt`: xoá `heroMinHeight`, `heroMaxHeight`, `compactHeroHeight`, `compactUsefulHeight`, `heroFraction`, `compactFontScale` nếu không còn ai dùng.
- Test: `androidApp/src/test/kotlin/io/github/tavantuan24/asalife/Wp3TodayUiTest.kt`

**Interfaces:**
- Produces:
  - `fun GearGlyph(color: Color, modifier: Modifier = Modifier)`: cùng kiểu Canvas với `ChatGlyph`.
  - Chữ ký `HomeScreen` mới bỏ các tham số `onOpenAlarms`, `onOpenSchedule`, `onOpenInventory`, `onOpenCorner`, `profileIncomplete`, `onCompleteProfile`, `questsState`, `onCompleteQuest`, `onRetryQuests`, `summaryState`, `onRetryAlarmSummary`, `onRetryScheduleSummary`, `bottomChrome`. Các tham số còn lại giữ nguyên tên và thứ tự.

- [ ] **Step 1: Viết test mới trong `Wp3TodayUiTest`** (dùng fixture Home sẵn có của file)

```kotlin
@Test fun today_showsOnlyAsaAndTwoIcons() {
    // render Home Content như các test hiện có trong file
    composeRule.onNodeWithTag("home_character_region").assertIsDisplayed()
    composeRule.onNodeWithTag("open_settings").assertIsDisplayed().assertHasClickAction()
    composeRule.onNodeWithTag("home_chat").assertIsDisplayed().assertHasClickAction()
    composeRule.onAllNodesWithTag("home_alarm_summary").assertCountEquals(0)
    composeRule.onAllNodesWithTag("home_schedule_summary").assertCountEquals(0)
    composeRule.onAllNodesWithTag("home_task_result").assertCountEquals(0)
    composeRule.onAllNodesWithTag("home_greeting").assertCountEquals(0)
    // vùng nhân vật cao ≥ 90% root
    val root = composeRule.onNodeWithTag("home_root").getBoundsInRoot()
    val region = composeRule.onNodeWithTag("home_character_region").getBoundsInRoot()
    assertTrue(region.height >= root.height * 0.9f)
}

@Test fun largeFont_iconsStayOnScreen() {
    // fontScale = 2f (dùng helper font scale sẵn có trong file nếu có)
    val root = composeRule.onNodeWithTag("home_root").getBoundsInRoot()
    listOf("open_settings", "home_chat").forEach { tag ->
        val b = composeRule.onNodeWithTag(tag).getBoundsInRoot()
        assertTrue(b.left >= root.left && b.right <= root.right && b.top >= root.top && b.bottom <= root.bottom)
    }
}
```

- [ ] **Step 2: Chạy và xác nhận test fail**

Run: `./gradlew :androidApp:testDebugUnitTest --tests "*Wp3TodayUiTest.today_showsOnlyAsaAndTwoIcons"`
Expected: FAIL, vì `home_chat` chưa có click action dạng icon hoặc khối việc nhỏ vẫn còn.

- [ ] **Step 3: Cài đặt bố cục**

`HomeContent` dựng `BoxWithConstraints(modifier.fillMaxSize().background(...).testTag("home_root"))`, bên trong theo thứ tự:
1. `CharacterBlock(..., hero = maxHeight, ...)` với `Modifier.fillMaxSize()`. Đổi `.height(hero)` trong `CharacterBlock` thành `.fillMaxSize()`. Vẫn truyền `stageHeight = hero` cho sprite.
2. `character?.bubbleLine?.let { DialogueBubble(it, Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 72.dp, start = AsaSpacing.md, end = AsaSpacing.md)) }`.
3. Nút Cài đặt:
   - `Box(Modifier.align(TopEnd).statusBarsPadding().padding(AsaSpacing.md).size(48.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surface.copy(alpha = 0.72f)).testTag("open_settings").semantics { contentDescription = settingsLabel }.clickable(role = Role.Button, onClick = onOpenSettings), contentAlignment = Center)`.
   - Bên trong là `{ GearGlyph(MaterialTheme.colorScheme.onSurface, Modifier.size(24.dp)) }`.
4. `ChatFab(onClick = { chatOpen = true }, Modifier.align(BottomEnd).padding(AsaSpacing.md))`.

Phần ChatSheet và `LaunchedEffect(chatLaunchToken)` giữ nguyên. Lời gọi từ `HomeScreen` sang `HomeContent` cũng bỏ các tham số tương ứng.

Về tràn sau thanh trạng thái: trong `AppNavGraph`, `Box(Modifier.padding(innerPadding)...)` bọc Home hiện chỉ có padding dưới (bottomBar), vì Scaffold không thêm top inset khi không có topBar. Kiểm tra lại trên emulator. Nếu phông vẫn bị chừa khoảng trên thì đổi chỗ đó thành `padding(bottom = innerPadding.calculateBottomPadding())`.

- [ ] **Step 4: Chạy test, xác nhận pass**

Run: `./gradlew :androidApp:testDebugUnitTest --tests "*Wp3TodayUiTest*"`
Expected: 2 test mới PASS. Các test cũ trong file kiểm tra khối đã bỏ sẽ được xử lý ở Task 2.

- [ ] **Step 5: Commit**

```bash
git add -A shared/src androidApp/src/test/kotlin/io/github/tavantuan24/asalife/Wp3TodayUiTest.kt
git commit -m "feat(home): full-screen Asa with corner settings and chat icons"
```

### Task 2: Cập nhật test và golden

**Files:** các test trong `androidApp/src/test/kotlin/io/github/tavantuan24/asalife/` đang dùng tag Home cũ. Theo grep có:
- `home_greeting`: 91 chỗ, khoảng 25 file.
- `home_alarm_summary`, `home_schedule_summary`, `home_task_result`, `home_all_done`.
- Các test hoàn thành việc nhỏ ngay trên Home.

Ngoài ra là `scripts/required-tests.txt` và `scripts/verify.sh` (floor).

**Interfaces:**
- Consumes: tag từ Task 1.

- [ ] **Step 1: Thay tag nhận diện Home.** Đổi `"home_greeting"` thành `"open_settings"` trong mọi file test. Tag này dùng làm dấu hiệu "Home đã hiện nội dung", và `open_settings` chỉ có ở trạng thái Content.

Run: `grep -rl '"home_greeting"' androidApp/src/test | xargs sed -i 's/"home_greeting"/"open_settings"/g'`
Expected: `grep -rn home_greeting androidApp/src/test` không còn kết quả.

- [ ] **Step 2: Sửa các test dùng khối đã bỏ.** Với mỗi test fail vì `home_alarm_summary`, `home_schedule_summary`, `home_task_result`, `home_all_done`, hoặc vì nút "Mình làm xong rồi" trên Home:
  - Nếu test kiểm tra hành vi vẫn còn ở tab khác (hoàn thành việc nhỏ, mở báo thức hoặc lịch), chuyển bước bấm sang tab tương ứng: `Việc nhỏ` hoặc `Lịch`, qua các tag tab sẵn có của `AsaBottomBar`.
  - Nếu test chỉ kiểm tra chính khối Home đã bỏ, xoá test đó và gỡ tên của nó khỏi `scripts/required-tests.txt`.

Run: `./gradlew :androidApp:testDebugUnitTest`
Expected: chỉ còn fail ở các golden.

- [ ] **Step 3: Ghi lại golden của Home** (`Wp3GoldenTest`, `Sprint5GoldenTest`, `Sprint6GoldenTest`, `AsaRenderTest` và các golden Home khác đang fail), theo lệnh record đang dùng trong `scripts/verify.sh` hoặc README. Mở từng ảnh mới để xác nhận bố cục đúng spec.

- [ ] **Step 4: Chạy `scripts/verify.sh`.** Nếu số test giảm vì đã xoá test, hạ floor ở `verify.sh` (hiện là `shared < 478`, app floor tương ứng) xuống đúng số mới, và ghi lý do trong commit.

Expected: verify PASS ở cả 3 timezone.

- [ ] **Step 5: Commit**

```bash
git add -A androidApp/src/test scripts
git commit -m "test(home): follow the full-screen Home layout"
```

### Task 3: Kiểm tra trên emulator và mở PR

- [ ] **Step 1:** Build `androidApp-x86_64-debug.apk` và cài với `-r` lên Pixel_7a. Chụp Home ở giao diện sáng và tối, ở cả chế độ Live2D và sprite (tắt Live2D trong Cài đặt).
  - Kiểm tra phông phủ kín.
  - Kiểm tra hai icon nằm trên Live2D.
  - Bấm Cài đặt, bấm chat, chạm Asa để thấy bong bóng thoại.
  - Đối chiếu Review Focus mục 1, 3 và 4.
- [ ] **Step 2:** Push nhánh `feat/home-fullscreen` rồi mở PR. Thân PR có ảnh trước/sau (đặt ở `build/ui-screens`) và kết quả verify.

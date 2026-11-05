# Sprint 6.5 — Hardening (S5 + S6 carry-over)

Ngày lập: 2026-11-05. Kế hoạch ngắn, không phải sprint tính năng. Base `v2/main` = `82d4d22` (Merge PR #8, Cubism shader recreate). **Người lập chỉ đọc code; chưa build, test hay chạy thiết bị.**

## 1. Phạm vi

**In:** H6-01..H6-08 dưới đây (bubble clamp, padding NavHost, large-font nếu rẻ, vòng đời Live2D, fail-safe stage, test Robolectric, FailureGate atomic, P1 GL).
**Out:** đổi sang Asa `.moc3`, Chat/Voice, onboarding/demo pack, đổi `abiFilters`, license Hiyori, tính năng mới hay redesign.

## 2. Quyết định đã chốt (2026-11-05)

> Người dùng chọn hardening trong lúc chờ Codex rig Asa `.moc3`. Chuyển qua coordinator; người dùng có thể xem lại.

| # | Quyết định |
|---|---|
| D1 | Sprint chỉ hardening theo 8 mục của Tester/Reviewer (PR #4 và PR #5–#8). Không Chat/Voice, không demo pack. |
| D2 | P0 = H6-01, H6-02, H6-04, H6-05, H6-06, H6-07. P1 (chỉ khi rẻ) = H6-03, H6-08. |
| D3 | Không đổi logic kinh tế, alarm, consent overlay; không đổi golden ngoài các golden liên quan trực tiếp. |
| D4 | Gate ưu tiên host/CI; device smoke chỉ chạy nếu có thiết bị/emulator, không có thì ghi “chưa verify”. |

## 3. Ghi chú đối chiếu code (mismatch)

- **H6-01:** `OverlayWindowHost.finishDrag()`/`moveBy()` (~dòng 140–166) **đã** gọi `BubblePosition.clamp(..., bubblePx(), screen)` theo kích thước bubble (có comment). Lỗi Tester mô tả nằm ở chỗ khác: khi `ui.panelOpen` hoặc greeting mở, window `WRAP_CONTENT` rộng hơn bubble nên panel tràn mép phải. Ticket sửa phần **hiển thị/kẹp khi mở rộng**, giữ nguyên việc lưu theo kích thước bubble.
- Chưa có test `OverlayWindowHost`. Chỉ có `shared/src/commonTest/.../domain/overlay/BubblePositionTest.kt`.
- **H6-04:** `RELEASE_WAIT_SECONDS = 1L`. `onSurfaceTextureDestroyed` gọi `dropWindowAndWait()` rồi **luôn `return true`**, kể cả khi `latch.await` hết hạn. `onRelease` của `Live2DStage` và `onDetachedFromWindow` đều gọi `shutdownAndWait()`, nên main thread có thể chặn tới ~2s (drop 1s + shutdown 1s).
- **H6-07:** `Live2DFailureGate.report()` dùng `@Volatile failed` kiểu check-then-set (không atomic).
- **H6-03:** `QuestsScreen.kt` đã có `maxLines = 2`/ellipsis (~dòng 177) và label 1 dòng (~dòng 213). Tab label trong `AppNavGraph.TabItem` chưa có ellipsis.

## 4. Ticket

| ID | P | Ticket | Phụ thuộc |
|---|---|---|---|
| H6-01 | P0 | Bubble không tràn màn khi panel/greeting mở | — |
| H6-02 | P0 | Giảm nhảy padding NavHost Home ↔ tab khác | — |
| H6-03 | P1 | Large-font: ellipsis tab label + tiêu đề thẻ quest | H6-02 |
| H6-04 | P0 | `Live2DTextureView` drop/shutdown an toàn khi timeout, không chặn main | — |
| H6-05 | P0 | `Live2DStage` factory try/catch → sprite | — |
| H6-06 | P0 | Robolectric dựng `Live2DTextureView` thật | H6-04, H6-05 |
| H6-07 | P0 | `Live2DFailureGate.report` atomic | — |
| H6-08 | P1 | Phát hiện frame đầu rỗng, chống shutdown kép gây ANR | H6-04 |

### H6-01 — Bubble clamp khi mở rộng
- File: `androidApp/.../overlay/OverlayWindowHost.kt`, `shared/.../domain/overlay/BubblePosition.kt`.
- Thêm hàm thuần `BubblePosition.clampExpanded(x, y, bubblePx, contentWidthPx, contentHeightPx, screen)`: khi panel/greeting mở, kẹp theo kích thước window thực tế, hoặc lật panel sang bên trái nếu bubble ở nửa phải. Khi đóng, quay lại vị trí lưu (`freePosition`, tính theo `bubblePx`).
- **Chấp nhận:**
  - Bubble sát mép phải mở panel/greeting thì toàn bộ window nằm trong `bounds` (insets kể cả).
  - Đóng panel thì bubble về đúng vị trí cũ.
  - Giá trị lưu không đổi do việc mở/đóng panel.
- **Test:** `BubblePositionTest` mở rộng (mép phải/trái, size L, màn 360dp, cutout); mới `androidApp/src/test/.../overlay/OverlayWindowHostTest.kt` (Robolectric, WindowManager shadow: kéo sát phải → mở panel → `LayoutParams.x + width ≤ screen - inset`; `onPlaced` không bị gọi khi mở/đóng panel).

### H6-02 — Padding NavHost
- File: `shared/.../app/AppNavGraph.kt` (~dòng 102–113, nhánh `homeIsShowing`).
- Hướng sửa: luôn `fillMaxSize()` cho NavHost và áp `innerPadding` **bên trong từng destination** không phải Home (wrapper `TabContent(padding)`), hoặc animate padding. Không còn đổi modifier của NavHost theo route.
- **Chấp nhận:** chuyển Home ↔ Quests/Shop/House không còn cú nhảy layout trong frame chuyển (golden khung giữa transition hoặc kiểm tra bounds root ổn định); Home vẫn edge-to-edge dưới tab bar (D12 Sprint 5); màn detail không bị inset kép.
- **Test:** UI test đo `boundsInRoot` của content trước/sau khi chuyển tab; golden `s5_home_*`, `s5_quests_cards_*`, `s5_shop_grid_*` phải verify **không đổi** (nếu đổi thì ghi lý do).

### H6-03 (P1) — Large-font
- File: `AppNavGraph.kt` (`TabItem` label `maxLines = 1`, `TextOverflow.Ellipsis`), `feature/quest/QuestsScreen.kt` (tiêu đề thẻ).
- **Chấp nhận:** ở fontScale 2.0 không có chữ bị cắt ngang hay đè; không redesign.
- **Test:** cập nhật `s5_home_large_font.png`, `s5_quests_cards_large.png` (chỉ 2 golden này; ghi diff).

### H6-04 — Vòng đời TextureView
- File: `androidApp/.../live2d/Live2DTextureView.kt` (`onSurfaceTextureDestroyed`, `RenderThread.dropWindowAndWait`, `shutdownAndWait`, `stopped`, `dropSurface`, `shutdownWaitConsumed`).
- Quy tắc:
  1. `dropWindowAndWait()` trả `Boolean` (đã thả hay chưa). Nếu timeout thì `onSurfaceTextureDestroyed` **trả `false`** (giữ SurfaceTexture), và GL thread gọi `surface.release()` sau khi đã `destroyWindow()` xong.
  2. Main thread chờ tổng ≤ ~500ms (thông số `RELEASE_WAIT_MS`); không chặn hai lần liên tiếp.
  3. Sau drop/shutdown, `dropSurface`, `dropLatch`, `quit` được reset đúng; `stopped` chỉ true khi thread đã thoát.
  4. `onDetachedFromWindow` + `onRelease` gọi shutdown 2 lần thì lần thứ 2 không chờ.
- **Chấp nhận:** không còn đường trả `true` khi GL còn dùng SurfaceTexture; tổng thời gian chặn main ≤ 500ms trong mọi kịch bản test; không leak thread (thread kết thúc sau shutdown).
- **Test:** tách logic chờ/cờ thành lớp thuần `Live2DReleaseCoordinator` (test JVM: drop thành công, drop timeout → false + release trễ, shutdown kép, drop sau stopped); Robolectric H6-06.

### H6-05 — Stage factory an toàn
- File: `androidApp/.../live2d/Live2DStage.kt` (`AndroidView(factory = …)`).
- Bọc tạo `Live2DTextureView`/`AsaLive2DRenderer`/`bind` trong `try/catch(Throwable)` (trừ `CancellationException`). Lỗi → trả `View` rỗng + `reportFailure` qua `mainThread.post` → Home về sprite (`Live2DFailureGate`). Gỡ observer đã thêm khi lỗi.
- **Chấp nhận:** renderer/constructor ném lỗi thì không crash, Home hiện sprite, bật lại Live2D sau đó vẫn thử lại được.
- **Test:** `HomeLive2DSlotUiTest` thêm ca factory ném lỗi → sprite + `asa_character` còn.

### H6-06 — Robolectric dựng view thật
- File mới: `androidApp/src/test/.../live2d/Live2DTextureViewTest.kt`.
- Dựng `Live2DTextureView(context)` thật (không mock) dưới Robolectric SDK 36, gọi `bind` với renderer giả, `onPause/onResume`, `shutdownAndWait`, detach. Khẳng định **không** ném `UnsupportedOperationException` (hồi quy lỗi background/TextureView), thread kết thúc. GL/EGL không chạy thật: nếu EGL không có trong Robolectric, renderer giả báo lỗi và gate xử lý.
- **Chấp nhận:** test chạy trong CI, không cần Core/GPU.

### H6-07 — FailureGate atomic
- File: `androidApp/.../live2d/Live2DFailureGate.kt`.
- `AtomicBoolean failed`, `report` dùng `if (shuttingDown) return; if (!failed.compareAndSet(false, true)) return; if (shuttingDown) { /* giữ failed=true, không callback */ return }; onFailed(error)`. Ghi rõ ngữ nghĩa trong KDoc.
- **Chấp nhận:** N luồng gọi `report` đồng thời chỉ có ≤ 1 callback; shutdown xen giữa thì 0 callback.
- **Test:** `Live2DFailureGateTest` mở rộng (100 thread × report, shutdown race).

### H6-08 (P1) — Frame đầu rỗng / ANR shutdown kép
- Nếu rẻ: sau N frame (ví dụ 30) mà model chưa vẽ drawable nào (renderer báo `drawnCount == 0`) thì `report` → sprite. Chống gọi `shutdownAndWait` kép (đã nằm trong H6-04) để không chờ ~6s.
- **Chấp nhận:** model rỗng hoặc lỗi texture → sprite trong ≤ 2s; không có ANR khi rời Home liên tục.
- **Test:** lớp thuần đếm frame (JVM). Phần GL thật chỉ kiểm trên thiết bị.

## 5. File map

`androidApp/src/main/kotlin/io/github/tavantuan24/asalife/overlay/OverlayWindowHost.kt` · `shared/src/commonMain/kotlin/io/github/tavantuan24/asalife/domain/overlay/BubblePosition.kt` · `shared/src/commonMain/kotlin/io/github/tavantuan24/asalife/app/AppNavGraph.kt` · `shared/src/commonMain/kotlin/io/github/tavantuan24/asalife/feature/quest/QuestsScreen.kt` · `androidApp/src/main/kotlin/io/github/tavantuan24/asalife/live2d/{Live2DTextureView.kt, Live2DStage.kt, Live2DFailureGate.kt}` (+ mới `Live2DReleaseCoordinator.kt`) · Test: `shared/src/commonTest/.../domain/overlay/BubblePositionTest.kt`, mới `androidApp/src/test/.../overlay/OverlayWindowHostTest.kt`, mới `androidApp/src/test/.../live2d/Live2DTextureViewTest.kt`, `.../live2d/Live2DFailureGateTest.kt`, `HomeLive2DSlotUiTest.kt`, golden `s5_home_large_font.png`, `s5_quests_cards_large.png` (chỉ khi làm H6-03) · `scripts/required-tests.txt`.

## 6. Rủi ro

| Rủi ro | Giảm thiểu |
|---|---|
| Trả `false` ở `onSurfaceTextureDestroyed` mà quên release → leak | GL thread release sau `destroyWindow`; test coordinator. |
| Giảm thời gian chờ → GL còn chạy khi view bị gỡ | Không trả `true` khi chưa xác nhận; giữ texture tới khi thread xong. |
| Sửa padding làm vỡ golden S5 | Verify golden không đổi; nếu đổi thì giải thích. |
| Robolectric không có EGL | Renderer giả; test chỉ kiểm vòng đời View/thread. |
| Lật panel bubble gây nhầm hướng | Hàm thuần có test; checklist thiết bị. |

## 7. Kiểm thử

- **Host/CI (3 timezone):** mọi test ở mục 5 + toàn bộ test cũ (kinh tế, alarm, overlay, Live2D slot); golden verify.
- **Thiết bị (nếu có):** kéo bubble sát mép phải → mở panel/greeting; xoay màn. Home ↔ Shop ×20 khi Live2D bật, nhìn tay xem có giật/ANR không. Bật/tắt Live2D trong Settings ×10. Về nền rồi quay lại. fontScale 2.0 nhìn tab và Quests.

## 8. Gate 6.5

1. Host/CI: test mới + cũ pass ở 3 timezone; lint pass; golden verify pass (chỉ 2 golden large-font được đổi nếu làm H6-03).
2. H6-04: không còn đường trả `true` khi timeout; main thread chặn ≤ 500ms (test coordinator).
3. H6-05/H6-06/H6-07 có test xanh trong CI.
4. Gate 1–6 không hồi quy.
5. Device smoke (nếu có): mục 7. Không có thiết bị thì Gate 6.5 = **“đạt phần host, chờ thiết bị”**.

## 9. Hướng dẫn cho cloud coding agent

- Nhánh mới từ `82d4d22`. Đọc tài liệu này, `SPRINT_6_LIVE2D_PLAN.md`, `SPRINT_5_UI_HOME_SHOP_PLAN.md`, `SPRINT_4_PLAN.md`.
- Thứ tự: H6-07 → H6-04 → H6-05 → H6-06 → H6-01 → H6-02 → (P1) H6-03 → H6-08.
- Không đổi kinh tế, alarm, consent overlay, `abiFilters`, model hay license. Không Accessibility Service. Không API key thật. Không tự tải SDK/Core.
- Commit nhỏ theo ticket (`fix(H6-04): ...`), không force-push.
- Không tuyên bố build/test/thiết bị khi thiếu SDK/emulator. Báo cáo cuối có bảng lệnh + kết quả thật và mục “Chưa verify được”.

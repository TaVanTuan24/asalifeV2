# Sprint 5 — UI Home immersive, Nhiệm vụ dạng thẻ, Cửa hàng lưới, Floating Asa kéo tự do

Ngày lập kế hoạch: 2026-11-05. Tài liệu bàn giao cho cloud coding agent. **Đây là kế hoạch. Người lập chỉ đọc code ở `v2/main` = `7d00ed5` (Merge PR #3, Sprint 4) và xem 4 mockup. Chưa chạy Gradle, build, test, Roborazzi hay thiết bị nào.**

## 1. Điểm xuất phát

- `main` = `7d00ed5`. Room `AsaLifeDatabase` **version 6** (`Migration5To6` thêm cột overlay vào `app_settings`).
- Điều hướng: `app/Routes.kt` (`Home, Quests, Shop, Inventory, Chat, Alarms, Settings, OverlayConsent`). `app/AppNavGraph.kt` có `NavigationBar` với 4 `TabItem`: Home/Quests/Shop/**Chat**, `TabGlyphKind { Home, Quests, Shop, Chat }` dùng `icon_tab_*_256`, cùng hàm `isTopLevel()` (~dòng 361). Route từ bubble đi qua `container.overlayRoutes` / `BubbleRoutes.HOME/QUESTS/ALARMS`.
- Home: `feature/home/HomeScreen.kt` → `HomeContent` có lời chào `Res.string.home_greeting`, số dư `coin_balance` (testTag `coin_balance`), `AsaCharacterStage` (testTag `asa_character`) và 3 `HomeAction` có chữ (testTag `open_inventory`, `open_alarms`, `open_settings`). Ngoài ra còn `HomeViewModel`, `HomeUiState`, `DialogueBubble`, `LocalAsaDialogue`.
- Quests: `feature/quest/QuestsScreen.kt` (`QuestContent`, `QuestRow`, testTag `quest_<id>`, `complete_<id>`, `coin_balance`). `QuestsViewModel`, `QuestsUiState`. Seed `data/local/QuestSeeds.kt`: `wake` “Thức dậy” 30, `start_day` “Bắt đầu ngày làm việc hoặc học tập” 20, `personal_goal` “Hoàn thành mục tiêu cá nhân” 50, mỗi cái tối đa 1 lần/ngày.
- Shop: `feature/shop/ShopScreen.kt` (`CoinLine`, `ShopContent`, `SaleRow` dạng list, `InventoryRow`, `CategoryRow`/`CategoryButton`, testTag `item_<id>`, `art_<id>`, `buy_<id>`, `equip_<id>`, `category_<NAME>`, `open_inventory`). `ShopCategory { ALL, WEARABLES, FOOD, DECORATION }`. `ShopSeeds`: 12 món (giá khớp mockup: beret 80, đồ ngủ 150, cơm hộp 30, bánh dâu 60, đèn bàn 150, bình hoa 100).
- Kho: `feature/inventory/InventoryScreen.kt`/`InventoryViewModel.kt`. Chat: `feature/chat/ChatScreen.kt` (`PlaceholderScreen`).
- Floating Asa: `domain/overlay/BubblePosition.kt` (`BubbleEdge`, `BubbleAnchor(edge, yFraction)`, `clamp`, `snapToEdge`, `restore`); `androidApp/.../overlay/OverlayWindowHost.kt` (~dòng 141 gọi `snapToEdge` khi thả tay); dữ liệu `OverlayPreferenceRow(floatingAsaEnabled, bubbleSize, bubbleEdge, bubbleYFraction)`, `RoomOverlayPreferencesRepository`, `FloatingAsaViewModel`.
- Asset drawable hiện có: `room_bedroom_empty`, `icon_tab_{home,quests,shop,chat}_256`, `icon_alarm_256`, `icon_settings_256`, `icon_asa_coin_256`, `item_*_256`, `icon_beret/glasses_256`, FX. Outfit trong shop dùng frame chibi `chibi_pajama/office_idle` (`art/ShopItemArtwork.kt`).
- Golden hiện có: `home_*`, `quests_*`, `shop_*`, `s2_*`, `s3_*`, `s4_*` trong `androidApp/src/test/screenshots/`.

## 2. Mục tiêu

Làm lại giao diện theo 4 mockup đã chốt trong `/workspace/AsaLife/qa/ui_mockups_s5/` (`home_a_collapsed.jpg`, `home_b_menu_chat.jpg`, `quests_cards.jpg`, `shop_grid_v3.jpg`). Home thành phòng gần toàn màn hình, có menu ⋯ và nút Chat nổi. Thanh tab thay Chat bằng Nhà. Nhiệm vụ dạng thẻ có vòng tiến độ. Cửa hàng dạng lưới 2 cột. Bubble Floating Asa kéo thả tự do. Logic kinh tế (quest, ví, mua, trang bị) giữ nguyên.

## 3. Phạm vi

**In:** S5-01..S5-10 bên dưới. Golden Roborazzi mới. Cập nhật test điều hướng.
**Out (D6, D8–D10):** **Chat + Voice (backlog Sprint 5) → Sprint 6 (D8)**; Live2D/3D thật (glb/vrm), chat AI thật hoặc gọi mạng; timer tập trung/quest có tiến độ thật (D9); asset hoàn thiện cho outfit/icon/minh họa quest (D10, backlog); thiết kế lại sâu Báo thức/Cài đặt, nội dung thật cho tab Nhà, linh vật cú ở Quests (D3). FU-1..4 và FU-6 của Sprint 4 tiếp tục hoãn, trừ khi ảnh hưởng layout (xem S5-09).

## 4. Quyết định đã chốt (2026-11-05)

> Người dùng chốt (D1–D7 ban đầu, D8–D11 trả lời Q1–Q4), chuyển qua coordinator. Người dùng có thể xem lại.

| # | Quyết định |
|---|---|
| D1 | **Home immersive:** phòng gần toàn màn hình. Bỏ “Xin chào” và số dư khỏi Home. Nhân vật dùng placeholder trông như 3D (chưa phải glb/vrm/Live2D thật). Góc phải trên có nút ⋯ mở ra 3 icon tròn không chữ: Kho / Báo thức / Cài đặt. Góc phải dưới có FAB Chat mở bottom sheet stub “Sắp ra mắt”. |
| D2 | **Bottom nav:** bỏ tab Chat, thêm tab **Nhà** (icon ngôi nhà) dẫn tới màn “đang phát triển”. Thứ tự: Home / Nhiệm vụ / Cửa hàng / Nhà. Chat chỉ mở qua FAB trên Home. |
| D3 | **Quests:** dạng thẻ có vòng tiến độ như `quests_cards.jpg`, **không** có linh vật cú. |
| D4 | **Shop v3:** lưới 2 cột ảnh lớn; tab danh mục có gạch chân; badge giá đè lên ảnh; nút + tròn; tên món 1 dòng. Số dư **chỉ** hiện ở Shop và Kho. |
| D5 | **Floating Asa:** bỏ snap cạnh, kéo thả tự do trong vùng an toàn. Giữ việc lưu kích thước và vị trí của S4-05. |
| D6 | Out of scope như mục 3. |
| D7 | Bàn giao: kế hoạch nằm trong `docs/plans/`; ticket có P0/P1; dùng verify/Roborazzi; có checklist thiết bị ngắn. |
| D8 (Q1) | **Chat + Voice dời sang Sprint 6.** Các task Chat/Voice S5-01..S5-05 của backlog (Gate 5 chat/TTS) bị hoãn; ID `S5-xx` trong tài liệu này là ticket UI. |
| D9 (Q2) | Giữ quest `start_day` là **nhị phân** (xong/chưa xong). “Tập trung 25 phút” và vòng 40% trong mockup chỉ là minh họa. Vòng tiến độ chỉ hiện 0% hoặc ✓; không timer tập trung, không đổi domain. |
| D10 (Q3) | Chấp nhận icon Material/vector và placeholder tạm cho asset còn thiếu (ảnh outfit trong shop, icon Kho/Nhà/⋯/chat, minh họa quest). Asset đẹp làm sau (backlog). |
| D11 (Q4) | **Bỏ “Đồ đã có / Trang bị” khỏi Shop**; trang bị chỉ làm ở Kho (`InventoryScreen`). |

## 5. Mismatch mockup ↔ PRD ↔ code (đã đối chiếu, không tự bịa)

| # | Mismatch | Cách xử lý trong plan |
|---|---|---|
| M1 | Backlog/PRD: **Sprint 5 = Chat + Voice** (S5-01..S5-05, Gate 5 chat/TTS). Sprint này lại là UI. | Đã chốt D8: Chat/TTS dời sang Sprint 6. ID `S5-xx` ở đây là ticket UI; Gate 5 ở đây là gate UI. |
| M2 | Mockup Quests, quest 2 là “Tập trung 25 phút” (+20 xu, vòng 40%). Seed là `start_day` “Bắt đầu ngày làm việc hoặc học tập”, hoàn thành dạng có/không, không có tiến độ phần trăm. | Giữ seed và tên hiện tại. Vòng tiến độ của quest nhị phân chỉ có 0% hoặc 100% (✓). Không thêm quest hẹn giờ (đã chốt D9). |
| M3 | Header mockup ghi “30/160 xu”, nhưng 30+20+50 = 100. | Hiển thị `xu đã nhận hôm nay / tổng xu tối đa hôm nay` tính từ dữ liệu thật (hiện là /100). Không hardcode 160. |
| M4 | Mockup Shop gắn badge “Đang mặc” trên **mọi** món, kể cả đồ ăn và trang trí. | Badge chỉ hiện khi món thật sự đang được trang bị: wearables thì “Đang mặc”, decor thì “Đang đặt”; đồ ăn không có badge, có thể hiện “×N” nếu đang sở hữu. |
| M5 | Tab mockup: Tất cả / Trang phục / Đồ ăn / Trang trí + chip “Kho đồ”. Code: `ShopCategory.WEARABLES` gồm cả outfit lẫn phụ kiện. | Tab “Trang phục” = `WEARABLES` (gồm beret, kính). Chip “Kho đồ” giữ testTag `open_inventory`. |
| M6 | Không có ảnh sản phẩm cho outfit (mockup vẽ bộ pajama). | Giữ cách hiện tại: frame chibi `chibi_pajama/office_idle` frame 0, crop vừa ô. Asset thật để backlog (D10). |
| M7 | Thiếu asset: icon túi Kho, icon tab Nhà, nút ⋯, icon FAB chat, minh họa quest (mặt trời/cà chua/bia). | Dùng Material Icons (`Icons.Rounded.*`) hoặc vector tự vẽ trong `composeResources/drawable/*.xml`. Thẻ quest dùng icon có sẵn (`icon_alarm_256` cho `wake`) hoặc vector placeholder. Không tạo ảnh AI trong sprint (D10). |
| M8 | Hai mockup Home vẽ icon tab Nhà khác nhau (ngôi nhà vs người), mockup Home A dùng khung kính mờ bo tròn, Home B nền phẳng. | Theo D2 dùng **ngôi nhà**. Khung kính mờ (glass) chỉ làm nếu rẻ (P1) và không blur thật trên API < 31: dùng nền bán trong suốt. |
| M9 | “Placeholder 3D”: chưa có asset 3D. Nhân vật hiện là sprite chibi 2D. | Placeholder = sprite hiện có + bóng đổ elip dưới chân + chút parallax nhẹ (P1). Bỏ dòng chữ “placeholder 3D” trong mockup (đó là chú thích, không phải UI). |
| M10 | Floating Asa đang lưu `bubbleEdge` + `bubbleYFraction`, không có x tự do. | Migration v6→v7 thêm `bubbleXFraction` (xem S5-08). |
| M11 | `NavigationTest` đang mở `tab_chat` và kiểm chuỗi chat placeholder. | Sửa test: tab Nhà + FAB chat. |

## 6. Kiến trúc và ghi chú thiết kế

- Không đổi domain/kinh tế. Chỉ đổi presentation, nav và một cột Room cho bubble.
- **Home:** `HomeScreen` chuyển sang `Box(fillMaxSize)`. Lớp dưới là `room_bedroom_empty` (941×1672, `ContentScale.Crop`, neo đáy) cùng decor theo `decoration_slots` (giữ hàm map tọa độ hiện có). Lớp giữa là `AsaCharacterStage` cùng `DialogueBubble`. Lớp trên có `HomeOverflowMenu` (⋯, góc phải trên, `statusBarsPadding`) và `ChatFab` (góc phải dưới, phía trên bottom nav). Bottom nav nằm đè lên phòng, nền bán trong suốt; Home dùng edge-to-edge.
- `HomeOverflowMenu`: trạng thái `expanded` dùng `rememberSaveable`. Mở ra 3 `IconButton` tròn ≥ 48dp xếp dọc, có `contentDescription` tiếng Việt (“Kho đồ”, “Báo thức”, “Cài đặt”) dù không hiện chữ. Giữ testTag `open_inventory`, `open_alarms`, `open_settings` để test cũ dùng tiếp. Nút ⋯ có testTag `home_menu`. Chạm ra ngoài hoặc bấm back thì menu đóng.
- `ChatComingSoonSheet`: `ModalBottomSheet` có tiêu đề “Trò chuyện”, 2 bong bóng xám skeleton, ô nhập disabled ghi “Sắp ra mắt” và nút ✕. Không gọi mạng, không gọi `CompanionChatGateway`.
- **Nav:** route mới `@Serializable data object House` + `feature/house/HouseScreen.kt` (dùng `PlaceholderScreen`, nội dung “Nhà của Asa đang được xây…”). Route `Chat` **giữ** trong `Routes.kt` để tương thích; màn `ChatScreen` cũ không còn tab nào trỏ tới. Nếu không còn chỗ nào dùng thì xóa `composable<Chat>` (S5-02 quyết định trong PR, ghi lại).
- **Số dư:** bỏ khỏi `HomeContent` và `QuestContent` (Quests chỉ còn header “x/y xu hôm nay”, không phải số dư). Giữ ở `ShopScreen` (`CoinLine`, góc phải tiêu đề) và `InventoryScreen`.
- **Bubble:** `BubblePosition` thêm `BubbleFreePosition(xFraction, yFraction)`, `toFree(x, y, bubblePx, screen)` và `restoreFree(...)` luôn qua `clamp`. `OverlayWindowHost` bỏ gọi `snapToEdge` khi thả tay. Hàm `snapToEdge` giữ lại (deprecated) cho migration và test cũ.

## 7. File map dự kiến

| Khu vực | File |
|---|---|
| Nav | sửa `app/Routes.kt` (+`House`), `app/AppNavGraph.kt` (`TabItem`, `TabGlyphKind` +`House` −`Chat`, `isTopLevel`), mới `feature/house/HouseScreen.kt` |
| Home | sửa `feature/home/HomeScreen.kt`, `HomeUiState.kt`, `HomeViewModel.kt` (bỏ số dư khỏi state nếu không còn dùng); mới `feature/home/HomeOverflowMenu.kt`, `ChatFab.kt`, `ChatComingSoonSheet.kt`; có thể sửa `AsaCharacterStage.kt` (bóng đổ) |
| Quests | sửa `feature/quest/QuestsScreen.kt` (`QuestCard`, `QuestProgressRing`, `DailyCoinHeader`), `QuestsUiState.kt` (+`earnedToday`, `maxToday`), `QuestsViewModel.kt` |
| Shop | sửa `feature/shop/ShopScreen.kt` (`ShopGrid`, `ShopItemCard`, `PriceBadge`, `OwnedBadge`, `CategoryTabs` có gạch chân; **xóa `InventoryRow` và nút `equip_<id>`**, D11), `ShopUiState.kt` (bỏ phần inventory/equip khỏi state Shop nếu chỉ phục vụ UI đó), `ShopViewModel.kt` (bỏ action equip; mua giữ nguyên) |
| Kho | sửa `feature/inventory/InventoryScreen.kt`: chỉ đảm bảo có số dư (D4) |
| Overlay | sửa `domain/overlay/BubblePosition.kt`, `androidApp/.../overlay/OverlayWindowHost.kt`, `data/local/entity/OverlayPreferenceRow.kt`, `AppSettingsEntity.kt`, `dao/SettingsDao.kt`, `data/repository/RoomOverlayPreferencesRepository.kt`, `domain/repository/OverlayPreferencesRepository.kt`, `feature/overlay/FloatingAsaViewModel.kt`; mới `data/local/migration/Migration6To7.kt`, `shared/schemas/.../7.json` |
| Resources | `composeResources/values/strings.xml` (chuỗi mới tiếng Việt), vector icon `composeResources/drawable/ic_*.xml` nếu không dùng Material Icons |
| Test | xem mục 10 |

## 8. Ticket (thứ tự = thứ tự thực hiện)

| ID | P | Ticket | Phụ thuộc | Host/CI | Thiết bị |
|---|---|---|---|---|---|
| S5-01 | P0 | Nav: tab Nhà thay Chat, route `House` | — | ✔ | — |
| S5-02 | P0 | Home immersive: phòng full, bỏ lời chào và số dư | S5-01 | ✔ | ✔ cảm nhận, edge-to-edge |
| S5-03 | P0 | Menu ⋯ → Kho / Báo thức / Cài đặt | S5-02 | ✔ | — |
| S5-04 | P0 | FAB Chat → sheet “Sắp ra mắt” | S5-02 | ✔ | — |
| S5-05 | P0 | Quests dạng thẻ + vòng tiến độ + header xu hôm nay | S5-01 | ✔ | — |
| S5-06 | P0 | Shop lưới 2 cột v3 | S5-01 | ✔ | ✔ cuộn mượt |
| S5-07 | P0 | Số dư chỉ ở Shop + Kho | S5-02, S5-05, S5-06 | ✔ | — |
| S5-08 | P0 | Floating Asa kéo tự do + migration v6→v7 | — (song song) | ✔ logic | ✔ kéo, xoay |
| S5-09 | P1 | Polish: placeholder “3D” (bóng đổ, parallax nhẹ), glass nav, FU ảnh hưởng layout | S5-02 | ✔ golden | ✔ |
| S5-10 | P0 | Golden Roborazzi + verify + tài liệu | tất cả | ✔ | — |

### S5-01 — Nav Nhà
- Thêm `House`. Đổi `TabGlyphKind.Chat` → `House` (icon ngôi nhà, M7). Label “Nhà”, testTag `tab_house`. `isTopLevel()` thay `Chat` bằng `House`.
- **Chấp nhận:** đúng 4 tab theo thứ tự Home / Nhiệm vụ / Cửa hàng / Nhà; không còn `tab_chat`; back từ Nhà về Home; route từ bubble (`BubbleRoutes`) vẫn đúng.
- **Test:** sửa `NavigationTest` (bỏ `tab_chat`, thêm `tab_house` hiện chuỗi “đang phát triển”); test 4 tab và thứ tự.

### S5-02 — Home immersive
- Theo mục 6. Xóa `home_greeting` và `coin_balance` khỏi Home (giữ string resource nếu nơi khác còn dùng). Giữ `asa_character`, chạm Asa, `DialogueBubble`, vòng animation chỉ chạy khi hiển thị.
- Màn nhỏ (360×640dp) và fontScale 2.0 vẫn thấy được nhân vật và các nút, không chồng lên nhau.
- **Chấp nhận:** Home không còn chữ “Xin chào” hay số dư; phòng phủ ≥ 90% chiều cao vùng nội dung; decor 5 slot vẫn đúng vị trí; chạm Asa vẫn phản hồi.
- **Test:** UI test kiểm `onNodeWithTag("coin_balance").assertDoesNotExist()` trên Home, không có text lời chào; golden `s5_home_collapsed_{light,dark}`, `s5_home_large_font`.

### S5-03 — Menu ⋯
- **Chấp nhận:** bấm ⋯ hiện 3 icon tròn không chữ, có contentDescription; mỗi icon mở đúng Kho/Báo thức/Cài đặt; back hoặc chạm ngoài thì đóng; touch target ≥ 48dp.
- **Test:** UI test mở/đóng, điều hướng 3 đích, kiểm contentDescription; golden `s5_home_menu_open`.

### S5-04 — FAB Chat → sheet
- **Chấp nhận:** FAB (testTag `chat_fab`, contentDescription “Trò chuyện”) mở sheet có tiêu đề “Trò chuyện”, ô nhập disabled “Sắp ra mắt”, nút ✕ đóng; không có request mạng; không ghi DB.
- **Test:** UI test mở/đóng; fake `CompanionChatGateway` đếm số lần gọi = 0; golden `s5_home_chat_sheet` (khớp `home_b_menu_chat.jpg`: menu mở + sheet).

### S5-05 — Quests dạng thẻ
- `QuestCard`: ảnh tròn bên trái (icon/vector tạm, D10), tên, chip “+N xu”, nút “Hoàn thành” (enabled, màu tím) hoặc trạng thái “Đã xong”/“Chưa làm”, vòng tiến độ bên phải **chỉ 0% hoặc ✓ 100%** (D9; không hiển thị phần trăm trung gian). Header “Nhiệm vụ hôm nay” + `DailyCoinHeader` “earned/max xu” (M3). Dòng chú thích dưới cùng: “Bạn tự xác nhận việc hoàn thành; ứng dụng không kiểm chứng hoạt động của bạn.” Không có cú (D3).
- Giữ testTag `quest_<id>`, `complete_<id>`; idempotency, daily cap và midnight observer không đổi.
- **Chấp nhận:** bấm “Hoàn thành” 10 lần chỉ +1 lần xu (test hiện có vẫn pass); header tăng đúng; đã xong thì vòng ✓ và nút disabled.
- **Test:** `QuestsViewModelTest` cho `earnedToday/maxToday`; `QuestProgressRingTest` (chỉ 2 trạng thái 0/✓, không có text %); UI test trạng thái thẻ; golden `s5_quests_cards_{light,dark,large}`.

### S5-06 — Shop lưới v3
- `LazyVerticalGrid(GridCells.Fixed(2))`. `ShopItemCard` gồm ảnh lớn, `PriceBadge` góc trái dưới ảnh (“80 xu”), nút + tròn góc phải dưới (testTag `buy_<id>`, contentDescription “Mua <tên>”), tên 1 dòng (`maxLines=1`, ellipsis), `OwnedBadge` theo M4.
- `CategoryTabs`: Tất cả / Trang phục / Đồ ăn / Trang trí, tab chọn có gạch chân (testTag `category_<NAME>` giữ nguyên) + chip “Kho đồ” (`open_inventory`).
- Món không mua được (đã sở hữu món không tiêu hao, hoặc thiếu xu): nút + disabled kèm lý do trong contentDescription. Luồng mua/xác nhận/lỗi giữ như cũ (`saleStatus`).
- D11: xóa `InventoryRow` và mọi action trang bị khỏi Shop. Badge “Đang mặc”/“Đang đặt” vẫn chỉ để hiển thị (không bấm được). Trang bị chỉ ở Kho; logic `EquipItemUseCase` giữ nguyên, Kho vẫn dùng.
- **Chấp nhận:** 12 món hiển thị 2 cột ở 360dp và 411dp; mua thành công/thiếu xu/đã sở hữu đúng như test hiện có; tên dài bị cắt 1 dòng; **Shop không có nút/node trang bị nào** (`equip_*`, `owned_*` không tồn tại); trang bị ở Kho vẫn hoạt động và Home phản ánh đúng.
- **Test:** `ShopNoEquipUiTest` (sau khi mua món wearable/decor, Shop không có `equip_<id>`/`owned_<id>`, không có text “Trang bị”; badge không clickable); chuyển các ca trang bị trong `ShopInventoryUiTest`/`QuestShopUiTest` sang Kho (`InventoryScreen`) để Gate 1 (mua → trang bị → restart) vẫn được test; cập nhật testTag; golden `s5_shop_grid_{light,dark,large}`, `s5_shop_category_food`.

### S5-07 — Số dư chỉ ở Shop + Kho
- **Chấp nhận:** `coin_balance` tồn tại ở Shop và Kho, **không** tồn tại ở Home, Quests, Nhà.
- **Test:** một UI test duyệt các tab và kiểm tra điều này.

### S5-08 — Floating Asa kéo tự do
- `OverlayWindowHost`: khi thả tay → `BubblePosition.clamp` → lưu `xFraction/yFraction` (tỉ lệ trong `bounds`). Không snap. Khi khôi phục, xoay màn, đổi kích thước hay đổi insets → `restoreFree` → `clamp` (giữ quy tắc S4-05).
- `Migration6To7`: `ALTER TABLE app_settings ADD COLUMN bubbleXFraction REAL NOT NULL DEFAULT -1`. Giá trị −1 nghĩa là chưa có, khi đó suy ra từ `bubbleEdge` (LEFT → 0.0, RIGHT → 1.0) lần đầu đọc. `bubbleEdge` giữ nhưng không ghi mới.
- Consent/fallback/thu hồi quyền của Sprint 4 **không đổi**; thay đổi chỉ ở hình học.
- **Chấp nhận:** thả ở giữa màn hình thì bubble ở yên đó; restart giữ đúng vị trí tương đối; xoay màn không ra ngoài vùng an toàn; DB v6 cũ (edge=RIGHT, y=0.3) → x=1.0, y=0.3.
- **Test:** `BubblePositionTest` (free round-trip, clamp sau xoay, cutout, size L trên màn nhỏ, edge→x legacy), `Migration6To7Test` (giữ toàn bộ cài đặt khác), cập nhật test `OverlayWindowHost` (không gọi snap), `FloatingAsaViewModelTest`.

### S5-09 (P1) — Polish
- Bóng đổ elip mờ dưới chân nhân vật. Parallax nhẹ (≤ 6dp) theo thời gian, tắt khi `MotionDurationScale = 0`. Nền bottom nav bán trong suốt (M8).
- FU chỉ làm nếu layout mới làm lộ lỗi: ví dụ FU-6 (`spriteScale`, stage 880) nếu Home full-screen làm nhân vật quá nhỏ hay mờ. Ghi rõ trong PR có làm hay không.
- **Chấp nhận:** golden ổn định (animation đóng băng trong test).

### S5-10 — Golden + verify
- Ghi golden `s5_*` một lần (`-Proborazzi.test.record=true`), sau đó chạy verify pass. Cập nhật hoặc thay `home_*`, `quests_*`, `shop_*` cũ (ghi rõ golden nào bị thay). Cập nhật `scripts/required-tests.txt`, `scripts/verify.sh`. Chạy 3 timezone như các sprint trước. Thêm mockup tham chiếu vào PR description (không commit ảnh mockup nếu người dùng không yêu cầu).

## 9. Rủi ro và giảm thiểu

| Rủi ro | Giảm thiểu |
|---|---|
| Edge-to-edge làm nút ⋯/FAB đè lên status bar/gesture bar | `WindowInsets.safeDrawing` padding, test ở 360×640 và có cutout. |
| Bỏ số dư khỏi Home làm vỡ test cũ | S5-07 có test rõ; cập nhật test theo testTag. |
| Grid 2 cột với fontScale 2.0 làm vỡ thẻ | Tên 1 dòng ellipsis, badge co theo `sp` có giới hạn, golden large font. |
| Migration v7 sai làm mất cài đặt bubble | Migration thủ công + test; mặc định −1 + suy luận từ edge. |
| Kéo tự do để bubble che UI quan trọng | Clamp vào vùng an toàn; nút Ẩn/Tắt vẫn có. |
| Thiếu asset (M6, M7) khiến lệch mockup | Material/vector placeholder; ghi lệch trong PR; Q3. |
| Golden flaky do animation/sheet | Đóng băng clock; `mainClock.autoAdvance=false`; chờ sheet ổn định. |

## 10. Kiểm thử

**Host/CI (Robolectric + commonTest, 3 timezone):** `NavigationTest` (sửa), `HomeImmersiveUiTest`, `HomeMenuUiTest`, `ChatComingSoonSheetTest`, `QuestsCardUiTest`, `QuestsViewModelTest` (earned/max), `ShopGridUiTest`, `BalanceVisibilityTest`, `BubblePositionTest` (mở rộng), `Migration6To7Test`, test `OverlayWindowHost`/`FloatingAsaViewModel` cập nhật; toàn bộ test kinh tế, alarm, overlay cũ vẫn pass. Golden: `s5_home_collapsed_*`, `s5_home_large_font`, `s5_home_menu_open`, `s5_home_chat_sheet`, `s5_quests_cards_*`, `s5_shop_grid_*`, `s5_shop_category_food`, `s5_house_placeholder`.

**Chỉ thiết bị:** mục 12.

## 11. Gate 5 (UI)

1. Host/CI: test cũ + mới pass ở 3 timezone; lint pass; golden `s5_*` được ghi và verify pass.
2. Home khớp `home_a_collapsed.jpg` / `home_b_menu_chat.jpg` theo D1 (ngoại lệ ghi ở M8, M9): không lời chào, không số dư, menu ⋯ đủ 3 đích, FAB mở sheet “Sắp ra mắt”.
3. Bottom nav: Home / Nhiệm vụ / Cửa hàng / Nhà; Chat chỉ qua FAB.
4. Quests dạng thẻ như `quests_cards.jpg` (không cú; vòng chỉ 0%/✓ theo D9), idempotency giữ nguyên.
5. Shop lưới 2 cột như `shop_grid_v3.jpg` (ngoại lệ M4, M6, icon tạm D10); mua đúng; **Shop không có trang bị** (D11), trang bị ở Kho đúng; số dư chỉ ở Shop + Kho.
6. Floating Asa kéo tự do, không snap, vị trí và kích thước giữ qua restart/xoay; consent/thu hồi Sprint 4 vẫn đạt.
7. Gate 1–4 không bị phá (quest → xu → mua → trang bị; báo thức; bubble).
Nếu phần thiết bị (mục 12) chưa chạy: Gate 5 = **“đạt phần host, chờ thiết bị”**.

## 12. Checklist thiết bị (ngắn)

- [ ] Home edge-to-edge trên máy có notch/cutout và gesture nav; ⋯ và FAB không bị che.
- [ ] fontScale 2.0: Home, Quests, Shop đọc được, không vỡ.
- [ ] Cuộn Shop mượt; mua một món; đổi danh mục; xác nhận Shop không có nút trang bị → vào Kho trang bị → Home đổi ngay, restart vẫn giữ.
- [ ] Bubble: kéo ra giữa màn hình, kill app, mở lại thì vị trí giữ; xoay ngang/dọc thì vẫn trong màn hình; thu hồi quyền khi bubble hiện thì không crash.
- [ ] Báo thức vẫn kêu (smoke test Sprint 3).

## 13. Ghi chú bảo mật

- Không Accessibility Service. Thay đổi bubble chỉ ở hình học; consent overlay + fallback + chịu thu hồi bất kỳ lúc nào vẫn giữ như Sprint 4.
- Sheet Chat là stub: không gọi mạng, không thêm quyền `INTERNET`, không API key. Key tương lai dùng `local.properties`/CI secrets, repo chỉ có placeholder.
- Không hiển thị dữ liệu nhạy cảm mới.
- Agent không tuyên bố đã build/test khi thiếu SDK/emulator/thiết bị.

## 14. Hướng dẫn cho cloud coding agent

- Tạo nhánh từ `main` `7d00ed5`. Đọc tài liệu này, `SPRINT_4_PLAN.md`, PRD, backlog; mở 4 mockup trong `/workspace/AsaLife/qa/ui_mockups_s5/` (nếu không truy cập được thì dựa vào mô tả ở mục 4–5 và 8).
- Thứ tự: S5-01 → S5-02 → S5-03 → S5-04 → S5-05 → S5-06 → S5-07 → S5-08 (có thể song song từ đầu) → S5-09 (P1) → S5-10.
- Không đổi logic kinh tế, alarm hay consent overlay. Mọi lệch so với mockup phải ghi vào PR theo mã M1–M11, không tự sáng tác asset; icon Material/vector tạm được phép (D10). Không làm Chat/Voice (D8) và không đổi domain quest (D9).
- Không Accessibility Service, không API key thật, không gọi mạng từ Chat stub.
- Commit nhỏ theo ticket (`feat(S5-06): ...`), không force-push.
- Không tuyên bố đã build/test/chạy thiết bị nếu thiếu Android SDK/emulator/máy thật. Báo cáo cuối có bảng lệnh + kết quả thật và mục “Chưa verify được”.

## 15. Follow-up / backlog

- **Sprint 6:** Chat + Voice từ backlog (S5-01..S5-05 cũ: chat UI + local history, scripted reply, Android TTS, Ktor ChatGateway, persona/moderation) và Gate chat/TTS (D8). Lưu ý backlog Sprint 6 vốn là “Đóng gói và demo”, nên phải sắp lại backlog khi lập plan Sprint 6.
- **Asset polish (backlog):** ảnh outfit cho shop, icon Kho/Nhà/⋯/chat, minh họa quest (D10).
- **Có thể sau:** quest tập trung có timer thật (D9 chỉ là minh họa).
- FU-1..4, FU-6 (Sprint 4) vẫn hoãn trừ khi ảnh hưởng layout (S5-09).

## 16. Câu hỏi mở

Không còn câu hỏi mở (Q1–Q4 đã chốt thành D8–D11).

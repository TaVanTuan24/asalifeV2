# Sprint 2.5 — Tích hợp asset pack v3 (thay toàn bộ placeholder)

Ngày lập kế hoạch: 2026-11-04. Tài liệu bàn giao cho cloud coding agent. **Đây là kế hoạch, không phải báo cáo đã build/test.** Người lập kế hoạch chỉ đọc repo; chưa chạy Gradle, chưa build APK, chưa chạy Roborazzi.

## 1. Điểm xuất phát

- Nhánh `main`, HEAD đã kiểm tra: `18443c5 art: add AsaLife asset pack v3 (sprites, beret variants, room, UI, audio)`, sau `4c57bf9`, `f53ea9c` (đóng Gate 2), `e3af4b2` (Sprint 2).
- Module: `:androidApp`, `:shared` (KMP, Compose Multiplatform, Room v3 với schema `1.json..3.json`). AGP 9.3.1, Kotlin 2.4.21, Compose 1.12.2, compileSdk 37 / targetSdk 36 / minSdk 26, Roborazzi 1.77.0, Robolectric 4.17.
- Art hiện tại là **vẽ bằng code** (`art/AsaCharacter.kt` dùng `Canvas`/`drawCircle`, `AsaRoom.kt`, `ShopItemArtwork.kt`), không dùng ảnh nào. `shared/src/commonMain/composeResources/` chỉ có `values/strings.xml`.
- Launcher icon hiện là vector placeholder (`androidApp/src/main/res/drawable/ic_launcher_foreground.xml`, `ic_launcher_monochrome.xml`, `mipmap-anydpi-v26/33`).
- Asset pack v3 nằm ở `art/asalife_assets_v3/` (ngoài source set → mặc định **không** vào APK): `master/` 82 MB PNG, `webp/` 11 MB, `audio/` 2,2 MB (WAV+OGG; OGG ≈ 175 KB), `previews/` 20 MB, `manifest.json` (392 file liệt kê).

## 2. Mục tiêu

Thay toàn bộ placeholder vẽ bằng code bằng asset v3: sprite chibi 3 outfit × 6 trạng thái, biến thể beret, overlay kính theo anchor, phòng + 5 slot decor, ảnh item, icon UI, launcher icon (adaptive + legacy + monochrome), âm thanh. Runtime chỉ dùng WebP/OGG qua `composeResources`; master không bao giờ vào APK; CI kiểm tra nội dung APK (không giới hạn dung lượng); cập nhật golden Roborazzi.

## 3. Phạm vi

**In:** pipeline sync asset có kiểm soát, renderer sprite strip, state → strip mapping, beret 384×448, kính overlay, phòng/decor slot, item art, tab/coin/alarm/settings icon, launcher icon, `AudioPlayer` cho SFX (alarm loop chỉ được copy vào resources, phát thật thuộc Sprint 3), kiểm tra nội dung APK, catalog mới + hoàn xu + slot kính, golden mới.

**Out:** báo thức (Sprint 3), overlay nổi (Sprint 4), TTS/chat (Sprint 5), vẽ lại/sửa asset, iOS build, thêm outfit/item không có trong pack.

## 4. Mismatch đã phát hiện (đã giải quyết ở mục 4b)

| # | Thực tế trong repo/pack | Ảnh hưởng |
|---|---|---|
| M1 | Shop seed (`ShopSeeds.kt`, `AssetCatalog.kt`): `outfit_sakura`, `outfit_evening`, `accessory_bow`, `accessory_star`, `food_cookie/onigiri/tea`, `decor_plant/lamp/wallpaper`. Pack v3: outfit `default/pajama/office`, phụ kiện `beret`, `glasses`, item `bento, latte, strawberry_cake, desk_lamp, sakura_vase, sakura_notebook, sakura_pillow, teddy_bear`. **Chỉ `decor_lamp ↔ item_desk_lamp` khớp.** | Cần quyết định catalog mới → migration Room v3→v4 không phá dữ liệu (đổi `assetKey`/thêm item, ánh xạ inventory/equipment cũ). |
| M2 | Không có ảnh cho sakura/evening outfit, nơ, kẹp sao, cookie/onigiri/tea, cây, giấy dán tường. | Không được tự vẽ/bịa. Đề xuất: ẩn (disable) các item này hoặc thay bằng item có art. |
| M3 | Sprint 2 dùng 5 biểu cảm `IDLE/HAPPY/SLEEPY/TALKING/CELEBRATING` + phase `TAP_HAPPY/PURCHASE/EATING`. Pack có `idle/blink/talking/wave/celebrate/walk`; **không có strip happy, sleepy, eating**. Có ảnh tĩnh `bust_happy/sleepy/smile`, `full_default_happy/sleepy/smile` (chỉ default). | Đề xuất mapping ở mục 6; SLEEPY/EATING dùng fallback có ghi chú. |
| M4 | `webp/ui/android_res/mipmap-*` **rỗng**; launcher PNG chỉ có ở `master/ui/android_res/`. | Launcher dùng PNG từ master/ui/android_res (đây là ngoại lệ có chủ đích: là tài nguyên Android đã đúng kích thước, không phải master 1024). |
| M5 | `manifest.json` ghi “Walk: kính ẩn” nhưng vẫn có `overlay_glasses_*_walk_8f_384.webp` và `glasses_visible` theo frame; README ghi kính “không xoay” nhưng `per_outfit.*.glasses.rot_deg` ≈ 9.6–10.3°. | Agent đọc `glasses_visible` từng frame làm nguồn sự thật; dùng overlay strip (đã có tư thế) thay cho sprite + rot; ghi lại lựa chọn. |
| M6 | Beret chỉ có dạng baked strip (18 strip, 114 frame). Không có overlay beret. Icon shop: `icon_beret_1024_{256,512}.webp`. | Đổi renderer: beret = thay strip, không phải layer. |
| M7 | Phòng canvas 941×1672 (dọc); slot tọa độ pixel theo canvas này. | Cần scale theo `ContentScale.Crop/Fit` và ánh xạ tọa độ bằng một hàm thuần có test. |
| M8 | Asset `webp/character/*` (6 MB, bust/full talking) chưa có màn nào dùng. | Không copy (D7). |

## 4b. Quyết định đã chốt (2026-11-04)

> Ghi chú: D1–D4 do người dùng chốt; D5–D10 do người lập kế hoạch quyết định theo ủy quyền của người dùng; **D11 được truyền qua coordinator và người dùng có thể xem lại.**

| # | Quyết định | Lý do |
|---|---|---|
| D1 (M1/M2) | **Thay toàn bộ catalog** bằng catalog dựa trên asset pack: outfit `outfit.default.v1` (miễn phí, mặc định), `outfit.pajama.v1`, `outfit.office.v1`; phụ kiện `accessory.beret.v1`, `accessory.glasses.v1`; food `food.bento.v1`, `food.latte.v1`, `food.cake.v1`; decor `decor.desk_lamp.v1` (ID `decor_desk_lamp`, **khác** `decor_lamp`/`decor.lamp.v1` cũ để không trùng key với món bị hoàn), `decor.vase.v1`, `decor.notebook.v1`, `decor.pillow.v1`, `decor.teddy.v1`. Giá do agent đề xuất trong cùng khoảng giá cũ (30–250 xu) và ghi vào bảng trong PR. | Người dùng chốt. Không bịa art. |
| D2 | **Hoàn xu chỉ khi có dòng `PURCHASE`**, đúng số xu đã trả (không fallback giá seed). Món tiêu hao: số đơn vị hoàn = `min(số còn lại, max(0, số lần mua - số lần đã ăn))`. Đơn đã ăn trừ vào các giao dịch mua sớm nhất, nên một đơn được tặng sau khi ăn hết đơn đã mua thì hoàn 0 (mua 1, ăn 1, được tặng 1 → 0). Món không tiêu hao: hoàn đúng giao dịch mua đầu tiên một lần; không có PURCHASE thì không hoàn. Tổng tiền dùng phép cộng kiểm tra tràn. Ghi `type=REFUND`, `sourceType=CATALOG_V4_MIGRATION`, id là UUID mới, idempotency key `refund:catalog_v4:<userId>:<oldItemId>`. `createdAt` lấy từ `TimeEnvironment`, không gọi `Clock.System` trong migration. Item cũ `enabled=false` để lịch sử còn tham chiếu. | Người dùng chốt lại (B4 + N4): đơn tặng không được hoàn, kể cả khi kho còn hàng vì đã ăn hết đơn mua. |
| D3 | **Cho phép beret + kính cùng lúc**: thêm slot `equippedEyewearId` vào `companion_state` (slot `equippedAccessoryId` hiện có dành cho đồ đội đầu → đổi nghĩa thành headwear). Thứ tự vẽ: strip thân (thường 384 hoặc beret 448) → overlay kính; khi đội beret, kính dịch **y+64**. | Người dùng chốt. |
| D4 | **Không giới hạn dung lượng APK.** Vẫn giữ check CI: không master/WAV/preview/`*_1024*` trong APK. Kích thước chỉ được in ra để theo dõi, không fail. | Người dùng chốt. |
| D5 (M3) | Mapping: HAPPY và TAP_HAPPY → `wave`; CELEBRATING và PURCHASE → `celebrate`; TALKING → `talking`; IDLE → `idle` + `blink` xen kẽ; SLEEPY → `blink` giữ frame nhắm mắt (frame 2); EATING → strip `talking` nhưng chỉ viseme nhai (đóng miệng = 0, miệng O = 3), không giữ nụ cười E (frame 2) của talking. Ảnh đứng yên khi ăn giữ miệng O. FX `fx_hearts`. Hộp cơm neo vào bàn tay (đo từ feet baseline), không đặt xuống sàn. `walk` đăng ký nhưng chưa dùng. | Không có strip happy/sleepy/eating. QA S4: eating không được cùng nụ cười với talking. |
| D6 (M4) | Launcher icon lấy PNG từ `master/ui/android_res/` (mipmap mdpi…xxxhdpi + XML anydpi-v26). Đây là ngoại lệ duy nhất được copy từ `master/`, được ghi tên cụ thể trong whitelist. | `webp/ui/android_res/` rỗng; các PNG này đã là tài nguyên Android đúng kích thước (48–432 px), không phải master 1024. |
| D7 (M8) | **Không** đưa `webp/character/*` (bust/full) vào sprint này. | Chưa màn nào dùng; để Sprint 5 (chat). |
| D8 (M5 walk) | Nguồn sự thật là cờ `glasses_visible` theo từng frame trong manifest; ghi chú “Walk: kính ẩn” chỉ là mô tả. Overlay walk vẫn được copy và vẽ theo cờ. | Dữ liệu per-frame cụ thể hơn ghi chú; tránh tự ẩn sai. |
| D9 (M5 rot_deg) | Dùng **overlay strip** `overlay_glasses_<outfit>_<state>` (đã vẽ đúng tư thế), **không** dùng `acc_glasses_sprite` + `rot_deg`. Không copy `acc_glasses_sprite`. | Overlay đã khớp từng frame; tránh tự xoay/scale gây lệch; README đúng ở cấp overlay. |
| D10 (M6) | Beret = thay strip (baked), không phải layer. | Pack chỉ có baked strip. |
| D11 | **Hiện cả 5 decor cùng lúc, mỗi slot 1 món** (`lamp, vase, notebook, pillow, teddy`). Lưu theo slot bằng bảng mới `decoration_slots(userId TEXT, slot TEXT, itemId TEXT, updatedAt INTEGER, PRIMARY KEY(userId, slot))`; mỗi item decor trong catalog có thuộc tính `roomSlot`. Migration chuyển `companion_state.equippedDecorationId` sang slot khớp `roomSlot` của item đó; nếu item không có slot trong catalog mới hoặc đã bị hoàn xu (D2) → để trống. **Hệ quả thực tế:** mọi decor cũ (`decor_plant/lamp/wallpaper`) đều bị hoàn theo D2 nên sau migration cả 5 slot đều trống; logic chuyển slot vẫn được cài và test cho đường hợp lệ. Cột `equippedDecorationId` cũ giữ lại (SQLite) nhưng không dùng nữa, ghi `@Deprecated`. | Quyết định qua coordinator, người dùng có thể xem lại. |

## 5. Danh sách task (thứ tự = thứ tự thực hiện)

| ID | Task | Phụ thuộc |
|---|---|---|
| A2-01 | Script sync asset + whitelist | — |
| A2-02 | Catalog mới + hoàn xu + slot kính + migration v3→v4 (D1–D3) | — |
| A2-03 | Model sprite từ manifest (shared, thuần) | A2-01 |
| A2-04 | Renderer sprite strip + mapping trạng thái | A2-03 |
| A2-05 | Beret 448 + overlay kính theo anchor | A2-04 |
| A2-06a | Lưu decor theo slot + migration (D11) | A2-02 |
| A2-06 | Phòng 5 slot đồng thời + FX | A2-03, A2-06a |
| A2-07 | Item art, icon UI, coin | A2-01, A2-02 |
| A2-08 | Launcher icon adaptive + legacy + monochrome | — |
| A2-09 | Audio SFX + copy alarm loop | A2-01 |
| A2-10 | Kiểm tra packaging APK (không giới hạn dung lượng) | A2-01..A2-09 |
| A2-11 | Roborazzi golden mới + dọn code placeholder | A2-04..A2-08 |
| A2-12 | Verifier, README, bằng chứng Gate 2.5 | tất cả |

### A2-01 — Script sync asset có whitelist
- File: `scripts/sync-assets.sh` (hoặc `.py`), `scripts/asset-whitelist.txt`, đích `shared/src/commonMain/composeResources/drawable/` (WebP) và `.../files/audio/` (OGG).
- Chỉ copy từ `art/asalife_assets_v3/webp/{anim,accessories,room,items,fx,ui}` và `audio/*.ogg`. Đổi tên sang snake_case hợp lệ cho Compose Resources (không dấu gạch ngang, không bắt đầu bằng số). Item/icon dùng bản 256 (bản 512 chỉ dùng nếu golden cho thấy mờ).
- Cấm: `master/` (trừ danh sách launcher PNG ở D6), `previews/`, `*.wav`, `*.png` lớn hơn launcher, `*_1024*`, `ic_launcher_face_cutout_master*`.
- Script idempotent; có chế độ `--check` trả mã lỗi nếu resources lệch so với whitelist.
- **Chấp nhận:** chạy 2 lần không đổi file; `--check` pass; `git diff --stat` chỉ thêm file trong whitelist.
- **Test:** shell test trong `scripts/verify.sh` gọi `--check`.

### A2-02 — Catalog mới, hoàn xu, slot kính, migration v3→v4
- File: `data/local/ShopSeeds.kt`, `SeedData.kt`, `AsaLifeDatabase.kt` (version 4), `data/local/migration/Migration3To4.kt`, `shared/schemas/.../4.json`, `entity/CompanionStateEntity.kt` (+`equippedEyewearId`), `dao/EquipmentRow.kt`, `CompanionDao.kt`, `domain/usecase/EquipItemUseCase.kt`, `art/AssetCatalog.kt`.
- Migration (trong 1 transaction):
  1. `ALTER TABLE companion_state ADD COLUMN equippedEyewearId TEXT`.
  2. Với mỗi dòng inventory của item cũ: `INSERT OR IGNORE INTO wallet_transactions` hoàn xu theo D2 (key `refund:catalog_v4:<userId>:<oldItemId>`).
  3. Xóa inventory item cũ; unequip slot đang trỏ tới item cũ.
  4. Đánh dấu item cũ `enabled=0`; insert item mới (`INSERT OR IGNORE`).
- Logic hoàn xu viết thành hàm thuần `CatalogV4RefundPlanner` (commonMain) để test được ngoài SQL; migration và một `RefundLegacyItemsUseCase` chạy lúc khởi động (phòng trường hợp migration bị gián đoạn) cùng dùng key này.
- `EquipItemUseCase`: ACCESSORY beret → slot headwear; glasses → slot eyewear; equip món cùng slot thay món cũ; hai slot độc lập.
- **Chấp nhận:** sau migration số dư = số dư cũ + tổng hoàn; chạy lại migration/use case không tạo giao dịch mới; quest progress, giao dịch cũ, profile giữ nguyên; beret + kính cùng equip được và giữ qua restart.
- **Test:** `MigrationV3toV4Test` (androidHostTest, `MigrationTestHelper`: DB v3 có đủ loại item cũ, đã equip, đã ăn một phần) — kiểm tra số dư, số giao dịch REFUND, unequip, cột mới; `RefundIdempotencyTest` (chạy refund 2–3 lần → 1 giao dịch/món); `CatalogV4RefundPlannerTest` (consumable quantity 0/1/n, món không có giao dịch mua gốc); `EquipSlotsTest` (beret+kính, thay kính, unequip); `ShopSeedsTest` (mọi item enabled có artwork ≠ UNKNOWN, ID duy nhất).

### A2-03 — Model sprite từ manifest
- File mới: `art/SpriteSheet.kt`, `art/AsaSpriteRegistry.kt` (commonMain, thuần Kotlin, không đọc JSON lúc runtime — sinh/viết tay hằng số từ manifest, kèm test đối chiếu).
- Dữ liệu: frameCount, frameWidth=384, frameHeight=384|448, fps (8; blink 12), loop, feetBaselineY 341|405, viseme `closed=0,A=1,E=2,O=3`, glasses anchor/`glasses_visible` từng frame.
- **Chấp nhận:** đủ 36 strip (18 thường + 18 beret); số frame khớp manifest (blink 4, walk 8, còn lại 6).
- **Test:** `AsaSpriteRegistryTest` (commonTest) + một test host đọc `manifest.json` thật và so sánh với registry (fail nếu pack đổi mà registry không đổi).

### A2-04 — Renderer strip + mapping trạng thái
- File: `art/AsaCharacter.kt` (thay Canvas bằng `SpriteStrip` composable dùng `painterResource` + `drawImage(srcOffset, srcSize)`), `AsaAnimationStateMachine.kt`, `AsaMotion.kt`.
- Mapping theo D5 (tạm); blink xen idle tất định theo clock tiêm vào.
- Frame clock từ clock tiêm vào (không `System.currentTimeMillis` trực tiếp) để test/screenshot tất định; dừng animation khi không hiển thị (giữ hành vi Sprint 2).
- Neo chân: căn theo baseline, không căn theo mép trên.
- **Chấp nhận:** đổi outfit đổi strip ngay; chạm Asa phản hồi trong frame kế tiếp; không có Canvas vẽ nhân vật còn sót.
- **Test:** state machine → (strip, frameIndex) theo thời gian giả lập; frame index wrap đúng cho loop/non-loop.

### A2-05 — Beret 448 và kính overlay
- Beret: khi equip `accessory.beret.v1` → dùng strip `*_beret_*` (384×448), khung hiển thị cao hơn 64/384; neo chân y=405 để nhân vật không nhảy khi đổi mũ.
- Kính: vẽ `overlay_glasses_<outfit>_<state>_<n>f_384` cùng frame index; trên beret dịch y+64; ẩn khi `glasses_visible=false`.
- Beret + kính cùng lúc: được phép (D3). Thứ tự vẽ: strip thân → overlay kính (y+64 nếu beret). Khung hiển thị luôn neo theo chân.
- **Chấp nhận:** golden so sánh 3 outfit × (none/beret/glasses/beret+kính) ở frame 0 của idle: chân trùng baseline (sai lệch ≤ 1 px trong pixel test).
- **Test:** hàm thuần `characterLayout(outfit, headwear, eyewear)` (kiểm tra offset 64 chỉ khi có beret, kính ẩn khi `glasses_visible=false`) → (strip, overlay, offsetY, frameHeight)`.

### A2-06a — Lưu decor theo slot (D11)
- File: `entity/DecorationSlotEntity.kt`, `dao/DecorationSlotDao.kt`, `domain/model/RoomSlot.kt` (enum `LAMP, VASE, NOTEBOOK, PILLOW, TEDDY`), `ShopSeeds.kt` (+`roomSlot` cho decor), `EquipItemUseCase.kt`, `CompanionRepository.kt`, `HomeSnapshot.kt`, `Migration3To4.kt` (gộp vào cùng v4 của A2-02; nếu A2-02 đã merge với v4 thì tạo v5 — không sửa migration đã phát hành).
- Thứ tự trong migration: (1) tạo bảng `decoration_slots`; (2) chuyển `equippedDecorationId` → slot theo `roomSlot` của item **trước** khi refund, nhưng chỉ ghi nếu item còn tồn tại trong catalog mới và không nằm trong danh sách hoàn; (3) refund/xóa inventory như A2-02. Tất cả trong 1 transaction, dùng `INSERT OR IGNORE`.
- Equip decor: ghi vào slot của item (thay món cũ ở cùng slot); unequip chỉ xóa slot đó; chỉ món đang có trong inventory mới equip được.
- **Chấp nhận:** 5 decor khác slot equip đồng thời và giữ qua restart; equip món cùng slot thay món cũ; sau migration từ DB v3 các slot đúng theo D11 (với dữ liệu thật: trống), dữ liệu khác nguyên vẹn.
- **Test:** `MigrationDecorationSlotsTest` (v3 có decor cũ đã equip → slot trống + đã hoàn; fixture giả lập item có `roomSlot` hợp lệ → vào đúng slot; chạy lại migration/use case không tạo dòng/giao dịch trùng; profile, ví, quest giữ nguyên); `DecorationSlotDaoTest`; `EquipDecorationSlotsTest` (5 slot, thay cùng slot, unequip, món không sở hữu bị từ chối).

### A2-06 — Phòng, decor slot, FX
- File: `art/AsaRoom.kt`, mới `art/RoomLayout.kt`.
- Nền `room_bedroom_empty`; **tất cả** decor đang equip (tối đa 5, từ `decoration_slots`) đặt đồng thời theo slot manifest (lamp 412,696 w108; vase 478,696 w62; notebook 672,640 w70; pillow 190,722 w150; teddy 790,467 w92; anchor bottom-center) qua hàm thuần chuyển tọa độ canvas 941×1672 → tọa độ màn hình theo ContentScale.
- FX `fx_coins_8f_256`, `fx_hearts_8f_256`, `fx_sparkle_9f_256` cho mua/hoàn thành quest/ăn.
- **Chấp nhận:** 5 decor hiển thị cùng lúc, mỗi món đúng slot, không chồng sai thứ tự (vẽ theo y tăng dần); phòng không méo trên tỉ lệ 9:16 và 9:20.
- **Test:** `RoomLayoutTest` (crop/fit, các góc), golden Roborazzi phòng 0 decor, phòng đủ 5 decor (light/dark), phòng 2–3 decor bất kỳ; test Compose kiểm tra 5 node decor có `contentDescription` đúng.

### A2-07 — Item art, icon UI
- `ShopItemArtwork.kt` → ảnh `item_*_256`, `icon_beret/glasses_*_256`; bottom tab dùng `icon_tab_{home,quests,shop,chat}_256`; coin `icon_asa_coin_256`; `icon_alarm_256`, `icon_settings_256`.
- Mỗi Image có `contentDescription` tiếng Việt từ `strings.xml` (a11y), giữ touch target ≥48dp.
- **Chấp nhận:** mọi item enabled có ảnh; `UNKNOWN` chỉ còn làm fallback, có test.

### A2-08 — Launcher icon
- Theo D6, copy `master/ui/android_res/mipmap-{mdpi..xxxhdpi}/ic_launcher{,_round,_foreground,_background,_monochrome}.png` và `mipmap-anydpi-v26/ic_launcher{,_round}.xml` vào `androidApp/src/main/res/`. Xóa vector placeholder cũ và `mipmap-anydpi-v33` nếu trùng chức năng (monochrome đã nằm trong v26 XML; v33 không bắt buộc).
- Kiểm tra XML tham chiếu `@mipmap/ic_launcher_*` tồn tại (không `@drawable` cũ).
- Play Store 512: KHÔNG đưa vào APK (để ở `art/`).
- **Chấp nhận:** `lint` không lỗi icon; `aapt2 dump badging` (nếu có SDK) hiển thị icon mipmap; không còn `ic_launcher_foreground.xml` vector cũ.

### A2-09 — Audio
- Copy OGG: `sfx_coin_get`, `sfx_purchase`, `sfx_tap`, `alarm_chime_loop_16s`, `voice_*` (blip/happy/quest_complete/purchase_thanks/wakeup_greeting/talk_chatter) vào `composeResources/files/audio/`.
- Interface `platform/SoundPlayer` (commonMain) + Android impl `SoundPool` cho SFX (androidMain). iOS: no-op. Tôn trọng chế độ im lặng của hệ thống cho SFX; có toggle tắt âm trong app (DataStore/Room — chọn cái đã có).
- Alarm loop: chỉ đóng gói, phát thật ở S3-04.
- **Chấp nhận:** SFX phát khi mua/hoàn thành quest/chạm (kiểm thật trên máy — **cần thiết bị**); host test chỉ kiểm tra gọi đúng sự kiện qua fake.

### A2-10 — Packaging APK (không giới hạn dung lượng — D4)
- `androidApp/build.gradle.kts`: `packaging { resources { excludes += listOf("**/*.wav", "**/master/**", "**/previews/**", "**/*_1024*") } }` (phòng ngừa thêm; `art/` vốn nằm ngoài source set).
- Task `checkApkContents` (gọi từ `scripts/verify.sh` và CI `.github/workflows/android.yml`): `unzip -l` debug APK, **fail** nếu có `.wav`, đường dẫn chứa `master`/`previews`, `*_1024*`, `ic_launcher_face_cutout_master*`, hoặc `.png` ngoài `res/mipmap-*`. Kích thước APK và theo nhóm chỉ **in ra**, không fail.
- **Chấp nhận:** check fail thật khi thử cố ý thêm một `.wav` vào composeResources (thử âm tính cục bộ rồi revert, ghi kết quả vào báo cáo); pass với cấu hình thật.

### A2-11 — Roborazzi golden + dọn placeholder
- Cập nhật/ghi lại golden trong `androidApp/src/test/screenshots/` (home light/dark/large font, outfit, quests, expressions, `s2_*`). Đổi tên test liên quan nếu nội dung thay đổi; thêm golden: beret, glasses, phòng 5 decor, shop có ảnh.
- Ghi golden bằng `-Proborazzi.test.record=true` **chỉ một lần**, sau đó chạy verify phải pass. Ảnh golden phải do Robolectric render (không chụp tay).
- Xóa code vẽ Canvas không còn dùng, giữ `UNKNOWN` fallback.
- **Chấp nhận:** verify mode pass ở 3 timezone như các sprint trước (UTC, Asia/Saigon, America/Los_Angeles); reviewer xem diff ảnh.

### A2-12 — Verifier và tài liệu
- `scripts/required-tests.txt` thêm test mới; `scripts/verify.sh` thêm `sync-assets --check` và `checkApkContents`; README: cách sync asset, check nội dung APK, license (`docs/ART_LICENSE.md`, `LICENSE_NOTES.md`).

## 6. Rủi ro và giảm thiểu

| Rủi ro | Giảm thiểu |
|---|---|
| APK lớn (không có giới hạn, D4) | Whitelist, bỏ `webp/character` (D7), in kích thước mỗi build để theo dõi. |
| OOM/giật khi decode strip 384×N | Decode một lần/strip, cache theo outfit hiện tại, không decode cả 36 strip lúc khởi động; đo trên máy thật. |
| Golden không ổn định do frame clock | Clock tiêm vào, đóng băng frame trong test. |
| Migration/hoàn xu sai hoặc trả 2 lần | Migration thủ công trong transaction, `INSERT OR IGNORE` theo key ổn định, use case chạy lại idempotent, test v3→v4 + test chạy lặp. |
| Đổi nghĩa slot accessory → headwear gây lỗi equip cũ | Migration unequip món cũ; test equip slots. |
| Khác nét vẽ giữa idle và wave/celebrate (README “Hạn chế”) | Chấp nhận như đã biết; chuyển trạng thái ở frame trung tính. |
| Tên resource không hợp lệ cho Compose Resources | Script chuẩn hóa tên + test. |
| Bảng slot mới lệch với cột cũ `equippedDecorationId` | Cột cũ deprecated, không đọc/ghi nữa; test đảm bảo UI chỉ đọc `decoration_slots`. |

## 7. Gate 2.5

1. Home, Shop, Inventory, phòng không còn art vẽ bằng Canvas placeholder; 3 outfit × 6 trạng thái hiển thị; beret 448 neo chân đúng; kính theo frame.
2. Launcher icon mới (adaptive + monochrome + legacy).
3. `checkApkContents` pass trong CI: không master/WAV/preview trong APK (không có giới hạn dung lượng).
4. Migration v3→v4: món cũ đã hoàn xu đúng 1 lần, dữ liệu khác giữ nguyên; beret + kính đồng thời hoạt động; bảng `decoration_slots` tồn tại và phòng hiển thị đồng thời đủ 5 decor (golden).
5. Toàn bộ test cũ + mới pass ở 3 timezone; golden mới được ghi và verify pass.
6. Gate 1 và Gate 2 vẫn đạt (quest → xu → mua → trang bị → restart).
7. Mục “Chưa verify” trong báo cáo liệt kê rõ phần cần thiết bị (âm thanh, hiệu năng, icon trên launcher thật).

## 8. Hướng dẫn cho cloud coding agent

- Đọc: tài liệu này, `docs/02_ASALIFE_BACKLOG.md`, `docs/plans/SPRINT_2_PLAN.md` mục 6–11, `art/asalife_assets_v3/{README.md,manifest.json,ANIMATION_QA.md}`.
- Các quyết định ở mục 4b là chốt; không tự bịa item/art ngoài catalog D1. Nếu phát hiện mâu thuẫn mới, ghi vào báo cáo thay vì tự sáng tác.
- Không lưu API key/secret thật trong repo (sprint này không cần key; nếu cần sau này dùng `local.properties`/secrets CI ngoài repo, placeholder trong mẫu).
- Không dùng Accessibility Service. Không thêm quyền overlay/exact alarm trong sprint này.
- Commit nhỏ theo task ID (`feat(A2-04): ...`). Không force-push.
- **Không tuyên bố đã build/test** nếu môi trường thiếu Android SDK/JDK 21/emulator. Báo cáo cuối phải có bảng: lệnh đã chạy + kết quả thật; mục “Chưa verify được” (ví dụ: phát âm thanh, icon trên launcher, hiệu năng trên máy thật).
- Không sửa file trong `art/asalife_assets_v3/` (chỉ đọc/copy).

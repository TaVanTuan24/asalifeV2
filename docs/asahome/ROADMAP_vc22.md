# AsaHome vc22 roadmap — bản “đủ để sống được”

Audit tại `feature/asahome` HEAD `de7fe52` (17/11/2026, Asia/Bangkok). Không merge main, không APK, không IAP, không Force-push. Art nhân vật Asa mới phải đi Asa Asset → Asa Reviewer → user duyệt; furniture / môi trường / UI được làm trực tiếp.

Mục tiêu: một bản cảm giác **đủ, sống, có lý do quay lại mỗi ngày** — trong khoảng một ngày làm việc cho phần không cần art Asa mới. Effort: S ≤ 2 giờ, M nửa ngày, L cả ngày (gồm test + preview + PCK).

## 1. Audit thật (hiện trạng)

### Đã có (box, device còn pending APK)

- Godot 4.7.2 embedded, Kotlin authoritative, xu AsaLife dùng chung, 5 nhà / 50 món / placement / editor (Sắp xếp, ghost, xoay, collision).
- Asa: idle/walk 4 hướng (default + pajama + office), sit/read/sleep (default + pajama + office), office desk-work, wave/react cho cả 3 outfit, routine theo lịch (SLEEP/READ/SIT/WORK/MEAL…), tap-to-talk (vài câu VI/EN), A*, depth sort.
- HUD in-room: Về, Cửa hàng, Kho đồ, số dư, Trang trí (style live), room switcher, Sắp xếp. Shop/inventory có toast + empty state. Hub Compose: mua nhà, project, kho.
- Ngày/đêm/dusk, surround ngoài phòng (sky, đảo cỏ, hàng rào, cây bên phải — vừa sửa không đè phòng/HUD).
- Entry cover, reduced motion, debug outfit/grant (appDebug). Bottom tab “Nhà”.

### Còn thiếu / yếu (thành thật)

| Mảng | Thực tế |
|---|---|
| **Âm thanh / haptic** | Procedural SFX + haptic ngắn (V22-04). `host.hello.soundEnabled` lấy từ toggle Cài đặt “Hiệu ứng âm thanh” (V22-09). |
| **Phản hồi UX** | Comfort HUD, auto-greet, tip 3 bước, toast style/phòng/mua/đặt, quà ngày (V22-01…08, V22-10). |
| **Vòng chơi hằng ngày** | Quà ngày 20 xu + task ghé/nói/đặt (55 xu/ngày nhà), affection derived, achievement một lần, badge dự án trong phòng (V22-07/08/11). Chưa có event mùa. |
| **Onboarding** | Entry “Đang mở nhà…”, không hướng dẫn chạm Asa / Sắp xếp / xu. |
| **Art / bối cảnh** | Cây chỉ bên phải (trái trống vì HUD + rule không đè phòng). Lối đá cửa còn nhạt. L-sofa r2/r3 lệch; tóc/váy ghế 1 ô. Office sleep / `work_*` chưa có art. Cửa sổ chưa xuyên kính. |
| **Hub / tab** | Hub Compose ổn nhưng tách khỏi phòng (mua nhà/project không hiện trong Godot). Tab “Nhà” mới. |
| **Perf** | Box 1280×720 ổn; FPS debug. **Chưa có số liệu device** (POCO F5) cho surround + entity fence. Target 60 / sàn 30 chưa đo lại. |

## 2. Ưu tiên

### P0 — phải có cho bản “complete” (không chặn art Asa, trừ mục đánh dấu)

| ID | Việc | Effort | Art Asa? |
|---|---|---|---|
| **P0-01** | HUD sống: dòng trạng thái Asa (“Đang ngủ / đọc / làm việc / rảnh”) + điểm **ấm cúng 0–100** + tiến độ sưu tập (đồ đã có / catalog). Điểm được chỉnh để phòng starter rơi vào ~60–80 (Ấm cúng / Rất ấm cúng), không phải 100 Hoàn hảo — trang trí thêm vẫn có thưởng. Tính từ placement + catalog, engine trước. | S | Không |
| **P0-02** | Auto-greet khi vào phòng (1 câu theo slot/giờ, không spam mỗi patch) + thêm vài câu thoại theo lighting. | S | Không (wave art = P1) |
| **P0-03** | Tip onboarding 3 bước, dismiss, không hiện lại (`user://` tạm; host flag sau). | S | Không |
| **P0-04** | SFX procedurals (click, mua, đặt, lỗi, pop thoại) + haptic ngắn. Tôn trọng `soundEnabled` qua `host.hello`. | S–M | Không |
| **P0-05** | Toast HUD chung: đổi style, chuyển phòng, đặt đồ xong, không đủ xu. | S | Không |
| **P0-06** | **Quà vào nhà mỗi ngày** (xu hiện có, idempotent, 1 lần / ngày local). Kotlin authoritative, banner in-room. Cần chỗ lưu `lastDailyGiftDay` (không đụng migration nặng — prefs/kv). | M | Không (react art = P1) |
| **P0-07** | Gắn `event.interaction` / vào phòng với quest hoặc daily task AsaLife nhẹ (vd. “ghé nhà”, “chạm Asa”, “đặt 1 món”) — thưởng xu đã có. | M | Không |
| **P0-08** | Device: đo FPS/jank surround trên POCO F5 khi có APK (không làm APK ở phase này). | S khi có APK | Không |

### P1 — làm đầy, một phần cần art

| ID | Việc | Effort | Art Asa? |
|---|---|---|---|
| P1-01 | Clip `work_*` office (thay fallback sit) | **Xong** (V22-30, duyệt t274u) | Không (đã tích hợp) |
| P1-02 | Office sleep riêng | **Xong** (V22-32, duyệt t274u) | Không (đã tích hợp) |
| P1-03 | Wave/greet 4 hướng cho quà / vào nhà | **Xong** (V22-31, default + pajama + office) | Không (đã tích hợp) |
| P1-04 | Happy/react khi tap hoặc nhận quà | **Xong** (V22-31, default + pajama + office) | Không (đã tích hợp) |
| P1-05 | Sửa art/anchor L-sofa r2/r3 + overflow ghế 1 ô | M + art | Art furniture (pipeline), không phải sheet Asa mới nếu chỉ nudge |
| P1-06 | Affection/mood nhẹ (tăng khi thăm, chạm, đặt cây) — hiện HUD, cap ngày | M | React art optional |
| P1-07 | Achievement / “bộ sưu tập” đơn giản (đủ BED+SEAT+PLANT+LIGHT, mua nhà 2, streak 3 ngày) | M | Không |
| P1-08 | Project/mua nhà hiện badge trong phòng (không chỉ hub Compose) | M | Không |
| P1-09 | Pajama sit / read / sleep | **Xong** (V21-18, approved 2026-11-17 16:38 +07) | Không (đã tích hợp) |

### P2 — sau, hoặc tốn hơn một ngày

| ID | Việc | Effort | Art Asa? |
|---|---|---|---|
| P2-01 | Meal / tưới cây / nấu ăn | L | **Có** (cook, water, eat) |
| P2-02 | Glasses cho desk-work (đúng spec) | **Xong** (có trong work v2) | Không |
| P2-03 | Outfit thêm, transition sit-down/stand-up | L | **Có** |
| P2-04 | Punch window glass, thêm life bên trái đảo (chỉ prop thấp) | M | Environment OK |
| P2-05 | Event mùa / cuối tuần | L | Có thể cần |
| P2-06 | Cloud, visit nhà người khác, iOS Godot — **ngoài MVP**, không làm | — | — |

## 3. Art Asa — danh sách đưa Asa Asset

Định dạng `asahome/assets/asa/asa_<outfit>_<state>_<F>_<N>f_<cell>.webp` + `asa_sheets.json`. Không mirror. Fallback: `outfit state_F → default state_F → outfit idle_F`. Cell 144 như pack hiện tại trừ khi Asset đề xuất khác. Ưu tiên từ trên xuống.

1. **`asa_office_work_{E,S,W,N}`** — loop 8 f @ 4 fps (hoặc gần sit), ngồi bàn, **có glasses**, không beret; `footAnchor` / `sortBias` như `office sit` (E/S +1, W/N −1). Engine đã có pose WORK, đang fallback sit. *Bắt buộc để giờ làm việc trông đúng.*
2. **`asa_office_sleep_{E,S,W,N}`** — 4 f @ 2 fps, sortBias +1, gối/nằm như default/pajama sleep. Hiện office sleep dùng clip default.
3. **`asa_default_wave_{E,S,W,N}`** (và nếu kịp `pajama` + `office`) — one-shot 6–8 f, hold frame cuối ~0,5 s rồi về idle. Dùng: vào nhà, nhận quà ngày, lời chào.
4. **`asa_default_react_{E,S,W,N}`** — one-shot 4–6 f, vui/e (tay, má). Dùng: tap Asa khi đã thoại, nhận quà, hoàn thành quest nhà.
5. **Tuỳ chọn P2:** `asa_default_water_{E,S,W,N}`, `asa_default_eat_{E,S,W,N}`, `asa_office_work` glasses-only nếu (1) tách lớp; transition `sitdown`/`standup` 4 hướng.

**Không vẽ trong task này.** Furniture L-sofa r2/r3 + overflow ghế 1 ô: làm trong pipeline furniture (P1-05), brief riêng cho Asset nếu cần vẽ lại sprite, không phải character sheet.

**Đã shipped, không vẽ lại:** default idle/walk/sit/read/sleep; pajama idle/walk/sit/read/sleep (sit pajama chỉ integrate khi user duyệt); office idle/walk/sit/read.

## 4. Thứ tự làm (ngày vc22)

1. P0-01 … P0-05 (engine, không art, không migration) — **xong** (V22-01…06).
2. P0-06 + P0-07 (Kotlin authoritative, ledger idempotent, quest nhẹ) — **xong** (V22-07/08).
3. P1-06/07/08 (affection, achievement, badge dự án) — **xong** (V22-11). P1-05 L-sofa r2 — **xong** (V22-15, `seatNudgePx` 44,34). Engine đã sẵn one-shot wave/react và office sleep, fallback khi chưa có art (V22-12).
4. P1-01…04 đã duyệt (t274u) và tích hợp (V22-30…32). P1-09 đã xong. Không còn art chờ duyệt.
5. APK vc22 đã build (V22-35). P0-08 / QA thiết bị: chờ user test trên POCO F5.

Cập nhật 17/11/2026 (Asia/Bangkok), chunk 5 @ feature/asahome: editor “+ Thêm đồ” → Kho đồ in-engine (Kotlin vẫn authoritative), đóng bubble khi mở shop/style, L-sofa r3 + nudges ghế 1 ô, D-09 hub goldens, D-08 ghi nhận đã chốt (V22-25…28). P1-09 pajama sit/read/sleep đã duyệt và tích hợp (V21-18). Chờ art: P1-01 office work (pack sẵn, chưa duyệt — patch local, chưa ship vào app/PCK), P1-02 office sleep, P1-03 wave, P1-04 react. APK + P0-08 chỉ khi user yêu cầu.

Cập nhật 18/11/2026 (Asia/Bangkok), vc22 final @ `e9d84ff`: user duyệt hết art (t274u). Đã tích hợp desk-work v2, office sleep, wave/react cho default/pajama/office; PCK 6,646,132 bytes; APK vc22 arm64 debug trên Drive (không link share). Còn lại: vườn trái thưa, cây phải bị cắt mép, lối đi mờ, tóc/váy tràn ghế 1 ô, QA thiết bị.

## 5. Ghi chú ràng buộc

- Xu chỉ từ ledger AsaLife; quà ngày là `GRANT` giống debug grant, có `operationId` theo ngày.
- Không IAP, không merge main, không force-push, không APK cho tới khi P0 ổn.
- Camera vẫn fit room bounds (không nới zoom chỉ để thấy cây).

## 6. P1 slice "Một ngày với Asa" (2026-11-18)

Đã xong (box): ánh sáng ấm, đồ vật sống động, hiệu ứng mua/đặt, biểu cảm, bộ câu thoại viết sẵn, logic Kotlin cho hộp quà, chuỗi ngày mềm, điều ước, mốc thân thiết, nhật ký. Chi tiết: `ASAHOME_STATUS.md` mục P1S.
Tiếp theo: giao diện engine cho hộp quà, thẻ điều ước, nhật ký, thanh thân thiết; HUD mới (G6); trạng thái lịch còn bao lâu (A1); gói giọng Ami offline theo id câu thoại.

### 6.1 Cập nhật chunk 3 (2026-11-18)

Đã xong trên box: thanh dock một hàng + hũ xu (G6), thẻ hộp quà mở được (OPEN_GIFT), thẻ điều ước, thanh thân thiết, nhật ký, mừng bạn về, thời gian còn lại của lịch (A1), mở khóa theo mức thân thiết, Asa dùng ngay đồ vừa đặt khi điều ước thành sự thật. Giọng Ami: 20 câu x 2 bản ở `/workspace/asahome-int-preview/voice_p1/`, chỉ để nghe duyệt, chưa đóng gói.

Còn lại: kiểm thử trên POCO F5, chọn bản giọng và đóng gói sau khi duyệt, nguồn thời tiết cho câu trời mưa, G4/G5/G7/G8, A5, các mục Phase 2.

## 7. Phase 2 (2026-11-18)

Đã xong trên box: phòng to hơn ở màn 20:9 (khoảng 12%), Asa uống trà khi rảnh (pose đã duyệt), giọng Ami bản a cho 20 câu (theo công tắc Hiệu ứng âm thanh), Asa đi dạo sau việc AsaLife đầu tiên trong ngày và mang quà về (+15 xu), album ký ức, bộ sưu tập nội thất có dây đèn (+40 xu mỗi bộ), gợi ý cửa hàng hôm nay, chú chim ghé vườn. PCK mới ở `d177666`, chưa build APK.

Còn lại: kiểm thử trên POCO F5, widget màn hình chính, Floating Asa rủ ghé nhà, khách ghé theo đồ đặt, câu thời tiết, G4/G5/G7/G8, A5.

### 7.1 Pose P6 mới (2026-11-18, t278u)

Asa vươn vai khi xong một chặng làm việc hoặc tập, khi vừa ngủ dậy; tưới cây vào buổi sáng hoặc khi bạn chạm vào chậu cây; ngồi ôm gấu bông trên thảm lúc rảnh. Chỉ có ở bộ đồ mặc định. PCK mới ở `7fc6ca5`, chưa build APK.

### 7.2 Pose nấu ăn (2026-11-18, duyệt 14:08)

Asa chiên trứng ở bếp (hoặc tủ bếp nếu bếp bị chắn): đầu giờ ăn trong lịch, lúc rảnh 11 đến 13 giờ và 17 đến 19 giờ, hoặc khi bạn chạm vào bếp. Mỗi lần 16 đến 24 giây. Chỉ bộ đồ mặc định. Hai câu thoại mới chưa có giọng Ami. PCK mới ở `c3999fb`, chưa build APK.


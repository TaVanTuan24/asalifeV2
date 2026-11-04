# AsaLife — Asset pack v3 (04/11/2026)

Bản v3 sửa toàn bộ điểm yếu còn lại của v2. Gốc v1 vẫn nằm nguyên ở `assets/raw/` (không sửa).

## Cấu trúc
- `master/`: PNG gốc chất lượng cao
  - `anim/`: 18 sprite strip (3 outfit × 6 trạng thái)
  - `character/{default,pajama,office}`: ảnh tĩnh, biến thể mắt/miệng, bust/full talking
  - `accessories/`: sprite + 36 overlay strip
  - `items/`, `room/`, `fx/`
  - `ui/`: icon app + `ui/android_res/` bỏ thẳng vào `res/`
- `webp/`: cây thư mục song song, bản nén cho mobile. Strip giữ nguyên lưới; phòng giữ độ phân giải gốc 941×1672; item và icon có bản 512 & 256.
- `audio/`: WAV 44.1 kHz + OGG.
- `previews/`: ảnh kiểm tra, `gif/` có 1 GIF cho mỗi strip, kèm GIF phụ kiện `acc_*` cho mọi trạng thái.
- `manifest.json`:
  - lưới frame, nguồn và chỉ số QA của từng strip
  - viseme của talking
  - anchor phụ kiện **từng frame**
  - slot phòng, cấu hình icon, audio, danh sách file
- `DEFRINGE_REPORT.md`, `ANIMATION_QA.md`, `voice_lines_script.md`, `LICENSE_NOTES.md`.

## Thông số lưới
- Chibi: frame 384×384.
  - Chân ở y=341 (±1px), tâm x≈190.5, nhân vật cao ~302px. Walk ~325px, bằng strip walk gốc.
  - Gợi ý 8 fps; blink 12 fps.
- FX: frame 256×256.

## Animation: 3 outfit × idle / blink / talking / wave / celebrate / walk

| Trạng thái | Frame | Cách làm ở v3 |
|---|---|---|
| idle | 6 | Default: strip gốc của bạn. Pajama/office: tư thế gốc + nhịp thở (giãn dọc ≤1.2%, neo ở chân). |
| blink | 4 | **Mở → nửa nhắm → nhắm → nửa nhắm**. Mắt được AI vẽ lại thật, rồi chỉ ghép vùng mắt lên cùng một tư thế, nên người không rung. |
| talking | 6 | **4 khẩu hình: ngậm, A, E, O.** Thứ tự frame 0-A-E-O-A-0. `manifest` có bảng viseme để lip-sync. |
| wave | 6 | **4 vị trí tay khác nhau do AI vẽ** (ngang vai, nghiêng ra, thẳng, nghiêng vào), chạy ping-pong. Làm cho cả default. |
| celebrate | 6 | Default: strip gốc. Pajama/office: 4 tư thế vẽ mới (khom, nhảy, tiếp đất, chắp tay). Frame nhảy giữ độ nhấc thật khỏi mặt đất. |
| walk | 8 | **Mới cho pajama & office**: 8 frame góc nghiêng, cùng chiều cao với walk default. Walk default được căn lại: độ lệch đầu giảm từ 26.9px xuống 1.4px. |

Độ rung được đo bằng số (xem `ANIMATION_QA.md`):
- Lệch tâm đầu ≤ 1.4px cho blink, talking, idle, walk và wave pajama/default.
- Wave office ~4px.
- Celebrate 2–7px, do nhân vật nhảy và nghiêng thật.

## Phụ kiện (beret, kính tròn)
### Beret — bản v3.2: vẽ đội thật lên đầu ("baked"), bỏ hẳn overlay
- Không còn file `overlay_beret_*` và `acc_beret_sprite`. Mỗi outfit × trạng thái có **strip riêng đã đội mũ**:
  `master/anim/chibi_<outfit>_<state>_beret_<n>f_384.png` (+ `webp/anim/…webp`). Tổng 18 strip, 114 frame.
- **Quy ước khung (áp dụng cho MỌI strip beret):** frame rộng **384**, cao **448** — thêm **64px headroom** phía trên vì chóp mũ nhô quá mép 384 (cao nhất tới y≈48 trong khung 448).
  Chân ở **y = 405** (= 341 + 64), tâm x = 190.5. Khi vẽ, đặt strip beret lùi lên 64px so với strip thường (hoặc neo theo chân) là khớp tuyệt đối.
- Phần thân dưới vùng đầu **giống hệt từng pixel** strip gốc (đã kiểm tra: sai khác = 0 từ y≥170 của frame 384). Chỉ vùng đầu phía trên đường mắt được thay.
- Cách làm:
  - Dùng GenerateImage chỉnh ảnh chính frame gốc + 1 ảnh beret "hero" cố định (đầu pajama đội mũ) và 1 prompt cố định → mũ ôm sọ, vành ôm tóc, mái rủ dưới vành, có bóng đổ lên tóc.
  - Căn ảnh AI vào frame gốc bằng ECC (chỉ dùng vùng dưới mắt), cắt nền, defringe, rồi chỉ ghép vùng đầu.
  - **Chống nháy giữa các frame:** idle/blink/talking dùng chung **1 đầu hero/outfit** (dịch theo template-match đầu); walk dùng chung **1 đầu hero nghiêng/outfit**; wave/celebrate tạo 1 lần cho **mỗi tư thế khác nhau** (frame lặp dùng lại cùng patch), rồi căn theo anchor mắt.
  - **Chuẩn hoá kích thước:** bề ngang mũ = 1.20× bề ngang đầu (chính diện) / 1.08× (nghiêng), theo đầu của từng outfit và `scale` từng frame. Default trông "to hơn" trước đây là vì đầu default to hơn; nay tỉ lệ mũ/đầu như nhau ở cả 3 outfit.
  - **Chuẩn hoá màu:** dịch màu trung bình (Lab) của mũ về hero pajama.
- QA (số liệu từng strip trong `manifest.json → animations.chibi_*_beret.qa`):
  - lệch bề ngang so với mục tiêu ≤ 0.8%; jitter tâm-đỉnh mũ ≤ 1 px; ΔE76 màu ≤ 0.6 so với hero.
  - 1 tư thế (office celebrate f2) bị lệch 14px so với mắt → đã tạo lại.
  - Sheet 2× toàn bộ 114 frame: `previews/beret_baked_qa_all_frames_2x.jpg`. GIF: `previews/gif/chibi_*_beret_*.gif` và `…_with_glasses.gif`.
  - Bảng căn chỉnh: `previews/accessory_alignment.png` (đường xanh = mép trên frame 384, đỏ = chân y=405).
- Icon shop vẫn là `master/accessories/icon_beret_1024.png` (+ webp 512/256).

### Kính tròn (vẫn là overlay)
- `master/accessories/overlay_glasses_<outfit>_<state>_<n>f_384.png` + `acc_glasses_sprite.png`; anchor `eye_center`, `scale` từng frame trong `animations[*].accessory_anchors_per_frame`.
- **Kính + beret:** vẽ overlay kính lên strip beret với **offset y = +64** (anchor cũng +64). Đã kiểm tra trong `accessory_alignment.png` và GIF `*_beret_*_with_glasses.gif`.
- Kính scale theo khoảng cách mắt từng outfit: default 98px, pajama 77px, office 83px. Walk là góc nghiêng nên kính ẩn (`glasses_visible=false`).

## Nhân vật tĩnh
- `chibi_{outfit}_eyes_half / eyes_closed / mouth_A / mouth_O / mouth_E` ở 1254px, cho mỗi outfit.
- Talking cho bust và full-body, mỗi bộ 4 khẩu hình (`_talk_0closed/1A/2O/3E`):
  - `bust_default_talk_*`. Chỉ có bust default, vì v1 không có bust pajama/office.
  - `full_default_talk_*`, `full_pajama_talk_*`, `full_office_talk_*`.
- Đã xóa các ảnh key-pose v2 không còn dùng (`chibi_*_blink/talk/wave/celebrate`).

## Phòng
- `room_bedroom_empty.png` **941×1672, đúng độ phân giải gốc**.
  - Giữ nguyên pixel gốc ở mọi chỗ, chỉ vá 4 vùng đồ trang trí: đèn lồng, bình hoa, 2 gối trang trí trên giường, thỏ bông trên kệ.
  - **Giữ lại:** 2 gối ngủ, sách trên bàn, giỏ mây, hộp trên kệ, cây, tranh, rèm, thảm.
- 5 slot (lamp, vase, notebook, pillow, teddy) được đo lại trên nền gốc. Kiểm tra trong `previews/room_with_decorations.png`: trái là phòng trống, phải là phòng đã đặt đồ.

## Icon app (`master/ui/`)
- Mặt chibi Asa, tách nền trong suốt.
- `android_res/mipmap-anydpi-v26/ic_launcher.xml` gồm 3 layer: foreground, background (hồng + cánh hoa) và **monochrome** (Android 13 themed icon).
- Foreground theo layout 108dp, mặt nằm trong vùng an toàn 66dp (xxxhdpi 432px).
- Icon legacy `ic_launcher.png` + `ic_launcher_round.png` cho mdpi…xxxhdpi (48–192px).
- `ic_launcher_playstore_512.png`, master 1024.
- Xem `previews/launcher_icon_*.png` (mask tròn/squircle + vòng an toàn).

## Âm thanh
- Giữ từ v2: nhạc chuông 16s loop, `sfx_coin_get`, `sfx_purchase`, `sfx_tap`.
- **Giọng placeholder (mới)** kiểu "bíp" Animal Crossing, tổng hợp bằng numpy. **Không phải giọng người**:
  - `voice_blip_01..08`: âm tiết lẻ, phát theo từng chữ.
  - `voice_talk_chatter`, `voice_happy`, `voice_wakeup_greeting`, `voice_quest_complete`, `voice_purchase_thanks`.
- **Giọng thật sẽ đến từ tính năng TTS (F6).** Kịch bản song ngữ Việt–Anh (báo thức, hoàn thành nhiệm vụ, mua đồ, nói chuyện vu vơ) ở `voice_lines_script.md`.

## Defringe (đo bằng số)
Chi tiết ở `DEFRINGE_REPORT.md`.
- Số pixel viền "nhiễm trắng", trên 49 file có ở cả v2 và v3: **v2 = 24 637 → v3 = 0**. Toàn bộ 136 PNG trong suốt của v3 cũng về 0.
- v1 gốc: 26 614.
- Hình đối chiếu: `previews/defringe_dark_check_v2_vs_v3.png`.

## Thay đổi so với v2
1. Vẽ lại blink, talking và wave bằng tranh thật, không còn dịch key pose bằng code. Wave có 4 vị trí tay, blink có frame nửa nhắm, talking có 4 khẩu hình.
2. Thêm walk 8f cho pajama và office. Thêm wave mới cho default. Celebrate pajama/office vẽ mới.
3. Căn mọi frame theo chân ở y=341 và tâm đầu. Có báo cáo jitter bằng số.
4. Anchor kính cho từng frame, overlay kính cho mọi trạng thái. **Beret (v3.2): vẽ đội thật lên đầu cho cả 114 frame, bỏ overlay.** Kính đúng cỡ cho pajama.
5. Phòng trống ở độ phân giải gốc, sắc nét, giữ đồ cố định, 5 slot đo lại.
6. Icon app mới: mặt chibi, adaptive layer đúng chuẩn, monochrome, mipmap legacy, Play 512.
7. Defringe đo bằng số.
8. Thêm talking cho bust và full-body.
9. Thêm giọng placeholder và kịch bản lời thoại.
10. Cập nhật manifest, preview và GIF.

## Hạn chế còn lại (thành thật)
- **Khác biệt nét vẽ giữa các frame:**
  - Wave, celebrate (pajama/office) và walk (pajama/office) lấy từ các sheet AI vẽ riêng. Tóc và nếp áo khác nhẹ so với tư thế đứng gốc. Ví dụ tóc pajama/office trong sheet gọn hơn.
  - Khi chuyển từ idle sang wave/celebrate có thể thấy nhân vật "đổi dáng" một chút, dù đã căn chân và tâm đầu.
- **Walk pajama/office:**
  - Bước chân ít biên độ hơn walk default.
  - Nhân vật trong sheet AI mảnh hơn một chút, dù chiều cao đã khớp.
- **Idle pajama/office:** vẫn là một tư thế + nhịp thở bằng code, không có 6 tranh vẽ riêng. Riêng idle default là tranh gốc của bạn.
- **Frame nửa nhắm:** nhìn kỹ thì hơi "buồn ngủ" hơn mức nửa chớp tự nhiên. Khẩu hình O của office/pajama full-body hơi nhỏ.
- **Beret (v3.2):**
  - Wave/celebrate: mỗi tư thế là 1 lần AI vẽ riêng nên chi tiết nhỏ (vị trí hoa anh đào trên mũ, độ phồng) lệch nhẹ giữa các tư thế; kích thước, màu và vị trí đã chuẩn hoá nên không "giật", nhưng nhìn kỹ vẫn thấy hoa trên mũ nhích vài px.
  - Walk/idle/blink/talking dùng lại 1 đầu hero → mũ đứng yên tuyệt đối so với đầu; đổi lại tóc ngay dưới vành không đung đưa theo bước đi.
  - Walk: phần nơ phía sau đầu là nơ gốc; ở vài frame walk vẫn còn 1–2 chấm tối rất nhỏ ở mép vành.
  - Default/office chính diện: còn một sợi tóc mảnh, nhạt ở mép trái đầu (đã giảm nhiều so với bản mẫu).
  - Viền trắng nhẹ ở mép tóc trái của office celebrate có sẵn trong strip gốc, không do beret.
  - Kính: chỉ có vị trí + scale, không xoay theo đầu.
- **Phòng:** các vùng vá là ảnh AI phóng từ 576px nên mềm hơn xung quanh một chút. Còn một vết mờ nhỏ trên gối ngủ bên phải.
- **Item:** `item_latte` có hơi nước trắng bán trong suốt. Đây là chủ ý, không tính là viền.
- **Giọng:** chỉ là "bíp" placeholder, chưa có voice actor hay TTS thật.

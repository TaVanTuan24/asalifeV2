# Asa v10: tóc phủ vai theo tham chiếu, váy cạp cao, motion mới

Dựng lại từ `asa_hair_v8/asa.cmo3`. Bản v10 hỏng trước đó nằm ở `backups/asa_v10_broken_20261109-2213.cmo3` và `backups/export_v10_broken/`. Các bản v8, v9 và `asa_v11` giữ nguyên. Không sửa asset Android, không build lại APK.

Cách xem: mở `export/Asa.model3.json` trong Cubism Viewer 5.3.04. MOC3 xuất lúc **2026/11/10 23:56:08** bằng exporter gốc của Editor (SDK 5.0, tâm 0.5/0.5, atlas 2048). Model nguồn: `asa.cmo3`, lưu lúc 23:54:54.

**Theo hình tham chiếu** (`qa/v10/reference_vs_v8_vs_v10.png`):
- Tóc dài **rủ qua vai, trước thân**, gợn sóng, đuôi hồng kết thúc ngang cúc áo đầu như tham chiếu. Ở v8 đuôi tóc xuống tới giữa cúc thứ nhất và thứ hai, phủ kín hai vạt áo trước ngực.
- Tóc là **một mesh liền, không cắt**, nên không còn đường nối, vết cắt hay mảng tối ở đuôi lọn như các bản trước (`qa/v10/locks_vs_drape.png`).
- Khi giơ tay vẫy (wave/greeting), cánh tay đi ra từ dưới lọn tóc ở vai; tóc kết thúc trên tay, không có đoạn nào chui xuống dưới tay.
- Váy đặt cao, lộ thắt lưng nâu khoá vàng giữa hai vạt áo, phần váy dưới vạt áo ngắn, lộ đùi.

Tóc phủ vùng ngực giữa: v8 25.3% → v10 17.3%. Phần còn lại là tóc rủ qua vai, giống tham chiếu.

Các bản trung gian trong `backups/`:

| File | Nội dung |
|---|---|
| `asa_v10_hardtips_20261110-1518.cmo3` | đuôi lọn cắt cứng |
| `asa_v10_tipfeather1_20261110-1536.cmo3` | chỉ làm mờ phần dưới vai |
| `asa_v10_hairbehind_20261110-1557.cmo3` (+ `export_v10_hairbehind_20261110-1557/`) | tóc dài sau lưng hoàn toàn, váy thấp như v8 |
| `asa_v10_hairfront_skirt_20261110-1835.cmo3` (+ `export_v10_hairfront_skirt_20261110-1835/`) | tóc dài phủ ngực như v8, váy cạp cao |
| `asa_v10_sidefront_20261110-1924.cmo3` (+ `export_v10_sidefront_20261110-1924/`) | tóc dài vẽ đè lên tay áo (bị xuyên tay khi vẫy) |
| `asa_v10_locks_20261110-2027.cmo3` (+ `export_v10_locks_20261110-2027/`) | tóc dài sau lưng, hai lọn trước cắt từ tóc (đuôi lọn tối, nhìn như bị cắt) |

## Vì sao bản v10 đầu bị lỗi rig

Mình tái hiện được lỗi bằng action `trial` (`qa/v10/editor_logs/trial-result.txt`, `qa/v10/editor_renders/v10_trial_copy_only.png`):

1. **Mesh mới tàng hình.** Mesh gốc dùng UV theo atlas (`TEXTURE_ATLAS_REGION`), còn plugin cũ bind mesh mới vào *model image* nhưng vẫn giữ UV atlas, nên lấy nhầm vùng ảnh trong suốt. Vì vậy mái và lọn trước biến mất.
2. **Sai hệ toạ độ.**
   - Mesh tóc sau mang toạ độ của Face Rotation, trong khi đã gắn làm con của warp (con của warp phải dùng toạ độ 0..1).
   - Lưới warp dùng toạ độ của Face Rotation, trong khi cha của nó là rotation deformer (con của rotation phải dùng offset pixel tính từ tâm xoay).
3. **Thứ tự vẽ sai.** Mọi mesh đều có drawOrder 500, và tóc trước mới nằm cuối thứ tự trong part. Action sửa thứ tự chưa bao giờ được chạy.
4. **Keyform mặc định không ghi được.** Turboism từ chối ghi đè keyform mặc định.
5. **Vai áo lộ ra.** Đưa tóc ra sau thì lộ vai áo và viền kem chưa từng được vẽ.

## Thay đổi trong model

**Tóc phủ vai** (plugin `source/turboism_plugin`, action `1 Build v10 hair drape`):

- **Vì sao bỏ cách cắt tóc:** trong art gốc các sợi tóc chảy chéo từ đầu ra ngoài qua vai. Mọi đường cắt (lọn trước / tóc sau, hay cắt dọc theo đường may tay áo) đều cắt ngang sợi tóc, nên đuôi lọn thành mảng tối cụt và tóc trông như bị đứt. Đó là lỗi "thiếu tự nhiên và lỗi rig" của các bản trước.
- **Cách mới:** giữ nguyên `18_hair_front` của v8 thành **một mesh liền** (chia lưới 1 lần: 116 → 399 đỉnh), chỉ **co dọc phần dưới vai**:
  - Trên y = −10 (local Face Rotation) giữ nguyên; qua một đoạn chuyển mượt 30 px rồi co còn 69%.
  - Đuôi tóc từ y = +169 lên +118, ngang cúc áo đầu, đúng chiều dài tóc trong tham chiếu.
  - Không vẽ lại hay cắt pixel nào: đuôi nhọn, sóng tóc và màu hồng đều là art gốc, chỉ ngắn lại.
- **Keyform v8** (HairFront/Side/Tip, 26 keyform) được chép qua cùng phép chia lưới và phép co, nên tóc vẫn lắc như v8.
- **Lắc riêng trái/phải** (physics `Hair back L/R`):
  `Face Rotation` → `Hair Front Sway Warp` (8×16) → `Hair Front Tip Warp` (8×16) → `18_hair_front`.
  - Sway Warp bind `ParamHairBackL/R`: chỉ uốn phần dưới vai, đầu tóc lệch tối đa 14 px. Cột bên trái đường ngôi theo L, bên phải theo R.
  - Tip Warp bind `ParamHairBackTipL/R`: uốn từ y = +45, lệch thêm tối đa 9 px.
  - Mỗi warp có 3×3 keyform. Phần tóc trên vai đứng yên khi lắc (đo được 0.000 px), nên tóc không bị kéo khỏi đầu.
- **Tham số mới (thêm, không đổi tham số cũ):** `ParamHairBackL`, `ParamHairBackR`, `ParamHairBackTipL`, `ParamHairBackTipR`, đều trong khoảng −1..1, mặc định 0.
- **Thứ tự vẽ** (đặt trên mọi keyform):

  | Draw order | Mesh |
  |---|---|
  | 497 | `01_hair_back` |
  | 499 | `28_thigh_extension` |
  | 500 | thân, tay, mặt, váy, chân |
  | 501 | `26_shoulder_fill`, `27_skirt_front_panel`, má hồng |
  | 503 | `18_hair_front` |
  | 504 | `19_blossom_clip`, `17_ribbon` |

  Má hồng giờ nằm dưới tóc (v8 thì nằm trên).

**Asset mới `26_shoulder_fill`** (action `2 Add shoulder fill`, script `source/v10_tools/make_shoulder_fill.py`, file `source/v10_assets/26_shoulder_fill.png`):

- Là phần vai áo len, tạo bằng cách lật texture len thật ngay dưới đỉnh tay lên trên, che theo đường vai vẽ tay, tô bóng, thêm viền và làm mờ dần vào len thật.
- Layer thân gốc bị cắt phẳng ở đỉnh vai. Giờ tóc phủ vai nên lớp này phần lớn bị che, nhưng vẫn giữ để chỗ đó không lộ khi tóc lắc.
- Nằm trong warp `Breath` (đi theo thân), không đụng tới vùng cổ áo.
- Không sửa pixel của layer cũ.
- Lớp lấp thử nghiệm đầu tiên để lại một model image mồ côi trong atlas, chỉ chiếm chỗ trên trang texture, không ảnh hưởng gì.

**Váy cạp cao** (action `5 Skirt high waist`, script `source/v10_tools/make_skirt_assets.py`):

- Layer váy gốc **vốn đã có** thắt lưng nâu khoá vàng như tham chiếu; v8 đặt váy thấp nên vạt áo che mất.
- Thêm warp `Skirt Lift` (lưới đơn vị dịch lên) giữa `Lower Body Warp` và `03_skirt`: váy nâng **105 px** (gấu 738 → 633), keyform váy giữ nguyên.
- `27_skirt_front_panel` (mới):
  - Lấy chính pixel váy sau khi nâng, cắt theo khe hở giữa hai nẹp áo, thêm bóng tiếp xúc nhẹ ở mép nẹp.
  - Vẽ trên thân, đi theo warp `Breath`.
  - Dưới vạt áo, lớp này trùng khít với váy thật.
- `28_thigh_extension` (mới): layer chân bị cắt phẳng ở y = 626, nên kéo dài phần đùi lên tới y = 560 phía sau váy, để gấu váy có nhấc lên cũng không lộ chỗ cắt.
- Ảnh nguồn render riêng từng layer: `source/v10_assets/layer_*.png` (action `6 Render layers`).

## Motion (`source/animation_tools/build-motion-v10.py`)

- Sinh lại cả 11 clip, lấy mẫu dày 30 fps với 42 curve mỗi clip:
  - Tư thế chính dùng spline monotone; overshoot và moving hold được đặt bằng key tường minh.
  - Thêm vi chuyển động 0.18–0.5 Hz.
  - Lệch pha theo chuỗi: mắt đi trước đầu 0.1 s; thân, vai, khuỷu, cổ tay theo sau 0.1–0.3 s.
  - Tóc, nơ, kẹp hoa và váy dùng lò xo giảm chấn theo vận tốc đầu và thân. Đuôi tóc sau trễ hơn gốc 0.17–0.30 s.
- Thời lượng đúng theo plan. Idle loop kín (mô phỏng 3 chu kỳ, lấy chu kỳ cuối). Các clip reaction có `Loop=false` và hai đầu về đúng neutral.
- **Biên độ lớn nhất:**

  | Clip | Yaw đầu | Gật | Nghiêng |
  |---|---|---|---|
  | idle_01 | 8.4° | – | – |
  | idle_02 | 11.7° | – | 8.4° |
  | look_L/R | 12° | – | – |
  | nod | – | −12° | – |

  - Thân: yaw ≤ 6.2°, roll ≤ 3.5°.
  - Dồn trọng tâm ≤ 0.60, đầu gối tự do ≤ 0.50, cổ tay ≤ 0.40.
- **Khác plan:** tay dao động trong ±0.12, riêng wave/greeting nâng tay trái tới 0.74 giống v8, vì giới hạn ±0.12 thì không vẫy được.
- Cập nhật `FadeIn/FadeOut` trong `Asa.model3.json`: Idle 0.5; reaction 0.18–0.24; Blink 0.025. Tên nhóm, expression và HitAreas giữ nguyên.

## Physics (`source/animation_tools/build-physics-v10.py`)

- Giữ nguyên 5 nhóm của v8, thêm hai chuỗi 3 đỉnh `Hair back L/R`:
  - Input: AngleX 50, AngleZ 25, BodyAngleX 25.
  - Output: đỉnh 1 → `ParamHairBackL/R`, đỉnh 2 → `ParamHairBackTipL/R`.
  - Hai bên L/R lệch nhau một chút về độ linh động và bán kính, để không đung đưa đồng bộ.
- **Khác plan:**
  - Scale 4.3–5.4 thay vì 0.06–0.11: output kiểu Angle tính bằng radian, nên scale 0.06 cho ra dưới 0.01.
  - Weight 30, để curve trong motion vẫn là chính và physics cộng thêm phản ứng.

## Kết quả kiểm tra

| Hạng mục | Kết quả | Tệp |
|---|---|---|
| 11 motion: JSON/Meta, thời gian tăng dần, không NaN, trong phạm vi + giới hạn, endpoint neutral, loop seam (giá trị + độ dốc), độ trễ tip, 121 cặp chuyển tiếp cùng tập tham số | **PASS** | `qa/v10/motion_validation.txt` |
| Physics (port thuật toán CubismPhysics): idle 10 s, look, wave, blink; output ≤ 0.71 (< 0.8); input bậc AngleX 0→12 tắt hẳn; blink không giật | **PASS** | `qa/v10/physics_validation.txt` |
| Đường nối tóc | không còn: tóc trước là một mesh liền | `qa/v10/editor_logs/hair-result.txt` |
| Tóc trên vai khi lắc L/R/Tip mạnh nhất (±1) | **0.000 px**; đuôi tóc lệch tối đa 21.8 px | `qa/v10/editor_logs/verify-result.txt` |
| Tư thế cực hạn: đầu ±30° (X/Y/Z), thân ±10° (X/Z), tóc ±1, giơ tay 0.75 | không hở, không rách (xem ảnh) | `qa/v10/editor_renders/v10_pose_*.png` |
| Tay giơ lên khi vẫy | tay đi ra từ dưới tóc ở vai, không xuyên | `qa/v10/locks_vs_drape.png`, `qa/v10/v10_wave.gif` |
| Chân khi chạy tham số tóc | 0.0000 px | như trên |
| Tóc vẽ trước thân trên vùng ngực giữa | v8 25.3% → v10 17.3% | `qa/v10/chest_coverage.txt` |
| So với hình tham chiếu | tóc phủ vai, đuôi hồng ngang cúc đầu, thắt lưng, váy ngắn | `qa/v10/reference_vs_v8_vs_v10.png` |
| Hình ảnh: tư thế neutral, yaw ±12, 3/4, gật, ngẩng, nghiêng, lắc tóc tối đa, so với reference | xem | `qa/v10/v10_pose_sheet.png` |
| GIF idle_01, idle_02, wave, greeting, look_L/R; contact sheet đủ 11 clip | xem | `qa/v10/*.gif`, `qa/v10/v10_contact_sheet.png` |
| Viewer 5.3.04 nạp gói export (23:56:08) và phát motion Wave có physics | đã xem | `qa/v10/viewer_5304_wave.jpg` |

GIF và contact sheet do Editor render qua Turboism. Khung hình đã gồm physics, tính bằng bản port Python, nên **không phải** ảnh quay từ Viewer.

## Còn chưa đạt hoặc chưa kiểm

- **Viewer:** chỉ mở và phát thử clip Wave. Chưa quay video trong Viewer, chưa xem đủ 11 clip.
- `qa/v10/frames_hardtips/`, `frames_tipfeather1/`, `frames_hairbehind/`, `frames_hairfront/`, `frames_sidefront/`, `frames_locks/` là khung render của các bản trung gian (mỗi bộ khoảng 77 MB), có thể xoá.
- Phần tóc dưới vai bị co dọc còn 69%, nên sóng tóc ở đó dày hơn art gốc một chút.
- Khi nghiêng đầu (AngleZ) cả khối tóc xoay theo đầu như ở v8, vì tóc vẫn gắn vào `Face Rotation`.
- Khi tay giơ lên, tóc phủ lên gốc tay ở vai. Tóc không có keyform theo tay, nên không bị tay đẩy lên.
- Thắt lưng thấp hơn tham chiếu khoảng 30 px; khe hở áo len của Asa hẹp hơn tham chiếu (áo trong art Asa gần như cài kín), nên chỉ thấy phần giữa thắt lưng và khoá.
- `ParamBrowLX/RX`, `ParamBrowLForm/RForm` và các tham số helper cũ vẫn chưa bind như ở v8.

## Dựng lại

1. Mở Cubism bằng runtime Turboism của dự án: `output/asa/tools/turboism-0.67.4/launch-cubism-turboism.ps1 -CubismRoot "D:\Apps\Live2D Cubism 5.3"`. Runtime này chạy Java 17, nên plugin build với `--release 17`.
2. Build plugin: `bash output/asa/tools/asa-v10/build.sh`, rồi khởi động lại Cubism. Plugin không hot-reload.
3. Mở `asa_hair_v8/asa.cmo3` (bản copy), chạy menu **Asa v10** → `1 Build v10 hair drape` → `2 Add shoulder fill` → `6 Render layers` → chạy `python source/v10_tools/make_skirt_assets.py <state>/layer_skirt.png <state>/layer_legs.png source/v10_assets` → `5 Skirt high waist` → `3 Verify v10 hair`, rồi lưu.
   - Scheduler của Turboism báo action dài là quá giờ. Giữa các action nên đợi khoảng 45 s, nếu không sẽ bị ngắt mạch.
4. File → Export For Runtime → moc3 vào `export/`, và chọn **No** khi Editor hỏi có ghi đè `asa.model3.json` không.
5. `python source/animation_tools/build-motion-v10.py export/motions`
6. `python source/animation_tools/validate-motion-v10.py export/motions qa/v10/motion_validation.txt`
7. `python source/animation_tools/build-physics-v10.py ../asa_hair_v8/export/asa.physics3.json export/asa.physics3.json export/motions qa/v10/physics_validation.txt`
8. Media QA:
   - `python source/v10_tools/make_qa_frames.py export qa/v10/frames`
   - Chạy action `4 Render QA frames`, mỗi lượt 150 khung rồi khởi động lại Cubism, vì `renderPixels` rò bộ nhớ.
   - `python source/v10_tools/make_qa_media.py qa/v10 <plugin_state_dir> source/asa_reference_sheet.png`

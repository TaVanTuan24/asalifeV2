# Asa v13: tóc D (2026-12-07)

Dựng từ `../asa_hair_v10/asa.cmo3`. Bản nguồn v10 được sao lưu ở `backups/asa_v10_source_20261207.cmo3`. Không sửa asset Android, không build lại APK.

Cách xem: mở `export/Asa.model3.json` trong Cubism Viewer 5.3.04.
- MOC3 xuất lúc **2026/12/07 23:55** bằng exporter gốc của Editor: SDK 5.0, tâm 0.5/0.5, atlas 2048. Khi Editor hỏi có ghi đè model3.json không, đã chọn No.
- Model nguồn `asa.cmo3` lưu lúc 23:43:37.

## Thay đổi so với v10

- Mesh `18_hair_front` được dựng lại từ ảnh tóc `gen2/hair_D.png`, bản Codex vẽ lại theo tóc lệch của `live2d/asa_front_master.jpg`; người dùng đã duyệt bản này.
  - Ảnh: `rig/assets/18_hair_front_v13.png`. Lưới 14 px, 410 đỉnh, 652 tam giác, draw order 503.
  - Mesh vẫn dùng warp cũ (Hair Front Sway, rồi Hair Front Tip). 26 keyform HairFront/Side/Tip được chuyển từ mesh cũ bằng nội suy IDW 8 đỉnh gần nhất.
- Tóc ngoài cùng bên trái màn hình (chỗ đè lên tay phải của Asa) đã được tách sang mesh `18_hair_left_back` ở draw order 499, tức là sau thân áo, tay và cổ. Lọn nhỏ trước ngực vẫn ở `18_hair_front` (503). Việc tách theo yêu cầu ngày 2026-12-08.
  - Script `rig/split_left_hair.py` dùng hai đường chia. Đường thứ nhất cắt ngang ở y=190, chỗ tóc nằm trên nền trống. Đường thứ hai chia cụm ngoài với lọn ngực, chạy dọc theo hướng sợi tóc từ (379,190) qua (367,226) đến x=350; mép lớp trước được làm mềm 2 px.
  - Hai mesh dùng chung lưới 23x27 của mesh trước khi tách, mỗi đỉnh mang đúng keyform cũ, nên chỗ nối không hở khi tóc chuyển động.
  - Bản sao lưu: `backups/asa_v13_before_split_20261208.cmo3` (trước khi tách) và `backups/asa_v13_split_allleft_20261208.cmo3` (bản thử đưa cả lọn ngực ra sau, người dùng không chọn).
- Đã xoá `01_hair_back`, vì phần đuôi hồng của nó lộ ra hai bên tóc mới.
- Motion, physics và expression chép nguyên từ v10, do tham số không đổi (58 ID giống hệt).

## QA (`qa/`)

| File | Nội dung |
|---|---|
| `v13_before_after.png` | tham chiếu, v13 trước khi tách và v13 sau khi tách |
| `v13_left_hair_closeup.png` | cận cảnh vai trái trước và sau khi tách |
| `v13_pose_sheet.png` | 23 tư thế: quay đầu, người, tham số tóc, giơ tay; đều OK (`editor_logs/verify-result.txt`) |
| `v13_wave.gif`, `v13_idle_02.gif` | khung hình render trong Editor sau khi tách (`frames/`: wave, happy, tap, và cứ 3 khung lấy 1 của idle_02) |
| `v13_export_texture_preview.png` | atlas đã xuất |

Giới hạn đã biết:
- Đáy mesh tóc mới vượt nhẹ khỏi lưới warp Tip (y tới 1.065), nên ở đó warp ngoại suy.
- Atlas vẫn còn ảnh tóc v10 không dùng.
- Chưa kiểm tra gói export trong Cubism Viewer.

## Dựng lại

1. Plugin `source/plugin` (local.asa.v13): `bash build.sh`, rồi khởi động Cubism bằng Turboism.
2. Menu "Asa v13": "1 Rebuild front hair", "3 Remove old back hair", rồi `python rig/split_left_hair.py` và "6 Split hair", sau đó "2 Verify and render poses". Lưu bằng Ctrl+S trước khi render; sau đợt render khung hình, Editor thường bị đứng.
3. File → Export For Runtime → Export as moc3 file, vào `export/`, chọn No khi được hỏi ghi đè model3.json.

Công cụ ảnh nằm ở `source/tools`: căn ảnh (`align.py`), tách lớp tóc (`build_hair_layer.py`), ghép bảng tư thế (`pose_sheet.py`).

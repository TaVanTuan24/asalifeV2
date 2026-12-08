# Asa v12: đồng phục Xanh SM

Dựng từ `asa_hair_v10/asa.cmo3` (bản tóc phủ vai). Mặt, tóc, rig, motion và physics giữ nguyên như v10. Chỉ đổi áo, và thêm hai motion Talk/WakeUp lấy từ `asa_v11`. Thư mục v8, v10, `asa_v11`, asset Android và APK không bị đụng tới.

**Cách xem:** mở `export/Asa.model3.json` trong Cubism Viewer 5.3.04. MOC3 xuất lúc **2026/11/17 22:33:56** bằng exporter gốc của Editor (SDK 5.0, tâm 0.5/0.5, atlas 2048). Model nguồn `asa.cmo3` lưu lúc 22:31:44.

Bản trước, khi chữ ở cả hai tay còn đọc từ trên xuống: `backups/asa_v12_text_down_20261117-2207.cmo3` và `backups/export_v12_text_down_20261117-2207/`.

So sánh với 2 ảnh mẫu: `qa/v12/uniform_vs_v12.png`.

## Tóc v13 (2026-12-08)

Tóc được thay bằng bản v13 (`../asa_hair_v13`): cụm tóc ngoài cùng bên trái nằm sau tay, lọn trước ngực vẫn ở phía trước. Cách làm giống 9 bộ trong `../asa_outfits`:
- Action **Asa v13 → 7 Apply v13 hair to outfit** dựng `18_hair_front` (503) và `18_hair_left_back` (499), rồi xoá tóc cũ và `01_hair_back`. Ảnh QA: `qa/hair_v13_neutral.png` và `qa/hair_v13_ArmRp100.png`; hai ảnh này chụp trước khi sửa lớp vai.
- Tóc hẹp hơn để lộ vệt sáng ở mép dưới `26_shoulder_fill`. `source/v12_assets/26_shoulder_fill.png` đã được xử lý bằng `match_shoulder_fill` của `../asa_outfits/_tools/make_outfits.py`. Sau đó nó được nạp lại qua **Asa Outfit → 2 Apply outfit step**, dùng tạm `outfit.tsv` và `source/assets/` (đã xoá sau khi dùng).
- Verify: 12 tư thế đều OK (`qa/pose_*.png`, `qa/v13_hair_pose_sheet.png`). MOC3 xuất lúc 08:34; `validate_package` báo 0 lỗi. `Asa.model3.json`, motion và physics giữ nguyên.
- Bản sao lưu: `backups/asa_before_hair_v13_20261208.cmo3`, `backups/export_before_hair_v13_20261208/`, `backups/26_shoulder_fill_before_match_20261208.png`.
- Đã chép `asa.moc3`, `asa.2048/` và `asa.cdi3.json` vào `androidApp/src/main/assets/live2d/asa_xanhsm/`.

## Áo mới

| Phần | Trước (v10) | v12 |
|---|---|---|
| Áo ngoài | cardigan len hồng, nẹp kem, cúc nâu, nơ ở túi | áo khoác gió xanh ngọc mở phía trước, khoá kéo đen ở mép, khoá túi xiên |
| Bo gấu, bo tay | len hồng | đen |
| Ngực áo khoác | – | logo chim chữ V trắng, viền cam |
| Tay áo | – | chữ "XANH" trắng + "SM" vàng dọc cẳng tay; như ảnh mẫu, tay trái màn hình đọc từ trên xuống, tay phải màn hình đọc từ dưới lên |
| Áo trong | áo len cổ lọ kem | polo xanh nhạt, nẹp 2 cúc trắng |
| Cổ | cổ lọ | cổ polo 2 vạt có sọc trắng; lộ da cổ ở giữa |
| Sau cổ | – | mũ trùm vàng mù tạt (lót mũ áo khoác) |

Dây chuyền hoa anh đào, váy kẻ có thắt lưng, tất và giày giữ nguyên. Polo sơ vin vào váy, nên thắt lưng vẫn lộ giữa hai vạt áo.

## Cách làm

1. **Ảnh nguồn:** action `1 Render outfit sources` render riêng từng mesh áo ở tư thế neutral, khung 864×1152 (canvas 1:1), vào `source/v12_assets/src/`.
   - Hai mảnh tay áo xoè dùng khi vẫy (`22_cuff_L_join`, `23_sleeve_L_open`) được render ở `ParamPalmL = 1`.
2. **Vẽ áo:** `source/v12_tools/make_xanhsm_outfit.py` (chỉ dùng Pillow).
   - Giữ nếp gấp cũ: lấy độ sáng của layer cũ, tính trung bình theo từng vùng. Rãnh len, viền, nơ và cúc được bỏ khỏi phép tính trung bình nên vải trông phẳng. Sau đó map lên dải 3 màu (xanh ngọc / xanh polo / đen / vàng).
   - Vùng áo đo bằng toạ độ trên ảnh nguồn: nẹp trái/phải, khe áo, đường gấu, đường bo tay.
   - Logo vẽ bằng đường bezier. Chữ dùng font Bahnschrift Bold, xoay theo trục cẳng tay và nhân với bóng vải.
   - Script tự kiểm: mọi ảnh đúng kích thước canvas, bàn tay không đổi pixel nào.
   - Xem trước không cần Cubism: `source/v12_tools/preview_outfit.py`.
3. **Thay texture:** plugin `source/turboism_plugin` (bản cài ở `output/asa/tools/asa-v12`), action `2 Apply Xanh SM outfit`.
   - Turboism chỉ gắn được ảnh mới vào mesh mới tạo, nằm ngoài deformer và không có extension của Editor. Vì vậy mỗi mesh áo được **tạo lại**: cùng tam giác, cùng deformer cha, cùng tham số bind, chép mọi keyform (vị trí và draw order), rồi xoá mesh cũ.
   - Toạ độ texture của mesh mới là vị trí canvas của mesh cũ ở tư thế vẽ, nên mỗi tam giác lấy đúng phần ảnh nó từng hiển thị.
   - Mesh mới được nối vào cuối danh sách cùng draw order, nên tạo theo thứ tự trên xuống: mặt/cổ, tay trái, tay phải, thân, rồi hai mảnh tay áo xoè. Váy và chân hạ xuống draw order 499 để vẫn nằm dưới thân áo.
   - Mỗi lần chạy action chỉ làm **một bước**, và lưu sau mỗi bước. Chạy hết trong một lần thì Editor kẹt "Texture Loading" nhiều phút và không lưu được. Bước cuối thêm `29_jacket_hood` (draw order 498, sau cổ) và `30_polo_collar` (502, dưới tóc 503).
4. **Chữ tay phải:** action `5 Refresh right-sleeve text` tạo lại `05_arm_L` và `23_sleeve_L_open` với chữ đọc từ dưới lên, mỗi lần chạy một mesh.
   - Bản copy mới nằm cuối danh sách draw order 500, tức là sau thân áo. Vì vậy `05_arm_L` chuyển lên 501: trên thân áo, nhưng vẫn dưới các mesh 501 cũ hơn (lớp vai, bàn tay xoè).
   - `23_sleeve_L_open` giữ 500, vẫn nằm sau thân như ở v10.
   - Khi dựng lại từ đầu, ảnh đã có sẵn chữ đúng chiều, nên không cần bước này.
5. **Export:** chép gói `asa_hair_v10/export`, export moc3 đè lên. Thêm `talk.motion3.json`, `wake_up.motion3.json` và hai nhóm `Talk`, `WakeUp` từ `asa_v11`.

**ID mesh:** các mesh áo có ID mới (ví dụ `ArtMesh07FaceNeckV12` thay cho `ArtMesh11`). Không file nào trong gói hay trong app tham chiếu ID mesh: HitAreas rỗng, motion/expression/physics chỉ dùng ID tham số.

## Kiểm tra

| Hạng mục | Kết quả | Tệp |
|---|---|---|
| Rig không đổi: đỉnh mesh mới so với mesh cũ qua các tư thế đầu, thân, khuỷu, xoè tay | **0.0000 px** ở cả 7 mesh và 2 lần tạo lại tay áo | `qa/v12/editor_logs/outfit-result.txt`, `sleeves-result.txt` |
| Clipping mask trỏ tới mesh đã xoá | 0 | `qa/v12/editor_logs/verify-result.txt` |
| Atlas | `APPLIED`, mọi mesh mới là `TEXTURE_ATLAS_REGION` | như trên |
| Tư thế cực hạn: đầu ±30° (X/Y/Z), thân ±10°, thở, giơ tay, gập khuỷu, xoè tay | không lộ màu hồng cũ, lớp vẽ đúng | `qa/v12/editor_renders/v12_pose_*.png` |
| Package (`validate_package.py`) | 0 lỗi, 0 cảnh báo | – |
| 11 motion cũ và physics | trùng byte với v10 (đã PASS ở v10) | – |
| Talk/WakeUp | trùng byte với `asa_v11` | – |
| Khung QA 13 clip + 9 tư thế (473 khung, có physics) | xem | `qa/v12/v12_contact_sheet.png`, `qa/v12/v12_pose_sheet.png`, `qa/v12/*.gif` |
| Viewer 5.3.04 nạp gói và phát Talk | đã xem (bản 22:07:51) | `qa/v12/viewer_5304_talk.jpg` |
| Viewer 5.3.04 nạp bản cuối 22:33:56 | đã xem, chữ tay phải đọc từ dưới lên | `qa/v12/viewer_5304_neutral.jpg` |

## Giới hạn

- Dáng áo vẫn là dáng cardigan cũ (rộng, tay phồng, gấu dài). Mũ trùm chỉ lộ chút ở hai bên cổ vì tóc che.
- Logo và chữ là bản vẽ lại gần giống, không phải file logo gốc. Logo ngực đặt thấp hơn ảnh mẫu, ngay dưới đuôi tóc. Nếu phát hành app công khai, logo thương hiệu thật có thể cần xin phép.
- Không có dải xám ở vai như ảnh mẫu, vì vùng đó bị tóc che.
- Atlas còn giữ chỗ của 9 ảnh cũ: 7 ảnh áo len và 2 ảnh tay áo có chữ đọc từ trên xuống. Turboism bắt mọi texture đã cấp phải có chỗ trên atlas. Chúng chỉ chiếm chỗ trên trang texture, không hiển thị.
- `22_cuff_L_join` bị ẩn trong Editor và không được export (cài đặt "Export hidden ArtMeshes" tắt), giống v10.
- Viewer mới phát thử Talk (ở bản trước khi sửa chữ) và mở bản cuối ở tư thế neutral. Các clip khác chỉ xem qua khung render trong Editor.

## Dựng lại

1. Mở Cubism bằng runtime Turboism: `output/asa/tools/turboism-0.67.4/launch-cubism-turboism.ps1 -CubismRoot "D:\Apps\Live2D Cubism 5.3"`.
2. Build plugin: `bash output/asa/tools/asa-v12/build.sh`, rồi khởi động lại Cubism.
3. Chép `asa_hair_v10/asa.cmo3` thành `asa.cmo3` ở đây, mở trong Cubism, chạy menu **Asa v12** → `1 Render outfit sources`, rồi chép `<state>/src_*.png` và `v12_before_*.png` vào `source/v12_assets/src/`.
4. `python source/v12_tools/make_xanhsm_outfit.py source/v12_assets`
5. Chạy `2 Apply Xanh SM outfit` **8 lần**, lưu sau mỗi lần, cho tới khi log ghi `DONE outfit applied`.
6. File → Export For Runtime → moc3 vào `export/` (bỏ chọn "Export UserData file"), chọn **No** khi hỏi ghi đè `Asa.model3.json`.
7. QA:
   - `python source/v12_tools/make_qa_frames.py export qa/v12/frames`
   - Chạy `4 Render QA frames`, mỗi lượt 150 khung, khởi động lại Cubism giữa các lượt.
   - `python source/v12_tools/make_qa_media.py qa/v12 <state> ../asa_hair_v10/source/asa_reference_sheet.png`
   - `<state>` = `output/asa/tools/turboism-0.67.4/state/local.asa.v12`.

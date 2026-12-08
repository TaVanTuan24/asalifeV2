# Asa: các bộ trang phục, mỗi bộ một model Live2D

8 bộ đầu chỉ đổi trang phục. Bộ thứ 9 `yukata` đổi cả dáng và motion, xem mục [Yukata](#yukata-bộ-thứ-9).

Mỗi thư mục là một model riêng, dựng từ `asa_hair_v10/asa.cmo3` (bản tóc phủ vai):

```
office  pajama  beret_glasses  hoodie  school  tet  christmas  sport
```

- Mặt, tóc, rig, motion và physics giống hệt bản Xanh SM v12.
- Mỗi gói có 13 motion: 11 motion của v10, cộng Talk/WakeUp.
- `motions/`, `Asa.physics3.json` và `Asa.model3.json` trùng byte với `asa_v12_xanhsm/export`. Riêng `yukata` có motion, fade và physics gấu áo của riêng nó.
- Không đụng tới thư mục v8, v10, `asa_v11` hay `asa_v12_xanhsm`. Ngày 2026-12-08, `asa.moc3`, `asa.2048/` và `asa.cdi3.json` của 9 bộ được chép vào `androidApp/src/main/assets/live2d/asa_<bộ>/`; `Asa.model3.json`, motion và physics trong app giữ nguyên.

**Cách xem:** mở `<bộ>/export/Asa.model3.json` trong Cubism Viewer 5.3.04. Ảnh tổng hợp cả 8 bộ: `_qa/outfits_overview.png`.

## Tóc v13 (2026-12-08)

Cả 9 bộ đều dùng tóc v13 (`../asa_hair_v13`): bản tóc D đã duyệt, với cụm tóc ngoài cùng bên trái nằm sau tay.
- Action **Asa v13 → 7 Apply v13 hair to outfit** dựng hai mesh từ `asa_hair_v13/rig/assets/split.tsv`: `18_hair_front` (503) và `18_hair_left_back` (499). Sau đó nó xoá mesh tóc cũ và `01_hair_back`, rồi render `<bộ>/qa/hair_v13_neutral.png` và `hair_v13_ArmRp100.png`.
- Tóc v13 hẹp hơn nên để lộ mép dưới của `26_shoulder_fill`, tạo thành một vệt sáng ngang trên vai. Mép này được vẽ phẳng và mờ dần. Hàm `match_shoulder_fill` (trong `make_outfits.py`, `make_yukata.py` cũng gọi nó) chép điểm ảnh của thân áo và tay vào lớp vai, theo đúng thứ tự vẽ. Alpha được co lại 4 px rồi làm mềm, để viền thân áo và đầu tay không bị chép theo. Sau đó dùng `unmark` rồi `retexture 26_shoulder_fill` để nạp lại texture vai cho 8 bộ có lớp vai riêng; `beret_glasses` giữ lớp vai v10. So sánh trước và sau: `_qa/shoulder_fix_before_after.png`.
- Bản sao lưu: `<bộ>/backups/asa_before_hair_v13_20261208.cmo3`, `export_before_hair_v13_20261208/` và `26_shoulder_fill_before_match_20261208.png`.
- Đã chạy Verify cho cả 9 bộ (12 tư thế, tất cả OK). MOC3 xuất lúc 01:05–01:39; `validate_package` báo 0 lỗi.

## Các bộ

| Bộ | Thay đổi | Mesh mới |
|---|---|---|
| `office` | cardigan hồng đất trơn, nẹp và cổ tay kem, cúc vàng; áo trong kem có cổ; váy nâu trơn | cổ áo |
| `pajama` | áo pijama trắng kem cài cúc, viền hồng; bỏ váy; quần dài hồng; dép bông thay tất và giày | cổ áo, mảnh hông nối quần |
| `beret_glasses` | giữ nguyên bộ đồ v10 | kính tròn, mũ nồi hồng |
| `hoodie` | hoodie hồng kín thân, túi kangaroo, bo gấu và bo tay dệt; bỏ mảnh thắt lưng ở giữa | mũ trùm sau cổ, cổ tròn có dây rút |
| `school` | blazer navy có huy hiệu tự vẽ, cúc vàng; sơ mi trắng; váy kẻ navy | cổ sơ mi có nơ đỏ |
| `tet` | cardigan len đỏ hoa mai vàng, nẹp và bo tay vàng, nơ và cúc vàng | – |
| `christmas` | cardigan len đỏ, viền lông trắng, nơ xanh lá | mũ Noel |
| `sport` | áo khoác thể thao tím lavender, sọc trắng dọc tay, chữ "ASA" ở ngực; áo phông trắng | mũ trùm, cổ áo phông |

Logo và chữ đều tự vẽ: "ASA" và huy hiệu trường. Không bộ nào dùng logo thương hiệu thật.

## Cấu trúc

```
asa_outfits/
  _tools/make_outfits.py   vẽ texture + ghi outfit.tsv cho từng bộ (Pillow)
  _tools/make_yukata.py, yukata_from_gen.py, build_motion_yukata.py, yukata_qa.py   riêng cho bộ yukata
  _gen/                    ảnh đầu vào, prompt và ảnh Codex vẽ lại áo dài và chân yukata
  _tools/pose_sheet.py     <bộ>/qa/pose_sheet.png (6 tư thế)
  _tools/overview.py       _qa/outfits_overview.png
  _src/                    ảnh render riêng từng mesh của v10 (nguồn vẽ chung)
  _current.txt             bộ mà plugin dùng khi không đọc được đường dẫn file đang mở
  <bộ>/asa.cmo3            model nguồn
  <bộ>/outfit.tsv          danh sách bước plugin chạy
  <bộ>/source/assets/      texture mới (kích thước canvas 864×1152)
  <bộ>/export/             gói runtime
  <bộ>/qa/                 12 ảnh tư thế, verify-result.txt, pose_sheet.png
```

Plugin Turboism: `output/asa/tools/asa-outfit`, menu **Asa Outfit**. Plugin tách ra từ plugin v12 và dùng lại cách thay texture đã kiểm chứng ở đó:
- Turboism chỉ gắn được ảnh vào mesh mới tạo, nên mỗi mesh được tạo lại với cùng tam giác, deformer cha, tham số bind và mọi keyform, rồi mesh cũ bị xoá.
- Lớp phủ (kính, mũ, cổ áo) là mesh lưới tạo từ ảnh canvas. Mesh được gắn vào deformer có sẵn, nên chuyển động theo đầu hoặc thân.

`outfit.tsv` gồm các bước:

| Bước | Tác dụng |
|---|---|
| `order <mesh> <n>` | đặt draw order ở mọi keyform (bước nhẹ) |
| `retexture <mesh> <-\|Param=giá trị>` | tạo lại mesh với texture mới, ở tư thế vẽ đã ghi; chép cả vị trí, thứ tự vẽ và độ mờ của từng keyform |
| `overlay <mesh> <png> <order> <deformer cha> <mesh tham chiếu> <nx> <ny>` | thêm lớp phủ; mesh tham chiếu phải nằm dưới đúng deformer cha |
| `follow <mesh> <png> <order> <mesh cầm> <nx> <ny> <x0,y0,x1,y1> <-\|Param:min:order> [-\|Param:v0:v1:độ] [gravity=g] [sway=Param:biên độ] [counter=Param:khoá:...] [pivot=x,y]` | mesh cứng đi theo mesh cầm (quạt, nắm tay, tamoto của yukata). Góc xoay lấy tâm ở các đỉnh nằm trong 1/4 trên của hộp: cổ tay với bàn tay, khuỷu với tay áo. `gravity` xoay ngược g lần góc xoay của mesh cầm. `sway` thêm trục con lắc (khoá −1, 0, 1; tạo tham số nếu chưa có). `counter` gắn thêm tham số của một deformer phía trên (xoay cánh tay), đo góc nó xoay mesh cầm ở từng khoá và cũng xoay ngược g lần góc đó. `pivot` đặt tâm xoay tại một điểm canvas (tư thế mặc định), điểm này đi theo mesh cầm |
| `sway <mesh> <Param> <biên độ px> <yTop>` | gắn gấu áo vào tham số con lắc (khoá −1, 0, 1) |
| `remove <mesh>` | xoá mesh |
| `unmark <mesh>` | bước nhẹ: cho phép `retexture` vẽ lại mesh đó lần nữa |
| `prune` | xoá model image đã có chỗ trên atlas mà không mesh nào dùng (ảnh của mesh đã thay hoặc xoá). Sau đó lưu (khi Cubism hỏi xoá ảnh nguồn không dùng, chọn **No**), rồi khởi động lại Cubism |
| `pack` | đặt chỗ trên atlas cho ảnh chưa có chỗ; nếu trang đầy thì xếp lại toàn bộ |

Mỗi lần áp atlas, plugin đối chiếu với danh sách texture đang được cấp: bỏ chỗ của ảnh đã thôi cấp, thêm chỗ cho ảnh còn thiếu.

Mỗi lần chạy action chỉ làm một bước nặng. Chạy nhiều bước liền thì Editor kẹt "Texture Loading".

## Kiểm tra

| Hạng mục | Kết quả |
|---|---|
| Rig không đổi khi tạo lại mesh | ≤ 0.01 px ở mọi lần retexture; lệch hơn thì plugin dừng bước đó |
| Clipping mask trỏ tới mesh đã xoá | 0 ở cả 8 bộ (`<bộ>/qa/verify-result.txt`) |
| Tư thế: đầu ±30° (X/Y/Z), thân, giơ tay, gập khuỷu, xoè tay, gối | đã xem `pose_sheet.png` của từng bộ: không lộ áo cũ, lớp phủ bám theo đầu/thân |
| `validate_package.py` | 0 lỗi, 0 cảnh báo ở cả 8 gói |

Thời điểm export moc3 (exporter gốc của Editor, SDK 5.0, atlas 2048):

| Bộ | Export |
|---|---|
| office | 2026/11/23 22:44 |
| pajama | 2026/11/23 23:11 |
| beret_glasses | 2026/11/23 23:15 |
| hoodie | 2026/11/23 23:28 |
| school | 2026/11/23 23:38 |
| tet | 2026/11/23 23:44 |
| christmas | 2026/11/23 23:51 |
| sport | 2026/11/24 00:00 |

## Giới hạn

- Dáng áo vẫn là dáng cardigan v10: rộng, tay phồng. Chỉ đổi màu, chất vải và chi tiết.
  - Hoodie còn lờ mờ đường mép nẹp cũ ở hai bên thân.
- Pajama: quần vẽ đè lên mesh chân cũ. Khi gập gối, quần uốn theo chân nhưng không có nếp vải riêng.
- Atlas giữ chỗ của các ảnh cũ không còn dùng, vì Turboism bắt mọi texture đã cấp phải có chỗ trên atlas. Chúng không hiển thị.
- ID của mesh đã tạo lại thì khác bản v10. Không file nào tham chiếu ID mesh: HitAreas rỗng; motion, expression và physics chỉ dùng ID tham số.
- Chưa render khung QA có physics cho từng motion; chưa mở từng gói trong Viewer. Chỉ kiểm tra ảnh tư thế trong Editor và chạy validator.
- `*.cmo3` bị `.gitignore` chặn, nên không commit được model nguồn.

## Dựng lại một bộ

1. Mở Cubism bằng Turboism: `output/asa/tools/turboism-0.67.4/launch-cubism-turboism.ps1 -CubismRoot "D:\Apps\Live2D Cubism 5.3"`.
2. Build plugin: `bash output/asa/tools/asa-outfit/build.sh`, rồi khởi động lại Cubism.
3. Chép `asa_hair_v10/asa.cmo3` vào `<bộ>/asa.cmo3`, và chép `asa_v12_xanhsm/export` vào `<bộ>/export`.
4. Vẽ texture và ghi bước: `py _tools/make_outfits.py <bộ>`. Ghi tên bộ vào `_current.txt`.
5. Mở `<bộ>/asa.cmo3`. Chạy **Asa Outfit → 2 Apply outfit step**, lưu sau mỗi lần, cho tới khi `output/asa/tools/turboism-0.67.4/state/local.asa.outfit/apply-result.txt` ghi `DONE outfit <bộ> applied`.
6. Chạy **3 Verify outfit** (ảnh vào `<bộ>/qa/`), rồi `py _tools/pose_sheet.py <bộ>`.
7. File → Export For Runtime → Export as moc3 vào `<bộ>/export/asa.moc3`:
   - bỏ chọn "Export UserData file";
   - chọn **No** khi hỏi ghi đè `Asa.model3.json`.
8. `py .claude/skills/live2d-visual-qa/scripts/validate_package.py <bộ>/export/Asa.model3.json`.

Nguồn vẽ `_src/` chỉ cần render lại khi model gốc v10 thay đổi: action **1 Render shared sources**.

## Yukata (bộ thứ 9)

`yukata/` là model riêng như 8 bộ trên, nhưng đổi cả dáng và hành động, không chỉ texture.

**Trang phục** (`_tools/make_yukata.py`):
- **Vải:** navy chàm, hoa anh đào hồng và trắng trôi trên dòng nước (ryusui). Hoạ tiết là một lớp chung trong không gian canvas, nên hoa liền mạch giữa tay áo, thân và áo dài, và không nhảy khi mesh tay xoè (`23_sleeve_L_open`) thay vào.
- **Cổ áo:** bắt chéo trái đè phải, đúng kiểu mặc người sống: nét dài chữ "y" đi từ vai bên phải màn hình xuống bên trái. Có viền cổ trong màu kem và khoảng da chữ V nối liền màu với cổ.
- **Obi:** hồng, gấp để lộ mặt trái đỏ hồng ở mép trên, viền chỉ vàng, hoạ tiết sóng tatewaku, dây obijime và trâm obidome hình hoa anh đào.
  - Nằm ở eo, y 390–474, hai cạnh thẳng, không loe theo dáng cardigan cũ.
  - Dưới obi có nếp gấp ohashori cao 32 px, mép hơi lượn, có bóng đổ xuống vạt áo. Nếp này vẽ trên texture áo dài nên đi theo áo dài.
  - Hạ obi và thêm ohashori làm phần thân áo dài ra, đoạn áo dài liền một mạch bắt đầu thấp hơn khoảng 70 px; bản đầu thân trông ngắn, chân trông quá dài.
- **Tay áo** (làm lại theo cách các model Live2D khác dựng tay, xem mục Tham khảo bên dưới):
  - Ống tay dài tới cổ tay. Bo len cũ thành miệng ống tay rộng, mép dưới có lớp trong tối và một đường sáng ngay trên, nên không còn khúc cẳng tay trần. Phần da lộ trong bo cũ của `22_cuff_L_join`/`23_sleeve_L_open` được tô thành lớp trong của ống tay; miệng ống tay đè lên cổ tay của bàn tay xoè như bo len ở v10.
  - **Tamoto** (mesh mới `34_tamoto_R`, `35_tamoto_L`): phần ống tay rủ, một tấm vải sau cẳng tay dài quá cổ tay.
    - Tấm vải đi theo cẳng tay, nhưng xoay ngược 0.85 lần góc xoay của tay (`gravity=0.85`), nên khi giơ tay nó vẫn rủ xuống.
    - Khi cả cánh tay dang ra (ArmL/ArmR, deformer nằm trên tay), tấm vải cũng xoay ngược 0.85 lần góc đó (`counter`). Plugin đo được ArmL 1 xoay tay −42°, ArmR 1 xoay +42°. Nhờ vậy lúc vẫy tay (ArmL 0.65) tamoto rủ thẳng dưới cánh tay, không thành ống tay loe.
    - Mép dưới hẹp hơn giữa khoảng 10 px, mép trên luồn 8 px vào dưới khuỷu, hai góc trên bo tròn: góc vuông ló ra sau khuỷu như một cái tab khi tấm vải xoay ngược với cánh tay giơ lên. Hai nếp vải bắt đầu ở khuỷu, toả ra và nhạt dần xuống gấu. Góc ngoài gấu bên cầm quạt cao hơn khoảng 6 px và tròn hơn bên kia, để hai gấu không giống hệt nhau.
    - Đung đưa theo tham số mới `ParamTamotoR`/`ParamTamotoL` (±14 px, phía dưới lệch nhiều hơn). Physics có 2 nhóm mới "Sleeve R"/"Sleeve L", lấy đầu vào từ nghiêng thân X/Z, ArmR/L và ElbowR/L; trọng số ra 100%, hệ số 2.0.
      Bản đầu chép trọng số 20% của nhóm váy. Nhưng váy còn được motion điều khiển, tamoto thì không, nên vạt tay áo gần như đứng yên (tối đa 0.005). Giờ khi giơ quạt vạt trễ khoảng 0.5, khi vẫy tay khoảng 0.8.
    - Tay trái có thêm bản sao `36_tamoto_L_open` đi theo `23_sleeve_L_open`. Cần bản này vì khi PalmL ≥ 0.5 deformer cha của `05_arm_L` ẩn cả nhánh, kéo theo `35_tamoto_L`.
- **Áo dài tới mắt cá** (mesh mới `31_yukata_robe`, dưới Lower Body Warp):
  - Texture lấy từ ảnh Codex `gpt-6.2-sol` vẽ lại trên render neutral (`_gen/`; xem mục Ảnh Codex bên dưới): nếp vải mềm, vải thu dần về gấu, hoa uốn theo nếp, gợi đầu gối, gấu có độ cong.
  - Gấu áo đung đưa theo `ParamSkirt`, biên độ 12 px. Phần dưới trễ theo đường cong, phía văng ra loe rộng hơn (bước `sway` của plugin).
  - Physics gấu áo của gói yukata nhận thêm nghiêng thân Z và chuyển trọng tâm; hệ số ra 0.085, thay cho 0.06 của v12.
  - Váy, mảnh thắt lưng giữa và mảnh đùi bị xoá.
- **Chân:** chân trần đi guốc geta gỗ quai đỏ, cũng lấy từ ảnh Codex: có ngón chân, quai kẹp giữa ngón cái và ngón trỏ. Ống chân phía trên được cắt thon dần xuống mắt cá, bỏ nơ và diềm tất cũ, nên khi gấu áo đung đưa không lộ gì lồi ra.
- **Quạt uchiwa** (mesh mới `32_uchiwa`) vẽ cá vàng, cầm ở tay trái màn hình:
  - Quạt có cùng keyform với tay (ElbowR × WristR, 21 form). Ở mỗi keyform, quạt dời theo phép đồng dạng khớp nhất với các đỉnh cổ tay của `04_arm_R`, nên luôn nằm trong tay.
  - Từ ElbowR 0.6, quạt vẽ trước tóc và xoay dựng lên (tối đa 43°), để khi giơ tay thì quạt đứng cạnh mặt. Ở 50° cán quạt dựng hơn cẳng tay, trông như cổ tay bị bẻ ngược.
  - Góc xoay lấy tâm ở cổ tay ngay miệng ống tay (`pivot=243,487`). Trước đó tâm là 2 đỉnh của bàn tay cũ, thấp hơn 20 px, nên khi giơ nắm tay văng lệch khỏi miệng ống tay khoảng 14 px.
  - **Bàn tay nắm quạt** (mesh mới `33_fan_grip`): bàn tay xoè cũ của `04_arm_R` bị cắt bỏ ở miệng ống tay. Thay vào là nắm tay do Codex `gpt-6.2-sol` vẽ (`_gen/grip/`): bốn ngón cong ôm cán tre, ngón cái đè lên, cán đi xuyên qua nắm tay.
    - Mesh này vẽ trước quạt và có đúng phép dời của quạt, nên ngón tay luôn nằm trước cán và tay với quạt đi cùng một khối.
    - Bản v2 (`grip/grip_v2.png`, Codex vẽ lại từ v1): mỗi ngón một dáng, ngón út nhỏ hơn, nếp đốt ngón dài ngắn khác nhau, có bóng nơi cán ló ra dưới ngón út.
    - `yukata_from_gen.py` giữ da, nét vẽ và đoạn cán tre nằm trong và ngay trên nắm tay (nếu bỏ đoạn cán này thì nắm tay bị thủng lỗ); phần cán dưới nắm tay, tay áo và nền bị bỏ, cán đó là của mesh quạt nằm sau.
    - Cổ tay được kéo dài 10 px vào trong ống tay, tối dần và mờ dần. Lúc tay buông, phần này nằm khuất sau tay áo. Khi giơ, nắm tay vẽ trước tay áo nên chỗ đó đọc như cổ tay đi vào trong ống tay, không còn mép cắt thẳng.
    - 3 px dưới đường miệng ống tay của `04_arm_R` từng còn da cổ tay của bàn tay v10. Lúc giơ quạt, chỗ đó thành một viền hồng; giờ được tô màu lót tối của ống tay.
  - Thứ tự vẽ: chân 496, áo dài 497, tamoto 498, quạt 499 (504 khi giơ), nắm tay 500 (505 khi giơ), cổ áo 502.
- **Bàn tay vẫy** (`21_palm_L_front`, hiện khi PalmL ≥ 0.5): Codex vẽ lại (`_gen/palm/`). Các ngón thả lỏng và khép lại gần nhau, ngón út ngắn hơn, kẽ ngón cái bo tròn. Cổ tay được kéo dài 8 px vào dưới miệng ống tay, để khi ống tay xê dịch lúc vẫy thì chỗ nối không lộ. Cổ tay rộng thêm 2.5 px ở phía ngón cái ngay miệng ống tay, rồi trở về nét vẽ gốc trong 9 px.

**Tham khảo tay của model Live2D khác:**
- Tay cầm đồ là một part riêng: ngón tay vẽ trước món đồ, lòng bàn tay sau món đồ, cả hai cùng đi theo cổ tay (Moleworks *Live2D Advanced Hand Rig*, itch.io; note.com/hino36).
- Đổi giữa các dáng tay bằng part hoặc độ mờ, không bẻ một bàn tay qua nhiều dáng (docs.live2d.com, *Change Pose*).
- Ống tay rộng và vạt áo dùng chuỗi con lắc physics (docs.live2d.com, *Physical Calculation Settings*; Cillia *Live2D Clothing Physics Example Project*).

**Motion** (`_tools/build_motion_yukata.py`). Giữ 12 nhóm và tên file cũ nên app không cần sửa; dựng trên bộ dựng motion v10:

| Nhóm | Hành động |
|---|---|
| Idle (`idle_01`) | đứng duyên dáng, đầu hơi nghiêng; quạt lủng lẳng đung đưa theo thân |
| Idle (`idle_02`) | giơ quạt phe phẩy (tóc mái bay theo gió quạt), rồi ngước nhìn pháo hoa, mắt mở to và cười. Cẳng tay dựng hẳn (ElbowR ~0.96, ArmR −0.26), cổ tay giữ +0.3 để bàn tay thẳng hàng với cẳng tay; phe phẩy từ khuỷu (ElbowR 0.9↔1.0, nhịp 0.6 s), cổ tay chỉ lệch ±0.1 và đi sau khuỷu 70 ms |
| Greeting | cúi chào ojigi nhắm mắt, đứng lên cười, vẫy quạt hai cái |
| Wave | vẫy tay nhẹ nhàng, tay cầm quạt khép vào eo. Cổ tay vẫy ±0.4 (giới hạn v10), cẳng tay nhún ±0.04 theo sau 80 ms, nên bàn tay đổi góc rõ trên mỗi nhịp |
| Happy | phe phẩy quạt nhanh, cười tít mắt, nhún nhẹ |
| Shy | đưa quạt lên nép cạnh mặt, đỏ mặt, ló ra nhìn một lần |
| TapBody, Nod, LookLeft/Right, Blink | bản v10 điều chỉnh: bước hẹp hơn, quạt đung đưa theo thân |
| Talk, WakeUp | giữ nguyên bản từ `asa_v11` |

**Kiểm tra** (`yukata/qa/`):

| Hạng mục | Kết quả |
|---|---|
| Rig khi thay texture (dựng lại sạch từ `asa_hair_v10/asa.cmo3`, rồi làm lại các mesh đã sửa) | 0.0000 px mọi lần; độ mờ từng keyform được chép (05: 42 keyform, 22: 2, bàn tay vẫy 21: 2) |
| Clipping mask trỏ tới mesh đã xoá | 0 |
| 12 tư thế (`pose_sheet.png`, `pose_*.png`) | cổ áo, obi, áo dài bám đúng khi đầu/thân xoay; nắm tay và quạt theo cổ tay; tamoto hiện cả khi PalmL 1 (mesh sao `36_tamoto_L_open`); không hở giữa obi và áo dài khi nghiêng thân Z −10°; so với bản trước, chỉ khác ở miệng ống tay (thứ tự chồng lớp giữ nguyên) |
| Gấu áo ở `ParamSkirt` ±1, có và không có chuyển trọng tâm | gấu loe sang hai bên, không lộ phần chân cũ |
| `validate_package.py` (moc3 export 2026/11/25 00:50:17) | 0 lỗi, 0 cảnh báo; physics có 9 nhóm, gồm "Sleeve R"/"Sleeve L" |
| 433 khung có physics (`frames/`), GIF 6 motion chính (`yukata_*.gif`), `motion_sheet.png` | render lại sau lượt chau chuốt; đã xem: tamoto đung đưa theo nhịp phe phẩy và vẫy tay, rủ thẳng dưới cánh tay vẫy |
| Script motion tự kiểm | loop khép kín; motion phản ứng bắt đầu/kết thúc ở giá trị mặc định; mọi giá trị trong khoảng tham số |
| Cubism Viewer 5.3.04 (moc3 2026/11/25 00:50:17, physics bật) | Idle 2: nắm tay cầm quạt phe phẩy cạnh mặt, cổ tay nằm trong miệng ống tay, tamoto rủ dưới cẳng tay; Wave: bàn tay vẫy đổi góc theo nhịp, tamoto rủ dưới cánh tay vẫy |

**Xem trong Viewer:** tắt **Animation → Automatic Eye-Blinking**. Nếu để bật, Viewer luôn chớp mắt tự động và ghi đè cảnh nhắm mắt lúc cúi chào. App không gặp lỗi này: `CubismEyeBlinkUpdater` trong `AsaLive2DModel.java` chỉ chớp mắt tự động khi không có motion nào chạy.

**Giới hạn:**
- Rig không đưa được tay ra trước thân, nên không có dáng hai tay chắp trước bụng. Dáng đứng đặc biệt đến từ áo dài, quạt và motion.
- Phần vai của tay áo vẫn phồng như dáng v10. Tamoto là tấm vải nhìn thẳng từ trước, không có độ dày; nếp vải là nếp vẽ sẵn, không đổi theo dáng tay.
- Nắm tay là ảnh vẽ sẵn ở một góc nhìn. Nó xoay theo quạt nhưng không đổi dáng ngón khi cổ tay gập.
- Không có nơ obi phía sau.
- Khi ElbowR ở khoảng 0.3–0.6, quạt chĩa ngang ra xa. Motion chỉ đi qua khoảng này nhanh lúc giơ hoặc hạ quạt.
- `validate-motion-v10.py` báo 5 lỗi:
  - 4 lỗi là giới hạn v10 bị vượt có chủ ý: BodyAngleY −9 cho ojigi, ArmR tới −0.3 để quạt lên cạnh mặt.
  - Lỗi thứ 5: ngọn tóc ở `idle_01` trễ 0.07 s, chưa đạt 0.2 s, vì idle này chậm hơn v10. Lúc chạy thật, tóc do physics điều khiển.
- Trong Viewer mới xem Idle 2 và Wave của bản tay mới; các motion khác kiểm tra qua 433 khung render trong Editor.
- Phần ống chân sát dưới gấu áo trên texture chân hơi lem, vì mắt cá của ảnh Codex được kéo thẳng lên. Phần này nằm khuất sau gấu áo; gấu chỉ nhích lên khoảng 2 px nên không lộ.
- Nếp vải của áo dài là nếp vẽ sẵn: chúng uốn theo mesh khi gấu đung đưa, nhưng không đổi hình theo đầu gối.

**Codex đánh giá** (`_gen/review1/`): `gpt-6.2-sol` xem 4 ảnh render (`prompt.txt`, trả lời trong `review.txt`) và chỉ ra cổ tay xoè bị cắt vuông, tay cầm quạt gập gắt, obi quá cao, obi loe góc. Các sửa ở trên làm theo gợi ý đó, trừ dấu `ArmR`: thử trong Editor cho thấy giá trị âm mới đưa quạt về gần mặt.

**Codex đánh giá phần tay mới** (`_gen/review2/`, `prompt.txt` và `review.txt`): nắm tay đọc ra là đang cầm cán quạt, tay áo tới cổ tay, tamoto khi giơ tay vẫn rủ như vải. Không có lỗi nặng. Lượt chau chuốt sau đó làm theo các điểm Codex chỉ ra:
- nếp ngón tay đều quá → nắm tay v2;
- quạt giơ lên nên nghiêng thêm 5–8° theo cẳng tay → twist 50° thành 43°;
- lỗ thủng trên nắm tay khi giơ → giữ đoạn cán tre trong nắm tay;
- tamoto khi giơ tay cứng như tấm ván → thon mép dưới 10 px, thêm 2 nếp từ khuỷu, luồn mép trên vào khuỷu;
- vạt tamoto không trễ theo tay → sửa physics như trên;
- miệng ống tay khi giơ trông như vết cắt phẳng → lớp trong tối dày 5 px thay vì 3.6 px;
- bàn tay vẫy xoè cứng, cổ tay thắt → vẽ lại bàn tay vẫy.

**Codex đánh giá lượt chau chuốt** (`_gen/review3/`): các điểm trên đều đã sửa. Còn 2 điểm mức "visible", đã sửa tiếp:
- góc trên của tamoto ló thành cái tab sau khuỷu khi giơ hoặc vẫy tay → bo tròn hai góc trên;
- các khung vẫy tay có góc bàn tay gần như giống nhau → cổ tay vẫy mạnh hơn, cẳng tay nhún theo.
**Codex đánh giá lần 4** (`_gen/review4/`): ba điểm "minor" ở trên đã sửa xong (tâm xoay nắm tay, gấu tamoto lệch nhau, cổ tay bàn tay vẫy). Codex chỉ ra thêm một viền hồng ở miệng ống tay khi giơ quạt; đó là da cổ tay v10 còn sót, đã tô thành lớp lót.

**Ảnh Codex** (`_gen/`):
- Đầu vào: `yukata_neutral_in.png` (render neutral trên nền #B4E6B4, bù thành 864×1296). Yêu cầu: `prompt_robe_feet_v1.txt`. Kết quả: `robe_feet_v1.png` (1024×1536).
- Lệnh, chạy trong `_gen/`. Dùng `codex.exe` đi kèm Codex Desktop (0.171): CLI 0.156.1 bị máy chủ từ chối model `gpt-6.2-sol`. Khi model quá tải thì chạy lại.
  Đường dẫn của `codex.exe` đổi mỗi lần Codex Desktop tự cập nhật (lần này từ 26.1117 lên 26.1120), nên lệnh tìm lại nó trước khi chạy:

  ```powershell
  $codex = (Get-AppxPackage -Name "OpenAI.Codex").InstallLocation + "\app\resources\codex.exe"; Get-Content -Raw prompt_robe_feet_v1.txt | & $codex exec -m gpt-6.2-sol -s workspace-write --skip-git-repo-check -C . -i yukata_neutral_in.png -
  ```

- Nắm tay cầm quạt: đầu vào `grip/hand_in.png` (vùng 180×270 quanh bàn tay của render, phóng 4 lần), yêu cầu `grip/prompt.txt`, kết quả `grip/grip_v1.png`. Lệnh như trên, chạy trong `_gen/grip/` với `-i hand_in.png`. Bản v2: `-i grip_v1.png`, yêu cầu `grip/prompt_v2.txt`, kết quả `grip/grip_v2.png`.
- Bàn tay vẫy: đầu vào `palm/palm_in.png` (vùng 180×270 quanh bàn tay ở tư thế PalmL 1, phóng 4 lần), yêu cầu `palm/prompt.txt`, kết quả `palm/palm_v1.png`.
- `py _tools/yukata_from_gen.py _gen/robe_feet_v1.png`:
  - căn ảnh theo mặt và tóc (lần này lệch 0 px);
  - dò gấu áo theo từng cột, cắt áo dài; phần sau obi được nối thêm vải từ ngay dưới obi;
  - ghép bàn chân vào texture chân, giữ trong vùng mesh chân cũ.
  - cắt nắm tay từ `grip/grip_v2.png` thành `33_fan_grip.png`: bỏ tay áo, nền và phần cán dưới nắm tay; giữ mảng lớn nhất cùng đoạn cán trong nắm tay; bắt đầu từ miệng ống tay, mờ dần 2 px;
  - cắt bàn tay vẫy từ `palm/palm_v1.png` thành `21_palm_L_front.png`: da và nét vẽ ấm, bỏ ống tay, tamoto và nền; kéo cổ tay 8 px vào dưới ống tay.

**Dựng lại yukata:**
1. `py _tools/make_yukata.py` vẽ texture và ghi `yukata/outfit.tsv`, rồi `py _tools/yukata_from_gen.py _gen/robe_feet_v1.png` thay áo dài và bàn chân bằng bản từ ảnh Codex, cắt nắm tay `33_fan_grip` và bàn tay vẫy `21_palm_L_front`.
2. Chép `asa_hair_v10/asa.cmo3` thành `yukata/asa.cmo3`, rồi chạy các bước 1–8 ở trên với bộ `yukata`. Mỗi lần lưu mất khoảng 20 giây: chờ lưu xong rồi mới chạy bước tiếp, nếu không lệnh bị bỏ qua.
   Để làm lại chỉ vài mesh `follow` mà không dựng lại từ đầu, dùng một `outfit.tsv` tạm chỉ gồm các bước `remove` cho những mesh đó. Chạy xong thì trả lại file thật để bước `follow` tạo lại chúng. Sau đó chạy một file tạm gồm `prune` và `pack`: prune, lưu (khi Cubism hỏi xoá ảnh nguồn không dùng thì chọn No), khởi động lại, rồi pack. Bản hiện tại làm lại 3 tamoto theo cách này.
   Mesh tạo sau sẽ nằm sau các mesh cùng thứ tự vẽ. Nếu làm lại một mesh `retexture` ở tầng 500 (ví dụ `04_arm_R`), phải làm lại cả các mesh cùng tầng vốn nằm sau nó, theo đúng thứ tự cũ (`06`, `22`, `23`, rồi `33_fan_grip`). Nếu không, thân áo sẽ đè lên tay áo và nắm tay sẽ đè lên miệng ống tay.
3. `py _tools/build_motion_yukata.py` ghi 11 motion và fade vào `yukata/export`.
4. `py _tools/yukata_qa.py frames`.
5. Chạy **4 Render QA frames** cho tới hết. Mỗi lần 150 khung; giữa các lần phải khởi động lại Cubism vì `renderPixels` rò bộ nhớ.
6. `py _tools/yukata_qa.py media`.

# Asa: 8 bộ trang phục, mỗi bộ một model Live2D

Mỗi thư mục là một model riêng, dựng từ `asa_hair_v10/asa.cmo3` (bản tóc phủ vai):

```
office  pajama  beret_glasses  hoodie  school  tet  christmas  sport
```

- Mặt, tóc, rig, motion và physics giống hệt bản Xanh SM v12.
- Mỗi gói có 13 motion: 11 motion của v10, cộng Talk/WakeUp.
- `motions/`, `Asa.physics3.json` và `Asa.model3.json` trùng byte với `asa_v12_xanhsm/export`.
- Không đụng tới thư mục v8, v10, `asa_v11`, `asa_v12_xanhsm`, asset Android hay APK.

**Cách xem:** mở `<bộ>/export/Asa.model3.json` trong Cubism Viewer 5.3.04. Ảnh tổng hợp cả 8 bộ: `_qa/outfits_overview.png`.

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
| `retexture <mesh> <-\|Param=giá trị>` | tạo lại mesh với texture mới, ở tư thế vẽ đã ghi |
| `overlay <mesh> <png> <order> <deformer cha> <mesh tham chiếu> <nx> <ny>` | thêm lớp phủ |
| `remove <mesh>` | xoá mesh |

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

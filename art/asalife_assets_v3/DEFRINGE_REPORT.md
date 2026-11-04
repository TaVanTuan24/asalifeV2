# Báo cáo defringe (đo bằng số, không phải bằng mắt)

**Chỉ số:** đếm pixel *bị nhiễm nền trắng*: `16 ≤ alpha ≤ 240`, `min(R,G,B) ≥ 200` **và** sáng hơn pixel đặc gần nhất > 25 mức. Đây là các pixel tạo viền trắng khi đặt trên nền tối.
`light_semi` = tổng mọi pixel bán trong suốt màu sáng (gồm cả mép trắng hợp lệ như áo pajama kem, hơi nước latte, quầng sáng FX) — để tham khảo.

| Nhóm | Số file | v2 nhiễm | v3 trước pass cuối | **v3 sau** | v2 light_semi | v3 light_semi |
|---|---|---|---|---|---|---|
| File có ở cả v2 & v3 | 49 | 24637 | 23804 | **0** | 45491 | 25297 |
| Tất cả PNG trong suốt v3 | 136 | – | 25056 | **0** | – | 54181 |
| v1 gốc (`assets/raw`, PNG có alpha) | 30 | v1 = 26614 | | | | |

Lưu ý trung thực: chỉ số này dùng cùng quy tắc mà bước defringe xử lý, nên "0" nghĩa là không còn pixel nào thỏa quy tắc — không có nghĩa tuyệt đối không còn viền. Xem thêm `previews/defringe_dark_check_v2_vs_v3.png` (nền tối) để đối chiếu.

## Chi tiết từng file

| File | v2 | v3 trước | v3 sau | v3 light_semi |
|---|---|---|---|---|
| `master/accessories/acc_glasses_sprite.png` | – | 38 | 0 | 162 |
| `master/accessories/icon_beret_1024.png` | 0 | 0 | 0 | 0 |
| `master/accessories/icon_glasses_1024.png` | 38 | 38 | 0 | 162 |
| `master/accessories/overlay_glasses_default_blink_4f_384.png` | – | 0 | 0 | 0 |
| `master/accessories/overlay_glasses_default_celebrate_6f_384.png` | – | 0 | 0 | 0 |
| `master/accessories/overlay_glasses_default_idle_6f_384.png` | – | 0 | 0 | 0 |
| `master/accessories/overlay_glasses_default_talking_6f_384.png` | – | 0 | 0 | 0 |
| `master/accessories/overlay_glasses_default_walk_8f_384.png` | – | 0 | 0 | 0 |
| `master/accessories/overlay_glasses_default_wave_6f_384.png` | – | 0 | 0 | 0 |
| `master/accessories/overlay_glasses_office_blink_4f_384.png` | – | 0 | 0 | 0 |
| `master/accessories/overlay_glasses_office_celebrate_6f_384.png` | – | 0 | 0 | 0 |
| `master/accessories/overlay_glasses_office_idle_6f_384.png` | – | 0 | 0 | 0 |
| `master/accessories/overlay_glasses_office_talking_6f_384.png` | – | 0 | 0 | 0 |
| `master/accessories/overlay_glasses_office_walk_8f_384.png` | – | 0 | 0 | 0 |
| `master/accessories/overlay_glasses_office_wave_6f_384.png` | – | 0 | 0 | 0 |
| `master/accessories/overlay_glasses_pajama_blink_4f_384.png` | – | 0 | 0 | 0 |
| `master/accessories/overlay_glasses_pajama_celebrate_6f_384.png` | – | 0 | 0 | 0 |
| `master/accessories/overlay_glasses_pajama_idle_6f_384.png` | – | 0 | 0 | 0 |
| `master/accessories/overlay_glasses_pajama_talking_6f_384.png` | – | 0 | 0 | 0 |
| `master/accessories/overlay_glasses_pajama_walk_8f_384.png` | – | 0 | 0 | 0 |
| `master/accessories/overlay_glasses_pajama_wave_6f_384.png` | – | 0 | 0 | 0 |
| `master/anim/chibi_default_blink_4f_384.png` | 0 | 0 | 0 | 324 |
| `master/anim/chibi_default_celebrate_6f_384.png` | 0 | 0 | 0 | 344 |
| `master/anim/chibi_default_idle_6f_384.png` | 0 | 0 | 0 | 1126 |
| `master/anim/chibi_default_talking_6f_384.png` | 149 | 0 | 0 | 486 |
| `master/anim/chibi_default_walk_8f_384.png` | 0 | 0 | 0 | 1171 |
| `master/anim/chibi_default_wave_6f_384.png` | 10 | 0 | 0 | 687 |
| `master/anim/chibi_office_blink_4f_384.png` | 6 | 0 | 0 | 44 |
| `master/anim/chibi_office_celebrate_6f_384.png` | 94 | 0 | 0 | 215 |
| `master/anim/chibi_office_idle_6f_384.png` | 328 | 2 | 0 | 76 |
| `master/anim/chibi_office_talking_6f_384.png` | 179 | 0 | 0 | 66 |
| `master/anim/chibi_office_walk_8f_384.png` | – | 0 | 0 | 3353 |
| `master/anim/chibi_office_wave_6f_384.png` | 20 | 0 | 0 | 310 |
| `master/anim/chibi_pajama_blink_4f_384.png` | 4 | 0 | 0 | 220 |
| `master/anim/chibi_pajama_celebrate_6f_384.png` | 15 | 0 | 0 | 474 |
| `master/anim/chibi_pajama_idle_6f_384.png` | 22 | 8 | 0 | 368 |
| `master/anim/chibi_pajama_talking_6f_384.png` | 8 | 0 | 0 | 330 |
| `master/anim/chibi_pajama_walk_8f_384.png` | – | 1 | 0 | 2695 |
| `master/anim/chibi_pajama_wave_6f_384.png` | 8 | 0 | 0 | 901 |
| `master/character/default/bust_default_talk_0closed.png` | – | 11 | 0 | 189 |
| `master/character/default/bust_default_talk_1A.png` | – | 11 | 0 | 189 |
| `master/character/default/bust_default_talk_2O.png` | – | 11 | 0 | 189 |
| `master/character/default/bust_default_talk_3E.png` | – | 11 | 0 | 189 |
| `master/character/default/bust_happy.png` | 70 | 70 | 0 | 1136 |
| `master/character/default/bust_sleepy.png` | 127 | 127 | 0 | 2514 |
| `master/character/default/bust_smile.png` | 11 | 11 | 0 | 189 |
| `master/character/default/chibi_default_eyes_closed.png` | – | 0 | 0 | 486 |
| `master/character/default/chibi_default_eyes_half.png` | – | 0 | 0 | 486 |
| `master/character/default/chibi_default_front.png` | 0 | 0 | 0 | 486 |
| `master/character/default/chibi_default_mouth_A.png` | – | 0 | 0 | 486 |
| `master/character/default/chibi_default_mouth_E.png` | – | 0 | 0 | 486 |
| `master/character/default/chibi_default_mouth_O.png` | – | 0 | 0 | 486 |
| `master/character/default/chibi_default_side.png` | 0 | 0 | 0 | 241 |
| `master/character/default/full_default_happy.png` | 4 | 4 | 0 | 642 |
| `master/character/default/full_default_sleepy.png` | 11 | 11 | 0 | 269 |
| `master/character/default/full_default_smile.png` | 28 | 28 | 0 | 1121 |
| `master/character/default/full_default_talk_0closed.png` | – | 28 | 0 | 1121 |
| `master/character/default/full_default_talk_1A.png` | – | 28 | 0 | 1121 |
| `master/character/default/full_default_talk_2O.png` | – | 28 | 0 | 1121 |
| `master/character/default/full_default_talk_3E.png` | – | 28 | 0 | 1121 |
| `master/character/office/chibi_office_eyes_closed.png` | – | 2 | 0 | 126 |
| `master/character/office/chibi_office_eyes_half.png` | – | 2 | 0 | 126 |
| `master/character/office/chibi_office_front.png` | 2 | 2 | 0 | 126 |
| `master/character/office/chibi_office_mouth_A.png` | – | 2 | 0 | 126 |
| `master/character/office/chibi_office_mouth_E.png` | – | 2 | 0 | 126 |
| `master/character/office/chibi_office_mouth_O.png` | – | 2 | 0 | 126 |
| `master/character/office/full_office.png` | 48 | 48 | 0 | 1132 |
| `master/character/office/full_office_talk_0closed.png` | – | 48 | 0 | 1132 |
| `master/character/office/full_office_talk_1A.png` | – | 48 | 0 | 1132 |
| `master/character/office/full_office_talk_2O.png` | – | 48 | 0 | 1132 |
| `master/character/office/full_office_talk_3E.png` | – | 48 | 0 | 1132 |
| `master/character/pajama/chibi_pajama_eyes_closed.png` | – | 6 | 0 | 675 |
| `master/character/pajama/chibi_pajama_eyes_half.png` | – | 6 | 0 | 675 |
| `master/character/pajama/chibi_pajama_front.png` | 6 | 6 | 0 | 675 |
| `master/character/pajama/chibi_pajama_mouth_A.png` | – | 6 | 0 | 675 |
| `master/character/pajama/chibi_pajama_mouth_E.png` | – | 6 | 0 | 675 |
| `master/character/pajama/chibi_pajama_mouth_O.png` | – | 6 | 0 | 675 |
| `master/character/pajama/full_pajama.png` | 73 | 73 | 0 | 791 |
| `master/character/pajama/full_pajama_talk_0closed.png` | – | 73 | 0 | 791 |
| `master/character/pajama/full_pajama_talk_1A.png` | – | 73 | 0 | 791 |
| `master/character/pajama/full_pajama_talk_2O.png` | – | 73 | 0 | 791 |
| `master/character/pajama/full_pajama_talk_3E.png` | – | 73 | 0 | 791 |
| `master/fx/fx_coins_8f_256.png` | 796 | 796 | 0 | 1206 |
| `master/fx/fx_hearts_8f_256.png` | 1892 | 1892 | 0 | 239 |
| `master/fx/fx_sparkle_9f_256.png` | 760 | 760 | 0 | 6354 |
| `master/items/item_bento.png` | 0 | 0 | 0 | 0 |
| `master/items/item_desk_lamp.png` | 0 | 0 | 0 | 0 |
| `master/items/item_latte.png` | 19913 | 19913 | 0 | 450 |
| `master/items/item_sakura_notebook.png` | 0 | 0 | 0 | 0 |
| `master/items/item_sakura_pillow.png` | 0 | 0 | 0 | 8 |
| `master/items/item_sakura_vase.png` | 0 | 0 | 0 | 348 |
| `master/items/item_strawberry_cake.png` | 0 | 0 | 0 | 0 |
| `master/items/item_teddy_bear.png` | 0 | 0 | 0 | 24 |
| `master/ui/android_res/mipmap-hdpi/ic_launcher.png` | – | 19 | 0 | 111 |
| `master/ui/android_res/mipmap-hdpi/ic_launcher_foreground.png` | – | 42 | 0 | 41 |
| `master/ui/android_res/mipmap-hdpi/ic_launcher_round.png` | – | 22 | 0 | 36 |
| `master/ui/android_res/mipmap-mdpi/ic_launcher.png` | – | 19 | 0 | 63 |
| `master/ui/android_res/mipmap-mdpi/ic_launcher_foreground.png` | – | 8 | 0 | 32 |
| `master/ui/android_res/mipmap-mdpi/ic_launcher_round.png` | – | 14 | 0 | 16 |
| `master/ui/android_res/mipmap-xhdpi/ic_launcher.png` | – | 19 | 0 | 152 |
| `master/ui/android_res/mipmap-xhdpi/ic_launcher_foreground.png` | – | 64 | 0 | 83 |
| `master/ui/android_res/mipmap-xhdpi/ic_launcher_round.png` | – | 30 | 0 | 64 |
| `master/ui/android_res/mipmap-xxhdpi/ic_launcher.png` | – | 28 | 0 | 242 |
| `master/ui/android_res/mipmap-xxhdpi/ic_launcher_foreground.png` | – | 68 | 0 | 266 |
| `master/ui/android_res/mipmap-xxhdpi/ic_launcher_round.png` | – | 32 | 0 | 110 |
| `master/ui/android_res/mipmap-xxxhdpi/ic_launcher.png` | – | 23 | 0 | 334 |
| `master/ui/android_res/mipmap-xxxhdpi/ic_launcher_foreground.png` | – | 109 | 0 | 498 |
| `master/ui/android_res/mipmap-xxxhdpi/ic_launcher_round.png` | – | 36 | 0 | 169 |
| `master/ui/ic_launcher_face_cutout_master.png` | – | 0 | 0 | 136 |
| `master/ui/icon_alarm_256.png` | 1 | 1 | 0 | 0 |
| `master/ui/icon_asa_coin_1024.png` | 0 | 0 | 0 | 30 |
| `master/ui/icon_asa_coin_256.png` | 14 | 14 | 0 | 12 |
| `master/ui/icon_settings_256.png` | 0 | 0 | 0 | 0 |
| `master/ui/icon_tab_chat_256.png` | 0 | 0 | 0 | 0 |
| `master/ui/icon_tab_home_256.png` | 0 | 0 | 0 | 0 |
| `master/ui/icon_tab_quests_256.png` | 0 | 0 | 0 | 0 |
| `master/ui/icon_tab_shop_256.png` | 0 | 0 | 0 | 0 |

## v1 gốc

| File | nhiễm |
|---|---|
| raw/01.png | 48 |
| raw/03.png | 60 |
| raw/04.png | 40 |
| raw/05.png | 451 |
| raw/06.png | 30 |
| raw/07.png | 320 |
| raw/08.png | 364 |
| raw/09.png | 245 |
| raw/10.png | 327 |
| raw/11.png | 456 |
| raw/12.png | 41 |
| raw/13.png | 0 |
| raw/14.png | 244 |
| raw/15.png | 81 |
| raw/16.png | 240 |
| raw/18.png | 6 |
| raw/19.png | 158 |
| raw/20.png | 975 |
| raw/21.png | 1947 |
| raw/22.png | 237 |
| raw/23.png | 0 |
| raw/24.png | 20169 |
| raw/25.png | 8 |
| raw/26.png | 1 |
| raw/27.png | 115 |
| raw/28.png | 2 |
| raw/29.png | 6 |
| raw/30.png | 7 |
| raw/31.png | 14 |
| raw/32.png | 22 |


## v3.2 — strip beret vẽ đội trên đầu (18 file, thay cho overlay beret đã xoá)

| File | v2 | v3.2 trước | v3.2 sau | light_semi |
|---|---|---|---|---|
| `master/anim/chibi_default_blink_beret_4f_384.png` | – | 20 | 0 | 836 |
| `master/anim/chibi_default_celebrate_beret_6f_384.png` | – | 6 | 0 | 937 |
| `master/anim/chibi_default_idle_beret_6f_384.png` | – | 35 | 0 | 1897 |
| `master/anim/chibi_default_talking_beret_6f_384.png` | – | 30 | 0 | 1254 |
| `master/anim/chibi_default_walk_beret_8f_384.png` | – | 1 | 0 | 2121 |
| `master/anim/chibi_default_wave_beret_6f_384.png` | – | 12 | 0 | 1562 |
| `master/anim/chibi_office_blink_beret_4f_384.png` | – | 12 | 0 | 680 |
| `master/anim/chibi_office_celebrate_beret_6f_384.png` | – | 20 | 0 | 673 |
| `master/anim/chibi_office_idle_beret_6f_384.png` | – | 18 | 0 | 1030 |
| `master/anim/chibi_office_talking_beret_6f_384.png` | – | 18 | 0 | 1020 |
| `master/anim/chibi_office_walk_beret_8f_384.png` | – | 1 | 0 | 3991 |
| `master/anim/chibi_office_wave_beret_6f_384.png` | – | 5 | 0 | 871 |
| `master/anim/chibi_pajama_blink_beret_4f_384.png` | – | 0 | 0 | 904 |
| `master/anim/chibi_pajama_celebrate_beret_6f_384.png` | – | 2 | 0 | 1121 |
| `master/anim/chibi_pajama_idle_beret_6f_384.png` | – | 0 | 0 | 1392 |
| `master/anim/chibi_pajama_talking_beret_6f_384.png` | – | 0 | 0 | 1356 |
| `master/anim/chibi_pajama_walk_beret_8f_384.png` | – | 1 | 0 | 3491 |
| `master/anim/chibi_pajama_wave_beret_6f_384.png` | – | 6 | 0 | 1481 |

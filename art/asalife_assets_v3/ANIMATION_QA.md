# Animation QA — đo độ rung (jitter) giữa các frame

- `head_cx_range_px`: chênh lệch lớn nhất của tâm ngang vùng đầu/tóc giữa các frame (px, lưới 384). Thấp = đầu không "nhảy" ngang.
- `feet_y`: các giá trị đáy chân (y) xuất hiện. Đứng yên phải là 340–341; celebrate có frame nhảy (y nhỏ hơn) là chủ ý.
- `mean_abs_diff_consecutive`: sai khác màu trung bình giữa 2 frame liên tiếp (0–255, trên nền trắng). Blink/talking ~0.05–0.5 vì chỉ mắt/miệng đổi; wave/celebrate/walk lớn hơn vì cơ thể chuyển động thật.

| Strip | head_cx_range_px | feet_y | mean_abs_diff_consecutive |
|---|---|---|---|
| chibi_default_blink_4f_384 | 0.0 | [340] | [0.39, 0.48, 0.48] |
| chibi_default_celebrate_6f_384 | 2.3 | [312, 339, 340] | [3.21, 11.46, 13.77, 11.89, 7.9] |
| chibi_default_idle_6f_384 | 0.9 | [340] | [4.64, 4.42, 0.95, 4.48, 4.67] |
| chibi_default_talking_6f_384 | 0.0 | [340] | [0.05, 0.07, 0.04, 0.04, 0.05] |
| chibi_default_walk_8f_384 | 1.4 | [341] | [9.28, 14.37, 13.55, 10.53, 12.52, 10.79, 8.1] |
| chibi_default_wave_6f_384 | 0.9 | [341] | [2.88, 5.72, 4.4, 4.4, 5.72] |
| chibi_office_blink_4f_384 | 0.0 | [340] | [0.31, 0.5, 0.5] |
| chibi_office_celebrate_6f_384 | 5.0 | [318, 330, 341] | [6.63, 10.36, 7.03, 8.2, 0.0] |
| chibi_office_idle_6f_384 | 0.1 | [340] | [1.8, 2.02, 1.27, 1.27, 2.02] |
| chibi_office_talking_6f_384 | 0.0 | [340] | [0.05, 0.06, 0.07, 0.05, 0.05] |
| chibi_office_walk_8f_384 | 1.3 | [340, 341] | [2.45, 2.63, 2.21, 1.88, 2.21, 2.63, 2.57] |
| chibi_office_wave_6f_384 | 4.1 | [341] | [2.64, 2.58, 2.21, 2.21, 2.58] |
| chibi_pajama_blink_4f_384 | 0.0 | [341] | [0.18, 0.38, 0.38] |
| chibi_pajama_celebrate_6f_384 | 2.0 | [317, 333, 341] | [3.36, 6.69, 6.29, 5.21, 0.0] |
| chibi_pajama_idle_6f_384 | 0.1 | [341] | [1.17, 1.36, 0.84, 0.84, 1.36] |
| chibi_pajama_talking_6f_384 | 0.0 | [341] | [0.04, 0.06, 0.04, 0.04, 0.04] |
| chibi_pajama_walk_8f_384 | 1.1 | [341] | [3.87, 3.03, 1.66, 2.74, 1.96, 2.72, 2.92] |
| chibi_pajama_wave_6f_384 | 1.0 | [341] | [4.55, 1.54, 2.07, 2.07, 1.54] |

So sánh: `chibi_default_walk` (user v1) trước khi căn lại có head_cx_range = 26.9px, sau khi căn = ~1.4px.

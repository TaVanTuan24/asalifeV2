# LICENSE NOTES — AsaLife asset pack v3

| Nhóm | Nguồn | Ghi chú quyền sử dụng |
|---|---|---|
| Ảnh gốc v1 (`assets/raw/01..32`: nhân vật Asa, strip default idle/walk/wave/celebrate/blink, phòng, item, FX) | Người dùng cung cấp | Thuộc chủ dự án. v3 chỉ căn chỉnh, defringe, xuất lại. |
| Ảnh AI tạo trong phiên v2 & v3 (mắt/miệng mới, tư thế wave/celebrate/walk pajama–office, wave default mới, mặt icon app, phần phòng được vá, bust/full talking, kính, **beret vẽ đội trên đầu cho 114 frame (v3.2, 36 lần GenerateImage: 3 đầu hero chính diện, 3 đầu hero nghiêng, 26 tư thế wave/celebrate, 3 bản thử walk từng frame không dùng, 1 bản tạo lại)**) | Công cụ GenerateImage của Grok Bot, dùng ảnh của người dùng làm tham chiếu | Nội dung do AI tạo theo yêu cầu của chủ dự án; không dùng ảnh bên thứ ba. Trước khi phát hành thương mại, chủ dự án nên tự kiểm tra điều khoản của dịch vụ tạo ảnh đang dùng. |
| Xử lý bằng code (cắt, căn lưới, defringe, ghép mặt, ghép vùng đầu đội beret, breathing, overlay kính, icon layers, WebP, GIF, preview) | Script Python (PIL, numpy, OpenCV, SciPy) | Kết quả phái sinh từ hai nhóm trên. |
| Âm thanh: nhạc chuông, SFX, giọng "bíp" placeholder (`voice_*`) | Tổng hợp hoàn toàn bằng numpy (sóng sin + formant), mã hóa OGG bằng ffmpeg/libvorbis | Không có sample bên ngoài, không có giọng người thật. |
| Lời thoại (`voice_lines_script.md`) | Viết mới cho dự án | Dùng cho TTS (F6) hoặc thu âm sau này. |

Không có giọng diễn viên, font, nhạc hay ảnh stock của bên thứ ba trong pack này.

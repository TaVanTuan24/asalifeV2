# Kế hoạch cải thiện toàn bộ UI/UX AsaLife v2 cho Gen Z Việt Nam

> **Trạng thái:** Đề xuất để duyệt trước khi triển khai.  
> **Ngày lập:** 09/11/2026.  
> **Đích lưu tài liệu:** `docs/plans/UIUX_V2_PLAN.md`.  
> **Phạm vi thực hiện lượt này:** Chỉ đọc tài liệu, code và ảnh; không sửa ứng dụng, không tạo file, không chạy build, không commit, không push.  
> **Hướng đề xuất:** Một người bạn đồng hành giúp ngày của bạn nhẹ hơn, với hành động rõ ràng, cá nhân hóa tự nguyện và phần thưởng vừa đủ.

## 1. Audit UX hiện tại

### 1.1. Cơ sở đánh giá và giới hạn bằng chứng

Đã đọc `/workspace/asalifeV2-notes/ORIENTATION.md` trước khi khảo sát repo.

Đánh giá dựa trên ba lớp bằng chứng:

| Lớp bằng chứng | Đã kiểm tra | Dùng để kết luận |
|---|---|---|
| Tài liệu định hướng | Orientation, tài liệu Live2D, các phần liên quan trong README và kế hoạch sprint | Ràng buộc sản phẩm, tiến độ, giới hạn vận hành |
| Giao diện tĩnh | Hai contact sheet và 23 screenshot riêng ở độ phân giải gốc | Thứ bậc thị giác, bố cục, nhãn, trạng thái được chụp |
| Code hiện tại | Navigation, theme, các màn chính, luồng hồ sơ, chat, lịch và kiểm chứng | Hành vi đã triển khai, trạng thái dữ liệu, điểm cần sửa đồng bộ |

Hai contact sheet đã xem:

- [Contact sheet giao diện sáng](/workspace/asalifeV2-notes/uiux-plan/contact_sheet_key_screens.png).
- [Contact sheet giao diện tối](/workspace/asalifeV2-notes/uiux-plan/contact_sheet_dark.png).

Các ảnh riêng đã mở bằng công cụ xem ảnh:

| Nhóm | Screenshot đã xem |
|---|---|
| Home | `s5_home_collapsed_light.png`, `s5_home_menu_open.png`, `s5_home_collapsed_dark.png` |
| Chat | `s5_home_chat_sheet.png` |
| Nhiệm vụ | `s5_quests_cards_light.png` |
| Cửa hàng | `s5_shop_grid_light.png` |
| Kho đồ | `s2_inventory_light.png` |
| Nhà và phòng | `s5_house_placeholder.png`, `s2_room_decor_5.png` |
| Báo thức | `s3_alarm_list_light.png`, `s3_ringing_light.png`, `s3_exact_consent_light.png` |
| Overlay | `s4_overlay_consent_light.png`, `s4_bubble_panel_light.png` |
| Onboarding | `s9_onboarding_name_light.png`, `s9_onboarding_gender_light.png` |
| Lịch | `s9_schedule_week_light.png`, `s9_schedule_ai_light.png`, `s9_schedule_week_large_light.png` |
| Cài đặt | `s4_settings_floating_light.png`, `s6_settings_character_toggle.png` |
| Nhân vật | `asa_expressions_light.png`, `s6_home_live2d_placeholder.png` |

Các file code chính đã đối chiếu:

| Phạm vi | File hiện có |
|---|---|
| Điều hướng | `AppNavGraph.kt`, `Routes.kt` |
| Theme | `Color.kt`, `Typography.kt`, `AsaTheme.kt` |
| Home | `HomeScreen.kt`, `HomeOverflowMenu.kt` |
| Chat | `ChatSheet.kt`, `ChatViewModel.kt`, `BackendChatGateway.kt` |
| Nhiệm vụ | `QuestsScreen.kt`, `QuestSeeds.kt` |
| Mua và dùng đồ | `ShopScreen.kt`, `InventoryScreen.kt`, `HouseScreen.kt` |
| Báo thức | `AlarmsScreen.kt`, `AlarmEditScreen.kt`, `AlarmRingingScreen.kt`, hai màn consent |
| Overlay | `OverlayConsentScreen.kt`, `FloatingAsaSettingsSection.kt`, `QuickActionsPanel.kt` |
| Hồ sơ | `OnboardingWizardScreen.kt`, `StartupViewModel.kt`, `ProfileCompleteness.kt`, `RoomProfileRepository.kt` |
| Lịch | `ScheduleScreen.kt`, `ScheduleViewModel.kt`, `ScheduleInterpreter.kt` |
| Cài đặt | `SettingsScreen.kt`, `AppSettingsEntity.kt` |
| Máy chủ | `ChatRoutes.kt` |
| Kiểm chứng | `scripts/verify.sh`, `scripts/required-tests.txt`, các golden test liên quan |

**Giới hạn đánh giá:**

- Chưa thử ứng dụng trên điện thoại thật.
- Chưa kiểm tra cảm giác vuốt, bàn phím, TalkBack, tiếng chuông hoặc TTS thực tế.
- Một số golden dùng chiều cao `1200dp` hoặc `1600dp`; không đại diện hoàn toàn cho màn hình điện thoại phổ biến.
- Screenshot `s6_home_live2d_placeholder.png` dùng nội dung giả cho kiểm thử, không phải ảnh chụp mô hình Cubism thật.
- Chưa có dữ liệu phỏng vấn hoặc hành vi của nhóm Gen Z Việt Nam.
- Các nhận định về sở thích người dùng bên dưới là giả thuyết thiết kế cần kiểm chứng.
- Không xác nhận trạng thái CI hiện tại từ ảnh chụp trong orientation.
- Không chạy `bash scripts/verify.sh` trong lượt chỉ đọc vì lệnh tạo và thay đổi dữ liệu build.

### 1.2. Những điểm tốt cần giữ

| Điểm tốt | Giá trị UX |
|---|---|
| Nhân vật và phòng có hệ tài sản hình ảnh tương đối nhất quán | Có bản sắc sẵn, không cần làm lại toàn bộ thương hiệu |
| Chức năng cốt lõi lưu trên máy | Phù hợp trải nghiệm mở nhanh và dùng khi mạng yếu |
| Có sprite dự phòng khi Live2D lỗi | Có nền để tránh màn hình trống |
| Có giao diện sáng và tối | Có thể nâng chất lượng bằng hệ token thống nhất |
| Consent báo thức và overlay đã được tách thành màn riêng | Có nền cho việc xin quyền đúng ngữ cảnh |
| Nhiệm vụ dùng cơ chế tự xác nhận | Không cần theo dõi hoạt động người dùng |
| Ví và giao dịch có xử lý chống lặp | Phản hồi UI có thể tin cậy nếu tiếp tục bám kết quả lưu |
| Chat có câu trả lời ngoại tuyến | Có thể tạo giá trị ngay cả khi chưa mở máy chủ |
| Lịch đã chuyển sang danh sách khi chữ lớn hoặc TalkBack | Là nền tốt cho giao diện lịch dễ tiếp cận |
| Có hệ screenshot test | Giúp kiểm soát thay đổi diện rộng |

### 1.3. Bản đồ vấn đề ưu tiên

| Mức | Vấn đề | Hậu quả |
|---|---|---|
| P0 | Bắt buộc hoàn thành bốn bước hồ sơ trước khi dùng | Người mới chưa thấy giá trị đã phải cung cấp thông tin |
| P0 | Home thiếu lời giải thích và hành động đầu tiên | Người dùng phải tự đoán ứng dụng giúp gì |
| P0 | Tiện ích quan trọng bị giấu trong menu biểu tượng | Khó tìm báo thức, lịch và kho đồ |
| P0 | Tab Nhà dẫn đến placeholder | Tạo một điểm đến không có việc để làm |
| P0 | Màn báo thức có nhiều nút nổi bật ngang nhau | Khó phân biệt thao tác chính với xử lý quyền |
| P0 | Mua đồ và trang bị có nguy cơ tạo kỳ vọng sai với Live2D | Người dùng mua hoặc mặc nhưng Home có thể không phản ánh tương ứng |
| P0 | Chat và nhập lịch có liên quan máy chủ nhưng cách giải thích chưa thống nhất | Dễ hiểu nhầm về ngoại tuyến và dữ liệu được gửi |
| P0 | Nhiều màn chưa chứng minh được tính dùng được ở chiều cao thực tế | Có thể bị che CTA hoặc phải cuộn quá nhiều |
| P1 | Nhiệm vụ trình bày như bảng kiểm nhận thưởng | Cảm giác nghĩa vụ cao hơn cảm giác đồng hành |
| P1 | Cửa hàng, kho đồ và phòng chưa thành một trải nghiệm liền mạch | Mua xong chưa thấy kết quả đủ rõ |
| P1 | Màn cài đặt còn nội dung placeholder và thuật ngữ kỹ thuật | Giảm cảm giác hoàn thiện |
| P1 | Giao diện tối vẫn dùng phòng rất sáng | Trải nghiệm buổi tối thiếu nhất quán |

### 1.4. Onboarding

**Bằng chứng:** [Nhập tên](../../androidApp/src/test/screenshots/s9_onboarding_name_light.png), [chọn giới tính](../../androidApp/src/test/screenshots/s9_onboarding_gender_light.png), contact sheet có bước tuổi và nghề nghiệp.

| Quan sát | Pain point | Quyết định đề xuất |
|---|---|---|
| Hiển thị “Bước 1/4” ngay khi vào | Khởi đầu giống điền hồ sơ hơn gặp người bạn đồng hành | Thay bằng một màn chào ngắn |
| Chưa thấy Asa trong hai màn đầu đã xem | Bản sắc chính xuất hiện muộn | Đưa Asa vào phần chào đầu |
| Hỏi giới tính trước khi có trải nghiệm | Chưa rõ thông tin này giúp ích gì | Chuyển sang hồ sơ tùy chọn |
| Tuổi và nghề nằm trong cổng bắt buộc theo code | Thu thập quá sớm so với giá trị nhận được | Bỏ khỏi điều kiện vào app |
| Trường tên được lấy focus khi đổi bước | Bàn phím có thể xuất hiện trước khi người dùng đọc nội dung | Chỉ mở bàn phím sau khi chọn đặt tên |
| Có lựa chọn “Không muốn nói” ở giới tính | Là điểm tốt nhưng vẫn buộc đi qua câu hỏi | Giữ trong trình sửa hồ sơ, không bắt xem ở lần đầu |
| Nội dung tập trung ở đầu, khoảng trống lớn phía dưới | Chưa tạo cảm giác màn chào có chủ đích | Dùng bố cục cân bằng với CTA ở vùng dễ chạm |

`StartupViewModel.kt` hiện dùng `ProfileCompleteness` để quyết định vào Home.

`AppNavGraph.kt` còn có lớp kiểm tra hồ sơ chưa đủ và điều hướng trở lại onboarding.

Vì vậy, thêm nút “Bỏ qua” trên giao diện sẽ chưa đủ. Phải đổi đồng bộ cả hai cổng này.

### 1.5. Home và Live2D

**Bằng chứng:** [Home thu gọn](../../androidApp/src/test/screenshots/s5_home_collapsed_light.png), [menu mở](../../androidApp/src/test/screenshots/s5_home_menu_open.png), [Home tối](../../androidApp/src/test/screenshots/s5_home_collapsed_dark.png).

| Quan sát | Pain point | Quyết định đề xuất |
|---|---|---|
| Căn phòng chiếm gần toàn bộ màn | Đẹp như hình nền nhưng thiếu định hướng sử dụng | Thu thành vùng nhân vật có tỷ lệ rõ |
| Asa nằm thấp, gần thanh điều hướng | Nhân vật chưa thành điểm nhìn chính; chân có thể nằm dưới thanh tab trong ảnh | Bố trí vùng an toàn riêng cho nhân vật |
| Không có tiêu đề, ngày hoặc bước tiếp theo | Người mới khó hiểu mối liên hệ giữa Asa và tiện ích | Thêm lời chào và một việc gợi ý |
| Chat chỉ là nút biểu tượng | Khó biết đây là trò chuyện bằng chữ hay chức năng khác | Dùng nút có nhãn “Nhắn Asa” |
| Báo thức và lịch nằm trong overflow | Tính năng hữu ích bị giảm khả năng tìm thấy | Thêm lối vào có nhãn trên Home |
| Menu mở gồm các đĩa biểu tượng | Phải nhớ nghĩa biểu tượng, khó phân biệt với trang trí | Bỏ menu kiểu này |
| Phòng ở chế độ tối vẫn sáng mạnh | Không phù hợp ngữ cảnh dùng trước ngủ | Làm dịu phần nền phòng trong theme tối |

Không kết luận kích thước Live2D thật từ screenshot giả.

Code `Live2DHomeRequest` hiện chỉ mang trạng thái chuyển động và callback, không mang bộ trang phục để render.

Plan phải giải quyết tính trung thực của việc trang bị thay vì giả định Live2D đã hỗ trợ toàn bộ đồ.

### 1.6. Chat sheet

**Bằng chứng:** [Chat sheet](../../androidApp/src/test/screenshots/s5_home_chat_sheet.png).

| Quan sát | Pain point | Quyết định đề xuất |
|---|---|---|
| Sheet phù hợp trò chuyện ngắn | Giữ được ngữ cảnh gần Asa | Giữ sheet, cải thiện trạng thái mở rộng |
| Tiêu đề chung “Trò chuyện” | Chưa cho biết chế độ trả lời | Thêm trạng thái “Ngoại tuyến” hoặc “Trực tuyến” |
| Nội dung mẫu rất ngắn, khoảng trống lớn | Lần đầu chưa biết nên nói gì | Thêm ba câu mở đầu có thể chỉnh sửa |
| Avatar cả người gửi và người nhận | Chiếm chiều ngang, nhất là chữ lớn | Giữ avatar Asa, bỏ avatar người dùng |
| Có nút loa từng tin | Hữu ích nhưng dễ bị hiểu là nhập giọng nói | Nhãn trợ năng và giải thích “Đọc tin nhắn” rõ ràng |
| Ô nhập bị vô hiệu hóa khi đang gửi theo code | Người dùng không thể chuẩn bị tin tiếp theo | Cho soạn tiếp, vẫn khóa gửi đồng thời |
| Consent dài chứa nhiều thông tin khác nhau | Khó nắm quyết định chính | Tách tóm tắt dữ liệu và phần chi tiết |
| Offline hiện như thông báo sau phản hồi | Người dùng có thể đã kỳ vọng AI trực tuyến | Báo chế độ trước khi gửi |

Code đã có xử lý kéo sheet, mở rộng khi focus và xử lý insets riêng.

Không thay toàn bộ cơ chế sheet trong cùng đợt làm lại UI nếu chưa chứng minh cần thiết.

### 1.7. Nhiệm vụ

**Bằng chứng:** [Nhiệm vụ dạng thẻ](../../androidApp/src/test/screenshots/s5_quests_cards_light.png).

| Quan sát | Pain point | Quyết định đề xuất |
|---|---|---|
| Mỗi nhiệm vụ có ảnh, xu, nhiều dòng trạng thái, nút và vòng tiến độ | Một hành động đơn giản bị trình bày quá nặng | Dùng hàng nhiệm vụ gọn hơn |
| “Đã hoàn thành hôm nay”, “Đạt giới hạn”, “Đã xong” xuất hiện cùng nhau | Lặp thông tin; thành công bị diễn đạt như chạm trần | Chỉ giữ một trạng thái hoàn thành |
| Xu nhận hôm nay được đưa lên đầu | Phần thưởng lấn át ý nghĩa việc đã làm | Đưa số việc hoàn thành lên trước |
| Ngày hiển thị kiểu `2026-11-03 · UTC` | Giống thông tin kỹ thuật | Hiển thị ngày theo cách đọc tiếng Việt |
| Biểu tượng quả cà chua ở việc bắt đầu học/làm | Có thể gợi Pomodoro dù chưa có bộ đếm | Đổi sang biểu tượng phù hợp nội dung |
| Giải thích tự xác nhận nằm ở cuối | Nội dung cần giữ nhưng quá dài khi lặp hàng ngày | Dùng một dòng rõ và phần giải thích mở rộng |

Giữ cơ chế tự xác nhận và chống nhận thưởng lặp.

Không biến nhiệm vụ thành kiểm chứng hoạt động bằng Accessibility Service.

### 1.8. Cửa hàng

**Bằng chứng:** [Lưới cửa hàng](../../androidApp/src/test/screenshots/s5_shop_grid_light.png).

| Quan sát | Pain point | Quyết định đề xuất |
|---|---|---|
| Hình vật phẩm là điểm mạnh | Giúp tạo cảm xúc và mong muốn cá nhân hóa | Giữ tài sản hiện tại |
| Nút mua là dấu cộng | Không rõ thêm vào đâu, mua ngay hay xem chi tiết | Thay bằng CTA có động từ |
| Thẻ có “Chưa mua” và “Chưa đủ xu” | Lặp trạng thái mà chưa chỉ ra cách tiếp tục | Hiển thị “Còn thiếu 70 xu” |
| Đồ sở hữu vẫn có nhiều dấu hiệu như đang bán | Trạng thái mua và sử dụng chưa tách rõ | Dùng nhãn “Đã có”, “Đang mặc”, “Đang đặt” |
| Kho đồ là nút riêng bên dưới nhóm danh mục | Mua và dùng đồ bị chia thành hai màn khác hệ | Gộp vào cùng một khu vực |
| Lưới cố định hai cột | Có nguy cơ ép tên và nút khi chữ lớn | Chuyển một cột khi không đủ chỗ |
| Code đặt chiều cao lưới theo số hàng | Dễ lệch khi nội dung tăng kích thước | Bỏ chiều cao tính bằng hằng số theo hàng |

### 1.9. Kho đồ

**Bằng chứng:** [Kho đồ](../../androidApp/src/test/screenshots/s2_inventory_light.png).

| Quan sát | Pain point | Quyết định đề xuất |
|---|---|---|
| Có xem trước Asa trong phòng | Giúp thấy tác động của trang bị | Giữ, nhưng cho thu gọn |
| Bộ lọc đều trông như nút primary | Không nhận ra danh mục đang chọn | Dùng chip có trạng thái chọn thật |
| `CategoryChip` hiện không đổi phần trình bày theo `selected` | Đây là bất nhất có bằng chứng code | Sửa trạng thái và semantics |
| Mỗi món xếp dọc ảnh, tên, trạng thái, nút | Mật độ thông tin thấp, phải cuộn dài | Dùng hàng hoặc thẻ gọn |
| “Trang bị” dùng cho nhiều loại đồ | Ngôn ngữ giống game, ít cụ thể | Dùng “Mặc”, “Đeo”, “Đặt trong phòng” |
| Preview lớn đứng trên danh sách cuộn riêng | Trên màn thấp, phần dùng đồ có thể bị thu hẹp | Cho preview cuộn cùng nội dung hoặc thu gọn |

### 1.10. House và phòng

**Bằng chứng:** [Tab Nhà](../../androidApp/src/test/screenshots/s5_house_placeholder.png), [phòng có trang trí](../../androidApp/src/test/screenshots/s2_room_decor_5.png).

| Quan sát | Pain point | Quyết định đề xuất |
|---|---|---|
| Tab Nhà có nút bị vô hiệu hóa và thông báo đang phát triển | Một phần tư thanh tab dành cho điểm đến không hữu ích | Bỏ tab Nhà độc lập |
| Đồ trang trí thực tế đã xuất hiện trong phòng | Tài sản và hành vi có giá trị đang tồn tại | Giữ trong “Góc Asa” |
| Tên Nhà, Kho đồ và Trang trí phân tán | Người dùng phải tự ghép các khái niệm | Gom thành một khu vực cá nhân hóa |
| Chưa có công cụ xây phòng tự do | Nếu hứa “xây nhà” sẽ vượt năng lực hiện tại | Dùng đúng ngôn ngữ “Trang trí phòng” |

### 1.11. Báo thức

**Bằng chứng:** [Danh sách báo thức](../../androidApp/src/test/screenshots/s3_alarm_list_light.png), [đang reo](../../androidApp/src/test/screenshots/s3_ringing_light.png), [consent exact alarm](../../androidApp/src/test/screenshots/s3_exact_consent_light.png).

| Quan sát | Pain point | Quyết định đề xuất |
|---|---|---|
| Nút cấp quyền đứng trước nút thêm | Người dùng chưa tạo báo thức đã gặp yêu cầu hệ thống | Đặt hành động tạo lên trước |
| Nhiều nút tím cùng độ nổi bật | Không có trọng tâm rõ | Một CTA chính, các mục xử lý phụ |
| Trạng thái pin, thông báo và màn khóa kéo dài | Người mới khó hiểu cái nào thật sự cần | Gom thành thẻ trạng thái có mở rộng |
| Sửa giờ bằng các nút tăng giảm từng đơn vị | Tốn thao tác khi đổi giờ xa | Dùng bộ chọn giờ và nhập số |
| Nút “Xóa” nằm cạnh “Sửa” trên từng hàng | Dễ chạm nhầm | Chuyển xóa vào trình sửa |
| Màn reo có giờ lớn và nút dừng rõ | Nền tốt | Giữ độ rõ và giảm phần trang trí khi màn thấp |
| Trình bày reo chưa chứng minh ở màn thấp và chữ lớn | Có thể đẩy nút quan trọng xuống dưới | Ưu tiên giờ và nút dừng trong vùng nhìn thấy |

Giữ nguyên việc ẩn nhãn riêng tư trên màn khóa theo hành vi đã có.

Không để thay đổi giao diện làm suy yếu xử lý chuông, báo lại hoặc thưởng chống lặp.

### 1.12. Overlay và bubble

**Bằng chứng:** [Consent overlay](../../androidApp/src/test/screenshots/s4_overlay_consent_light.png), [bảng thao tác bubble](../../androidApp/src/test/screenshots/s4_bubble_panel_light.png).

| Quan sát | Pain point | Quyết định đề xuất |
|---|---|---|
| Consent giải thích rõ không đọc nội dung ứng dụng khác | Tạo niềm tin | Giữ ý nghĩa này |
| Chưa có hình xem trước ngay trong consent | Người mới khó hình dung kết quả | Thêm xem trước trong app |
| “Mở cài đặt” và “Để sau” đều là nút filled | Hai quyết định tranh nhau thị giác | Phân cấp primary và secondary |
| Bảng thao tác có năm nút dài tương đương | Dễ nhầm thao tác điều hướng với ẩn/tắt | Nhóm điều hướng và kiểm soát hiển thị |
| “Ẩn” và “Tắt” chưa giải thích khác biệt | Người dùng khó đoán khi nào Asa trở lại | Đổi copy theo hành vi thực tế |
| Screenshot chụp panel trong môi trường kiểm thử | Không chứng minh vị trí ngoài app hoặc giới hạn OEM | Bắt buộc kiểm tra thiết bị riêng |

### 1.13. Lịch tuần và nhập bằng câu

**Bằng chứng:** [Lịch tuần](../../androidApp/src/test/screenshots/s9_schedule_week_light.png), [nhập bằng câu](../../androidApp/src/test/screenshots/s9_schedule_ai_light.png), [danh sách khi chữ lớn](../../androidApp/src/test/screenshots/s9_schedule_week_large_light.png).

| Quan sát | Pain point | Quyết định đề xuất |
|---|---|---|
| Bảy cột xuất hiện đồng thời trên điện thoại | Tên việc và giờ bị ép hẹp | Mặc định dùng danh sách theo ngày |
| Tên “Lịch trình” chưa nhấn mạnh đây là mẫu lặp tuần | Có thể bị hiểu là lịch đầy đủ theo ngày tháng | Thêm nhãn “Lặp mỗi tuần” rõ |
| Nút “Thêm” mở nhập tay, nút cộng nổi mở nhập bằng câu | Cùng biểu tượng thêm nhưng khác kết quả | Một nút thêm, chọn cách nhập có nhãn |
| Ví dụ “8:30 đến 6h” mơ hồ | Có thể tạo dự thảo khác ý người dùng | Dùng ví dụ giờ 24 giờ rõ ràng |
| Luồng đã có bước xem trước | Là điểm đúng cần giữ | Làm rõ thứ, giờ và ảnh hưởng xung đột |
| Lịch giới hạn 06:00–22:00 | Chưa phù hợp người làm ca hoặc học muộn | Giữ giới hạn trong P0 và công khai ngay trong trình nhập |
| Đã có dạng danh sách cho TalkBack/chữ lớn | Không phải khoảng trống hoàn toàn về tiếp cận | Cho mọi người chủ động chọn dạng này |
| Gọi `/v1/schedule/interpret` gửi câu và mã cài đặt | Đây là luồng dữ liệu ra ngoài cần được giải thích riêng | Thêm consent đúng trước lần gửi |

Code hiện phân biệt lịch mẫu trong khung giờ, lịch ngoài khung cũ và lịch theo ngày cũ.

Thiết kế mới phải giữ khả năng xem dữ liệu cũ; không ẩn hoặc xóa vì không vừa giao diện mới.

### 1.14. Cài đặt

**Bằng chứng:** [Cài đặt Asa nổi](../../androidApp/src/test/screenshots/s4_settings_floating_light.png), [cài đặt nhân vật](../../androidApp/src/test/screenshots/s6_settings_character_toggle.png).

| Quan sát | Pain point | Quyết định đề xuất |
|---|---|---|
| Còn dòng “Các tùy chọn cài đặt sẽ có trong bản cập nhật sau” | Mâu thuẫn với các tùy chọn đang dùng được | Bỏ placeholder |
| Điều khiển âm thanh, overlay, nhân vật và giấy phép nối tiếp | Khó quét tìm | Chia nhóm theo nhu cầu |
| Hiện “Model: Hiyori” trong fixture | Thuật ngữ kỹ thuật và không đại diện chắc chắn model runtime hiện tại | Đưa thông tin model vào mục giới thiệu kỹ thuật |
| Có thông tin giấy phép trực tiếp | Cần giữ nhưng không nên chen vào luồng chỉnh hàng ngày | Chuyển vào “Giới thiệu và giấy phép” |
| Chưa có một nơi giải thích ngoại tuyến/trực tuyến dễ hiểu | Người dùng khó hiểu phần nào cần mạng | Thêm mục dữ liệu và trò chuyện |
| Có `themeChoice` trong dữ liệu nhưng UI theme chủ yếu bám hệ thống | Có nền để hoàn thiện lựa chọn | Bổ sung “Theo máy / Sáng / Tối” |

### 1.15. Consent và khả năng tiếp cận xuyên suốt

| Vấn đề | Bằng chứng | Hướng sửa |
|---|---|---|
| Từ chối và đồng ý có độ nổi bật gần nhau | Exact alarm và overlay screenshot | Một primary, một secondary rõ, đều dễ chạm |
| Một phần nội dung bị lặp | Exact alarm nhắc gần đúng trong thân và dòng tiếp theo | Tóm tắt một lần, mở rộng chi tiết |
| Nhiều cảnh báo hiển thị đồng thời | Danh sách báo thức | Hiển thị theo vấn đề hiện hữu và mức ảnh hưởng |
| Dựa vào biểu tượng để tìm tiện ích | Menu Home | Thêm nhãn nhìn thấy |
| Bộ lọc không phản ánh chọn | Inventory screenshot và code | Selected state bằng màu, dấu và semantics |
| Điểm chạm tự dựng cần rà lại | Ô lịch và bộ chọn ngày trong code | Đủ 48dp, không chồng vùng chạm |
| Thành công lặp nhiều nhãn | Nhiệm vụ | Một thông báo rõ, không đọc lặp trên TalkBack |
| Khả năng dùng trên màn thấp chưa được chứng minh | Kích thước fixture | Thêm ảnh và kiểm thử ở viewport thực tế |

## 2. Người dùng mục tiêu, hướng thiết kế và nguyên tắc Gen Z

### 2.1. Ba chân dung làm việc

Các chân dung này dùng để kiểm tra quyết định thiết kế, chưa phải kết quả nghiên cứu người dùng.

| Chân dung | Bối cảnh | Việc cần giải quyết | Điều dễ khiến rời app |
|---|---|---|---|
| Linh, 17 tuổi, học sinh | Lịch học dày, dùng điện thoại theo đợt ngắn | Dậy đúng giờ, nhìn nhanh lịch học, có chút động viên | Điền hồ sơ dài, lời nhắc như bị quản lý |
| Minh, 21 tuổi, sinh viên | Lịch học và làm thêm thay đổi | Nhìn việc sắp tới, hoàn thành một việc nhỏ, cá nhân hóa Asa | Quá nhiều tab, không hiểu chỗ mua và dùng đồ |
| An, 25 tuổi, mới đi làm | Dùng app buổi sáng và trước ngủ | Báo thức dễ tin cậy, giao diện dễ chịu, trò chuyện ngắn | Giao diện trẻ con, tiếng tự phát, thông báo gây áp lực |

Không mặc định người thích anime sẽ thích ngôn ngữ nhập vai hoặc gamification dày.

Không mặc định người dùng trẻ muốn chia sẻ tuổi, giới tính hay nghề nghiệp để bắt đầu.

### 2.2. Hướng thiết kế được chọn

**“Dịu, rõ và có người ở cùng.”**

AsaLife giúp người dùng bắt đầu một việc nhỏ, nhìn được nhịp ngày và có một góc riêng để quay lại.

| Thành phần | Hướng chọn | Đánh đổi chấp nhận |
|---|---|---|
| Thẩm mỹ | Mềm, hiện đại, có chất anime | Giảm mức phủ của tranh phòng trên các màn tiện ích |
| Nhân vật | Asa là điểm cảm xúc chính | Không cần Asa xuất hiện lớn trên mọi màn |
| Năng suất | Hỗ trợ nhẹ, ít hành động mỗi lần | Không trở thành ứng dụng quản lý dự án |
| Phần thưởng | Xu tạo niềm vui phụ | Không dùng xu làm thông điệp chính của ngày |
| Cá nhân hóa | Tự nguyện và theo ngữ cảnh | Không có hồ sơ đầy đủ ngay lần mở đầu |
| Mạng | Giá trị cốt lõi hoạt động trên máy | Chat trực tuyến chỉ hiện khi hạ tầng sẵn sàng |
| Điều hướng | Nhãn dễ hiểu, ít tầng | Giảm cảm giác Home là một căn phòng toàn màn |

### 2.3. Mười nguyên tắc thiết kế

| Nguyên tắc | Áp dụng cụ thể | Điều cần tránh |
|---|---|---|
| 1. Giá trị trước hồ sơ | Vào Home sau một màn chào | Hỏi nhân khẩu học để mở khóa ứng dụng |
| 2. Mỗi vùng có một việc chính | Home gợi một việc; báo thức có một nút thêm | Nhiều nút filled tranh nhau |
| 3. Nhìn thấy được trước khi phải nhớ | Tiện ích có nhãn | Chỉ dùng biểu tượng hoặc cử chỉ bí mật |
| 4. Đồng hành không gây nợ cảm xúc | “Làm một chút cũng được” | Asa buồn vì người dùng không mở app |
| 5. Thành công nhỏ có kết thúc | Xác nhận hoàn thành rồi trả lại quyền chủ động | Chuỗi popup nhận thưởng |
| 6. Trạng thái phải trung thực | Nêu rõ ngoại tuyến và khả năng hiển thị đồ | Gọi phản hồi kịch bản là AI hiểu mọi thứ |
| 7. Tự nguyện và dễ dừng | TTS, overlay, lời nhắc mặc định tắt cho người mới | Tự bật sau onboarding |
| 8. Dùng được bằng một tay | CTA chính gần vùng giữa và dưới màn | Thao tác thường xuyên chỉ ở góc trên |
| 9. Tiếng Việt tự nhiên | Câu ngắn, có dấu, xưng mình–bạn | Nhồi slang, teencode hoặc từ kỹ thuật |
| 10. Tiếp cận là tiêu chí nền | Chữ lớn, TalkBack và giảm chuyển động từ đầu | Chỉ sửa sau khi chốt hình ảnh |

### 2.4. Chỉ số đánh giá đề xuất

Các con số dưới đây là mục tiêu, không phải kết quả hiện tại.

| Mục tiêu | Định nghĩa | Ngưỡng nghiệm thu đề xuất |
|---|---|---|
| Hiểu giá trị lần đầu | Người thử diễn đạt được AsaLife giúp gì | Ít nhất 7/8 người thử |
| Vào được trải nghiệm | Từ mở app đến Home có thể thao tác | Dưới 60 giây, không cần mạng hoặc quyền đặc biệt |
| Tìm báo thức | Từ Home đến danh sách báo thức | Một lần chạm vào lối tắt có nhãn |
| Tìm lịch | Từ Home đến lịch hôm nay | Một lần chạm |
| Hoàn thành việc nhỏ | Từ Home đến lưu hoàn thành một việc đang hiển thị | Không quá hai lần chạm |
| Hiểu chế độ chat | Phân biệt ngoại tuyến và trực tuyến | Ít nhất 7/8 người thử |
| Dùng đồ đã mua | Tìm và áp dụng một món sở hữu | Ít nhất 7/8 người làm được không hướng dẫn |
| Kiểm soát overlay | Tắt được Asa nổi | Một thao tác trong panel hoặc Cài đặt |
| Dùng chữ lớn | Hoàn thành các luồng chính ở mức 200% | Không mất nút, thông tin hoặc chức năng |

Thời gian thực hiện việc ngoài đời không tính vào chỉ số thao tác UI.

Không khuyến khích đánh dấu hoàn thành việc chưa làm để đạt chỉ số.

## 3. Hệ thống thiết kế

### 3.1. Định hướng hình ảnh

Giữ nhận diện tím, hồng và phòng ấm hiện có.

Giảm diện tích màu hồng lớn; tăng nền trung tính để nội dung và tranh không cạnh tranh.

Dùng hình minh họa có chủ đích ở Home, Góc Asa và trạng thái trống.

Các màn báo thức, cài đặt và nhập liệu ưu tiên sự rõ ràng.

Không thêm hệ asset mới trong P0 nếu tài sản hiện tại đáp ứng được.

### 3.2. Token màu nền và chữ

Tên token dưới đây là đề xuất thiết kế, chưa phải class hoặc API hiện có.

| Token đề xuất | Sáng | Tối | Công dụng |
|---|---|---|---|
| `background` | `#FAF8FC` | `#17131D` | Nền ứng dụng |
| `surface` | `#FFFFFF` | `#211B29` | Thẻ, sheet, thanh công cụ |
| `surfaceRaised` | `#F0EBF6` | `#2C2535` | Vùng nổi hoặc vùng chọn phụ |
| `onSurface` | `#292332` | `#F5EFF8` | Chữ chính |
| `onSurfaceVariant` | `#655C70` | `#C4B9CE` | Chữ mô tả |
| `outline` | `#887B96` | `#988BA5` | Viền cần nhận diện |
| `divider` | `#DED7E6` | `#483F52` | Phân cách trang trí |
| `scrim` | Đen 32% | Đen 48% | Nền phía sau hộp thoại |

`divider` không dùng làm ranh giới duy nhất của ô nhập hoặc điều khiển cần nhận diện.

Không dùng độ mờ để làm nhạt toàn bộ nội dung trạng thái lỗi.

### 3.3. Token thương hiệu và ngữ nghĩa

| Token đề xuất | Sáng | Tối | Công dụng |
|---|---|---|---|
| `primary` | `#6F5AA8` | `#D4C4FF` | CTA chính, mục đang chọn |
| `onPrimary` | `#FFFFFF` | `#351F63` | Chữ trên primary |
| `primaryContainer` | `#E6DEFF` | `#493769` | Vùng nhấn nhẹ |
| `onPrimaryContainer` | `#241448` | `#EDE4FF` | Chữ trên vùng nhấn |
| `secondary` | `#9A4565` | `#F2B7CE` | Điểm nhấn hồng |
| `onSecondary` | `#FFFFFF` | `#52243A` | Chữ trên secondary |
| `secondaryContainer` | `#F8E2EC` | `#512F40` | Bong bóng hoặc thẻ cảm xúc |
| `onSecondaryContainer` | `#54233A` | `#FFDCE9` | Chữ tương ứng |
| `success` | `#256C51` | `#9CDBB8` | Thành công |
| `successContainer` | `#E2F2E9` | `#193D2D` | Nền thành công |
| `warning` | `#805200` | `#F0CC83` | Khả năng bị giới hạn |
| `warningContainer` | `#FFF0CF` | `#43331A` | Nền cảnh báo |
| `error` | `#AA3346` | `#FFB2BD` | Lỗi cần xử lý |
| `errorContainer` | `#FCE4E8` | `#4B2330` | Nền lỗi |
| `info` | `#285C90` | `#ACCDF5` | Thông tin trung tính |
| `infoContainer` | `#E4EFFB` | `#23374D` | Nền thông tin |

Mỗi màu trạng thái phải đi kèm chữ hoặc biểu tượng.

Không dùng màu hồng làm dấu hiệu lỗi.

### 3.4. Kiểm tra tương phản

Đã tính thử bằng công thức độ chói tương đối cho một số cặp màu đặc trong bảng đề xuất:

| Cặp màu | Tỷ lệ xấp xỉ |
|---|---:|
| Chữ trắng trên primary sáng | 5,67:1 |
| Chữ trắng trên secondary sáng | 6,15:1 |
| Chữ chính trên background sáng | 14,41:1 |
| Chữ phụ trên surface sáng | 6,33:1 |
| Outline trên surface sáng | 3,95:1 |
| Chữ primary tối trên nền primary tối | 8,60:1 |
| Chữ chính trên surface tối | 14,83:1 |
| Chữ phụ trên surface tối | 8,92:1 |

Đây chưa phải kết quả kiểm định toàn bộ giao diện.

Mục tiêu là chữ thường đạt ít nhất 4,5:1; chữ lớn đạt ít nhất 3:1. Phải đo lại các tổ hợp thật, đặc biệt khi có ảnh và lớp trong suốt. [Tham chiếu W3C](https://www.w3.org/WAI/WCAG22/Understanding/contrast-minimum.html).

### 3.5. Màu căn phòng và chế độ tối

| Thành phần | Sáng | Tối |
|---|---|---|
| Phòng | Giữ tông ấm hiện tại | Thêm lớp làm dịu riêng trên nền phòng |
| Asa | Giữ màu tài sản gốc | Giữ khả năng nhận diện nhân vật |
| Chữ trên tranh | Đặt trên surface đủ đục | Đặt trên surface đủ đục |
| Thanh điều hướng | Nền rõ, không xuyên qua chân Asa | Nền tối rõ |
| Preview đồ | Nền trung tính dịu | Nền tối phù hợp tài sản |

Không áp một lớp tối lên cả nhân vật, chữ và phòng cùng lúc.

Chưa tạo bộ tranh phòng đêm mới trong P0.

### 3.6. Typography

**Font đề xuất:** Be Vietnam Pro, đóng gói các trọng lượng cần dùng để hoạt động ngoại tuyến.

Font có bộ ký tự tiếng Việt và giấy phép OFL theo metadata của Google Fonts. [Nguồn font](https://raw.githubusercontent.com/google/fonts/main/ofl/bevietnampro/METADATA.pb).

Chỉ đóng gói trọng lượng 400, 500 và 600 trong vòng đầu.

Dùng font hệ thống làm dự phòng.

| Vai trò | Cỡ / giãn dòng | Độ đậm | Ví dụ |
|---|---|---:|---|
| Giờ báo thức đang reo | 56 / 64sp | 500 | `07:00` |
| Tiêu đề trang | 26 / 34sp | 600 | “Việc nhỏ hôm nay” |
| Tiêu đề khu vực | 20 / 28sp | 600 | “Sắp tới” |
| Tiêu đề thẻ | 18 / 26sp | 600 | “Bắt đầu buổi học” |
| Nội dung chính | 16 / 24sp | 400 | Nội dung hội thoại |
| Nội dung phụ | 14 / 21sp | 400 | Mô tả, thời gian |
| Nhãn nút | 15 / 22sp | 600 | “Thêm báo thức” |
| Chú thích | 12 / 18sp | 500 | Nhãn phụ ngắn |

Quy tắc:

- Không viết hoa toàn bộ nhãn nút.
- Không giảm cỡ chữ để ép nội dung vừa bố cục.
- Không cắt nhãn CTA quan trọng bằng dấu ba chấm.
- Tên vật phẩm tối đa hai dòng trước khi mở chi tiết.
- Thông tin cảnh báo cho phép xuống dòng.
- Kiểm tra dấu tiếng Việt ở cả chữ thường và chữ đậm.
- Kiểm tra tên dài, tên có ký tự kết hợp và nội dung hỗn hợp Việt–Anh.
- Giờ dùng chữ số có độ rộng ổn định nếu font hỗ trợ.
- Không dùng font trang trí cho nội dung thao tác.

### 3.7. Khoảng cách, bo góc và độ nổi

| Hạng mục | Quy chuẩn |
|---|---|
| Bước khoảng cách | 4, 8, 12, 16, 24, 32dp |
| Lề màn hình | 16dp trên điện thoại |
| Khoảng giữa nhóm nội dung | 24dp |
| Khoảng trong thẻ | 16dp |
| Khoảng giữa các hàng liên quan | 8–12dp |
| Bo góc ô nhập và nút | 14–16dp |
| Bo góc thẻ | 20dp |
| Bo góc sheet phía trên | 28dp |
| Chip | Bo tròn, nhưng có trạng thái chọn rõ |
| Độ nổi thẻ thông thường | 0–1dp |
| Thanh nổi hoặc sheet | 3–8dp, dùng có chủ đích |
| Viền | 1dp khi cần phân biệt điều khiển |

Không lồng nhiều thẻ bo góc chỉ để tạo trang trí.

Ưu tiên phân nhóm bằng khoảng cách trước khi thêm đường viền.

### 3.8. Danh mục component

Các tên dưới đây mô tả thành phần cần có; không khẳng định chúng đã tồn tại trong repo.

| Thành phần | Biến thể | Quy tắc chính |
|---|---|---|
| Nút chính | Bình thường, đang xử lý, vô hiệu | Một nút chính trên một vùng quyết định |
| Nút phụ | Outlined hoặc tonal | Hành động thay thế |
| Nút chữ | Điều hướng phụ, hủy | Vẫn đủ vùng chạm |
| Nút biểu tượng | Có nhãn trợ năng | Chỉ dùng biểu tượng quen thuộc |
| Chip chọn | Một chọn, nhiều chọn | Có selected state và semantics |
| Thẻ việc nhỏ | Chưa xong, đang lưu, đã xong, lỗi | Một hành động chính |
| Thẻ báo thức | Bật, tắt, giới hạn quyền | Giờ và công tắc là trọng tâm |
| Thẻ trạng thái quyền | Ổn, hạn chế, lỗi | Có một hành động khắc phục phù hợp |
| Thẻ vật phẩm | Có thể mua, thiếu xu, đã có, đang dùng | CTA bằng động từ |
| Hàng đồ sở hữu | Mặc, đeo, ăn, đặt trong phòng | Phản hồi sau khi lưu |
| Sheet | Chọn nhanh, chi tiết vật phẩm, chat | Có nút đóng; không phụ thuộc kéo |
| Hộp thoại | Xác nhận xóa hoặc thay thế | Nói rõ dữ liệu bị ảnh hưởng |
| Thanh tab | Bốn mục có nhãn | Nhãn luôn nhìn thấy |
| Snackbar | Thành công, thao tác phụ | Không dùng cho lỗi cần người dùng đọc lâu |
| Thông báo trong vùng | Lỗi lưu, thiếu quyền | Nằm gần nội dung liên quan |
| Trạng thái trống | Một minh họa nhỏ, một CTA | Nêu việc có thể làm tiếp |
| Trạng thái tải | Khung tĩnh hoặc chỉ báo | Không giả nội dung đã có |
| Trạng thái lỗi | Giải thích ngắn, thử lại | Giữ dữ liệu người dùng đang nhập |
| Hàng cài đặt | Điều hướng, công tắc, lựa chọn | Nhãn và mô tả tách rõ |

### 3.9. Quy tắc trạng thái dùng chung

| Trạng thái | Hành vi |
|---|---|
| Đang đọc dữ liệu cục bộ | Giữ bố cục ổn định, tránh nhấp nháy toàn màn |
| Danh sách rỗng | Giải thích rỗng bình thường và chỉ ra bước tiếp |
| Đang lưu | Khóa thao tác gây lặp, giữ chiều rộng nút |
| Lưu thành công | Cập nhật trạng thái sau kết quả lưu xác nhận |
| Lưu thất bại | Giữ bản nháp, đặt lỗi gần thao tác |
| Chưa rõ giao dịch đã hoàn tất | Đối soát trạng thái, không tự trừ xu lại |
| Mất mạng | Chỉ ảnh hưởng phần trực tuyến |
| Thiếu quyền | Cho dùng phần còn lại, có lối bật lại |
| Máy không hỗ trợ | Nêu giới hạn bằng tiếng Việt, có phương án phù hợp |

Không dùng spinner cho thao tác đã biết là không khả dụng.

Không tự tải lại toàn app khi một phần dữ liệu lỗi.

### 3.10. Chuyển động

| Tình huống | Thời lượng đề xuất | Cách chuyển |
|---|---:|---|
| Nhấn nút | 80–120ms | Đổi trạng thái nhẹ |
| Đổi chip | 120–160ms | Màu và dấu chọn |
| Hiện snackbar | 160–200ms | Mờ vào hoặc trượt ngắn |
| Chuyển trang | 180–240ms | Mờ và dịch nhẹ |
| Mở sheet | 220–280ms | Chuyển động giảm tốc |
| Asa ăn mừng | 600–1.000ms | Một lần, sau thành công |
| Phản hồi chạm Asa | Theo tài sản sẵn có | Không khóa thao tác khác |

Đường cong mặc định: giảm tốc mềm, có thể dùng `cubic-bezier(0.2, 0, 0, 1)` khi triển khai phù hợp API hiện tại.

Không thêm thư viện chuyển động.

Giữ giới hạn khung hình và quản lý vòng đời Live2D hiện có làm nền.

### 3.11. Giảm chuyển động

- Tôn trọng thiết lập giảm hoặc tắt chuyển động của hệ thống.
- Mở rộng cơ chế giảm chuyển động đã có ở onboarding sang các vùng khác.
- Không trượt toàn màn khi chế độ này bật.
- Không chạy hiệu ứng xu bay.
- Dùng trạng thái Asa tĩnh phù hợp hoặc frame ổn định.
- Chữ và trạng thái thành công vẫn phải hiển thị đầy đủ.
- Chuyển động không được là cách duy nhất truyền đạt kết quả.
- Khi rời Home hoặc mở bề mặt che nhân vật, dừng chuyển động không cần thiết.
- Không đọc lặp nội dung biểu cảm trên TalkBack khi Asa chuyển frame.

### 3.12. Tính cách Asa

**Giọng mặc định:** Mình–bạn, ấm áp, ngắn, tôn trọng quyền tự quyết.

| Ngữ cảnh | Biểu cảm đề xuất | Câu mẫu |
|---|---|---|
| Lần đầu | Vui nhẹ | “Mình là Asa. Cùng làm ngày hôm nay nhẹ hơn nhé.” |
| Mở Home | Bình thường hoặc vui | “Chào bạn. Mình bắt đầu từ một việc nhỏ nhé?” |
| Hoàn thành việc | Ăn mừng ngắn | “Xong một việc rồi. Bạn làm tốt lắm.” |
| Không có lịch | Bình thường | “Hôm nay chưa có lịch. Bạn muốn thêm một việc không?” |
| Buổi tối | Buồn ngủ nhẹ | “Mình chậm lại một chút nhé.” |
| Lỗi mạng | Bình thường | “Chưa kết nối được. Mình vẫn ở đây với vài câu trả lời có sẵn.” |
| Thiếu quyền | Bình thường | Dùng copy hướng dẫn, không nài nỉ |
| Xóa dữ liệu | Không biểu cảm gây cảm xúc | Nội dung trung tính, rõ hậu quả |

Các trạng thái sprite hiện có gồm `IDLE`, `HAPPY`, `SLEEPY`, `TALKING`, `CELEBRATING`.

Không giả định mọi biểu cảm sprite đều có ánh xạ Live2D tương đương.

### 3.13. Quy tắc lời thoại

| Nên dùng | Không dùng |
|---|---|
| “Bạn muốn làm tiếp hay nghỉ một chút?” | “Bạn lại bỏ cuộc rồi.” |
| “Hôm nay mình làm được một việc.” | “Bạn đang tụt lại.” |
| “Có thể bật sau trong Cài đặt.” | “Bật ngay để Asa không buồn.” |
| “Nhắn Asa” | “Triệu hồi trợ lý AI toàn năng” |
| “Đã thêm vào đồ của mình.” | “Vật phẩm đã được cấp phát thành công.” |
| “Chưa lưu được. Thử lại nhé.” | “Đã xảy ra lỗi không xác định.” |

Không dùng quan hệ lãng mạn mặc định.

Không khẳng định Asa là người thật hoặc có nhu cầu được người dùng chăm sóc.

Không thêm chỉ số đói, buồn hoặc tình cảm giảm khi vắng mặt.

### 3.14. Khả năng tiếp cận

Điểm chạm tương tác tối thiểu 48 × 48dp; ưu tiên component có semantics chuẩn của Compose. [Hướng dẫn Android](https://developer.android.com/develop/ui/compose/accessibility/api-defaults).

| Hạng mục | Yêu cầu |
|---|---|
| TalkBack | Có nhãn, vai trò, trạng thái chọn và trạng thái bật/tắt |
| Thứ tự đọc | Theo thứ tự thị giác, không nhảy vào hình nền |
| Ảnh trang trí | Loại khỏi cây trợ năng |
| Asa có thể chạm | Nhãn mô tả hành động, không chỉ mô tả ngoại hình |
| Chữ lớn | Kiểm tra 100%, 130%, 160%, 200% |
| Điểm chạm | Đủ 48dp và không chồng nhau |
| Màu sắc | Luôn có chữ hoặc biểu tượng bổ sung |
| Sheet | Có nút đóng và hành động mở rộng nhìn thấy |
| Bàn phím | Focus hợp lý, không che CTA quan trọng |
| Thời gian | Nhập giờ bằng số được, không phụ thuộc vòng xoay |
| Lịch | Luôn có dạng danh sách |
| Chuông | Nút dừng không phụ thuộc vuốt hoặc giải đố |
| TTS | Có nút dừng, không tự bật cho người mới |

Hỗ trợ TalkBack bằng semantics của ứng dụng không đồng nghĩa thêm Accessibility Service.

AsaLife tiếp tục không khai báo hoặc sử dụng Accessibility Service.

## 4. Cấu trúc thông tin, điều hướng và luồng chính

### 4.1. Thanh điều hướng đề xuất

**Chọn bốn tab: Hôm nay · Việc nhỏ · Lịch · Góc Asa.**

| Tab | Vai trò | Nội dung chính |
|---|---|---|
| Hôm nay | Điểm vào cảm xúc và hành động ngắn | Asa, việc gợi ý, lịch sắp tới, báo thức |
| Việc nhỏ | Xem và hoàn thành các nhiệm vụ ngày | Ba nhiệm vụ hiện có |
| Lịch | Quản lý nhịp ngày | Lịch trình và báo thức |
| Góc Asa | Cá nhân hóa và dùng phần thưởng | Đồ của mình, cửa hàng, trang trí phòng |

Cài đặt nằm ở nút có nhãn “Cài đặt” trên các màn gốc phù hợp.

Chat là sheet mở từ “Nhắn Asa” trên Home.

Không thêm tab Chat trong đợt này.

### 4.2. Sơ đồ điều hướng

```mermaid
flowchart TD
    A["Khởi động"] --> B{"Đã xem phần chào?"}
    B -- "Chưa" --> C["Chào Asa · Tên tùy chọn"]
    B -- "Rồi" --> H["Hôm nay"]
    C --> H

    H --> V["Việc nhỏ"]
    H --> L["Lịch"]
    H --> G["Góc Asa"]

    H --> CH["Sheet Nhắn Asa"]
    H --> ST["Cài đặt"]

    L --> LT["Lịch trình"]
    L --> BA["Báo thức"]
    LT --> LE["Thêm hoặc sửa lịch"]
    LT --> AI["Nhập bằng câu · Khi khả dụng"]
    BA --> BE["Thêm hoặc sửa báo thức"]
    BE --> EC["Giải thích quyền đúng ngữ cảnh"]

    G --> OWN["Đồ của mình"]
    G --> SHOP["Cửa hàng"]
    OWN --> ROOM["Danh mục Trang trí"]
    SHOP --> ITEM["Chi tiết và mua"]
    ITEM --> OWN
```

Đây là sơ đồ thông tin, không phải tên route Kotlin đã tồn tại.

Khi code, chọn cấu trúc route nhỏ nhất phù hợp navigation hiện tại.

### 4.3. Thay đổi so với hiện tại

| Hiện tại | Đề xuất | Lý do |
|---|---|---|
| Trang chủ | Hôm nay | Cho biết đây là nơi nhìn nhịp ngày |
| Nhiệm vụ | Việc nhỏ | Giảm sắc thái nghĩa vụ |
| Cửa hàng là tab riêng | Cửa hàng trong Góc Asa | Mua gắn với sử dụng và xem trước |
| Nhà là tab placeholder | Bỏ tab độc lập | Không dẫn vào điểm đến rỗng |
| Báo thức trong overflow | Trong Lịch và shortcut Home | Dễ tìm từ nhu cầu thực tế |
| Lịch trình trong overflow | Tab Lịch | Tăng khả năng sử dụng thường ngày |
| Kho đồ là màn tách biệt | Đồ của mình trong Góc Asa | Cùng mô hình vật phẩm |
| Cài đặt trong menu biểu tượng | Nút có nhãn | Dễ nhận biết |
| Chat bằng FAB | Nút “Nhắn Asa” | Rõ hành động |

Đánh đổi: người quen bản cũ phải học vị trí mới của Cửa hàng.

Bù lại, Home không còn menu tiện ích khó đoán và tab Nhà không còn ngõ cụt.

### 4.4. Phân tầng trong tab Lịch

| Tầng | Lựa chọn | Mặc định |
|---|---|---|
| Nội dung | Lịch trình / Báo thức | Lần dùng gần nhất; lần đầu là Lịch trình |
| Dạng xem lịch trình | Ngày / Tuần | Ngày |
| Ngày đang xem | Thứ Hai đến Chủ nhật | Ngày hiện tại |

Không hiển thị cả ba tầng thành ba thanh tab ngang dày đặc.

Lịch trình/Báo thức là điều hướng chính trong màn.

Ngày/Tuần dùng điều khiển nhỏ hơn ở phần lịch trình.

### 4.5. Quy tắc quay lại và giữ trạng thái

| Tình huống | Hành vi |
|---|---|
| Đổi tab | Giữ vị trí cuộn và lựa chọn của từng tab |
| Chạm tab đang chọn | Không tạo bản sao màn |
| Back trong sheet | Đóng sheet theo quy tắc bàn phím trước |
| Back trong trình sửa có thay đổi | Hỏi bỏ thay đổi khi có nguy cơ mất bản nháp |
| Back từ tab khác | Về Hôm nay, sau đó mới thoát |
| Mở báo thức từ shortcut | Chọn đúng mục Báo thức trong Lịch |
| Mở từ bubble | Đến đúng nội dung, không nhân đôi Home |
| Mở từ thông báo chat | Mở Home và sheet chat một lần |
| Mở báo thức đang reo | Ưu tiên phiên reo, không chèn onboarding |
| Process bị hủy | Khôi phục dữ liệu đã lưu; bản nháp theo khả năng lưu hiện có |

### 4.6. Ánh xạ điểm đến cũ

| Điểm đến hiện có | Đích sau thay đổi |
|---|---|
| `Home` | Hôm nay |
| `Quests` | Việc nhỏ |
| `Shop` | Góc Asa → Cửa hàng |
| `Inventory` | Góc Asa → Đồ của mình |
| `House` | Góc Asa → Đồ của mình → Trang trí |
| `Schedule` | Lịch → Lịch trình |
| `Alarms` | Lịch → Báo thức |
| `Settings` | Cài đặt |
| `Chat` nếu còn caller | Home và mở sheet chat |

Không xóa route hoặc callback cũ trước khi kiểm kê caller, bubble và thông báo.

Có thể giữ lớp ánh xạ tương thích nhỏ nếu thật sự có caller cần nó.

### 4.7. Luồng lần đầu dưới 60 giây

| Bước | Nội dung | Thời gian mục tiêu |
|---|---|---:|
| 1 | Mở màn chào có Asa và một câu giá trị | 3–8 giây |
| 2 | Chọn “Vào cùng Asa” hoặc đặt tên tùy chọn | 0–15 giây |
| 3 | Vào Home với một việc nhỏ và tiện ích có nhãn | 3–8 giây |
| 4 | Người dùng chọn xem việc, đặt báo thức hoặc nhắn Asa | 5–20 giây |

Không xin quyền thông báo, exact alarm hoặc overlay ở phần chào.

Không gọi mạng để hoàn thành onboarding.

Không bắt chọn mục tiêu nếu lựa chọn đó không thay đổi trải nghiệm ngay.

Quà 50 xu hiện có được giới thiệu nhẹ; không tạo thêm giao dịch quà.

### 4.8. Vòng sử dụng hằng ngày

1. Mở Hôm nay.
2. Nhận lời chào ngắn từ Asa.
3. Thấy một việc chưa hoàn thành và lịch sắp tới nếu có.
4. Chọn “Mình làm xong rồi” khi đã thực hiện.
5. Nhìn trạng thái đã lưu và số xu nhận được.
6. Có thể rời app ngay hoặc mở Góc Asa.
7. Không bắt mở cửa hàng hoặc xem animation để hoàn tất.

Mục tiêu là một lần mở ngắn vẫn có cảm giác trọn vẹn.

### 4.9. Luồng đặt và thức dậy cùng báo thức

1. Từ Home chọn “Báo thức” hoặc vào Lịch → Báo thức.
2. Chọn “Thêm báo thức”.
3. Chọn giờ, ngày lặp và nhãn tùy chọn.
4. Khi lưu, nếu thiếu quyền phù hợp, hiển thị phần giải thích ngắn.
5. Người dùng có thể mở cài đặt cấp quyền hoặc dùng phương án gần đúng.
6. Danh sách phản ánh đúng khả năng hiện tại.
7. Khi reo, hiển thị giờ và nút “Tắt báo thức” rõ nhất.
8. Báo lại là lựa chọn phụ.
9. Sau khi dừng, không ép mở một màn nhận thưởng.
10. Nếu có cập nhật nhiệm vụ hoặc xu theo nghiệp vụ hiện tại, phản ánh kết quả chống lặp đã lưu.

Exact alarm chỉ đi qua `SCHEDULE_EXACT_ALARM` và consent.

Không chuyển sang `USE_EXACT_ALARM` để giảm bước.

Khả năng exact và inexact khác nhau; UI phải phản ánh giới hạn thật. [Tài liệu Android về báo thức](https://developer.android.com/develop/background-work/services/alarms).

### 4.10. Luồng chat

| Bước | Ngoại tuyến | Trực tuyến khi đủ điều kiện |
|---|---|---|
| Mở | Hiển thị “Ngoại tuyến · Câu trả lời có sẵn” | Hiển thị “Trực tuyến” |
| Soạn | Gõ hoặc chọn câu gợi ý | Tương tự |
| Trước gửi | Không xin đồng ý gửi máy chủ | Giải thích dữ liệu trước lần gửi đầu |
| Gửi | Xử lý trên máy | Gửi qua `:server` |
| Lỗi | Báo lỗi cục bộ nếu có | Cho thử lại hoặc chuyển câu trả lời có sẵn |
| Đọc thành tiếng | Chỉ khi người dùng chọn hoặc đã bật | Tương tự |
| Đóng | Giữ bản nháp, dừng giọng đọc | Tương tự |

Không biến việc từ chối gửi dữ liệu thành từ chối toàn bộ trải nghiệm đồng hành.

## 5. Thay đổi tính năng: Giữ, đổi, gộp và bỏ

### 5.1. Định nghĩa mức ưu tiên

| Mức | Ý nghĩa |
|---|---|
| P0 | Cần để trải nghiệm mới rõ ràng, trung thực và dùng được |
| P1 | Nâng chất lượng hoặc giữ chân sau khi luồng nền ổn |
| P2 | Chỉ làm khi có bằng chứng nhu cầu, không nằm trong cam kết vòng đầu |

### 5.2. Bảng quyết định tính năng

| Tính năng hiện tại | Quyết định | Mức | Thiết kế đích | Lý do và đánh đổi |
|---|---|---|---|---|
| KMP và Compose Multiplatform | Giữ | P0 | Tiếp tục làm UI trong nền hiện tại | Không có nhu cầu UX buộc đổi stack |
| Room | Giữ | P0 | Nguồn dữ liệu cục bộ | Duy trì giá trị ngoại tuyến |
| Live2D Cubism | Giữ, đổi cách đặt | P0 | Vùng nhân vật trên Home | Giữ bản sắc, giảm chiếm diện tích |
| Sprite dự phòng | Giữ | P0 | Dự phòng lỗi và hỗ trợ đồ chưa tương thích | Tránh màn trống hoặc trang bị không phản ánh |
| Phòng toàn màn Home | Đổi | P0 | Vùng phòng trong Home có nội dung bên dưới | Đổi một phần tính nhập vai lấy sự rõ ràng |
| Menu tiện ích chỉ có biểu tượng | Bỏ | P0 | Shortcut có nhãn và cấu trúc tab mới | Giảm ghi nhớ |
| Tab Nhà placeholder | Bỏ khỏi thanh tab | P0 | Đưa nội dung trang trí thật vào Góc Asa | Loại ngõ cụt |
| Trang trí phòng theo slot hiện có | Giữ | P0 | Danh mục Trang trí | Có giá trị thực, không mở rộng thành xây nhà |
| Cửa hàng | Gộp | P0 | Một phần của Góc Asa | Liền mạch với đồ đã sở hữu |
| Kho đồ | Gộp, đổi tên | P0 | “Đồ của mình” | Gần gũi hơn và dễ tìm |
| Danh mục đồ | Chuẩn hóa | P0 | Trang phục, Đồ ăn, Trang trí | Cùng tên và trạng thái ở hai chế độ |
| Dấu cộng mua ngay | Đổi | P0 | Xem món → “Mua · 80 xu” | Tránh mua nhầm |
| Giá vật phẩm | Giữ | P0 | Hiển thị rõ trước xác nhận | Chưa có lý do đổi kinh tế sản phẩm |
| Ví và ledger | Giữ | P0 | Phản hồi UI sau lưu | Không thay nguồn tính số dư |
| Quà khởi đầu 50 xu | Giữ | P0 | Giới thiệu một lần trong phần chào/Home đầu | Giá trị sẵn có, không phát thêm |
| Ba nhiệm vụ ngày | Giữ, đổi trình bày | P0 | Tab Việc nhỏ | Giảm scope và giữ quy tắc hiện tại |
| Thưởng 30/20/50 xu | Giữ | P0 | Phần thưởng phụ dưới nội dung việc | Không cần cân bằng lại kinh tế để sửa UX |
| Ngân sách nhiệm vụ 100 xu/ngày | Giữ | P0 | Giải thích gọn ở phần xu | Không dùng làm chỉ số đánh giá người dùng |
| Dòng “Đạt giới hạn” khi việc đã xong | Bỏ trong trạng thái thông thường | P0 | “Đã xong hôm nay” | Tránh biến thành công thành cảnh báo |
| Vòng tiến độ trên từng việc nhị phân | Bỏ | P0 | Dấu hoàn thành | Giảm trang trí lặp |
| Tự xác nhận hoàn thành | Giữ | P0 | “Mình làm xong rồi” | Tôn trọng người dùng, không giám sát |
| Onboarding bốn bước bắt buộc | Đổi | P0 | Một màn chào và tên tùy chọn | Giảm rào cản vào app |
| Tên hiển thị | Giữ, tùy chọn khi vào | P0 | Có thể đặt sau | Vẫn cá nhân hóa được |
| Giới tính | Chuyển khỏi first-run | P0 | Tùy chọn trong hồ sơ | Không cần để dùng tiện ích |
| Tuổi | Chuyển khỏi first-run | P0 | Chỉ hỏi khi có mục đích rõ | Giảm thu thập sớm |
| Nghề nghiệp | Chuyển khỏi first-run | P0 | Hồ sơ tùy chọn | Không chặn người dùng |
| Banner hồ sơ chưa đủ | Bỏ dạng nhắc thường trực | P0 | Lời mời nhẹ trong Cài đặt | Không biến hồ sơ thành việc phải hoàn thành |
| Báo thức | Giữ, đổi lối vào | P0 | Tab Lịch và shortcut Home | Tăng khả năng tìm thấy |
| Tăng giảm giờ từng phút | Đổi | P0 | Bộ chọn giờ và nhập số | Giảm thao tác |
| Consent exact alarm | Giữ, viết lại | P0 | Xin sau ý định tạo/bật tính năng | Rõ giá trị và quyền từ chối |
| Consent màn khóa | Giữ riêng | P0 | Trong trạng thái báo thức | Không gộp thành “cấp mọi quyền” |
| Hướng dẫn pin | Đơn giản hóa | P0 | Mở rộng khi có hạn chế | Tránh choáng bởi hướng dẫn OEM |
| Lịch tuần lặp | Giữ | P0 | Ngày mặc định, Tuần tùy chọn | Hợp màn điện thoại |
| Khung lịch 06:00–22:00 | Giữ trong vòng đầu | P0 | Công khai giới hạn khi nhập | Tránh mở rộng mô hình lịch cùng lúc |
| Nhập lịch bằng câu | Giữ có điều kiện | P1 | Chỉ bật khi dịch vụ an toàn và có consent | Không phụ thuộc để dùng lịch |
| Xem trước lịch AI | Giữ, làm rõ | P0 khi surface xuất hiện | Đọc được giờ, thứ, xung đột | Không lưu tự động |
| Thay lịch xung đột | Đổi | P0 | Giải thích chính xác quy tắc bị thay | Tránh mất lịch lặp ngoài dự kiến |
| Chat sheet | Giữ | P0 | Có trạng thái và gợi ý bắt đầu | Phù hợp trò chuyện ngắn |
| Route Chat cũ | Chuẩn hóa caller | P0 | Mở sheet thay vì màn stub | Không để điểm vào lệch hành vi |
| Chat trực tuyến | Giữ có điều kiện | P1 | Chỉ bật sau gate máy chủ | Chưa có auth/TLS để hứa rộng |
| Câu trả lời có sẵn | Giữ, nói rõ | P0 | Chế độ ngoại tuyến | Có giá trị ngay |
| TTS | Giữ | P0 | Mặc định tắt tự đọc cho người mới | Tránh phát tiếng bất ngờ |
| Nhập bằng micro | Không thêm | P2 | Chưa có trong vòng này | Không cần thêm quyền và luồng mới |
| Xóa lịch sử chat | Giữ, đổi phản hồi | P0 | Phân biệt trên máy và máy chủ | Không báo xóa hết khi remote thất bại |
| Asa nổi | Giữ tùy chọn | P0 cho kiểm soát, P1 cho hoàn thiện | Nằm trong Cài đặt, có preview | Giữ giá trị riêng mà không cản lần đầu |
| Live2D trong bubble | Không thêm | P2 | Bubble tiếp tục dùng sprite | Giảm tải và rủi ro |
| Năm thao tác bubble | Giữ chức năng, nhóm lại | P0 | Điều hướng tách khỏi ẩn/tắt | Dễ phân biệt ý nghĩa |
| Lời nhắc ngẫu nhiên | Đổi cách giới thiệu | P0 | “Lời nhắn từ Asa”, mặc định tắt | Tránh cảm giác bị kéo quay lại |
| Tùy chỉnh khung giờ lời nhắc | Mới, nhỏ | P1 | Khi đã chọn bật | Thêm quyền chủ động |
| Theme theo máy | Giữ | P0 | Mặc định | Ít quyết định lúc bắt đầu |
| Chọn sáng/tối trong app | Hoàn thiện | P1 | Theo máy / Sáng / Tối | Dùng trường dữ liệu hiện có nếu phù hợp |
| Thông tin model và giấy phép | Chuyển vị trí | P0 | Giới thiệu và giấy phép | Giữ nghĩa vụ, giảm nhiễu |
| Streak gây mất thưởng | Không thêm | P2 | Không có trong hướng này | Tránh áp lực duy trì |
| Bảng xếp hạng | Không thêm | P2 | Chưa có bằng chứng nhu cầu | Lệch mục tiêu đồng hành |
| Xây phòng kéo thả tự do | Không thêm | P2 | Dùng slot hiện có | Tránh tăng scope đồ họa và thao tác |
| Đổi stack hoặc framework UI | Không đề xuất | — | Giữ nền hiện tại | Không đem lại lợi ích đủ lớn |

### 5.3. Tính năng mới nhỏ được đề xuất

| Đề xuất | Mức | Phạm vi cụ thể | Điều kiện làm |
|---|---|---|---|
| Một việc gợi ý trên Home | P0 | Chọn từ nhiệm vụ hiện có chưa hoàn thành | Không tạo loại thưởng mới |
| Shortcut báo thức có giờ tiếp theo | P0 | Dùng dữ liệu báo thức đã lưu | Phản ánh đúng bật/tắt |
| Lịch sắp tới trên Home | P0 | Tóm tắt dữ liệu hiện có | Không tự tạo nhắc lịch mới |
| Ba câu mở đầu chat | P0 | Điền vào ô soạn | Không tự gửi |
| Xem chi tiết trước mua | P0 | Preview, giá, số dư, CTA | Dùng tài sản hiện có |
| Xem trước kích thước Asa nổi | P1 | Preview trong app | Không cần quyền overlay để xem |
| Ghi tên mục tiêu cá nhân trong ngày | P1 | Một dòng tùy chọn | Duyệt mô hình lưu riêng trước |
| Lời nhắc có giờ yên lặng | P1 | Một cấu hình đơn giản | Không đụng lịch báo thức |
| Hướng dẫn vị trí mới cho người cũ | P0 | Một thẻ có thể đóng | Không làm tour nhiều bước |

Không thêm bộ đếm tập trung, nhật ký cảm xúc hoặc ứng dụng lịch đầy đủ vào P0.

### 5.4. Hợp đồng dữ liệu và di chuyển

| Dữ liệu | Quy tắc |
|---|---|
| ID người dùng cục bộ | Giữ nguyên |
| Giao dịch xu | Không xóa, không tạo bù vì đổi UI |
| Quà khởi đầu | Giữ khóa chống lặp |
| ID nhiệm vụ | Giữ `wake`, `start_day`, `personal_goal` |
| Đồ đã mua | Giữ sở hữu và số lượng |
| Trang bị | Giữ bộ đồ, phụ kiện và đồ phòng |
| Báo thức | Giữ ID, giờ, ngày lặp và trạng thái |
| Lịch | Giữ quy tắc lặp, dữ liệu theo ngày và ngoài khung cũ |
| Hồ sơ | Không tự điền tuổi hoặc giới tính giả |
| Consent cũ | Không dùng để hợp thức hóa phạm vi gửi dữ liệu mới |
| Chế độ nhân vật | Giữ lựa chọn; phân biệt lựa chọn với chế độ hiệu lực |
| Overlay | Không tự bật lại sau cập nhật |

`AppSettingsEntity` đã có `onboardingComplete` và `profileIncomplete`.

`RoomProfileRepository` đã có `skipOnboarding()`.

Ưu tiên tái sử dụng đúng các phần hiện có trước khi thêm cột.

Nếu cần lưu lựa chọn mới, phải có migration tăng dần từ Room 12 và kiểm thử bảo toàn dữ liệu.

## 6. Thiết kế lại từng màn

### 6.1. Màn khởi động

**Mục tiêu:** Đưa người dùng đến đúng bề mặt mà không tạo cổng hồ sơ.

| Vùng | Nội dung |
|---|---|
| Toàn màn | Nền theme và dấu nhận diện nhỏ |
| Trung tâm | Trạng thái tải cục bộ ngắn khi cần |
| Khi lỗi | Giải thích và nút thử lại |
| Điều hướng ưu tiên | Phiên báo thức đang reo hoặc điểm vào từ thông báo |

**CTA khi lỗi:** “Thử mở lại”.

**Copy mẫu:** “Chưa đọc được dữ liệu trên máy. Bạn thử lại nhé.”

**Yêu cầu:**

- Không hiện chớp màn onboarding rồi mới chuyển Home.
- Không tạo lại quà khi thử lại.
- Không chặn phiên báo thức đang reo vì hồ sơ thiếu.
- Không cần mạng để quyết định đích mở.

### 6.2. Màn chào lần đầu

**Mục tiêu:** Hiểu ứng dụng và vào Home trong vài giây.

| Vùng | Nội dung |
|---|---|
| Phía trên | Tên AsaLife |
| Trung tâm | Asa vui nhẹ, kích thước vừa |
| Dưới nhân vật | Một câu giới thiệu và ba giá trị ngắn |
| Vùng tùy chọn | “Bạn muốn Asa gọi là gì?” |
| Phía dưới | CTA vào app và lối đặt tên |

**Copy chính:**

> “Mình là Asa. Cùng làm ngày hôm nay nhẹ hơn nhé.”

**Ba dòng giá trị:**

- “Nhìn lịch và báo thức.”
- “Hoàn thành một việc nhỏ.”
- “Có một góc riêng cùng Asa.”

**CTA chính:** “Vào cùng Asa”.

**CTA phụ:** “Đặt tên trước”.

**Hành vi:**

- Không tự mở bàn phím.
- Chọn đặt tên mới mở ô nhập.
- Có thể tiếp tục không nhập tên.
- Dùng cách gọi “bạn” khi chưa đặt tên.
- Không tự đánh dấu `nameProvided = true` nếu người dùng chưa cung cấp.
- Không hỏi giới tính, tuổi hoặc nghề ở màn này.

**Trạng thái:**

| Trạng thái | Thiết kế |
|---|---|
| Đang lưu | Giữ màn, khóa gửi lặp |
| Lỗi lưu tên | Giữ tên, cho thử lại hoặc vào không tên nếu lưu trạng thái vào app được |
| Lỗi lưu trạng thái khởi đầu | Không báo đã hoàn tất khi chưa lưu |
| Chữ lớn | Nội dung cuộn, CTA tiếp cận được |
| Không chuyển động | Asa ở frame tĩnh |

### 6.3. Hôm nay

**Mục tiêu:** Thấy Asa và biết nên làm gì tiếp.

| Vùng | Bố cục |
|---|---|
| Thanh đầu | “Chào bạn” hoặc tên; nút Cài đặt có nhãn |
| Vùng Asa | Phòng và nhân vật trong khoảng 35–45% chiều cao hữu dụng ở màn thường |
| Lời thoại | Một câu ngắn đặt trên surface rõ |
| Hành động gần Asa | Nút “Nhắn Asa” |
| Thẻ chính | Một việc nhỏ chưa hoàn thành |
| Tiện ích | Báo thức tiếp theo và lịch sắp tới |
| Thanh cuối | Bốn tab |

Tỷ lệ vùng Asa là điểm bắt đầu thiết kế, không phải chiều cao cứng.

Khi màn thấp hoặc chữ lớn, thu vùng tranh trước khi thu nội dung.

**CTA chính theo trạng thái:**

| Trạng thái | CTA |
|---|---|
| Còn việc nhỏ | “Mình làm xong rồi” trên việc đang gợi ý |
| Đã xong cả ba | “Xem Góc Asa” ở mức phụ |
| Chưa có báo thức | “Đặt báo thức” trong thẻ tiện ích |
| Chưa có lịch | “Thêm lịch” trong thẻ tiện ích |

Không có nhiều nút primary toàn chiều ngang cùng lúc.

**Copy mẫu:**

- “Một việc nhỏ cho hôm nay.”
- “Sắp tới · 08:30 — Học.”
- “Báo thức tiếp theo · 07:00 ngày mai.”
- “Hôm nay xong rồi. Bạn nghỉ một chút cũng được.”

**Trạng thái:**

| Trạng thái | Thiết kế |
|---|---|
| Loading | Khung ổn định cho vùng thông tin; không giả số dư |
| Empty | Chỉ dẫn tạo lịch hoặc báo thức |
| Một tiện ích lỗi | Lỗi trong thẻ đó, giữ Asa và phần khác |
| Live2D chưa sẵn | Sprite hiển thị ngay khi có thể |
| Live2D lỗi | Giữ Home hoạt động, không spinner vô hạn |
| Đã xong việc | Dấu hoàn thành và phản hồi ngắn |
| Lưu việc lỗi | Giữ việc chưa hoàn thành, có thử lại |

### 6.4. Hợp đồng hiển thị Asa và trang phục

**Quyết định đề xuất:** Ưu tiên phản ánh đúng đồ đang dùng.

| Tình huống | Hành vi |
|---|---|
| Trang phục/phụ kiện có hỗ trợ trong renderer hiệu lực | Hiển thị bình thường |
| Món chưa được rig Live2D hỗ trợ | Dùng sprite cho trạng thái cần phản ánh món |
| Người dùng đã chọn chế độ nhẹ | Giữ sprite |
| Live2D lỗi runtime | Về sprite trong phiên theo cơ chế dự phòng |
| Máy không cài được APK vì ABI | Không gọi đây là trường hợp sprite dự phòng |

**Thông báo trước khi áp dụng món chưa hỗ trợ:**

> “Món này hiển thị bằng hình 2D để Asa mặc đúng đồ bạn chọn.”

**Nhãn phù hợp trong Cài đặt:**

- “Nhân vật chuyển động”.
- “Chế độ nhẹ”.
- “Đang dùng hình 2D cho bộ đồ hiện tại.”

Không tự thay đổi lựa chọn Live2D đã lưu chỉ để biểu diễn chế độ hiệu lực tạm thời.

Không hứa cập nhật rig hoặc tạo trang phục Live2D trong P0.

### 6.5. Việc nhỏ

**Mục tiêu:** Hoàn thành một việc bằng một quyết định rõ.

| Vùng | Nội dung |
|---|---|
| Thanh đầu | “Việc nhỏ hôm nay” |
| Tóm tắt | “Bạn đã làm 1/3 việc” |
| Danh sách | Ba hàng việc với tiêu đề, mô tả ngắn, xu phụ |
| Cuối danh sách | Giải thích tự xác nhận |
| Khi xong hết | Lời công nhận ngắn từ Asa |

**Cách trình bày một việc chưa xong:**

- Biểu tượng nhỏ.
- Tên việc.
- Một dòng gợi ý nếu cần.
- `+20 xu` ở mức phụ.
- Nút “Mình làm xong rồi”.

**Cách trình bày việc đã xong:**

- Dấu hoàn thành.
- “Đã xong hôm nay”.
- Không còn nút disabled lớn.
- Không hiện “Đạt giới hạn” nếu chỉ đang mô tả hoàn thành thông thường.

**Copy nhiệm vụ đề xuất:**

| ID giữ nguyên | Nhãn hiển thị đề xuất | Thưởng giữ nguyên |
|---|---|---:|
| `wake` | “Bắt đầu ngày mới” | 30 xu |
| `start_day` | “Bắt đầu buổi học hoặc làm” | 20 xu |
| `personal_goal` | “Xong một mục tiêu của bạn” | 50 xu |

Đổi nhãn phải đi cùng fixture, tài nguyên chuỗi và cách hiển thị dữ liệu đã seed.

Không đổi ID hoặc sửa lịch sử giao dịch để đổi câu chữ.

**Copy tự xác nhận:**

> “Bạn tự đánh dấu khi đã làm xong. AsaLife không theo dõi hoạt động của bạn.”

**Trạng thái:**

| Trạng thái | Thiết kế |
|---|---|
| Đang lưu | Nút “Đang lưu…”; chặn nhấn lặp |
| Thành công | “Xong rồi · +20 xu” sau xác nhận lưu |
| Đã hoàn thành ở nơi khác | Đồng bộ trạng thái, không thưởng thêm |
| Đổi ngày trong lúc đang mở | Làm mới theo ngày địa phương |
| Lỗi lưu | “Chưa lưu được. Thử lại nhé.” |
| Thiếu dữ liệu nhiệm vụ | Empty state và thử lại; không tự tạo thưởng |

### 6.6. Tab Lịch

**Mục tiêu:** Tìm lịch trình và báo thức trong cùng một nơi.

| Vùng | Nội dung |
|---|---|
| Thanh đầu | “Lịch” và Cài đặt nếu cần |
| Chuyển nội dung | Lịch trình / Báo thức |
| Nội dung thân | Một trong hai bề mặt |
| CTA | Theo bề mặt đang chọn |

Không gộp báo thức thành sự kiện lịch.

Lịch trình không tự phát chuông nếu chưa có tính năng nhắc tương ứng.

**Copy phân biệt:**

- “Lịch trình: các việc lặp mỗi tuần.”
- “Báo thức: phát chuông theo giờ bạn đặt.”

### 6.7. Lịch trình dạng ngày

**Mục tiêu:** Đọc nhanh nhịp một ngày trên điện thoại.

| Vùng | Nội dung |
|---|---|
| Đầu nội dung | “Hôm nay, Thứ Hai” hoặc ngày được chọn |
| Điều khiển | Chọn thứ, Ngày/Tuần |
| Thông tin mô hình | Nhãn “Lặp mỗi tuần” |
| Danh sách | Các khung giờ tăng dần |
| Cuối | “Thêm lịch” |

**Một hàng lịch gồm:**

- `08:30–12:00`.
- “Học” hoặc tên người dùng nhập.
- Danh mục bằng chữ và dấu màu.
- Hành động mở sửa.

**Empty state:**

> “Thứ Hai chưa có lịch. Thêm một việc thường lặp để dễ nhìn nhịp ngày.”

**CTA chính:** “Thêm lịch”.

**Lối phụ:** “Xem cả tuần”.

**Loading:** Khung danh sách tĩnh.

**Error:** “Chưa đọc được lịch trên máy” và thử lại.

**Không có hoạt động tiếp theo:** Không giả một gợi ý đã được lên lịch.

### 6.8. Lịch trình dạng tuần

**Mục tiêu:** Xem phân bổ tổng thể, không ép toàn bộ chữ vào bảy cột.

| Quy tắc | Thiết kế |
|---|---|
| Viewport hẹp | Có thể cuộn ngang hoặc dùng khối tổng quan gọn |
| Ô sự kiện | Nhãn ngắn, mở được chi tiết đầy đủ |
| Ô quá ngắn | Không nhồi hai mốc giờ và tên |
| Chữ lớn | Đề xuất chuyển danh sách, vẫn giữ quyền chọn |
| TalkBack | Đọc bằng danh sách có thứ tự |
| Màu danh mục | Bổ sung nhãn trong chi tiết |
| Khung giờ | Ghi rõ 06:00–22:00 |

Không làm thu phóng lịch bằng cử chỉ trong P0.

Không dùng màu là cách duy nhất phân biệt học, làm, ăn và nghỉ.

### 6.9. Thêm hoặc sửa lịch

**Mục tiêu:** Lưu một quy tắc tuần rõ ràng.

| Vùng | Nội dung |
|---|---|
| Thanh đầu | “Thêm lịch” hoặc “Sửa lịch” |
| Tên việc | Ô nhập có nhãn |
| Thời gian | Bắt đầu và kết thúc |
| Ngày lặp | Chọn thứ, có preset T2–T6 |
| Danh mục | Các chip có nhãn |
| Giải thích | “Lịch này lặp mỗi tuần.” |
| CTA dưới | “Lưu lịch” |
| Hành động nguy hiểm | Xóa trong trình sửa |

**Copy lỗi:**

| Lỗi | Copy |
|---|---|
| Thiếu tên | “Đặt tên để dễ nhận ra việc này.” |
| Giờ không hợp lệ | “Nhập giờ theo dạng 08:30.” |
| Kết thúc trước bắt đầu | “Giờ kết thúc cần sau giờ bắt đầu.” |
| Chưa chọn thứ | “Chọn ít nhất một ngày trong tuần.” |
| Ngoài khung hỗ trợ | “Hiện lịch hỗ trợ từ 06:00 đến 22:00.” |
| Lưu thất bại | “Chưa lưu được. Nội dung bạn nhập vẫn được giữ.” |

Lịch cũ theo ngày phải ghi “Chỉ ngày …”, không tự đổi thành lặp tuần.

Lịch cũ ngoài khung vẫn có chỗ xem và sửa phù hợp.

### 6.10. Chọn cách thêm lịch

Dùng một điểm vào “Thêm lịch”.

| Lựa chọn | Nhãn | Tình trạng |
|---|---|---|
| Nhập tay | “Tự thêm lịch” | Luôn dùng được |
| Nhập bằng câu | “Viết một câu” | Chỉ dùng được khi dịch vụ sẵn sàng |

Khi dịch vụ chưa khả dụng, không hiện nút trông có thể chạy rồi mới báo lỗi.

Có thể giữ dòng thông tin nhỏ:

> “Nhập bằng câu cần kết nối máy chủ. Bạn vẫn có thể tự thêm lịch.”

### 6.11. Nhập lịch bằng câu

**Mục tiêu:** Rút ngắn nhập liệu mà không giao quyền quyết định lưu cho AI.

**Ví dụ đề xuất:**

> “Học từ thứ Hai đến thứ Sáu, 08:30–11:30.”

Không dùng “6h” khi chưa rõ 06:00 hay 18:00.

| Vùng | Nội dung |
|---|---|
| Đầu sheet | “Viết lịch bằng một câu” |
| Giải thích | Dữ liệu nào được gửi và dùng để tạo dự thảo |
| Ô nhập | 2–4 dòng, giữ nội dung khi lỗi |
| Ví dụ | Một ví dụ rõ định dạng |
| CTA | “Tạo bản xem trước” |
| Phụ | “Tự thêm lịch” |

**Consent:**

- Có giải thích trước lần gửi đầu.
- Không mượn consent chat để gửi nội dung lịch nếu phạm vi chưa bao phủ.
- Việc mở sheet chưa gửi gì.
- Chọn ví dụ chỉ điền, không tự gửi.

**Trạng thái:**

| Trạng thái | Thiết kế |
|---|---|
| Đang xử lý | “Đang tạo bản xem trước…” |
| Mất mạng | Giữ câu, cho thử lại hoặc nhập tay |
| Không hiểu | “Ghi rõ thứ, giờ bắt đầu và kết thúc nhé.” |
| Dịch vụ chưa bật | Giải thích trung tính, không yêu cầu API key |
| Câu mơ hồ | Gắn nhãn cần xác nhận ở bản xem trước |

### 6.12. Xem trước lịch và xung đột

**Mục tiêu:** Người dùng hiểu chính xác điều gì sẽ được lưu.

| Vùng | Nội dung |
|---|---|
| Tiêu đề | “Kiểm tra lịch trước khi lưu” |
| Danh sách | Tên, thứ, giờ bắt đầu/kết thúc |
| Cần xác nhận | Các giờ hoặc ngày mơ hồ |
| Xung đột | Lịch hiện có bị trùng |
| CTA mặc định | Lưu khi dữ liệu đã hợp lệ |
| Phụ | Sửa hoặc quay lại |

Nếu có lựa chọn thay lịch:

- Nêu tên các quy tắc bị thay.
- Nêu rõ thay cả quy tắc lặp hay chỉ một phần.
- Không diễn đạt “thay chỗ trùng” nếu code sẽ xóa cả quy tắc.
- Giữ bản gốc là lựa chọn mặc định.
- Yêu cầu xác nhận rõ trước thao tác thay dữ liệu.
- Không triển khai tách quy tắc phức tạp chỉ để khớp một câu copy.

**Copy mẫu:**

> “Lựa chọn này sẽ thay toàn bộ lịch ‘Học buổi sáng’ đang lặp từ thứ Hai đến thứ Sáu.”

### 6.13. Danh sách báo thức

**Mục tiêu:** Nhìn được báo thức tiếp theo và chỉnh nhanh.

| Vùng | Nội dung |
|---|---|
| Thanh đầu | “Báo thức” |
| Tóm tắt | Báo thức tiếp theo |
| Trạng thái | Một thẻ gọn nếu có hạn chế |
| Danh sách | Giờ, nhãn, ngày lặp, công tắc |
| CTA | “Thêm báo thức” |

**Thẻ báo thức:**

- Giờ nổi bật.
- Nhãn tối đa hai dòng.
- Ngày lặp theo tiếng Việt.
- Công tắc có nhãn ngữ cảnh.
- Chạm thẻ để sửa.
- Không để nút xóa thường trực cạnh công tắc.

**Empty state:**

> “Chưa có báo thức. Đặt một giờ để bắt đầu ngày cùng Asa.”

**CTA:** “Đặt báo thức đầu tiên”.

**Trạng thái giới hạn quyền:**

> “Báo thức hiện có thể trễ.”

Nút phụ: “Xem cách bật đúng giờ”.

Không dùng màu đỏ cho mọi hạn chế hệ thống.

### 6.14. Thêm hoặc sửa báo thức

**Mục tiêu:** Đặt giờ trong ít thao tác.

| Vùng | Nội dung |
|---|---|
| Tiêu đề | “Thêm báo thức” |
| Giờ | Bộ chọn giờ lớn |
| Nhập thay thế | Nhập số trực tiếp |
| Ngày lặp | Một lần / chọn thứ |
| Nhãn | Tùy chọn |
| Tóm tắt | Lần reo tiếp theo |
| CTA | “Lưu báo thức” |
| Khi sửa | “Xóa báo thức” ở cuối |

**Copy mẫu:**

- “Ngày mai, 07:00.”
- “Lặp từ thứ Hai đến thứ Sáu.”
- “Tên báo thức · Không bắt buộc.”

**Trạng thái:**

| Trạng thái | Thiết kế |
|---|---|
| Đang lưu | Khóa lưu lặp |
| Lưu lỗi | Giữ toàn bộ giờ và ngày |
| Chạm giới hạn số báo thức hiện có | Nêu số lượng và cách chỉnh |
| Thiếu quyền exact | Mở giải thích đúng ngữ cảnh |
| Quay lại từ hệ thống | Đọc lại trạng thái thật |
| Không cấp quyền | Vẫn cho lưu với nhãn khả năng gần đúng |

### 6.15. Báo thức đang reo

**Mục tiêu:** Nhìn rõ giờ và dừng được ngay.

| Vùng | Nội dung |
|---|---|
| Phía trên | Asa nhỏ hoặc hình tĩnh |
| Trung tâm | Giờ lớn |
| Dưới giờ | Nhãn nếu được phép hiển thị |
| Vùng dễ chạm | “Tắt báo thức” |
| Phụ | “Báo lại 5 phút” |
| Cuối | Số lần báo lại còn phù hợp nghiệp vụ |

**Ưu tiên bố cục khi thiếu chỗ:**

1. Nút tắt.
2. Giờ.
3. Báo lại.
4. Nhãn.
5. Hình Asa.

**Yêu cầu:**

- Không cần kéo để dừng.
- Không có giải đố.
- Không có quảng cáo hoặc nhận thưởng trước khi dừng.
- Không chờ tải Live2D.
- Giữ hình tĩnh để ổn định.
- Khi phiên đã kết thúc, hiển thị “Báo thức này đã dừng” và nút đóng.
- Màn khóa tiếp tục giấu nhãn riêng tư theo chính sách hiện tại.
- Không tự mở chat sau khi dừng.

### 6.16. Consent báo thức đúng giờ

**Tiêu đề:** “Cho phép báo thức đúng giờ”.

**Nội dung ngắn:**

> “Quyền này giúp AsaLife đặt báo thức vào giờ bạn chọn. Bạn sẽ chọn quyền trong Cài đặt của điện thoại.”

**Phần giới hạn:**

> “Nếu chưa bật, báo thức có thể trễ và khả năng hiển thị phụ thuộc cài đặt máy.”

**CTA chính:** “Mở cài đặt”.

**CTA phụ:** “Dùng gần đúng”.

**Yêu cầu:**

- Chỉ mở cài đặt hệ thống sau khi người dùng chọn.
- Dùng `SCHEDULE_EXACT_ALARM`.
- Không dùng `USE_EXACT_ALARM`.
- Không hứa mọi OEM luôn hoạt động đúng chỉ vì đã cấp quyền.
- Khi quay lại, đọc lại quyền.
- Từ chối không làm mất bản nháp báo thức.
- Không tự hỏi lại ở mỗi lần mở app.

### 6.17. Trạng thái hiển thị màn khóa, thông báo và pin

Dùng thẻ mở rộng thay cho nhiều nút lớn nối tiếp.

| Hàng | Trạng thái mẫu | Hành động |
|---|---|---|
| Đặt giờ chính xác | “Chưa cho phép” | Mở consent |
| Thông báo | “Đang tắt” | Mở thiết lập phù hợp |
| Màn khóa | “Chưa cho phép hiện toàn màn” | Mở giải thích riêng |
| Hạn chế pin | “Có thể ảnh hưởng trên máy này” | Xem hướng dẫn |

Không gọi bốn hàng này là bốn quyền bắt buộc giống nhau.

Không ép bật mọi mục để dùng danh sách báo thức.

Hướng dẫn OEM chỉ hiện khi có ích và phải được kiểm tra trên máy tương ứng.

### 6.18. Góc Asa

**Mục tiêu:** Một nơi để nhìn, dùng và mua đồ cho Asa.

| Vùng | Nội dung |
|---|---|
| Thanh đầu | “Góc Asa”, số xu gọn |
| Preview | Asa và phòng, có thể thu gọn |
| Chuyển nội dung | Đồ của mình / Cửa hàng |
| Danh mục | Tất cả, Trang phục, Đồ ăn, Trang trí |
| Nội dung | Danh sách hoặc lưới phù hợp kích thước |
| Phản hồi | Áp dụng hoặc mua thành công |

Mặc định lần đầu mở “Đồ của mình”.

Sau khi mua, cho nút “Dùng ngay” hoặc “Xem đồ của mình”.

Không tự đưa người dùng sang nhiều màn để mặc một món.

### 6.19. Cửa hàng trong Góc Asa

**Mục tiêu:** Hiểu món, giá và khả năng sử dụng trước khi mua.

| Vùng thẻ | Nội dung |
|---|---|
| Hình | Vật phẩm hiện có |
| Tên | Tối đa hai dòng |
| Giá | “80 xu” |
| Trạng thái | Chưa có / Đã có / Đang dùng |
| Hành động | “Xem món” hoặc mở chi tiết |

**Chi tiết vật phẩm:**

- Hình hoặc preview phù hợp.
- Tên món.
- Loại sử dụng.
- Giá.
- Số dư sau mua dự kiến.
- Giới hạn hiển thị với Live2D nếu có.
- CTA “Mua · 80 xu”.

**Thiếu xu:**

> “Bạn có 20 xu, còn thiếu 60 xu.”

Nút phụ: “Xem việc nhỏ”.

Không làm nút “Mua” trông có thể chạm khi không thể mua.

**Trạng thái giao dịch:**

| Trạng thái | Thiết kế |
|---|---|
| Đang mua | “Đang mua…” |
| Thành công | “Đã thêm vào đồ của mình.” |
| Đã sở hữu | “Bạn đã có món này.” |
| Chưa xác nhận kết quả | “Đang kiểm tra giao dịch.” |
| Lỗi chắc chắn | Cho thử lại qua cơ chế chống lặp |
| Thiếu xu | Nêu số thiếu, không thông báo lỗi hệ thống |

### 6.20. Đồ của mình

**Mục tiêu:** Dùng đồ nhanh và thấy kết quả.

| Loại | CTA | Trạng thái sau dùng |
|---|---|---|
| Trang phục | “Mặc” | “Đang mặc” |
| Phụ kiện | “Đeo” | “Đang đeo” |
| Đồ ăn | “Mời Asa ăn” | Cập nhật số lượng |
| Trang trí | “Đặt trong phòng” | “Đang đặt” |

**Bố cục:**

- Preview phía trên có thể thu gọn.
- Danh mục có trạng thái chọn rõ.
- Hàng vật phẩm gọn với ảnh, tên, trạng thái và CTA.
- Một khu vực cuộn chính nếu có thể.
- Chữ lớn chuyển một cột.

**Empty state theo danh mục:**

> “Bạn chưa có đồ trang trí. Ghé cửa hàng xem một món nhé.”

**CTA:** “Xem đồ trang trí”.

**Loading:** Không hiển thị số lượng giả.

**Error:** Giữ preview hiện tại; báo lỗi danh sách trong vùng.

**Khi ăn:**

- Chỉ giảm số lượng sau kết quả nghiệp vụ.
- Chặn nhấn lặp trong lúc xử lý.
- Không phát animation ăn như đã thành công nếu lưu thất bại.
- Không thêm chỉ số đói.

### 6.21. Trang trí phòng

**Mục tiêu:** Thấy rõ món đang nằm ở đâu mà không tạo trình xây phòng mới.

| Vùng | Nội dung |
|---|---|
| Preview lớn hơn | Phòng và các món đang đặt |
| Danh sách | Đồ trang trí đã sở hữu |
| Trạng thái | “Đang đặt ở bàn”, hoặc vị trí tương ứng có sẵn |
| CTA | “Đặt trong phòng” |
| Kết quả | Preview cập nhật sau lưu |

Dùng các slot và quy tắc hiện có.

Không cho kéo tự do nếu mô hình lưu chưa hỗ trợ.

Không hiển thị tab Nhà đang xây.

### 6.22. Chat sheet

**Mục tiêu:** Một cuộc trò chuyện ngắn, dễ bắt đầu và hiểu rõ chế độ.

| Vùng | Nội dung |
|---|---|
| Header | Asa, trạng thái kết nối, nút mở rộng, nút đóng |
| Lần đầu | Một câu chào và ba gợi ý |
| Hội thoại | Bong bóng có chiều rộng thích ứng |
| Trạng thái xử lý | “Asa đang trả lời…” |
| Composer | Ô nhập, nút gửi |
| TTS | Nút đọc/dừng trên tin Asa |

**Gợi ý ngoại tuyến:**

- “Chào Asa.”
- “Động viên mình một chút.”
- “Hôm nay mình làm được gì rồi?”

Chỉ dùng gợi ý phù hợp năng lực câu trả lời có sẵn.

**Gợi ý trực tuyến:** Có thể mở rộng sau khi kiểm tra chất lượng trả lời.

**Hành vi soạn và gửi:**

- Chọn gợi ý chỉ điền ô nhập.
- Không tự gửi.
- Gửi rỗng bị chặn.
- Trong lúc chờ, cho soạn bản nháp tiếp theo.
- Không cho tạo nhiều yêu cầu đồng thời ngoài năng lực hiện tại.
- Thử lại không nhân đôi tin người dùng.
- Đóng sheet giữ bản nháp và dừng giọng đọc.
- Khi người dùng đọc tin cũ, tin mới không giật cuộn bất ngờ.

**Trạng thái lỗi:**

| Tình huống | Copy |
|---|---|
| Máy chủ chưa sẵn | “Đang dùng câu trả lời có sẵn trên máy.” |
| Mất mạng sau khi đã chọn trực tuyến | “Chưa kết nối được. Bạn có thể thử lại hoặc dùng ngoại tuyến.” |
| Không có giọng Việt | “Máy chưa có giọng đọc tiếng Việt.” |
| Tin chưa gửi | Giữ nội dung, không làm biến mất |
| Chờ quá lâu | Nêu chưa nhận phản hồi và cách tiếp tục |

### 6.23. Consent chat và dữ liệu

**Quyết định:** Tách dùng ngoại tuyến khỏi đồng ý gửi máy chủ.

| Vùng | Nội dung |
|---|---|
| Tiêu đề | “Gửi tin nhắn trực tuyến?” |
| Tóm tắt | Tin nhắn được gửi đến máy chủ AsaLife và nhà cung cấp AI |
| Phạm vi | Liệt kê đúng dữ liệu thực tế của phiên bản |
| Chi tiết | Cách lưu theo mã cài đặt và cách xóa |
| CTA chính | “Đồng ý và gửi” |
| CTA phụ | “Dùng ngoại tuyến” |

Payload hiện tại có thể chứa tên, số xu, trang phục, tóm tắt nhiệm vụ và các trường hồ sơ.

`RepositoryChatContextLoader` hiện đọc `workSchedule` của hồ sơ; không được mô tả như đã gửi toàn bộ `schedule_rules` nếu code không làm vậy.

**Đề xuất giảm phạm vi mặc định:**

- Chỉ gửi ngữ cảnh cần thiết cho chức năng đang dùng.
- Không gửi tuổi, giới tính và nghề nghiệp mặc định chỉ vì đã có trong hồ sơ.
- Phạm vi thật phải được engineer và người duyệt chốt trước khi viết copy cuối.
- Nếu thay phạm vi hoặc cơ chế consent, không chỉ giữ nguyên một boolean cũ rồi coi là đã được chấp thuận.
- Không cho người dùng nhập API key trong app.
- Không đưa key vào APK hoặc repo.

Khi bản phát hành chưa bật trực tuyến, không hiển thị consent hứa một chức năng không chạy được.

### 6.24. Xóa lịch sử chat

**Mục tiêu:** Hiểu đúng phạm vi xóa.

| Trạng thái | Phản hồi |
|---|---|
| Chỉ có lịch sử trên máy | “Đã xóa lịch sử trên máy.” |
| Xóa local và remote thành công | “Đã xóa lịch sử trên máy và máy chủ.” |
| Local thành công, remote lỗi | “Đã xóa trên máy. Chưa xóa được trên máy chủ.” |
| Remote chưa được cấu hình | Không giả báo xóa remote thành công |
| Đang xóa | Dừng yêu cầu chat và TTS liên quan |

**Hộp thoại xác nhận:**

> “Xóa lịch sử trò chuyện? Bạn sẽ không xem lại được các tin đã xóa trên máy này.”

Nếu có lịch sử máy chủ, mô tả thêm đúng phần xử lý remote.

Không tự khôi phục tin cũ sau khi đã xóa local.

### 6.25. Cài đặt

**Mục tiêu:** Tìm được quyền kiểm soát mà không đọc thuật ngữ kỹ thuật.

| Nhóm | Mục |
|---|---|
| Về bạn | Tên hiển thị, thông tin tùy chọn |
| Giao diện | Theo máy / Sáng / Tối |
| Asa | Nhân vật chuyển động, chế độ nhẹ |
| Âm thanh | Hiệu ứng, tự đọc tin nhắn |
| Lời nhắn | Lời nhắn từ Asa, thông báo |
| Asa nổi | Bật/tắt, kích thước, trạng thái |
| Dữ liệu và trò chuyện | Chế độ chat, phạm vi gửi, xóa lịch sử |
| Giới thiệu | Phiên bản, giấy phép, thông tin kỹ thuật |

**Copy mẫu:**

- “Tên Asa gọi bạn.”
- “Tự đọc tin nhắn từ Asa.”
- “Hiện Asa trên ứng dụng khác.”
- “Thông tin thêm · Không bắt buộc.”

**Trạng thái:**

- Mục không hỗ trợ nêu rõ lý do.
- Không dùng công tắc tương tác giả khi callback không có hiệu lực.
- Lưu lỗi trả công tắc về trạng thái thật hoặc báo chưa lưu.
- Không dùng dòng placeholder “sẽ có trong bản cập nhật sau”.
- Giấy phép vẫn truy cập được.

### 6.26. Hồ sơ tùy chọn

**Mục tiêu:** Cá nhân hóa theo ý người dùng.

| Trường | Quy tắc |
|---|---|
| Tên hiển thị | Có thể chỉnh |
| Giới tính | Không bắt buộc, có “Không muốn nói” |
| Tuổi | Không bắt buộc; giữ validation phù hợp nếu nhập |
| Nghề nghiệp | Không bắt buộc |
| Nội dung lịch làm việc dạng hồ sơ | Không nhầm với lịch tuần thực tế |

Không hiển thị phần trăm hoàn thiện hồ sơ.

Không dùng thông tin thiếu để chặn Home.

Nếu bỏ thông tin đã nhập, phải có cách xóa giá trị và lưu đúng ý định.

Mô tả riêng việc lưu trên máy và việc có thể gửi trong chat; không đánh đồng hai việc.

### 6.27. Lời nhắn từ Asa

**Mục tiêu:** Cho phép lời nhắc nhẹ khi người dùng muốn.

| Vùng | Nội dung |
|---|---|
| Giới thiệu | Ví dụ một thông báo |
| Công tắc | Mặc định tắt với người mới |
| Khi bật | Xin quyền thông báo đúng thời điểm |
| P1 | Chọn khung giờ và giờ yên lặng |
| Tắt | Dừng lịch lời nhắn tương ứng |

**Copy mẫu:**

> “Thỉnh thoảng Asa gửi một lời nhắn ngắn. Bạn có thể tắt bất kỳ lúc nào.”

Không dùng copy kiểu “Asa đang đợi bạn”.

Không coi thông báo đến đúng giờ tuyệt đối nếu lịch phát hiện tại không đảm bảo điều đó.

Không dùng exact alarm để làm lời nhắn ngẫu nhiên.

### 6.28. Cài đặt Asa nổi

**Mục tiêu:** Hiểu kết quả trước khi cấp quyền.

| Vùng | Nội dung |
|---|---|
| Preview | Asa nhỏ trên một nền ứng dụng minh họa |
| Mô tả | “Hiện Asa trên ứng dụng khác” |
| Công tắc | Bật/tắt |
| Kích thước | Nhỏ / Vừa / Lớn |
| Trạng thái | Đã cấp quyền, chưa cấp, bị thu hồi, khởi động lỗi |
| Hỗ trợ | Cách ẩn và tắt |

Preview trong app không cần quyền overlay.

Không coi quyền hệ thống đã cấp là service chắc chắn đang hiển thị.

### 6.29. Consent overlay

**Tiêu đề:** “Cho Asa xuất hiện trên ứng dụng khác?”

**Nội dung chính:**

> “Asa sẽ hiện thành một nhân vật nhỏ khi bạn bật. AsaLife không đọc nội dung màn hình của ứng dụng khác.”

**Bổ sung:**

> “Bạn có thể ẩn hoặc tắt ngay từ Asa nổi.”

**CTA chính:** “Mở cài đặt quyền”.

**CTA phụ:** “Để sau”.

**Yêu cầu:**

- Chỉ qua `SYSTEM_ALERT_WINDOW`.
- Không thêm Accessibility Service.
- Quay lại phải đọc lại quyền.
- Chưa cấp thì công tắc không giả trạng thái đã bật.
- Từ chối không hiện popup lặp.
- Không tự bật sau reboot hoặc cập nhật trái hành vi đã chốt.
- Không hứa hiển thị trên màn khóa.

### 6.30. Bubble và bảng thao tác

Giữ năm chức năng hiện tại, thay thứ bậc và câu chữ.

| Nhóm | Hành động |
|---|---|
| Điều hướng | Mở AsaLife |
| Điều hướng | Việc nhỏ |
| Điều hướng | Báo thức |
| Kiểm soát hiển thị | Ẩn Asa |
| Kiểm soát hiển thị | Tắt Asa nổi |

**Bố cục:**

- Panel gọn, bám vùng an toàn.
- Ba hàng điều hướng.
- Đường phân cách.
- Hai hàng điều khiển hiển thị.
- Không dùng năm nút primary.
- Có cách đóng panel rõ.
- Không che mất toàn bộ ứng dụng bên dưới.

**Copy phân biệt ẩn/tắt:**

Copy cuối phải bám thời điểm hiện lại trong state machine hiện có.

Không đổi thành “Ẩn đến lần mở app tiếp theo” nếu hành vi chưa đúng như vậy.

Nếu muốn thay hành vi, phải làm thành quyết định sản phẩm và kiểm thử riêng.

## 7. Chia sprint và work package

### 7.1. Nguyên tắc triển khai

- Chỉ bắt đầu code sau khi các quyết định blocking ở mục 9 được duyệt.
- Giữ nền KMP, Compose Multiplatform, Room, Cubism và Ktor `:server`.
- Không gộp cả đợt thành một PR khổng lồ.
- Mỗi WP tạo kết quả có thể xem và kiểm tra.
- Mỗi WP phải giữ `bash scripts/verify.sh` xanh.
- Mỗi màn đổi phải có Roborazzi được thêm hoặc cập nhật.
- Không coi việc ghi lại golden mới là bằng chứng giao diện đúng.
- Không yêu cầu GitHub Release.
- Device QA là gate riêng, không được thay bằng host test.
- WP chưa qua gate không được ghi “đã hoàn tất”.

### 7.2. Thứ tự và phụ thuộc

| WP | Nội dung | Phụ thuộc | Mức chính |
|---|---|---|---|
| WP1 | Hệ thống thiết kế và nền kiểm chứng | Duyệt hướng hình ảnh | P0 |
| WP2 | Onboarding, startup và bảo toàn dữ liệu | WP1, duyệt bỏ cổng hồ sơ | P0 |
| WP3 | Navigation, Hôm nay và Việc nhỏ | WP1, WP2, duyệt IA | P0 |
| WP4 | Lịch, báo thức và consent | WP3 | P0 |
| WP5 | Góc Asa, mua và dùng đồ | WP3, duyệt cách xử lý Live2D | P0 |
| WP6 | Chat, Cài đặt và quyền dữ liệu | WP3, phối hợp WP4 | P0 |
| WP7 | Asa nổi và hoàn thiện renderer | WP4–WP6 | P0/P1 |
| WP8 | Kiểm tra tích hợp, thiết bị và người dùng | WP1–WP7 | P0 |

Sau WP3, có thể phát triển WP4, WP5 và WP6 độc lập khi hợp đồng component và navigation đã ổn.

Nếu thay token dùng chung, phải đánh giá ảnh hưởng trên cả các WP đang làm song song.

### 7.3. Gate chung cho mọi WP

| Gate | Điều kiện |
|---|---|
| Giao diện | Có ảnh sáng, tối và chữ lớn của màn đổi |
| Hành vi | Kiểm thử luồng chính và lỗi có ý nghĩa |
| Dữ liệu | Không làm mất dữ liệu cũ hoặc tạo giao dịch lặp |
| Tiếp cận | Nhãn, focus, trạng thái và vùng chạm phù hợp |
| Quyền | Không xin quyền trước ý định sử dụng |
| Kiểm chứng | `bash scripts/verify.sh` thành công |
| Bằng chứng | Có báo cáo kiểm chứng và danh sách hạn chế còn lại |

Script hiện kiểm tra tối thiểu 324 test `shared`, 162 test `androidApp` cho từng múi giờ:

- `UTC`.
- `Asia/Saigon`.
- `America/Los_Angeles`.

Không hạ các ngưỡng để làm đợt UI dễ qua.

### 7.4. Quản lý các test bị thay đổi đặc tả

Repo đang ràng buộc tên test trong cả `scripts/verify.sh` và `scripts/required-tests.txt`.

Một số test mô tả trực tiếp hành vi cũ, ví dụ cổng hồ sơ bắt buộc.

| Loại thay đổi | Cách xử lý |
|---|---|
| Đổi bố cục | Cập nhật golden sau khi duyệt |
| Đổi nhãn | Cập nhật assertion theo copy mới |
| Đổi IA | Đổi kỳ vọng navigation, vẫn kiểm tra chống trùng |
| Bỏ cổng hồ sơ | Thay test hành vi cũ bằng test người thiếu hồ sơ vẫn vào app |
| Đổi nhóm thao tác bubble | Giữ kiểm tra đủ chức năng và thứ tự có chủ đích |
| Đổi tên test | Cập nhật mọi danh sách tên bắt buộc trong cùng WP |
| Test nghiệp vụ không liên quan UI | Giữ nguyên |

Không giữ tên test khẳng định hành vi cũ trong khi assertion kiểm tra điều ngược lại.

Không xóa kiểm tra nghiệp vụ chỉ vì chuyển màn.

### 7.5. WP1 — Hệ thống thiết kế và nền kiểm chứng

**Kết quả:** Bộ token, typography và component dùng được trong theme hiện tại.

**Phạm vi:**

- Cập nhật `Color.kt`, `Typography.kt`, `AsaTheme.kt` theo thiết kế được duyệt.
- Xác định cặp màu ngữ nghĩa và trạng thái.
- Đóng gói font cần thiết kèm giấy phép.
- Chuẩn hóa nút, chip, thẻ, trạng thái trống/lỗi.
- Tạo fixture ở kích thước điện thoại thực tế.
- Rà lại những component tự vẽ có hành vi tương tác.

**Acceptance criteria:**

- [ ] Giữ nhận diện tím/hồng.
- [ ] Chữ tiếng Việt hiển thị đúng ở ba trọng lượng.
- [ ] Không có CTA chính bị cắt ở 200%.
- [ ] Điểm chạm tối thiểu 48dp.
- [ ] Selected state không chỉ đổi màu.
- [ ] Token trạng thái không dùng tùy tiện giữa các màn.
- [ ] Có đo tương phản trên các cặp thực tế.
- [ ] Không thêm thư viện UI hoặc animation.
- [ ] Có Roborazzi cho component hoặc bề mặt mẫu.
- [ ] `bash scripts/verify.sh` xanh.

**Gate:** Duyệt bộ mẫu sáng/tối ở 360dp và 411dp trước khi chuyển toàn bộ màn.

**Rủi ro cần chặn:** Theme mới làm thay đổi nhiều golden ngoài dự kiến.

### 7.6. WP2 — Onboarding, startup và dữ liệu cũ

**Kết quả:** Người mới vào app không cần hoàn thiện hồ sơ.

**Phạm vi:**

- Thay màn chào.
- Đổi quyết định startup.
- Bỏ chặn lại theo `ProfileCompleteness` ở navigation.
- Tái sử dụng cơ chế lưu trạng thái onboarding phù hợp.
- Giữ trình sửa hồ sơ tùy chọn.
- Xử lý người dùng cũ có hồ sơ thiếu.

**Acceptance criteria:**

- [ ] Vào Home không cần tên, giới tính, tuổi hoặc nghề.
- [ ] Không tự mở bàn phím khi vào màn chào.
- [ ] Không xin quyền hệ thống.
- [ ] Không gọi mạng.
- [ ] Không đánh dấu người dùng đã cung cấp tên khi chưa có.
- [ ] Hoàn thành màn chào không phát quà lần hai.
- [ ] Process recreation không làm mất tên đã nhập cần khôi phục.
- [ ] Hồ sơ cũ được giữ.
- [ ] Người dùng cũ không bị ép điền bốn bước.
- [ ] Phiên báo thức không bị cổng hồ sơ chặn.
- [ ] Lỗi lưu không báo hoàn tất giả.
- [ ] Test cổng startup cũ được thay bằng đặc tả mới.
- [ ] Roborazzi có không tên, có tên, lỗi, sáng/tối và chữ lớn.
- [ ] `bash scripts/verify.sh` xanh.

**Gate:** Cài mới và nâng cấp từ dữ liệu Room 12 đều đi đến đúng màn.

**Phụ thuộc quyết định:** Q2 và Q4 trong mục 9.

### 7.7. WP3 — Navigation, Hôm nay và Việc nhỏ

**Kết quả:** Bốn tab mới, Home có hành động rõ và việc nhỏ gọn.

**Phạm vi:**

- Đổi nhãn và cấu trúc tab.
- Bỏ overflow menu kiểu biểu tượng.
- Thêm shortcut báo thức và lịch.
- Đổi bố cục Home.
- Tóm tắt một việc chưa xong.
- Đổi trình bày danh sách nhiệm vụ.
- Ánh xạ caller và điểm vào cũ.

**Acceptance criteria:**

- [ ] Bốn tab có nhãn luôn nhìn thấy.
- [ ] Không còn tab dẫn tới placeholder.
- [ ] Chạm tab không tạo màn trùng.
- [ ] Giữ vị trí cuộn giữa các tab.
- [ ] Back từ tab khác về Hôm nay trước khi thoát.
- [ ] Báo thức và lịch tìm được bằng một lần chạm từ Home.
- [ ] Home không đặt nội dung quan trọng trên nền tranh thiếu tương phản.
- [ ] Asa không bị thanh tab che chân trong bố cục chuẩn.
- [ ] Màn thấp ưu tiên thông tin và CTA.
- [ ] Hoàn thành việc vẫn dùng ID và giao dịch hiện có.
- [ ] Không nhận xu lặp khi chạm nhanh hoặc mở lại.
- [ ] Ngày hiển thị tiếng Việt, nghiệp vụ vẫn theo múi giờ thật.
- [ ] Bubble và thông báo đến đúng điểm mới.
- [ ] Roborazzi có Home đầu ngày, đã xong, lỗi, chữ lớn và tối.
- [ ] Roborazzi có việc chưa xong, đang lưu và đã xong.
- [ ] `bash scripts/verify.sh` xanh.

**Gate:** Hoàn thành bài thử “mở app → tìm báo thức → về → hoàn thành việc” không hướng dẫn.

### 7.8. WP4 — Lịch và báo thức

**Kết quả:** Quản lý thời gian rõ ràng, không giảm độ tin cậy.

**Phạm vi:**

- Chuyển Lịch thành bề mặt chính.
- Mặc định danh sách ngày.
- Một điểm thêm lịch với cách nhập có nhãn.
- Sửa bộ chọn giờ báo thức.
- Viết lại consent.
- Gom trạng thái quyền, thông báo, màn khóa và pin.
- Tối ưu màn reo.

**Acceptance criteria về lịch:**

- [ ] Ngày/Tuần xem cùng nguồn dữ liệu.
- [ ] TalkBack dùng danh sách có thứ tự.
- [ ] Người dùng chủ động chọn danh sách.
- [ ] Không có hai nút cộng khác nghĩa.
- [ ] Khung 06:00–22:00 được nói rõ.
- [ ] Lịch cũ theo ngày và ngoài khung không biến mất.
- [ ] Lưu lỗi giữ bản nháp.
- [ ] Xóa hoặc thay quy tắc nêu đúng dữ liệu bị ảnh hưởng.
- [ ] Nhập bằng câu không gửi trước consent.
- [ ] Khi chưa đủ điều kiện máy chủ, nhập tay luôn dùng được.
- [ ] Kết quả AI luôn qua bước xem trước.

**Acceptance criteria về báo thức:**

- [ ] Đặt giờ bằng bộ chọn và nhập số.
- [ ] Lần reo tiếp theo rõ ràng.
- [ ] Exact chỉ dùng `SCHEDULE_EXACT_ALARM` và consent.
- [ ] Từ chối vẫn có phương án gần đúng.
- [ ] Quay lại từ hệ thống đọc lại quyền.
- [ ] Không làm mất báo thức đang có.
- [ ] Nút dừng luôn tiếp cận được ở màn thấp và chữ lớn.
- [ ] Giữ quy tắc riêng tư trên màn khóa.
- [ ] Giữ xử lý báo lại, timeout và chống trả thưởng lặp.
- [ ] Không thay scheduler chỉ để phục vụ bố cục mới.

**Ảnh cần thêm/cập nhật:**

- Ngày rỗng, ngày có lịch, tuần.
- Trình sửa và lỗi giờ.
- Nhập bằng câu chưa khả dụng, consent, xem trước, xung đột.
- Báo thức rỗng, có báo thức, hạn chế quyền.
- Consent exact, consent màn khóa.
- Màn reo thường, chữ lớn và màn thấp.

**Gate:**

- [ ] `bash scripts/verify.sh` xanh.
- [ ] Device QA báo thức khóa màn, Doze, khởi động lại và thu hồi quyền được ghi trạng thái riêng.
- [ ] Chưa qua device QA thì chưa công bố độ tin cậy thiết bị.

### 7.9. WP5 — Góc Asa, mua và dùng đồ

**Kết quả:** Mua, dùng và thấy kết quả trong một khu vực.

**Phạm vi:**

- Gộp điểm vào Shop/Inventory/House.
- Đổi bộ lọc.
- Thêm chi tiết vật phẩm.
- Đổi CTA theo loại món.
- Dùng preview phòng hiện có.
- Xử lý hiển thị đồ chưa hỗ trợ Live2D.

**Acceptance criteria:**

- [ ] Đồ của mình và Cửa hàng dùng danh mục nhất quán.
- [ ] Chip chọn nhìn và đọc được.
- [ ] Không dùng chiều cao cố định theo số hàng cho lưới nội dung thay đổi.
- [ ] Chữ lớn chuyển bố cục phù hợp.
- [ ] Mua cần quyết định rõ về món và giá.
- [ ] Thiếu xu nêu số thiếu.
- [ ] Không tạo giao dịch mua lặp khi chạm nhanh.
- [ ] Không báo mua xong trước kết quả lưu.
- [ ] Trang bị phản ánh trên preview và Home.
- [ ] Món chưa hỗ trợ Live2D có giải thích trước khi áp dụng.
- [ ] Không mất lựa chọn renderer đã lưu.
- [ ] Đồ ăn giảm đúng số lượng một lần.
- [ ] Đồ phòng giữ slot và dữ liệu cũ.
- [ ] Route House cũ không mở placeholder.
- [ ] Roborazzi có đủ trạng thái mua, sở hữu, dùng và lỗi.
- [ ] `bash scripts/verify.sh` xanh.

**Gate:** Thử “kiếm xu → mua → dùng → về Home” cho trang phục, đồ ăn và trang trí.

### 7.10. WP6 — Chat, Cài đặt và quyền dữ liệu

**Kết quả:** Người dùng hiểu phần nào chạy trên máy, phần nào gửi dữ liệu.

**Phạm vi:**

- Header trạng thái chat.
- Gợi ý bắt đầu.
- Composer và hành vi soạn tiếp.
- Consent trực tuyến.
- Phạm vi ngữ cảnh gửi.
- Xóa lịch sử với phản hồi đúng phạm vi.
- Nhóm lại Cài đặt.
- Hồ sơ tùy chọn và lời nhắn Asa.

**Acceptance criteria:**

- [ ] Mở chat không tự gửi dữ liệu.
- [ ] Ngoại tuyến không yêu cầu đồng ý gửi máy chủ.
- [ ] Consent chỉ xuất hiện khi chọn khả năng trực tuyến.
- [ ] Câu gợi ý không tự gửi.
- [ ] Retry không nhân đôi tin người dùng.
- [ ] Cho soạn tiếp trong khi chờ nhưng không tạo gửi đồng thời ngoài thiết kế.
- [ ] Đóng sheet dừng giọng đọc.
- [ ] TTS tự đọc mặc định tắt với người mới.
- [ ] Xóa remote thất bại không báo xóa hết thành công.
- [ ] Hồ sơ thiếu không tạo cổng chặn.
- [ ] Không còn placeholder trong Cài đặt.
- [ ] Lời nhắn mặc định tắt với người mới.
- [ ] Không có ô nhập API key.
- [ ] Consent lịch và chat có phạm vi đúng.
- [ ] Kiểm thử bàn phím và sheet ngắn/đầy đủ.
- [ ] Roborazzi có sáng/tối, chữ lớn, empty, waiting, offline và lỗi.
- [ ] `bash scripts/verify.sh` xanh.

**Gate vận hành:**

Chat trực tuyến và nhập lịch trực tuyến chỉ bật cho người dùng khi auth/TLS và cấu hình máy chủ đã đạt yêu cầu.

WP này không tự triển khai public server.

Bản dùng ngoại tuyến vẫn phải hoàn chỉnh.

### 7.11. WP7 — Asa nổi và hoàn thiện renderer

**Kết quả:** Asa hiện diện có kiểm soát, không gây cản trở.

**Phạm vi P0:**

- Consent overlay rõ.
- Trạng thái quyền đúng.
- Nhóm panel năm hành động.
- Giữ khả năng tắt ngay.
- Kiểm tra render Home, fallback và giảm chuyển động.

**Phạm vi P1:**

- Preview kích thước bubble.
- Hoàn thiện cảm giác kéo và neo trong vùng an toàn.
- Làm dịu phòng tối.
- Tinh chỉnh kích thước nhân vật sau device QA.

**Acceptance criteria:**

- [ ] Không dùng Accessibility Service.
- [ ] Overlay chỉ qua `SYSTEM_ALERT_WINDOW` và consent.
- [ ] Chưa cấp quyền không hiện công tắc bật giả.
- [ ] Thu hồi quyền trả UI về trạng thái đúng.
- [ ] Có đủ năm chức năng hiện tại.
- [ ] “Ẩn” và “Tắt” được giải thích đúng state machine.
- [ ] Ngoài bubble không chặn thao tác ứng dụng khác.
- [ ] Vị trí không ra khỏi vùng an toàn khi đổi hướng.
- [ ] Không tự chạy lại sau reboot trái chính sách hiện tại.
- [ ] Không thêm Live2D vào bubble.
- [ ] Renderer dừng công việc không cần thiết khi rời Home.
- [ ] Lỗi GL trả về sprite mà Home còn dùng được.
- [ ] Chế độ giảm chuyển động không làm mất phản hồi nội dung.
- [ ] Roborazzi cập nhật consent, panel, kích thước và trạng thái.
- [ ] `bash scripts/verify.sh` xanh.

**Gate:** Kiểm tra ít nhất một thiết bị Android gần chuẩn và một thiết bị OEM có hạn chế nền mạnh.

Nếu không có máy, giữ gate thiết bị ở trạng thái chưa đạt.

### 7.12. WP8 — Kiểm tra tích hợp và nghiệm thu

**Kết quả:** Có bằng chứng toàn bộ trải nghiệm mới dùng được.

**Phạm vi:**

- Ma trận ảnh.
- Nâng cấp dữ liệu.
- Kiểm tra thiết bị.
- Thử với người dùng mục tiêu.
- Cập nhật tài liệu phản ánh IA và hành vi mới.

**Acceptance criteria:**

- [ ] Hoàn thành checklist first-run dưới 60 giây.
- [ ] Các quyết định ở mục 9 đã được ghi rõ.
- [ ] Không còn điểm đến placeholder trên luồng chính.
- [ ] Không còn copy sai về khả năng offline/online.
- [ ] Nâng cấp giữ xu, đồ, báo thức và lịch.
- [ ] Cài mới không nhận quà lặp.
- [ ] Không nhắc onboarding lại chỉ vì thiếu hồ sơ.
- [ ] Các quyền có thể từ chối mà app vẫn dùng được.
- [ ] Cỡ chữ 200% không mất thao tác chính.
- [ ] TalkBack hoàn thành các tác vụ chính.
- [ ] Device QA có kết quả và hạn chế cụ thể.
- [ ] Roborazzi được duyệt bằng mắt, không cập nhật hàng loạt mù.
- [ ] README và tài liệu điều hướng không còn mô tả cũ quan trọng.
- [ ] `bash scripts/verify.sh` xanh.
- [ ] Không yêu cầu tạo GitHub Release.

**Gate cuối:** Chấp nhận giao diện và hành vi theo bằng chứng; phần trực tuyến chưa đạt điều kiện vẫn giữ tắt.

### 7.13. Ma trận screenshot tối thiểu

Không nhân mọi trạng thái với mọi kích thước một cách máy móc.

Dùng bộ nền chung và thêm trường hợp có rủi ro.

| Nhóm | Bộ nền | Trường hợp bổ sung |
|---|---|---|
| Onboarding | Sáng/tối, 100%/200% | Không tên, lỗi lưu, có bàn phím |
| Home | Sáng/tối, màn thường | Màn thấp, xong hết, sprite dự phòng |
| Việc nhỏ | Sáng/tối | Đang lưu, lỗi, đổi ngày |
| Lịch | Ngày/tuần | 200%, TalkBack dạng danh sách, legacy |
| Báo thức | Rỗng/có dữ liệu | Hạn chế quyền, màn reo thấp |
| Góc Asa | Đồ mình/cửa hàng | Thiếu xu, giao dịch chưa rõ, đồ dài tên |
| Chat | Rỗng/có hội thoại | Bàn phím, tin dài, offline, lỗi |
| Cài đặt | Sáng/tối | Chữ lớn, mục không hỗ trợ |
| Overlay | Consent/panel | Quyền bị thu hồi, kích thước lớn |

Viewport mục tiêu:

- 360 × 640dp cho màn hẹp và thấp.
- 393 × 851dp cho màn phổ biến.
- 411 × 891dp cho màn rộng hơn.
- Một cấu hình ngang có chiều cao thấp cho sheet và nhập liệu.

Có thể giữ fixture cao cũ để kiểm tra toàn nội dung, nhưng không dùng chúng làm bằng chứng duy nhất.

### 7.14. Ma trận thiết bị và tác vụ

| Phạm vi | Tác vụ bắt buộc |
|---|---|
| Onboarding | Mở lần đầu, bàn phím, Back, đóng/mở lại |
| Navigation | Đổi tab, Back, mở từ bubble/thông báo |
| Live2D | Khởi tạo, chạm, rời Home, mở chat, xoay máy |
| Đồ | Mua, trang bị, ăn, đóng/mở lại |
| Báo thức | Màn khóa, Doze, reboot, báo lại, thu hồi quyền |
| Overlay | Cấp quyền, kéo, ẩn, tắt, chặn pin OEM |
| Chat | Mất mạng, TTS thiếu giọng, đóng khi đọc |
| Tiếp cận | TalkBack, chữ lớn, giảm chuyển động |

### 7.15. Kiểm chứng với người dùng

Đề xuất thử có điều phối với 8 người thuộc ba nhóm mục tiêu.

Không dùng mẫu nhỏ để khẳng định đại diện toàn bộ Gen Z Việt Nam.

| Tác vụ | Điều quan sát |
|---|---|
| Mở app lần đầu | Có hiểu giá trị trước khi hỏi thêm không |
| Vào app không nhập hồ sơ | Có thấy lối đi rõ không |
| Tìm và đặt báo thức | Có tìm đúng bề mặt không |
| Thêm lịch lặp | Có hiểu đây là mẫu tuần không |
| Hoàn thành một việc | Có hiểu tự xác nhận và phần thưởng không |
| Mua và dùng đồ | Có thấy kết quả ở Home không |
| Nhắn Asa ngoại tuyến | Có hiểu giới hạn câu trả lời không |
| Tắt Asa nổi | Có phân biệt ẩn và tắt không |

Ưu tiên sửa vấn đề khiến người thử không hoàn thành tác vụ trước các sở thích trang trí.

## 8. Rủi ro và cách xử lý

### 8.1. Rủi ro kỹ thuật

| Rủi ro | Mức | Tác động | Cách xử lý | Gate |
|---|---|---|---|---|
| Live2D không phản ánh đồ đã trang bị | Cao | Mất niềm tin vào cửa hàng | Sprite hiệu lực khi cần, giải thích trước áp dụng | Thử mua–mặc–về Home |
| GL không được Roborazzi chụp thật | Cao | Ảnh xanh nhưng runtime lỗi | Tách golden và device QA | Kiểm tra thiết bị |
| Resize vùng Live2D gây sai tỷ lệ hoặc vòng đời | Cao | Nhân vật cắt, giật hoặc rò tài nguyên | Giữ nền renderer, đổi layout có kiểm soát | Tab, xoay, sheet |
| APK không hỗ trợ ABI 32 bit | Trung bình | Một số máy không cài được | Không hứa sprite giải quyết cài đặt | Ghi giới hạn thiết bị |
| Overlay bị OEM dừng | Cao | Công tắc bật nhưng không thấy Asa | Trạng thái thật, thử OEM, có cách phục hồi | Thiết bị OEM |
| Thu hồi exact alarm | Cao | Lịch chuông và UI lệch | Đọc lại quyền và giữ fallback | Thu hồi quyền |
| Đổi màn báo thức làm mất CTA khi chữ lớn | Cao | Không dừng chuông thuận tiện | Ưu tiên nút dừng, giảm hình | Màn thấp 200% |
| Gộp navigation tạo back stack trùng | Trung bình | Back khó đoán | Kiểm thử điểm vào và giữ trạng thái | Navigation test |
| Thay typography làm tăng chiều cao | Trung bình | Cắt nút, lưới lệch | Bố cục thích ứng, bỏ chiều cao giả định | Golden màn thấp |
| Migration làm mất trạng thái người dùng | Cao | Mất xu, đồ hoặc lịch | Migration tăng dần, kiểm thử dữ liệu cũ | Nâng cấp Room 12 |

### 8.2. Rủi ro thiết kế

| Rủi ro | Cách xử lý |
|---|---|
| Home tiện ích hóa quá mức, Asa mất vai trò | Giữ vùng nhân vật rõ và lời thoại ngắn |
| Vẫn quá trẻ con với người đi làm | Giảm emoji, nhãn game và màu hồng phủ rộng |
| Đổi “Nhiệm vụ” thành “Việc nhỏ” khó hiểu | Dùng tiêu đề, mô tả và thử tác vụ |
| Bốn tab vẫn nhiều quyết định | Mỗi tab có vai trò khác nhau, Home chỉ tóm tắt |
| Gộp cửa hàng làm khó tìm | Giữ tên Cửa hàng rõ trong Góc Asa |
| Có quá nhiều gợi ý lần đầu | Chỉ một màn chào và một việc trên Home |
| Thay mỹ thuật toàn bộ gây scope creep | Tái sử dụng asset hiện tại, chưa làm bộ phòng mới |
| Thêm tính năng để sửa vấn đề copy | Ưu tiên bỏ, gộp và viết lại trước |
| Cảm giác đồng hành biến thành phụ thuộc | Không guilt, không quan hệ lãng mạn mặc định |

### 8.3. Rủi ro vận hành và máy chủ

| Rủi ro | Hệ quả UX | Quyết định |
|---|---|---|
| `:server` chưa có auth | Không phù hợp mở rộng sử dụng công khai | Giữ khả năng trực tuyến tắt ngoài môi trường đủ điều kiện |
| Debug có cấu hình HTTP | Không thể mô tả mọi kết nối là đã mã hóa | Copy theo bản build; không dùng cho thử công khai với dữ liệu thật |
| Release hiện không có backend URL | AI trực tuyến không hoạt động như người dùng có thể kỳ vọng | Ngoại tuyến là trải nghiệm hoàn chỉnh |
| Lịch sử server theo `installId` | Không có mô hình tài khoản hoặc đồng bộ đa máy | Nói rõ phạm vi theo cài đặt |
| Xóa remote lỗi | Người dùng tưởng dữ liệu đã mất hết | Báo kết quả local và remote riêng |
| Nhập lịch phụ thuộc server | Lịch có thể trông hỏng khi dịch vụ lỗi | Nhập tay luôn là đường chính dùng được |
| Mở public đòi công việc ngoài UI | Dễ kéo scope sang hạ tầng | Tách gate vận hành, không đổi stack |

Không có API key trong APK hoặc repo.

Khóa nhà cung cấp tiếp tục chỉ thuộc cấu hình máy chủ phù hợp.

### 8.4. Di chuyển người dùng cũ

| Trường hợp | Hành vi sau cập nhật |
|---|---|
| Hồ sơ đầy đủ | Vào Home bình thường |
| Hồ sơ thiếu | Vẫn vào Home, không ép điền |
| Đã bỏ qua onboarding ở bản trước | Không bắt làm lại |
| Đã có xu và đồ | Giữ nguyên |
| Đã bật overlay | Giữ lựa chọn, không tự khởi động trái chính sách |
| Đã bật TTS tự đọc | Giữ lựa chọn có chủ đích |
| Đã có consent chat | Đánh giá lại nếu thay phạm vi dữ liệu |
| Có lịch ngoài khung hoặc theo ngày | Vẫn xem được |
| Quen tab Cửa hàng | Một thẻ hướng dẫn vị trí mới có thể đóng |
| Có điểm vào route cũ | Ánh xạ tới bề mặt tương ứng |

Không reset database để làm onboarding mới đơn giản hơn.

Không thay đổi khóa chống lặp của quà, nhiệm vụ hoặc mua đồ.

### 8.5. Quy tắc sản phẩm không được thay đổi

- Không dùng Accessibility Service.
- Exact alarm chỉ qua `SCHEDULE_EXACT_ALARM` và consent.
- Không dùng `USE_EXACT_ALARM`.
- Overlay chỉ qua `SYSTEM_ALERT_WINDOW` và consent.
- Không nhét API key vào APK hoặc repo.
- UI tiếng Việt có dấu.
- Giữ package `io.github.tavantuan24.asalife`.
- Giữ nền KMP, Compose Multiplatform, Room, Cubism và Ktor `:server`.
- Không dùng destructive migration.
- Không tự triển khai máy chủ công khai để hoàn thành UI.
- Không lấy host test thay cho device QA.
- Không yêu cầu GitHub Release trong kế hoạch này.

## 9. Câu hỏi cần người dùng duyệt trước khi code

Các khuyến nghị dưới đây là phương án thiết kế, chưa phải quyết định đã được phê duyệt.

Nhóm blocking cần chốt trước WP liên quan.

### 9.1. Quyết định blocking

1. **Chọn hướng thẩm mỹ nào?**

   | Phương án | Tác động |
   |---|---|
   | A. Dịu, hiện đại, anime vừa phải | Giữ Asa và asset hiện tại; nền trung tính, nội dung rõ |
   | B. Phòng nhập vai toàn màn | Nổi bật căn phòng, cần thêm cách điều hướng không che tranh |
   | C. Năng suất tối giản | Tiện ích rõ nhất, vai trò nhân vật nhỏ hơn |

   **Khuyến nghị: A.** Phù hợp cả học sinh, sinh viên và người đi làm sớm.

   **Chặn:** WP1 và hướng bố cục Home.

2. **Chấp nhận IA bốn tab mới không?**

   | Phương án | Tác động |
   |---|---|
   | A. Hôm nay · Việc nhỏ · Lịch · Góc Asa | Giữ vai trò riêng cho hành động, thời gian và cá nhân hóa |
   | B. Hôm nay · Lịch · Góc Asa | Gộp toàn bộ việc nhỏ vào Home, ít tab hơn |
   | C. Giữ tab hiện tại | Ít thay đổi thói quen nhưng tiếp tục phân tán tiện ích |

   **Khuyến nghị: A.** Cân bằng khả năng tìm thấy và độ sâu nội dung.

   **Chặn:** WP3, ánh xạ route và fixture navigation.

3. **Báo thức nằm ở đâu?**

   | Phương án | Tác động |
   |---|---|
   | A. Trong Lịch, có shortcut Home | Dễ tìm và không tăng số tab |
   | B. Một tab Báo thức riêng | Rõ với người dùng báo thức thường xuyên |
   | C. Chỉ là màn mở từ Home | Ít đổi cấu trúc nhưng phụ thuộc Home |

   **Khuyến nghị: A.** Shortcut đưa đến đúng mục trong một lần chạm.

   **Chặn:** WP3 và WP4.

4. **Onboarding còn bắt buộc đến mức nào?**

   | Phương án | Tác động |
   |---|---|
   | A. Chỉ màn chào, tên tùy chọn | Vào nhanh, cần sửa cổng startup và navigation |
   | B. Bắt buộc tên, các trường khác tùy chọn | Cá nhân hóa ngay nhưng vẫn có bước nhập bắt buộc |
   | C. Giữ bốn bước bắt buộc | Ít đổi nghiệp vụ cũ, rào cản cao nhất |

   **Khuyến nghị: A.** Giá trị lần đầu quan trọng hơn hồ sơ đầy đủ.

   **Chặn:** WP2 và các test cổng hồ sơ.

5. **Có giữ tab Nhà độc lập không?**

   | Phương án | Tác động |
   |---|---|
   | A. Bỏ tab, giữ Trang trí trong Góc Asa | Loại placeholder và dùng được tài sản hiện có |
   | B. Làm Nhà thành màn đầy đủ ngay | Tăng scope phòng và điều hướng |
   | C. Ẩn toàn bộ tính năng trang trí | Đơn giản hơn nhưng mất giá trị đã có |

   **Khuyến nghị: A.**

   **Chặn:** WP3 và WP5.

6. **Giữ Asa nổi ở mức nào?**

   | Phương án | Tác động |
   |---|---|
   | A. Tùy chọn trong Cài đặt, mặc định tắt cho người mới | Giữ nét riêng, không làm khó first-run |
   | B. Giới thiệu ngay trên Home đầu | Dễ được thử hơn, thêm nhận thức về quyền |
   | C. Tạm ẩn khỏi giao diện mới | Giảm QA nhưng bỏ một khả năng đã làm |

   **Khuyến nghị: A.** Hoàn thiện kiểm soát trước khi tăng quảng bá.

   **Chặn:** WP7 và nội dung Cài đặt.

7. **Ưu tiên trang phục đúng hay Live2D luôn bật?**

   | Phương án | Tác động |
   |---|---|
   | A. Món chưa hỗ trợ dùng sprite và giải thích trước | Đồ mua được phản ánh đúng |
   | B. Live2D luôn bật, đồ chỉ xem ở preview | Chuyển động nhất quán nhưng kỳ vọng cá nhân hóa yếu |
   | C. Hoãn UI mới để làm rig đầy đủ | Tốn công mỹ thuật và kỹ thuật ngoài phạm vi UI chính |

   **Khuyến nghị: A.** Giữ lựa chọn Live2D, tách chế độ hiệu lực khi cần.

   **Chặn:** WP5 và hợp đồng renderer.

8. **Chat trực tuyến có phải điều kiện hoàn thành đợt này không?**

   | Phương án | Tác động |
   |---|---|
   | A. Hoàn chỉnh ngoại tuyến; trực tuyến chỉ bật khi auth/TLS sẵn | UI có thể hoàn thành độc lập hạ tầng |
   | B. Bắt buộc trực tuyến cùng đợt | Cần thêm phạm vi và gate vận hành |
   | C. Tạm bỏ giao diện chat | Giảm scope nhưng giảm vai trò đồng hành |

   **Khuyến nghị: A.**

   **Chặn:** WP6 và cách giới thiệu sản phẩm.

9. **Ngữ cảnh mặc định gửi trong chat gồm gì?**

   | Phương án | Tác động |
   |---|---|
   | A. Tin nhắn và ngữ cảnh tối thiểu; bỏ nhân khẩu học mặc định | Consent gọn hơn, ít dữ liệu hơn |
   | B. Giữ toàn bộ phạm vi hiện tại | Cá nhân hóa nhiều hơn, cần giải thích dài và chính xác |
   | C. Chỉ gửi tin nhắn | Dễ hiểu nhất, giảm liên hệ với việc và Asa |

   **Khuyến nghị: A.** Chốt danh sách trường cụ thể trước khi viết copy consent cuối.

   **Chặn:** WP6, payload và migration consent nếu cần.

10. **Tone Asa mặc định là gì?**

    | Phương án | Tác động |
    |---|---|
    | A. Mình–bạn, ấm áp, ít emoji | Phù hợp dải tuổi rộng |
    | B. Năng động, nhiều slang | Có cá tính mạnh nhưng dễ lỗi thời |
    | C. Nhập vai thân mật | Kén người dùng và cần ranh giới nội dung rõ hơn |

    **Khuyến nghị: A.** Không dùng guilt hoặc quan hệ lãng mạn mặc định.

    **Chặn:** Copy xuyên suốt và lời thoại.

### 9.2. Quyết định cần chốt trước WP tương ứng

11. **Có đổi tên Nhiệm vụ thành Việc nhỏ không?**

    | Phương án | Tác động |
    |---|---|
    | A. Việc nhỏ | Nhẹ hơn, cần mô tả rõ |
    | B. Nhiệm vụ | Quen với bản cũ và game |
    | C. Hôm nay của bạn | Mềm nhưng dễ trùng tab Home |

    **Khuyến nghị: A.** Giữ nguyên ID và cơ chế thưởng.

    **Chốt trước:** WP3.

12. **Giữ kinh tế xu hiện tại hay cân bằng lại?**

    | Phương án | Tác động |
    |---|---|
    | A. Giữ quà 50 xu, thưởng 30/20/50 và giá hiện tại | Tập trung vào UX, ít rủi ro dữ liệu |
    | B. Đổi thưởng và giá cùng UI | Cần đánh giá kinh tế và migration |
    | C. Ẩn hoàn toàn xu | Giảm gamification nhưng làm cửa hàng khó giải thích |

    **Khuyến nghị: A.** Giảm độ nổi bật của xu trước khi đổi kinh tế.

    **Chốt trước:** WP3 và WP5.

13. **Có thêm mục tiêu cá nhân viết bằng chữ trong P1 không?**

    | Phương án | Tác động |
    |---|---|
    | A. Chưa thêm trong P0, thử P1 sau kiểm chứng | Scope gọn |
    | B. Thêm một dòng tùy chọn ngay | Mục tiêu cụ thể hơn, cần lưu dữ liệu |
    | C. Làm danh sách mục tiêu đầy đủ | Tăng mạnh phạm vi ứng dụng |

    **Khuyến nghị: A.**

    **Chốt trước:** Mở rộng sau WP3.

14. **Lịch mặc định là dạng nào?**

    | Phương án | Tác động |
    |---|---|
    | A. Ngày dạng danh sách, có Tuần | Dễ đọc trên điện thoại |
    | B. Tuần dạng lưới | Nhìn tổng thể tốt hơn |
    | C. Nhớ lựa chọn nhưng hỏi ngay lần đầu | Thêm quyết định onboarding |

    **Khuyến nghị: A.** Sau đó nhớ lựa chọn người dùng.

    **Chốt trước:** WP4.

15. **Có mở rộng lịch ngoài 06:00–22:00 trong đợt này không?**

    | Phương án | Tác động |
    |---|---|
    | A. Giữ giới hạn trong P0, xem xét sau | Giảm thay đổi validation và mô hình |
    | B. Mở 00:00–24:00 ngay | Hợp lịch muộn, cần rà nghiệp vụ |
    | C. Hỗ trợ ca qua đêm ngay | Phức tạp hơn về ngày và xung đột |

    **Khuyến nghị: A.** Ghi rõ giới hạn, giữ dữ liệu cũ.

    **Chốt trước:** WP4.

16. **Nhập lịch bằng câu có hiện khi máy chủ chưa sẵn không?**

    | Phương án | Tác động |
    |---|---|
    | A. Ẩn hành động chạy, giữ giải thích nhỏ nếu cần | Không tạo đường cụt |
    | B. Hiện nút vô hiệu và lý do | Tăng nhận biết tính năng |
    | C. Cho mở rồi báo lỗi khi gửi | Dễ gây thất vọng |

    **Khuyến nghị: A.**

    **Chốt trước:** WP4 và WP6.

17. **Dùng font nào?**

    | Phương án | Tác động |
    |---|---|
    | A. Be Vietnam Pro đóng gói | Có bản sắc nhẹ và hỗ trợ tiếng Việt |
    | B. Font hệ thống | Ít tăng dung lượng, quen thuộc |
    | C. Một font trang trí cho toàn app | Đậm chất anime nhưng khó đọc dài |

    **Khuyến nghị: A**, với 400/500/600 và font hệ thống dự phòng.

    **Chốt trước:** WP1.

18. **Mức animation mặc định của Asa?**

    | Phương án | Tác động |
    |---|---|
    | A. Chuyển động nhẹ ở Home, tuân giảm chuyển động | Cân bằng cảm xúc và tài nguyên |
    | B. Nhiều phản ứng và hiệu ứng thưởng | Sống động hơn, nhiều QA hơn |
    | C. Tĩnh mặc định | Nhẹ nhất, giảm lợi thế Live2D |

    **Khuyến nghị: A.**

    **Chốt trước:** WP3 và WP7.

19. **Giới thiệu lời nhắn từ Asa lúc nào?**

    | Phương án | Tác động |
    |---|---|
    | A. Trong Cài đặt; chỉ gợi ý sau khi đã dùng có giá trị | Ít làm phiền |
    | B. Ngay cuối onboarding | Tăng tỷ lệ bật nhưng thêm friction |
    | C. Bỏ tính năng | Đơn giản nhưng mất lựa chọn đã có |

    **Khuyến nghị: A.** Mặc định tắt với người mới.

    **Chốt trước:** WP6.

20. **Ưu tiên nghiệm thu bằng cách nào?**

    | Phương án | Tác động |
    |---|---|
    | A. Host xanh, QA thiết bị, thử 8 người | Bằng chứng đầy đủ nhất cho đợt UI này |
    | B. Host xanh và người sở hữu duyệt ảnh | Nhanh hơn, còn rủi ro sử dụng thật |
    | C. Chỉ cập nhật golden | Không đủ để kết luận về tương tác |

    **Khuyến nghị: A.** Nếu thiếu thiết bị hoặc người thử, ghi gate chưa đạt thay vì coi đã xong.

    **Chốt trước:** WP8.

### 9.3. Phiếu duyệt đề xuất

> **Đã duyệt 2026-11-09:** chủ dự án chọn toàn bộ phương án khuyến nghị. Xem [`UIUX_V2_DECISIONS.md`](UIUX_V2_DECISIONS.md).

| Quyết định | Phương án khuyến nghị |
|---|---|
| Hướng thẩm mỹ | Dịu, hiện đại, anime vừa phải |
| IA | Hôm nay · Việc nhỏ · Lịch · Góc Asa |
| Onboarding | Màn chào, tên tùy chọn |
| House | Gộp vào Góc Asa, bỏ placeholder |
| Overlay | Giữ tùy chọn, mặc định tắt |
| Tone Asa | Mình–bạn, ngắn và ấm |
| Kinh tế xu | Giữ hiện tại |
| Trang phục và Live2D | Hiển thị đúng đồ bằng sprite khi cần |
| Chat | Ngoại tuyến hoàn chỉnh, trực tuyến có gate |
| Lịch | Ngày mặc định, Tuần tùy chọn |
| Khung giờ | Giữ 06:00–22:00 trong P0 |
| Font | Be Vietnam Pro |
| Lời nhắn | Tự nguyện, không xin ngay lần đầu |
| Nghiệm thu | Verify, Roborazzi, thiết bị và thử người dùng |

### 9.4. Checklist tài liệu

- [x] Đã đọc `ORIENTATION.md` trước khi khảo sát.
- [x] Đã xem hai contact sheet.
- [x] Đã mở 23 screenshot riêng bằng công cụ xem ảnh.
- [x] Đã đọc `AppNavGraph.kt` và theme.
- [x] Đã đọc Home, Quests, Shop, Alarm và Onboarding.
- [x] Đã đối chiếu Inventory, House, Chat, Schedule, Settings và Overlay.
- [x] Đã phân biệt hành vi hiện có với đề xuất mới.
- [x] Đủ chín mục theo yêu cầu.
- [x] Có quyết định giữ, đổi, gộp, bỏ và lý do.
- [x] Có tám WP với phụ thuộc, acceptance criteria và gate.
- [x] Mọi WP yêu cầu giữ `bash scripts/verify.sh` xanh.
- [x] Có yêu cầu Roborazzi cho màn thay đổi.
- [x] Giữ nguyên các ràng buộc sản phẩm và package.
- [x] Không sửa code, tạo file, build, commit hoặc push trong lượt này.
- [ ] Chưa có kết quả device QA, thử người dùng hoặc xác nhận CI mới trong lượt khảo sát.
- [ ] Các quyết định blocking cần được duyệt trước khi code.
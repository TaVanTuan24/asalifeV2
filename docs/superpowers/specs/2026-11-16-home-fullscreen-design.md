# Trang Hôm nay toàn màn hình — thiết kế ngắn

Ngày: 16/11/2026 · Trạng thái: đã duyệt

## Ý định

Owner thấy UI hiện tại xấu và bắt đầu làm lại từ trang Hôm nay. Trang này chỉ còn Asa đứng trên phông phòng phủ kín màn hình. Mọi khối thông tin khác được bỏ.

## Mục tiêu

- Phông phòng và nhân vật Asa (Live2D hoặc sprite) phủ toàn trang, tràn sau thanh trạng thái, nằm trên thanh tab dưới.
- "Nhắn Asa" thành icon tròn nhỏ ở góc dưới bên phải (dùng lại `ChatFab`).
- "Cài đặt" thành icon bánh răng nhỏ ở góc trên bên phải (owner chọn).
- Câu thoại của Asa hiện thành bong bóng nổi phía trên nhân vật.

## Không làm

- Không đổi các màn khác, màu, font hay thanh tab.
- Không đổi hành vi nhân vật: chọn Live2D/sprite, đồ đang mặc, đồ trang trí, chạm để phản ứng, dự phòng khi GL lỗi.
- Không đổi ChatSheet hay các luồng mở chat từ Asa nổi hoặc thông báo (`chatLaunchToken`).

## Phản mục tiêu

- Mất lối vào Cài đặt.
- Live2D TextureView che mất các icon.
- Các tính năng đã bỏ khỏi Home trở nên không truy cập được. Việc nhỏ vẫn ở tab Việc nhỏ, còn báo thức và lịch vẫn ở tab Lịch.

## Các hướng đã cân nhắc

1. **Dựng lại `HomeContent` theo lớp chồng nhau (chọn).** Lớp dưới là `CharacterBlock` phủ cả trang. Lớp trên gồm icon Cài đặt (TopEnd), bong bóng thoại và `ChatFab` (BottomEnd). Diff nhỏ nhất và giữ nguyên logic nhân vật.
2. **Giữ cột cuộn, cho hero cao bằng màn hình.** Không đạt "toàn trang" vì vẫn còn padding và cuộn được. Loại.
3. **Làm một màn Home mới.** Phải sửa điều hướng mà không được thêm gì. Loại.

## Thiết kế

- `HomeContent`: thay `Column(verticalScroll)` bằng một `Box(fillMaxSize)`. Bỏ `HomeHeader`, `ChatButton`, `TaskBlock`, `UtilityBlock` và nhánh bố cục `compact`.
- `CharacterBlock` nhận `Modifier.fillMaxSize()` thay cho chiều cao `hero` cố định. Sprite `AsaCharacterStage` cần `stageHeight`, nên truyền chiều cao lấy từ `BoxWithConstraints`.
- Icon Cài đặt: thêm `GearGlyph` vào `HomeGlyphs.kt`, cùng kiểu vẽ Canvas với các glyph có sẵn. Nút tròn nền mờ (surface có alpha), vùng chạm 48dp, nhãn TalkBack "Cài đặt", giữ testTag `open_settings`. Cộng thêm padding của status bar.
- `ChatFab`: đặt ở BottomEnd với padding `AsaSpacing.md` và gắn `onClick = { chatOpen = true }`. Có thể giữ testTag `home_chat` để test cũ dễ chuyển.
- Bong bóng thoại: `DialogueBubble` nổi ở vùng trên giữa, chỉ hiện khi `character?.bubbleLine` khác null.
- Gỡ các tham số không còn dùng khỏi `HomeScreen` và chỗ gọi trong `AppNavGraph`: quests, summary, `onOpenAlarms`, `onOpenSchedule`, `onOpenCorner`, `profileIncomplete`. Gỡ luôn `HomeUtilityCard` và state/VM tóm tắt nếu không còn ai dùng.
- Test: cập nhật các test UI và golden của Home (`Wp3TodayUiTest`, `Wp3GoldenTest`, `HomeLive2DSlotUiTest`, `Sprint5*`, `NavigationTest`, …). Test nào kiểm tra khối đã bỏ thì xoá hoặc chuyển assertion sang tab tương ứng. Cập nhật floor trong `verify.sh` nếu số test giảm.

## Để lại cho người làm

- Kích thước chính xác, độ mờ nền của icon và vị trí bong bóng: chỉnh khi kiểm tra trên emulator.
- Xử lý `HomeSummaryViewModel`: xoá hẳn hay để lại nếu nơi khác còn dùng.

## Kiểm chứng

`scripts/verify.sh` xanh. Trên emulator Pixel_7a, kiểm tra ở cả giao diện sáng và tối:
- Live2D và sprite hiển thị phủ kín trang.
- Hai icon nằm trên lớp Live2D.
- Mở được Cài đặt và chat.
- Chạm vào Asa thì hiện bong bóng thoại.

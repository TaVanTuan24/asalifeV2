# AsaLife — Product Requirements Document (PRD) / MVP v0.1

**Ngày lập:** 03/11/2026  
**Tên sản phẩm:** AsaLife — Your Anime Life Companion  
**Tagline:** Mỗi ngày tốt hơn một chút, cùng Asa.  
**Định hướng:** Kotlin Multiplatform Mobile (Android-first, iOS-ready).  
**Trạng thái:** Đặc tả để triển khai; chưa phải APK đã xây dựng hoặc đã kiểm thử.

## 1. Mục tiêu

Xây dựng ứng dụng Android thực sự sử dụng được, trong đó người dùng có thể được nhân vật anime Asa nhắc thức dậy, tạo/hoàn thành nhiệm vụ, nhận tiền ảo (Asa Coins), mua/sử dụng vật phẩm, tương tác với Asa và bật chibi nổi bên ngoài ứng dụng. Trò chuyện AI/TTS bổ sung tính đồng hành nhưng **không phải điều kiện để luồng chính hoạt động**.

**Mục tiêu demo:** Trên một máy Android thật, từ cài đặt → onboarding → báo thức thử → hoàn thành một nhiệm vụ → nhận xu → mua vật phẩm → nhìn thấy Asa thay đổi → bật chibi trên màn hình chính. Mỗi bước phải có dữ liệu lưu lại sau khi đóng/mở app.

**Điểm cần nói đúng:** Việc nhấn "đi làm" hoặc "hoàn thành" là **tự khai báo**, không xác minh người dùng thực sự đi làm. MVP chứng minh luồng game và tiện ích tức thì, chưa chứng minh cải thiện động lực dài hạn khi chưa có nghiên cứu người dùng.

## 2. Đối tượng và thiết bị

- Người dùng trẻ yêu thích anime, muốn có động lực thức dậy, đi làm, đi học và phát triển thói quen.
- Android đầu tiên, ưu tiên API 26+ để dùng overlay. Kiểm thử thêm hành vi permission/notification trên API 33+ và thiết bị Android 14/15+.
- Chạy offline phần nhiệm vụ, ví, cửa hàng, nhân vật, báo thức. Chỉ tính năng AI Chat yêu cầu mạng.
- Không yêu cầu đăng nhập hoặc dịch vụ backend bắt buộc cho bản đầu tiên.
- KMM/KMP phải được cấu hình với Android và iOS targets ngay từ đầu, nhưng **chỉ build và xuất APK Android ở mốc MVP**.

## 3. Tính năng thuộc MVP

### F1. Asa Room — màn hình chính
- 1 nhân vật Asa; 1 căn phòng tĩnh; trạng thái `idle`, `happy`, `sleepy`, `talking`, `celebrating` (có thể thêm 1–3 trạng thái nếu asset cho phép).
- Chạm Asa → phản ứng + bong bóng lời thoại; trạng thái/hình ảnh thay đổi theo trang phục đã mặc.
- Hiển thị số xu, lời chào theo buổi, nút đi đến Nhiệm vụ, Cửa hàng, Trò chuyện, Báo thức và Cài đặt.
- MVP dùng sprite sheet hoặc frame animation. Live2D **không bắt buộc**.

### F2. Daily Quests — nhiệm vụ và nhận xu
- Các nhiệm vụ mẫu: thức dậy, bắt đầu ngày làm việc/học, hoàn thành 25 phút tập trung, hoàn thành mục tiêu cá nhân, tổng kết ngày.
- Nhiệm vụ hiển thị trạng thái: chưa làm / đang làm / đã nhận thưởng.
- Hoàn thành nhiệm vụ tạo duy nhất 1 giao dịch nhận xu có ID định danh; không nhận trùng khi nhấn liên tục, restart app hoặc chuyển ngày.
- Với timer 25 phút: tính thời gian thực tế; có pause/resume; không tặng thưởng nếu chỉ mở rồi thoát.
- Tự khai báo "bắt đầu đi làm" được ghi rõ là tự xác nhận.

### F3. Asa Coins + Shop + Inventory
- Số dư không âm; tất cả cộng/trừ qua giao dịch có nguyên nhân và timestamp.
- 10 vật phẩm mẫu (4 trang phục/phụ kiện, 3 đồ ăn, 3 trang trí nhỏ hoặc hình nền trong phòng).
- Mua vật phẩm trừ xu trong một transaction nguyên tử; chặn mua nếu thiếu xu; vật phẩm đã mua nằm trong kho.
- Trang phục/phụ kiện có thao tác trang bị/đổi; đồ ăn có thể dùng để phát hoạt ảnh và lời thoại; không tạo cơ chế "Asa bị đói" khiến người dùng thấy có lỗi.
- Tài khoản khởi đầu có 0 xu hoặc phần quà tân thủ cố định được ghi transaction, tùy quyết định cân bằng. Khuyến nghị **50 xu tân thủ**, vật phẩm rẻ nhất 30–50 xu để có trải nghiệm mua ngay.

### F4. Asa Alarm + lời thoại
- Đặt giờ và ngày lặp; bật/tắt; kiểm thử báo thức thử trong 1–2 phút.
- Khi báo thức kêu: âm thanh có sẵn ổn định/offline, hình Asa, nút "Hoãn" và "Tắt"; thưởng 1 lần/ngày sau khi xác nhận nhiệm vụ thức dậy.
- Màn hình báo thức hỗ trợ hiện trên màn hình khóa bằng API Android chính thức, tuân thủ chính sách thông báo toàn màn hình; có fallback notification khi không thể hiển thị full screen.
- Không dựa vào internet hoặc lời thoại AI để chuông báo kêu.
- Xử lý reboot, đổi giờ, đổi múi giờ, thu hồi quyền báo thức chính xác; hiển thị hướng dẫn quyền hợp lý, tránh hứa báo thức luôn hoạt động trên mọi OEM.
- Với Android 12+, chọn chính sách `SCHEDULE_EXACT_ALARM`/`USE_EXACT_ALARM` sau khi xác định điều kiện đủ theo loại app và yêu cầu Play. Không xin quyền cao khi không cần.

### F5. Floating Asa — overlay Android
- Tùy chọn "Bật Asa nổi" (mặc định tắt), giải thích lý do cần quyền overlay.
- Chibi `TYPE_APPLICATION_OVERLAY`, có thể kéo thả, nhấn để mở quick actions hoặc app, hiển thị lời chào ngắn.
- Có nút ẩn/tắt rõ ràng, tùy chọn kích thước và độ trong suốt cơ bản nếu còn thời gian.
- Khi khóa màn hình, **không hứa overlay phủ được lock screen**; Asa hiện qua màn hình báo thức riêng hoặc sau khi mở khóa.
- Chỉ chạy nền khi người dùng chủ động bật; tuân thủ loại foreground service/notification tương ứng phiên bản Android; khi bị hệ thống dừng thì app tự phục hồi trạng thái an toàn, không ép quyền.

### F6. Asa Chat + TTS
- Một màn hình chat text (người dùng gửi / Asa trả lời); trạng thái `typing`, lỗi, thử lại, mất mạng.
- Chat có persona nhất quán: Asa vui vẻ, cổ vũ nhưng không phán xét; biết `quest completed today`, `coin balance`, `equipped outfit` và tên gọi do người dùng chọn.
- Chỉ gửi ngữ cảnh tối thiểu cần thiết cho AI, không gửi toàn bộ dữ liệu cá nhân nếu không cần.
- TTS có nút phát/ngừng và chế độ tự đọc tùy chọn; trong app dùng Android TextToSpeech trước, âm thanh cố định có sẵn cho câu chào/báo thức.
- **Fallback offline:** lời thoại theo kịch bản cục bộ khi API chat không có hoặc hết quota.
- Không nhúng khóa API bí mật vào APK phát hành. Nếu demo cần cấu hình API: khóa do người phát triển nhập ở bản debug hoặc gọi qua backend proxy bảo vệ; không commit credentials.

## 4. Ngoài phạm vi MVP

- iOS UI hoàn thiện và xuất bản TestFlight/App Store.
- Social feed, tài khoản bạn bè, leaderboard, thanh toán thật, quảng cáo, đồng bộ cloud, đa nhân vật.
- Live2D cao cấp/rigging toàn thân, giọng nói thời gian thực hai chiều, AI chủ động nghe mic nền.
- Xác minh vị trí đi làm, theo dõi hoạt động nhạy cảm, đọc thông báo ứng dụng khác hoặc dùng Accessibility Service để quan sát màn hình.
- Chibi nổi trên mọi màn hình khóa hoặc trên mọi bề mặt Android.
- Cốt truyện dài nhiều chương, lập lịch AI chủ động phức tạp.

## 5. Điều hướng và màn hình

1. Splash → onboarding ngắn (chào Asa, chọn tên hiển thị, kiểu nhiệm vụ chính, optional permissions).
2. **Home / Asa Room:** nhân vật, ví, nhiệm vụ hôm nay, truy cập nhanh các tính năng.
3. **Quests:** danh sách nhiệm vụ + timer tập trung.
4. **Shop:** danh mục, giá, trạng thái sở hữu, nút mua.
5. **Inventory:** trang bị trang phục hoặc dùng đồ ăn.
6. **Chat:** hội thoại, phát TTS, quyền riêng tư.
7. **Alarm:** thiết lập giờ/ngày lặp, báo thức thử, màn hình báo thức.
8. **Settings:** âm thanh, quyền overlay/notification/alarm, bật tắt chibi, xuất/xóa dữ liệu cục bộ (có thể nâng cấp sau).

Tab đề xuất: **Home / Quests / Shop / Chat**, với Alarm và Settings từ Home.

## 6. Kinh tế game v0.1 (configurable)

| Hoạt động | Xu | Giới hạn |
|---|---:|---|
| Hoàn thành nhiệm vụ thức dậy | +30 | 1/ngày |
| Xác nhận bắt đầu ngày làm việc/học | +20 | 1/ngày |
| Phiên tập trung 25 phút | +40 | 3/ngày |
| Mục tiêu cá nhân | +50 | 1/ngày |
| Tổng kết ngày | +20 | 1/ngày |
| Quà tân thủ | +50 | 1/lần cài mới |

Giá mẫu: đồ ăn 30–60, phụ kiện 80–120, trang phục 150–300, trang trí 100–200. Tất cả là **tiền ảo không quy đổi**. Không phạt mất chuỗi ngày, không bỏ đói Asa, không gây áp lực bằng lời thoại tiêu cực.

## 7. Kiến trúc Kotlin Multiplatform

Dùng Compose Multiplatform chia sẻ UI và business logic; một Android app entry riêng; cấu trúc shared có `commonMain`, `androidMain`, `iosMain`; đăng ký iOS targets nhưng chỉ CI/build Android hiện tại. Android-only services triển khai qua interface/adapter để đổi sang iOS native sau này.

```text
AsaLife/
├── androidApp/                       # Android entry, manifest, services, broadcast receivers
│   └── src/main/kotlin/.../
│       ├── MainActivity.kt
│       ├── alarm/                   # AlarmManager, AlarmReceiver, AlarmActivity
│       ├── overlay/                 # FloatingAsaService + WindowManager
│       └── tts/                     # AndroidSpeechEngine
├── shared/                          # KMP library (Android + iOS targets)
│   └── src/
│       ├── commonMain/kotlin/.../
│       │   ├── app/                 # Compose App(), theme, navigation
│       │   ├── feature/home/
│       │   ├── feature/quest/
│       │   ├── feature/shop/
│       │   ├── feature/chat/
│       │   ├── feature/alarm/
│       │   ├── domain/model/
│       │   ├── domain/usecase/
│       │   ├── data/local/          # Room KMP DAOs, entities, repos
│       │   ├── data/remote/         # AI adapter via Ktor (optional)
│       │   └── platform/            # AlarmScheduler, SpeechEngine, OverlayController
│       ├── androidMain/kotlin/.../   # Android DB builder / adapters
│       ├── iosMain/kotlin/.../       # iOS DB builder / capability implementations later
│       └── commonTest/kotlin/.../    # deterministic domain tests
├── iosApp/                           # Entry skeleton only; not built in MVP
├── gradle/libs.versions.toml
├── docs/
└── README.md
```

**Lưu ý kỹ thuật:** Với Android Gradle Plugin 9+, tài liệu Kotlin đề xuất tách Android app entry khỏi KMP shared library. Dùng version catalog; không tự nâng Kotlin/AGP/Compose tùy tiện ngoài compatibility matrix. Trên Windows/Linux chỉ build Android; build iOS cần macOS/Xcode.

**Thư viện dự kiến:** Coroutines + StateFlow, Compose Multiplatform, Navigation Compose Multiplatform, Room KMP, Ktor Client (cho chat), kotlinx.serialization. Lựa chọn phiên bản cụ thể tại thời điểm setup theo phiên bản tương thích được hỗ trợ.

## 8. Hợp đồng abstraction platform

Các interface dưới đây được định nghĩa ở shared code; Android implement ngay, iOS implement hoặc trả capability không hỗ trợ đúng cách, tránh crash/TODO giả:

```kotlin
interface AlarmScheduler {
    suspend fun schedule(rule: AlarmRule): ScheduleResult
    suspend fun cancel(alarmId: String)
    fun capability(): AlarmCapability
}

interface OverlayController {
    fun isAvailable(): Boolean
    suspend fun enable(): OverlayResult
    suspend fun disable()
}

interface SpeechEngine {
    suspend fun speak(text: String): SpeechResult
    fun stop()
}

interface CompanionChatGateway {
    suspend fun reply(messages: List<ChatMessage>, context: CompanionContext): ChatResult
}
```

Có thể dùng dependency injection thủ công ở MVP, không bắt buộc thêm framework DI.

## 9. Mô hình dữ liệu tối thiểu

- `UserProfile(id, displayName, preferredMode, createdAt)`.
- `CompanionState(id, mood, equippedOutfitId, currentPose, updatedAt)`.
- `QuestDefinition(id, title, kind, rewardAmount, dailyLimit, enabled)`.
- `QuestProgress(id, questId, localDate, status, elapsedSeconds, claimedCount)`.
- `WalletTransaction(id, type, amountSigned, sourceType, sourceId, createdAt)`.
- `ShopItem(id, type, price, assetKey, isConsumable)`.
- `InventoryEntry(itemId, quantity, isEquipped)`.
- `AlarmRule(id, hour, minute, weekdays, enabled, speechAssetKey)`.
- `ChatMessage(id, role, content, createdAt)`.

**Bất biến bắt buộc:** Số dư không âm; không trừ xu nếu không giao vật phẩm; mỗi completion được thưởng đúng một lần; transaction atomic và idempotent (unique reward key theo user/quest/date/attempt); hoàn tất mua hàng và cập nhật inventory trong cùng DB transaction. Với task lặp giới hạn, tạo attempt IDs thực sự khác nhau.

## 10. Kiểm thử và tiêu chí chấp nhận (Definition of Done)

**A. KMM:** `commonMain` chứa domain + UI; iOS target tồn tại, không bị phụ thuộc Android `Context`; build Android qua Gradle thành công.

**B. Core loop:** Một người dùng mới có thể hoàn tất nhiệm vụ, nhận xu, mua một item, trang bị item; restart app không mất trạng thái. Nhấn hoàn thành 10 lần liên tiếp không cộng quá giới hạn.

**C. Báo thức:** Đặt báo thức thử, khóa màn hình, chuông kêu offline; có stop/snooze; có fallback khi quyền bị từ chối; reboot và permission change được xử lý trong phạm vi thiết bị test.

**D. Overlay:** Sau khi cấp quyền, chibi xuất hiện khi sang ứng dụng khác; kéo, chạm, ẩn, tắt; khi thu hồi quyền app không crash, không che UI hệ thống quan trọng.

**E. Chat/TTS:** Có phản hồi AI khi API khả dụng và fallback offline khi unavailable; có đọc/dừng phát giọng; không lộ API key.

**F. Chất lượng:** Không crash trên luồng demo; thao tác có loading/error state; dark mode không phá bố cục; basic accessibility (contentDescription, touch target, tắt âm).

**G. Quyền riêng tư:** Dữ liệu cục bộ; thông báo rõ AI cần mạng; không thu mic/background location, không xin quyền không liên quan.

**H. Art:** Asset gốc, tự tạo hoặc có license rõ ràng; không lấy art anime có bản quyền một cách tùy tiện.

## 11. Rủi ro và biện pháp

| Rủi ro | Giải pháp |
|---|---|
| Báo thức không đúng giờ do permission/OEM | `AlarmManager` theo tài liệu chính thức, kiểm thử máy thật, fallback notification, hướng dẫn quyền |
| Overlay bị hạn chế bởi hệ thống | Permission explicit, tự tắt an toàn khi bị thu hồi, không hứa luôn hiện ở lock screen |
| Chibi/asset mất nhiều công | Sprite animation nhỏ, 1 nhân vật, 1 căn phòng, outfit theo layer |
| Chat API gián đoạn/chi phí | Offline scripted dialogue, giới hạn context, tùy chọn AI, không phụ thuộc core loop |
| iOS khó đưa lên sau | Platform interfaces + common UI/domain + Room KMP; không dùng Android framework trong commonMain |
| Token/khóa API bị lộ | Không hardcode secret trong repo/APK; proxy backend hoặc cơ chế cấu hình dev có cảnh báo |
| Phạm vi tăng | Không thêm tính năng ngoài MVP trước khi hoàn thành core loop + alarm + overlay |

## 12. Nguồn kỹ thuật chính thức (truy cập 03/11/2026)

- Kotlin Multiplatform get started: https://kotlinlang.org/docs/multiplatform-get-started.html
- Kotlin Multiplatform project structure: https://kotlinlang.org/docs/multiplatform/multiplatform-project-recommended-structure.html
- Compose Multiplatform app setup: https://kotlinlang.org/docs/multiplatform/compose-multiplatform-getting-started.html
- Room KMP: https://developer.android.com/kotlin/multiplatform/room
- Android alarms: https://developer.android.com/develop/background-work/services/alarms
- Android overlay: https://developer.android.com/reference/android/view/WindowManager.LayoutParams
- Ktor KMP client: https://ktor.io/docs/client-create-multiplatform-application.html

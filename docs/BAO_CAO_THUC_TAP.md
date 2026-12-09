# Báo cáo thực tập: Phát triển ứng dụng AsaLife

Cập nhật ngày 08/12/2026

## Thông tin thực tập

Trong 5 tuần thực tập, đề tài AsaLife đi từ bản đặc tả sản phẩm đến ứng dụng đã phát hành trên Google Play, kèm máy chủ chat riêng.

| Mục | Nội dung |
| --- | --- |
| Sinh viên thực hiện | \[Họ tên, MSSV, lớp\] |
| Trường / khoa | \[Tên trường, khoa\] |
| Đơn vị thực tập | \[Tên công ty, địa chỉ\] |
| Người hướng dẫn tại đơn vị | \[Họ tên, chức vụ\] |
| Giảng viên hướng dẫn | \[Họ tên\] |
| Vị trí | Thực tập sinh lập trình Android |
| Thời gian | 03/11/2026 – 07/12/2026 (theo lịch sử Git; chỉnh lại theo quyết định thực tập) |
| Đề tài | Thiết kế và phát triển ứng dụng AsaLife: bạn đồng hành anime giúp xây dựng thói quen hằng ngày, trên Android bằng Kotlin Multiplatform |
| Mã nguồn | Kho GitHub `TaVanTuan24/asalifeV2` |

**Mục tiêu thực tập:**

- Áp dụng kiến thức lập trình di động vào một sản phẩm thật, từ đặc tả đến phát hành.
- Làm quen quy trình phát triển chuyên nghiệp: thiết kế trước khi code, nhánh và pull request, review, kiểm thử tự động, CI.
- Tìm hiểu các phần khó của Android: báo thức chính xác, dịch vụ nền, overlay, đồ hoạ OpenGL, mô hình AI trên máy.
- Xây dựng và vận hành một máy chủ backend tích hợp mô hình ngôn ngữ lớn.

## 1. Tổng quan

AsaLife là ứng dụng Android tiếng Việt giúp người dùng xây dựng thói quen hằng ngày cùng Asa, một nhân vật anime chuyển động bằng Live2D. Khẩu hiệu sản phẩm: "Mỗi ngày tốt hơn một chút, cùng Asa."

**Vấn đề:** người trẻ khó dậy đúng giờ, khó giữ lịch học/làm và dễ bỏ dở thói quen. Các ứng dụng báo thức và to-do thông thường khô khan, không tạo động lực quay lại.

**Giải pháp:** gộp báo thức, lịch tuần, việc nhỏ hằng ngày và hẹn giờ tập trung vào một ứng dụng có nhân vật đồng hành. Làm xong việc thì nhận xu ảo, dùng xu mua trang phục, đồ ăn, đồ trang trí cho Asa. Người dùng có thể trò chuyện với Asa, và Asa có thể đề xuất đặt báo thức hoặc thêm lịch ngay trong khung chat.

**Đối tượng:** người trẻ (học sinh, sinh viên, người mới đi làm) yêu thích anime, dùng điện thoại Android 8.0 (API 26) trở lên.

**Nguyên tắc thiết kế:**

- Chạy offline cho mọi luồng chính (việc nhỏ, ví xu, cửa hàng, báo thức, lịch). Chỉ chat online cần mạng, và khi máy chủ lỗi app dùng kịch bản trên máy.
- Không cần đăng nhập. Dữ liệu cá nhân và ký ức của Asa nằm trên điện thoại; máy chủ chat không lưu trạng thái.
- Không gây áp lực: không phạt mất chuỗi ngày, không "bỏ đói" Asa, lời thoại luôn tích cực. Việc "hoàn thành" là tự xác nhận và app nói rõ điều đó.
- Xin quyền tối thiểu: không dùng `USE_EXACT_ALARM`, không dùng Accessibility Service.

**Quy mô dự án (tại 08/12/2026):**

| Chỉ số | Giá trị |
| --- | --- |
| Thời gian phát triển | 03/11/2026 – 07/12/2026 (5 tuần) |
| Số commit | 691 |
| Pull request đã merge | 149 |
| Mã nguồn Kotlin (không tính test) | khoảng 50.500 dòng |
| Mã kiểm thử Kotlin | khoảng 48.700 dòng |
| Phiên bản phát hành gần nhất | 0.1.2 (versionCode 3, bật R8); bản 0.1.1 đã lên Google Play |
| Trang giới thiệu (landing page) | [tavantuan24.github.io/asalifeV2/landing](https://tavantuan24.github.io/asalifeV2/landing/) |
| Mã ứng dụng | `io.github.tavantuan24.asalife` |

## 2. Tính năng

Ứng dụng có 4 tab chính (Hôm nay · Việc nhỏ · Góc Asa · Lịch), cùng Báo thức, Chat, Cài đặt và các tính năng chạy ngoài app (widget, màn hình khoá, Asa nổi). Toàn bộ giao diện theo phong cách **Cozy Clay**: màu ấm, bo tròn, chữ Nunito cho tiêu đề và Be Vietnam Pro cho nội dung.

### 2.1. Khởi động và hồ sơ

- Màn hình chờ giữ đến khi Live2D vẽ xong khung hình đầu, tránh nháy trắng.
- Màn chào dạng hội thoại với Asa; người dùng nhập tên, giới tính, tuổi, nghề nghiệp, giờ học/làm.
- Lần đầu mở app tặng 50 xu tân thủ, chỉ một lần (khoá định danh `gift:<profileId>:new-user-v1`).
- Trang Hồ sơ dạng thẻ nhóm, nút Lưu hồ sơ ghim ở cuối.

### 2.2. Hôm nay — phòng của Asa

- Asa Live2D toàn màn hình trong căn phòng, thở, chớp mắt, phản ứng khi chạm (chọn chuyển động theo vùng chạm).
- HUD hiển thị số xu và việc hôm nay; lời chào thay đổi theo buổi.
- Bong bóng thoại; nút chat nổi mở khung trò chuyện (hiệu ứng mở ra từ nút).
- Trang phục đang mặc hiển thị trực tiếp trên mô hình Live2D.

### 2.3. Trò chuyện với Asa

- Chat online qua máy chủ của dự án (mô hình ngôn ngữ lớn); khi máy chủ lỗi hoặc mất mạng, app tự chuyển sang kịch bản trả lời trên máy.
- Asa biết ngữ cảnh: tên, số xu, trang phục, việc hôm nay, giờ địa phương, báo thức và lịch tuần.
- **Hành động trong chat:** Asa đề xuất đặt báo thức hoặc thêm lịch dưới dạng thẻ có nút Lưu / Sửa / Bỏ; chỉ khi người dùng bấm Lưu dữ liệu mới được ghi.
- **Ký ức của Asa:** app tự tóm tắt hội thoại và ghi nhớ các điều quan trọng (cách xưng hô, thói quen, sở thích, mục tiêu). Ghi chú "Asa đã ghi nhớ: …" hiện dưới câu trả lời, có nút Bỏ. Trang "Asa nhớ gì về bạn" cho xem, sửa, xoá.
- Chọn tính cách Asa trong Cài đặt; xưng hô "cậu – tớ".
- Đọc to câu trả lời bằng giọng tiếng Việt offline (mô hình ONNX chạy trên máy), có gói giọng tải riêng và kiểm tra mã băm.
- Báo cáo câu trả lời không phù hợp (Cài đặt › Dữ liệu và trò chuyện).

### 2.4. Việc nhỏ — nhiệm vụ hằng ngày

- Danh sách việc hằng ngày tự xác nhận (thức dậy, bắt đầu ngày làm/học, mục tiêu cá nhân, tập trung 25 phút…), mỗi việc thưởng xu một lần mỗi ngày.
- Vòng tiến độ, thẻ chuỗi ngày (streak) và tổng kết tuần; không phạt khi mất chuỗi.
- **Hẹn giờ tập trung 25 phút:** bắt đầu / tạm dừng / tiếp tục / huỷ; tính theo đồng hồ thật kể cả khi tắt màn hình hoặc app bị đóng; xong phiên được +40 xu (1 lần/ngày). Đếm ngược hiện trên màn hình khoá qua thông báo.

### 2.5. Cửa hàng và kho đồ

- Cửa hàng trang phục, đồ ăn, đồ trang trí phòng; chip giá và báo thiếu bao nhiêu xu.
- **Phòng thử đồ:** xem trước trang phục trên Asa trước khi mua.
- Mua hàng trừ xu và thêm vào kho trong cùng một giao dịch cơ sở dữ liệu; không thể mua trùng hay âm xu.
- Kho đồ: mặc/đổi trang phục (có màn chờ tải mô hình), dùng đồ ăn để Asa phản ứng.

### 2.6. Lịch tuần

- Xem theo danh sách ngày hoặc lưới tuần; thẻ "đang diễn ra".
- Trình soạn lịch: tên, giờ, ngày lặp, nhóm màu; nhập nhanh bằng câu tiếng Việt tự nhiên (máy chủ diễn giải câu thành mục lịch).
- Nhắc lịch bằng thông báo; tên mục ẩn trên màn hình khoá nếu máy đặt chế độ riêng tư.
- Báo thức nhắc lịch: tự đặt báo thức dựa trên lịch.

### 2.7. Báo thức

- Danh sách và trình sửa báo thức (bánh xe chọn giờ, ngày lặp, chọn ngày cụ thể), hoãn 5 phút.
- Dùng báo thức chính xác (`SCHEDULE_EXACT_ALARM`) sau khi người dùng đồng ý; có trang giải thích quyền và trạng thái.
- Màn hình reo hiện trên màn hình khoá (full-screen intent), có thông báo dự phòng khi hệ thống chặn.
- **Thử thách tắt chuông:** bật theo từng báo thức, phải chạm Asa 3 lần mới tắt; hỗ trợ TalkBack.
- **Asa chào buổi sáng:** sau khi tắt chuông, Asa đọc tóm tắt ngày (thời tiết, lịch, việc cần làm) trên thẻ buổi sáng.
- Hoạt động sau khởi động lại máy, cả trước khi mở khoá lần đầu (Direct Boot); xử lý đổi giờ, đổi múi giờ, báo thức bị lỡ.
- Chuông chạy hoàn toàn offline; tự dừng sau 10 phút.

### 2.8. Ngoài ứng dụng

- **Widget màn hình chính:** Asa và việc hôm nay, biểu cảm theo tiến độ.
- **Hình nền khoá Live2D:** Asa chuyển động làm hình nền (live wallpaper).
- **Màn hình khoá:** đếm ngược tập trung, thẻ buổi sáng, lịch đang diễn ra; không hiện tên việc riêng tư.
- **Asa nổi:** nhân vật chibi nổi trên các app khác (quyền `SYSTEM_ALERT_WINDOW`, mặc định tắt), kéo thả, chạm mở thao tác nhanh.
- **Lời nhắc (nudge):** thông báo động viên, chọn tần suất.

### 2.9. Cài đặt và dữ liệu

- Một trang trung tâm chia theo danh mục: hồ sơ, Asa, thông báo, báo thức, giọng đọc, Asa nổi, dữ liệu và trò chuyện.
- Biểu tượng (!) giải thích ngắn ở các mục khó hiểu.
- Sao lưu tự động qua Android Auto Backup; chính sách quyền riêng tư công khai.
- Hỗ trợ cỡ chữ lớn (đến 200%), TalkBack và chế độ giảm chuyển động.

## 3. Kiến trúc dự án

Dự án dùng **Kotlin Multiplatform**: giao diện, logic nghiệp vụ và cơ sở dữ liệu nằm trong module dùng chung `shared`; phần phụ thuộc Android (báo thức, overlay, Live2D, widget, giọng đọc) nằm trong `androidApp`. Hiện chỉ build Android; mục tiêu iOS đã khai báo nhưng chưa phát hành.

```mermaid
flowchart TB
  subgraph shared
    app["app · DI, điều hướng, theme"] --> feature
    feature["feature · Compose + ViewModel"] --> domain["domain · model, use case, repository"]
    feature --> platform["platform · interface hệ điều hành"]
    platform --> domain
    data["data · Room, client chat"] --> domain
  end
  androidApp["androidApp · báo thức, Live2D, overlay, TTS"] --> platform
  data -- "HTTPS + X-Asa-Key" --> server["server · Ktor chat"]
  server --> llm["API mô hình ngôn ngữ"]
```

Mũi tên chỉ chiều phụ thuộc: mọi tầng trong `shared` đi vào `domain`; `androidApp` chỉ cài đặt các interface của `platform`, còn chat đi từ tầng `data` qua HTTPS tới máy chủ.

### 3.1. Tổng quan thư mục gốc

Kho mã gồm 3 module Gradle chính (`androidApp`, `shared`, `server`) cùng các thư mục tài nguyên, công cụ và tài liệu.

```plaintext
asalifeV2/
├── androidApp/          Vỏ Android: khởi chạy app, báo thức, Live2D, widget, giọng đọc
├── shared/              Mã nguồn chính dùng chung (KMP): giao diện, nghiệp vụ, dữ liệu
├── server/              Máy chủ chat Ktor
├── iosApp/              Vỏ iOS (mới là khung giữ chỗ)
├── third_party/         Live2D Cubism SDK for Java, font kèm giấy phép
├── art/                 Bộ hình ảnh và âm thanh gốc (asset pack v3)
├── output/              Nguồn và công cụ dựng mô hình Live2D: trang phục, tóc
├── scripts/             verify.sh, kiểm tra nội dung APK, đồng bộ asset
├── docs/                Tài liệu: PRD, thiết kế, API, quyền riêng tư, landing page
├── gradle/              Version catalog, wrapper
└── .github/workflows/   CI (android.yml)
```

### 3.2. shared/ — mã nguồn chính

`shared` dùng các source set chuẩn của Kotlin Multiplatform: `commonMain` chạy trên mọi nền tảng, `androidMain` và `iosMain` là phần riêng từng nền tảng. Số trong ngoặc là số file Kotlin; `…/asalife/` viết tắt cho `io/github/tavantuan24/asalife/`.

```plaintext
shared/
├── schemas/                                  Schema Room đã xuất, phiên bản 1–24
└── src/
    ├── commonMain/
    │   ├── kotlin/…/asalife/
    │   │   ├── app/                    (14)  AppContainer (DI), điều hướng, thanh tab
    │   │   │   ├── components/         (17)  Thành phần giao diện dùng chung
    │   │   │   └── theme/              (12)  Màu, chữ, hình dạng Cozy Clay
    │   │   ├── art/                    (15)  Danh mục sprite, trang phục, đồ trang trí
    │   │   ├── platform/               (18)  Interface cổng nền tảng (báo thức, Live2D…)
    │   │   ├── domain/
    │   │   │   ├── model/              (14)  Hồ sơ, nhiệm vụ, vật phẩm, giao dịch
    │   │   │   ├── repository/         (12)  Chỉ interface lấy/ghi dữ liệu
    │   │   │   ├── usecase/            (10)  Hoàn thành việc, mua, mặc đồ, nhận thưởng
    │   │   │   ├── alarm/               (9)  Luật báo thức, máy trạng thái chuông, báo lỡ
    │   │   │   ├── overlay/             (6)  Máy trạng thái Asa nổi
    │   │   │   ├── chat/                (5)  Ngữ cảnh chat, hành động đề xuất, ký ức
    │   │   │   ├── schedule/            (4)  Luật lịch tuần
    │   │   │   └── focus/ nudge/ time/  (5)  Tập trung, lời nhắc, giờ địa phương
    │   │   ├── data/
    │   │   │   ├── local/               (8)  AsaLifeDatabase, dữ liệu mẫu
    │   │   │   │   ├── dao/            (18)  Truy vấn Room
    │   │   │   │   ├── entity/         (20)  Bảng dữ liệu
    │   │   │   │   └── migration/      (22)  Nâng cấp schema không mất dữ liệu
    │   │   │   ├── repository/         (13)  Cài đặt interface của domain bằng Room
    │   │   │   └── remote/              (6)  Client chat Ktor, tóm tắt, diễn giải lịch
    │   │   └── feature/                      Màn hình Compose + ViewModel theo tính năng
    │   │       ├── home/               (16)  Phòng của Asa, HUD, khung chat
    │   │       ├── schedule/           (14)  Lịch tuần, trình soạn lịch, nhắc lịch
    │   │       ├── alarm/              (13)  Danh sách, trình sửa, màn reo, xin quyền
    │   │       ├── corner/             (10)  Cửa hàng, phòng thử đồ, kho đồ
    │   │       ├── quest/               (9)  Việc nhỏ, chuỗi ngày, tổng kết tuần
    │   │       ├── onboarding/          (8)  Màn chờ, màn chào dạng chat, hồ sơ
    │   │       ├── settings/            (7)  Cài đặt trung tâm, giọng đọc, ký ức
    │   │       ├── overlay/             (7)  Cài đặt và giao diện Asa nổi
    │   │       └── chat/ focus/ …       (7)  ViewModel chat, hẹn giờ, lời nhắc, màn phụ
    │   └── composeResources/                 Ảnh WebP (95), tệp dữ liệu (21), font
    ├── androidMain/                    (10)  Phần Android của expect/actual: DB, HTTP
    ├── iosMain/                         (9)  Phần iOS của expect/actual (chưa build)
    ├── commonTest/                     (77)  Unit test logic dùng chung
    └── androidHostTest/                (61)  Test JVM với Room thật: migration, repository
```

Tầng `domain` chứa quy tắc nghiệp vụ thuần, không phụ thuộc Android, Room hay Ktor; `feature` chỉ gọi `domain` và `platform`, không gọi thẳng `data`.

### 3.3. androidApp/ — vỏ Android

`androidApp` cài đặt các interface trong `platform` bằng API Android và chứa mọi thứ chỉ chạy trên Android: báo thức, dịch vụ nền, Live2D, widget, giọng đọc.

```plaintext
androidApp/
├── build.gradle.kts                    Build, ký, R8, tách APK theo ABI
├── proguard-rules.pro                  Luật giữ lớp cho R8 (Live2D Core, ONNX)
└── src/
    ├── main/
    │   ├── AndroidManifest.xml         Activity, Service, Receiver, quyền
    │   ├── kotlin/…/asalife/
    │   │   ├── MainActivity.kt …  (2)  Điểm vào app, khởi tạo ứng dụng
    │   │   ├── alarm/            (21)  Đặt báo thức, chuông, màn reo, Direct Boot
    │   │   ├── tts/               (1)  Giọng đọc hệ thống (TextToSpeech)
    │   │   │   └── ami/          (17)  Giọng tiếng Việt offline: âm vị, ONNX, PCM
    │   │   ├── overlay/          (12)  Asa nổi: foreground service, cửa sổ overlay
    │   │   ├── live2d/           (10)  Vẽ Live2D bằng OpenGL ES, cache, ảnh tĩnh
    │   │   ├── nudge/             (6)  Lời nhắc động viên (WorkManager)
    │   │   ├── wallpaper/         (5)  Hình nền khoá Live2D
    │   │   ├── focus/             (4)  Hẹn giờ tập trung, đếm ngược
    │   │   ├── schedule/          (4)  Nhắc lịch, dòng "đang diễn ra"
    │   │   ├── di/                (3)  Ghép adapter Android vào AppContainer
    │   │   ├── widget/            (3)  Widget "Asa hôm nay"
    │   │   └── backup/            (1)  Android Auto Backup
    │   ├── java/…/live2d/         (1)  Lớp mô hình Live2D viết bằng Java
    │   ├── assets/live2d/              12 mô hình: Asa gốc, 10 trang phục, Hiyori
    │   ├── assets/ami/                 Từ điển phát âm, manifest gói giọng đọc
    │   └── res/                        Icon, layout widget, màu sáng/tối
    ├── debug/                          Cấu hình mạng riêng bản debug
    ├── release/                        Manifest riêng bản phát hành
    └── test/                    (137)  Test Robolectric; screenshots/ có 854 ảnh mẫu
```

### 3.4. server/ — máy chủ chat

```plaintext
server/
├── build.gradle.kts                         Cấu hình build
├── .env.example                             Mẫu biến môi trường (khoá API, giới hạn)
└── src/
    ├── main/kotlin/…/server/          (14)
    │   ├── Main.kt, ServerConfig.kt         Khởi động, đọc cấu hình
    │   ├── ChatRoutes.kt                    Endpoint /v1/*, khoá ứng dụng
    │   ├── ChatHandler.kt                   Xử lý một lượt chat
    │   ├── AsaPersona.kt                    Prompt tính cách Asa
    │   ├── LlmProvider.kt                   Gọi API mô hình ngôn ngữ
    │   ├── ChatActions.kt, ChatMemory.kt    Tách hành động đề xuất, ký ức
    │   ├── ChatSummarize.kt                 Tóm tắt hội thoại
    │   ├── ScheduleInterpret.kt             Câu tiếng Việt thành lịch
    │   ├── ChatReport.kt                    Nhận báo cáo câu trả lời
    │   ├── RateLimiter.kt, ChatDatabase.kt  Giới hạn tần suất (SQLite)
    │   └── WireModels.kt                    Cấu trúc JSON vào/ra
    └── test/                           (9)  Test route, giới hạn tần suất, tách phản hồi
```

### 3.5. Phân tầng trong `shared`

Code chia theo kiến trúc sạch (Clean Architecture) kết hợp MVVM, phụ thuộc chỉ đi một chiều vào `domain`:

| Tầng | Package | Nội dung | Được phụ thuộc vào |
| --- | --- | --- | --- |
| Giao diện | `feature/*` | Màn hình Compose, `UiState`, `ViewModel` theo từng tính năng (home, quest, corner, schedule, alarm, chat, settings, onboarding, overlay, focus, nudge) | `domain`, `platform`, `app/components` |
| Ứng dụng | `app` | `AppContainer` (DI), điều hướng, thanh tab, theme Cozy Clay, thành phần dùng chung | mọi tầng |
| Nghiệp vụ | `domain/*` | Model, interface repository, use case (hoàn thành việc, mua, mặc, dùng đồ, nhận thưởng báo thức), máy trạng thái báo thức và Asa nổi, luật lịch, thời gian | không phụ thuộc tầng nào khác |
| Cổng nền tảng | `platform` | Interface cho phần riêng của hệ điều hành: `AlarmScheduler`, `OverlayController`, `SpeechEngine`, `CharacterRenderer`, `CompanionChatGateway`… | `domain` |
| Dữ liệu | `data/local`, `data/repository`, `data/remote` | Room (entity, DAO, migration), repository cài đặt interface của domain, client HTTP chat | `domain`, `platform` |

Quy tắc phân tầng được giữ trong mã nguồn (rà lại ngày 07/12/2026: không có vi phạm): `domain` không import `data`, `feature` hay `app`; `feature` không import `data`; các `feature` không phụ thuộc vòng lẫn nhau (PR #143, #144).

### 3.6. Dữ liệu và tính toàn vẹn

- Cơ sở dữ liệu Room `AsaLifeDatabase`, schema phiên bản 24. Mọi phiên bản 1–24 được xuất schema và có test migration; không dùng xoá-tạo-lại khi nâng cấp.
- **Ví xu theo sổ cái:** không có cột số dư; số xu = `SUM(amountSigned)` trên bảng `wallet_transactions`.
- **Chống nhận trùng:** mỗi giao dịch có khoá duy nhất, ví dụ `reward:<userId>:<questId>:<yyyy-MM-dd>:1` cho thưởng ngày và `purchase:<userId>:<operationId>` cho mua hàng. Bấm liên tục, khởi động lại hay qua ngày đều không tạo giao dịch thứ hai.
- Mua hàng trừ xu và thêm vật phẩm vào kho trong cùng một transaction ghi.
- Ngày thưởng tính theo lịch địa phương qua `TimeEnvironment` (có thể thay trong test), nên đổi múi giờ không làm sai thưởng.

### 3.7. Luồng một lượt chat

1. Người dùng gửi tin trong `ChatSheet`; `ChatViewModel` gọi `CompanionChatGateway`.
2. `RepositoryChatContextLoader` gom ngữ cảnh từ Room: hồ sơ, xu, trang phục, việc hôm nay, báo thức, lịch, các lượt gần nhất, ký ức và bản tóm tắt.
3. `BackendChatGateway` gửi `POST /v1/chat` qua HTTPS kèm khoá ứng dụng `X-Asa-Key`.
4. Máy chủ dựng prompt tính cách Asa, gọi mô hình ngôn ngữ, trả về câu trả lời, hành động đề xuất (báo thức/lịch) và ký ức mới.
5. App lưu tin nhắn và ký ức vào Room, hiện thẻ hành động; chỉ khi người dùng bấm Lưu mới tạo báo thức hoặc mục lịch.
6. Máy chủ lỗi hoặc hết thời gian (60 giây) → `ScriptedCompanionChatGateway` trả lời bằng kịch bản trên máy.

## 4. Công nghệ sử dụng

Toàn bộ ứng dụng và máy chủ viết bằng Kotlin; giao diện dùng Compose Multiplatform.

| Nhóm | Công nghệ | Phiên bản |
| --- | --- | --- |
| Ngôn ngữ | Kotlin (bytecode Java 17, build bằng JDK 21) | 2.4.21 |
| Giao diện | Compose Multiplatform, Material 3 | 1.12.2 / 1.12.0-alpha03 |
| Điều hướng, vòng đời | Navigation Compose, Lifecycle ViewModel | 2.10.0 / 2.11.0 |
| Cơ sở dữ liệu | Room (KSP) + SQLite bundled | 2.8.5 / 2.6.2 |
| Bất đồng bộ | Kotlin Coroutines, Flow | 1.11.0 |
| Dữ liệu, thời gian | kotlinx.serialization, kotlinx-datetime | 1.12.0 / 0.8.0 |
| Mạng | Ktor Client (OkHttp trên Android) | 3.6.1 |
| Tác vụ nền | WorkManager, AlarmManager, Foreground Service | 2.10.1 |
| Nhân vật | Live2D Cubism SDK for Java (OpenGL ES) | 5-r.5 |
| Giọng đọc offline | ONNX Runtime | 1.31.1 |
| Theo dõi lỗi (bản phát hành) | Firebase Crashlytics, Analytics | BoM 35.2.0 |
| Máy chủ | Ktor Server, Exposed + SQLite (giới hạn tần suất) | 3.6.1 |
| Mô hình ngôn ngữ | API tương thích OpenAI; mặc định DeepSeek-V4.1-Flash | — |
| Hạ tầng | AWS EC2, Caddy (HTTPS tự động qua sslip.io) | — |
| Build | Gradle, Android Gradle Plugin | 9.6.1 / 9.3.1 |
| Kiểm thử | kotlin.test, JUnit, Robolectric, Roborazzi, Ktor MockEngine | Robolectric 4.17, Roborazzi 1.77.0 |
| CI | GitHub Actions (Ubuntu 24.04) | — |

SDK Android: `compileSdk` 37, `targetSdk` 36, `minSdk` 26. APK tách theo kiến trúc CPU (`arm64-v8a`, `x86_64`) vì riêng ONNX Runtime đã hơn 30 MiB mỗi kiến trúc; không hỗ trợ máy 32-bit.

## 5. Máy chủ chat và bảo mật

Máy chủ Ktor không lưu hội thoại: điện thoại giữ lịch sử, ký ức và tóm tắt, gửi kèm mỗi yêu cầu. Các endpoint chính: `POST /v1/chat` (một lượt chat), `/v1/chat/summarize` (tóm tắt), `/v1/schedule/interpret` (câu tiếng Việt thành lịch), `/v1/chat/report` (báo cáo câu trả lời), mô tả trong `docs/api/chat-v1.yaml`.

- HTTPS qua Caddy; bản phát hành chặn kết nối không mã hoá, Ktor chỉ nghe `127.0.0.1`.
- Mọi route cần header `X-Asa-Key`; giới hạn 500 yêu cầu/ngày mỗi lượt cài và 2.000/ngày mỗi IP; thân yêu cầu tối đa 64 KiB.
- Khoá API mô hình chỉ nằm trên máy chủ; mọi bí mật (`local.properties`, `key.properties`, `.env`…) nằm ngoài Git.
- Không tài khoản, dữ liệu cá nhân nằm trên máy; màn hình khoá không hiện tên việc riêng tư; Firebase chỉ có ở bản phát hành, tắt Advertising ID.
- Mọi quyền nhạy cảm có màn giải thích trước khi xin; chính sách quyền riêng tư công khai, khớp mục An toàn dữ liệu trên Google Play.

## 6. Kiểm thử và phát hành

Dự án có khoảng 1.370 test tự động (653 `shared`, 649 `androidApp`, 66 `server`) và 854 ảnh mẫu giao diện; GitHub Actions chạy `scripts/verify.sh` trên mọi push và pull request.

- Test dùng cơ sở dữ liệu file thật; mỗi bước migration 1→24 có test riêng; toàn bộ test chạy lại ở 3 múi giờ.
- Roborazzi so ảnh từng màn hình, kể cả cỡ chữ 200%; có test ngữ nghĩa cho TalkBack.
- Build thất bại khi số test dưới sàn (586 `shared`, 616 `androidApp`), thiếu test bắt buộc, hoặc APK chứa tài nguyên thừa.
- Quy trình: thiết kế → kế hoạch → nhánh → pull request → CI xanh và review → merge. Cuối kỳ có thêm bot issue agent đề xuất sửa lỗi qua pull request, chủ dự án duyệt.
- Phát hành: AAB ký bằng khoá nằm ngoài Git; từ 0.1.2 bật R8, DEX bản arm64 giảm từ 43,8 MB xuống 6,7 MB. Bản 0.1.1 đã lên Google Play, bản 0.1.2 (versionCode 3) đã build xong.
- Máy chủ chat chạy trên AWS EC2, Caddy cấp HTTPS tự động, cấu hình qua file `.env` trên máy chủ.

## 7. Quá trình thực tập theo tuần

Công việc chia thành 5 tuần: tuần 1 dựng toàn bộ nền tảng, tuần 2–4 thiết kế lại giao diện và mở rộng tính năng, tuần 5 hoàn thiện chat thông minh và phát hành. Số liệu lấy từ lịch sử Git của nhánh `main`.

| Tuần | Thời gian | Công việc chính | Commit | PR merge |
| --- | --- | --- | --- | --- |
| 1 | 03/11 – 09/11 | Viết đặc tả sản phẩm (PRD), backlog, kế hoạch; dựng nền tảng Kotlin Multiplatform; vòng lõi việc nhỏ → xu → cửa hàng; bộ hình ảnh v3; báo thức chính xác; Asa nổi; tích hợp Live2D Cubism; chat qua máy chủ Ktor và TTS; onboarding; lịch tuần (Sprint 0–9) | 85 | 20 |
| 2 | 10/11 – 16/11 | Thiết kế lại UI/UX V2 (WP1–WP8): điều hướng 4 tab, Góc Asa, chat ưu tiên offline, Lịch và báo thức, cài đặt nhóm; giọng đọc tiếng Việt offline (ONNX); APK theo kiến trúc CPU; sửa lỗi sau review (FIX1–2) | 103 | 17 |
| 3 | 17/11 – 23/11 | Sao lưu tự động; lưới lịch tuần; hẹn giờ tập trung 25 phút; widget; thử thách tắt chuông; nhắc lịch; giao diện Cozy Clay cho toàn app; FIX3–9 | 101 | 30 |
| 4 | 24/11 – 30/11 | Màn hình khoá (đếm ngược, thẻ buổi sáng, lịch hiện tại); 9 trang phục Live2D; hình nền khoá Live2D; Asa chào buổi sáng; màn chào dạng chat; gợi ý (!); báo thức theo lịch; FIX2-1…FIX2-11 | 87 | 37 |
| 5 | 01/12 – 07/12 | Chat đề xuất báo thức và lịch; tính cách Asa; phòng thử đồ; ký ức của Asa; trang Cài đặt trung tâm; hiệu ứng chuyển động; Firebase; chat qua HTTPS; phát hành 0.1.1 lên Google Play; dọn kiến trúc phân tầng; bật R8 cho 0.1.2; quy trình issue agent; trang giới thiệu (landing page) trên GitHub Pages | 86 | 43 |

Cột Commit không tính commit merge. Người hướng dẫn góp ý trực tiếp vào sản phẩm, ví dụ tính năng màn hình khoá ở tuần 4 xuất phát từ gợi ý của người hướng dẫn.

## 8. Kết quả và bài học

Kết quả chính: ứng dụng Android đã phát hành bản 0.1.1 trên Google Play (bản 0.1.2 sẵn sàng), máy chủ chat chạy thật trên AWS, khoảng 50.500 dòng mã và 48.700 dòng test Kotlin, cùng bộ tài liệu đặc tả, thiết kế và API.

### 8.1. Kiến thức và kỹ năng chuyên môn

| Lĩnh vực | Nội dung đã học và áp dụng |
| --- | --- |
| Kiến trúc | Kotlin Multiplatform, Clean Architecture + MVVM, tách cổng nền tảng bằng interface, DI thủ công |
| Giao diện | Jetpack/Compose Multiplatform, Material 3, hệ thống thiết kế riêng (Cozy Clay), hiệu ứng chuyển động, khả năng truy cập (TalkBack, chữ lớn) |
| Dữ liệu | Room, migration không mất dữ liệu qua 24 phiên bản, sổ cái giao dịch và khoá chống trùng (idempotency) |
| Android hệ thống | AlarmManager và quyền báo thức chính xác, Direct Boot, foreground service, full-screen intent, WorkManager, overlay, widget, live wallpaper |
| Đồ hoạ và AI trên máy | Live2D trên OpenGL ES (vòng đời EGL, TextureView), ONNX Runtime cho giọng đọc tiếng Việt |
| Backend | Ktor Server, thiết kế API REST và OpenAPI, prompt cho mô hình ngôn ngữ, triển khai EC2 + Caddy, bảo vệ endpoint |
| Chất lượng | Unit test, Robolectric, kiểm thử ảnh mẫu Roborazzi, test đa múi giờ, GitHub Actions |
| Phát hành | Ký ứng dụng, Android App Bundle, R8, Firebase Crashlytics, chính sách Google Play và mục An toàn dữ liệu |

### 8.2. Bài học kinh nghiệm

- **Tiền ảo cần sổ cái từ đầu:** cộng từ các giao dịch có khoá duy nhất thay vì lưu số dư, nên không thể nhận thưởng trùng.
- **Báo thức trên Android khó hơn dự kiến:** khởi động lại máy, đổi múi giờ, thu hồi quyền và từng hãng máy đều phải xử lý riêng.
- **CI không bắt được mọi lỗi:** test chạy trên bản debug nên bản R8 vẫn phải chạy thử thủ công; test chập chờn phải tìm nguyên nhân.
- **Mô hình ngôn ngữ cần dự phòng:** mô hình suy luận có lúc trả nội dung rỗng, nên app luôn có câu trả lời kịch bản.
- **Dùng AI có kiểm soát:** giao việc cho Claude Code, Codex bằng đặc tả rõ, review và kiểm thử trước khi merge.

## 9. Hạn chế, hướng phát triển và kết luận

**Hạn chế**

- Hoàn thành nhiệm vụ là tự khai báo; hiệu quả tạo động lực chưa được đo bằng nghiên cứu người dùng.
- Chỉ có bản Android; iOS mới là khung giữ chỗ.
- Chat phụ thuộc nhà cung cấp mô hình và một máy chủ EC2; chưa có xác thực theo tài khoản.
- APK còn lớn do ONNX Runtime và mô hình Live2D; còn lỗi nút Lưu bị ép dọc ở màn hình 360dp với cỡ chữ 200%.

**Hướng phát triển**

- Nghiên cứu người dùng và kiểm tra trên nhiều điện thoại thật.
- Xây dựng bản iOS từ module `shared`; thêm tài khoản tuỳ chọn và đồng bộ đám mây.
- Tải gói giọng đọc và trang phục theo nhu cầu để giảm dung lượng; thêm nội dung mới.

**Kết luận**

AsaLife đã đạt mục tiêu MVP và vượt phạm vi ban đầu: từ báo thức, việc nhỏ, ví xu và cửa hàng, đến nhân vật Live2D, chat có ký ức và hành động, giọng đọc tiếng Việt offline, widget và hình nền khoá. Ứng dụng đã lên Google Play ở phiên bản 0.1.1; bản 0.1.2 bật R8 đã sẵn sàng tải lên. Về kỹ thuật, dự án giữ kiến trúc phân tầng rõ ràng, dữ liệu xu chống sai lệch bằng sổ cái, và hơn 1.300 test tự động chạy trên CI cho mọi thay đổi. Việc còn lại là kiểm chứng trên người dùng thật.

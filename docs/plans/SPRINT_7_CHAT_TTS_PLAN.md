# Sprint 7 — Chat qua VPS + TTS local trên Android

Ngày chốt: 2026-11-05. Tài liệu tiêu chí chấp nhận cho Sprint 7. Base `main` = `d9dc303` (Merge PR #10, Asa Live2D). Ticket P0 là S7-01..S7-09. Quyết định Q1–Q10 dưới đây là chốt; không hỏi lại.

## 1. Phạm vi

**In:** sheet chat trên Home thay stub “Sắp ra mắt”; lịch sử local; gateway REST tới `:server`; fallback kịch bản; TTS `vi-VN` trên máy; sheet quyền riêng tư một lần; OpenAPI; module Ktor; migration Room 8→9.

**Out:** SSE, auth app↔VPS, certificate pinning, microphone, TTS trên server, iOS, tự dựng hạ tầng AWS, tự merge vào `main`.

## 2. Quyết định đã chốt

| ID | Chốt |
|---|---|
| Q1 | Provider tương thích OpenAI (`POST {base}/chat/completions`). |
| Q1b | `PROVIDER_BASE_URL=https://api.inference.wandb.ai/v1`. `PROVIDER_MODEL=deepseek-ai/DeepSeek-V4.1-Flash`. Ngân sách token không giới hạn. Vẫn có chặn theo ngày (IP + `installId`). Không commit key. `PROVIDER_API_KEY`, hoặc `ASALIFE_LLM_API_KEY` khi key chính trống. `DATABASE_PATH` cho SQLite. |
| Q2 | P0 không auth. Public: `GET /v1/health`, `POST /v1/chat`, `DELETE /v1/chat/history`. Rate-limit theo IP TCP và `installId`. |
| Q3 | Chỉ REST, không stream. |
| Q4 | Server lưu lượt theo `installId`. `DELETE` xóa. Không có GET lịch sử (`405`). |
| Q5 | TTS chỉ trên Android, `Locale("vi","VN")`. Thiếu voice thì báo, không crash. Không mic. Không TTS server. iOS vẫn unsupported. |
| Q6 | Debug chỉ cleartext tới `10.0.2.2` và `16.178.123.60`. Release chặn cleartext và để URL chat rỗng (ở lại kịch bản). |
| Q7 | Không ghim chứng chỉ ở P0. |
| Q8 | Backend nằm trong repo này, trỏ tới VPS của dự án. Không dùng BaaS. |
| Q8b | Module Gradle `:server`, Kotlin Ktor. SQLite qua Exposed/JDBC. |
| Q9 | Máy đích `ubuntu@16.178.123.60` (EC2 `ap-southeast-2`), cổng 8080. README ghi systemd hoặc nohup. Agent không SSH. Debug `CHAT_BACKEND_URL` mặc định `http://16.178.123.60:8080`. Emulator: `asalife.chat.backendUrl=http://10.0.2.2:8080` trong `local.properties`. |
| Q10 | Sheet quyền riêng tư một lần, trước lần gửi đầu. Các lần sau không hỏi lại. |

Persona: Asa không được nhận đã hoàn thành nhiệm vụ, đánh thức người dùng, hay cộng xu. Lời model kiểu đó bị viết lại trước khi lưu.

`max_tokens` trên completion là 256. Body `POST /v1/chat` và `DELETE /v1/chat/history` quá 16 KiB trả `413` và không được parse. Mã lỗi `payload_too_large` nằm trong `docs/api/chat-v1.yaml`.

## 3. Ticket P0

| ID | Việc |
|---|---|
| S7-01 | `docs/api/chat-v1.yaml` |
| S7-02 | `:server` health, chat, delete history, rate-limit, SQLite |
| S7-03 | Client OpenAI-compatible, không stream, `max_tokens` 256 |
| S7-04 | Room schema 9, `Migration8To9`, lịch sử local, `installId` |
| S7-05 | `ChatSheet` thay `ChatComingSoonSheet`, sheet quyền riêng tư |
| S7-06 | `BackendChatGateway` + fallback `ScriptedCompanionChatGateway` |
| S7-07 | `AndroidSpeechEngine` (`vi-VN`), tự đọc và nút phát/dừng |
| S7-08 | `INTERNET`, network security debug, `CHAT_BACKEND_URL` |
| S7-09 | Test migration, gateway, DTO, handler server, `scripts/verify.sh` |

## 4. Chấp nhận

- `./gradlew :server:test` và `scripts/verify.sh` xanh trên host (UTC, Asia/Saigon, America/Los_Angeles).
- App không gửi trước khi người dùng chấp nhận quyền riêng tư.
- Server hoặc provider lỗi thì Asa trả lời bằng kịch bản (`OfflineFallback`).
- Xóa lịch sử xóa bản trên máy và bản server của `installId` đó.
- TTS thiếu voice `vi-VN` không crash.
- Release không cleartext và không nhét URL backend.
- Không có API key trong git.

Gate 7 trên máy thật (trả lời model, offline, privacy một lần, xóa, TTS, cleartext debug) vẫn mở nếu môi trường không có thiết bị.

## Deploy blockers

Không đặt LLM key thật khi cổng 8080 mở tới `0.0.0.0/0`.

Cần auth và/hoặc TLS trước, hoặc SSH tunnel cộng security group chỉ cho IP người thử. Một trong các cách đó phải có trước khi coi endpoint là an toàn để gắn key.

Mục review **#1** (không auth) và **#2** (không TLS / không khóa mạng) được chấp nhận là việc cứng hóa sau khi merge. P0 chỉ ghi blocker này và mặc định `BIND_HOST=127.0.0.1`. Default đó không phải auth và không phải TLS. `BIND_HOST=0.0.0.0` chỉ khi firewall hoặc security group đã chặn internet.

Khi bind là `127.0.0.1` hoặc traffic đi qua SSH tunnel, mọi client đều là peer `127.0.0.1` nên bucket theo IP bị dùng chung. Không tin `X-Forwarded-For`. Giới hạn theo `installId` là giới hạn còn tách được từng cài đặt. Bucket IP chỉ là best-effort. Chi tiết vận hành: `server/README.md`.

## 5. Follow-up

- #1 và #2: auth và/hoặc TLS, sau merge. Xem Deploy blockers.
- #8: test UI từ chối sheet quyền riêng tư (không gửi, không đánh dấu đã chấp nhận) và test UI xóa lịch sử. `ChatViewModelTest` hiện chỉ phủ lần gửi đầu khi chấp nhận, và fallback offline. Chưa có test bấm “để sau” hay xóa hội thoại trên sheet.
- SSE, pinning, mic, TTS server, chat iOS.

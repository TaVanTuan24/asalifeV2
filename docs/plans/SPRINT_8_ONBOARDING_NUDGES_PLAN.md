# Sprint 8 — Onboarding hồ sơ + cá nhân hóa chat + nhắc ngẫu nhiên (nudges)

> **Base:** `v2/main` = `77651cd` (Merge PR #12 `cursor/home-chat-sheet-2ea7` — sheet chat gọn trên Home). Đã verify trên worktree `/workspace/asalife_s8`.
> Người lập chỉ đọc code/docs; **chưa** build, test, thiết bị, SSH. Không commit/push trong bước lập kế hoạch này.
> Room hiện tại **version 9** (`Migration8To9`) ⇒ Sprint 8 dùng **v10**.

## 1. Điểm xuất phát

- Chat/TTS (Sprint 7) đã vào `main`: `ChatSheet`, `ChatViewModel.draft`, `BackendChatGateway`, `RepositoryChatContextLoader`, privacy sheet một lần (`chatPrivacyAccepted`), TTS Settings, server `AsaPersona.contextSystem`.
- `UserProfileEntity` chỉ có `id`, `displayName`, `preferredMode`, `createdAt`. Seed `displayName = "Bạn"`, `preferredMode = "UNSET"`.
- `AppSettingsEntity.onboardingComplete` đã có từ schema v2 nhưng **không** có màn onboarding, không có routing Startup → Onboarding.
- `ProfileRepository` chỉ `initialize()` + `observeHome()` — **không** có API cập nhật hồ sơ.
- `CompanionContext` / `CompanionContextDto` chỉ: `displayName`, `coinBalance`, `equippedAssetKey`, `todaySummary`. Server persona chỉ dùng các trường này.
- Thông báo: kênh báo thức + overlay FGS đã có; `POST_NOTIFICATIONS` đã khai báo. **Chưa** có kênh/nội dung nudge, chưa có WorkManager.
- PR #12 minors / Live2D expression / auth+TLS = ngoài phạm vi (follow-up S7).

## 2. Mục tiêu

Người dùng lần đầu mở app thấy onboarding hồ sơ **có thể bỏ qua**; chỉnh lại trong Settings; mọi tin chat gửi kèm hồ sơ để LLM cá nhân hóa; thỉnh thoảng nhận notification nhắc uống nước / chia sẻ buổi trưa / chia sẻ cuối ngày với **thời điểm hoàn toàn ngẫu nhiên**, bấm vào thì mở chat (có sẵn draft nếu là kiểu “chia sẻ”).

## 3. Phạm vi

**In (P0):**
- Onboarding skippable (“Điền sau”) + form: giới tính, tên, tuổi, nghề, lịch làm việc free-text (tùy chọn).
- Nhắc hồ sơ chưa đủ: Home banner + Settings “Hoàn thiện hồ sơ” only (không noti form).
- Sửa hồ sơ trong Settings.
- Mở rộng ngữ cảnh chat (client + OpenAPI + server persona) bằng hồ sơ + giờ hiện tại (+ lịch làm nếu có).
- Cập nhật privacy copy (không re-consent): hồ sơ PII đi lên server/provider mỗi lần chat, kèm context S7.
- Nudges local (3 loại nội dung) lịch **ngẫu nhiên**, không cửa sổ giờ cố định; WorkManager/inexact; không dùng `SCHEDULE_EXACT_ALARM` cho nudge.
- Deep link notification → mở app / mở `ChatSheet` + prefill draft.
- Nudge mặc định tắt; bật ở Settings + consent `POST_NOTIFICATIONS` + fallback khi từ chối.

**Out:**
- Auth / TLS / domain (S7 deploy follow-up).
- Live2D expression / tóc / outfit trên model.
- PR #12 polish còn lại.
- Mic / voice call / server TTS / SSE.
- Exact-alarm cho nudge; Accessibility Service; gửi lịch sử Room lên server; GET history.
- Đồng bộ hồ sơ lên server riêng (chỉ đi kèm mỗi `POST /v1/chat`).
- Quest “kiểu nhiệm vụ chính” / `preferredMode` redesign (giữ cột cũ; xem mismatch).

## 4. Quyết định đã chốt (2026-11-06; Q1–Q8 đã khóa)

> Người dùng chốt Q1–Q8 qua coordinator. Không còn câu hỏi mở chặn kickoff.

| # | Quyết định |
|---|---|
| D1 | Onboarding lần đầu **skip được** bằng “Điền sau”. Không chặn vào app. |
| D1b (Q1) | Sau “Điền sau”: `onboardingComplete=true`, `profileIncomplete=true`. Nhắc hoàn thiện **chỉ** bằng **banner/card trên Home** + mục Settings **“Hoàn thiện hồ sơ”**. **Không** gửi notification chỉ để nhắc điền form. |
| D2 | Trường: **giới tính** (Nam / Nữ / Khác / Không muốn nói), **tên**, **tuổi** (số nhập tay), **nghề nghiệp**, **lịch làm việc** (tùy chọn). |
| D2b (Q2) | Giới tính code: `MALE` / `FEMALE` / `OTHER` / `PREFER_NOT`. Tuổi hợp lệ **13–120** (số nguyên); trống = chưa điền. Validate ở onboarding **và** Settings. Tên max 40 ký tự trim. Nghề max 80; lịch làm max 120. |
| D2c | `preferredMode` **giữ** schema (không xóa); onboarding/Settings P0 **không** hỏi/expose “kiểu nhiệm vụ”. |
| D2d (Q8) | Lịch làm việc = **một ô free-text** (không form giờ bắt đầu/kết thúc). |
| D3 | Hồ sơ sửa được trong **Settings** (cùng rule validate D2b). |
| D4 | Mỗi request chat gửi hồ sơ đã có lên VPS; AI dùng **giờ hiện tại** (+ lịch làm nếu có). |
| D4b (Q3) | **Giữ** payload S7 (`displayName`, `coinBalance`, `equippedAssetKey`, `todaySummary`) **và thêm** `gender`, `ageYears`, `occupation`, `workSchedule`, `localTimeIso` (ISO-8601 offset từ `TimeEnvironment`). Field null/omit khi chưa điền. Không đưa `installId` vào prompt provider. |
| D4c (Q4) | **Không** bắt privacy re-consent. Chỉ **cập nhật copy** privacy (sheet lần đầu + Settings): nêu rõ tên/tuổi/giới tính/nghề/lịch làm (nếu điền) được gửi kèm mỗi tin tới máy chủ AsaLife và nhà cung cấp AI. User cũ `chatPrivacyAccepted=true` vẫn gửi được. |
| D5 | Nudge P0 — 3 loại nội dung: `WATER`, `LUNCH_SHARE`, `EOD_SHARE`. |
| D5b (Q5) | Nudge mặc định **OFF**. Bật trong Settings; khi bật thì xin `POST_NOTIFICATIONS`. Từ chối quyền ⇒ giữ/tắt nudge, app dùng bình thường. Không opt-in trong onboarding. |
| D6 | Thời điểm bắn **hoàn toàn ngẫu nhiên**. “Trưa / cuối ngày” chỉ là loại nội dung, không ràng buộc giờ. |
| D6b (Q6) | `delay ∈ Uniform(18h, 72h)`; trọng số loại bằng nhau; cooldown `WATER` ≥ 48h, `LUNCH_SHARE`/`EOD_SHARE` ≥ 24h kể từ lần cùng loại; trần ≤ **3** notification / 7 ngày lăn. RNG: `SecureRandom` (prod) / inject (test). |
| D6c | Lịch bằng **WorkManager** `OneTimeWorkRequest` + `ExistingWorkPolicy.REPLACE` (unique `asa_nudge_next`). Không `AlarmManager.setExact*`. Không xin `SCHEDULE_EXACT_ALARM` cho nudge. |
| D7 (Q7) | Chạm noti kiểu chia sẻ → mở chat + draft cố định: **LUNCH** `Trưa nay mình ăn …, kể với Asa nhé.` · **EOD** `Hôm nay của mình …`. **WATER** không prefill chat (chỉ mở app). Chạm noti nói chung → mở app. |
| D8 | Nudge không phải báo thức: không reuse `AlarmRingService` / exact alarm. |

## 5. Mismatch PRD / backlog / S7 ↔ quyết định

| # | Nguồn | Mismatch | Cách xử lý trong Sprint 8 |
|---|---|---|---|
| M1 | PRD §5 onboarding: “chọn tên + kiểu nhiệm vụ chính + optional permissions” | User muốn gender/age/occupation/schedule; skippable; permissions không nhồi vào onboarding P0 (nudge permission ở Settings). | Làm theo D1–D3; `preferredMode` giữ DB, không hỏi UI. |
| M2 | PRD F6: “Chỉ gửi ngữ cảnh tối thiểu… không gửi toàn bộ dữ liệu cá nhân nếu không cần” | User **chốt** gửi full profile mỗi chat (D4) **kèm** context S7 (Q3). | Ghi rõ + privacy copy (D4c). Không mở rộng sang dữ liệu khác (sức khỏe, vị trí, mic…). |
| M3 | Blueprint / backlog S6-02 “Onboarding” | Onboarding thực tế làm ở Sprint 8 sau Chat. | Đánh dấu backlog S6-02 được cover bởi S8; không đụng packaging/demo cũ. |
| M4 | S7 privacy sheet chỉ nói chat → server + AI | Chưa nói hồ sơ PII. | Cập nhật string + OpenAPI description. |
| M5 | `CompanionContext` / OpenAPI / `AsaPersona` | Thiếu field hồ sơ + local time. | Breaking additive trên DTO (field mới optional) — client cũ vẫn parse được nếu server ignore unknown; app mới luôn gửi. Bump mô tả `docs/api/chat-v1.yaml`. |
| M6 | PRD demo flow “cài → onboarding → …” | Onboarding skippable ⇒ demo vẫn vào Home ngay. | Checklist thiết bị ghi cả nhánh Điền / Điền sau. |

## 6. Kiến trúc

### 6.1 Hồ sơ + onboarding

```text
Startup (AppNavGraph)
  └─ nếu !onboardingComplete → OnboardingScreen
       ├─ Lưu hồ sơ (có thể thiếu field) → onboardingComplete=true, profileIncomplete=theo thiếu sót
       └─ “Điền sau” → onboardingComplete=true, profileIncomplete=true, không bắt buộc field
  └─ else → tabs như hiện tại
Settings → ProfileEditor (cùng form) → ProfileRepository.updateProfile
```

- **Migration 9→10:** thêm cột nullable trên `user_profiles`: `gender TEXT`, `ageYears INTEGER`, `occupation TEXT`, `workSchedule TEXT`. Thêm trên `app_settings`: `profileIncomplete INTEGER NOT NULL DEFAULT 0`, `nudgesEnabled INTEGER NOT NULL DEFAULT 0`, `nudgeLastFireAt INTEGER NOT NULL DEFAULT 0`, `nudgeWeekWindowStart INTEGER NOT NULL DEFAULT 0`, `nudgeWeekCount INTEGER NOT NULL DEFAULT 0` (hoặc bảng `nudge_state` 1 hàng/user nếu muốn sạch hơn — **đề xuất bảng `nudge_state`** để không phình settings).
- Domain: mở rộng `UserProfile`; `ProfileRepository.updateProfile(...)`; `ProfileValidator` (tuổi 13–120, độ dài field) dùng chung onboarding + Settings.
- `workSchedule` là một `String?` free-text (Q8); không có cột giờ bắt đầu/kết thúc.

### 6.2 Cá nhân hóa chat

```text
RepositoryChatContextLoader
  → CompanionContext(
      displayName, coinBalance, equippedAssetKey, todaySummary,   // giữ S7
      gender, ageYears, occupation, workSchedule, localTimeIso      // thêm S8
    )
ChatWire.toDto() → CompanionContextDto (field mới optional)
BackendChatGateway POST /v1/chat (không đổi path)
server AsaPersona.contextSystem — nối S7 context + PII có mặt + giờ local
```

- Scripted offline **không** cần PII; có thể xưng tên nếu `displayName != "Bạn"`.
- Không log PII ở app/server (redact age/occupation/schedule trong log như S7 redact message body nếu có).

### 6.3 Nudges

```text
Settings: bật nudges
  → xin POST_NOTIFICATIONS (reuse pattern AndroidAlarmPermissions / overlay)
  → NudgeScheduler.enqueueNext(now, rng, state)  // pure Kotlin decision
  → AndroidNudgeScheduler: WorkManager OneTimeWorkRequest(delay)
NudgeWorker
  → NudgeDecider.pick(contentType) // đã chọn lúc enqueue hoặc chọn lúc fire
  → NudgeNotifier.post(channel=asa_nudges, actions)
  → persist lastFire + weekCount
  → enqueueNext
Tap:
  WATER → MainActivity CLEAR_TOP (mở app; **không** set draft)
  LUNCH_SHARE → EXTRA_OPEN_CHAT + draft `Trưa nay mình ăn …, kể với Asa nhé.`
  EOD_SHARE → EXTRA_OPEN_CHAT + draft `Hôm nay của mình …`
HomeScreen/AppNavGraph đọc intent một lần → chatOpen=true; ChatViewModel.setDraft(draft)
```

- Kênh `asa_nudges`, importance DEFAULT, không sound alarm, không full-screen intent, không FGS.
- Tắt nudges / revoke permission → cancel unique work `asa_nudge_next`.

### 6.4 Deep link chat draft

- `ChatViewModel` đã có `setDraft` / `draft` — tái sử dụng.
- Tránh mở nhiều sheet: nếu chat đang mở, chỉ thay draft + snackbar ngắn.

## 7. File map dự kiến

| Khu vực | Path (gợi ý) |
|---|---|
| Entity / migration | `UserProfileEntity.kt`, `AppSettingsEntity.kt` hoặc `NudgeStateEntity.kt`, `Migration9To10.kt`, `AsaLifeDatabase` v10 |
| Domain | `UserProfile.kt`, `ProfileValidator.kt`, `NudgeDecider.kt`, `NudgeSchedule.kt` (pure) |
| Repo | `ProfileRepository` + `RoomProfileRepository`, `SettingsRepository` (flag incomplete / nudges) |
| Chat context | `PlatformModels.CompanionContext`, `RepositoryChatContextLoader`, `ChatWire.kt`, `docs/api/chat-v1.yaml` |
| Server | `WireModels.kt`, `AsaPersona.kt`, test persona |
| UI onboarding | `feature/onboarding/OnboardingScreen.kt`, `OnboardingViewModel.kt` |
| UI settings | `SettingsScreen.kt` — section Hồ sơ + Nudges |
| UI home | `HomeScreen.kt` / `AppNavGraph.kt` — banner incomplete + consume chat intent |
| Android nudge | `androidApp/.../nudge/NudgeWorker.kt`, `AndroidNudgeScheduler.kt`, `NudgeNotifier.kt`, `NudgeIntents.kt` |
| Manifest / Gradle | `POST_NOTIFICATIONS` (đã có); thêm `work-runtime-ktx`; không thêm exact-alarm mới cho nudge |
| Strings | Compose resources VI cho form, privacy bổ sung, notification copy |
| Tests | `Migration9To10Test`, `ProfileValidatorTest`, `NudgeDeciderTest`, `ChatDtoMappingTest`, `AsaPersona` server test, Robolectric notifier (post khi granted / no-op khi denied) |

## 8. Ticket (thứ tự ≈ phụ thuộc)

| ID | P | Việc | Phụ thuộc | AC rút gọn |
|---|---|---|---|---|
| **S8-01** | P0 | Schema v10 + `Migration9To10` + entity hồ sơ (+ `nudge_state` nếu chọn) | — | Migrate từ DB v9 giữ profile cũ; cột mới null/0; test không mất `displayName`/chat/settings |
| **S8-02** | P0 | `ProfileValidator` + `ProfileRepository.updateProfile` + map domain | S8-01 | Tuổi &lt;13 hoặc &gt;120 / tên quá dài bị từ chối (onboarding + Settings); `workSchedule` free-text; update idempotent; `initialize()` vẫn tạo “Bạn” |
| **S8-03** | P0 | `OnboardingScreen` + routing Startup; “Điền sau” / Lưu; không chặn Home | S8-02 | Lần cài mới thấy onboarding; Điền sau → Home ngay, `onboardingComplete=true`; Back không kẹt loop; large-font OK cơ bản |
| **S8-04** | P0 | Settings: sửa hồ sơ + “Hoàn thiện hồ sơ”; Home banner khi `profileIncomplete` | S8-03 | Banner + Settings only (không noti form — D1b); lưu hợp lệ ⇒ `profileIncomplete=false`, banner hết; test khẳng định không enqueue notification “nhắc điền hồ sơ” |
| **S8-05** | P0 | Mở rộng `CompanionContext` + DTO + loader: **giữ** coins/quest/outfit + thêm hồ sơ + `localTimeIso` | S8-02 | Mapping test: S7 fields vẫn có; field trống omit; time theo clock test |
| **S8-06** | P0 | Server `AsaPersona` + OpenAPI + test: persona nhận S7 context + hồ sơ + giờ; moderation cũ giữ | S8-05 | Prompt có coins/quest/outfit khi có; thêm name/age/gender/… khi có; thiếu thì bỏ qua; không chứa `installId` |
| **S8-07** | P0 | Privacy copy cập nhật (sheet + Settings); **không** re-consent (D4c) | S8-05 | String mới nêu PII hồ sơ; không reset `chatPrivacyAccepted`; user cũ vẫn gửi; user mới accept một lần như S7; không thêm dialog bắt buộc |
| **S8-08** | P0 | `NudgeDecider` / `NudgeSchedule` pure + test (D6b) | — | Delay ∈ [18h,72h]; WATER cooldown 48h; LUNCH/EOD 24h; ≤3/7 ngày; không phụ thuộc giờ trong ngày |
| **S8-09** | P0 | WorkManager + `NudgeNotifier` + Settings toggle (mặc định OFF) + `POST_NOTIFICATIONS` consent/fallback | S8-08 | Seed `nudgesEnabled=false`; bật → xin quyền → enqueue; tắt/deny → cancel, không crash; **không** exact alarm API |
| **S8-10** | P0 | Deep link noti → `MainActivity` → `ChatSheet` + draft (D7) | S8-09 | LUNCH/EOD prefill đúng hai chuỗi chốt; WATER không `setDraft`; PendingIntent sống sau process death |
| **S8-11** | P1 | Home banner + empty states polish; Roborazzi onboarding/settings profile nếu rẻ | S8-04 | Không block Gate nếu thiếu device golden |

## 9. Rủi ro và giảm thiểu

| Rủi ro | Giảm thiểu |
|---|---|
| Gửi PII mỗi chat trái tinh thần PRD F6 | Privacy copy rõ (S8-07); chỉ field user tự điền; không gửi dữ liệu khác; HTTP cleartext S7 vẫn là rủi ro MITM — nhắc lại, không mở rộng cleartext |
| WorkManager trì hoãn dài trên OEM | Chấp nhận với inexact; copy Settings “nhắc mang tính gần đúng”; không hứa đúng phút |
| Spam notification | Trần tuần + gap min (D6b); mặc định tắt (D5b) |
| `installId` + PII trên endpoint không auth (S7) | Không thêm endpoint mới; rate limit cũ; Follow-up auth/TLS vẫn bắt buộc trước public |
| Onboarding chặn navigation | “Điền sau” luôn thoát; test back stack |
| Double sheet / draft đè tin đang soạn | Nếu `sending` hoặc draft user khác trống thì mới prefill; nếu đang gõ → chỉ mở sheet, không đè (đề xuất) |
| Nhầm nudge với alarm | Package/channel/copy tách; checklist không xin exact alarm mới |

## 10. Kiểm thử

**Host / CI (bắt buộc Gate):**
- `Migration9To10Test`, `ProfileValidatorTest`, `NudgeDeciderTest` (RNG inject), `ChatDtoMappingTest`, `RepositoryChatContextLoader` test (clock inject), `:server` persona tests, `scripts/verify.sh` (mọi TZ hiện có).
- Manifest/test: nudge path không tham chiếu `setExact` / `SCHEDULE_EXACT_ALARM` mới.
- Robolectric: `NudgeNotifier` không post khi thiếu permission (pattern `AlarmNotificationTest`).

**Device (Gate ghi “chờ” nếu thiếu):**
- Cài mới → onboarding → Điền sau → Home; lần sau banner/Settings.
- Điền hồ sơ → chat online → trả lời có xưng tên/tuổi hợp lý (smoke, không assert model).
- Bật nudge + grant notification → đợi hoặc force worker → thấy noti; tap share → chat + draft.
- Deny notification → app dùng bình thường.

## 11. Gate 8

1. Host: migration + validator (tuổi ≥13) + nudge decider (18–72h, cooldown, ≤3/7ngày) + DTO/persona (S7+hồ sơ) + verify.sh xanh.
2. Onboarding skippable; nhắc incomplete = Home banner + Settings only (test: không có noti “điền hồ sơ”).
3. Chat payload = context S7 **cộng** hồ sơ + `localTimeIso` khi có; privacy copy mới, **không** re-consent.
4. Nudge mặc định OFF; scheduler **không** exact alarm; cancel khi tắt / deny permission.
5. Deep link: LUNCH/EOD đúng draft chốt; WATER không prefill.
6. Device checklist dưới — thiếu thiết bị ⇒ “Gate 8 host đạt, device pending”.

Không tuyên bố đã build/test thiết bị nếu môi trường không có SDK/emulator.

## 12. Checklist thiết bị (ngắn)

1. Cài mới → onboarding → **Điền sau** → Home ngay; thấy banner incomplete; **không** có noti nhắc điền form.
2. Settings “Hoàn thiện hồ sơ” / sửa hồ sơ → tuổi &lt;13 bị từ chối; lịch làm là một ô text; lưu → banner hết.
3. Chat online → context có xu/quest/outfit + hồ sơ; offline → scripted.
4. Nudge mặc định tắt; bật trong Settings → grant thông báo → `adb`/debug trigger worker → thấy noti.
5. Tap LUNCH/EOD → sheet + đúng draft chốt; tap WATER → mở app, draft không đổi vì noti.
6. Deny/revoke thông báo → không crash; nudge không hiện.
7. Không xin `SCHEDULE_EXACT_ALARM` chỉ vì bật nudge.

## 13. Ghi chú bảo mật

- Không API key trong repo/APK (giữ S7).
- Không Accessibility Service.
- Overlay / exact-alarm consent hiện có **không** đổi bởi sprint này.
- PII hồ sơ: chỉ trên máy + trong body chat tới VPS/provider (cùng payload với coins/quest/outfit); không analytics; không log field nhạy cảm.
- Privacy: cập nhật copy only, **không** re-consent (D4c).
- `POST_NOTIFICATIONS`: chỉ khi user bật nudge trong Settings; từ chối = fallback, mặc định nudge OFF.
- Nudge PendingIntent dùng `FLAG_IMMUTABLE`; draft không chứa dữ liệu bí mật.
- Cleartext debug S7 vẫn là rủi ro khi gửi thêm PII — ghi trong Settings/privacy; không mở host cleartext mới.

## 14. Hướng dẫn cho cloud coding agent

- Nhánh từ `77651cd` (hoặc tip mới hơn); Room **9→10**.
- D1–D8 và Q1–Q8 **đã chốt** (mục 4): banner+Settings only; tuổi ≥13; giữ S7 context + hồ sơ + local time; không re-consent; nudge mặc định OFF; gap/cooldown D6b; draft LUNCH/EOD đúng chuỗi; `workSchedule` free-text.
- Thứ tự: S8-01 → S8-02 → S8-03 → S8-04 → S8-05 → S8-06 → S8-07 → S8-08 → S8-09 → S8-10; S8-11 nếu còn capacity.
- Không bịa notification “nhắc điền hồ sơ”; không opt-in nudge trong onboarding; không form giờ làm việc có cấu trúc.
- Không đụng auth/TLS server, Live2D mesh, alarm exact path, kinh tế xu.
- Không commit key; không SSH VPS; không tuyên bố device pass khi chưa chạy.
- Thêm dependency WorkManager chỉ ở `androidApp` (không kéo Android vào `commonMain` — decider pure ở shared).
- Cập nhật `scripts/required-tests.txt` / `verify.sh` nếu cần; OpenAPI đồng bộ DTO.
- Commit nhỏ theo ticket; không force-push.

## 15. Follow-up

- S7 auth + TLS trước khi public (càng quan trọng vì thêm PII).
- Re-consent privacy chỉ nếu pháp lý sau này yêu cầu (hiện **không** làm — D4c).
- Nút “thử nudge” debug; thống kê tần suất thực tế sau vài ngày dùng.
- Bỏ hoặc migrate `preferredMode` khi product chốt.
- PR #12 minors / Live2D expressions — backlog riêng.

## 16. Quyết định còn mở

Không còn. Q1–Q8 đã khóa trong mục 4.

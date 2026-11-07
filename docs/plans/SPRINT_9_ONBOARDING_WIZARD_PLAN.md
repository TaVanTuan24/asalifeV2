# Sprint 9 — Onboarding wizard (mỗi trang 1 câu + animation chuyển bước) — FINAL DRAFT r3

> **Trạng thái:** approved r3 (2026-11-07), then revised the same day.
> **Revision locked 2026-11-07 19:06 Asia/Bangkok:** four mandatory questions (name, gender, age, occupation). No skip and no “Điền sau”. The schedule question left onboarding. Home stays closed until those four answers are actually complete (`nameProvided`, gender, age, occupation), including upgrades from Room 10 and the earlier Room 11 build. Already stored valid answers stay. The Room 10→11 migration is unchanged. The sections below are the original r3 record.
> Đây là kế hoạch sản phẩm đã duyệt, copy vào repo lúc triển khai.
> **Base đã đọc:** `TaVanTuan24/asalifeV2` main `d9b5d04f84ee9211df1c0745462a5ddd4f4be422`, đọc remote qua cursor-github, pin SHA.
> **Đã xác minh:** `AsaLifeDatabase` `version = 10`, `exportSchema = true`; `shared/schemas/...AsaLifeDatabase/` có 1–10.json; `asaLifeMigrations()` (AndroidDatabaseFactory) kết thúc ở `Migration9To10`; iOS DB vẫn `Unsupported`. ⇒ Sprint 9 = **v10 → v11**.

## 1. Mục tiêu

Thay onboarding một form cuộn bằng **wizard mỗi trang 1 câu**, có animation chuyển bước. Wizard dùng cho hai lối vào:
- (a) lần đầu mở app;
- (b) banner Home hoặc Settings “Hoàn thiện hồ sơ”, mở tại **câu thiếu đầu tiên**.

Mọi câu đều bỏ qua được. Chỉ câu trả lời hợp lệ được lưu. Tên fallback “Bạn” được phân biệt với tên thật bằng cột mới `nameProvided`. Shared `ProfileValidator` (gồm `NAME_BLANK`) không đổi. Form “Sửa hồ sơ” giữ một trang.

## 2. Phạm vi

**In (P0):**
- Wizard 5 bước Tên → Giới tính → Tuổi → Nghề → Lịch (Q1). Thanh tiến độ mảnh + “Bước n/5”. Trượt + fade ~250 ms, tôn trọng reduced motion (Q5). Không có trang chào/kết (Q6).
- Bỏ qua từng câu, kể cả Tên. Tên trống được lưu là “Bạn” với `nameProvided=false` (Q2).
- “Điền sau” lưu các câu hợp lệ (Q3).
- Banner và “Hoàn thiện hồ sơ” mở wizard tại câu thiếu đầu tiên, gồm cả user cũ. “Sửa hồ sơ” mở form (Q4).
- **Room v11:** `user_profiles.nameProvided` + backfill + tính lại `profileIncomplete`. Lưu atomic.
- Settings form ghi `nameProvided` theo ý định thật của user, có affordance nhỏ để xác nhận tên “Bạn”.
- SavedState (xoay màn / process death), Back, IME Xiaomi, TalkBack, chữ lớn.

**Out:**
- Animation toàn app, transition NavHost/tab, Live2D.
- Đổi layout form “Sửa hồ sơ” (ngoài affordance ở §4.6).
- Nới `NAME_BLANK` hay bất kỳ rule nào của `ProfileValidator`.
- Nudge.
- `CompanionContext`/DTO/OpenAPI/server persona: vẫn gửi `displayName` như cũ, không gửi `nameProvided`.
- Privacy, auth/TLS.
- Xin quyền thông báo trong onboarding.

## 3. Fact

### 3.1 Đã khóa

| # | Fact |
|---|---|
| L1 | “Điền sau” không chặn vào app. Ở lần đầu chạy, sau đó `onboardingComplete=true`. |
| L2 | Nhắc hồ sơ thiếu chỉ bằng banner Home và Settings. Không có noti nhắc điền form. |
| L3 | Giới tính: Nam / Nữ / Khác / Không muốn nói (`MALE/FEMALE/OTHER/PREFER_NOT`). |
| L4 | Tuổi: số nguyên 13–120, nhập tay. UI chỉ cho chữ số, tối đa 3 ký tự. |
| L5 | Có hỏi nghề. Lịch là 1 ô free-text tùy chọn (≤120), **không** tính vào “đủ hồ sơ”. |
| L6 | Context chat = hồ sơ + giờ + coins/quest/outfit, không re-consent. Nudge mặc định OFF. |
| Q1 | Thứ tự Tên → Giới tính → Tuổi → Nghề → Lịch. |
| Q2 | Mọi câu bỏ qua được. Tên trống lưu “Bạn”, chỉ normalize ở ranh giới lưu. Validator/Settings không nới. |
| Q3 | Lưu câu trả lời hợp lệ. Bỏ qua tên không làm mất câu khác. |
| Q4 | Banner / “Hoàn thiện hồ sơ” mở wizard tại câu thiếu đầu tiên. “Sửa hồ sơ” là form. |
| Q5 | Trượt + fade ~250 ms, thanh tiến độ mảnh, “Bước n/5”. |
| Q6 | Không có trang chào/kết. |
| B1=B | Thêm `nameProvided`. Tên “Bạn” hoặc trống cũ coi là **chưa nhập** cho tới khi user xác nhận lại. |

### 3.2 Code hiện tại (giữ hoặc thay có chủ đích)

- `ProfileValidator` (**giữ nguyên**):
  - `NAME_BLANK` khi tên trim rỗng; tên ≤40, nghề ≤80, lịch ≤120; tuổi 13–120 hoặc rỗng.
  - `Accepted.incomplete = tên rỗng || gender/tuổi/nghề null`.
  - Từ S9, repository **không dùng** `Accepted.incomplete` để ghi cờ nữa; dùng `ProfileCompleteness` (§4.1).
- `RoomProfileRepository.saveProfile(draft, finishOnboarding)` ghi cả 5 cột bằng `updateDetails` trong `inImmediate`.
- `skipOnboarding()` hiện ép `profileIncomplete=true`. S9 đổi thành tính thật (§4.4).
- Entity:
  - `UserProfileEntity`: `displayName NOT NULL` (seed `SeedData.DISPLAY_NAME="Bạn"`), `gender/ageYears/occupation/workSchedule` nullable.
  - `AppSettingsEntity`: `onboardingComplete` (seed false), `profileIncomplete` (default 0).
- **Không có metadata tên thật/fallback.** `onboardingComplete` là cờ toàn cục. `profileIncomplete` là cờ tổng. Không cờ nào đủ để tìm câu thiếu đầu tiên, nên cần `nameProvided`.
- Settings có **1 nút** đổi label (Hoàn thiện / Sửa) theo `profileIncomplete`, cùng mở `ProfileEditor`.
- `ProfileFormViewModel.draft` là `var` thường, mất khi process death. Ô Tên đang điền sẵn seed “Bạn”.

## 4. Thiết kế kỹ thuật (engineer làm theo; chi tiết tên class tự quyết)

### 4.1 Schema v11 + completeness

**`Migration10To11`:**

```sql
ALTER TABLE user_profiles ADD COLUMN nameProvided INTEGER NOT NULL DEFAULT 0;
UPDATE user_profiles SET nameProvided = CASE
  WHEN trim(displayName, ' ' || char(9) || char(10) || char(13)) IN ('', 'Bạn') THEN 0 ELSE 1 END;
UPDATE app_settings SET profileIncomplete = CASE WHEN EXISTS (
  SELECT 1 FROM user_profiles p WHERE p.id = app_settings.userId AND (
    p.nameProvided = 0 OR p.gender IS NULL OR p.ageYears IS NULL
    OR p.occupation IS NULL OR trim(p.occupation) = ''))
  THEN 1 ELSE 0 END;
```

- So sánh “Bạn” byte-exact (UTF-8 như seed), phân biệt hoa/thường. “bạn” viết thường được coi là tên thật (true).
- **Không** sửa `displayName` (không tự xóa hay ghi đè tên đã lưu). **Không** đụng `onboardingComplete`, privacy, nudge, chat, ví, kho.
- Đăng ký `Migration10To11` trong `asaLifeMigrations()`. iOS DB vẫn `Unsupported`, không cần làm gì.
- Export `shared/schemas/.../11.json`. `@Database(version = 11)`.

**Code:**
- `UserProfileEntity.nameProvided: Boolean` với `@ColumnInfo(defaultValue = "0")`. Seed mới = `false`.
- `UserProfile.nameProvided`, `toDomain()`, `HomeSnapshotRow` và query `observeHome` thêm `p.nameProvided`.
- `ProfileDao.updateDetails(...)` thêm tham số `nameProvided`.

**`ProfileCompleteness`** (commonMain, thuần) là nguồn duy nhất cho banner và câu thiếu đầu tiên:
- `isIncomplete(p) = !p.nameProvided || p.gender == null || p.ageYears == null || p.occupation.isNullOrBlank()`. Lịch không tính.
- `firstMissing(p)` theo thứ tự `NAME(!nameProvided) → GENDER → AGE → OCCUPATION`, trả `null` nếu đủ.
- **Không** so sánh chuỗi “Bạn” ở runtime. Chỉ migration dùng chuỗi đó để backfill.

### 4.2 Ý định tên (NameIntent) + patch lưu

Mọi lối lưu đi qua **một** hàm repository atomic: `saveProfilePatch(patch, finishOnboarding)`. `saveProfile(draft, …)` cũ giữ chữ ký và delegate sang hàm này (§4.6), để các test cũ không phải sửa assertion.

```text
ProfilePatch(
  name: NameEdit  = Confirm(text) | Fallback | Keep,
  gender/age/occupation/schedule: FieldEdit = Set(v) | Clear | Keep,
)
```

Trong **một** transaction `inImmediate`:
1. Đọc row hiện tại `cur`.
2. Resolve:
   - `Confirm(t)` ⇒ `name = t.trim()`, `provided = true`. Áp dụng cả khi `t` = “Bạn” do user chủ động nhập.
   - `Fallback` ⇒ `name = "Bạn"`, `provided = false`.
   - `Keep` ⇒ giữ `cur.displayName` / `cur.nameProvided`. Riêng khi `cur.displayName.isBlank()` (dữ liệu lệch) ⇒ `"Bạn"`, `provided = false`.
   - `Set` / `Clear` / `Keep` cho các trường khác (`Keep` lấy từ `cur`, nên không có race với baseline cũ trong UI).
3. Dựng `ProfileDraft` từ giá trị đã resolve, rồi gọi **`ProfileValidator.validate`** (không đổi). Nếu `Rejected` thì trả lỗi, DB không đổi.
4. `updateDetails(name, provided, gender, age, occupation, schedule)`. Nếu `finishOnboarding` thì `setOnboardingComplete(true)`. `setProfileIncomplete(ProfileCompleteness.isIncomplete(resolved))`.
5. Commit. Kết quả là tên, `nameProvided`, các trường hợp lệ và cờ incomplete thay đổi cùng nhau hoặc không thay đổi gì.

Wizard **không bao giờ** dùng `Clear` (không xóa giá trị đã lưu; muốn xóa thì dùng “Sửa hồ sơ”).

### 4.3 Quy tắc từng bước wizard

**Trạng thái mỗi bước** (lưu trong SavedState): `Untouched | Answered(value) | Skipped`.

- **Tiếp:** validate trường của bước, bằng `ProfileValidator` rồi lọc lỗi theo trường.
  - Hợp lệ và có giá trị ⇒ `Answered`.
  - Trống ⇒ `Skipped`.
  - Không hợp lệ (tuổi 12/121/“13.5”, tên >40, nghề >80, lịch >120) ⇒ lỗi inline, ở lại bước.
- **Bỏ qua câu này:** luôn đi tiếp, **không bao giờ kẹt**. Bước ⇒ `Skipped`, text đang gõ (kể cả text không hợp lệ) bị **reset** về giá trị đã lưu. Trường giữ giá trị trước đó.
- **Điền sau:** lưu ngay theo bảng dưới rồi thoát.
- **Xong** (bước 5): lưu theo bảng dưới.

**Map sang patch:**

| Trường | Answered(v) | Skipped / Untouched / đang gõ dở không hợp lệ |
|---|---|---|
| Tên | `Confirm(v)` (kể cả v = “Bạn” do user gõ) | `cur.nameProvided` ? `Keep` : `Fallback` |
| Giới tính/Tuổi/Nghề/Lịch | `Set(v)` | `Keep` (giá trị hợp lệ trước đó được giữ; trống thì vẫn trống) |

**Chống “xác nhận nhầm” tên fallback:**
- Khi `nameProvided = false`, ô Tên **trống**, placeholder “Bạn”, không điền sẵn chữ.
- Bấm Tiếp khi ô trống ⇒ `Skipped` ⇒ `Fallback`. Không bao giờ ra `Confirm`.
- Muốn giữ tên “Bạn” thật thì phải tự gõ “Bạn”.
- Khi `nameProvided = true`, ô điền sẵn tên thật. Tiếp không đổi ⇒ `Answered(same)` ⇒ `Confirm` (tương đương `Keep`).
- Xóa hết rồi Tiếp ⇒ `Skipped` ⇒ `Keep` (tên đã xác nhận được giữ).

### 4.4 Lối vào, bước bắt đầu, thoát

- **Lần đầu chạy** (`onboardingComplete = false`): bắt đầu ở bước 1, `finishOnboarding = true`. Thoát: `popUpTo(Onboarding) inclusive` → Home.
- **Banner / “Hoàn thiện hồ sơ”:** bước bắt đầu = `firstMissing(profile)`. Nếu `null` (cờ lệch) thì bước 1. `finishOnboarding = false`. Thoát: `popBackStack`.
- “Bước n/5” tính theo vị trí tuyệt đối. Quay lại được về các bước trước (giá trị đã lưu điền sẵn, trừ tên fallback).
- **Back hệ thống:**
  - Ở bước sau bước bắt đầu: lùi 1 bước, giữ trạng thái.
  - Ở bước bắt đầu, lần đầu chạy (bước 1): giữ hành vi hiện tại, đóng app, không lưu, lần sau vẫn onboarding.
  - Ở bước bắt đầu, từ banner: có `Answered` thì xử lý như Điền sau (Q3); không có thì chỉ pop, không ghi DB.
- **Lỗi lưu:**
  - Lần đầu chạy: gọi `skipOnboarding()` để không kẹt. Hàm này từ S9 **tính thật** `profileIncomplete` qua `ProfileCompleteness` thay vì ép true; với seed vẫn ra true vì `nameProvided = false`. Log không có PII.
  - Từ banner: snackbar lỗi, ở lại bước.
- “Điền sau” khi hồ sơ đã đủ (tên đã xác nhận + 3 trường) ⇒ `profileIncomplete = false`, banner tắt. Không ép true.
- Settings routing theo **cùng nút** hiện có: `profileIncomplete` ⇒ wizard; ngược lại ⇒ `ProfileEditor` (form). Label không đổi, không thêm nút.

### 4.5 SavedState

- Wizard: `entry`, `startStep`, `step`, trạng thái từng bước (`Untouched/Answered/Skipped` + text đang gõ) đều vào `SavedStateHandle`.
- Ý định tên (`Answered` hay `Skipped`) nhờ vậy sống qua xoay màn và process death.
- Draft đã restore được ưu tiên hơn hydrate DB. Mỗi entry chỉ lưu 1 lần (chống double-tap).

### 4.6 Settings form “Sửa hồ sơ” (đề xuất kỹ thuật nhỏ, không phải UX scope mới)

- Form giữ layout và validate hiện tại (ô Tên điền sẵn `displayName`; `NAME_BLANK` khi trống).
- **Ý định:**
  - Text tên (sau trim) **khác** `cur.displayName` ⇒ `Confirm(text)`.
  - Không đổi ⇒ `Keep`.
  - Đổi nghề hay trường khác **không bao giờ** làm `nameProvided = true`.
  - Các trường khác ⇒ `Set` (trống ⇒ `Clear`, như hành vi form hiện tại).
- **Affordance** (chỉ hiện khi `nameProvided = false`):
  - Supporting text dưới ô Tên: “Asa đang tạm gọi bạn là “Bạn”.”
  - Một `TextButton`/checkbox nhỏ: “Dùng tên “Bạn””. Bật nó ⇒ `Confirm("Bạn")`.
  - Gõ tên khác cũng là xác nhận. Cờ affordance được lưu trong SavedState.
- `saveProfile(draft, finishOnboarding)` cũ delegate: tên khác `cur` ⇒ `Confirm`, ngược lại `Keep`; các trường khác `Set/Clear`.
  - Hệ quả: `ProfileOnboardingStoreTest` (lưu “Lan”) cho `nameProvided = true`, `incomplete = false` như cũ.
  - Lưu tên “  ” vẫn bị `NAME_BLANK`.

### 4.7 UI / motion / IME / a11y

- `AnimatedContent` keyed theo step: `slideInHorizontally + fadeIn` / `slideOut + fadeOut`, ~250 ms, theo hướng tiến/lùi.
- Reduced motion: animator scale 0 hoặc “Remove animations” ⇒ chuyển ngay hoặc chỉ crossfade.
  - Dự kiến Compose tôn trọng animator scale, nhưng phải test. Search code không tìm thấy util sẵn; kết quả trống chưa đủ để kết luận, nên có thể thêm `rememberReducedMotion()` expect/actual nhỏ.
- IME:
  - `ImeAction.Next` (bước 5 dùng `Done`) kích hoạt nút chính. `FocusRequester` theo bước.
  - Không biến đổi text ở Tên/Nghề/Lịch (an toàn với Telex composing); tuổi giữ filter digit. Đổi bước chỉ qua nút hoặc ImeAction.
  - Nút nằm trên IME (`imePadding`/`safeDrawing`).
- A11y:
  - Heading có semantics; focus về heading khi đổi bước. Đọc “Bước n trên 5”.
  - Giới tính dùng `selectable(Role.RadioButton)` + `selectableGroup`, thay `OutlinedButton` + “✓”.
  - Touch target ≥48dp. fontScale 2.0 với tới mọi nút.
- Test tags:
  - Giữ: `onboarding_root`, `onboarding_skip` (= Điền sau), `profile_name/age/occupation/schedule`, `gender_<ENUM>`.
  - Thêm: `onboarding_next`, `onboarding_back`, `onboarding_skip_step`, `onboarding_step_<STEP>`, `onboarding_progress`, `profile_confirm_fallback_name`.
- Field composables tách khỏi `ProfileForm` để dùng chung label, lỗi và giới hạn.

## 5. Flow màn hình + copy

Mọi trang có: thanh tiến độ + “Bước n/5”, nút chính, “Bỏ qua câu này”, “Quay lại” (trừ bước 1), “Điền sau”.

| Bước | Heading | Hint | Input | Nút chính |
|---|---|---|---|---|
| 1 Tên | “Asa nên gọi bạn là gì?” | “Để trống thì Asa tạm gọi bạn là “Bạn”. Có thể sửa trong Cài đặt.” | text ≤40, placeholder “Bạn” (trống khi chưa xác nhận) | Tiếp |
| 2 Giới tính | “Bạn là…” | — | radio Nam / Nữ / Khác / Không muốn nói (không tự chuyển bước) | Tiếp |
| 3 Tuổi | “{tên} bao nhiêu tuổi?” / “Bạn bao nhiêu tuổi?” | “Từ 13 tuổi trở lên.” | bàn phím số | Tiếp |
| 4 Nghề | “{tên} đang làm gì?” / “Bạn đang làm gì?” | “Ví dụ: sinh viên, nhân viên văn phòng…” | text ≤80 | Tiếp |
| 5 Lịch | “Lịch làm việc của bạn thế nào?” | “Không bắt buộc. Ví dụ: ca sáng, T2–T6.” | text ≤120 | **Xong** |

- `{tên}` chỉ dùng khi tên đã xác nhận (`nameProvided` hoặc bước 1 đang `Answered`).
- Lỗi inline dùng lại `profile_error_*`.

## 6. Ticket

| ID | P | Việc | Phụ thuộc | AC |
|---|---|---|---|---|
| **S9-01** | P0 | Room v11: `Migration10To11` (§4.1), entity/domain/DAO/`HomeSnapshotRow` + `nameProvided`, seed false, `asaLifeMigrations`, schema 11.json | — | `Migration10To11Test` (§7) xanh. v9→v11 chạy được. `Migration9To10Test` không đổi. Tên đã lưu không bị sửa. `onboardingComplete` giữ nguyên |
| **S9-02** | P0 | `ProfileCompleteness` + `saveProfilePatch` atomic (§4.2) + `saveProfile` delegate + `skipOnboarding` tính thật | S9-01 | Unit/repo: Confirm/Fallback/Keep đúng bảng. Đổi nghề không làm `nameProvided=true`. Rejected thì DB không đổi (một transaction). Cờ incomplete = `isIncomplete(resolved)`. `ProfileValidatorTest` và `ProfileOnboardingStoreTest` không sửa assertion |
| **S9-03** | P0 | State wizard thuần: bước bắt đầu, Tiếp/Bỏ qua/Điền sau/Xong ⇒ patch (§4.3–4.4) | S9-02 | Unit: bỏ qua mọi bước không kẹt. Text không hợp lệ rồi Bỏ qua thì reset và trường `Keep`. Tên trống ⇒ `Fallback` khi chưa xác nhận, `Keep` khi đã xác nhận. Gõ “Bạn” ⇒ `Confirm`. Wizard không bao giờ `Clear` |
| **S9-04** | P0 | ViewModel wizard + SavedState (§4.5), lưu 1 lần, xử lý lỗi | S9-03 | Recreate và process death giữ entry/step/trạng thái/ý định tên. Điền sau với hồ sơ đủ ⇒ incomplete=false. Double-tap chỉ lưu 1 lần |
| **S9-05** | P0 | UI wizard §5 + field composables dùng chung | S9-04 | 1 câu/trang, tiến độ, 4 hành động, tag §4.7. Ô Tên trống khi `nameProvided=false` |
| **S9-06** | P0 | Animation + reduced motion | S9-05 | Đúng hướng, ~250 ms. Scale 0 thì không trượt. Bấm nhanh không lệch step |
| **S9-07** | P0 | Điều hướng: lần đầu chạy, banner/“Hoàn thiện hồ sơ” ⇒ `firstMissing`, hồ sơ đủ ⇒ form, Back §4.4 | S9-04, S9-05 | Fresh install ⇒ bước 1. User cũ tên “Bạn” ⇒ bước 1. Chỉ thiếu tuổi ⇒ bước 3 (“Bước 3/5”). Back trên Home sau lần đầu vẫn đóng app |
| **S9-08** | P0 | Settings form: ý định tên + affordance “Dùng tên “Bạn”” (§4.6) | S9-02 | Đổi chỉ nghề khi tên fallback ⇒ vẫn `nameProvided=false`, banner còn. Bật affordance hoặc gõ tên ⇒ true. Trống ⇒ `NAME_BLANK`. Các test Settings hiện có xanh |
| **S9-09** | P0 | IME Xiaomi/Gboard, TalkBack, chữ lớn | S9-05, S9-06 | Next/Done hoạt động. Nút không bị che. Telex “Nguyễn” đúng. TalkBack đọc heading + tiến độ, role radio. fontScale 2.0 với tới nút |
| **S9-10** | P0 | Hồi quy: cập nhật `OnboardingNavigationTest`, `required-tests.txt`, `verify.sh` | S9-01..09 | §7 xanh. Test S8 (validator, store, migration, nudge, privacy, chat context) không sửa assertion |
| **S9-11** | P1 | Roborazzi golden 5 bước (light; dark, fontScale 2.0, lỗi, affordance Settings mỗi loại 1) | S9-05, S9-08 | Không block Gate |

Thứ tự: S9-01 → 02 → 03 → 04 → 05 → (06 ∥ 07 ∥ 08) → 09 → 10, rồi S9-11.

## 7. Kiểm thử

**Migration (`Migration10To11Test`, theo pattern `MigrationTestHelper` của `Migration9To10Test`):**
- Backfill `nameProvided`:
  - Tên `'Bạn'`, `' Bạn '`, `'Bạn\n'`, `''` ⇒ 0.
  - Tên `'Lan'`, `'bạn'` ⇒ 1.
- `profileIncomplete` tính lại:
  - `'Lan'` + đủ gender/tuổi/nghề (lịch null) ⇒ 0.
  - `'Bạn'` + đủ ⇒ 1.
  - `'Lan'` thiếu tuổi ⇒ 1.
  - Nghề `'  '` ⇒ 1.
- Giữ nguyên `displayName`, `onboardingComplete` (0 và 1), `chatPrivacyAccepted`, `installId`, `nudgesEnabled`, `nudge_state`, `chat_messages`.
- Chuỗi v9→v10→v11.
- Đóng/mở lại (`SchemaDatabaseFixture`).

**Repo/unit:**
- `ProfileCompletenessTest`.
- Ma trận patch (NameEdit × `cur.nameProvided` × FieldEdit).
- Transaction: Rejected thì không ghi phần nào.
- `skipOnboarding` tính thật.
- Settings intent: đổi nghề không xác nhận tên; affordance xác nhận tên.
- `OnboardingWizardStateTest`.

**UI (Robolectric):**
- Fresh install: đi hết 5 bước; bỏ qua mọi bước (⇒ “Bạn”/false, banner); Điền sau ở bước 1/3/5.
- Tuổi 12 rồi Bỏ qua.
- Gõ “Bạn” ⇒ true.
- Fixture user cũ: banner mở đúng `firstMissing`.
- Back §4.4.
- `recreate()` giữ ý định tên.
- fontScale 2.0.
- Animator scale 0.

**Thiết bị (ghi “pending” nếu chưa chạy):**
1. Nâng cấp từ bản S8 (v10) có tên “Bạn” + đủ trường ⇒ sau update có banner, bấm vào ⇒ bước 1. Tên thật + đủ ⇒ không có banner. Dữ liệu chat/xu/kho còn nguyên.
2. Xiaomi HyperOS: bàn phím Xiaomi + Gboard, Telex, bàn phím số, Next/Done, nút không bị che, không nháy layout.
3. TalkBack (heading, “Bước n trên 5”, radio “đã chọn”).
4. Chữ/display size lớn nhất.
5. Animator 0× + “Remove animations”.
6. Xoay màn ở bước 3. `am kill` khi đang ở background ở bước 4 ⇒ đúng bước, draft, ý định tên.
7. Settings (hồ sơ đủ) ⇒ form. Đổi nghề không làm mất tên. Affordance “Dùng tên “Bạn”” (dùng fixture tên fallback).
8. Hồi quy S8: nudge OFF, chat context có hồ sơ, không có noti “điền hồ sơ”.

## 8. Rủi ro

| Rủi ro | Giảm thiểu |
|---|---|
| Migration sai làm mất dữ liệu | Chỉ `ADD COLUMN` + `UPDATE` cờ. Không sửa `displayName`. Test v9→v11, đóng/mở lại |
| User cũ bất ngờ thấy banner sau update | Đúng quyết định B1 (“Bạn” = chưa nhập). Chỉ banner, không noti. Ghi release note |
| Xác nhận nhầm tên fallback | Ô trống khi chưa xác nhận. Settings chỉ xác nhận khi có ý định rõ |
| Race baseline UI với DB | `Keep` resolve trong transaction |
| IME mất focus/composing khi đổi bước | Đổi bước chỉ qua nút/ImeAction, FocusRequester theo bước |
| `trim` của SQLite khác Kotlin | Liệt kê ký tự rõ trong SQL + test `'Bạn\n'` |

## 9. Rollout + Gate 9

**Rollout:**
- Không feature flag. Bản cài mới ⇒ wizard lần đầu.
- **Nâng cấp v10→v11:**
  - `onboardingComplete` giữ nguyên, nên không ai bị đẩy lại vào onboarding lúc mở app.
  - `profileIncomplete` được tính lại: user có tên “Bạn”/trống hoặc thiếu gender/tuổi/nghề sẽ thấy banner (không có noti), bấm vào ⇒ wizard tại câu thiếu đầu tiên.
  - User đủ hồ sơ với tên thật: không thay đổi gì.
- Context chat không đổi (vẫn gửi `displayName`, kể cả “Bạn”).
- QA:
  - `adb shell pm clear` cho lần đầu chạy.
  - Bản S8 cài sẵn rồi update để kiểm migration.
  - Fixture DB cho các ca thiếu trường.

**Gate 9:**
1. Host: S9-01..10 xanh, `verify.sh` xanh. Test S8 không sửa assertion.
2. Migration v10→v11 đúng backfill và tính lại cờ, không mất dữ liệu, schema 11.json đã export.
3. Validator không đổi (`NAME_BLANK` còn). `nameProvided` chỉ thành true khi có ý định rõ (gõ / sửa tên / affordance).
4. Mọi câu bỏ qua được, không kẹt. Chỉ giá trị hợp lệ được lưu. Không xóa giá trị đã lưu. Incomplete tính thật. Lưu atomic.
5. Banner/“Hoàn thiện hồ sơ” ⇒ `firstMissing` (dựa trên `nameProvided`). Hồ sơ đủ ⇒ form.
6. Reduced motion, SavedState (gồm ý định tên), Back đúng AC.
7. Không đụng `server/`, `docs/api/`, `ChatWire`/`CompanionContext`, nudge, auth/TLS.
8. Device checklist §7. Nếu thiếu: “Gate 9 host đạt, device pending”. Không tuyên bố pass khi chưa chạy.

## 10. Mismatch đã xử lý

| # | Mismatch | Xử lý |
|---|---|---|
| M1 | S8 plan ghi “lưu có thể thiếu field”, nhưng code bắt buộc tên | Validator giữ nguyên. Tên trống được normalize thành “Bạn” trong `saveProfilePatch` (`Fallback`) |
| M2 | Không có metadata tên thật/fallback | `nameProvided` (v11) |
| M3 | `skipOnboarding` ép incomplete=true | Tính thật qua `ProfileCompleteness` |
| M4 | Settings 1 nút cùng mở form | Định tuyến theo cờ, không thêm nút |
| M5 | Draft mất khi process death; Tên điền sẵn “Bạn” | SavedState; ô Tên trống khi chưa xác nhận |
| M6 | Giới tính không có semantics radio | Role radio |
| M7 | Migration9To10 để `profileIncomplete=0` mặc định cho user nâng cấp | Migration10To11 tính lại cho mọi row |

## 11. Quyết định còn mở

Không còn. Q1–Q6 và B1 = B đã khóa. User đã duyệt bản này trước khi kickoff.

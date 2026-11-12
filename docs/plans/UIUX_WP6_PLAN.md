# WP6 implementation plan — Chat, Cài đặt và quyền dữ liệu

**Status:** Ready for implementation; no verification is claimed by this document.

**Planning baseline:** `e7267e8` (WP5 merged), inspected 2026-11-12.

**Authority:** [approved overhaul](UIUX_V2_PLAN.md) §§3, 6.22–6.27, 7.10, 8.5; [owner decisions](UIUX_V2_DECISIONS.md) (Chat: “Ngoại tuyến hoàn chỉnh, trực tuyến có gate”; Lời nhắn: tự nguyện, không xin ngay lần đầu). Owner instructions of 2026-11-12: real-device gates are waived for WP5–WP7 and replaced by emulator QA; signed APKs are skipped until the keystore is available on this machine.

**Branch:** `uiux/wp6` → PR to `main`.

## 1. Goal and scope

The user can tell what runs on the phone and what would leave it. Chat works fully offline with no consent prompt; the online path appears only when the build has a configured backend and the user chooses it, after a versioned consent that lists exactly what is sent. Cài đặt becomes grouped, honest, and placeholder-free.

### In scope

- Chat header with Asa, the current mode (Ngoại tuyến / Trực tuyến) and close; first-run greeting with three offline starters that only fill the composer.
- Composer: the field stays editable while Asa answers; send is disabled while a turn is in flight; retry never duplicates the user line; closing the sheet keeps the draft and stops speech (existing behaviour kept and tested).
- Online consent decoupled from sending: shown only when the user turns on online chat (header action or Settings), never for offline sends. A new consent version is stored; the old `chatPrivacyAccepted` boolean is not treated as consent for the new scope.
- Reduced default context: online requests send the message, display name, coin balance, worn outfit, today’s task summary, local time and the install ID. Gender, age, occupation and the profile work note are sent only when the user turns on “Kèm thông tin thêm từ hồ sơ”.
- Delete history with scoped feedback: local only / local and server / local done but server failed; stops the running turn and speech.
- Cài đặt regrouped: Về bạn · Giao diện · Asa · Âm thanh · Lời nhắn · Asa nổi · Dữ liệu và trò chuyện · Giới thiệu. Theme choice Theo máy / Sáng / Tối uses the existing `themeChoice` column and applies app-wide. No “sẽ có trong bản cập nhật sau” line. No API key field.
- Lời nhắn copy per §6.27; default stays off for new installs.

### Out of scope

- Server changes, deployment, auth/TLS work. Release builds keep `CHAT_BACKEND_URL = ""`, so production stays offline-only and never shows the consent.
- Overlay settings redesign and bubble work (WP7). The existing floating section is moved into its group unchanged.
- Nudge time windows / quiet hours (P1 in §6.27), new TTS voices, chat search, export.
- Prices, rewards, IDs, ledger and other §8.5 rules.

## 2. Current behaviour and decisions

| Area | Today | WP6 decision |
| --- | --- | --- |
| `ChatViewModel.send` | Asks the privacy prompt before **any** send, even when the backend URL is empty and the reply is scripted | Offline sends never prompt; online needs current consent |
| `BackendChatGateway` | Silently falls back to scripted replies | Used only in online mode; offline mode calls the scripted gateway directly (no network) |
| Context | Always includes gender, age, occupation, work note | Profile fields only with the explicit share toggle |
| `deleteHistory` | Calls remote delete whenever an install ID exists; with no backend it reports “delete failed” | Remote delete only if online is available and consent was ever given; three scoped outcomes |
| Composer | Field disabled while sending | Field editable, send disabled |
| Empty transcript | One line | Greeting + three starters |
| Settings | `DetailScreen` with placeholder body, flat list, legacy theme | V2 grouped sections, no placeholder |
| Theme | `themeChoice` stored (always SYSTEM), unused | Read/write via settings repository; `LocalAsaDarkTheme` drives every theme call site |

## 3. Data and APIs

Room **15** (one additive migration, no rewrite):

```sql
ALTER TABLE app_settings ADD COLUMN chatOnline INTEGER NOT NULL DEFAULT 0;
ALTER TABLE app_settings ADD COLUMN chatConsentVersion INTEGER NOT NULL DEFAULT 0;
ALTER TABLE app_settings ADD COLUMN chatShareProfile INTEGER NOT NULL DEFAULT 0;
```

`chatPrivacyAccepted` stays as a legacy column and is no longer read for gating. Existing users therefore start offline and must opt in again (§6.23 “không chỉ giữ nguyên một boolean cũ”).

```kotlin
data class ChatPreferences(val online: Boolean = false, val consentVersion: Int = 0, val shareProfile: Boolean = false)
const val CHAT_CONSENT_VERSION = 1

interface ChatHistoryStore {
    // existing members…
    suspend fun chatPreferences(): ChatPreferences = ChatPreferences()
    suspend fun setChatPreferences(preferences: ChatPreferences) {}
}

enum class ChatMode { OFFLINE, ONLINE }
enum class ChatDeleteOutcome { LOCAL_ONLY, LOCAL_AND_REMOTE, REMOTE_FAILED }

data class ChatPanelState(
    // existing fields…
    val mode: ChatMode = ChatMode.OFFLINE,
    val onlineAvailable: Boolean = false,
    val consentPrompt: Boolean = false,
    val shareProfile: Boolean = false,
    val deleteOutcome: ChatDeleteOutcome? = null,
)

class ChatViewModel(/* existing */, onlineAvailable: Boolean = false)
fun requestOnline()            // shows consent if needed, else switches
fun acceptOnlineConsent()      // stores version, switches online, sends a pending draft
fun declineOnlineConsent()     // stays offline
fun useOffline()
fun setShareProfile(enabled: Boolean)
fun consumeDeleteOutcome()
```

`AppContainer` gains `chatOnlineAvailable: Boolean` (Android: `BuildConfig.CHAT_BACKEND_URL.isNotBlank()`) and `appVersion: String`. `SettingsRepository` gains `observeThemeChoice/setThemeChoice` on the existing column. A `LocalAsaDarkTheme` CompositionLocal plus `asaDarkTheme()` replace the ten `isSystemInDarkTheme()` call sites and the theme defaults.

## 4. Vietnamese copy (new `wp6_*` keys)

Header: `Ngoại tuyến · câu trả lời có sẵn trên máy`, `Trực tuyến`, action `Bật trò chuyện trực tuyến`. Greeting `Chào bạn, mình là Asa. Bạn muốn nói gì nào?`; starters `Chào Asa.`, `Động viên mình một chút.`, `Hôm nay mình làm được gì rồi?`. Waiting `Asa đang trả lời…`. Online fallback `Chưa kết nối được. Bạn có thể thử lại hoặc dùng ngoại tuyến.` Consent title `Gửi tin nhắn trực tuyến?`, body listing exactly the fields in §1, storage note `Máy chủ lưu theo mã cài đặt của ứng dụng; bạn có thể xóa trong Cài đặt.`, CTAs `Đồng ý và gửi` (with a draft) / `Đồng ý`, `Dùng ngoại tuyến`. Delete: confirm `Xóa lịch sử trò chuyện?` + `Bạn sẽ không xem lại được các tin đã xóa trên máy này.` (+ server sentence only when relevant); results `Đã xóa lịch sử trên máy.`, `Đã xóa lịch sử trên máy và máy chủ.`, `Đã xóa trên máy. Chưa xóa được trên máy chủ.` Settings group titles as §1; `Tên Asa gọi bạn`, `Thông tin thêm · Không bắt buộc`, `Tự đọc tin nhắn từ Asa`, `Hiện Asa trên ứng dụng khác`, nudge intro from §6.27, theme `Theo máy · Sáng · Tối`, online unavailable `Bản này chỉ trò chuyện ngoại tuyến.`, about `Phiên bản %1$s`, font license line.

## 5. Tests

Shared (`commonTest` / `androidHostTest`), 12 methods:

- `ChatViewModelTest`: `offlineSend_neverPromptsOrUsesOnlineGateway`, `onlineChoice_needsCurrentConsentVersion_notLegacyBoolean`, `draftStaysEditableWhileSending_secondSendIgnored`, `onlineFailureRetry_keepsOneUserLine`, `deleteHistory_reportsScopedOutcome`, `deleteHistory_stopsSpeechAndRunningTurn`, `context_omitsProfileFieldsUnlessShared`.
- `Migration14To15Test`: `addsChatColumnsWithOfflineDefaults_andKeepsRows`.
- `ChatPreferencesStoreTest` (real file DB): `newInstall_isOfflineWithAutoReadOff`, `preferencesRoundTrip`.
- `SettingsViewModelTest`: `themeChoice_roundTripsAndDefaultsToSystem`, `nudges_defaultOffForNewInstall`.

App (Robolectric/Compose), 14 methods:

- `Wp6ChatUiTest` (7): `header_showsModeAndClose`, `starters_fillComposerWithoutSending`, `composerEditableWhileWaiting_sendDisabled`, `consent_onlyWhenChoosingOnline`, `offlineBuild_hasNoOnlineControls`, `closingSheet_stopsSpeechAndKeepsDraft`, `actions_at360And411_200_areReachable`.
- `Wp6SettingsUiTest` (5): `groups_inOrder_withoutPlaceholderOrApiKeyField`, `themeChoice_appliesDarkAppWide`, `deleteHistory_confirmAndScopedResults`, `nudges_offByDefault_withVoluntaryCopy`, `dataSection_listsWhatIsSent_onlyWhenOnlineExists`.
- `Wp6GoldenTest` (2): `chatStates_360And411_lightDark_100And200`, `settingsGroups_360And411_lightDark_100And200`.

Floors become **≥ 471 shared / ≥ 332 app** (459 + 12, 318 + 14) after actual counts are confirmed. `scripts/required-tests.txt` gets every new pair.

Expected legacy golden changes: `s4_settings_floating_light.png`, `s4_settings_floating_dark.png`, `s6_settings_character_toggle.png` (Settings regrouped and V2), `s5_home_chat_sheet.png` (chat header/starters). Any other changed PNG is reverted or explained. New PNGs use the `wp6_` prefix and are reviewed visually.

## 6. Acceptance (master plan §7.10)

| Criterion | Evidence |
| --- | --- |
| Opening chat sends nothing | VM test: no gateway call on open; UI test |
| Offline needs no server consent | `offlineSend_neverPromptsOrUsesOnlineGateway`, `offlineBuild_hasNoOnlineControls` |
| Consent only when choosing online | `consent_onlyWhenChoosingOnline`, consent version test |
| Starters do not send | `starters_fillComposerWithoutSending` |
| Retry does not duplicate | `onlineFailureRetry_keepsOneUserLine` |
| Compose while waiting, no concurrent send | `draftStaysEditableWhileSending_secondSendIgnored`, UI test |
| Closing stops speech | `closingSheet_stopsSpeechAndKeepsDraft` |
| Auto-read off for new users | `newInstall_isOfflineWithAutoReadOff` |
| Failed remote delete is not reported as full success | `deleteHistory_reportsScopedOutcome`, UI test |
| Missing profile does not gate | existing WP2 tests stay green |
| No Settings placeholder, no API key field | `groups_inOrder_withoutPlaceholderOrApiKeyField` |
| Nudges off for new users | `nudges_defaultOffForNewInstall`, UI test |
| Roborazzi light/dark, large text, empty, waiting, offline, error; verify green | `Wp6GoldenTest`, `verify.sh` |

## 7. Gate, risks and steps

Gate: reviewer checks the diff against this plan, consent/scope copy against the actual payload, every changed PNG, 48dp targets, contrast via existing tokens, no new dependencies, no secrets, no server deployment, and that release builds show no online controls. Device checks (keyboard on a phone, TalkBack, OEM TTS) are recorded as emulator results and carried to WP8.

Risks: the theme local touching many screens (mitigated by keeping `isSystemInDarkTheme()` as the default value of the local, so SYSTEM is byte-identical); migration (additive with defaults, real-file test); Dialog-based chat sheet tests (existing IME tests kept).

Steps: (1) data layer + migration + store tests; (2) chat VM modes, consent, scope, delete outcomes + tests; (3) chat sheet UI; (4) theme local + settings regroup; (5) tests, goldens, floors, docs; (6) verify, self-gate, emulator QA, PR.

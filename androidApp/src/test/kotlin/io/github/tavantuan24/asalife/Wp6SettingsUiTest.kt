package io.github.tavantuan24.asalife

import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.getOrNull
import androidx.test.core.app.ApplicationProvider
import io.github.tavantuan24.asalife.app.theme.AsaThemeChoice
import io.github.tavantuan24.asalife.app.theme.AsaV2Theme
import io.github.tavantuan24.asalife.domain.repository.CHAT_CONSENT_VERSION
import io.github.tavantuan24.asalife.feature.chat.ChatDeleteOutcome
import io.github.tavantuan24.asalife.feature.chat.ChatMode
import io.github.tavantuan24.asalife.feature.chat.ChatPreferencesStatus
import io.github.tavantuan24.asalife.feature.settings.SettingsChatState
import io.github.tavantuan24.asalife.feature.settings.SettingsScreen
import io.github.tavantuan24.asalife.fixtures.RecordingHomeApplication
import io.github.tavantuan24.asalife.fixtures.TestAsaLifeApplication
import io.github.tavantuan24.asalife.fixtures.wp5WaitForTag
import java.util.Locale
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = TestAsaLifeApplication::class, qualifiers = "w411dp-h891dp-xxhdpi")
class Wp6SettingsUiTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @After
    fun tearDown() {
        runCatching { composeRule.activityRule.scenario.close() }
        ApplicationProvider.getApplicationContext<TestAsaLifeApplication>().deleteDatabaseDir()
    }

    private fun chat(
        online: Boolean = false,
        consent: Boolean = false,
        outcome: ChatDeleteOutcome? = null,
    ) = SettingsChatState(
        autoRead = false,
        onlineAvailable = online,
        mode = ChatMode.OFFLINE,
        shareProfile = false,
        consentGiven = consent,
        deleteOutcome = outcome,
        serverHistoryMayExist = online && consent,
    )

    private fun showSettings(chat: SettingsChatState?, onDelete: () -> Unit = {}, onOpenMemory: () -> Unit = {}) {
        Locale.setDefault(Locale.forLanguageTag("vi-VN"))
        composeRule.activity.setContent {
            AsaV2Theme(darkTheme = false) {
                SettingsScreen(
                    soundEnabled = true,
                    onSoundChange = {},
                    onBack = {},
                    characterRenderMode = io.github.tavantuan24.asalife.platform.CharacterRenderMode.LIVE2D,
                    live2dAvailable = true,
                    chat = chat,
                    onChatDeleteHistory = onDelete,
                    showProfile = true,
                    displayName = "Lan",
                    onOpenMemory = onOpenMemory,
                    nudgesEnabled = false,
                    themeChoice = AsaThemeChoice.SYSTEM,
                    floating = null,
                    appVersion = "0.1.0",
                )
            }
        }
        composeRule.waitForIdle()
    }

    @Test
    fun groups_inOrder_withoutPlaceholderOrApiKeyField() {
        showSettings(chat())
        val order = listOf(
            "settings_profile_heading" to "Về bạn",
            "settings_look_heading" to "Giao diện",
            "settings_asa_heading" to "Asa",
            "settings_personality_heading" to "Tính cách của Asa",
            "settings_sound_heading" to "Âm thanh",
            "settings_nudges_heading" to "Lời nhắn",
            "settings_chat_heading" to "Dữ liệu và trò chuyện",
            "settings_about_heading" to "Giới thiệu",
        )
        val tops = order.map { (tag, title) ->
            val node = composeRule.onNodeWithTag(tag)
            node.assert(SemanticsMatcher.expectValue(SemanticsProperties.Text, listOf(androidx.compose.ui.text.AnnotatedString(title))))
            node.assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
            node.getUnclippedBoundsInRoot().top.value
        }
        assertEquals(tops.sorted(), tops)
        assertTrue(composeRule.onAllNodes(hasText("sẽ có trong bản cập nhật sau", substring = true)).fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodes(hasText("API", substring = true, ignoreCase = true)).fetchSemanticsNodes().isEmpty())
        assertTrue(
            composeRule.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.EditableText)).fetchSemanticsNodes().isEmpty(),
            "The default personality has no free text field",
        )
        composeRule.onNodeWithText("Lan").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_version").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun personality_selectsChipsAndSavesCustomTextToRoom() {
        composeRule.wp5WaitForTag("open_settings")
        composeRule.onNodeWithTag("open_settings").performClick()
        composeRule.wp5WaitForTag("settings_personality_CHEERFUL")
        composeRule.onNodeWithTag("settings_personality_CHEERFUL").assertIsSelected()
        composeRule.onNodeWithTag("settings_personality_offline").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("settings_personality_GENTLE").performScrollTo().performClick().assertIsSelected()
        composeRule.onNodeWithTag("settings_personality_desc").assertTextContains("hỏi han cảm xúc", substring = true)
        composeRule.onNodeWithTag("settings_personality_CUSTOM").performScrollTo().performClick().assertIsSelected()

        val field = composeRule.onNodeWithTag("settings_personality_custom")
        val save = composeRule.onNodeWithTag("settings_personality_save")
        save.assertIsNotEnabled()
        val tone = "Gọi mình là cậu".padEnd(300, 'x')
        field.performScrollTo().performTextInput(tone + "over the limit")
        composeRule.onNodeWithText("300/300", useUnmergedTree = true).assertExists()
        save.performScrollTo().assertIsEnabled().performClick().assertIsNotEnabled()

        val app = ApplicationProvider.getApplicationContext<TestAsaLifeApplication>()
        val container = app.appContainer
        val settings = requireNotNull(container.settingsRepository)
        val userId = runBlocking { container.profileRepository.initialize().id }
        composeRule.waitUntil(10_000) {
            runBlocking {
                settings.chatPersonality(userId) == "CUSTOM" &&
                    settings.chatPersonalityCustom(userId) == tone
            }
        }
    }

    @Test
    fun themeChoice_appliesDarkAppWide() {
        composeRule.wp5WaitForTag("open_settings")
        composeRule.onNodeWithTag("open_settings").performClick()
        composeRule.wp5WaitForTag("settings_theme_DARK")
        composeRule.onNodeWithTag("settings_theme_SYSTEM").assertIsSelected()
        composeRule.onNodeWithTag("settings_theme_DARK").performScrollTo().performClick()
        // The choice round-trips through Room on an IO thread that waitForIdle does not track.
        composeRule.waitUntil(10_000) {
            composeRule.onAllNodes(hasTestTag("settings_theme_DARK") and androidx.compose.ui.test.isSelected())
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("settings_theme_DARK").assertIsSelected()
        val app = ApplicationProvider.getApplicationContext<TestAsaLifeApplication>()
        val stored = runBlocking {
            val db = app.ownedContainer.database
            db.settingsDao().find(db.profileDao().findProfile()!!.id)!!.themeChoice
        }
        assertEquals("DARK", stored)
        // Every screen theme defaults to the app-root choice, not the system setting.
        var background = androidx.compose.ui.graphics.Color.Unspecified
        var legacyBackground = androidx.compose.ui.graphics.Color.Unspecified
        composeRule.activity.setContent {
            androidx.compose.runtime.CompositionLocalProvider(
                io.github.tavantuan24.asalife.app.theme.LocalAsaDarkTheme provides true,
            ) {
                AsaV2Theme { background = androidx.compose.material3.MaterialTheme.colorScheme.background }
                io.github.tavantuan24.asalife.app.theme.AsaTheme {
                    legacyBackground = androidx.compose.material3.MaterialTheme.colorScheme.background
                }
            }
        }
        composeRule.waitForIdle()
        assertTrue(background.luminance() < 0.2f, "V2 background $background")
        assertTrue(legacyBackground.luminance() < 0.2f, "legacy background $legacyBackground")
        assertEquals(AsaThemeChoice.DARK, AsaThemeChoice.fromStored(stored))
    }

    @Test
    fun deleteHistory_confirmAndScopedResults() {
        var outcome by mutableStateOf<ChatDeleteOutcome?>(null)
        var deletes = 0
        Locale.setDefault(Locale.forLanguageTag("vi-VN"))
        composeRule.activity.setContent {
            AsaV2Theme(darkTheme = false) {
                SettingsScreen(
                    soundEnabled = true,
                    onSoundChange = {},
                    onBack = {},
                    chat = chat(online = true, consent = true, outcome = outcome),
                    onChatDeleteHistory = { deletes += 1 },
                )
            }
        }
        composeRule.onNodeWithTag("settings_chat_delete_history").performScrollTo().performClick()
        composeRule.onNodeWithText("Xóa lịch sử trò chuyện?").assertIsDisplayed()
        composeRule.onNodeWithText("Bạn sẽ không xem lại được các tin đã xóa trên máy này. Những điều Asa nhớ vẫn được giữ; xóa trong Cài đặt › Asa nhớ gì về bạn.").assertIsDisplayed()
        composeRule.onNodeWithText("Ứng dụng cũng sẽ yêu cầu máy chủ xóa lịch sử trò chuyện trực tuyến.").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_chat_delete_cancel").performClick()
        assertEquals(0, deletes)
        composeRule.onNodeWithTag("settings_chat_delete_history").performClick()
        composeRule.onNodeWithTag("settings_chat_delete_confirm").performClick()
        assertEquals(1, deletes)
        mapOf(
            ChatDeleteOutcome.LOCAL_ONLY to "Đã xóa lịch sử trên máy.",
            ChatDeleteOutcome.LOCAL_AND_REMOTE to "Đã xóa lịch sử trên máy và máy chủ.",
            ChatDeleteOutcome.REMOTE_FAILED to "Đã xóa trên máy. Chưa xóa được trên máy chủ.",
        ).forEach { (value, text) ->
            outcome = value
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("settings_chat_notice").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithText(text).assertIsDisplayed()
        }
        // Without server history there is no promise about the server.
        showSettings(chat(online = false))
        composeRule.onNodeWithTag("settings_chat_delete_history").performScrollTo().performClick()
        assertTrue(composeRule.onAllNodes(hasText("máy chủ", substring = true)).fetchSemanticsNodes().none {
            it.config.getOrNull(SemanticsProperties.Text)?.joinToString()?.contains("yêu cầu máy chủ") == true
        })
    }

    @Test
    fun nudges_offByDefault_withVoluntaryCopy() {
        composeRule.wp5WaitForTag("open_settings")
        composeRule.onNodeWithTag("open_settings").performClick()
        composeRule.wp5WaitForTag("settings_nudges")
        // The label is part of the switch, so TalkBack reads "Lời nhắn từ Asa" with its state.
        composeRule.onNodeWithTag("settings_nudges").performScrollTo().assertIsOff().assertTextContains("Lời nhắn từ Asa")
        // The intro sits behind the group's (!) hint and shows in a bubble on tap.
        val intro = "Thỉnh thoảng Asa gửi một lời nhắn ngắn. Bạn có thể tắt bất kỳ lúc nào."
        composeRule.onNode(hasContentDescription(intro, substring = true)).performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText(intro, substring = true).assertIsDisplayed()
        assertTrue(composeRule.onAllNodes(hasText("đang đợi bạn", substring = true)).fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun nudgeFrequency_showsOnlyWhileOn_andReportsTheChoice() {
        Locale.setDefault(Locale.forLanguageTag("vi-VN"))
        var enabled by mutableStateOf(false)
        val picked = mutableListOf<io.github.tavantuan24.asalife.domain.nudge.NudgeFrequency>()
        composeRule.activity.setContent {
            AsaV2Theme(darkTheme = false) {
                SettingsScreen(
                    soundEnabled = true,
                    onSoundChange = {},
                    onBack = {},
                    nudgesEnabled = enabled,
                    nudgeFrequency = io.github.tavantuan24.asalife.domain.nudge.NudgeFrequency.RARE,
                    onNudgeFrequency = { picked += it },
                    floating = null,
                )
            }
        }
        composeRule.waitForIdle()
        assertTrue(composeRule.onAllNodes(hasTestTag("settings_nudge_frequency_RARE")).fetchSemanticsNodes().isEmpty())
        enabled = true
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_nudge_frequency_RARE").performScrollTo().assertIsSelected()
        composeRule.onNodeWithText("Thỉnh thoảng (tối đa 3 lần/tuần)").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_nudge_frequency_DAILY").performScrollTo().assertTextContains("Mỗi ngày một lần").performClick()
        assertEquals(listOf(io.github.tavantuan24.asalife.domain.nudge.NudgeFrequency.DAILY), picked)
    }

    @Test
    fun scheduleReminder_chipsShowTheChoice_andReportIt() {
        Locale.setDefault(Locale.forLanguageTag("vi-VN"))
        val picked = mutableListOf<Int>()
        composeRule.activity.setContent {
            AsaV2Theme(darkTheme = false) {
                SettingsScreen(
                    soundEnabled = true,
                    onSoundChange = {},
                    onBack = {},
                    scheduleReminder = 0,
                    onScheduleReminder = { picked += it },
                    floating = null,
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_schedule_reminder_0").performScrollTo().assertIsSelected().assertTextContains("Tắt")
        composeRule.onNodeWithTag("settings_schedule_reminder_10").performScrollTo().assertTextContains("10 phút").performClick()
        assertEquals(listOf(10), picked)
    }

    @Test
    fun settings_scheduleNowSwitch_showsUnderLich_andSaves() {
        Locale.setDefault(Locale.forLanguageTag("vi-VN"))
        val picked = mutableListOf<Boolean>()
        composeRule.activity.setContent {
            AsaV2Theme(darkTheme = false) {
                SettingsScreen(
                    soundEnabled = true,
                    onSoundChange = {},
                    onBack = {},
                    scheduleReminder = 0,
                    scheduleNow = false,
                    onScheduleNow = { picked += it },
                    floating = null,
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_schedule_heading").performScrollTo()
        composeRule.onNodeWithTag("settings_schedule_now").performScrollTo().assertIsOff().performClick()
        composeRule.onNodeWithText("Hiện lịch đang diễn ra trên màn hình khóa").assertIsDisplayed()
        assertEquals(listOf(true), picked)
    }

    @Test
    fun memoryRowOpensThePage() {
        var opened = 0
        showSettings(chat(online = true), onOpenMemory = { opened += 1 })
        composeRule.onNodeWithTag("settings_asa_memory").performScrollTo().assertTextEquals("Asa nhớ gì về bạn").performClick()
        assertEquals(1, opened)
    }

    @Test
    fun dataSection_listsWhatIsSent_onlyWhenOnlineExists() {
        showSettings(chat(online = false))
        composeRule.onNodeWithTag("settings_chat_privacy").performScrollTo()
        composeRule.onNodeWithText("Bản này chỉ trò chuyện ngoại tuyến. Không có tin nhắn nào rời khỏi máy.").assertIsDisplayed()
        assertTrue(composeRule.onAllNodes(hasTestTag("settings_chat_online")).fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodes(hasTestTag("settings_chat_share_profile")).fetchSemanticsNodes().isEmpty())
        showSettings(chat(online = true))
        composeRule.onNodeWithTag("settings_chat_online").performScrollTo().assertIsOff()
        composeRule.onNodeWithTag("settings_chat_share_profile").performScrollTo().assertIsOff()
        // Whether and what gets sent is a privacy disclosure: it stays on screen, not behind a (!).
        composeRule.onNodeWithText("Khi tắt, Asa chỉ dùng câu trả lời có sẵn trên máy và không gửi gì ra ngoài.").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Gửi giới tính, tuổi, nghề nghiệp và ghi chú lịch khi trò chuyện trực tuyến.").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("settings_chat_privacy").performScrollTo()
        composeRule.onNodeWithText("tên Asa gọi bạn", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("máy chủ không lưu lại", substring = true).assertIsDisplayed()
        // Turning online on from here shows the consent in place.
        var accepted = 0
        var declined = 0
        composeRule.activity.setContent {
            AsaV2Theme(darkTheme = false) {
                SettingsScreen(
                    soundEnabled = true,
                    onSoundChange = {},
                    onBack = {},
                    chat = chat(online = true).copy(consentPrompt = true),
                    onChatAcceptConsent = { accepted += 1 },
                    onChatDeclineConsent = { declined += 1 },
                )
            }
        }
        composeRule.onNodeWithText("Gửi tin nhắn trực tuyến?").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_chat_consent_decline").performClick()
        composeRule.onNodeWithTag("settings_chat_consent_accept").performClick()
        assertEquals(1, declined)
        assertEquals(1, accepted)
    }

    @Test
    @Config(sdk = [36], application = RecordingHomeApplication::class, qualifiers = "w411dp-h891dp-xxhdpi")
    fun onlineConsent_withRetainedChatDraft_doesNotSend() = consentEnablesOnly("nháp giữ")

    @Test
    @Config(sdk = [36], application = RecordingHomeApplication::class, qualifiers = "w411dp-h891dp-xxhdpi")
    fun onlineConsent_withEmptyChatDraft_doesNotSend() = consentEnablesOnly("")

    /** Accepting online chat in Settings only stores the choice: no gateway call, no new transcript line. */
    private fun consentEnablesOnly(draft: String) {
        val app = ApplicationProvider.getApplicationContext<RecordingHomeApplication>()
        try {
            Locale.setDefault(Locale.forLanguageTag("vi-VN"))
            composeRule.wp5WaitForTag("open_settings")
            if (draft.isNotEmpty()) {
                composeRule.onNodeWithTag("home_chat").performClick()
                composeRule.wp5WaitForTag("chat_input")
                composeRule.onNodeWithTag("chat_input").performTextInput(draft)
                composeRule.onNodeWithTag("chat_sheet_close").performClick()
                composeRule.waitUntil(10_000) {
                    composeRule.onAllNodes(hasTestTag("chat_sheet")).fetchSemanticsNodes().isEmpty()
                }
            }
            composeRule.onNodeWithTag("open_settings").performClick()
            composeRule.wp5WaitForTag("settings_chat_online")
            composeRule.onNodeWithTag("settings_chat_online").performScrollTo().assertIsOff().performClick()
            // No consent dialog any more: the switch turns online on directly.
            composeRule.waitUntil(10_000) {
                composeRule.onAllNodes(hasTestTag("settings_chat_online") and androidx.compose.ui.test.isOn()).fetchSemanticsNodes().isNotEmpty()
            }
            assertTrue(composeRule.onAllNodes(hasTestTag("settings_chat_consent")).fetchSemanticsNodes().isEmpty())
            composeRule.onNodeWithTag("settings_chat_online").performScrollTo().assertIsOn()
            val deadline = System.nanoTime() + 10_000_000_000L
            var storedOnline = false
            var storedVersion = 0
            while (System.nanoTime() < deadline) {
                org.robolectric.shadows.ShadowLooper.idleMainLooper(50, java.util.concurrent.TimeUnit.MILLISECONDS)
                composeRule.waitForIdle()
                val stored = runBlocking {
                    val database = app.ownedContainer.database
                    val id = database.profileDao().findProfile()!!.id
                    database.settingsDao().chatOnline(id) to database.settingsDao().chatConsentVersion(id)
                }
                storedOnline = stored.first == true
                storedVersion = stored.second ?: 0
                if (storedOnline && storedVersion == CHAT_CONSENT_VERSION) break
            }
            assertTrue(storedOnline)
            assertEquals(CHAT_CONSENT_VERSION, storedVersion)
            assertTrue(app.calls.none { it.startsWith("chat.") }, "gateway calls: " + app.calls)
            composeRule.onNodeWithTag("settings_back").performClick()
            composeRule.wp5WaitForTag("open_settings")
            composeRule.onNodeWithTag("home_chat").performClick()
            composeRule.wp5WaitForTag("chat_input")
            assertEquals(draft, composeRule.onNodeWithTag("chat_input").fetchSemanticsNode().config[SemanticsProperties.EditableText].text)
            composeRule.onNodeWithTag("chat_greeting").assertIsDisplayed()
            composeRule.onNodeWithTag("chat_mode").assertTextContains("Trực tuyến")
            assertTrue(composeRule.onAllNodes(hasTestTag("chat_typing")).fetchSemanticsNodes().isEmpty())
            val lines = runBlocking { app.ownedContainer.database.chatDao().all() }
            assertEquals(emptyList(), lines.map { it.content })
            assertTrue(app.calls.none { it.startsWith("chat.") }, "gateway calls: " + app.calls)
        } finally {
            app.restoreNetwork()
        }
    }

    @Test
    fun failedChatPreferenceSave_showsUnsavedStateAndRetry() {
        var retries = 0
        Locale.setDefault(Locale.forLanguageTag("vi-VN"))
        composeRule.activity.setContent {
            AsaV2Theme(darkTheme = false) {
                SettingsScreen(
                    soundEnabled = true,
                    onSoundChange = {},
                    onBack = {},
                    chat = chat(online = true, consent = true).copy(
                        mode = ChatMode.OFFLINE,
                        onlineSelected = false,
                        shareProfile = false,
                        preferencesStatus = ChatPreferencesStatus.UNSAVED,
                    ),
                    onChatRetryPreferences = { retries += 1 },
                )
            }
        }
        composeRule.onNodeWithTag("settings_chat_prefs_unsaved").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Chưa lưu được lựa chọn trò chuyện.").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_chat_online").performScrollTo().assertIsOff()
        composeRule.onNodeWithTag("settings_chat_share_profile").performScrollTo().assertIsOff()
        composeRule.onNodeWithTag("settings_chat_prefs_retry").performScrollTo().assertTextEquals("Thử lại").performClick()
        assertEquals(1, retries)
    }

    @Test
    fun savingChatPreference_announcesPendingStatus() {
        Locale.setDefault(Locale.forLanguageTag("vi-VN"))
        composeRule.activity.setContent {
            AsaV2Theme(darkTheme = false) {
                SettingsScreen(
                    soundEnabled = true,
                    onSoundChange = {},
                    onBack = {},
                    chat = chat(online = true, consent = true).copy(
                        mode = ChatMode.OFFLINE,
                        onlineSelected = false,
                        shareProfile = false,
                        preferencesStatus = ChatPreferencesStatus.SAVING,
                    ),
                )
            }
        }
        composeRule.onNodeWithTag("settings_chat_prefs_saving").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Đang lưu lựa chọn trò chuyện…").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_chat_prefs_saving").assert(
            SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite),
        )
        composeRule.onNodeWithTag("settings_chat_online").performScrollTo().assertIsOff()
        composeRule.onNodeWithTag("settings_chat_share_profile").performScrollTo().assertIsOff()
        assertTrue(composeRule.onAllNodes(hasTestTag("settings_chat_prefs_unsaved")).fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun legacyServerHistory_isMentionedAndDeletedWithoutNewConsent() {
        var deletes = 0
        Locale.setDefault(Locale.forLanguageTag("vi-VN"))
        composeRule.activity.setContent {
            AsaV2Theme(darkTheme = false) {
                SettingsScreen(
                    soundEnabled = true,
                    onSoundChange = {},
                    onBack = {},
                    chat = chat(online = true, consent = false).copy(serverHistoryMayExist = true),
                    onChatDeleteHistory = { deletes += 1 },
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_chat_online").performScrollTo().assertIsOff()
        assertTrue(composeRule.onAllNodes(hasTestTag("settings_chat_consent")).fetchSemanticsNodes().isEmpty())
        composeRule.onNodeWithTag("settings_chat_delete_history").performScrollTo().performClick()
        composeRule.onNodeWithText("Ứng dụng cũng sẽ yêu cầu máy chủ xóa lịch sử trò chuyện trực tuyến.").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_chat_delete_confirm").performClick()
        assertEquals(1, deletes)
        composeRule.onNodeWithTag("settings_chat_online").performScrollTo().assertIsOff()
        assertTrue(composeRule.onAllNodes(hasTestTag("settings_chat_consent")).fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodes(hasText("Đồng ý và gửi")).fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun unknownServerHistory_confirmsOnlyAfterScopeIsKnown() {
        var known by mutableStateOf(false)
        var remote by mutableStateOf(false)
        var resolves = 0
        var deletes = 0
        Locale.setDefault(Locale.forLanguageTag("vi-VN"))
        composeRule.activity.setContent {
            AsaV2Theme(darkTheme = false) {
                SettingsScreen(
                    soundEnabled = true,
                    onSoundChange = {},
                    onBack = {},
                    chat = chat(online = true, consent = false).copy(
                        serverHistoryMayExist = remote,
                        serverHistoryScopeKnown = known,
                    ),
                    onChatDeleteHistory = { deletes += 1 },
                    onResolveServerHistory = {
                        resolves += 1
                        known = true
                        remote = true
                    },
                )
            }
        }
        composeRule.onNodeWithTag("settings_chat_delete_scope_unknown").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Chưa kiểm tra được lịch sử trên máy chủ. Thử lại.").assertIsDisplayed()
        assertTrue(composeRule.onAllNodes(hasTestTag("settings_chat_delete_dialog")).fetchSemanticsNodes().isEmpty())
        assertTrue(
            composeRule.onAllNodes(hasText("yêu cầu máy chủ", substring = true)).fetchSemanticsNodes().isEmpty(),
        )
        composeRule.onNodeWithTag("settings_chat_delete_history").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(1, resolves)
        assertEquals(0, deletes)
        composeRule.onNodeWithTag("settings_chat_delete_dialog").assertIsDisplayed()
        composeRule.onNodeWithText("Ứng dụng cũng sẽ yêu cầu máy chủ xóa lịch sử trò chuyện trực tuyến.").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_chat_delete_confirm").performClick()
        assertEquals(1, deletes)
    }

    @Test
    fun localDeleteFailure_showsFailureWithoutSuccess() {
        var retries = 0
        Locale.setDefault(Locale.forLanguageTag("vi-VN"))
        composeRule.activity.setContent {
            AsaV2Theme(darkTheme = false) {
                SettingsScreen(
                    soundEnabled = true,
                    onSoundChange = {},
                    onBack = {},
                    chat = chat(online = true, consent = true, outcome = ChatDeleteOutcome.LOCAL_FAILED),
                    onChatDeleteHistory = { retries += 1 },
                )
            }
        }
        composeRule.onNodeWithTag("settings_chat_notice").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Chưa xóa được lịch sử trên máy. Thử lại nhé.").assertIsDisplayed()
        assertTrue(composeRule.onAllNodes(hasText("Đã xóa", substring = true)).fetchSemanticsNodes().isEmpty())
        composeRule.onNodeWithTag("settings_chat_delete_retry").performScrollTo().assertTextEquals("Thử lại").performClick()
        // Retry reopens the confirmation with the current scope; nothing is deleted until confirmed.
        assertEquals(0, retries)
        composeRule.onNodeWithText("Ứng dụng cũng sẽ yêu cầu máy chủ xóa lịch sử trò chuyện trực tuyến.").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_chat_delete_cancel").performClick()
        assertEquals(0, retries)
        composeRule.onNodeWithTag("settings_chat_delete_retry").performScrollTo().performClick()
        composeRule.onNodeWithTag("settings_chat_delete_confirm").performClick()
        assertEquals(1, retries)
    }
}

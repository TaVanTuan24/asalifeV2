package io.github.tavantuan24.asalife

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.test.core.app.ApplicationProvider
import io.github.tavantuan24.asalife.app.theme.AsaV2Theme
import io.github.tavantuan24.asalife.data.local.entity.ScheduleRuleEntity
import io.github.tavantuan24.asalife.data.remote.InterpretOutcome
import io.github.tavantuan24.asalife.data.remote.ScheduleInterpreter
import io.github.tavantuan24.asalife.domain.repository.MemoryScheduleRepository
import io.github.tavantuan24.asalife.domain.schedule.ScheduleCategory
import io.github.tavantuan24.asalife.domain.schedule.ScheduleInterval
import io.github.tavantuan24.asalife.domain.schedule.ScheduleWeekday
import io.github.tavantuan24.asalife.feature.schedule.ScheduleScreen
import io.github.tavantuan24.asalife.feature.schedule.ScheduleViewModel
import io.github.tavantuan24.asalife.fixtures.TestAsaLifeApplication
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = TestAsaLifeApplication::class, qualifiers = "w411dp-h891dp-mdpi")
class Wp4ScheduleUiTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @After
    fun tearDown() {
        RuntimeEnvironment.setFontScale(1f)
        runCatching { composeRule.activityRule.scenario.close() }
        ApplicationProvider.getApplicationContext<TestAsaLifeApplication>().deleteDatabaseDir()
    }

    @Test
    fun dayIsDefault_andWeekAndDayRemainUserSelectable() {
        runBlocking {
            val database = composeRule.wp4App().ownedContainer.database
            database.settingsDao().setScheduleView(composeRule.wp4UserId(), "Week")
        }
        composeRule.wp4OpenSchedule()
        composeRule.wp4IdleUntil("schedule_view_week")
        waitUntil { composeRule.onAllNodesWithTag("schedule_week_list").fetchSemanticsNodes().isNotEmpty() }
        composeRule.onNodeWithTag("schedule_view_week").assertIsSelected()
        composeRule.onNodeWithTag("schedule_view_day").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("schedule_view_day").assertIsSelected()
        composeRule.onNodeWithTag("schedule_day_list").assertIsDisplayed()
        composeRule.onNodeWithTag("tab_home").performClick()
        composeRule.wp4IdleUntil("home_greeting")
        composeRule.wp4OpenSchedule()
        composeRule.onNodeWithTag("schedule_view_day").assertIsSelected()
        composeRule.activityRule.scenario.recreate()
        composeRule.wp4IdleUntil("schedule_view_day")
        composeRule.onNodeWithTag("schedule_view_day").assertIsSelected()
    }

    @Test
    fun oneAddAction_keepsManualAvailableWithInterpretationOff() {
        composeRule.wp4OpenSchedule()
        composeRule.onAllNodesWithTag("schedule_add").assertCountEquals(1)
        composeRule.onNodeWithTag("schedule_add").performClick()
        composeRule.wp4IdleUntil("schedule_manual")
        composeRule.onAllNodesWithTag("schedule_phrase_method").assertCountEquals(0)
        composeRule.onNodeWithText("Nhập bằng câu cần kết nối máy chủ. Bạn vẫn có thể tự thêm lịch.").assertIsDisplayed()
        composeRule.onNodeWithTag("schedule_manual").performClick()
        composeRule.wp4IdleUntil("schedule_editor_title")
        composeRule.onNodeWithTag("schedule_editor_title").performTextReplacement("Học")
        composeRule.onNodeWithTag("schedule_save").performClick()
        composeRule.wp4IdleUntil("schedule_add")
        assertEquals("Học", composeRule.wp4Rules().single().title)
    }

    @Test
    fun manualEditor_errorsKeepDraft_andDirtyBackAsksBeforeDiscard() {
        composeRule.wp4OpenSchedule()
        composeRule.onNodeWithTag("schedule_add").performClick()
        composeRule.onNodeWithTag("schedule_manual").performClick()
        composeRule.wp4IdleUntil("schedule_editor_title")
        composeRule.onNodeWithTag("schedule_editor_title").performTextReplacement("Học tiếng Việt và English")
        composeRule.onNodeWithTag("schedule_editor_start").performTextReplacement("8:")
        composeRule.onNodeWithTag("schedule_save").performClick()
        composeRule.wp4IdleUntil("schedule_editor_error")
        runCatching { composeRule.onNodeWithTag("schedule_editor_error").performScrollTo() }
        composeRule.onNodeWithTag("schedule_editor_error").assertIsDisplayed()
        composeRule.onNodeWithText("Nhập giờ theo dạng 08:30.", useUnmergedTree = true).assertIsDisplayed()
        composeRule.wp4Live("schedule_editor_error")
        run {
            val value = composeRule.onNodeWithTag("schedule_editor_title").fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.EditableText].text
            assertEquals("Học tiếng Việt và English", value)
        }
        assertEquals(0, composeRule.wp4Rules().size)
        composeRule.onNodeWithTag("schedule_back").performClick()
        composeRule.wp4IdleUntil("schedule_keep_editing")
        composeRule.onNodeWithTag("schedule_keep_editing").performClick()
        run {
            val value = composeRule.onNodeWithTag("schedule_editor_title").fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.EditableText].text
            assertEquals("Học tiếng Việt và English", value)
        }
        showFailingSave()
        composeRule.wp4IdleUntil("schedule_save_error")
        composeRule.wp4Live("schedule_save_error")
        composeRule.onNodeWithText("Học").assertIsDisplayed()
    }

    @Test
    fun legacyRows_showDatesFullTimesAndWholeRuleDeleteConfirmation() {
        runBlocking {
            val database = composeRule.wp4App().ownedContainer.database
            val userId = composeRule.wp4UserId()
            database.scheduleDao().insert(ScheduleRuleEntity("late", userId, "Ca đêm", "WORK", ScheduleWeekday.SUNDAY.bit, 22 * 60 + 30, 2 * 60, null, "2026-11-01", 1L))
            database.scheduleDao().insert(ScheduleRuleEntity("dated", userId, "Khám sức khỏe", "HEALTH", 0, 9 * 60, 10 * 60, "2026-11-12", "", 2L))
        }
        composeRule.wp4OpenSchedule()
        composeRule.wp4IdleUntil("schedule_legacy_section")
        composeRule.onNodeWithTag("schedule_legacy_section").assertIsDisplayed()
        composeRule.onNodeWithTag("schedule_legacy_late").assertIsDisplayed()
        composeRule.onNodeWithText("qua ngày hôm sau").assertIsDisplayed()
        runCatching { composeRule.onNodeWithTag("schedule_legacy_dated").performScrollTo() }
        runCatching { composeRule.onNodeWithText("Chỉ ngày 12/11/2026", substring = true).performScrollTo() }
        composeRule.onNodeWithText("Chỉ ngày 12/11/2026", substring = true).assertIsDisplayed()
        composeRule.onNodeWithTag("schedule_legacy_dated").performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
        composeRule.wp4IdleUntil("schedule_delete")
        runCatching { composeRule.onNodeWithTag("schedule_legacy_date").performScrollTo() }
        composeRule.onNodeWithTag("schedule_legacy_date").assertIsDisplayed()
        composeRule.onNodeWithTag("schedule_delete").performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
        composeRule.wp4IdleUntil("schedule_delete_cancel")
        composeRule.onNodeWithTag("schedule_delete_cancel").performClick()
        assertEquals(setOf("late", "dated"), composeRule.wp4Rules().map { it.id }.toSet())
    }

    @Test
    @Config(sdk = [36], application = Wp4InterpretApplication::class, qualifiers = "w411dp-h891dp-mdpi")
    fun phraseConsent_exampleAndRetryNeverSendImplicitly() {
        val app = ApplicationProvider.getApplicationContext<Wp4InterpretApplication>()
        app.interpreter.calls = 0
        composeRule.wp4OpenSchedule()
        composeRule.onNodeWithTag("schedule_add").performClick()
        composeRule.wp4IdleUntil("schedule_phrase_method")
        composeRule.onNodeWithTag("schedule_phrase_method").performClick()
        composeRule.wp4IdleUntil("schedule_phrase")
        assertEquals(0, app.interpreter.calls)
        composeRule.onNodeWithTag("schedule_phrase").performTextReplacement("Học từ thứ Hai đến thứ Sáu, 08:30–11:30.")
        composeRule.onNodeWithTag("schedule_interpret").performClick()
        composeRule.wp4IdleUntil("schedule_phrase_consent")
        assertEquals(0, app.interpreter.calls)
        composeRule.onNodeWithTag("schedule_phrase_decline").performClick()
        composeRule.wp4IdleUntil("schedule_editor_title")
        assertEquals(0, app.interpreter.calls)
        composeRule.onNodeWithTag("schedule_back").performClick()
        composeRule.wp4IdleUntil("schedule_add")
        composeRule.onNodeWithTag("schedule_add").performClick()
        composeRule.onNodeWithTag("schedule_phrase_method").performClick()
        composeRule.onNodeWithTag("schedule_phrase").performTextReplacement("Học thứ Hai 08:30-09:30")
        composeRule.onNodeWithTag("schedule_interpret").performClick()
        composeRule.onNodeWithTag("schedule_phrase_allow").performClick()
        composeRule.wp4IdleUntil("schedule_confirm_add")
        assertEquals(1, app.interpreter.calls)
    }

    @Test
    @Config(sdk = [36], application = Wp4InterpretApplication::class, qualifiers = "w411dp-h891dp-mdpi")
    fun previewAmbiguityAndReplacement_requireSeparateConfirmation() {
        val app = ApplicationProvider.getApplicationContext<Wp4InterpretApplication>()
        app.interpreter.ambiguous = true
        runBlocking {
            val database = app.ownedContainer.database
            val userId = database.profileDao().findProfile()!!.id
            database.scheduleDao().insert(ScheduleRuleEntity("study-am", userId, "Học", "STUDY", 31, 8 * 60 + 30, 11 * 60 + 30, null, "", 1L))
        }
        composeRule.wp4OpenSchedule()
        composeRule.onNodeWithTag("schedule_add").performClick()
        composeRule.onNodeWithTag("schedule_phrase_method").performClick()
        composeRule.onNodeWithTag("schedule_phrase").performTextReplacement("Học thứ Tư 09:00-10:00")
        composeRule.onNodeWithTag("schedule_interpret").performClick()
        composeRule.onNodeWithTag("schedule_phrase_allow").performClick()
        composeRule.wp4IdleUntil("schedule_ambiguity_0")
        composeRule.onNodeWithTag("schedule_confirm_add").assertIsNotEnabled()
        composeRule.onNodeWithTag("schedule_ambiguity_0").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("schedule_confirm_add").assertIsEnabled()
        composeRule.onNodeWithTag("schedule_preview_start_0").performTextReplacement("9:")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("schedule_confirm_add").assertIsNotEnabled()
        composeRule.onNodeWithTag("schedule_preview_start_0").performTextReplacement("09:00")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("schedule_confirm_add").assertIsEnabled()
        composeRule.onNodeWithTag("schedule_replace_review").performClick()
        composeRule.wp4IdleUntil("schedule_replace_cancel")
        composeRule.onNodeWithTag("schedule_replace_cancel").performClick()
        assertTrue(composeRule.wp4Rules().any { it.id == "study-am" })
        composeRule.onNodeWithTag("schedule_confirm_add").performClick()
        composeRule.wp4IdleUntil("schedule_add")
        assertTrue(composeRule.wp4Rules().any { it.id == "study-am" })
        assertTrue(composeRule.wp4Rules().size >= 2)
    }

    @Test
    @Config(sdk = [36], application = Wp4InterpretApplication::class, qualifiers = "w411dp-h891dp-mdpi")
    fun previewInvalidTime_staysBlockedAfterRecreate() {
        composeRule.wp4OpenSchedule()
        composeRule.onNodeWithTag("schedule_add").performClick()
        composeRule.onNodeWithTag("schedule_phrase_method").performClick()
        composeRule.onNodeWithTag("schedule_phrase").performTextReplacement("Học thứ Tư 09:00-10:00")
        composeRule.onNodeWithTag("schedule_interpret").performClick()
        composeRule.onNodeWithTag("schedule_phrase_allow").performClick()
        composeRule.wp4IdleUntil("schedule_preview_start_0")
        composeRule.onNodeWithTag("schedule_confirm_add").assertIsEnabled()
        composeRule.onNodeWithTag("schedule_preview_start_0").performTextReplacement("9:")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("schedule_confirm_add").assertIsNotEnabled()
        composeRule.activityRule.scenario.recreate()
        composeRule.wp4IdleUntil("schedule_preview_start_0")
        // The half-typed time comes back, so Lưu must stay off instead of sending the old valid time.
        composeRule.onNodeWithTag("schedule_preview_start_0").assertTextContains("9:")
        composeRule.onNodeWithTag("schedule_confirm_add").assertIsNotEnabled()
    }

    @Test
    fun calendarChoices_haveChecksRolesAnd48DpNonoverlappingTargets() {
        composeRule.wp4OpenSchedule()
        composeRule.onNodeWithTag("schedule_add").performClick()
        composeRule.onNodeWithTag("schedule_manual").performClick()
        composeRule.wp4IdleUntil("schedule_save")
        listOf("schedule_save", "schedule_back", "schedule_category_STUDY").forEach { composeRule.wp4Complete(it) }
        composeRule.onNodeWithTag("schedule_back").performClick()
        composeRule.wp4IdleUntil("schedule_view_day")
        composeRule.wp4Complete("schedule_view_day")
        composeRule.wp4Complete("schedule_view_week")
        composeRule.wp4Complete("schedule_day_MONDAY")
        val day = composeRule.onNodeWithTag("schedule_view_day").getUnclippedBoundsInRoot()
        val week = composeRule.onNodeWithTag("schedule_view_week").getUnclippedBoundsInRoot()
        val overlap = day.left < week.right - 1.dp && week.left < day.right - 1.dp && day.top < week.bottom - 1.dp && week.top < day.bottom - 1.dp
        assertFalse(overlap)
        composeRule.onNodeWithTag("schedule_view_day").assertIsSelected()
        composeRule.wp4Complete("schedule_add")
    }

    @Test
    fun calendarAtFontScales_keepsActionsAndErrorsReachable() {
        listOf(360, 411).forEach { width ->
            listOf(1f, 1.3f, 1.6f, 2f).forEach { scale ->
                RuntimeEnvironment.setQualifiers("w" + width + "dp-h800dp-mdpi")
                RuntimeEnvironment.setFontScale(scale)
                composeRule.activityRule.scenario.recreate()
                composeRule.wp4OpenSchedule()
                composeRule.onNodeWithTag("schedule_add").performClick()
                composeRule.onNodeWithTag("schedule_manual").performClick()
                composeRule.wp4IdleUntil("schedule_editor_title")
                composeRule.onNodeWithTag("schedule_editor_title").performTextReplacement("Học tiếng Việt và English")
                composeRule.onNodeWithTag("schedule_editor_start").performTextReplacement("8:")
                composeRule.onNodeWithTag("schedule_save").performClick()
                composeRule.wp4IdleUntil("schedule_editor_error")
                composeRule.wp4Complete("schedule_save", minHeight = 48.dp)
                runCatching { composeRule.onNodeWithTag("schedule_editor_error").performScrollTo() }
                composeRule.onNodeWithTag("schedule_editor_error").assertIsDisplayed()
                composeRule.wp4Complete("schedule_editor_error", minHeight = 24.dp, minWidth = 48.dp)
            }
        }
    }

    @Test
    fun talkBackOrderAndRecreation_keepDayHeadingsDraftAndSelection() {
        composeRule.wp4OpenSchedule()
        composeRule.onNodeWithTag("schedule_view_week").performClick()
        composeRule.wp4IdleUntil("schedule_day_MONDAY")
        val monday = composeRule.onNodeWithTag("schedule_day_MONDAY").fetchSemanticsNode().positionInRoot.y
        val sunday = composeRule.onNodeWithTag("schedule_day_SUNDAY").fetchSemanticsNode().positionInRoot.y
        assertTrue(monday < sunday)
        composeRule.onNodeWithTag("schedule_view_day").performClick()
        composeRule.onNodeWithTag("schedule_day_WEDNESDAY").performClick()
        composeRule.onNodeWithTag("schedule_add").performClick()
        composeRule.onNodeWithTag("schedule_manual").performClick()
        composeRule.onNodeWithTag("schedule_editor_title").performTextReplacement("Nháp giữ")
        composeRule.activityRule.scenario.recreate()
        composeRule.wp4IdleUntil("schedule_editor_title")
        composeRule.onNodeWithText("Nháp giữ").assertIsDisplayed()
        composeRule.onNodeWithTag("schedule_back").performClick()
        composeRule.onNodeWithTag("schedule_discard").performClick()
        composeRule.wp4IdleUntil("schedule_day_WEDNESDAY")
        composeRule.onNodeWithTag("schedule_day_WEDNESDAY").assertIsSelected()
    }

    private fun showFailingSave() {
        val repo = MemoryScheduleRepository()
        repo.failNext = true
        val holder = arrayOfNulls<ScheduleViewModel>(1)
        composeRule.activity.setContent {
            val viewModel = viewModel {
                ScheduleViewModel(
                    userId = { "user" },
                    repository = repo,
                    interpreter = object : ScheduleInterpreter {
                        override suspend fun interpret(text: String) = InterpretOutcome.Failed("offline")
                    },
                    time = composeRule.wp4App().controlledTime,
                )
            }
            holder[0] = viewModel
            val state by viewModel.state.collectAsState()
            AsaV2Theme {
                ScheduleScreen(
                    state = state,
                    onBack = {},
                    onBeginAdd = viewModel::beginAdd,
                    onBeginEdit = viewModel::beginEdit,
                    onEdit = viewModel::edit,
                    onDismissEditor = viewModel::dismissEditor,
                    onSaveEditor = viewModel::saveEditor,
                    onDelete = viewModel::delete,
                    onOpenAi = {},
                    onCloseAi = {},
                    onPhrase = {},
                    onInterpret = {},
                    onEditPreview = { _, _ -> },
                    onCancelPreview = {},
                    onConfirmPreview = {},
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        composeRule.waitForIdle()
        holder[0]!!.beginAdd()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("schedule_editor_title").performTextReplacement("Học")
        composeRule.onNodeWithTag("schedule_save").performClick()
        composeRule.waitForIdle()
    }

    private fun waitUntil(block: () -> Boolean) {
        val deadline = System.nanoTime() + 10_000_000_000L
        while (System.nanoTime() < deadline) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper(50, java.util.concurrent.TimeUnit.MILLISECONDS)
            composeRule.waitForIdle()
            if (block()) return
        }
        error("condition not met")
    }
}

class Wp4InterpretApplication : TestAsaLifeApplication() {
    override val scheduleInterpretationAvailable: Boolean = true
    val interpreter = UiCountingInterpreter()
    override fun scheduleInterpreterOverride() = interpreter
}

class UiCountingInterpreter : ScheduleInterpreter {
    var calls: Int = 0
    var ambiguous: Boolean = false
    override suspend fun interpret(text: String): InterpretOutcome {
        calls += 1
        return InterpretOutcome.Draft(
            listOf(
                ScheduleInterval(
                    id = "incoming",
                    title = "Học",
                    category = ScheduleCategory.STUDY,
                    weekdaysMask = ScheduleWeekday.WEDNESDAY.bit,
                    startMinute = 9 * 60,
                    endMinute = 10 * 60,
                    ambiguous = ambiguous,
                ),
            ),
            null,
        )
    }
}

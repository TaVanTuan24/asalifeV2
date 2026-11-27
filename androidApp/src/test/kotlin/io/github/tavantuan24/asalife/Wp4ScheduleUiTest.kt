package io.github.tavantuan24.asalife

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import kotlin.test.assertFailsWith
import androidx.compose.ui.platform.testTag
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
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
        RuntimeEnvironment.setQualifiers("w411dp-h891dp-mdpi")
        runCatching { composeRule.activityRule.scenario.close() }
        ApplicationProvider.getApplicationContext<TestAsaLifeApplication>().deleteDatabaseDir()
    }

    @Test
    fun schedule_showsGrid_andOneAddButton() {
        composeRule.wp4OpenSchedule()
        composeRule.wp4IdleUntil("schedule_grid")
        composeRule.onNodeWithTag("schedule_add").assertExists()
        composeRule.onAllNodesWithTag("schedule_ai_fill").assertCountEquals(0)
        composeRule.onAllNodesWithTag("schedule_add_manual").assertCountEquals(0)
        composeRule.onAllNodesWithTag("schedule_view_day").assertCountEquals(0)
        composeRule.onAllNodesWithTag("schedule_view_week").assertCountEquals(0)
    }

    @Test
    fun addButton_serverUnavailable_opensManualEditorAndSaves() {
        composeRule.wp4OpenSchedule()
        composeRule.wp4IdleUntil("schedule_add")
        composeRule.onNodeWithTag("schedule_add").performClick()
        composeRule.wp4IdleUntil("schedule_editor_title")
        composeRule.onNodeWithTag("schedule_editor_title").performTextReplacement("Học")
        composeRule.onNodeWithTag("schedule_save").performClick()
        composeRule.wp4IdleUntil("schedule_add")
        assertEquals("Học", composeRule.wp4Rules().single().title)
    }

    @Test
    fun dialChoice_survivesClosingThePicker_withoutAConfirmTap() {
        composeRule.wp4OpenSchedule()
        composeRule.wp4IdleUntil("schedule_add")
        composeRule.onNodeWithTag("schedule_add").performClick()
        composeRule.wp4IdleUntil("schedule_editor_title")
        composeRule.onNodeWithTag("schedule_editor_title").performTextReplacement("Đọc")
        composeRule.onNodeWithTag("schedule_editor_start").performScrollTo().performClick()
        composeRule.wp4IdleUntil("alarm_time_dial")
        composeRule.onAllNodesWithTag("alarm_time_dial_confirm").assertCountEquals(0)
        // Material's clock face labels each hour by content description on the clickable's child.
        composeRule.onNode(
            androidx.compose.ui.test.hasClickAction() and androidx.compose.ui.test.hasAnyChild(androidx.compose.ui.test.hasContentDescription("10 hours")),
            useUnmergedTree = true,
        ).performClick()
        composeRule.waitForIdle()
        // Tapping the field again closes the picker; the dial's hour must already be in the draft.
        composeRule.onNodeWithTag("schedule_editor_start").performScrollTo().performClick()
        composeRule.onNodeWithTag("schedule_save").performClick()
        composeRule.wp4IdleUntil("schedule_add")
        assertEquals(10, composeRule.wp4Rules().single().startMinute / 60)
    }

    @Test
    fun weekendRule_appearsOnTheGrid() {
        runBlocking {
            composeRule.wp4App().ownedContainer.database.scheduleDao().insert(
                ScheduleRuleEntity("sat", composeRule.wp4UserId(), "Bơi", "HEALTH", ScheduleWeekday.SATURDAY.bit, 8 * 60, 9 * 60, null, "", 1L),
            )
        }
        composeRule.wp4OpenSchedule()
        // The grid shell is composed before Room emits, so wait for the block itself.
        composeRule.wp4IdleUntil("schedule_event_sat_SATURDAY")
        composeRule.onNodeWithTag("schedule_event_sat_SATURDAY").assertExists()
        composeRule.onAllNodesWithTag("schedule_legacy_sat").assertCountEquals(0)
    }

    @Test
    fun adjacentShortRules_haveDistinctReachableEditActions() {
        insertRules(
            ScheduleWeekday.MONDAY.bit to Triple("water", "Uống nước", 8 * 60 to 8 * 60 + 15),
            ScheduleWeekday.MONDAY.bit to Triple("stretch", "Vươn vai", 8 * 60 + 15 to 8 * 60 + 30),
        )
        val before = composeRule.wp4Rules().map { listOf(it.id, it.startMinute, it.endMinute, it.weekdaysMask) }.sortedBy { it[0].toString() }
        composeRule.wp4OpenSchedule()
        composeRule.wp4IdleUntil("schedule_event_stretch_MONDAY")
        // Drawn 14dp apart: the earlier box may not reach into the later one, so 08:00-08:15 has no
        // grid tap; 08:15-08:30 has free time below it and keeps a full 48dp grid target.
        val water = composeRule.onNodeWithTag("schedule_event_water_MONDAY").getUnclippedBoundsInRoot()
        val stretch = composeRule.onNodeWithTag("schedule_event_stretch_MONDAY").getUnclippedBoundsInRoot()
        assertTrue(water.bottom <= stretch.top + 0.5.dp, "grid boxes overlap: $water / $stretch")
        assertFalse(onClickOf("schedule_event_water_MONDAY"))
        assertTrue(onClickOf("schedule_event_stretch_MONDAY"))
        // The grid opens at the current hour, so 08:15 may sit above the viewport; check its box, not its visibility.
        assertTrue(stretch.bottom - stretch.top >= 47.dp && stretch.right - stretch.left >= 47.dp, "stretch target $stretch")
        showRule("stretch")
        composeRule.wp4NoOverlap(listOf("schedule_rule_water", "schedule_rule_stretch"))
        listOf("water" to "Uống nước", "stretch" to "Vươn vai").forEach { (id, title) ->
            showRule(id)
            composeRule.wp4Operational("schedule_rule_$id")
            composeRule.onNodeWithTag("schedule_rule_$id").assertTextContains(title, substring = true)
            composeRule.onNodeWithTag("schedule_rule_$id").performScrollTo().performClick()
            composeRule.wp4IdleUntil("schedule_editor_title")
            composeRule.onNodeWithTag("schedule_editor_title").assertTextContains(title)
            composeRule.activity.onBackPressedDispatcher.onBackPressed()
            composeRule.wp4IdleUntil("schedule_list")
        }
        val after = composeRule.wp4Rules().map { listOf(it.id, it.startMinute, it.endMinute, it.weekdaysMask) }.sortedBy { it[0].toString() }
        assertEquals(before, after)
    }

    @Test
    fun allWeeklyRules_areAvailableAsOrdered48DpListActions_at200Percent() {
        RuntimeEnvironment.setQualifiers("w360dp-h800dp-mdpi")
        RuntimeEnvironment.setFontScale(2f)
        composeRule.activityRule.scenario.recreate()
        insertRules(
            ScheduleWeekday.SUNDAY.bit to Triple("sun", "Dọn phòng", 9 * 60 to 10 * 60),
            ScheduleWeekday.SATURDAY.bit to Triple("sat", "Bơi", 8 * 60 to 9 * 60),
            ScheduleWeekday.FRIDAY.bit to Triple("fri", "Họp nhóm", 14 * 60 to 15 * 60),
            ScheduleWeekday.THURSDAY.bit to Triple("thu", "Chạy bộ", 18 * 60 to 19 * 60),
            ScheduleWeekday.WEDNESDAY.bit to Triple("wed", "Đọc sách", 20 * 60 to 21 * 60),
            (ScheduleWeekday.MONDAY.bit or ScheduleWeekday.TUESDAY.bit) to Triple("lane1", "Học Toán", 8 * 60 to 10 * 60),
            ScheduleWeekday.MONDAY.bit to Triple("lane2", "Học Văn", 8 * 60 + 30 to 9 * 60 + 30),
            ScheduleWeekday.MONDAY.bit to Triple("lane3", "Ăn sáng", 9 * 60 to 9 * 60 + 15),
        )
        composeRule.wp4OpenSchedule()
        composeRule.wp4IdleUntil("schedule_event_sun_SUNDAY")
        // Overlapping lanes are too narrow to be grid taps at 360dp; only the list opens them.
        listOf("lane1", "lane2", "lane3").forEach { id -> assertFalse(onClickOf("schedule_event_${id}_MONDAY"), id) }
        showRule("sun")
        val ordered = listOf("lane1", "lane2", "lane3", "wed", "thu", "fri", "sat", "sun")
        ordered.forEach { id ->
            showRule(id)
            composeRule.wp4Operational("schedule_rule_$id")
        }
        // Rows sit in reading order: first day, then start time.
        ordered.zipWithNext().forEach { (a, b) ->
            composeRule.onNodeWithTag("schedule_rule_$a").performScrollTo()
            val upper = composeRule.onNodeWithTag("schedule_rule_$a").getUnclippedBoundsInRoot()
            val lower = composeRule.onNodeWithTag("schedule_rule_$b").getUnclippedBoundsInRoot()
            assertTrue(upper.bottom <= lower.top + 0.5.dp, "$a before $b")
        }
        composeRule.onNodeWithTag("schedule_rule_lane3").performScrollTo().performClick()
        composeRule.wp4IdleUntil("schedule_editor_title")
        composeRule.onNodeWithTag("schedule_editor_title").assertTextContains("Ăn sáng")
    }

    private fun onClickOf(tag: String): Boolean =
        composeRule.onNodeWithTag(tag).fetchSemanticsNode().config.contains(SemanticsActions.OnClick)

    /** The weekly list is a lazy item below the 07–22 grid; scroll to it the way a reader would. */
    private fun showRule(id: String) {
        composeRule.onNodeWithTag("schedule_list").performScrollToNode(hasTestTag("schedule_rule_$id"))
        composeRule.waitForIdle()
    }

    private fun insertRules(vararg rules: Pair<Int, Triple<String, String, Pair<Int, Int>>>) {
        runBlocking {
            val dao = composeRule.wp4App().ownedContainer.database.scheduleDao()
            val user = composeRule.wp4UserId()
            rules.forEach { (mask, rule) ->
                val (id, title, span) = rule
                dao.insert(ScheduleRuleEntity(id, user, title, "STUDY", mask, span.first, span.second, null, "", 1L))
            }
        }
    }

    @Test
    fun manualEditor_errorsKeepDraft_andDirtyBackAsksBeforeDiscard() {
        composeRule.wp4OpenSchedule()
        composeRule.onNodeWithTag("schedule_add").performClick()
        composeRule.wp4IdleUntil("schedule_editor_title")
        composeRule.onNodeWithTag("schedule_editor_title").performTextReplacement("Học tiếng Việt và English")
        composeRule.typeScheduleStart("8", "")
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
        composeRule.wp4ScrollScheduleTo("schedule_legacy_section")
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
        composeRule.onNodeWithTag("schedule_phrase").performTextReplacement("Học thứ Tư 09:00-10:00")
        composeRule.onNodeWithTag("schedule_interpret").performClick()
        composeRule.onNodeWithTag("schedule_phrase_allow").performClick()
        composeRule.wp4IdleUntil("schedule_ambiguity_0")
        composeRule.onNodeWithTag("schedule_confirm_add").assertIsNotEnabled()
        composeRule.onNodeWithTag("schedule_ambiguity_0").performScrollTo().performClick()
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
        composeRule.wp4IdleUntil("schedule_save")
        listOf("schedule_save", "schedule_back", "schedule_category_STUDY").forEach { composeRule.wp4Complete(it) }
        composeRule.onNodeWithTag("schedule_back").performClick()
        composeRule.wp4IdleUntil("schedule_add")
        composeRule.wp4Complete("schedule_add")
        val add = composeRule.onNodeWithTag("schedule_add").getUnclippedBoundsInRoot()
        assertTrue(add.bottom - add.top >= 48.dp && add.right - add.left >= 48.dp)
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
                composeRule.wp4IdleUntil("schedule_editor_title")
                composeRule.onNodeWithTag("schedule_editor_title").performTextReplacement("Học tiếng Việt và English")
                composeRule.typeScheduleStart("8", "")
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
    fun talkBackOrderAndRecreation_keepDayHeadingsAndDraft() {
        composeRule.wp4OpenSchedule()
        composeRule.wp4IdleUntil("schedule_grid_header_MONDAY")
        val monday = composeRule.onNodeWithTag("schedule_grid_header_MONDAY").fetchSemanticsNode().positionInRoot.x
        val friday = composeRule.onNodeWithTag("schedule_grid_header_FRIDAY").fetchSemanticsNode().positionInRoot.x
        assertTrue(monday < friday)
        composeRule.onNodeWithTag("schedule_add").performClick()
        composeRule.onNodeWithTag("schedule_editor_title").performTextReplacement("Nháp giữ")
        composeRule.activityRule.scenario.recreate()
        composeRule.wp4IdleUntil("schedule_editor_title")
        composeRule.onNodeWithText("Nháp giữ").assertIsDisplayed()
        composeRule.onNodeWithTag("schedule_back").performClick()
        composeRule.onNodeWithTag("schedule_discard").performClick()
        composeRule.wp4IdleUntil("schedule_grid")
    }

    @Test
    fun operationalLabels_haveNoOverflow_at200PercentAnd411Ime() {
        listOf(
            "w360dp-h640dp-mdpi" to 0,
            "w411dp-h891dp-mdpi" to 0,
            "w411dp-h891dp-mdpi" to 280,
            "w640dp-h360dp-land-mdpi" to 0,
        ).forEach { (qualifiers, imePx) ->
            RuntimeEnvironment.setQualifiers(qualifiers)
            RuntimeEnvironment.setFontScale(2f)
            composeRule.activityRule.scenario.recreate()
            composeRule.wp4OpenSchedule()
            listOf("planner_schedule", "planner_alarms", "schedule_add").forEach { composeRule.wp4Operational(it) }
            composeRule.wp4NoOverlap(listOf("planner_schedule", "planner_alarms"))
            composeRule.onNodeWithTag("schedule_add").performClick()
            composeRule.wp4IdleUntil("schedule_save")
            if (imePx > 0) composeRule.wp4ShowIme(imePx)
            listOf("schedule_save", "schedule_back").forEach { composeRule.wp4Operational(it) }
            listOf("schedule_editor_start", "schedule_editor_end").forEach { composeRule.wp4Operational(it) }
            composeRule.wp4Operational("schedule_weekday_preset")
            ScheduleCategory.entries.forEach { category ->
                composeRule.wp4Operational("schedule_category_" + category.name)
            }
            composeRule.wp4NoOverlap(listOf("schedule_editor_start", "schedule_editor_end"))
            if (imePx > 0) {
                composeRule.wp4AboveIme("schedule_save", imePx)
                composeRule.wp4AboveIme("schedule_back", imePx)
            }
            ScheduleWeekday.entries.forEach { day -> composeRule.wp4Operational("schedule_weekday_" + day.name) }
            // Each picker, in both modes, is fully usable after scrolling to it. Semantic clicks: a touch in the
            // short landscape scaffold scrolls it instead of pressing the chip.
            listOf("schedule_editor_start", "schedule_editor_end").forEach { field ->
                composeRule.wp4Operational(field)
                composeRule.onNodeWithTag(field).performSemanticsAction(SemanticsActions.OnClick)
                composeRule.wp4IdleUntil("schedule_time_picker")
                composeRule.wp4Operational("alarm_time_numeric_mode")
                composeRule.onNodeWithTag("alarm_time_numeric_mode").performSemanticsAction(SemanticsActions.OnClick)
                composeRule.wp4IdleUntil("alarm_hour_input")
                listOf("alarm_time_dial_mode", "alarm_hour_input", "alarm_minute_input").forEach { composeRule.wp4Operational(it) }
                composeRule.onNodeWithTag("alarm_time_dial_mode").performSemanticsAction(SemanticsActions.OnClick)
                runCatching { composeRule.wp4IdleUntil("alarm_time_dial") }.onFailure {
                    val chips = composeRule.onAllNodesWithTag("alarm_time_dial_mode").fetchSemanticsNodes().map { n -> n.config }
                    throw AssertionError("dial did not open for $field at $qualifiers ime=$imePx: $chips", it)
                }
                composeRule.wp4Operational("alarm_time_numeric_mode")
                composeRule.onNodeWithTag("alarm_time_dial").performScrollTo()
                composeRule.waitForIdle()
                val dial = composeRule.onNodeWithTag("alarm_time_dial").getUnclippedBoundsInRoot()
                val shown = composeRule.onNodeWithTag("alarm_time_dial").getBoundsInRoot()
                val body = composeRule.onNodeWithTag("editor_body_scroll").getBoundsInRoot()
                if (shown.height + 1.dp >= dial.height) {
                    composeRule.wp4Complete("alarm_time_dial", scroll = false)
                } else {
                    // Known issue (docs/KNOWN_ISSUES.md): at 360dp/200% the dial is taller than the body, so it is
                    // scrolled through, never whole. 200% opens in numeric mode, which fits (checked above).
                    assertTrue(dial.height > body.height + 1.dp, "dial $dial is cut although the body $body could hold it at $qualifiers")
                    assertTrue(shown.height + 1.dp >= body.height, "dial does not fill the body at $qualifiers")
                }
                composeRule.wp4Operational(field)
                composeRule.onNodeWithTag(field).performSemanticsAction(SemanticsActions.OnClick)
                composeRule.waitUntil(10_000) { composeRule.onAllNodesWithTag("schedule_time_picker").fetchSemanticsNodes().isEmpty() }
            }
        }
    }

    @Test
    fun labelFits_rejectsTextOutsideOrUnderAPinnedBar() {
        composeRule.activity.setContent {
            AsaV2Theme {
                Column {
                    Box(Modifier.size(160.dp, 48.dp).testTag("probe_fits")) { Text("Lưu") }
                    Box(Modifier.size(160.dp, 48.dp).testTag("probe_offset")) { Text("Lưu", Modifier.offset(y = 40.dp)) }
                    Box(Modifier.size(160.dp, 48.dp)) {
                        Box(Modifier.size(160.dp, 48.dp).testTag("probe_covered")) { Text("Lưu") }
                        Box(Modifier.size(160.dp, 24.dp).testTag("time_actions"))
                    }
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.wp4LabelFits("probe_fits")
        val offset = assertFailsWith<AssertionError> { composeRule.wp4LabelFits("probe_offset") }
        assertTrue(offset.message.orEmpty().contains("outside the visible control"), offset.message)
        val covered = assertFailsWith<AssertionError> { composeRule.wp4LabelFits("probe_covered") }
        assertTrue(covered.message.orEmpty().contains("under the pinned time_actions"), covered.message)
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

/** Opens the start-time picker in number mode and types hour and minute, the way a TalkBack user would. */
private fun androidx.compose.ui.test.junit4.AndroidComposeTestRule<androidx.test.ext.junit.rules.ActivityScenarioRule<MainActivity>, MainActivity>.typeScheduleStart(hour: String, minute: String) {
    onNodeWithTag("schedule_editor_start").performScrollTo().performClick()
    wp4IdleUntil("alarm_time_numeric_mode")
    onNodeWithTag("alarm_time_numeric_mode").performScrollTo().performClick()
    wp4IdleUntil("alarm_hour_input")
    onNodeWithTag("alarm_hour_input").performScrollTo().performTextReplacement(hour)
    onNodeWithTag("alarm_minute_input").performScrollTo().performTextReplacement(minute)
}

package io.github.tavantuan24.asalife.fixtures

import android.graphics.BitmapFactory
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.dp
import kotlin.test.assertTrue
import androidx.test.ext.junit.rules.ActivityScenarioRule
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.tavantuan24.asalife.MainActivity
import io.github.tavantuan24.asalife.wp4Operational
import io.github.tavantuan24.asalife.app.AppTab
import io.github.tavantuan24.asalife.app.AsaBottomBar
import io.github.tavantuan24.asalife.app.theme.AsaV2Theme
import io.github.tavantuan24.asalife.domain.schedule.ScheduleCategory
import io.github.tavantuan24.asalife.domain.schedule.ScheduleInterval
import io.github.tavantuan24.asalife.domain.schedule.ScheduleWeekday
import io.github.tavantuan24.asalife.feature.alarm.AlarmPage
import io.github.tavantuan24.asalife.feature.alarm.AlarmRowUi
import io.github.tavantuan24.asalife.feature.alarm.AlarmTimeInput
import io.github.tavantuan24.asalife.feature.alarm.AlarmsUiState
import io.github.tavantuan24.asalife.feature.alarm.RingingUiState
import io.github.tavantuan24.asalife.feature.schedule.ScheduleEditor
import io.github.tavantuan24.asalife.feature.schedule.SchedulePreview
import io.github.tavantuan24.asalife.feature.schedule.ScheduleUiState
import io.github.tavantuan24.asalife.platform.AlarmPermissionSnapshot
import java.io.File
import java.util.Locale
import kotlin.test.assertEquals
import org.robolectric.RuntimeEnvironment

fun AndroidComposeTestRule<ActivityScenarioRule<MainActivity>, MainActivity>.captureWp4(
    viewport: Wp3Viewport,
    dark: Boolean,
    fontScale: Float,
    specimen: String,
    anchor: String,
    scrollTo: String? = null,
    useSystemFont: Boolean = false,
    showBar: Boolean = true,
    ime: Boolean = false,
    beforeCapture: (() -> Unit)? = null,
    operationalTags: List<String> = emptyList(),
    content: @Composable () -> Unit,
) {
    Locale.setDefault(Locale.forLanguageTag("vi-VN"))
    val night = if (dark) "-night" else ""
    RuntimeEnvironment.setQualifiers("w" + viewport.widthDp + "dp-h" + viewport.heightDp + "dp" + night + "-mdpi")
    RuntimeEnvironment.setFontScale(fontScale)
    activity.setContent {
        key(dark, fontScale, viewport, specimen, anchor, ime, useSystemFont) {
            AsaV2Theme(darkTheme = dark, useSystemFont = useSystemFont) {
                Surface(color = MaterialTheme.colorScheme.background) {
                    Column(Modifier.size(viewport.widthDp.dp, viewport.heightDp.dp).testTag("wp4_sample")) {
                        Box(Modifier.weight(1f).fillMaxWidth().padding(top = if (showBar) 24.dp else 0.dp).testTag("wp4_content")) {
                            content()
                        }
                        if (showBar) {
                            AsaBottomBar(selected = AppTab.Planner, onSelect = {})
                            Box(Modifier.fillMaxWidth().padding(bottom = 24.dp))
                        }
                        if (ime) {
                            Box(Modifier.fillMaxWidth().height(280.dp).testTag("wp4_ime"))
                        }
                    }
                }
            }
        }
    }
    waitForIdle()
    beforeCapture?.invoke()
    waitForIdle()
    if (scrollTo == null) {
        onNodeWithTag("wp4_sample").assertIsDisplayed()
        storeWp4(viewport, dark, fontScale, specimen, anchor)
    } else if (wp4FullyInside(scrollTo)) {
        storeWp4(viewport, dark, fontScale, specimen, anchor)
    } else {
        if (anchor == "top") storeWp4(viewport, dark, fontScale, specimen, "top")
        revealWp4(scrollTo)
        waitForIdle()
        storeWp4(viewport, dark, fontScale, specimen, if (anchor == "top") "action" else anchor)
    }
    if (operationalTags.isNotEmpty()) {
        operationalTags.forEach { tag -> wp4Operational(tag) }
        if (ime) {
            val imeTop = onNodeWithTag("wp4_ime").getBoundsInRoot().top
            operationalTags.forEach { tag ->
                val bottom = onNodeWithTag(tag).getBoundsInRoot().bottom
                assertTrue(bottom <= imeTop + 1.dp, tag + " is under the keyboard")
            }
        }
    }
    RuntimeEnvironment.setFontScale(1f)
}

private fun AndroidComposeTestRule<ActivityScenarioRule<MainActivity>, MainActivity>.storeWp4(
    viewport: Wp3Viewport,
    dark: Boolean,
    fontScale: Float,
    specimen: String,
    anchor: String,
) {
    val theme = if (dark) "dark" else "light"
    val scale = if (fontScale >= 1.5f) "200" else "100"
    val name = "wp4_" + specimen + "_" + viewport.widthDp + "x" + viewport.heightDp + "_" + theme + "_fs" + scale + "_" + anchor + ".png"
    val path = "src/test/screenshots/" + name
    onNodeWithTag("wp4_sample").captureRoboImage(path)
    val bitmap = BitmapFactory.decodeFile(File(path).absolutePath)
    assertEquals(viewport.widthDp, bitmap.width)
    assertEquals(viewport.heightDp, bitmap.height)
}

fun AndroidComposeTestRule<ActivityScenarioRule<MainActivity>, MainActivity>.revealWp4(tag: String) {
    val matcher = hasTestTag(tag)
    repeat(4) {
        if (wp4FullyInside(tag)) return
        runCatching { onNode(matcher).performScrollTo() }
        waitForIdle()
        if (wp4FullyInside(tag)) return
        if (onAllNodes(hasTestTag("alarm_list")).fetchSemanticsNodes().isNotEmpty()) {
            runCatching { onNodeWithTag("alarm_list").performScrollToNode(matcher) }
            waitForIdle()
        }
        if (wp4FullyInside(tag)) return
        if (onAllNodes(hasTestTag("schedule_list")).fetchSemanticsNodes().isNotEmpty()) {
            runCatching { onNodeWithTag("schedule_list").performScrollToNode(matcher) }
            waitForIdle()
        }
        if (wp4FullyInside(tag)) return
        // performScrollTo counts the list's content padding as visible, so a node can stop behind the action bar.
        val hidden = wp4HiddenBehindActions(tag)
        if (hidden > 0f) {
            val scroller = onAllNodes(hasScrollAction() and hasAnyDescendant(matcher))
            if (scroller.fetchSemanticsNodes().isNotEmpty()) {
                runCatching { scroller.onLast().performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, hidden + 8f) } }
                waitForIdle()
            }
        }
        if (wp4FullyInside(tag)) return
        if (onAllNodes(hasTestTag("time_screen_scroll")).fetchSemanticsNodes().isNotEmpty()) {
            runCatching {
                onNodeWithTag("time_screen_scroll").performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, 240f) }
            }
            waitForIdle()
        }
    }
    assertTrue(wp4FullyInside(tag), tag + " is clipped inside wp4_content")
}

private fun AndroidComposeTestRule<ActivityScenarioRule<MainActivity>, MainActivity>.wp4FullyInside(tag: String): Boolean {
    val node = runCatching { onNode(hasTestTag(tag)) }.getOrNull() ?: return false
    val clipped = runCatching { node.getBoundsInRoot() }.getOrNull() ?: return false
    val full = runCatching { node.getUnclippedBoundsInRoot() }.getOrNull() ?: return false
    val viewport = runCatching { onNodeWithTag("wp4_content").getBoundsInRoot() }.getOrNull() ?: return false
    val slack = 1.dp
    val widthGap = kotlin.math.abs((full.right - full.left).value - (clipped.right - clipped.left).value)
    val heightGap = kotlin.math.abs((full.bottom - full.top).value - (clipped.bottom - clipped.top).value)
    return wp4HiddenBehindActions(tag) <= slack.value &&
        widthGap <= slack.value && heightGap <= slack.value &&
        clipped.right > clipped.left && clipped.bottom > clipped.top &&
        clipped.left >= viewport.left - slack &&
        clipped.top >= viewport.top - slack &&
        clipped.right <= viewport.right + slack &&
        clipped.bottom <= viewport.bottom + slack
}

/** Pixels (dp) of [tag] covered by the TimeScreenScaffold action bar drawn over the list; 0 when clear. */
private fun AndroidComposeTestRule<ActivityScenarioRule<MainActivity>, MainActivity>.wp4HiddenBehindActions(tag: String): Float {
    if (onAllNodes(hasTestTag("time_actions")).fetchSemanticsNodes().isEmpty()) return 0f
    val node = runCatching { onNode(hasTestTag(tag)).getBoundsInRoot() }.getOrNull() ?: return 0f
    val bar = runCatching { onNodeWithTag("time_actions").getBoundsInRoot() }.getOrNull() ?: return 0f
    if (tag == "time_actions" || onAllNodes(hasTestTag(tag) and hasAnyAncestor(hasTestTag("time_actions"))).fetchSemanticsNodes().isNotEmpty()) return 0f
    return (node.bottom - bar.top).value.coerceAtLeast(0f)
}

private val mask31 = 31

fun wp4PopulatedRules() = listOf(
    ScheduleInterval("study-am", "Học", ScheduleCategory.STUDY, mask31, 8 * 60 + 30, 11 * 60 + 30),
    ScheduleInterval("meal", "Ăn trưa", ScheduleCategory.MEAL, mask31, 12 * 60, 13 * 60),
    ScheduleInterval("work-pm", "Công việc", ScheduleCategory.WORK, mask31, 14 * 60, 18 * 60),
    ScheduleInterval("short-a", "Ngắn A", ScheduleCategory.WORK, ScheduleWeekday.WEDNESDAY.bit, 18 * 60, 18 * 60 + 5),
    ScheduleInterval("short-b", "Ngắn B", ScheduleCategory.STUDY, ScheduleWeekday.WEDNESDAY.bit, 18 * 60 + 5, 18 * 60 + 10),
    ScheduleInterval("gym", "Tập gym", ScheduleCategory.HEALTH, ScheduleWeekday.THURSDAY.bit, 17 * 60, 19 * 60),
    ScheduleInterval("call", "Gọi nhóm", ScheduleCategory.MEETING, ScheduleWeekday.THURSDAY.bit, 17 * 60 + 30, 18 * 60 + 30),
)

fun wp4LegacyRules() = wp4PopulatedRules() + listOf(
    ScheduleInterval("late", "Ca đêm", ScheduleCategory.WORK, ScheduleWeekday.SUNDAY.bit, 22 * 60 + 30, 2 * 60, exceptionDates = setOf("2026-11-01")),
    ScheduleInterval("dated", "Khám sức khỏe", ScheduleCategory.HEALTH, 0, 9 * 60, 10 * 60, localDate = "2026-11-12"),
    ScheduleInterval("swim", "Bơi", ScheduleCategory.HEALTH, ScheduleWeekday.SATURDAY.bit, 8 * 60, 9 * 60),
    ScheduleInterval("run", "Chạy bộ", ScheduleCategory.HEALTH, mask31, 6 * 60 + 30, 7 * 60 + 30),
)

fun wp4EmptySchedule() = ScheduleUiState(ready = true, selectedDay = ScheduleWeekday.WEDNESDAY)

fun wp4PopulatedSchedule() = wp4EmptySchedule().copy(rules = wp4PopulatedRules())


fun wp4LegacySchedule() = ScheduleUiState(ready = true, selectedDay = ScheduleWeekday.WEDNESDAY, rules = wp4LegacyRules())

fun wp4EditorError() = ScheduleUiState(
    ready = true,
    editor = ScheduleEditor(title = "Học tiếng Việt và English", start = "8:", end = "07:00", weekdaysMask = 0, error = "time"),
)

fun wp4PhraseConsent() = ScheduleUiState(
    ready = true,
    interpretationAvailable = true,
    phrase = "Học từ thứ Hai đến thứ Sáu, 08:30–11:30.",
    phraseConsentOpen = true,
)

fun wp4AddUnavailable() = ScheduleUiState(ready = true, interpretationAvailable = false)

fun wp4Phrase() = ScheduleUiState(
    ready = true,
    interpretationAvailable = true,
    sheetOpen = true,
    phrase = "Học từ thứ Hai đến thứ Sáu, 08:30–11:30.",
)

fun wp4PreviewConflict() = ScheduleUiState(
    ready = true,
    rules = listOf(ScheduleInterval("study-am", "Học", ScheduleCategory.STUDY, mask31, 8 * 60 + 30, 11 * 60 + 30)),
    preview = SchedulePreview(
        events = listOf(ScheduleInterval("incoming", "Học", ScheduleCategory.STUDY, ScheduleWeekday.WEDNESDAY.bit, 9 * 60, 10 * 60)),
        conflicts = setOf("study-am"),
        note = null,
    ),
)

fun wp4PreviewAmbiguous() = wp4PreviewConflict().copy(
    preview = wp4PreviewConflict().preview?.copy(
        events = listOf(ScheduleInterval("incoming", "Học", ScheduleCategory.STUDY, ScheduleWeekday.WEDNESDAY.bit, 9 * 60, 10 * 60, ambiguous = true)),
        conflicts = emptySet(),
    ),
)

fun wp4ReplaceConfirm() = wp4PreviewConflict().copy(
    replaceConfirmationOpen = true,
    preview = wp4PreviewConflict().preview?.copy(
        replacementSnapshot = listOf(ScheduleInterval("study-am", "Học", ScheduleCategory.STUDY, mask31, 8 * 60 + 30, 11 * 60 + 30)),
    ),
)

fun wp4AlarmsReady() = AlarmsUiState(
    loading = false,
    alarms = listOf(
        AlarmRowUi("school", "Dậy đi học", "07:00", "T2, T3, T4, T5, T6", true, "Thứ Tư 07:00, 11/11", 31),
        AlarmRowUi("rest", "Nghỉ cuối tuần", "08:30", "T7, CN", false, null, 96),
    ),
    nextAlarmId = "school",
    permissions = AlarmPermissionSnapshot(exactGranted = true, notificationsEnabled = true, fullScreenIntentAllowed = true, batteryUnrestricted = true),
)

fun wp4AlarmsEmpty() = AlarmsUiState(loading = false, permissions = AlarmPermissionSnapshot(exactGranted = true, notificationsEnabled = true, fullScreenIntentAllowed = true, batteryUnrestricted = true))

fun wp4AlarmsLimited() = wp4AlarmsReady().copy(permissions = AlarmPermissionSnapshot(notificationsEnabled = true))

/** Exact alarm and notifications both denied: the alarm cannot alert at all. */
fun wp9AlarmsSilent() = wp4AlarmsReady().copy(permissions = AlarmPermissionSnapshot())

fun wp4AlarmNumeric() = AlarmsUiState(loading = false, page = AlarmPage.EDIT, creating = true, timeInput = AlarmTimeInput("07", "00"), draftNextTrigger = "Thứ Tư 07:00, 11/11")

fun wp4AlarmInvalid() = wp4AlarmNumeric().copy(timeInput = AlarmTimeInput("24", "6x"), draftNextTrigger = null, message = "invalid_time")

package io.github.tavantuan24.asalife

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import androidx.room.execSQL
import androidx.room.useWriterConnection
import androidx.test.core.app.ApplicationProvider
import io.github.tavantuan24.asalife.fixtures.FreshInstallApplication
import io.github.tavantuan24.asalife.fixtures.PausedCharacterMotion
import io.github.tavantuan24.asalife.fixtures.TestAsaLifeApplication
import io.github.tavantuan24.asalife.fixtures.clickWhenReady
import java.util.concurrent.TimeUnit
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = FreshInstallApplication::class, qualifiers = "w411dp-h891dp-xxhdpi")
class OptionalProfileUiTest {
    /** Outer rule: scale is 0 before MainActivity composes the character. */
    @get:Rule(order = -100)
    val pausedMotion = PausedCharacterMotion()

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @After
    fun tearDown() {
        val app = ApplicationProvider.getApplicationContext<TestAsaLifeApplication>()
        runCatching { composeRule.activityRule.scenario.close() }
        app.deleteDatabaseDir()
    }

    @Test
    fun settingsFromIncompleteProfile_opensOptionalFormAndBackReturns() {
        openOptionalForm()
        composeRule.onNodeWithTag("onboarding_save").assertIsDisplayed()
        composeRule.activity.onBackPressedDispatcher.onBackPressed()
        ShadowLooper.idleMainLooper()
        composeRule.waitForIdle()
        waitForTag("settings_profile")
        assertEquals(false, profile()?.nameProvided)
        assertEquals(true, onboardingComplete())
    }

    @Test
    fun lastFieldAndSave_areReachableAboveTheKeyboard() {
        openOptionalForm()
        val field = composeRule.onNodeWithTag("profile_schedule")
        field.performScrollTo().performTextReplacement("9–17")
        val imePx = (250 * composeRule.activity.resources.displayMetrics.density).toInt()
        composeRule.wp4ShowIme(imePx)
        field.performScrollTo()
        composeRule.wp4AboveIme("profile_schedule", imePx)
        composeRule.onNodeWithTag("onboarding_save").performScrollTo()
        composeRule.wp4AboveIme("onboarding_save", imePx)
    }

    @Test
    fun saveWithMissingDemographics_keepsUnprovidedFallback() {
        openOptionalForm()
        composeRule.onNodeWithTag("onboarding_save").performScrollTo().performClick()
        waitForTag("settings_profile")
        assertEquals("Bạn", profile()?.displayName)
        assertEquals(false, profile()?.nameProvided)
        assertEquals(null, profile()?.gender)
        assertEquals(null, profile()?.ageYears)
        assertEquals(null, profile()?.occupation)
    }

    @Test
    fun selectedGenderAndFallbackIntent_haveChecksSemanticsAnd48DpTargets() {
        openOptionalForm()
        composeRule.onNodeWithTag("gender_FEMALE").performScrollTo().performClick()
        val gender = composeRule.onNodeWithTag("gender_FEMALE")
        gender.assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton))
        gender.assert(SemanticsMatcher.expectValue(SemanticsProperties.Selected, true))
        composeRule.onNodeWithText("✓ Nữ", substring = true).assertIsDisplayed()
        val fallback = composeRule.onNodeWithTag("profile_confirm_fallback_name")
        fallback.performScrollTo().performClick()
        fallback.assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Checkbox))
        fallback.assert(SemanticsMatcher.expectValue(SemanticsProperties.ToggleableState, androidx.compose.ui.state.ToggleableState.On))
        val genderBounds = composeRule.onNodeWithTag("gender_FEMALE").getUnclippedBoundsInRoot()
        val fallbackBounds = composeRule.onNodeWithTag("profile_confirm_fallback_name").getUnclippedBoundsInRoot()
        assertTrue(genderBounds.bottom - genderBounds.top >= 48.dp)
        assertTrue(fallbackBounds.bottom - fallbackBounds.top >= 48.dp)
        assertTrue(genderBounds.right - genderBounds.left >= 48.dp)
    }

    @Test
    fun invalidSuppliedAgeAndStorageFailure_keepDraftForRetry() {
        openOptionalForm()
        composeRule.onNodeWithTag("profile_age").performScrollTo().performTextReplacement("12")
        composeRule.onNodeWithTag("onboarding_save").performScrollTo().performClick()
        composeRule.onNodeWithText("Tuổi là số nguyên từ 13 đến 120.").assertIsDisplayed()
        composeRule.onNodeWithTag("profile_age").assertTextContains("12")
        composeRule.onNodeWithTag("profile_age").performTextReplacement("21")
        sql("CREATE TRIGGER wp2_abort_profile BEFORE UPDATE ON user_profiles BEGIN SELECT RAISE(ABORT, 'wp2 test failure'); END")
        composeRule.onNodeWithTag("onboarding_save").performScrollTo().performClick()
        waitForTag("profile_save_error")
        composeRule.onNodeWithTag("profile_age").assertTextContains("21")
        sql("DROP TRIGGER wp2_abort_profile")
        composeRule.onNodeWithTag("onboarding_save").performScrollTo().performClick()
        waitForTag("settings_profile")
        assertEquals(21, profile()?.ageYears)
        assertEquals(false, profile()?.nameProvided)
    }

    @Test
    fun optionalEditor_atWidthsAndFontScales_staysInsideWithoutOverlapOrOverflow() {
        try {
            openOptionalForm()
            listOf("w360dp-h640dp-mdpi", "w411dp-h891dp-mdpi").forEach { qualifiers ->
                listOf(1f, 1.3f, 1.6f, 2f).forEach { scale ->
                    org.robolectric.RuntimeEnvironment.setQualifiers(qualifiers)
                    org.robolectric.RuntimeEnvironment.setFontScale(scale)
                    composeRule.activityRule.scenario.recreate()
                    assertEquals(scale, composeRule.activity.resources.configuration.fontScale, 0.001f)
                    restoreOptionalForm()
                    assertOptionalEditorLayout(scale)
                }
            }
        } finally {
            org.robolectric.RuntimeEnvironment.setFontScale(1f)
            org.robolectric.RuntimeEnvironment.setQualifiers("w411dp-h891dp-mdpi")
        }
    }

    private fun openOptionalForm() {
        waitForTag("welcome_continue")
        composeRule.clickWhenReady("welcome_continue")
        waitForTag("open_settings")
        composeRule.onNodeWithTag("open_settings").performClick()
        waitForTag("settings_profile")
        composeRule.onNodeWithTag("settings_profile").performScrollTo().performClick()
        waitForTag("onboarding_save")
    }

    private fun profile() = runBlocking {
        ApplicationProvider.getApplicationContext<TestAsaLifeApplication>().ownedContainer.database.profileDao().findProfile()
    }

    private fun onboardingComplete(): Boolean = runBlocking {
        val app = ApplicationProvider.getApplicationContext<TestAsaLifeApplication>()
        val id = app.ownedContainer.database.profileDao().findProfile()!!.id
        app.ownedContainer.database.settingsDao().onboardingComplete(id) == true
    }

    private fun sql(statement: String) {
        val app = ApplicationProvider.getApplicationContext<TestAsaLifeApplication>()
        runBlocking { app.ownedContainer.database.useWriterConnection { it.execSQL(statement) } }
    }

    private fun waitForTag(tag: String) {
        val deadline = System.nanoTime() + 15_000_000_000L
        while (System.nanoTime() < deadline) {
            ShadowLooper.idleMainLooper(50, TimeUnit.MILLISECONDS)
            composeRule.waitForIdle()
            if (composeRule.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()) return
        }
        error("Missing tag " + tag)
    }

    private fun restoreOptionalForm() {
        val deadline = System.nanoTime() + 15_000_000_000L
        while (System.nanoTime() < deadline) {
            ShadowLooper.idleMainLooper(50, TimeUnit.MILLISECONDS)
            composeRule.waitForIdle()
            if (exists("onboarding_save")) {
                val nodes = composeRule.onAllNodesWithTag("onboarding_save").fetchSemanticsNodes()
                if (nodes.isNotEmpty() && !nodes.first().config.contains(SemanticsProperties.Disabled)) return
                continue
            }
            if (exists("welcome_retry")) {
                composeRule.onNodeWithTag("welcome_retry").performScrollTo().performClick()
                continue
            }
            if (exists("settings_profile")) {
                composeRule.onNodeWithTag("settings_profile").performScrollTo().performClick()
                continue
            }
            if (exists("welcome_continue")) {
                val ready = composeRule.onAllNodesWithTag("welcome_continue").fetchSemanticsNodes().any {
                    !it.config.contains(SemanticsProperties.Disabled)
                }
                if (ready) composeRule.clickWhenReady("welcome_continue")
                continue
            }
            if (exists("open_settings")) {
                composeRule.onNodeWithTag("open_settings").performClick()
                continue
            }
            if (exists("open_settings")) {
                composeRule.onNodeWithTag("open_settings").performClick()
            }
        }
        error("optional form not shown")
    }

    private fun assertOptionalEditorLayout(scale: Float) {
        val controls = listOf(
            "gender_MALE",
            "gender_FEMALE",
            "gender_OTHER",
            "gender_PREFER_NOT",
            "profile_name",
            "profile_confirm_fallback_name",
            "profile_age",
            "profile_occupation",
            "profile_schedule",
            "onboarding_save",
        )
        controls.forEach { tag ->
            val root = composeRule.onRoot().getUnclippedBoundsInRoot()
            val rect = composeRule.onNodeWithTag(tag).performScrollTo().getUnclippedBoundsInRoot()
            assertTrue(contained(rect, root), tag + " " + scale + " inside")
            assertTrue(rect.bottom - rect.top >= 48.dp, tag + " " + scale + " height")
            assertTrue(rect.right - rect.left >= 48.dp, tag + " " + scale + " width")
        }
        assertNoOverlaps(boundsAt("gender_MALE", controls), scale)
        assertNoOverlaps(boundsAt("onboarding_save", controls), scale)
        listOf(
            "Giới tính",
            "Nam",
            "Nữ",
            "Khác",
            "Không muốn nói",
            "Tên",
            "Asa đang tạm gọi bạn là “Bạn”.",
            "Dùng tên “Bạn”",
            "Tuổi",
            "Nghề nghiệp",
            "Lịch làm việc (không bắt buộc)",
            "Lưu",
            "Thông tin thêm không bắt buộc. Bạn có thể sửa bất kỳ lúc nào.",
            "Hồ sơ",
        ).forEach { label -> assertNoOverflow(label) }
    }

    private fun boundsAt(anchor: String, tags: List<String>): List<DpRect> {
        composeRule.onNodeWithTag(anchor).performScrollTo()
        return tags.map { composeRule.onNodeWithTag(it).getUnclippedBoundsInRoot() }
    }

    private fun assertNoOverlaps(rects: List<DpRect>, scale: Float) {
        for (left in rects.indices) {
            for (right in left + 1 until rects.size) {
                assertTrue(!overlaps(rects[left], rects[right]), "overlap " + scale)
            }
        }
    }

    private fun contained(rect: DpRect, root: DpRect): Boolean =
        rect.top >= root.top - 1.dp &&
            rect.bottom <= root.bottom + 1.dp &&
            rect.left >= root.left - 1.dp &&
            rect.right <= root.right + 1.dp

    private fun overlaps(a: DpRect, b: DpRect): Boolean =
        a.left < b.right && b.left < a.right && a.top < b.bottom && b.top < a.bottom

    private fun assertNoOverflow(label: String) {
        val nodes = composeRule.onAllNodesWithText(label, useUnmergedTree = true)
        val count = nodes.fetchSemanticsNodes().size
        assertTrue(count > 0, label)
        for (index in 0 until count) {
            val results = mutableListOf<TextLayoutResult>()
            nodes[index].performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(results) }
            val layout = results.single()
            assertTrue(!layout.didOverflowHeight, label)
            val limit = layout.layoutInput.constraints.maxWidth.toFloat()
            for (line in 0 until layout.lineCount) {
                assertTrue(!layout.isLineEllipsized(line), label)
                assertTrue(layout.getLineRight(line) <= limit + 1f, label + " line " + line)
            }
        }
    }

    private fun exists(tag: String): Boolean =
        composeRule.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
}

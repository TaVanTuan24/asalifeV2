package io.github.tavantuan24.asalife

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.dp
import androidx.room.execSQL
import androidx.room.useWriterConnection
import androidx.test.core.app.ApplicationProvider
import io.github.tavantuan24.asalife.fixtures.FreshInstallApplication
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

    private fun openOptionalForm() {
        waitForTag("welcome_continue")
        composeRule.clickWhenReady("welcome_continue")
        waitForTag("home_menu")
        composeRule.onNodeWithTag("home_menu").performClick()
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
}

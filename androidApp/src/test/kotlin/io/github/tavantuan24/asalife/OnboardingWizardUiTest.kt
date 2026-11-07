package io.github.tavantuan24.asalife

import android.provider.Settings
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import io.github.tavantuan24.asalife.fixtures.CompleteProfileApplication
import io.github.tavantuan24.asalife.fixtures.FreshInstallApplication
import io.github.tavantuan24.asalife.fixtures.MissingAgeApplication
import io.github.tavantuan24.asalife.fixtures.ReducedMotionFreshInstallApplication
import io.github.tavantuan24.asalife.fixtures.TestAsaLifeApplication
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = FreshInstallApplication::class, qualifiers = "w411dp-h891dp-xxhdpi")
class OnboardingWizardUiTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @After
    fun tearDown() {
        val app = ApplicationProvider.getApplicationContext<TestAsaLifeApplication>()
        runCatching { composeRule.activityRule.scenario.close() }
        app.deleteDatabaseDir()
    }

    @Test
    fun backOnFirstQuestion_finishesWithoutWriting() {
        waitForTag("onboarding_next")
        composeRule.onAllNodesWithTag("onboarding_back").assertCountEquals(0)
        composeRule.activity.onBackPressedDispatcher.onBackPressed()
        ShadowLooper.idleMainLooper()
        composeRule.waitForIdle()
        assertTrue(composeRule.activity.isFinishing)
        val stored = profile()
        assertEquals("Bạn", stored?.displayName)
        assertEquals(false, stored?.nameProvided)
        assertEquals(false, onboardingComplete())
    }

    @Test
    fun typedBan_isProvided_andSkippedNameIsNot() {
        waitForTag("profile_name")
        composeRule.onNodeWithTag("profile_name").performTextInput("Bạn")
        composeRule.onNodeWithTag("onboarding_skip").performScrollTo().performClick()
        waitForTag("profile_incomplete_banner")
        val stored = profile()
        assertEquals("Bạn", stored?.displayName)
        assertEquals(true, stored?.nameProvided)
        assertEquals(true, onboardingComplete())
        assertEquals(50L, balance())
    }

    @Test
    fun skipEverything_keepsFallbackUnprovided() {
        waitForTag("onboarding_skip")
        composeRule.onNodeWithTag("onboarding_skip").performScrollTo().performClick()
        waitForTag("profile_incomplete_banner")
        val stored = profile()
        assertEquals("Bạn", stored?.displayName)
        assertEquals(false, stored?.nameProvided)
    }

    @Test
    fun recreate_keepsTheTypedNameAndStep() {
        waitForTag("profile_name")
        composeRule.onNodeWithTag("profile_name").performTextInput("Lan")
        composeRule.activityRule.scenario.recreate()
        waitForTag("profile_name")
        composeRule.onNodeWithTag("profile_name").assertTextContains("Lan")
        composeRule.onNodeWithTag("onboarding_next").performScrollTo().performClick()
        waitForTag("onboarding_step_GENDER")
        composeRule.activityRule.scenario.recreate()
        waitForTag("onboarding_step_GENDER")
        composeRule.onNodeWithTag("onboarding_back").performScrollTo().performClick()
        composeRule.onNodeWithTag("profile_name").assertTextContains("Lan")
    }

    @Test
    fun imeNext_advancesAndKeepsTelex() {
        waitForTag("profile_name")
        composeRule.onNodeWithTag("profile_name").performTextInput("Nguyễn")
        composeRule.onNodeWithTag("profile_name").performImeAction()
        waitForTag("onboarding_step_GENDER")
        composeRule.onNodeWithTag("gender_FEMALE").performClick()
        composeRule.onNodeWithTag("onboarding_step_GENDER").assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_next").performScrollTo().performClick()
        waitForTag("onboarding_step_AGE")
        composeRule.onNodeWithTag("onboarding_back").performScrollTo().performClick()
        composeRule.onNodeWithTag("onboarding_back").performScrollTo().performClick()
        composeRule.onNodeWithTag("profile_name").assertTextContains("Nguyễn")
    }

    @Test
    fun headingProgressAndRadio_areExposed() {
        waitForTag("onboarding_progress")
        composeRule.onNodeWithTag("onboarding_progress").assert(hasText("Bước 1/5", substring = true))
        composeRule.onNodeWithText("Asa nên gọi bạn là gì?").assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
        composeRule.onNodeWithTag("onboarding_progress").assert(
            SemanticsMatcher.expectValue(SemanticsProperties.ContentDescription, listOf("Bước 1 trên 5")),
        )
        composeRule.onNodeWithTag("onboarding_next").performScrollTo().performClick()
        waitForTag("gender_FEMALE")
        composeRule.onNodeWithTag("gender_FEMALE").assert(
            SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton),
        )
        composeRule.onNodeWithText("Bạn là…").assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
    }

    @Test
    @Config(sdk = [36], application = FreshInstallApplication::class, qualifiers = "w411dp-h891dp-xxhdpi", fontScale = 2.0f)
    fun largeFont_reachesWizardActions() {
        waitForTag("onboarding_root")
        composeRule.onNodeWithTag("onboarding_next").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_skip_step").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_skip").performScrollTo().assertIsDisplayed()
        assertFalse(composeRule.activity.isFinishing)
    }

    @Test
    @Config(sdk = [36], application = ReducedMotionFreshInstallApplication::class, qualifiers = "w411dp-h891dp-xxhdpi")
    fun reducedMotion_rapidNext_staysOnTheRealStep() {
        waitForTag("onboarding_next")
        assertEquals(
            0f,
            Settings.Global.getFloat(composeRule.activity.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE),
        )
        repeat(4) {
            composeRule.onNodeWithTag("onboarding_next").performScrollTo().performClick()
            ShadowLooper.idleMainLooper()
            composeRule.waitForIdle()
        }
        waitForTag("onboarding_step_SCHEDULE")
        composeRule.onNodeWithText("Bước 5/5").assertIsDisplayed()
        composeRule.onAllNodesWithTag("onboarding_step_NAME").assertCountEquals(0)
    }

    @Test
    @Config(sdk = [36], application = MissingAgeApplication::class, qualifiers = "w411dp-h891dp-xxhdpi")
    fun existingUser_opensHome_andBannerStartsAtTheMissingQuestion() {
        waitForTag("home_menu")
        composeRule.onAllNodesWithTag("onboarding_root").assertCountEquals(0)
        composeRule.onNodeWithTag("profile_incomplete_banner").assertIsDisplayed().performClick()
        waitForTag("onboarding_step_AGE")
        composeRule.onNodeWithText("Bước 3/5").assertIsDisplayed()
        composeRule.onNodeWithText("Lan bao nhiêu tuổi?").assertIsDisplayed()
    }

    @Test
    @Config(sdk = [36], application = MissingAgeApplication::class, qualifiers = "w411dp-h891dp-xxhdpi")
    fun backBeforeStart_keepsWalking_andSavesAValidName() {
        waitForTag("profile_incomplete_banner")
        composeRule.onNodeWithTag("profile_incomplete_banner").performClick()
        waitForTag("onboarding_step_AGE")
        composeRule.onNodeWithTag("onboarding_back").performScrollTo().performClick()
        waitForTag("onboarding_step_GENDER")
        composeRule.activity.onBackPressedDispatcher.onBackPressed()
        ShadowLooper.idleMainLooper()
        composeRule.waitForIdle()
        waitForTag("onboarding_step_NAME")
        composeRule.onNodeWithTag("profile_name").performTextReplacement("Minh")
        composeRule.activity.onBackPressedDispatcher.onBackPressed()
        ShadowLooper.idleMainLooper()
        composeRule.waitForIdle()
        waitForTag("home_menu")
        val stored = profile()
        assertEquals("Minh", stored?.displayName)
        assertEquals(true, stored?.nameProvided)
        assertEquals("sinh viên", stored?.occupation)
        assertNull(stored?.ageYears)
    }

    @Test
    @Config(sdk = [36], application = MissingAgeApplication::class, qualifiers = "w411dp-h891dp-xxhdpi")
    fun backAtStart_savesValidAge_andInvalidAgeDoesNotTrapOrErase() {
        waitForTag("profile_incomplete_banner")
        composeRule.onNodeWithTag("profile_incomplete_banner").performClick()
        waitForTag("profile_age")
        composeRule.onNodeWithTag("profile_age").performTextInput("21")
        composeRule.activity.onBackPressedDispatcher.onBackPressed()
        ShadowLooper.idleMainLooper()
        composeRule.waitForIdle()
        waitForTag("home_menu")
        assertEquals(21, profile()?.ageYears)
        composeRule.onAllNodesWithTag("profile_incomplete_banner").assertCountEquals(0)
        assertEquals("Lan", profile()?.displayName)
    }

    @Test
    @Config(sdk = [36], application = MissingAgeApplication::class, qualifiers = "w411dp-h1400dp-xxhdpi")
    fun age12_thenSkip_advancesWithoutSaving() {
        waitForTag("profile_incomplete_banner")
        composeRule.onNodeWithTag("profile_incomplete_banner").performClick()
        waitForTag("profile_age")
        composeRule.onNodeWithTag("profile_age").performTextInput("12")
        composeRule.onNodeWithTag("onboarding_next").performScrollTo().performClick()
        composeRule.onNodeWithText("Tuổi là số nguyên từ 13 đến 120.").assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_step_AGE").assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_skip_step").performScrollTo().performClick()
        waitForTag("onboarding_step_OCCUPATION")
        composeRule.activity.onBackPressedDispatcher.onBackPressed()
        ShadowLooper.idleMainLooper()
        composeRule.waitForIdle()
        waitForTag("onboarding_step_AGE")
        composeRule.activity.onBackPressedDispatcher.onBackPressed()
        ShadowLooper.idleMainLooper()
        composeRule.waitForIdle()
        waitForTag("home_menu")
        assertNull(profile()?.ageYears)
        assertEquals("Lan", profile()?.displayName)
        assertEquals("sinh viên", profile()?.occupation)
    }

    @Test
    @Config(sdk = [36], application = MissingAgeApplication::class, qualifiers = "w411dp-h891dp-xxhdpi")
    fun fillLater_savesTheCurrentAgeWithoutNext() {
        waitForTag("profile_incomplete_banner")
        composeRule.onNodeWithTag("profile_incomplete_banner").performClick()
        waitForTag("profile_age")
        composeRule.onNodeWithTag("profile_age").performTextInput("22")
        composeRule.onNodeWithTag("onboarding_skip").performScrollTo().performClick()
        waitForTag("home_menu")
        assertEquals(22, profile()?.ageYears)
        composeRule.onAllNodesWithTag("profile_incomplete_banner").assertCountEquals(0)
    }

    @Test
    @Config(sdk = [36], application = CompleteProfileApplication::class, qualifiers = "w411dp-h891dp-xxhdpi")
    fun completeProfile_settingsOpenTheForm() {
        waitForTag("home_menu")
        composeRule.onAllNodesWithTag("profile_incomplete_banner").assertCountEquals(0)
        composeRule.onNodeWithTag("home_menu").performClick()
        composeRule.onNodeWithTag("open_settings").performClick()
        composeRule.onNodeWithText("Sửa hồ sơ").performScrollTo().performClick()
        waitForTag("onboarding_save")
        composeRule.onAllNodesWithTag("onboarding_progress").assertCountEquals(0)
        waitForName("Lan")
        composeRule.onAllNodesWithTag("profile_confirm_fallback_name").assertCountEquals(0)
        composeRule.onNodeWithTag("profile_occupation").performTextInput(" mới")
        composeRule.onNodeWithTag("onboarding_save").performScrollTo().performClick()
        waitForTag("settings_profile")
        assertEquals("Lan", profile()?.displayName)
        assertEquals(true, profile()?.nameProvided)
        assertTrue(profile()?.occupation.orEmpty().contains("sinh viên"))
    }

    @Test
    @Config(sdk = [36], application = TestAsaLifeApplication::class, qualifiers = "w411dp-h1200dp-xxhdpi")
    fun fallbackForm_occupationAloneDoesNotConfirmTheName() {
        openFallbackForm()
        composeRule.onNodeWithTag("profile_occupation").performTextInput("sinh viên")
        composeRule.onNodeWithTag("onboarding_save").performScrollTo().performClick()
        waitForTag("settings_profile")
        assertEquals(false, profile()?.nameProvided)
        assertEquals("Bạn", profile()?.displayName)
        assertEquals("sinh viên", profile()?.occupation)
    }

    @Test
    @Config(sdk = [36], application = TestAsaLifeApplication::class, qualifiers = "w411dp-h1200dp-xxhdpi")
    fun fallbackForm_affordanceConfirmsBan() {
        openFallbackForm()
        composeRule.onNodeWithTag("profile_confirm_fallback_name").performScrollTo().performClick()
        composeRule.onNodeWithTag("onboarding_save").performScrollTo().performClick()
        waitForTag("settings_profile")
        assertEquals(true, profile()?.nameProvided)
        assertEquals("Bạn", profile()?.displayName)
    }

    private fun openFallbackForm() {
        waitForTag("home_menu")
        composeRule.onNodeWithTag("home_menu").performClick()
        composeRule.onNodeWithTag("open_settings").performClick()
        composeRule.onNodeWithTag("settings_profile").performScrollTo().performClick()
        waitForTag("profile_confirm_fallback_name")
        waitForName("Bạn")
    }

    private fun profile() = runBlocking {
        ApplicationProvider.getApplicationContext<TestAsaLifeApplication>().ownedContainer.database.profileDao().findProfile()
    }

    private fun onboardingComplete(): Boolean = runBlocking {
        val app = ApplicationProvider.getApplicationContext<TestAsaLifeApplication>()
        val id = app.ownedContainer.database.profileDao().findProfile()!!.id
        app.ownedContainer.database.settingsDao().onboardingComplete(id) == true
    }

    private fun balance(): Long = runBlocking {
        val app = ApplicationProvider.getApplicationContext<TestAsaLifeApplication>()
        val id = app.ownedContainer.database.profileDao().findProfile()!!.id
        app.ownedContainer.database.walletDao().balance(id)
    }

    private fun waitForName(value: String) {
        val deadline = System.nanoTime() + 15_000_000_000L
        while (System.nanoTime() < deadline) {
            ShadowLooper.idleMainLooper(50, TimeUnit.MILLISECONDS)
            composeRule.waitForIdle()
            val matched = runCatching {
                composeRule.onNodeWithTag("profile_name").assertTextContains(value)
            }.isSuccess
            if (matched) return
        }
        error("Name field did not contain $value")
    }

    private fun waitForTag(tag: String) {
        val deadline = System.nanoTime() + 15_000_000_000L
        while (System.nanoTime() < deadline) {
            ShadowLooper.idleMainLooper(50, TimeUnit.MILLISECONDS)
            composeRule.waitForIdle()
            if (composeRule.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()) return
        }
        error("Missing tag $tag")
    }
}

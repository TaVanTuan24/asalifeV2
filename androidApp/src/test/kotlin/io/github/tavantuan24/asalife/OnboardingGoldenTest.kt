package io.github.tavantuan24.asalife

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.tavantuan24.asalife.app.theme.AsaTheme
import io.github.tavantuan24.asalife.domain.model.Gender
import io.github.tavantuan24.asalife.domain.model.UserProfile
import io.github.tavantuan24.asalife.feature.onboarding.OnboardingWizard
import io.github.tavantuan24.asalife.feature.onboarding.OnboardingWizardScreen
import io.github.tavantuan24.asalife.feature.onboarding.WizardBackResult
import io.github.tavantuan24.asalife.feature.onboarding.WizardEntry
import io.github.tavantuan24.asalife.feature.onboarding.WizardSession
import io.github.tavantuan24.asalife.feature.onboarding.WizardUiState
import io.github.tavantuan24.asalife.fixtures.RenderHostApplication
import java.util.Locale
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], application = RenderHostApplication::class, qualifiers = "w411dp-h1400dp-xxhdpi")
class OnboardingGoldenTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Before
    fun locale() {
        Locale.setDefault(Locale.forLanguageTag("vi-VN"))
    }

    @Test
    fun fourSteps_lightAndDark() {
        val name = OnboardingWizard.initial(WizardEntry.FIRST_RUN, fresh())
        capture(name, "s9_onboarding_name")
        val gender = OnboardingWizard.next(OnboardingWizard.edit(name, text = "Lan"))
        capture(gender, "s9_onboarding_gender")
        val age = OnboardingWizard.next(OnboardingWizard.edit(gender, gender = Gender.FEMALE))
        capture(age, "s9_onboarding_age")
        val occupation = OnboardingWizard.next(OnboardingWizard.edit(age, text = "21"))
        capture(occupation, "s9_onboarding_occupation")
    }

    @Test
    @Config(
        sdk = [36],
        application = RenderHostApplication::class,
        qualifiers = "w411dp-h1400dp-xxhdpi",
        fontScale = 1.6f,
    )
    fun nameAndGender_largeText() {
        val name = OnboardingWizard.initial(WizardEntry.FIRST_RUN, fresh())
        capture(name, "s9_onboarding_name_large")
        val gender = OnboardingWizard.next(OnboardingWizard.edit(name, text = "Lan"))
        capture(gender, "s9_onboarding_gender_large")
    }

    private fun capture(session: WizardSession, name: String) {
        show(session, dark = false)
        composeRule.onRoot().captureRoboImage("src/test/screenshots/${name}_light.png")
        show(session, dark = true)
        composeRule.onRoot().captureRoboImage("src/test/screenshots/${name}_dark.png")
    }

    private fun show(session: WizardSession, dark: Boolean) {
        composeRule.activity.setContent {
            AsaTheme(darkTheme = dark) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    Box(Modifier.fillMaxSize()) {
                        OnboardingWizardScreen(
                            state = WizardUiState(session = session),
                            onText = {},
                            onGender = {},
                            onNext = {},
                            onPrevious = {},
                            consumesBack = session.step != io.github.tavantuan24.asalife.feature.onboarding.WizardStep.NAME,
                            onSystemBack = { WizardBackResult.CLOSE_APP },
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()
    }

    private fun fresh() = UserProfile(
        id = "render",
        displayName = "Bạn",
        preferredMode = "UNSET",
        createdAt = 0L,
        nameProvided = false,
    )
}

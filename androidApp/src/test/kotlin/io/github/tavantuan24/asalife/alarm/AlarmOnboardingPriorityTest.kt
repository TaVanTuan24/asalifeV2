package io.github.tavantuan24.asalife.alarm

import android.content.Intent
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import io.github.tavantuan24.asalife.alarm.AlarmIntents
import io.github.tavantuan24.asalife.alarm.AlarmRingingActivity
import io.github.tavantuan24.asalife.domain.alarm.AlarmPhase
import io.github.tavantuan24.asalife.domain.alarm.AlarmSessionStateMachine
import io.github.tavantuan24.asalife.domain.model.SaveAlarmResult
import io.github.tavantuan24.asalife.domain.model.AlarmDraft
import io.github.tavantuan24.asalife.fixtures.TestAsaLifeApplication
import kotlin.time.Instant
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestRule
import org.junit.runner.Description
import org.junit.runner.RunWith
import org.junit.runners.model.Statement
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.Shadows.shadowOf
import java.util.concurrent.TimeUnit
import androidx.test.core.app.ActivityScenario

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = TestAsaLifeApplication::class, qualifiers = "w411dp-h891dp-mdpi")
class AlarmOnboardingPriorityTest {
    private val launch = AlarmLaunchRule()

    @get:Rule
    val composeRule = AndroidComposeTestRule(launch) { it.activity() }

    @Test
    fun ringingActivity_withIncompleteProfileAndUncompletedWelcome_canDismiss() {
        composeRule.onNodeWithTag("ringing_clock").assertIsDisplayed()
        composeRule.onNodeWithTag("dismiss_alarm").assertIsDisplayed()
        composeRule.onAllNodesWithTag("welcome_root").assertCountEquals(0)
        composeRule.onNodeWithTag("dismiss_alarm").performClick()
        composeRule.waitForIdle()
        shadowOf(composeRule.activity.mainLooper).idleFor(java.time.Duration.ofMillis(500))
        val app = ApplicationProvider.getApplicationContext<TestAsaLifeApplication>()
        runBlocking { AlarmActions.dismiss(app, launch.alarmId, launch.scheduledAt) }
        val session = runBlocking {
            app.ownedContainer.alarmRepository.findSession(
                AlarmSessionStateMachine.sessionId(launch.alarmId, Instant.fromEpochMilliseconds(launch.scheduledAt)),
            )
        }
        assertEquals(AlarmPhase.DISMISSED, session?.phase)
        assertEquals(false, runBlocking {
            val id = app.ownedContainer.database.profileDao().findProfile()!!.id
            app.ownedContainer.database.profileDao().findProfile()!!.nameProvided
        })
        assertEquals(false, runBlocking {
            val id = app.ownedContainer.database.profileDao().findProfile()!!.id
            app.ownedContainer.database.settingsDao().onboardingComplete(id)
        })
    }
}

class AlarmLaunchRule : TestRule {
    lateinit var scenario: ActivityScenario<AlarmRingingActivity>
    lateinit var alarmId: String
    var scheduledAt: Long = 0L

    override fun apply(base: Statement, description: Description): Statement = object : Statement() {
        override fun evaluate() {
            val app = ApplicationProvider.getApplicationContext<TestAsaLifeApplication>()
            runBlocking {
                val profile = app.ownedContainer.profileRepository.initialize()
                app.ownedContainer.database.profileDao().updateDetails(
                    id = profile.id,
                    displayName = "Bạn",
                    gender = null,
                    ageYears = null,
                    occupation = null,
                    workSchedule = null,
                    nameProvided = false,
                )
                app.ownedContainer.database.settingsDao().setOnboardingComplete(profile.id, false)
                app.ownedContainer.database.settingsDao().setProfileIncomplete(profile.id, true)
                val saved = app.ownedContainer.alarmRepository.upsert(
                    AlarmDraft(label = "Dậy", hour = 7, minute = 0, weekdays = 127),
                ) as SaveAlarmResult.Saved
                alarmId = saved.alarm.id
                scheduledAt = app.epochMillis + 60L * 60L * 1000L
                assertNotNull(AlarmActions.beginRing(app, alarmId, scheduledAt, resume = false))
            }
            val intent = Intent(app, AlarmRingingActivity::class.java).apply {
                putExtra(AlarmIntents.EXTRA_ALARM_ID, alarmId)
                putExtra(AlarmIntents.EXTRA_SCHEDULED_AT, scheduledAt)
            }
            scenario = ActivityScenario.launch(intent)
            try {
                base.evaluate()
            } finally {
                scenario.close()
                app.deleteDatabaseDir()
            }
        }
    }

    fun activity(): AlarmRingingActivity {
        var found: AlarmRingingActivity? = null
        scenario.onActivity { found = it }
        return found ?: error("ringing activity was not created")
    }
}

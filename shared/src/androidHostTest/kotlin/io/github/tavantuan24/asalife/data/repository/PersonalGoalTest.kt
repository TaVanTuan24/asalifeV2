package io.github.tavantuan24.asalife.data.repository

import io.github.tavantuan24.asalife.data.local.FileDatabaseFixture
import io.github.tavantuan24.asalife.domain.model.PersonalGoal
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], manifest = Config.NONE)
class PersonalGoalTest {
    private val fixture = FileDatabaseFixture()

    @After
    fun tearDown() = fixture.close()

    @Test
    fun goal_isShownOnlyOnThePersonalTask_andSurvivesReopen() = runBlocking {
        val (database, userId) = fixture.seededDatabase()
        val date = fixture.prepare(database, userId).localDate
        fixture.quests(database).setPersonalGoal(userId, "  Đọc   20 trang  ")
        database.close()
        val again = fixture.open()
        val day = fixture.quests(again).observeDay(userId, date).first()
        val goal = day.single { it.definition.id == PersonalGoal.QUEST_ID }
        assertEquals("Đọc 20 trang", goal.customTitle)
        // Chat context reads definition.title, so the user's text never reaches it.
        assertEquals("Hoàn thành mục tiêu cá nhân", goal.definition.title)
        day.filter { it.definition.id != PersonalGoal.QUEST_ID }.forEach { assertNull(it.customTitle) }
        again.close()
    }

    @Test
    fun blankGoal_restoresTheGenericTitle_andLongTextIsCut() = runBlocking {
        val (database, userId) = fixture.seededDatabase()
        val date = fixture.prepare(database, userId).localDate
        val repository = fixture.quests(database)
        repository.setPersonalGoal(userId, "x".repeat(100))
        assertEquals(PersonalGoal.MAX_LENGTH, repository.observeDay(userId, date).first().single { it.definition.id == PersonalGoal.QUEST_ID }.customTitle?.length)
        repository.setPersonalGoal(userId, "   ")
        assertNull(repository.observeDay(userId, date).first().single { it.definition.id == PersonalGoal.QUEST_ID }.customTitle)
        database.close()
    }
}

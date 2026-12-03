package io.github.tavantuan24.asalife.data.repository

import io.github.tavantuan24.asalife.data.local.FileDatabaseFixture
import io.github.tavantuan24.asalife.domain.overlay.BubbleEdge
import io.github.tavantuan24.asalife.domain.overlay.BubbleSize
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], manifest = Config.NONE)
class OverlayPreferencesRepositoryTest {
    private val fixture = FileDatabaseFixture()

    @After
    fun tearDown() = fixture.close()

    @Test
    fun defaultsOff_roundTripsPlacement_andLeavesTheLedgerAlone() = runBlocking {
        val database = fixture.open()
        val profile = fixture.repository(database).initialize()
        val repository = RoomOverlayPreferencesRepository(database)
        val initial = repository.read(profile.id)
        assertFalse(initial.enabled)
        assertEquals(BubbleSize.M, initial.size)
        assertEquals(BubbleEdge.RIGHT, initial.edge)
        val balance = database.walletDao().balance(profile.id)
        val transactions = database.walletDao().count()
        repository.setEnabled(profile.id, true)
        assertEquals(1f, initial.xFraction)
        repository.setPosition(profile.id, 0.25f, 0.5f)
        repository.setSize(profile.id, BubbleSize.S)
        val resized = repository.read(profile.id)
        assertEquals(0.25f, resized.xFraction)
        assertEquals(0.5f, resized.yFraction)
        repository.setPosition(profile.id, 0f, 2f)
        val saved = repository.observe(profile.id).first()
        assertEquals(true, saved.enabled)
        assertEquals(BubbleSize.S, saved.size)
        assertEquals(BubbleEdge.RIGHT, saved.edge)
        assertEquals(0f, saved.xFraction)
        assertEquals(1f, saved.yFraction)
        assertEquals(balance, database.walletDao().balance(profile.id))
        assertEquals(transactions, database.walletDao().count())
        database.close()
        val reopened = fixture.open()
        val again = RoomOverlayPreferencesRepository(reopened).read(profile.id)
        assertEquals(saved, again)
        assertEquals(balance, reopened.walletDao().balance(profile.id))
        reopened.close()
    }
}

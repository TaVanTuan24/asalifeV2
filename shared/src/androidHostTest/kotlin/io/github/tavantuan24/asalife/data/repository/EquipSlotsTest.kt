package io.github.tavantuan24.asalife.data.repository

import io.github.tavantuan24.asalife.data.local.FileDatabaseFixture
import io.github.tavantuan24.asalife.domain.model.EquipResult
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], manifest = Config.NONE)
class EquipSlotsTest {
    private val fixture = FileDatabaseFixture()

    @After
    fun tearDown() = fixture.close()

    @Test
    fun beretAndGlasses_equipTogether_replaceAndSurviveReopen() = runBlocking {
        val (database, userId) = fixture.seededDatabase()
        database.exec("INSERT INTO inventory_entries (userId, itemId, quantity) VALUES ('$userId', 'accessory_beret', 1)")
        database.exec("INSERT INTO inventory_entries (userId, itemId, quantity) VALUES ('$userId', 'accessory_glasses', 1)")
        assertEquals(EquipResult.Equipped, fixture.companion(database).equip(userId, "accessory_beret"))
        assertEquals(EquipResult.Equipped, fixture.companion(database).equip(userId, "accessory_glasses"))
        assertEquals(EquipResult.AlreadyEquipped, fixture.companion(database).equip(userId, "accessory_glasses"))
        val worn = fixture.companion(database).observeEquipment(userId).first()
        assertEquals("accessory_beret", worn.accessoryId)
        assertEquals("accessory_glasses", worn.eyewearId)
        database.close()
        val reopened = fixture.open()
        val again = fixture.companion(reopened).observeEquipment(userId).first()
        assertEquals("accessory_beret", again.accessoryId)
        assertEquals("accessory_glasses", again.eyewearId)
        assertEquals(EquipResult.Equipped, fixture.companion(reopened).unequip(userId, "accessory_beret"))
        assertEquals(null, fixture.companion(reopened).observeEquipment(userId).first().accessoryId)
        assertEquals("accessory_glasses", fixture.companion(reopened).observeEquipment(userId).first().eyewearId)
    }

    @Test
    fun fiveDecorations_fillDistinctSlots_andSameSlotReplaces() = runBlocking {
        val (database, userId) = fixture.seededDatabase()
        listOf("decor_desk_lamp", "decor_vase", "decor_notebook", "decor_pillow", "decor_teddy").forEach { id ->
            database.exec("INSERT INTO inventory_entries (userId, itemId, quantity) VALUES ('$userId', '$id', 1)")
            assertEquals(EquipResult.Equipped, fixture.companion(database).equip(userId, id))
        }
        assertEquals(EquipResult.NotOwned, fixture.companion(database).equip(userId, "outfit_pajama"))
        val slots = database.decorationSlotDao().slotsFor(userId).map { it.slot to it.itemId }.toSet()
        assertEquals(
            setOf(
                "LAMP" to "decor_desk_lamp",
                "VASE" to "decor_vase",
                "NOTEBOOK" to "decor_notebook",
                "PILLOW" to "decor_pillow",
                "TEDDY" to "decor_teddy",
            ),
            slots,
        )
        database.exec("INSERT INTO shop_items (id, type, name, price, assetKey, isConsumable, enabled, roomSlot) VALUES ('decor_lamp_spare', 'DECORATION', 'Đèn dự phòng', 40, 'decor.desk_lamp.v1', 0, 1, 'LAMP')")
        database.exec("INSERT INTO inventory_entries (userId, itemId, quantity) VALUES ('$userId', 'decor_lamp_spare', 1)")
        assertEquals(EquipResult.Equipped, fixture.companion(database).equip(userId, "decor_lamp_spare"))
        assertEquals("decor_lamp_spare", database.decorationSlotDao().slotsFor(userId).first { it.slot == "LAMP" }.itemId)
        assertEquals(5, database.decorationSlotDao().countFor(userId))
        assertEquals(EquipResult.Equipped, fixture.companion(database).unequip(userId, "decor_vase"))
        assertTrue(database.decorationSlotDao().slotsFor(userId).none { it.slot == "VASE" })
        database.close()
        val reopened = fixture.open()
        assertEquals(4, reopened.decorationSlotDao().countFor(userId))
        assertEquals("decor_lamp_spare", reopened.decorationSlotDao().slotsFor(userId).first { it.slot == "LAMP" }.itemId)
    }
}

package io.github.tavantuan24.asalife.art

import io.github.tavantuan24.asalife.domain.model.RoomSlot
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class RoomLayoutTest {
    @Test
    fun fitAndCrop_mapCornersAndKeepBottomCenterAnchors() {
        val fit = RoomLayout.mapPoint(0f, 0f, 941f, 1672f, RoomScaleMode.FIT)
        assertEquals(0f, fit.x)
        assertEquals(0f, fit.y)
        val far = RoomLayout.mapPoint(941f, 1672f, 941f, 1672f, RoomScaleMode.FIT)
        assertEquals(941f, far.x)
        assertEquals(1672f, far.y)
        val wide = RoomLayout.mapPoint(0f, 0f, 2000f, 1672f, RoomScaleMode.FIT)
        assertTrue(wide.x > 0f)
        val cropped = RoomLayout.mapPoint(0f, 0f, 2000f, 1672f, RoomScaleMode.CROP)
        assertTrue(cropped.y < 0f)
        val lamp = RoomLayout.place(RoomSlot.LAMP, 941f, 1672f, RoomScaleMode.FIT)
        assertEquals(412f, lamp.centerX)
        assertEquals(696f, lamp.bottomY)
        assertEquals(108f, lamp.width)
        val order = RoomLayout.drawOrder(RoomSlot.entries)
        assertEquals(listOf(RoomSlot.TEDDY, RoomSlot.NOTEBOOK, RoomSlot.LAMP, RoomSlot.VASE, RoomSlot.PILLOW), order)
        val phone = RoomLayout.place(RoomSlot.PILLOW, 1080f, 2400f, RoomScaleMode.CROP)
        assertTrue(phone.width > 0f)
        assertTrue(abs(phone.centerX) < 5000f)
    }
}

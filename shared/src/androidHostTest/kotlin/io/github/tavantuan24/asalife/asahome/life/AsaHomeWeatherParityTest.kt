package io.github.tavantuan24.asalife.asahome.life

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus
import kotlinx.datetime.DatePeriod
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Review round I (tech): Kotlin half of the weather parity fixture
 * (`asahome/contract/fixtures/weather_parity_v1.json`). The engine's fallback weather
 * (RoomGuests.weather_for, used when Kotlin's value has not arrived) runs the same file in test_r9.gd,
 * so June to September both sides rain in the same short spells.
 */
class AsaHomeWeatherParityTest {
    @Test
    fun weatherFor_matchesTheSharedFixture() {
        var dir: File? = File("").absoluteFile
        var file: File? = null
        while (dir != null && file == null) {
            val f = File(dir, "asahome/contract/fixtures/weather_parity_v1.json")
            if (f.isFile) file = f
            dir = dir.parentFile
        }
        val doc = Json.parseToJsonElement(checkNotNull(file) { "weather fixture not found" }.readText()).jsonObject
        val rain = doc.getValue("rain").jsonArray.map { it.jsonPrimitive.content }.toSet()
        var d = LocalDate.parse(doc.getValue("from").jsonPrimitive.content)
        val to = LocalDate.parse(doc.getValue("to").jsonPrimitive.content)
        val bad = mutableListOf<String>()
        var n = 0
        while (d <= to) {
            val want = if (d.toString() in rain) AsaHomeLifeExtras.RAIN else AsaHomeLifeExtras.CLEAR
            if (AsaHomeLifeExtras.weatherFor(d.toString()) != want) bad += d.toString()
            n++
            d = d.plus(DatePeriod(days = 1))
        }
        assertEquals(emptyList(), bad.take(5), "Kotlin weatherFor disagrees with the fixture")
        assertTrue(n > 400)
        assertTrue(rain.count { AsaHomeLifeRoundH.inRainSeason(LocalDate.parse(it)) } > 20)
    }
}

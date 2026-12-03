package io.github.tavantuan24.asalife.alarm

import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Instant
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], manifest = Config.NONE)
class AlarmWeatherTest {
    @get:Rule
    val temporary = TemporaryFolder()

    @Test
    fun weatherUsesForecastCityDate_andRejectsStaleDataOrAnotherCity() {
        val now = Instant.parse("2026-11-26T19:15:00Z")
        val fetchedAt = Instant.parse("2026-11-26T12:00:00Z").toEpochMilliseconds()
        val directory = temporary.newFolder("briefing")
        val weather = AlarmWeather(directory)
        val weatherDir = File(directory, "weather").apply { mkdirs() }
        File(weatherDir, "${wakeUpCacheKey("đà nẵng")}.json").writeText(
            """
            {
              "fetchedAt": $fetchedAt,
              "place": {"name": "Đà Nẵng"},
              "response": {
                "timezone": "Asia/Ho_Chi_Minh",
                "daily": {
                  "time": ["2026-11-26", "2026-11-27"],
                  "weather_code": [0, 61],
                  "temperature_2m_min": [20, 24],
                  "temperature_2m_max": [28, 32],
                  "precipitation_probability_max": [0, 75],
                  "uv_index_max": [9, 4]
                }
              }
            }
            """.trimIndent(),
        )
        assertEquals(
            "Hôm nay ở Đà Nẵng có mưa, khoảng 24 đến 32 độ, khả năng mưa 75 phần trăm. " +
                "Thời tiết dễ chịu, cậu mặc gì thoải mái là xinh rồi nè. Cậu nhớ mang ô hoặc áo mưa theo nha.",
            weather.speech("Đà Nẵng", now, now),
        )
        assertNull(weather.speech("Hà Nội", now, now))
        val afterExpiry = Instant.parse("2026-11-27T12:01:00Z")
        assertNull(weather.speech("Đà Nẵng", afterExpiry, afterExpiry))
    }
}

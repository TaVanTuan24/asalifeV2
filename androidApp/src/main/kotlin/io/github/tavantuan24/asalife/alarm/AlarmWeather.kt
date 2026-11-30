package io.github.tavantuan24.asalife.alarm

import android.net.Uri
import android.util.AtomicFile
import io.github.tavantuan24.asalife.domain.alarm.asaWakeUpWeather
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import org.json.JSONObject

internal class AlarmWeather(cache: File) {
    private val directory = File(cache, "weather")

    fun refresh(city: String, now: Instant, target: Instant) {
        val file = file(city)
        val cached = read(file)
        val age = cached?.let { now - Instant.fromEpochMilliseconds(it.getLong("fetchedAt")) }
        if (age != null && !age.isNegative() &&
            (age < 1.hours || (age < 3.hours && forecast(cached, target) != null))
        ) return

        val place = cached?.optJSONObject("place") ?: findPlace(city) ?: return
        val forecastUrl = Uri.parse("https://api.open-meteo.com/v1/forecast").buildUpon()
            .appendQueryParameter("latitude", place.getDouble("latitude").toString())
            .appendQueryParameter("longitude", place.getDouble("longitude").toString())
            .appendQueryParameter("daily", "weather_code,temperature_2m_min,temperature_2m_max,precipitation_probability_max,uv_index_max")
            .appendQueryParameter("timezone", "auto")
            .appendQueryParameter("forecast_days", "8")
            .build()
        val response = get(forecastUrl)
        val record = JSONObject()
            .put("place", place)
            .put("response", response)
            .put("fetchedAt", now.toEpochMilliseconds())
        directory.mkdirs()
        file.writeBytes(record.toString().encodeToByteArray())
    }

    fun speech(city: String, now: Instant, target: Instant): String? {
        if (city.isBlank()) return null
        val record = read(file(city)) ?: return null
        val age = now - Instant.fromEpochMilliseconds(record.optLong("fetchedAt"))
        // A forecast from the evening before is still good for the morning.
        if (age.isNegative() || age > 24.hours) return null
        return forecast(record, target)
    }

    private fun forecast(record: JSONObject, target: Instant): String? {
        val result = record.getJSONObject("response")
        val zone = TimeZone.of(result.getString("timezone"))
        val date = target.toLocalDateTime(zone).date.toString()
        val daily = result.getJSONObject("daily")
        val dates = daily.getJSONArray("time")
        val index = (0 until dates.length()).firstOrNull { dates.getString(it) == date } ?: return null
        fun value(field: String): Int? = daily.optJSONArray(field)?.optDouble(index)
            ?.takeIf { it.isFinite() }?.roundToInt()
        return asaWakeUpWeather(
            city = record.getJSONObject("place").getString("name"),
            code = value("weather_code"),
            low = value("temperature_2m_min"),
            high = value("temperature_2m_max"),
            rainPercent = value("precipitation_probability_max"),
            uvIndex = value("uv_index_max"),
        )
    }

    private fun findPlace(city: String): JSONObject? {
        val url = Uri.parse("https://geocoding-api.open-meteo.com/v1/search").buildUpon()
            .appendQueryParameter("name", city)
            .appendQueryParameter("count", "5")
            .appendQueryParameter("language", "vi")
            .build()
        val candidates = get(url).optJSONArray("results") ?: return null
        val places = (0 until candidates.length()).mapNotNull { candidates.optJSONObject(it) }
        return places.firstOrNull { it.optString("name").equals(city, ignoreCase = true) }
            ?: places.firstOrNull()
    }

    private fun file(city: String) = AtomicFile(File(directory, "${wakeUpCacheKey(city.trim().lowercase())}.json"))

    private fun read(file: AtomicFile): JSONObject? =
        runCatching { JSONObject(file.baseFile.readText(Charsets.UTF_8)) }.getOrNull()

    private fun get(uri: Uri): JSONObject {
        val connection = URL(uri.toString()).openConnection() as HttpURLConnection
        return try {
            connection.connectTimeout = 4_000
            connection.readTimeout = 4_000
            if (connection.responseCode != HttpURLConnection.HTTP_OK) throw IOException("Weather request failed")
            JSONObject(connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() })
        } finally {
            connection.disconnect()
        }
    }
}

internal fun AtomicFile.writeBytes(bytes: ByteArray) {
    val output = startWrite()
    try {
        output.write(bytes)
        finishWrite(output)
    } catch (error: Exception) {
        failWrite(output)
        throw error
    }
}

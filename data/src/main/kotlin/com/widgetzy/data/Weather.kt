package com.widgetzy.data

import android.content.Context
import com.widgetzy.catalog.Place
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.Locale
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** One forecast step covering [hours] hours from [time] (epoch seconds). Temperatures are Celsius. */
@Serializable
data class Step(
    val time: Long,
    val hours: Int,
    val temp: Float,
    val low: Float,
    val high: Float,
    val symbol: String,
    /** Millimetres per hour. */
    val rain: Float,
    /** Metres per second. */
    val wind: Float,
    val windFrom: Float,
    val humidity: Float,
    val pressure: Float,
    val cloud: Float,
    val uv: Float?,
)

@Serializable
data class Forecast(
    val steps: List<Step> = emptyList(),
    val fetchedAt: Long = 0,
    val expires: Long = 0,
    val lastModified: String? = null,
    val triedAt: Long = 0,
)

data class Day(val date: LocalDate, val low: Float, val high: Float, val symbol: String, val rain: Float)

class Weather(val place: Place, val now: Step, val steps: List<Step>, val days: List<Day>, val fahrenheit: Boolean, val zone: ZoneId) {
    /** What it feels like (Steadman's apparent temperature), from temperature, humidity and wind. */
    val feels: Float = run {
        val vapour = now.humidity / 100 * 6.105 * exp(17.27 * now.temp / (237.7 + now.temp))
        (now.temp + 0.33 * vapour - 0.70 * now.wind - 4.0).toFloat()
    }

    val dewPoint: Float get() = now.temp - (100 - now.humidity) / 5

    fun degrees(celsius: Float): Int = (if (fahrenheit) celsius * 9 / 5 + 32 else celsius).roundToInt()

    fun at(step: Step): ZonedDateTime = Instant.ofEpochSecond(step.time).atZone(zone)

    companion object {
        /** Null when the saved forecast no longer covers the present. */
        fun from(forecast: Forecast, place: Place, now: ZonedDateTime, fahrenheit: Boolean): Weather? {
            val seconds = now.toEpochSecond()
            val current = forecast.steps.lastOrNull { it.time <= seconds } ?: return null
            if (current.time + current.hours * 3600L <= seconds) return null
            val days = forecast.steps.groupBy { Instant.ofEpochSecond(it.time).atZone(now.zone).toLocalDate() }
                .filterKeys { it >= now.toLocalDate() }
                .filter { (_, steps) -> steps.sumOf { it.hours } >= 12 || steps.first().time <= seconds }
                .toSortedMap().map { (date, steps) ->
                    val noon = date.atTime(12, 0).atZone(now.zone).toEpochSecond()
                    val midday = steps.lastOrNull { it.time <= noon } ?: steps.first()
                    val rain = steps.sumOf { it.rain * it.hours.toDouble() }.toFloat()
                    Day(date, steps.minOf { it.low }, steps.maxOf { it.high }, midday.symbol, rain)
                }
            return Weather(place, current, forecast.steps.dropWhile { it.time < current.time }, days, fahrenheit, now.zone)
        }
    }
}

/** Icon and plain name for a MET Norway symbol such as "lightrainshowers_day". */
object Conditions {
    fun icon(symbol: String): String {
        val night = symbol.endsWith("_night")
        return when {
            "thunder" in symbol -> "cloud-lightning"
            "snow" in symbol || "sleet" in symbol -> "cloud-snow"
            "rain" in symbol -> "cloud-rain"
            "fog" in symbol -> "cloud-fog"
            symbol.startsWith("clearsky") -> if (night) "moon" else "sun"
            symbol.startsWith("cloudy") -> "cloud"
            else -> if (night) "cloud-moon" else "cloud-sun"
        }
    }

    fun name(symbol: String): String = when {
        "thunder" in symbol -> "thunder"
        "snow" in symbol -> "snow"
        "sleet" in symbol -> "sleet"
        "heavyrain" in symbol -> "heavy rain"
        "lightrain" in symbol -> "light rain"
        "rain" in symbol -> "rain"
        "fog" in symbol -> "fog"
        symbol.startsWith("clearsky") -> "clear"
        symbol.startsWith("fair") -> "mostly clear"
        symbol.startsWith("partlycloudy") -> "partly cloudy"
        else -> "cloudy"
    }
}

/** Forecasts from MET Norway (api.met.no): free, also for paid apps, under CC BY 4.0. */
class WeatherRepository(private val context: Context, private val stores: Stores) {
    suspend fun cached(place: Place): Forecast? = stores.cache.data.first().weather[key(place)]

    fun isStale(forecast: Forecast?, now: Long = System.currentTimeMillis()): Boolean =
        forecast == null || (now > forecast.expires && now - forecast.triedAt > RETRY)

    /** Downloads a forecast if the saved one has run out. Returns whether anything new arrived. */
    suspend fun refresh(place: Place): Boolean {
        val old = cached(place)
        val now = System.currentTimeMillis()
        if (!isStale(old, now)) return false
        // Marked first, so a failing or slow server is not asked again and again.
        save(place, (old ?: Forecast()).copy(triedAt = now))
        val fresh = try {
            withContext(Dispatchers.IO) { download(place, old, now) }
        } catch (_: IOException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        } ?: return false
        save(place, fresh)
        return true
    }

    private suspend fun save(place: Place, forecast: Forecast) {
        stores.cache.updateData { cache ->
            val recent = cache.weather.filterValues { it.triedAt > forecast.triedAt - KEEP }
            cache.copy(weather = recent + (key(place) to forecast))
        }
    }

    private fun download(place: Place, old: Forecast?, now: Long): Forecast? {
        val url = URL("https://api.met.no/weatherapi/locationforecast/2.0/complete?" + key(place))
        val connection = url.openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 10_000
            connection.readTimeout = 15_000
            val contact = context.getString(R.string.weather_contact)
            connection.setRequestProperty("User-Agent", "Widgetzy/1.0 com.widgetzy.widgets $contact".trim())
            old?.lastModified?.takeIf { old.steps.isNotEmpty() }?.let { connection.setRequestProperty("If-Modified-Since", it) }
            val expires = maxOf(httpDate(connection.getHeaderField("Expires")) ?: 0L, now + minimumAge(place))
            return when (connection.responseCode) {
                200, 203 -> {
                    val steps = parse(connection.inputStream.bufferedReader().use { it.readText() })
                    // Hours already past stay, so today's low and high cover the whole day.
                    val first = steps.firstOrNull()?.time ?: return null
                    val past = old?.steps.orEmpty().filter { it.time < first && it.time > now / 1000 - 24 * 3600 }
                    Forecast(past + steps, now, expires, connection.getHeaderField("Last-Modified"), now)
                }

                304 -> old?.copy(fetchedAt = now, expires = expires, triedAt = now)

                else -> null
            }
        } finally {
            connection.disconnect()
        }
    }

    companion object {
        private const val RETRY = 15 * 60_000L
        private const val KEEP = 7 * 24 * 3600_000L

        /** Two decimals: about a kilometre, which a forecast can't tell apart and which keeps the exact spot private. */
        internal fun key(place: Place) = String.format(Locale.ROOT, "lat=%.2f&lon=%.2f", place.lat, place.lon)

        /** MET Norway's own minimum: half an hour in the Nordic region, three hours elsewhere. */
        internal fun minimumAge(place: Place): Long =
            if (place.lat in 54.0..72.0 && place.lon in 4.0..32.0) 30 * 60_000L else 3 * 3600_000L

        private fun httpDate(text: String?): Long? = try {
            text?.let { ZonedDateTime.parse(it, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant().toEpochMilli() }
        } catch (_: DateTimeParseException) {
            null
        }

        internal fun parse(text: String): List<Step> {
            val series = Json.parseToJsonElement(text).jsonObject.getValue("properties").jsonObject.getValue("timeseries").jsonArray
            return series.mapNotNull { element ->
                val entry = element.jsonObject
                val data = entry.getValue("data").jsonObject
                val instant = data.getValue("instant").jsonObject.getValue("details").jsonObject
                val hour = data["next_1_hours"]?.jsonObject
                val six = data["next_6_hours"]?.jsonObject
                val next = hour ?: six ?: return@mapNotNull null
                val span = if (hour != null) 1 else 6
                val details = next["details"]?.jsonObject
                val temp = instant.number("air_temperature") ?: return@mapNotNull null
                Step(
                    time = Instant.parse(entry.getValue("time").jsonPrimitive.content).epochSecond,
                    hours = span,
                    temp = temp,
                    low = if (span == 6) minOf(temp, details?.number("air_temperature_min") ?: temp) else temp,
                    high = if (span == 6) maxOf(temp, details?.number("air_temperature_max") ?: temp) else temp,
                    symbol = next["summary"]?.jsonObject?.get("symbol_code")?.jsonPrimitive?.content ?: "cloudy",
                    rain = (details?.number("precipitation_amount") ?: 0f) / span,
                    wind = instant.number("wind_speed") ?: 0f,
                    windFrom = instant.number("wind_from_direction") ?: 0f,
                    humidity = instant.number("relative_humidity") ?: 0f,
                    pressure = instant.number("air_pressure_at_sea_level") ?: 0f,
                    cloud = instant.number("cloud_area_fraction") ?: 0f,
                    uv = instant.number("ultraviolet_index_clear_sky"),
                )
            }
        }

        private fun JsonObject.number(name: String): Float? = get(name)?.jsonPrimitive?.content?.toFloatOrNull()
    }
}

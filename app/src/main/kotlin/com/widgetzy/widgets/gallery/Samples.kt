package com.widgetzy.widgets.gallery

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import com.widgetzy.catalog.CalcState
import com.widgetzy.catalog.Field
import com.widgetzy.catalog.Place
import com.widgetzy.catalog.Reading
import com.widgetzy.catalog.Source
import com.widgetzy.catalog.Task
import com.widgetzy.catalog.WidgetConfig
import com.widgetzy.catalog.WidgetDef
import com.widgetzy.data.AppEntry
import com.widgetzy.data.Battery
import com.widgetzy.data.BatterySample
import com.widgetzy.data.DataLoader
import com.widgetzy.data.DataState
import com.widgetzy.data.Event
import com.widgetzy.data.Forecast
import com.widgetzy.data.Music
import com.widgetzy.data.PhoneSources
import com.widgetzy.data.Sky
import com.widgetzy.data.Step
import com.widgetzy.data.Usage
import com.widgetzy.data.Volume
import com.widgetzy.data.Weather
import com.widgetzy.data.WidgetData
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit
import kotlin.math.max
import kotlin.math.sin

/**
 * Made-up data for previews in the app. It lives in the app module, which the widget engine can't
 * see, so a placed widget has no way to show it.
 */
object Samples {
    private val PLACE = Place("Lisbon", 38.72, -9.14)
    private const val NOTE = "Call the framer about the poster"

    /** Fills only what the user hasn't, so a preview shows their own choices as soon as they make them. */
    fun fill(def: WidgetDef, config: WidgetConfig, now: ZonedDateTime): WidgetConfig {
        val today = now.toLocalDate().toEpochDay()
        return config.copy(
            zones = if (Field.ZONES in def.fields && config.zones.size < 2) listOf("Asia/Kolkata", "America/New_York") else config.zones,
            photos = config.photos.ifEmpty { listOf("1", "2", "3", "4", "5") },
            text = config.text.ifBlank { NOTE },
            title = config.title.ifBlank {
                when (def.id) {
                    "photo-polaroid" -> "Summer, north shore"
                    "counter" -> "Pages read"
                    "habit-grid" -> "Morning run"
                    "countdown-days", "countdown-dots" -> "the trip"
                    "task-list" -> "Today"
                    else -> ""
                }
            },
            date = config.date ?: (today + 38),
            tasks = config.tasks.ifEmpty {
                listOf("Water the plants", "Send the invoice", "Book train tickets", "Pick up the parcel", "Reply to Maya")
                    .mapIndexed { i, text -> Task(i.toLong(), text, i == 3) }
            },
            count = if (config.count == 0) 128 else config.count,
            days = config.days.ifEmpty { (0..125L).filter { it < 9 || it * 7 % 11 > 3 }.map { today - it }.toSet() },
            calc = if (config.calc == CalcState()) CalcState("1280×12", "") else config.calc,
            elapsed = if (config.elapsed == 0L) 754_000 else config.elapsed,
            reading = config.reading ?: Reading(now.toInstant().toEpochMilli(), 47f, 2.4f, -3.1f),
        )
    }

    fun data(context: Context, def: WidgetDef, config: WidgetConfig, now: ZonedDateTime, is24Hour: Boolean, fahrenheit: Boolean = false): DataState.Ready {
        val filled = fill(def, config, now)
        val source = def.source
        return DataState.Ready(
            WidgetData(
                now = now,
                config = filled,
                is24Hour = is24Hour,
                nextAlarm = now.truncatedTo(ChronoUnit.DAYS).plusDays(1).withHour(6).withMinute(30),
                weather = if (source == Source.WEATHER) weather(now, config.place ?: PLACE, fahrenheit) else null,
                sky = if (source == Source.SKY) Sky(now, config.place ?: PLACE) else null,
                music = if (source == Source.MUSIC) {
                    Music("Slow Tide", "The Harbour Lights", "Evening Maps", picture(1), true, 98_000, 224_000)
                } else {
                    null
                },
                volume = Volume(9, 15),
                battery = Battery(72, false, 29.4f, null),
                batteryLog = if (source == Source.BATTERY) battery(now) else emptyList(),
                storage = Usage(83_000_000_000, 128_000_000_000),
                memory = Usage(4_700_000_000, 8_000_000_000),
                events = if (source == Source.CALENDAR) events(now) else emptyList(),
                photos = if (source == Source.PHOTOS) (0..4).map(::picture) else emptyList(),
                apps = if (source == Source.APPS) apps(context, def, config) else emptyList(),
            ),
        )
    }

    private fun weather(now: ZonedDateTime, place: Place, fahrenheit: Boolean): Weather {
        val start = now.truncatedTo(ChronoUnit.HOURS)
        val steps = (0 until 200).map { i ->
            val time = start.plusHours(i.toLong())
            val temp = (17 + 6 * sin((time.hour - 9) / 24.0 * 2 * Math.PI) + 2.5 * sin(i / 31.0)).toFloat()
            val rain = max(0.0, 2.6 * sin((i - 3) / 3.0) - i / 30.0).toFloat().takeIf { i < 12 } ?: 0f
            val light = if (time.hour in 7..19) "day" else "night"
            val symbol = if (rain > 0.1f) "rain" else if (i / 24 % 3 == 1) "cloudy" else if (i / 24 % 3 == 2) "clearsky_$light" else "partlycloudy_$light"
            Step(time.toEpochSecond(), 1, temp, temp, temp, symbol, rain, 5.2f, 285f, 68f, 1016f, 45f, 4f)
        }
        return checkNotNull(Weather.from(Forecast(steps), place, now, fahrenheit))
    }

    private fun battery(now: ZonedDateTime) = (0..94).map { i ->
        val percent = if (i < 30) 64 - i else if (i < 44) 34 + (i - 30) * 5 else 100 - (i - 44) * 28 / 50
        BatterySample(now.minusMinutes((95 - i) * 15L).toInstant().toEpochMilli(), percent.coerceIn(1, 100), i in 30..43)
    }

    private fun events(now: ZonedDateTime): List<Event> {
        val day = now.truncatedTo(ChronoUnit.DAYS)
        fun event(id: Long, title: String, days: Long, hour: Double, hours: Double, color: Int, place: String = "") =
            day.plusDays(days).plusMinutes((hour * 60).toLong()).let { Event(id, title, it, it.plusMinutes((hours * 60).toLong()), false, color, place) }
        // Set around the present, so that previews always have something past, current and ahead.
        val hour = now.hour.toDouble().coerceIn(9.0, 17.0)
        return listOf(
            event(1, "Team check-in", 0, hour - 1, 0.75, 0xFF5BC0FF.toInt()),
            event(2, "Design review", 0, hour + 1.5, 1.0, 0xFFFF7EB6.toInt(), "Room 4"),
            event(3, "Lunch with Ines", 0, hour + 3.5, 1.0, 0xFFFFC93C.toInt()),
            event(4, "Dentist", 1, 9.5, 0.5, 0xFF7CF29A.toInt()),
            event(5, "Quarterly planning", 1, 13.0, 2.0, 0xFF8EA2FF.toInt()),
            event(6, "Climbing", 2, 18.0, 1.5, 0xFFFF6B4A.toInt()),
        )
    }

    private fun apps(context: Context, def: WidgetDef, config: WidgetConfig): List<AppEntry> {
        val phone = PhoneSources(context)
        if (def.id == "google-apps") return DataLoader.GOOGLE_APPS.map { (id, name) -> phone.app(id, name, 144) }
        val chosen = config.apps.ifEmpty { phone.launchable().take(4).map { it.first } }
        return chosen.map { phone.app(it, null, 144) }.ifEmpty { listOf("Mail", "Maps", "Notes", "Radio").map { AppEntry(it, it, null) } }
    }

    private val pictures = arrayOfNulls<Bitmap>(5)

    /** Five simple landscapes, drawn here so that the app ships no one's photos. */
    private fun picture(index: Int): Bitmap = synchronized(pictures) {
        pictures[index] ?: paint(index).also { pictures[index] = it }
    }

    private fun paint(index: Int): Bitmap {
        val size = 480
        val side = size.toFloat()
        val (top, low, sun, hills) = listOf(
            listOf(0xFF2B4C7E, 0xFFF3A76B, 0xFFFFE3B0, 0xFF22324F), listOf(0xFF1D1B4C, 0xFFD6517D, 0xFFFFB38A, 0xFF2A1440),
            listOf(0xFF7EC4E8, 0xFFE9F3EE, 0xFFFFFFFF, 0xFF2F6B5E), listOf(0xFF0E2238, 0xFF2E7F93, 0xFFE8F2E6, 0xFF0A2A33),
            listOf(0xFFF2B84B, 0xFFF7E3B5, 0xFFFFFFFF, 0xFF9A4B32),
        )[index].map { it.toInt() }
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val pen = Paint(Paint.ANTI_ALIAS_FLAG)
        pen.shader = LinearGradient(0f, 0f, 0f, side * 0.75f, top, low, Shader.TileMode.CLAMP)
        canvas.drawPaint(pen)
        pen.shader = null
        pen.color = sun
        canvas.drawCircle(side * (0.3f + index * 0.1f), side * 0.42f, side * 0.10f, pen)
        for (layer in 0..2) {
            pen.color = androidx.core.graphics.ColorUtils.blendARGB(low, hills, 0.45f + layer * 0.27f)
            canvas.drawPath(
                Path().apply {
                    moveTo(0f, side)
                    for (x in 0..size step 8) {
                        val wave = sin(x / (70.0 + layer * 25) + index * 1.7 + layer * 2.1) + 0.5 * sin(x / 31.0 + index + layer)
                        lineTo(x.toFloat(), side * (0.58f + layer * 0.13f) - (wave * side * (0.055 - layer * 0.008)).toFloat())
                    }
                    lineTo(side, side)
                    close()
                },
                pen,
            )
        }
        return bitmap
    }
}

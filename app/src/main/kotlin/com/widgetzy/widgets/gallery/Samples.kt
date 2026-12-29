package com.widgetzy.widgets.gallery

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import com.widgetzy.catalog.CalcState
import com.widgetzy.catalog.Contact
import com.widgetzy.catalog.Field
import com.widgetzy.catalog.Game
import com.widgetzy.catalog.Games
import com.widgetzy.catalog.Link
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
import com.widgetzy.data.Device
import com.widgetzy.data.Event
import com.widgetzy.data.Forecast
import com.widgetzy.data.Music
import com.widgetzy.data.PhoneSources
import com.widgetzy.data.Sky
import com.widgetzy.data.Sound
import com.widgetzy.data.Step
import com.widgetzy.data.Usage
import com.widgetzy.data.Volume
import com.widgetzy.data.Weather
import com.widgetzy.data.WidgetData
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit
import kotlin.math.max
import kotlin.math.sin
import kotlin.random.Random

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
            zones = if (Field.ZONES in def.fields && config.zones.size < 2) listOf("Asia/Kolkata", "America/New_York", "Asia/Tokyo", "Europe/London", "Australia/Sydney").take(max(2, def.limit)) else config.zones,
            photos = config.photos.ifEmpty { listOf("1", "2", "3", "4", "5") },
            text = config.text.ifBlank { if (def.id.startsWith("qr")) "https://example.com/hello" else NOTE },
            title = config.title.ifBlank {
                when (def.id) {
                    "photo-polaroid", "photo-date" -> "Summer, north shore"
                    "counter", "counter-wide" -> "Pages read"
                    "habit-week", "habit-month" -> "Guitar"
                    "tally" -> "Laps"
                    "goal-ring" -> "Lessons"
                    "savings" -> "New bike"
                    "reading" -> "The long novel"
                    "countdown-ring", "countdown-strip", "countdown-board" -> "the trip"
                    "days-since" -> "moving in"
                    "qr-card" -> "Guest page"
                    "habit-grid" -> "Morning run"
                    "countdown-days", "countdown-dots" -> "the trip"
                    "task-list" -> "Today"
                    else -> ""
                }
            },
            date = config.date ?: (if (def.id == "days-since") today - 412 else if (def.id == "age") today - 11_300 else today + 38),
            tasks = config.tasks.ifEmpty {
                listOf("Water the plants", "Send the invoice", "Book train tickets", "Pick up the parcel", "Reply to Maya")
                    .mapIndexed { i, text -> Task(i.toLong(), text, i == 3) }
            },
            count = if (config.count != 0) config.count else when (def.id) {
                "tally" -> 18
                "goal-ring" -> 5
                "spend-month" -> 342
                "budget-bar" -> 265
                "savings" -> 1_240
                "reading" -> 212
                else -> if (def.source == Source.NONE) 0 else 128
            },
            counted = if (config.count == 0) today else config.counted,
            goal = if (config.goal > 0) config.goal else when (def.id) {
                "goal-ring" -> 8
                "budget-bar" -> 600
                "savings" -> 2_000
                else -> 380
            },
            contacts = config.contacts.ifEmpty { listOf("Maya Costa", "Leo", "Ines Duarte", "Omar").map { Contact(it, "+351 210 000 000") } },
            links = config.links.ifEmpty {
                if (Field.PLACES in def.fields) listOf(Link("Home", "12 Hill Street"), Link("Work", "4 Quay Road"), Link("Gym", "Park Lane"))
                else listOf(Link("News", "https://example.com"), Link("Recipes", "https://example.org"), Link("Work wiki", "https://example.net"), Link("Bank", "https://example.edu"))
            },
            numbers = config.numbers.ifEmpty {
                when (def.id) {
                    "focus", "focus-wide" -> now.toInstant().toEpochMilli().let { mapOf("until" to it + 1_094_000, "length" to 1_500_000L, "day" to today, "done" to 2L) }
                    "tip" -> mapOf("bill" to 6480L, "tip" to 15L, "people" to 3L)
                    "convert" -> mapOf("value" to 42L)
                    "scoreboard" -> mapOf("a" to 21L, "b" to 17L)
                    else -> emptyMap()
                }
            },
            days = config.days.ifEmpty { (0..125L).filter { it < 9 || it * 7 % 11 > 3 }.map { today - it }.toSet() },
            calc = if (config.calc == CalcState()) CalcState("1280×12", "") else config.calc,
            elapsed = if (config.elapsed == 0L) 754_000 else config.elapsed,
            names = config.names.ifEmpty { listOf("Maya", "Leo", "Ines", "Omar", "Priya", "Tom", "Sofia") },
            game = if (config.game == Game()) game(def.id) else config.game,
            reading = config.reading ?: Reading(now.toInstant().toEpochMilli(), 47f, 2.4f, -3.1f, 420f, 1016.4f, 46f),
        )
    }

    /** A game in progress, so that the gallery shows more than an empty board. */
    private fun game(id: String): Game = when (id) {
        "coin-toss" -> Game(listOf(0))
        "die-one" -> Game(listOf(5), turn = 2)
        "dice-two" -> Game(listOf(6, 3))
        "dice-five" -> Game(listOf(6, 2, 6, 6, 1), marks = listOf(0, 2, 3))
        "dice-twenty" -> Game(listOf(17))
        "random-number" -> Game(listOf(42), marks = listOf(7, 91, 18, 66, 35))
        "pick-wheel", "pick-reel" -> Game(listOf(2), turn = 1)
        "team-split" -> Game(listOf(3, 0, 5, 6, 1, 4, 2))
        "eight-ball" -> Game(listOf(4))
        "yes-no" -> Game(listOf(0))
        "bottle-spin" -> Game(listOf(58))
        "slot-machine" -> Game(listOf(0, 0, 3), score = 14, turn = 9, over = true)
        "rock-paper" -> Game(listOf(0, 2), score = 5, best = 3)
        "card-draw" -> Game(listOf(24), hidden = List(30) { it })
        "higher-lower" -> Game(listOf(5, 9), score = 4, best = 11)
        "guess-number" -> Game(listOf(66), listOf(71), listOf(50, 80), best = 5)
        "tic-tac-toe" -> Game(listOf(1, 0, 2, 0, 1, 0, 0, 2, 0), score = 4, best = 2)
        "game-2048" -> Game(listOf(2, 4, 0, 0, 8, 16, 2, 0, 64, 32, 8, 4, 512, 128, 64, 16), score = 5_284, best = 12_660)
        "lights-out" -> Game(listOf(0, 1, 0, 0, 0, 1, 1, 1, 0, 0, 0, 1, 0, 1, 0, 0, 0, 1, 1, 1, 0, 0, 0, 1, 0), turn = 6, best = 9)
        "memory-match" -> Game(listOf(6), listOf(0, 3, 5, 1, 2, 0, 7, 4, 6, 1, 3, 2, 4, 5, 6, 7), listOf(0, 5, 3, 9, 4, 11), turn = 8, best = 14)
        "truth-dare" -> Game(listOf(1, 4))
        "fortune-cookie" -> Game(listOf(5))
        "minesweeper" -> Games.press("minesweeper", Games.press("minesweeper", Game(), "new"), "24", random = Random(5))
            .let { it.copy(values = it.values.toMutableList().also { cells -> it.hidden.take(2).forEach { mine -> cells[mine] = 2 } }) }

        "connect-four" -> Game(List(42) { mapOf(38 to 1, 31 to 2, 39 to 2, 37 to 1, 32 to 1, 24 to 1, 30 to 2, 36 to 2, 25 to 2, 40 to 1)[it] ?: 0 }, score = 3, best = 1)
        "fifteen" -> Game(listOf(1, 2, 3, 4, 5, 10, 6, 8, 9, 0, 7, 12, 13, 14, 11, 15), turn = 31, best = 88)
        else -> Game()
    }

    fun data(context: Context, def: WidgetDef, config: WidgetConfig, now: ZonedDateTime, is24Hour: Boolean, fahrenheit: Boolean = false, motion: Float? = null): DataState.Ready {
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
                battery = Battery(72, false, 29.4f, null, 3.94f, -312, "Good", 214, "Li-ion"),
                sound = Sound(mapOf("media" to Volume(9, 15), "ring" to Volume(5, 7), "alarm" to Volume(6, 7), "call" to Volume(3, 5)), true, false),
                device = Device("Example", "Phone", "16", "2026-09-05", 312_000_000, com.widgetzy.data.Link.WIFI, false, false, 240, 48, 1_830_000_000, 9_420_000_000, false),
                batteryLog = if (source == Source.BATTERY) battery(now) else emptyList(),
                storage = Usage(83_000_000_000, 128_000_000_000),
                memory = Usage(4_700_000_000, 8_000_000_000),
                events = if (source == Source.CALENDAR) events(now) else emptyList(),
                month = if (source == Source.CALENDAR) events(now) + later(now) else emptyList(),
                photos = if (source == Source.PHOTOS) (0..4).map(::picture) else emptyList(),
                apps = if (source == Source.APPS) apps(context, def, config) else emptyList(),
                motion = motion,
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

    private fun later(now: ZonedDateTime): List<Event> {
        val day = now.truncatedTo(ChronoUnit.DAYS)
        val colors = listOf(0xFF5BC0FF, 0xFFFF7EB6, 0xFFFFC93C, 0xFF7CF29A)
        return listOf(-12, -11, -9, -6, -5, -3, -2, 4, 5, 8, 9, 9, 13, 15, 20, 24).mapIndexed { i, days ->
            val start = day.plusDays(days.toLong()).withHour(9 + i % 8)
            Event(100L + i, listOf("Book club", "Swimming", "Call with Omar", "Piano lesson")[i % 4], start, start.plusHours(1), false, colors[i % 4].toInt(), "")
        }
    }

    private fun apps(context: Context, def: WidgetDef, config: WidgetConfig): List<AppEntry> {
        val phone = PhoneSources(context)
        if (def.id == "google-apps") return DataLoader.GOOGLE_APPS.map { (id, name) -> phone.app(id, name, 144) }
        val chosen = config.apps.ifEmpty { phone.launchable().take(def.limit.coerceAtLeast(4)).map { it.first } }
        val found = chosen.map { phone.app(it, null, 144) }
        // An emulator has few apps, so names make up the rest there.
        return if (config.apps.isNotEmpty() || found.size >= 4) found else found + listOf("Mail", "Maps", "Notes", "Radio", "Camera", "Clock", "Files", "Music", "Phone", "Photos", "Chat", "Books").take(def.limit.coerceAtLeast(4) - found.size).map { AppEntry(it, it, null) }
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

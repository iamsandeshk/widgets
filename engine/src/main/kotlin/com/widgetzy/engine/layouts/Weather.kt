package com.widgetzy.engine.layouts

import com.widgetzy.data.Action
import com.widgetzy.data.Action.Kind
import com.widgetzy.data.Conditions
import com.widgetzy.data.Step
import com.widgetzy.data.Weather
import com.widgetzy.data.WidgetData
import com.widgetzy.engine.Align
import com.widgetzy.engine.Frame
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

internal val WidgetData.forecast: Weather get() = weather!!

internal fun Weather.deg(celsius: Float) = "${degrees(celsius)}°".replace('-', '−')

internal fun Weather.wind(step: Step) = if (fahrenheit) (step.wind * 2.237f).roundToInt() to "mph" else (step.wind * 3.6f).roundToInt() to "km/h"

internal fun compass(degrees: Float) = listOf("north", "north-east", "east", "south-east", "south", "south-west", "west", "north-west")[(degrees / 45).roundToInt() % 8]

internal fun Frame.refresh() = tapAll(Action(Kind.REFRESH), "Refresh the forecast")

internal fun Frame.place(weather: Weather, x: Float, y: Float, align: Align = Align.LEFT, max: Float = w / 2) =
    text(weather.place.name.substringBefore(','), x, y, 14f, look.muted, 600, align, max)

/** One entry per hour, reading six-hour steps as steady, for up to [count] hours. */
internal fun Weather.hourly(count: Int): List<Step> = steps.flatMap { step -> List(step.hours) { step.copy(time = step.time + it * 3600L) } }
    .filter { it.time + 3600 > now.time }.take(count)

internal val WEATHER: Map<String, Layout> = mapOf(
    "weather-now" to {
        val weather = it.forecast
        val value = weather.degrees(weather.now.temp).toString().replace('-', '−')
        val size = fit("$value°", w - 20, h * 0.8f, 800)
        text("$value°", 10f, 16 + size * Frame.CAPS, size, weight = 800)
        val today = weather.days.firstOrNull()
        icon(Conditions.icon(weather.now.symbol), M + 10, h - 25, 26f, look.accent)
        if (today != null) text("${weather.deg(today.high)}  ${weather.deg(today.low)}", w - M, h - 20, 16f, align = Align.RIGHT)
        refresh()
    },
    "weather-words" to { data ->
        val weather = data.forecast
        val hours = weather.hourly(12)
        val wetNow = hours.first().rain >= WET
        val change = hours.firstOrNull { (it.rain >= WET) != wetNow }
        val next = when {
            change == null && wetNow -> "wet for the *next 12 hours*"
            change == null -> "dry for the *next 12 hours*"
            wetNow -> "dry from *${data.clock(weather.at(change))}*"
            else -> "*${Conditions.name(change.symbol)}* from *${data.clock(weather.at(change))}*"
        }
        sentence("*!${weather.deg(weather.now.temp)}* and *${Conditions.name(weather.now.symbol)}* in *${weather.place.name.substringBefore(',')}*, feels like *${weather.deg(weather.feels)}*, $next")
        refresh()
    },
    "weather-rain" to { data ->
        val weather = data.forecast
        val hours = weather.hourly(12)
        val most = max(2f, hours.maxOf { it.rain })
        val step = (w - M * 2) / hours.size
        hours.forEachIndexed { i, hour ->
            val x = M + i * step + 3
            box(x, -10f, step - 6, 18f, look.track, 6f)
            if (hour.rain >= WET) box(x, -10f, step - 6, 22 + 70 * hour.rain / most, look.accent, 6f)
            if (i % 3 == 0) text(weather.at(hour).say(if (data.is24Hour) "H" else "ha").lowercase(), x + (step - 6) / 2, 113f, 12f, look.muted, 500, Align.CENTER)
        }
        val total = hours.sumOf { it.rain.toDouble() }
        text(if (total < WET) "No rain" else "%.1f mm".format(total), M, h - 17, 22f, weight = 700)
        text("next 12 hours", w - M, h - 18, 14f, look.muted, 500, Align.RIGHT)
        refresh()
    },
    "weather-curve" to { data ->
        val weather = data.forecast
        val hours = weather.hourly(25)
        val low = hours.minOf { it.temp }
        val span = max(4f, hours.maxOf { it.temp } - low)
        val top = 66f
        val floor = h - 28
        val points = hours.mapIndexed { i, hour -> M + (w - M * 2) * i / (hours.size - 1).coerceAtLeast(1) to floor - 14 - (floor - 14 - top) * (hour.temp - low) / span }
        curve(points.filterIndexed { i, _ -> i % 3 == 0 }, look.accent, 5f, h)
        val (x, y) = points.first()
        dot(x + 2, y, 7f, look.text)
        text(weather.deg(weather.now.temp), M, 44f, 38f, weight = 700)
        val warm = hours.indices.maxBy { hours[it].temp }
        text("high ${weather.deg(hours[warm].temp)} at ${data.clock(weather.at(hours[warm]))}", w - M, 32f, 14f, look.muted, 500, Align.RIGHT)
        text("low ${weather.deg(low)}", w - M, 50f, 14f, look.muted, 500, Align.RIGHT)
        for (i in 0..24 step 6) {
            val hour = hours.getOrNull(i) ?: continue
            val align = if (i == 0) Align.LEFT else if (i == 24) Align.RIGHT else Align.CENTER
            text(data.shortClock(weather.at(hour)), points[i].first, h - 12, 12f, look.text, 500, align)
        }
        refresh()
    },
    "weather-week" to { data ->
        val weather = data.forecast
        val days = weather.days.take(7)
        val low = days.minOf { it.low }
        val span = max(1f, days.maxOf { it.high } - low)
        place(weather, 20f, 34f, max = w - 40)
        val row = (h - 54) / days.size
        val left = 128f
        val right = w - 58
        days.forEachIndexed { i, day ->
            val y = 44 + row * (i + 0.5f)
            val name = if (day.date == data.now.toLocalDate()) "Today" else day.date.atStartOfDay(data.now.zone).say("EEE")
            middle(name, 20f, y, 16f, if (i == 0) look.text else look.muted, 600, Align.LEFT)
            icon(Conditions.icon(day.symbol), 82f, y, 20f, look.text)
            box(left, y - 5, right - left, 10f, look.track, 5f)
            val from = left + (right - left) * (day.low - low) / span
            val to = left + (right - left) * (day.high - low) / span
            box(from, y - 5, max(10f, to - from), 10f, look.accent, 5f)
            middle(weather.deg(day.low), left - 6, y, 14f, look.muted, 500, Align.RIGHT)
            middle(weather.deg(day.high), w - 20, y, 15f, look.text, 600, Align.RIGHT)
        }
        refresh()
    },
    "weather-wind" to {
        val weather = it.forecast
        val r = min(w, h) / 2 - 18
        val (speed, unit) = weather.wind(weather.now)
        circle(cx, cy, r, look.track, 4f)
        val towards = weather.now.windFrom + 180
        canvas.save()
        canvas.rotate(towards, cx, cy)
        path(look.accent) {
            moveTo(cx, cy - r - 13)
            lineTo(cx + 15, cy - r + 13)
            lineTo(cx, cy - r + 6)
            lineTo(cx - 15, cy - r + 13)
            close()
        }
        canvas.restore()
        middle("$speed", cx, cy - 14, 46f)
        middle(unit, cx, cy + 14, 14f, look.muted, 600)
        text("from ${compass(weather.now.windFrom)}", cx, cy + 36, 13f, look.muted, 600, Align.CENTER, r * 1.6f)
        refresh()
    },
    "weather-hours" to { data ->
        val weather = data.forecast
        val hours = weather.hourly(18).filterIndexed { i, _ -> i % 3 == 0 }.take(6)
        val low = hours.minOf { it.temp }
        val span = max(3f, hours.maxOf { it.temp } - low)
        val step = (w - 20) / hours.size
        val points = hours.mapIndexed { i, hour -> 10 + step * (i + 0.5f) to 94 - 42 * (hour.temp - low) / span }
        for (i in 1 until points.size) stroke(points[i - 1].first, points[i - 1].second, points[i].first, points[i].second, look.track, 3f)
        hours.forEachIndexed { i, hour ->
            val (x, y) = points[i]
            dot(x, y, 18f, if (i == 0) look.accent else mix(look.top, look.text, 0.17f))
            icon(Conditions.icon(hour.symbol), x, y, 20f, if (i == 0) look.onAccent else look.text)
            text(weather.deg(hour.temp), x + 2, y - 23, 14f, align = Align.CENTER)
            text(if (i == 0) "Now" else weather.at(hour).say(if (data.is24Hour) "HH" else "h a"), x, h - 16, 13f, look.muted, 500, Align.CENTER)
        }
        refresh()
    },
    "weather-humidity" to {
        val weather = it.forecast
        val level = h * (1 - weather.now.humidity / 100)
        path(look.accent(if (look.text == WHITE) 0.55f else 0.4f)) {
            moveTo(0f, level)
            cubicTo(w * 0.3f, level - 13, w * 0.6f, level + 13, w, level - 2)
            lineTo(w, h)
            lineTo(0f, h)
            close()
        }
        text("${weather.now.humidity.roundToInt()}%", M, 52f, 42f, weight = 700)
        text("humidity", M, 71f, 15f, look.text, 500)
        text("dew point ${weather.deg(weather.dewPoint)}", M, h - 17, 14f, look.text, 600)
        refresh()
    },
    "weather-bento" to { data ->
        val weather = data.forecast
        val gap = 8f
        val cell = (w - 24 - gap * 2) / 3
        val rowHeight = (h - 24 - gap * 2) / 3
        fun tile(column: Int, row: Int, columns: Int, rows: Int, color: Int): Pair<Float, Float> {
            val x = 12 + column * (cell + gap)
            val y = 12 + row * (rowHeight + gap)
            box(x, y, cell * columns + gap * (columns - 1), rowHeight * rows + gap * (rows - 1), color, 20f)
            return x to y
        }
        fun small(column: Int, row: Int, label: String, value: String, unit: String) {
            val (x, y) = tile(column, row, 1, 1, look.panel)
            text(label, x + 12, y + 24, 13f, look.muted, max = cell - 20)
            text(value, x + 12, y + rowHeight - 28, fit(value, cell - 24, 30f), weight = 700)
            text(unit, x + 12, y + rowHeight - 11, 12f, look.muted, 500, max = cell - 20)
        }
        val (x, y) = tile(0, 0, 2, 2, look.accent)
        val color = look.onAccent
        text(weather.place.name.substringBefore(','), x + 16, y + 30, 16f, color, max = cell * 2 - 60)
        icon(Conditions.icon(weather.now.symbol), x + cell * 2 + gap - 32, y + 30, 32f, color)
        text(weather.deg(weather.now.temp), x + 12, y + rowHeight * 2 - 34, 76f, color, 800)
        text("${Conditions.name(weather.now.symbol).sentenceCase}, feels ${weather.deg(weather.feels)}", x + 16, y + rowHeight * 2 - 9, 14f, color, max = cell * 2 - 24)
        val (speed, unit) = weather.wind(weather.now)
        small(2, 0, "Wind", "$speed", unit)
        small(2, 1, "Humidity", "${weather.now.humidity.roundToInt()}%", "dew ${weather.deg(weather.dewPoint)}")
        small(0, 2, "Pressure", "${weather.now.pressure.roundToInt()}", "hPa")
        small(1, 2, "UV", weather.now.uv?.let { "%.0f".format(it) } ?: "–", "clear sky")
        val rain = weather.hourly(24).sumOf { it.rain.toDouble() }
        small(2, 2, "Rain", "%.1f".format(rain), "mm in 24 h")
        refresh()
    },
)

/** Millimetres an hour from which it counts as raining. */
internal const val WET = 0.1f

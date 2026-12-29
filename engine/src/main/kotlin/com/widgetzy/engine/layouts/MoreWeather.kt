package com.widgetzy.engine.layouts

import com.widgetzy.data.Conditions
import com.widgetzy.engine.Align
import java.time.DayOfWeek
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** The weather's own colours for cold to hot, readable on dark and light cards. */
private fun heat(celsius: Float): Int {
    val stops = listOf(-10f to 0xFF7A8CFF, 5f to 0xFF5BC0FF, 15f to 0xFF6BE3B0, 23f to 0xFFFFD54A, 30f to 0xFFFF9F1C, 38f to 0xFFFF5D5D).map { (at, color) -> at to color.toInt() }
    val next = stops.indexOfFirst { it.first >= celsius }
    if (next == 0) return stops.first().second
    if (next < 0) return stops.last().second
    val (low, from) = stops[next - 1]
    val (high, to) = stops[next]
    return mix(from, to, (celsius - low) / (high - low))
}

internal val MORE_WEATHER: Map<String, Layout> = mapOf(
    "weather-strip" to {
        val weather = it.forecast
        icon(Conditions.icon(weather.now.symbol), 38f, cy, 36f, look.accent)
        val degrees = weather.deg(weather.now.temp)
        middle(degrees, 66f, cy, 40f, align = Align.LEFT)
        val x = 74 + width(degrees, 40f, 700)
        text(Conditions.name(weather.now.symbol).sentenceCase, x, cy - 2, 16f, max = w - x - 78)
        text(weather.place.name.substringBefore(','), x, cy + 17, 14f, look.muted, 500, max = w - x - 78)
        weather.days.firstOrNull()?.let { day ->
            text("↑ ${weather.deg(day.high)}", w - M, cy - 2, 16f, align = Align.RIGHT)
            text("↓ ${weather.deg(day.low)}", w - M, cy + 17, 15f, look.muted, align = Align.RIGHT)
        }
        refresh()
    },
    "weather-uv" to {
        val uv = it.forecast.now.uv ?: 0f
        val r = min(w, h) / 2 - 18
        // The official scale runs from 0 to 11 and more.
        val colors = listOf(0xFF7CF29A, 0xFFFFD54A, 0xFFFF9F1C, 0xFFFF5D5D, 0xFFB69CFF).map { color -> color.toInt() }
        for ((i, span) in listOf(0f to 3f, 3f to 6f, 6f to 8f, 8f to 11f, 11f to 12f).withIndex()) {
            arc(cx, cy + 6, r, -120 + span.first * 20 + 5, (span.second - span.first) * 20 - 10, if (uv >= span.first) colors[i] else look.track, 11f)
        }
        val (x, y) = polar(cx, cy + 6, r, -120 + min(uv, 12f) * 20)
        dot(x, y, 10f, look.top)
        dot(x, y, 7f, look.text)
        middle("${uv.roundToInt()}", cx, cy + 1, 50f)
        middle("UV, ${if (uv < 3) "low" else if (uv < 6) "moderate" else if (uv < 8) "high" else if (uv < 11) "very high" else "extreme"}", cx, h - 24, 15f, look.muted, 600)
        refresh()
    },
    "weather-pressure" to {
        val weather = it.forecast
        val r = min(w, h) / 2 - 12
        val now = weather.now.pressure
        fun angle(value: Float) = (value.coerceIn(970f, 1050f) - 1010) / 40 * 135
        ticks(cx, cy, r - 9, r, 41, 2.4f, -135f, 270f) { i -> if (i % 5 == 0) look.text else look.track }
        val (x, y) = polar(cx, cy, r - 16, angle(now))
        stroke(cx, cy, x, y, look.accent, 5f)
        dot(cx, cy, 8f, look.accent)
        val later = weather.hourly(7).last().pressure - now
        text("${now.roundToInt()}", cx, cy + 40, 24f, weight = 700, align = Align.CENTER)
        text(if (later > 1) "rising" else if (later < -1) "falling" else "steady", cx, cy + 58, 13f, look.muted, 600, Align.CENTER)
        refresh()
    },
    "weather-cloud" to {
        val cloud = it.forecast.now.cloud
        // A hundred points of sky; the covered ones are dim.
        val step = (w - 28) / 10
        val row = (h - 58) / 10
        val covered = cloud.roundToInt()
        for (i in 0 until 100) {
            val order = (i * 37 + 11) % 100
            dot(14 + step * (i % 10 + 0.5f), 14 + row * (i / 10 + 0.5f), min(step, row) * 0.38f, if (order < covered) look.track else look.accent)
        }
        text("$covered%", M, h - 16, 24f, weight = 700)
        text("cloud", w - M, h - 17, 15f, look.muted, align = Align.RIGHT)
        refresh()
    },
    "weather-range" to {
        val weather = it.forecast
        val day = weather.days.first()
        val x = 38f
        val top = 24f
        val bottom = h - 24
        // A thermometer with only today's span filled, and the present marked.
        val low = min(day.low, weather.now.temp)
        val high = max(max(day.high, weather.now.temp), low + 1)
        box(x - 9, top, 18f, bottom - top, look.track, 9f)
        canvas.save()
        canvas.clipPath(android.graphics.Path().apply { addRoundRect(x - 9, top, x + 9, bottom, 9f, 9f, android.graphics.Path.Direction.CW) })
        for (i in 0 until 20) box(x - 9, top + (bottom - top) * i / 20, 18f, (bottom - top) / 20 + 0.6f, heat(high - (high - low) * i / 19), 0f)
        canvas.restore()
        val now = bottom - 9 - (bottom - top - 18) * (weather.now.temp - low) / (high - low)
        dot(x, now, 14f, look.top)
        dot(x, now, 9f, look.text)
        text(weather.deg(high), w - M, 44f, 26f, align = Align.RIGHT)
        middle(weather.deg(weather.now.temp), w - M, cy, 40f, look.accent, 800, Align.RIGHT)
        text(weather.deg(low), w - M, h - 25, 26f, look.muted, align = Align.RIGHT)
        refresh()
    },
    "weather-tomorrow" to { data ->
        val weather = data.forecast
        val day = weather.days.firstOrNull { it.date > data.now.toLocalDate() } ?: weather.days.last()
        box(0f, 0f, w, h * 0.54f, look.accent, 0f)
        icon(Conditions.icon(day.symbol), w - 38, h * 0.27f, 44f, look.onAccent)
        text("Tomorrow", 14f, 32f, 17f, look.onAccent)
        text(Conditions.name(day.symbol), 14f, 52f, 14f, look.onAccent, 500, max = w - 78)
        text(weather.deg(day.high), 14f, h - 24, 44f, weight = 700)
        text(weather.deg(day.low), w - 14, h - 24, 24f, look.muted, align = Align.RIGHT)
        refresh()
    },
    "weather-umbrella" to { data ->
        val weather = data.forecast
        val hours = weather.hourly(12)
        val wet = hours.sumOf { it.rain.toDouble() } >= 0.5
        val first = hours.firstOrNull { it.rain >= WET }
        text(if (wet) "Yes" else "No", 13f, 64f, 60f, if (wet) look.accent else look.text, 800)
        icon("umbrella", w - 33, h - 34, 40f, if (wet) look.accent else look.track, stroke = 2.2f)
        text("umbrella", M, 88f, 15f, look.muted)
        text(if (first == null) "12 h dry" else if (first == hours.first()) "wet now" else "from ${data.shortClock(weather.at(first))}", M, h - 18, 15f)
        refresh()
    },
    "weather-wear" to {
        val weather = it.forecast
        val feels = weather.feels
        val rain = weather.hourly(8).maxOf { hour -> hour.rain } >= 0.3f
        val top = when {
            feels < 0 -> "a *winter coat*, hat and gloves"
            feels < 8 -> "a *warm coat*"
            feels < 14 -> "a *jacket*"
            feels < 19 -> "a *sweater*"
            feels < 25 -> "a *T-shirt*"
            else -> "something *light*"
        }
        sentence("Feels like *!${weather.deg(feels)}*. Wear $top${if (rain) " and take an *!umbrella*" else if ((weather.now.uv ?: 0f) >= 5) " and *!sunscreen*" else ""}.")
        refresh()
    },
    "weather-weekend" to { data ->
        val weather = data.forecast
        val today = data.now.toLocalDate()
        val days = weather.days.filter { it.date.dayOfWeek == DayOfWeek.SATURDAY || it.date.dayOfWeek == DayOfWeek.SUNDAY }.take(2)
        for (i in 0..1) {
            val day = days.getOrNull(i)
            val x = 10 + i * (w / 2 - 5)
            val width = w / 2 - 15
            val lit = day != null && day.symbol.startsWith("clearsky")
            box(x, 10f, width, h - 20, if (lit) look.accent else look.panel, 22f)
            val color = if (lit) look.onAccent else look.text
            if (day == null) {
                middle("No forecast yet", x + width / 2, cy, 14f, look.muted, 600)
                continue
            }
            text(if (day.date == today) "Today" else day.date.atStartOfDay(data.now.zone).say("EEEE"), x + 14, 36f, 16f, color)
            icon(Conditions.icon(day.symbol), x + width - 28, 78f, 34f, color)
            text(weather.deg(day.high), x + 12, 94f, 42f, color, 700)
            text(if (day.rain < 0.3f) "low ${weather.deg(day.low)}, dry" else "low ${weather.deg(day.low)}, %.0f mm".format(max(1f, day.rain)), x + 14, h - 26, 14f, color, 500, max = width - 24)
        }
        refresh()
    },
    "weather-five" to { data ->
        val weather = data.forecast
        val days = weather.days.take(5)
        val step = (w - 16) / days.size
        val low = days.minOf { it.low }
        val span = max(1f, days.maxOf { it.high } - low)
        days.forEachIndexed { i, day ->
            val x = 8 + step * (i + 0.5f)
            text(if (day.date == data.now.toLocalDate()) "Today" else day.date.atStartOfDay(data.now.zone).say("EEE"), x, 28f, 14f, if (i == 0) look.text else look.muted, align = Align.CENTER)
            icon(Conditions.icon(day.symbol), x, 50f, 24f, look.accent)
            val from = 90 + 34 * (1 - (day.high - low) / span)
            val to = 90 + 34 * (1 - (day.low - low) / span) + 8
            box(x - 5, from, 10f, to - from, look.text, 5f)
            text(weather.deg(day.high), x + 2, from - 6, 14f, align = Align.CENTER)
            text(weather.deg(day.low), x + 2, to + 15, 13f, look.muted, 500, Align.CENTER)
        }
        refresh()
    },
    "weather-gusts" to { data ->
        val weather = data.forecast
        val hours = weather.hourly(24).filterIndexed { i, _ -> i % 3 == 0 }
        val most = hours.maxOf { it.wind }
        val (peak, unit) = weather.wind(hours.maxBy { it.wind })
        text("Wind up to $peak $unit", M, 32f, 18f, weight = 700)
        val step = (w - 20) / hours.size
        hours.forEachIndexed { i, hour ->
            val x = 10 + step * (i + 0.5f)
            val size = 8 + 7 * hour.wind / max(1f, most)
            canvas.save()
            canvas.rotate(hour.windFrom + 180, x, 78f)
            path(if (hour.wind == most) look.accent else look.text) {
                moveTo(x, 78 - size)
                lineTo(x + size * 0.65f, 78 + size * 0.8f)
                lineTo(x, 78 + size * 0.4f)
                lineTo(x - size * 0.65f, 78 + size * 0.8f)
                close()
            }
            canvas.restore()
            text("${weather.wind(hour).first}", x, 119f, 15f, align = Align.CENTER)
            text(if (i == 0) "Now" else weather.at(hour).say(if (data.is24Hour) "H" else "ha").lowercase(), x, h - 16, 12f, look.muted, 500, Align.CENTER)
        }
        refresh()
    },
    "weather-wetring" to { data ->
        val weather = data.forecast
        val hours = weather.hourly(12)
        val r = min(w, h) / 2 - 16
        // Laid out like a clock face: each hour ahead sits where the hour hand will be.
        for (hour in hours) {
            val at = weather.at(hour).hour % 12
            arc(cx, cy, r, at * 30f + 3, 24f, if (hour.rain >= WET) look.accent else look.track, 13f, false)
        }
        val now = data.now.hour % 12 * 30f + data.now.minute / 2f
        val (x, y) = polar(cx, cy, r - 17, now)
        dot(x, y, 4.5f, look.text)
        val wet = hours.count { it.rain >= WET }
        middle("$wet", cx, cy - 6, 44f)
        middle(if (wet == 1) "wet hour" else "wet hours", cx, cy + 25, 14f, look.muted, 600)
        refresh()
    },
    "weather-heat" to { data ->
        val weather = data.forecast
        val hours = weather.hourly(24)
        val step = w / hours.size
        hours.forEachIndexed { i, hour -> box(i * step, 0f, step + 0.6f, h, heat(hour.temp), 0f) }
        val ink = 0xFF111113.toInt()
        for (i in 0 until hours.size step 6) {
            val x = i * step + 14
            text(weather.deg(hours[i].temp), x, 35f, 23f, ink, 700)
            text(if (i == 0) "Now" else data.shortClock(weather.at(hours[i]).withMinute(0)), x, 55f, 13f, ink, 600)
        }
        refresh()
    },
    "weather-feels" to {
        val weather = it.forecast
        val real = weather.now.temp
        val feels = weather.feels
        val gap = weather.degrees(feels) - weather.degrees(real)
        text(if (gap == 0) "Feels as it is" else if (gap > 0) "Feels warmer" else "Feels colder", M, 34f, 20f, weight = 700)
        val low = min(real, feels) - 4
        val span = max(real, feels) + 4 - low
        listOf(Triple("Real", real, look.text), Triple("Feels", feels, look.accent)).forEachIndexed { i, (name, value, color) ->
            val y = 68f + i * 38
            middle(name, M, y, 15f, look.muted, 600, Align.LEFT)
            val left = 72f
            val room = w - left - 66
            box(left, y - 8, room, 16f, look.track, 8f)
            box(left, y - 8, max(16f, room * (value - low) / span), 16f, color, 8f)
            middle(weather.deg(value), w - M, y, 22f, align = Align.RIGHT)
        }
        val (speed, unit) = weather.wind(weather.now)
        text("wind $speed $unit, humidity ${weather.now.humidity.roundToInt()}%", M, h - 16, 14f, look.muted, 500)
        refresh()
    },
    "weather-ring" to { data ->
        val weather = data.forecast
        val hours = weather.hourly(24)
        val r = min(w, h) / 2 - 60
        val low = hours.minOf { it.temp }
        val span = max(3f, hours.maxOf { it.temp } - low)
        // A 24-hour face with midnight at the top; each spoke is as long as its hour is warm.
        for (hour in hours) {
            val at = weather.at(hour).hour * 15f
            val length = 8 + 26 * (hour.temp - low) / span
            val (x1, y1) = polar(cx, cy, r - 4, at)
            val (x2, y2) = polar(cx, cy, r - 4 + length, at)
            stroke(x1, y1, x2, y2, if (hour == hours.first()) look.text else heat(hour.temp), 9f)
            if (hour.rain >= WET) polar(cx, cy, r - 16, at).let { (x, y) -> dot(x, y, 3.4f, 0xFF5BC0FF.toInt()) }
        }
        for (i in 0..3) polar(cx, cy, r + 44, i * 90f).let { (x, y) -> middle(listOf("0", "6", "12", "18")[i], x, y, 13f, look.muted, 600) }
        icon(Conditions.icon(weather.now.symbol), cx, cy - 42, 32f, look.accent)
        middle(weather.deg(weather.now.temp), cx + 5, cy + 2, 54f)
        middle(weather.place.name.substringBefore(','), cx, cy + 41, 15f, look.muted, 600, max = r * 1.5f)
        refresh()
    },
)

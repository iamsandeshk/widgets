package com.widgetzy.engine.layouts

import com.widgetzy.data.Action
import com.widgetzy.data.Action.Kind
import com.widgetzy.data.Conditions
import com.widgetzy.data.WidgetData
import com.widgetzy.data.dayFraction
import com.widgetzy.engine.Align
import com.widgetzy.engine.Frame
import com.widgetzy.engine.LiveFont
import java.time.Duration
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.WeekFields
import java.util.Locale
import kotlin.math.min

internal fun WidgetData.weekStart() = now.toLocalDate().with(WeekFields.of(Locale.getDefault()).dayOfWeek(), 1)

internal val MORE_CLOCKS: Map<String, Layout> = mapOf(
    "clock-serif" to {
        val line = look.muted
        text(it.now.say("EEEE"), cx, 32f, 17f, look.accent, align = Align.CENTER)
        stroke(cx - 90, 42f, cx + 90, 42f, line, 1.2f)
        time(cx, cy + 3, 70f, font = LiveFont.SERIF)
        stroke(cx - 90, h - 42, cx + 90, h - 42, line, 1.2f)
        text(it.now.say("d MMMM yyyy"), cx, h - 20, 16f, look.muted, align = Align.CENTER)
        alarms()
    },
    "clock-corner" to {
        time(12f, h - 58, 92f, "HH", "h", font = LiveFont.CONDENSED, align = Align.LEFT)
        time(w - 14, 34f, 44f, "mm", "mm", look.accent, LiveFont.CONDENSED, Align.RIGHT)
        text(it.now.say("EEE"), w - 14, h - 36, 15f, align = Align.RIGHT)
        text(it.now.say("d MMM"), w - 14, h - 18, 13f, look.muted, 500, Align.RIGHT)
        alarms()
    },
    "clock-greeting" to {
        val greeting = when (it.now.hour) {
            in 5..11 -> "Good morning"
            in 12..17 -> "Good afternoon"
            in 18..21 -> "Good evening"
            else -> "Good night"
        }
        icon(if (it.now.hour in 6..18) "sun" else "moon", M + 11, 30f, 22f, look.accent)
        text(greeting, M + 32, 37f, 20f, look.muted)
        time(M - 2, 87f, 76f, font = LiveFont.MEDIUM, align = Align.LEFT)
        text(it.now.say("EEEE, d MMMM"), M, h - 17, 16f, max = w - 32)
        alarms()
    },
    "clock-date" to {
        box(w / 2 + 6, 12f, w / 2 - 18, h - 24, look.accent, 24f)
        val middle = w * 0.75f - 3
        middle("${it.now.dayOfMonth}", middle, cy - 8, 78f, look.onAccent, 800)
        text(it.now.say("MMMM"), middle, h - 28, 16f, look.onAccent, align = Align.CENTER, max = w / 2 - 30)
        time(w / 4 + 1, cy - 10, 48f, font = LiveFont.CONDENSED)
        text(it.now.say("EEEE"), w / 4 + 1, h - 28, 16f, look.muted, align = Align.CENTER, max = w / 2 - 20)
        alarms()
    },
    "clock-week" to { data ->
        time(cx, 52f, 72f, font = LiveFont.CONDENSED)
        val first = data.weekStart()
        val step = (w - 24) / 7
        for (i in 0..6) {
            val day = first.plusDays(i.toLong())
            val today = day == data.now.toLocalDate()
            val x = 12 + step * i
            box(x + 3, h - 58, step - 6, 44f, if (today) look.accent else look.panel, 13f)
            middle(day.atStartOfDay(data.now.zone).say("EEEEE"), x + step / 2, h - 46, 12f, if (today) look.onAccent else look.muted, 600)
            middle("${day.dayOfMonth}", x + step / 2, h - 28, 17f, if (today) look.onAccent else look.text)
        }
        alarms()
    },
    "clock-quarters" to { data ->
        // Night, morning, afternoon and evening, each a quarter of the card.
        val icons = listOf("moon", "sunrise", "sun", "sunset")
        val gap = 3f
        for (i in 0..3) {
            val right = i == 1 || i == 2
            val low = i >= 2
            val x = if (right) cx + gap else 0f
            val y = if (low) cy + gap else 0f
            val lit = data.now.hour / 6 == i
            box(x, y, cx - gap, cy - gap, if (lit) look.accent else look.panel, 0f)
            icon(icons[i], if (right) w - 30 else 30f, if (low) h - 28 else 28f, 24f, if (lit) look.onAccent else look.muted)
        }
        box(cx - 62, cy - 25, 124f, 50f, look.top, 25f)
        time(cx, cy, 38f)
        alarms()
    },
    "clock-ticket" to { data ->
        val cut = w * 0.66f
        box(10f, 14f, w - 20, h - 28, look.accent, 18f)
        for (y in listOf(14f, h - 14)) dot(cut, y, 13f, if (y < cy) look.top else look.bottom)
        var y = 34f
        while (y < h - 32) {
            stroke(cut, y, cut, y + 5, look.onAccent and 0x66FFFFFF, 2.5f)
            y += 11
        }
        time(10 + (cut - 10) / 2, cy + 6, 64f, color = look.onAccent, font = LiveFont.CONDENSED)
        text(data.now.say("EEEE"), 26f, 38f, 15f, look.onAccent)
        val x = (cut + w - 10) / 2
        middle("${data.now.dayOfMonth}", x, cy - 4, 44f, look.onAccent, 800)
        text(data.now.say("MMM").uppercase(), x, cy + 38, 15f, look.onAccent, align = Align.CENTER)
        alarms()
    },
    "clock-terminal" to { data ->
        val field = WeekFields.of(Locale.getDefault()).weekOfWeekBasedYear()
        val rows = listOf("time" to "", "date" to data.now.say("EEE d MMM yyyy").lowercase(), "week" to "${data.now.get(field)} of ${data.now.range(field).maximum}", "day" to "${data.now.dayOfYear} of ${data.now.toLocalDate().lengthOfYear()}")
        for ((i, name) in listOf(0xFFFF5D5D, 0xFFFFC93C, 0xFF7CF29A).withIndex()) dot(20f + i * 15, 20f, 4.5f, name.toInt())
        rows.forEachIndexed { i, (name, value) ->
            val y = 50f + i * 29
            text("›", M, y, 19f, look.accent)
            text(name, M + 18, y, 18f, look.muted)
            if (value.isNotEmpty()) text(value, 96f, y, 18f, max = w - 110)
        }
        time(96f, 44f, 22f, "HH:mm:ss", "h:mm:ss", look.accent, LiveFont.MONO, Align.LEFT)
        alarms()
    },
    "clock-three" to { data ->
        val zones = data.config.zones.take(3).map { ZoneId.of(it) }
        val step = (w - 20) / zones.size
        zones.forEachIndexed { i, zone ->
            val there = data.now.withZoneSameInstant(zone)
            val x = 10 + step * (i + 0.5f)
            val day = there.hour in 6..18
            box(10 + step * i + 3, 12f, step - 6, h - 24, if (day) look.accent else look.panel, 20f)
            val color = if (day) look.onAccent else look.text
            icon(if (day) "sun" else "moon", x, 38f, 22f, color)
            clock(10 + step * i + 3, 56f, step - 6, 40f, min(32f, step * 0.31f), color = color, zone = zone.id)
            val name = cityOf(zone.id)
            text(name, x, h - 42, min(15f, fit(name, step - 16, 15f, 600)), color, align = Align.CENTER)
            text(there.say("EEE d"), x, h - 25, 12f, if (day) color else look.muted, 500, Align.CENTER)
        }
        alarms()
    },
    "clock-cities" to { data ->
        val zones = data.config.zones.take(5).map { ZoneId.of(it) }
        val row = (h - 24) / zones.size
        zones.forEachIndexed { i, zone ->
            val there = data.now.withZoneSameInstant(zone)
            val y = 12 + row * (i + 0.5f)
            // A strip of that city's day, with its present marked.
            val left = 20f
            val right = w - 20
            val line = y + min(22f, row * 0.36f)
            text(cityOf(zone.id), left, y + 4, 19f, max = w * 0.52f)
            time(right, y - 3, 30f, color = if (there.hour in 6..18) look.accent else look.text, align = Align.RIGHT, zone = zone.id)
            stroke(left, line, right, line, look.track, 4f)
            stroke(left + (right - left) * 0.25f, line, left + (right - left) * 0.79f, line, look.accent(0.45f), 4f)
            dot(left + (right - left) * there.toLocalTime().dayFraction, line, 5.5f, look.text)
        }
        alarms()
    },
    "clock-half" to { data ->
        val morning = data.now.hour < 12
        for (i in 0..1) {
            val lit = morning == (i == 0)
            box(w - 54, 12 + i * (h - 20) / 2, 42f, (h - 28) / 2, if (lit) look.accent else look.panel, 16f)
            middle(if (i == 0) "AM" else "PM", w - 33, 12 + i * (h - 20) / 2 + (h - 28) / 4, 15f, if (lit) look.onAccent else look.muted)
        }
        val left = (w - 54) / 2
        time(left, cy - 25, 60f, "hh", "hh", font = LiveFont.CONDENSED)
        time(left, cy + 27, 60f, "mm", "mm", look.muted, LiveFont.CONDENSED)
        alarms()
    },
    "clock-month" to { data ->
        val length = YearMonth.from(data.now).lengthOfMonth()
        time(M, cy - 8, 40f, font = LiveFont.CONDENSED, align = Align.LEFT)
        text(data.now.say("EEE d MMMM"), w - M, cy - 1, 17f, look.muted, align = Align.RIGHT, max = w - 140)
        val step = (w - M * 2) / length
        for (day in 1..length) {
            val x = M + step * (day - 0.5f)
            val today = day == data.now.dayOfMonth
            stroke(x, h - 14, x, if (today) h - 26 else h - 19, if (today) look.accent else if (day < data.now.dayOfMonth) look.text else look.track, 3.4f)
        }
        alarms()
    },
    "clock-pill" to { data ->
        val width = 156f
        box(8f, 8f, width, h - 16, look.accent, 28f)
        clock(8f, 8f, width, h - 16, 48f, color = look.onAccent, font = LiveFont.BLACK)
        middle("${data.now.dayOfMonth}", 200f, cy, 42f, weight = 800)
        text(data.now.say("EEEE"), 232f, cy - 2, fit(data.now.say("EEEE"), w - 244, 15f, 600))
        text(data.now.say("MMMM"), 232f, cy + 17, fit(data.now.say("MMMM"), w - 244, 14f, 500), look.muted, 500)
        alarms()
    },
    "clock-poster" to { data ->
        val size = min(h * 0.48f, w * 0.56f)
        time(16f, h * 0.29f, size, "HH", "hh", font = LiveFont.BLACK, align = Align.LEFT)
        time(w - 16, h * 0.71f, size, "mm", "mm", look.accent, LiveFont.BLACK, Align.RIGHT)
        text(data.now.say("EEE"), w - 24, 52f, 26f, align = Align.RIGHT)
        text("${data.now.dayOfMonth}", w - 24, 84f, 26f, look.muted, align = Align.RIGHT)
        text(data.now.say("MMM"), 24f, h - 54, 26f, look.muted)
        text(data.now.say("yyyy"), 24f, h - 24, 20f, look.muted, 500)
        alarms()
    },
    "clock-steps" to { data ->
        // Hour and minutes on a rising stair.
        path(look.panel) {
            moveTo(0f, h)
            lineTo(0f, h * 0.60f)
            lineTo(w * 0.5f, h * 0.60f)
            lineTo(w * 0.5f, h * 0.22f)
            lineTo(w, h * 0.22f)
            lineTo(w, h)
            close()
        }
        time(w * 0.25f, h * 0.33f, 74f, "HH", "h", font = LiveFont.CONDENSED)
        time(w * 0.75f, h * 0.62f, 84f, "mm", "mm", look.accent, LiveFont.CONDENSED)
        text(data.now.say("EEEE"), M, h - 36, 17f, max = w / 2 - 24)
        text(data.now.say("d MMMM"), M, h - 16, 14f, look.muted, 500, max = w / 2 - 24)
        alarms()
    },
    "analog-roman" to {
        val (x, y, side) = dial(14f)
        val r = side / 2
        circle(cx, cy, r - 2, look.muted, 2f)
        circle(cx, cy, r - 46, look.track, 1.6f)
        val names = listOf("XII", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X", "XI")
        names.forEachIndexed { i, name ->
            canvas.save()
            canvas.rotate(i * 30f, cx, cy)
            middle(name, cx, cy - r + 24, 23f, if (i % 3 == 0) look.text else look.muted, 500)
            canvas.restore()
        }
        hands(x, y, side, needle(side, 0.24f, 7f, look.text), needle(side, 0.36f, 4.5f, look.accent))
        alarms()
    },
    "analog-square" to {
        val inset = 12f
        val half = min(w, h) / 2 - inset
        // Marks lie where each minute's line meets the edge of the square.
        for (i in 0 until 60) {
            val hour = i % 5 == 0
            val angle = Math.toRadians(i * 6.0)
            val far = half / maxOf(kotlin.math.abs(kotlin.math.sin(angle)), kotlin.math.abs(kotlin.math.cos(angle))).toFloat()
            val (x1, y1) = polar(cx, cy, far, i * 6f)
            val (x2, y2) = polar(cx, cy, far * if (hour) 0.80f else 0.92f, i * 6f)
            stroke(x1, y1, x2, y2, if (hour) look.text else look.track, if (hour) 4.5f else 2f)
        }
        hands(cx - half, cy - half, half * 2, needle(half * 2, 0.24f, 10f, look.text), needle(half * 2, 0.36f, 6f, look.accent))
        alarms()
    },
    "analog-dots" to {
        val (x, y, side) = dial(12f)
        val r = side / 2
        for (i in 0 until 12) polar(cx, cy, r - 9, i * 30f).let { (px, py) -> dot(px, py, if (i % 3 == 0) 8f else 4.5f, if (i == 0) look.accent else if (i % 3 == 0) look.text else look.muted) }
        hands(x, y, side, sprite(20f, side) { outline(look.text, 4f) { addRoundRect(5f, h * 0.27f, 15f, h * 0.5f, 5f, 5f, android.graphics.Path.Direction.CW) } }, needle(side, 0.34f, 4f, look.text))
        dot(cx, cy, 6f, look.accent)
        alarms()
    },
    "analog-twelve" to {
        val (x, y, side) = dial(6f)
        middle("12", cx, cy - side * 0.27f, side * 0.34f, look.accent, 800)
        hands(x, y, side, needle(side, 0.24f, 6f, look.text), needle(side, 0.40f, 4f, look.text))
        alarms()
    },
    "analog-cities" to { data ->
        val zones = data.config.zones.take(2).map { ZoneId.of(it) }
        val side = min(h - 46, w / 2 - 28)
        zones.forEachIndexed { i, zone ->
            val there = data.now.withZoneSameInstant(zone)
            val middle = w * (0.25f + 0.5f * i)
            val day = there.hour in 6..18
            val y = 12 + side / 2
            dot(middle, y, side / 2, if (day) look.text else look.panel)
            val ink = if (day) look.top else look.text
            ticks(middle, y, side / 2 - 11, side / 2 - 5, 12, 2.6f) { ink }
            hands(middle - side / 2, 12f, side, needle(side, 0.22f, 7f, ink), needle(side, 0.34f, 5f, look.accent), zone = zone.id)
            text(cityOf(zone.id), middle, h - 13, 15f, align = Align.CENTER, max = w / 2 - 16)
        }
        alarms()
    },
    "analog-strip" to {
        val side = h - 16
        dot(8 + side / 2, cy, side / 2, look.accent)
        ticks(8 + side / 2, cy, side / 2 - 8, side / 2 - 4, 12, 2f) { look.onAccent }
        hands(8f, 8f, side, needle(side, 0.22f, 5f, look.onAccent), needle(side, 0.33f, 3.4f, look.onAccent))
        text(it.now.say("EEEE"), side + 24, cy - 1, 21f, max = w - side - 110)
        text(it.now.say("d MMMM"), side + 24, cy + 19, 15f, look.muted, 500)
        time(w - M, cy, 32f, font = LiveFont.LIGHT, align = Align.RIGHT)
        alarms()
    },
    "analog-colour" to { data ->
        val (x, y, side) = dial(12f)
        val r = side / 2
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(look.accent, hsv)
        for (i in 0 until 12) {
            // Twelve steps round the colour wheel, starting from the accent.
            val color = android.graphics.Color.HSVToColor(floatArrayOf((hsv[0] + i * 30) % 360, if (look.text == WHITE) 0.55f else 0.42f, if (look.text == WHITE) 0.95f else 0.88f))
            wedge(cx, cy, r, i * 30f - 15, 28.6f, color)
        }
        dot(cx, cy, r * 0.70f, look.top)
        text(data.now.say("EEE d"), cx, cy + r * 0.40f, 19f, look.muted, align = Align.CENTER)
        hands(x, y, side, needle(side, 0.22f, 12f, look.text), needle(side, 0.32f, 8f, look.text))
        alarms()
    },
    "analog-numbers" to {
        val (x, y, side) = dial(10f)
        val r = side / 2
        dot(cx, cy, r, look.panel)
        for (hour in 1..12) polar(cx, cy, r - 27, hour * 30f).let { (px, py) -> middle("$hour", px, py, 30f, if (hour == 12) look.accent else look.text) }
        ticks(cx, cy, r - 6, r - 3, 60, 2f) { look.track }
        val second = sprite(8f, side) { stroke(4f, h * 0.56f, 4f, h * 0.10f, look.accent, 2.4f) }
        hands(x, y, side, needle(side, 0.20f, 12f, look.text), needle(side, 0.31f, 8f, look.text), second)
        alarms()
    },
    "clock-alarm" to { data ->
        time(M, 62f, 86f, font = LiveFont.CONDENSED, align = Align.LEFT)
        val alarm = data.nextAlarm
        box(M - 4, h - 48, w - M * 2 + 8, 36f, look.panel, 18f)
        icon(if (alarm == null) "alarm-clock-plus" else "alarm-clock", M + 15, h - 30, 19f, look.accent)
        val left = alarm?.let { Duration.between(data.now, it) }
        middle(if (alarm == null) "No alarm set" else "${alarm.say("EEE")} ${data.clock(alarm)}", M + 32, h - 30, 16f, align = Align.LEFT)
        if (left != null) middle("in ${if (left.toHours() > 0) "${left.toHours()} h" else "under 1 h"}", w - M - 10, h - 30, 14f, look.muted, 600, Align.RIGHT)
        alarms()
        if (alarm == null) tap(0f, h - 56, w, 56f, Action(Kind.SET_ALARM), "Add an alarm")
    },
    "clock-weather" to { data ->
        val weather = data.weather!!
        time(cx, 56f, 78f, font = LiveFont.LIGHT)
        val y = h - 32
        stroke(M, h - 58, w - M, h - 58, look.track, 1.5f)
        icon(Conditions.icon(weather.now.symbol), M + 14, y, 28f, look.accent)
        val degrees = "${weather.degrees(weather.now.temp)}°".replace('-', '−')
        middle(degrees, M + 36, y, 25f, align = Align.LEFT)
        val end = M + 36 + width(degrees, 25f, 700) + 10
        middle(Conditions.name(weather.now.symbol).sentenceCase, end, y, 15f, look.muted, 600, Align.LEFT, w - end - 100)
        middle(data.now.say("EEE d MMM"), w - M, y, 15f, look.text, 600, Align.RIGHT)
        alarms()
        tap(0f, h - 58, w, 58f, Action(Kind.REFRESH), "Refresh the forecast")
    },
    "clock-battery" to { data ->
        val battery = data.battery!!
        // The frame around the time is the charge, running clockwise from the top left.
        val inset = 11f
        val frame = android.graphics.Path().apply { addRoundRect(inset, inset, w - inset, h - inset, 22f, 22f, android.graphics.Path.Direction.CW) }
        outline(look.track, 9f) { addPath(frame) }
        val measure = android.graphics.PathMeasure(frame, false)
        outline(look.accent, 9f) { measure.getSegment(0f, measure.length * battery.percent / 100, this, true) }
        time(cx, cy - 7, 44f)
        icon(if (battery.charging) "zap" else "battery", cx - 24, cy + 31, 18f, look.accent)
        middle("${battery.percent}%", cx - 10, cy + 31, 17f, look.muted, align = Align.LEFT)
        alarms()
    },
    "clock-event" to { data ->
        time(M, 46f, 60f, font = LiveFont.BLACK, align = Align.LEFT)
        text(data.now.say("EEE"), w - M, 38f, 18f, align = Align.RIGHT)
        text(data.now.say("d MMM"), w - M, 58f, 15f, look.muted, 500, Align.RIGHT)
        val event = data.events.firstOrNull { it.end > data.now && !it.allDay } ?: data.events.firstOrNull { it.end > data.now }
        box(M - 4, h - 68, w - M * 2 + 8, 56f, look.panel, 18f)
        if (event == null) {
            icon("calendar", M + 18, h - 40, 22f, look.accent)
            middle("Nothing in the next week", M + 38, h - 40, 16f, look.text, 600, Align.LEFT)
        } else {
            box(M + 8, h - 58, 5f, 36f, if (event.color == 0) look.accent else event.color or (0xFF shl 24), 3f)
            text(event.title, M + 24, h - 43, 17f, max = w - 76)
            val day = if (event.start.toLocalDate() <= data.now.toLocalDate()) "Today" else event.start.say("EEEE")
            text(if (event.allDay) "$day, all day" else "$day, ${data.clock(event.start)}", M + 24, h - 24, 14f, look.muted, 500, max = w - 76)
        }
        alarms()
        tap(0f, h - 72, w, 72f, Action(Kind.CALENDAR), "Open calendar")
    },
    "clock-progress" to { data ->
        time(20f, 66f, 86f, font = LiveFont.CONDENSED, align = Align.LEFT)
        text(data.now.say("EEE"), w - 20, 58f, 22f, align = Align.RIGHT)
        text(data.now.say("d MMM"), w - 20, 82f, 17f, look.muted, 500, Align.RIGHT)
        val day = data.now.toLocalTime().dayFraction
        val weekday = java.time.temporal.ChronoUnit.DAYS.between(data.weekStart(), data.now.toLocalDate())
        val bars = listOf(
            "Day" to day, "Week" to (weekday + day) / 7, "Month" to (data.now.dayOfMonth - 1 + day) / YearMonth.from(data.now).lengthOfMonth(),
            "Year" to (data.now.dayOfYear - 1 + day) / data.now.toLocalDate().lengthOfYear(),
        )
        val row = (h - 136) / 4
        bars.forEachIndexed { i, (name, part) ->
            val y = 128 + row * i
            text(name, 20f, y + 15, 16f, look.muted)
            text("${(part * 100).toInt()}%", w - 20, y + 15, 16f, align = Align.RIGHT)
            box(20f, y + 22, w - 40, 10f, look.track, 5f)
            box(20f, y + 22, maxOf(10f, (w - 40) * part), 10f, if (i == 0) look.accent else look.accent(1f - i * 0.18f), 5f)
        }
        alarms()
    },
)

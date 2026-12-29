package com.widgetzy.engine.layouts

import com.widgetzy.data.Action
import com.widgetzy.data.Action.Kind
import com.widgetzy.data.Sky
import com.widgetzy.data.WidgetData
import com.widgetzy.data.dayFraction
import com.widgetzy.engine.Align
import com.widgetzy.engine.Frame
import java.time.Duration
import java.time.LocalDate
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min

private fun Frame.again() = tapAll(Action(Kind.CONFIGURE), "Change settings")

private fun Frame.moon(x: Float, y: Float, r: Float, phase: Double, southern: Boolean) {
    // A light card would turn plain colours round and show the shadow as the bright part.
    val lit = if (look.text == WHITE) 0xFFF4EFDC.toInt() else 0xFFEBCB78.toInt()
    dot(x, y, r, if (look.text == WHITE) mix(look.top, look.text, 0.18f) else 0xFF3A3A40.toInt())
    val waxing = phase < 0.5
    val bright = waxing != southern
    canvas.save()
    if (!bright) canvas.scale(-1f, 1f, x, y)
    // The lit limb is half a circle; the edge of shadow is half an ellipse that swings across.
    val bulge = cos(2 * Math.PI * phase).toFloat() * r
    path(lit) {
        moveTo(x, y - r)
        arcTo(x - r, y - r, x + r, y + r, -90f, 180f, false)
        if (bulge >= 0) arcTo(x - bulge, y - r, x + bulge, y + r, 90f, -180f, false) else arcTo(x + bulge, y - r, x - bulge, y + r, 90f, 180f, false)
        close()
    }
    canvas.restore()
}

private fun WidgetData.near(time: ZonedDateTime?) = time?.let { clock(it) } ?: "–"

internal val MORE_SKY: Map<String, Layout> = mapOf(
    "sun-clock" to { data ->
        val sky = data.sky!!
        val r = min(w, h) / 2 - 15
        // Midnight is at the bottom, so the sun climbs the left side and sets on the right.
        circle(cx, cy, r, look.track, 16f)
        val sun = sky.today!!
        val rise = sun.rise
        val set = sun.set
        if (rise != null && set != null) {
            val from = rise.toLocalTime().dayFraction * 360 + 180
            var sweep = set.toLocalTime().dayFraction * 360 + 180 - from
            if (sweep < 0) sweep += 360
            arc(cx, cy, r, from, sweep, look.accent, 16f, false)
        } else if (sky.height(data.now) > 0) {
            circle(cx, cy, r, look.accent, 16f)
        }
        val (x, y) = polar(cx, cy, r, data.now.toLocalTime().dayFraction * 360 + 180)
        dot(x, y, 12f, look.top)
        dot(x, y, 8.5f, look.text)
        icon(if (sky.height(data.now) > 0) "sun" else "moon", cx, cy - 20, 24f, look.accent)
        middle(sun.daylight.toHours().toString() + " h", cx, cy + 8, 27f)
        middle("of light", cx, cy + 29, 13f, look.muted, 600)
        again()
    },
    "sun-times" to { data ->
        val sun = data.sky!!.today!!
        val middle = w / 2
        for (i in 0..1) {
            val x = if (i == 0) 12f else middle + 4
            box(x, 10f, middle - 16, h - 20, if (i == 0) look.accent else look.panel, 20f)
            val color = if (i == 0) look.onAccent else look.text
            icon(if (i == 0) "sunrise" else "sunset", x + 27, cy, 26f, color)
            val time = data.near(if (i == 0) sun.rise else sun.set)
            middle(time, x + 48, cy, fit(time, middle - 74, 25f), color, align = Align.LEFT)
        }
        again()
    },
    "golden-hour" to { data ->
        // Golden light is when the sun stands between 4 degrees below and 6 above the horizon.
        val sky = data.sky!!
        val midnight = data.now.toLocalDate().atStartOfDay(data.now.zone)
        val golden = List(288) { sky.height(midnight.plusMinutes(it * 5L)) in -4.0..6.0 }
        val spans = mutableListOf<IntRange>()
        var from = -1
        for (i in 0..288) {
            val on = i < 288 && golden[i]
            if (on && from < 0) from = i
            if (!on && from >= 0) {
                spans += from until i
                from = -1
            }
        }
        val now = data.now.hour * 12 + data.now.minute / 5
        val next = spans.firstOrNull { it.last >= now }
        text("Golden hour", M, 32f, 16f, look.muted)
        val label = when {
            next == null -> if (spans.isEmpty()) "None today" else "Over for today"
            now in next -> "Now, until ${data.clock(midnight.plusMinutes((next.last + 1) * 5L))}"
            else -> "${data.shortClock(midnight.plusMinutes(next.first * 5L))} – ${data.clock(midnight.plusMinutes((next.last + 1) * 5L))}"
        }
        text(label, M, 64f, fit(label, w - 32, 29f))
        val step = (w - M * 2) / 288
        box(M, h - 58, w - M * 2, 26f, look.track, 9f)
        for (span in spans) box(M + span.first * step, h - 58, (span.last - span.first + 1) * step, 26f, look.accent, 6f)
        stroke(M + now * step, h - 64, M + now * step, h - 26, look.text, 3f)
        for (hour in 0..24 step 6) text(if (data.is24Hour) "$hour" else listOf("12 am", "6 am", "12 pm", "6 pm", "")[hour / 6], M + hour * 12 * step, h - 11, 12f, look.muted, 500, if (hour == 0) Align.LEFT else if (hour == 24) Align.RIGHT else Align.CENTER)
        again()
    },
    "moon-week" to { data ->
        val southern = data.sky!!.southern
        val step = (w - 16) / 7
        text(data.sky!!.moonName, M, 34f, 21f, weight = 700)
        text("${(data.sky!!.moonLit * 100).toInt()}% lit", w - M, 33f, 15f, look.muted, align = Align.RIGHT)
        for (i in 0..6) {
            val day = data.now.plusDays(i.toLong())
            val x = 8 + step * (i + 0.5f)
            moon(x, 86f, min(17f, step * 0.41f), Sky(day, data.sky!!.place).moonPhase, southern)
            text(if (i == 0) "Now" else day.say("EEE"), x, h - 23, 13f, if (i == 0) look.text else look.muted, 600, Align.CENTER)
        }
        again()
    },
    "moon-next" to { data ->
        val sky = data.sky!!
        val toFull = sky.daysToFull
        val toNew = (((1 - sky.moonPhase) % 1.0) * 29.53).toInt()
        val fullFirst = toFull < toNew
        val r = 24f
        text(if (fullFirst) "Full moon" else "New moon", M, 33f, 17f, look.muted)
        val days = if (fullFirst) toFull else toNew
        text(if (days == 0) "Tonight" else "$days", M - 2, 88f, if (days == 0) 32f else 58f, weight = 800)
        if (days > 0) text(if (days == 1) "day" else "days", M + width("$days", 58f, 800) + 4, 88f, 16f, look.muted)
        moon(w - r - 14, h - r - 14, r, if (fullFirst) 0.5 else 0.0, sky.southern)
        text("then ${if (fullFirst) "new" else "full"}", M, h - 34, 13f, look.muted, 500)
        text("in ${if (fullFirst) toNew else toFull} days", M, h - 17, 13f, look.muted, 500)
        again()
    },
    "year-light" to { data ->
        val sky = data.sky!!
        val place = sky.place!!
        val year = data.now.year
        val points = (0..52).map { i ->
            val date = LocalDate.ofYearDay(year, min(365, 1 + i * 7))
            date to Sky.sun(date, data.now.zone, place).daylight.toMinutes() / 60f
        }
        val low = points.minOf { it.second }
        val high = max(low + 0.5f, points.maxOf { it.second })
        fun x(day: Int) = 20 + (w - 40) * (day - 1) / 365f
        fun y(hours: Float) = h - 62 - (h - 170) * (hours - low) / (high - low)
        text("Daylight", 20f, 40f, 24f, weight = 700)
        val today = sky.today!!.daylight
        text(today.words(), 20f, 66f, 18f, look.accent)
        curve(points.map { (date, hours) -> x(date.dayOfYear) to y(hours) }, look.accent, 5f, h - 40)
        val now = x(data.now.dayOfYear)
        val height = y(today.toMinutes() / 60f)
        stroke(now, height, now, h - 40, look.muted, 1.6f)
        dot(now, height, 9f, look.text)
        text("longest %.1f h".format(high), w - 20, 40f, 14f, look.muted, 500, Align.RIGHT)
        text("shortest %.1f h".format(low), w - 20, 60f, 14f, look.muted, 500, Align.RIGHT)
        for (month in 1..12) text(LocalDate.of(year, month, 1).atStartOfDay(data.now.zone).say("LLLLL"), x(LocalDate.of(year, month, 15).dayOfYear), h - 18, 13f, if (month == data.now.monthValue) look.text else look.muted, 600, Align.CENTER)
        again()
    },
    "season" to { data ->
        val southern = data.sky!!.southern
        val today = data.now.toLocalDate()
        // Dates of the equinoxes and solstices, which move by at most a day between years.
        val turns = (today.year - 1..today.year + 1).flatMap { year -> listOf(LocalDate.of(year, 3, 20), LocalDate.of(year, 6, 21), LocalDate.of(year, 9, 22), LocalDate.of(year, 12, 21)) }
        val index = turns.indexOfLast { it <= today }
        val names = listOf("Spring", "Summer", "Autumn", "Winter")
        val icons = listOf("leaf", "sun", "wind", "snowflake")
        val now = (index + if (southern) 2 else 0) % 4
        val length = ChronoUnit.DAYS.between(turns[index], turns[index + 1])
        val gone = ChronoUnit.DAYS.between(turns[index], today)
        icon(icons[now], M + 14, 37f, 30f, look.accent)
        text(names[now], M + 38, 47f, 30f, weight = 700)
        text("${length - gone} days to ${names[(now + 1) % 4].lowercase()}", M, 78f, 17f, look.muted)
        val step = (w - M * 2) / 4
        for (i in 0..3) {
            val x = M + step * i
            box(x + 2, h - 50, step - 4, 14f, look.track, 7f)
            if (i == now) box(x + 2, h - 50, max(14f, (step - 4) * gone / length), 14f, look.accent, 7f)
            text(names[i], x + step / 2, h - 16, 13f, if (i == now) look.text else look.muted, 600, Align.CENTER)
        }
        again()
    },
)

/** The hours of sleep and the time to be in bed for them, before [alarm]. */
private fun WidgetData.bed(alarm: ZonedDateTime, hours: Double) = alarm.minusMinutes((hours * 60).toLong())

internal val MORE_ALARMS: Map<String, Layout> = mapOf(
    "alarm-dial" to { data ->
        val alarm = data.nextAlarm!!
        val r = min(w, h) / 2 - 12
        dot(cx, cy, r, look.panel)
        ticks(cx, cy, r - 13, r - 6, 12, 3.4f) { look.muted }
        val hour = (alarm.hour % 12 + alarm.minute / 60f) * 30
        val (x, y) = polar(cx, cy, r * 0.44f, hour)
        val (x2, y2) = polar(cx, cy, r * 0.70f, alarm.minute * 6f)
        stroke(cx, cy, x, y, look.accent, 9f)
        stroke(cx, cy, x2, y2, look.accent, 6f)
        dot(cx, cy, 8f, look.accent)
        val label = "${alarm.say("EEE")} ${data.shortClock(alarm)}"
        val width = width(label, 14f, 700) + 18
        val low = if (alarm.minute in 18..42) cy - r * 0.45f else cy + r * 0.48f
        box(cx - width / 2, low - 13, width, 26f, look.top, 13f)
        middle(label, cx, low, 14f)
        tapAll(Action(Kind.ALARMS), "Alarm set for $label. Open alarms")
    },
    "alarm-bedtime" to { data ->
        val alarm = data.nextAlarm!!
        text("To wake at ${data.clock(alarm)}, be asleep by", M, 32f, 16f, look.muted, max = w - 32)
        val step = (w - 20) / 3
        // Sleep runs in rounds of about 90 minutes.
        listOf(9.0, 7.5, 6.0).forEachIndexed { i, hours ->
            val time = data.bed(alarm, hours)
            val past = time <= data.now
            val x = 10 + step * i
            box(x + 3, 48f, step - 6, h - 60, if (i == 1 && !past) look.accent else look.panel, 20f)
            val color = if (i == 1 && !past) look.onAccent else if (past) look.muted else look.text
            val label = data.shortClock(time)
            middle(label, x + step / 2, 48 + (h - 60) * 0.40f, fit(label, step - 22, 28f), color)
            middle(if (past) "passed" else "%s h".format(if (hours % 1 == 0.0) "${hours.toInt()}" else "$hours"), x + step / 2, 48 + (h - 60) * 0.74f, 14f, color, 600)
        }
        tapAll(Action(Kind.ALARMS), "Open alarms")
    },
    "alarm-after" to {
        val hours = listOf(1, 2, 4, 8)
        val left = 58f
        icon("bell", 30f, cy, 24f, look.accent)
        val step = (w - left - 8) / 4
        hours.forEachIndexed { i, hour ->
            val x = left + step * i
            box(x + 2, 12f, step - 6, h - 24, if (i % 2 == 0) look.panel else look.accent(0.28f), 16f)
            middle("+$hour h", x + step / 2 - 1, cy, 17f)
            tap(x, 0f, step, h, Action(Kind.NAP, "${hour * 60}"), "Alarm in $hour hours")
        }
    },
    "egg-timer" to {
        val eggs = listOf(Triple("Soft", 6, 0.95f), Triple("Jammy", 8, 0.65f), Triple("Firm", 11, 0.35f))
        val step = (w - 20) / 3
        eggs.forEachIndexed { i, (name, minutes, soft) ->
            val x = 10 + step * (i + 0.5f)
            val y = 60f
            fun egg(size: Float, color: Int) = path(color) {
                moveTo(x, y - size * 1.25f)
                cubicTo(x + size * 0.8f, y - size * 1.25f, x + size, y - size * 0.1f, x + size, y + size * 0.15f)
                cubicTo(x + size, y + size * 0.75f, x + size * 0.55f, y + size, x, y + size)
                cubicTo(x - size * 0.55f, y + size, x - size, y + size * 0.75f, x - size, y + size * 0.15f)
                cubicTo(x - size, y - size * 0.1f, x - size * 0.8f, y - size * 1.25f, x, y - size * 1.25f)
                close()
            }
            egg(35f, if (look.text == WHITE) 0xFFF7F5EE.toInt() else mix(look.top, look.text, 0.12f))
            dot(x, y + 5, 17f, mix(0xFFFFE08A.toInt(), look.accent, soft))
            text(name, x, h - 34, 16f, align = Align.CENTER)
            text("$minutes min", x, h - 16, 14f, look.muted, 500, Align.CENTER)
            tap(10 + step * i, 0f, step, h, Action(Kind.TIMER, "$minutes"), "$name egg, $minutes minutes")
        }
    },
    "alarm-wake" to { data ->
        val alarm = data.nextAlarm!!
        val left = Duration.between(data.now, alarm)
        val hours = left.toHours().toInt()
        text("Wake up", 20f, 42f, 20f, look.muted)
        val label = data.clock(alarm)
        text(label, 18f, 104f, fit(label, w - 36, 68f, 800), weight = 800)
        counter(18f, 116f, w - 36, 40f, 28f, android.os.SystemClock.elapsedRealtime() + left.toMillis(), true, true, look.accent, Align.LEFT)
        // One lamp for each hour left, up to a day.
        val columns = 12
        val step = (w - 36) / columns
        for (i in 0 until 24) {
            val x = 18 + step * (i % columns + 0.5f)
            val y = 186f + i / columns * 28
            dot(x, y, 8.5f, if (i < min(24, hours)) look.text else if (i == hours) look.accent else look.track)
        }
        box(16f, h - 72, w - 32, 54f, look.panel, 22f)
        icon("moon", 42f, h - 45, 21f, look.accent)
        val note = if (hours >= 24) "${hours / 24} days away" else "${abs(hours)} h ${left.toMinutes() % 60} min if you slept now"
        middle(note, 62f, h - 45, 16f, look.text, 600, Align.LEFT, w - 90)
        tapAll(Action(Kind.ALARMS), "Open alarms")
    },
)

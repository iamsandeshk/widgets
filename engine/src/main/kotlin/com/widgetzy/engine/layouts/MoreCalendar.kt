package com.widgetzy.engine.layouts

import android.os.SystemClock
import com.widgetzy.data.Action
import com.widgetzy.data.Action.Kind
import com.widgetzy.data.Event
import com.widgetzy.data.WidgetData
import com.widgetzy.data.dayFraction
import com.widgetzy.engine.Align
import com.widgetzy.engine.Frame
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit
import java.time.temporal.WeekFields
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

private fun Frame.calendar() = tapAll(Action(Kind.CALENDAR), "Open calendar")

private fun openEvent(event: Event) = Action(Kind.EVENT, "${event.id}:${event.start.toInstant().toEpochMilli()}:${event.end.toInstant().toEpochMilli()}")

/** Events that touch [date]. An event ending at midnight doesn't count for the day that begins then. */
private fun List<Event>.on(date: LocalDate) = filter { it.start.toLocalDate() <= date && it.end.minusNanos(1).toLocalDate() >= date }

/** One month as a grid in the given box. [cell] draws a single day. */
private fun Frame.month(month: YearMonth, x: Float, y: Float, width: Float, height: Float, rows: Int = 6, cell: Frame.(date: LocalDate, x: Float, y: Float) -> Unit) {
    val offset = month.offset()
    for (date in 1..month.lengthOfMonth()) {
        val at = offset + date - 1
        cell(month.atDay(date), x + width / 7 * (at % 7 + 0.5f), y + height / rows * (at / 7 + 0.5f))
    }
}

private fun WidgetData.today() = now.toLocalDate()

internal val MORE_CALENDAR: Map<String, Layout> = mapOf(
    "week-strip" to { data ->
        val first = data.weekStart()
        val step = (w - 12) / 7
        for (i in 0..6) {
            val day = first.plusDays(i.toLong())
            val today = day == data.today()
            val x = 6 + step * (i + 0.5f)
            if (today) box(x - step / 2 + 2, 7f, step - 4, h - 14, look.accent, 17f)
            val color = if (today) look.onAccent else if (day < data.today()) look.muted else look.text
            text(day.atStartOfDay(data.now.zone).say("EEE"), x, 25f, 12f, if (today) look.onAccent else look.muted, align = Align.CENTER)
            text("${day.dayOfMonth}", x, 47f, 20f, color, 700, Align.CENTER)
            val events = data.month.on(day).take(3)
            events.forEachIndexed { k, event -> dot(x + (k - (events.size - 1) / 2f) * 7, 57f, 2.4f, if (today) look.onAccent else readable(event.color, this)) }
        }
        calendar()
    },
    "week-columns" to { data ->
        val first = data.weekStart()
        val step = (w - 20) / 7
        text(data.now.say("LLLL").sentenceCase, 20f, 38f, 24f, weight = 700)
        text("week ${data.now.get(WeekFields.of(Locale.getDefault()).weekOfWeekBasedYear())}", w - 20, 37f, 15f, look.muted, align = Align.RIGHT)
        val top = 100f
        val bottom = h - 16
        for (i in 0..6) {
            val day = first.plusDays(i.toLong())
            val today = day == data.today()
            val x = 10 + step * i
            middle(day.atStartOfDay(data.now.zone).say("EEEEE"), x + step / 2, 62f, 13f, look.muted, 600)
            if (today) dot(x + step / 2, 82f, 13f, look.accent)
            middle("${day.dayOfMonth}", x + step / 2, 82f, 15f, if (today) look.onAccent else look.text)
            box(x + 2, top, step - 4, bottom - top, if (today) look.panel else look.track and 0x14FFFFFF, 10f)
            for (event in data.month.on(day).filter { !it.allDay }) {
                // From seven in the morning to ten at night.
                fun y(time: ZonedDateTime) = top + (bottom - top) * ((time.hour + time.minute / 60f - 7) / 15).coerceIn(0f, 1f)
                val from = if (event.start.toLocalDate() < day) top else y(event.start)
                val to = if (event.end.toLocalDate() > day) bottom else y(event.end)
                box(x + 4, min(from, bottom - 10), step - 8, max(10f, to - from), readable(event.color, this), 5f)
            }
        }
        calendar()
    },
    "month-mini" to { data ->
        val busy = data.month.flatMap { event -> generateSequence(event.start.toLocalDate()) { it.plusDays(1) }.takeWhile { it <= event.end.minusNanos(1).toLocalDate() }.take(40) }.toSet()
        text(data.now.say("LLLL").sentenceCase, 15f, 30f, 17f, weight = 700, max = w - 56)
        text("${data.now.dayOfMonth}", w - 15, 30f, 17f, look.accent, 700, Align.RIGHT)
        // Larger dots are days with something in them.
        month(YearMonth.from(data.now), 9f, 40f, w - 18, h - 50) { date, x, y ->
            val color = if (date == data.today()) look.accent else if (date < data.today()) look.muted else look.text
            if (date == data.today()) circle(x, y, 8f, look.accent, 2f)
            dot(x, y, if (date in busy) 5f else 2f, color)
        }
        calendar()
    },
    "month-agenda" to { data ->
        val month = YearMonth.from(data.now)
        val side = w * 0.47f
        text(data.now.say("LLLL").sentenceCase, 16f, 30f, 16f, weight = 700)
        month(month, 8f, 36f, side - 8, h - 46) { date, x, y ->
            val today = date == data.today()
            if (today) dot(x, y, 9.5f, look.accent)
            middle("${date.dayOfMonth}", x, y, 11.5f, if (today) look.onAccent else if (date < data.today()) look.muted else look.text, 600)
        }
        val events = data.ahead().take(3)
        val left = side + 14
        if (events.isEmpty()) wrap("Nothing in the next week", left, cy, w - left - 12, 15f, 2, look.muted)
        events.forEachIndexed { i, event ->
            val y = 16f + i * 44
            box(left, y, 4f, 36f, readable(event.color, this), 2f)
            text(event.title, left + 12, y + 15, 14f, max = w - left - 24)
            text("${data.day(event)}, ${if (event.allDay) "all day" else data.clock(event.start)}", left + 12, y + 32, 12f, look.muted, 500, max = w - left - 24)
        }
        calendar()
        events.forEachIndexed { i, event -> tap(left, 12f + i * 44, w - left, 44f, openEvent(event), "Open ${event.title}") }
    },
    "month-two" to { data ->
        for (i in 0..1) {
            val month = YearMonth.from(data.now).plusMonths(i.toLong())
            val x = 10 + i * (w / 2 - 2)
            val width = w / 2 - 18
            text(month.atDay(1).atStartOfDay(data.now.zone).say("LLLL").sentenceCase, x + 6, 29f, 15f, if (i == 0) look.accent else look.muted, 700)
            month(month, x, 38f, width, h - 48) { date, px, py ->
                val today = date == data.today()
                if (today) box(px - 9, py - 8, 18f, 16f, look.accent, 6f)
                middle("${date.dayOfMonth}", px, py, 11f, if (today) look.onAccent else if (date < data.today()) look.muted else look.text, 600)
            }
        }
        stroke(cx, 20f, cx, h - 20, look.track, 1.5f)
        calendar()
    },
    "week-number" to { data ->
        val field = WeekFields.of(Locale.getDefault()).weekOfWeekBasedYear()
        val week = data.now.get(field)
        val weeks = data.now.range(field).maximum.toInt()
        val r = min(w, h) / 2 - 12
        ticks(cx, cy, r - 10, r, weeks, 3.6f) { i -> if (i == week - 1) look.accent else if (i < week) look.text else look.track }
        middle("week", cx, cy - 32, 14f, look.muted, 600)
        middle("$week", cx, cy + 3, 56f, look.accent, 800)
        middle("of $weeks", cx, cy + 40, 14f, look.muted, 600)
        calendar()
    },
    "quarter" to { data ->
        val quarter = (data.now.monthValue - 1) / 3
        val first = LocalDate.of(data.now.year, quarter * 3 + 1, 1)
        val length = ChronoUnit.DAYS.between(first, first.plusMonths(3))
        val gone = ChronoUnit.DAYS.between(first, data.today())
        text("Q${quarter + 1}", M - 2, 62f, 52f, look.accent, 800)
        text("${length - gone} days left", w - M, 36f, 18f, align = Align.RIGHT)
        text("${gone * 100 / length}% gone", w - M, 57f, 15f, look.muted, 500, Align.RIGHT)
        // Thirteen weeks, and the day within the week as the height of the current one.
        val step = (w - M * 2) / 13
        for (i in 0 until 13) {
            val part = ((gone - i * 7) / 7f).coerceIn(0f, 1f)
            box(M + step * i + 2, 80f, step - 4, h - 96, look.track, 7f)
            if (part > 0) box(M + step * i + 2, 80 + (h - 96) * (1 - part), step - 4, (h - 96) * part, if (part < 1) look.accent else look.text, 7f)
        }
        calendar()
    },
    "month-left" to { data ->
        val length = YearMonth.from(data.now).lengthOfMonth()
        val part = (data.now.dayOfMonth - 1 + data.now.toLocalTime().dayFraction) / length
        // The month's name fills up as the month goes by.
        val name = data.now.say("LLL").uppercase()
        val size = fit(name, w - 20, 80f, 800)
        val y = 26 + size * 0.73f
        val x = cx - width(name, size, 800) / 2
        text(name, x, y, size, look.track, 800)
        canvas.save()
        canvas.clipRect(x, 0f, x + width(name, size, 800) * part, h)
        text(name, x, y, size, look.accent, 800)
        canvas.restore()
        val left = length - data.now.dayOfMonth
        text("$left", M, h - 20, 34f, weight = 700)
        text(if (left == 1) "day left" else "days left", M + width("$left", 34f, 700) + 7, h - 20, 16f, look.muted)
        calendar()
    },
    "year-months" to { data ->
        val columns = 4
        val width = (w - 24) / columns
        val height = (h - 60) / 3
        text("${data.now.year}", 18f, 38f, 26f, look.accent, 800)
        text(data.now.say("d MMMM"), w - 18, 36f, 16f, look.muted, align = Align.RIGHT)
        for (i in 0..11) {
            val month = YearMonth.of(data.now.year, i + 1)
            val x = 12 + width * (i % columns)
            val y = 52 + height * (i / columns)
            val current = month == YearMonth.from(data.now)
            if (current) box(x + 1, y, width - 2, height - 4, look.panel, 12f)
            text(month.atDay(1).atStartOfDay(data.now.zone).say("LLL"), x + 8, y + 15, 12f, if (current) look.accent else look.muted, 700)
            month(month, x + 5, y + 20, width - 10, height - 28) { date, px, py ->
                val today = date == data.today()
                dot(px, py, if (today) 4.2f else 2.2f, if (today) look.accent else if (date < data.today()) look.text else look.track)
            }
        }
        calendar()
    },
    "event-countdown" to { data ->
        val event = data.ahead().firstOrNull { !it.allDay && it.start > data.now }
        if (event == null) {
            nothing("Nothing ahead")
        } else {
            val left = Duration.between(data.now, event.start)
            val r = 7f
            dot(M + r, 26f, r, readable(event.color, this))
            text("starts in", M + 22, 31f, 14f, look.muted)
            if (left.toHours() < 24) {
                counter(8f, 40f, w - 16, 50f, 36f, SystemClock.elapsedRealtime() + left.toMillis(), true, true, look.text)
            } else {
                middle("${left.toDays()} ${if (left.toDays() == 1L) "day" else "days"}", cx, 66f, 36f)
            }
            wrap(event.title, M, h - 40, w - 28, 17f, 2, weight = 700)
            tapAll(openEvent(event), "Open ${event.title}")
        }
    },
    "today-words" to { data ->
        val events = data.events.on(data.today()).filter { !it.allDay && it.end > data.now }
        val free = events.lastOrNull()?.end
        val tomorrow = data.events.on(data.today().plusDays(1)).firstOrNull { !it.allDay }
        val rest = tomorrow?.let { " Tomorrow starts with *${it.title.clean()}* at *${data.clock(it.start)}*." } ?: " Nothing planned for tomorrow."
        sentence(
            if (events.isEmpty()) "You are *!free* for the rest of today.$rest"
            else "*!${events.size}* ${if (events.size == 1) "event" else "events"} left today, done by *${data.clock(free!!)}*.$rest",
            largest = 28f,
        )
        calendar()
    },
    "free-time" to { data ->
        // Gaps of half an hour or more between now and ten in the evening.
        val end = data.today().atTime(22, 0).atZone(data.now.zone)
        val busy = data.events.on(data.today()).filter { !it.allDay && it.end > data.now }.sortedBy { it.start }
        val gaps = mutableListOf<Pair<ZonedDateTime, ZonedDateTime>>()
        var from = data.now
        for (event in busy) {
            if (Duration.between(from, event.start).toMinutes() >= 30) gaps += from to minOf(event.start, end)
            if (event.end > from) from = event.end
        }
        if (Duration.between(from, end).toMinutes() >= 30) gaps += from to end
        val total = gaps.fold(Duration.ZERO) { sum, (a, b) -> sum + Duration.between(a, b) }
        text(if (gaps.isEmpty()) "No gaps left today" else "${total.words()} free", M, 34f, 22f, weight = 700)
        text("until ${data.shortClock(end)}", w - M, 33f, 14f, look.muted, 500, Align.RIGHT)
        val shown = gaps.take(3)
        val row = 34f
        shown.forEachIndexed { i, (a, b) ->
            val y = 50 + row * i
            val length = Duration.between(a, b)
            val longest = gaps.maxOf { Duration.between(it.first, it.second).toMinutes() }
            box(M, y, w - M * 2, row - 6, look.panel, 10f)
            box(M, y, max(12f, (w - M * 2) * length.toMinutes() / longest), row - 6, look.accent(0.45f), 10f)
            middle("${if (a == data.now) "Now" else data.shortClock(a)} – ${data.shortClock(b)}", M + 12, y + (row - 6) / 2, 14f, align = Align.LEFT)
            middle(length.words(), w - M - 12, y + (row - 6) / 2, 13f, look.text, 600, Align.RIGHT)
        }
        calendar()
    },
    "day-number" to { data ->
        val length = data.today().lengthOfYear()
        val part = data.now.dayOfYear / length.toFloat()
        // A spiral of the year, wound three times.
        val steps = 180
        val outer = min(w, h) / 2 - 13
        for (i in 0 until steps) {
            val at = i / steps.toFloat()
            val (x, y) = polar(cx, cy, outer - 22 * at, at * 1080)
            dot(x, y, if (at <= part) 3f else 2f, if (at <= part) look.accent else look.track)
        }
        middle("${data.now.dayOfYear}", cx, cy - 4, 36f, weight = 800)
        middle("of $length", cx, cy + 22, 13f, look.muted, 600)
        calendar()
    },
    "tear-off" to { data ->
        val paper = if (look.text == WHITE) 0xFFF7F5EE.toInt() else WHITE
        val ink = 0xFF17171A.toInt()
        box(18f, h - 26, w - 36, 14f, mix(paper, ink, 0.35f), 8f)
        box(14f, h - 32, w - 28, 14f, mix(paper, ink, 0.18f), 8f)
        box(10f, 16f, w - 20, h - 36, paper, 14f)
        box(10f, 16f, w - 20, 36f, look.accent, 14f)
        box(10f, 38f, w - 20, 14f, look.accent, 0f)
        for (x in listOf(cx - 34, cx + 34)) box(x - 4, 8f, 8f, 20f, look.text, 4f)
        middle(data.now.say("MMMM"), cx, 37f, 16f, look.onAccent, max = w - 40)
        middle("${data.now.dayOfMonth}", cx, 87f, 58f, ink, 800)
        text(data.now.say("EEEE"), cx, h - 28, 14f, ink, align = Align.CENTER)
        calendar()
    },
    "weekend" to { data ->
        val now = data.now
        val day = now.dayOfWeek
        val on = day == DayOfWeek.SATURDAY || day == DayOfWeek.SUNDAY || (day == DayOfWeek.FRIDAY && now.hour >= 17)
        val friday = now.toLocalDate().plusDays(((DayOfWeek.FRIDAY.value - day.value + 7) % 7).toLong()).atTime(17, 0).atZone(now.zone)
        if (on) {
            box(0f, 0f, w, h, look.accent, 0f)
            middle("Weekend", cx, cy - 8, fit("Weekend", w - 28, 40f, 800), look.onAccent, 800)
            middle(day.let { now.say("EEEE") }, cx, cy + 24, 16f, look.onAccent, 600)
        } else {
            val hours = Duration.between(now, friday).toHours()
            text("weekend in", M, 32f, 15f, look.muted)
            val number = if (hours >= 24) "${hours / 24}" else "$hours"
            text(number, M - 3, 102f, 86f, weight = 800)
            text(if (hours >= 24) (if (hours / 24 == 1L) "day" else "days") else "hours", M + width(number, 86f, 800) + 4, if (hours >= 24) 80f else 102f, 17f, look.muted)
            if (hours >= 24) text("${hours % 24} h", M + width(number, 86f, 800) + 4, 102f, 17f)
            // Monday to Friday, filled up to now.
            val step = (w - 28) / 5
            for (i in 0..4) {
                val part = (day.value - 1 + now.toLocalTime().dayFraction - i).coerceIn(0f, 1f)
                box(14 + step * i + 1.5f, h - 34, step - 3, 16f, look.track, 6f)
                if (part > 0) box(14 + step * i + 1.5f, h - 34, (step - 3) * part, 16f, look.accent, 6f)
            }
        }
        calendar()
    },
    "day-vertical" to { data ->
        val events = data.events.on(data.today()).filter { !it.allDay }
        val midnight = data.today().atStartOfDay(data.now.zone)
        // Six hours at a time, starting with the hour before this one.
        val from = (data.now.hour - 1).coerceIn(0, 18)
        val top = 58f
        val row = (h - top - 10) / 6
        fun y(time: ZonedDateTime) = top + row * (Duration.between(midnight, time).toMinutes() / 60f - from)
        text(data.now.say("EEEE d"), 20f, 38f, 24f, weight = 700)
        button(w - 34, 32f, 16f, "plus", Action(Kind.NEW_EVENT), "Add an event", look.accent, look.onAccent)
        canvas.save()
        canvas.clipRect(0f, top - 6, w, h)
        for (i in 0..6) {
            val line = top + row * i
            stroke(66f, line, w - 16, line, look.track, 1.4f)
            if (i < 6) text(data.shortClock(midnight.plusHours((from + i).toLong())), 58f, line + 5, 13f, look.muted, 500, Align.RIGHT)
        }
        val taps = mutableListOf<Triple<Float, Float, Event>>()
        val lanes = mutableListOf<ZonedDateTime>()
        for (event in events) {
            var lane = lanes.indexOfFirst { it <= event.start }
            if (lane < 0) {
                lanes += event.end
                lane = lanes.lastIndex
            } else {
                lanes[lane] = event.end
            }
            val a = max(top, y(event.start)) + 1.5f
            val b = min(h, y(event.end)) - 1.5f
            if (b - a < 6 || lane > 2) continue
            val x = 70f + lane * 46
            val color = readable(event.color, this)
            box(x, a, w - x - 14, b - a, mix(look.top, color, 0.34f), 10f)
            box(x, a, 5f, b - a, color, 2f)
            if (b - a > 20) text(event.title, x + 14, a + 18, 15f, max = w - x - 34)
            taps += Triple(a, b, event)
        }
        val now = y(data.now)
        dot(66f, now, 5f, look.accent)
        stroke(66f, now, w - 14, now, look.accent, 2.2f)
        canvas.restore()
        tap(0f, 0f, w - 60, h, Action(Kind.CALENDAR), "Open calendar")
        for ((a, b, event) in taps) tap(66f, a, w - 66, max(30f, b - a), openEvent(event), "Open ${event.title}")
    },
    "three-days" to { data ->
        val step = (w - 16) / 3
        for (i in 0..2) {
            val date = data.today().plusDays(i.toLong())
            val x = 8 + step * i
            box(x + 3, 10f, step - 6, h - 20, if (i == 0) look.accent(0.22f) else look.panel, 18f)
            text(if (i == 0) "Today" else date.atStartOfDay(data.now.zone).say("EEE d"), x + 14, 32f, 14f, if (i == 0) look.accent else look.muted, 700, max = step - 24)
            val events = data.events.on(date).filter { it.end > data.now }
            if (events.isEmpty()) text("Free", x + 14, 56f, 14f, look.muted, 500)
            events.take(if (events.size > 3) 2 else 3).forEachIndexed { k, event ->
                val y = 42f + k * 34
                text(if (event.allDay) "all day" else data.shortClock(event.start), x + 14, y + 12, 12f, readable(event.color, this).let { if (look.text == WHITE) it else mix(it, 0xFF111113.toInt(), 0.5f) }, 700, max = step - 24)
                text(event.title, x + 14, y + 27, 13f, max = step - 24)
            }
            if (events.size > 3) text("+${events.size - 2} more", x + 14, h - 22, 13f, look.muted, 500)
        }
        calendar()
    },
)

package com.widgetzy.engine.layouts

import android.os.SystemClock
import com.widgetzy.data.Action
import com.widgetzy.data.Action.Kind
import com.widgetzy.data.Event
import com.widgetzy.data.WidgetData
import com.widgetzy.data.daysUntil
import com.widgetzy.engine.Align
import com.widgetzy.engine.Frame
import java.time.Duration
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZonedDateTime
import java.time.temporal.WeekFields
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

internal fun gigabytes(bytes: Long) = bytes / 1_000_000_000.0

internal fun Frame.settings(page: String, label: String) = tapAll(Action(Kind.SETTINGS, page), label)

internal val DEVICE: Map<String, Layout> = mapOf(
    "battery-blocks" to {
        val battery = it.battery!!
        val gap = 4f
        val left = w * 0.52f
        val height = (h - 28 - gap * 9) / 10
        for (i in 0..9) {
            val y = 14 + i * (height + gap)
            val part = ((battery.percent - (9 - i) * 10) / 10f).coerceIn(0f, 1f)
            box(left, y, w - left - 14, height, look.track, 4f)
            box(left, y, (w - left - 14) * part, height, look.accent, 4f)
        }
        text("${battery.percent}", 14f, h - 34, fit("${battery.percent}", left - 24, 46f), weight = 700)
        text("percent", 16f, h - 16, 13f, look.muted, 500)
        if (battery.charging) icon("zap", 26f, 28f, 22f, look.accent, true)
        settings("battery", "Battery settings")
    },
    "battery-line" to {
        val battery = it.battery!!
        val end = max(74f, (w - 20) * battery.percent / 100)
        box(10f, 10f, w - 20, h - 20, look.track, 22f)
        box(10f, 10f, end, h - 20, look.accent, 22f)
        middle("${battery.percent}%", 10 + end - 14, cy, 23f, look.onAccent, 700, Align.RIGHT)
        val note = battery.fullInMinutes?.let { left -> "Full in ${Duration.ofMinutes(left.toLong()).words()}" } ?: if (battery.charging) "Charging" else null
        if (note != null && end < w * 0.55f) middle(note, w - 26, cy, 15f, look.muted, 600, Align.RIGHT)
        if (note != null && end >= w * 0.55f) middle(note, 28f, cy, 15f, look.onAccent, 600, Align.LEFT)
        settings("battery", "Battery settings")
    },
    "battery-ring" to {
        val battery = it.battery!!
        val r = min(w, h) / 2 - 27
        ring(cx, cy, r, 25f, battery.percent / 100f, from = 180f)
        middle("${battery.percent}", cx, cy, 40f)
        if (battery.charging) icon("zap", cx, cy + 31, 17f, look.accent, true)
        settings("battery", "Battery settings")
    },
    "battery-day" to { data ->
        val battery = data.battery!!
        val start = data.now.minusHours(24).toInstant().toEpochMilli()
        val now = data.now.toInstant().toEpochMilli()
        val log = data.batteryLog.filter { it.time in start until now }
        text("${battery.percent}%", M, 42f, 34f, weight = 700)
        text(if (battery.charging) "charging" else "last 24 hours", w - M, 34f, 14f, look.muted, 500, Align.RIGHT)
        fun x(time: Long) = M + (w - M * 2) * (time - start) / (now - start).toFloat()
        val floor = h - 14
        fun y(percent: Int) = floor - 78f * percent / 100
        for (level in listOf(50, 100)) stroke(M, y(level), w - M, y(level), look.track, 1.5f)
        var plugged: Long? = null
        for (sample in log) {
            val since = plugged
            if (sample.charging && since == null) plugged = sample.time
            if (!sample.charging && since != null) {
                box(x(since), y(100), x(sample.time) - x(since), floor - y(100), look.panel, 0f)
                plugged = null
            }
        }
        plugged?.let { box(x(it), y(100), w - M - x(it), floor - y(100), look.panel, 0f) }
        val points = log.map { x(it.time) to y(it.percent) } + (w - M to y(battery.percent))
        curve(points, look.accent, 4.5f, floor)
        dot(w - M, y(battery.percent), 6f, look.text)
        if (points.size < 5) text("History builds up through the day", M, 74f, 14f, look.muted, 500)
        settings("battery", "Battery settings")
    },
    "battery-heat" to {
        val battery = it.battery!!
        // The scale runs from 10 to 50 degrees; phones slow down from about 40.
        val fraction = ((battery.celsius - 10) / 40).coerceIn(0.04f, 1f)
        val x = w - 42
        val top = 20f
        val bulb = h - 36
        box(x - 11, top, 22f, bulb - top + 8, look.track, 11f)
        dot(x, bulb, 20f, look.accent)
        val level = bulb - (bulb - top - 6) * fraction
        box(x - 6, level, 12f, bulb - level, look.accent, 6f)
        text("${battery.celsius.roundToInt()}°", M, 66f, 48f, weight = 700)
        text(if (battery.celsius >= 40) "too warm" else if (battery.celsius < 10) "cold" else "normal", M, 88f, 15f, look.muted)
        text("battery", M, h - 17, 14f, look.muted, 500)
        settings("battery", "Battery settings")
    },
    "storage-dial" to { data ->
        val storage = data.storage
        val r = min(w, h) / 2 - 13
        val fraction = storage?.fraction ?: 0f
        ticks(cx, cy, r - 12, r, 48, 3.6f) { if (it < fraction * 48) look.accent else look.track }
        middle(storage?.let { "%.0f".format(gigabytes(it.free)) } ?: "–", cx, cy - 7, 42f)
        middle("GB free", cx, cy + 24, 14f, look.muted, 600)
        settings("storage", "Storage settings")
    },
    "memory-cells" to {
        val memory = it.memory!!
        val lit = (memory.fraction * 48).roundToInt()
        val size = 13f
        val step = (w - M * 2 + 4) / 8
        val row = min(step * 0.86f, (h - 64) / 6)
        for (i in 0 until 48) box(M + i % 8 * step, M + i / 8 * row, size, size, if (i < lit) look.accent else look.track, 3.5f)
        val used = text("%.1f".format(gigabytes(memory.used)), M, h - 17, 26f, weight = 700)
        text("of %.0f GB".format(gigabytes(memory.total)), M + used + 6, h - 18, 14f, look.muted, 500)
        tapAll(Action(Kind.REFRESH), "Measure memory again")
    },
)

internal fun WidgetData.ahead(): List<Event> = events.filter { it.end > now }

internal fun WidgetData.day(event: Event): String {
    val date = maxOf(event.start.toLocalDate(), now.toLocalDate())
    return when (daysUntil(date.toEpochDay(), now.toLocalDate())) {
        0 -> "Today"
        1 -> "Tomorrow"
        else -> event.start.say("EEEE")
    }
}

internal fun WidgetData.hours(event: Event) = if (event.allDay) "All day" else "${clock(event.start)} – ${clock(event.end)}"

internal fun readable(color: Int, frame: Frame): Int = if (color == 0) frame.look.accent else color or (0xFF shl 24)

internal fun Frame.nothing(title: String) {
    icon("calendar", cx, cy - 16, 30f, look.accent)
    text(title, cx, cy + 24, 17f, align = Align.CENTER, max = w - 24)
    tapAll(Action(Kind.NEW_EVENT), "Add an event")
}

/** Weeks as rows, starting on the day the phone's region starts its week. */
internal fun YearMonth.offset(): Int {
    val first = WeekFields.of(Locale.getDefault()).firstDayOfWeek
    return (atDay(1).dayOfWeek.value - first.value + 7) % 7
}

internal val CALENDAR: Map<String, Layout> = mapOf(
    "calendar-next" to { data ->
        val events = data.ahead().sortedBy { it.allDay && it.start.toLocalDate() <= data.now.toLocalDate() }
        val event = events.firstOrNull()
        if (event == null) {
            nothing("Nothing in the next week")
        } else {
            box(14f, 18f, 7f, h - 66, readable(event.color, this), 4f)
            text("${data.day(event)}, ${data.hours(event)}", 34f, 32f, 15f, look.muted, max = w - 50)
            val end = wrap(event.title, 34f, 60f, w - 50, 23f, if (event.place.isBlank()) 2 else 1, weight = 700)
            if (event.place.isNotBlank()) text(event.place, 34f, end + 22, 15f, look.muted, 500, max = w - 50)
            tapAll(Action(Kind.EVENT, "${event.id}:${event.start.toInstant().toEpochMilli()}:${event.end.toInstant().toEpochMilli()}"), "Open ${event.title}")
            val then = events.getOrNull(1)
            stroke(14f, h - 37, w - 14, h - 37, look.track, 1.5f)
            text(then?.let { "Then ${it.title}, ${if (it.allDay) data.day(it).lowercase() else data.clock(it.start)}" } ?: "Nothing after that", 14f, h - 15, 14f, look.muted, 500, max = w - 28)
        }
    },
    "calendar-rail" to { data ->
        val today = data.now.toLocalDate()
        val events = data.events.filter { !it.allDay && it.start.toLocalDate() <= today && it.end.toLocalDate() >= today }
        val midnight = today.atStartOfDay(data.now.zone)
        fun hour(time: ZonedDateTime) = (Duration.between(midnight, time).toMinutes() / 60f).coerceIn(0f, 24f)
        // Working hours, stretched to fit anything earlier or later.
        val from = min(8f, events.minOfOrNull { hour(it.start) }?.toInt()?.toFloat() ?: 8f)
        val to = max(20f, events.maxOfOrNull { hour(it.end) } ?: 20f)
        fun x(hour: Float) = M + (w - M * 2) * ((hour - from) / (to - from)).coerceIn(0f, 1f)
        val left = events.count { it.end > data.now }
        text(if (left == 0) "Day is clear" else if (left == 1) "1 event left" else "$left events left", M, 34f, 20f, weight = 700)
        text(data.now.say("EEE d"), w - M, 33f, 15f, look.muted, align = Align.RIGHT)
        val lanes = mutableListOf<ZonedDateTime>()
        val top = 54f
        box(M, top, w - M * 2, 66f, look.panel, 14f)
        for (event in events) {
            var lane = lanes.indexOfFirst { it <= event.start }
            if (lane < 0) {
                lanes += event.end
                lane = lanes.lastIndex
            } else {
                lanes[lane] = event.end
            }
            if (lane > 2) continue
            val start = x(hour(event.start))
            val width = max(7f, x(hour(event.end)) - start - 2)
            val color = readable(event.color, this)
            box(start, top + 5 + lane * 19, width, 17f, if (event.end <= data.now) mix(look.top, color, 0.4f) else color, 5f)
        }
        val now = data.now.hour + data.now.minute / 60f
        if (now in from..to) {
            stroke(x(now), top - 5, x(now), top + 71, look.text, 2.5f)
            dot(x(now), top - 5, 4.5f, look.text)
        }
        var mark = from.toInt()
        while (mark <= to) {
            val align = if (mark == from.toInt()) Align.LEFT else if (mark >= to.toInt()) Align.RIGHT else Align.CENTER
            text(midnight.plusHours(mark.toLong()).say(if (data.is24Hour) "HH" else "ha"), x(mark.toFloat()), h - 17, 12f, look.muted, 500, align)
            mark += 4
        }
        tapAll(Action(Kind.CALENDAR), "Open calendar")
    },
    "calendar-agenda" to { data ->
        val events = data.ahead().take(6)
        if (events.isEmpty()) {
            nothing("Nothing in the next week")
        } else {
            text(data.now.say("EEEE"), 20f, 38f, 24f, weight = 700)
            text(data.now.say("d MMMM"), w - 62, 37f, 15f, look.muted, 500, Align.RIGHT)
            tap(0f, 0f, w - 60, 50f, Action(Kind.CALENDAR), "Open calendar")
            button(w - 34, 32f, 16f, "plus", Action(Kind.NEW_EVENT), "Add an event", look.accent, look.onAccent)
            var y = 56f
            var day = ""
            for (event in events) {
                val name = data.day(event)
                val heading = if (name != day) 21f else 0f
                if (y + heading + 40 > h - 6) break
                if (heading > 0) text(name, 20f, y + 14, 13f, look.accent)
                day = name
                y += heading
                dot(26f, y + 14, 5f, readable(event.color, this))
                text(event.title, 42f, y + 19, 16f, max = w - 62)
                text(data.hours(event), 42f, y + 36, 13f, look.muted, 500, max = w - 62)
                tap(0f, y, w, 41f, Action(Kind.EVENT, "${event.id}:${event.start.toInstant().toEpochMilli()}:${event.end.toInstant().toEpochMilli()}"), "Open ${event.title}")
                y += 43
            }
        }
    },
    "month-sheet" to { data ->
        val month = YearMonth.from(data.now)
        val offset = month.offset()
        val rows = (offset + month.lengthOfMonth() + 6) / 7
        text(data.now.say("LLLL").sentenceCase, 20f, 42f, 28f, weight = 700)
        text("${data.now.year}", w - 20, 41f, 18f, look.muted, 500, Align.RIGHT)
        val cell = (w - 28) / 7
        val height = (h - 86) / rows
        val first = WeekFields.of(Locale.getDefault()).firstDayOfWeek
        for (i in 0..6) {
            val name = first.plus(i.toLong()).getDisplayName(java.time.format.TextStyle.NARROW, Locale.getDefault())
            text(name, 14 + cell * (i + 0.5f), 68f, 13f, look.muted, align = Align.CENTER)
        }
        for (date in 1..month.lengthOfMonth()) {
            val at = offset + date - 1
            val x = 14 + cell * (at % 7 + 0.5f)
            val y = 76 + height * (at / 7 + 0.5f)
            val today = date == data.now.dayOfMonth
            if (today) dot(x, y, min(height, cell) / 2 - 1, look.accent)
            middle("$date", x, y, 17f, if (today) look.onAccent else if (date < data.now.dayOfMonth) look.muted else look.text, 600)
        }
        tapAll(Action(Kind.CALENDAR), "Open calendar")
    },
    "big-date" to {
        val date = "${it.now.dayOfMonth}"
        text(date, w - 12, h - 26, min(fit(date, w - 54, 132f, 800), (h - 68) / Frame.CAPS), weight = 800, align = Align.RIGHT)
        canvas.save()
        canvas.rotate(-90f, 34f, h - 26)
        val name = it.now.say("EEEE")
        text(name, 34f, h - 26, fit(name, h - 44, 22f), look.accent)
        canvas.restore()
        text(it.now.say("MMMM"), w - 14, 32f, 16f, look.muted, align = Align.RIGHT)
        tapAll(Action(Kind.CALENDAR), "Open calendar")
    },
    "year-dots" to { data ->
        val length = data.now.toLocalDate().lengthOfYear()
        val today = data.now.dayOfYear
        text("${data.now.year}", 20f, 40f, 26f, weight = 700)
        text("${length - today} days left", w - 20, 39f, 16f, look.muted, align = Align.RIGHT)
        val columns = 23
        val step = min((w - 36) / columns, (h - 74) / 16)
        val left = (w - step * columns) / 2
        val row = (h - 78) / 16
        for (i in 1..length) {
            val x = left + step * ((i - 1) % columns + 0.5f)
            val y = 60 + row * ((i - 1) / columns + 0.5f)
            dot(x, y, if (i == today) step * 0.46f else step * 0.3f, if (i == today) look.accent else if (i < today) look.text else look.track)
        }
        tapAll(Action(Kind.CALENDAR), "Open calendar")
    },
    "year-bar" to { data ->
        val step = (w - M * 2) / 12
        for (i in 1..12) {
            val x = M + (i - 1) * step
            val month = YearMonth.of(data.now.year, i)
            val part = if (i < data.now.monthValue) 1f else if (i > data.now.monthValue) 0f else data.now.dayOfMonth / month.lengthOfMonth().toFloat()
            box(x + 1.5f, 16f, step - 3, 22f, look.track, 6f)
            if (part > 0) box(x + 1.5f, 16f, max(4f, (step - 3) * part), 22f, look.accent, 6f)
            val current = i == data.now.monthValue
            text(month.atDay(1).atStartOfDay(data.now.zone).say("LLLLL"), x + step / 2, h - 14, 13f, if (current) look.text else look.muted, if (current) 700 else 500, Align.CENTER)
        }
        tapAll(Action(Kind.CALENDAR), "Open calendar")
    },
)

/** "3 days" to a date ahead, or since one that has passed. */
internal fun WidgetData.countdown(): Pair<Int, String> {
    val days = daysUntil(config.date!!, now.toLocalDate())
    val unit = if (abs(days) == 1) "day" else "days"
    val title = config.title.ifBlank { LocalDate.ofEpochDay(config.date!!).atStartOfDay(now.zone).say("d MMMM") }
    return abs(days) to if (days >= 0) "$unit until $title" else "$unit since $title"
}

internal val LISTS: Map<String, Layout> = mapOf(
    "task-list" to { data ->
        val tasks = data.config.tasks.sortedBy { it.done }
        val left = tasks.count { !it.done }
        text(data.config.title.ifBlank { "Tasks" }, 20f, 40f, 25f, weight = 700, max = w - 130)
        text(if (left == 0) "All done" else "$left left", w - 62, 38f, 15f, look.accent, align = Align.RIGHT)
        button(w - 34, 32f, 16f, "plus", Action(Kind.CONFIGURE), "Edit tasks", look.accent, look.onAccent)
        val row = 42f
        val rows = ((h - 66) / row).toInt()
        val shown = if (tasks.size > rows) tasks.take(rows - 1) else tasks
        shown.forEachIndexed { i, task ->
            val y = 60 + row * (i + 0.5f)
            if (task.done) {
                dot(32f, y, 12f, look.track)
                icon("check", 32f, y, 15f, look.muted, stroke = 3f)
            } else {
                circle(32f, y, 11f, look.accent, 2.6f)
            }
            val width = text(task.text, 56f, y + 6, 17f, if (task.done) look.muted else look.text, if (task.done) 500 else 600, max = w - 76)
            if (task.done) stroke(56f, y, 56 + width, y, look.muted, 1.6f)
            tap(0f, y - row / 2, w, row, Action(Kind.TASK, "${task.id}"), if (task.done) "Mark ${task.text} not done" else "Tick off ${task.text}")
        }
        if (tasks.size > shown.size) {
            text("and ${tasks.size - shown.size} more", 56f, 60 + row * (shown.size + 0.5f) + 5, 15f, look.muted, 500)
            tap(0f, 60 + row * shown.size, w, row, Action(Kind.CONFIGURE), "See all tasks")
        }
    },
    "note" to {
        path(look.accent) {
            moveTo(w - 40, 0f)
            lineTo(w, 40f)
            lineTo(w, 0f)
            close()
        }
        sentence("*${it.config.text.clean()}*", 14f, 14f, w - 28, h - 24, 34f)
        tapAll(Action(Kind.CONFIGURE), "Edit note")
    },
    "counter" to {
        val count = "${it.config.count}".replace('-', '−')
        text(it.config.title.ifBlank { "Count" }, cx, 30f, 15f, look.muted, align = Align.CENTER, max = w - 24)
        middle(count, cx, cy - 4, fit(count, w - 28, 74f))
        val y = h - 27
        box(12f, y - 17, cx - 15, 34f, look.panel, 17f)
        box(cx + 3, y - 17, cx - 15, 34f, look.accent, 17f)
        icon("minus", 12 + (cx - 15) / 2, y, 20f, stroke = 2.6f)
        icon("plus", cx + 3 + (cx - 15) / 2, y, 20f, look.onAccent, stroke = 2.6f)
        tap(0f, 0f, cx, h, Action(Kind.COUNT, "-1"), "Take one away")
        tap(cx, 0f, cx, h, Action(Kind.COUNT, "1"), "Add one")
    },
    "habit-grid" to { data ->
        val today = data.now.toLocalDate()
        val days = data.config.days
        val done = today.toEpochDay() in days
        var streak = 0
        var day = today.toEpochDay() - if (done) 0 else 1
        while (day in days) {
            streak++
            day--
        }
        text(data.config.title.ifBlank { "Habit" }, M, 32f, 18f, weight = 700, max = w - 150)
        text(if (streak == 1) "1 day streak" else "$streak day streak", w - M, 32f, 14f, look.accent, align = Align.RIGHT)
        val rows = 7
        val step = min((w - M * 2) / 18, (h - 56) / rows)
        val gap = step * 0.2f
        val pitch = (w - M * 2) / 18
        val first = WeekFields.of(Locale.getDefault()).firstDayOfWeek
        val weekday = (today.dayOfWeek.value - first.value + 7) % 7
        for (i in 0 until 18 * 7) {
            val ahead = i - (17 * 7 + weekday)
            if (ahead > 0) continue
            val x = M + i / 7 * pitch
            val y = 45 + i % 7 * step
            val marked = today.toEpochDay() + ahead in days
            box(x, y, pitch - 3, step - gap, if (marked) look.accent else look.track, 3.5f)
            if (ahead == 0) boxOutline(x, y, pitch - 3, step - gap, look.text, 3.5f, 1.8f)
        }
        tapAll(Action(Kind.HABIT), if (done) "Unmark today" else "Mark today done")
    },
    "countdown-days" to {
        val (days, label) = it.countdown()
        text("$days", 10f, h * 0.60f, fit("$days", w - 22, 112f, 800), look.accent, 800)
        wrap(label, 14f, h - 34, w - 26, 16f, 2)
        tapAll(Action(Kind.CONFIGURE), "Change countdown")
    },
    "countdown-dots" to { data ->
        val (days, label) = data.countdown()
        val number = text("$days", M, 42f, 34f, weight = 700)
        text(label, M + number + 8, 41f, 16f, look.muted, max = w - M * 2 - number - 8)
        // Dots shrink to fit what is left, down to a size that can still be counted.
        val area = (w - M * 2) to (h - 56 - 14)
        var step = 26f
        while (step > 9 && (area.first / step).toInt() * (area.second / step).toInt() < days) step -= 0.5f
        val columns = (area.first / step).toInt()
        val room = columns * (area.second / step).toInt()
        for (i in 0 until min(days, room)) {
            val last = i == min(days, room) - 1
            dot(M + step * (i % columns + 0.5f), 56 + step * (i / columns + 0.5f), step * 0.34f, if (last) look.accent else look.text)
        }
        tapAll(Action(Kind.CONFIGURE), "Change countdown")
    },
    "stopwatch" to { data ->
        val config = data.config
        val running = config.startedAt != null
        val passed = config.elapsed + (config.startedAt?.let { max(0L, System.currentTimeMillis() - it) } ?: 0)
        val fresh = !running && passed == 0L
        if (running) {
            counter(6f, 26f, w - 12, 56f, 44f, SystemClock.elapsedRealtime() - passed, true)
        } else {
            val seconds = passed / 1000
            val label = if (seconds >= 3600) "%d:%02d:%02d".format(seconds / 3600, seconds / 60 % 60, seconds % 60) else "%02d:%02d".format(seconds / 60, seconds % 60)
            middle(label, cx, 54f, fit(label, w - 24, 46f), if (fresh) look.muted else look.text)
        }
        val y = h - 41
        tapAll(Action(Kind.STOPWATCH), if (running) "Stop" else "Start")
        if (fresh) {
            box(14f, y - 25, w - 28, 50f, look.accent, 25f)
            icon("play", cx, y, 24f, look.onAccent, true)
        } else {
            val split = w - 28 - 58
            box(14f, y - 25, split, 50f, if (running) look.panel else look.accent, 25f)
            icon(if (running) "pause" else "play", 14 + split / 2, y, 24f, if (running) look.text else look.onAccent, true)
            button(w - 39, y, 25f, "rotate-ccw", Action(Kind.STOPWATCH_RESET), "Reset")
        }
    },
)

internal val SKY: Map<String, Layout> = mapOf(
    "sun-path" to { data ->
        val sky = data.sky!!
        val midnight = data.now.toLocalDate().atStartOfDay(data.now.zone)
        val samples = List(49) { sky.height(midnight.plusMinutes(it * 30L)).toFloat() }
        val reach = max(samples.max(), -samples.min()).coerceAtLeast(10f)
        val level = 84f
        fun y(height: Float) = level - height / reach * 46
        // Only the part of the path above the horizon is bright.
        canvas.save()
        canvas.clipRect(0f, 0f, w, level)
        curve(samples.mapIndexed { i, height -> w * i / 48 to y(height) }, look.accent, 4f, level)
        canvas.restore()
        canvas.save()
        canvas.clipRect(0f, level, w, h)
        curve(samples.mapIndexed { i, height -> w * i / 48 to y(height) }, look.track, 4f)
        canvas.restore()
        stroke(0f, level, w, level, look.muted, 1.5f)
        val x = w * data.now.toLocalTime().toSecondOfDay() / 86_400f
        val height = sky.height(data.now).toFloat()
        dot(x, y(height), 13f, look.accent(0.35f))
        dot(x, y(height), 8f, if (height > 0) look.text else look.muted)
        val sun = sky.today!!
        if (sun.rise == null && sun.set == null) {
            text(if (sun.daylight.toHours() > 12) "Sun stays up all day" else "Sun stays down all day", cx, h - 16, 16f, align = Align.CENTER)
        } else {
            icon("sunrise", M + 9, h - 21, 18f, look.accent)
            text(sun.rise?.let(data::clock) ?: "–", M + 24, h - 15, 16f)
            text(sun.set?.let(data::clock) ?: "–", w - M - 24, h - 15, 16f, align = Align.RIGHT)
            icon("sunset", w - M - 9, h - 21, 18f, look.accent)
        }
        tapAll(Action(Kind.REFRESH), "Refresh")
    },
    "moon-phase" to {
        val sky = it.sky!!
        val r = min(w, h) / 2 - 33
        val y = cy - 15
        dot(cx, y, r, if (look.text == WHITE) mix(look.top, look.text, 0.14f) else 0xFF3A3A40.toInt())
        val phase = sky.moonPhase
        val lit = if (look.text == WHITE) 0xFFF1EDDF.toInt() else 0xFFE8C468.toInt()
        canvas.save()
        // South of the equator the moon is seen the other way up.
        if (sky.southern) canvas.rotate(180f, cx, y)
        path(lit) {
            // Outer edge down the lit side, then back along the curved shadow line.
            val waxing = phase < 0.5
            val shadow = kotlin.math.cos(2 * Math.PI * phase).toFloat() * r * if (waxing) 1 else -1
            for (i in 0..60) {
                val angle = Math.PI * i / 60
                val px = cx + (if (waxing) 1 else -1) * r * kotlin.math.sin(angle).toFloat()
                val py = y - r * kotlin.math.cos(angle).toFloat()
                if (i == 0) moveTo(px, py) else lineTo(px, py)
            }
            for (i in 60 downTo 0) {
                val angle = Math.PI * i / 60
                lineTo(cx + shadow * kotlin.math.sin(angle).toFloat(), y - r * kotlin.math.cos(angle).toFloat())
            }
            close()
        }
        canvas.restore()
        text(sky.moonName, cx, h - 29, 15f, align = Align.CENTER, max = w - 16)
        text("${(sky.moonLit * 100).roundToInt()}% lit", cx, h - 12, 13f, look.muted, 500, Align.CENTER)
        tapAll(Action(Kind.REFRESH), "Refresh")
    },
    "day-length" to {
        val sky = it.sky!!
        val light = sky.today!!.daylight
        val change = light.minus(sky.yesterday!!.daylight).seconds
        val r = w * 0.40f
        val y = h * 0.62f
        arc(cx, y, r, -90f, 180f, look.track, 16f)
        arc(cx, y, r, -90f, max(1f, 180 * light.toMinutes() / 1440f), look.accent, 16f)
        text("${light.toHours()}:%02d".format(light.toMinutes() % 60), cx, y + 1, 34f, weight = 700, align = Align.CENTER)
        text("of daylight", cx, y + 21, 14f, look.muted, 500, Align.CENTER)
        val amount = abs(change)
        text("${amount / 60}m ${amount % 60}s ${if (change >= 0) "longer" else "shorter"}", cx, h - 15, 14f, look.accent, align = Align.CENTER, max = w - 12)
        tapAll(Action(Kind.REFRESH), "Refresh")
    },
    "compass" to { data ->
        val heading = data.config.reading?.heading
        val r = min(w, h) / 2 - 14
        path(look.accent) {
            moveTo(cx - 8, 5f)
            lineTo(cx + 8, 5f)
            lineTo(cx, 17f)
            close()
        }
        canvas.save()
        canvas.rotate(-(heading ?: 0f), cx, cy + 4)
        ticks(cx, cy + 4, r - 12, r - 3, 36, 2.6f) { if (it == 0 && heading != null) look.accent else if (it % 9 == 0) look.text else look.track }
        for ((i, name) in listOf("N", "E", "S", "W").withIndex()) {
            canvas.save()
            canvas.rotate(90f * i, cx, cy + 4)
            middle(name, cx, cy + 4 - r + 23, 14f, if (i == 0) look.accent else look.muted)
            canvas.restore()
        }
        canvas.restore()
        if (heading == null) {
            middle("Tap to", cx, cy - 4, 15f, look.muted, 600)
            middle("measure", cx, cy + 14, 15f, look.muted, 600)
        } else {
            middle("${heading.roundToInt() % 360}°", cx + 3, cy - 1, 32f)
            middle(data.taken(), cx, cy + 23, 12f, look.muted, 600)
        }
        tapAll(Action(Kind.SENSOR), "Take a new compass reading")
    },
    "level" to { data ->
        val reading = data.config.reading
        val pitch = reading?.pitch
        val roll = reading?.roll
        val r = min(w, h) / 2 - 26
        val y = cy - 12
        dot(cx, y, r, look.panel)
        circle(cx, y, r * 0.36f, look.muted, 2f)
        stroke(cx - r, y, cx - r * 0.55f, y, look.track, 2f)
        stroke(cx + r * 0.55f, y, cx + r, y, look.track, 2f)
        if (pitch == null || roll == null) {
            text("Tap to measure", cx, h - 14, 15f, look.muted, align = Align.CENTER)
        } else {
            // The bubble floats to the high side and stops at the rim, reached at 15 degrees.
            val tilt = kotlin.math.hypot(pitch, roll)
            val reach = min(1f, tilt / 15) * (r * 0.74f)
            val scale = if (tilt == 0f) 0f else reach / tilt
            dot(cx + roll * scale, y - pitch * scale, r * 0.25f, look.accent)
            text(if (tilt < 0.5f) "Level" else "%.1f°".format(tilt), M, h - 13, 19f, weight = 700)
            text(data.taken(), w - M, h - 13, 13f, look.muted, 500, Align.RIGHT)
        }
        tapAll(Action(Kind.SENSOR), "Take a new level reading")
    },
    "tilt" to { data ->
        val reading = data.config.reading
        val angles = listOf("Side to side" to reading?.roll, "Front to back" to reading?.pitch)
        angles.forEachIndexed { i, (label, angle) ->
            val x = w * (0.25f + 0.5f * i)
            text(label, x, 28f, 14f, look.muted, align = Align.CENTER)
            stroke(x - 60, 76f, x + 60, 76f, look.track, 3f)
            if (angle != null) {
                val shown = angle.coerceIn(-40f, 40f)
                val (x1, y1) = polar(x, 76f, 58f, 90 - shown)
                val (x2, y2) = polar(x, 76f, 58f, 270 - shown)
                stroke(x1, y1, x2, y2, look.accent, 6f)
                dot(x, 76f, 5f, look.text)
                text("%.1f°".format(abs(angle)), x, h - 14, 26f, weight = 700, align = Align.CENTER)
            }
        }
        if (reading?.roll == null) {
            text("Tap to measure", cx, h - 18, 17f, align = Align.CENTER)
        } else {
            middle(data.taken(), cx, h - 23, 12f, look.muted, 500)
        }
        tapAll(Action(Kind.SENSOR), "Take a new tilt reading")
    },
)

/** When a sensor was read, so an old value never passes for a live one. */
internal fun WidgetData.taken(): String = shortClock(java.time.Instant.ofEpochMilli(config.reading!!.time).atZone(now.zone))

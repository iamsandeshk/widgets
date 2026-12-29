package com.widgetzy.engine.layouts

import android.os.SystemClock
import com.google.zxing.WriterException
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import com.google.zxing.qrcode.encoder.Encoder
import com.widgetzy.catalog.Counts
import com.widgetzy.catalog.Focus
import com.widgetzy.catalog.Words
import com.widgetzy.data.Action
import com.widgetzy.data.Action.Kind
import com.widgetzy.data.WidgetData
import com.widgetzy.data.daysUntil
import com.widgetzy.engine.Align
import com.widgetzy.engine.Frame
import java.time.LocalDate
import java.time.Period
import java.time.YearMonth
import java.time.temporal.WeekFields
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private fun Frame.edit(label: String) = tapAll(Action(Kind.CONFIGURE), label)

private fun number(value: Int) = "%,d".format(value).replace('-', '−')

private val WidgetData.day: Long get() = now.toLocalDate().toEpochDay()

private val WidgetData.counted: Int get() = Counts.now(config, now.toLocalDate())

private fun WidgetData.millis() = now.toInstant().toEpochMilli()

/** Buttons in a row, each adding its amount. */
private fun Frame.amounts(amounts: List<Int>, x: Float, y: Float, width: Float, height: Float) {
    val step = width / (amounts.size + 1)
    amounts.forEachIndexed { i, amount ->
        box(x + step * i + 2, y, step - 4, height, if (i == 0) look.accent else look.panel, height / 2)
        middle("+$amount", x + step * (i + 0.5f), y + height / 2, 16f, if (i == 0) look.onAccent else look.text)
        tap(x + step * i, y - 6, step, height + 12, Action(Kind.COUNT, "$amount"), "Add $amount")
    }
    val last = x + step * (amounts.size + 0.5f)
    box(last - step / 2 + 2, y, step - 4, height, look.panel, height / 2)
    icon("undo-2", last, y + height / 2, 18f, look.muted, stroke = 2.4f)
    tap(last - step / 2, y - 6, step, height + 12, Action(Kind.COUNT, "undo"), "Undo the last one")
}

/** Scanners need dark squares on white with a clear margin, so this looks the same in every theme. */
private fun Frame.code(text: String, x: Float, y: Float, side: Float) {
    val matrix = try {
        Encoder.encode(text, ErrorCorrectionLevel.M, mapOf(com.google.zxing.EncodeHintType.CHARACTER_SET to "UTF-8")).matrix
    } catch (_: WriterException) {
        return wrap("Too long for a code", x, y + side / 2, side, 16f, 2, look.muted).let { }
    }
    box(x, y, side, side, WHITE, 16f)
    val quiet = side * 0.07f
    val cell = (side - quiet * 2) / matrix.width
    for (row in 0 until matrix.height) {
        var column = 0
        while (column < matrix.width) {
            val from = column
            while (column < matrix.width && matrix.get(column, row) == 1.toByte()) column++
            if (column > from) box(x + quiet + from * cell, y + quiet + row * cell, (column - from) * cell, cell + 0.15f, 0xFF000000.toInt(), 0f) else column++
        }
    }
}

private fun Frame.focusButton(data: WidgetData, x: Float, y: Float, radius: Float) {
    val phase = Focus.phase(data.config.numbers, data.millis())
    val running = phase == Focus.Phase.WORK || phase == Focus.Phase.REST
    val minutes = Focus.minutes(data.config.numbers, data.millis(), data.day)
    button(
        x, y, radius, if (running) "x" else "play", Action(Kind.FOCUS, if (running) "stop" else "$minutes"),
        if (running) "Stop" else "Start $minutes minutes", if (running) look.panel else look.accent, if (running) look.text else look.onAccent, !running,
    )
}

/** Time left while the timer runs, otherwise the length of what comes next. */
private fun Frame.focusTime(data: WidgetData, x: Float, y: Float, width: Float, height: Float, size: Float, align: Align = Align.CENTER) {
    val left = (data.config.numbers["until"] ?: 0) - data.millis()
    if (left > 0) {
        counter(x, y, width, height, size, SystemClock.elapsedRealtime() + left, true, true, align = align)
    } else {
        val minutes = Focus.minutes(data.config.numbers, data.millis(), data.day)
        middle("%d:00".format(minutes), if (align == Align.LEFT) x else x + width / 2, y + height / 2, size, look.text, 700, align)
    }
}

internal class Unit2(val from: String, val to: String, val factor: Double, val offset: Double = 0.0) {
    fun convert(value: Double, back: Boolean) = if (back) (value - offset) / factor else value * factor + offset
}

internal val UNITS = listOf(
    Unit2("cm", "in", 1 / 2.54), Unit2("m", "ft", 1 / 0.3048), Unit2("km", "mi", 1 / 1.609344), Unit2("kg", "lb", 1 / 0.45359237),
    Unit2("L", "US gal", 1 / 3.785411784), Unit2("°C", "°F", 1.8, 32.0),
)

private fun Frame.keypad(key: String, x: Float, y: Float, width: Float, height: Float) {
    val keys = listOf("7", "8", "9", "4", "5", "6", "1", "2", "3", "clear", "0", "del")
    val step = width / 3
    val row = height / 4
    keys.forEachIndexed { i, name ->
        val left = x + step * (i % 3)
        val top = y + row * (i / 3)
        val digit = name.length == 1
        box(left + 2.5f, top + 2.5f, step - 5, row - 5, if (digit) look.panel else look.track, 14f)
        when (name) {
            "del" -> icon("delete", left + step / 2, top + row / 2, 22f)
            else -> middle(if (digit) name else "C", left + step / 2, top + row / 2, 21f, if (digit) look.text else look.accent)
        }
        tap(left, top, step, row, Action(Kind.TYPE, "$key:$name"), if (name == "del") "Delete" else if (digit) name else "Clear")
    }
}

internal val MORE_LISTS: Map<String, Layout> = mapOf(
    "focus" to { data ->
        val numbers = data.config.numbers
        val now = data.millis()
        val left = max(0L, (numbers["until"] ?: 0) - now)
        val r = min(w, h) / 2 - 12
        val lit = if (left > 0) (left * 60 / max(1L, numbers["length"] ?: 1)).toInt() + 1 else 60
        ticks(cx, cy, r - 9, r, 60, 3f) { i -> if (i < lit) (if (left > 0) look.accent else look.muted) else look.track }
        middle(Focus.phase(numbers, now).label, cx, cy - 35, 14f, look.muted, 600, max = r * 1.3f)
        focusTime(data, cx - 48, cy - 26, 96f, 44f, 33f)
        focusButton(data, cx, cy + 38, 18f)
    },
    "focus-wide" to { data ->
        val numbers = data.config.numbers
        val done = Focus.done(numbers, data.millis(), data.day)
        text(Focus.phase(numbers, data.millis()).label, M, 34f, 19f, look.accent, 700)
        text("$done ${if (done == 1) "session" else "sessions"} today", w - M, 33f, 14f, look.muted, align = Align.RIGHT)
        focusTime(data, 14f, 44f, w - 100, 62f, 58f, Align.LEFT)
        focusButton(data, w - 46, 78f, 28f)
        // Four sessions make a round, with the long break after it.
        val step = (w - M * 2) / 4
        val round = if (done > 0 && done % 4 == 0 && Focus.phase(numbers, data.millis()) != Focus.Phase.WORK) 4 else done % 4
        for (i in 0..3) box(M + step * i + 2, h - 34, step - 4, 14f, if (i < round) look.accent else look.track, 7f)
    },
    "task-next" to { data ->
        val task = data.config.tasks.firstOrNull { !it.done }
        val left = data.config.tasks.count { !it.done }
        if (task == null) {
            dot(38f, cy, 17f, look.accent)
            icon("check", 38f, cy, 20f, look.onAccent, stroke = 3f)
            middle("All done", 68f, cy, 21f, align = Align.LEFT)
            edit("Edit tasks")
        } else {
            circle(38f, cy, 15f, look.accent, 3f)
            text(task.text, 68f, cy + 1, fit(task.text, w - 84, 19f, 600).coerceAtLeast(15f), max = w - 84)
            text(if (left == 1) "last one" else "${left - 1} more after this", 68f, cy + 20, 13f, look.muted, 500)
            edit("Edit tasks")
            tap(0f, 0f, 72f, h, Action(Kind.TASK, "${task.id}"), "Tick off ${task.text}")
        }
    },
    "task-ring" to { data ->
        val tasks = data.config.tasks
        val done = tasks.count { it.done }
        val r = min(w, h) / 2 - 18
        // One slice for each task.
        val sweep = 360f / tasks.size
        val gap = if (tasks.size == 1) 0f else min(8f, sweep * 0.3f)
        for (i in tasks.indices) arc(cx, cy, r, i * sweep + gap / 2, sweep - gap, if (i < done) look.accent else look.track, 14f, false)
        middle("$done/${tasks.size}", cx, cy - 6, 34f)
        middle(if (done == tasks.size) "all done" else "done", cx, cy + 20, 14f, look.muted, 600)
        edit("Edit tasks")
    },
    "task-board" to { data ->
        val (done, open) = data.config.tasks.partition { it.done }
        listOf(Triple("To do", open, 0f), Triple("Done", done, cx)).forEachIndexed { i, (name, tasks, x) ->
            val width = w / 2 - 15
            val left = x + if (i == 0) 10 else 5
            text(name, left + 6, 34f, 18f, weight = 700)
            text("${tasks.size}", left + width - 6, 34f, 18f, look.accent, 700, Align.RIGHT)
            val row = 50f
            val rows = ((h - 56) / row).toInt()
            tasks.take(if (tasks.size > rows) rows - 1 else rows).forEachIndexed { k, task ->
                val y = 48 + row * k
                box(left, y, width, row - 6, if (i == 0) look.panel else look.track, 13f)
                middle(task.text, left + 12, y + (row - 6) / 2, 14f, if (i == 0) look.text else look.muted, 600, Align.LEFT, width - 22)
            }
            if (tasks.size > rows) text("and ${tasks.size - rows + 1} more", left + 12, 48 + row * (rows - 1) + 26, 14f, look.muted, 500)
        }
        edit("Edit tasks")
        for ((x, tasks) in listOf(0f to open, cx to done)) {
            val rows = ((h - 56) / 50).toInt()
            tasks.take(if (tasks.size > rows) rows - 1 else rows).forEachIndexed { k, task ->
                tap(x, 48f + 50 * k, cx, 50f, Action(Kind.TASK, "${task.id}"), if (task.done) "Mark ${task.text} not done" else "Tick off ${task.text}")
            }
        }
    },
    "note-lined" to {
        val paper = if (look.text == WHITE) 0xFFF5F0DC.toInt() else WHITE
        box(0f, 0f, w, h, paper, 0f)
        val row = 34f
        var y = 56f
        while (y < h) {
            stroke(0f, y, w, y, 0x334A7BB5, 1.3f)
            y += row
        }
        stroke(38f, 0f, 38f, h, 0x66E05050, 1.5f)
        val ink = 0xFF23252B.toInt()
        val size = if (it.config.text.length > 170) 17f else 20f
        wrap(it.config.text, 52f, 49f, w - 68, size, ((h - 40) / row).toInt(), ink, 500, row / size)
        edit("Edit note")
    },
    "note-sticky" to {
        val ink = 0xFF1B1B1E.toInt()
        val paper = if (look.text == WHITE) look.accent else mix(look.accent, WHITE, 0.72f)
        canvas.save()
        canvas.rotate(-2.5f, cx, cy)
        box(17f, 18f, w - 32, h - 32, 0x40000000, 4f)
        box(15f, 14f, w - 30, h - 30, paper, 3f)
        path(mix(paper, ink, 0.22f)) {
            moveTo(w - 15, h - 40)
            lineTo(w - 39, h - 16)
            lineTo(w - 36, h - 37)
            close()
        }
        val text = it.config.text
        wrap(text, 27f, 42f, w - 56, if (text.length > 60) 14f else 18f, if (text.length > 60) 6 else 5, ink, 600)
        canvas.restore()
        edit("Edit note")
    },
    "note-strip" to {
        box(0f, 0f, 9f, h, look.accent, 0f)
        val text = it.config.text
        val size = fit(text, w - 40, 23f, 600)
        if (size >= 17) middle(text, 25f, cy, size, look.text, 600, Align.LEFT) else wrap(text, 25f, cy - 5, w - 40, 16f, 2)
        edit("Edit note")
    },
    "habit-week" to { data ->
        val first = data.weekStart().toEpochDay()
        val days = data.config.days
        val done = data.day in days
        text(data.config.title.ifBlank { "Habit" }, M, 29f, 16f, weight = 700, max = 104f)
        text("${(first..first + 6).count { it in days }} of 7", M, 50f, 14f, look.muted, 500)
        val left = 126f
        val step = (w - left - 10) / 7
        for (i in 0..6) {
            val day = first + i
            val x = left + step * (i + 0.5f)
            text(LocalDate.ofEpochDay(day).atStartOfDay(data.now.zone).say("EEEEE"), x, 23f, 12f, if (day == data.day) look.text else look.muted, 600, Align.CENTER)
            if (day in days) {
                dot(x, 45f, 11f, look.accent)
                icon("check", x, 45f, 13f, look.onAccent, stroke = 3.4f)
            } else {
                circle(x, 45f, 10f, if (day == data.day) look.text else look.track, 2f)
            }
        }
        tapAll(Action(Kind.HABIT), if (done) "Unmark today" else "Mark today done")
    },
    "habit-month" to { data ->
        val month = YearMonth.from(data.now)
        val days = data.config.days
        text(data.config.title.ifBlank { "Habit" }, 14f, 29f, 15f, weight = 700, max = w - 62)
        text("${(1..month.lengthOfMonth()).count { month.atDay(it).toEpochDay() in days }}", w - 14, 29f, 16f, look.accent, 700, Align.RIGHT)
        // Days in a row join into one bar.
        val offset = month.offset()
        val step = (w - 20) / 7
        val row = (h - 48) / 6
        for (date in 1..month.lengthOfMonth()) {
            val at = offset + date - 1
            val day = month.atDay(date).toEpochDay()
            val x = 10 + step * (at % 7 + 0.5f)
            val y = 40 + row * (at / 7 + 0.5f)
            val on = day in days
            if (on && at % 7 < 6 && day + 1 in days && date < month.lengthOfMonth()) box(x, y - 6, step, 12f, look.accent, 0f)
            dot(x, y, if (on) 6f else 2.6f, if (on) look.accent else if (day > data.day) look.track else look.muted)
            if (day == data.day) circle(x, y, 8.2f, look.text, 1.8f)
        }
        tapAll(Action(Kind.HABIT), if (data.day in days) "Unmark today" else "Mark today done")
    },
    "tally" to { data ->
        val count = data.config.count.coerceAtLeast(0)
        text(data.config.title.ifBlank { "Tally" }, 14f, 28f, 14f, look.muted, max = w - 70)
        text("$count", w - 14, 29f, 18f, look.accent, 700, Align.RIGHT)
        // Bundles of five; only the latest fifteen bundles fit.
        val bundles = (count + 4) / 5
        val skipped = max(0, (bundles - 12 + 2) / 3) * 3
        for (bundle in skipped until bundles) {
            val x = 16 + (bundle - skipped) % 3 * (w - 28) / 3
            val y = 44f + (bundle - skipped) / 3 * 29
            val marks = min(5, count - bundle * 5)
            for (i in 0 until min(4, marks)) stroke(x + 4 + i * 7, y, x + 3 + i * 7, y + 19, look.text, 3f)
            if (marks == 5) stroke(x - 2, y + 15, x + 33, y + 3, look.accent, 3f)
        }
        tapAll(Action(Kind.COUNT, "1"), "Add one, $count now")
        tap(w / 2, 0f, w / 2, 38f, Action(Kind.COUNT, "-1"), "Take one away")
    },
    "counter-wide" to { data ->
        val value = number(data.config.count)
        button(38f, cy, 24f, "minus", Action(Kind.COUNT, "-1"), "Take one away")
        button(w - 38, cy, 24f, "plus", Action(Kind.COUNT, "1"), "Add one", look.accent, look.onAccent)
        middle(value, cx, cy - if (data.config.title.isBlank()) 0 else 8, fit(value, w - 160, 38f))
        if (data.config.title.isNotBlank()) text(data.config.title, cx, h - 12, 13f, look.muted, align = Align.CENTER, max = w - 150)
        tap(0f, 0f, 76f, h, Action(Kind.COUNT, "-1"), "Take one away")
        tap(w - 76, 0f, 76f, h, Action(Kind.COUNT, "1"), "Add one")
    },
    "goal-ring" to { data ->
        val done = data.counted
        val goal = data.config.goal
        val r = min(w, h) / 2 - 16
        if (goal <= 24) {
            // Small goals show each step as its own bead.
            for (i in 0 until goal) polar(cx, cy, r, i * 360f / goal).let { (x, y) -> dot(x, y, min(8f, r * 2.6f / goal), if (i < done) look.accent else look.track) }
        } else {
            ring(cx, cy, r, 11f, min(1f, done / goal.toFloat()))
        }
        middle("$done", cx, cy - 7, fit("$done", r * 1.25f, 44f))
        middle("of ${number(goal)}", cx, cy + 20, 14f, look.muted, 600)
        text(data.config.title, cx, cy + 41, 13f, look.muted, 500, Align.CENTER, r * 1.2f)
        tapAll(Action(Kind.COUNT, "1"), "Add one to ${data.config.title.ifBlank { "today" }}, $done of $goal")
        icon("undo-2", 18f, h - 18, 16f, look.muted, stroke = 2.4f)
        tap(0f, h - 40, 44f, 40f, Action(Kind.COUNT, "undo"), "Undo the last one")
    },
    "spend-month" to { data ->
        val spent = number(data.counted)
        text("Spent in ${data.now.say("LLLL")}", M, 32f, 16f, look.muted)
        text(spent, M - 2, 90f, fit(spent, w - 130, 58f, 800), weight = 800)
        val average = data.counted / data.now.dayOfMonth
        text(number(average), w - M, 70f, 24f, look.accent, 700, Align.RIGHT)
        text("a day", w - M, 89f, 14f, look.muted, 500, Align.RIGHT)
        amounts(listOf(1, 5, 10, 50), 12f, h - 46, w - 24, 34f)
    },
    "budget-bar" to { data ->
        val spent = data.counted
        val goal = data.config.goal
        val left = goal - spent
        val length = YearMonth.from(data.now).lengthOfMonth()
        text("${number(abs(left))} ${if (left >= 0) "left" else "over"}", M, 39f, 27f, if (left >= 0) look.text else look.accent, 700, max = w - 120)
        text("of ${number(goal)}", w - M, 37f, 15f, look.muted, align = Align.RIGHT)
        val x = M
        val width = w - M * 2
        box(x, 54f, width, 28f, look.track, 10f)
        box(x, 54f, max(10f, width * min(1f, spent / goal.toFloat())), 28f, look.accent, 10f)
        // Where spending would be if it were even through the month.
        val even = x + width * data.now.dayOfMonth / length
        stroke(even, 49f, even, 87f, look.text, 3f)
        text(if (left < 0) "Over for this month" else "${number(left / max(1, length - data.now.dayOfMonth + 1))} a day until the ${length}${if (length == 31) "st" else "th"}", M, 104f, 14f, look.muted, 500)
        amounts(listOf(1, 5, 10, 50), 12f, h - 42, w - 24, 32f)
    },
    "qr-small" to {
        code(it.config.text, cx - min(w, h) / 2 + 9, cy - min(w, h) / 2 + 9, min(w, h) - 18)
        edit("Change the code")
    },
    "qr-card" to {
        code(it.config.text, 10f, 10f, h - 20)
        val left = h + 8
        icon("scan-line", left + 12, 32f, 24f, look.accent)
        val used = wrap(it.config.title.ifBlank { "Scan me" }, left, 70f, w - left - 12, 21f, 2, weight = 700)
        wrap(it.config.text.removePrefix("https://"), left, max(100f, used + 20), w - left - 12, 13f, 3, look.muted, 500)
        edit("Change the code")
    },
    "countdown-ring" to { data ->
        val days = daysUntil(data.config.date!!, data.now.toLocalDate())
        val r = min(w, h) / 2 - 14
        // Each lap is thirty days; full laps ahead are the thin rings inside.
        val month = abs(days) % 30
        ticks(cx, cy, r - 10, r, 30, 4.4f) { i -> if (i < month || (abs(days) >= 30 && month == 0)) look.accent else look.track }
        for (i in 0 until min(4, abs(days) / 30)) circle(cx, cy, r - 17 - i * 5, look.accent(0.75f - i * 0.15f), 2.2f)
        middle("${abs(days)}", cx, cy - 5, fit("${abs(days)}", r * 0.95f, 40f))
        middle(if (days < 0) "days ago" else if (days == 1) "day" else "days", cx, cy + 20, 12f, look.muted, 600)
        edit("Change countdown")
    },
    "countdown-strip" to { data ->
        val (days, label) = data.countdown()
        val date = LocalDate.ofEpochDay(data.config.date!!).atStartOfDay(data.now.zone)
        box(8f, 8f, 84f, h - 16, look.accent, 22f)
        middle("$days", 50f, cy, fit("$days", 68f, 36f, 800), look.onAccent, 800)
        text(label.sentenceCase, 104f, cy - 2, 17f, max = w - 118)
        text(date.say("EEEE, d MMMM yyyy"), 104f, cy + 18, 13f, look.muted, 500, max = w - 118)
        edit("Change countdown")
    },
    "countdown-board" to { data ->
        // Weeks and days on flaps, for dates that are far away.
        val days = abs(daysUntil(data.config.date!!, data.now.toLocalDate()))
        val parts = listOf(days / 7 to "weeks", days % 7 to "days")
        text(data.countdown().second.substringAfter(' ').sentenceCase, cx, 32f, 17f, look.muted, align = Align.CENTER, max = w - 32)
        var x = cx - (4 * 52 + 20) / 2
        for ((value, name) in parts) {
            val digits = "%02d".format(value).takeLast(3)
            val width = 104f / digits.length
            digits.forEachIndexed { i, digit ->
                box(x + i * width + 2, 46f, width - 4, 72f, look.panel, 11f)
                middle("$digit", x + (i + 0.5f) * width, 82f, 50f, if (name == "days") look.accent else look.text, 800)
                stroke(x + i * width + 2, 82f, x + (i + 1) * width - 2, 82f, look.top, 2f, false)
            }
            text(name, x + 52, h - 17, 14f, look.muted, align = Align.CENTER)
            x += 124
        }
        edit("Change countdown")
    },
    "days-since" to { data ->
        val days = -daysUntil(data.config.date!!, data.now.toLocalDate())
        val label = "$days"
        val title = data.config.title
        // The sum of its parts: years, months and days under the total.
        text(if (days >= 0) "days since" else "days until", 14f, 30f, 14f, look.muted)
        text("${abs(days)}", 12f, 86f, fit(label, w - 26, 62f, 800), weight = 800)
        text(title.ifBlank { LocalDate.ofEpochDay(data.config.date!!).atStartOfDay(data.now.zone).say("d MMM yyyy") }, 14f, 110f, 16f, look.accent, max = w - 24)
        val from = LocalDate.ofEpochDay(data.config.date!!)
        val period = if (days >= 0) Period.between(from, data.now.toLocalDate()) else Period.between(data.now.toLocalDate(), from)
        val parts = listOf(period.years to "y", period.months to "m", period.days to "d")
        val step = (w - 24) / 3
        parts.forEachIndexed { i, (value, unit) ->
            box(12 + step * i + 1.5f, h - 38, step - 3, 26f, look.panel, 9f)
            middle("$value $unit", 12 + step * (i + 0.5f), h - 25, 13f, look.text, 600)
        }
        edit("Change the date")
    },
    "age" to { data ->
        val born = LocalDate.ofEpochDay(data.config.date!!)
        val today = data.now.toLocalDate()
        val period = Period.between(born, today)
        val next = born.plusYears(period.years + 1L)
        val last = born.plusYears(period.years.toLong())
        val year = (today.toEpochDay() - last.toEpochDay()) / (next.toEpochDay() - last.toEpochDay()).toFloat()
        // The next number fills up from below as the birthday comes closer.
        val label = "${max(0, period.years)}"
        val size = fit(label, w - 30, 104f, 800)
        val base = cy + size * 0.30f
        text(label, cx, base, size, look.track, 800, Align.CENTER)
        canvas.save()
        canvas.clipRect(0f, base - size * 0.73f * year, w, h)
        text(label, cx, base, size, look.accent, 800, Align.CENTER)
        canvas.restore()
        text("years old", cx, 26f, 14f, look.muted, align = Align.CENTER)
        val days = next.toEpochDay() - today.toEpochDay()
        text(if (last == today) "Happy birthday!" else "birthday in $days ${if (days == 1L) "day" else "days"}", cx, h - 15, 14f, align = Align.CENTER, max = w - 16)
        edit("Change the date")
    },
    "savings" to { data ->
        val saved = data.config.count
        val goal = data.config.goal
        val part = (saved / goal.toFloat()).coerceIn(0f, 1f)
        // A jar on the left, the numbers beside it.
        val left = 20f
        val width = 78f
        val jar = android.graphics.Path().apply { addRoundRect(left, 30f, left + width, h - 14, 18f, 18f, android.graphics.Path.Direction.CW) }
        canvas.save()
        canvas.clipPath(jar)
        box(left, 30f, width, h - 44, look.track, 0f)
        box(left, 30 + (h - 44) * (1 - part), width, (h - 44) * part, look.accent, 0f)
        canvas.restore()
        box(left + 8, 16f, width - 16, 11f, look.muted, 5f)
        middle("${(part * 100).roundToInt()}%", left + width / 2, (h + 16) / 2, 22f, if (part > 0.5f) look.onAccent else look.text)
        val x = left + width + 18
        text(data.config.title.ifBlank { "Savings" }, x, 34f, 17f, look.muted, max = w - x - 12)
        text(number(saved), x, 72f, fit(number(saved), w - x - 14, 38f, 800), weight = 800)
        text(if (saved >= goal) "goal reached" else "${number(goal - saved)} to go", x, 93f, 14f, look.muted, 500)
        amounts(listOf(10, 50, 100).map { it }, x - 4, h - 46, w - x - 6, 32f)
    },
    "reading" to { data ->
        val page = data.config.count.coerceAtLeast(0)
        val goal = data.config.goal
        val part = (page / goal.toFloat()).coerceIn(0f, 1f)
        text(data.config.title.ifBlank { "Reading" }, M, 33f, 19f, weight = 700, max = w - 120)
        text("page ${number(page)} of ${number(goal)}", w - M, 32f, 14f, look.muted, 500, Align.RIGHT, 160f)
        // Forty leaves seen from the edge, turning as they are read.
        val leaves = 40
        val read = part * leaves
        for (i in 0 until leaves) {
            val x = M + 6 + i * (w - M * 2 - 12) / (leaves - 1)
            val lean = if (i < read) -5f else 5f
            stroke(x + lean, 50f, x, 98f, if (i < read) look.accent else look.track, 3.2f)
        }
        amounts(listOf(1, 5, 10, 25), 12f, h - 46, w - 24, 34f)
    },
    "tip" to { data ->
        val numbers = data.config.numbers
        val bill = (numbers["bill"] ?: 0) / 100.0
        val tip = numbers["tip"] ?: 10
        val people = max(1, numbers["people"] ?: 1)
        val each = "%,.2f".format(bill * (100 + tip) / 100 / people)
        text(if (people == 1L) "Total" else "Each", 20f, 32f, 15f, look.muted)
        text(each, 18f, 76f, fit(each, w * 0.58f, 44f, 800), look.accent, 800)
        text("bill", w - 20, 32f, 15f, look.muted, align = Align.RIGHT)
        text("%,.2f".format(bill), w - 20, 58f, 21f, align = Align.RIGHT, max = w * 0.36f)
        text("tip %,.2f".format(bill * tip / 100), w - 20, 77f, 13f, look.muted, 500, Align.RIGHT)
        val top = 92f
        val left = w * 0.60f
        keypad("bill", 10f, top, left - 14, h - top - 10)
        val row = (h - top - 10) / 5
        listOf(0, 10, 15, 20).forEachIndexed { i, percent ->
            val x = left + i % 2 * (w - left - 8) / 2
            val y = top + i / 2 * row
            val on = tip == percent.toLong()
            box(x + 2, y + 2.5f, (w - left - 8) / 2 - 4, row - 5, if (on) look.accent else look.panel, 14f)
            middle("$percent%", x + (w - left - 8) / 4, y + row / 2, 16f, if (on) look.onAccent else look.text)
            tap(x, y, (w - left - 8) / 2, row, Action(Kind.ADJUST, "tip=$percent"), "Tip $percent percent")
        }
        val y = top + row * 2 + 4
        val x = left + (w - left - 8) / 2
        middle(if (people == 1L) "person" else "people", x, y + 16, 14f, look.muted, 600)
        middle("$people", x, y + row * 0.95f, 34f)
        button(x - 30, h - 38, 23f, "minus", Action(Kind.ADJUST, "people:-1:1:30"), "One person fewer")
        button(x + 30, h - 38, 23f, "plus", Action(Kind.ADJUST, "people:1:1:30"), "One person more")
    },
    "convert" to { data ->
        val numbers = data.config.numbers
        val index = (numbers["pair"] ?: 0).toInt().mod(UNITS.size)
        val unit = UNITS[index]
        val back = numbers["swap"] == 1L
        val value = numbers["value"] ?: 0
        val result = unit.convert(value.toDouble(), back)
        val shown = (if (abs(result) >= 1000) "%,.0f" else "%,.2f").format(result).let { if ('.' in it) it.trimEnd('0').trimEnd('.') else it }.replace('-', '−')
        val from = if (back) unit.to else unit.from
        val to = if (back) unit.from else unit.to
        text("%,d".format(value), 20f, 38f, 24f, look.muted, max = w * 0.5f)
        text(from, w - 76, 38f, 18f, look.muted, align = Align.RIGHT)
        text(shown, 18f, 82f, fit(shown, w - 170, 42f, 800), look.accent, 800)
        text(to, w - 76, 80f, 20f, align = Align.RIGHT)
        button(w - 38, 54f, 22f, "arrow-left-right", Action(Kind.ADJUST, "swap:1:0:1:loop"), "Swap $from and $to")
        val top = 98f
        val split = w * 0.68f
        keypad("value", 10f, top, split - 14, h - top - 10)
        val row = (h - top - 10) / UNITS.size
        UNITS.forEachIndexed { i, pair ->
            val y = top + row * i
            box(split, y + 1.5f, w - split - 10, row - 3, if (i == index) look.accent else look.panel, 11f)
            middle("${pair.from} · ${pair.to}", split + (w - split - 10) / 2, y + row / 2, 13f, if (i == index) look.onAccent else look.text, 600)
            tap(split - 2, y, w - split, row, Action(Kind.ADJUST, "pair=$i"), "${pair.from} and ${pair.to}")
        }
    },
    "scoreboard" to { data ->
        val numbers = data.config.numbers
        val names = data.config.title.split(" - ", " v ", " vs ", ",").map { it.trim() }.filter { it.isNotEmpty() }
        listOf("a", "b").forEachIndexed { i, key ->
            val x = if (i == 0) 0f else cx
            val score = numbers[key] ?: 0
            if (i == 0) box(0f, 0f, cx, h, look.accent, 0f)
            val color = if (i == 0) look.onAccent else look.text
            val name = names.getOrNull(i) ?: if (i == 0) "Home" else "Away"
            text(name, x + cx / 2, 30f, 16f, color, align = Align.CENTER, max = cx - 20)
            middle("$score", x + cx / 2, cy + 3, fit("$score", cx - 34, 78f, 800), color, 800)
            tap(x, 0f, cx, h - 44, Action(Kind.ADJUST, "$key:1:0:999"), "A point for $name, $score now")
            icon("minus", x + cx / 2, h - 22, 22f, color, stroke = 2.6f)
            tap(x, h - 44, cx, 44f, Action(Kind.ADJUST, "$key:-1:0:999"), "Take a point from $name")
        }
        if (numbers["a"] ?: 0 != 0L || numbers["b"] ?: 0 != 0L) {
            button(cx, h - 24, 17f, "rotate-ccw", Action(Kind.ADJUST, "clear"), "Start again", look.top)
        }
    },
)

/** Which one to show: a new one each day, and the next for each tap. */
private fun <T> WidgetData.pick(list: List<T>): T = Words.pick(list, day, config.count)

private fun Frame.another() = tapAll(Action(Kind.COUNT, "1"), "Show another")

internal val WORDS: Map<String, Layout> = mapOf(
    "quote-day" to { data ->
        val quote = data.pick(Words.QUOTES)
        path(look.accent) {
            for (x in listOf(16f, 41f)) {
                addCircle(x + 9, 33f, 9f, android.graphics.Path.Direction.CW)
                moveTo(x, 33f)
                quadTo(x, 16f, x + 15, 13f)
                quadTo(x + 7, 21f, x + 7, 26f)
                close()
            }
        }
        val size = if (quote.text.length > 65) 17f else 20f
        wrap(quote.text, M, 66f, w - 32, size, 3)
        text(quote.by, M, h - 15, 14f, look.accent)
        another()
    },
    "word-day" to { data ->
        val word = data.pick(Words.WORDS)
        text(word.word, M - 1, 54f, fit(word.word, w - 32, 38f, 800), look.accent, 800)
        text(word.kind, M, 77f, 15f, look.muted, 500)
        stroke(M, 90f, M + 36, 90f, look.accent, 3f)
        wrap(word.meaning.sentenceCase, M, 115f, w - 32, 17f, 2)
        another()
    },
    "fact-day" to { data ->
        icon("lightbulb", w - 34, 34f, 30f, look.accent)
        wrap(data.pick(Words.FACTS), M, 38f, w - 76, 21f, 5)
        another()
    },
    "kind-word" to { data ->
        val line = data.pick(Words.KIND)
        // A soft glow behind a few plain words.
        val glow = android.graphics.RadialGradient(cx, cy, w * 0.62f, look.accent(0.55f), look.accent(0f), android.graphics.Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, w, h, android.graphics.Paint().apply { shader = glow })
        val words = line.split(' ')
        val rows = mutableListOf("")
        for (word in words) if (width("${rows.last()} $word", 23f, 700) < w - 28) rows[rows.lastIndex] = "${rows.last()} $word".trim() else rows += word
        rows.forEachIndexed { i, row -> middle(row, cx, cy + (i - (rows.size - 1) / 2f) * 28, 23f) }
        another()
    },
    "hello" to { data ->
        val (hello, language) = data.pick(Words.HELLOS)
        // A speech bubble.
        box(12f, 14f, w - 24, h - 66, look.accent, 24f)
        path(look.accent) {
            moveTo(32f, h - 60)
            lineTo(34f, h - 34)
            lineTo(62f, h - 54)
            close()
        }
        middle(hello, cx, 14 + (h - 66) / 2, fit(hello, w - 48, 34f, 800), look.onAccent, 800)
        text(language, w - 16, h - 18, 15f, look.muted, align = Align.RIGHT)
        another()
    },
    "prompt-strip" to { data ->
        val line = data.pick(Words.PROMPTS)
        dot(34f, cy, 18f, look.accent)
        middle("?", 34f, cy, 24f, look.onAccent, 800)
        val size = fit(line, w - 80, 19f, 600)
        if (size >= 16) middle(line, 64f, cy, size, look.text, 600, Align.LEFT) else wrap(line, 64f, cy - 4, w - 80, 16f, 2)
        another()
    },
)

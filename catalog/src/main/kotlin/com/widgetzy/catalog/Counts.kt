package com.widgetzy.catalog

import java.time.LocalDate

/** Counters, some of which start again each day or month. */
object Counts {
    private val DAILY = setOf("goal-ring")
    private val MONTHLY = setOf("spend-month", "budget-bar")

    private fun same(widget: String, day: Long, today: LocalDate): Boolean {
        val then = LocalDate.ofEpochDay(day)
        return when (widget) {
            in DAILY -> then == today
            in MONTHLY -> then.year == today.year && then.month == today.month
            else -> true
        }
    }

    fun now(config: WidgetConfig, today: LocalDate): Int = if (same(config.widget, config.counted, today)) config.count else 0

    /** [amount] is a number to add, or "undo" for taking back the last one. */
    fun add(config: WidgetConfig, amount: String, today: LocalDate): WidgetConfig {
        val now = now(config, today)
        val last = if (now == config.count) config.numbers["last"] ?: 0 else 0
        val step = if (amount == "undo") -last else amount.toLongOrNull() ?: 0
        val next = (now + step).coerceIn(-999_999, 9_999_999).toInt()
        return config.copy(count = next, counted = today.toEpochDay(), numbers = config.numbers + ("last" to if (amount == "undo") 0 else step))
    }

    /** "people:1:1:20" adds one to people, keeping it between 1 and 20. "unit:1:0:5:loop" goes round instead, "tip=15" sets it, and "clear" forgets them all. */
    fun adjust(numbers: Map<String, Long>, arg: String, start: Long = 0): Map<String, Long> {
        if (arg == "clear") return emptyMap()
        if ('=' in arg) return numbers + (arg.substringBefore('=') to arg.substringAfter('=').toLong())
        val parts = arg.split(':')
        val (step, least, most) = parts.drop(1).take(3).map { it.toLong() }
        val value = (numbers[parts[0]] ?: start.coerceIn(least, most)) + step
        return numbers + (parts[0] to if (parts.size > 4) (value - least).mod(most - least + 1) + least else value.coerceIn(least, most))
    }

    /** "bill:7" types a 7 at the end of bill, "bill:del" takes the last digit away. */
    fun type(numbers: Map<String, Long>, arg: String): Map<String, Long> {
        val (key, digit) = arg.split(':')
        val value = numbers[key] ?: 0
        val next = when (digit) {
            "del" -> value / 10
            "clear" -> 0
            else -> digit.fold(value) { sum, char -> if (sum >= 1_000_000) sum else sum * 10 + char.digitToInt() }
        }
        return numbers + (key to next)
    }
}

/** A focus timer: 25 minutes of work, then 5 of rest, and 15 after every fourth. */
object Focus {
    enum class Phase(val label: String) { READY("Ready"), WORK("Focus"), REST_READY("Take a break"), REST("Break") }

    fun phase(numbers: Map<String, Long>, now: Long): Phase {
        val until = numbers["until"] ?: 0
        val rest = numbers["rest"] == 1L
        return when {
            until == 0L -> Phase.READY
            now < until -> if (rest) Phase.REST else Phase.WORK
            rest -> Phase.READY
            else -> Phase.REST_READY
        }
    }

    /** Work sessions finished today. */
    fun done(numbers: Map<String, Long>, now: Long, today: Long): Int {
        val saved = if (numbers["day"] == today) numbers["done"] ?: 0 else 0
        return (saved + if (phase(numbers, now) == Phase.REST_READY && numbers["day"] == today) 1 else 0).toInt()
    }

    fun minutes(numbers: Map<String, Long>, now: Long, today: Long): Int = when (phase(numbers, now)) {
        Phase.REST_READY -> if (done(numbers, now, today) % 4 == 0) 15 else 5
        else -> 25
    }

    fun start(numbers: Map<String, Long>, now: Long, today: Long): Map<String, Long> {
        val rest = phase(numbers, now) == Phase.REST_READY
        val length = minutes(numbers, now, today) * 60_000L
        return numbers + mapOf(
            "done" to done(numbers, now, today).toLong(), "day" to today, "rest" to if (rest) 1L else 0L, "until" to now + length, "length" to length,
        )
    }

    fun stop(numbers: Map<String, Long>, now: Long, today: Long): Map<String, Long> =
        numbers + mapOf("done" to done(numbers, now, today).toLong(), "day" to today, "until" to 0L, "rest" to 0L)
}

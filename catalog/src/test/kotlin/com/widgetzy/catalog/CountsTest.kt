package com.widgetzy.catalog

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CountsTest {
    private val today = LocalDate.of(2026, 10, 31)

    @Test
    fun `daily and monthly counts start again`() {
        val goal = Counts.add(Counts.add(WidgetConfig("goal-ring"), "1", today), "1", today)
        assertEquals(2, Counts.now(goal, today))
        assertEquals(0, Counts.now(goal, today.plusDays(1)))
        val spent = Counts.add(WidgetConfig("spend-month"), "50", today.minusDays(3))
        assertEquals(50, Counts.now(spent, today))
        assertEquals(10, Counts.add(spent, "10", today.plusDays(1)).count)
        assertEquals(50, Counts.now(spent.copy(widget = "counter"), today.plusYears(1)))
    }

    @Test
    fun `undo takes back only the last one`() {
        val spent = Counts.add(Counts.add(WidgetConfig("spend-month"), "50", today), "5", today)
        val undone = Counts.add(spent, "undo", today)
        assertEquals(50, undone.count)
        assertEquals(50, Counts.add(undone, "undo", today).count)
        // Nothing to take back in a new month.
        assertEquals(0, Counts.add(spent, "undo", today.plusDays(1)).count)
    }

    @Test
    fun `numbers step, stay in range, go round and are set`() {
        assertEquals(2L, Counts.adjust(emptyMap(), "people:1:1:3")["people"])
        assertEquals(3L, Counts.adjust(mapOf("people" to 3L), "people:1:1:3")["people"])
        assertEquals(0L, Counts.adjust(mapOf("swap" to 1L), "swap:1:0:1:loop")["swap"])
        assertEquals(15L, Counts.adjust(emptyMap(), "tip=15")["tip"])
        assertTrue(Counts.adjust(mapOf("a" to 4L), "clear").isEmpty())
    }

    @Test
    fun `typing builds a number and stops before it overflows`() {
        var numbers = emptyMap<String, Long>()
        for (key in "4207") numbers = Counts.type(numbers, "bill:$key")
        assertEquals(4207L, numbers["bill"])
        assertEquals(420L, Counts.type(numbers, "bill:del")["bill"])
        assertEquals(0L, Counts.type(numbers, "bill:clear")["bill"])
        repeat(30) { numbers = Counts.type(numbers, "bill:9") }
        assertTrue(numbers["bill"]!! < 100_000_000)
    }

    @Test
    fun `focus sessions count and every fourth earns a long break`() {
        var numbers = emptyMap<String, Long>()
        var now = 1_000L
        val lengths = mutableListOf<Int>()
        repeat(4) { round ->
            assertEquals(Focus.Phase.READY, Focus.phase(numbers, now))
            numbers = Focus.start(numbers, now, 5)
            assertEquals(Focus.Phase.WORK, Focus.phase(numbers, now + 1))
            assertEquals(round, Focus.done(numbers, now + 1, 5))
            now += 25 * 60_000 + 1
            assertEquals(Focus.Phase.REST_READY, Focus.phase(numbers, now))
            assertEquals(round + 1, Focus.done(numbers, now, 5))
            lengths += Focus.minutes(numbers, now, 5)
            numbers = Focus.start(numbers, now, 5)
            assertEquals(Focus.Phase.REST, Focus.phase(numbers, now + 1))
            now += lengths.last() * 60_000 + 1
        }
        assertEquals(listOf(5, 5, 5, 15), lengths)
        assertEquals(4, Focus.done(numbers, now, 5))
        assertEquals("a new day starts from nothing", 0, Focus.done(numbers, now, 6))
        val stopped = Focus.stop(Focus.start(numbers, now, 5), now + 1, 5)
        assertEquals("a stopped session doesn't count", 4, Focus.done(stopped, now + 2, 5))
        assertEquals(Focus.Phase.READY, Focus.phase(stopped, now + 2))
    }

    @Test
    fun `daily words change each day and with each tap`() {
        for (list in listOf(Words.QUOTES, Words.WORDS, Words.FACTS, Words.KIND, Words.HELLOS, Words.PROMPTS)) {
            assertEquals(list.toSet(), list.indices.map { Words.pick(list, 20_000, it) }.toSet())
            assertTrue(Words.pick(list, 20_000, 0) != Words.pick(list, 20_001, 0))
            assertEquals(list.size, list.toSet().size)
        }
    }
}

package com.widgetzy.catalog

import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GamesTest {
    private val random = Random(7)

    private fun Game.press(id: String, arg: String = "", names: Int = 0) = Games.press(id, this, arg, names, random)

    /** Whether [range] is covered exactly by many plays, so that no value is missing or impossible. */
    private fun reaches(id: String, range: Iterable<Int>, names: Int = 0) =
        assertEquals(id, range.toSet(), (1..4_000).flatMap { Game().press(id, names = names).values }.toSet())

    @Test
    fun `every outcome can happen`() {
        reaches("coin-toss", 0..1)
        reaches("yes-no", 0..1)
        reaches("die-one", 1..6)
        reaches("dice-two", 1..6)
        reaches("dice-five", 1..6)
        reaches("dice-twenty", 1..20)
        reaches("random-number", 1..100)
        reaches("pick-wheel", 0..4, names = 5)
        reaches("slot-machine", 0..5)
        reaches("card-draw", 0..51)
    }

    @Test
    fun `a coin is fair`() = assertEquals(5_000.0, (1..10_000).sumOf { Game().press("coin-toss").values.single() }.toDouble(), 250.0)

    @Test
    fun `held dice stay`() {
        val game = Game().press("dice-five", "roll").press("dice-five", "hold1").press("dice-five", "hold3")
        repeat(50) {
            val next = game.press("dice-five", "roll")
            assertEquals(game.values[1], next.values[1])
            assertEquals(game.values[3], next.values[3])
        }
        assertEquals(listOf(3), game.press("dice-five", "hold1").marks)
    }

    @Test
    fun `a pack gives each card once`() {
        val drawn = generateSequence(Game().press("card-draw")) { it.press("card-draw") }.take(52).map { it.values.single() }.toSet()
        assertEquals(52, drawn.size)
    }

    @Test
    fun `everyone gets a team`() = assertEquals((0..6).toList(), Game().press("team-split", names = 7).values.sorted())

    @Test
    fun `answers don't repeat`() {
        var game = Game()
        repeat(200) {
            val next = game.press("eight-ball", names = 16)
            assertTrue(next.values != game.values)
            game = next
        }
    }

    @Test
    fun `rock beats scissors`() {
        repeat(60) {
            val game = Game().press("rock-paper", "0")
            assertEquals(if (game.values[1] == 2) 1 else 0, game.score)
            assertEquals(if (game.values[1] == 1) 1 else 0, game.best)
        }
    }

    @Test
    fun `halving always finds the number within seven tries`() {
        repeat(50) {
            var game = Game().press("guess-number")
            var low = 1
            var high = 100
            while (!game.over) {
                val aim = (low + high) / 2
                game = game.press("guess-number", "${aim - game.values.first()}").press("guess-number", "guess")
                if (aim < game.hidden.first()) low = aim + 1 else high = aim - 1
            }
            assertTrue(game.marks.size <= 7)
            assertEquals(game.marks.size, game.best)
        }
    }

    @Test
    fun `the streak ends on a wrong call and starts again`() {
        var game = Game().press("higher-lower", "start")
        while (!game.over) game = game.press("higher-lower", "higher")
        assertEquals(game.score, game.best)
        assertTrue(game.values[1] < game.values[0])
        val next = game.press("higher-lower", "start")
        assertFalse(next.over)
        assertEquals(0, next.score)
    }

    @Test
    fun `tic-tac-toe always ends with a fair result`() {
        var game = Game()
        repeat(500) {
            game = game.press("tic-tac-toe", "new")
            while (!game.over) {
                game = game.press("tic-tac-toe", "${game.values.ifEmpty { List(9) { 0 } }.withIndex().filter { it.value == 0 }.random(random).index}")
                assertTrue(game.values.count { it == 1 } - game.values.count { it == 2 } in -1..1)
            }
        }
        assertTrue(game.best > game.score)
    }

    @Test
    fun `sliding joins each pair once`() {
        fun row(a: Int, b: Int, c: Int, d: Int) = Game(listOf(a, b, c, d) + List(12) { 0 })
        assertEquals(listOf(4, 4), row(2, 2, 2, 2).press("game-2048", "left").values.take(2))
        val right = row(2, 2, 4, 0).press("game-2048", "right")
        assertEquals(listOf(4, 4), right.values.slice(2..3))
        assertEquals(4, right.score)
        val still = row(2, 0, 0, 0)
        assertEquals(still, still.press("game-2048", "left"))
    }

    @Test
    fun `2048 ends when nothing can move`() {
        var game = Game().press("game-2048", "new")
        var presses = 0
        while (!game.over && presses++ < 20_000) game = game.press("game-2048", listOf("left", "down", "right", "up").random(random))
        assertTrue(game.over)
        for (way in listOf("left", "down", "right", "up")) assertEquals(game, game.press("game-2048", way))
    }

    @Test
    fun `pressing a lamp twice undoes it`() {
        val game = Game().press("lights-out", "new")
        assertTrue(1 in game.values)
        assertEquals(game.values, game.press("lights-out", "7").press("lights-out", "7").values)
        val nearly = Game(List(25) { if (it in setOf(12, 7, 17, 11, 13)) 1 else 0 }).press("lights-out", "12")
        assertTrue(nearly.over)
        assertEquals(1, nearly.best)
    }

    @Test
    fun `memory is won by finding all pairs`() {
        var game = Game().press("memory-match", "new")
        val cards = game.hidden
        val wrong = cards.indexOfFirst { it != cards[0] }
        game = game.press("memory-match", "0").press("memory-match", "$wrong")
        assertEquals(2, game.values.size)
        for (pair in cards.indices.groupBy { cards[it] }.values) for (card in pair) game = game.press("memory-match", "$card")
        assertTrue(game.over)
        assertEquals(9, game.best)
    }

    @Test
    fun `the first tap in mines is safe and clearing the rest wins`() {
        repeat(300) {
            var game = Game().press("minesweeper", "new").press("minesweeper", "${random.nextInt(49)}")
            assertEquals(Games.MINES, game.hidden.size)
            assertTrue(game.hidden.none { game.values[it] == 1 })
            for (cell in game.values.indices) if (cell !in game.hidden && !game.over) game = game.press("minesweeper", "$cell")
            assertTrue(game.over)
            assertEquals(1, game.score)
        }
    }

    @Test
    fun `a flag protects its cell`() {
        val game = Game().press("minesweeper", "new").press("minesweeper", "flag").press("minesweeper", "3").press("minesweeper", "flag")
        assertEquals(2, game.values[3])
        assertEquals(game, game.press("minesweeper", "3"))
        val lost = game.press("minesweeper", "24").let { it.press("minesweeper", "${it.hidden.first { mine -> it.values[mine] == 0 }}") }
        assertTrue(lost.over)
    }

    @Test
    fun `four in a row always ends and the phone blocks`() {
        repeat(200) {
            var game = Game().press("connect-four", "new")
            while (!game.over) {
                game = game.press("connect-four", "${(0..6).filter { game.values[it] == 0 }.random(random)}")
                for (cell in 0..34) assertTrue("a disc floats", game.values[cell] == 0 || game.values[cell + 7] != 0)
            }
            assertEquals(1, game.score + game.best + if (game.marks.isEmpty()) 1 else 0)
        }
        val threat = Game(List(42) { if (it in 35..37) 1 else 0 }).press("connect-four", "6")
        assertEquals(2, threat.values[38])
    }

    @Test
    fun `fifteen can be solved and whole rows slide`() {
        val solved = List(15) { it + 1 } + 0
        val moved = Game(solved).copy(turn = 1).press("fifteen", "12")
        assertEquals(listOf(0, 13, 14, 15), moved.values.takeLast(4))
        val back = moved.press("fifteen", "15")
        assertEquals(solved, back.values)
        assertTrue(back.over)
        assertEquals(3, back.best)
        assertEquals((0..15).toList(), Game().press("fifteen", "new").values.sorted())
    }
}

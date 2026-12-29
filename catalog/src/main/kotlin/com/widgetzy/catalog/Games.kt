package com.widgetzy.catalog

import kotlin.math.abs
import kotlin.random.Random
import kotlinx.serialization.Serializable

/** The state of any game. What the lists hold depends on the game; see [Games.press]. */
@Serializable
data class Game(
    val values: List<Int> = emptyList(),
    /** What the player shouldn't be shown yet. */
    val hidden: List<Int> = emptyList(),
    val marks: List<Int> = emptyList(),
    val score: Int = 0,
    val best: Int = 0,
    val turn: Int = 0,
    val over: Boolean = false,
)

/** The rules. Each press takes the state of play and returns the next one. */
object Games {
    /** Games whose result is revealed by a short animation. */
    val ANIMATED = setOf(
        "coin-toss", "die-one", "dice-two", "dice-five", "dice-twenty", "pick-wheel", "pick-reel", "team-split", "eight-ball", "yes-no",
        "random-number", "bottle-spin", "slot-machine", "rock-paper", "card-draw", "higher-lower", "truth-dare", "fortune-cookie",
    )

    const val MINES = 7
    const val FIELD = 7
    val LINES = listOf(
        listOf(0, 1, 2), listOf(3, 4, 5), listOf(6, 7, 8), listOf(0, 3, 6), listOf(1, 4, 7), listOf(2, 5, 8), listOf(0, 4, 8), listOf(2, 4, 6),
    )

    fun animates(id: String, arg: String) = id in ANIMATED && !(id == "dice-five" && arg.startsWith("hold"))

    fun press(id: String, game: Game, arg: String, names: Int = 0, random: Random = Random.Default): Game = when (id) {
        "coin-toss" -> random.nextInt(2).let { game.copy(values = listOf(it), marks = (game.marks + it).takeLast(10)) }

        "die-one" -> game.copy(values = listOf(random.nextInt(1, 7)), turn = random.nextInt(4))

        "dice-two" -> game.copy(values = List(2) { random.nextInt(1, 7) })

        // marks: which dice are held for the next roll.
        "dice-five" -> if (arg.startsWith("hold")) {
            val die = arg.removePrefix("hold").toInt()
            if (game.values.size != 5) game else game.copy(marks = if (die in game.marks) game.marks - die else game.marks + die)
        } else {
            game.copy(values = List(5) { if (it in game.marks && game.values.size == 5) game.values[it] else random.nextInt(1, 7) })
        }

        "dice-twenty" -> game.copy(values = listOf(random.nextInt(1, 21)))

        "random-number" -> game.copy(values = listOf(random.nextInt(1, 101)), marks = (game.marks + game.values).takeLast(5))

        "pick-wheel", "pick-reel" -> if (names < 2) game else game.copy(values = listOf(random.nextInt(names)), turn = game.turn + 1)

        "team-split" -> if (names < 2) game else game.copy(values = (0 until names).shuffled(random))

        "eight-ball", "fortune-cookie" -> game.copy(values = listOf(other(game.values.firstOrNull(), names, random)))

        // arg: 0 for a truth, 1 for a dare. names: how many there are of each.
        "truth-dare" -> game.copy(values = listOf(arg.toInt(), other(game.values.getOrNull(1), names, random)))

        "yes-no" -> game.copy(values = listOf(random.nextInt(2)))

        "bottle-spin" -> game.copy(values = listOf(random.nextInt(360)))

        "slot-machine" -> {
            val reels = List(3) { random.nextInt(6) }
            val win = if (reels.distinct().size == 1) 10 else if (reels.distinct().size == 2) 1 else 0
            game.copy(values = reels, turn = game.turn + 1, score = game.score + win, over = win > 0)
        }

        "rock-paper" -> {
            val mine = arg.toInt()
            val theirs = random.nextInt(3)
            val result = (mine - theirs + 3) % 3
            game.copy(values = listOf(mine, theirs), score = game.score + if (result == 1) 1 else 0, best = game.best + if (result == 2) 1 else 0)
        }

        // hidden: the rest of the pack, so no card comes twice before it runs out.
        "card-draw" -> {
            val pack = game.hidden.ifEmpty { (0 until 52).shuffled(random) }
            game.copy(values = listOf(pack.first()), hidden = pack.drop(1), marks = if (game.hidden.isEmpty()) emptyList() else (game.values + game.marks).take(4))
        }

        "higher-lower" -> higherLower(game, arg, random)
        "guess-number" -> guess(game, arg, random)
        "tic-tac-toe" -> ticTacToe(game, arg, random)
        "game-2048" -> slide(game, arg, random)
        "lights-out" -> lightsOut(game, arg, random)
        "memory-match" -> memory(game, arg, random)
        "minesweeper" -> mines(game, arg, random)
        "connect-four" -> connectFour(game, arg, random)
        "fifteen" -> fifteen(game, arg, random)
        else -> game
    }

    private fun other(last: Int?, count: Int, random: Random): Int = generateSequence { random.nextInt(count) }.first { it != last || count == 1 }

    /** values: the card before and the card now, 1 to 13. An equal card counts either way. */
    private fun higherLower(game: Game, arg: String, random: Random): Game {
        val now = game.values.lastOrNull() ?: return game.copy(values = listOf(0, random.nextInt(1, 14)))
        if (game.over) return game.copy(values = listOf(0, now), score = 0, over = false)
        val next = random.nextInt(1, 14)
        val right = if (arg == "higher") next >= now else next <= now
        val score = if (right) game.score + 1 else game.score
        return game.copy(values = listOf(now, next), score = score, best = maxOf(game.best, score), over = !right)
    }

    /** values: the number being dialled. hidden: the answer. marks: guesses so far. */
    private fun guess(game: Game, arg: String, random: Random): Game {
        if (game.hidden.isEmpty() || (game.over && arg == "guess")) return Game(listOf(50), listOf(random.nextInt(1, 101)), best = game.best)
        if (game.over) return game
        val number = game.values.first()
        if (arg != "guess") return game.copy(values = listOf((number + arg.toInt()).coerceIn(1, 100)))
        val won = number == game.hidden.first()
        val tries = game.marks.size + 1
        return game.copy(marks = game.marks + number, over = won, best = if (won && (game.best == 0 || tries < game.best)) tries else game.best)
    }

    /** values: nine cells, 1 for you, 2 for the phone. score and best: wins for each. */
    private fun ticTacToe(game: Game, arg: String, random: Random): Game {
        val board = if (game.values.size == 9) game.values.toMutableList() else MutableList(9) { 0 }
        if (game.over) {
            // The phone opens every other round.
            val fresh = MutableList(9) { 0 }
            if (game.turn % 2 == 0) fresh[random.nextInt(9)] = 2
            return game.copy(values = fresh, over = false, turn = game.turn + 1)
        }
        val cell = arg.toIntOrNull() ?: return game.copy(values = board)
        if (board[cell] != 0) return game
        board[cell] = 1
        if (winner(board) == 0 && 0 in board) board[reply(board, random)] = 2
        val won = winner(board)
        return game.copy(values = board, over = won != 0 || 0 !in board, score = game.score + if (won == 1) 1 else 0, best = game.best + if (won == 2) 1 else 0)
    }

    fun winner(board: List<Int>): Int = LINES.firstOrNull { (a, b, c) -> board[a] != 0 && board[a] == board[b] && board[b] == board[c] }?.let { board[it[0]] } ?: 0

    private fun reply(board: List<Int>, random: Random): Int {
        for (player in listOf(2, 1)) {
            LINES.firstOrNull { line -> line.count { board[it] == player } == 2 && line.any { board[it] == 0 } }?.let { line -> return line.first { board[it] == 0 } }
        }
        if (board[4] == 0) return 4
        val free = board.indices.filter { board[it] == 0 }
        return free.filter { it % 2 == 0 }.ifEmpty { free }.random(random)
    }

    /** values: sixteen cells holding powers of two. */
    private fun slide(game: Game, arg: String, random: Random): Game {
        fun spawn(board: MutableList<Int>) {
            board[board.indices.filter { board[it] == 0 }.random(random)] = if (random.nextInt(10) == 0) 4 else 2
        }
        if (arg == "new" || game.values.size != 16) {
            return Game(MutableList(16) { 0 }.also { repeat(2) { _ -> spawn(it) } }, best = game.best)
        }
        var gained = 0
        val board = MutableList(16) { 0 }
        for (line in lines(arg)) {
            val tiles = line.map { game.values[it] }.filter { it != 0 }
            var from = 0
            var to = 0
            while (from < tiles.size) {
                if (from + 1 < tiles.size && tiles[from] == tiles[from + 1]) {
                    board[line[to]] = tiles[from] * 2
                    gained += tiles[from] * 2
                    from++
                } else {
                    board[line[to]] = tiles[from]
                }
                from++
                to++
            }
        }
        if (board == game.values) return game
        spawn(board)
        val stuck = 0 !in board && board.indices.none { (it % 4 < 3 && board[it] == board[it + 1]) || (it < 12 && board[it] == board[it + 4]) }
        val score = game.score + gained
        return game.copy(values = board, score = score, best = maxOf(game.best, score), over = stuck)
    }

    /** The four lines of a 4×4 board, each starting at the side the tiles slide to. */
    private fun lines(direction: String) = List(4) { i ->
        when (direction) {
            "left" -> List(4) { i * 4 + it }
            "right" -> List(4) { i * 4 + 3 - it }
            "up" -> List(4) { it * 4 + i }
            else -> List(4) { (3 - it) * 4 + i }
        }
    }

    private fun cross(cell: Int, side: Int) = listOfNotNull(
        cell, (cell - side).takeIf { it >= 0 }, (cell + side).takeIf { it < side * side },
        (cell - 1).takeIf { cell % side > 0 }, (cell + 1).takeIf { cell % side < side - 1 },
    )

    /** values: 25 lamps. Boards are made by pressing lamps, so each has a solution. */
    private fun lightsOut(game: Game, arg: String, random: Random): Game {
        val cell = arg.toIntOrNull()
        if (cell == null || game.values.size != 25 || game.over) {
            val board = MutableList(25) { 0 }
            while (1 !in board) (0 until 25).shuffled(random).take(7).forEach { press -> cross(press, 5).forEach { board[it] = 1 - board[it] } }
            return Game(board, best = game.best)
        }
        val board = game.values.toMutableList()
        cross(cell, 5).forEach { board[it] = 1 - board[it] }
        val moves = game.turn + 1
        val done = 1 !in board
        return game.copy(values = board, turn = moves, over = done, best = if (done && (game.best == 0 || moves < game.best)) moves else game.best)
    }

    /** hidden: sixteen pictures. values: cards face up now. marks: cards already matched. */
    private fun memory(game: Game, arg: String, random: Random): Game {
        val cell = arg.toIntOrNull()
        if (cell == null || game.hidden.size != 16 || game.over) return Game(hidden = (List(16) { it / 2 }).shuffled(random), best = game.best)
        val open = if (game.values.size >= 2) emptyList() else game.values
        if (cell in game.marks || cell in open) return game
        val now = open + cell
        if (now.size < 2) return game.copy(values = now)
        val turns = game.turn + 1
        if (game.hidden[now[0]] != game.hidden[now[1]]) return game.copy(values = now, turn = turns)
        val matched = game.marks + now
        val done = matched.size == 16
        return game.copy(values = emptyList(), marks = matched, turn = turns, over = done, best = if (done && (game.best == 0 || turns < game.best)) turns else game.best)
    }

    /** values: 0 covered, 1 open, 2 flagged. hidden: mined cells. turn: 1 while taps place flags. */
    private fun mines(game: Game, arg: String, random: Random): Game {
        val size = FIELD * FIELD
        if (arg == "new" || game.values.size != size || (game.over && arg != "flag")) return Game(List(size) { 0 }, turn = 0, score = game.score)
        if (arg == "flag") return game.copy(turn = 1 - game.turn)
        val cell = arg.toInt()
        val board = game.values.toMutableList()
        if (board[cell] == 1) return game
        if (game.turn == 1) {
            board[cell] = 2 - board[cell]
            return game.copy(values = board)
        }
        if (board[cell] == 2) return game
        // Mines are laid after the first tap, so it is always safe.
        val mined = game.hidden.ifEmpty { ((0 until size) - cell - around(cell).toSet()).shuffled(random).take(MINES) }
        if (cell in mined) return game.copy(values = board.also { it[cell] = 1 }, hidden = mined, over = true)
        val queue = ArrayDeque(listOf(cell))
        while (queue.isNotEmpty()) {
            val next = queue.removeFirst()
            if (board[next] == 1) continue
            board[next] = 1
            if (around(next).none { it in mined }) queue += around(next).filter { board[it] == 0 }
        }
        val won = (0 until size).all { board[it] == 1 || it in mined }
        return game.copy(values = board, hidden = mined, over = won, score = game.score + if (won) 1 else 0)
    }

    fun around(cell: Int): List<Int> = (0 until FIELD * FIELD).filter { it != cell && abs(it % FIELD - cell % FIELD) <= 1 && abs(it / FIELD - cell / FIELD) <= 1 }

    /** values: 42 cells from the top left, 1 for you, 2 for the phone. */
    private fun connectFour(game: Game, arg: String, random: Random): Game {
        if (game.values.size != 42 || game.over) return game.copy(values = List(42) { 0 }, over = false, marks = emptyList())
        val board = game.values.toMutableList()
        fun drop(column: Int, player: Int): Boolean {
            val cell = (5 downTo 0).map { it * 7 + column }.firstOrNull { board[it] == 0 } ?: return false
            board[cell] = player
            return true
        }
        if (!drop(arg.toInt(), 1)) return game
        if (four(board).isEmpty() && 0 in board) {
            val open = (0..6).filter { board[it] == 0 }
            fun wins(column: Int, player: Int): Boolean {
                val cell = (5 downTo 0).map { it * 7 + column }.first { board[it] == 0 }
                board[cell] = player
                return four(board).isNotEmpty().also { board[cell] = 0 }
            }
            fun gives(column: Int): Boolean {
                val cell = (5 downTo 0).map { it * 7 + column }.first { board[it] == 0 }
                if (cell < 7) return false
                board[cell] = 2
                return wins(column, 1).also { board[cell] = 0 }
            }
            val move = open.firstOrNull { wins(it, 2) } ?: open.firstOrNull { wins(it, 1) }
                ?: open.filterNot(::gives).ifEmpty { open }.shuffled(random).minBy { abs(it - 3) + random.nextInt(2) }
            drop(move, 2)
        }
        val line = four(board)
        val won = line.firstOrNull()?.let { board[it] } ?: 0
        return game.copy(
            values = board, marks = line, over = won != 0 || 0 !in board,
            score = game.score + if (won == 1) 1 else 0, best = game.best + if (won == 2) 1 else 0,
        )
    }

    private fun four(board: List<Int>): List<Int> {
        for (cell in board.indices) {
            if (board[cell] == 0) continue
            for ((dx, dy) in listOf(1 to 0, 0 to 1, 1 to 1, -1 to 1)) {
                val x = cell % 7 + dx * 3
                val y = cell / 7 + dy * 3
                if (x !in 0..6 || y !in 0..5) continue
                val line = List(4) { cell + it * (dx + dy * 7) }
                if (line.all { board[it] == board[cell] }) return line
            }
        }
        return emptyList()
    }

    /** values: tiles 1 to 15 and 0 for the gap. Shuffled by moving tiles, so it can be solved. */
    private fun fifteen(game: Game, arg: String, random: Random): Game {
        val cell = arg.toIntOrNull()
        if (cell == null || game.values.size != 16 || game.over) {
            val board = (List(15) { it + 1 } + 0).toMutableList()
            var gap = 15
            repeat(160) {
                val next = (cross(gap, 4) - gap).random(random)
                board[gap] = board[next]
                board[next] = 0
                gap = next
            }
            return Game(board, best = game.best)
        }
        val gap = game.values.indexOf(0)
        val step = when {
            cell == gap -> return game
            cell / 4 == gap / 4 -> if (cell > gap) 1 else -1
            cell % 4 == gap % 4 -> if (cell > gap) 4 else -4
            else -> return game
        }
        // Tapping further along a row or column moves every tile in between.
        val board = game.values.toMutableList()
        var at = gap
        while (at != cell) {
            board[at] = board[at + step]
            at += step
        }
        board[cell] = 0
        val moves = game.turn + 1
        val done = board.dropLast(1) == List(15) { it + 1 }
        return game.copy(values = board, turn = moves, over = done, best = if (done && (game.best == 0 || moves < game.best)) moves else game.best)
    }
}

/** Words for the games that need them. All written for this app. */
object GameWords {
    val ANSWERS = listOf(
        "Yes, clearly", "Looks good", "Go for it", "Count on it", "All signs agree", "More yes than no", "Sleep on it", "Too soon to say",
        "Ask a friend", "Try once more", "Hazy right now", "Not this time", "I doubt it", "Better not", "No way", "Only if it rains",
    )
    val TRUTHS = listOf(
        "What did you last laugh at until it hurt?", "Which song do you skip in public?", "What is your oddest snack?", "What were you scared of at eight?",
        "Which chore do you always dodge?", "What is the last lie you told?", "Who here would you call at 3 am?", "What do you google too often?",
        "What is your worst haircut story?", "Which habit would you hide from a guest?", "What did you break and never admit?", "What makes you jealous?",
    )
    val DARES = listOf(
        "Talk in rhyme until your next turn", "Do your best robot walk", "Sing the last text you sent", "Balance a spoon on your nose",
        "Let the group pick your next photo", "Say the alphabet backwards", "Imitate someone in the room", "Hold a plank for 20 seconds",
        "Speak in an accent for two rounds", "Draw a cat with your eyes shut", "Dance with no music", "Give everyone a compliment",
    )
    val FORTUNES = listOf(
        "A small yes this week opens a large door.", "Someone is telling a good story about you.", "The thing you lost is closer than you think.",
        "Finish one thing before noon. The rest will follow.", "An old friend is due a message.", "Your next idea arrives while walking.",
        "Take the longer way home once.", "What feels late is right on time.", "A kind word travels further than you do.",
        "You will soon need the umbrella you left behind.", "Luck likes people who ask twice.", "Rest is also part of the work.",
        "The answer is simpler than the question.", "Good news comes in a plain envelope.", "Trust the plan, bring a snack.", "Tomorrow has a surprise with your name on it.",
    )
}

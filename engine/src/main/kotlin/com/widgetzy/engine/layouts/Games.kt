package com.widgetzy.engine.layouts

import com.widgetzy.catalog.Game
import com.widgetzy.catalog.GameWords
import com.widgetzy.catalog.Games
import com.widgetzy.data.Action
import com.widgetzy.data.Action.Kind
import com.widgetzy.data.WidgetData
import com.widgetzy.engine.Align
import com.widgetzy.engine.Frame
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

private val WidgetData.game: Game get() = config.game

/** Progress of the reveal: 1 once everything stands still. */
private val WidgetData.t: Float get() = motion ?: 1f

/** Fast at first, slowing to a stop. */
private fun ease(t: Float) = 1 - (1 - t).pow(3)

private fun play(arg: String = "") = Action(Kind.PLAY, arg)

/** Runs through other values before landing on [value], ever more slowly. */
private fun WidgetData.spin(value: Int, count: Int, laps: Int = 14, first: Int = 0): Int =
    if (t >= 1f) value else (value - first + ((1 - ease(t)) * laps).roundToInt()) % count + first

/** Pips of a die, by value, as positions on a 3×3 grid. */
private val PIPS = listOf(
    listOf(4), listOf(0, 8), listOf(0, 4, 8), listOf(0, 2, 6, 8), listOf(0, 2, 4, 6, 8), listOf(0, 2, 3, 5, 6, 8),
)

private fun Frame.die(x: Float, y: Float, side: Float, value: Int, fill: Int, pip: Int, turn: Float = 0f) {
    canvas.save()
    canvas.rotate(turn, x, y)
    box(x - side / 2, y - side / 2, side, side, fill, side * 0.24f)
    for (spot in PIPS[(value - 1).coerceIn(0, 5)]) {
        dot(x + (spot % 3 - 1) * side * 0.27f, y + (spot / 3 - 1) * side * 0.27f, side * 0.095f, pip)
    }
    canvas.restore()
}

/** Four suits as shapes, so they don't depend on a font. 0 spades, 1 hearts, 2 diamonds, 3 clubs. */
private fun Frame.suit(kind: Int, x: Float, y: Float, size: Float, color: Int) =
    icon(listOf("spade", "heart", "diamond", "club")[kind], x, y, size, color, true)

private val RANKS = listOf("A", "2", "3", "4", "5", "6", "7", "8", "9", "10", "J", "Q", "K")
private const val CARD = 0xFFF7F5EE.toInt()
private const val INK = 0xFF17171A.toInt()
private const val RED = 0xFFD63B3B.toInt()

private fun Frame.card(x: Float, y: Float, width: Float, height: Float, rank: Int, suit: Int?) {
    box(x - width / 2, y - height / 2, width, height, CARD, width * 0.13f)
    if (look.text != WHITE) boxOutline(x - width / 2, y - height / 2, width, height, look.track, width * 0.13f, 1.5f)
    val color = if (suit == 1 || suit == 2) RED else INK
    val name = RANKS[rank]
    if (suit == null) {
        middle(name, x, y, width * 0.62f, INK, 800)
    } else {
        middle(name, x - width * 0.29f, y - height * 0.36f, width * 0.27f, color, 800)
        suit(suit, x, y + height * 0.05f, width * 0.50f, color)
    }
}

private fun Frame.back(x: Float, y: Float, width: Float, height: Float) {
    box(x - width / 2, y - height / 2, width, height, look.accent, width * 0.13f)
    boxOutline(x - width / 2 + 6, y - height / 2 + 6, width - 12, height - 12, look.onAccent, width * 0.08f, 1.6f)
    for (i in 0..2) dot(x, y + (i - 1) * height * 0.2f, width * 0.06f, look.onAccent)
}

private fun Frame.newGame(x: Float, y: Float, radius: Float = 16f) = button(x, y, radius, "rotate-ccw", play("new"), "New game")

internal val GAMES: Map<String, Layout> = mapOf(
    "coin-toss" to { data ->
        val side = data.game.values.firstOrNull()
        // The coin flips end over end: its height follows the turning angle.
        val angle = (1 - ease(data.t)) * 7 * PI
        val squash = abs(cos(angle)).toFloat().coerceAtLeast(0.05f)
        val shown = side?.let { if ((angle / PI + 0.5).toInt() % 2 == 0) it else 1 - it }
        val r = min(w, h) * 0.32f
        val y = cy - 14 - sin(data.t * PI).toFloat() * 14
        canvas.save()
        canvas.scale(1f, squash, cx, y)
        dot(cx, y, r, look.accent)
        circle(cx, y, r - 7, look.onAccent and 0x55FFFFFF, 2.5f)
        if (shown == null) middle("?", cx, y, r, look.onAccent, 800) else icon(if (shown == 0) "crown" else "leaf", cx, y, r * 0.95f, look.onAccent, stroke = 2.2f)
        canvas.restore()
        val label = if (side == null) "Tap to toss" else if (data.t < 1) "…" else if (side == 0) "Heads" else "Tails"
        text(label, cx, h - 14, 20f, weight = 700, align = Align.CENTER)
        tapAll(play(), if (side == null) "Toss the coin" else "$label. Toss again")
    },
    "die-one" to { data ->
        val value = data.game.values.firstOrNull()
        val t = ease(data.t)
        val side = min(w, h) * 0.66f
        val turn = (1 - t) * 400 + if (value == null) -8f else (data.game.turn - 1.5f) * 6
        val hop = sin(data.t * PI * 2).toFloat().coerceAtLeast(0f) * 12
        die(cx, cy - hop, side * (0.86f + 0.14f * t), data.spin(value ?: 5, 6, first = 1), look.accent, look.onAccent, turn)
        tapAll(play(), if (value == null) "Roll the die" else "$value. Roll again")
    },
    "dice-two" to { data ->
        val values = data.game.values.ifEmpty { listOf(3, 4) }
        val t = ease(data.t)
        val side = min(h * 0.52f, w * 0.26f)
        for (i in 0..1) {
            // They roll in from the left and settle a little askew.
            val x = w * (0.20f + 0.32f * i) - (1 - t) * w * 0.5f
            die(x, cy, side, data.spin(values[i], 6, 9 + i * 3, 1), if (i == 0) look.text else look.accent, if (i == 0) look.top else look.onAccent, (1 - t) * -500 + (if (i == 0) -9 else 7))
        }
        val total = if (data.game.values.isEmpty()) "–" else if (data.t < 1) "" else "${values.sum()}"
        middle(total, w * 0.84f, cy - 8, 52f)
        middle(if (data.game.values.isEmpty()) "tap to roll" else if (values[0] == values[1] && data.t >= 1) "a double" else "total", w * 0.84f, cy + 30, 14f, look.muted, 600)
        tapAll(play(), if (data.game.values.isEmpty()) "Roll two dice" else "Total $total. Roll again")
    },
    "dice-five" to { data ->
        val values = data.game.values
        val held = data.game.marks
        val end = 62f
        val step = (w - end - 12) / 5
        val side = min(step - 7, h - 24)
        for (i in 0..4) {
            val x = 12 + step * (i + 0.5f)
            val keep = i in held
            val t = if (keep) 1f else ease((data.t * 1.4f - i * 0.08f).coerceIn(0f, 1f))
            val value = values.getOrNull(i) ?: (i + 1)
            die(x, cy, side, if (keep || t >= 1f) value else (value + ((1 - t) * 11).toInt()) % 6 + 1, if (keep) look.accent else look.panel, if (keep) look.onAccent else look.text, (1 - t) * 180)
            tap(x - step / 2, 0f, step, h, play("hold$i"), if (keep) "Let go of $value" else "Hold $value")
        }
        button(w - 36, cy, 22f, "dices", play("roll"), "Roll", look.accent, look.onAccent)
    },
    "dice-twenty" to { data ->
        val value = data.game.values.firstOrNull()
        val t = ease(data.t)
        val r = min(w, h) / 2 - 12
        canvas.save()
        canvas.rotate((1 - t) * 260, cx, cy)
        val rim = List(6) { polar(cx, cy, r, it * 60f) }
        val core = List(3) { polar(cx, cy, r * 0.58f, it * 120f) }
        path(look.accent) {
            rim.forEachIndexed { i, (x, y) -> if (i == 0) moveTo(x, y) else lineTo(x, y) }
            close()
        }
        val line = look.onAccent and 0x73FFFFFF
        core.forEachIndexed { i, (x, y) ->
            val (nx, ny) = core[(i + 1) % 3]
            stroke(x, y, nx, ny, line, 2.4f)
            for (k in -1..1) rim[(i * 2 + k + 6) % 6].let { (rx, ry) -> stroke(x, y, rx, ry, line, 2.4f) }
        }
        canvas.restore()
        middle(if (value == null) "20" else "${data.spin(value, 20, 16, 1)}", cx, cy + 3, r * 0.52f, look.onAccent, 800)
        tapAll(play(), if (value == null) "Roll a 20-sided die" else "$value. Roll again")
    },
    "random-number" to { data ->
        val value = data.game.values.firstOrNull()
        val label = if (value == null) "?" else "${data.spin(value, 100, 60, 1)}"
        middle(label, cx, cy - 8, fit(label, w - 30, 88f, 800), if (data.t < 1) look.muted else look.text, 800)
        val past = data.game.marks
        if (past.isEmpty()) {
            text("from 1 to 100", cx, h - 18, 15f, look.muted, align = Align.CENTER)
        } else {
            past.forEachIndexed { i, old -> middle("$old", w * (i + 0.5f + (5 - past.size) / 2f) / 5, h - 22, 14f, look.accent((0.45f + 0.11f * (i + 5 - past.size)).coerceAtMost(1f)), 600) }
        }
        tapAll(play(), if (value == null) "Pick a number from 1 to 100" else "$value. Pick again")
    },
    "pick-wheel" to { data ->
        val names = data.config.names
        val chosen = data.game.values.firstOrNull()?.takeIf { it < names.size }
        val slice = 360f / names.size
        val r = min(w, h - 52) / 2 - 12
        val y = 14 + r + 6
        // The wheel stops with the chosen slice under the pointer at the top.
        val turn = -(((chosen ?: 0) + 0.5f) * slice) - (1 - ease(data.t)) * 1440
        canvas.save()
        canvas.rotate(turn, cx, y)
        names.forEachIndexed { i, name ->
            val strong = i % 2 == 0 && !(names.size % 2 == 1 && i == names.size - 1)
            val color = if (strong) look.accent else if (i % 2 == 1) mix(look.top, look.accent, 0.30f) else mix(look.top, look.accent, 0.6f)
            wedge(cx, y, r, i * slice, slice, color)
            canvas.save()
            canvas.rotate((i + 0.5f) * slice - 90, cx, y)
            middle(name, cx + r - 12, y, min(17f, r * 0.7f * slice / 57), if (strong) look.onAccent else look.text, 700, Align.RIGHT, r * 0.66f)
            canvas.restore()
        }
        canvas.restore()
        dot(cx, y, r * 0.16f, look.top)
        dot(cx, y, r * 0.09f, look.text)
        path(look.text) {
            moveTo(cx - 11, 5f)
            lineTo(cx + 11, 5f)
            lineTo(cx, 27f)
            close()
        }
        val label = if (data.t < 1) "…" else chosen?.let { names[it] } ?: "Tap to spin"
        text(label, cx, h - 16, 24f, weight = 700, align = Align.CENTER, max = w - 40)
        tapAll(play(), if (chosen == null) "Spin the wheel" else "$label. Spin again")
    },
    "pick-reel" to { data ->
        val names = data.config.names
        val chosen = data.game.values.firstOrNull()?.takeIf { it < names.size }
        box(10f, 10f, w - 20, h - 20, look.panel, 24f)
        // Names roll past a window and stop on the chosen one.
        val offset = (1 - ease(data.t)) * 13
        val base = (chosen ?: 0) + offset
        canvas.save()
        canvas.clipRect(10f, 10f, w - 72, h - 10)
        for (row in base.toInt() - 1..base.toInt() + 2) {
            val y = cy + (row - base) * 44
            middle(names[row.mod(names.size)], 30f, y, 25f, if (chosen != null && data.t >= 1 && row == chosen) look.accent else look.text, 700, Align.LEFT, w - 112)
        }
        canvas.restore()
        button(w - 42, cy, 21f, "shuffle", play(), "Pick", look.accent, look.onAccent)
        tapAll(play(), if (chosen == null) "Pick one" else "${names[chosen]}. Pick again")
    },
    "team-split" to { data ->
        val names = data.config.names
        val order = data.game.values.takeIf { it.size == names.size } ?: names.indices.toList()
        val done = data.game.values.isNotEmpty()
        val half = (names.size + 1) / 2
        for (team in 0..1) {
            val x = 10 + team * (w / 2 - 5)
            box(x, 10f, w / 2 - 15, h - 20, if (team == 0) look.accent else look.panel, 20f)
            val color = if (team == 0) look.onAccent else look.text
            val group = if (team == 0) order.take(half) else order.drop(half)
            val row = min(24f, (h - 44) / half)
            group.forEachIndexed { i, index ->
                val shown = if (data.t < 1) names[(index + ((1 - data.t) * 20).toInt()) % names.size] else names[index]
                middle(if (done) shown else "·  ·  ·", x + 16, 22 + row * (i + 0.5f), min(17f, row * 0.8f), color, 600, Align.LEFT, w / 2 - 45)
            }
            text(if (team == 0) "Team A" else "Team B", x + 16, h - 20, 13f, color, 700)
        }
        tapAll(play(), if (done) "Shuffle the teams again" else "Split into two teams")
    },
    "eight-ball" to { data ->
        val answer = data.game.values.firstOrNull()?.let { GameWords.ANSWERS[it % GameWords.ANSWERS.size] }
        val shake = if (data.t < 1) sin(data.t * 42) * 8 * (1 - data.t) else 0f
        val x = cx + shake
        val r = min(w, h) / 2 - 9
        dot(x, cy, r, if (look.text == WHITE) 0xFF1C1C21.toInt() else INK)
        dot(x - r * 0.42f, cy - r * 0.52f, r * 0.13f, 0x26FFFFFF)
        // The answer floats up on a triangle.
        val rise = if (answer == null) 1f else ease(((data.t - 0.35f) / 0.65f).coerceIn(0f, 1f))
        val side = r * 0.80f * (0.4f + 0.6f * rise)
        path(look.accent(rise)) {
            for (i in 0..2) polar(x, cy + r * 0.04f, side, i * 120f + 180).let { (px, py) -> if (i == 0) moveTo(px, py) else lineTo(px, py) }
            close()
        }
        if (answer == null) {
            middle("Ask, then", x, cy - 16, 13f, look.onAccent)
            middle("tap", x, cy + 1, 13f, look.onAccent)
        } else if (rise >= 1f) {
            val words = answer.split(' ')
            val cut = if (words.size == 1) 1 else (words.size + 1) / 2
            val lines = listOf(words.take(cut), words.drop(cut)).map { it.joinToString(" ") }.filter { it.isNotEmpty() }
            lines.forEachIndexed { i, line -> middle(line, x, cy - 17 + i * 16f, fit(line, if (i == 0) side * 1.25f else side * 0.92f, 14f), look.onAccent) }
        }
        tapAll(play(), if (answer == null) "Ask a question, then tap" else "$answer. Ask again")
    },
    "yes-no" to { data ->
        val value = data.game.values.firstOrNull()
        val shown = value?.let { data.spin(it, 2, 9) }
        for (i in 0..1) {
            val lit = shown == i
            val y = i * h / 2
            box(0f, y, w, h / 2, if (lit) look.accent else look.top, 0f)
            middle(if (i == 0) "Yes" else "No", cx, y + h / 4, 50f, if (lit) look.onAccent else look.track, 800)
        }
        if (value == null) {
            box(cx - 48, cy - 17, 96f, 34f, look.accent, 17f)
            middle("Tap", cx, cy, 17f, look.onAccent)
        }
        tapAll(play(), if (value == null) "Decide for me" else if (value == 0) "Yes. Decide again" else "No. Decide again")
    },
    "bottle-spin" to { data ->
        val angle = data.game.values.firstOrNull()
        val r = min(w, h) / 2 - 14
        for (i in 0 until 12) polar(cx, cy, r, i * 30f).let { (x, y) -> dot(x, y, 5f, if (angle != null && data.t >= 1 && ((angle + 15) / 30) % 12 == i) look.accent else look.track) }
        canvas.save()
        canvas.rotate((angle ?: 40) - (1 - ease(data.t)) * 1500, cx, cy)
        val tall = r * 0.72f
        box(cx - tall * 0.27f, cy - tall * 0.12f, tall * 0.54f, tall * 1.02f, look.accent, tall * 0.16f)
        path(look.accent) {
            moveTo(cx - tall * 0.27f, cy + tall * 0.05f)
            cubicTo(cx - tall * 0.27f, cy - tall * 0.35f, cx - tall * 0.10f, cy - tall * 0.3f, cx - tall * 0.10f, cy - tall * 0.6f)
            lineTo(cx + tall * 0.10f, cy - tall * 0.6f)
            cubicTo(cx + tall * 0.10f, cy - tall * 0.3f, cx + tall * 0.27f, cy - tall * 0.35f, cx + tall * 0.27f, cy + tall * 0.05f)
            close()
        }
        box(cx - tall * 0.10f, cy - tall * 0.95f, tall * 0.20f, tall * 0.42f, look.accent, 3f)
        box(cx - tall * 0.13f, cy - tall * 1.0f, tall * 0.26f, tall * 0.13f, look.text, 3f)
        box(cx - tall * 0.27f, cy + tall * 0.24f, tall * 0.54f, tall * 0.34f, look.onAccent and 0x66FFFFFF, 0f)
        canvas.restore()
        tapAll(play(), if (angle == null) "Spin the bottle" else "Spin the bottle again")
    },
    "slot-machine" to { data ->
        val reels = data.game.values.ifEmpty { listOf(0, 1, 2) }
        val icons = listOf("cherry", "citrus", "gem", "star", "clover", "bell")
        val tints = listOf(0xFFFF5D5D, 0xFFFFC93C, 0xFF5BC0FF, 0xFFFF9F1C, 0xFF7CF29A, 0xFFB69CFF).map { it.toInt() }
        val step = (w - 88) / 3
        for (i in 0..2) {
            val x = 12 + i * step
            box(x, 12f, step - 8, h - 50, look.panel, 16f)
            // Each reel stops a little after the one before.
            val offset = (1 - ease((data.t * 1.5f - i * 0.25f).coerceIn(0f, 1f))) * (12 + i * 6)
            canvas.save()
            canvas.clipRect(x, 12f, x + step - 8, h - 38)
            for (row in offset.toInt() - 1..offset.toInt() + 2) {
                val symbol = (reels[i] + row).mod(6)
                icon(icons[symbol], x + (step - 8) / 2, 12 + (h - 50) / 2 + (row - offset) * 62, 42f, if (look.text == WHITE) tints[symbol] else mix(tints[symbol], INK, 0.3f), stroke = 2.3f)
            }
            canvas.restore()
        }
        val game = data.game
        val won = game.over && data.t >= 1
        text(if (game.turn == 0) "Pull the lever" else if (data.t < 1) "…" else if (!won) "No match" else if (reels.distinct().size == 1) "Three of a kind, +10" else "A pair, +1", 14f, h - 14, 16f, if (won) look.accent else look.text)
        if (data.t >= 1) text("${game.score}", w - 76, h - 14, 16f, look.muted, align = Align.RIGHT)
        val down = if (data.t < 0.5f) sin(data.t * 2 * PI).toFloat() * 58 else 0f
        val pivot = w - 34
        stroke(pivot, h - 44, pivot, 40 + down, look.track, 8f)
        dot(pivot, 32 + down, 17f, look.accent)
        tapAll(play(), "Pull the lever")
    },
    "rock-paper" to { data ->
        val values = data.game.values
        val names = listOf("Rock", "Paper", "Scissors")
        val icons = listOf("mountain", "file-text", "scissors")
        val shown = values.size == 2
        if (shown) {
            val result = (values[0] - values[1] + 3) % 3
            icon(icons[values[0]], 44f, 44f, 44f, look.accent)
            icon(if (data.t < 1) icons[(data.t * 14).toInt() % 3] else icons[values[1]], w - 44, 44f, 44f, look.text)
            text(if (data.t < 1) "…" else listOf("A draw", "You win", "You lose")[result], cx, 48f, 24f, weight = 700, align = Align.CENTER)
        } else {
            text("Beat the phone", cx, 48f, 24f, weight = 700, align = Align.CENTER)
        }
        if (data.t >= 1) text("${data.game.score} – ${data.game.best}", cx, 72f, 15f, look.muted, align = Align.CENTER)
        val step = (w - 24) / 3
        for (i in 0..2) {
            val x = 12 + i * step
            val mine = shown && values[0] == i
            box(x + 3, h - 66, step - 6, 54f, if (mine) look.accent else look.panel, 20f)
            icon(icons[i], x + 26, h - 39, 22f, if (mine) look.onAccent else look.text)
            middle(names[i], x + 41, h - 39, fit(names[i], step - 50, 14f, 600), if (mine) look.onAccent else look.text, 600, Align.LEFT)
            tap(x, h - 72, step, 72f, play("$i"), names[i])
        }
    },
    "card-draw" to { data ->
        val card = data.game.values.firstOrNull()
        val height = h - 30
        val width = height * 0.70f
        for (i in 2 downTo 1) box(cx - width / 2 + i * 5, 15f - i * 3, width, height, look.accent(0.35f), width * 0.13f)
        // Turns over around its upright axis.
        val angle = ease(data.t) * PI
        val open = angle > PI / 2
        canvas.save()
        canvas.scale(if (card == null) 1f else abs(cos(angle)).toFloat().coerceAtLeast(0.03f), 1f, cx, cy)
        if (card == null || !open) back(cx, cy, width, height) else card(cx, cy, width, height, card % 13, card / 13)
        canvas.restore()
        val left = data.game.hidden.size
        val suits = listOf("spades", "hearts", "diamonds", "clubs")
        tapAll(play(), if (card == null) "Draw a card" else "${RANKS[card % 13]} of ${suits[card / 13]}, $left left. Draw again")
    },
    "higher-lower" to { data ->
        val game = data.game
        val now = game.values.lastOrNull()
        val height = h - 28
        val width = height * 0.68f
        val x = 14 + width / 2
        val angle = ease(data.t) * PI
        val open = angle > PI / 2
        canvas.save()
        canvas.scale(abs(cos(angle)).toFloat().coerceAtLeast(0.03f), 1f, x, cy)
        val before = game.values.firstOrNull() ?: 0
        if (now == null || (!open && before == 0)) back(x, cy, width, height) else card(x, cy, width, height, (if (open) now else before) - 1, null)
        canvas.restore()
        val left = 14 + width + 14
        val half = (w - left - 14 - 8) / 2
        val settled = data.t >= 1
        text(if (now == null) "Next card?" else if (!settled) "…" else if (game.over) "Wrong" else "${game.score} in a row", left, 38f, 22f, if (game.over && settled) look.accent else look.text, 700)
        text("best ${game.best}", left, 58f, 14f, look.muted, 500)
        if (now == null || (game.over && settled)) {
            box(left, h - 72, half * 2 + 8, 58f, look.accent, 20f)
            middle(if (now == null) "Start" else "Try again", left + half + 4, h - 43, 18f, look.onAccent)
            tapAll(play("start"), if (now == null) "Start" else "Try again")
        } else {
            for ((i, word) in listOf("higher", "lower").withIndex()) {
                val bx = left + i * (half + 8)
                box(bx, h - 72, half, 58f, if (i == 0) look.accent else look.panel, 20f)
                icon(if (i == 0) "arrow-up" else "arrow-down", bx + half / 2, h - 43, 26f, if (i == 0) look.onAccent else look.text, stroke = 2.6f)
                tap(bx, h - 80, half, 80f, play(word), "The next card is $word than ${RANKS[now - 1]}")
            }
        }
    },
    "guess-number" to { data ->
        val game = data.game
        val ready = game.hidden.isNotEmpty()
        val number = game.values.firstOrNull() ?: 50
        // What the guesses so far have ruled out.
        val answer = game.hidden.firstOrNull() ?: 0
        val low = game.marks.filter { it < answer }.maxOrNull() ?: 0
        val high = game.marks.filter { it > answer }.minOrNull() ?: 101
        val last = game.marks.lastOrNull()
        val hint = when {
            !ready -> "I'm thinking of a number"
            game.over -> "Yes, in ${game.marks.size}"
            last == null -> "From 1 to 100"
            last < answer -> "Higher than $last"
            else -> "Lower than $last"
        }
        text(hint, M, 34f, 19f, if (game.over) look.accent else look.text, 700, max = w - 32)
        if (game.best > 0) text("best ${game.best}", w - M, 34f, 14f, look.muted, 500, Align.RIGHT)
        val span = w - M * 2
        box(M, 48f, span, 10f, look.track, 5f)
        if (ready) box(M + span * low / 101, 48f, span * (high - low) / 101, 10f, if (game.over) look.track else look.accent(0.45f), 5f)
        if (ready) dot(M + span * number / 101, 53f, 8f, look.accent)
        val y = h - 48
        if (!ready || game.over) {
            box(M, y - 28, span, 56f, look.accent, 22f)
            middle(if (ready) "Play again" else "Start", cx, y, 19f, look.onAccent)
            tapAll(play("guess"), if (ready) "Play again" else "Start")
        } else {
            val steps = listOf("-10", "-1", "guess", "1", "10")
            val wide = span * 0.28f
            val small = (span - wide - 24) / 4
            var x = M
            for (step in steps) {
                val width = if (step == "guess") wide else small
                box(x, y - 28, width, 56f, if (step == "guess") look.accent else look.panel, 18f)
                middle(if (step == "guess") "$number" else step.replace("-", "−").let { if (it[0] == '−') it else "+$it" }, x + width / 2, y, if (step == "guess") 28f else 17f, if (step == "guess") look.onAccent else look.text)
                tap(x - 3, y - 34, width + 6, 68f, play(step), if (step == "guess") "Guess $number" else "Change by $step")
                x += width + 6
            }
        }
    },
    "tic-tac-toe" to { data ->
        val game = data.game
        val board = game.values.takeIf { it.size == 9 } ?: List(9) { 0 }
        val side = min(w - 48, h - 84)
        val left = (w - side) / 2
        val top = 58f
        val cell = side / 3
        val won = Games.winner(board)
        text(if (!game.over) "Your turn" else if (won == 1) "You win" else if (won == 2) "Phone wins" else "A draw", left, 40f, 23f, if (won == 1) look.accent else look.text, 700)
        text("${game.score} – ${game.best}", w - left, 40f, 17f, look.muted, align = Align.RIGHT)
        for (i in 1..2) {
            stroke(left + cell * i, top + 4, left + cell * i, top + side - 4, look.track, 4f)
            stroke(left + 4, top + cell * i, left + side - 4, top + cell * i, look.track, 4f)
        }
        val line = Games.LINES.firstOrNull { l -> won != 0 && l.all { board[it] == won } }.orEmpty()
        for (i in 0..8) {
            val x = left + cell * (i % 3 + 0.5f)
            val y = top + cell * (i / 3 + 0.5f)
            val r = cell * 0.26f
            val dim = game.over && won != 0 && i !in line
            if (board[i] == 1) {
                val color = if (dim) look.accent(0.35f) else look.accent
                stroke(x - r, y - r, x + r, y + r, color, 9f)
                stroke(x + r, y - r, x - r, y + r, color, 9f)
            } else if (board[i] == 2) {
                circle(x, y, r, if (dim) look.track else look.text, 9f)
            } else if (!game.over) {
                tap(left + cell * (i % 3), top + cell * (i / 3), cell, cell, play("$i"), "Row ${i / 3 + 1}, column ${i % 3 + 1}")
            }
        }
        if (game.over) tapAll(play("new"), "Play again")
    },
    "game-2048" to { data ->
        val game = data.game
        val board = game.values.takeIf { it.size == 16 }
        val pad = 62f
        val side = min(w - pad - 26, h - 66)
        val left = 14f
        val top = 52f
        val cell = side / 4
        text(if (game.over) "No moves left" else "${game.score}", left + 2, 38f, 25f, weight = 700)
        text("best ${game.best}", left + side, 37f, 14f, look.muted, 500, Align.RIGHT)
        for (i in 0..15) {
            val value = board?.get(i) ?: 0
            val x = left + cell * (i % 4)
            val y = top + cell * (i / 4)
            val level = if (value == 0) 0f else (31 - Integer.numberOfLeadingZeros(value)) / 11f
            val color = if (value == 0) look.panel else mix(mix(look.top, look.text, 0.2f), look.accent, (level * 1.5f).coerceAtMost(1f))
            box(x + 2, y + 2, cell - 4, cell - 4, color, 10f)
            if (value > 0) middle("$value", x + cell / 2, y + cell / 2, fit("$value", cell - 14, cell * 0.44f), if (level > 0.45f) look.onAccent else look.text)
        }
        val x = w - pad / 2 - 6
        if (board == null || game.over) {
            button(x, h / 2 + 18, 25f, "play", play("new"), "New game", look.accent, look.onAccent, true)
            tapAll(play("new"), "New game")
        } else {
            val step = side / 4.2f
            for ((i, way) in listOf("up", "left", "right", "down").withIndex()) button(x, top + step * (i + 0.5f), 22f, "arrow-$way", play(way), "Slide $way")
            newGame(x, 31f, 14f)
        }
    },
    "lights-out" to { data ->
        val game = data.game
        val board = game.values.takeIf { it.size == 25 }
        val side = min(w - 40, h - 76)
        val left = (w - side) / 2
        val cell = side / 5
        val top = 60f
        text(if (board == null) "Turn them all off" else if (game.over) "All off in ${game.turn}" else "${game.turn} moves", left, 40f, 22f, weight = 700)
        if (game.best > 0 && !game.over) text("best ${game.best}", w - left - 42, 39f, 14f, look.muted, 500, Align.RIGHT)
        newGame(w - left - 15, 33f, 15f)
        for (i in 0..24) {
            val x = left + cell * (i % 5 + 0.5f)
            val y = top + cell * (i / 5 + 0.5f)
            val on = (board?.get(i) ?: (if (i % 2 == 0) 1 else 0)) == 1
            if (on) dot(x, y, cell * 0.47f, look.accent(0.28f))
            dot(x, y, cell * 0.35f, if (on) look.accent else look.track)
            if (board != null && !game.over) tap(x - cell / 2, y - cell / 2, cell, cell, play("$i"), "Lamp ${i + 1}, ${if (on) "on" else "off"}")
        }
        if (board == null || game.over) tapAll(play("new"), "New game")
    },
    "memory-match" to { data ->
        val game = data.game
        val icons = listOf("star", "heart", "gem", "leaf", "flame", "moon", "zap", "cherry")
        val ready = game.hidden.size == 16
        val side = min(w - 28, h - 64)
        val left = (w - side) / 2
        val top = 52f
        val cell = side / 4
        text(if (!ready) "Find the pairs" else if (game.over) "Done in ${game.turn}" else "${game.marks.size / 2} of 8", left + 3, 37f, 22f, weight = 700)
        if (game.best > 0 && !game.over) text("best ${game.best}", w - left - 44, 36f, 14f, look.muted, 500, Align.RIGHT)
        newGame(w - left - 17, 30f, 15f)
        for (i in 0..15) {
            val x = left + cell * (i % 4)
            val y = top + cell * (i / 4)
            val matched = i in game.marks
            val open = matched || i in game.values
            box(x + 3, y + 3, cell - 6, cell - 6, if (matched) look.accent(0.22f) else if (open) look.accent else look.panel, 13f)
            if (open) icon(icons[game.hidden[i]], x + cell / 2, y + cell / 2, cell * 0.46f, if (matched) look.accent else look.onAccent, stroke = 2.4f) else dot(x + cell / 2, y + cell / 2, 3.5f, look.muted)
            if (ready && !open && !game.over) tap(x, y, cell, cell, play("$i"), "Card ${i + 1}")
        }
        if (!ready || game.over) tapAll(play("new"), "New game")
    },
    "truth-dare" to { data ->
        val kind = data.game.values.firstOrNull()
        val words = if (kind == 1) GameWords.DARES else GameWords.TRUTHS
        val line = data.game.values.getOrNull(1)?.let { words[it % words.size] }
        // The text drops into place.
        val drop = (1 - ease(data.t)) * -60
        canvas.save()
        canvas.clipRect(0f, 0f, w, h - 62)
        if (line == null) text("Truth or dare?", M, 52f, 32f, weight = 700) else sentence("*${line.clean()}*", M, 12 + drop, w - M * 2, h - 78, 26f)
        canvas.restore()
        for (i in 0..1) {
            val x = 12 + i * (w / 2 - 8)
            val lit = kind == i
            box(x, h - 56, w / 2 - 16, 44f, if (lit) look.accent else look.panel, 20f)
            middle(if (i == 0) "Truth" else "Dare", x + w / 4 - 8, h - 34, 18f, if (lit) look.onAccent else look.text)
            tap(x, h - 62, w / 2 - 16, 62f, play("$i"), if (i == 0) "Truth" else "Dare")
        }
        if (line != null) tap(0f, 0f, w, h - 64, play("$kind"), line)
    },
    "fortune-cookie" to { data ->
        val line = data.game.values.firstOrNull()?.let { GameWords.FORTUNES[it % GameWords.FORTUNES.size] }
        val gap = if (line == null) 0f else ease(data.t)
        val y = if (line == null) cy - 8 else cy - 6
        // Two halves pull apart and the slip of paper unrolls between them.
        val reach = gap * (w / 2 - 50)
        if (line != null) {
            box(cx - reach - 6, y - 34, reach * 2 + 12, 68f, CARD, 4f)
            if (look.text != WHITE) boxOutline(cx - reach - 6, y - 34, reach * 2 + 12, 68f, look.track, 4f, 1.5f)
            if (data.t >= 1) {
                val left = cx - reach + 14
                val size = 17f
                val wide = reach * 2 - 28
                val rows = if (width(line, size, 600) > wide) 2 else 1
                wrap(line, left, y + (if (rows == 2) -5f else 6f), wide, size, rows, INK)
            }
        }
        for (side in listOf(-1, 1)) {
            val x = cx + side * (reach + 14)
            canvas.save()
            canvas.rotate(side * gap * 14, x, y)
            path(if (side < 0) look.accent else mix(look.accent, INK, 0.12f)) {
                moveTo(x - side * 14, y - 36)
                cubicTo(x + side * 28, y - 44, x + side * 50, y - 8, x + side * 42, y + 38)
                cubicTo(x + side * 38, y + 46, x + side * 24, y + 42, x + side * 16, y + 32)
                cubicTo(x + side * 8, y + 16, x, y + 12, x - side * 14, y + 14)
                close()
            }
            outline(look.onAccent and 0x40FFFFFF, 2f) {
                moveTo(x - side * 6, y - 22)
                quadTo(x + side * 16, y - 22, x + side * 26, y + 2)
            }
            canvas.restore()
        }
        text(if (line == null) "Tap to open" else "Tap for another", cx, h - 12, 14f, look.muted, align = Align.CENTER)
        tapAll(play(), if (line == null) "Open the cookie" else "$line Open another")
    },
    "minesweeper" to { data ->
        val game = data.game
        val size = Games.FIELD
        val board = game.values.takeIf { it.size == size * size } ?: List(size * size) { 0 }
        val side = min(w - 24, h - 62)
        val left = (w - side) / 2
        val top = 50f
        val cell = side / size
        val lost = game.over && game.hidden.any { board[it] == 1 }
        text(if (lost) "Boom" else if (game.over) "Cleared" else "${Games.MINES - board.count { it == 2 }} left", left + 4, 35f, 22f, if (game.over) look.accent else look.text, 700)
        val flagging = game.turn == 1
        button(w - left - 58, 28f, 15f, "flag", play("flag"), if (flagging) "Stop placing flags" else "Place flags", if (flagging) look.accent else look.panel, if (flagging) look.onAccent else look.text)
        newGame(w - left - 18, 28f, 15f)
        val tints = listOf(0xFF5BC0FF, 0xFF7CF29A, 0xFFFFC93C, 0xFFFF9F1C, 0xFFFF5D5D).map { it.toInt() }
        for (i in board.indices) {
            val x = left + cell * (i % size)
            val y = top + cell * (i / size)
            val mined = i in game.hidden
            val show = board[i] == 1 || (lost && mined)
            box(x + 1.5f, y + 1.5f, cell - 3, cell - 3, if (show && mined) look.accent else if (show) look.panel and 0x12FFFFFF else look.track, 7f)
            if (show && mined) {
                icon("bomb", x + cell / 2, y + cell / 2, cell * 0.56f, look.onAccent)
            } else if (show) {
                val near = Games.around(i).count { it in game.hidden }
                if (near > 0) middle("$near", x + cell / 2, y + cell / 2, cell * 0.5f, tints[(near - 1).coerceAtMost(4)].let { if (look.text == WHITE) it else mix(it, INK, 0.45f) })
            } else if (board[i] == 2) {
                icon("flag", x + cell / 2, y + cell / 2, cell * 0.5f, look.accent, true)
            }
            if (board[i] != 1 && !game.over) tap(x, y, cell, cell, play("$i"), "Row ${i / size + 1}, column ${i % size + 1}")
        }
        if (game.over) tap(0f, top, w, h - top, play("new"), "New game")
    },
    "connect-four" to { data ->
        val game = data.game
        val board = game.values.takeIf { it.size == 42 } ?: List(42) { 0 }
        val cell = min((w - 32) / 7, (h - 68) / 6)
        val left = (w - cell * 7) / 2
        val top = h - 14 - cell * 6
        val won = game.marks.firstOrNull()?.let { board[it] } ?: 0
        val label = if (!game.over) "Four in a row" else if (won == 1) "You win" else if (won == 2) "Phone wins" else "A draw"
        text(label, left + 3, 34f, 22f, if (won == 1) look.accent else look.text, 700)
        text("${game.score} – ${game.best}", w - left - 3, 34f, 17f, look.muted, align = Align.RIGHT)
        box(left - 6, top - 6, cell * 7 + 12, cell * 6 + 12, look.panel, 18f)
        for (i in board.indices) {
            val x = left + cell * (i % 7 + 0.5f)
            val y = top + cell * (i / 7 + 0.5f)
            dot(x, y, cell * 0.41f, if (board[i] == 1) look.accent else if (board[i] == 2) look.text else look.top)
            if (i in game.marks) circle(x, y, cell * 0.22f, if (board[i] == 1) look.onAccent else look.top, 3.5f)
        }
        if (game.over || game.values.size != 42) {
            tapAll(play("new"), if (game.over) "$label. Play again" else "Start")
        } else {
            for (column in 0..6) tap(left + cell * column, 44f, cell, h - 44, play("$column"), "Column ${column + 1}")
        }
    },
    "fifteen" to { data ->
        val game = data.game
        val ready = game.values.size == 16
        val board = if (ready) game.values else List(15) { it + 1 } + 0
        val side = min(w - 28, h - 64)
        val left = (w - side) / 2
        val top = 52f
        val cell = side / 4
        text(if (!ready) "Put them in order" else if (game.over) "Solved in ${game.turn}" else "${game.turn} moves", left + 3, 37f, 22f, weight = 700)
        if (game.best > 0 && !game.over) text("best ${game.best}", w - left - 44, 36f, 14f, look.muted, 500, Align.RIGHT)
        newGame(w - left - 17, 30f, 15f)
        for (i in 0..15) {
            val value = board[i]
            if (value == 0) continue
            val x = left + cell * (i % 4)
            val y = top + cell * (i / 4)
            // A tile lights up once it is where it belongs.
            val home = value == i + 1
            box(x + 2.5f, y + 2.5f, cell - 5, cell - 5, if (home) look.accent else look.panel, 14f)
            middle("$value", x + cell / 2, y + cell / 2, cell * 0.42f, if (home) look.onAccent else look.text)
            if (ready && !game.over) tap(x, y, cell, cell, play("$i"), "Tile $value")
        }
        if (!ready || game.over) tapAll(play("new"), "Shuffle")
    },
)

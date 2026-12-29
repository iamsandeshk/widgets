package com.widgetzy.engine.layouts

import android.graphics.RectF
import android.os.Build
import com.widgetzy.data.dayFraction
import com.widgetzy.engine.Align
import com.widgetzy.engine.Frame
import com.widgetzy.engine.Frame.Companion.CARD
import com.widgetzy.engine.Frame.Companion.HOLE
import com.widgetzy.engine.LiveFont
import com.widgetzy.engine.Look
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

private const val INK = 0xFF111113.toInt()

/** Styled digits are several layers, so one unseen clock reads the time aloud; a tap opens the clock app. */
private fun Frame.finish() {
    clock(0f, 0f, w, h, 20f, color = 0)
    alarms()
}

/** The same digits in [count] flat bands from top to bottom, which is as close as live text gets to a gradient. */
private fun Frame.bands(x: Float, y: Float, size: Float, font: LiveFont, count: Int, gap: (Int) -> Float = { 0f }, color: (Float) -> Int) {
    val top = y - size * 0.40f
    val step = size * 0.80f / count
    for (i in 0 until count) {
        val from = if (i == 0) y - size else top + i * step
        val to = if (i == count - 1) y + size else top + (i + 1) * step - gap(i)
        layer(x, y, size, font, color(i / (count - 1f)), RectF(0f, from, w, to))
    }
}

/** Copies all round the digits, seen as an edge once the digits themselves are drawn on top. */
private fun Frame.edge(x: Float, y: Float, size: Float, font: LiveFont, width: Float, color: Int, count: Int = 8) {
    for (i in 0 until count) polar(x, y, width, i * 360f / count).let { (px, py) -> layer(px, py, size, font, color) }
}

/** Small capitals set wide apart, as in film titles. */
private fun Frame.spaced(text: String, x: Float, y: Float, size: Float, color: Int, max: Float = w - M * 2, gap: Float = 0.42f) {
    val letters = text.uppercase().map(Char::toString)
    fun total(size: Float) = letters.sumOf { width(it, size).toDouble() }.toFloat() + size * gap * (letters.size - 1)
    val fitted = min(size, size * max / total(size))
    var at = x - total(fitted) / 2
    for (letter in letters) {
        text(letter, at, y, fitted, color, max = Float.MAX_VALUE)
        at += width(letter, fitted) + fitted * gap
    }
}

/** The accent for scenes that stay dark, undoing the darkening it gets for light cards. */
private val Look.vivid get() = if (text == WHITE) accent else mix(accent, WHITE, 0.45f)

private fun alpha(color: Int, amount: Float) = color and 0xFFFFFF or ((amount * 255).toInt() shl 24)

/** A line that wanders like a crack or a tear, always the same way for the same seed. */
private fun jagged(from: Pair<Float, Float>, to: Pair<Float, Float>, steps: Int, sway: Float, random: Random) = List(steps + 1) { i ->
    val t = i / steps.toFloat()
    val off = if (i == 0) 0f else (random.nextFloat() - 0.5f) * sway
    val dx = to.first - from.first
    val dy = to.second - from.second
    val length = max(1f, kotlin.math.hypot(dx, dy))
    from.first + dx * t - dy / length * off to from.second + dy * t + dx / length * off
}

internal val STYLED_CLOCKS: Map<String, Layout> = mapOf(
    "clock-cracked" to {
        val size = fitTime(LiveFont.BLACK, w - 36, h * 0.60f)
        layer(cx, cy, size, LiveFont.BLACK, look.text)
        val x = w * 0.60f
        val y = h * 0.40f
        val random = Random(7)
        val rays = List(11) { i ->
            val far = polar(x, y, w * 0.75f, i * 33f + random.nextInt(-9, 9))
            jagged(x to y, far, 18, 13f, random)
        }
        cover {
            rays.forEachIndexed { r, ray ->
                for (i in 1 until ray.size) {
                    val (x1, y1) = ray[i - 1]
                    val (x2, y2) = ray[i]
                    stroke(x1, y1, x2, y2, CARD, max(1.8f, 4.6f - i * 0.3f))
                    if (r % 3 == 0) stroke(x1, y1, x2, y2, look.accent, max(0.7f, 1.8f - i * 0.12f))
                }
                // Short cracks join neighbouring rays, so pieces look broken off.
                val next = rays[(r + 1) % rays.size]
                for (ring in listOf(2, 5)) if ((r + ring) % 3 != 0) stroke(ray[ring].first, ray[ring].second, next[ring].first, next[ring].second, CARD, 3f)
            }
            path(CARD) {
                rays.forEachIndexed { r, ray -> if (r == 0) moveTo(ray[1].first, ray[1].second) else lineTo(ray[1].first, ray[1].second) }
                close()
            }
        }
        finish()
    },
    "clock-sliced" to {
        val size = fitTime(LiveFont.BLACK, w - 56, h * 0.62f)
        val slip = size * 0.09f
        layer(cx - slip, cy - 2, size, LiveFont.BLACK, look.text, RectF(0f, 0f, w, cy - 2))
        layer(cx + slip, cy + 2, size, LiveFont.BLACK, look.accent, RectF(0f, cy + 2, w, h))
        finish()
    },
    "clock-half-cut" to {
        // Only the upper half of the digits stands above the line; the date takes the place of the rest.
        val line = h * 0.60f
        val size = fitTime(LiveFont.BLACK, w - 28, h * 0.92f)
        layer(cx, line, size, LiveFont.BLACK, look.text, RectF(0f, 0f, w, line))
        box(M, line + 5, w - M * 2, 4f, look.accent, 2f)
        spaced(it.now.say("EEEE d MMMM"), cx, line + (h - line) / 2 + 12, 16f, look.muted)
        finish()
    },
    "clock-dotted" to {
        val size = fitTime(LiveFont.BLACK, w - 30, h * 0.66f)
        layer(cx, cy, size, LiveFont.BLACK, look.accent)
        val step = 8f
        val columns = ((w - 20) / step).toInt()
        val rows = ((h - 24) / step).toInt()
        val left = cx - (columns - 1) * step / 2
        val top = cy - (rows - 1) * step / 2
        cover(left - step, top - step, (columns + 1) * step, (rows + 1) * step) {
            box(0f, 0f, w, h, CARD, 0f)
            for (r in 0 until rows) for (c in 0 until columns) {
                dot(left + c * step, top + r * step, 3.1f, HOLE)
                dot(left + c * step, top + r * step, 3.1f, look.track)
            }
        }
        finish()
    },
    "clock-glass" to {
        // Bright shapes behind, so there is something for the glass to bend.
        val warm = mix(look.accent, 0xFFFF5D8F.toInt(), 0.75f)
        val cool = mix(look.accent, 0xFF3D5BFF.toInt(), 0.60f)
        gradient(0f, 0f, w, h, cool, mix(cool, INK, 0.45f))
        glow(w * 0.18f, h * 0.95f, h * 0.95f, warm)
        glow(w * 0.80f, h * 0.05f, h * 0.90f, look.accent)
        dot(w * 0.66f, h * 0.72f, h * 0.20f, mix(warm, WHITE, 0.25f))
        val size = fitTime(LiveFont.BLACK, w - 36, h * 0.62f)
        layer(cx + 3, cy + 5, size, LiveFont.BLACK, 0x38000000)
        layer(cx - 1.3f, cy - 1.6f, size, LiveFont.BLACK, WHITE)
        layer(cx + 1.1f, cy + 1.4f, size, LiveFont.BLACK, 0xB3FFFFFF.toInt())
        bands(cx, cy, size, LiveFont.BLACK, 16) { t ->
            // Brightest at the lower edge, where light gathers in a thick piece of glass.
            mix(mix(look.accent, cool, 0.35f + 0.3f * t), WHITE, if (t < 0.5f) 0.42f - 0.5f * t else 0.17f + 0.75f * (t - 0.5f))
        }
        // The shapes once more, faintly: they only show on the digits, as if seen through them.
        cover {
            dot(w * 0.66f, h * 0.72f, h * 0.20f, alpha(mix(warm, WHITE, 0.25f), 0.42f))
            glow(w * 0.18f, h * 0.95f, h * 0.95f, alpha(warm, 0.45f))
        }
        finish()
    },
    "clock-neon" to {
        val tube = mix(look.accent, WHITE, 0.72f)
        gradient(0f, 0f, w, h, 0xFF0B0710.toInt(), 0xFF150B1C.toInt())
        glow(cx, cy, w * 0.52f, alpha(look.accent, 0.34f))
        for ((width, strength) in listOf(12f to 0.10f, 7f to 0.22f, 3.6f to 1f)) boxOutline(18f, 18f, w - 36, h - 36, alpha(if (width < 4) tube else look.accent, strength), 26f, width)
        val size = fitTime(LiveFont.LIGHT, w - 84, h * 0.48f)
        for ((reach, strength) in listOf(5.5f to 0.13f, 3f to 0.22f, 1.4f to 0.75f)) edge(cx, cy, size, LiveFont.LIGHT, reach, alpha(look.accent, strength), 6)
        layer(cx, cy, size, LiveFont.LIGHT, 0xFFFFF7FB.toInt())
        finish()
    },
    "clock-glitch" to {
        val size = fitTime(LiveFont.CONDENSED, w - 60, h * 0.62f)
        val slips = listOf(0f, -5f, 0f, 8f, 2f, -3f)
        val top = cy - size * 0.38f
        val step = size * 0.76f / slips.size
        slips.forEachIndexed { i, slip ->
            val cut = RectF(0f, if (i == 0) 0f else top + i * step, w, if (i == slips.lastIndex) h else top + (i + 1) * step)
            layer(cx + slip - 3.5f, cy, size, LiveFont.CONDENSED, 0xFF22E0FF.toInt(), cut)
            layer(cx + slip + 3.5f, cy, size, LiveFont.CONDENSED, 0xFFFF2E63.toInt(), cut)
            layer(cx + slip, cy, size, LiveFont.CONDENSED, look.text, cut)
        }
        val random = Random(4)
        repeat(9) { i ->
            box(random.nextFloat() * (w - 70), 10 + random.nextFloat() * (h - 24), 12 + random.nextFloat() * 56, 2.5f + random.nextInt(3), if (i % 3 == 0) 0xFFFF2E63.toInt() else if (i % 3 == 1) 0xFF22E0FF.toInt() else look.track, 0f)
        }
        cover(0f, cy - size * 0.5f, w, size) { for (i in listOf(1, 3, 4)) stroke(0f, top + i * step, w, top + i * step, CARD, 1.6f, false) }
        finish()
    },
    "clock-chrome" to {
        val floor = h * 0.70f
        gradient(0f, 0f, w, floor, 0xFF0B0B2B.toInt(), mix(0xFF2A1159.toInt(), look.accent, 0.35f))
        gradient(0f, floor, w, h - floor, 0xFF0A0620.toInt(), 0xFF1A0B3D.toInt())
        for (i in -9..9) stroke(cx + i * 15, floor, cx + i * 62, h, alpha(look.accent, 0.55f), 1.3f)
        for (y in listOf(0.05f, 0.18f, 0.40f, 0.72f)) stroke(0f, floor + (h - floor) * y, w, floor + (h - floor) * y, alpha(look.accent, 0.55f), 1.3f)
        val size = fitTime(LiveFont.BLACK, w - 40, h * 0.58f)
        val y = h * 0.46f
        edge(cx, y, size, LiveFont.BLACK, 2.6f, 0xFF120A2E.toInt())
        layer(cx, y - 1.4f, size, LiveFont.BLACK, WHITE)
        bands(cx, y, size, LiveFont.BLACK, 14) { t ->
            // Sky above, a dark horizon in the middle and ground below, as polished metal shows it.
            if (t < 0.5f) mix(0xFF2F6BD8.toInt(), 0xFFEAF6FF.toInt(), t * 2) else mix(0xFF2B1B3F.toInt(), mix(look.accent, 0xFFFFE3C2.toInt(), 0.6f), (t - 0.5f) * 2)
        }
        cover(0f, y - size * 0.4f, w, size * 0.5f) {
            val (sx, sy) = cx + size * 0.98f to y - size * 0.27f
            glow(sx, sy, 16f, 0xCCFFFFFF.toInt())
            stroke(sx - 17, sy, sx + 17, sy, WHITE, 1.4f)
            stroke(sx, sy - 17, sx, sy + 17, WHITE, 1.4f)
        }
        finish()
    },
    "clock-sunset" to {
        val size = fitTime(LiveFont.BROAD, w - 28, h * 0.66f)
        val count = 9
        bands(cx, cy, size, LiveFont.BROAD, count, { i -> size * 0.80f / count * (0.06f + i * 0.075f) }) { t -> mix(0xFFFFD54A.toInt(), look.accent, t) }
        finish()
    },
    "clock-outline" to {
        val size = fitTime(LiveFont.BLACK, w - 40, h * 0.66f)
        edge(cx, cy, size, LiveFont.BLACK, 2.4f, look.text, 12)
        bands(cx, cy, size, LiveFont.BLACK, 6) { t -> mix(look.top, look.bottom, 0.5f + (t - 0.5f) * size * 0.8f / h) }
        finish()
    },
    "clock-solid" to {
        val size = fitTime(LiveFont.BLACK, w - 60, h * 0.58f)
        val depth = 12
        val side = mix(look.accent, INK, 0.45f)
        for (i in depth downTo 1) layer(cx - 8 + i * 1.5f, cy - 8 + i * 1.5f, size, LiveFont.BLACK, if (i == depth) mix(side, INK, 0.4f) else side)
        layer(cx - 8, cy - 8, size, LiveFont.BLACK, look.accent)
        finish()
    },
    "clock-water" to {
        val shore = h * 0.54f
        val size = fitTime(LiveFont.BLACK, w - 40, h * 0.42f)
        val digits = size * 0.36f
        layer(cx, shore - digits - 3, size, LiveFont.BLACK, look.text)
        layer(cx, shore + digits + 5, size, LiveFont.MIRROR, look.accent(0.65f), RectF(0f, shore, w, h))
        stroke(0f, shore + 1, w, shore + 1, look.accent(0.5f), 1.2f)
        cover(0f, shore + 2, w, h - shore - 2) {
            // Ripples that widen towards the front break the reflection up.
            var y = shore + 8
            var i = 0
            while (y < h) {
                val lift = i * 0.35f
                val points = List(33) { p -> w * p / 32f to y + sin(p * 0.9f + i * 2f) * (1f + lift) }
                curve(points, CARD, 1.4f + i * 0.75f)
                y += 7.5f + i * 0.5f
                i++
            }
        }
        finish()
    },
    "clock-film" to { data ->
        // A wide shot between black bars, with the time as the title.
        val bar = h * 0.13f
        val sky = mix(0xFF101B2E.toInt(), look.accent, 0.12f)
        gradient(0f, 0f, w, h, sky, mix(sky, look.accent, 0.75f))
        glow(w * 0.5f, h * 0.74f, h * 0.62f, alpha(mix(look.accent, WHITE, 0.5f), 0.75f))
        for ((layer, shade) in listOf(0.35f, 0.62f, 0.88f).withIndex()) path(mix(mix(sky, look.accent, 0.5f), 0xFF05070C.toInt(), shade)) {
            val random = Random(layer * 5 + 3)
            moveTo(0f, h)
            for (i in 0..12) lineTo(w * i / 12f, h * (0.75f + layer * 0.055f) + (random.nextFloat() - 0.5f) * h * 0.09f)
            lineTo(w, h)
            close()
        }
        box(0f, 0f, w, bar, 0xFF000000.toInt(), 0f)
        box(0f, h - bar, w, bar, 0xFF000000.toInt(), 0f)
        val size = fitTime(LiveFont.TITLE, w - 76, h * 0.32f)
        // Before Android 15, all of the space between letters came after each one.
        val lean = if (Build.VERSION.SDK_INT < 35) size * LiveFont.TITLE.spacing / 2 else 0f
        layer(cx + lean, h * 0.38f, size, LiveFont.TITLE, WHITE)
        spaced(data.now.say("EEEE, d MMMM"), cx, h * 0.65f, 11f, 0xE6FFFFFF.toInt(), w - 80, 0.55f)
        finish()
    },
    "clock-crt" to {
        val screen = mix(0xFF020603.toInt(), look.accent, 0.10f)
        box(0f, 0f, w, h, mix(INK, WHITE, 0.10f), 0f)
        box(9f, 9f, w - 18, h - 18, screen, 24f)
        val beam = look.vivid
        glow(cx, cy, h * 0.5f - 9, alpha(beam, 0.16f))
        val size = fitTime(LiveFont.MONO, w - 60, h * 0.56f)
        for (dx in listOf(-1.6f, 1.6f)) layer(cx + dx, cy, size, LiveFont.MONO, alpha(beam, 0.45f))
        layer(cx, cy, size, LiveFont.MONO, mix(beam, WHITE, 0.35f))
        cover(9f, 9f, w - 18, h - 18) {
            canvas.clipPath(android.graphics.Path().apply { addRoundRect(9f, 9f, w - 9, h - 9, 24f, 24f, android.graphics.Path.Direction.CW) })
            var y = 14f
            while (y < h - 12) {
                stroke(9f, y, w - 9, y, alpha(screen, 0.80f), 1.7f, false)
                y += 4f
            }
            box(9f, h * 0.24f, w - 18, h * 0.13f, 0x12FFFFFF, 0f)
        }
        finish()
    },
    "clock-torn" to { data ->
        // Paper ripped away across the middle, with the time underneath.
        val paper = if (look.text == WHITE) 0xFFF3EEE2.toInt() else look.accent
        val random = Random(11)
        val upper = jagged(-6f to h * 0.27f, w + 6 to h * 0.17f, 34, 9f, random)
        val lower = jagged(w + 6 to h * 0.76f, -6f to h * 0.84f, 34, 9f, random)
        val size = fitTime(LiveFont.BLACK, w - 24, h * 0.72f)
        layer(cx, cy, size, LiveFont.BLACK, look.accent.takeIf { paper != look.accent } ?: look.text)
        cover {
            for ((edge, rim, y) in listOf(Triple(upper, 5f, 0f), Triple(lower, -5f, h))) {
                for ((shift, color) in listOf(rim to mix(paper, INK, 0.22f), 0f to paper)) path(color) {
                    moveTo(edge.first().first, y)
                    edge.forEach { (px, py) -> lineTo(px, py + shift) }
                    lineTo(edge.last().first, y)
                    close()
                }
            }
            val ink = if (paper == look.accent) look.onAccent else INK
            text(data.now.say("EEEE"), M, h - 11, 13f, ink)
            text(data.now.say("d MMMM"), w - M, h - 11, 13f, ink, align = Align.RIGHT)
        }
        finish()
    },
    "clock-two-tone" to {
        // The card changes colour halfway, and the digits change with it.
        val edge = cx
        box(edge, 0f, w - edge, h, look.accent, 0f)
        val size = fitTime(LiveFont.BLACK, w - 32, h * 0.66f)
        layer(cx, cy, size, LiveFont.BLACK, look.accent, RectF(0f, 0f, edge, h))
        layer(cx, cy, size, LiveFont.BLACK, look.onAccent, RectF(edge, 0f, w, h))
        finish()
    },
    "clock-blinds" to {
        // Evening light through slats, falling across the digits at a slant.
        val size = fitTime(LiveFont.CONDENSED, w - 44, h * 0.74f)
        glow(w * 0.75f, h * 0.2f, w * 0.6f, look.accent(0.30f))
        layer(cx, cy, size, LiveFont.CONDENSED, look.accent(0.30f))
        val slope = h * 0.34f
        layer(cx, cy, size, LiveFont.CONDENSED, mix(look.accent, look.text, 0.35f))
        cover {
            var y = -slope
            while (y < h + slope) {
                stroke(-4f, y + slope, w + 4, y, CARD, 7.5f, false)
                stroke(-4f, y + slope, w + 4, y, look.accent(0.16f), 7.5f, false)
                y += 16f
            }
        }
        finish()
    },
    "clock-chalk" to { data ->
        val board = 0xFF22332C.toInt()
        val chalk = 0xFFF1EFE6.toInt()
        box(0f, 0f, w, h, 0xFF8A6242.toInt(), 0f)
        box(8f, 8f, w - 16, h - 16, board, 20f)
        val random = Random(2)
        repeat(5) { stroke(random.nextFloat() * w * 0.6f + 20, 26 + random.nextFloat() * (h - 60), random.nextFloat() * w * 0.4f + w * 0.55f, 26 + random.nextFloat() * (h - 60), 0x0CFFFFFF, 24f) }
        val size = fitTime(LiveFont.HAND, w - 72, h * 0.50f)
        val y = cy - 9
        for ((dx, dy) in listOf(-1.1f to 0.5f, 1.1f to -0.4f, 0f to 0f)) layer(cx + dx, y + dy, size, LiveFont.HAND, chalk)
        text(data.now.say("EEEE, d MMMM"), cx, h - 26, 15f, look.vivid, 500, Align.CENTER, w - 60)
        cover(24f, y - size * 0.55f, w - 48, size * 1.1f) {
            // Specks of board show through where the chalk skipped.
            repeat(620) { dot(24 + random.nextFloat() * (w - 48), y + (random.nextFloat() - 0.5f) * size * 1.05f, 0.5f + random.nextFloat() * 1.0f, board) }
            repeat(26) {
                val x = 24 + random.nextFloat() * (w - 60)
                val top = y + (random.nextFloat() - 0.5f) * size
                stroke(x, top, x + 22, top - 7, alpha(board, 0.7f), 1f)
            }
        }
        finish()
    },
    "clock-typewriter" to { data ->
        val paper = 0xFFF1EADB.toInt()
        box(0f, 0f, w, h, paper, 0f)
        for (i in 0 until 7) dot(13f, h * (i + 0.5f) / 7, 4.2f, mix(paper, INK, 0.82f))
        stroke(26f, 0f, 26f, h, 0x2E000000, 1f)
        val middle = (w + 26) / 2
        val size = fitTime(LiveFont.TYPED, w - 74, h * 0.52f)
        layer(middle + 1.6f, cy + 1f, size, LiveFont.TYPED, alpha(look.accent.takeIf { look.text == WHITE } ?: INK, 0.55f))
        for (dx in listOf(-0.7f, 0f, 0.7f)) layer(middle + dx, cy, size, LiveFont.TYPED, 0xFF23211E.toInt())
        text("${data.now.dayOfYear} / ${data.now.toLocalDate().lengthOfYear()}", w - M, 28f, 13f, 0xFF6B655A.toInt(), 500, Align.RIGHT)
        text(data.now.say("EEEE d MMMM yyyy"), 40f, h - 17, 14f, 0xFF4A463E.toInt(), 500, max = w - 56)
        finish()
    },
    "clock-fog" to { data ->
        val size = fitTime(LiveFont.BLACK, w - 28, h * 0.66f)
        layer(cx, cy - 4, size, LiveFont.BLACK, look.text)
        val haze = mix(mix(look.top, look.bottom, 0.7f), look.accent, 0.22f)
        cover {
            val random = Random(9)
            // Thick at the bottom and thinning out as it rises.
            repeat(26) {
                val x = random.nextFloat() * w
                val y = h * (0.62f + random.nextFloat() * 0.5f)
                glow(x, y, h * (0.24f + random.nextFloat() * 0.26f), alpha(haze, 0.50f))
            }
            gradient(0f, h * 0.55f, w, h * 0.45f, alpha(haze, 0f), haze)
            text(data.now.say("EEEE, d MMMM"), cx, h - 16, 15f, align = Align.CENTER, max = w - 32)
        }
        finish()
    },
    "clock-script" to { data ->
        val size = fitTime(LiveFont.SCRIPT, w - 70, h * 0.60f)
        layer(cx, cy - 8, size, LiveFont.SCRIPT, look.text)
        val y = cy + size * 0.38f
        outline(look.accent, 4f) {
            moveTo(w * 0.16f, y + 5)
            cubicTo(w * 0.40f, y - 13, w * 0.62f, y + 17, w * 0.86f, y - 7)
            cubicTo(w * 0.93f, y - 14, w * 0.88f, y - 21, w * 0.83f, y - 13)
        }
        text(data.now.say("EEEE"), cx, h - 14, 15f, look.muted, 500, Align.CENTER)
        finish()
    },
    "clock-leader" to { data ->
        // The countdown before a film: crossed lines, two rings and a sweeping hand frozen at the minute.
        val paper = 0xFFD9D2C3.toInt()
        val ink = 0xFF2A2723.toInt()
        box(0f, 0f, w, h, paper, 0f)
        wedge(cx, cy, w + h, 0f, max(4f, data.now.toLocalTime().dayFraction * 360f), mix(paper, look.accent, 0.42f))
        stroke(0f, cy, w, cy, ink, 1.6f)
        stroke(cx, 0f, cx, h, ink, 1.6f)
        val r = min(w, h) / 2
        dot(cx, cy, r * 0.70f, alpha(paper, 0.55f))
        circle(cx, cy, r * 0.84f, ink, 2.6f)
        circle(cx, cy, r * 0.70f, ink, 2.6f)
        layer(cx, cy, fitTime(LiveFont.BLACK, r * 1.22f, r), LiveFont.BLACK, ink)
        finish()
    },
    "clock-tall" to {
        val width = (w - 30) / 2
        val size = fitTime(LiveFont.TALL, width, h * 0.86f, "00")
        layer(8 + width / 2 + 3, cy, size, LiveFont.TALL, look.text, format24 = "HH", format12 = "hh")
        layer(w - 8 - width / 2 - 3, cy, size, LiveFont.TALL, look.accent, format24 = "mm", format12 = "mm")
        finish()
    },
    "clock-halftone" to {
        val size = min(fitTime(LiveFont.BLACK, w - 20, h * 0.46f, "00"), h * 0.54f)
        for ((i, format) in listOf("HH" to "hh", "mm" to "mm").withIndex()) layer(cx, h * (0.285f + i * 0.43f), size, LiveFont.BLACK, look.accent, format24 = format.first, format12 = format.second)
        cover(6f, 6f, w - 12, h - 12) {
            // Printed dots that shrink from solid at the top to specks at the bottom.
            box(0f, 0f, w, h, CARD, 0f)
            val step = 7f
            var row = 0
            var y = 6f
            while (y < h) {
                val radius = 5.4f - 3.9f * (y / h)
                var x = if (row % 2 == 0) 4f else 4f + step / 2
                while (x < w) {
                    dot(x, y, radius, HOLE)
                    x += step
                }
                y += step * 0.87f
                row++
            }
        }
        finish()
    },
    "clock-stencil" to {
        val crate = mix(look.accent, INK, 0.12f)
        box(0f, 0f, w, h, crate, 0f)
        for (i in 1..3) stroke(0f, h * i / 4, w, h * i / 4, 0x26000000, 2f)
        for (x in listOf(13f, w - 13)) for (y in listOf(13f, h - 13)) dot(x, y, 3f, 0x4D000000)
        val size = fitTime(LiveFont.BLACK, w - 44, h * 0.34f, "00")
        val rows = listOf(h * 0.30f, h * 0.70f)
        for ((i, y) in rows.withIndex()) layer(cx, y, size, LiveFont.BLACK, INK, format24 = if (i == 0) "HH" else "mm", format12 = if (i == 0) "hh" else "mm")
        // One bridge through the middle of each digit holds a stencil together.
        val digit = timeWidth(LiveFont.BLACK, size, "0") / 2
        cover(8f, 8f, w - 16, h - 16) {
            for (y in rows) for (x in listOf(cx - digit, cx + digit)) stroke(x, y - size * 0.45f, x, y + size * 0.45f, crate, size * 0.055f, false)
        }
        finish()
    },
    "clock-window" to {
        // The digits are holes in the card, with coloured stripes behind.
        val hues = listOf(0xFFFF5D5D, 0xFFFF9F1C, 0xFFFFD54A, 0xFF7CF29A, 0xFF5BC0FF, 0xFFB69CFF).map(Long::toInt)
        box(10f, 10f, w - 20, h - 20, look.text, 20f)
        val size = fitTime(LiveFont.BLACK, w - 40, h * 0.36f, "00")
        for ((row, y) in listOf(h * 0.31f, h * 0.69f).withIndex()) {
            val step = (w - 36) / hues.size
            hues.forEachIndexed { i, hue ->
                layer(cx, y, size, LiveFont.BLACK, mix(hue, INK, if (look.text == WHITE) 0.22f else 0f), RectF(if (i == 0) 0f else 18 + i * step, 0f, if (i == hues.lastIndex) w else 18 + (i + 1) * step, h), if (row == 0) "HH" else "mm", if (row == 0) "hh" else "mm")
            }
        }
        finish()
    },
    "clock-gold" to { data ->
        // Rays and gold leaf from an old picture house.
        val gold = mix(look.accent, 0xFFFFD36B.toInt(), 0.5f)
        box(0f, 0f, w, h, 0xFF100C08.toInt(), 0f)
        for (i in 0 until 24) if (i % 2 == 0) wedge(cx, h * 1.02f, h * 1.6f, -90f + i * 7.5f, 7.5f, alpha(gold, 0.13f))
        boxOutline(8f, 8f, w - 16, h - 16, gold, 18f, 1.6f)
        boxOutline(12f, 12f, w - 24, h - 24, alpha(gold, 0.5f), 15f, 1f)
        val size = fitTime(LiveFont.ITALIC, w - 36, h * 0.4f)
        val y = cy - 2
        layer(cx + 1.5f, y + 2.5f, size, LiveFont.ITALIC, 0xFF3B2508.toInt())
        bands(cx, y, size, LiveFont.ITALIC, 9) { t -> if (t < 0.5f) mix(0xFFFFF6D8.toInt(), gold, t * 2) else mix(mix(gold, 0xFF6B3F0E.toInt(), 0.62f), 0xFFFFE9AE.toInt(), (t - 0.5f) * 2) }
        spaced(data.now.say("EEEE"), cx, h * 0.24f, 10f, gold, w - 50)
        spaced(data.now.say("d MMMM"), cx, h * 0.82f, 10f, gold, w - 50)
        finish()
    },
    "clock-echo" to {
        val rows = 5
        val size = min(fitTime(LiveFont.BLACK, w - 28, h), h / rows * 1.18f)
        val step = (h - 20) / rows
        for (i in 0 until rows) {
            val y = 10 + step * (i + 0.5f)
            if (i == 2) layer(cx, y, size, LiveFont.BLACK, look.accent) else layer(cx, y, size, LiveFont.BLACK, alpha(look.text, if (i == 1 || i == 3) 0.38f else 0.15f))
        }
        finish()
    },
    "clock-drops" to { data ->
        // Tall glass digits behind a wet window.
        val cool = mix(look.accent, 0xFF2B4BD8.toInt(), 0.5f)
        gradient(0f, 0f, w, h, mix(cool, INK, 0.2f), mix(cool, INK, 0.70f))
        glow(w * 0.80f, h * 0.18f, h * 0.55f, alpha(mix(look.accent, 0xFFFF9F6B.toInt(), 0.7f), 0.9f))
        glow(w * 0.12f, h * 0.82f, h * 0.55f, alpha(look.accent, 0.8f))
        val size = min(fitTime(LiveFont.BLACK, w - 60, h * 0.36f, "00"), h * 0.50f)
        for ((i, format) in listOf("HH" to "hh", "mm" to "mm").withIndex()) {
            val y = h * (0.29f + i * 0.40f)
            layer(cx - 1.4f, y - 1.8f, size, LiveFont.BLACK, 0xE6FFFFFF.toInt(), format24 = format.first, format12 = format.second)
            layer(cx + 1.4f, y + 1.8f, size, LiveFont.BLACK, 0x59000000, format24 = format.first, format12 = format.second)
            for (band in 0 until 8) {
                val top = y - size * 0.4f
                val step = size * 0.1f
                layer(cx, y, size, LiveFont.BLACK, mix(mix(cool, look.accent, band / 7f), WHITE, 0.30f + 0.05f * band), RectF(0f, if (band == 0) 0f else top + band * step, w, if (band == 7) h else top + (band + 1) * step), format.first, format.second)
            }
        }
        cover {
            val random = Random(21)
            repeat(54) {
                val r = 1.6f + random.nextFloat() * random.nextFloat() * 9
                val x = random.nextFloat() * w
                val y = random.nextFloat() * (h - 46)
                if (r > 6.5f) box(x - r * 0.35f, y - r * 6, r * 0.7f, r * 6, 0x1FFFFFFF, r)
                dot(x + 0.6f, y + 1.2f, r, 0x40000000)
                dot(x, y, r, mix(cool, WHITE, 0.45f))
                dot(x + r * 0.1f, y + r * 0.22f, r * 0.72f, mix(cool, WHITE, 0.68f))
                dot(x - r * 0.35f, y - r * 0.4f, r * 0.24f, WHITE)
            }
        }
        text(data.now.say("EEEE, d MMMM"), cx, h - 18, 16f, WHITE, align = Align.CENTER, max = w - 40)
        finish()
    },
    "clock-tilted" to { data ->
        // A gig poster pasted on at an angle.
        canvas.save()
        canvas.rotate(LiveFont.TILTED.turn, cx, cy)
        box(-w, cy - h * 0.23f, w * 3, h * 0.46f, look.accent, 0f)
        for ((y, sign) in listOf(cy - h * 0.31f to -1, cy + h * 0.31f to 1)) {
            val word = data.now.say(if (sign < 0) "EEEE" else "d MMMM").uppercase()
            val size = h * 0.075f
            val step = width(word, size, 800) + size * 0.8f
            var x = cx - step * 3 + sign * step * 0.25f
            while (x < w * 1.5f) {
                middle(word, x, y, size, if (sign < 0) look.text else look.muted, 800, Align.LEFT, Float.MAX_VALUE)
                x += step
            }
        }
        canvas.restore()
        val size = fitTime(LiveFont.TILTED, w - 26, h * 0.34f)
        layer(cx + 4, cy + 5, size, LiveFont.TILTED, mix(look.accent, INK, 0.35f))
        layer(cx, cy, size, LiveFont.TILTED, look.onAccent)
        finish()
    },
    "clock-mosaic" to {
        val size = min(fitTime(LiveFont.BLACK, w - 24, h * 0.42f, "00"), h * 0.58f)
        for ((i, format) in listOf("HH" to "hh", "mm" to "mm").withIndex()) {
            val y = h * (0.275f + i * 0.45f)
            for (band in 0 until 5) {
                val top = y - size * 0.4f
                val step = size * 0.16f
                layer(cx, y, size, LiveFont.BLACK, mix(if (i == 0) look.text else look.accent, if (i == 0) look.accent else look.text, band * 0.10f), RectF(0f, if (band == 0) 0f else top + band * step, w, if (band == 4) h else top + (band + 1) * step), format.first, format.second)
            }
        }
        cover(8f, 8f, w - 16, h - 16) {
            // Square tiles with grout between, a few of them missing.
            val step = 12f
            val random = Random(5)
            var y = 8f
            while (y < h) {
                stroke(0f, y, w, y, CARD, 2.4f, false)
                var x = 8f
                while (x < w) {
                    if (random.nextInt(13) == 0) box(x, y, step, step, CARD, 0f) else if (random.nextInt(4) == 0) box(x, y, step, step, alpha(mix(look.top, look.bottom, y / h), 0.25f), 0f)
                    x += step
                }
                y += step
            }
            var x = 8f
            while (x < w) {
                stroke(x, 0f, x, h, CARD, 2.4f, false)
                x += step
            }
        }
        finish()
    },
    "clock-broad" to {
        val size = fitTime(LiveFont.BROAD, w - 34, h * 0.80f)
        layer(cx, cy, size, LiveFont.BROAD, look.text)
        // Three racing stripes run through the digits.
        cover(0f, cy - 12, w, 24f) {
            for (i in -1..1) stroke(0f, cy + i * 8, w, cy + i * 8, CARD, 4f, false)
            for (i in -1..1) stroke(0f, cy + i * 8, w, cy + i * 8, look.accent, 1.8f, false)
        }
        finish()
    },
    "clock-tide" to { data ->
        // Colour rises through the digits as the day goes by.
        val size = fitTime(LiveFont.BROAD, w - 40, h * 0.62f)
        val width = timeWidth(LiveFont.BROAD, size)
        val digits = size * 0.37f
        val passed = data.now.toLocalTime().dayFraction
        val split = cx + width * (passed - 0.5f)
        layer(cx, cy, size, LiveFont.BROAD, look.accent, RectF(0f, 0f, split, h))
        layer(cx, cy, size, LiveFont.BROAD, mix(look.bottom, look.text, 0.28f), RectF(split, 0f, w, h))
        path(look.accent) {
            moveTo(split - 4, cy - digits - 9)
            lineTo(split + 4, cy - digits - 9)
            lineTo(split, cy - digits - 4)
            close()
        }
        stroke(split, cy - digits - 4, split, cy + digits + 6, look.accent, 1.5f)
        finish()
    },
)

package com.widgetzy.engine.layouts

import android.os.SystemClock
import com.widgetzy.data.Action
import com.widgetzy.data.Action.Kind
import com.widgetzy.data.Music
import com.widgetzy.data.WidgetData
import com.widgetzy.engine.Align
import com.widgetzy.engine.Frame
import kotlin.math.min

internal fun music(command: String) = Action(Kind.MUSIC, command)

internal val WidgetData.song: Music get() = music!!

/** Album art, or a plain tile with a note when the player offers none. */
internal fun Frame.cover(song: Music, x: Float, y: Float, width: Float, height: Float, radius: Float) {
    if (song.art != null) {
        image(song.art!!, x, y, width, height, radius)
    } else {
        box(x, y, width, height, look.panel, radius)
        icon("music", x + width / 2, y + height / 2, min(width, height) * 0.4f, look.accent)
    }
}

internal fun Frame.toggle(song: Music, x: Float, y: Float, radius: Float, fill: Int = look.accent, color: Int = look.onAccent) =
    button(x, y, radius, if (song.playing) "pause" else "play", music("toggle"), if (song.playing) "Pause" else "Play", fill, color, true)

internal fun Frame.skip(x: Float, y: Float, radius: Float, forward: Boolean, fill: Int = look.panel, color: Int = look.text) = button(
    x, y, radius, if (forward) "skip-forward" else "skip-back", music(if (forward) "next" else "previous"),
    if (forward) "Next song" else "Previous song", fill, color, true,
)

internal fun Frame.open() = tapAll(Action(Kind.PLAYER), "Open player")

internal fun time(milliseconds: Long?): String = milliseconds?.let { "%d:%02d".format(it / 60_000, it / 1000 % 60) } ?: "–:––"

/** Counts up from the current position while playing, and stands still when paused. */
internal fun Frame.elapsed(song: Music, x: Float, y: Float, width: Float, height: Float, size: Float, color: Int, align: Align) {
    val position = song.position
    if (position == null) {
        middle("–:––", if (align == Align.LEFT) x else x + width / 2, y + height / 2, size, color, align = align)
    } else {
        counter(x, y, width, height, size, SystemClock.elapsedRealtime() - position, song.playing, color = color, align = align)
    }
}

internal val MUSIC: Map<String, Layout> = mapOf(
    "music-cover" to {
        val song = it.song
        cover(song, 0f, 0f, w, h, 0f)
        gradient(0f, h * 0.45f, w, h * 0.55f, 0x00000000, 0xE6000000.toInt())
        text(song.title, M, h - 34, 17f, WHITE, 700, max = w - M * 2 - 38)
        text(song.artist, M, h - 16, 14f, 0xFFD0D0D4.toInt(), 500, max = w - M * 2 - 38)
        open()
        toggle(song, w - 34, h - 32, 18f)
    },
    "music-record" to {
        val song = it.song
        val r = min(w, h) / 2 - 8
        dot(cx, cy, r, if (look.text == WHITE) 0xFF1B1B1E.toInt() else 0xFF161618.toInt())
        for (i in 0..5) circle(cx, cy, r * (0.92f - i * 0.075f), 0x1FFFFFFF, 1.2f)
        // The groove already played.
        arc(cx, cy, r * 0.73f, 0f, 360 * song.progress, look.accent, r * 0.13f, false)
        canvas.save()
        canvas.translate(cx - r * 0.44f, cy - r * 0.44f)
        val side = r * 0.88f
        if (song.art != null) image(song.art!!, 0f, 0f, side, side, side / 2) else dot(side / 2, side / 2, side / 2, look.accent)
        canvas.restore()
        dot(cx, cy, 5f, look.top)
        tapAll(music("toggle"), if (song.playing) "Pause" else "Play")
    },
    "music-bar" to {
        val song = it.song
        cover(song, 10f, 10f, h - 20, h - 20, 14f)
        val left = h + 4
        text(song.title, left, cy - 3, 16f, max = w - left - 128)
        text(song.artist, left, cy + 16, 14f, look.muted, 500, max = w - left - 128)
        open()
        skip(w - 108, cy, 17f, false)
        toggle(song, w - 67, cy, 19f)
        skip(w - 26, cy, 17f, true)
    },
    "music-ticks" to {
        val song = it.song
        text(song.title, M, 36f, 21f, max = w - M * 2)
        text(song.artist, M, 57f, 15f, look.muted, 500, max = w - M * 2)
        val step = (w - M * 2) / 48
        val reached = (song.progress * 48).toInt()
        for (i in 0 until 48) {
            val x = M + step * (i + 0.5f)
            val half = if (i == reached) 12f else 7f
            stroke(x, 81 - half, x, 81 + half, if (i <= reached) look.accent else look.track, 3f)
        }
        val y = h - 32
        elapsed(song, M, y - 16, 64f, 32f, 16f, look.muted, Align.LEFT)
        middle(time(song.duration), w - M, y, 16f, look.muted, 500, Align.RIGHT)
        open()
        skip(cx - 52, y, 18f, false)
        toggle(song, cx, y, 21f)
        skip(cx + 52, y, 18f, true)
    },
    "music-full" to {
        val song = it.song
        val art = h * 0.58f
        cover(song, 0f, 0f, w, art, 0f)
        gradient(0f, art * 0.45f, w, art * 0.56f, look.top and 0xFFFFFF, mix(look.top, look.bottom, 0.58f))
        text(song.title, 20f, art + 4, 26f, weight = 700, max = w - 40)
        text(listOf(song.artist, song.album).filter { part -> part.isNotBlank() }.joinToString(" – "), 20f, art + 26, 15f, look.muted, 500, max = w - 40)
        val y = art + 46
        box(20f, y, w - 40, 7f, look.track, 4f)
        box(20f, y, maxOf(7f, (w - 40) * song.progress), 7f, look.accent, 4f)
        val row = h - 38
        elapsed(song, 20f, row - 16, 64f, 32f, 15f, look.muted, Align.LEFT)
        middle(time(song.duration), w - 20, row, 15f, look.muted, 500, Align.RIGHT)
        open()
        skip(cx - 64, row, 22f, false)
        toggle(song, cx, row, 27f)
        skip(cx + 64, row, 22f, true)
    },
    "music-words" to {
        val song = it.song
        val by = if (song.artist.isBlank()) "" else " by *!${song.artist.clean()}*"
        val from = if (song.album.isBlank() || song.album == song.title) "" else " from *${song.album.clean()}*"
        sentence("${if (song.playing) "Playing" else "Paused on"} *${song.title.clean()}*$by$from")
        tapAll(music("toggle"), if (song.playing) "Pause" else "Play")
    },
    "music-ring" to {
        val song = it.song
        val r = min(w, h) / 2 - 16
        ring(cx, cy, r, 8f, song.progress)
        val inner = r - 11
        cover(song, cx - inner, cy - inner, inner * 2, inner * 2, inner)
        dot(cx, cy, 25f, 0x99000000.toInt())
        icon(if (song.playing) "pause" else "play", cx, cy, 24f, WHITE, true)
        tapAll(music("toggle"), if (song.playing) "Pause" else "Play")
    },
    "music-cassette" to {
        val song = it.song
        box(12f, 12f, w - 24, h - 24, look.panel, 18f)
        box(26f, 24f, w - 52, 34f, look.accent, 8f)
        middle(song.title, cx, 41f, 17f, look.onAccent, max = w - 76)
        val y = 95f
        box(66f, y - 27, w - 132, 54f, look.top, 27f)
        val left = 97f
        val right = w - 97
        // Tape winds from the left reel to the right one.
        dot(left, y, 12 + 12 * (1 - song.progress), look.muted)
        dot(right, y, 12 + 12 * song.progress, look.muted)
        for (x in listOf(left, right)) {
            dot(x, y, 10f, look.top)
            ticks(x, y, 5f, 8f, 6, 2.4f) { look.text }
        }
        stroke(left, y + 25, right, y + 25, look.muted, 1.5f)
        text(song.artist, 28f, h - 21, 13f, look.muted, max = w / 2 - 30)
        text(time(song.duration), w - 28, h - 21, 13f, look.muted, align = Align.RIGHT)
        tap(0f, 0f, w / 3, h, music("previous"), "Previous song")
        tap(w / 3, 0f, w / 3, h, music("toggle"), if (song.playing) "Pause" else "Play")
        tap(w * 2 / 3, 0f, w / 3, h, music("next"), "Next song")
    },
    "music-elapsed" to {
        val song = it.song
        cover(song, 0f, 0f, h, h, 0f)
        val left = h + 14
        elapsed(song, left - 1, 14f, w - left - 10, 66f, min(50f, (w - left - 10) * 0.36f), look.accent, Align.LEFT)
        text(song.title, left, 100f, 17f, max = w - left - 12)
        text(song.artist, left, 119f, 14f, look.muted, 500, max = w - left - 12)
        box(left, h - 25, w - left - M, 6f, look.track, 3f)
        box(left, h - 25, (w - left - M) * song.progress, 6f, look.accent, 3f)
        tapAll(music("toggle"), if (song.playing) "Pause" else "Play")
    },
    "music-volume" to {
        val volume = it.volume!!
        val r = min(w, h) / 2 - 14
        val lit = volume.level * 27f / volume.max
        ticks(cx, cy, r - 11, r, 27, 4f, -130f, 260f) { i -> if (i < lit) look.accent else look.track }
        dot(cx, cy, r - 22, look.panel)
        middle("${volume.level * 100 / volume.max}", cx, cy, 36f)
        icon("minus", cx - 26, h - 20, 20f, look.muted)
        icon("plus", cx + 26, h - 20, 20f, look.muted)
        tap(0f, 0f, w / 2, h, Action(Kind.VOLUME, "-1"), "Quieter")
        tap(w / 2, 0f, w / 2, h, Action(Kind.VOLUME, "1"), "Louder")
    },
)

/** Asterisks mark emphasis in sentences, so they can't come from a title. */
internal fun String.clean() = replace("*", "").trim().removePrefix("!")

internal const val WHITE = -1

internal fun mix(a: Int, b: Int, amount: Float) = androidx.core.graphics.ColorUtils.blendARGB(a, b, amount)

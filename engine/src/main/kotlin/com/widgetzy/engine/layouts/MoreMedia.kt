package com.widgetzy.engine.layouts

import android.graphics.Bitmap
import com.widgetzy.data.Action
import com.widgetzy.data.Action.Kind
import com.widgetzy.engine.Align
import com.widgetzy.engine.Frame
import kotlin.math.min

private fun Frame.seek(seconds: Int, x: Float, y: Float, radius: Float, fill: Int = look.panel) {
    button(x, y, radius, if (seconds < 0) "rewind" else "fast-forward", Action(Kind.SEEK, "$seconds"), if (seconds < 0) "Back ${-seconds} seconds" else "Forward $seconds seconds", fill, look.text, true)
}

internal val MORE_MUSIC: Map<String, Layout> = mapOf(
    "music-title" to {
        val song = it.song
        // The title is the picture.
        val words = song.title
        val size = if (words.length <= 10) 58f else if (words.length <= 22) 48f else 36f
        val end = wrap(words, 18f, 60f, w - 34, size, if (size > 40) 3 else 4, look.text, 800, 1.04f)
        text(song.artist, 18f, min(end + 30, h - 88), 19f, look.accent, max = w - 36)
        open()
        val y = h - 40
        toggle(song, 46f, y, 27f)
        skip(105f, y, 22f, true)
        middle(time(song.duration), w - 20, y, 17f, look.muted, 600, Align.RIGHT)
    },
    "music-mini" to {
        val song = it.song
        // Four quarters: cover, play, back and forward.
        val side = (w - 26) / 2
        val tall = (h - 26) / 2
        cover(song, 10f, 10f, side, tall, 20f)
        val cells = listOf(Triple(16 + side, 10f, "toggle"), Triple(10f, 16 + tall, "previous"), Triple(16 + side, 16 + tall, "next"))
        for ((x, y, command) in cells) {
            val main = command == "toggle"
            box(x, y, side, tall, if (main) look.accent else look.panel, 20f)
            val icon = if (main) (if (song.playing) "pause" else "play") else if (command == "next") "skip-forward" else "skip-back"
            icon(icon, x + side / 2, y + tall / 2, 26f, if (main) look.onAccent else look.text, true)
        }
        tap(0f, 0f, w / 2, h / 2, Action(Kind.PLAYER), "Open player")
        tap(w / 2, 0f, w / 2, h / 2, music("toggle"), if (song.playing) "Pause" else "Play")
        tap(0f, h / 2, w / 2, h / 2, music("previous"), "Previous song")
        tap(w / 2, h / 2, w / 2, h / 2, music("next"), "Next song")
    },
    "music-side" to {
        val song = it.song
        // Art bleeding off the right edge into the card.
        cover(song, w - h * 1.15f, 0f, h * 1.15f, h, 0f)
        val fade = android.graphics.LinearGradient(w - h * 1.15f, 0f, w - h * 0.25f, 0f, mix(look.top, look.bottom, 0.5f), look.top and 0xFFFFFF, android.graphics.Shader.TileMode.CLAMP)
        canvas.drawRect(w - h * 1.15f - 1, 0f, w, h, android.graphics.Paint().apply { shader = fade })
        val end = wrap(song.title, M, 40f, w * 0.56f, 23f, 2, weight = 700, leading = 1.1f)
        text(song.artist, M, min(end + 22, 88f), 15f, look.muted, max = w * 0.5f)
        open()
        val y = h - 34
        skip(33f, y, 19f, false)
        toggle(song, 82f, y, 23f)
        skip(131f, y, 19f, true)
    },
    "music-arc" to {
        val song = it.song
        val r = min(w, h) / 2 - 16
        arc(cx, cy, r, -135f, 270f, look.track, 9f)
        if (song.progress > 0) arc(cx, cy, r, -135f, 270 * song.progress, look.accent, 9f)
        val (x, y) = polar(cx, cy, r, -135 + 270 * song.progress)
        dot(x, y, 8f, look.text)
        text(song.title, cx, cy - 10, fit(song.title, r * 1.55f, 18f).coerceAtLeast(13f), weight = 700, align = Align.CENTER, max = r * 1.6f)
        text(song.artist, cx, cy + 9, 12.5f, look.muted, 500, Align.CENTER, r * 1.6f)
        icon(if (song.playing) "pause" else "play", cx, cy + 36, 28f, look.accent, true)
        tapAll(music("toggle"), if (song.playing) "Pause ${song.title}" else "Play ${song.title}")
    },
    "music-dots" to {
        val song = it.song
        // The cover as coloured dots, coarse on purpose.
        val rows = 12
        val step = (h - 20) / rows
        val art = song.art
        if (art != null) {
            val small = Bitmap.createScaledBitmap(art, rows, rows, true)
            for (y in 0 until rows) for (x in 0 until rows) dot(10 + step * (x + 0.5f), 10 + step * (y + 0.5f), step * 0.43f, small.getPixel(x, y) or (0xFF shl 24))
        } else {
            for (y in 0 until rows) for (x in 0 until rows) dot(10 + step * (x + 0.5f), 10 + step * (y + 0.5f), step * 0.3f, look.track)
        }
        val left = h + 6
        val end = wrap(song.title, left, 38f, w - left - 12, 19f, 2, weight = 700)
        text(song.artist, left, min(end + 20, 82f), 14f, look.muted, 500, max = w - left - 12)
        open()
        toggle(song, left + 21, h - 34, 21f)
        skip(left + 69, h - 34, 19f, true)
    },
    "music-seek" to {
        val song = it.song
        text(song.title, M, 34f, 19f, weight = 700, max = w - 32)
        text(song.artist, M, 54f, 14f, look.muted, 500, max = w - 32)
        // Ten parts of the song, each a place to jump to.
        val length = song.duration
        val step = (w - 24) / 10
        val at = song.progress * 10
        for (i in 0 until 10) {
            box(12 + step * i + 2, 68f, step - 4, 24f, look.track, 7f)
            val part = (at - i).coerceIn(0f, 1f)
            if (part > 0) box(12 + step * i + 2, 68f, (step - 4) * part, 24f, look.accent, if (part > 0.6f) 7f else 3f)
        }
        val y = h - 31
        elapsed(song, M, y - 16, 60f, 32f, 15f, look.muted, Align.LEFT)
        middle(time(length), w - M, y, 15f, look.muted, 500, Align.RIGHT)
        open()
        if (length != null && song.position != null) {
            for (i in 0 until 10) tap(12 + step * i, 60f, step, 40f, Action(Kind.SEEK, "${(length * i / 10 - song.position!!) / 1000}"), "Go to ${time(length * i / 10)}")
        }
        seek(-10, cx - 50, y, 20f)
        toggle(song, cx, y, 23f)
        seek(10, cx + 50, y, 20f)
    },
    "music-turntable" to {
        val song = it.song
        // A record on a deck, with the arm further in as the song goes on.
        val r = min(w, h - 84) / 2 - 12
        val x = cx - 14
        val y = r + 16
        dot(x, y, r, 0xFF19191C.toInt())
        circle(x, y, r, look.track, 1.5f)
        for (i in 0..7) circle(x, y, r * (0.94f - i * 0.065f), 0x1FFFFFFF, 1.2f)
        val label = r * 0.42f
        if (song.art != null) image(song.art!!, x - label, y - label, label * 2, label * 2, label) else dot(x, y, label, look.accent)
        dot(x, y, 5f, look.top)
        val pivot = w - 32 to 34f
        // From the outer groove to the label.
        val reach = r * (0.90f - 0.40f * song.progress)
        val (tipX, tipY) = polar(x, y, reach, 62f)
        val bend = pivot.first to tipY - 34
        outline(look.text, 5f) {
            moveTo(pivot.first, pivot.second)
            lineTo(bend.first, bend.second)
            lineTo(tipX, tipY)
        }
        dot(pivot.first, pivot.second, 13f, look.accent)
        dot(tipX, tipY, 7f, look.accent)
        val row = h - 38
        text(song.title, 20f, row - 2, 19f, weight = 700, max = w - 196)
        text(song.artist, 20f, row + 18, 14f, look.muted, 500, max = w - 196)
        open()
        skip(w - 144, row, 20f, false)
        toggle(song, w - 90, row, 25f)
        skip(w - 36, row, 20f, true)
    },
    "music-fill" to {
        val song = it.song
        // The strip itself is the progress bar.
        val end = (w * song.progress).coerceAtLeast(1f)
        fun words(title: Int, artist: Int) {
            text(song.title, 24f, cy, 20f, title, 700, max = w - 100)
            text(song.artist, 24f, cy + 19, 14f, artist, 500, max = w - 100)
        }
        words(look.text, look.muted)
        canvas.save()
        canvas.clipRect(0f, 0f, end, h)
        box(0f, 0f, w, h, look.accent, 0f)
        words(look.onAccent, look.onAccent)
        canvas.restore()
        open()
        toggle(song, w - 38, cy, 22f, look.text, look.top)
    },
)

private fun Frame.next(label: String = "Next photo") = tapAll(Action(Kind.PHOTO_NEXT), label)

/** Draws [photo] inside an outline of any shape. */
private fun Frame.shaped(photo: Bitmap, x: Float, y: Float, width: Float, height: Float, shape: android.graphics.Path.() -> Unit) {
    canvas.save()
    canvas.clipPath(android.graphics.Path().apply(shape))
    image(photo, x, y, width, height)
    canvas.restore()
}

internal val MORE_PICTURES: Map<String, Layout> = mapOf(
    "photo-circle" to { data ->
        val r = min(w, h) / 2 - 12
        image(data.photos[0], cx - r + 5, cy - r + 5, r * 2 - 10, r * 2 - 10, r - 5)
        // One arc for each photo, up to twelve, with this one lit.
        val count = min(12, data.config.photos.size)
        val sweep = 360f / count
        val gap = if (count == 1) 0f else 9f
        for (i in 0 until count) arc(cx, cy, r, i * sweep + gap / 2, sweep - gap, if (i == data.config.photoIndex.mod(data.config.photos.size).coerceAtMost(count - 1)) look.accent else look.track, 4.5f)
        next()
    },
    "photo-wide" to { data ->
        image(data.photos[0], 0f, 0f, w, h)
        next()
    },
    "photo-date" to { data ->
        image(data.photos[0], 0f, 0f, w, h)
        gradient(0f, h * 0.4f, w, h * 0.6f, 0x00000000, 0xB8000000.toInt())
        text("${data.now.dayOfMonth}", M - 2, h - 15, 56f, WHITE, 800)
        val x = M + width("${data.now.dayOfMonth}", 56f, 800) + 10
        text(data.now.say("EEEE"), x, h - 37, 18f, WHITE, 700)
        text(data.now.say("MMMM"), x, h - 17, 16f, 0xFFDADADF.toInt(), 600)
        next()
    },
    "photo-film" to { data ->
        // Three frames of film with holes along both edges.
        val film = 0xFF141210.toInt()
        box(0f, 14f, w, h - 28, film, 0f)
        val hole = 15f
        var x = -4f
        while (x < w) {
            box(x, 20f, 9f, 8f, 0xE6FFFFFF.toInt(), 2f)
            box(x, h - 28, 9f, 8f, 0xE6FFFFFF.toInt(), 2f)
            x += hole
        }
        val side = (w - 8) / 2.6f
        for (i in 0..2) image(data.photos[i % data.photos.size], -side * 0.28f + i * (side + 6), 35f, side, h - 70, 3f)
        next("Next photos")
    },
    "photo-stack" to { data ->
        val side = min(w, h) * 0.66f
        val shown = min(3, data.photos.size)
        for (i in shown - 1 downTo 0) {
            canvas.save()
            canvas.rotate(listOf(-3f, 9f, -13f)[i], cx, cy)
            box(cx - side / 2 - 3, cy - side / 2 - 3, side + 6, side + 6, WHITE, 13f)
            image(data.photos[i], cx - side / 2, cy - side / 2, side, side, 10f)
            canvas.restore()
        }
        next()
    },
    "photo-grid" to { data ->
        val gap = 5f
        val side = (w - 20 - gap) / 2
        val tall = (h - 20 - gap) / 2
        for (i in 0..3) image(data.photos[i % data.photos.size], 10 + i % 2 * (side + gap), 10 + i / 2 * (tall + gap), side, tall, if (i == 0 || i == 3) 20f else side / 2)
        next("Next photos")
    },
    "photo-arch" to { data ->
        // A window with a round top.
        val width = w * 0.66f
        val left = cx - width / 2
        shaped(data.photos[0], left, 18f, width, h - 66) {
            moveTo(left, h - 48)
            lineTo(left, 18 + width / 2)
            arcTo(left, 18f, left + width, 18 + width, 180f, 180f, false)
            lineTo(left + width, h - 48)
            close()
        }
        box(left - 16, h - 46, width + 32, 9f, look.accent, 4f)
        text(data.config.title.ifBlank { data.now.say("d MMMM yyyy") }, cx, h - 14, 17f, look.muted, align = Align.CENTER, max = w - 32)
        next()
    },
    "photo-duo" to { data ->
        val slope = 34f
        val split = w * 0.52f
        shaped(data.photos[0], 0f, 0f, split + slope, h) {
            lineTo(split + slope / 2 - 3, 0f)
            lineTo(split - slope / 2 - 3, h)
            lineTo(0f, h)
            close()
        }
        shaped(data.photos[1 % data.photos.size], split - slope, 0f, w - split + slope, h) {
            moveTo(split + slope / 2 + 3, 0f)
            lineTo(w, 0f)
            lineTo(w, h)
            lineTo(split - slope / 2 + 3, h)
            close()
        }
        next("Next photos")
    },
    "photo-panorama" to { data ->
        image(data.photos[0], 0f, 0f, w, h)
        val count = data.config.photos.size
        if (count > 1) {
            val label = "${data.config.photoIndex.mod(count) + 1}/$count"
            val width = width(label, 14f, 700) + 18
            box(w - width - 12, h - 35, width, 24f, 0x99000000.toInt(), 12f)
            middle(label, w - 12 - width / 2, h - 23, 14f, WHITE)
        }
        next()
    },
)

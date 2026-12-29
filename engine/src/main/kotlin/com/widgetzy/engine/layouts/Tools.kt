package com.widgetzy.engine.layouts

import com.widgetzy.catalog.Calculator
import com.widgetzy.data.Action
import com.widgetzy.data.Action.Kind
import com.widgetzy.data.AppEntry
import com.widgetzy.engine.Align
import com.widgetzy.engine.Frame
import com.widgetzy.engine.LiveFont
import java.time.Duration
import kotlin.math.max
import kotlin.math.min

internal val ALARMS: Map<String, Layout> = mapOf(
    "alarm-next" to { data ->
        val alarm = data.nextAlarm!!
        val left = Duration.between(data.now, alarm)
        val r = min(w, h) / 2 - 16
        val fraction = 1 - (left.toMinutes() / (24f * 60)).coerceIn(0f, 1f)
        arc(cx, cy + 4, r, -125f, 250f, look.track, 11f)
        arc(cx, cy + 4, r, -125f, max(1f, 250 * fraction), look.accent, 11f)
        icon("alarm-clock", cx, cy - 27, 20f, look.accent)
        val time = data.shortClock(alarm)
        middle(time, cx, cy + 5, fit(time, r * 1.55f, 38f))
        middle(alarm.say("EEE"), cx, cy + 34, 15f, look.muted, 600)
        tapAll(Action(Kind.ALARMS), "Open alarms")
    },
    "alarm-bar" to { data ->
        val alarm = data.nextAlarm!!
        val left = Duration.between(data.now, alarm)
        val end = w - 70
        text(data.clock(alarm), M, 34f, 24f, weight = 700)
        counter(end - 110, 10f, 110f, 32f, 18f, android.os.SystemClock.elapsedRealtime() + left.toMillis(), true, true, look.muted, Align.RIGHT)
        box(M, h - 24, end - M, 9f, look.track, 5f)
        val rest = (left.toMinutes() / (24f * 60)).coerceIn(0.03f, 1f)
        box(M, h - 24, (end - M) * rest, 9f, look.accent, 5f)
        tapAll(Action(Kind.ALARMS), "Open alarms")
        button(w - 36, cy, 22f, "plus", Action(Kind.SET_ALARM), "Add an alarm", look.accent, look.onAccent)
    },
    "alarm-presets" to { data ->
        val times = data.config.times.ifEmpty { listOf(6 * 60, 6 * 60 + 30, 7 * 60, 8 * 60) }.take(4)
        val width = (w - 24 - 8) / 2
        val height = (h - 24 - 8) / 2
        times.forEachIndexed { i, minutes ->
            val x = 12 + i % 2 * (width + 8)
            val y = 12 + i / 2 * (height + 8)
            box(x, y, width, height, look.panel, 20f)
            dot(x + 28, y + height / 2, 15f, look.accent)
            icon("bell", x + 28, y + height / 2, 16f, look.onAccent)
            middle(data.clock(minutes), x + 54, y + height / 2, 25f, align = Align.LEFT)
            tap(x, y, width, height, Action(Kind.SET_ALARM, "$minutes"), "Set alarm for ${data.clock(minutes)}")
        }
    },
    "alarm-sleep" to { data ->
        val alarm = data.nextAlarm!!
        // The widget redraws every quarter hour, so it doesn't claim to know better than that.
        val quarters = (Duration.between(data.now, alarm).toMinutes() + 7) / 15
        sentence("Sleep now and you get about *!${Duration.ofMinutes(quarters * 15).words().replace(' ', NBSP)}* before the *${data.clock(alarm).replace(' ', NBSP)}* alarm")
        tapAll(Action(Kind.ALARMS), "Open alarms")
    },
    "alarm-nap" to {
        // Twenty blocks round the card, one for each minute asleep.
        for (i in 0 until 20) {
            val x = 18 + (i % 10) * ((w - 36) / 10)
            box(x, if (i < 10) 16f else h - 28, (w - 36) / 10 - 4, 12f, look.accent(0.45f + 0.55f * i / 19), 4f)
        }
        text("20", cx - 2, cy + 18, 60f, weight = 800, align = Align.CENTER)
        text("minute nap", cx, cy + 38, 15f, look.muted, align = Align.CENTER)
        tapAll(Action(Kind.NAP, "20"), "Set an alarm in 20 minutes")
    },
    "timer-presets" to { data ->
        val times = data.config.times.ifEmpty { listOf(3, 5, 10, 25) }.take(4)
        val step = (w - 16) / times.size
        times.forEachIndexed { i, minutes ->
            val x = 8 + step * i + 4
            box(x, 10f, step - 8, h - 20, if (i == 0) look.accent else look.panel, 26f)
            val color = if (i == 0) look.onAccent else look.text
            val label = if (minutes >= 60 && minutes % 60 == 0) "${minutes / 60}" else "$minutes"
            middle(label, x + (step - 8) / 2, cy - 7, 25f, color)
            middle(if (minutes >= 60 && minutes % 60 == 0) "hr" else "min", x + (step - 8) / 2, cy + 15, 12f, if (i == 0) color else look.muted, 600)
            tap(x, 6f, step - 8, h - 12, Action(Kind.TIMER, "$minutes"), "Start a $minutes minute timer")
        }
    },
)

private const val NBSP = '\u00A0'

internal val PICTURES: Map<String, Layout> = mapOf(
    "photo-frame" to { data ->
        image(data.photos[0], 0f, 0f, w, h)
        val count = data.config.photos.size
        if (count > 1) {
            // Which photo this is, while there are few enough to count.
            val dots = min(count, 8)
            for (i in 0 until dots) {
                val current = i == data.config.photoIndex.mod(count).coerceAtMost(dots - 1)
                dot(cx + (i - (dots - 1) / 2f) * 11, h - 13, if (current) 3.6f else 2.8f, if (current) WHITE else 0x99FFFFFF.toInt())
            }
        }
        tapAll(Action(Kind.PHOTO_NEXT), "Next photo")
    },
    "photo-polaroid" to { data ->
        val width = min(w, h) * 0.74f
        canvas.save()
        canvas.rotate(-4f, cx, cy)
        val x = cx - width / 2
        val y = cy - width * 0.57f
        box(x + 2, y + 5, width, width * 1.16f, 0x40000000, 5f)
        box(x, y, width, width * 1.16f, 0xFFF7F6F1.toInt(), 4f)
        image(data.photos[0], x + 8, y + 8, width - 16, width * 0.86f, 1f)
        if (data.config.title.isNotBlank()) {
            text(data.config.title, cx, y + width * 1.07f, 13f, 0xFF2A2A2C.toInt(), 600, Align.CENTER, width - 14)
        }
        canvas.restore()
        tapAll(Action(Kind.PHOTO_NEXT), "Next photo")
    },
    "photo-strip" to { data ->
        val shown = List(3) { data.photos[it % data.photos.size] }
        val width = (w - 20 - 12) / 3
        shown.forEachIndexed { i, photo ->
            // The middle one hangs lower, so the row reads as three prints and not one picture.
            val drop = if (i == 1) 0f else 12f
            image(photo, 10 + i * (width + 6), 10 + drop, width, h - 20 - drop * 2, 16f)
        }
        tapAll(Action(Kind.PHOTO_NEXT), "Next photos")
    },
    "photo-clock" to { data ->
        image(data.photos[0], 0f, 0f, w, h)
        gradient(0f, h * 0.45f, w, h * 0.55f, 0x00000000, 0xCC000000.toInt())
        time(20f, h - 72, 78f, color = WHITE, font = LiveFont.LIGHT, align = Align.LEFT)
        text(data.now.say("EEEE, d MMMM"), 23f, h - 22, 18f, 0xFFE6E6EA.toInt(), 600)
        tapAll(Action(Kind.PHOTO_NEXT), "Next photo")
    },
    "photo-mosaic" to { data ->
        val gap = 6f
        val photos = data.photos
        val width = w - 20
        val height = h - 20
        val big = if (photos.size == 1) height else height * 0.6f - gap / 2
        val top = min(photos.size, 2)
        for (i in 0 until top) {
            val part = if (top == 1) width else if (i == 0) width * 0.62f - gap / 2 else width * 0.38f - gap / 2
            image(photos[i], if (i == 0) 10f else 10 + width * 0.62f + gap / 2, 10f, part, if (photos.size <= 2) height else big, 18f)
        }
        val rest = photos.drop(2)
        rest.forEachIndexed { i, photo ->
            val part = (width - gap * (rest.size - 1)) / rest.size
            image(photo, 10 + i * (part + gap), 10 + big + gap, part, height - big - gap, 18f)
        }
        tapAll(Action(Kind.PHOTO_NEXT), "Next photos")
    },
)

/** The app's own icon, or its first letter faded when it isn't installed. */
private fun Frame.app(app: AppEntry, x: Float, y: Float, size: Float, label: Boolean) {
    val icon = app.icon
    if (icon != null) {
        image(icon, x - size / 2, y - size / 2, size, size, size * 0.24f)
    } else {
        dot(x, y, size / 2, look.panel)
        middle(app.label.take(1).uppercase(), x, y, size * 0.42f, look.muted)
    }
    if (label) text(app.label, x, y + size / 2 + 15, 11.5f, look.muted, 500, Align.CENTER, size * 1.75f)
    val reach = max(size / 2 + 4, 24f)
    tap(x - reach, y - reach, reach * 2, reach * 2 + if (label) 12 else 0, Action(Kind.APP, app.packageName), if (icon != null) "Open ${app.label}" else "Get ${app.label}")
}

internal val TOOLS: Map<String, Layout> = mapOf(
    "calculator" to { data -> calculator(data.config.calc) },
    "camera-shutter" to {
        val r = min(w, h) / 2 - 20
        circle(cx, cy, r, look.text, 7f)
        dot(cx, cy, r - 11, look.accent)
        icon("camera", cx, cy, 44f, look.onAccent)
        tapAll(Action(Kind.CAMERA), "Open camera")
    },
    "camera-bar" to {
        val items = listOf(
            Triple("camera", Kind.CAMERA, "Take a photo"), Triple("video", Kind.VIDEO, "Record a video"),
            Triple("scan-line", Kind.LENS, "Scan with Lens"), Triple("images", Kind.GALLERY, "Open gallery"),
        )
        val wide = w * 0.34f
        val rest = (w - 20 - wide - 18) / 3
        var x = 10f
        items.forEachIndexed { i, (icon, kind, label) ->
            val width = if (i == 0) wide else rest
            box(x, 10f, width, h - 20, if (i == 0) look.accent else look.panel, 26f)
            if (i == 0) {
                icon(icon, x + 28, cy, 24f, look.onAccent)
                middle("Photo", x + 47, cy, 17f, look.onAccent, 600, Align.LEFT, width - 52)
            } else {
                icon(icon, x + width / 2, cy, 24f)
            }
            tap(x, 6f, width, h - 12, Action(kind), label)
            x += width + 6
        }
    },
    "camera-finder" to {
        for ((x, dx) in listOf(14f to 1, w - 14 to -1)) {
            for ((y, dy) in listOf(14f to 1, h - 14 to -1)) {
                outline(look.text, 3.5f) {
                    moveTo(x + dx * 30, y)
                    lineTo(x + dx * 10, y)
                    quadTo(x, y, x, y + dy * 10)
                    lineTo(x, y + dy * 30)
                }
            }
        }
        button(w / 3, cy - 4, 32f, "camera", Action(Kind.CAMERA), "Take a photo", look.accent, look.onAccent)
        button(w * 2 / 3, cy - 4, 32f, "video", Action(Kind.VIDEO), "Record a video", look.panel)
        text("Photo", w / 3, cy + 48, 14f, look.muted, align = Align.CENTER)
        text("Video", w * 2 / 3, cy + 48, 14f, look.muted, align = Align.CENTER)
        tap(0f, 0f, w / 2, h, Action(Kind.CAMERA), "Take a photo")
        tap(w / 2, 0f, w / 2, h, Action(Kind.VIDEO), "Record a video")
    },
    "google-search" to {
        box(8f, 10f, w - 16, h - 20, look.panel, 30f)
        icon("search", 36f, cy, 23f, look.accent, stroke = 2.4f)
        middle("Search Google", 60f, cy, 18f, look.muted, 500, Align.LEFT, w - 170)
        tap(8f, 10f, w - 112, h - 20, Action(Kind.SEARCH), "Search Google")
        button(w - 80, cy, 19f, "mic", Action(Kind.VOICE), "Search by voice")
        button(w - 35, cy, 19f, "scan-line", Action(Kind.LENS), "Search with Lens", look.accent, look.onAccent)
    },
    "google-tools" to {
        box(12f, 12f, w - 24, 58f, look.panel, 29f)
        icon("search", 40f, 41f, 23f, look.accent, stroke = 2.4f)
        middle("Search Google", 64f, 41f, 18f, look.muted, 500, Align.LEFT)
        tap(12f, 12f, w - 24, 58f, Action(Kind.SEARCH), "Search Google")
        val items = listOf(
            Triple("mic", Action(Kind.VOICE), "Voice"), Triple("scan-line", Action(Kind.LENS), "Lens"),
            Triple("map-pin", Action(Kind.APP, "com.google.android.apps.maps"), "Maps"),
            Triple("languages", Action(Kind.APP, "com.google.android.apps.translate"), "Translate"),
        )
        val step = (w - 24) / 4
        items.forEachIndexed { i, (icon, action, label) ->
            val x = 12 + step * (i + 0.5f)
            icon(icon, x, 99f, 26f)
            text(label, x, h - 19, 13f, look.muted, align = Align.CENTER)
            tap(x - step / 2, 74f, step, h - 78, action, label)
        }
    },
    "google-apps" to { data ->
        data.apps.take(8).forEachIndexed { i, entry ->
            app(entry, 12 + (w - 24) / 4 * (i % 4 + 0.5f), 38f + i / 4 * 70, 42f, true)
        }
    },
    "google-create" to {
        val items = listOf(
            Triple("file-text", "https://docs.new", "Doc"), Triple("table", "https://sheets.new", "Sheet"),
            Triple("presentation", "https://slides.new", "Slides"), Triple("calendar-plus", "https://cal.new", "Event"),
        )
        // Four quarters of a disc, pulled apart around a plus.
        val gap = 3f
        items.forEachIndexed { i, (icon, url, label) ->
            val x = if (i % 2 == 0) 0f else cx + gap
            val y = if (i < 2) 0f else cy + gap
            box(x, y, cx - gap, cy - gap, if (i == 0) look.accent else look.panel, 6f)
            val color = if (i == 0) look.onAccent else look.text
            val outX = if (i % 2 == 0) -5f else 5f
            val outY = if (i < 2) -6f else 6f
            icon(icon, x + (cx - gap) / 2 + outX, y + (cy - gap) / 2 - 7 + outY, 24f, color)
            text(label, x + (cx - gap) / 2 + outX, y + (cy - gap) / 2 + 21 + outY, 13f, if (i == 0) color else look.muted, align = Align.CENTER)
            tap(x, y, cx - gap, cy - gap, Action(Kind.URL, url), "New $label")
        }
        dot(cx, cy, 17f, look.top)
        icon("plus", cx, cy, 20f, look.text, stroke = 2.6f)
    },
    "quick-settings" to {
        val items = listOf(
            Triple("wifi", "wifi", "Wi-Fi"), Triple("bluetooth", "bluetooth", "Bluetooth"),
            Triple("sun-medium", "display", "Display"), Triple("volume-2", "sound", "Sound"),
        )
        val step = w / 4
        items.forEachIndexed { i, (icon, arg, label) ->
            val x = step * (i + 0.5f)
            icon(icon, x, cy - 9, 24f, if (i == 0) look.accent else look.text)
            text(label, x, h - 14, 12f, look.muted, align = Align.CENTER)
            if (i > 0) stroke(step * i, 20f, step * i, h - 20, look.track, 1.5f)
            tap(step * i, 0f, step, h, Action(Kind.SETTINGS, arg), "$label settings")
        }
    },
    "app-dock" to { data ->
        val apps = data.apps.take(5)
        apps.forEachIndexed { i, entry -> app(entry, w / apps.size * (i + 0.5f), cy, 46f, false) }
    },
)

private val KEYS = listOf("C", "()", "%", "÷", "7", "8", "9", "×", "4", "5", "6", "−", "1", "2", "3", "+", "0", ".", "⌫", "=")
private val WIDE_KEYS = listOf(
    "√", "C", "()", "%", "÷", "²", "7", "8", "9", "×", "π", "4", "5", "6", "−", "(", "1", "2", "3", "+", ")", "0", ".", "⌫", "=",
)
private val SHORT_KEYS = listOf("7", "8", "9", "÷", "C", "4", "5", "6", "×", "⌫", "1", "2", "3", "−", "%", "0", ".", "()", "+", "=")
private val SPOKEN = mapOf(
    "C" to "Clear", "()" to "Bracket", "%" to "Percent", "÷" to "Divide", "×" to "Multiply", "−" to "Minus", "+" to "Plus",
    "=" to "Equals", "⌫" to "Delete", "." to "Point", "√" to "Square root", "²" to "Squared", "(" to "Open bracket", ")" to "Close bracket",
)

/** Real size, so a bigger widget means bigger keys, a wide one adds functions and a short one drops a row. */
private fun Frame.calculator(state: com.widgetzy.catalog.CalcState) {
    val edge = 12f
    val short = h < 230
    val wide = !short && w > 330 && w > h * 0.95f
    val keys = if (short) SHORT_KEYS else if (wide) WIDE_KEYS else KEYS
    val columns = if (short || wide) 5 else 4
    val rows = keys.size / columns
    val display = (h * 0.22f).coerceIn(38f, 96f)
    val small = Calculator.preview(state)?.let { "= $it" } ?: state.last
    val showSmall = display > 58 && small.isNotEmpty()
    val value = state.input.ifEmpty { "0" }
    val largest = if (showSmall) display * 0.5f else display * 0.62f
    val size = fit(value, w - 40, largest).coerceAtLeast(16f)
    // Long sums keep their newest end in view.
    var shown = value
    while (width(shown, size, 700) > w - 40) shown = "…" + shown.removePrefix("…").drop(1)
    val baseline = edge + display - 10
    text(shown, w - 20, baseline, size, if (state.error) look.accent else look.text, 700, Align.RIGHT)
    if (showSmall) text(small, w - 20, edge + 17, fit(small, w - 40, 16f, 500), look.muted, 500, Align.RIGHT)

    val gap = if (min(w, h) < 260) 5f else 7f
    val top = edge + display
    val width = (w - edge * 2 - gap * (columns - 1)) / columns
    val height = (h - top - edge - gap * (rows - 1)) / rows
    keys.forEachIndexed { i, key ->
        val x = edge + i % columns * (width + gap)
        val y = top + i / columns * (height + gap)
        val digit = key[0].isDigit() || key == "."
        val equals = key == "="
        box(x, y, width, height, if (equals) look.accent else if (digit) look.panel else look.accent(0.16f), min(width, height) * 0.42f)
        val color = if (equals) look.onAccent else if (digit) look.text else look.accent
        val glyph = min(min(height * 0.5f, width * 0.42f), 30f)
        if (key == "⌫") {
            icon("delete", x + width / 2, y + height / 2, glyph * 1.05f, color)
        } else {
            middle(if (key == "²") "x²" else key, x + width / 2, y + height / 2, glyph, color, 600)
        }
        tap(x, y, width, height, Action(Kind.CALC, key), SPOKEN[key] ?: key)
    }
}

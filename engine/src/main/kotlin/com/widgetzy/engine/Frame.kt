package com.widgetzy.engine

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.TextPaint
import android.text.TextUtils
import com.widgetzy.data.Action
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

enum class Align { LEFT, CENTER, RIGHT }

/**
 * Fonts for text that ticks by itself. Launchers refuse an app's own fonts in live text, so these
 * are families every Android phone has.
 */
enum class LiveFont(
    val family: String, val style: Int, val clock: Int,
    /** The same font in a view that can be cut, shifted and layered; see [Part.Clock.cut]. */
    val loose: Int = 0, val stretch: Float = 1f, val spacing: Float = 0f,
) {
    THIN("sans-serif-thin", Typeface.NORMAL, R.layout.live_clock_thin),
    LIGHT("sans-serif-light", Typeface.NORMAL, R.layout.live_clock_light, R.layout.cut_clock_light),
    MEDIUM("sans-serif-medium", Typeface.NORMAL, R.layout.live_clock_medium),
    BOLD("sans-serif", Typeface.BOLD, R.layout.live_clock_bold),
    BLACK("sans-serif-black", Typeface.NORMAL, R.layout.live_clock_black, R.layout.cut_clock_black),
    CONDENSED("sans-serif-condensed", Typeface.BOLD, R.layout.live_clock_condensed, R.layout.cut_clock_condensed),
    MONO("monospace", Typeface.NORMAL, R.layout.live_clock_mono, R.layout.cut_clock_mono),
    SERIF("serif", Typeface.NORMAL, R.layout.live_clock_serif),
    TALL("sans-serif-black", Typeface.NORMAL, 0, R.layout.cut_clock_tall, stretch = 0.42f),
    BROAD("sans-serif-black", Typeface.NORMAL, 0, R.layout.cut_clock_broad, stretch = 1.4f),
    TITLE("sans-serif-light", Typeface.NORMAL, 0, R.layout.cut_clock_title, spacing = 0.22f),
    ITALIC("serif", Typeface.BOLD_ITALIC, 0, R.layout.cut_clock_italic),
    SCRIPT("cursive", Typeface.BOLD, 0, R.layout.cut_clock_script),
    HAND("casual", Typeface.NORMAL, 0, R.layout.cut_clock_hand),
    TYPED("serif-monospace", Typeface.NORMAL, 0, R.layout.cut_clock_typed),
    MIRROR("sans-serif-black", Typeface.NORMAL, 0, R.layout.cut_clock_mirror),
    TILTED("sans-serif-black", Typeface.NORMAL, 0, R.layout.cut_clock_tilted),
    ;

    val flipped get() = this == MIRROR

    /** Degrees, clockwise. Fixed in the layout file, since a launcher can't be asked to turn a view. */
    val turn get() = if (this == TILTED) -9f else 0f
}

/** Things laid over the drawing: text that ticks, clock hands and places to tap. */
sealed interface Part {
    val box: RectF

    class Clock(
        override val box: RectF, val format24: String, val format12: String, val size: Float, val color: Int,
        val font: LiveFont, val align: Align, val zone: String?,
        /** Only what falls inside this box shows. The text is then centred on [box] whatever its size. */
        val cut: RectF? = null,
    ) : Part

    /** [base] is on the elapsedRealtime clock. */
    class Counter(
        override val box: RectF, val base: Long, val running: Boolean, val down: Boolean, val size: Float, val color: Int, val align: Align,
    ) : Part

    class Hands(override val box: RectF, val hour: Bitmap, val minute: Bitmap, val second: Bitmap?, val zone: String?) : Part

    class Overlay(override val box: RectF, val image: Bitmap) : Part

    class Tap(override val box: RectF, val action: Action, val label: String) : Part
}

/**
 * The canvas a layout draws on. Sizes are design units: a 2×2 widget is at least 160 × 160 however
 * large it really is, so a layout never has to think about pixels.
 */
class Frame(val canvas: Canvas, val w: Float, val h: Float, val look: Look, private val assets: Assets, private val pixels: Float, private val corner: Float = 0f) {
    val parts = mutableListOf<Part>()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val type = TextPaint(Paint.ANTI_ALIAS_FLAG)

    val cx get() = w / 2
    val cy get() = h / 2

    // Text. y is the baseline.

    private fun style(size: Float, weight: Int, color: Int = look.text): TextPaint = type.apply {
        typeface = assets.font(weight)
        textSize = size
        this.color = color
        shader = null
        fontFeatureSettings = "'tnum'"
        letterSpacing = if (size > 30) -0.035f else -0.01f
    }

    fun width(text: String, size: Float, weight: Int = 600): Float = style(size, weight).measureText(text)

    /** Draws one line, cut with an ellipsis at [max]. Returns its width. */
    fun text(
        text: String, x: Float, y: Float, size: Float, color: Int = look.text, weight: Int = 600,
        align: Align = Align.LEFT, max: Float = w,
    ): Float {
        val pen = style(size, weight, color)
        val line = if (pen.measureText(text) > max) TextUtils.ellipsize(text, pen, max, TextUtils.TruncateAt.END).toString() else text
        val width = pen.measureText(line)
        val left = when (align) {
            Align.LEFT -> x
            Align.CENTER -> x - width / 2
            Align.RIGHT -> x - width
        }
        canvas.drawText(line, left, y, pen)
        return width
    }

    /** The largest size up to [largest] at which [text] is no wider than [max]. */
    fun fit(text: String, max: Float, largest: Float, weight: Int = 700): Float = min(largest, largest * max / width(text, largest, weight))

    /** Draws [text] with its middle at [y], judged by the height of capitals and digits. */
    fun middle(text: String, x: Float, y: Float, size: Float, color: Int = look.text, weight: Int = 700, align: Align = Align.CENTER, max: Float = w) =
        text(text, x, y + size * CAPS / 2, size, color, weight, align, max)

    /** Wraps words into at most [lines] lines and returns the baseline of the last one. */
    fun wrap(text: String, x: Float, y: Float, max: Float, size: Float, lines: Int, color: Int = look.text, weight: Int = 600, leading: Float = 1.2f): Float {
        val pen = style(size, weight, color)
        val words = text.split(Regex("\\s+")).filter { it.isNotEmpty() }.toMutableList()
        var baseline = y
        for (line in 1..lines) {
            if (words.isEmpty()) return baseline - size * leading
            var current = words.removeAt(0)
            if (line == lines) {
                current = (listOf(current) + words).joinToString(" ")
                words.clear()
            } else {
                while (words.isNotEmpty() && pen.measureText("$current ${words[0]}") <= max) current += " " + words.removeAt(0)
            }
            text(current, x, baseline, size, color, weight, max = max)
            style(size, weight, color)
            if (line < lines) baseline += size * leading
        }
        return baseline
    }

    /**
     * The sentence template: words between asterisks are bright, a leading ! uses the accent, and
     * the rest is grey. The text is set as large as fits the box.
     */
    fun sentence(text: String, x: Float = 16f, y: Float = 14f, max: Float = w - 32f, height: Float = h - 28f, largest: Float = 36f) {
        val words = buildList {
            var spaced = true
            for ((index, run) in text.split('*').withIndex()) {
                val bright = index % 2 == 1
                val accent = bright && run.startsWith('!')
                val color = if (accent) look.accent else if (bright) look.text else look.muted
                run.removePrefix("!").split(' ').forEachIndexed { i, word ->
                    if (i > 0) spaced = true
                    if (word.isNotEmpty()) {
                        add(Triple(word, color, spaced))
                        spaced = false
                    }
                }
            }
        }
        var size = largest
        while (size > 10f && !flow(words, x, y, max, height, size, false)) size -= 1f
        flow(words, x, y, max, height, size, true)
    }

    private fun flow(words: List<Triple<String, Int, Boolean>>, x: Float, y: Float, max: Float, height: Float, size: Float, draw: Boolean): Boolean {
        val leading = size * 1.24f
        val space = width("n", size) * 0.45f
        var at = x
        var baseline = y + size * 0.9f
        words.forEachIndexed { index, (word, color, spaced) ->
            // Punctuation after a bright word stays attached to it.
            var unit = width(word, size)
            var next = index + 1
            while (next < words.size && !words[next].third) unit += width(words[next++].first, size)
            if (spaced && at > x) at += space
            if (spaced && at + unit > x + max && at > x) {
                at = x
                baseline += leading
            }
            if (unit > max && !draw) return false
            if (draw) text(word, at, baseline, size, color, max = Float.MAX_VALUE)
            at += width(word, size)
        }
        return baseline + size * 0.25f <= y + height
    }

    // Shapes.

    private fun fill(color: Int) = paint.apply {
        reset()
        flags = Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG
        this.color = color
        if (color == CARD) {
            this.color = -1
            shader = LinearGradient(0f, 0f, 0f, h, look.top, look.bottom, Shader.TileMode.CLAMP)
        }
        if (color == HOLE) {
            this.color = -1
            xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
        }
    }

    private fun line(color: Int, width: Float, round: Boolean = true) = fill(color).apply {
        style = Paint.Style.STROKE
        strokeWidth = width
        strokeCap = if (round) Paint.Cap.ROUND else Paint.Cap.BUTT
        strokeJoin = Paint.Join.ROUND
    }

    fun box(x: Float, y: Float, width: Float, height: Float, color: Int, radius: Float = 8f) {
        if (width <= 0 || height <= 0) return
        val r = min(radius, min(width, height) / 2)
        canvas.drawRoundRect(x, y, x + width, y + height, r, r, fill(color))
    }

    fun boxOutline(x: Float, y: Float, width: Float, height: Float, color: Int, radius: Float, stroke: Float) =
        canvas.drawRoundRect(x, y, x + width, y + height, radius, radius, line(color, stroke))

    fun dot(x: Float, y: Float, radius: Float, color: Int) = canvas.drawCircle(x, y, radius, fill(color))

    fun circle(x: Float, y: Float, radius: Float, color: Int, stroke: Float) = canvas.drawCircle(x, y, radius, line(color, stroke))

    fun stroke(x1: Float, y1: Float, x2: Float, y2: Float, color: Int, width: Float, round: Boolean = true) =
        canvas.drawLine(x1, y1, x2, y2, line(color, width, round))

    /** Angles are in degrees, clockwise from the top. */
    fun arc(x: Float, y: Float, radius: Float, from: Float, sweep: Float, color: Int, width: Float, round: Boolean = true) {
        if (sweep == 0f) return
        canvas.drawArc(x - radius, y - radius, x + radius, y + radius, from - 90, sweep, false, line(color, width, round))
    }

    fun wedge(x: Float, y: Float, radius: Float, from: Float, sweep: Float, color: Int) =
        canvas.drawArc(x - radius, y - radius, x + radius, y + radius, from - 90, sweep, true, fill(color))

    fun ring(x: Float, y: Float, radius: Float, width: Float, fraction: Float, color: Int = look.accent, from: Float = 0f) {
        circle(x, y, radius, look.track, width)
        if (fraction > 0) arc(x, y, radius, from, 360 * fraction.coerceAtMost(1f), color, width, fraction < 1f)
    }

    fun ticks(x: Float, y: Float, inner: Float, outer: Float, count: Int, width: Float, from: Float = 0f, sweep: Float = 360f, color: (Int) -> Int) {
        val step = if (sweep >= 360f) sweep / count else sweep / (count - 1)
        for (i in 0 until count) {
            val (x1, y1) = polar(x, y, inner, from + i * step)
            val (x2, y2) = polar(x, y, outer, from + i * step)
            stroke(x1, y1, x2, y2, color(i), width)
        }
    }

    fun polar(x: Float, y: Float, radius: Float, degrees: Float): Pair<Float, Float> {
        val angle = Math.toRadians(degrees.toDouble())
        return x + radius * sin(angle).toFloat() to y - radius * cos(angle).toFloat()
    }

    fun path(color: Int, build: Path.() -> Unit) = canvas.drawPath(Path().apply(build), fill(color))

    fun outline(color: Int, width: Float, build: Path.() -> Unit) = canvas.drawPath(Path().apply(build), line(color, width))

    /** A line through [points], smoothed when they are far apart, with an optional fade down to [floor]. */
    fun curve(points: List<Pair<Float, Float>>, color: Int, width: Float, floor: Float? = null) {
        if (points.size < 2) return
        val path = Path().apply {
            moveTo(points[0].first, points[0].second)
            for (i in 1 until points.size) {
                val (x0, y0) = points[i - 1]
                val (x1, y1) = points[i]
                val middle = (x0 + x1) / 2
                if (points.size > 25) lineTo(x1, y1) else cubicTo(middle, y0, middle, y1, x1, y1)
            }
        }
        if (floor != null) {
            val area = Path(path).apply {
                lineTo(points.last().first, floor)
                lineTo(points.first().first, floor)
                close()
            }
            val pen = fill(color)
            pen.shader = LinearGradient(0f, points.minOf { it.second }, 0f, floor, color and 0xFFFFFF or (0x70 shl 24), color and 0xFFFFFF, Shader.TileMode.CLAMP)
            canvas.drawPath(area, pen)
        }
        canvas.drawPath(path, line(color, width))
    }

    fun gradient(x: Float, y: Float, width: Float, height: Float, top: Int, bottom: Int) {
        // An opaque pen: its own transparency would fade the gradient too.
        val pen = fill(-1)
        pen.shader = LinearGradient(0f, y, 0f, y + height, top, bottom, Shader.TileMode.CLAMP)
        canvas.drawRect(x, y, x + width, y + height, pen)
    }

    /** A soft round light. */
    fun glow(x: Float, y: Float, radius: Float, color: Int) {
        val pen = fill(-1)
        pen.shader = RadialGradient(x, y, radius, color, color and 0xFFFFFF, Shader.TileMode.CLAMP)
        canvas.drawCircle(x, y, radius, pen)
    }

    /** Draws an icon from the 24-unit set, centred on x, y. */
    fun icon(name: String, x: Float, y: Float, size: Float, color: Int = look.text, filled: Boolean = false, stroke: Float = 2f) {
        canvas.save()
        canvas.translate(x - size / 2, y - size / 2)
        canvas.scale(size / 24, size / 24)
        val pen = line(color, stroke)
        if (filled) pen.style = Paint.Style.FILL_AND_STROKE
        canvas.drawPath(assets.icon(name), pen)
        canvas.restore()
    }

    /** Fills a rounded box with [image], cropped to its middle. */
    fun image(image: Bitmap, x: Float, y: Float, width: Float, height: Float, radius: Float = 0f) {
        val scale = max(width / image.width, height / image.height)
        val pen = fill(-1)
        pen.shader = BitmapShader(image, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
            setLocalMatrix(
                Matrix().apply {
                    setScale(scale, scale)
                    postTranslate(x + (width - image.width * scale) / 2, y + (height - image.height * scale) / 2)
                },
            )
        }
        canvas.drawRoundRect(x, y, x + width, y + height, radius, radius, pen)
    }

    // Live parts and taps.

    fun clock(
        x: Float, y: Float, width: Float, height: Float, size: Float, format24: String = "HH:mm", format12: String = "h:mm",
        color: Int = look.text, font: LiveFont = LiveFont.BOLD, align: Align = Align.CENTER, zone: String? = null,
    ) {
        parts += Part.Clock(RectF(x, y, x + width, y + height), format24, format12, size, color, font, align, zone)
    }

    fun counter(x: Float, y: Float, width: Float, height: Float, size: Float, base: Long, running: Boolean, down: Boolean = false, color: Int = look.text, align: Align = Align.CENTER) {
        parts += Part.Counter(RectF(x, y, x + width, y + height), base, running, down, size, color, align)
    }

    /** Hands turning about the centre of a square box. Each is drawn upright on a strip as tall as the box. */
    fun hands(x: Float, y: Float, side: Float, hour: Bitmap, minute: Bitmap, second: Bitmap? = null, zone: String? = null) {
        parts += Part.Hands(RectF(x, y, x + side, y + side), hour, minute, second, zone)
    }

    fun overlay(x: Float, y: Float, width: Float, height: Float, draw: Frame.() -> Unit) {
        parts += Part.Overlay(RectF(x, y, x + width, y + height), sprite(width, height, draw))
    }

    /**
     * A drawing over live text, in the card's own coordinates. Painting it with [CARD] hides the
     * text below, and [HOLE] opens it again, which is how live digits get cracked or dotted.
     */
    fun cover(x: Float = 0f, y: Float = 0f, width: Float = w, height: Float = h, draw: Frame.() -> Unit) {
        val left = max(0f, x)
        val top = max(0f, y)
        val right = min(w, x + width)
        val bottom = min(h, y + height)
        parts += Part.Overlay(
            RectF(left, top, right, bottom),
            sprite(right - left, bottom - top) {
                canvas.translate(-left, -top)
                canvas.clipPath(Path().apply { addRoundRect(0f, 0f, this@Frame.w, this@Frame.h, this@Frame.corner, this@Frame.corner, Path.Direction.CW) })
                Frame(canvas, this@Frame.w, this@Frame.h, look, assets, pixels).draw()
            },
        )
    }

    /** One layer of a styled clock, centred on a point and cut to a box. */
    fun layer(x: Float, y: Float, size: Float, font: LiveFont, color: Int, cut: RectF = RectF(0f, 0f, w, h), format24: String = "HH:mm", format12: String = "h:mm") {
        val shown = RectF(max(0f, cut.left), max(0f, cut.top), min(w, cut.right), min(h, cut.bottom))
        if (shown.isEmpty) return
        parts += Part.Clock(RectF(x - w, y - size, x + w, y + size), format24, format12, size, color, font, Align.CENTER, null, shown)
    }

    /** The size at which the widest time in a live font fits [width], and its digits fit [height]. */
    fun fitTime(font: LiveFont, width: Float, height: Float, widest: String = "00:00"): Float =
        min(100 * width / timeWidth(font, 100f, widest), height / 0.72f)

    fun timeWidth(font: LiveFont, size: Float, text: String = "00:00"): Float {
        val pen = Paint().apply {
            typeface = Typeface.create(font.family, font.style)
            textSize = size
            textScaleX = font.stretch
            letterSpacing = font.spacing
        }
        return pen.measureText(text)
    }

    /** A separate transparent drawing for things that move by themselves. */
    fun sprite(width: Float, height: Float, draw: Frame.() -> Unit): Bitmap {
        val bitmap = Bitmap.createBitmap(max(1, (width * pixels).toInt()), max(1, (height * pixels).toInt()), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.scale(pixels, pixels)
        Frame(canvas, width, height, look, assets, pixels).draw()
        return bitmap
    }

    fun tap(x: Float, y: Float, width: Float, height: Float, action: Action, label: String) {
        parts += Part.Tap(RectF(x, y, x + width, y + height), action, label)
    }

    fun tapAll(action: Action, label: String) = tap(0f, 0f, w, h, action, label)

    companion object {
        /** Height of capitals and digits in Inter, relative to text size. */
        const val CAPS = 0.727f

        /** Stands for the card's own background, whatever the theme. */
        const val CARD = 0x01020301

        /** Clears what was drawn, for use inside [cover]. */
        const val HOLE = 0x01020302
    }
}

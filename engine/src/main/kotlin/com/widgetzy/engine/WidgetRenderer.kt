package com.widgetzy.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.Icon
import android.os.Build
import android.os.SystemClock
import android.util.SizeF
import android.util.TypedValue
import android.view.Gravity
import android.widget.RemoteViews
import com.widgetzy.catalog.WidgetConfig
import com.widgetzy.catalog.WidgetDef
import com.widgetzy.data.Action
import com.widgetzy.data.DataState
import com.widgetzy.engine.layouts.LAYOUTS
import com.widgetzy.engine.layouts.sentenceCase
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/** A finished drawing and the live parts that go on top. */
class Rendered(
    val art: Bitmap,
    val parts: List<Part>,
    val description: String,
    /** Screen pixels to one design unit. */
    val unit: Float,
    /** The widget's real size on screen; [art] may be smaller. */
    val width: Float,
    val height: Float,
)

class WidgetRenderer(private val context: Context) {
    private val assets = Assets.of(context)
    private val density = context.resources.displayMetrics.density

    /** [size] is in dp. [quality] below 1 draws fewer pixels than the screen shows, to save memory. */
    fun render(def: WidgetDef, config: WidgetConfig, state: DataState, size: SizeF, quality: Float = 1f, corner: Float = corner()): Rendered {
        val look = Look.of(context, def, config)
        val scale = if (def.responsive && state is DataState.Ready) 1f else min(size.width / def.size.designWidth, size.height / def.size.designHeight)
        val pixels = density * quality
        val art = Bitmap.createBitmap((size.width * pixels).toInt().coerceAtLeast(1), (size.height * pixels).toInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(art)
        val radius = corner * pixels
        canvas.clipPath(Path().apply { addRoundRect(RectF(0f, 0f, art.width.toFloat(), art.height.toFloat()), radius, radius, Path.Direction.CW) })
        canvas.drawPaint(Paint().apply { shader = LinearGradient(0f, 0f, 0f, art.height.toFloat(), look.top, look.bottom, Shader.TileMode.CLAMP) })
        canvas.scale(pixels * scale, pixels * scale)
        val frame = Frame(canvas, size.width / scale, size.height / scale, look, assets, pixels * scale, corner / scale)
        when (state) {
            is DataState.Ready -> requireNotNull(LAYOUTS[def.id]) { "No layout for ${def.id}" }(frame, state.data)
            is DataState.NeedsSetup -> frame.message(def, "settings", state.message, Action(Action.Kind.CONFIGURE))
            is DataState.NeedsPermission -> frame.message(def, "lock", state.message, Action(Action.Kind.CONFIGURE))
            is DataState.Unavailable -> frame.message(def, state.icon, state.message, state.action)
        }
        val taps = frame.parts.filterIsInstance<Part.Tap>()
        val label = if (state is DataState.Ready) def.name else "${def.name}. ${message(state)}"
        return Rendered(art, frame.parts, if (taps.size == 1) "$label. ${taps[0].label}" else label, density * scale, size.width * density, size.height * density)
    }

    private fun message(state: DataState) = when (state) {
        is DataState.NeedsSetup -> state.message
        is DataState.NeedsPermission -> state.message
        is DataState.Unavailable -> state.message
        is DataState.Ready -> ""
    }

    /** What a widget shows when it has nothing real to draw. */
    private fun Frame.message(def: WidgetDef, icon: String, message: String, action: Action?) {
        if (h < 110) {
            dot(cx.coerceAtMost(36f), cy, 20f, look.accent(0.2f))
            icon(icon, cx.coerceAtMost(36f), cy, 20f, look.accent)
            text(def.name, 68f, cy - 4, 14f, look.muted, max = w - 84)
            text(message, 68f, cy + 16, 16f, max = w - 84)
        } else {
            dot(36f, 38f, 20f, look.accent(0.2f))
            icon(icon, 36f, 38f, 20f, look.accent)
            val lines = if (w < 200) 3 else 2
            val size = if (w < 200) 17f else 20f
            text(def.name, 16f, h - 22 - size * 1.2f * (lines - 1) - size - 4, 14f, look.muted, max = w - 32)
            wrap(message, 16f, h - 18 - size * 1.2f * (lines - 1), w - 32, size, lines)
        }
        if (action != null) tapAll(action, message.sentenceCase)
    }

    fun corner(): Float = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        context.resources.getDimension(android.R.dimen.system_app_widget_background_radius) / density
    } else {
        24f
    }

    /** One still picture with the live parts drawn in, for the gallery. */
    fun picture(rendered: Rendered, now: ZonedDateTime, is24Hour: Boolean): Bitmap {
        val canvas = Canvas(rendered.art)
        canvas.save()
        val unit = rendered.unit * rendered.art.width / rendered.width
        canvas.scale(unit, unit)
        val pen = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        for (part in rendered.parts) {
            val box = part.box
            when (part) {
                is Part.Clock -> {
                    val zoned = part.zone?.let { now.withZoneSameInstant(ZoneId.of(it)) } ?: now
                    val text = android.text.format.DateFormat.format(
                        if (is24Hour) part.format24 else part.format12,
                        java.util.GregorianCalendar.from(zoned),
                    ).toString()
                    canvas.save()
                    part.cut?.let { canvas.clipRect(it) }
                    canvas.rotate(part.font.turn, box.centerX(), box.centerY())
                    if (part.font.flipped) canvas.scale(1f, -1f, box.centerX(), box.centerY())
                    pen.textScaleX = part.font.stretch
                    pen.letterSpacing = part.font.spacing
                    pen.drawText(canvas, text, box, part.size, part.color, Typeface.create(part.font.family, part.font.style), part.align)
                    pen.textScaleX = 1f
                    pen.letterSpacing = 0f
                    canvas.restore()
                }

                is Part.Counter -> {
                    val seconds = kotlin.math.abs(SystemClock.elapsedRealtime() - part.base) / 1000
                    val text = android.text.format.DateUtils.formatElapsedTime(seconds)
                    pen.drawText(canvas, text, box, part.size, part.color, Typeface.create("sans-serif-medium", Typeface.NORMAL), part.align)
                }

                is Part.Hands -> {
                    val seconds = (part.zone?.let { now.withZoneSameInstant(ZoneId.of(it)) } ?: now).toLocalTime().toSecondOfDay()
                    hand(canvas, pen, part.hour, box, seconds / 120f)
                    hand(canvas, pen, part.minute, box, seconds / 10f)
                    part.second?.let { hand(canvas, pen, it, box, seconds * 6f) }
                }

                is Part.Overlay -> canvas.drawBitmap(part.image, null, box, pen)

                is Part.Tap -> Unit
            }
        }
        canvas.restore()
        return rendered.art
    }

    private fun hand(canvas: Canvas, pen: Paint, image: Bitmap, box: RectF, degrees: Float) {
        val width = box.height() * image.width / image.height
        canvas.save()
        canvas.rotate(degrees, box.centerX(), box.centerY())
        canvas.drawBitmap(image, null, RectF(box.centerX() - width / 2, box.top, box.centerX() + width / 2, box.bottom), pen)
        canvas.restore()
    }

    private fun Paint.drawText(canvas: Canvas, text: String, box: RectF, size: Float, color: Int, face: Typeface, align: Align) {
        typeface = face
        textSize = size
        this.color = color
        fontFeatureSettings = "tnum"
        val width = measureText(text)
        val x = when (align) {
            Align.LEFT -> box.left
            Align.CENTER -> box.centerX() - width / 2
            Align.RIGHT -> box.right - width
        }
        canvas.drawText(text, x, box.centerY() - (fontMetrics.ascent + fontMetrics.descent) / 2, this)
    }

    /** Builds the views for one size. [intent] turns a tap into something the launcher can fire. */
    fun views(rendered: Rendered, intent: (Action) -> android.app.PendingIntent): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget)
        views.setImageViewBitmap(R.id.art, rendered.art)
        views.setContentDescription(R.id.art, rendered.description)
        views.removeAllViews(R.id.parts)
        val unit = rendered.unit
        for (part in rendered.parts) {
            val child = when (part) {
                is Part.Clock -> if (part.cut == null) clock(part, unit) else layer(part, part.cut, unit)
                is Part.Counter -> counter(part, unit)
                is Part.Hands -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) hands(part, rendered) else continue
                is Part.Overlay -> RemoteViews(context.packageName, R.layout.live_overlay).apply { setImageViewBitmap(R.id.live, part.image) }
                is Part.Tap -> RemoteViews(context.packageName, R.layout.live_tap).apply {
                    setOnClickPendingIntent(R.id.live, intent(part.action))
                    setContentDescription(R.id.live, part.label)
                }
            }
            place(child, (part as? Part.Clock)?.cut ?: part.box, rendered)
            views.addView(R.id.parts, child)
        }
        return views
    }

    /** Padding is the one way to position a view that works on every Android version. */
    private fun place(child: RemoteViews, box: RectF, rendered: Rendered) {
        val unit = rendered.unit
        child.setViewPadding(
            R.id.box, (box.left * unit).toInt().coerceAtLeast(0), (box.top * unit).toInt().coerceAtLeast(0),
            (rendered.width - box.right * unit).toInt().coerceAtLeast(0), (rendered.height - box.bottom * unit).toInt().coerceAtLeast(0),
        )
    }

    private fun clock(part: Part.Clock, unit: Float) = RemoteViews(context.packageName, part.font.clock).apply {
        setCharSequence(R.id.live, "setFormat24Hour", part.format24)
        setCharSequence(R.id.live, "setFormat12Hour", part.format12)
        if (part.zone != null) setString(R.id.live, "setTimeZone", part.zone)
        text(part.size * unit, part.color, part.align)
    }

    /**
     * The layout holds a text view far larger than any widget, centred on the padded box, which
     * hides whatever falls outside. Padding on one side of the text moves it off that centre.
     */
    private fun layer(part: Part.Clock, cut: RectF, unit: Float) = RemoteViews(context.packageName, part.font.loose).apply {
        setCharSequence(R.id.live, "setFormat24Hour", part.format24)
        setCharSequence(R.id.live, "setFormat12Hour", part.format12)
        setTextViewTextSize(R.id.live, TypedValue.COMPLEX_UNIT_PX, part.size * unit)
        setTextColor(R.id.live, part.color)
        // The view is turned and flipped about its middle, so the shift is undone the same way.
        val turn = Math.toRadians(-part.font.turn.toDouble())
        val right = (part.box.centerX() - cut.centerX()) * unit * 2
        val down = (part.box.centerY() - cut.centerY()) * unit * 2
        val x = (right * cos(turn) - down * sin(turn)).roundToInt()
        val y = (right * sin(turn) + down * cos(turn)).roundToInt() * if (part.font.flipped) -1 else 1
        setViewPadding(R.id.live, maxOf(x, 0), maxOf(y, 0), maxOf(-x, 0), maxOf(-y, 0))
    }

    private fun counter(part: Part.Counter, unit: Float) = RemoteViews(context.packageName, R.layout.live_counter).apply {
        setChronometerCountDown(R.id.live, part.down)
        setChronometer(R.id.live, part.base, null, part.running)
        text(part.size * unit, part.color, part.align)
    }

    private fun RemoteViews.text(size: Float, color: Int, align: Align) {
        setTextViewTextSize(R.id.live, TypedValue.COMPLEX_UNIT_PX, size)
        setTextColor(R.id.live, color)
        val side = when (align) {
            Align.LEFT -> Gravity.LEFT
            Align.CENTER -> Gravity.CENTER_HORIZONTAL
            Align.RIGHT -> Gravity.RIGHT
        }
        setInt(R.id.box, "setGravity", side or Gravity.CENTER_VERTICAL)
    }

    @androidx.annotation.RequiresApi(Build.VERSION_CODES.S)
    private fun hands(part: Part.Hands, rendered: Rendered) = RemoteViews(context.packageName, R.layout.live_hands).apply {
        // The dial itself is part of the drawing underneath; the clock only turns the hands.
        val blank = Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)
        // The clock draws hands at their own size, so ones drawn with fewer pixels say so.
        val dpi = (context.resources.displayMetrics.densityDpi * rendered.art.width / rendered.width).toInt()
        fun icon(bitmap: Bitmap) = Icon.createWithBitmap(bitmap.also { it.density = dpi })
        setIcon(R.id.live, "setDial", icon(blank))
        setIcon(R.id.live, "setHourHand", icon(part.hour))
        setIcon(R.id.live, "setMinuteHand", icon(part.minute))
        setIcon(R.id.live, "setSecondHand", part.second?.let(::icon))
        if (part.zone != null) setString(R.id.live, "setTimeZone", part.zone)
    }

    companion object {
        /** Bytes of pictures Android accepts in one widget: one and a half screens. We stay at half of that. */
        fun budget(context: Context): Long = context.resources.displayMetrics.let { it.widthPixels.toLong() * it.heightPixels * 6 / 2 }

        /** The quality at which drawings of all [sizes] together leave room for clock hands. */
        fun quality(context: Context, sizes: List<SizeF>): Float {
            val density = context.resources.displayMetrics.density
            val bytes = sizes.sumOf { (it.width * it.height * density * density * 4).toDouble() }
            return min(1f, sqrt(budget(context) * 0.7 / bytes).toFloat())
        }
    }
}

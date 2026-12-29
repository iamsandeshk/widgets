package com.widgetzy.engine.layouts

import com.widgetzy.data.Action
import com.widgetzy.data.WidgetData
import com.widgetzy.engine.Align
import com.widgetzy.engine.Frame
import com.widgetzy.engine.LiveFont
import java.time.Duration
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.min

typealias Layout = Frame.(WidgetData) -> Unit

/** Every layout by widget id. Each one is a different arrangement of the shapes in [Frame]. */
val LAYOUTS: Map<String, Layout> = CLOCKS + MUSIC + ALARMS + PICTURES + TOOLS + WEATHER + DEVICE + CALENDAR + LISTS + SKY + GAMES +
    MORE_CLOCKS + STYLED_CLOCKS + MORE_SKY + MORE_ALARMS + MORE_WEATHER + MORE_CALENDAR +
    MORE_LISTS + WORDS + MORE_TOOLS + MORE_DEVICE + MORE_SENSORS + MORE_MUSIC + MORE_PICTURES

/** Space between the card's edge and its content. */
internal const val M = 16f

internal fun ZonedDateTime.say(pattern: String): String = format(DateTimeFormatter.ofPattern(pattern, Locale.getDefault()))

internal fun WidgetData.clock(time: ZonedDateTime): String = time.say(if (is24Hour) "HH:mm" else "h:mm a")

/** For space that only fits the digits. */
internal fun WidgetData.shortClock(time: ZonedDateTime): String = time.say(if (is24Hour) "HH:mm" else "h:mm")

internal fun WidgetData.clock(minutes: Int): String = shortClock(now.toLocalDate().atStartOfDay(now.zone).withHour(minutes / 60 % 24).withMinute(minutes % 60))

internal fun Duration.words(): String {
    val hours = toHours()
    val minutes = toMinutes() % 60
    return if (hours == 0L) "$minutes min" else if (minutes == 0L) "$hours h" else "$hours h $minutes min"
}

/** Live text centred on a point, with enough height that nothing is cut off. */
internal fun Frame.time(
    x: Float, y: Float, size: Float, format24: String = "HH:mm", format12: String = "h:mm", color: Int = look.text,
    font: LiveFont = LiveFont.BOLD, align: Align = Align.CENTER, zone: String? = null,
) {
    val height = size * 1.2f
    val reach = when (align) {
        Align.CENTER -> min(x, w - x)
        Align.LEFT -> w - x
        Align.RIGHT -> x
    }
    val left = when (align) {
        Align.CENTER -> x - reach
        Align.LEFT -> x
        Align.RIGHT -> 0f
    }
    clock(left, y - height / 2, if (align == Align.CENTER) reach * 2 else reach, height, size, format24, format12, color, font, align, zone)
}

/** A round button with a comfortable tap area. */
internal fun Frame.button(
    x: Float, y: Float, radius: Float, icon: String, action: Action, label: String,
    fill: Int = look.panel, color: Int = look.text, solid: Boolean = false,
) {
    dot(x, y, radius, fill)
    icon(icon, x, y, radius * 0.95f, color, solid)
    val reach = maxOf(radius, 24f)
    tap(x - reach, y - reach, reach * 2, reach * 2, action, label)
}

internal val String.sentenceCase get() = replaceFirstChar { it.titlecase(Locale.getDefault()) }

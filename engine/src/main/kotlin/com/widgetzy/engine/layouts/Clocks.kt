package com.widgetzy.engine.layouts

import com.widgetzy.data.Action
import com.widgetzy.data.Action.Kind
import com.widgetzy.data.dayFraction
import com.widgetzy.engine.Align
import com.widgetzy.engine.Frame
import com.widgetzy.engine.LiveFont
import java.time.ZoneId
import java.time.temporal.WeekFields
import java.util.Locale
import kotlin.math.abs
import kotlin.math.min

internal fun Frame.alarms() = tapAll(Action(Kind.ALARMS), "Open clock")

/** The city in a zone id: "America/New_York" is New York. */
internal fun cityOf(zone: String) = zone.substringAfterLast('/').replace('_', ' ')

/** Side of the largest square dial, and its top left corner. */
internal fun Frame.dial(margin: Float = 12f): Triple<Float, Float, Float> {
    val side = min(w, h) - margin * 2
    return Triple((w - side) / 2, (h - side) / 2, side)
}

internal val CLOCKS: Map<String, Layout> = mapOf(
    "clock-stack" to {
        val size = min(h * 0.5f, w * 0.60f)
        time(cx, cy - size * 0.385f, size, "HH", "hh", font = LiveFont.BLACK)
        time(cx, cy + size * 0.385f, size, "mm", "mm", look.accent, LiveFont.BLACK)
        alarms()
    },
    "clock-wide" to {
        time(M + 4, cy, 58f, font = LiveFont.CONDENSED, align = Align.LEFT)
        val x = w - M - 4
        text(it.now.say("EEEE"), x, cy - 3, 17f, align = Align.RIGHT)
        text(it.now.say("d MMMM"), x, cy + 17, 15f, look.muted, 500, Align.RIGHT)
        alarms()
    },
    "clock-thin" to {
        time(cx, h * 0.42f, 96f, font = LiveFont.THIN)
        val step = (w - M * 2) / 24
        for (hour in 0..23) {
            val x = M + step * (hour + 0.5f)
            val tall = if (hour % 6 == 0) 18f else 10f
            stroke(x, h - M - tall, x, h - M, if (hour <= it.now.hour) look.accent else look.track, 3f)
        }
        alarms()
    },
    "clock-split" to {
        val gap = 8f
        val width = (w - 24 - gap) / 2
        for (side in 0..1) {
            val x = 12 + side * (width + gap)
            box(x, 12f, width, h - 24, if (side == 0) look.panel else look.accent, 22f)
            clock(
                x, 12f, width, h - 24, 100f, if (side == 0) "HH" else "mm", if (side == 0) "h" else "mm",
                if (side == 0) look.text else look.onAccent, LiveFont.CONDENSED,
            )
        }
        alarms()
    },
    "clock-sentence" to { data ->
        val size = 26f
        val it = text("It is ", M, 40f, size, look.muted)
        text(data.now.say("EEEE"), M + it, 40f, size)
        time(M, h * 0.52f, 62f, color = look.accent, align = Align.LEFT)
        val week = data.now.get(WeekFields.of(Locale.getDefault()).weekOfWeekBasedYear())
        text("${data.now.say("d MMMM")}, week $week", M, h - 19, 18f, look.muted)
        alarms()
    },
    "clock-world" to { data ->
        val zones = data.config.zones.take(2).map { ZoneId.of(it) }
        val offsets = zones.map { data.now.withZoneSameInstant(it).offset.totalSeconds }
        zones.forEachIndexed { index, zone ->
            val x = if (index == 0) M else w - M
            val align = if (index == 0) Align.LEFT else Align.RIGHT
            val color = if (index == 0) look.text else look.accent
            text(cityOf(zone.id), x, 36f, 17f, look.muted, align = align, max = w / 2 - 24)
            time(x, 72f, 50f, color = color, align = align, zone = zone.id)
            text(data.now.withZoneSameInstant(zone).say("EEE d"), x, h - 18, 14f, look.muted, 500, align)
        }
        val minutes = abs(offsets[1] - offsets[0]) / 60
        val label = (if (offsets[1] >= offsets[0]) "+" else "−") + minutes / 60 + if (minutes % 60 > 0) ":%02d".format(minutes % 60) else " h"
        val y = 114f
        stroke(M + 4, y, w - M - 4, y, look.track, 4f)
        dot(M + 4, y, 6f, look.text)
        dot(w - M - 4, y, 6f, look.accent)
        val width = width(label, 15f, 700) + 20
        box(cx - width / 2, y - 13, width, 26f, look.accent, 13f)
        middle(label, cx, y, 15f, look.onAccent)
        alarms()
    },
    "clock-daydots" to { data ->
        time(M, 40f, 48f, align = Align.LEFT)
        val gone = (data.now.toLocalTime().dayFraction * 96).toInt()
        text("${(data.now.toLocalTime().dayFraction * 100).toInt()}%", w - M, 38f, 24f, look.accent, align = Align.RIGHT)
        text("of the day", w - M, 55f, 13f, look.muted, 500, Align.RIGHT)
        val pitch = (w - M * 2) / 24
        for (i in 0 until 96) {
            val color = if (i == gone) look.accent else if (i < gone) look.text else look.track
            // Each column is an hour, read downwards.
            dot(M + pitch * (i / 4 + 0.5f), h - M - pitch * 3.5f + pitch * (i % 4), if (i == gone) 5f else 3.8f, color)
        }
        alarms()
    },
    "clock-dayring" to { data ->
        val radius = min(w, h) / 2 - 20
        ring(cx, cy, radius, 13f, data.now.toLocalTime().dayFraction)
        ticks(cx, cy, radius - 14, radius - 11, 24, 2f) { look.track }
        time(cx, cy - 6, 32f)
        text(data.now.say("EEE d"), cx, cy + 27, 14f, look.muted, align = Align.CENTER)
        alarms()
    },
    "clock-seconds" to {
        val tab = 78f
        box(w - tab, 0f, tab, h, look.accent, 0f)
        clock(M - 6, 0f, w - tab - M + 2, h, 88f, font = LiveFont.CONDENSED)
        clock(w - tab, 0f, tab, h - 14, 42f, "ss", "ss", look.onAccent, LiveFont.CONDENSED)
        middle("sec", w - tab / 2, cy + 28, 15f, look.onAccent, 600)
        alarms()
    },
    "analog-bare" to {
        val (x, y, side) = dial(10f)
        hands(x, y, side, needle(side, 0.27f, 15f, look.text), needle(side, 0.44f, 9f, look.accent))
        alarms()
    },
    "analog-fine" to { data ->
        val (x, y, side) = dial(14f)
        val r = side / 2
        ticks(cx, cy, r - 7, r - 2, 60, 2f) { look.muted }
        ticks(cx, cy, r - 24, r - 3, 12, 6f) { look.text }
        ticks(cx, cy, r - 24, r - 3, 4, 10f) { if (it == 0) look.accent else look.text }
        text(data.now.say("EEE").uppercase(), cx, cy - r * 0.36f, 16f, look.muted, align = Align.CENTER)
        box(cx + r * 0.42f, cy - 15, 38f, 30f, look.panel, 8f)
        middle(data.now.dayOfMonth.toString(), cx + r * 0.42f + 19, cy, 18f)
        val second = sprite(10f, side) {
            stroke(5f, h * 0.58f, 5f, h * 0.07f, look.accent, 2.6f)
            dot(5f, h / 2, 5f, look.accent)
        }
        hands(x, y, side, needle(side, 0.27f, 12f, look.text), needle(side, 0.42f, 8f, look.text), second)
        alarms()
    },
    "analog-orbit" to {
        val (x, y, side) = dial(12f)
        val r = side / 2
        circle(cx, cy, r - 12, look.track, 3f)
        circle(cx, cy, r * 0.48f, look.track, 3f)
        dot(cx, cy, 5f, look.muted)
        hands(
            x, y, side,
            sprite(34f, side) { dot(w / 2, h / 2 - r * 0.48f, 17f, look.accent) },
            sprite(24f, side) { dot(w / 2, 12f, 11f, look.text) },
        )
        alarms()
    },
    "analog-disc" to {
        val (x, y, side) = dial(8f)
        val r = side / 2
        dot(cx, cy, r, look.panel)
        boxOutline(cx - 17, y + 5, 34f, 32f, look.accent, 12f, 3.5f)
        val numbers = sprite(side, side) {
            for (hour in 1..12) {
                // Set out backwards, so that turning the disc clockwise brings the next hour to the top.
                canvas.save()
                canvas.rotate(-30f * hour, w / 2, h / 2)
                middle(hour.toString(), w / 2, 21f, 19f)
                canvas.restore()
            }
        }
        val none = sprite(1f, 1f) {}
        hands(x, y, side, numbers, none)
        time(cx, cy + 6, 50f, "mm", "mm")
        alarms()
    },
    "analog-date" to { data ->
        val side = h - 24
        val middle = 12 + side / 2
        val r = side / 2
        dot(middle, cy, r, look.panel)
        listOf("12", "3", "6", "9").forEachIndexed { i, label ->
            val (x, y) = polar(middle, cy, r - 16, i * 90f)
            middle(label, x, y, 18f)
        }
        hands(12f, 12f, side, needle(side, 0.24f, 9f, look.text), needle(side, 0.36f, 6f, look.accent))
        val left = 24 + side
        text(data.now.say("MMMM"), left, 40f, 22f, max = w - left - M)
        val first = data.now.toLocalDate().with(WeekFields.of(Locale.getDefault()).dayOfWeek(), 1)
        val cell = (w - left - M) / 4
        for (i in 0..6) {
            val day = first.plusDays(i.toLong())
            val x = left + cell * (i % 4 + 0.5f)
            val y = 76f + i / 4 * 46
            val today = day == data.now.toLocalDate()
            if (today) box(x - 15, y - 13, 30f, 41f, look.accent, 10f)
            middle(day.atStartOfDay(data.now.zone).say("EEEEE"), x, y - 2, 11f, if (today) look.onAccent else look.muted, 600)
            middle(day.dayOfMonth.toString(), x, y + 16, 16f, if (today) look.onAccent else look.text, 600)
        }
        alarms()
    },
    "analog-sector" to {
        val (x, y, side) = dial(12f)
        val r = side / 2
        circle(cx, cy, r - 5, look.track, 8f)
        ticks(cx, cy, r * 0.70f, r * 0.76f, 12, 3f) { look.muted }
        hands(
            x, y, side,
            sprite(side, side) { wedge(w / 2, h / 2, r * 0.62f, -15f, 30f, look.accent) },
            sprite(18f, side) { box(1f, 0f, 16f, 22f, look.text, 8f) },
        )
        alarms()
    },
)

/** An upright hand on a narrow strip whose middle is the pivot. */
internal fun Frame.needle(side: Float, length: Float, width: Float, color: Int) = sprite(width + 2, side) {
    stroke(w / 2, h / 2, w / 2, h * (0.5f - length) + width / 2, color, width)
}


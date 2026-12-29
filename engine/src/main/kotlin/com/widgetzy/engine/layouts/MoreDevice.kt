package com.widgetzy.engine.layouts

import com.widgetzy.data.Action
import com.widgetzy.data.Action.Kind
import com.widgetzy.data.Battery
import com.widgetzy.data.Device
import com.widgetzy.data.Link
import com.widgetzy.data.Torch
import com.widgetzy.engine.Align
import com.widgetzy.engine.Frame
import java.time.Duration
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private fun Frame.torch(on: Boolean) = tapAll(Action(Kind.TORCH, if (on) "off" else ""), if (on) "Turn the flashlight off" else "Turn the flashlight on")

private fun size(bytes: Long) = if (bytes >= 1_000_000_000) "%.1f GB".format(gigabytes(bytes)) else "${bytes / 1_000_000} MB"

private fun Battery.words() = fullInMinutes?.let { "full in ${Duration.ofMinutes(it.toLong()).words()}" } ?: if (charging) "charging" else "not charging"

private fun Device.speed(value: Int?) = value?.let { "$it" } ?: "–"

/** Level as steps that can be tapped to set it. */
private fun Frame.steps(stream: String, level: Int, most: Int, x: Float, y: Float, width: Float, height: Float, count: Int, label: String) {
    val step = width / count
    val lit = (level * count / most.toFloat()).roundToInt()
    for (i in 0 until count) {
        box(x + step * i + 1.5f, y, step - 3, height, if (i < lit) look.accent else look.track, min(6f, step / 3))
        // The first step also turns it off when it is the only one lit.
        val percent = if (i == 0 && lit == 1) 0 else (i + 1) * 100 / count
        tap(x + step * i, y - 6, step, height + 12, Action(Kind.VOLUME, "$stream=$percent"), "$label volume to $percent percent")
    }
}

internal val MORE_DEVICE: Map<String, Layout> = mapOf(
    "torch" to {
        val on = Torch.on
        // A torch from the side, with its beam when it is lit.
        if (on) path(look.accent(0.35f)) {
            moveTo(cx - 24, 62f)
            lineTo(cx - 62, 0f)
            lineTo(cx + 62, 0f)
            lineTo(cx + 24, 62f)
            close()
        }
        box(cx - 27, 58f, 54f, 17f, if (on) look.accent else look.text, 6f)
        path(if (on) look.accent else look.text) {
            moveTo(cx - 25, 77f)
            lineTo(cx + 25, 77f)
            lineTo(cx + 14, 92f)
            lineTo(cx - 14, 92f)
            close()
        }
        box(cx - 14, 92f, 28f, 42f, if (on) look.accent else look.text, 7f)
        box(cx - 4, 101f, 8f, 13f, if (on) look.onAccent else look.top, 4f)
        text(if (on) "On" else "Off", w - 14, h - 14, 16f, look.muted, align = Align.RIGHT)
        torch(on)
    },
    "torch-strip" to {
        val on = Torch.on
        // The whole strip is the switch.
        box(8f, 8f, w - 16, h - 16, if (on) look.accent else look.panel, 28f)
        val x = if (on) w - 36 else 36f
        dot(x, cy, 23f, if (on) look.onAccent else look.text)
        icon(if (on) "flashlight" else "flashlight-off", x, cy, 23f, if (on) look.accent else look.top)
        middle(if (on) "Flashlight on" else "Flashlight", if (on) 30f else 72f, cy, 19f, if (on) look.onAccent else look.text, 700, Align.LEFT)
        torch(on)
    },
    "ringer" to { data ->
        val sound = data.sound!!
        val modes = listOf(Triple("bell", "Ring", sound.ringing), Triple("vibrate", "Vibrate", sound.vibrating))
        modes.forEachIndexed { i, (icon, label, on) ->
            val y = 10 + i * (h - 16) / 2
            val height = (h - 26) / 2
            box(10f, y, w - 20, height, if (on) look.accent else look.panel, 24f)
            val color = if (on) look.onAccent else look.text
            icon(icon, 38f, y + height / 2, 24f, color)
            middle(label, 60f, y + height / 2, 18f, color, align = Align.LEFT, max = w - 74)
            tap(0f, i * h / 2, w, h / 2, Action(Kind.RINGER, if (i == 0) "ring" else "vibrate"), label)
        }
    },
    "volume-board" to { data ->
        val streams = data.sound!!.streams
        val names = listOf(Triple("media", "Media", "music"), Triple("ring", "Ring", "bell"), Triple("alarm", "Alarm", "alarm-clock"), Triple("call", "Calls", "phone"))
        val row = (h - 16) / 4
        names.forEachIndexed { i, (stream, label, icon) ->
            val volume = streams.getValue(stream)
            val y = 8 + row * (i + 0.5f)
            icon(icon, 26f, y, 19f, look.muted)
            steps(stream, volume.level, volume.max, 46f, y - 10, w - 60, 20f, 10, label)
        }
    },
    "volume-media" to { data ->
        val volume = data.volume!!
        val part = volume.level / volume.max.toFloat()
        // Fourteen bars that grow, like a volume wedge.
        icon(if (volume.level == 0) "volume-x" else if (part < 0.5f) "volume-1" else "volume-2", 32f, cy, 25f, look.accent)
        val count = 14
        val left = 58f
        val step = (w - left - 14) / count
        val lit = (part * count).roundToInt()
        for (i in 0 until count) {
            val height = 12 + 34f * i / (count - 1)
            box(left + step * i + 2, cy + 23 - height, step - 4, height, if (i < lit) look.accent else look.track, 5f)
            tap(left + step * i, 0f, step, h, Action(Kind.VOLUME, "media=${(i + 1) * 100 / count}"), "Media volume to ${(i + 1) * 100 / count} percent")
        }
        tap(0f, 0f, left, h, Action(Kind.VOLUME, "media=0"), "Mute media")
    },
    "battery-cell" to { data ->
        val battery = data.battery!!
        // One upright cell, filled to the charge.
        val top = 26f
        val height = h - 40
        box(cx - 16, 12f, 32f, 14f, look.muted, 5f)
        boxOutline(cx - 41, top, 82f, height, look.muted, 17f, 4f)
        val room = height - 14
        val fill = max(12f, room * battery.percent / 100)
        box(cx - 34, top + 7 + room - fill, 68f, fill, look.accent, 11f)
        middle("${battery.percent}", cx, top + height / 2, 31f, if (battery.percent > 58) look.onAccent else look.text, 800)
        if (battery.charging) icon("zap", w - 20, 24f, 20f, look.accent, true)
        settings("battery", "Battery at ${battery.percent} percent. Battery settings")
    },
    "battery-words" to { data ->
        val battery = data.battery!!
        val saver = battery.percent <= 20 && !battery.charging
        sentence(
            "Battery at *!${battery.percent}%*, *${battery.words()}*, " +
                (if (battery.celsius >= 40) "running *hot*" else if (battery.celsius <= 5) "very *cold*" else "a normal *${battery.celsius.roundToInt()} °C*") + if (saver) ". *Charge soon*." else ".",
        )
        settings("battery", "Battery settings")
    },
    "battery-dots" to { data ->
        val battery = data.battery!!
        // A hundred dots, one for each percent.
        val left = 94f
        val step = min((w - left - 12) / 20, (h - 18) / 5)
        for (i in 0 until 100) {
            dot(left + step * (i / 5 + 0.5f), cy + step * (i % 5 - 2), step * 0.34f, if (i < battery.percent) look.accent else look.track)
        }
        middle("${battery.percent}", 48f, cy, fit("${battery.percent}", 64f, 38f, 800), weight = 800)
        settings("battery", "Battery settings")
    },
    "battery-facts" to { data ->
        val battery = data.battery!!
        val facts = listOfNotNull(
            "Charge" to "${battery.percent}%", "Heat" to "%.1f°".format(battery.celsius),
            if (battery.volts > 0) "Volts" to "%.2f".format(battery.volts) else null,
            battery.current?.let { "Milliamps" to "$it".replace('-', '−') },
            if (battery.health.isNotEmpty()) "Health" to battery.health else null, battery.cycles?.let { "Cycles" to "$it" },
        )
        val columns = if (facts.size > 4) 3 else 2
        val rows = (facts.size + columns - 1) / columns
        val width = (w - 16) / columns
        val height = (h - 16) / rows
        facts.forEachIndexed { i, (name, value) ->
            val x = 8 + width * (i % columns)
            val y = 8 + height * (i / columns)
            box(x + 3, y + 3, width - 6, height - 6, if (i == 0) look.accent else look.panel, 17f)
            val color = if (i == 0) look.onAccent else look.text
            text(value, x + 13, y + height / 2 + 4, fit(value, width - 24, 25f), color, 700)
            text(name, x + 13, y + height / 2 + 22, 13f, if (i == 0) color else look.muted, 500)
        }
        settings("battery", "Battery settings")
    },
    "storage-bar" to { data ->
        val storage = data.storage!!
        text("${gigabytes(storage.free).roundToInt()} GB", M, 46f, 36f, weight = 700)
        text("free of ${gigabytes(storage.total).roundToInt()} GB", M, 69f, 15f, look.muted, 500)
        text("${(storage.fraction * 100).roundToInt()}%", w - M, 43f, 26f, look.accent, 700, Align.RIGHT)
        text("used", w - M, 63f, 14f, look.muted, 500, Align.RIGHT)
        // Slanted stripes for what is used, like tape on a box.
        val shape = android.graphics.Path().apply { addRoundRect(M, h - 64, w - M, h - 20, 14f, 14f, android.graphics.Path.Direction.CW) }
        canvas.save()
        canvas.clipPath(shape)
        box(M, h - 64, w - M * 2, 44f, look.track, 0f)
        canvas.clipRect(M, h - 64, M + (w - M * 2) * storage.fraction, h - 20)
        box(M, h - 64, w - M * 2, 44f, look.accent, 0f)
        var x = M - 40
        while (x < w) {
            stroke(x, h - 14, x + 40, h - 70, 0x22000000, 9f, false)
            x += 22
        }
        canvas.restore()
        settings("storage", "Storage settings")
    },
    "phone-rings" to { data ->
        val rings = listOf(
            Triple("Battery", data.battery?.percent?.div(100f) ?: 0f, look.accent), Triple("Storage", data.storage!!.fraction, mix(look.accent, look.text, 0.45f)),
            Triple("Memory", data.memory!!.fraction, look.text),
        )
        val r = min(w, h) / 2 - 15
        rings.forEachIndexed { i, (_, part, color) -> ring(cx, cy, r - i * 18, 13f, part, color) }
        middle("${(rings[0].second * 100).roundToInt()}", cx, cy, 20f)
        settings("about", rings.joinToString { (name, part) -> "$name ${(part * 100).roundToInt()} percent" })
    },
    "uptime" to { data ->
        val up = Duration.ofMillis(data.device!!.uptime)
        val days = up.toDays()
        text("awake for", 14f, 32f, 15f, look.muted)
        text(if (days > 0) "$days" else "${up.toHours()}", 12f, 92f, fit("$days", w - 70, 66f, 800), weight = 800)
        text(if (days > 0) (if (days == 1L) "day" else "days") else "hours", w - 14, 91f, 16f, look.muted, align = Align.RIGHT)
        // The part of the current day since the start, hour by hour.
        val step = (w - 26) / 24
        for (i in 0 until 24) stroke(13 + step * (i + 0.5f), h - 44, 13 + step * (i + 0.5f), h - 30, if (i < up.toHours() % 24) look.accent else look.track, 3.2f)
        text(if (days > 0) "and ${up.toHours() % 24} hours" else "and ${up.toMinutes() % 60} minutes", 14f, h - 12, 13f, look.muted, 500)
        settings("about", "Awake for ${up.words()}. About phone")
    },
    "device-card" to { data ->
        val device = data.device!!
        box(16f, 16f, 66f, h - 32, look.accent, 17f)
        box(22f, 22f, 54f, h - 44, look.top, 12f)
        dot(49f, 32f, 3.5f, look.accent)
        middle(device.android, 49f, cy + 2, fit(device.android, 42f, 34f, 800), weight = 800)
        val x = 100f
        text(device.maker, x, 36f, 15f, look.accent, max = w - x - 12)
        text(device.model, x, 62f, fit(device.model, w - x - 14, 25f).coerceAtLeast(16f), weight = 700, max = w - x - 12)
        val rows = listOf("Android" to device.android, "Security" to device.patch, "Memory" to "${gigabytes(data.memory!!.total).roundToInt()} GB")
        rows.forEachIndexed { i, (name, value) ->
            text(name, x, 92f + i * 22, 14f, look.muted, 500)
            text(value, w - 16, 92f + i * 22, 14f, align = Align.RIGHT, max = 120f)
        }
        settings("about", "About phone")
    },
    "network" to { data ->
        val device = data.device!!
        val on = device.link != Link.NONE
        // Rings of signal spreading from the icon.
        for (i in 1..3) circle(cx, 62f, 25f + i * 9, if (on) look.accent(0.6f - i * 0.15f) else look.track, 3f)
        dot(cx, 62f, 25f, if (on) look.accent else look.panel)
        icon(device.link.icon, cx, 62f, 26f, if (on) look.onAccent else look.muted)
        box(0f, h - 40, w, 40f, look.bottom, 0f)
        text(device.link.label, cx, h - 26, 18f, weight = 700, align = Align.CENTER)
        text(if (!on) "no connection" else listOfNotNull(if (device.vpn) "VPN" else null, if (device.metered) "metered" else "unmetered").joinToString(", "), cx, h - 9, 13f, look.muted, 500, Align.CENTER)
        settings("wifi", "${device.link.label}. Network settings")
    },
    "data-used" to { data ->
        val device = data.device!!
        val wifi = max(0L, device.allData - device.mobileData)
        text("Data since restart", M, 31f, 15f, look.muted)
        text(size(device.allData), M - 1, 71f, 38f, weight = 800)
        text("over ${Duration.ofMillis(device.uptime).let { if (it.toHours() >= 48) "${it.toDays()} days" else it.words() }}", w - M, 31f, 14f, look.muted, 500, Align.RIGHT)
        val width = w - M * 2
        val part = if (device.allData > 0) device.mobileData / device.allData.toFloat() else 0f
        val split = (width * (1 - part)).coerceIn(8f, width - 8)
        box(M, 86f, split - 2, 26f, look.accent, 8f)
        box(M + split + 2, 86f, width - split - 2, 26f, look.text, 8f)
        dot(M + 5, h - 21, 5f, look.accent)
        middle("Wi-Fi ${size(wifi)}", M + 17, h - 21, 14f, look.text, 600, Align.LEFT)
        middle("Mobile ${size(device.mobileData)}", w - M, h - 21, 14f, look.text, 600, Align.RIGHT)
        dot(w - M - width("Mobile ${size(device.mobileData)}", 14f) - 12, h - 21, 5f, look.text)
        settings("data", "Data use")
    },
    "link-speed" to { data ->
        val device = data.device!!
        // Log scale: 1, 10, 100 and 1000 megabits are evenly spaced.
        listOf("arrow-down" to device.down, "arrow-up" to device.up).forEachIndexed { i, (icon, value) ->
            val x = 20 + i * (w - 16) / 2
            val width = w / 2 - 32
            val color = if (i == 0) look.accent else look.text
            icon(icon, x + 9, 28f, 18f, color, stroke = 2.8f)
            middle(device.speed(value), x + 24, 28f, 26f, align = Align.LEFT)
            text("Mb/s", x + width, 35f, 13f, look.muted, 500, Align.RIGHT)
            box(x, 50f, width, 9f, look.track, 5f)
            if (value != null) box(x, 50f, width * (ln(value.toFloat().coerceAtLeast(1f)) / ln(1000f)).coerceIn(0.06f, 1f), 9f, color, 5f)
        }
        settings("wifi", "Connection allows about ${device.speed(device.down)} megabits down and ${device.speed(device.up)} up")
    },
    "dashboard" to { data ->
        val battery = data.battery
        val storage = data.storage!!
        val memory = data.memory!!
        val device = data.device!!
        val gap = 6f
        val half = (w - 20 - gap) / 2
        val tall = (h - 20 - gap) * 0.58f
        // Battery as a filling tile.
        val charge = battery?.percent ?: 0
        val tile = android.graphics.Path().apply { addRoundRect(10f, 10f, 10 + half, 10 + tall, 24f, 24f, android.graphics.Path.Direction.CW) }
        canvas.save()
        canvas.clipPath(tile)
        box(10f, 10f, half, tall, look.panel, 0f)
        box(10f, 10 + tall * (1 - charge / 100f), half, tall, look.accent, 0f)
        canvas.restore()
        text(if (battery == null) "–" else "$charge%", 24f, tall - 16, 42f, if (charge > 30) look.onAccent else look.text, 800)
        text("Battery", 24f, tall, 15f, if (charge > 12) look.onAccent else look.text)
        tap(10f, 10f, half, tall, Action(Kind.SETTINGS, "battery"), "Battery $charge percent")
        // Storage and memory share the right column.
        val x = 10 + half + gap
        val small = (tall - gap) / 2
        listOf(Triple("Storage", storage, "storage"), Triple("Memory", memory, "about")).forEachIndexed { i, (name, usage, page) ->
            val y = 10 + i * (small + gap)
            box(x, y, half, small, look.panel, 22f)
            text(name, x + 14, y + 26, 14f, look.muted)
            text("${(usage.fraction * 100).roundToInt()}%", x + half - 14, y + 27, 18f, align = Align.RIGHT)
            text("%.0f GB free".format(gigabytes(usage.free)), x + 14, y + 48, 14f)
            box(x + 14, y + small - 18, half - 28, 7f, look.track, 4f)
            box(x + 14, y + small - 18, (half - 28) * usage.fraction, 7f, look.accent, 4f)
            tap(x, y, half, small, Action(Kind.SETTINGS, page), "$name settings")
        }
        val y = 10 + tall + gap
        val height = h - y - 10
        box(10f, y, w - 20, height, look.panel, 24f)
        icon(device.link.icon, 38f, y + height * 0.30f, 24f, look.accent)
        middle(device.link.label, 60f, y + height * 0.30f, 18f, align = Align.LEFT)
        if (device.down != null) middle("${device.down} Mb/s", w - 26, y + height * 0.30f, 15f, look.muted, 600, Align.RIGHT)
        val facts = listOf(Duration.ofMillis(device.uptime).let { if (it.toDays() > 0) "${it.toDays()} d" else "${it.toHours()} h" } to "awake", (battery?.let { "%.0f°".format(it.celsius) } ?: "–") to "battery", size(device.allData) to "data")
        facts.forEachIndexed { i, (value, name) ->
            val at = 26 + (w - 40) / 3 * i
            text(value, at, y + height * 0.70f, 20f, weight = 700)
            text(name, at, y + height * 0.87f, 13f, look.muted, 500)
        }
        tap(10f, y, w - 20, height, Action(Kind.SETTINGS, "wifi"), "Network settings")
    },
)

internal val MORE_SENSORS: Map<String, Layout> = mapOf(
    "compass-strip" to { data ->
        val heading = data.config.reading?.heading
        path(look.accent) {
            moveTo(cx - 7, 0f)
            lineTo(cx + 7, 0f)
            lineTo(cx, 10f)
            close()
        }
        if (heading == null) {
            middle("Tap to measure", cx, cy + 3, 18f, look.muted, 600)
        } else {
            // A tape of 120 degrees with the heading in the middle.
            val scale = (w - 20) / 120
            for (degree in -60..60) {
                val at = (heading.roundToInt() + degree).mod(360)
                if (at % 5 != 0) continue
                val x = cx + (degree + heading.roundToInt() - heading) * scale
                if (x < 8 || x > w - 8) continue
                val main = at % 45 == 0
                stroke(x, 14f, x, if (main) 32f else if (at % 15 == 0) 26f else 21f, if (main) look.text else look.muted, if (main) 3.4f else 2f)
                if (main) text(listOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")[at / 45], x, 49f, 15f, if (at == 0) look.accent else look.text, 700, Align.CENTER)
            }
            val label = "${heading.roundToInt() % 360}°"
            text(label, 14f, h - 7, 15f, look.accent, 700)
            text(data.taken(), w - 14, h - 7, 12f, look.muted, 500, Align.RIGHT)
        }
        tapAll(Action(Kind.SENSOR), "Take a new compass reading")
    },
    "light-meter" to { data ->
        val lux = data.config.reading?.light
        // Eight rays that come on one by one, each about three times as bright as the last.
        val part = lux?.let { (ln(it + 1) / ln(50_000f)).coerceIn(0f, 1f) } ?: 0f
        val lit = (part * 12).roundToInt()
        for (i in 0 until 12) {
            val (x1, y1) = polar(cx, 56f, 29f, i * 30f)
            val (x2, y2) = polar(cx, 56f, 42f, i * 30f)
            stroke(x1, y1, x2, y2, if (i < lit) look.accent else look.track, 6f)
        }
        dot(cx, 56f, 21f, if (lux == null) look.panel else mix(look.panel, look.accent, 0.25f + part * 0.75f))
        if (lux == null) {
            text("Tap to measure", cx, h - 16, 15f, look.muted, align = Align.CENTER)
        } else {
            val name = if (lux < 10) "dark" else if (lux < 100) "dim" else if (lux < 1000) "indoor light" else if (lux < 10_000) "daylight" else "full sun"
            text("%,d lux".format(lux.roundToInt()), 14f, h - 27, 19f, weight = 700)
            text(name, 14f, h - 10, 13f, look.muted, 500)
            text(data.taken(), w - 14, h - 10, 13f, look.muted, 500, Align.RIGHT)
        }
        tapAll(Action(Kind.SENSOR), "Take a new light reading")
    },
    "barometer" to { data ->
        val pressure = data.config.reading?.pressure
        // A column of mercury against a scale from 960 to 1060.
        val top = 16f
        val bottom = h - 18
        fun y(value: Float) = bottom - (bottom - top) * ((value - 960) / 100).coerceIn(0f, 1f)
        box(18f, top - 4, 20f, bottom - top + 8, look.track, 10f)
        for (i in 0..10) stroke(44f, y(960f + i * 10), if (i % 5 == 0) 58f else 51f, y(960f + i * 10), if (i % 5 == 0) look.text else look.muted, 2.2f)
        if (pressure == null) {
            text("Tap to", 72f, cy - 2, 16f, look.muted)
            text("measure", 72f, cy + 18, 16f, look.muted)
        } else {
            box(18f, y(pressure), 20f, bottom + 4 - y(pressure), look.accent, 10f)
            // The height that pressure would mean on an average day.
            val height = 44_330 * (1 - Math.pow(pressure / 1013.25, 0.1903))
            text("${pressure.roundToInt()}", 70f, 54f, fit("${pressure.roundToInt()}", w - 82, 38f, 800), weight = 800)
            text("hPa", 71f, 74f, 14f, look.muted)
            text("${if (height < 0) "−" else ""}${abs(height).roundToInt()} m", 71f, h - 42, 18f, look.accent, 700)
            text("std. height", 71f, h - 25, 12f, look.muted, 500)
            text(data.taken(), w - 12, h - 9, 12f, look.muted, 500, Align.RIGHT)
        }
        tapAll(Action(Kind.SENSOR), "Take a new pressure reading")
    },
    "magnet" to { data ->
        val field = data.config.reading?.magnet
        // The two poles, with more field lines the stronger it is.
        val lines = field?.let { (1 + it / 25).toInt().coerceIn(1, 6) } ?: 0
        for (i in 0 until 6) {
            val reach = 12f + i * 8
            outline(if (i < lines) look.accent(1f - i * 0.12f) else look.track, 2.4f) { addArc(cx - 30 - reach * 0.6f, 52 - reach * 0.78f, cx + 30 + reach * 0.6f, 52 + reach * 0.78f, 180f, 180f) }
        }
        box(cx - 42, 52f, 42f, 24f, look.accent, 0f)
        box(cx, 52f, 42f, 24f, look.text, 0f)
        middle("N", cx - 21, 64f, 16f, look.onAccent)
        middle("S", cx + 21, 64f, 16f, look.top)
        if (field == null) {
            text("Tap to measure", cx, h - 24, 15f, look.muted, align = Align.CENTER)
        } else {
            text("${field.roundToInt()}", 14f, h - 27, 33f, weight = 800)
            text("µT", 18 + width("${field.roundToInt()}", 33f, 800), h - 27, 15f, look.muted)
            text(if (field > 100) "metal or magnet" else if (field < 20) "weak" else "normal", 14f, h - 10, 13f, look.muted, 500)
            text(data.taken(), w - 14, h - 10, 13f, look.muted, 500, Align.RIGHT)
        }
        tapAll(Action(Kind.SENSOR), "Take a new magnetic reading")
    },
)

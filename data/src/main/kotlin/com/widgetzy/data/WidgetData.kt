package com.widgetzy.data

import android.graphics.Bitmap
import com.widgetzy.catalog.WidgetConfig
import java.time.ZonedDateTime

/** What a tap does. Kinds up to [Kind.REFRESH] run in the background; the rest open something. */
data class Action(val kind: Kind, val arg: String = "") {
    enum class Kind {
        CALC, MUSIC, VOLUME, COUNT, TASK, HABIT, PHOTO_NEXT, STOPWATCH, STOPWATCH_RESET, PLAY, ADJUST, TYPE, RINGER, SEEK, REFRESH,
        CONFIGURE, SENSOR, ALARMS, SET_ALARM, NAP, TIMER, CAMERA, VIDEO, GALLERY, SEARCH, VOICE, LENS,
        URL, APP, PLAYER, SETTINGS, EVENT, NEW_EVENT, CALENDAR, TORCH, FOCUS, DIAL, MESSAGE, ROUTE, NEARBY, EMAIL, ASSIST, SELFIE, SHARE,
        ;

        val inBackground get() = ordinal <= REFRESH.ordinal
    }
}

enum class Access { MUSIC, CALENDAR }

/** A placed widget only ever draws [Ready] data; everything else is shown as a clear message. */
sealed interface DataState {
    data class Ready(val data: WidgetData) : DataState

    data class NeedsSetup(val message: String) : DataState

    data class NeedsPermission(val access: Access, val message: String) : DataState

    data class Unavailable(val message: String, val action: Action? = null, val icon: String = "circle-alert") : DataState
}

class WidgetData(
    val now: ZonedDateTime,
    val config: WidgetConfig,
    val is24Hour: Boolean = true,
    val nextAlarm: ZonedDateTime? = null,
    val weather: Weather? = null,
    val sky: Sky? = null,
    val music: Music? = null,
    val volume: Volume? = null,
    val battery: Battery? = null,
    val batteryLog: List<BatterySample> = emptyList(),
    val storage: Usage? = null,
    val memory: Usage? = null,
    val events: List<Event> = emptyList(),
    val photos: List<Bitmap> = emptyList(),
    val apps: List<AppEntry> = emptyList(),
    val sound: Sound? = null,
    val device: Device? = null,
    /** Everything in the six weeks a month view can show. */
    val month: List<Event> = emptyList(),
    /** How far a result animation has run, from 0 to 1, or null when nothing moves. */
    val motion: Float? = null,
)

data class Music(
    val title: String,
    val artist: String,
    val album: String,
    val art: Bitmap?,
    val playing: Boolean,
    /** Position in milliseconds at the moment of reading; null when the player doesn't report it. */
    val position: Long?,
    val duration: Long?,
    val speed: Float = 1f,
    val app: String = "",
) {
    val progress: Float
        get() = if (position == null || duration == null || duration <= 0) 0f else (position.toFloat() / duration).coerceIn(0f, 1f)
}

data class Volume(val level: Int, val max: Int)

data class Battery(
    val percent: Int, val charging: Boolean, val celsius: Float, val fullInMinutes: Int?,
    val volts: Float = 0f,
    /** Milliamps, positive while charging; null when the phone doesn't say. */
    val current: Int? = null,
    val health: String = "",
    val cycles: Int? = null,
    val kind: String = "",
)

data class Usage(val used: Long, val total: Long) {
    val fraction get() = if (total <= 0) 0f else (used.toFloat() / total).coerceIn(0f, 1f)
    val free get() = total - used
}

data class Event(
    val id: Long,
    val title: String,
    val start: ZonedDateTime,
    val end: ZonedDateTime,
    val allDay: Boolean,
    val color: Int,
    val place: String,
)

/** [icon] is null when the app isn't installed. */
data class AppEntry(val packageName: String, val label: String, val icon: Bitmap?)

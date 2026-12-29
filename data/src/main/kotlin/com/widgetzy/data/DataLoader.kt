package com.widgetzy.data

import android.content.ComponentName
import android.content.Context
import android.text.format.DateFormat
import com.widgetzy.catalog.Field
import com.widgetzy.catalog.Source
import com.widgetzy.catalog.WidgetConfig
import com.widgetzy.catalog.WidgetDef
import com.widgetzy.data.Action.Kind
import com.widgetzy.data.DataState.NeedsPermission
import com.widgetzy.data.DataState.NeedsSetup
import com.widgetzy.data.DataState.Ready
import com.widgetzy.data.DataState.Unavailable
import java.time.ZonedDateTime
import kotlinx.coroutines.flow.first

/** Turns a widget and its settings into something to draw, or a reason why it can't be drawn. */
class DataLoader(private val context: Context, private val stores: Stores, listener: ComponentName) {
    val weather = WeatherRepository(context, stores)
    val music = MusicSource(context, listener)
    val phone = PhoneSources(context)
    val photos = PhotoStore(context)

    suspend fun load(def: WidgetDef, config: WidgetConfig): DataState {
        missing(def, config)?.let { return NeedsSetup(it) }
        val now = ZonedDateTime.now()
        val is24 = DateFormat.is24HourFormat(context)
        val state = stores.state.data.first()
        val place = config.place ?: state.place
        fun simple() = Ready(WidgetData(now, config, is24))
        return when (def.source) {
            Source.TIME, Source.NONE, Source.ENTRY, Source.SENSOR -> simple()

            Source.ALARM -> phone.nextAlarm(now)?.let { Ready(WidgetData(now, config, is24, nextAlarm = it)) }
                ?: Unavailable("No alarm set. Tap to add one", Action(Kind.SET_ALARM), "alarm-clock-plus")

            Source.WEATHER -> {
                if (place == null) return NeedsSetup("Choose a place")
                val saved = weather.cached(place)
                val weather = saved?.let { Weather.from(it, place, now, state.fahrenheit) }
                when {
                    weather != null -> Ready(WidgetData(now, config, is24, weather = weather))
                    saved == null -> Unavailable("Getting the forecast", Action(Kind.REFRESH), "refresh-cw")
                    else -> Unavailable("No forecast. Tap to try again", Action(Kind.REFRESH), "cloud")
                }
            }

            Source.SKY -> if (place == null && Field.PLACE in def.fields) {
                NeedsSetup("Choose a place")
            } else {
                Ready(WidgetData(now, config, is24, sky = Sky(now, place)))
            }

            Source.MUSIC -> if (!music.hasAccess()) {
                NeedsPermission(Access.MUSIC, "Allow access to what's playing")
            } else {
                music.read()?.let { Ready(WidgetData(now, config, is24, music = it)) }
                    ?: Unavailable("Nothing is playing", Action(Kind.PLAYER), "music")
            }

            Source.VOLUME -> Ready(WidgetData(now, config, is24, volume = phone.volume()))

            Source.BATTERY -> {
                val battery = phone.battery() ?: return Unavailable("Battery level isn't available", Action(Kind.REFRESH), "battery")
                Ready(WidgetData(now, config, is24, battery = battery, batteryLog = stores.cache.data.first().battery))
            }

            Source.DEVICE -> Ready(WidgetData(now, config, is24, storage = phone.storage(), memory = phone.memory()))

            Source.CALENDAR -> if (!phone.canReadCalendar()) {
                NeedsPermission(Access.CALENDAR, "Allow calendar access")
            } else {
                Ready(WidgetData(now, config, is24, events = phone.events(now)))
            }

            Source.PHOTOS -> {
                val side = if (def.id in SINGLE_PHOTO) 1080 else 540
                val start = config.photoIndex.mod(config.photos.size)
                val names = config.photos.drop(start) + config.photos.take(start)
                val loaded = names.take(if (def.id in SINGLE_PHOTO) 1 else 5).mapNotNull { photos.load(it, side) }
                if (loaded.isEmpty()) NeedsSetup("Choose photos") else Ready(WidgetData(now, config, is24, photos = loaded))
            }

            Source.APPS -> {
                val chosen = if (def.id == "google-apps") GOOGLE_APPS else config.apps.associateWith { null }
                Ready(WidgetData(now, config, is24, apps = chosen.map { (id, name) -> phone.app(id, name, 144) }))
            }
        }
    }

    /** The first thing the user still has to fill in, if any. */
    private fun missing(def: WidgetDef, config: WidgetConfig): String? = when {
        Field.PHOTOS in def.fields && config.photos.isEmpty() -> "Choose photos"
        Field.ZONES in def.fields && config.zones.size < 2 -> "Choose two cities"
        Field.APPS in def.fields && config.apps.isEmpty() -> "Choose your apps"
        Field.DATE in def.fields && config.date == null -> "Choose a date"
        Field.TEXT in def.fields && config.text.isBlank() -> "Write your note"
        Field.TASKS in def.fields && config.tasks.isEmpty() -> "Add your first task"
        else -> null
    }

    companion object {
        val SINGLE_PHOTO = setOf("photo-frame", "photo-polaroid", "photo-clock")

        val GOOGLE_APPS = linkedMapOf(
            "com.google.android.gm" to "Gmail",
            "com.google.android.apps.maps" to "Maps",
            "com.google.android.youtube" to "YouTube",
            "com.google.android.apps.photos" to "Photos",
            "com.android.chrome" to "Chrome",
            "com.google.android.apps.docs" to "Drive",
            "com.google.android.calendar" to "Calendar",
            "com.android.vending" to "Play Store",
        )
    }
}

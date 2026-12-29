package com.widgetzy.data

import android.Manifest
import android.annotation.SuppressLint
import android.app.ActivityManager
import android.app.AlarmManager
import android.app.usage.StorageStatsManager
import android.content.ComponentName
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.location.Geocoder
import android.location.LocationManager
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.BatteryManager
import android.os.Build
import android.os.SystemClock
import android.os.storage.StorageManager
import android.provider.CalendarContract.Instances
import android.provider.Settings
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import androidx.core.location.LocationManagerCompat
import com.widgetzy.catalog.Place
import java.io.IOException
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.util.Locale
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

class MusicSource(private val context: Context, private val listener: ComponentName) {
    fun hasAccess(): Boolean = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners").orEmpty()
        .split(':').any { ComponentName.unflattenFromString(it) == listener }

    /** The session that is playing, or else the one used last. */
    fun controller(): MediaController? {
        if (!hasAccess()) return null
        val sessions = try {
            context.getSystemService(MediaSessionManager::class.java).getActiveSessions(listener)
        } catch (_: SecurityException) {
            return null
        }
        return sessions.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING }
            ?: sessions.firstOrNull { it.metadata != null }
    }

    fun read(): Music? {
        val controller = controller() ?: return null
        val metadata = controller.metadata ?: return null
        val title = metadata.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?: metadata.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE) ?: return null
        val state = controller.playbackState
        val playing = state?.state == PlaybackState.STATE_PLAYING
        val duration = metadata.getLong(MediaMetadata.METADATA_KEY_DURATION).takeIf { it > 0 }
        val position = state?.position?.takeIf { it >= 0 }?.let {
            val moved = if (playing) ((SystemClock.elapsedRealtime() - state.lastPositionUpdateTime) * state.playbackSpeed).toLong() else 0
            (it + moved).coerceIn(0, duration ?: Long.MAX_VALUE)
        }
        val art = metadata.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART) ?: metadata.getBitmap(MediaMetadata.METADATA_KEY_ART)
            ?: metadata.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
        return Music(
            title = title,
            artist = metadata.getString(MediaMetadata.METADATA_KEY_ARTIST)
                ?: metadata.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST).orEmpty(),
            album = metadata.getString(MediaMetadata.METADATA_KEY_ALBUM).orEmpty(),
            // Hardware bitmaps can't be drawn on the software canvas widgets use.
            art = art?.let { if (it.config == Bitmap.Config.HARDWARE) it.copy(Bitmap.Config.ARGB_8888, false) else it },
            playing = playing,
            position = position,
            duration = duration,
            speed = state?.playbackSpeed?.takeIf { it > 0 } ?: 1f,
            app = controller.packageName,
        )
    }
}

class PhoneSources(private val context: Context) {
    fun nextAlarm(now: ZonedDateTime): ZonedDateTime? = context.getSystemService(AlarmManager::class.java).nextAlarmClock
        ?.let { Instant.ofEpochMilli(it.triggerTime).atZone(now.zone) }?.takeIf { it > now }

    fun volume(): Volume {
        val audio = context.getSystemService(AudioManager::class.java)
        return Volume(audio.getStreamVolume(AudioManager.STREAM_MUSIC), audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC))
    }

    fun battery(): Battery? {
        val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) ?: return null
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
        if (level < 0 || scale <= 0) return null
        val charging = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0
        val left = if (charging && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            context.getSystemService(BatteryManager::class.java).computeChargeTimeRemaining()
        } else {
            -1L
        }
        return Battery(
            percent = level * 100 / scale,
            charging = charging,
            celsius = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) / 10f,
            fullInMinutes = if (left > 0) (left / 60_000).toInt() else null,
            volts = intent.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0).let { if (it > 1000) it / 1000f else it.toFloat() },
            // Phones disagree about the sign and some report milliamps, so both are put right here.
            current = context.getSystemService(BatteryManager::class.java).getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)
                .takeIf { it != Int.MIN_VALUE && it != 0 }?.let { kotlin.math.abs(it).let { size -> if (size > 12_000) size / 1000 else size } * if (charging) 1 else -1 },
            health = when (intent.getIntExtra(BatteryManager.EXTRA_HEALTH, 0)) {
                BatteryManager.BATTERY_HEALTH_GOOD -> "Good"
                BatteryManager.BATTERY_HEALTH_OVERHEAT -> "Too hot"
                BatteryManager.BATTERY_HEALTH_COLD -> "Too cold"
                BatteryManager.BATTERY_HEALTH_DEAD -> "Worn out"
                BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "Over voltage"
                else -> "Unknown"
            },
            cycles = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) intent.getIntExtra(BatteryManager.EXTRA_CYCLE_COUNT, 0).takeIf { it > 0 } else null,
            kind = intent.getStringExtra(BatteryManager.EXTRA_TECHNOLOGY).orEmpty(),
        )
    }

    fun storage(): Usage? = try {
        val stats = context.getSystemService(StorageStatsManager::class.java)
        val total = stats.getTotalBytes(StorageManager.UUID_DEFAULT)
        Usage(total - stats.getFreeBytes(StorageManager.UUID_DEFAULT), total)
    } catch (_: IOException) {
        null
    }

    fun memory(): Usage {
        val info = ActivityManager.MemoryInfo()
        context.getSystemService(ActivityManager::class.java).getMemoryInfo(info)
        return Usage(info.totalMem - info.availMem, info.totalMem)
    }

    fun canReadCalendar() = granted(Manifest.permission.READ_CALENDAR)

    /** Events of the whole six weeks shown around this month. */
    fun month(now: ZonedDateTime) = events(now, now.toLocalDate().withDayOfMonth(1).minusDays(7), 49)

    /** Events in [days] days, usually from the start of today through the coming week. */
    fun events(now: ZonedDateTime, start: LocalDate = now.toLocalDate(), days: Long = 8): List<Event> {
        val from = start.atStartOfDay(now.zone)
        val uri = Instances.CONTENT_URI.buildUpon().also {
            ContentUris.appendId(it, from.toInstant().toEpochMilli())
            ContentUris.appendId(it, from.plusDays(days).toInstant().toEpochMilli())
        }.build()
        val columns = arrayOf(
            Instances.EVENT_ID, Instances.TITLE, Instances.BEGIN, Instances.END, Instances.ALL_DAY, Instances.DISPLAY_COLOR,
            Instances.EVENT_LOCATION,
        )
        val cursor = context.contentResolver.query(uri, columns, "${Instances.VISIBLE} = 1", null, "${Instances.BEGIN} ASC")
        return cursor?.use {
            generateSequence { if (it.moveToNext()) it else null }.map { row ->
                val allDay = row.getInt(4) == 1
                // All-day events are stored in UTC and mean the calendar date, wherever you are.
                fun time(column: Int): ZonedDateTime {
                    val instant = Instant.ofEpochMilli(row.getLong(column))
                    return if (allDay) instant.atZone(ZoneOffset.UTC).toLocalDate().atStartOfDay(now.zone) else instant.atZone(now.zone)
                }
                Event(row.getLong(0), row.getString(1)?.ifBlank { null } ?: "Untitled", time(2), time(3), allDay, row.getInt(5), row.getString(6).orEmpty())
            }.filter { it.end > from }.sortedBy { it.start }.toList()
        }.orEmpty()
    }

    fun app(packageName: String, name: String?, iconSize: Int): AppEntry {
        val packages = context.packageManager
        return try {
            val info = packages.getApplicationInfo(packageName, 0)
            AppEntry(packageName, name ?: packages.getApplicationLabel(info).toString(), packages.getApplicationIcon(info).toBitmap(iconSize, iconSize))
        } catch (_: PackageManager.NameNotFoundException) {
            AppEntry(packageName, name ?: packageName.substringAfterLast('.'), null)
        }
    }

    /** Apps that can be opened, by name. */
    fun launchable(): List<Pair<String, String>> {
        val packages = context.packageManager
        return packages.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
            .map { it.activityInfo.packageName to it.loadLabel(packages).toString() }
            .distinctBy { it.first }.sortedBy { it.second.lowercase() }
    }

    private fun granted(permission: String) =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
}

/** City search and "where am I", using the phone's own geocoder. */
class Places(private val context: Context) {
    @Suppress("DEPRECATION") // The callback version needs Android 13.
    suspend fun search(query: String): List<Place> = withContext(Dispatchers.IO) {
        if (!Geocoder.isPresent()) return@withContext emptyList()
        try {
            Geocoder(context, Locale.getDefault()).getFromLocationName(query, 5).orEmpty().map {
                val name = it.locality ?: it.subAdminArea ?: it.adminArea ?: it.featureName ?: query
                Place(listOfNotNull(name, it.countryName).distinct().joinToString(", "), it.latitude, it.longitude)
            }.distinctBy { it.name }
        } catch (_: IOException) {
            emptyList()
        }
    }

    /** Needs approximate location, which the caller has already asked for. */
    @SuppressLint("MissingPermission")
    @Suppress("DEPRECATION")
    suspend fun here(): Place? {
        val manager = context.getSystemService(LocationManager::class.java)
        val provider = manager.getProviders(true).let { on ->
            listOf(LocationManager.NETWORK_PROVIDER, "fused", LocationManager.PASSIVE_PROVIDER).firstOrNull { it in on }
        } ?: return null
        val location = try {
            withTimeoutOrNull(12_000) {
                suspendCancellableCoroutine { next ->
                    LocationManagerCompat.getCurrentLocation(manager, provider, null as android.os.CancellationSignal?, Runnable::run) {
                        if (next.isActive) next.resume(it)
                    }
                }
            } ?: manager.getLastKnownLocation(provider)
        } catch (_: SecurityException) {
            null
        } ?: return null
        val name = withContext(Dispatchers.IO) {
            try {
                Geocoder(context, Locale.getDefault()).getFromLocation(location.latitude, location.longitude, 1)?.firstOrNull()
                    ?.let { it.locality ?: it.subAdminArea ?: it.adminArea }
            } catch (_: IOException) {
                null
            }
        }
        return Place(name ?: "Here", location.latitude, location.longitude)
    }
}

/** The date an event or widget is about, in days from today. */
fun daysUntil(epochDay: Long, today: LocalDate): Int = (epochDay - today.toEpochDay()).toInt()

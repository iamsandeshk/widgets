package com.widgetzy.engine

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.ActivityNotFoundException
import android.content.ContentUris
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.provider.MediaStore
import android.provider.Settings
import android.widget.Toast
import com.widgetzy.catalog.Focus
import com.widgetzy.data.Action.Kind
import com.widgetzy.data.Torch
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.coroutines.launch

/** Opens what a widget points to, trying the best app first. Never visible itself. */
class LaunchActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val action = WidgetUpdater.action(intent)
        if (action != null) {
            val id = intent.getIntExtra(WidgetUpdater.EXTRA_ID, 0)
            if (action.kind == Kind.TORCH) {
                TorchService.toggle(this, on = action.arg != "off" && !Torch.on)
                finish()
                return
            }
            if (action.kind == Kind.FOCUS) focus(id, action.arg)
            val opened = targets(action.kind, action.arg, id).any(::open)
            if (!opened && action.kind != Kind.FOCUS) Toast.makeText(this, "No app on this phone can do that", Toast.LENGTH_SHORT).show()
        }
        finish()
    }

    /** Notes the start or stop on the widget. The ringing is left to the phone's own clock app. */
    private fun focus(id: Int, arg: String) {
        val engine = Engine.of(this)
        engine.scope.launch {
            val now = System.currentTimeMillis()
            val today = LocalDate.now().toEpochDay()
            val config = engine.stores.updateWidget(id) {
                it.copy(numbers = if (arg == "stop") Focus.stop(it.numbers, now, today) else Focus.start(it.numbers, now, today))
            }
            config?.numbers?.get("until")?.takeIf { it > now }?.let(engine.updater::redrawAt)
            engine.updater.update(id)
        }
    }

    private fun timer(minutes: Int) =
        Intent(AlarmClock.ACTION_SET_TIMER).putExtra(AlarmClock.EXTRA_LENGTH, minutes * 60).putExtra(AlarmClock.EXTRA_SKIP_UI, true)

    private fun open(target: Intent): Boolean = try {
        startActivity(target.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: SecurityException) {
        // The app exists but keeps this screen to itself.
        false
    }

    private fun targets(kind: Kind, arg: String, id: Int): List<Intent> = when (kind) {
        Kind.CONFIGURE -> listOf(Intent().setClassName(this, Engine.SETUP_ACTIVITY).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id))

        Kind.SENSOR -> listOf(Intent(this, SensorActivity::class.java).putExtra(WidgetUpdater.EXTRA_ID, id))

        Kind.ALARMS -> listOf(Intent(AlarmClock.ACTION_SHOW_ALARMS))

        Kind.SET_ALARM -> listOf(alarm(arg.toIntOrNull()))

        Kind.NAP -> {
            // Rounded up, so a nap is never cut short.
            val end = LocalTime.now().plusMinutes((arg.toLongOrNull() ?: 20) + 1)
            listOf(alarm(end.hour * 60 + end.minute).putExtra(AlarmClock.EXTRA_MESSAGE, "Nap"))
        }

        Kind.TIMER -> listOf(timer(arg.toIntOrNull() ?: 5))

        // Only the clock app can stop its own timer, so stopping shows it.
        Kind.FOCUS -> if (arg == "stop") listOf(Intent(AlarmClock.ACTION_SHOW_TIMERS)) else listOf(timer(arg.toIntOrNull() ?: 25))

        Kind.DIAL -> listOf(Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", arg, null)))

        Kind.MESSAGE -> listOf(Intent(Intent.ACTION_SENDTO, Uri.fromParts("smsto", arg, null)))

        Kind.EMAIL -> listOf(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:")), main(Intent.CATEGORY_APP_EMAIL))

        Kind.ROUTE -> Uri.encode(arg).let { place ->
            listOf(Intent(Intent.ACTION_VIEW, Uri.parse("google.navigation:q=$place")), Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=$place")), web("https://www.google.com/maps/dir/?api=1&destination=$place"))
        }

        Kind.NEARBY -> Uri.encode(arg).let { listOf(Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=$it")), web("https://www.google.com/maps/search/?api=1&query=$it")) }

        Kind.ASSIST -> listOf(Intent(Intent.ACTION_ASSIST), Intent(Intent.ACTION_VOICE_COMMAND))

        // There is no standard way to ask for the front camera; most camera apps follow one of these.
        Kind.SELFIE -> listOf(
            Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA).putExtra("android.intent.extras.CAMERA_FACING", 1)
                .putExtra("android.intent.extras.LENS_FACING_FRONT", 1).putExtra("android.intent.extra.USE_FRONT_CAMERA", true),
        )

        Kind.SHARE -> listOf(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, arg), null))

        Kind.CAMERA -> listOf(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA))

        Kind.VIDEO -> listOf(Intent(MediaStore.INTENT_ACTION_VIDEO_CAMERA), Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA))

        Kind.GALLERY -> listOf(main(Intent.CATEGORY_APP_GALLERY))

        Kind.SEARCH -> listOf(Intent("android.search.action.GLOBAL_SEARCH").setPackage(GOOGLE), web("https://www.google.com"))

        Kind.VOICE -> listOf(
            Intent("android.intent.action.VOICE_ASSIST").setPackage(GOOGLE), Intent("android.speech.action.WEB_SEARCH"), Intent(Intent.ACTION_VOICE_COMMAND),
        )

        Kind.LENS -> listOfNotNull(
            Intent(Intent.ACTION_VIEW, Uri.parse("google://lens")).setPackage(GOOGLE),
            packageManager.getLaunchIntentForPackage("com.google.ar.lens"),
            web("https://lens.google.com"),
        )

        Kind.URL -> listOf(web(arg))

        Kind.APP -> listOfNotNull(
            packageManager.getLaunchIntentForPackage(arg), Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$arg")),
            web("https://play.google.com/store/apps/details?id=$arg"),
        )

        Kind.PLAYER -> listOfNotNull(
            Engine.of(this).loader.music.controller()?.packageName?.let(packageManager::getLaunchIntentForPackage), main(Intent.CATEGORY_APP_MUSIC),
        )

        Kind.SETTINGS -> listOf(
            Intent(
                when (arg) {
                    "wifi" -> Settings.ACTION_WIFI_SETTINGS
                    "bluetooth" -> Settings.ACTION_BLUETOOTH_SETTINGS
                    "display" -> Settings.ACTION_DISPLAY_SETTINGS
                    "sound" -> Settings.ACTION_SOUND_SETTINGS
                    "battery" -> Intent.ACTION_POWER_USAGE_SUMMARY
                    "mobile" -> Settings.ACTION_DATA_ROAMING_SETTINGS
                    "data" -> Settings.ACTION_DATA_USAGE_SETTINGS
                    "location" -> Settings.ACTION_LOCATION_SOURCE_SETTINGS
                    "airplane" -> Settings.ACTION_AIRPLANE_MODE_SETTINGS
                    "nfc" -> Settings.ACTION_NFC_SETTINGS
                    "cast" -> Settings.ACTION_CAST_SETTINGS
                    "apps" -> Settings.ACTION_APPLICATION_SETTINGS
                    "saver" -> Settings.ACTION_BATTERY_SAVER_SETTINGS
                    "about" -> Settings.ACTION_DEVICE_INFO_SETTINGS
                    "access" -> Settings.ACTION_ACCESSIBILITY_SETTINGS
                    "storage" -> Settings.ACTION_INTERNAL_STORAGE_SETTINGS
                    else -> Settings.ACTION_SETTINGS
                },
            ),
            Intent(Settings.ACTION_SETTINGS),
        )

        Kind.EVENT -> {
            val (event, begin, end) = arg.split(':').map { it.toLong() }
            listOf(
                Intent(Intent.ACTION_VIEW, ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, event))
                    .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, begin).putExtra(CalendarContract.EXTRA_EVENT_END_TIME, end),
                main(Intent.CATEGORY_APP_CALENDAR),
            )
        }

        Kind.NEW_EVENT -> listOf(Intent(Intent.ACTION_INSERT, CalendarContract.Events.CONTENT_URI))

        Kind.CALENDAR -> listOf(main(Intent.CATEGORY_APP_CALENDAR))

        else -> emptyList()
    }

    private fun alarm(minutes: Int?) = Intent(AlarmClock.ACTION_SET_ALARM).apply {
        if (minutes != null) {
            putExtra(AlarmClock.EXTRA_HOUR, minutes / 60 % 24)
            putExtra(AlarmClock.EXTRA_MINUTES, minutes % 60)
            putExtra(AlarmClock.EXTRA_SKIP_UI, true)
        }
    }

    private fun main(category: String) = Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, category)

    private fun web(address: String) = Intent(Intent.ACTION_VIEW, Uri.parse(address))

    private companion object {
        const val GOOGLE = "com.google.android.googlequicksearchbox"
    }
}

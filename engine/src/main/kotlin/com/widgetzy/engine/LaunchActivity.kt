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
import com.widgetzy.data.Action.Kind
import java.time.LocalTime

/** Opens what a widget points to, trying the best app first. Never visible itself. */
class LaunchActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val action = WidgetUpdater.action(intent)
        if (action != null) {
            val id = intent.getIntExtra(WidgetUpdater.EXTRA_ID, 0)
            val opened = targets(action.kind, action.arg, id).any(::open)
            if (!opened) Toast.makeText(this, "No app on this phone can do that", Toast.LENGTH_SHORT).show()
        }
        finish()
    }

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

        Kind.TIMER -> listOf(
            Intent(AlarmClock.ACTION_SET_TIMER).putExtra(AlarmClock.EXTRA_LENGTH, (arg.toIntOrNull() ?: 5) * 60).putExtra(AlarmClock.EXTRA_SKIP_UI, true),
        )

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

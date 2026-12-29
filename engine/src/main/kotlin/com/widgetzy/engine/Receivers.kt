package com.widgetzy.engine

import android.app.AlarmManager
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.os.Bundle
import android.view.KeyEvent
import com.widgetzy.catalog.Calculator
import com.widgetzy.catalog.Source
import com.widgetzy.catalog.WidgetSize
import com.widgetzy.data.Action
import com.widgetzy.data.Action.Kind
import java.time.LocalDate
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** One provider for each size. Which widget to draw is a matter of data. */
abstract class WidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = background(context) { engine -> ids.forEach { engine.updater.update(it) } }

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) =
        background(context) { it.updater.update(id) }

    override fun onDeleted(context: Context, ids: IntArray) = background(context) { engine ->
        engine.stores.removeWidgets(ids.toSet())
        val state = engine.stores.state.data.first()
        engine.loader.photos.clean((state.widgets.values.flatMap { it.photos } + state.pending?.config?.photos.orEmpty()).toSet())
        if (engine.updater.placed().isEmpty()) RefreshWorker.stop(context)
    }

    /** A backup restored on a new phone gives every widget a new id. */
    override fun onRestored(context: Context, old: IntArray, new: IntArray) = background(context) { engine ->
        val ids = old.zip(new).toMap()
        engine.stores.state.updateData { state -> state.copy(widgets = state.widgets.mapKeys { ids[it.key] ?: it.key }) }
        new.forEach { engine.updater.update(it) }
    }
}

class SmallWidget : WidgetProvider()

class StripWidget : WidgetProvider()

class WideWidget : WidgetProvider()

class LargeWidget : WidgetProvider()

val WidgetSize.provider: Class<out WidgetProvider>
    get() = when (this) {
        WidgetSize.SMALL -> SmallWidget::class.java
        WidgetSize.STRIP -> StripWidget::class.java
        WidgetSize.WIDE -> WideWidget::class.java
        WidgetSize.LARGE -> LargeWidget::class.java
    }

/** Keeps the process alive for a short piece of work. Android allows a receiver about ten seconds. */
internal fun BroadcastReceiver.background(context: Context, work: suspend (Engine) -> Unit) {
    val result = goAsync()
    val engine = Engine.of(context)
    engine.scope.launch {
        try {
            withTimeoutOrNull(9_000) { work(engine) }
        } finally {
            result?.finish()
        }
    }
}

/** Taps that change something without opening a screen. */
class ActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getIntExtra(WidgetUpdater.EXTRA_ID, 0)
        val action = WidgetUpdater.action(intent) ?: return
        background(context) { perform(context, it, id, action) }
    }

    suspend fun perform(context: Context, engine: Engine, id: Int, action: Action) {
        val stores = engine.stores
        when (action.kind) {
            Kind.CALC -> stores.updateWidget(id) { it.copy(calc = Calculator.press(it.calc, action.arg)) }

            Kind.COUNT -> stores.updateWidget(id) { it.copy(count = it.count + (action.arg.toIntOrNull() ?: 0)) }

            Kind.TASK -> stores.updateWidget(id) { config ->
                config.copy(tasks = config.tasks.map { if ("${it.id}" == action.arg) it.copy(done = !it.done) else it })
            }

            Kind.HABIT -> stores.updateWidget(id) {
                val today = LocalDate.now().toEpochDay()
                it.copy(days = if (today in it.days) it.days - today else it.days + today)
            }

            Kind.PHOTO_NEXT -> stores.updateWidget(id) { it.copy(photoIndex = if (it.photos.isEmpty()) 0 else (it.photoIndex + 1) % it.photos.size) }

            Kind.STOPWATCH -> stores.updateWidget(id) {
                val now = System.currentTimeMillis()
                val started = it.startedAt
                if (started == null) it.copy(startedAt = now) else it.copy(startedAt = null, elapsed = it.elapsed + maxOf(0, now - started))
            }

            Kind.STOPWATCH_RESET -> stores.updateWidget(id) { it.copy(startedAt = null, elapsed = 0) }

            Kind.VOLUME -> {
                val audio = context.getSystemService(AudioManager::class.java)
                val direction = if (action.arg.startsWith("-")) AudioManager.ADJUST_LOWER else AudioManager.ADJUST_RAISE
                audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, direction, 0)
                engine.updater.updateAll(setOf(Source.VOLUME))
                return
            }

            Kind.MUSIC -> {
                music(context, engine, action.arg)
                // The listener redraws when the player answers; this covers players that say nothing.
                delay(500)
                engine.updater.updateAll(setOf(Source.MUSIC))
                return
            }

            Kind.REFRESH -> RefreshWorker.now(context)

            else -> return
        }
        engine.updater.update(id)
    }

    private fun music(context: Context, engine: Engine, command: String) {
        val controls = engine.loader.music.controller()
        if (controls != null) {
            when (command) {
                "next" -> controls.transportControls.skipToNext()
                "previous" -> controls.transportControls.skipToPrevious()
                else -> if (engine.loader.music.read()?.playing == true) controls.transportControls.pause() else controls.transportControls.play()
            }
            return
        }
        val key = when (command) {
            "next" -> KeyEvent.KEYCODE_MEDIA_NEXT
            "previous" -> KeyEvent.KEYCODE_MEDIA_PREVIOUS
            else -> KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE
        }
        val audio = context.getSystemService(AudioManager::class.java)
        audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, key))
        audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, key))
    }
}

/** The launcher has placed a widget chosen in the app. */
class PinReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, 0)
        if (id == 0) return
        // Drawing the widget also claims the waiting settings.
        background(context) { it.updater.update(id) }
    }
}

class SystemReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val sources = when (intent.action) {
            AlarmManager.ACTION_NEXT_ALARM_CLOCK_CHANGED -> setOf(Source.ALARM)

            MIDNIGHT, Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED, Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED, Intent.ACTION_LOCALE_CHANGED,
            -> null

            else -> return
        }
        background(context) { it.updater.updateAll(sources) }
    }

    companion object {
        const val MIDNIGHT = "com.widgetzy.MIDNIGHT"
    }
}

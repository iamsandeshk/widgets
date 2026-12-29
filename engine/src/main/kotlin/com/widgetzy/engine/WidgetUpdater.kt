package com.widgetzy.engine

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import android.widget.RemoteViews
import com.widgetzy.catalog.Source
import com.widgetzy.catalog.Template
import com.widgetzy.catalog.WidgetConfig
import com.widgetzy.catalog.WidgetDef
import com.widgetzy.catalog.WidgetSize
import com.widgetzy.data.Action
import com.widgetzy.data.DataState
import com.widgetzy.data.PendingPin
import java.time.Duration
import java.time.ZonedDateTime
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Draws placed widgets and hands them to the launcher. */
class WidgetUpdater(private val context: Context, private val engine: Engine) {
    private val manager = AppWidgetManager.getInstance(context)
    private val turn = Mutex()

    fun placed(): Map<Int, WidgetSize> = WidgetSize.entries.flatMap { size ->
        manager.getAppWidgetIds(ComponentName(context, size.provider)).map { it to size }
    }.toMap()

    /** Redraws every widget whose data comes from one of [sources], or all of them. */
    suspend fun updateAll(sources: Set<Source>? = null) {
        val widgets = engine.stores.state.data.first().widgets
        val placed = placed()
        val ids = placed.keys.filter { id -> sources == null || widgets[id]?.let { engine.catalog[it.widget] }?.source in sources }
        for (id in ids) update(id)
        if (placed.isNotEmpty()) scheduleMidnight()
    }

    /** One at a time, so an older drawing can't arrive after a newer one. */
    suspend fun update(id: Int) = turn.withLock {
        val size = placed()[id] ?: return@withLock
        val config = engine.stores.widget(id) ?: claimPending(id, size)
        val def = config?.let { engine.catalog[it.widget] }
        val state = if (def == null) DataState.NeedsSetup("Tap to choose a widget") else engine.loader.load(def, config)
        manager.updateAppWidget(id, build(id, def ?: blank(size), config ?: WidgetConfig("blank"), state, manager.getAppWidgetOptions(id)))
        if (def != null) RefreshWorker.ensure(context, def, state)
    }

    /** Shows a game's result with about a second of movement. The result is saved before it starts. */
    suspend fun reveal(id: Int) {
        val size = placed()[id] ?: return
        val start = System.nanoTime()
        fun passed() = (System.nanoTime() - start) / 1_000_000
        repeat((REVEAL / FRAME).toInt()) {
            val began = passed()
            val t = began / REVEAL
            if (t >= 1f) return
            turn.withLock {
                val config = engine.stores.widget(id) ?: return
                val def = engine.catalog[config.widget]?.takeIf { it.size == size } ?: return
                manager.updateAppWidget(id, build(id, def, config, engine.loader.load(def, config, t), manager.getAppWidgetOptions(id), true))
            }
            // Launchers draw each frame on their main thread, so they get time to breathe.
            delay((FRAME - (passed() - began)).coerceAtLeast(10))
        }
    }

    private fun blank(size: WidgetSize) = WidgetDef("blank", "Widgetzy", "", size, Template.TILES, Source.NONE, "#FF6B4A", "")

    internal fun build(id: Int, def: WidgetDef, config: WidgetConfig, state: DataState, options: Bundle?, moving: Boolean = false): RemoteViews {
        val all = sizes(options, def)
        // A moving frame is drawn only for the way the phone is held.
        val upright = context.resources.configuration.orientation != Configuration.ORIENTATION_LANDSCAPE
        val sizes = if (moving) listOf(if (upright) all.first() else all.last()) else all
        val quality = WidgetRenderer.quality(context, sizes) * if (moving) 0.75f else 1f
        val views = sizes.map { size ->
            engine.renderer.views(engine.renderer.render(def, config, state, size, quality)) { intent(id, it) }
        }
        return when {
            views.size == 1 -> views[0]
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> RemoteViews(sizes.zip(views).toMap())
            else -> RemoteViews(views[1], views[0])
        }
    }

    /** The sizes the launcher may show: exact ones from Android 12, else portrait and landscape. */
    private fun sizes(options: Bundle?, def: WidgetDef): List<SizeF> {
        val fallback = listOf(SizeF(def.size.designWidth, def.size.designHeight))
        if (options == null) return fallback
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            @Suppress("DEPRECATION") // The typed getter needs Android 13.
            val exact = options.getParcelableArrayList<SizeF>(AppWidgetManager.OPTION_APPWIDGET_SIZES)
            val usable = exact.orEmpty().filter { it.width > 20 && it.height > 20 }.distinct().take(4)
            if (usable.isNotEmpty()) return usable
        }
        fun option(key: String) = options.getInt(key).toFloat()
        val portrait = SizeF(option(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH), option(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT))
        val landscape = SizeF(option(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH), option(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT))
        return listOf(portrait, landscape).filter { it.width > 20 && it.height > 20 }.distinct().ifEmpty { fallback }
    }

    private fun intent(id: Int, action: Action): PendingIntent {
        val target = if (action.kind.inBackground) ActionReceiver::class.java else LaunchActivity::class.java
        val intent = Intent(context, target)
            // Two intents are the same to Android unless their address differs.
            .setData(Uri.Builder().scheme("widgetzy").authority("$id").appendPath(action.kind.name).appendPath(action.arg).build())
            .putExtra(EXTRA_ID, id).putExtra(EXTRA_KIND, action.kind.name).putExtra(EXTRA_ARG, action.arg)
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        return if (action.kind.inBackground) {
            PendingIntent.getBroadcast(context, id, intent.addFlags(Intent.FLAG_RECEIVER_FOREGROUND), flags)
        } else {
            PendingIntent.getActivity(context, id, intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), flags)
        }
    }

    val canPin: Boolean get() = manager.isRequestPinAppWidgetSupported

    /** Asks the launcher to place [config]. The widget is matched up when the launcher reports its id. */
    suspend fun pin(def: WidgetDef, config: WidgetConfig): Boolean {
        if (!canPin) return false
        engine.stores.state.updateData { it.copy(pending = PendingPin(config, System.currentTimeMillis())) }
        val done = PendingIntent.getBroadcast(
            context, 0, Intent(context, PinReceiver::class.java),
            // The launcher adds the new widget's id, so this one can't be immutable. It names our own receiver.
            PendingIntent.FLAG_UPDATE_CURRENT or if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0,
        )
        return manager.requestPinAppWidget(ComponentName(context, def.size.provider), null, done)
    }

    /** Some launchers never report a pinned widget's id; the next new widget of that size is then the one. */
    suspend fun claimPending(id: Int, size: WidgetSize): WidgetConfig? {
        var claimed: WidgetConfig? = null
        engine.stores.state.updateData { state ->
            claimed = null
            val pending = state.pending ?: return@updateData state
            val fits = engine.catalog[pending.config.widget]?.size == size && System.currentTimeMillis() - pending.at < PENDING
            if (!fits || id in state.widgets) return@updateData state
            claimed = pending.config
            state.copy(widgets = state.widgets + (id to pending.config), pending = null)
        }
        return claimed
    }

    /** Redraws once around [time], within ten minutes: for something that ends between two refreshes. */
    fun redrawAt(time: Long) = wake(time, SystemReceiver.ENDED)

    /** Dates change at midnight. A ten-minute window lets the phone combine this with other work. */
    private fun scheduleMidnight() {
        val now = ZonedDateTime.now()
        val midnight = now.toLocalDate().plusDays(1).atStartOfDay(now.zone).toInstant().toEpochMilli()
        wake(midnight, SystemReceiver.MIDNIGHT)
    }

    private fun wake(time: Long, action: String) {
        val intent = PendingIntent.getBroadcast(
            context, 0, Intent(context, SystemReceiver::class.java).setAction(action),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        context.getSystemService(AlarmManager::class.java).setWindow(AlarmManager.RTC, time, Duration.ofMinutes(10).toMillis(), intent)
    }

    companion object {
        const val EXTRA_ID = "id"
        const val EXTRA_KIND = "kind"
        const val EXTRA_ARG = "arg"
        private const val REVEAL = 1_200f
        private const val FRAME = 66L
        private const val PENDING = 3 * 60_000L

        fun action(intent: Intent): Action? {
            val kind = Action.Kind.entries.firstOrNull { it.name == intent.getStringExtra(EXTRA_KIND) } ?: return null
            return Action(kind, intent.getStringExtra(EXTRA_ARG).orEmpty())
        }
    }
}

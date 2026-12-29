package com.widgetzy.engine

import android.content.Context
import android.provider.CalendarContract
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.widgetzy.catalog.Source
import com.widgetzy.catalog.WidgetDef
import com.widgetzy.data.BatterySample
import com.widgetzy.data.DataState
import java.time.Duration
import kotlinx.coroutines.flow.first

/** Every quarter hour: note the battery level, fetch forecasts that have run out, and redraw. */
class RefreshWorker(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result {
        val engine = Engine.of(applicationContext)
        if (engine.updater.placed().isEmpty()) return Result.success()
        val state = engine.stores.state.data.first()
        val used = state.widgets.values.mapNotNull { config -> engine.catalog[config.widget]?.let { it to config } }

        if (used.any { it.first.id == "battery-day" }) sampleBattery(engine)
        used.filter { it.first.source == Source.WEATHER }.mapNotNull { it.second.place ?: state.place }.distinct()
            .forEach { engine.loader.weather.refresh(it) }
        engine.updater.updateAll()
        return Result.success()
    }

    private suspend fun sampleBattery(engine: Engine) {
        val battery = engine.loader.phone.battery() ?: return
        val now = System.currentTimeMillis()
        engine.stores.cache.updateData { cache ->
            val recent = cache.battery.filter { it.time > now - Duration.ofHours(25).toMillis() }
            if (now - (recent.lastOrNull()?.time ?: 0) < Duration.ofMinutes(5).toMillis()) return@updateData cache
            cache.copy(battery = recent + BatterySample(now, battery.percent, battery.charging))
        }
    }

    companion object {
        private const val PERIODIC = "refresh"
        private const val ONCE = "refresh-now"
        private const val CALENDAR = "calendar"

        /** Starts what a placed widget needs. Safe to call on every redraw. */
        suspend fun ensure(context: Context, def: WidgetDef, state: DataState) {
            val work = WorkManager.getInstance(context)
            work.enqueueUniquePeriodicWork(
                PERIODIC, ExistingPeriodicWorkPolicy.KEEP, PeriodicWorkRequestBuilder<RefreshWorker>(Duration.ofMinutes(15)).build(),
            )
            if (def.source == Source.CALENDAR && state is DataState.Ready) CalendarWorker.watch(work, CALENDAR, ExistingWorkPolicy.KEEP)
            // Asks once for a place that has no forecast yet; refresh() itself limits how often the server is tried.
            if (def.source == Source.WEATHER && state is DataState.Unavailable) {
                val engine = Engine.of(context)
                val app = engine.stores.state.data.first()
                val waiting = app.widgets.values.filter { engine.catalog[it.widget]?.source == Source.WEATHER }.mapNotNull { it.place ?: app.place }
                if (waiting.any { engine.loader.weather.isStale(engine.loader.weather.cached(it)) }) now(context)
            }
        }

        fun now(context: Context) {
            val online = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                ONCE, ExistingWorkPolicy.KEEP, OneTimeWorkRequestBuilder<RefreshWorker>().setConstraints(online).build(),
            )
        }

        fun stop(context: Context) {
            WorkManager.getInstance(context).run {
                cancelUniqueWork(PERIODIC)
                cancelUniqueWork(CALENDAR)
            }
        }
    }
}

/** Runs when the phone's calendar changes, then waits for the next change. */
class CalendarWorker(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result {
        val updater = Engine.of(applicationContext).updater
        updater.updateAll(setOf(Source.CALENDAR))
        if (updater.placed().isNotEmpty()) watch(WorkManager.getInstance(applicationContext), "calendar", ExistingWorkPolicy.APPEND_OR_REPLACE)
        return Result.success()
    }

    companion object {
        fun watch(work: WorkManager, name: String, policy: ExistingWorkPolicy) {
            val changed = Constraints.Builder().addContentUriTrigger(CalendarContract.CONTENT_URI, true)
                .setTriggerContentUpdateDelay(Duration.ofSeconds(2)).setTriggerContentMaxDelay(Duration.ofSeconds(20)).build()
            work.enqueueUniqueWork(name, policy, OneTimeWorkRequestBuilder<CalendarWorker>().setConstraints(changed).build())
        }
    }
}

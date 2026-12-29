package com.widgetzy.engine

import android.content.ComponentName
import android.content.Context
import com.widgetzy.data.DataLoader
import com.widgetzy.data.Stores
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/** The app's shared objects. Created on first use, from whichever component Android starts first. */
class Engine private constructor(context: Context) {
    val stores = Stores(context)
    val loader = DataLoader(context, stores, ComponentName(context, MusicListener::class.java))
    val renderer = WidgetRenderer(context)
    val catalog = Assets.of(context).catalog
    val updater = WidgetUpdater(context, this)
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    companion object {
        /** Named rather than referenced, because the setup screen lives in the app module. */
        const val SETUP_ACTIVITY = "com.widgetzy.widgets.setup.SetupActivity"

        @Volatile private var instance: Engine? = null

        fun of(context: Context): Engine = instance ?: synchronized(this) {
            instance ?: Engine(context.applicationContext).also { instance = it }
        }
    }
}

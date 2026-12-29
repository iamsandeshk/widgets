package com.widgetzy.widgets

import android.app.Application
import com.widgetzy.engine.Engine
import kotlinx.coroutines.launch

class WidgetzyApp : Application() {
    override fun onCreate() {
        super.onCreate()
        // Reads the catalogue early, so the first screen or widget doesn't wait for it.
        val engine = Engine.of(this)
        engine.scope.launch { engine.catalog.widgets.size }
    }
}

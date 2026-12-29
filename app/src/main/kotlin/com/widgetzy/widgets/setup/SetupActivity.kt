package com.widgetzy.widgets.setup

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.widgetzy.catalog.WidgetConfig
import com.widgetzy.catalog.WidgetSize
import com.widgetzy.data.AppState
import com.widgetzy.engine.Engine
import com.widgetzy.ui.GlassButton
import com.widgetzy.ui.GlassScaffold
import com.widgetzy.ui.Palette
import com.widgetzy.widgets.ScreenTitle
import com.widgetzy.widgets.gallery.WidgetGallery
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json

/** Opened by the launcher when a widget is placed or edited, and by taps on a widget that needs something. */
class SetupActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        val bars = SystemBarStyle.dark(Color.TRANSPARENT)
        enableEdgeToEdge(bars, bars)
        super.onCreate(savedInstanceState)
        val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, 0)
        // Leaving without saving tells the launcher not to keep a widget it has just placed.
        setResult(RESULT_CANCELED, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id))
        val size = Engine.of(this).updater.placed()[id]
        if (size == null) {
            finish()
            return
        }
        setContent { Setup(id, size) }
    }
}

@Composable
private fun Activity.Setup(id: Int, size: WidgetSize) {
    val engine = remember { Engine.of(this) }
    val scope = rememberCoroutineScope()
    val app by engine.stores.state.data.collectAsStateWithLifecycle(null)
    val state = app ?: return
    // Kept as text so that a rotation or a trip to the photo picker doesn't lose what was entered.
    var draft by rememberSaveable { mutableStateOf<String?>(null) }
    var loaded by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!loaded) {
            (engine.stores.widget(id) ?: engine.updater.claimPending(id, size))?.let { draft = Json.encodeToString(it) }
            loaded = true
        }
    }
    if (!loaded) return
    val config = draft?.let { Json.decodeFromString<WidgetConfig>(it) }
    val def = config?.let { engine.catalog[it.widget] }
    if (config == null || def == null) {
        GlassScaffold(content = {
            WidgetGallery(
                engine.catalog, state, "Choose a widget",
                onOpen = { draft = Json.encodeToString(WidgetConfig(it.id)) }, onFavourite = null, fixedSize = size,
            )
        }, controls = {})
        return
    }
    // A choice from the list can be changed; an existing widget keeps its kind until asked.
    BackHandler(id !in state.widgets) { draft = null }
    GlassScaffold(
        content = {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).statusBarsPadding().imePadding().padding(horizontal = 16.dp).padding(top = 16.dp, bottom = 120.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                ScreenTitle(def.name, subtitle = def.about)
                Editor(def, config, state, { change -> draft = Json.encodeToString(change(Json.decodeFromString<WidgetConfig>(draft!!))) })
                GlassButton("Choose a different widget", { draft = null }, Modifier.fillMaxWidth())
            }
        },
        controls = {
            GlassButton(
                "Save", {
                    scope.launch {
                        engine.save(id, config, state)
                        setResult(Activity.RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id))
                        finish()
                    }
                },
                Modifier.align(Alignment.BottomCenter).navigationBarsPadding().imePadding().padding(16.dp).fillMaxWidth(),
                color = Palette.Accent,
            )
        },
    )
}

private suspend fun Engine.save(id: Int, config: WidgetConfig, state: AppState) {
    // The first place chosen becomes the usual one, so the next weather widget works straight away.
    if (state.place == null && config.place != null) stores.state.updateData { it.copy(place = config.place) }
    stores.setWidget(id, config)
    updater.update(id)
}

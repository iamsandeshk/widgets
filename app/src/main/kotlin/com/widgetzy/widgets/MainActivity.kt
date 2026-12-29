package com.widgetzy.widgets

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.widgetzy.catalog.WidgetConfig
import com.widgetzy.catalog.WidgetDef
import com.widgetzy.data.AppState
import com.widgetzy.engine.Engine
import com.widgetzy.ui.GlassButton
import com.widgetzy.ui.GlassIconButton
import com.widgetzy.ui.GlassScaffold
import com.widgetzy.ui.GlassTab
import com.widgetzy.ui.GlassTabBar
import com.widgetzy.ui.GlassToast
import com.widgetzy.ui.Label
import com.widgetzy.ui.Lucide
import com.widgetzy.ui.Palette
import com.widgetzy.ui.ToggleRow
import com.widgetzy.widgets.gallery.WidgetGallery
import com.widgetzy.widgets.setup.Editor
import com.widgetzy.widgets.setup.PlaceField
import com.widgetzy.widgets.setup.openAppSettings
import com.widgetzy.widgets.setup.openMusicAccess
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        val bars = SystemBarStyle.dark(Color.TRANSPARENT)
        enableEdgeToEdge(bars, bars)
        super.onCreate(savedInstanceState)
        setContent { WidgetzyNavigation() }
    }
}

@Composable
private fun WidgetzyNavigation() {
    val context = LocalContext.current
    val engine = remember { Engine.of(context) }
    val state by engine.stores.state.data.collectAsStateWithLifecycle(null)
    val app = state ?: return
    val nav = rememberNavController()
    val back: () -> Unit = { nav.navigateUp() }
    NavHost(
        nav, "main", Modifier.fillMaxSize().background(Palette.Background),
        enterTransition = { fadeIn() + scaleIn(initialScale = 0.96f) }, exitTransition = { fadeOut() },
        popEnterTransition = { fadeIn() }, popExitTransition = { fadeOut() },
    ) {
        composable("main") { MainScreen(engine, app, { nav.navigate("widget/${it.id}") { launchSingleTop = true } }, { nav.navigate("licences") { launchSingleTop = true } }) }
        composable("widget/{id}") { entry -> engine.catalog[entry.arguments?.getString("id").orEmpty()]?.let { WidgetScreen(engine, app, it, back) } }
        composable("licences") { LicencesScreen(back) }
    }
}

private fun Engine.toggleFavourite(def: WidgetDef) {
    scope.launch { stores.state.updateData { it.copy(favourites = if (def.id in it.favourites) it.favourites - def.id else it.favourites + def.id) } }
}

@Composable
private fun MainScreen(engine: Engine, app: AppState, onOpen: (WidgetDef) -> Unit, onLicences: () -> Unit) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    GlassScaffold(
        content = {
            when (tab) {
                0 -> WidgetGallery(engine.catalog, app, "Widgets", onOpen, engine::toggleFavourite)
                1 -> WidgetGallery(engine.catalog, app, "Favourites", onOpen, engine::toggleFavourite, onlyFavourites = true)
                else -> SettingsScreen(engine, app, onLicences)
            }
        },
        controls = {
            GlassTabBar(
                listOf(GlassTab(Lucide.LayoutGrid, "Widgets"), GlassTab(Lucide.Heart, "Favourites"), GlassTab(Lucide.Settings, "Settings")),
                tab, { tab = it }, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(16.dp),
            )
        },
    )
}

@Composable
private fun WidgetScreen(engine: Engine, app: AppState, def: WidgetDef, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    var draft by rememberSaveable { mutableStateOf(Json.encodeToString(WidgetConfig(def.id))) }
    val config = remember(draft) { Json.decodeFromString<WidgetConfig>(draft) }
    var message by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(message) {
        if (message != null) {
            delay(6_000)
            message = null
        }
    }
    GlassScaffold(
        content = {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).statusBarsPadding().imePadding().padding(horizontal = 16.dp).padding(top = 76.dp, bottom = 130.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                ScreenTitle(def.name, subtitle = def.about)
                Editor(def, config, app, { change -> draft = Json.encodeToString(change(Json.decodeFromString<WidgetConfig>(draft))) })
            }
        },
        controls = {
            Row(Modifier.statusBarsPadding().padding(16.dp).fillMaxWidth(), Arrangement.SpaceBetween) {
                GlassIconButton(Lucide.ChevronLeft, "Back", onBack)
                val saved = def.id in app.favourites
                GlassIconButton(
                    Lucide.Heart, if (saved) "Remove from favourites" else "Add to favourites", { engine.toggleFavourite(def) },
                    tint = if (saved) Palette.Mask else Palette.Text,
                )
            }
            GlassToast(message, Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(16.dp))
            GlassButton(
                "Add to Home screen",
                {
                    scope.launch {
                        if (app.place == null && config.place != null) engine.stores.state.updateData { it.copy(place = config.place) }
                        if (!engine.updater.pin(def, config)) {
                            message = "Your launcher can't add it from here. Hold an empty spot on the Home screen, choose Widgets, then Widgetzy ${def.size.label}."
                        }
                    }
                },
                Modifier.align(Alignment.BottomCenter).navigationBarsPadding().imePadding().padding(16.dp).fillMaxWidth(), color = Palette.Accent,
            )
        },
    )
}

@Composable
private fun SettingsScreen(engine: Engine, app: AppState, onLicences: () -> Unit) {
    val context = LocalContext.current
    fun change(edit: (AppState) -> AppState) {
        engine.scope.launch {
            engine.stores.state.updateData { edit(it) }
            engine.updater.updateAll()
        }
    }
    var visit by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) {
        visit++
        onPauseOrDispose { }
    }
    val music = remember(visit) { engine.loader.music.hasAccess() }
    val calendar = remember(visit) { engine.loader.phone.canReadCalendar() }
    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).statusBarsPadding().imePadding().padding(horizontal = 16.dp).padding(top = 16.dp, bottom = 130.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        ScreenTitle("Settings")
        PlaceField(app.place) { place -> change { it.copy(place = place) } }
        Card("Units") { ToggleRow("Fahrenheit and miles", app.fahrenheit, { on -> change { it.copy(fahrenheit = on) } }) }
        Card("Access") {
            Label("Each one is used only by the widgets that need it.", color = Palette.SecondaryText)
            GlassButton(if (music) "Music: on" else "Music: off", { context.openMusicAccess() }, Modifier.fillMaxWidth())
            GlassButton(if (calendar) "Calendar: on" else "Calendar: off", { context.openAppSettings() }, Modifier.fillMaxWidth())
        }
        Card("About") {
            Label("Weather data from MET Norway, licensed under CC BY 4.0. Widgetzy works out daily highs and lows, wind chill and dew point from it.", color = Palette.SecondaryText)
            Label("Version ${BuildConfig.VERSION_NAME}", color = Palette.SecondaryText)
            GlassButton("Licences", onLicences, Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun LicencesScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val text = remember {
        listOf("licenses/libraries.txt", "licenses/lucide.txt", "fonts/Inter-OFL.txt").map { name -> context.assets.open(name).bufferedReader().use { it.readText().trim() } }
    }
    GlassScaffold(
        content = {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).statusBarsPadding().navigationBarsPadding().padding(horizontal = 16.dp).padding(top = 76.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                ScreenTitle("Licences")
                text.forEach { Label(it, color = Palette.SecondaryText) }
            }
        },
        controls = { GlassIconButton(Lucide.ChevronLeft, "Back", onBack, Modifier.statusBarsPadding().padding(16.dp)) },
    )
}

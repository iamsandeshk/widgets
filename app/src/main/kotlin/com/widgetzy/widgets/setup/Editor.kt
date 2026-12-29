package com.widgetzy.widgets.setup

import android.Manifest
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.ContactsContract.CommonDataKinds.Phone
import android.provider.Settings
import android.text.format.DateFormat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickMultipleVisualMedia
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.activity.result.contract.ActivityResultContracts.RequestPermission
import androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.widgetzy.catalog.Contact
import com.widgetzy.catalog.Field
import com.widgetzy.catalog.Game
import com.widgetzy.catalog.Link
import com.widgetzy.catalog.Place
import com.widgetzy.catalog.Source
import com.widgetzy.catalog.Task
import com.widgetzy.catalog.Theme
import com.widgetzy.catalog.WidgetConfig
import com.widgetzy.catalog.WidgetDef
import com.widgetzy.data.AppState
import com.widgetzy.data.DataState
import com.widgetzy.data.Places
import com.widgetzy.engine.Engine
import com.widgetzy.engine.MusicListener
import com.widgetzy.ui.GlassButton
import com.widgetzy.ui.GlassChip
import com.widgetzy.ui.GlassIconButton
import com.widgetzy.ui.Label
import com.widgetzy.ui.Lucide
import com.widgetzy.ui.Palette
import com.widgetzy.ui.Type
import com.widgetzy.widgets.Card
import com.widgetzy.widgets.Input
import com.widgetzy.widgets.gallery.WidgetPreview
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlin.math.max
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val ACCENTS = listOf(
    "#FF6B4A" to "Coral", "#FF9F1C" to "Orange", "#FFC93C" to "Yellow", "#9BE15D" to "Lime", "#4DE3C1" to "Mint",
    "#5BC0FF" to "Sky", "#8EA2FF" to "Periwinkle", "#B69CFF" to "Lilac", "#FF7EB6" to "Pink", "#FFFFFF" to "White",
)

/** Everything that can be set on one widget, under a preview that follows along. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Editor(def: WidgetDef, config: WidgetConfig, app: AppState, onChange: ((WidgetConfig) -> WidgetConfig) -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val engine = remember { Engine.of(context) }
    // Coming back from the phone's settings may have changed what the widget is allowed to read.
    var visit by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) {
        visit++
        onPauseOrDispose { }
    }
    val live by produceState<DataState?>(null, config, app, visit) { value = withContext(Dispatchers.Default) { engine.loader.load(def, config) } }
    val real = live as? DataState.Ready

    Column(modifier, verticalArrangement = Arrangement.spacedBy(14.dp)) {
        WidgetPreview(def, config, fahrenheit = app.fahrenheit, state = real)
        if (live != null && real == null) Label("Preview with sample data", type = Type.Caption, color = Palette.SecondaryText)

        (live as? DataState.NeedsPermission)?.let { AccessCard(def) { visit++ } }

        for (field in def.fields) {
            when (field) {
                Field.PLACE -> PlaceField(config.place ?: app.place) { place -> onChange { it.copy(place = place) } }
                Field.ZONES -> ZonesField(config.zones, max(2, def.limit)) { zones -> onChange { it.copy(zones = zones) } }
                Field.PHOTOS -> PhotosField(config, onChange)
                Field.APPS -> AppsField(config.apps, if (def.limit > 0) def.limit else 5) { apps -> onChange { it.copy(apps = apps) } }
                Field.TITLE -> Card("Name") { Input(config.title, { text -> onChange { it.copy(title = text.take(40)) } }, "Name shown on the widget") }
                Field.TEXT -> Card(if (def.id.startsWith("qr")) "Text or web address" else "Note") { Input(config.text, { text -> onChange { it.copy(text = text.take(200)) } }, "Write something", lines = 5, action = ImeAction.Default) }
                Field.DATE -> DateField(config.date) { date -> onChange { it.copy(date = date) } }
                Field.TIMES -> if (def.id == "timer-presets") DurationsField(config.times, onChange) else TimesField(config.times, onChange)
                Field.TASKS -> TasksField(config.tasks, onChange)
                Field.NAMES -> NamesField(config.names, if (def.limit > 0) def.limit else 12) { names -> onChange { it.copy(names = names, game = Game()) } }
                Field.CONTACTS -> ContactsField(config.contacts, max(1, def.limit)) { contacts -> onChange { it.copy(contacts = contacts) } }
                Field.LINKS -> LinksField(config.links, max(1, def.limit), false) { links -> onChange { it.copy(links = links) } }
                Field.PLACES -> LinksField(config.links, max(1, def.limit), true) { links -> onChange { it.copy(links = links) } }
                Field.GOAL -> Card("Goal") {
                    Input(if (config.goal > 0) "${config.goal}" else "", { text -> onChange { it.copy(goal = text.filter(Char::isDigit).take(7).toIntOrNull() ?: 0) } }, "A number, such as 250", number = true)
                }
            }
        }

        Card("Look") {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Theme.entries.filter { it != Theme.DYNAMIC || Build.VERSION.SDK_INT >= Build.VERSION_CODES.S }.forEach { theme ->
                    GlassChip(theme.label, config.theme == theme, { onChange { it.copy(theme = theme) } })
                }
            }
            if (config.theme != Theme.DYNAMIC) {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    val current = config.accent ?: def.accent
                    val colours = if (ACCENTS.any { it.first == def.accent }) ACCENTS else listOf(def.accent to "Original") + ACCENTS
                    for ((hex, name) in colours) {
                        val chosen = hex == current
                        Box(
                            Modifier.size(48.dp).clip(CircleShape)
                                .border(2.dp, if (chosen) Palette.Text else Color.Transparent, CircleShape)
                                .clickable(role = Role.RadioButton) { onChange { it.copy(accent = hex) } }
                                .semantics {
                                    contentDescription = name
                                    selected = chosen
                                }
                                .padding(7.dp).background(Color(android.graphics.Color.parseColor(hex)), CircleShape),
                        )
                    }
                }
            }
        }
    }
}

/** Asked for only here, on the setup screen of a widget that needs it. */
@Composable
private fun AccessCard(def: WidgetDef, onChanged: () -> Unit) {
    val context = LocalContext.current
    if (def.source == Source.CALENDAR) {
        var refused by remember { mutableStateOf(false) }
        val ask = rememberLauncherForActivityResult(RequestPermission()) {
            refused = !it
            onChanged()
        }
        Card("Calendar access") {
            Label("This widget reads your events to show them. They stay on this phone.", color = Palette.SecondaryText)
            if (refused) {
                Label("Access was refused. You can still turn it on under Permissions in Settings.", color = Palette.SecondaryText)
                GlassButton("Open settings", { context.openAppSettings() }, Modifier.fillMaxWidth())
            } else {
                GlassButton("Allow calendar", { ask.launch(Manifest.permission.READ_CALENDAR) }, Modifier.fillMaxWidth(), color = Palette.Accent)
            }
        }
    } else {
        Card("Music access") {
            Label(
                "Android shares what's playing only with apps that have notification access. Widgetzy uses it for the song, the cover and the controls, and doesn't read your notifications.",
                color = Palette.SecondaryText,
            )
            GlassButton("Turn on in settings", { context.openMusicAccess() }, Modifier.fillMaxWidth(), color = Palette.Accent)
            Label("If Android says the setting is restricted, open Widgetzy's app info, tap the menu and choose Allow restricted settings.", type = Type.Caption, color = Palette.SecondaryText)
        }
    }
}

internal fun Context.openAppSettings() = startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)))

internal fun Context.openMusicAccess() {
    val listener = ComponentName(this, MusicListener::class.java)
    val list = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
    val direct = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
            .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, listener.flattenToString())
    } else {
        list
    }
    try {
        startActivity(direct)
    } catch (_: android.content.ActivityNotFoundException) {
        startActivity(list)
    }
}

@Composable
fun PlaceField(place: Place?, onPlace: (Place) -> Unit) {
    val context = LocalContext.current
    val places = remember { Places(context) }
    val scope = rememberCoroutineScope()
    val report by rememberUpdatedState(onPlace)
    var query by rememberSaveable { mutableStateOf("") }
    var found by remember { mutableStateOf<List<Place>?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    val locate = rememberLauncherForActivityResult(RequestPermission()) { granted ->
        if (!granted) {
            message = "Without location access, search for your city instead."
            return@rememberLauncherForActivityResult
        }
        message = "Finding you…"
        scope.launch {
            val here = places.here()
            message = if (here == null) "Couldn't find your location. Search for your city instead." else null
            here?.let(report)
        }
    }
    LaunchedEffect(query) {
        found = null
        if (query.trim().length < 2) return@LaunchedEffect
        delay(450)
        found = places.search(query.trim())
    }
    Card("Place") {
        place?.let { Label(it.name, type = Type.Button) }
        Input(query, { query = it }, "Search for a city", icon = Lucide.Search)
        found?.let { results ->
            if (results.isEmpty()) Label("Nothing found. Check the spelling and your connection.", color = Palette.SecondaryText)
            for (result in results) {
                Label(
                    result.name,
                    Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable {
                        report(result)
                        query = ""
                        message = null
                    }.padding(vertical = 13.dp),
                )
            }
        }
        GlassButton("Use my location", { locate.launch(Manifest.permission.ACCESS_COARSE_LOCATION) }, Modifier.fillMaxWidth())
        message?.let { Label(it, color = Palette.SecondaryText) }
    }
}

@Composable
private fun ZonesField(zones: List<String>, limit: Int, onZones: (List<String>) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    val all = remember { ZoneId.getAvailableZoneIds().filter { '/' in it && !it.startsWith("Etc") && !it.startsWith("SystemV") }.sorted() }
    fun name(id: String) = id.substringAfterLast('/').replace('_', ' ')
    Card(if (limit == 2) "Two cities" else "2 to $limit cities") {
        for (zone in zones) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Label(name(zone), Modifier.weight(1f), Type.Button)
                GlassIconButton(Lucide.X, "Remove ${name(zone)}", { onZones(zones - zone) })
            }
        }
        if (zones.size < limit) {
            Input(query, { query = it }, "Search for a city or region", icon = Lucide.Search)
            val words = query.trim().lowercase()
            val matches = if (words.length < 2) emptyList() else all.filter { it !in zones && words in it.lowercase().replace('_', ' ') }.take(6)
            for (zone in matches) {
                Label(
                    zone.replace('_', ' ').replace("/", ", "),
                    Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable {
                        onZones(zones + zone)
                        query = ""
                    }.padding(vertical = 13.dp),
                )
            }
            if (words.length >= 2 && matches.isEmpty()) Label("No match. Try the largest city in the same time zone.", color = Palette.SecondaryText)
        }
    }
}

@Composable
private fun PhotosField(config: WidgetConfig, onChange: ((WidgetConfig) -> WidgetConfig) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    val pick = rememberLauncherForActivityResult(PickMultipleVisualMedia(20)) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        busy = true
        scope.launch {
            val names = uris.mapNotNull { Engine.of(context).loader.photos.import(it) }
            failed = names.size < uris.size
            if (names.isNotEmpty()) onChange { it.copy(photos = names, photoIndex = 0) }
            busy = false
        }
    }
    Card("Photos") {
        Label(
            when (config.photos.size) {
                0 -> "Choose up to 20. Widgetzy keeps small copies, so your originals aren't touched."
                1 -> "1 photo chosen"
                else -> "${config.photos.size} photos chosen. Tap the widget to move on."
            },
            color = Palette.SecondaryText,
        )
        GlassButton(
            if (busy) "Copying…" else if (config.photos.isEmpty()) "Choose photos" else "Choose again",
            { pick.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly)) },
            Modifier.fillMaxWidth(), icon = Lucide.Images, color = if (config.photos.isEmpty()) Palette.Accent else null, enabled = !busy,
        )
        if (failed) Label("Some photos couldn't be opened and were left out.", color = Palette.SecondaryText)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AppsField(chosen: List<String>, limit: Int, onApps: (List<String>) -> Unit) {
    val context = LocalContext.current
    val installed by produceState(emptyList<Pair<String, String>>()) {
        value = withContext(Dispatchers.IO) { Engine.of(context).loader.phone.launchable() }
    }
    var query by rememberSaveable { mutableStateOf("") }
    Card("Apps") {
        Label("${chosen.size} of $limit chosen", color = Palette.SecondaryText)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            for (id in chosen) {
                val name = installed.firstOrNull { it.first == id }?.second ?: id
                GlassChip(name, true, { onApps(chosen - id) })
            }
        }
        if (chosen.size < limit) {
            Input(query, { query = it }, "Search your apps", icon = Lucide.Search)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                installed.filter { it.first !in chosen && it.second.contains(query.trim(), ignoreCase = true) }.take(12).forEach { (id, name) ->
                    GlassChip(name, false, {
                        onApps(chosen + id)
                        query = ""
                    })
                }
            }
        }
    }
}

@Composable
private fun DateField(date: Long?, onDate: (Long) -> Unit) {
    val context = LocalContext.current
    Card("Date") {
        val shown = date?.let { LocalDate.ofEpochDay(it).format(DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG)) }
        GlassButton(
            shown ?: "Choose a date",
            {
                val start = date?.let(LocalDate::ofEpochDay) ?: LocalDate.now()
                DatePickerDialog(context, { _, year, month, day -> onDate(LocalDate.of(year, month + 1, day).toEpochDay()) }, start.year, start.monthValue - 1, start.dayOfMonth).show()
            },
            Modifier.fillMaxWidth(), color = if (date == null) Palette.Accent else null,
        )
    }
}

@Composable
private fun TimesField(times: List<Int>, onChange: ((WidgetConfig) -> WidgetConfig) -> Unit) {
    val context = LocalContext.current
    val shown = times.ifEmpty { listOf(6 * 60, 6 * 60 + 30, 7 * 60, 8 * 60) }
    val format = DateFormat.getTimeFormat(context)
    Card("Alarm times") {
        Label("Tap one to change it", color = Palette.SecondaryText)
        shown.chunked(2).forEachIndexed { row, pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pair.forEachIndexed { column, minutes ->
                    val index = row * 2 + column
                    val at = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).withHour(minutes / 60).withMinute(minutes % 60)
                    GlassButton(
                        format.format(java.util.Date.from(Instant.from(at))),
                        {
                            TimePickerDialog(context, { _, hour, minute ->
                                onChange { it.copy(times = shown.toMutableList().also { list -> list[index] = hour * 60 + minute }) }
                            }, minutes / 60, minutes % 60, DateFormat.is24HourFormat(context)).show()
                        },
                        Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DurationsField(times: List<Int>, onChange: ((WidgetConfig) -> WidgetConfig) -> Unit) {
    val shown = times.ifEmpty { listOf(3, 5, 10, 25) }
    Card("Timer lengths") {
        Label("${shown.size} of 4 chosen, in minutes", color = Palette.SecondaryText)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            for (minutes in listOf(1, 2, 3, 4, 5, 7, 8, 10, 12, 15, 20, 25, 30, 45, 60, 90, 120)) {
                val chosen = minutes in shown
                GlassChip("$minutes", chosen, {
                    val next = if (chosen) shown - minutes else (shown + minutes).sorted()
                    if (next.size in 1..4) onChange { it.copy(times = next) }
                })
            }
        }
    }
}

@Composable
private fun TasksField(tasks: List<Task>, onChange: ((WidgetConfig) -> WidgetConfig) -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    fun add() {
        val entry = text.trim().take(80)
        if (entry.isEmpty()) return
        onChange { it.copy(tasks = it.tasks + Task((it.tasks.maxOfOrNull(Task::id) ?: 0) + 1, entry)) }
        text = ""
    }
    Card("Tasks") {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Input(text, { text = it }, "Add a task", Modifier.weight(1f), action = ImeAction.Send, onAction = ::add)
            GlassIconButton(Lucide.Check, "Add task", ::add, enabled = text.isNotBlank())
        }
        for (task in tasks) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Label(task.text, Modifier.weight(1f), color = if (task.done) Palette.SecondaryText else Palette.Text)
                GlassIconButton(Lucide.Trash2, "Delete ${task.text}", { onChange { it.copy(tasks = it.tasks.filter { kept -> kept.id != task.id }) } })
            }
        }
        if (tasks.any { it.done }) GlassButton("Clear finished", { onChange { it.copy(tasks = it.tasks.filter { task -> !task.done }) } }, Modifier.fillMaxWidth())
    }
}

@Composable
private fun NamesField(names: List<String>, limit: Int, onNames: (List<String>) -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    fun add() {
        // Several can be pasted at once, with commas or on separate lines.
        val entries = text.split(',', '\n').map { it.trim().take(24) }.filter { it.isNotEmpty() }
        if (entries.isEmpty()) return
        onNames((names + entries).distinct().take(limit))
        text = ""
    }
    Card("Names or choices") {
        Label("${names.size} of $limit. People, places to eat, films: anything to pick from.", color = Palette.SecondaryText)
        if (names.size < limit) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Input(text, { text = it }, "Add a name", Modifier.weight(1f), action = ImeAction.Send, onAction = ::add)
                GlassIconButton(Lucide.Check, "Add name", ::add, enabled = text.isNotBlank())
            }
        }
        for (name in names) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Label(name, Modifier.weight(1f))
                GlassIconButton(Lucide.Trash2, "Delete $name", { onNames(names - name) })
            }
        }
    }
}

/** The phone's own contact picker hands over just the chosen number, so no permission is needed. */
@Composable
private fun ContactsField(contacts: List<Contact>, limit: Int, onContacts: (List<Contact>) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val current by rememberUpdatedState(contacts)
    val report by rememberUpdatedState(onContacts)
    var failed by remember { mutableStateOf(false) }
    val pick = rememberLauncherForActivityResult(StartActivityForResult()) { result ->
        val uri = result.data?.data ?: return@rememberLauncherForActivityResult
        scope.launch {
            val chosen = withContext(Dispatchers.IO) { context.readContact(uri) }
            failed = chosen == null
            if (chosen != null) report((current + chosen).distinct().take(limit))
        }
    }
    Card(if (limit == 1) "Contact" else "Contacts") {
        for (contact in contacts) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Label(contact.name, type = Type.Button)
                    Label(contact.number, color = Palette.SecondaryText)
                }
                GlassIconButton(Lucide.X, "Remove ${contact.name}", { onContacts(contacts - contact) })
            }
        }
        if (contacts.size < limit) {
            GlassButton(
                "Choose from contacts",
                {
                    try {
                        pick.launch(Intent(Intent.ACTION_PICK, Phone.CONTENT_URI))
                    } catch (_: android.content.ActivityNotFoundException) {
                        failed = true
                    }
                },
                Modifier.fillMaxWidth(), color = if (contacts.isEmpty()) Palette.Accent else null,
            )
        }
        if (failed) Label("That contact couldn't be read. Try another one.", color = Palette.SecondaryText)
        Label("Widgetzy keeps only the names and numbers you choose here.", type = Type.Caption, color = Palette.SecondaryText)
    }
}

private fun Context.readContact(uri: Uri): Contact? = try {
    contentResolver.query(uri, arrayOf(Phone.DISPLAY_NAME, Phone.NUMBER), null, null, null)?.use { row ->
        if (row.moveToFirst()) Contact(row.getString(0).orEmpty().ifBlank { row.getString(1) }, row.getString(1)) else null
    }
} catch (_: SecurityException) {
    null
}

@Composable
private fun LinksField(links: List<Link>, limit: Int, places: Boolean, onLinks: (List<Link>) -> Unit) {
    var title by rememberSaveable { mutableStateOf("") }
    var target by rememberSaveable { mutableStateOf("") }
    fun add() {
        val address = target.trim()
        if (address.isEmpty()) return
        val full = if (places || "://" in address) address else "https://$address"
        // Only web pages: other schemes could make a widget do things its owner didn't expect.
        if (!places && Uri.parse(full).scheme !in setOf("https", "http")) return
        onLinks((links + Link(title.trim().take(20).ifEmpty { if (places) address.substringBefore(',').take(20) else Uri.parse(full).host.orEmpty().removePrefix("www.") }, full)).take(limit))
        title = ""
        target = ""
    }
    Card(if (places) "Addresses" else "Web addresses") {
        for (link in links) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Label(link.title, type = Type.Button)
                    Label(link.target, color = Palette.SecondaryText, maxLines = 1)
                }
                GlassIconButton(Lucide.X, "Remove ${link.title}", { onLinks(links - link) })
            }
        }
        if (links.size < limit) {
            Input(title, { title = it }, if (places) "Name, such as Home" else "Name")
            Input(target, { target = it }, if (places) "Street and city" else "example.com", onAction = ::add)
            GlassButton("Add", ::add, Modifier.fillMaxWidth(), color = if (links.isEmpty()) Palette.Accent else null, enabled = target.isNotBlank())
        }
    }
}

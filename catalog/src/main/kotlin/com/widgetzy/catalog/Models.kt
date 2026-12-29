package com.widgetzy.catalog

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Home screen sizes. The design size is the smallest canvas, in design units, a layout is drawn for. */
@Serializable
enum class WidgetSize(val label: String, val designWidth: Float, val designHeight: Float) {
    SMALL("2×2", 160f, 160f),
    STRIP("4×1", 320f, 72f),
    WIDE("4×2", 320f, 160f),
    LARGE("4×4", 320f, 320f),
}

@Serializable
enum class Template {
    NUMERAL, SENTENCE, SEGMENTS, TICK_DIAL, ARC, RINGS, BARS, CURVE, RIBBON, DOT_GRID, TIMELINE,
    TRACK, RADIAL_DAY, TANK, HORIZON, DISC, MATRIX, LIST, LIVE_TIME, TILES, KEYPAD,
}

/** Where a widget's data comes from. Each source knows what it needs before it can answer. */
@Serializable
enum class Source { TIME, ALARM, WEATHER, SKY, MUSIC, VOLUME, BATTERY, DEVICE, CALENDAR, PHOTOS, APPS, SENSOR, ENTRY, GAME, NONE }

/** What the user can fill in on a widget's setup screen. */
@Serializable
enum class Field { PLACE, ZONES, PHOTOS, APPS, TITLE, TEXT, DATE, TIMES, TASKS, NAMES, CONTACTS, LINKS, PLACES, GOAL }

@Serializable
data class WidgetDef(
    val id: String,
    val name: String,
    val category: String,
    val size: WidgetSize,
    val template: Template,
    val source: Source,
    val accent: String,
    val about: String,
    val fields: List<Field> = emptyList(),
    val keywords: List<String> = emptyList(),
    val minSdk: Int = 26,
    /** Draws at real size instead of scaling, so resizing reveals more. */
    val responsive: Boolean = false,
    /** How many apps, cities, names, contacts or links fit; 0 for the usual number. */
    val limit: Int = 0,
)

class Catalog(val widgets: List<WidgetDef>) {
    private val byId = widgets.associateBy { it.id }
    val categories: List<String> = widgets.map { it.category }.distinct()

    operator fun get(id: String): WidgetDef? = byId[id]

    /** Every word must start a word in the name, category, description or keywords. */
    fun search(query: String, category: String? = null, size: WidgetSize? = null): List<WidgetDef> {
        val words = query.words()
        return widgets.filter { def ->
            (category == null || def.category == category) && (size == null || def.size == size) && run {
                val terms = "${def.name} ${def.category} ${def.about} ${def.keywords.joinToString(" ")}".words()
                words.all { word -> terms.any { it.startsWith(word) } }
            }
        }
    }

    private fun String.words() = lowercase().split(Regex("[^\\p{L}\\p{N}]+")).filter { it.isNotEmpty() }

    companion object {
        private val json = Json { ignoreUnknownKeys = false }

        fun parse(text: String) = Catalog(json.decodeFromString<List<WidgetDef>>(text))
    }
}

@Serializable
enum class Theme(val label: String) { BLACK("Black"), GRADIENT("Tinted"), LIGHT("Light"), DYNAMIC("Material You") }

@Serializable
data class Place(val name: String, val lat: Double, val lon: Double)

@Serializable
data class Task(val id: Long, val text: String, val done: Boolean = false)

@Serializable
data class Reading(val time: Long, val heading: Float? = null, val pitch: Float? = null, val roll: Float? = null, val light: Float? = null, val pressure: Float? = null, val magnet: Float? = null)

@Serializable
data class Contact(val name: String, val number: String)

/** A web address or a street address, with the name to show for it. */
@Serializable
data class Link(val title: String, val target: String)

/** Everything one placed widget remembers. */
@Serializable
data class WidgetConfig(
    val widget: String,
    val theme: Theme = Theme.BLACK,
    val accent: String? = null,
    val place: Place? = null,
    val zones: List<String> = emptyList(),
    val photos: List<String> = emptyList(),
    val photoIndex: Int = 0,
    val apps: List<String> = emptyList(),
    val title: String = "",
    val text: String = "",
    val date: Long? = null,
    /** Minutes after midnight, or minutes long for timers. */
    val times: List<Int> = emptyList(),
    val tasks: List<Task> = emptyList(),
    val count: Int = 0,
    /** Epoch days on which the habit was done. */
    val days: Set<Long> = emptySet(),
    val calc: CalcState = CalcState(),
    /** Wall-clock start while the stopwatch runs. */
    val startedAt: Long? = null,
    val elapsed: Long = 0,
    val reading: Reading? = null,
    val names: List<String> = emptyList(),
    val game: Game = Game(),
    val contacts: List<Contact> = emptyList(),
    val links: List<Link> = emptyList(),
    val goal: Int = 0,
    /** The day [count] last changed, for counters that start again. */
    val counted: Long = 0,
    /** Named numbers for tools that need more than one. */
    val numbers: Map<String, Long> = emptyMap(),
)

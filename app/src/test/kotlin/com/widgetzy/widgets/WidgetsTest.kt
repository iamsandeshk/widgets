package com.widgetzy.widgets

import android.app.Application
import com.widgetzy.catalog.Field
import com.widgetzy.catalog.Games
import com.widgetzy.catalog.Source
import com.widgetzy.catalog.Task
import com.widgetzy.catalog.Template
import com.widgetzy.catalog.Theme
import com.widgetzy.catalog.WidgetConfig
import com.widgetzy.data.DataState
import com.widgetzy.data.Torch
import com.widgetzy.data.WidgetData
import com.widgetzy.engine.layouts.LAYOUTS
import com.widgetzy.widgets.gallery.Samples
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Draws every widget in the catalogue. Sheets for a person to look at go to app/build/sheets. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], application = Application::class, qualifiers = "w411dp-h891dp-xhdpi")
class WidgetsTest : Drawings() {
    /** `-Pcategory=Games` draws one category, or every widget with that keyword, in every theme, at odd sizes and in motion, for a quick look. */
    @Test
    fun `one category in detail`() {
        val name = System.getProperty("category").orEmpty()
        assumeTrue(name.isNotEmpty())
        val widgets = catalog.widgets.filter { it.category in name.split(',') || name in it.keywords }.sortedBy { it.size }
        sheet("detail-odd", widgets.flatMap { def -> ODD.getValue(def.size).map { draw(def, size = it) } }, 2000)
        sheet("detail-light", widgets.map { draw(it, WidgetConfig(it.id, Theme.LIGHT)) }, 2100)
        Torch.on = true
        sheet("detail-tinted", widgets.map { draw(it, WidgetConfig(it.id, Theme.GRADIENT)) }, 2100)
        Torch.on = false
        sheet("detail-launcher", widgets.map(::launched), 2100)
        sheet("detail-12h", widgets.map { draw(it, state = Samples.data(context, it, WidgetConfig(it.id), now.withHour(22).withMinute(48), false, true)) }, 2100)
        val moving = widgets.filter { it.id in Games.ANIMATED }
        if (moving.isNotEmpty()) {
            sheet("detail-motion", moving.flatMap { def -> listOf(0.05f, 0.3f, 0.6f, 0.85f).map { draw(def, state = Samples.data(context, def, WidgetConfig(def.id), now, true, motion = it)) } }, 2820)
        }
        val fresh = widgets.filter { it.source in setOf(Source.GAME, Source.SENSOR, Source.ENTRY, Source.NONE) && LINKED.none(it.fields::contains) }
        // A round that hasn't started yet, as on a widget just placed.
        if (fresh.isNotEmpty()) sheet("detail-fresh", fresh.map { draw(it, state = DataState.Ready(WidgetData(now, WidgetConfig(it.id, names = listOf("Maya", "Leo", "Ines"), text = "Milk", goal = 500, date = 20_000, tasks = listOf(Task(1, "Milk")))))) }, 2100)
    }

    @Test
    fun `the catalogue and the layouts match`() {
        assertEquals(catalog.widgets.map { it.id }.toSet(), LAYOUTS.keys)
        assertEquals(Template.entries.toSet(), catalog.widgets.map { it.template }.toSet())
    }

    @Test
    fun `every widget draws with sample data`() {
        for ((category, widgets) in catalog.widgets.groupBy { it.category }) {
            sheet(category.lowercase().replace(' ', '-'), widgets.sortedBy { it.size }.map { draw(it) })
        }
    }

    @Test
    fun `every widget draws in every theme`() {
        for (theme in Theme.entries) sheet("theme-${theme.name.lowercase()}", catalog.widgets.sortedBy { it.size }.map { draw(it, WidgetConfig(it.id, theme)) }, 2400)
    }

    private companion object {
        val LINKED = setOf(Field.CONTACTS, Field.LINKS, Field.PLACES)
    }
}

package com.widgetzy.widgets

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Color
import android.util.SizeF
import com.widgetzy.catalog.CalcState
import com.widgetzy.catalog.WidgetConfig
import com.widgetzy.catalog.WidgetSize
import com.widgetzy.data.Access
import com.widgetzy.data.Action
import com.widgetzy.data.DataState
import com.widgetzy.engine.Part
import com.widgetzy.engine.WidgetRenderer
import com.widgetzy.widgets.gallery.Samples
import com.widgetzy.widgets.gallery.preview
import kotlin.math.abs
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** What a launcher demands of every widget, and what the catalogue promises: no two alike. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], application = Application::class, qualifiers = "w411dp-h891dp-xhdpi")
class LimitsTest : Drawings() {
    /** Compares shapes in grey, so that a recolour of another widget counts as the same. */
    @Test
    fun `no two widgets look alike`() {
        val prints = catalog.widgets.associate { def ->
            val small = Bitmap.createScaledBitmap(draw(def), 32, 32 * def.size.preview.height.toInt() / def.size.preview.width.toInt(), true)
            val grey = (0 until small.width * small.height).map { small.getPixel(it % small.width, it / small.width) }
                .map { (Color.red(it) * 3 + Color.green(it) * 6 + Color.blue(it)) / 10 }
            def to grey
        }
        val close = prints.entries.flatMap { (a, one) ->
            prints.entries.filter { (b, _) -> b.size == a.size && b.id > a.id }
                .map { (b, two) -> Triple(a.id, b.id, one.zip(two).sumOf { (x, y) -> abs(x - y) } / one.size.toDouble()) }
        }.sortedBy { it.third }
        close.take(8).forEach { println("closest: $it") }
        assertTrue("Too alike: ${close.first()}", close.first().third > 3)
    }

    @Test
    fun `states without data say what to do`() {
        val states = listOf(
            DataState.NeedsSetup("Choose a place"), DataState.NeedsPermission(Access.MUSIC, "Allow access to what's playing"),
            DataState.Unavailable("No forecast. Tap to try again", Action(Action.Kind.REFRESH), "cloud"),
        )
        val widgets = WidgetSize.entries.map { size -> catalog.widgets.first { it.size == size } }
        sheet("states", widgets.flatMap { def -> states.map { draw(def, state = it) } })
    }

    @Test
    fun `every widget becomes views a launcher can show`() {
        val pictures = catalog.widgets.sortedBy { it.size }.map { def ->
            val rendered = render(def)
            for (clock in rendered.parts.filterIsInstance<Part.Clock>().filter { it.cut == null }) {
                assertTrue("${def.id}: a clock is cut off", clock.box.top >= 0 && clock.box.bottom * rendered.unit <= rendered.height + 1)
            }
            launched(def)
        }
        sheet("launcher", pictures, 2400)
    }

    @Test
    fun `every widget draws at odd sizes`() {
        for (size in WidgetSize.entries) {
            sheet("odd-${size.name.lowercase()}", catalog.widgets.filter { it.size == size }.flatMap { def -> ODD.getValue(size).map { draw(def, size = it) } }, 2400)
        }
        val calculator = checkNotNull(catalog["calculator"])
        val shapes = listOf(SizeF(160f, 160f), SizeF(160f, 340f), SizeF(340f, 160f), SizeF(340f, 340f), SizeF(340f, 500f))
        sheet("calculator", shapes.map { draw(calculator, size = it) })
        sheet("calculator-long", shapes.map { draw(calculator, WidgetConfig("calculator", calc = CalcState("123456789×987654321+55555", "")), it) })
    }

    /** The largest a launcher may ask for: a whole phone screen, four sizes at once. */
    @Test
    fun `the largest widgets stay within Android's memory limit`() {
        val sizes = listOf(SizeF(400f, 800f), SizeF(800f, 380f), SizeF(400f, 600f), SizeF(600f, 380f))
        val quality = WidgetRenderer.quality(context, sizes)
        val metrics = context.resources.displayMetrics
        val limit = 6L * metrics.widthPixels * metrics.heightPixels
        for (def in catalog.widgets) {
            val bytes = sizes.sumOf { size ->
                val rendered = renderer.render(def, WidgetConfig(def.id), Samples.data(context, def, WidgetConfig(def.id), now, true), size, quality)
                rendered.art.byteCount + rendered.parts.sumOf { part ->
                    when (part) {
                        is Part.Hands -> part.hour.byteCount + part.minute.byteCount + (part.second?.byteCount ?: 0)
                        is Part.Overlay -> part.image.byteCount
                        else -> 0
                    }
                }.toLong()
            }
            assertTrue("${def.id} uses $bytes of $limit", bytes < limit)
        }
    }
}

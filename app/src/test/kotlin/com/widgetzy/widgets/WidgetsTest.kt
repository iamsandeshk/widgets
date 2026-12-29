package com.widgetzy.widgets

import android.app.Application
import android.app.PendingIntent
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.util.SizeF
import android.view.View
import android.widget.FrameLayout
import com.widgetzy.catalog.CalcState
import com.widgetzy.catalog.Template
import com.widgetzy.catalog.Theme
import com.widgetzy.catalog.WidgetConfig
import com.widgetzy.catalog.WidgetDef
import com.widgetzy.catalog.WidgetSize
import com.widgetzy.data.Access
import com.widgetzy.data.Action
import com.widgetzy.data.DataState
import com.widgetzy.engine.Assets
import com.widgetzy.engine.WidgetRenderer
import com.widgetzy.engine.layouts.LAYOUTS
import com.widgetzy.widgets.gallery.Samples
import com.widgetzy.widgets.gallery.preview
import java.io.File
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Draws every widget in the catalogue. Sheets for a person to look at go to app/build/sheets. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], application = Application::class, qualifiers = "w411dp-h891dp-xhdpi")
class WidgetsTest {
    private val context by lazy { RuntimeEnvironment.getApplication() }
    private val catalog by lazy { Assets.of(context).catalog }
    private val renderer by lazy { WidgetRenderer(context) }
    private val now = ZonedDateTime.of(2026, 10, 14, 10, 8, 36, 0, ZoneId.of("Europe/Lisbon"))

    private fun draw(def: WidgetDef, config: WidgetConfig = WidgetConfig(def.id), size: SizeF = def.size.preview, state: DataState? = null): Bitmap {
        val shown = state ?: Samples.data(context, def, config, now, true)
        return renderer.picture(renderer.render(def, config, shown, size, 1f, 28f), now, true)
    }

    private fun sheet(name: String, pictures: List<Bitmap>, width: Int = 1420) {
        val gap = 20
        val spots = mutableListOf<Triple<Bitmap, Int, Int>>()
        var x = gap
        var y = gap
        var row = 0
        for (picture in pictures) {
            if (x + picture.width + gap > width) {
                x = gap
                y += row + gap
                row = 0
            }
            spots += Triple(picture, x, y)
            x += picture.width + gap
            row = maxOf(row, picture.height)
        }
        val sheet = Bitmap.createBitmap(width, y + row + gap, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(sheet)
        canvas.drawColor(0xFF6E7480.toInt())
        spots.forEach { (picture, left, top) -> canvas.drawBitmap(picture, left.toFloat(), top.toFloat(), null) }
        val file = File("build/sheets/$name.png").also { it.parentFile?.mkdirs() }
        file.outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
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

    @Test
    fun `every widget draws at odd sizes`() {
        val sizes = mapOf(
            WidgetSize.SMALL to listOf(SizeF(130f, 180f), SizeF(210f, 150f)),
            WidgetSize.STRIP to listOf(SizeF(250f, 60f), SizeF(420f, 110f)),
            WidgetSize.WIDE to listOf(SizeF(270f, 130f), SizeF(400f, 230f)),
            WidgetSize.LARGE to listOf(SizeF(270f, 380f), SizeF(420f, 300f)),
        )
        for (size in WidgetSize.entries) {
            sheet("odd-${size.name.lowercase()}", catalog.widgets.filter { it.size == size }.flatMap { def -> sizes.getValue(size).map { draw(def, size = it) } }, 2400)
        }
        val calculator = checkNotNull(catalog["calculator"])
        val shapes = listOf(SizeF(160f, 160f), SizeF(160f, 340f), SizeF(340f, 160f), SizeF(340f, 340f), SizeF(340f, 500f))
        sheet("calculator", shapes.map { draw(calculator, size = it) })
        sheet("calculator-long", shapes.map { draw(calculator, WidgetConfig("calculator", calc = CalcState("123456789×987654321+55555", "")), it) })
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
    fun `every widget becomes views a launcher can show`() {
        val tap = PendingIntent.getActivity(context, 0, Intent(), PendingIntent.FLAG_IMMUTABLE)
        val pictures = catalog.widgets.sortedBy { it.size }.map { def ->
            val size = def.size.preview
            val rendered = renderer.render(def, WidgetConfig(def.id), Samples.data(context, def, WidgetConfig(def.id), now, true), size)
            for (clock in rendered.parts.filterIsInstance<com.widgetzy.engine.Part.Clock>()) {
                assertTrue("${def.id}: a clock is cut off", clock.box.top >= 0 && clock.box.bottom * rendered.unit <= rendered.height + 1)
            }
            val parent = FrameLayout(context)
            val view = renderer.views(rendered) { tap }.apply(context, parent)
            val width = rendered.width.toInt()
            val height = rendered.height.toInt()
            view.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY))
            view.layout(0, 0, width, height)
            Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also { view.draw(Canvas(it)) }
        }
        sheet("launcher", pictures, 2400)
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
                        is com.widgetzy.engine.Part.Hands -> part.hour.byteCount + part.minute.byteCount + (part.second?.byteCount ?: 0)
                        is com.widgetzy.engine.Part.Overlay -> part.image.byteCount
                        else -> 0
                    }
                }.toLong()
            }
            assertTrue("${def.id} uses $bytes of $limit", bytes < limit)
        }
    }
}

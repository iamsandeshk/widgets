package com.widgetzy.widgets

import android.app.PendingIntent
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.util.SizeF
import android.view.View
import android.widget.FrameLayout
import com.widgetzy.catalog.WidgetConfig
import com.widgetzy.catalog.WidgetDef
import com.widgetzy.catalog.WidgetSize
import com.widgetzy.data.DataState
import com.widgetzy.engine.Assets
import com.widgetzy.engine.Rendered
import com.widgetzy.engine.WidgetRenderer
import com.widgetzy.widgets.gallery.Samples
import com.widgetzy.widgets.gallery.preview
import java.io.File
import java.time.ZoneId
import java.time.ZonedDateTime
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** Draws widgets with sample data and saves sheets of them for a person to look at. */
abstract class Drawings {
    protected val context by lazy { RuntimeEnvironment.getApplication() }
    protected val catalog by lazy { Assets.of(context).catalog }
    protected val renderer by lazy { WidgetRenderer(context) }
    protected val now = ZonedDateTime.of(2026, 10, 14, 10, 8, 36, 0, ZoneId.of("Europe/Lisbon"))

    protected fun draw(def: WidgetDef, config: WidgetConfig = WidgetConfig(def.id), size: SizeF = def.size.preview, state: DataState? = null): Bitmap {
        val shown = state ?: Samples.data(context, def, config, now, true)
        return renderer.picture(renderer.render(def, config, shown, size, 1f, 28f), now, true)
    }

    protected fun render(def: WidgetDef): Rendered = renderer.render(def, WidgetConfig(def.id), Samples.data(context, def, WidgetConfig(def.id), now, true), def.size.preview, 1f, 28f)

    /** The widget as a launcher builds it, from views, with live parts showing the real time. */
    protected fun launched(def: WidgetDef): Bitmap {
        val rendered = render(def)
        val tap = PendingIntent.getActivity(context, 0, Intent(), PendingIntent.FLAG_IMMUTABLE)
        val view = renderer.views(rendered) { tap }.apply(context, FrameLayout(context))
        val width = rendered.width.toInt()
        val height = rendered.height.toInt()
        view.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY))
        view.layout(0, 0, width, height)
        return Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also { view.draw(Canvas(it)) }
    }

    protected fun sheet(name: String, pictures: List<Bitmap>, width: Int = 1420) {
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

    protected companion object {
        val ODD = mapOf(
            WidgetSize.SMALL to listOf(SizeF(130f, 180f), SizeF(210f, 150f)),
            WidgetSize.STRIP to listOf(SizeF(250f, 60f), SizeF(420f, 110f)),
            WidgetSize.WIDE to listOf(SizeF(270f, 130f), SizeF(400f, 230f)),
            WidgetSize.LARGE to listOf(SizeF(270f, 380f), SizeF(420f, 300f)),
        )
    }
}

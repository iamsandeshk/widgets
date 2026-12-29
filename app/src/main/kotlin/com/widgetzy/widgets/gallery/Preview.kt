package com.widgetzy.widgets.gallery

import android.graphics.Bitmap
import android.text.format.DateFormat
import android.util.LruCache
import android.util.SizeF
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.widgetzy.catalog.WidgetConfig
import com.widgetzy.catalog.WidgetDef
import com.widgetzy.catalog.WidgetSize
import com.widgetzy.data.DataState
import com.widgetzy.engine.Engine
import com.widgetzy.ui.Palette
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Preview proportions, close to what common launchers give each size. */
val WidgetSize.preview: SizeF
    get() = when (this) {
        WidgetSize.SMALL -> SizeF(164f, 164f)
        WidgetSize.STRIP -> SizeF(340f, 78f)
        WidgetSize.WIDE -> SizeF(340f, 164f)
        WidgetSize.LARGE -> SizeF(340f, 340f)
    }

/** Kilobytes of finished previews to keep while scrolling. */
private val cache = object : LruCache<String, Bitmap>(48 * 1024) {
    override fun sizeOf(key: String, value: Bitmap) = value.byteCount / 1024
}

/** Drawn by the widget engine itself, with [state] or, failing that, sample data. */
@Composable
fun WidgetPreview(def: WidgetDef, config: WidgetConfig, modifier: Modifier = Modifier, fahrenheit: Boolean = false, state: DataState? = null) {
    val context = LocalContext.current
    val now = ZonedDateTime.now().truncatedTo(ChronoUnit.MINUTES)
    val key = "$config/$fahrenheit/$now/${LocalConfiguration.current.uiMode}"
    val picture by produceState<ImageBitmap?>(if (state == null) cache.get(key)?.asImageBitmap() else null, key, state) {
        if (value != null && state == null) return@produceState
        value = withContext(Dispatchers.Default) {
            val engine = Engine.of(context)
            val is24 = DateFormat.is24HourFormat(context)
            val shown = state ?: Samples.data(context, def, config, now, is24, fahrenheit)
            val rendered = engine.renderer.render(def, config, shown, def.size.preview, 0.9f, 28f)
            engine.renderer.picture(rendered, now, is24).also { if (state == null) cache.put(key, it) }
        }.asImageBitmap()
    }
    val size = def.size.preview
    Box(modifier.fillMaxWidth().aspectRatio(size.width / size.height).border(1.dp, Palette.Fill, RoundedCornerShape(28.dp))) {
        val image = picture
        if (image != null) {
            Image(image, null, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds)
        } else {
            Box(Modifier.fillMaxSize().background(Palette.Card, RoundedCornerShape(28.dp)))
        }
    }
}

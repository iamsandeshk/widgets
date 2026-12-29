package com.widgetzy.engine

import android.content.Context
import android.graphics.Path
import android.graphics.Typeface
import androidx.core.graphics.PathParser
import com.widgetzy.catalog.Catalog
import kotlinx.serialization.json.Json

/** Fonts, icons and the catalogue, each read once. */
class Assets private constructor(context: Context) {
    private val assets = context.applicationContext.assets
    private val fonts = HashMap<Int, Typeface>()

    val catalog: Catalog by lazy { Catalog.parse(read("widgets.json")) }

    private val icons: Map<String, Path> by lazy {
        Json.decodeFromString<Map<String, List<String>>>(read("icons.json")).mapValues { (_, parts) ->
            Path().apply { parts.forEach { addPath(PathParser.createPathFromPathData(it)) } }
        }
    }

    fun icon(name: String): Path = requireNotNull(icons[name]) { "No icon named $name" }

    fun font(weight: Int): Typeface = synchronized(fonts) {
        fonts.getOrPut(weight) {
            Typeface.Builder(assets, "fonts/Inter.ttf").setFontVariationSettings("'wght' $weight").build() ?: Typeface.DEFAULT
        }
    }

    private fun read(name: String) = assets.open(name).bufferedReader().use { it.readText() }

    companion object {
        @Volatile private var instance: Assets? = null

        fun of(context: Context): Assets = instance ?: synchronized(this) { instance ?: Assets(context).also { instance = it } }
    }
}

package com.widgetzy.engine

import android.content.Context
import android.content.res.Configuration
import android.graphics.Color
import android.os.Build
import androidx.core.graphics.ColorUtils
import com.widgetzy.catalog.Theme
import com.widgetzy.catalog.WidgetConfig
import com.widgetzy.catalog.WidgetDef

/** The colours of one widget. Layouts use only these, so every widget works in every theme. */
data class Look(
    val top: Int,
    val bottom: Int,
    val text: Int,
    val muted: Int,
    /** Empty parts of bars, rings and grids. */
    val track: Int,
    /** Raised surfaces such as tiles and keys. */
    val panel: Int,
    val accent: Int,
    val onAccent: Int,
) {
    fun accent(alpha: Float) = ColorUtils.setAlphaComponent(accent, (alpha * 255).toInt())

    companion object {
        /** Below this, small accent text on a light card is hard to read. */
        private const val CONTRAST = 3.6

        fun of(context: Context, def: WidgetDef, config: WidgetConfig): Look {
            val accent = Color.parseColor(config.accent ?: def.accent)
            return when (config.theme) {
                Theme.BLACK -> dark(Color.BLACK, Color.BLACK, accent)

                Theme.GRADIENT -> dark(
                    ColorUtils.blendARGB(Color.BLACK, accent, 0.10f),
                    ColorUtils.blendARGB(Color.BLACK, accent, 0.36f),
                    accent,
                )

                Theme.LIGHT -> light(Color.rgb(250, 250, 248), Color.rgb(238, 238, 234), accent)

                Theme.DYNAMIC -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) dynamic(context) else dark(Color.BLACK, Color.BLACK, accent)
            }
        }

        private fun dark(top: Int, bottom: Int, accent: Int): Look {
            val readable = readable(accent, bottom, Color.WHITE)
            return Look(
                top, bottom, Color.WHITE, 0xFFA3A3A8.toInt().over(bottom), 0x2EFFFFFF, 0x24FFFFFF, readable, on(readable),
            )
        }

        private fun light(top: Int, bottom: Int, accent: Int): Look {
            val readable = readable(accent, bottom, Color.BLACK)
            return Look(top, bottom, 0xFF111113.toInt(), 0xFF5F5F64.toInt(), 0x1F000000, 0x14000000, readable, on(readable))
        }

        @androidx.annotation.RequiresApi(Build.VERSION_CODES.S)
        private fun dynamic(context: Context): Look {
            fun color(id: Int) = context.getColor(id)
            val night = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
            return if (night) {
                val card = color(android.R.color.system_accent1_900)
                val accent = color(android.R.color.system_accent1_200)
                Look(
                    card, card, color(android.R.color.system_neutral1_50), color(android.R.color.system_neutral2_300),
                    0x2EFFFFFF, color(android.R.color.system_accent1_800), accent, on(accent),
                )
            } else {
                val card = color(android.R.color.system_accent1_100)
                val accent = color(android.R.color.system_accent1_600)
                Look(
                    card, card, color(android.R.color.system_neutral1_900), color(android.R.color.system_neutral2_700),
                    0x24000000, color(android.R.color.system_accent1_50), accent, on(accent),
                )
            }
        }

        /** Grey text gets a little lighter on tinted cards, where plain grey would sink in. */
        private fun Int.over(card: Int) = if (card == Color.BLACK) this else ColorUtils.blendARGB(this, Color.WHITE, 0.3f)

        private fun on(color: Int) = if (ColorUtils.calculateLuminance(color) > 0.35) 0xFF111113.toInt() else Color.WHITE

        private fun readable(color: Int, card: Int, towards: Int): Int {
            var result = color
            var mix = 0f
            while (ColorUtils.calculateContrast(result, card) < CONTRAST && mix < 1f) {
                mix += 0.05f
                result = ColorUtils.blendARGB(color, towards, mix)
            }
            return result
        }
    }
}

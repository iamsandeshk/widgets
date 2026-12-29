package com.widgetzy.ui

import android.os.Build
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.Shadow

enum class GlassQuality {
    /** Android 13+: blur and edge refraction. */
    FULL,

    /** Android 12: blur only. */
    BLUR,

    /** Older: a solid panel. */
    SOLID,
    ;

    companion object {
        val device: GlassQuality = when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> FULL
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> BLUR
            else -> SOLID
        }
    }
}

@Immutable
data class GlassStyle(
    /** 0 = clear, 1 = tinted. */
    val tint: Float = 0.4f,
    val haptics: Boolean = true,
    val quality: GlassQuality = GlassQuality.device,
)

val LocalGlassStyle = staticCompositionLocalOf { GlassStyle() }

/** What glass refracts. Null inside ordinary content, where glass would be sampling itself. */
val LocalBackdrop = staticCompositionLocalOf<Backdrop?> { null }

/** True on a glass panel, where another live glass layer can miss frames and must not be used. */
internal val LocalOnGlass = staticCompositionLocalOf { false }

/** Spring used by glass that follows a finger. */
internal fun <T> bouncy() = spring<T>(dampingRatio = 0.62f, stiffness = 420f)

internal fun <T> snappy() = spring<T>(dampingRatio = 0.86f, stiffness = Spring.StiffnessMediumLow)

/**
 * [content] is what the glass floats over; [controls] are drawn on top and refract it.
 */
@Composable
fun GlassScaffold(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
    controls: @Composable BoxScope.() -> Unit,
) {
    // The recorded layer needs an opaque base, or empty areas would refract as black holes.
    val backdrop = rememberLayerBackdrop {
        drawRect(Palette.Background)
        drawContent()
    }
    Box(modifier.fillMaxSize().background(Palette.Background)) {
        Box(Modifier.fillMaxSize().layerBackdrop(backdrop)) {
            CompositionLocalProvider(LocalBackdrop provides null) { content() }
        }
        CompositionLocalProvider(LocalBackdrop provides backdrop) { controls() }
    }
}

/** Wrap what sits on a glass panel in this: its controls become plain fills instead of glass on glass. */
@Composable
fun OnGlass(content: @Composable () -> Unit) =
    CompositionLocalProvider(LocalBackdrop provides null, LocalOnGlass provides true) { content() }

/**
 * Draws a glass surface behind this element. Without a backdrop to refract, it becomes a plain
 * translucent fill, which is how controls inside scrolling content look.
 */
@Composable
fun Modifier.glass(
    shape: Shape,
    color: Color? = null,
    refraction: Dp = 18.dp,
    elevated: Boolean = true,
    layer: (GraphicsLayerScope.() -> Unit)? = null,
): Modifier {
    val style = LocalGlassStyle.current
    val backdrop = LocalBackdrop.current
    val edge = Modifier.border(0.7.dp, EDGE, shape)
    if (backdrop == null) {
        val base = if (layer != null) Modifier.graphicsLayer(layer) else Modifier
        return this.then(base).clip(shape).background(color ?: Palette.Fill).then(edge)
    }
    if (style.quality == GlassQuality.SOLID) {
        val base = if (layer != null) Modifier.graphicsLayer(layer) else Modifier
        return this.then(base).clip(shape).background(color?.compositeOver(SOLID) ?: SOLID).then(edge)
    }
    val surface = color?.copy(alpha = 0.82f + 0.15f * style.tint) ?: TINT.copy(alpha = 0.16f + 0.7f * style.tint)
    val blurRadius = lerp(3.dp, 20.dp, style.tint)
    return this.drawBackdrop(
        backdrop = backdrop,
        shape = { shape },
        effects = {
            vibrancy()
            blur(blurRadius.toPx())
            if (style.quality == GlassQuality.FULL) lens(refraction.toPx() * 0.7f, refraction.toPx() * 1.5f)
        },
        highlight = { Highlight.Default },
        shadow = { if (elevated) Shadow(radius = 22.dp, color = Color.Black.copy(alpha = 0.18f)) else null },
        layerBlock = layer,
        onDrawSurface = { drawRect(surface) },
    )
}

private val TINT = Color(0xFF14161D)
private val SOLID = Color(0xFF1D2028)
private val EDGE = Brush.linearGradient(listOf(Color(0x52FFFFFF), Color(0x0FFFFFFF), Color(0x2EFFFFFF)))

/** Haptics that respect the user's setting. */
class GlassHaptics internal constructor(private val feedback: HapticFeedback, private val enabled: Boolean) {
    fun tick() = perform(HapticFeedbackType.SegmentTick)

    fun toggle(on: Boolean) = perform(if (on) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff)

    fun confirm() = perform(HapticFeedbackType.Confirm)

    fun press() = perform(HapticFeedbackType.ContextClick)

    private fun perform(type: HapticFeedbackType) {
        if (enabled) feedback.performHapticFeedback(type)
    }
}

@Composable
fun rememberGlassHaptics(): GlassHaptics {
    val feedback = LocalHapticFeedback.current
    val enabled = LocalGlassStyle.current.haptics
    return remember(feedback, enabled) { GlassHaptics(feedback, enabled) }
}

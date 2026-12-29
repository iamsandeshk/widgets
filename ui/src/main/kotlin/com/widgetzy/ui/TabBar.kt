package com.widgetzy.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.highlight.Highlight
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

data class GlassTab(val icon: ImageVector, val label: String)

/**
 * The selection is a second piece of glass sitting on the bar. It stretches as it travels, and can
 * be picked up and dragged, when it swells into a lens over the icons beneath.
 */
@Composable
fun GlassTabBar(tabs: List<GlassTab>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val scope = rememberCoroutineScope()
    val haptics = rememberGlassHaptics()
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val select by rememberUpdatedState(onSelect)
    val position = remember { Animatable(selected.toFloat()) }
    var dragging by remember { mutableStateOf(false) }
    val press by animateFloatAsState(if (dragging) 1f else 0f, bouncy(), label = "press")
    LaunchedEffect(selected) { if (!dragging) position.animateTo(selected.toFloat(), bouncy()) }

    val lensing = LocalGlassStyle.current.quality == GlassQuality.FULL && LocalBackdrop.current != null
    val bar = rememberLayerBackdrop()

    BoxWithConstraints(modifier.height(64.dp)) {
        val tabWidth = (maxWidth - 8.dp) / tabs.size
        val place: GraphicsLayerScope.() -> Unit = {
            val x = 4.dp.toPx() + tabWidth.toPx() * position.value
            translationX = if (rtl) -x else x
        }
        val morph: GraphicsLayerScope.() -> Unit = {
            val speed = (abs(position.velocity) / 14f).coerceIn(0f, 1f)
            scaleX = 1f + 0.22f * speed + 0.12f * press
            scaleY = 1f - 0.12f * speed + 0.2f * press
        }

        Box(Modifier.fillMaxSize().then(if (lensing) Modifier.layerBackdrop(bar) else Modifier)) {
            Box(Modifier.fillMaxSize().glass(CircleShape, refraction = 22.dp))
            if (!lensing) {
                Box(
                    Modifier.graphicsLayer(place).padding(vertical = 4.dp).width(tabWidth).fillMaxHeight()
                        .graphicsLayer(morph).background(Color(0x2EFFFFFF), CircleShape),
                )
            }
            Row(Modifier.fillMaxSize().padding(horizontal = 4.dp)) {
                tabs.forEachIndexed { i, tab ->
                    // Blends as the selection passes, so the colour travels with the glass.
                    val near = (1f - abs(position.value - i)).coerceIn(0f, 1f)
                    val tint = androidx.compose.ui.graphics.lerp(Palette.Text, ACTIVE, near)
                    Column(
                        Modifier.weight(1f).fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(tab.icon, null, tint = tint, size = 23.dp)
                        Label(tab.label, type = Type.Tab, color = tint, maxLines = 1)
                    }
                }
            }
        }
        if (lensing) {
            Box(
                Modifier.graphicsLayer(place).padding(vertical = 4.dp).width(tabWidth).fillMaxHeight()
                    .drawBackdrop(
                        bar,
                        { CircleShape },
                        effects = { if (press > 0.01f) lens(12.dp.toPx() * press, 20.dp.toPx() * press) },
                        highlight = { Highlight.Default.copy(alpha = 0.35f + 0.65f * press.coerceIn(0f, 1f)) },
                        shadow = null,
                        layerBlock = morph,
                        onDrawSurface = { drawRect(Color.White.copy(alpha = (0.15f - 0.08f * press).coerceIn(0f, 1f))) },
                    ),
            )
        }
        Row(
            Modifier
                .fillMaxSize()
                .padding(horizontal = 4.dp)
                .selectableGroup()
                .pointerInput(tabs.size, rtl) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val drag = awaitHorizontalTouchSlopOrCancellation(down.id) { c, _ -> c.consume() }
                            ?: return@awaitEachGesture
                        dragging = true
                        var last = position.value.roundToInt()
                        fun follow(x: Float) {
                            val at = x / size.width * tabs.size - 0.5f
                            val target = (if (rtl) tabs.size - 1 - at else at).coerceIn(0f, tabs.size - 1f)
                            scope.launch { position.animateTo(target, snappy()) }
                            if (target.roundToInt() != last) haptics.tick()
                            last = target.roundToInt()
                        }
                        follow(drag.position.x)
                        horizontalDrag(drag.id) {
                            it.consume()
                            follow(it.position.x)
                        }
                        dragging = false
                        scope.launch { position.animateTo(last.toFloat(), bouncy()) }
                        select(last)
                    }
                },
        ) {
            tabs.forEachIndexed { i, tab ->
                Box(
                    Modifier.weight(1f).fillMaxHeight()
                        .selectable(i == selected, remember { MutableInteractionSource() }, null, role = Role.Tab) {
                            if (i != selected) haptics.tick()
                            select(i)
                        }
                        .describedAs(tab.label),
                )
            }
        }
    }
}

private val ACTIVE = Color(0xFF6FA8FF)

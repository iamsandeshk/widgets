package com.widgetzy.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.Shadow

/**
 * White at rest; turns to clear glass that magnifies the track while [press] approaches 1. On a glass
 * panel it only turns translucent, since glass there cannot refract reliably.
 */
@Composable
private fun Thumb(track: Backdrop, press: () -> Float, modifier: Modifier) {
    val lensing = LocalGlassStyle.current.quality == GlassQuality.FULL && !LocalOnGlass.current
    val active by remember(press) { derivedStateOf { press() > 0.01f } }
    Box(modifier.size(38.dp, 24.dp)) {
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val p = press().coerceIn(0f, 1f)
                    scaleX = 1f + 0.35f * p
                    scaleY = 1f + 0.35f * p
                    shadowElevation = if (p > 0f) 0f else 3.dp.toPx()
                    shape = CircleShape
                }
                .drawBehind {
                    val p = press().coerceIn(0f, 1f)
                    val radius = CornerRadius(size.height / 2)
                    drawRoundRect(Color.White.copy(alpha = 1f - (if (lensing) 0.85f else 0.55f) * p), cornerRadius = radius)
                    drawRoundRect(Color.White.copy(alpha = p), cornerRadius = radius, style = Stroke(1.dp.toPx()))
                },
        )
        if (lensing && active) {
            Box(
                Modifier.fillMaxSize().drawBackdrop(
                    track,
                    { CircleShape },
                    effects = {
                        val p = press().coerceIn(0f, 1f)
                        lens(7.dp.toPx() * p, 12.dp.toPx() * p)
                    },
                    highlight = { Highlight.Default.copy(alpha = press().coerceIn(0f, 1f)) },
                    shadow = { Shadow(radius = 5.dp, color = Color.Black.copy(alpha = 0.22f)) },
                    layerBlock = {
                        scaleX = 1f + 0.35f * press()
                        scaleY = 1f + 0.35f * press()
                    },
                    onDrawSurface = {
                        drawRect(Color.White.copy(alpha = (1f - 0.82f * press()).coerceIn(0f, 1f)))
                    },
                ),
            )
        }
    }
}

@Composable
fun ToggleRow(
    text: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val haptics = rememberGlassHaptics()
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val press by animateFloatAsState(if (pressed) 1f else 0f, bouncy(), label = "press")
    val position by animateFloatAsState(if (checked) 1f else 0f, bouncy(), label = "position")
    val color by animateColorAsState(if (checked) Palette.Accent else Color(0x33FFFFFF), label = "track")
    val track = rememberLayerBackdrop()
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 50.dp)
            .alpha(if (enabled) 1f else 0.4f)
            .toggleable(checked, interaction, null, enabled, Role.Switch) {
                haptics.toggle(it)
                onChange(it)
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Label(text, Modifier.weight(1f).padding(end = 12.dp))
        Box(Modifier.size(64.dp, 30.dp), contentAlignment = Alignment.CenterStart) {
            Box(Modifier.fillMaxSize().layerBackdrop(track).clip(CircleShape).background(color))
            Thumb(
                track, { press },
                Modifier.graphicsLayer {
                    val x = 3.dp.toPx() + 20.dp.toPx() * position
                    translationX = if (rtl) -x else x
                },
            )
        }
    }
}

/** A labelled slider over 0..1. [trackBrush] replaces the usual fill, for picking colours. */
@Composable
fun SliderRow(
    text: String,
    value: Float,
    onChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    trackBrush: Brush? = null,
    startLabel: String? = null,
    endLabel: String? = null,
) {
    val current by rememberUpdatedState(value)
    val change by rememberUpdatedState(onChange)
    val rtl by rememberUpdatedState(LocalLayoutDirection.current == LayoutDirection.Rtl)
    val haptics = rememberGlassHaptics()
    var dragging by remember { mutableStateOf(false) }
    val press by animateFloatAsState(if (dragging) 1f else 0f, bouncy(), label = "press")
    val track = rememberLayerBackdrop()
    Row(
        modifier.fillMaxWidth().alpha(if (enabled) 1f else 0.4f),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (startLabel != null) {
            Label(startLabel, Modifier.padding(end = 12.dp), Type.Caption, Palette.SecondaryText)
        } else {
            Label(text, Modifier.weight(0.4f).padding(end = 12.dp))
        }
        BoxWithConstraints(
            Modifier
                .weight(if (startLabel != null) 1f else 0.6f)
                .height(48.dp)
                .semantics {
                    contentDescription = text
                    progressBarRangeInfo = ProgressBarRangeInfo(current.coerceIn(0f, 1f), 0f..1f)
                    if (enabled) {
                        setProgress {
                            change(it.coerceIn(0f, 1f))
                            true
                        }
                    } else {
                        disabled()
                    }
                }
                .pointerInput(enabled) {
                    if (!enabled) return@pointerInput
                    val inset = 19.dp.toPx()
                    fun set(x: Float) {
                        val f = ((x - inset) / (size.width - 2 * inset)).coerceIn(0f, 1f)
                        val next = if (rtl) 1f - f else f
                        if ((next == 0f || next == 1f) && next != current) haptics.tick()
                        change(next)
                    }
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        dragging = true
                        // Waiting for horizontal movement leaves vertical drags to a scrolling panel.
                        val drag = awaitHorizontalTouchSlopOrCancellation(down.id) { c, _ -> c.consume() }
                        if (drag != null) {
                            set(drag.position.x)
                            horizontalDrag(drag.id) {
                                it.consume()
                                set(it.position.x)
                            }
                        } else if (currentEvent.changes.none { it.isConsumed }) {
                            set(down.position.x)
                        }
                        dragging = false
                    }
                },
            contentAlignment = Alignment.CenterStart,
        ) {
            val travel = maxWidth - 38.dp
            Box(
                Modifier.fillMaxSize().layerBackdrop(track).drawBehind {
                    val h = (if (trackBrush != null) 14.dp else 6.dp).toPx()
                    val top = (size.height - h) / 2
                    val radius = CornerRadius(h / 2)
                    val x = 19.dp.toPx() + (size.width - 38.dp.toPx()) * value.coerceIn(0f, 1f)
                    if (trackBrush != null) {
                        drawRoundRect(trackBrush, Offset(0f, top), Size(size.width, h), radius)
                    } else {
                        drawRoundRect(Color(0x33FFFFFF), Offset(0f, top), Size(size.width, h), radius)
                        val start = if (rtl) size.width - x else 0f
                        drawRoundRect(Palette.Accent, Offset(start, top), Size(x, h), radius)
                    }
                },
            )
            Thumb(
                track, { press },
                Modifier.graphicsLayer {
                    val x = travel.toPx() * value.coerceIn(0f, 1f)
                    translationX = if (rtl) -x else x
                },
            )
        }
        endLabel?.let { Label(it, Modifier.padding(start = 12.dp), Type.Caption, Palette.SecondaryText) }
    }
}

@Composable
fun <T> Segments(options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit, modifier: Modifier = Modifier) {
    val haptics = rememberGlassHaptics()
    val index = options.indexOfFirst { it.first == selected }.coerceAtLeast(0)
    val position by animateFloatAsState(index.toFloat(), bouncy(), label = "segment")
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Row(
        modifier
            .fillMaxWidth()
            .clip(CircleShape)
            .background(Palette.Fill)
            .drawBehind {
                val inset = 3.dp.toPx()
                val w = size.width / options.size
                val h = size.height - 2 * inset
                val x = if (rtl) size.width - w * (position + 1) else w * position
                drawRoundRect(Color(0x52FFFFFF), Offset(x + inset, inset), Size(w - 2 * inset, h), CornerRadius(h / 2))
            }
            .selectableGroup(),
    ) {
        for ((value, label) in options) {
            Box(
                Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .selectable(value == selected, remember { MutableInteractionSource() }, null, role = Role.RadioButton) {
                        if (value != selected) haptics.tick()
                        onSelect(value)
                    }
                    .padding(horizontal = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                Label(label, type = Type.Button, maxLines = 1)
            }
        }
    }
}

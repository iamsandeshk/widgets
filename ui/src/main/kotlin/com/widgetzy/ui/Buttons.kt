package com.widgetzy.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Swells slightly under the finger, like a drop being pressed. */
@Composable
fun GlassButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    color: Color? = null,
    contentColor: Color = Palette.Text,
    enabled: Boolean = true,
) {
    val haptics = rememberGlassHaptics()
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val press by animateFloatAsState(if (pressed) 1f else 0f, bouncy(), label = "press")
    Row(
        modifier
            .alpha(if (enabled) 1f else 0.45f)
            .glass(CircleShape, color, refraction = 14.dp) {
                scaleX = 1f + 0.035f * press
                scaleY = 1f + 0.05f * press
            }
            .clickable(interaction, indication = null, enabled = enabled, role = Role.Button) {
                haptics.press()
                onClick()
            }
            .heightIn(min = 50.dp)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        icon?.let { Icon(it, null, tint = contentColor, size = 20.dp) }
        Label(text, type = Type.Button, color = contentColor, align = TextAlign.Center, maxLines = 2)
    }
}

@Composable
fun GlassIconButton(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = Palette.Text,
    size: Dp = 48.dp,
    enabled: Boolean = true,
) {
    val haptics = rememberGlassHaptics()
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val press by animateFloatAsState(if (pressed) 1f else 0f, bouncy(), label = "press")
    Box(
        modifier
            .alpha(if (enabled) 1f else 0.45f)
            .glass(CircleShape, refraction = 12.dp) {
                scaleX = 1f + 0.14f * press
                scaleY = 1f + 0.14f * press
            }
            .clickable(interaction, indication = null, enabled = enabled, role = Role.Button) {
                haptics.press()
                onClick()
            }
            .size(size),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, description, tint = tint)
    }
}

/** A small choice in a row of choices. */
@Composable
fun GlassChip(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val haptics = rememberGlassHaptics()
    Box(
        modifier
            .heightIn(min = 48.dp)
            .selectable(selected, remember { MutableInteractionSource() }, null, role = Role.Tab) {
                if (!selected) haptics.tick()
                onClick()
            },
        contentAlignment = Alignment.Center,
    ) {
        Label(
            text,
            Modifier
                .clip(CircleShape)
                .background(if (selected) Color(0xF2FFFFFF) else Palette.Fill)
                .padding(horizontal = 14.dp, vertical = 8.dp),
            type = Type.Caption,
            color = if (selected) Color(0xFF101218) else Palette.Text,
            maxLines = 1,
        )
    }
}

/** Presses anything: scales it down a touch while held. */
@Composable
fun Modifier.pressable(role: Role = Role.Button, onClick: () -> Unit): Modifier {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.96f else 1f, bouncy(), label = "press")
    return this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clickable(interaction, indication = null, role = role, onClick = onClick)
}

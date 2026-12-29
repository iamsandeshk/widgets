package com.widgetzy.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.dismiss
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

internal fun Modifier.describedAs(text: String) = semantics { contentDescription = text }

@Composable
private fun Scrim(visible: Boolean, onDismiss: () -> Unit) {
    AnimatedVisibility(visible, enter = fadeIn(), exit = fadeOut()) {
        Box(
            Modifier.fillMaxSize().background(Color(0x73000000)).clearAndSetSemantics { }
                .pointerInput(Unit) { detectTapGestures { onDismiss() } },
        )
    }
}

/** Slides up from the bottom; drag it down, tap outside or go back to close. */
@Composable
fun BoxScope.GlassSheet(
    visible: Boolean,
    title: String,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val close by rememberUpdatedState(onDismiss)
    BackHandler(visible, onDismiss)
    Scrim(visible) { close() }
    AnimatedVisibility(
        visible,
        Modifier.align(Alignment.BottomCenter),
        enter = slideInVertically(bouncy()) { it },
        exit = slideOutVertically(snappy()) { it },
    ) {
        val scope = rememberCoroutineScope()
        val pulled = remember { Animatable(0f) }
        Column(
            Modifier
                .offset { IntOffset(0, pulled.value.coerceAtLeast(0f).roundToInt()) }
                .navigationBarsPadding()
                .padding(8.dp)
                .widthIn(max = 560.dp)
                .fillMaxWidth()
                .glass(RoundedCornerShape(38.dp), refraction = 26.dp)
                .semantics {
                    paneTitle = title
                    dismiss {
                        close()
                        true
                    }
                }
                .pointerInput(Unit) {
                    detectVerticalDragGestures(
                        onDragEnd = {
                            if (pulled.value > size.height * 0.28f) close()
                            else scope.launch { pulled.animateTo(0f, bouncy()) }
                        },
                        onDragCancel = { scope.launch { pulled.animateTo(0f, bouncy()) } },
                    ) { change, amount ->
                        change.consume()
                        scope.launch { pulled.snapTo((pulled.value + amount).coerceAtLeast(0f)) }
                    }
                }
                .padding(horizontal = 22.dp)
                .padding(top = 10.dp, bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                Modifier.align(Alignment.CenterHorizontally).size(38.dp, 5.dp).background(Color(0x59FFFFFF), CircleShape),
            )
            Label(title, type = Type.Heading)
            OnGlass { Column(verticalArrangement = Arrangement.spacedBy(12.dp), content = content) }
        }
    }
}

@Composable
fun BoxScope.GlassDialog(
    visible: Boolean,
    title: String,
    message: String,
    confirm: String,
    dismiss: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    destructive: Boolean = false,
    content: @Composable ColumnScope.() -> Unit = {},
) {
    BackHandler(visible, onDismiss)
    Scrim(visible, onDismiss)
    AnimatedVisibility(
        visible,
        Modifier.align(Alignment.Center),
        enter = fadeIn() + scaleIn(bouncy(), initialScale = 0.86f),
        exit = fadeOut() + scaleOut(targetScale = 0.94f),
    ) {
        Column(
            Modifier
                .padding(36.dp)
                .widthIn(max = 340.dp)
                .glass(RoundedCornerShape(34.dp), refraction = 24.dp)
                .semantics { paneTitle = title }
                .pointerInput(Unit) { detectTapGestures { } }
                .padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Label(title, type = Type.Heading)
            Label(message, color = Palette.SecondaryText)
            content()
            OnGlass {
                Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    GlassButton(dismiss, onDismiss, Modifier.weight(1f))
                    GlassButton(
                        confirm, onConfirm, Modifier.weight(1f),
                        color = if (destructive) Color(0xFFD9372C) else Palette.Accent,
                    )
                }
            }
        }
    }
}

/** A short message that floats over the screen. */
@Composable
fun GlassToast(text: String?, modifier: Modifier = Modifier) {
    AnimatedVisibility(
        text != null,
        modifier,
        enter = fadeIn() + slideInVertically(bouncy()) { -it },
        exit = fadeOut(),
    ) {
        // Keeps the words on screen while the toast fades away.
        val shown = remember { text.orEmpty() }
        Label(
            text ?: shown,
            Modifier
                .glass(RoundedCornerShape(24.dp), refraction = 12.dp)
                .semantics { liveRegion = LiveRegionMode.Polite }
                .padding(horizontal = 18.dp, vertical = 13.dp),
            type = Type.Button,
            align = TextAlign.Center,
        )
    }
}

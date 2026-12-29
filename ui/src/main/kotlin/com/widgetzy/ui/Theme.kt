package com.widgetzy.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

object Palette {
    val Background = Color(0xFF07080B)
    val Card = Color(0xFF16181F)
    val Fill = Color(0x24FFFFFF)
    val Text = Color(0xFFF7F7FA)
    val SecondaryText = Color(0xB3EBEBF5)
    val Separator = Color(0x1FFFFFFF)
    val Accent = Color(0xFF2E6FF2)
    val Pro = Color(0xFFFFC857)
    val Danger = Color(0xFFFF6B60)
    val Mask = Color(0xFFFF2D6F)
}

enum class Type(val size: Float, val weight: Int, val line: Float, val tracking: Float) {
    Large(34f, 700, 41f, -0.02f),
    Title(24f, 700, 30f, -0.015f),
    Heading(20f, 600, 25f, -0.012f),
    Body(16f, 450, 22f, -0.005f),
    Button(16f, 600, 21f, -0.005f),
    Caption(13f, 500, 18f, 0f),
    Tab(11f, 600, 13f, 0f),
}

@OptIn(ExperimentalTextApi::class)
@Composable
fun interFamily(): FontFamily {
    val assets = LocalContext.current.assets
    return remember(assets) {
        FontFamily(
            listOf(450, 500, 600, 700).map {
                Font(
                    "fonts/Inter.ttf",
                    assets,
                    FontWeight(it),
                    variationSettings = FontVariation.Settings(FontVariation.weight(it)),
                )
            },
        )
    }
}

@Composable
fun textStyle(type: Type, color: Color = Palette.Text, align: TextAlign = TextAlign.Start) = TextStyle(
    color = color,
    fontSize = type.size.sp,
    lineHeight = type.line.sp,
    letterSpacing = type.tracking.em,
    fontWeight = FontWeight(type.weight),
    fontFamily = interFamily(),
    textAlign = align,
)

@Composable
fun Label(
    text: String,
    modifier: Modifier = Modifier,
    type: Type = Type.Body,
    color: Color = Palette.Text,
    align: TextAlign = TextAlign.Start,
    maxLines: Int = Int.MAX_VALUE,
) {
    BasicText(text, modifier, textStyle(type, color, align), overflow = TextOverflow.Ellipsis, maxLines = maxLines)
}

/** [description] is null when nearby text already says what the icon means. */
@Composable
fun Icon(
    icon: ImageVector,
    description: String?,
    modifier: Modifier = Modifier,
    tint: Color = Palette.Text,
    size: Dp = 22.dp,
) {
    Image(rememberVectorPainter(icon), description, modifier.size(size), colorFilter = ColorFilter.tint(tint))
}

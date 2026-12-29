package com.widgetzy.widgets

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.widgetzy.ui.Icon
import com.widgetzy.ui.Label
import com.widgetzy.ui.Palette
import com.widgetzy.ui.Type
import com.widgetzy.ui.textStyle

@Composable
fun ScreenTitle(text: String, modifier: Modifier = Modifier, subtitle: String? = null) {
    Column(modifier.padding(bottom = 6.dp)) {
        Label(text, Modifier.semantics { heading() }, Type.Large)
        subtitle?.let { Label(it, Modifier.padding(top = 2.dp), color = Palette.SecondaryText) }
    }
}

@Composable
fun Card(title: String? = null, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(Palette.Card).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        title?.let { Label(it, Modifier.semantics { heading() }, Type.Heading) }
        content()
    }
}

@Composable
fun Notice(icon: ImageVector, title: String, message: String, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 72.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(icon, null, Modifier.padding(bottom = 6.dp), tint = Palette.SecondaryText, size = 40.dp)
        Label(title, type = Type.Heading, align = TextAlign.Center)
        Label(message, color = Palette.SecondaryText, align = TextAlign.Center)
    }
}

@Composable
fun Input(
    value: String,
    onChange: (String) -> Unit,
    hint: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    lines: Int = 1,
    action: ImeAction = ImeAction.Done,
    number: Boolean = false,
    onAction: (() -> Unit)? = null,
) {
    BasicTextField(
        value,
        onChange,
        modifier.fillMaxWidth().semantics { contentDescription = hint },
        textStyle = textStyle(Type.Body),
        singleLine = lines == 1,
        maxLines = lines,
        cursorBrush = SolidColor(Palette.Accent),
        keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences, keyboardType = if (number) KeyboardType.Number else KeyboardType.Text, imeAction = action),
        keyboardActions = if (onAction == null) KeyboardActions.Default else KeyboardActions(onAny = { onAction() }),
        decorationBox = { field ->
            Row(
                Modifier.heightIn(min = 50.dp).clip(RoundedCornerShape(18.dp)).background(Palette.Fill).padding(horizontal = 16.dp, vertical = 13.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                icon?.let { Icon(it, null, tint = Palette.SecondaryText, size = 20.dp) }
                Box(Modifier.weight(1f)) {
                    if (value.isEmpty()) Label(hint, color = Palette.SecondaryText, maxLines = 1)
                    field()
                }
            }
        },
    )
}

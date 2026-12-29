package com.widgetzy.widgets.gallery

import android.os.Build
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.widgetzy.catalog.Catalog
import com.widgetzy.catalog.WidgetConfig
import com.widgetzy.catalog.WidgetDef
import com.widgetzy.catalog.WidgetSize
import com.widgetzy.data.AppState
import com.widgetzy.ui.GlassChip
import com.widgetzy.ui.GlassIconButton
import com.widgetzy.ui.Label
import com.widgetzy.ui.Lucide
import com.widgetzy.ui.Palette
import com.widgetzy.ui.Type
import com.widgetzy.ui.pressable
import com.widgetzy.widgets.Input
import com.widgetzy.widgets.Notice
import com.widgetzy.widgets.ScreenTitle

/** Search, filters and live previews. [fixedSize] limits it to what fits a widget already placed. */
@Composable
fun WidgetGallery(
    catalog: Catalog,
    app: AppState,
    title: String,
    onOpen: (WidgetDef) -> Unit,
    onFavourite: ((WidgetDef) -> Unit)?,
    modifier: Modifier = Modifier,
    fixedSize: WidgetSize? = null,
    onlyFavourites: Boolean = false,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf<String?>(null) }
    var size by rememberSaveable { mutableStateOf(fixedSize) }
    val available = remember(catalog, onlyFavourites, app.favourites, fixedSize) {
        catalog.widgets.filter {
            it.minSdk <= Build.VERSION.SDK_INT && (!onlyFavourites || it.id in app.favourites) && (fixedSize == null || it.size == fixedSize)
        }
    }
    val shown = remember(available, query, category, size) {
        val matches = catalog.search(query, category, size).toSet()
        // Sorted by size within a category, so that small widgets sit in pairs.
        val categories = available.map { it.category }.distinct()
        available.filter { it in matches }.sortedWith(compareBy({ categories.indexOf(it.category) }, { it.size }))
    }
    LazyVerticalGrid(
        GridCells.Fixed(2),
        modifier.fillMaxSize().statusBarsPadding().imePadding(),
        contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, 130.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                ScreenTitle(title, subtitle = if (available.isEmpty()) null else if (shown.size == 1) "1 widget" else "${shown.size} widgets")
                if (available.isNotEmpty()) {
                    Input(query, { query = it }, "Search widgets", icon = Lucide.Search)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GlassChip("All", category == null, { category = null })
                        available.map { it.category }.distinct().forEach { name -> GlassChip(name, category == name, { category = if (category == name) null else name }) }
                    }
                    if (fixedSize == null) {
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            WidgetSize.entries.forEach { option -> GlassChip(option.label, size == option, { size = if (size == option) null else option }) }
                        }
                    }
                }
            }
        }
        if (shown.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                if (available.isEmpty()) {
                    Notice(Lucide.Heart, "No favourites yet", "Tap the heart on a widget to keep it here.")
                } else {
                    Notice(Lucide.Search, "Nothing matches", "Try another word or clear a filter.")
                }
            }
        }
        items(shown, key = { it.id }, span = { GridItemSpan(if (it.size == WidgetSize.SMALL) 1 else maxLineSpan) }) { def ->
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                WidgetPreview(
                    def, WidgetConfig(def.id),
                    Modifier.pressable { onOpen(def) }.semantics { contentDescription = "${def.name}, ${def.size.label}. ${def.about}" },
                    app.fahrenheit,
                )
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f).padding(start = 6.dp)) {
                        Label(def.name, type = Type.Button, maxLines = 1)
                        Label("${def.category}, ${def.size.label}", type = Type.Caption, color = Palette.SecondaryText, maxLines = 1)
                    }
                    if (onFavourite != null) {
                        val saved = def.id in app.favourites
                        GlassIconButton(
                            Lucide.Heart, if (saved) "Remove ${def.name} from favourites" else "Add ${def.name} to favourites",
                            { onFavourite(def) }, tint = if (saved) Palette.Mask else Palette.SecondaryText,
                        )
                    }
                }
            }
        }
    }
}

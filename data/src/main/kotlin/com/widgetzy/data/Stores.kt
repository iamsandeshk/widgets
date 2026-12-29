package com.widgetzy.data

import android.content.Context
import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.Serializer
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.dataStoreFile
import com.widgetzy.catalog.Place
import com.widgetzy.catalog.WidgetConfig
import java.io.InputStream
import java.io.OutputStream
import kotlinx.coroutines.flow.first
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/** A widget the user chose in the app, waiting for the launcher to say which id it got. */
@Serializable
data class PendingPin(val config: WidgetConfig, val at: Long)

@Serializable
data class AppState(
    val widgets: Map<Int, WidgetConfig> = emptyMap(),
    val favourites: Set<String> = emptySet(),
    val place: Place? = null,
    val fahrenheit: Boolean = false,
    val pending: PendingPin? = null,
)

@Serializable
data class BatterySample(val time: Long, val percent: Int, val charging: Boolean)

@Serializable
data class CacheState(val weather: Map<String, Forecast> = emptyMap(), val battery: List<BatterySample> = emptyList())

private val json = Json {
    ignoreUnknownKeys = true
    allowStructuredMapKeys = true
}

private class JsonSerializer<T>(private val serializer: KSerializer<T>, override val defaultValue: T) : Serializer<T> {
    override suspend fun readFrom(input: InputStream): T = try {
        json.decodeFromString(serializer, input.readBytes().decodeToString())
    } catch (e: SerializationException) {
        throw CorruptionException("Unreadable store", e)
    }

    override suspend fun writeTo(t: T, output: OutputStream) = output.write(json.encodeToString(serializer, t).encodeToByteArray())
}

class Stores(context: Context) {
    private val app = context.applicationContext

    private fun <T> store(name: String, serializer: KSerializer<T>, default: T): DataStore<T> = DataStoreFactory.create(
        JsonSerializer(serializer, default),
        ReplaceFileCorruptionHandler { default },
    ) { app.dataStoreFile(name) }

    /** What the user made. */
    val state = store("state.json", AppState.serializer(), AppState())

    /** What can be fetched or measured again. */
    val cache = store("cache.json", CacheState.serializer(), CacheState())

    suspend fun widget(id: Int): WidgetConfig? = state.data.first().widgets[id]

    suspend fun setWidget(id: Int, config: WidgetConfig) {
        state.updateData { it.copy(widgets = it.widgets + (id to config)) }
    }

    /** Changes one widget and returns its new settings, or null if it isn't set up. */
    suspend fun updateWidget(id: Int, change: (WidgetConfig) -> WidgetConfig): WidgetConfig? = state.updateData { state ->
        val config = state.widgets[id] ?: return@updateData state
        state.copy(widgets = state.widgets + (id to change(config)))
    }.widgets[id]

    suspend fun removeWidgets(ids: Set<Int>) {
        state.updateData { it.copy(widgets = it.widgets - ids) }
    }
}

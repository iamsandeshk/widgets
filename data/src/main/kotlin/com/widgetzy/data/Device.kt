package com.widgetzy.data

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.TrafficStats
import android.os.Build
import android.os.PowerManager
import android.os.SystemClock

/** Whether the flashlight is on. Kept in memory, because the light goes out with the process too. */
object Torch {
    @Volatile var on = false
}

enum class Link(val label: String, val icon: String) {
    WIFI("Wi-Fi", "wifi"), MOBILE("Mobile data", "signal"), CABLE("Cable", "globe"), OTHER("Connected", "globe"), NONE("Offline", "wifi-off")
}

data class Device(
    val maker: String,
    val model: String,
    val android: String,
    val patch: String,
    /** Milliseconds since the phone last started. */
    val uptime: Long,
    val link: Link,
    val vpn: Boolean,
    val metered: Boolean,
    /** Android's estimate for the current connection, in megabits a second. */
    val down: Int?,
    val up: Int?,
    /** Bytes since the phone last started. */
    val mobileData: Long,
    val allData: Long,
    val saver: Boolean,
)

data class Sound(val streams: Map<String, Volume>, val ringing: Boolean, val vibrating: Boolean)

class DeviceSource(private val context: Context) {
    @SuppressLint("MissingPermission") // ACCESS_NETWORK_STATE is in the engine's manifest.
    fun read(): Device {
        val connections = context.getSystemService(ConnectivityManager::class.java)
        val network = connections.getNetworkCapabilities(connections.activeNetwork)
        fun has(transport: Int) = network?.hasTransport(transport) == true
        fun count(bytes: Long) = if (bytes == TrafficStats.UNSUPPORTED.toLong()) 0 else bytes
        val brand = Build.MANUFACTURER.replaceFirstChar { it.titlecase() }
        return Device(
            maker = brand,
            model = Build.MODEL.removePrefix(brand).removePrefix(Build.MANUFACTURER).trim().ifEmpty { Build.MODEL },
            android = Build.VERSION.RELEASE,
            patch = Build.VERSION.SECURITY_PATCH.orEmpty(),
            uptime = SystemClock.elapsedRealtime(),
            link = when {
                network == null -> Link.NONE
                has(NetworkCapabilities.TRANSPORT_WIFI) -> Link.WIFI
                has(NetworkCapabilities.TRANSPORT_CELLULAR) -> Link.MOBILE
                has(NetworkCapabilities.TRANSPORT_ETHERNET) -> Link.CABLE
                else -> Link.OTHER
            },
            vpn = has(NetworkCapabilities.TRANSPORT_VPN),
            metered = network != null && !network.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED),
            down = network?.linkDownstreamBandwidthKbps?.takeIf { it > 0 }?.let { (it + 500) / 1000 },
            up = network?.linkUpstreamBandwidthKbps?.takeIf { it > 0 }?.let { (it + 500) / 1000 },
            mobileData = count(TrafficStats.getMobileRxBytes()) + count(TrafficStats.getMobileTxBytes()),
            allData = count(TrafficStats.getTotalRxBytes()) + count(TrafficStats.getTotalTxBytes()),
            saver = context.getSystemService(PowerManager::class.java).isPowerSaveMode,
        )
    }

    fun sound(): Sound {
        val audio = context.getSystemService(AudioManager::class.java)
        return Sound(
            STREAMS.mapValues { (_, stream) -> Volume(audio.getStreamVolume(stream), audio.getStreamMaxVolume(stream)) },
            audio.ringerMode == AudioManager.RINGER_MODE_NORMAL, audio.ringerMode == AudioManager.RINGER_MODE_VIBRATE,
        )
    }

    companion object {
        val STREAMS = linkedMapOf(
            "media" to AudioManager.STREAM_MUSIC, "ring" to AudioManager.STREAM_RING, "alarm" to AudioManager.STREAM_ALARM, "call" to AudioManager.STREAM_VOICE_CALL,
        )
    }
}

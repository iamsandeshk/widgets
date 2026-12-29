package com.widgetzy.engine

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.hardware.camera2.CameraAccessException
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.widget.Toast
import com.widgetzy.catalog.Source
import com.widgetzy.data.Torch
import kotlinx.coroutines.launch

/**
 * Keeps the flashlight on. Android turns the light off when the app behind it stops, so this short
 * service holds on for three minutes, the longest Android allows, and then switches it off.
 */
class TorchService : Service() {
    private val cameras by lazy { getSystemService(CameraManager::class.java) }
    private val timer = Handler(Looper.getMainLooper())
    private var camera: String? = null

    /** Follows the light itself, since quick settings can switch it too. */
    private val watcher = object : CameraManager.TorchCallback() {
        override fun onTorchModeChanged(id: String, enabled: Boolean) {
            if (id == camera && !enabled && Torch.on) stopSelf()
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(1, notification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_SHORT_SERVICE)
        } else {
            startForeground(1, notification())
        }
        try {
            val id = flash(cameras)
            if (id == null) {
                Toast.makeText(this, "This phone has no flashlight", Toast.LENGTH_SHORT).show()
                stopSelf()
                return START_NOT_STICKY
            }
            cameras.setTorchMode(id, true)
            camera = id
            show(true)
            // Registered late, so its first report can't be the state from before.
            timer.postDelayed({ cameras.registerTorchCallback(watcher, timer) }, 500)
            timer.postDelayed(::stopSelf, LIMIT)
        } catch (_: CameraAccessException) {
            Toast.makeText(this, "The camera is in use", Toast.LENGTH_SHORT).show()
            stopSelf()
        }
        return START_NOT_STICKY
    }

    override fun onTimeout(startId: Int) = stopSelf()

    override fun onDestroy() {
        timer.removeCallbacksAndMessages(null)
        cameras.unregisterTorchCallback(watcher)
        try {
            camera?.let { cameras.setTorchMode(it, false) }
        } catch (_: CameraAccessException) {
            // The camera app has taken over and has already switched it off.
        }
        show(false)
        super.onDestroy()
    }

    private fun show(on: Boolean) {
        Torch.on = on
        val engine = Engine.of(this)
        engine.scope.launch { engine.updater.updateAll(setOf(Source.DEVICE)) }
    }

    private fun notification(): Notification {
        getSystemService(NotificationManager::class.java)
            .createNotificationChannel(NotificationChannel(CHANNEL, getString(R.string.torch), NotificationManager.IMPORTANCE_LOW))
        val off = PendingIntent.getActivity(
            this, 0, Intent(this, LaunchActivity::class.java).putExtra(WidgetUpdater.EXTRA_KIND, "TORCH").putExtra(WidgetUpdater.EXTRA_ARG, "off"),
            PendingIntent.FLAG_IMMUTABLE,
        )
        return Notification.Builder(this, CHANNEL).setSmallIcon(R.drawable.ic_torch).setContentTitle(getString(R.string.torch_on))
            .setContentText(getString(R.string.torch_off)).setContentIntent(off).build()
    }

    companion object {
        private const val CHANNEL = "torch"
        private const val LIMIT = 170_000L

        private fun flash(cameras: CameraManager) = cameras.cameraIdList.firstOrNull {
            val about = cameras.getCameraCharacteristics(it)
            about.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true && about.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK
        }

        /** Call from an activity: Android lets those start a service at any time. */
        fun toggle(context: Context, on: Boolean) {
            val service = Intent(context, TorchService::class.java)
            if (on) context.startForegroundService(service) else context.stopService(service)
        }
    }
}

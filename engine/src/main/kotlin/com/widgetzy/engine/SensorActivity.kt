package com.widgetzy.engine

import android.app.Activity
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Bundle
import android.widget.Toast
import com.widgetzy.catalog.Reading
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Takes one reading and closes. Android gives sensor data only to an app on screen, so this
 * see-through screen is on for about a second.
 */
class SensorActivity : Activity(), SensorEventListener {
    private val manager by lazy { getSystemService(SensorManager::class.java) }
    private val scope = CoroutineScope(Dispatchers.Main)
    private var east = 0.0
    private var north = 0.0
    private val up = FloatArray(3)
    private var tilts = 0

    /** The latest value of the sensors that give one number. */
    private val single = HashMap<Int, Float>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val id = intent.getIntExtra(WidgetUpdater.EXTRA_ID, 0)
        scope.launch {
            val direction = manager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR) ?: manager.getDefaultSensor(Sensor.TYPE_GEOMAGNETIC_ROTATION_VECTOR)
            val gravity = manager.getDefaultSensor(Sensor.TYPE_GRAVITY) ?: manager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
            val light = manager.getDefaultSensor(Sensor.TYPE_LIGHT)
            val air = manager.getDefaultSensor(Sensor.TYPE_PRESSURE)
            val magnet = manager.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)
            listOfNotNull(direction, gravity, light, air, magnet).forEach { manager.registerListener(this@SensorActivity, it, SensorManager.SENSOR_DELAY_GAME) }
            // The first values are often left over from the last use, so they only settle the sensors.
            delay(350)
            east = 0.0
            north = 0.0
            up.fill(0f)
            tilts = 0
            delay(600)
            manager.unregisterListener(this@SensorActivity)
            save(id)
            finish()
        }
    }

    private suspend fun save(id: Int) {
        val heading = if (east == 0.0 && north == 0.0) null else ((Math.toDegrees(atan2(east, north)) + 360) % 360).toFloat()
        val reading = Reading(
            time = System.currentTimeMillis(),
            heading = heading,
            pitch = if (tilts > 0) degrees(up[1], hypot(up[0], up[2])) else null,
            roll = if (tilts > 0) degrees(up[0], hypot(up[1], up[2])) else null,
            light = single[Sensor.TYPE_LIGHT],
            pressure = single[Sensor.TYPE_PRESSURE],
            magnet = single[Sensor.TYPE_MAGNETIC_FIELD],
        )
        val engine = Engine.of(this)
        val config = engine.stores.updateWidget(id) { it.copy(reading = reading) }
        val missing = when (config?.widget) {
            "compass", "compass-strip" -> heading == null
            "light-meter" -> reading.light == null
            "barometer" -> reading.pressure == null
            "magnet" -> reading.magnet == null
            else -> tilts == 0
        }
        if (missing) Toast.makeText(this, "This phone doesn't have that sensor", Toast.LENGTH_SHORT).show()
        engine.updater.update(id)
    }

    private fun degrees(side: Float, rest: Float) = Math.toDegrees(atan2(side, rest).toDouble()).toFloat()

    override fun onSensorChanged(event: SensorEvent) {
        if (event.sensor.type == Sensor.TYPE_GRAVITY || event.sensor.type == Sensor.TYPE_ACCELEROMETER) {
            for (i in 0..2) up[i] += event.values[i]
            tilts++
        } else if (event.sensor.type == Sensor.TYPE_LIGHT || event.sensor.type == Sensor.TYPE_PRESSURE) {
            single[event.sensor.type] = event.values[0]
        } else if (event.sensor.type == Sensor.TYPE_MAGNETIC_FIELD) {
            single[event.sensor.type] = hypot(hypot(event.values[0], event.values[1]), event.values[2])
        } else {
            val matrix = FloatArray(9)
            SensorManager.getRotationMatrixFromVector(matrix, event.values)
            val azimuth = SensorManager.getOrientation(matrix, FloatArray(3))[0].toDouble()
            // Averaged as directions, since 359 and 1 are neighbours.
            east += sin(azimuth)
            north += cos(azimuth)
        }
    }

    override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) = Unit

    override fun onDestroy() {
        manager.unregisterListener(this)
        scope.cancel()
        super.onDestroy()
    }
}

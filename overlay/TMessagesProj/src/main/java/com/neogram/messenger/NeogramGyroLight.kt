package com.neogram.messenger

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlin.math.sqrt

/**
 * Low-power tilt-reactive specular light tracker for OnePlus 12 Liquid Glass.
 * Smoothly shifts Fresnel rim highlights as the user tilts their phone.
 */
object NeogramGyroLight : SensorEventListener {
    @Volatile
    @JvmField
    var lightX: Float = -0.58f

    @Volatile
    @JvmField
    var lightY: Float = -0.81f

    private var sensorManager: SensorManager? = null
    private var registered = false

    @JvmStatic
    fun start(context: Context?) {
        if (context == null || !NeogramConfig.glassGyroLight) {
            stop()
            return
        }
        if (registered) return
        try {
            val sm = context.applicationContext.getSystemService(Context.SENSOR_SERVICE) as? SensorManager ?: return
            val sensor = sm.getDefaultSensor(Sensor.TYPE_GRAVITY)
                ?: sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
                ?: return
            sensorManager = sm
            registered = sm.registerListener(this, sensor, SensorManager.SENSOR_DELAY_UI)
        } catch (_: Throwable) {
            registered = false
        }
    }

    @JvmStatic
    fun stop() {
        if (!registered) return
        try {
            sensorManager?.unregisterListener(this)
        } catch (_: Throwable) {
        }
        registered = false
    }

    override fun onSensorChanged(event: SensorEvent) {
        if (!NeogramConfig.glassGyroLight || event.values.size < 2) return
        val gx = event.values[0]
        val gy = event.values[1]
        val tx = (-0.52f - gx * 0.085f).coerceIn(-1.0f, 1.0f)
        val ty = (-0.78f + (gy - 5.0f) * 0.065f).coerceIn(-1.0f, 1.0f)
        val len = sqrt(tx * tx + ty * ty).coerceAtLeast(0.001f)
        val nx = tx / len
        val ny = ty / len
        // Deadband + ultra-smooth low-pass filter so micro hand tremor never flickers rim highlights
        val dx = nx - lightX
        val dy = ny - lightY
        if (dx * dx + dy * dy < 0.0004f) return
        lightX += dx * 0.07f
        lightY += dy * 0.07f
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}

package com.example.wellbeing

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

/**
 * Battery-friendly one-shot wrapper around Android's hardware TYPE_STEP_COUNTER.
 * Immediately unregisters the listener after receiving one reading (no polling or continuous drain).
 */
object MovementSensorCollector {

    private const val READ_TIMEOUT_MS = 2500L

    fun hasStepCounterSensor(context: Context): Boolean {
        return try {
            val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager ?: return false
            sm.getDefaultSensor(Sensor.TYPE_STEP_COUNTER) != null
        } catch (_: Exception) {
            false
        }
    }

    fun hasActivityRecognitionPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACTIVITY_RECOGNITION
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun openAppDetailsSettings(context: Context) {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.parse("package:${context.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    /**
     * Reads the current cumulative hardware step count since boot once and unregisters immediately.
     * Returns null when the sensor is unavailable, permission is denied, or timeout expires.
     */
    suspend fun readCurrentStepCounter(context: Context): Long? {
        if (!hasStepCounterSensor(context) || !hasActivityRecognitionPermission(context)) {
            return null
        }
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager ?: return null
        val sensor = sm.getDefaultSensor(Sensor.TYPE_STEP_COUNTER) ?: return null

        return withTimeoutOrNull(READ_TIMEOUT_MS) {
            suspendCancellableCoroutine { cont ->
                var delivered = false
                val listener = object : SensorEventListener {
                    override fun onSensorChanged(event: SensorEvent?) {
                        if (delivered) return
                        val raw = event?.values?.firstOrNull() ?: return
                        delivered = true
                        runCatching { sm.unregisterListener(this) }
                        if (cont.isActive) {
                            cont.resume(raw.toLong().coerceAtLeast(0L))
                        }
                    }

                    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
                }

                val registered = try {
                    sm.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_NORMAL)
                } catch (_: Exception) {
                    false
                }

                if (!registered) {
                    if (cont.isActive) cont.resume(null)
                    return@suspendCancellableCoroutine
                }

                cont.invokeOnCancellation {
                    runCatching { sm.unregisterListener(listener) }
                }
            }
        }
    }
}

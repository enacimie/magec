package com.magec.runtime.plugins.sensors

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.roundToInt

/**
 * Sensor hub with observable state: accelerometer, gyroscope, magnetic field
 * magnetic field, light and pedometer (when available on the device).
 *
 * Smoothing (moving average) is applied to the 3-axis signals so the UI
 * not to vibrate; the pedometer requires the ACTIVITY_RECOGNITION permission on API 29+.
 */
class SensorHub(context: Context, private val config: SensorConfig) {

    private val appContext = context.applicationContext
    private val manager: SensorManager? =
        appContext.getSystemService(Context.SENSOR_SERVICE) as? SensorManager

    private val _snapshot = MutableStateFlow(SensorSnapshot())
    val snapshot: StateFlow<SensorSnapshot> = _snapshot.asStateFlow()

    private val _running = MutableStateFlow(false)
    val running: StateFlow<Boolean> = _running.asStateFlow()

    /** Shake gestures (debounced in [ShakeDetector]; drops when nobody listens). */
    private val _shake = MutableSharedFlow<Map<String, Any?>>(extraBufferCapacity = 16)
    val shake: SharedFlow<Map<String, Any?>> = _shake

    private val accelFilter = MotionFilter(config.smoothingWindow)
    private val gyroFilter = MotionFilter(config.smoothingWindow)
    private val magFilter = MotionFilter(config.smoothingWindow)
    private val shakeDetector = ShakeDetector(config.shakeThreshold, config.shakeDebounceMs)

    /** Latest raw samples, for orientation computation. */
    private var lastAccel: FloatArray? = null
    private var lastMag: FloatArray? = null

    private val listener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) {
            when (event.sensor.type) {
                Sensor.TYPE_ACCELEROMETER -> {
                    lastAccel = event.values.copyOf()
                    val raw = event.values.toList()
                    // Shake runs on RAW samples (smoothing would dull the gesture).
                    if (raw.size >= 3) {
                        shakeDetector.sample(raw[0], raw[1], raw[2], System.currentTimeMillis())?.let { strength ->
                            _shake.tryEmit(mapOf("strength" to strength))
                        }
                    }
                    val smoothed = accelFilter.smooth(raw)
                    _snapshot.value = _snapshot.value.copy(
                        accelerometer = smoothed,
                        orientation = orientationOf(),
                    )
                }
                Sensor.TYPE_GYROSCOPE -> {
                    _snapshot.value = _snapshot.value.copy(gyroscope = gyroFilter.smooth(event.values.toList()))
                }
                Sensor.TYPE_MAGNETIC_FIELD -> {
                    lastMag = event.values.copyOf()
                    val smoothed = magFilter.smooth(event.values.toList())
                    _snapshot.value = _snapshot.value.copy(
                        magneticField = smoothed,
                        orientation = orientationOf(),
                    )
                }
                Sensor.TYPE_LIGHT -> {
                    _snapshot.value = _snapshot.value.copy(light = event.values.firstOrNull())
                }
                Sensor.TYPE_PROXIMITY -> {
                    _snapshot.value = _snapshot.value.copy(proximity = event.values.firstOrNull())
                }
                Sensor.TYPE_PRESSURE -> {
                    _snapshot.value = _snapshot.value.copy(pressure = event.values.firstOrNull())
                }
                Sensor.TYPE_RELATIVE_HUMIDITY -> {
                    _snapshot.value = _snapshot.value.copy(humidity = event.values.firstOrNull())
                }
                Sensor.TYPE_AMBIENT_TEMPERATURE -> {
                    _snapshot.value = _snapshot.value.copy(temperature = event.values.firstOrNull())
                }
                Sensor.TYPE_STEP_COUNTER -> {
                    _snapshot.value = _snapshot.value.copy(steps = event.values.firstOrNull()?.roundToInt())
                }
            }
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
    }

    val hasStepSensor: Boolean get() = manager?.getDefaultSensor(Sensor.TYPE_STEP_COUNTER) != null

    /** API 29+ requires a runtime permission for the pedometer. */
    val stepsPermissionNeeded: Boolean
        get() {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false
            if (!hasStepSensor) return false
            return ContextCompat.checkSelfPermission(appContext, Manifest.permission.ACTIVITY_RECOGNITION) !=
                PackageManager.PERMISSION_GRANTED
        }

    val stepsPermissionGranted: Boolean
        get() = Build.VERSION.SDK_INT < Build.VERSION_CODES.Q ||
            ContextCompat.checkSelfPermission(appContext, Manifest.permission.ACTIVITY_RECOGNITION) ==
            PackageManager.PERMISSION_GRANTED

    /**
     * Registra los listeners de los sensores disponibles.
     * Devuelve avisos legibles de los sensores no disponibles. `_running`
     * stays `true` only if at least one sensor really registered: without
     * SensorManager or with no sensor at all, the screen is stopped (no
     * "running:true" falso).
     */
    fun start(): List<String> {
        val sm = manager ?: run {
            _running.value = false
            return listOf("Este dispositivo no expone SensorManager")
        }
        val warnings = mutableListOf<String>()
        var registered = 0

        fun register(type: Int, name: String) {
            val sensor = sm.getDefaultSensor(type)
            if (sensor == null) {
                warnings.add("Sensor no disponible: $name")
            } else {
                sm.registerListener(listener, sensor, config.delayMicros)
                registered++
            }
        }

        register(Sensor.TYPE_ACCELEROMETER, "acelerómetro")
        register(Sensor.TYPE_GYROSCOPE, "giroscopio")
        register(Sensor.TYPE_MAGNETIC_FIELD, "campo magnético")
        register(Sensor.TYPE_LIGHT, "luz")
        register(Sensor.TYPE_PROXIMITY, "proximidad")
        register(Sensor.TYPE_PRESSURE, "presión")
        register(Sensor.TYPE_RELATIVE_HUMIDITY, "humedad")
        register(Sensor.TYPE_AMBIENT_TEMPERATURE, "temperatura")

        if (hasStepSensor && stepsPermissionGranted) {
            sm.registerListener(listener, sm.getDefaultSensor(Sensor.TYPE_STEP_COUNTER), config.delayMicros)
            registered++
        } else if (hasStepSensor && stepsPermissionNeeded) {
            warnings.add("Podómetro sin permiso ACTIVITY_RECOGNITION")
        }

        if (registered == 0) {
            warnings.add("Ningún sensor disponible para registrar")
        }
        _running.value = registered > 0
        return warnings
    }

    fun stop() {
        manager?.unregisterListener(listener)
        accelFilter.reset()
        gyroFilter.reset()
        magFilter.reset()
        shakeDetector.reset()
        _running.value = false
    }

    fun shutdown() {
        stop()
    }

    /** Orientation (azimuth, pitch, roll) in degrees, when there is enough data. */
    private fun orientationOf(): List<Float>? {
        val sm = manager ?: return null
        val accel = lastAccel ?: return null
        val mag = lastMag ?: return null
        val rotationMatrix = FloatArray(9)
        val orientation = FloatArray(3)
        val ok = SensorManager.getRotationMatrix(rotationMatrix, null, accel, mag)
        if (!ok) return null
        SensorManager.getOrientation(rotationMatrix, orientation)
        return orientation.map { Math.toDegrees(it.toDouble()).toFloat() }
    }
}

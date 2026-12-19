package com.jmcaamanog.gymnemo.sensor

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.sqrt

enum class RepSensitivity(val label: String, val threshold: Float, val rearmLevel: Float) {
    LOW("BAIXA", 3.0f, 1.0f),
    MEDIUM("MÉDIA", 2.2f, 0.7f),
    HIGH("ALTA", 1.5f, 0.5f)
}

/**
 * Contador automático de repetições via acelerômetro + monitor de frequência cardíaca.
 *
 * Prefere TYPE_LINEAR_ACCELERATION (gravidade já removida pelo IMU do Galaxy Watch)
 * com fallback automático para TYPE_ACCELEROMETER (com remoção de linha base EMA).
 * Aplica filtro passa-baixa EMA, histerese e período refratário de 700ms para
 * evitar duplas contagens entre fases concêntrica e excêntrica.
 */
class WorkoutSensorManager(context: Context) {

    private val sensorManager =
        context.getSystemService(Context.SENSOR_SERVICE) as SensorManager

    private val linearAccel = sensorManager.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION)
    private val rawAccelerometer = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private val heartRate = sensorManager.getDefaultSensor(Sensor.TYPE_HEART_RATE)

    private val activeMotionSensor: Sensor? = linearAccel ?: rawAccelerometer
    private val usesLinearAccel: Boolean = linearAccel != null

    private val _repCount = MutableStateFlow(0)
    val repCount: StateFlow<Int> = _repCount.asStateFlow()

    private val _heartRateBpm = MutableStateFlow(0)
    val heartRateBpm: StateFlow<Int> = _heartRateBpm.asStateFlow()

    private var hrActive = false
    private var repActive = false
    private var sensitivity: RepSensitivity = RepSensitivity.MEDIUM

    // --- Estado interno do detector de picos ---
    private var filteredMagnitude = 0f
    private var lastFilteredMagnitude = 0f
    private var baseline = 0f
    private var sampleCount = 0
    private var aboveThreshold = false
    private var lastRepTimeMs = 0L

    private val hrListener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) {
            if (event.sensor.type == Sensor.TYPE_HEART_RATE) {
                val bpm = event.values.firstOrNull()?.toInt() ?: 0
                if (bpm > 0) _heartRateBpm.value = bpm
            }
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
    }

    private val motionListener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) {
            when (event.sensor.type) {
                Sensor.TYPE_LINEAR_ACCELERATION,
                Sensor.TYPE_ACCELEROMETER -> onMotion(event)
            }
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
    }

    fun setSensitivity(newSensitivity: RepSensitivity) {
        sensitivity = newSensitivity
    }

    fun getSensitivity(): RepSensitivity = sensitivity

    fun startHeartRate() {
        if (hrActive) return
        heartRate?.let {
            sensorManager.registerListener(hrListener, it, SensorManager.SENSOR_DELAY_NORMAL)
            hrActive = true
        }
    }

    fun stopHeartRate() {
        if (!hrActive) return
        sensorManager.unregisterListener(hrListener)
        hrActive = false
    }

    fun startRepCounting() {
        if (repActive) return
        activeMotionSensor?.let {
            sensorManager.registerListener(motionListener, it, SensorManager.SENSOR_DELAY_GAME)
            repActive = true
        }
    }

    fun pauseRepCounting() {
        if (!repActive) return
        sensorManager.unregisterListener(motionListener)
        repActive = false
    }

    fun start() {
        startHeartRate()
        startRepCounting()
    }

    fun stop() {
        pauseRepCounting()
        stopHeartRate()
    }

    fun resetReps() {
        _repCount.value = 0
        filteredMagnitude = 0f
        lastFilteredMagnitude = 0f
        baseline = 0f
        sampleCount = 0
        aboveThreshold = false
        lastRepTimeMs = 0L
    }

    fun adjustReps(delta: Int) {
        _repCount.value = (_repCount.value + delta).coerceAtLeast(0)
    }

    private fun onMotion(event: SensorEvent) {
        val x = event.values.getOrNull(0) ?: return
        val y = event.values.getOrNull(1) ?: return
        val z = event.values.getOrNull(2) ?: return
        val rawMag = sqrt(x * x + y * y + z * z)
        val now = System.currentTimeMillis()

        // Filtro passa-baixa EMA para suavizar ruído de alta frequência
        filteredMagnitude = if (sampleCount == 0) {
            rawMag
        } else {
            filteredMagnitude * 0.75f + rawMag * 0.25f
        }

        val delta: Float
        if (usesLinearAccel) {
            // Gravidade já removida pelo sensor virtual
            sampleCount++
            delta = filteredMagnitude
        } else {
            // Acelerômetro bruto: estima linha base (gravidade) via EMA
            baseline = if (sampleCount == 0) {
                filteredMagnitude
            } else if (sampleCount < 50) {
                baseline * 0.9f + filteredMagnitude * 0.1f
            } else {
                baseline * 0.92f + filteredMagnitude * 0.08f
            }
            sampleCount++
            delta = filteredMagnitude - baseline
        }

        val rising = filteredMagnitude - lastFilteredMagnitude
        val threshold = sensitivity.threshold
        val rearmLevel = sensitivity.rearmLevel

        if (!aboveThreshold && delta > threshold && rising > 0.2f) {
            // Período refratário mínimo de 700ms para evitar contagem dupla (subida + descida)
            if (now - lastRepTimeMs > 700L) {
                _repCount.value += 1
                lastRepTimeMs = now
                aboveThreshold = true
            }
        } else if (aboveThreshold && delta < rearmLevel) {
            aboveThreshold = false
        }

        lastFilteredMagnitude = filteredMagnitude
    }
}

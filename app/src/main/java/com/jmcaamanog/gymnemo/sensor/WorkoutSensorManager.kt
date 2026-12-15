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

/**
 * Contador automático de repetições via acelerômetro + monitor de frequência cardíaca.
 *
 * Algoritmo de reps: detecta picos na magnitud del acelerómetro con histéresis
 * (debe superar un umbral y luego "rearmarse" bajando de la media) y un período
 * refractario para evitar dobles conteos.
 */
class WorkoutSensorManager(context: Context) {

    private val sensorManager =
        context.getSystemService(Context.SENSOR_SERVICE) as SensorManager

    private val accelerometer = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private val heartRate = sensorManager.getDefaultSensor(Sensor.TYPE_HEART_RATE)

    private val _repCount = MutableStateFlow(0)
    val repCount: StateFlow<Int> = _repCount.asStateFlow()

    private val _heartRateBpm = MutableStateFlow(0)
    val heartRateBpm: StateFlow<Int> = _heartRateBpm.asStateFlow()

    // --- Estado interno del detector de picos ---
    private var lastMagnitude = 0f
    private var baseline = 0f
    private var sampleCount = 0
    private var aboveThreshold = false
    private var lastRepTimeMs = 0L

    private val listener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) {
            when (event.sensor.type) {
                Sensor.TYPE_ACCELEROMETER -> onAccel(event)
                Sensor.TYPE_HEART_RATE -> {
                    val bpm = event.values.firstOrNull()?.toInt() ?: 0
                    if (bpm > 0) _heartRateBpm.value = bpm
                }
            }
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
    }

    fun start() {
        accelerometer?.let {
            sensorManager.registerListener(listener, it, SensorManager.SENSOR_DELAY_GAME)
        }
        heartRate?.let {
            sensorManager.registerListener(listener, it, SensorManager.SENSOR_DELAY_NORMAL)
        }
    }

    fun stop() {
        sensorManager.unregisterListener(listener)
    }

    fun resetReps() {
        _repCount.value = 0
        lastMagnitude = 0f
        baseline = 0f
        sampleCount = 0
        aboveThreshold = false
        lastRepTimeMs = 0L
    }

    fun adjustReps(delta: Int) {
        _repCount.value = (_repCount.value + delta).coerceAtLeast(0)
    }

    private fun onAccel(event: SensorEvent) {
        val x = event.values.getOrNull(0) ?: return
        val y = event.values.getOrNull(1) ?: return
        val z = event.values.getOrNull(2) ?: return
        val magnitude = sqrt(x * x + y * y + z * z)
        val now = System.currentTimeMillis()

        // Promedio móvil exponencial como línea base (~1s de historial)
        if (sampleCount < 50) {
            baseline = if (sampleCount == 0) magnitude else baseline * 0.9f + magnitude * 0.1f
            sampleCount++
        } else {
            baseline = baseline * 0.92f + magnitude * 0.08f
        }

        val delta = magnitude - baseline
        val rising = magnitude - lastMagnitude

        // Histéresis: hay que superar el umbral y luego bajar para rearmar
        val threshold = 2.2f // ~2.2 m/s² sobre la línea base
        val rearmLevel = 0.8f

        if (!aboveThreshold && delta > threshold && rising > 0.5f) {
            // Período refractario mínimo entre reps (~350ms)
            if (now - lastRepTimeMs > 350) {
                _repCount.value += 1
                lastRepTimeMs = now
                aboveThreshold = true
            }
        } else if (aboveThreshold && delta < rearmLevel) {
            aboveThreshold = false
        }

        lastMagnitude = magnitude
    }
}

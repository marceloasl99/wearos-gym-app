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
 * Conta repetições pelo acelerômetro do relógio.
 * Usa TYPE_LINEAR_ACCELERATION (sem gravidade), com fallback para o acelerômetro bruto.
 * Filtro passa-baixa EMA, limiar com histerese e período refratário de 700 ms.
 */
class RepCounter(context: Context) {

    private val sensorManager =
        context.getSystemService(Context.SENSOR_SERVICE) as SensorManager

    private val linearAccel: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION)
    private val motionSensor: Sensor? =
        linearAccel ?: sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private val usesLinearAccel: Boolean = linearAccel != null

    private val _reps = MutableStateFlow(0)
    val reps: StateFlow<Int> = _reps.asStateFlow()

    private var running = false
    private var filtered = 0f
    private var lastFiltered = 0f
    private var baseline = 0f
    private var samples = 0
    private var aboveThreshold = false
    private var lastRepMs = 0L

    // Sensibilidade média (padrão do app anterior)
    private val threshold = 2.2f
    private val rearmLevel = 0.7f

    private val listener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) {
            onMotion(event)
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
    }

    fun start() {
        if (running) return
        val sensor = motionSensor ?: return
        sensorManager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_GAME)
        running = true
    }

    fun stop() {
        if (!running) return
        sensorManager.unregisterListener(listener)
        running = false
    }

    /** Correção manual das reps (botões − / +). */
    fun adjust(delta: Int) {
        _reps.value = (_reps.value + delta).coerceAtLeast(0)
    }

    fun reset() {
        _reps.value = 0
        filtered = 0f
        lastFiltered = 0f
        baseline = 0f
        samples = 0
        aboveThreshold = false
        lastRepMs = 0L
    }

    private fun onMotion(event: SensorEvent) {
        val x = event.values.getOrNull(0) ?: return
        val y = event.values.getOrNull(1) ?: return
        val z = event.values.getOrNull(2) ?: return
        val rawMag = sqrt(x * x + y * y + z * z)
        val now = System.currentTimeMillis()

        filtered = if (samples == 0) rawMag else filtered * 0.75f + rawMag * 0.25f

        val delta: Float
        if (usesLinearAccel) {
            delta = filtered
        } else {
            baseline = if (samples == 0) {
                filtered
            } else if (samples < 50) {
                baseline * 0.9f + filtered * 0.1f
            } else {
                baseline * 0.92f + filtered * 0.08f
            }
            delta = filtered - baseline
        }
        samples++

        val rising = filtered - lastFiltered
        if (!aboveThreshold && delta > threshold && rising > 0.2f) {
            if (now - lastRepMs > 700L) {
                _reps.value += 1
                lastRepMs = now
                aboveThreshold = true
            }
        } else if (aboveThreshold && delta < rearmLevel) {
            aboveThreshold = false
        }
        lastFiltered = filtered
    }
}

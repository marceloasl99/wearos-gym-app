package com.jmcaamanog.gymnemo.viewmodel

import android.app.Application
import android.content.Context
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.jmcaamanog.gymnemo.sensor.HeartRateMonitor
import com.jmcaamanog.gymnemo.sensor.RepCounter
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class Phase { IDLE, SET, REST, SUMMARY }

/** Uma série concluída. [restSeconds] é preenchido quando a próxima série começa (ou o treino termina). */
data class SetRecord(
    val number: Int,
    val reps: Int,
    val durationSeconds: Int,
    val avgBpm: Int,
    val restSeconds: Int? = null
)

data class TrainingState(
    val phase: Phase = Phase.IDLE,
    val paused: Boolean = false,
    val setNumber: Int = 0,
    val reps: Int = 0,
    val setSeconds: Int = 0,
    val restSeconds: Int = 0,
    val restTargetSeconds: Int = 90,
    val history: List<SetRecord> = emptyList(),
    val showHistory: Boolean = false,
    val autoStartNext: Boolean = false,
    val workoutSeconds: Int = 0
) {
    val totalReps: Int get() = history.sumOf { it.reps }
}

/** Sem nova repetição por este tempo (ms), com pelo menos uma rep, a série termina e começa o descanso. */
private const val SET_END_IDLE_MS = 8000L

/** Auto-início: espera este tempo de descanso antes de "armar" o sensor, e exige este nº de reps. */
private const val AUTO_ARM_AFTER_REST_S = 15
private const val AUTO_START_REPS = 3

class TrainingViewModel(app: Application) : AndroidViewModel(app) {

    private val counter = RepCounter(app)
    private val heart = HeartRateMonitor(app)
    val heartRate: StateFlow<Int> = heart.bpm

    private val vibrator = app.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator

    private val _state = MutableStateFlow(TrainingState())
    val state: StateFlow<TrainingState> = _state.asStateFlow()

    private var lastRepMs = 0L
    private var tickJob: Job? = null

    // Cronômetro da fase atual (série ou descanso), com suporte a pausa
    private var accumMs = 0L
    private var segmentStartMs = 0L

    private var workoutAccumMs = 0L
    private var workoutSegmentStartMs = 0L

    private var armed = false
    private var restAlerted = false
    private var bpmSum = 0L
    private var bpmCount = 0

    init {
        viewModelScope.launch {
            counter.reps.collect { reps ->
                if (reps > _state.value.reps) lastRepMs = System.currentTimeMillis()
                _state.update { it.copy(reps = reps) }
            }
        }
        viewModelScope.launch {
            heart.bpm.collect { bpm ->
                val s = _state.value
                if (bpm > 0 && s.phase == Phase.SET && !s.paused) {
                    bpmSum += bpm
                    bpmCount++
                }
            }
        }
    }

    // ---------- Treino ----------

    fun startWorkout(withHeartRate: Boolean) {
        val auto = _state.value.autoStartNext
        _state.value = TrainingState(autoStartNext = auto)
        if (withHeartRate) heart.start()
        workoutAccumMs = 0L
        workoutSegmentStartMs = System.currentTimeMillis()
        startTicker()
        beginSet(number = 1, keepReps = false)
    }

    /** Encerra o treino e mostra o resumo. */
    fun finishWorkout() {
        val s = _state.value
        if (s.phase == Phase.IDLE || s.phase == Phase.SUMMARY) return
        var history = s.history
        if (s.phase == Phase.SET && s.reps > 0) {
            history = history + currentSetRecord(s)
        } else if (s.phase == Phase.REST) {
            history = closeLastRest(history, elapsedSeconds())
        }
        val total = workoutSeconds()
        counter.stop()
        heart.stop()
        tickJob?.cancel()
        tickJob = null
        _state.update {
            it.copy(
                phase = Phase.SUMMARY,
                paused = false,
                history = history,
                workoutSeconds = total,
                showHistory = false
            )
        }
    }

    /** Fecha o resumo e volta ao início. */
    fun closeSummary() {
        val auto = _state.value.autoStartNext
        _state.value = TrainingState(autoStartNext = auto)
    }

    // ---------- Série ----------

    /** Encerra a série atual (manual) e começa o descanso. */
    fun endSet() {
        val s = _state.value
        if (s.phase != Phase.SET) return
        counter.stop()
        val record = currentSetRecord(s)
        resetTimer()
        armed = false
        restAlerted = false
        _state.update {
            it.copy(
                phase = Phase.REST,
                paused = false,
                history = it.history + record,
                restSeconds = 0
            )
        }
    }

    /** Começa a próxima série (botão ou auto-início). */
    fun nextSet() {
        val s = _state.value
        if (s.phase != Phase.REST) return
        val rest = elapsedSeconds()
        val keep = armed && s.reps > 0 // auto-início: mantém as reps já detectadas
        _state.update { it.copy(history = closeLastRest(it.history, rest)) }
        beginSet(number = s.history.size + 1, keepReps = keep)
    }

    /** Desfaz o fim da série (ex.: terminou sozinha por engano) e retoma de onde parou. */
    fun resumePreviousSet() {
        val s = _state.value
        if (s.phase != Phase.REST || s.history.isEmpty()) return
        val last = s.history.last()
        counter.stop()
        counter.reset()
        counter.adjust(last.reps)
        counter.start()
        armed = false
        accumMs = last.durationSeconds * 1000L
        segmentStartMs = System.currentTimeMillis()
        lastRepMs = System.currentTimeMillis()
        bpmSum = last.avgBpm.toLong()
        bpmCount = if (last.avgBpm > 0) 1 else 0
        _state.update {
            it.copy(
                phase = Phase.SET,
                paused = false,
                history = it.history.dropLast(1),
                setNumber = last.number,
                reps = last.reps,
                setSeconds = last.durationSeconds
            )
        }
    }

    /** Zera reps e tempo da série e continua contando. */
    fun restartSet() {
        val s = _state.value
        if (s.phase != Phase.SET) return
        counter.stop()
        counter.reset()
        counter.start()
        resetTimer()
        lastRepMs = System.currentTimeMillis()
        bpmSum = 0
        bpmCount = 0
        _state.update { it.copy(paused = false, reps = 0, setSeconds = 0) }
    }

    fun adjustReps(delta: Int) {
        if (_state.value.phase != Phase.SET) return
        counter.adjust(delta)
    }

    // ---------- Pausa ----------

    fun togglePause() {
        val s = _state.value
        if (s.phase != Phase.SET && s.phase != Phase.REST) return
        val now = System.currentTimeMillis()
        if (!s.paused) {
            accumMs += now - segmentStartMs
            workoutAccumMs += now - workoutSegmentStartMs
            if (s.phase == Phase.SET) counter.stop()
            _state.update { it.copy(paused = true) }
        } else {
            segmentStartMs = now
            workoutSegmentStartMs = now
            if (s.phase == Phase.SET) {
                counter.start()
                lastRepMs = now
            }
            _state.update { it.copy(paused = false) }
        }
    }

    // ---------- Opções ----------

    fun adjustRestTarget(delta: Int) {
        _state.update { it.copy(restTargetSeconds = (it.restTargetSeconds + delta).coerceIn(15, 300)) }
        restAlerted = elapsedSeconds() >= _state.value.restTargetSeconds
    }

    fun toggleAutoStart() {
        _state.update { it.copy(autoStartNext = !it.autoStartNext) }
    }

    fun setShowHistory(show: Boolean) {
        _state.update { it.copy(showHistory = show) }
    }

    // ---------- Internos ----------

    private fun beginSet(number: Int, keepReps: Boolean) {
        if (!keepReps) {
            counter.stop()
            counter.reset()
        }
        counter.start()
        armed = false
        resetTimer()
        lastRepMs = System.currentTimeMillis()
        bpmSum = 0
        bpmCount = 0
        _state.update {
            it.copy(
                phase = Phase.SET,
                paused = false,
                setNumber = number,
                reps = if (keepReps) it.reps else 0,
                setSeconds = 0,
                restSeconds = 0
            )
        }
    }

    private fun currentSetRecord(s: TrainingState) = SetRecord(
        number = s.setNumber,
        reps = s.reps,
        durationSeconds = elapsedSeconds(),
        avgBpm = if (bpmCount > 0) (bpmSum / bpmCount).toInt() else 0
    )

    private fun closeLastRest(history: List<SetRecord>, restSeconds: Int): List<SetRecord> {
        if (history.isEmpty()) return history
        val last = history.last()
        return history.dropLast(1) + last.copy(restSeconds = restSeconds)
    }

    private fun resetTimer() {
        accumMs = 0L
        segmentStartMs = System.currentTimeMillis()
    }

    private fun elapsedMs(): Long {
        val s = _state.value
        return accumMs + if (s.paused) 0L else System.currentTimeMillis() - segmentStartMs
    }

    private fun elapsedSeconds(): Int = (elapsedMs() / 1000L).toInt()

    private fun workoutSeconds(): Int {
        val s = _state.value
        val running = if (s.paused) 0L else System.currentTimeMillis() - workoutSegmentStartMs
        return ((workoutAccumMs + running) / 1000L).toInt()
    }

    private fun vibrate(vararg pattern: Long) {
        vibrator?.vibrate(VibrationEffect.createWaveform(pattern, -1))
    }

    private fun startTicker() {
        tickJob?.cancel()
        tickJob = viewModelScope.launch {
            while (true) {
                delay(500)
                val s = _state.value
                if (s.paused) continue
                when (s.phase) {
                    Phase.SET -> {
                        val seconds = elapsedSeconds()
                        _state.update { it.copy(setSeconds = seconds, workoutSeconds = workoutSeconds()) }
                        if (s.reps > 0 && System.currentTimeMillis() - lastRepMs > SET_END_IDLE_MS) {
                            vibrate(0, 200, 100, 200)
                            endSet()
                        }
                    }
                    Phase.REST -> {
                        val rest = elapsedSeconds()
                        _state.update { it.copy(restSeconds = rest, workoutSeconds = workoutSeconds()) }
                        if (!restAlerted && rest >= s.restTargetSeconds) {
                            restAlerted = true
                            vibrate(0, 300, 150, 300, 150, 300)
                        }
                        if (s.autoStartNext && rest >= AUTO_ARM_AFTER_REST_S) {
                            if (!armed) {
                                counter.reset()
                                counter.start()
                                armed = true
                            } else if (s.reps >= AUTO_START_REPS) {
                                vibrate(0, 100)
                                nextSet()
                            }
                        }
                    }
                    else -> Unit
                }
            }
        }
    }

    override fun onCleared() {
        counter.stop()
        heart.stop()
        super.onCleared()
    }
}

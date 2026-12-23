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
    val exercise: Int,
    val number: Int,
    val reps: Int,
    val durationSeconds: Int,
    val avgBpm: Int,
    val restSeconds: Int? = null
)

/** Métricas de batimento do treino inteiro. Zero significa "sem leitura". */
data class HealthStats(
    val minBpm: Int = 0,
    val avgBpm: Int = 0,
    val maxBpm: Int = 0,
    /** Queda de batimentos desde o início do último descanso. */
    val recoveryBpm: Int? = null,
    /** Amostras recentes (uma a cada 5 s) para o gráfico. */
    val recent: List<Int> = emptyList()
)

data class TrainingState(
    val phase: Phase = Phase.IDLE,
    val paused: Boolean = false,
    val exercise: Int = 1,
    val setNumber: Int = 1,
    val nextIsNewExercise: Boolean = false,
    val reps: Int = 0,
    val setSeconds: Int = 0,
    val restSeconds: Int = 0,
    val restTargetSeconds: Int = 90,
    val history: List<SetRecord> = emptyList(),
    val autoStartNext: Boolean = false,
    val workoutSeconds: Int = 0,
    val health: HealthStats = HealthStats()
) {
    val totalReps: Int get() = history.sumOf { it.reps }
    val exerciseCount: Int get() = history.distinctBy { it.exercise }.size
    val activeSeconds: Int
        get() = history.sumOf { it.durationSeconds } + if (phase == Phase.SET) setSeconds else 0
    val totalRestSeconds: Int
        get() = history.sumOf { it.restSeconds ?: 0 } + if (phase == Phase.REST) restSeconds else 0
    val avgRestSeconds: Int
        get() = history.mapNotNull { it.restSeconds }.let { if (it.isEmpty()) 0 else it.sum() / it.size }
}

/** Sem nova repetição por este tempo, com pelo menos uma rep, a série termina e começa o descanso. */
private const val SET_END_IDLE_MS = 8000L

/** Folga extra ao voltar para uma série já encerrada, para dar tempo de se posicionar. */
private const val RESUME_GRACE_MS = 15000L

/** Auto-início: espera este tempo de descanso antes de ligar o sensor, e exige este nº de reps. */
private const val AUTO_ARM_AFTER_REST_S = 15
private const val AUTO_START_REPS = 3

private const val TICK_MS = 500L
private const val TICKS_PER_BPM_SAMPLE = 2
private const val BPM_SAMPLES_PER_CHART_POINT = 5
private const val CHART_POINTS = 60

class TrainingViewModel(app: Application) : AndroidViewModel(app) {

    private val counter = RepCounter(app)
    private val heart = HeartRateMonitor(app)
    val heartRate: StateFlow<Int> = heart.bpm

    private val vibrator = app.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    private val prefs = app.getSharedPreferences("gym_settings", Context.MODE_PRIVATE)

    private val _state = MutableStateFlow(freshState())
    val state: StateFlow<TrainingState> = _state.asStateFlow()

    private var lastRepMs = 0L
    private var graceUntilMs = 0L
    private var tickJob: Job? = null
    private var ticks = 0

    // Cronômetro da fase atual (série ou descanso), com suporte a pausa
    private var accumMs = 0L
    private var segmentStartMs = 0L

    private var workoutAccumMs = 0L
    private var workoutSegmentStartMs = 0L

    private var armed = false
    private var restAlerted = false

    // Batimento: da série atual e do treino inteiro
    private var setBpmSum = 0L
    private var setBpmCount = 0
    private var bpmSum = 0L
    private var bpmCount = 0
    private var restStartBpm = 0

    init {
        viewModelScope.launch {
            counter.reps.collect { reps ->
                if (reps > _state.value.reps) lastRepMs = now()
                _state.update { it.copy(reps = reps) }
            }
        }
    }

    // ---------- Treino ----------

    fun startWorkout(withHeartRate: Boolean) {
        if (_state.value.phase != Phase.IDLE) return
        _state.value = freshState()
        if (withHeartRate) heart.start()
        workoutAccumMs = 0L
        workoutSegmentStartMs = now()
        bpmSum = 0L
        bpmCount = 0
        ticks = 0
        startTicker()
        beginSet(exercise = 1, number = 1, keepReps = false)
    }

    /** Encerra o treino e mostra o resumo. */
    fun finishWorkout() {
        val s = _state.value
        if (s.phase != Phase.SET && s.phase != Phase.REST) return
        val history = when {
            s.phase == Phase.REST -> closeLastRest(s.history, elapsedSeconds())
            s.reps > 0 -> s.history + currentSetRecord(s, elapsedMs())
            else -> s.history
        }
        val total = workoutSeconds()
        counter.stop()
        heart.stop()
        tickJob?.cancel()
        tickJob = null
        _state.update {
            it.copy(phase = Phase.SUMMARY, paused = false, history = history, workoutSeconds = total)
        }
    }

    /** Fecha o resumo e volta ao início. */
    fun closeSummary() {
        _state.value = freshState()
    }

    // ---------- Série ----------

    /** Encerra a série atual pelo botão e começa o descanso. */
    fun endSet() = endSetAt(now())

    /** Encerra a série no instante [endMs]; o descanso passa a contar desde esse instante. */
    private fun endSetAt(endMs: Long) {
        val s = _state.value
        if (s.phase != Phase.SET) return
        counter.stop()
        val overrun = if (s.paused) 0L else (now() - endMs).coerceAtLeast(0L)
        val record = currentSetRecord(s, (elapsedMs() - overrun).coerceAtLeast(0L))
        // Encerrar durante a pausa retoma o cronômetro do treino
        if (s.paused) workoutSegmentStartMs = now()
        accumMs = 0L
        segmentStartMs = now() - overrun
        armed = false
        restAlerted = false
        restStartBpm = heart.bpm.value
        _state.update {
            it.copy(
                phase = Phase.REST,
                paused = false,
                history = it.history + record,
                restSeconds = 0,
                health = it.health.copy(recoveryBpm = null)
            )
        }
    }

    /** Começa a próxima série agora, sem esperar a meta de descanso (botão ou auto-início). */
    fun nextSet() {
        val s = _state.value
        if (s.phase != Phase.REST) return
        val rest = elapsedSeconds()
        val keep = armed && s.reps > 0 // auto-início: mantém as reps já detectadas
        if (s.paused) workoutSegmentStartMs = now()
        _state.update { it.copy(history = closeLastRest(it.history, rest)) }
        if (s.nextIsNewExercise) {
            beginSet(exercise = s.exercise + 1, number = 1, keepReps = keep)
        } else {
            beginSet(exercise = s.exercise, number = s.setNumber + 1, keepReps = keep)
        }
    }

    /** Marca (ou desmarca) a próxima série como sendo de um exercício novo. */
    fun toggleNewExercise() {
        _state.update { it.copy(nextIsNewExercise = !it.nextIsNewExercise) }
    }

    /** Desfaz o fim da série (ex.: terminou sozinha por engano) e retoma de onde parou. */
    fun resumePreviousSet() {
        val s = _state.value
        val last = s.history.lastOrNull()
        if (s.phase != Phase.REST || last == null) return
        if (s.paused) workoutSegmentStartMs = now()
        counter.stop()
        counter.reset()
        counter.adjust(last.reps)
        counter.start()
        armed = false
        accumMs = last.durationSeconds * 1000L
        segmentStartMs = now()
        lastRepMs = now()
        graceUntilMs = now() + RESUME_GRACE_MS
        setBpmSum = last.avgBpm.toLong()
        setBpmCount = if (last.avgBpm > 0) 1 else 0
        _state.update {
            it.copy(
                phase = Phase.SET,
                paused = false,
                history = it.history.dropLast(1),
                exercise = last.exercise,
                setNumber = last.number,
                reps = last.reps,
                setSeconds = last.durationSeconds,
                restSeconds = 0
            )
        }
    }

    /** Zera reps e tempo da série e continua contando. */
    fun restartSet() {
        val s = _state.value
        if (s.phase != Phase.SET) return
        if (s.paused) workoutSegmentStartMs = now()
        beginSet(exercise = s.exercise, number = s.setNumber, keepReps = false, keepNextFlag = true)
    }

    fun adjustReps(delta: Int) {
        if (_state.value.phase != Phase.SET) return
        lastRepMs = now() // corrigir também conta como atividade
        counter.adjust(delta)
    }

    // ---------- Pausa ----------

    fun togglePause() {
        val s = _state.value
        if (s.phase != Phase.SET && s.phase != Phase.REST) return
        val now = now()
        if (!s.paused) {
            accumMs += now - segmentStartMs
            workoutAccumMs += now - workoutSegmentStartMs
            counter.stop()
            armed = false // no descanso, o auto-início é religado do zero ao retomar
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
        val target = (_state.value.restTargetSeconds + delta).coerceIn(15, 300)
        prefs.edit().putInt("rest_target", target).apply()
        _state.update { it.copy(restTargetSeconds = target) }
        if (_state.value.phase == Phase.REST) restAlerted = elapsedSeconds() >= target
    }

    fun toggleAutoStart() {
        val enabled = !_state.value.autoStartNext
        prefs.edit().putBoolean("auto_start", enabled).apply()
        if (!enabled && armed) {
            counter.stop()
            armed = false
        }
        _state.update { it.copy(autoStartNext = enabled) }
    }

    // ---------- Internos ----------

    private fun now() = System.currentTimeMillis()

    private fun freshState() = TrainingState(
        restTargetSeconds = prefs.getInt("rest_target", 90),
        autoStartNext = prefs.getBoolean("auto_start", false)
    )

    private fun beginSet(exercise: Int, number: Int, keepReps: Boolean, keepNextFlag: Boolean = false) {
        if (!keepReps) {
            counter.stop()
            counter.reset()
        }
        counter.start()
        armed = false
        accumMs = 0L
        segmentStartMs = now()
        lastRepMs = now()
        graceUntilMs = 0L
        setBpmSum = 0L
        setBpmCount = 0
        _state.update {
            it.copy(
                phase = Phase.SET,
                paused = false,
                exercise = exercise,
                setNumber = number,
                nextIsNewExercise = keepNextFlag && it.nextIsNewExercise,
                reps = if (keepReps) it.reps else 0,
                setSeconds = 0,
                restSeconds = 0
            )
        }
    }

    private fun currentSetRecord(s: TrainingState, durationMs: Long) = SetRecord(
        exercise = s.exercise,
        number = s.setNumber,
        reps = s.reps,
        durationSeconds = (durationMs / 1000L).toInt(),
        avgBpm = if (setBpmCount > 0) (setBpmSum / setBpmCount).toInt() else 0
    )

    private fun closeLastRest(history: List<SetRecord>, restSeconds: Int): List<SetRecord> {
        val last = history.lastOrNull() ?: return history
        return history.dropLast(1) + last.copy(restSeconds = restSeconds)
    }

    private fun elapsedMs(): Long =
        accumMs + if (_state.value.paused) 0L else now() - segmentStartMs

    private fun elapsedSeconds(): Int = (elapsedMs() / 1000L).toInt()

    private fun workoutSeconds(): Int {
        val running = if (_state.value.paused) 0L else now() - workoutSegmentStartMs
        return ((workoutAccumMs + running) / 1000L).toInt()
    }

    private fun vibrate(vararg pattern: Long) {
        vibrator?.vibrate(VibrationEffect.createWaveform(pattern, -1))
    }

    private fun startTicker() {
        tickJob?.cancel()
        tickJob = viewModelScope.launch {
            while (true) {
                delay(TICK_MS)
                ticks++
                if (ticks % TICKS_PER_BPM_SAMPLE == 0) sampleHeartRate()
                val s = _state.value
                if (s.paused) continue
                when (s.phase) {
                    Phase.SET -> tickSet(s)
                    Phase.REST -> tickRest(s)
                    else -> Unit
                }
            }
        }
    }

    private fun tickSet(s: TrainingState) {
        val seconds = elapsedSeconds()
        val total = workoutSeconds()
        _state.update { it.copy(setSeconds = seconds, workoutSeconds = total) }
        val idleSince = maxOf(lastRepMs, graceUntilMs)
        if (s.reps > 0 && now() - idleSince > SET_END_IDLE_MS) {
            vibrate(0, 200, 100, 200)
            // Os segundos parados já eram descanso, não série
            endSetAt(lastRepMs)
        }
    }

    private fun tickRest(s: TrainingState) {
        val rest = elapsedSeconds()
        val total = workoutSeconds()
        _state.update { it.copy(restSeconds = rest, workoutSeconds = total) }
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

    /** Uma leitura por segundo, inclusive na pausa. */
    private fun sampleHeartRate() {
        val bpm = heart.bpm.value
        if (bpm <= 0) return
        val s = _state.value
        bpmSum += bpm
        bpmCount++
        if (s.phase == Phase.SET && !s.paused) {
            setBpmSum += bpm
            setBpmCount++
        }
        if (s.phase == Phase.REST && restStartBpm == 0) restStartBpm = bpm
        val h = s.health
        val updated = h.copy(
            minBpm = if (h.minBpm == 0) bpm else minOf(h.minBpm, bpm),
            avgBpm = (bpmSum / bpmCount).toInt(),
            maxBpm = maxOf(h.maxBpm, bpm),
            recoveryBpm = if (s.phase == Phase.REST) restStartBpm - bpm else h.recoveryBpm,
            recent = if (bpmCount % BPM_SAMPLES_PER_CHART_POINT == 1) {
                (h.recent + bpm).takeLast(CHART_POINTS)
            } else {
                h.recent
            }
        )
        _state.update { it.copy(health = updated) }
    }

    override fun onCleared() {
        counter.stop()
        heart.stop()
        super.onCleared()
    }
}

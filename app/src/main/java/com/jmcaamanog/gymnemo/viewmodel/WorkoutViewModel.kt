package com.jmcaamanog.gymnemo.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jmcaamanog.gymnemo.data.db.PersonalRecordTuple
import com.jmcaamanog.gymnemo.data.db.WorkoutSession
import com.jmcaamanog.gymnemo.data.db.WorkoutSet
import com.jmcaamanog.gymnemo.data.repository.WorkoutRepository
import com.jmcaamanog.gymnemo.sensor.RepSensitivity
import com.jmcaamanog.gymnemo.sensor.WorkoutSensorManager
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Calendar

data class HrZoneInfo(
    val zone: Int,
    val name: String,
    val percent: Int,
    val colorHex: Long
)

data class ActiveWorkoutState(
    val isActive: Boolean = false,
    val exerciseName: String = "",
    val bodyPart: String = "",
    val durationSeconds: Long = 0,
    val isPaused: Boolean = false,
    val accumulatedKcal: Double = 0.0,
    val loggedSets: List<WorkoutSet> = emptyList(),
    val birthYear: Int = 1995,
    val autoReps: Int = 0,
    val heartRateBpm: Int = 0,
    val heartRateSum: Int = 0,
    val heartRateSamples: Int = 0,
    val maxHeartRate: Int = 0,
    val targetSets: Int = 3,
    val targetReps: Int = 12,
    val dayElapsedSeconds: Long = 0,
    val customRestTargetSeconds: Int? = null,
    val repSensitivity: RepSensitivity = RepSensitivity.MEDIUM
)

data class WeekStats(
    val sessions: Int = 0,
    val totalSeconds: Long = 0,
    val totalKcal: Int = 0,
    val totalReps: Int = 0,
    val avgHeartRate: Int = 0,
    val maxHeartRate: Int = 0
)

class WorkoutViewModel(private val repository: WorkoutRepository) : ViewModel() {

    private val _workoutState = MutableStateFlow(ActiveWorkoutState())
    val workoutState: StateFlow<ActiveWorkoutState> = _workoutState.asStateFlow()

    private val _customExercises = MutableStateFlow<Map<String, List<String>>>(emptyMap())
    val customExercises: StateFlow<Map<String, List<String>>> = _customExercises.asStateFlow()

    private val sensorManager = WorkoutSensorManager(repository.context)
    val autoReps: StateFlow<Int> = sensorManager.repCount
    val heartRateBpm: StateFlow<Int> = sensorManager.heartRateBpm

    init {
        loadCustomExercises()

        val gymPrefs = repository.context.getSharedPreferences("gym_prefs", Context.MODE_PRIVATE)
        val savedSensitivityIndex = gymPrefs.getInt("rep_sensitivity", RepSensitivity.MEDIUM.ordinal)
        val initialSensitivity = RepSensitivity.entries.getOrElse(savedSensitivityIndex) { RepSensitivity.MEDIUM }
        sensorManager.setSensitivity(initialSensitivity)
        _workoutState.update { it.copy(repSensitivity = initialSensitivity) }

        viewModelScope.launch {
            repository.userPreferencesFlow.collect { prefs ->
                _workoutState.update { it.copy(birthYear = prefs.birthYear) }
            }
        }
        viewModelScope.launch {
            sensorManager.repCount.collect { reps ->
                _workoutState.update { it.copy(autoReps = reps) }
            }
        }
        viewModelScope.launch {
            sensorManager.heartRateBpm.collect { bpm ->
                if (bpm > 0) {
                    _workoutState.update { state ->
                        if (state.isActive) {
                            state.copy(
                                heartRateBpm = bpm,
                                heartRateSum = state.heartRateSum + bpm,
                                heartRateSamples = state.heartRateSamples + 1,
                                maxHeartRate = maxOf(state.maxHeartRate, bpm)
                            )
                        } else {
                            state.copy(heartRateBpm = bpm)
                        }
                    }
                }
            }
        }
    }

    fun getHrZone(bpm: Int): HrZoneInfo? {
        if (bpm <= 0) return null
        val age = (Calendar.getInstance().get(Calendar.YEAR) - _workoutState.value.birthYear).coerceIn(10, 100)
        val maxHr = (208 - 0.7 * age).toInt().coerceAtLeast(100)
        val pct = (bpm * 100 / maxHr).coerceIn(0, 100)
        return when {
            pct < 60 -> HrZoneInfo(1, "Leve", pct, 0xFF64B5F6L)
            pct < 70 -> HrZoneInfo(2, "Queima", pct, 0xFF39FF14L)
            pct < 80 -> HrZoneInfo(3, "Aeróbico", pct, 0xFFFFEB3BL)
            pct < 90 -> HrZoneInfo(4, "Intenso", pct, 0xFFFF9800L)
            else -> HrZoneInfo(5, "Máximo", pct, 0xFFFF007FL)
        }
    }

    fun startHealthMonitor() {
        sensorManager.startHeartRate()
    }

    fun stopHealthMonitor() {
        if (!_workoutState.value.isActive) {
            sensorManager.stopHeartRate()
        }
    }

    fun cycleRepSensitivity() {
        val entries = RepSensitivity.entries
        val current = _workoutState.value.repSensitivity
        val next = entries[(current.ordinal + 1) % entries.size]
        sensorManager.setSensitivity(next)
        val gymPrefs = repository.context.getSharedPreferences("gym_prefs", Context.MODE_PRIVATE)
        gymPrefs.edit().putInt("rep_sensitivity", next.ordinal).apply()
        _workoutState.update { it.copy(repSensitivity = next) }
    }

    fun loadCustomExercises() {
        val prefs = repository.context.getSharedPreferences("custom_exercises_prefs", Context.MODE_PRIVATE)
        val map = mutableMapOf<String, List<String>>()
        listOf("brazo", "pierna", "torso").forEach { part ->
            val set = prefs.getStringSet(part, emptySet()) ?: emptySet()
            map[part] = set.toList()
        }
        _customExercises.value = map
    }

    fun addCustomExercise(bodyPart: String, name: String) {
        val prefs = repository.context.getSharedPreferences("custom_exercises_prefs", Context.MODE_PRIVATE)
        val partKey = bodyPart.lowercase()
        val currentSet = prefs.getStringSet(partKey, emptySet())?.toMutableSet() ?: mutableSetOf()
        currentSet.add(name)
        prefs.edit().putStringSet(partKey, currentSet).apply()
        loadCustomExercises()
    }

    // Seleção pendente (exercício escolhido, ainda sem iniciar)
    var pendingBodyPart: String = ""
    var pendingExercise: String = ""

    private var gymDayStartMs: Long = 0L

    fun setPendingSelection(bodyPart: String, exercise: String) {
        pendingBodyPart = bodyPart
        pendingExercise = exercise
    }

    // Objetivos por exercício (séries x reps), persistidos em SharedPreferences
    fun getTargetFor(exercise: String): Pair<Int, Int> {
        val prefs = repository.context.getSharedPreferences("exercise_targets", Context.MODE_PRIVATE)
        val raw = prefs.getString(exercise, null) ?: return 3 to 12
        val parts = raw.split("x")
        val sets = parts.getOrNull(0)?.toIntOrNull() ?: 3
        val reps = parts.getOrNull(1)?.toIntOrNull() ?: 12
        return sets to reps
    }

    fun saveTargetFor(exercise: String, sets: Int, reps: Int) {
        val prefs = repository.context.getSharedPreferences("exercise_targets", Context.MODE_PRIVATE)
        prefs.edit().putString(exercise, "${sets}x$reps").apply()
    }

    private var timerJob: Job? = null

    fun getKcalTrainedToday(bodyPart: String): kotlinx.coroutines.flow.Flow<Int> {
        val startOfToday = getStartOfTodayTimestamp()
        return repository.getKcalForPartSince(bodyPart, startOfToday)
    }

    fun getDaysTrainedToday(bodyPart: String): kotlinx.coroutines.flow.Flow<Int> {
        val startOfToday = getStartOfTodayTimestamp()
        return repository.getDaysTrainedSince(bodyPart, startOfToday)
    }

    fun startWorkout(
        bodyPart: String,
        exerciseName: String,
        initialDuration: Long = 0L,
        initialKcal: Double = 0.0,
        targetSets: Int = 3,
        targetReps: Int = 12
    ) {
        timerJob?.cancel()
        // Inicia apenas a FC durante a contagem regressiva; contagem de reps começa em beginActiveSet()
        sensorManager.startHeartRate()
        sensorManager.pauseRepCounting()
        sensorManager.resetReps()

        // Início do "dia de treino": reinicia se mudou a data
        val today = getStartOfTodayTimestamp()
        val prefs = repository.context.getSharedPreferences("gym_day", Context.MODE_PRIVATE)
        val savedDate = prefs.getLong("date", 0L)
        if (savedDate != today) {
            gymDayStartMs = System.currentTimeMillis()
            prefs.edit()
                .putLong("date", today)
                .putLong("start_ms", gymDayStartMs)
                .apply()
        } else {
            gymDayStartMs = prefs.getLong("start_ms", System.currentTimeMillis())
        }

        viewModelScope.launch {
            val userPrefs = repository.userPreferencesFlow.first()
            val currentSensitivity = _workoutState.value.repSensitivity
            _workoutState.update {
                ActiveWorkoutState(
                    isActive = true,
                    exerciseName = exerciseName,
                    bodyPart = bodyPart,
                    durationSeconds = initialDuration,
                    accumulatedKcal = initialKcal,
                    loggedSets = emptyList(),
                    birthYear = userPrefs.birthYear,
                    targetSets = targetSets,
                    targetReps = targetReps,
                    repSensitivity = currentSensitivity
                )
            }

            timerJob = launch {
                val age = (Calendar.getInstance().get(Calendar.YEAR) - userPrefs.birthYear).coerceIn(10, 100)
                val isMale = userPrefs.isMale
                val weight = userPrefs.currentWeightKg

                while (true) {
                    delay(1000)
                    _workoutState.update { state ->
                        val newDuration = state.durationSeconds + 1
                        val dayElapsed = if (gymDayStartMs > 0) {
                            (System.currentTimeMillis() - gymDayStartMs) / 1000
                        } else 0L

                        // Cálculo calórico via fórmula Keytel quando FC >= 50 bpm; caso contrário fallback MET
                        val kcalBurnedPerSecond = if (state.heartRateBpm >= 50) {
                            val hr = state.heartRateBpm.toDouble()
                            val kcalPerMin = if (isMale) {
                                (-55.0969 + (0.6309 * hr) + (0.1988 * weight) + (0.2017 * age)) / 4.184
                            } else {
                                (-20.4022 + (0.4472 * hr) - (0.1263 * weight) + (0.074 * age)) / 4.184
                            }
                            (kcalPerMin / 60.0).coerceAtLeast(0.0)
                        } else {
                            val met = when {
                                state.isPaused -> 2.0
                                state.bodyPart.lowercase() == "pierna" -> 6.0
                                else -> 5.0
                            }
                            (met * 3.5 * weight) / (200.0 * 60.0)
                        }

                        val updatedKcal = (state.accumulatedKcal + kcalBurnedPerSecond).coerceAtLeast(0.0)

                        if (newDuration % 5 == 0L) {
                            viewModelScope.launch {
                                repository.preferencesRepository.saveActiveWorkoutState(
                                    inProgress = true,
                                    bodyPart = state.bodyPart,
                                    exerciseName = state.exerciseName,
                                    durationSeconds = newDuration.toInt(),
                                    accumulatedKcal = updatedKcal.toFloat()
                                )
                            }
                        }

                        state.copy(
                            durationSeconds = newDuration,
                            accumulatedKcal = updatedKcal,
                            dayElapsedSeconds = dayElapsed
                        )
                    }
                }
            }
        }
    }

    /** Ativa a contagem automática de repetições quando a série efetivamente começa. */
    fun beginActiveSet() {
        sensorManager.resetReps()
        sensorManager.startRepCounting()
        _workoutState.update {
            it.copy(
                isPaused = false,
                customRestTargetSeconds = null
            )
        }
    }

    var restStartTime: Long = 0L

    // Variáveis temporárias para exibir estatísticas na tela de resumo
    var lastSessionDuration: Long = 0L
    var lastSessionStart: Long = 0L
    var lastSessionEnd: Long = 0L
    var lastSessionKcal: Int = 0
    var lastSessionAvgHr: Int = 0
    var lastSessionMaxHr: Int = 0
    var lastSessionTotalReps: Int = 0

    fun pauseWorkout() {
        sensorManager.pauseRepCounting()
        restStartTime = System.currentTimeMillis()
        _workoutState.update { it.copy(isPaused = true) }
    }

    fun resumeWorkout() {
        // Contagem de reps só volta a rodar em beginActiveSet() após o countdown
        _workoutState.update { it.copy(isPaused = false) }
    }

    fun adjustRestTarget(currentDefault: Int, deltaSeconds: Int) {
        _workoutState.update { state ->
            val base = state.customRestTargetSeconds ?: currentDefault
            val updated = (base + deltaSeconds).coerceIn(15, 300)
            state.copy(customRestTargetSeconds = updated)
        }
    }

    fun getElapsedRestSeconds(): Int {
        if (restStartTime <= 0L) return 90
        return ((System.currentTimeMillis() - restStartTime) / 1000L).toInt().coerceAtLeast(0)
    }

    fun updateGpsTrack(pointsJson: String, avgSpeed: Float) {
        // Reservado para persistência futura da trilha GPS
    }

    fun logSet(weight: Float, reps: Int, restSeconds: Int = 90) {
        val state = _workoutState.value
        val newSet = WorkoutSet(
            sessionId = 0, // Atualizado ao salvar
            exerciseName = state.exerciseName,
            weightKg = weight,
            reps = reps,
            restSeconds = restSeconds
        )
        _workoutState.update { it.copy(loggedSets = it.loggedSets + newSet) }
        sensorManager.resetReps()
    }

    fun stopAndSaveWorkout(onComplete: () -> Unit) {
        timerJob?.cancel()
        sensorManager.stop()
        sensorManager.resetReps()

        viewModelScope.launch {
            val state = _workoutState.value
            val preservedBirthYear = state.birthYear
            val preservedSensitivity = state.repSensitivity
            if (state.isActive) {
                val endTimestamp = System.currentTimeMillis()
                val startTimestamp = endTimestamp - (state.durationSeconds * 1000)

                val avgHr = if (state.heartRateSamples > 0) state.heartRateSum / state.heartRateSamples else 0
                val totalReps = state.loggedSets.sumOf { it.reps }

                lastSessionDuration = state.durationSeconds
                lastSessionStart = startTimestamp
                lastSessionEnd = endTimestamp
                lastSessionKcal = state.accumulatedKcal.toInt()
                lastSessionAvgHr = avgHr
                lastSessionMaxHr = state.maxHeartRate
                lastSessionTotalReps = totalReps

                val finalSession = WorkoutSession(
                    timestamp = startTimestamp,
                    endTimestamp = endTimestamp,
                    durationSeconds = state.durationSeconds,
                    totalKcal = state.accumulatedKcal.toInt(),
                    bodyPart = state.bodyPart,
                    avgHeartRate = avgHr,
                    maxHeartRate = state.maxHeartRate,
                    totalReps = totalReps
                )

                repository.saveSession(finalSession, state.loggedSets)
                repository.preferencesRepository.saveActiveWorkoutState(inProgress = false)
            }

            _workoutState.update {
                ActiveWorkoutState(
                    birthYear = preservedBirthYear,
                    repSensitivity = preservedSensitivity
                )
            }
            onComplete()
        }
    }

    suspend fun syncUnsyncedSessions(): Int {
        return repository.syncUnsyncedSessions()
    }

    suspend fun getLastWeightForExercise(exerciseName: String): Float {
        val currentSet = _workoutState.value.loggedSets.lastOrNull { it.exerciseName == exerciseName }
        if (currentSet != null) {
            return currentSet.weightKg
        }
        return repository.getLastWeightForExercise(exerciseName)
    }

    suspend fun getLastSetsForExercise(exerciseName: String): List<WorkoutSet> {
        return repository.getLastSetsForExercise(exerciseName)
    }

    suspend fun shouldSuggestOverload(exerciseName: String): Boolean {
        return try {
            val lastSets = repository.getLastSetsForExercise(exerciseName)
            lastSets.any { it.reps >= 10 }
        } catch (_: Exception) {
            false
        }
    }

    suspend fun isLastSetPersonalRecord(): Boolean {
        val lastSet = _workoutState.value.loggedSets.lastOrNull() ?: return false
        val pr = repository.getPersonalRecordForExercise(lastSet.exerciseName) ?: return true
        return lastSet.weightKg > pr.weightKg || (lastSet.weightKg == pr.weightKg && lastSet.reps > pr.reps)
    }

    suspend fun wasTrainedThisWeek(exerciseName: String): Boolean {
        return try {
            val calendar = Calendar.getInstance()
            calendar.set(Calendar.DAY_OF_WEEK, calendar.firstDayOfWeek)
            calendar.set(Calendar.HOUR_OF_DAY, 0)
            calendar.set(Calendar.MINUTE, 0)
            calendar.set(Calendar.SECOND, 0)
            calendar.set(Calendar.MILLISECOND, 0)
            val startOfWeek = calendar.timeInMillis
            repository.hasTrainedExerciseSince(exerciseName, startOfWeek)
        } catch (_: Exception) {
            false
        }
    }

    private fun getStartOfTodayTimestamp(): Long {
        val calendar = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return calendar.timeInMillis
    }

    suspend fun getPersonalRecord(exerciseName: String): PersonalRecordTuple? {
        return repository.getPersonalRecordForExercise(exerciseName)
    }

    fun adjustAutoReps(delta: Int) {
        sensorManager.adjustReps(delta)
    }

    suspend fun getTodayTotalDurationSeconds(): Long {
        val startOfToday = getStartOfTodayTimestamp()
        return repository.getTotalDurationSince(startOfToday)
    }

    suspend fun getWeekStats(): WeekStats {
        val cal = Calendar.getInstance().apply {
            set(Calendar.DAY_OF_WEEK, firstDayOfWeek)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val sessions = repository.getSessionsSince(cal.timeInMillis)
        val hrValues = sessions.mapNotNull { s ->
            if (s.avgHeartRate > 0) s.avgHeartRate else null
        }
        return WeekStats(
            sessions = sessions.size,
            totalSeconds = sessions.sumOf { it.durationSeconds },
            totalKcal = sessions.sumOf { it.totalKcal },
            totalReps = sessions.sumOf { it.totalReps },
            avgHeartRate = if (hrValues.isNotEmpty()) hrValues.average().toInt() else 0,
            maxHeartRate = sessions.maxOfOrNull { it.maxHeartRate } ?: 0
        )
    }

    override fun onCleared() {
        sensorManager.stop()
        super.onCleared()
    }
}

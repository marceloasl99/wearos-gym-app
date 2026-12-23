package com.jmcaamanog.gymnemo.presentation

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.rotary.onRotaryScrollEvent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.viewmodel.compose.viewModel
import com.jmcaamanog.gymnemo.viewmodel.Phase
import com.jmcaamanog.gymnemo.viewmodel.TrainingState
import com.jmcaamanog.gymnemo.viewmodel.TrainingViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** No Android 16+ o sensor de batimento exige a permissão de saúde, não mais BODY_SENSORS. */
private val HEART_PERMISSION =
    if (Build.VERSION.SDK_INT >= 36) "android.permission.health.READ_HEART_RATE"
    else Manifest.permission.BODY_SENSORS

/** A tela fica ligada no descanso até este tempo depois da meta, e então pode apagar. */
private const val REST_SCREEN_EXTRA_S = 60

private const val CENTER = 1

class WorkoutActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                WorkoutApp()
            }
        }
    }
}

@Composable
fun WorkoutApp(vm: TrainingViewModel = viewModel()) {
    val state by vm.state.collectAsState()
    val bpm by vm.heartRate.collectAsState()
    val view = LocalView.current
    val context = LocalContext.current

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> vm.startWorkout(withHeartRate = granted) }

    // Com a tela apagada o relógio suspende o app: o sensor para e a vibração da meta pode falhar
    val keepOn = !state.paused && when (state.phase) {
        Phase.SET -> true
        Phase.REST -> state.restSeconds < state.restTargetSeconds + REST_SCREEN_EXTRA_S
        else -> false
    }
    LaunchedEffect(keepOn) { view.keepScreenOn = keepOn }

    RoundScreen {
        when (state.phase) {
            Phase.IDLE -> IdleScreen(onStart = {
                val granted = ContextCompat.checkSelfPermission(context, HEART_PERMISSION) ==
                    PackageManager.PERMISSION_GRANTED
                if (granted) vm.startWorkout(withHeartRate = true)
                else permissionLauncher.launch(HEART_PERMISSION)
            })
            Phase.SUMMARY -> {
                BackHandler { vm.closeSummary() }
                SetsPage(state, title = "TREINO CONCLUÍDO", active = true, onClose = { vm.closeSummary() })
            }
            else -> WorkoutPages(state, bpm, vm)
        }
    }
}

/**
 * Navegação do treino, sempre a partir da tela central:
 * arrastar para a direita = saúde, para baixo = séries, para a esquerda = opções, para cima = tempos.
 */
@Composable
private fun WorkoutPages(state: TrainingState, bpm: Int, vm: TrainingViewModel) {
    val horizontal = rememberPagerState(initialPage = CENTER) { 3 }
    val vertical = rememberPagerState(initialPage = CENTER) { 3 }
    val scope = rememberCoroutineScope()
    val activity = LocalContext.current as? Activity

    fun goToCenter() {
        scope.launch { vertical.scrollToPage(CENTER) }
        scope.launch { horizontal.animateScrollToPage(CENTER) }
    }

    // Voltar nunca encerra o treino: vai para a tela central ou só minimiza o app
    BackHandler {
        if (horizontal.currentPage != CENTER) goToCenter()
        else if (vertical.currentPage != CENTER) scope.launch { vertical.animateScrollToPage(CENTER) }
        else activity?.moveTaskToBack(true)
    }

    HorizontalPager(state = horizontal, modifier = Modifier.fillMaxSize()) { column ->
        when (column) {
            0 -> HealthPage(state, bpm)
            2 -> OptionsPage(
                state = state,
                onRestart = { vm.restartSet(); goToCenter() },
                onBackToSet = { vm.resumePreviousSet(); goToCenter() },
                onNewExercise = { vm.toggleNewExercise() },
                onToggleAuto = { vm.toggleAutoStart() },
                onStop = { vm.finishWorkout() }
            )
            else -> VerticalPager(state = vertical, modifier = Modifier.fillMaxSize()) { row ->
                when (row) {
                    0 -> SetsPage(
                        state,
                        title = "SÉRIES",
                        active = horizontal.currentPage == CENTER && vertical.currentPage == 0
                    )
                    2 -> TimesPage(state, onTarget = { vm.adjustRestTarget(it) })
                    else -> if (state.phase == Phase.REST) {
                        RestPage(
                            state = state,
                            bpm = bpm,
                            onPause = { vm.togglePause() },
                            onNext = { vm.nextSet() },
                            onNewExercise = { vm.toggleNewExercise() }
                        )
                    } else {
                        SetPage(
                            state = state,
                            bpm = bpm,
                            onAdjust = { vm.adjustReps(it) },
                            onPause = { vm.togglePause() },
                            onEndSet = { vm.endSet() }
                        )
                    }
                }
            }
        }
    }
}

private fun bpmLabel(bpm: Int) = if (bpm > 0) "♥ $bpm" else "♥ --"

// ---------------------------------------------------------------- telas centrais

@Composable
private fun IdleScreen(onStart: () -> Unit) {
    Box(Modifier.fillMaxSize()) {
        At(y = 38, h = 18) { Label("GYM CONTROL", 13, Gray) }
        At(y = 70, h = 60) {
            Pill("INICIAR TREINO", 184, 60, onStart, background = Green, color = Color.Black, fontSize = 18)
        }
        At(y = 142, h = 14) { Label("No treino, arraste:", 11, Gray, bold = false) }
        At(y = 158, h = 14) { Label("→ saúde     ← opções", 11, Color.White) }
        At(y = 174, h = 14) { Label("↓ séries     ↑ tempos", 11, Color.White) }
    }
}

@Composable
private fun SetPage(
    state: TrainingState,
    bpm: Int,
    onAdjust: (Int) -> Unit,
    onPause: () -> Unit,
    onEndSet: () -> Unit
) {
    Box(Modifier.fillMaxSize()) {
        EdgeHints()
        At(y = 20, h = 16) { Label("EX ${state.exercise} · SÉRIE ${state.setNumber}", 13, Gray) }
        At(y = 38, h = 18) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Label(
                    if (state.paused) "PAUSADO" else formatTime(state.setSeconds),
                    14,
                    if (state.paused) Amber else Color.White
                )
                Label(bpmLabel(bpm), 14, Red)
            }
        }
        At(y = 58, h = 66, w = 190) {
            Box(Modifier.align(Alignment.CenterStart)) {
                Pill("−", 44, 44, { onAdjust(-1) }, fontSize = 22)
            }
            Label("${state.reps}", 60, if (state.paused) Amber else Green)
            Box(Modifier.align(Alignment.CenterEnd)) {
                Pill("+", 44, 44, { onAdjust(1) }, fontSize = 22)
            }
        }
        At(y = 130, h = 46) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                PauseButton(state.paused, 46, onPause)
                Pill("FIM DA SÉRIE", 126, 46, onEndSet, background = Green, color = Color.Black, fontSize = 14)
            }
        }
        At(y = 182, h = 14) { Label(recentReps(state), 11, Gray) }
    }
}

@Composable
private fun RestPage(
    state: TrainingState,
    bpm: Int,
    onPause: () -> Unit,
    onNext: () -> Unit,
    onNewExercise: () -> Unit
) {
    val reached = state.restSeconds >= state.restTargetSeconds
    val accent = when {
        state.paused -> Amber
        reached -> Green
        else -> Color.White
    }
    Box(Modifier.fillMaxSize()) {
        ProgressRing(state.restSeconds / state.restTargetSeconds.toFloat(), if (state.paused) Amber else Green)
        EdgeHints()
        At(y = 20, h = 16) { Label(if (state.paused) "PAUSADO" else "DESCANSO", 12, if (state.paused) Amber else Gray) }
        At(y = 34, h = 50) { Label(formatTime(state.restSeconds), 44, accent) }
        At(y = 84, h = 16) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Label("Série ${state.setNumber}: ${state.history.lastOrNull()?.reps ?: 0} reps", 12)
                Label(bpmLabel(bpm), 12, Red)
            }
        }
        At(y = 106, h = 46) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                PauseButton(state.paused, 46, onPause)
                Pill("PRÓXIMA SÉRIE", 130, 46, onNext, background = Green, color = Color.Black, fontSize = 13)
            }
        }
        At(y = 158, h = 32) {
            val marked = state.nextIsNewExercise
            Pill(
                if (marked) "✓ EXERCÍCIO ${state.exercise + 1}" else "NOVO EXERCÍCIO",
                132, 32, onNewExercise,
                background = if (marked) Color.White else Dark,
                color = if (marked) Color.Black else Color.White,
                fontSize = 11
            )
        }
        At(y = 193, h = 13) { Label("meta ${formatTime(state.restTargetSeconds)}", 10, Gray) }
    }
}

/** Reps das séries já feitas no exercício atual, ex.: "12 · 10 · 9". */
private fun recentReps(state: TrainingState): String =
    state.history.filter { it.exercise == state.exercise }.takeLast(4).joinToString(" · ") { "${it.reps}" }

// ---------------------------------------------------------------- telas laterais

/** Arrastar para a direita. */
@Composable
private fun HealthPage(state: TrainingState, bpm: Int) {
    val health = state.health
    Box(Modifier.fillMaxSize()) {
        At(y = 16, h = 16) { Label("SAÚDE", 12, Gray) }
        At(y = 32, h = 46) { Label(bpmLabel(bpm), 40, Red) }
        At(y = 78, h = 14) { Label("bpm agora", 11, Gray, bold = false) }
        At(y = 98, h = 34, w = 174) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Metric("MÍN", health.minBpm)
                Metric("MÉDIA", health.avgBpm)
                Metric("MÁX", health.maxBpm)
            }
        }
        At(y = 138, h = 32) { HeartChart(health.recent, Modifier.size(156.dp, 30.dp)) }
        At(y = 176, h = 14) { Label("Recuperação", 11, Gray, bold = false) }
        At(y = 190, h = 16) {
            val drop = health.recoveryBpm
            Label(
                when {
                    drop == null -> "--"
                    drop >= 0 -> "−$drop bpm"
                    else -> "+${-drop} bpm"
                },
                13
            )
        }
    }
}

@Composable
private fun Metric(name: String, value: Int) {
    Column(Modifier.width(58.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Label(if (value > 0) "$value" else "--", 17)
        Label(name, 10, Gray)
    }
}

/** Arrastar para cima. */
@Composable
private fun TimesPage(state: TrainingState, onTarget: (Int) -> Unit) {
    Box(Modifier.fillMaxSize()) {
        At(y = 16, h = 16) { Label("TEMPO DE TREINO", 12, Gray) }
        At(y = 32, h = 42) { Label(formatTime(state.workoutSeconds), 36) }
        At(y = 80, h = 18, w = 170) { TimeRow("Em série", state.activeSeconds) }
        At(y = 100, h = 18, w = 170) { TimeRow("Em descanso", state.totalRestSeconds) }
        At(y = 120, h = 18, w = 170) { TimeRow("Descanso médio", state.avgRestSeconds) }
        At(y = 146, h = 14) { Label("Meta de descanso", 11, Gray, bold = false) }
        At(y = 162, h = 36) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Pill("−", 36, 36, { onTarget(-15) }, fontSize = 18)
                Label(formatTime(state.restTargetSeconds), 16, Green)
                Pill("+", 36, 36, { onTarget(15) }, fontSize = 18)
            }
        }
    }
}

@Composable
private fun TimeRow(name: String, seconds: Int) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Label(name, 13, Gray, bold = false)
        Label(formatTime(seconds), 13)
    }
}

/** Arrastar para a esquerda. */
@Composable
private fun OptionsPage(
    state: TrainingState,
    onRestart: () -> Unit,
    onBackToSet: () -> Unit,
    onNewExercise: () -> Unit,
    onToggleAuto: () -> Unit,
    onStop: () -> Unit
) {
    Box(Modifier.fillMaxSize()) {
        At(y = 16, h = 16) { Label("OPÇÕES", 12, Gray) }
        At(y = 36, h = 36) {
            if (state.phase == Phase.REST) Pill("VOLTAR À SÉRIE", 146, 36, onBackToSet)
            else Pill("REINICIAR SÉRIE", 146, 36, onRestart)
        }
        At(y = 77, h = 36) {
            val marked = state.nextIsNewExercise
            Pill(
                if (marked) "✓ PRÓXIMA: EXERCÍCIO ${state.exercise + 1}" else "PRÓXIMA: NOVO EXERCÍCIO",
                186, 36, onNewExercise,
                background = if (marked) Color.White else Dark,
                color = if (marked) Color.Black else Color.White,
                fontSize = 11
            )
        }
        At(y = 118, h = 36) {
            Pill(
                "AUTO-INÍCIO: ${if (state.autoStartNext) "SIM" else "NÃO"}",
                180, 36, onToggleAuto,
                color = if (state.autoStartNext) Green else Color.White
            )
        }
        At(y = 159, h = 36) { StopButton(onStop) }
    }
}

/** Encerrar treino em dois toques, para não encerrar sem querer. */
@Composable
private fun StopButton(onConfirm: () -> Unit) {
    var confirming by remember { mutableStateOf(false) }
    LaunchedEffect(confirming) {
        if (confirming) {
            delay(3000)
            confirming = false
        }
    }
    Pill(
        if (confirming) "CONFIRMAR?" else "ENCERRAR TREINO",
        134, 36,
        onClick = {
            if (confirming) {
                onConfirm()
            } else {
                confirming = true
            }
        },
        background = if (confirming) Red else Dark,
        color = if (confirming) Color.White else Red,
        fontSize = 11
    )
}

/** Arrastar para baixo: séries por exercício. Também é o resumo do treino quando [onClose] existe. */
@Composable
private fun SetsPage(state: TrainingState, title: String, active: Boolean, onClose: (() -> Unit)? = null) {
    val scroll = rememberScrollState()
    val focus = remember { FocusRequester() }
    val scope = rememberCoroutineScope()
    // A coroa / bezel só rola a lista quando esta tela está visível
    LaunchedEffect(active) { if (active) focus.requestFocus() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .onRotaryScrollEvent {
                scope.launch { scroll.scrollBy(it.verticalScrollPixels) }
                true
            }
            .focusRequester(focus)
            .focusable()
            .verticalScroll(scroll)
            .padding(top = 20.dp, bottom = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Label(title, 12, Gray)
        Spacer(Modifier.height(6.dp))
        Row(Modifier.width(170.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Total("EXERC.", state.exerciseCount)
            Total("SÉRIES", state.history.size)
            Total("REPS", state.totalReps)
        }
        if (onClose != null) {
            Spacer(Modifier.height(8.dp))
            Label("Tempo ${formatTime(state.workoutSeconds)}", 13)
            if (state.health.avgBpm > 0) {
                Label("♥ média ${state.health.avgBpm} · máx ${state.health.maxBpm}", 12, Red)
            }
            Spacer(Modifier.height(8.dp))
            Pill("FECHAR", 130, 38, onClose, background = Green, color = Color.Black, fontSize = 14)
        }
        if (state.history.isEmpty()) {
            Spacer(Modifier.height(24.dp))
            Label("Nenhuma série concluída", 12, Gray, bold = false)
        }
        state.history.groupBy { it.exercise }.forEach { (exercise, sets) ->
            Spacer(Modifier.height(12.dp))
            Label("EXERCÍCIO $exercise", 12, Green)
            sets.forEach { set ->
                Spacer(Modifier.height(5.dp))
                Label("${set.number}ª  ${set.reps} reps  ${formatTime(set.durationSeconds)}", 14)
                val extras = listOfNotNull(
                    if (set.avgBpm > 0) "♥ ${set.avgBpm}" else null,
                    set.restSeconds?.let { "descanso ${formatTime(it)}" }
                )
                if (extras.isNotEmpty()) Label(extras.joinToString(" · "), 11, Gray, bold = false)
            }
        }
    }
}

@Composable
private fun Total(name: String, value: Int) {
    Column(Modifier.width(56.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Label("$value", 22)
        Label(name, 10, Gray)
    }
}

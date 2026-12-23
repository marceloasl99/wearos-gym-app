package com.jmcaamanog.gymnemo.presentation

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.jmcaamanog.gymnemo.viewmodel.Phase
import com.jmcaamanog.gymnemo.viewmodel.SetRecord
import com.jmcaamanog.gymnemo.viewmodel.TrainingState
import com.jmcaamanog.gymnemo.viewmodel.TrainingViewModel
import kotlinx.coroutines.delay

private val GreenAccent = Color(0xFF39FF14)
private val GrayText = Color(0xFF9AA0A6)
private val HeartRed = Color(0xFFFF2D55)
private val Amber = Color(0xFFFFC107)
private val DarkButton = Color(0xFF2A2D33)

class WorkoutActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                WorkoutScreen()
            }
        }
    }
}

@Composable
fun WorkoutScreen(vm: TrainingViewModel = viewModel()) {
    val state by vm.state.collectAsState()
    val bpm by vm.heartRate.collectAsState()
    val view = LocalView.current
    val context = LocalContext.current

    // Ao conceder a permissão de sensores, o treino começa já com a frequência cardíaca
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> vm.startWorkout(withHeartRate = granted) }

    // Mantém a tela ligada só durante a série em andamento
    LaunchedEffect(state.phase, state.paused) {
        view.keepScreenOn = state.phase == Phase.SET && !state.paused
    }

    // Botão voltar fecha o histórico
    BackHandler(enabled = state.showHistory && state.phase != Phase.SUMMARY) {
        vm.setShowHistory(false)
    }

    Box(
        modifier = Modifier.fillMaxSize().background(Color.Black),
        contentAlignment = Alignment.Center
    ) {
        when {
            state.phase == Phase.IDLE -> IdleContent(
                autoStart = state.autoStartNext,
                onToggleAuto = { vm.toggleAutoStart() },
                onStart = {
                    val granted = ContextCompat.checkSelfPermission(
                        context, Manifest.permission.BODY_SENSORS
                    ) == PackageManager.PERMISSION_GRANTED
                    if (granted) vm.startWorkout(withHeartRate = true)
                    else permissionLauncher.launch(Manifest.permission.BODY_SENSORS)
                }
            )
            state.phase == Phase.SUMMARY -> HistoryContent(
                title = "TREINO CONCLUÍDO",
                state = state,
                buttonText = "FECHAR",
                onButton = { vm.closeSummary() }
            )
            state.showHistory -> HistoryContent(
                title = "HISTÓRICO",
                state = state,
                buttonText = "VOLTAR",
                onButton = { vm.setShowHistory(false) }
            )
            state.phase == Phase.SET -> SetContent(
                state = state,
                bpm = bpm,
                onMinus = { vm.adjustReps(-1) },
                onPlus = { vm.adjustReps(+1) },
                onPause = { vm.togglePause() },
                onRestart = { vm.restartSet() },
                onEndSet = { vm.endSet() },
                onHistory = { vm.setShowHistory(true) },
                onStop = { vm.finishWorkout() }
            )
            state.phase == Phase.REST -> RestContent(
                state = state,
                bpm = bpm,
                onPause = { vm.togglePause() },
                onBackToSet = { vm.resumePreviousSet() },
                onNext = { vm.nextSet() },
                onTarget = { vm.adjustRestTarget(it) },
                onToggleAuto = { vm.toggleAutoStart() },
                onHistory = { vm.setShowHistory(true) },
                onStop = { vm.finishWorkout() }
            )
        }
    }
}

// ---------------------------------------------------------------- componentes

@Composable
private fun greenButtonColors() = ButtonDefaults.buttonColors(
    containerColor = GreenAccent,
    contentColor = Color.Black
)

@Composable
private fun darkButtonColors() = ButtonDefaults.buttonColors(
    containerColor = DarkButton,
    contentColor = Color.White
)

@Composable
private fun MiniButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    green: Boolean = false,
    height: Dp = 34.dp
) {
    Button(
        onClick = onClick,
        modifier = modifier.height(height),
        colors = if (green) greenButtonColors() else darkButtonColors(),
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
    ) {
        Text(text, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
private fun RoundButton(text: String, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = Modifier.size(34.dp),
        shape = CircleShape,
        colors = darkButtonColors(),
        contentPadding = PaddingValues(0.dp)
    ) {
        Text(text, fontSize = 18.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun ScreenColumn(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 22.dp, vertical = 26.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        content()
    }
}

@Composable
private fun BpmText(bpm: Int) {
    Text(
        if (bpm > 0) "♥ $bpm BPM" else "♥ -- BPM",
        color = HeartRed,
        fontSize = 14.sp,
        fontWeight = FontWeight.Bold
    )
}

/** Faixa pequena com as reps das últimas séries. Toque abre o histórico completo. */
@Composable
private fun HistoryStrip(history: List<SetRecord>, onClick: () -> Unit) {
    if (history.isEmpty()) return
    val text = history.takeLast(5).joinToString(" · ") { "${it.reps}" }
    Text(
        "Hist: $text  ›",
        color = GrayText,
        fontSize = 12.sp,
        maxLines = 1,
        modifier = Modifier.clickable(onClick = onClick).padding(vertical = 2.dp)
    )
}

/** "Encerrar treino" com confirmação em dois toques (evita encerrar sem querer). */
@Composable
private fun StopButton(onConfirm: () -> Unit) {
    var confirming by remember { mutableStateOf(false) }
    LaunchedEffect(confirming) {
        if (confirming) {
            delay(3000)
            confirming = false
        }
    }
    TextButton(onClick = {
        if (confirming) {
            onConfirm()
        } else {
            confirming = true
        }
    }) {
        Text(
            if (confirming) "Toque para confirmar" else "Encerrar treino",
            color = if (confirming) HeartRed else GrayText,
            fontSize = 12.sp
        )
    }
}

// ---------------------------------------------------------------- telas

@Composable
private fun IdleContent(autoStart: Boolean, onToggleAuto: () -> Unit, onStart: () -> Unit) {
    ScreenColumn {
        Text("GYM", color = GrayText, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(12.dp))
        Button(
            onClick = onStart,
            modifier = Modifier.fillMaxWidth().height(56.dp),
            colors = greenButtonColors()
        ) {
            Text("INICIAR TREINO", fontWeight = FontWeight.Bold, fontSize = 16.sp)
        }
        TextButton(onClick = onToggleAuto) {
            Text(
                "Auto-início da série: ${if (autoStart) "LIGADO" else "DESLIGADO"}",
                color = if (autoStart) GreenAccent else GrayText,
                fontSize = 11.sp,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun SetContent(
    state: TrainingState,
    bpm: Int,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
    onPause: () -> Unit,
    onRestart: () -> Unit,
    onEndSet: () -> Unit,
    onHistory: () -> Unit,
    onStop: () -> Unit
) {
    ScreenColumn {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("SÉRIE ${state.setNumber}", color = GrayText, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.width(8.dp))
            Text(
                if (state.paused) "PAUSADO" else formatTime(state.setSeconds),
                color = if (state.paused) Amber else GrayText,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            RoundButton("−", onMinus)
            Text(
                "${state.reps}",
                color = if (state.paused) Amber else GreenAccent,
                fontSize = 56.sp,
                fontWeight = FontWeight.Bold
            )
            RoundButton("+", onPlus)
        }
        BpmText(bpm)
        HistoryStrip(state.history, onHistory)
        Spacer(Modifier.height(4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            MiniButton(
                if (state.paused) "RETOMAR" else "PAUSA",
                onPause,
                Modifier.weight(1f)
            )
            MiniButton("REINICIAR", onRestart, Modifier.weight(1f))
        }
        Spacer(Modifier.height(6.dp))
        MiniButton("ENCERRAR SÉRIE", onEndSet, Modifier.fillMaxWidth(), green = true, height = 40.dp)
        StopButton(onStop)
    }
}

@Composable
private fun RestContent(
    state: TrainingState,
    bpm: Int,
    onPause: () -> Unit,
    onBackToSet: () -> Unit,
    onNext: () -> Unit,
    onTarget: (Int) -> Unit,
    onToggleAuto: () -> Unit,
    onHistory: () -> Unit,
    onStop: () -> Unit
) {
    val last = state.history.lastOrNull()
    val reached = state.restSeconds >= state.restTargetSeconds
    ScreenColumn {
        Text(
            if (state.paused) "DESCANSO · PAUSADO" else "DESCANSO",
            color = if (state.paused) Amber else GrayText,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            formatTime(state.restSeconds),
            color = if (reached) GreenAccent else Color.White,
            fontSize = 48.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(4.dp))
        // Ações principais logo abaixo do cronômetro: pular o descanso ou pausar
        MiniButton("PULAR DESCANSO  ▶", onNext, Modifier.fillMaxWidth(), green = true, height = 42.dp)
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            MiniButton(if (state.paused) "RETOMAR" else "PAUSA", onPause, Modifier.weight(1f))
            MiniButton("VOLTAR À SÉRIE", onBackToSet, Modifier.weight(1.4f))
        }
        Spacer(Modifier.height(4.dp))
        if (last != null) {
            Text(
                "Série ${last.number}: ${last.reps} reps",
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
        }
        BpmText(bpm)
        HistoryStrip(state.history, onHistory)
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { onTarget(-15) }, contentPadding = PaddingValues(horizontal = 6.dp)) {
                Text("−15s", color = GrayText, fontSize = 11.sp)
            }
            Text("meta ${formatTime(state.restTargetSeconds)}", color = GrayText, fontSize = 12.sp)
            TextButton(onClick = { onTarget(15) }, contentPadding = PaddingValues(horizontal = 6.dp)) {
                Text("+15s", color = GrayText, fontSize = 11.sp)
            }
        }
        TextButton(onClick = onToggleAuto) {
            Text(
                "Auto-início: ${if (state.autoStartNext) "LIGADO" else "DESLIGADO"}",
                color = if (state.autoStartNext) GreenAccent else GrayText,
                fontSize = 11.sp
            )
        }
        StopButton(onStop)
    }
}

@Composable
private fun HistoryContent(title: String, state: TrainingState, buttonText: String, onButton: () -> Unit) {
    val sets = state.history
    ScreenColumn {
        Text(title, color = GrayText, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(2.dp))
        Text(
            "${sets.size} séries · ${state.totalReps} reps",
            color = GreenAccent,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold
        )
        if (state.workoutSeconds > 0) {
            Text("Tempo total ${formatTime(state.workoutSeconds)}", color = GrayText, fontSize = 12.sp)
        }
        Spacer(Modifier.height(6.dp))
        if (sets.isEmpty()) {
            Text("Nenhuma série concluída", color = GrayText, fontSize = 12.sp)
        }
        sets.forEach { set ->
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(vertical = 3.dp)
            ) {
                Text(
                    "${set.number} · ${set.reps} reps · ${formatTime(set.durationSeconds)}",
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
                val extras = buildList {
                    if (set.avgBpm > 0) add("♥ ${set.avgBpm}")
                    set.restSeconds?.let { add("desc ${formatTime(it)}") }
                }
                if (extras.isNotEmpty()) {
                    Text(extras.joinToString(" · "), color = GrayText, fontSize = 11.sp)
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        MiniButton(buttonText, onButton, Modifier.fillMaxWidth(), green = true, height = 40.dp)
    }
}

private fun formatTime(totalSeconds: Int): String {
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return "%02d:%02d".format(minutes, seconds)
}

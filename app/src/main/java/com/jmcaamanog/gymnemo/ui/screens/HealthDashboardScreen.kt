package com.jmcaamanog.gymnemo.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.rotary.onRotaryScrollEvent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.Text
import com.jmcaamanog.gymnemo.util.WatchHaptics
import com.jmcaamanog.gymnemo.viewmodel.WeekStats
import com.jmcaamanog.gymnemo.viewmodel.WorkoutViewModel
import kotlinx.coroutines.launch

@Composable
fun HealthDashboardScreen(viewModel: WorkoutViewModel) {
    val state by viewModel.workoutState.collectAsState()
    val context = LocalContext.current
    val scrollState = rememberScrollState()
    val focusRequester = remember { FocusRequester() }
    val coroutineScope = rememberCoroutineScope()

    // Liga o sensor de FC enquanto a tela de Saúde estiver aberta
    DisposableEffect(Unit) {
        viewModel.startHealthMonitor()
        onDispose {
            viewModel.stopHealthMonitor()
        }
    }

    LaunchedEffect(Unit) {
        try {
            focusRequester.requestFocus()
        } catch (_: Exception) {
        }
    }

    val todaySeconds by produceState(initialValue = 0L) {
        value = viewModel.getTodayTotalDurationSeconds()
    }
    val weekStats by produceState(initialValue = WeekStats()) {
        value = viewModel.getWeekStats()
    }

    val todayMin = todaySeconds / 60
    val todaySec = todaySeconds % 60
    val todayStr = if (todaySeconds >= 3600) {
        String.format("%d:%02d:%02d", todaySeconds / 3600, (todaySeconds % 3600) / 60, todaySec)
    } else {
        String.format("%d:%02d", todayMin, todaySec)
    }
    val weekMin = weekStats.totalSeconds / 60
    val hrZone = viewModel.getHrZone(state.heartRateBpm)

    ScreenScaffold(timeText = {}) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxSize()
                    .focusRequester(focusRequester)
                    .focusable()
                    .onRotaryScrollEvent { event ->
                        coroutineScope.launch {
                            scrollState.scrollBy(event.verticalScrollPixels)
                        }
                        true
                    }
                    .verticalScroll(scrollState)
                    .padding(start = 22.dp, end = 22.dp, top = 22.dp, bottom = 28.dp)
            ) {
                Text(
                    text = "SAÚDE",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Black,
                    color = Color(0xFF00E5FF),
                    fontSize = 15.sp
                )

                Spacer(modifier = Modifier.height(6.dp))

                // --- Hoje ---
                SectionTitle("HOJE")
                StatRow("TEMPO", todayStr, Color.White)
                if (state.isActive) {
                    val dayElapsed = state.dayElapsedSeconds
                    StatRow(
                        "EM CURSO",
                        String.format("%d:%02d", dayElapsed / 60, dayElapsed % 60),
                        Color(0xFF39FF14)
                    )
                }
                StatRow(
                    "FC ATUAL",
                    if (state.heartRateBpm > 0) "${state.heartRateBpm} bpm" else "--",
                    hrZone?.let { Color(it.colorHex) } ?: Color(0xFFFF007F)
                )
                if (hrZone != null) {
                    Spacer(modifier = Modifier.height(3.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(hrZone.colorHex).copy(alpha = 0.18f))
                            .border(1.dp, Color(hrZone.colorHex).copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = "ZONA FC: Z${hrZone.zone} • ${hrZone.name} • ${hrZone.percent}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(hrZone.colorHex),
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // --- Semana ---
                SectionTitle("SEMANA")
                StatRow("SESSÕES", "${weekStats.sessions}", Color.White)
                StatRow("TEMPO", "${weekMin}m", Color.White)
                StatRow("KCAL", "${weekStats.totalKcal}", Color(0xFFFFEB3B))
                StatRow("REPS", "${weekStats.totalReps}", Color(0xFF00E5FF))
                if (weekStats.avgHeartRate > 0) {
                    StatRow("FC MÉDIA", "${weekStats.avgHeartRate} bpm", Color(0xFFFF007F))
                    StatRow("FC MÁX", "${weekStats.maxHeartRate} bpm", Color(0xFFFF007F))
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Ajuste rápido de sensibilidade do contador de reps
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF1C2026))
                        .border(1.dp, Color(0xFF00E5FF).copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                        .clickable {
                            WatchHaptics.tick(context)
                            viewModel.cycleRepSensitivity()
                        }
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = "SENSOR REPS: ${state.repSensitivity.label}",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF00E5FF),
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.sp
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = Color.Gray,
        fontWeight = FontWeight.Bold,
        fontSize = 9.sp
    )
    Spacer(modifier = Modifier.height(2.dp))
}

@Composable
private fun StatRow(
    label: String,
    value: String,
    valueColor: Color,
    fontSize: androidx.compose.ui.unit.TextUnit = 12.sp
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 1.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.Gray,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            color = valueColor,
            fontWeight = FontWeight.ExtraBold,
            fontSize = fontSize,
            textAlign = TextAlign.End,
            modifier = Modifier.width(88.dp)
        )
    }
}

package com.jmcaamanog.gymnemo.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.Text
import com.jmcaamanog.gymnemo.viewmodel.WeekStats
import com.jmcaamanog.gymnemo.viewmodel.WorkoutViewModel
import java.util.Calendar

@Composable
fun HealthDashboardScreen(viewModel: WorkoutViewModel) {
    val state by viewModel.workoutState.collectAsState()

    val todaySeconds by produceState(initialValue = 0L) {
        value = viewModel.getTodayTotalDurationSeconds()
    }
    val weekStats by produceState(initialValue = WeekStats()) {
        value = viewModel.getWeekStats()
    }

    val todayMin = todaySeconds / 60
    val todaySec = todaySeconds % 60
    val todayStr = if (todaySeconds >= 3600)
        String.format("%d:%02d:%02d", todaySeconds / 3600, (todaySeconds % 3600) / 60, todaySec)
    else
        String.format("%d:%02d", todayMin, todaySec)
    val weekMin = weekStats.totalSeconds / 60

    // FC máxima estimada (Tanaka): 208 - 0.7 * edad
    val age = Calendar.getInstance().get(Calendar.YEAR) - state.birthYear
    val maxHrEstimate = (208 - 0.7 * age).toInt().coerceAtLeast(100)
    val hrZone = if (state.heartRateBpm > 0 && maxHrEstimate > 0)
        (state.heartRateBpm * 100 / maxHrEstimate).coerceIn(0, 100) else 0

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
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            ) {
                Text(
                    text = "SALUD",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Black,
                    color = Color(0xFF00E5FF),
                    fontSize = 14.sp
                )

                Spacer(modifier = Modifier.height(6.dp))

                // --- Hoy ---
                SectionTitle("HOY")
                StatRow("TIEMPO", todayStr, Color.White)
                if (state.isActive) {
                    val dayElapsed = state.dayElapsedSeconds
                    StatRow(
                        "EN CURSO",
                        String.format("%d:%02d", dayElapsed / 60, dayElapsed % 60),
                        Color(0xFF39FF14)
                    )
                }
                StatRow("FC ACTUAL", if (state.heartRateBpm > 0) "${state.heartRateBpm} bpm" else "--", Color(0xFFFF007F))
                if (state.heartRateBpm > 0) {
                    StatRow("ZONA FC", "$hrZone% (max ~$maxHrEstimate)", Color.Gray, fontSize = 8.sp)
                }

                Spacer(modifier = Modifier.height(6.dp))

                // --- Semana ---
                SectionTitle("SEMANA")
                StatRow("SESIONES", "${weekStats.sessions}", Color.White)
                StatRow("TIEMPO", "${weekMin}m", Color.White)
                StatRow("KCAL", "${weekStats.totalKcal}", Color(0xFFFFEB3B))
                StatRow("REPS", "${weekStats.totalReps}", Color(0xFF00E5FF))
                if (weekStats.avgHeartRate > 0) {
                    StatRow("FC MEDIA", "${weekStats.avgHeartRate} bpm", Color(0xFFFF007F))
                    StatRow("FC MAX", "${weekStats.maxHeartRate} bpm", Color(0xFFFF007F))
                }

                Spacer(modifier = Modifier.height(10.dp))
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
        fontSize = 8.sp
    )
    Spacer(modifier = Modifier.height(2.dp))
}

@Composable
private fun StatRow(label: String, value: String, valueColor: Color, fontSize: androidx.compose.ui.unit.TextUnit = 12.sp) {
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
            modifier = Modifier.width(90.dp)
        )
    }
}

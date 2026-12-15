package com.jmcaamanog.gymnemo.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.Text

@Composable
fun WorkoutSetupScreen(
    exerciseName: String,
    initialSets: Int,
    initialReps: Int,
    onConfirm: (sets: Int, reps: Int) -> Unit
) {
    var sets by remember { mutableIntStateOf(initialSets.coerceIn(1, 10)) }
    var reps by remember { mutableIntStateOf(initialReps.coerceIn(1, 50)) }
    val haptic = LocalHapticFeedback.current

    ScreenScaffold(timeText = {}) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.fillMaxSize().padding(10.dp)
            ) {
                Text(
                    text = exerciseName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.Gray,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    fontSize = 12.sp
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Series
                SetupRow(
                    label = "SERIES",
                    value = sets,
                    onMinus = { if (sets > 1) { sets--; haptic.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate) } },
                    onPlus = { if (sets < 10) { sets++; haptic.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate) } }
                )

                Spacer(modifier = Modifier.height(8.dp))

                // Reps
                SetupRow(
                    label = "REPS",
                    value = reps,
                    onMinus = { if (reps > 1) { reps--; haptic.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate) } },
                    onPlus = { if (reps < 50) { reps++; haptic.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate) } }
                )

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = "META: ${sets}x$reps",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF00E5FF),
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp
                )

                Spacer(modifier = Modifier.weight(1f))

                // Botón OK central
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF39FF14))
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            onConfirm(sets, reps)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "OK",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.Black,
                        fontSize = 10.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun SetupRow(
    label: String,
    value: Int,
    onMinus: () -> Unit,
    onPlus: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.Gray,
            fontWeight = FontWeight.Bold,
            fontSize = 9.sp,
            modifier = Modifier.weight(1f)
        )
        StepperButton(text = "-", onClick = onMinus)
        Spacer(modifier = Modifier.size(6.dp))
        Text(
            text = "$value",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Black,
            color = Color.White,
            fontSize = 22.sp,
            modifier = Modifier.width(34.dp),
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.size(6.dp))
        StepperButton(text = "+", onClick = onPlus)
        Spacer(modifier = Modifier.weight(1f))
    }
}

@Composable
private fun StepperButton(text: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(30.dp)
            .clip(CircleShape)
            .background(Color.DarkGray)
            .border(1.dp, Color.Gray.copy(alpha = 0.4f), CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = Color.White,
            fontWeight = FontWeight.Black,
            fontSize = 16.sp
        )
    }
}

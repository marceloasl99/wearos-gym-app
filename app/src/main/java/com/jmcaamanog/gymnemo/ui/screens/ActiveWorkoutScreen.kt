package com.jmcaamanog.gymnemo.ui.screens

import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.ButtonDefaults
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.Text
import com.jmcaamanog.gymnemo.util.WatchHaptics
import com.jmcaamanog.gymnemo.viewmodel.WorkoutViewModel

@Composable
fun ActiveWorkoutScreen(
    viewModel: WorkoutViewModel,
    isAmbientMode: Boolean = false,
    onStopClicked: () -> Unit
) {
    val state by viewModel.workoutState.collectAsState()
    val haptic = LocalHapticFeedback.current
    val context = LocalContext.current

    // Ativa a contagem automática de repetições ao entrar na série ativa
    LaunchedEffect(Unit) {
        viewModel.beginActiveSet()
    }

    // Vibra uma vez ao atingir a meta de repetições da série
    var targetRepCelebrated by remember(state.loggedSets.size) { mutableStateOf(false) }
    LaunchedEffect(state.autoReps, state.targetReps) {
        if (!targetRepCelebrated && state.targetReps > 0 && state.autoReps >= state.targetReps) {
            targetRepCelebrated = true
            WatchHaptics.repTargetReached(context)
        }
    }

    val isOutdoorRun = state.exerciseName == "CORRIDA" || state.exerciseName == "CARRERA"
    val isTreadmillRun = state.exerciseName == "ESTEIRA (GYM)" || state.exerciseName == "CARRERA GYM"
    val isCardio = isOutdoorRun || isTreadmillRun

    val minutes = state.durationSeconds / 60
    val seconds = state.durationSeconds % 60
    val timeString = String.format("%02d:%02d", minutes, seconds)

    // Lógica de localização GPS para corrida externa
    val locationManager = remember { context.getSystemService(Context.LOCATION_SERVICE) as LocationManager }
    var totalDistance by remember { mutableFloatStateOf(0f) }
    var avgSpeed by remember { mutableFloatStateOf(0f) }
    var currentAltitude by remember { mutableDoubleStateOf(0.0) }
    var lastLocation by remember { mutableStateOf<Location?>(null) }
    val routePoints = remember { mutableListOf<String>() }

    val hasLocationPermission = remember {
        ContextCompat.checkSelfPermission(context, android.Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
    }

    if (isOutdoorRun && hasLocationPermission) {
        DisposableEffect(Unit) {
            val locationListener = object : LocationListener {
                override fun onLocationChanged(location: Location) {
                    currentAltitude = location.altitude
                    val lastLoc = lastLocation
                    if (lastLoc != null) {
                        val distance = lastLoc.distanceTo(location)
                        totalDistance += distance
                        val duration = state.durationSeconds
                        if (duration > 0) {
                            avgSpeed = (totalDistance / duration) * 3.6f
                        }
                    }
                    lastLocation = location
                    routePoints.add("${location.latitude},${location.longitude},${location.altitude},${System.currentTimeMillis()}")
                    val pointsJson = "[" + routePoints.joinToString(",") { "\"$it\"" } + "]"
                    viewModel.updateGpsTrack(pointsJson, avgSpeed)
                }

                override fun onStatusChanged(provider: String?, status: Int, extras: android.os.Bundle?) {}
                override fun onProviderEnabled(provider: String) {}
                override fun onProviderDisabled(provider: String) {}
            }
            try {
                val provider = if (locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                    LocationManager.GPS_PROVIDER
                } else {
                    LocationManager.NETWORK_PROVIDER
                }
                locationManager.requestLocationUpdates(
                    provider,
                    2000L,
                    1f,
                    locationListener
                )
            } catch (e: SecurityException) {
                e.printStackTrace()
            }
            onDispose {
                try {
                    locationManager.removeUpdates(locationListener)
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        }
    }

    val stopButtonColor = if (isAmbientMode) Color.DarkGray else Color(0xFFFF2E56)
    val repsReachedTarget = state.targetReps > 0 && state.autoReps >= state.targetReps
    val repColor = if (repsReachedTarget) Color(0xFF39FF14) else Color(0xFF00E5FF)
    val hrZone = viewModel.getHrZone(state.heartRateBpm)

    ScreenScaffold {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Spacer(modifier = Modifier.height(10.dp))

                // 1. Cronômetro da série
                Text(
                    text = timeString,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                    fontSize = 20.sp
                )

                if (!isAmbientMode && state.dayElapsedSeconds > 0) {
                    val dayH = state.dayElapsedSeconds / 3600
                    val dayM = (state.dayElapsedSeconds % 3600) / 60
                    val dayS = state.dayElapsedSeconds % 60
                    Text(
                        text = if (dayH > 0) String.format("TOTAL %d:%02d:%02d", dayH, dayM, dayS)
                        else String.format("TOTAL %d:%02d", dayM, dayS),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.Gray,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(modifier = Modifier.height(2.dp))

                // 2. Série atual
                val currentSetNumber = state.loggedSets.count { it.exerciseName == state.exerciseName } + 1
                Text(
                    text = "$currentSetNumber/${state.targetSets}",
                    style = MaterialTheme.typography.displayMedium,
                    fontWeight = FontWeight.Black,
                    color = Color(0xFF00E5FF),
                    fontSize = 48.sp,
                    textAlign = TextAlign.Center
                )

                // 3. Nome do exercício e meta
                Text(
                    text = state.exerciseName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.LightGray,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    fontSize = 11.sp,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)
                )

                if (!isAmbientMode && !isCardio) {
                    Text(
                        text = if (repsReachedTarget) "META ${state.targetReps} REPS OK!" else "META ${state.targetReps} REPS",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (repsReachedTarget) Color(0xFF39FF14) else Color(0xFFFFEB3B),
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.sp
                    )
                }

                if (!isAmbientMode && !isCardio) {
                    Spacer(modifier = Modifier.height(6.dp))
                    // Contador automático de reps (botões 36dp resistentes a suor) + FC com zona
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF262A30))
                                .border(1.dp, Color.Gray.copy(alpha = 0.4f), CircleShape)
                                .clickable {
                                    WatchHaptics.tick(context)
                                    viewModel.adjustAutoReps(-1)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text("-", color = Color.White, fontWeight = FontWeight.Black, fontSize = 18.sp)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "${state.autoReps}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Black,
                                color = repColor,
                                fontSize = 24.sp
                            )
                            Text(
                                text = "REPS",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.Gray,
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF262A30))
                                .border(1.dp, Color.Gray.copy(alpha = 0.4f), CircleShape)
                                .clickable {
                                    WatchHaptics.tick(context)
                                    viewModel.adjustAutoReps(1)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text("+", color = Color.White, fontWeight = FontWeight.Black, fontSize = 18.sp)
                        }
                        if (state.heartRateBpm > 0) {
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "${state.heartRateBpm}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Black,
                                    color = hrZone?.let { Color(it.colorHex) } ?: Color(0xFFFF007F),
                                    fontSize = 20.sp
                                )
                                Text(
                                    text = hrZone?.let { "Z${it.zone}" } ?: "FC",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = hrZone?.let { Color(it.colorHex) } ?: Color.Gray,
                                    fontSize = 8.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }
                    }
                }

                if (!isAmbientMode) {
                    if (isOutdoorRun) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "VM: ${String.format("%.1f", avgSpeed)} km/h | ALT: ${currentAltitude.toInt()}m",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF00E5FF),
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 9.sp,
                            textAlign = TextAlign.Center
                        )
                    } else if (isTreadmillRun) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "ESTEIRA (GYM)",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFFFEB3B),
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 9.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                Spacer(modifier = Modifier.weight(1f))

                // 4. Botão de pausa/descanso (50dp)
                Button(
                    onClick = {
                        if (!isAmbientMode) {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onStopClicked()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = stopButtonColor,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .size(50.dp)
                        .padding(bottom = 2.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Pause,
                        contentDescription = "Descansar",
                        modifier = Modifier.size(24.dp),
                        tint = Color.White
                    )
                }
            }
        }
    }
}

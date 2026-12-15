package com.jmcaamanog.gymnemo.ui.screens

import androidx.compose.animation.animateColor
import androidx.compose.animation.core.InfiniteRepeatableSpec
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.delay
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.ButtonDefaults
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.Text
import com.jmcaamanog.gymnemo.viewmodel.WorkoutViewModel
import androidx.compose.animation.core.animateFloat
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.content.Context
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.DisposableEffect
import androidx.core.content.ContextCompat
import android.content.pm.PackageManager

@Composable
fun ActiveWorkoutScreen(
    viewModel: WorkoutViewModel,
    isAmbientMode: Boolean = false,
    onStopClicked: () -> Unit
) {
    val state by viewModel.workoutState.collectAsState()
    val haptic = LocalHapticFeedback.current
    val context = LocalContext.current

    val minutes = state.durationSeconds / 60
    val seconds = state.durationSeconds % 60
    val timeString = String.format("%02d:%02d", minutes, seconds)

    // Lógica de localización para CARRERA
    val locationManager = remember { context.getSystemService(Context.LOCATION_SERVICE) as LocationManager }
    var currentSpeed by remember { mutableFloatStateOf(0f) }
    var totalDistance by remember { mutableFloatStateOf(0f) }
    var avgSpeed by remember { mutableFloatStateOf(0f) }
    var currentAltitude by remember { mutableDoubleStateOf(0.0) }
    var lastLocation by remember { mutableStateOf<Location?>(null) }
    val routePoints = remember { mutableListOf<String>() }

    val hasLocationPermission = remember {
        ContextCompat.checkSelfPermission(context, android.Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
    }

    if (state.exerciseName == "CARRERA" && hasLocationPermission) {
        DisposableEffect(Unit) {
            val locationListener = object : LocationListener {
                override fun onLocationChanged(location: Location) {
                    currentAltitude = location.altitude
                    val speedKmh = location.speed * 3.6f
                    currentSpeed = speedKmh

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
                    
                    // Actualizar en el ViewModel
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
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Spacer(modifier = Modifier.height(18.dp))

                // 1. Temporizador en la parte superior (más pequeño)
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

                // 2. Número de serie/repetición actual en grande en el centro
                val currentSetNumber = state.loggedSets.count { it.exerciseName == state.exerciseName } + 1
                Text(
                    text = "$currentSetNumber/${state.targetSets}",
                    style = MaterialTheme.typography.displayMedium,
                    fontWeight = FontWeight.Black,
                    color = Color(0xFF00E5FF),
                    fontSize = 54.sp,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(2.dp))

                // 3. Nombre del ejercicio
                Text(
                    text = state.exerciseName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.Gray,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp)
                )

                if (!isAmbientMode) {
                    Text(
                        text = "META ${state.targetReps} REPS/SERIE",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFFFEB3B),
                        fontWeight = FontWeight.Bold,
                        fontSize = 8.sp
                    )
                }

                if (!isAmbientMode && state.exerciseName != "CARRERA" && state.exerciseName != "CARRERA GYM") {
                    Spacer(modifier = Modifier.height(3.dp))
                    // Contador automático de reps con ajuste manual + FC
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(Color.DarkGray)
                                .clickable { viewModel.adjustAutoReps(-1) },
                            contentAlignment = Alignment.Center
                        ) {
                            Text("-", color = Color.White, fontWeight = FontWeight.Black, fontSize = 14.sp)
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "${state.autoReps}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Black,
                                color = Color(0xFF00E5FF),
                                fontSize = 22.sp
                            )
                            Text(
                                text = "REPS",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.Gray,
                                fontSize = 7.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(Color.DarkGray)
                                .clickable { viewModel.adjustAutoReps(1) },
                            contentAlignment = Alignment.Center
                        ) {
                            Text("+", color = Color.White, fontWeight = FontWeight.Black, fontSize = 14.sp)
                        }
                        if (state.heartRateBpm > 0) {
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "${state.heartRateBpm}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Black,
                                    color = Color(0xFFFF007F),
                                    fontSize = 22.sp
                                )
                                Text(
                                    text = "FC",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.Gray,
                                    fontSize = 7.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                if (!isAmbientMode) {
                    if (state.exerciseName == "CARRERA") {
                        Spacer(modifier = Modifier.height(1.dp))
                        Text(
                            text = "VM: ${String.format("%.1f", avgSpeed)} km/h | ALT: ${currentAltitude.toInt()}m",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF00E5FF),
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 8.sp,
                            textAlign = TextAlign.Center
                        )
                    } else if (state.exerciseName == "CARRERA GYM") {
                        Spacer(modifier = Modifier.height(1.dp))
                        Text(
                            text = "CINTA DE CORRER (GYM)",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFFFEB3B),
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 8.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                Spacer(modifier = Modifier.weight(1f))

                // 4. Botón de Stop al borde inferior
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
                        .size(46.dp)
                        .padding(bottom = 2.dp)
                ) {
                    // Círculo sólido sin texto
                }
            }
        }
    }
}

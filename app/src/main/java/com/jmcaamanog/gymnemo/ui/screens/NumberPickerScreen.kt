package com.jmcaamanog.gymnemo.ui.screens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.rotary.onRotaryScrollEvent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.Text
import com.jmcaamanog.gymnemo.R
import com.jmcaamanog.gymnemo.ui.components.RadialThreeButtons
import com.jmcaamanog.gymnemo.util.WatchHaptics
import kotlinx.coroutines.delay
import kotlin.math.abs

@Composable
fun NumberPickerScreen(
    label: String, // ex.: "KG", "CM", "ANO", "KCAL", "REPS"
    initialValue: Int,
    range: IntRange,
    step: Int = 1,
    repsFor1Rm: Int? = null,
    suggestOverload: Boolean = false,
    lastReps: Int? = null,
    lastWeight: Float? = null,
    onRepsClick: (() -> Unit)? = null,
    onValueSelected: (Int) -> Unit
) {
    var currentValue by remember { mutableIntStateOf(initialValue.coerceIn(range)) }
    val context = LocalContext.current
    val focusRequester = remember { FocusRequester() }
    var rotaryAccum by remember { mutableFloatStateOf(0f) }

    var scaleTarget by remember { mutableStateOf(1f) }
    val pickerScale by animateFloatAsState(
        targetValue = scaleTarget,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "morphScale"
    )

    LaunchedEffect(Unit) {
        try {
            focusRequester.requestFocus()
        } catch (_: Exception) {
        }
    }

    LaunchedEffect(currentValue) {
        scaleTarget = 1.12f
        delay(85)
        scaleTarget = 1f
    }

    ScreenScaffold(timeText = {}) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .focusRequester(focusRequester)
                .focusable()
                .onRotaryScrollEvent { event ->
                    rotaryAccum += event.verticalScrollPixels
                    if (abs(rotaryAccum) >= 48f) {
                        val delta = if (rotaryAccum > 0f) step else -step
                        val updated = (currentValue + delta).coerceIn(range)
                        if (updated != currentValue) {
                            currentValue = updated
                            WatchHaptics.tick(context)
                        }
                        rotaryAccum = 0f
                    }
                    true
                },
            contentAlignment = Alignment.Center
        ) {
            RadialThreeButtons(
                topContent = {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .graphicsLayer(scaleX = pickerScale, scaleY = pickerScale)
                    ) {
                        if (repsFor1Rm != null) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = if (onRepsClick != null) "$repsFor1Rm reps ✎" else "$repsFor1Rm",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Black,
                                    color = Color(0xFF00E5FF),
                                    fontSize = 15.sp,
                                    modifier = if (onRepsClick != null) {
                                        Modifier
                                            .clickable {
                                                WatchHaptics.tick(context)
                                                onRepsClick()
                                            }
                                            .padding(horizontal = 6.dp, vertical = 1.dp)
                                    } else {
                                        Modifier
                                    }
                                )

                                Text(
                                    text = "$currentValue kg",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White,
                                    fontSize = 25.sp,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.offset(y = (-1).dp)
                                )

                                if (lastReps != null && lastWeight != null) {
                                    Text(
                                        text = "ANT: ${lastReps}x${lastWeight.toInt()}kg",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.Gray,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(top = 1.dp)
                                    )
                                }
                            }

                            val oneRepMax = currentValue * (1 + repsFor1Rm / 30.0)
                            Text(
                                text = "1RM: ${oneRepMax.toInt()} kg",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF00E5FF).copy(alpha = 0.85f),
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.sp
                            )
                            if (suggestOverload) {
                                Text(
                                    text = "+2.5 KG SUGERIDO",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFFF007F),
                                    fontWeight = FontWeight.Black,
                                    fontSize = 8.sp
                                )
                            }
                        } else {
                            Text(
                                text = currentValue.toString(),
                                style = MaterialTheme.typography.displayMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                fontSize = 34.sp
                            )
                            Text(
                                text = label.lowercase(),
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.Gray
                            )
                        }
                    }
                },
                onTopClick = {
                    WatchHaptics.go(context)
                    onValueSelected(currentValue)
                },
                bottomLeftContent = {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_subir),
                        contentDescription = "Aumentar",
                        modifier = Modifier.fillMaxSize(0.5f),
                        tint = Color.White
                    )
                },
                onBottomLeftClick = {
                    WatchHaptics.tick(context)
                    currentValue = (currentValue + step).coerceIn(range)
                },
                onBottomLeftLongClick = {
                    WatchHaptics.tick(context)
                    currentValue = (currentValue + step * 5).coerceIn(range)
                },
                bottomRightContent = {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_bajar),
                        contentDescription = "Diminuir",
                        modifier = Modifier.fillMaxSize(0.5f),
                        tint = Color.White
                    )
                },
                onBottomRightClick = {
                    WatchHaptics.tick(context)
                    currentValue = (currentValue - step).coerceIn(range)
                },
                onBottomRightLongClick = {
                    WatchHaptics.tick(context)
                    currentValue = (currentValue - step * 5).coerceIn(range)
                },
                iconDistanceFactor = 0.68f
            )

            // Botão central OK verde neon otimizado para 44mm
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF39FF14))
                    .clickable {
                        WatchHaptics.go(context)
                        onValueSelected(currentValue)
                    }
                    .align(Alignment.Center),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "OK",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.Black,
                    fontSize = 11.sp
                )
            }
        }
    }
}

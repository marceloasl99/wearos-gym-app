package com.jmcaamanog.gymnemo.presentation

import android.content.pm.PackageManager
import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.TrackChanges
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.wear.ambient.AmbientModeSupport
import androidx.wear.compose.foundation.pager.HorizontalPager
import androidx.wear.compose.foundation.pager.rememberPagerState
import androidx.wear.compose.material3.AlertDialog
import androidx.wear.compose.material3.AppScaffold
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.ButtonDefaults
import androidx.wear.compose.material3.HorizontalPageIndicator
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.Text
import androidx.wear.compose.navigation.SwipeDismissableNavHost
import androidx.wear.compose.navigation.composable
import androidx.wear.compose.navigation.rememberSwipeDismissableNavController
import com.jmcaamanog.gymnemo.R
import com.jmcaamanog.gymnemo.data.datastore.ActiveWorkoutRecoveryState
import com.jmcaamanog.gymnemo.data.datastore.UserPreferencesRepository
import com.jmcaamanog.gymnemo.data.db.GymNemoDatabase
import com.jmcaamanog.gymnemo.data.db.WorkoutSet
import com.jmcaamanog.gymnemo.data.repository.WorkoutRepository
import com.jmcaamanog.gymnemo.presentation.theme.GymNemoTheme
import com.jmcaamanog.gymnemo.ui.components.RadialThreeButtons
import com.jmcaamanog.gymnemo.ui.screens.ActiveWorkoutScreen
import com.jmcaamanog.gymnemo.ui.screens.BodySettingsScreen
import com.jmcaamanog.gymnemo.ui.screens.CountdownScreen
import com.jmcaamanog.gymnemo.ui.screens.DashboardScreen
import com.jmcaamanog.gymnemo.ui.screens.ExerciseCarouselScreen
import com.jmcaamanog.gymnemo.ui.screens.FrequencySelectionScreen
import com.jmcaamanog.gymnemo.ui.screens.HealthDashboardScreen
import com.jmcaamanog.gymnemo.ui.screens.NumberPickerScreen
import com.jmcaamanog.gymnemo.ui.screens.PersonalRecordScreen
import com.jmcaamanog.gymnemo.ui.screens.ProfileScreen
import com.jmcaamanog.gymnemo.ui.screens.WorkoutCompleteScreen
import com.jmcaamanog.gymnemo.ui.screens.WorkoutPauseScreen
import com.jmcaamanog.gymnemo.ui.screens.WorkoutSetupScreen
import com.jmcaamanog.gymnemo.viewmodel.SettingsViewModel
import com.jmcaamanog.gymnemo.viewmodel.ViewModelFactory
import com.jmcaamanog.gymnemo.viewmodel.WorkoutViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : FragmentActivity(), AmbientModeSupport.AmbientCallbackProvider {
    private var isAmbientMode by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        AmbientModeSupport.attach(this)

        // Solicita permissões de localização e sensores corporais (FC)
        val permissions = arrayOf(
            android.Manifest.permission.ACCESS_FINE_LOCATION,
            android.Manifest.permission.ACCESS_COARSE_LOCATION,
            android.Manifest.permission.BODY_SENSORS
        )
        if (checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED ||
            checkSelfPermission(android.Manifest.permission.BODY_SENSORS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(permissions, 100)
        }

        val db = GymNemoDatabase.getDatabase(applicationContext)
        val prefRepository = UserPreferencesRepository(applicationContext)
        val workoutRepository = WorkoutRepository(applicationContext, db.workoutDao(), prefRepository)
        val factory = ViewModelFactory(workoutRepository)

        // Listener para solicitações de sincronização vindas do celular
        val messageClient = com.google.android.gms.wearable.Wearable.getMessageClient(this)
        messageClient.addListener { event ->
            if (event.path == "/request_sync") {
                this@MainActivity.lifecycleScope.launch(Dispatchers.IO) {
                    val count = workoutRepository.syncUnsyncedSessions()
                    try {
                        val nodeClient = com.google.android.gms.wearable.Wearable.getNodeClient(this@MainActivity)
                        val nodes = com.google.android.gms.tasks.Tasks.await(nodeClient.connectedNodes)
                        nodes.forEach { node ->
                            messageClient.sendMessage(node.id, "/sync_result", "$count".toByteArray())
                        }
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                }
            }
        }

        val startScreen = intent.getStringExtra("startScreen") ?: "main"
        setContent {
            GymNemoApp(
                factory = factory,
                prefRepository = prefRepository,
                isAmbientMode = isAmbientMode,
                startScreen = startScreen,
                onKeepScreenOnChanged = { keepOn ->
                    if (keepOn) {
                        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    } else {
                        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    }
                }
            )
        }
    }

    override fun getAmbientCallback(): AmbientModeSupport.AmbientCallback =
        object : AmbientModeSupport.AmbientCallback() {
            override fun onEnterAmbient(ambientDetails: Bundle?) {
                isAmbientMode = true
            }

            override fun onExitAmbient() {
                isAmbientMode = false
            }

            override fun onUpdateAmbient() {
            }
        }
}

@Composable
fun GymNemoApp(
    factory: ViewModelFactory,
    prefRepository: UserPreferencesRepository,
    isAmbientMode: Boolean,
    startScreen: String = "main",
    onKeepScreenOnChanged: (Boolean) -> Unit = {}
) {
    val navController = rememberSwipeDismissableNavController()
    val settingsViewModel: SettingsViewModel = viewModel(factory = factory)
    val workoutViewModel: WorkoutViewModel = viewModel(factory = factory)
    val uiState by settingsViewModel.uiState.collectAsState()
    val workoutState by workoutViewModel.workoutState.collectAsState()

    // Mantém a tela ligada apenas enquanto houver treino ativo (economiza bateria fora do treino)
    LaunchedEffect(workoutState.isActive) {
        onKeepScreenOnChanged(workoutState.isActive)
    }

    val context = LocalContext.current
    LaunchedEffect(Unit) {
        val dataClient = com.google.android.gms.wearable.Wearable.getDataClient(context)
        val dataListener = com.google.android.gms.wearable.DataClient.OnDataChangedListener { dataEvents ->
            for (event in dataEvents) {
                if (event.type == com.google.android.gms.wearable.DataEvent.TYPE_CHANGED) {
                    val path = event.dataItem.uri.path
                    if (path == "/custom_exercises") {
                        val dataMap = com.google.android.gms.wearable.DataMapItem.fromDataItem(event.dataItem).dataMap
                        val brazo = dataMap.getStringArrayList("brazo") ?: emptyList<String>()
                        val pierna = dataMap.getStringArrayList("pierna") ?: emptyList<String>()
                        val torso = dataMap.getStringArrayList("torso") ?: emptyList<String>()

                        val prefs = context.getSharedPreferences(
                            "custom_exercises_prefs",
                            android.content.Context.MODE_PRIVATE
                        )
                        prefs.edit().apply {
                            putStringSet("brazo", brazo.toSet())
                            putStringSet("pierna", pierna.toSet())
                            putStringSet("torso", torso.toSet())
                            apply()
                        }
                        workoutViewModel.loadCustomExercises()
                    }
                }
            }
        }
        dataClient.addListener(dataListener)
    }

    GymNemoTheme {
        AppScaffold {
            SwipeDismissableNavHost(
                navController = navController,
                startDestination = "splash"
            ) {
                composable("splash") {
                    val scale = remember { Animatable(0.6f) }
                    val alpha = remember { Animatable(0f) }

                    LaunchedEffect(Unit) {
                        if (startScreen != "main") {
                            navController.navigate(startScreen) {
                                popUpTo("splash") { inclusive = true }
                            }
                        } else {
                            launch {
                                scale.animateTo(
                                    targetValue = 1f,
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioMediumBouncy,
                                        stiffness = Spring.StiffnessMediumLow
                                    )
                                )
                            }
                            alpha.animateTo(targetValue = 1f, animationSpec = tween(durationMillis = 280))
                            delay(370)
                            navController.navigate("main") {
                                popUpTo("splash") { inclusive = true }
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(0xFF0A0D12)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (startScreen == "main") {
                            Image(
                                painter = painterResource(R.drawable.icono_app),
                                contentDescription = "Gym Control",
                                modifier = Modifier
                                    .size(104.dp)
                                    .clip(CircleShape)
                                    .graphicsLayer(
                                        scaleX = scale.value,
                                        scaleY = scale.value,
                                        alpha = alpha.value
                                    )
                            )
                        }
                    }
                }
                composable("main") {
                    val pagerState = rememberPagerState(pageCount = { 2 })
                    Box(modifier = Modifier.fillMaxSize()) {
                        HorizontalPager(state = pagerState) { page ->
                            if (page == 0) {
                                MainMenuPage(
                                    workoutViewModel = workoutViewModel,
                                    prefRepository = prefRepository,
                                    navController = navController
                                )
                            } else {
                                HealthDashboardScreen(viewModel = workoutViewModel)
                            }
                        }
                        HorizontalPageIndicator(
                            pagerState = pagerState,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 8.dp)
                        )
                    }
                }
                composable("dashboard_menu") {
                    RadialThreeButtons(
                        topContent = {
                            Icon(
                                painterResource(R.drawable.ic_dashboard),
                                null,
                                Modifier.fillMaxSize(0.6f),
                                tint = Color.White
                            )
                        },
                        onTopClick = { navController.navigate("dashboard") },
                        bottomRightContent = {
                            Icon(
                                Icons.Default.TrackChanges,
                                null,
                                Modifier.fillMaxSize(0.5f),
                                tint = Color.White
                            )
                        },
                        onBottomRightClick = { navController.navigate("pr_category") },
                        bottomLeftContent = {
                            Icon(
                                Icons.Default.Wifi,
                                null,
                                Modifier.fillMaxSize(0.5f),
                                tint = Color(0xFF00E5FF)
                            )
                        },
                        onBottomLeftClick = {
                            CoroutineScope(Dispatchers.IO).launch {
                                val count = workoutViewModel.syncUnsyncedSessions()
                                CoroutineScope(Dispatchers.Main).launch {
                                    if (count > 0) {
                                        Toast.makeText(
                                            context,
                                            "Sincronizado: $count treinos",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    } else {
                                        Toast.makeText(
                                            context,
                                            "Sincronização em dia",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                }
                            }
                        }
                    )
                }
                composable("pr_category") {
                    RadialThreeButtons(
                        topContent = {
                            Icon(
                                painterResource(R.drawable.ic_ejercicio_brazo),
                                null,
                                Modifier.fillMaxSize(0.5f),
                                tint = Color.White
                            )
                        },
                        onTopClick = { navController.navigate("pr_carousel/brazo") },
                        bottomLeftContent = {
                            Icon(
                                painterResource(R.drawable.ic_ejercicio_pierna),
                                null,
                                Modifier.fillMaxSize(0.5f),
                                tint = Color.White
                            )
                        },
                        onBottomLeftClick = { navController.navigate("pr_carousel/pierna") },
                        bottomRightContent = {
                            Icon(
                                painterResource(R.drawable.ic_ejercicio_torso),
                                null,
                                Modifier.fillMaxSize(0.5f),
                                tint = Color.White
                            )
                        },
                        onBottomRightClick = { navController.navigate("pr_carousel/torso") }
                    )
                }
                composable("pr_carousel/{part}") { backStackEntry ->
                    val part = backStackEntry.arguments?.getString("part") ?: ""
                    ExerciseCarouselScreen(
                        bodyPart = part,
                        viewModel = workoutViewModel,
                        onExerciseSelected = { exercise ->
                            navController.navigate("pr_detail/$exercise")
                        }
                    )
                }
                composable("pr_detail/{exerciseName}") { backStackEntry ->
                    val exerciseName = backStackEntry.arguments?.getString("exerciseName") ?: ""
                    PersonalRecordScreen(
                        exerciseName = exerciseName,
                        viewModel = workoutViewModel,
                        onBackClick = {
                            navController.popBackStack()
                        }
                    )
                }
                composable("dashboard") {
                    DashboardScreen(
                        settingsViewModel = settingsViewModel,
                        workoutViewModel = workoutViewModel
                    )
                }
                composable("train_category") {
                    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
                        RadialThreeButtons(
                            topContent = {
                                Icon(
                                    painterResource(R.drawable.ic_ejercicio_brazo),
                                    null,
                                    Modifier.fillMaxSize(0.5f),
                                    tint = Color.White
                                )
                            },
                            onTopClick = { navController.navigate("carousel/brazo") },
                            bottomLeftContent = {
                                Icon(
                                    painterResource(R.drawable.ic_ejercicio_pierna),
                                    null,
                                    Modifier.fillMaxSize(0.5f),
                                    tint = Color.White
                                )
                            },
                            onBottomLeftClick = { navController.navigate("carousel/pierna") },
                            bottomRightContent = {
                                Icon(
                                    painterResource(R.drawable.ic_ejercicio_torso),
                                    null,
                                    Modifier.fillMaxSize(0.5f),
                                    tint = Color.White
                                )
                            },
                            onBottomRightClick = { navController.navigate("carousel/torso") }
                        )

                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFFF007F))
                                .clickable {
                                    navController.navigate("workout_complete")
                                }
                                .align(Alignment.Center),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "FIM",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.Black,
                                fontSize = 10.sp
                            )
                        }
                    }
                }
                composable("carousel/{part}") { backStackEntry ->
                    val part = backStackEntry.arguments?.getString("part") ?: ""
                    ExerciseCarouselScreen(
                        bodyPart = part,
                        viewModel = workoutViewModel,
                        onExerciseSelected = { exercise ->
                            workoutViewModel.setPendingSelection(part, exercise)
                            navController.navigate("setup")
                        }
                    )
                }
                composable("setup") {
                    val exercise = workoutViewModel.pendingExercise
                    val part = workoutViewModel.pendingBodyPart
                    val (savedSets, savedReps) = workoutViewModel.getTargetFor(exercise)
                    WorkoutSetupScreen(
                        exerciseName = exercise,
                        initialSets = savedSets,
                        initialReps = savedReps,
                        onConfirm = { sets, reps ->
                            workoutViewModel.saveTargetFor(exercise, sets, reps)
                            workoutViewModel.startWorkout(part, exercise, targetSets = sets, targetReps = reps)
                            navController.navigate("countdown")
                        }
                    )
                }
                composable("countdown") {
                    CountdownScreen(
                        onCountdownFinished = {
                            navController.navigate("active_workout")
                        }
                    )
                }
                composable("active_workout") {
                    ActiveWorkoutScreen(
                        viewModel = workoutViewModel,
                        isAmbientMode = isAmbientMode,
                        onStopClicked = {
                            workoutViewModel.pauseWorkout()
                            navController.navigate("pause_screen")
                        }
                    )
                }
                composable("pause_screen") {
                    WorkoutPauseScreen(
                        viewModel = workoutViewModel,
                        isAmbientMode = isAmbientMode,
                        onRepeatClick = {
                            workoutViewModel.resumeWorkout()
                            navController.navigate("countdown") {
                                popUpTo("setup") { inclusive = false }
                            }
                        },
                        onRepeatLongClick = {
                            workoutViewModel.resumeWorkout()
                            navController.navigate("countdown") {
                                popUpTo("setup") { inclusive = false }
                            }
                        },
                        onNewSetClick = {
                            workoutViewModel.stopAndSaveWorkout {
                                navController.navigate("train_category") {
                                    popUpTo("main") { inclusive = false }
                                }
                            }
                        },
                        onCenterTimerClick = {
                            val autoReps = workoutViewModel.workoutState.value.autoReps
                            if (autoReps > 0) {
                                navController.navigate("log_weight/$autoReps/rest")
                            } else {
                                navController.navigate("log_reps/rest")
                            }
                        },
                        onFinishClick = {
                            navController.navigate("confirm_end")
                        }
                    )
                }
                composable("log_reps/{action}") { backStackEntry ->
                    val action = backStackEntry.arguments?.getString("action") ?: "repeat"
                    val autoReps = workoutViewModel.workoutState.value.autoReps
                    NumberPickerScreen(
                        label = "REPS",
                        initialValue = if (autoReps > 0) autoReps.coerceIn(1, 30) else 12,
                        range = 1..30,
                        step = 1,
                        onValueSelected = { reps ->
                            navController.navigate("log_weight/$reps/$action")
                        }
                    )
                }
                composable("log_weight/{reps}/{action}") { backStackEntry ->
                    val reps = backStackEntry.arguments?.getString("reps")?.toInt() ?: 12
                    val action = backStackEntry.arguments?.getString("action") ?: "repeat"
                    val currentPart = workoutViewModel.workoutState.value.bodyPart
                    val exerciseName = workoutViewModel.workoutState.value.exerciseName

                    val lastWeightState = produceState(initialValue = 20f, exerciseName) {
                        value = workoutViewModel.getLastWeightForExercise(exerciseName)
                    }

                    val suggestOverloadState = produceState(initialValue = false, exerciseName) {
                        value = workoutViewModel.shouldSuggestOverload(exerciseName)
                    }

                    val lastSetState = produceState<WorkoutSet?>(initialValue = null, exerciseName) {
                        value = workoutViewModel.getLastSetsForExercise(exerciseName).firstOrNull()
                    }

                    NumberPickerScreen(
                        label = "KG",
                        initialValue = lastWeightState.value.toInt(),
                        range = 0..200,
                        step = 1,
                        repsFor1Rm = reps,
                        suggestOverload = suggestOverloadState.value,
                        lastReps = lastSetState.value?.reps,
                        lastWeight = lastSetState.value?.weightKg,
                        onRepsClick = {
                            navController.navigate("log_reps/$action") {
                                popUpTo("pause_screen") { inclusive = false }
                            }
                        },
                        onValueSelected = { weight ->
                            val elapsedRest = workoutViewModel.getElapsedRestSeconds()
                            workoutViewModel.logSet(weight.toFloat(), reps, restSeconds = elapsedRest)
                            when (action) {
                                "repeat", "rest" -> {
                                    navController.popBackStack("pause_screen", false)
                                }
                                "change" -> {
                                    workoutViewModel.stopAndSaveWorkout {
                                        navController.popBackStack("carousel/$currentPart", false)
                                    }
                                }
                                "finish" -> {
                                    workoutViewModel.stopAndSaveWorkout {
                                        navController.navigate("workout_complete") {
                                            popUpTo("main") { inclusive = false }
                                        }
                                    }
                                }
                            }
                        }
                    )
                }
                composable("confirm_end") {
                    val haptic = LocalHapticFeedback.current
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(20.dp)
                        ) {
                            Text(
                                text = "ENCERRAR\nTREINO?",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                textAlign = TextAlign.Center,
                                fontSize = 15.sp
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFFFF007F))
                                    .clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                        workoutViewModel.stopAndSaveWorkout {
                                            navController.navigate("workout_complete") {
                                                popUpTo("main") { inclusive = false }
                                            }
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "FIM",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.Black,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }
                }
                composable("workout_complete") {
                    WorkoutCompleteScreen(
                        viewModel = workoutViewModel,
                        onDone = {
                            navController.popBackStack("main", false)
                        }
                    )
                }
                composable("settings") {
                    var progress by remember { mutableStateOf(0f) }
                    val coroutineScope = rememberCoroutineScope()
                    val haptic = LocalHapticFeedback.current
                    var startTime by remember { mutableLongStateOf(0L) }

                    RadialThreeButtons(
                        topContent = {
                            Icon(
                                painterResource(R.drawable.ic_calendario),
                                null,
                                Modifier.fillMaxSize(0.5f),
                                tint = Color.White
                            )
                        },
                        onTopClick = { navController.navigate("objectives") },
                        bottomLeftContent = {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .pointerInput(Unit) {
                                        detectTapGestures(
                                            onPress = {
                                                startTime = System.currentTimeMillis()
                                                progress = 0f
                                                val job = coroutineScope.launch {
                                                    val steps = 70
                                                    val stepTime = 100L
                                                    for (i in 1..steps) {
                                                        delay(stepTime)
                                                        progress = i.toFloat() / steps
                                                    }
                                                }
                                                try {
                                                    awaitRelease()
                                                } finally {
                                                    job.cancel()
                                                    val holdTime = System.currentTimeMillis() - startTime
                                                    if (progress >= 1.0f) {
                                                        progress = 0f
                                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                        navController.navigate("easter_egg")
                                                    } else {
                                                        progress = 0f
                                                        if (holdTime < 500) {
                                                            navController.navigate("profile")
                                                        }
                                                    }
                                                }
                                            }
                                        )
                                    }
                                    .drawWithContent {
                                        drawContent()
                                        if (progress > 0f) {
                                            drawArc(
                                                color = Color(0xFF00E5FF),
                                                startAngle = -90f,
                                                sweepAngle = 360f * progress,
                                                useCenter = false,
                                                style = Stroke(width = 3.dp.toPx())
                                            )
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_cuerpo_persona),
                                    contentDescription = "Perfil",
                                    modifier = Modifier.fillMaxSize(0.6f),
                                    tint = Color.White
                                )
                            }
                        },
                        onBottomLeftClick = {
                            // Tratado no pointerInput acima
                        },
                        bottomRightContent = {
                            Icon(
                                painterResource(R.drawable.ic_peso_bascula),
                                null,
                                Modifier.fillMaxSize(0.6f),
                                tint = Color.White
                            )
                        },
                        onBottomRightClick = { navController.navigate("picker_weight") }
                    )
                }
                composable("objectives") {
                    RadialThreeButtons(
                        topContent = {
                            Icon(
                                painterResource(R.drawable.ic_ejercicio_brazo),
                                null,
                                Modifier.fillMaxSize(0.5f),
                                tint = Color.White
                            )
                        },
                        onTopClick = { navController.navigate("body_settings/brazo") },
                        bottomLeftContent = {
                            Icon(
                                painterResource(R.drawable.ic_ejercicio_pierna),
                                null,
                                Modifier.fillMaxSize(0.5f),
                                tint = Color.White
                            )
                        },
                        onBottomLeftClick = { navController.navigate("body_settings/pierna") },
                        bottomRightContent = {
                            Icon(
                                painterResource(R.drawable.ic_ejercicio_torso),
                                null,
                                Modifier.fillMaxSize(0.5f),
                                tint = Color.White
                            )
                        },
                        onBottomRightClick = { navController.navigate("body_settings/torso") }
                    )
                }
                composable("body_settings/{part}") { backStackEntry ->
                    val part = backStackEntry.arguments?.getString("part") ?: ""
                    BodySettingsScreen(
                        onNavigateFrequency = { navController.navigate("frequency/$part") },
                        onNavigateKcal = { navController.navigate("kcal/$part") }
                    )
                }
                composable("frequency/{part}") { backStackEntry ->
                    val part = backStackEntry.arguments?.getString("part") ?: ""
                    val currentDays = when (part) {
                        "brazo" -> uiState.brazoDays
                        "pierna" -> uiState.piernaDays
                        "torso" -> uiState.torsoDays
                        else -> ""
                    }
                    FrequencySelectionScreen(
                        currentDays = currentDays,
                        onDaysChanged = { settingsViewModel.updateObjectiveDays(part, it) }
                    )
                }
                composable("kcal/{part}") { backStackEntry ->
                    val part = backStackEntry.arguments?.getString("part") ?: ""
                    val currentKcal = when (part) {
                        "brazo" -> uiState.brazoKcal
                        "pierna" -> uiState.piernaKcal
                        "torso" -> uiState.torsoKcal
                        else -> 2000
                    }
                    NumberPickerScreen(
                        label = "KCAL",
                        initialValue = currentKcal,
                        range = 100..5000,
                        step = 100,
                        onValueSelected = {
                            settingsViewModel.updateObjectiveKcal(part, it)
                            navController.popBackStack()
                        }
                    )
                }
                composable("profile") {
                    ProfileScreen(
                        viewModel = settingsViewModel,
                        onNavigateHeight = { navController.navigate("picker_height") },
                        onNavigateYear = { navController.navigate("picker_year") }
                    )
                }
                composable("picker_weight") {
                    NumberPickerScreen(
                        label = "PESO (KG)",
                        initialValue = uiState.currentWeightKg.toInt(),
                        range = 30..200,
                        onValueSelected = {
                            settingsViewModel.setWeight(it.toFloat())
                            navController.popBackStack()
                        }
                    )
                }
                composable("picker_height") {
                    NumberPickerScreen(
                        label = "ALTURA (CM)",
                        initialValue = uiState.heightCm,
                        range = 100..250,
                        onValueSelected = {
                            settingsViewModel.setHeight(it)
                            navController.popBackStack()
                        }
                    )
                }
                composable("picker_year") {
                    NumberPickerScreen(
                        label = "ANO",
                        initialValue = uiState.birthYear,
                        range = 1940..2020,
                        onValueSelected = {
                            settingsViewModel.setBirthYear(it)
                            navController.popBackStack()
                        }
                    )
                }
                composable("easter_egg") {
                    val coroutineScope = rememberCoroutineScope()
                    var updateStatus by remember { mutableStateOf("Atualizar") }
                    var syncStatus by remember { mutableStateOf("Sincronizar") }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(0xFF0A0D12)),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            painter = painterResource(R.drawable.icono_app),
                            contentDescription = "Gym Control",
                            modifier = Modifier
                                .size(140.dp)
                                .clip(CircleShape)
                                .alpha(0.18f)
                        )
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(16.dp)
                        ) {
                            Text(
                                text = "Gym Control",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Black,
                                color = Color(0xFF00E5FF),
                                fontSize = 14.sp
                            )
                            Text(
                                text = "v1.2 — Galaxy Watch",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.LightGray,
                                fontSize = 9.sp
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Uso pessoal • Wear OS",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF39FF14),
                                fontSize = 9.sp,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(8.dp))

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Button(
                                    onClick = {
                                        updateStatus = "Buscando..."
                                        checkAppUpdate(context) { version, _ ->
                                            updateStatus = "v$version!"
                                        }
                                    },
                                    modifier = Modifier.height(28.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = Color.DarkGray)
                                ) {
                                    Text(updateStatus, fontSize = 9.sp)
                                }

                                Button(
                                    onClick = {
                                        syncStatus = "Enviando..."
                                        coroutineScope.launch {
                                            val count = workoutViewModel.syncUnsyncedSessions()
                                            syncStatus = if (count > 0) "Enviado: $count" else "Em dia"
                                            delay(2000)
                                            syncStatus = "Sincronizar"
                                        }
                                    },
                                    modifier = Modifier.height(28.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color(0xFF00E5FF),
                                        contentColor = Color.Black
                                    )
                                ) {
                                    Text(syncStatus, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

fun checkAppUpdate(context: android.content.Context, onUpdateAvailable: (String, String) -> Unit) {
    CoroutineScope(Dispatchers.IO).launch {
        try {
            val url = java.net.URL("https://api.github.com/repos/marceloasl99/wearos-gym-app/releases/latest")
            val connection = url.openConnection() as java.net.HttpURLConnection
            connection.requestMethod = "GET"
            connection.connect()
            if (connection.responseCode == 200) {
                val text = connection.inputStream.bufferedReader().use { it.readText() }
                val json = org.json.JSONObject(text)
                val remoteVersion = json.getString("tag_name").replace("v", "")
                val assets = json.getJSONArray("assets")
                val downloadUrl = if (assets.length() > 0) assets.getJSONObject(0).getString("browser_download_url") else ""
                val localVersion = context.packageManager.getPackageInfo(context.packageName, 0).versionName
                if (remoteVersion != localVersion) {
                    kotlinx.coroutines.withContext(Dispatchers.Main) {
                        onUpdateAvailable(remoteVersion, downloadUrl)
                    }
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}

@Composable
fun MainMenuPage(
    workoutViewModel: WorkoutViewModel,
    prefRepository: UserPreferencesRepository,
    navController: androidx.navigation.NavHostController
) {
    val recoveryState by prefRepository.activeWorkoutStateFlow.collectAsState(
        initial = ActiveWorkoutRecoveryState(false, "", "", 0, 0f)
    )

    var showRecoveryDialog by remember { mutableStateOf(false) }

    LaunchedEffect(recoveryState) {
        if (recoveryState.inProgress) {
            showRecoveryDialog = true
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        RadialThreeButtons(
            topContent = {
                Icon(
                    painterResource(R.drawable.ic_dashboard),
                    null,
                    Modifier.fillMaxSize(0.6f),
                    tint = Color.White
                )
            },
            onTopClick = { navController.navigate("dashboard_menu") },
            bottomLeftContent = {
                Icon(
                    painterResource(R.drawable.ic_pesa_gym),
                    null,
                    Modifier.fillMaxSize(0.5f),
                    tint = Color.White
                )
            },
            onBottomLeftClick = { navController.navigate("train_category") },
            bottomRightContent = {
                Icon(
                    painterResource(R.drawable.ic_ajustes),
                    null,
                    Modifier.fillMaxSize(0.5f),
                    tint = Color.White
                )
            },
            onBottomRightClick = { navController.navigate("settings") }
        )

        if (showRecoveryDialog) {
            AlertDialog(
                visible = showRecoveryDialog,
                onDismissRequest = {
                    showRecoveryDialog = false
                    CoroutineScope(Dispatchers.IO).launch {
                        prefRepository.saveActiveWorkoutState(false)
                    }
                },
                title = { Text("Retomar treino?", textAlign = TextAlign.Center) },
                text = {
                    Text(
                        "Sessão anterior detectada.",
                        fontSize = 11.sp,
                        textAlign = TextAlign.Center
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            showRecoveryDialog = false
                            workoutViewModel.startWorkout(
                                bodyPart = recoveryState.bodyPart,
                                exerciseName = recoveryState.exerciseName,
                                initialDuration = recoveryState.durationSeconds.toLong(),
                                initialKcal = recoveryState.accumulatedKcal.toDouble()
                            )
                            navController.navigate("active_workout")
                        }
                    ) {
                        Text("SIM")
                    }
                },
                dismissButton = {
                    Button(
                        onClick = {
                            showRecoveryDialog = false
                            CoroutineScope(Dispatchers.IO).launch {
                                prefRepository.saveActiveWorkoutState(false)
                            }
                        }
                    ) {
                        Text("NÃO")
                    }
                }
            )
        }
    }
}

package com.sentinel.tank.ui.screens

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.sentinel.tank.ui.theme.DarkGreySurface
import com.sentinel.tank.ui.theme.MediumGreyBorder
import com.sentinel.tank.ui.theme.NeonGreen
import com.sentinel.tank.ui.theme.NeonGreenDim
import com.sentinel.tank.ui.theme.NeonGreenGlow
import com.sentinel.tank.ui.theme.NeonRed
import com.sentinel.tank.ui.theme.PureBlack
import com.sentinel.tank.ui.theme.TextGrey
import com.sentinel.tank.ui.theme.TextLight
import com.sentinel.tank.viewmodel.ConnectionViewModel
import com.sentinel.tank.viewmodel.PatrolState
import com.sentinel.tank.viewmodel.RecordingState
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

@Composable
fun PathPlanningScreen(viewModel: ConnectionViewModel, navController: NavController) {
    val obstacleEstopEvents by viewModel.obstacleEstopEvents.collectAsState()
    val recordingState by viewModel.recordingState.collectAsState()
    val patrolState by viewModel.patrolState.collectAsState()
    val patrolFailureReason by viewModel.patrolFailureReason.collectAsState()
    val telemetryStaleAlert by viewModel.telemetryStaleAlert.collectAsState()
    val recordingWarning by viewModel.recordingWarning.collectAsState()

    var activeDirection by remember { mutableStateOf<String?>(null) }
    var isLocked by remember { mutableStateOf(false) }
    var lockoutCountdown by remember { mutableIntStateOf(0) }
    var lockoutCycle by remember { mutableIntStateOf(0) }
    var handledEstopEvent by remember { mutableIntStateOf(obstacleEstopEvents) }
    // Timestamp of last CMD_TURN_* sent, used to suppress double-fires from rapid
    // press/release cycles. Firmware also rejects mid-turn turn commands, but
    // suppressing them here avoids burning UDP bandwidth on dead packets.
    var lastTurnSentMs by remember { mutableStateOf(0L) }
    // True while the current turn-button press actually dispatched a CMD_TURN_*.
    // A debounced (suppressed) press must NOT record a waypoint, or the replay
    // would contain a turn the tank never performed.
    var turnDispatched by remember { mutableStateOf(false) }

    // LazyColumn scroll state for auto-scrolling to newest waypoint
    val waypointListState = rememberLazyListState()

    // On-dispose cleanup to ensure we brake the tank if user leaves the screen suddenly.
    // Skip the tear-down only while a patrol is actively in flight — otherwise navigating
    // away mid-patrol (or Android pausing the activity) halts the motors and aborts the
    // demo. Error states are NOT in flight, so they tear down like IDLE.
    DisposableEffect(Unit) {
        viewModel.sendStartHud()
        onDispose {
            val ps = viewModel.patrolState.value
            if (ps == PatrolState.IDLE ||
                ps == PatrolState.ERROR_TIMEOUT ||
                ps == PatrolState.ERROR_NODE_FAILED) {
                viewModel.sendPathPlanningStop()
                viewModel.sendStopHud()
            }
        }
    }

    // Safety E-Stop: Lockout controls if forward path is blocked
    LaunchedEffect(obstacleEstopEvents) {
        if (obstacleEstopEvents > handledEstopEvent) {
            handledEstopEvent = obstacleEstopEvents
            activeDirection = null
            isLocked = true
            lockoutCountdown = 3
            lockoutCycle += 1
            viewModel.sendPathPlanningStop()
        }
    }

    // Lockout countdown timer loop
    LaunchedEffect(lockoutCycle) {
        if (lockoutCycle == 0) return@LaunchedEffect
        // Defensive: any path that increments lockoutCycle must release the active
        // direction so the streaming LaunchedEffect can't resume on a stale value
        // after the lockout clears.
        activeDirection = null
        isLocked = true
        for (secondsRemaining in 3 downTo 1) {
            lockoutCountdown = secondsRemaining
            delay(1000)
        }
        lockoutCountdown = 0
        isLocked = false
    }

    // Hold-to-run streaming loop: Sends UDP packets every 50ms while a DIR button is
    // actively held down. Turn commands are dispatched synchronously in onPressed
    // (see the turn buttons below) so the waypoint recording can't drift from what
    // was actually sent.
    LaunchedEffect(activeDirection, isLocked) {
        val dir = activeDirection
        if (dir != null && !isLocked && dir.startsWith("DIR:")) {
            while (true) {
                // Hardcode speed: 3 for UP/DOWN, 2 for all others
                val speed = if (dir == "DIR:UP" || dir == "DIR:DOWN") 3 else 2
                viewModel.sendPathPlanningCommand(dir, speed)
                delay(50)
            }
        }
    }

    // Auto-scroll to bottom when new waypoints are appended
    val waypointCount = viewModel.recordedWaypoints.size
    LaunchedEffect(waypointCount) {
        if (waypointCount > 0) {
            waypointListState.animateScrollToItem(waypointCount - 1)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PureBlack)
            .drawWithContent {
                drawContent()
                // Tech cyber grid background for sci-fi atmosphere
                val gridSpacing = 42.dp.toPx()
                var y = 0f
                while (y < size.height) {
                    drawLine(
                        color = Color(0x0800FF66),
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1f
                    )
                    y += gridSpacing
                }
                var x = 0f
                while (x < size.width) {
                    drawLine(
                        color = Color(0x0800FF66),
                        start = Offset(x, 0f),
                        end = Offset(x, size.height),
                        strokeWidth = 1f
                    )
                    x += gridSpacing
                }
            }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 22.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // 1. TOP HEADER & NAVIGATION BAR
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                PathPlanningCyberButton(
                    text = "< BACK",
                    enabled = true,
                    glowColor = Color(0x11888888),
                    borderColor = MediumGreyBorder,
                    textColor = TextLight,
                    modifier = Modifier.width(90.dp)
                ) {
                    navController.popBackStack()
                }

                Box(
                    modifier = Modifier
                        .border(1.dp, if (isLocked) Color(0xFFFF2A2A) else NeonGreenDim, RoundedCornerShape(4.dp))
                        .background(DarkGreySurface)
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = when {
                            patrolState == PatrolState.ERROR_TIMEOUT -> "PATROL FAILED: TIMEOUT"
                            patrolState == PatrolState.ERROR_NODE_FAILED ->
                                "PATROL FAILED: ${(patrolFailureReason ?: "NODE").uppercase()}"
                            patrolState == PatrolState.MOVING_B_TO_A -> "PATROL: MOVING B TO A"
                            patrolState == PatrolState.MOVING_A_TO_B -> "PATROL: MOVING A TO B"
                            patrolState == PatrolState.PIVOTING_AT_A -> "PIVOTING AT A"
                            patrolState == PatrolState.PIVOTING_AT_B -> "PIVOTING AT B"
                            recordingState == RecordingState.IDLE -> "PATH PLANNING: TEACH MODE"
                            recordingState == RecordingState.RECORDING -> "● RECORDING ACTIVE"
                            recordingState == RecordingState.RECORDING_STOPPED -> "RECORDING COMPLETE"
                            else -> "PATH PLANNING"
                        },
                        color = when {
                            isLocked -> Color(0xFFFF2A2A)
                            patrolState == PatrolState.ERROR_TIMEOUT -> Color(0xFFFF2A2A)
                            patrolState == PatrolState.ERROR_NODE_FAILED -> Color(0xFFFF2A2A)
                            patrolState != PatrolState.IDLE -> NeonGreenGlow
                            recordingState == RecordingState.RECORDING -> NeonRed
                            else -> NeonGreen
                        },
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 1.2.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // 2. CENTERED 8-WAY REMOTE CONTROL MATRIX
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "8-WAY MANUAL OVERRIDE",
                    color = TextGrey,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 1.6.sp,
                    modifier = Modifier.padding(bottom = 16.dp)
                )

                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Row 1: UP
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        DirectionalPadButton(
                            direction = "DIR:UP",
                            arrow = "↑",
                            label = "UP",
                            activeDirection = activeDirection,
                            isLocked = isLocked,
                            onPressed = {
                                viewModel.lastButtonPressTimeMs = android.os.SystemClock.elapsedRealtime()
                                activeDirection = it
                            },
                            onReleased = {
                                val releasedDir = activeDirection
                                activeDirection = null
                                viewModel.sendPathPlanningStop()
                                if (releasedDir != null) viewModel.appendWaypoint(releasedDir)
                            }
                        )
                    }

                    // Row 2: LEFT, Neutral Center, RIGHT
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        DirectionalPadButton(
                            direction = "CMD_TURN_L90",
                            arrow = "↶",
                            label = "TURN_L90",
                            activeDirection = activeDirection,
                            isLocked = isLocked,
                            onPressed = {
                                viewModel.lastButtonPressTimeMs = android.os.SystemClock.elapsedRealtime()
                                activeDirection = it
                                // Debounce rapid double-presses: a 90° turn takes ~1.5s on the
                                // tank; ignore any retrigger within 4s. Dispatch synchronously so
                                // a suppressed press can be excluded from the recording on release.
                                val now = android.os.SystemClock.elapsedRealtime()
                                turnDispatched = if (now - lastTurnSentMs >= 4000L) {
                                    lastTurnSentMs = now
                                    viewModel.sendTurnLeft90()
                                    true
                                } else false
                            },
                            onReleased = {
                                val releasedDir = activeDirection
                                activeDirection = null
                                if (releasedDir == "CMD_TURN_L90" || releasedDir == "CMD_TURN_R90") {
                                    if (turnDispatched) viewModel.appendWaypoint(releasedDir)
                                } else {
                                    viewModel.sendPathPlanningStop()
                                    if (releasedDir != null) viewModel.appendWaypoint(releasedDir)
                                }
                                turnDispatched = false
                            }
                        )
                        // Symmetric blank neutral center display element
                        Box(
                            modifier = Modifier
                                .size(92.dp)
                                .background(PureBlack)
                                .border(1.dp, MediumGreyBorder.copy(alpha = 0.4f), RoundedCornerShape(8.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val strokeWidth = 1.dp.toPx()
                                val crossSize = 10.dp.toPx()
                                drawLine(
                                    color = MediumGreyBorder.copy(alpha = 0.5f),
                                    start = Offset(size.width / 2f - crossSize, size.height / 2f),
                                    end = Offset(size.width / 2f + crossSize, size.height / 2f),
                                    strokeWidth = strokeWidth
                                )
                                drawLine(
                                    color = MediumGreyBorder.copy(alpha = 0.5f),
                                    start = Offset(size.width / 2f, size.height / 2f - crossSize),
                                    end = Offset(size.width / 2f, size.height / 2f + crossSize),
                                    strokeWidth = strokeWidth
                                )
                            }
                        }
                        DirectionalPadButton(
                            direction = "CMD_TURN_R90",
                            arrow = "↷",
                            label = "TURN_R90",
                            activeDirection = activeDirection,
                            isLocked = isLocked,
                            onPressed = {
                                viewModel.lastButtonPressTimeMs = android.os.SystemClock.elapsedRealtime()
                                activeDirection = it
                                // Same synchronous dispatch + debounce as TURN_L90.
                                val now = android.os.SystemClock.elapsedRealtime()
                                turnDispatched = if (now - lastTurnSentMs >= 4000L) {
                                    lastTurnSentMs = now
                                    viewModel.sendTurnRight90()
                                    true
                                } else false
                            },
                            onReleased = {
                                val releasedDir = activeDirection
                                activeDirection = null
                                if (releasedDir == "CMD_TURN_L90" || releasedDir == "CMD_TURN_R90") {
                                    if (turnDispatched) viewModel.appendWaypoint(releasedDir)
                                } else {
                                    viewModel.sendPathPlanningStop()
                                    if (releasedDir != null) viewModel.appendWaypoint(releasedDir)
                                }
                                turnDispatched = false
                            }
                        )
                    }

                    // Row 3: DOWN
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        DirectionalPadButton(
                            direction = "DIR:DOWN",
                            arrow = "↓",
                            label = "DOWN",
                            activeDirection = activeDirection,
                            isLocked = isLocked,
                            onPressed = {
                                viewModel.lastButtonPressTimeMs = android.os.SystemClock.elapsedRealtime()
                                activeDirection = it
                            },
                            onReleased = {
                                val releasedDir = activeDirection
                                activeDirection = null
                                viewModel.sendPathPlanningStop()
                                if (releasedDir != null) viewModel.appendWaypoint(releasedDir)
                            }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                // LIVE WAYPOINT DEQUE (DEBUG) — bound to the master recording list
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.Start
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "LIVE WAYPOINT DEQUE (DEBUG)",
                            color = TextGrey,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            letterSpacing = 1.6.sp
                        )
                        Text(
                            text = "NODES: ${viewModel.recordedWaypoints.size}",
                            color = if (recordingState == RecordingState.RECORDING) NeonGreen else TextGrey,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Scrollable terminal-style box
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(110.dp)
                            .background(DarkGreySurface, RoundedCornerShape(8.dp))
                            .border(
                                1.dp,
                                if (recordingState == RecordingState.RECORDING) NeonGreenDim.copy(alpha = 0.6f) else MediumGreyBorder,
                                RoundedCornerShape(8.dp)
                            )
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        if (viewModel.recordedWaypoints.isEmpty()) {
                            // Empty state placeholder
                            Text(
                                text = if (recordingState == RecordingState.IDLE)
                                    "Press START RECORD to begin capturing waypoints..."
                                else
                                    "Awaiting directional input...",
                                color = TextGrey.copy(alpha = 0.5f),
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                                modifier = Modifier.align(Alignment.Center)
                            )
                        } else {
                            LazyColumn(
                                state = waypointListState,
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                items(viewModel.recordedWaypoints) { waypoint ->
                                    Text(
                                        text = waypoint.toDisplayString(),
                                        color = NeonGreenDim,
                                        fontSize = 11.sp,
                                        fontFamily = FontFamily.Monospace
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 3. RECORD / REPLAY BUTTONS (state-dependent appearance)
            if (patrolState != PatrolState.IDLE) {
                StopPatrolButton(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                    onClick = { viewModel.stopPatrol() }
                )
            } else if (recordingState == RecordingState.RECORDING_STOPPED && viewModel.recordedWaypoints.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    BeginReplayButton(
                        modifier = Modifier.weight(1f),
                        onClick = { viewModel.startPatrolReplay() }
                    )
                    RecordButton(
                        recordingState = recordingState,
                        onStartRecord = { viewModel.startRecording() },
                        onStopRecord = { viewModel.stopRecording() },
                        modifier = Modifier.width(140.dp) // narrower to fit side-by-side
                    )
                }
            } else {
                RecordButton(
                    recordingState = recordingState,
                    onStartRecord = { viewModel.startRecording() },
                    onStopRecord = { viewModel.stopRecording() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                )
            }
        }

        // Safety lockout dialog overlay
        if (isLocked) {
            EmergencyStopOverlay(lockoutCountdown = lockoutCountdown)
        }

        // Telemetry stale data alert overlay
        if (telemetryStaleAlert) {
            TelemetryStaleAlertOverlay(onDismiss = { viewModel.dismissStaleAlert() })
        }

        // Zero-movement (or other) recording warning overlay
        recordingWarning?.let { warning ->
            PathAlertOverlay(
                title = "⚠ DRIVE NOT CAPTURED",
                headline = "Waypoint was NOT recorded.",
                detail = warning,
                onDismiss = { viewModel.dismissRecordingWarning() }
            )
        }
    }
}

@Composable
private fun DirectionalPadButton(
    direction: String,
    arrow: String,
    label: String,
    activeDirection: String?,
    isLocked: Boolean,
    onPressed: (String) -> Unit,
    onReleased: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isPressed = activeDirection == direction
    val accentColor = if (isLocked) Color(0xFFFF2A2A) else NeonGreen
    val borderColor = if (isPressed) accentColor else MediumGreyBorder
    val backgroundColor = if (isPressed) accentColor.copy(alpha = 0.22f) else DarkGreySurface
    val textColor = if (isPressed) accentColor else TextLight
    val glowColor = if (isPressed) (if (isLocked) Color(0x33FF2A2A) else NeonGreenGlow) else Color.Transparent

    Box(
        modifier = modifier
            .size(92.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (isLocked) DarkGreySurface.copy(alpha = 0.4f) else backgroundColor)
            .border(1.dp, borderColor, RoundedCornerShape(8.dp))
            .pointerInput(direction, isLocked) {
                if (isLocked) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    onPressed(direction)
                    
                    var change: PointerInputChange?
                    do {
                        val event = awaitPointerEvent()
                        change = event.changes.firstOrNull { it.id == down.id }
                    } while (change != null && change.pressed)
                    
                    onReleased()
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRoundRect(
                color = glowColor,
                size = Size(size.width, size.height),
                cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
            )
            // Cyber tech corners
            val length = 12.dp.toPx()
            val stroke = 2.dp.toPx()
            drawLine(borderColor, Offset(0f, 0f), Offset(length, 0f), stroke)
            drawLine(borderColor, Offset(0f, 0f), Offset(0f, length), stroke)
            drawLine(borderColor, Offset(size.width, size.height), Offset(size.width - length, size.height), stroke)
            drawLine(borderColor, Offset(size.width, size.height), Offset(size.width, size.height - length), stroke)
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = arrow,
                color = textColor,
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = label,
                color = textColor.copy(alpha = if (isPressed) 1.0f else 0.72f),
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                textAlign = TextAlign.Center
            )
        }
    }
}

/**
 * State-dependent record button that toggles between START RECORD (green pulsing)
 * and STOP RECORD (red pulsing) depending on the current recording state.
 */
@Composable
private fun RecordButton(
    recordingState: RecordingState,
    onStartRecord: () -> Unit,
    onStopRecord: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isRecording = recordingState == RecordingState.RECORDING
    val pulseTransition = rememberInfiniteTransition(label = "pulse")
    val alphaAnim by pulseTransition.animateFloat(
        initialValue = if (isRecording) 0.4f else 0.5f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isRecording) 500 else 1000),
            repeatMode = RepeatMode.Reverse
        ),
        label = "alpha-pulse"
    )

    val accentColor = if (isRecording) NeonRed else NeonGreen
    val buttonText = when (recordingState) {
        RecordingState.IDLE -> "START RECORD"
        RecordingState.RECORDING -> "STOP RECORD"
        RecordingState.RECORDING_STOPPED -> "START RECORD"
    }
    val dotColor = if (isRecording) NeonRed else Color(0xFFFF0033)

    Box(
        modifier = modifier
            .height(54.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(DarkGreySurface)
            .border(2.dp, accentColor.copy(alpha = alphaAnim), RoundedCornerShape(8.dp))
            .clickable {
                when (recordingState) {
                    RecordingState.IDLE -> onStartRecord()
                    RecordingState.RECORDING -> onStopRecord()
                    RecordingState.RECORDING_STOPPED -> onStartRecord()
                }
            }
            .padding(horizontal = 24.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val length = 14.dp.toPx()
            val stroke = 3.dp.toPx()
            drawLine(accentColor, Offset(0f, 0f), Offset(length, 0f), stroke)
            drawLine(accentColor, Offset(0f, 0f), Offset(0f, length), stroke)
            drawLine(accentColor, Offset(size.width, size.height), Offset(size.width - length, size.height), stroke)
            drawLine(accentColor, Offset(size.width, size.height), Offset(size.width, size.height - length), stroke)
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            // Recording indicator dot
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(dotColor.copy(alpha = alphaAnim))
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = buttonText,
                color = accentColor,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                letterSpacing = 1.6.sp
            )
        }
    }
}

@Composable
private fun BeginReplayButton(
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .height(54.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(DarkGreySurface)
            .border(2.dp, NeonGreen, RoundedCornerShape(8.dp))
            .clickable { onClick() }
            .padding(horizontal = 24.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val length = 14.dp.toPx()
            val stroke = 3.dp.toPx()
            drawLine(NeonGreen, Offset(0f, 0f), Offset(length, 0f), stroke)
            drawLine(NeonGreen, Offset(0f, 0f), Offset(0f, length), stroke)
            drawLine(NeonGreen, Offset(size.width, size.height), Offset(size.width - length, size.height), stroke)
            drawLine(NeonGreen, Offset(size.width, size.height), Offset(size.width, size.height - length), stroke)
        }
        Text(
            text = "BEGIN REPLAY",
            color = NeonGreen,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace,
            letterSpacing = 1.6.sp
        )
    }
}

@Composable
private fun StopPatrolButton(
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val pulseTransition = rememberInfiniteTransition(label = "pulse")
    val alphaAnim by pulseTransition.animateFloat(
        initialValue = 0.4f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 300),
            repeatMode = RepeatMode.Reverse
        ),
        label = "alpha-pulse-stop"
    )

    Box(
        modifier = modifier
            .height(54.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xFF2A0000))
            .border(2.dp, NeonRed.copy(alpha = alphaAnim), RoundedCornerShape(8.dp))
            .clickable { onClick() }
            .padding(horizontal = 24.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val length = 14.dp.toPx()
            val stroke = 4.dp.toPx()
            drawLine(NeonRed, Offset(0f, 0f), Offset(length, 0f), stroke)
            drawLine(NeonRed, Offset(0f, 0f), Offset(0f, length), stroke)
            drawLine(NeonRed, Offset(size.width, size.height), Offset(size.width - length, size.height), stroke)
            drawLine(NeonRed, Offset(size.width, size.height), Offset(size.width, size.height - length), stroke)
        }
        Text(
            text = "STOP PATROL",
            color = NeonRed.copy(alpha = alphaAnim),
            fontSize = 15.sp,
            fontWeight = FontWeight.Black,
            fontFamily = FontFamily.Monospace,
            letterSpacing = 2.0.sp
        )
    }
}

@Composable
fun PathPlanningCyberButton(
    text: String,
    enabled: Boolean,
    glowColor: Color,
    borderColor: Color,
    textColor: Color,
    modifier: Modifier = Modifier.fillMaxWidth(),
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .height(50.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(if (enabled) DarkGreySurface else PureBlack)
            .border(1.dp, borderColor, RoundedCornerShape(6.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val length = 12.dp.toPx()
            val stroke = 3.dp.toPx()
            if (enabled) {
                // Top-Left corner bracket
                drawLine(
                    color = borderColor,
                    start = Offset(0f, 0f),
                    end = Offset(length, 0f),
                    strokeWidth = stroke
                )
                drawLine(
                    color = borderColor,
                    start = Offset(0f, 0f),
                    end = Offset(0f, length),
                    strokeWidth = stroke
                )
                // Bottom-Right corner bracket
                drawLine(
                    color = borderColor,
                    start = Offset(size.width, size.height),
                    end = Offset(size.width - length, size.height),
                    strokeWidth = stroke
                )
                drawLine(
                    color = borderColor,
                    start = Offset(size.width, size.height),
                    end = Offset(size.width, size.height - length),
                    strokeWidth = stroke
                )
            }
        }

        Text(
            text = text,
            color = textColor,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace,
            letterSpacing = 1.5.sp,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun EmergencyStopOverlay(lockoutCountdown: Int) {
    val blinkAlpha by rememberInfiniteTransition(label = "estop-blink").animateFloat(
        initialValue = 0.35f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 320),
            repeatMode = RepeatMode.Reverse
        ),
        label = "estop-alpha"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.72f))
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        event.changes.forEach { it.consume() }
                    }
                }
            }
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF210000), RoundedCornerShape(12.dp))
                .border(2.dp, Color(0xFFFF2A2A), RoundedCornerShape(12.dp))
                .padding(horizontal = 18.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "EMERGENCY STOP: OBSTACLE DETECTED",
                color = Color(0xFFFF2A2A),
                fontSize = 19.sp,
                fontWeight = FontWeight.Black,
                fontFamily = FontFamily.Monospace,
                letterSpacing = 1.1.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.alpha(blinkAlpha)
            )
            Text(
                text = "LOCKOUT ACTIVE: ${lockoutCountdown.coerceAtLeast(1)}s...",
                color = TextLight,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                letterSpacing = 1.sp,
                textAlign = TextAlign.Center
            )
            Text(
                text = "Forward input is blocked. Controls re-arm automatically after the safety timer.",
                color = TextGrey,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                letterSpacing = 0.8.sp,
                textAlign = TextAlign.Center
            )
        }
    }
}

/**
 * Overlay warning displayed when telemetry data is stale (>500ms) or missing
 * at the moment a waypoint would have been recorded. Tapping dismisses it.
 */
@Composable
private fun TelemetryStaleAlertOverlay(onDismiss: () -> Unit) {
    PathAlertOverlay(
        title = "⚠ TELEMETRY DATA STALE",
        headline = "Waypoint was NOT recorded.",
        detail = "No valid sensor data received from ESP32 within the last 500ms. Check the robot's WiFi connection and telemetry stream.",
        onDismiss = onDismiss
    )
}

/**
 * Generic amber warning overlay used for path-recording problems (stale telemetry,
 * zero-movement drive, etc.). Tap anywhere to dismiss.
 */
@Composable
private fun PathAlertOverlay(
    title: String,
    headline: String,
    detail: String,
    onDismiss: () -> Unit
) {
    val blinkAlpha by rememberInfiniteTransition(label = "alert-blink").animateFloat(
        initialValue = 0.5f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 400),
            repeatMode = RepeatMode.Reverse
        ),
        label = "alert-alpha"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.65f))
            .clickable { onDismiss() }
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF1A1000), RoundedCornerShape(12.dp))
                .border(2.dp, Color(0xFFFFAA00), RoundedCornerShape(12.dp))
                .padding(horizontal = 18.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = title,
                color = Color(0xFFFFAA00),
                fontSize = 17.sp,
                fontWeight = FontWeight.Black,
                fontFamily = FontFamily.Monospace,
                letterSpacing = 1.1.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.alpha(blinkAlpha)
            )
            Text(
                text = headline,
                color = TextLight,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                letterSpacing = 0.8.sp,
                textAlign = TextAlign.Center
            )
            Text(
                text = detail,
                color = TextGrey,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                letterSpacing = 0.6.sp,
                textAlign = TextAlign.Center
            )
            Text(
                text = "TAP TO DISMISS",
                color = Color(0xFFFFAA00).copy(alpha = 0.7f),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                letterSpacing = 1.2.sp,
                textAlign = TextAlign.Center
            )
        }
    }
}

package com.sentinel.tank.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Spring
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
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
import com.sentinel.tank.ui.theme.NeonRedDim
import com.sentinel.tank.ui.theme.NeonRedGlow
import com.sentinel.tank.ui.theme.PureBlack
import com.sentinel.tank.ui.theme.TextGrey
import com.sentinel.tank.ui.theme.TextLight
import com.sentinel.tank.viewmodel.ConnectionViewModel

@Composable
fun TestWizardScreen(viewModel: ConnectionViewModel, navController: NavController) {
    // Active Phase State Machine (Phase 1 = Sonar Radar, Phase 2 = IMU Compass)
    var activePhase by remember { mutableStateOf(1) }

    // Phase 4 Pulse Button states and observers
    var leftPulsePressed by remember { mutableStateOf(false) }
    var rightPulsePressed by remember { mutableStateOf(false) }

    // Phase 5 Macro Button click states
    var turnLeft90Clicked by remember { mutableStateOf(false) }
    var turnRight90Clicked by remember { mutableStateOf(false) }
    var turn180Clicked by remember { mutableStateOf(false) }

    // Phase 5 turn result telemetry
    var turnResultMessage by remember { mutableStateOf("") }
    val turnResult by viewModel.turnResult.collectAsState()

    val leftTicks by viewModel.leftTicks.collectAsState()
    val rightTicks by viewModel.rightTicks.collectAsState()

    LaunchedEffect(leftPulsePressed) {
        if (leftPulsePressed) {
            while (leftPulsePressed) {
                viewModel.sendJogLeft()
                kotlinx.coroutines.delay(100)
            }
        }
    }

    LaunchedEffect(rightPulsePressed) {
        if (rightPulsePressed) {
            while (rightPulsePressed) {
                viewModel.sendJogRight()
                kotlinx.coroutines.delay(100)
            }
        }
    }

    // Phase 3 Jog Button states and validation
    var leftJogPressed by remember { mutableStateOf(false) }
    var rightJogPressed by remember { mutableStateOf(false) }
    var leftJogTracked by remember { mutableStateOf(false) }
    var rightJogTracked by remember { mutableStateOf(false) }

    LaunchedEffect(leftJogPressed) {
        if (leftJogPressed) {
            leftJogTracked = true
            while (leftJogPressed) {
                viewModel.sendJogLeft()
                kotlinx.coroutines.delay(100)
            }
        }
    }

    LaunchedEffect(rightJogPressed) {
        if (rightJogPressed) {
            rightJogTracked = true
            while (rightJogPressed) {
                viewModel.sendJogRight()
                kotlinx.coroutines.delay(100)
            }
        }
    }

    val distance by viewModel.obstacleDistance.collectAsState()
    val heading by viewModel.imuHeading.collectAsState()
    val connectionState by viewModel.connectionState.collectAsState()
    val isConnected = connectionState == com.sentinel.tank.viewmodel.ConnectionStatus.CONNECTED

    // Phase 1 Auto-Unlock Logic
    val isPhase1PassValid = isConnected && distance in 1..15

    // Phase 2 Auto-Unlock Logic
    var baselineHeading by remember { mutableStateOf<Float?>(null) }
    var test2Passed by remember { mutableStateOf(false) }

    // Reset/Initialize baseline when entering Phase 2
    LaunchedEffect(activePhase) {
        if (activePhase == 2) {
            baselineHeading = null
        }
    }

    // Calculate shortest angle difference (with 360-degree wrap-around)
    val shortestDiff = if (activePhase == 2 && isConnected) {
        if (baselineHeading == null && heading >= 0f) {
            baselineHeading = heading
        }
        if (baselineHeading != null) {
            val diff = Math.abs(heading - baselineHeading!!)
            val sDiff = if (diff > 180f) 360f - diff else diff
            if (sDiff >= 30f) {
                test2Passed = true
            }
            sDiff
        } else 0f
    } else 0f

    // Unified phase lifecycle manager — single source of truth for start/stop commands
    DisposableEffect(activePhase) {
        val phaseAtStart = activePhase
        when (phaseAtStart) {
            1 -> viewModel.sendStartPhase1()
            2 -> viewModel.sendStartPhase2()
            3 -> viewModel.sendStartPhase3()
            4 -> viewModel.sendStartPhase4()
            5 -> viewModel.sendStartPhase5()
        }
        onDispose {
            when (phaseAtStart) {
                1 -> viewModel.sendStopPhase1()
                2 -> viewModel.sendStopPhase2()
                3 -> viewModel.sendStopPhase3()
                4 -> viewModel.sendStopPhase4()
                5 -> viewModel.sendStopPhase5()
            }
        }
    }

    // Interactive tech themes based on active phase validation state
    val isPassValid = if (activePhase == 1) isPhase1PassValid 
                      else if (activePhase == 2) test2Passed 
                      else if (activePhase == 3) (leftJogTracked && rightJogTracked)
                      else if (activePhase == 4) (leftTicks >= 8 && rightTicks >= 8)
                      else (turnLeft90Clicked && turnRight90Clicked && turn180Clicked)
    val themeColor = if (isPassValid) NeonGreen else NeonRed
    val themeColorDim = if (isPassValid) NeonGreenDim else NeonRedDim
    val themeGlow = if (isPassValid) NeonGreenGlow else NeonRedGlow

    val infiniteTransition = rememberInfiniteTransition(label = "radar_sweep")
    val alphaAnim by infiniteTransition.animateFloat(
        initialValue = 0.4f,
        targetValue = 0.9f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "alpha"
    )

    val sweepAngleAnim by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(2500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "sweep"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PureBlack)
            .drawWithContent {
                drawContent()
                val spacing = 40.dp.toPx()
                // Cyber Background Grid Lines
                var y = 0f
                while (y < size.height) {
                    drawLine(
                        color = Color(0x0600FF66),
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1f
                    )
                    y += spacing
                }
                var x = 0f
                while (x < size.width) {
                    drawLine(
                        color = Color(0x0600FF66),
                        start = Offset(x, 0f),
                        end = Offset(x, size.height),
                        strokeWidth = 1f
                    )
                    x += spacing
                }
            }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            
            // 1. TOP HEADER NAVIGATION BAR
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Back / Abort Button
                CyberButton(
                    text = "< ABORT",
                    enabled = true,
                    glowColor = Color(0x11888888),
                    borderColor = MediumGreyBorder,
                    textColor = TextLight,
                    modifier = Modifier.width(90.dp)
                ) {
                    navController.popBackStack()
                }

                // Diagnostics Title Badge
                Box(
                    modifier = Modifier
                        .border(1.dp, themeColorDim, RoundedCornerShape(4.dp))
                        .background(DarkGreySurface)
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = if (activePhase == 1) "PHASE 1: SONAR TEST" 
                               else if (activePhase == 2) "PHASE 2: IMU TEST" 
                               else if (activePhase == 3) "PHASE 3: MOTOR TEST"
                               else if (activePhase == 4) "PHASE 4: ODOMETRY TEST"
                               else "PHASE 5: MANEUVER VERIFICATION",
                        color = themeColor,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 1.sp
                    )
                }
            }

            // 2. MAIN CENTER GAUGES: RADAR SWEEP (P1), COMPASS HUD (P2), OR PROPULSION JOG (P3)
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.weight(1f)
            ) {
                if (activePhase == 1) {
                    // PHASE 1: SONAR RADAR VISUALIZER
                    Box(
                        modifier = Modifier.size(240.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        // Pulsing Glow in background
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            drawCircle(
                                color = themeGlow.copy(alpha = themeGlow.alpha * alphaAnim),
                                radius = size.minDimension / 2
                            )
                        }

                        // Cyber Radar Lines & Sweep
                        Canvas(modifier = Modifier.fillMaxSize().padding(10.dp)) {
                            val center = Offset(size.width / 2, size.height / 2)
                            val radius = size.minDimension / 2
                            val strokeWidth = 2.dp.toPx()

                            // concentric radar guide rings
                            drawCircle(color = themeColor.copy(alpha = 0.2f), radius = radius, style = Stroke(width = strokeWidth))
                            drawCircle(color = themeColor.copy(alpha = 0.1f), radius = radius * 0.66f, style = Stroke(width = strokeWidth))
                            drawCircle(color = themeColor.copy(alpha = 0.05f), radius = radius * 0.33f, style = Stroke(width = strokeWidth))

                            // Crosshairs lines
                            drawLine(color = themeColor.copy(alpha = 0.15f), start = Offset(0f, size.height / 2), end = Offset(size.width, size.height / 2), strokeWidth = 1.dp.toPx())
                            drawLine(color = themeColor.copy(alpha = 0.15f), start = Offset(size.width / 2, 0f), end = Offset(size.width / 2, size.height), strokeWidth = 1.dp.toPx())

                            // Radar sweep line
                            val angleRad = Math.toRadians(sweepAngleAnim.toDouble())
                            val endX = center.x + radius * Math.cos(angleRad).toFloat()
                            val endY = center.y + radius * Math.sin(angleRad).toFloat()
                            drawLine(
                                color = themeColor.copy(alpha = 0.6f),
                                start = center,
                                end = Offset(endX, endY),
                                strokeWidth = 3.dp.toPx()
                            )

                            // Draw Active Distance Indicator Ring
                            if (isConnected && distance > 0) {
                                val maxScale = 50f // Max centimeters on the radar
                                val boundedDist = distance.coerceIn(0, maxScale.toInt())
                                val fillPercentage = boundedDist / maxScale
                                val targetRadius = radius * fillPercentage

                                drawCircle(
                                    color = themeColor,
                                    radius = targetRadius,
                                    style = Stroke(width = 4.dp.toPx())
                                )
                            }
                        }

                        // Central Readout
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = if (!isConnected) "OFFLINE"
                                       else if (distance < 0) "WAITING..."
                                       else "$distance cm",
                                color = TextLight,
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            )
                            Text(
                                text = if (!isConnected) "SYS OFFLINE"
                                       else if (distance < 0) "NO HARDWARE ECHO"
                                       else if (isPhase1PassValid) "OBSTACLE OK"
                                       else "MOVE OBSTACLE CLOSER",
                                color = themeColor,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFamily = FontFamily.Monospace,
                                letterSpacing = 0.5.sp,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                    }
                } else if (activePhase == 2) {
                    // PHASE 2: BNO055 DIGITAL COMPASS HUD
                    Box(
                        modifier = Modifier.size(240.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        // Pulsing Glow in background
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            drawCircle(
                                color = themeGlow.copy(alpha = themeGlow.alpha * alphaAnim),
                                radius = size.minDimension / 2
                            )
                        }

                        // Compass Dial & Ticks
                        Canvas(modifier = Modifier.fillMaxSize().padding(10.dp)) {
                            val center = Offset(size.width / 2, size.height / 2)
                            val radius = size.minDimension / 2
                            val strokeWidth = 2.dp.toPx()

                            // Outer compass rings
                            drawCircle(color = themeColor.copy(alpha = 0.2f), radius = radius, style = Stroke(width = strokeWidth))
                            drawCircle(color = themeColor.copy(alpha = 0.05f), radius = radius * 0.85f, style = Stroke(width = strokeWidth))

                            // Draw degree ticks
                            for (angle in 0 until 360 step 30) {
                                val angleRad = Math.toRadians(angle.toDouble())
                                val isCardinal = angle % 90 == 0
                                val tickLength = if (isCardinal) 14.dp.toPx() else 8.dp.toPx()
                                val tickColor = if (isCardinal) themeColor else themeColor.copy(alpha = 0.4f)
                                val tickWidth = if (isCardinal) 2.dp.toPx() else 1.dp.toPx()

                                val startX = center.x + (radius - tickLength) * Math.cos(angleRad).toFloat()
                                val startY = center.y + (radius - tickLength) * Math.sin(angleRad).toFloat()
                                val endX = center.x + radius * Math.cos(angleRad).toFloat()
                                val endY = center.y + radius * Math.sin(angleRad).toFloat()

                                drawLine(color = tickColor, start = Offset(startX, startY), end = Offset(endX, endY), strokeWidth = tickWidth)
                            }

                            // Compass needle showing raw Yaw/Heading angle (0 degrees points Up)
                            val headingRad = Math.toRadians((heading - 90f).toDouble())
                            val needleLength = radius * 0.72f
                            val endX = center.x + needleLength * Math.cos(headingRad).toFloat()
                            val endY = center.y + needleLength * Math.sin(headingRad).toFloat()

                            // Draw central needle pointer
                            drawLine(
                                color = themeColor,
                                start = center,
                                end = Offset(endX, endY),
                                strokeWidth = 3.dp.toPx()
                            )
                            // Draw central hub
                            drawCircle(color = TextLight, radius = 6.dp.toPx())
                        }

                        // Central Readouts
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = if (!isConnected) "OFFLINE"
                                       else "%.1f°".format(heading),
                                color = TextLight,
                                fontSize = 28.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            )
                            Text(
                                text = if (!isConnected) "SYS OFFLINE"
                                       else if (test2Passed) "PASS / LOCKED"
                                       else "DELTA: %.1f° / 30°".format(shortestDiff),
                                color = themeColor,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFamily = FontFamily.Monospace,
                                letterSpacing = 0.5.sp,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                    }
                } else if (activePhase == 3) {
                    // PHASE 3: INTERACTIVE JOG CONTROLS (HOLD-TO-RUN)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // JOG LEFT TRACK
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(130.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (leftJogPressed) NeonGreenDim.copy(alpha = 0.25f) else DarkGreySurface)
                                .border(
                                    width = 1.5.dp,
                                    color = if (leftJogPressed) NeonGreen else if (leftJogTracked) NeonGreenDim.copy(alpha = 0.6f) else MediumGreyBorder,
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .pointerInput(Unit) {
                                    awaitPointerEventScope {
                                        while (true) {
                                            awaitFirstDown()
                                            leftJogPressed = true
                                            leftJogTracked = true
                                            waitForUpOrCancellation()
                                            leftJogPressed = false
                                            viewModel.sendMotorStop()
                                        }
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = "JOG LEFT",
                                    color = if (leftJogPressed) NeonGreen else TextLight,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace,
                                    letterSpacing = 1.sp
                                )
                                Text(
                                    text = "TRACK",
                                    color = if (leftJogPressed) NeonGreen else TextLight,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace,
                                    letterSpacing = 1.sp
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(if (leftJogPressed) NeonGreen else if (leftJogTracked) NeonGreenDim else Color.Gray)
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = if (leftJogPressed) "STREAMING..." else if (leftJogTracked) "VERIFIED" else "HOLD TO TEST",
                                    color = if (leftJogPressed) NeonGreen else if (leftJogTracked) NeonGreenDim else TextGrey,
                                    fontSize = 9.sp,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                        }

                        // JOG RIGHT TRACK
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(130.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (rightJogPressed) NeonGreenDim.copy(alpha = 0.25f) else DarkGreySurface)
                                .border(
                                    width = 1.5.dp,
                                    color = if (rightJogPressed) NeonGreen else if (rightJogTracked) NeonGreenDim.copy(alpha = 0.6f) else MediumGreyBorder,
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .pointerInput(Unit) {
                                    awaitPointerEventScope {
                                        while (true) {
                                            awaitFirstDown()
                                            rightJogPressed = true
                                            rightJogTracked = true
                                            waitForUpOrCancellation()
                                            rightJogPressed = false
                                            viewModel.sendMotorStop()
                                        }
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = "JOG RIGHT",
                                    color = if (rightJogPressed) NeonGreen else TextLight,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace,
                                    letterSpacing = 1.sp
                                )
                                Text(
                                    text = "TRACK",
                                    color = if (rightJogPressed) NeonGreen else TextLight,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace,
                                    letterSpacing = 1.sp
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(if (rightJogPressed) NeonGreen else if (rightJogTracked) NeonGreenDim else Color.Gray)
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = if (rightJogPressed) "STREAMING..." else if (rightJogTracked) "VERIFIED" else "HOLD TO TEST",
                                    color = if (rightJogPressed) NeonGreen else if (rightJogTracked) NeonGreenDim else TextGrey,
                                    fontSize = 9.sp,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                        }
                    }
                } else if (activePhase == 4) {
                    // PHASE 4: ODOMETRY & ENCODERS
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp)
                    ) {
                        // Real-Time Counters Visualizer
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            // Left Track Ticks Box
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(90.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(DarkGreySurface)
                                    .border(1.dp, if (leftTicks >= 8) NeonGreenDim.copy(alpha = 0.6f) else MediumGreyBorder, RoundedCornerShape(12.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = "LEFT TICKS",
                                        color = TextGrey,
                                        fontSize = 10.sp,
                                        fontFamily = FontFamily.Monospace
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "$leftTicks / 8",
                                        color = if (leftTicks >= 8) NeonGreen else themeColor,
                                        fontSize = 20.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = FontFamily.Monospace
                                    )
                                }
                            }

                            // Right Track Ticks Box
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(90.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(DarkGreySurface)
                                    .border(1.dp, if (rightTicks >= 8) NeonGreenDim.copy(alpha = 0.6f) else MediumGreyBorder, RoundedCornerShape(12.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = "RIGHT TICKS",
                                        color = TextGrey,
                                        fontSize = 10.sp,
                                        fontFamily = FontFamily.Monospace
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "$rightTicks / 8",
                                        color = if (rightTicks >= 8) NeonGreen else themeColor,
                                        fontSize = 20.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = FontFamily.Monospace
                                    )
                                }
                            }
                        }

                        // Hold-to-Run Pulse Buttons
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            // PULSE LEFT TRACK
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(100.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (leftPulsePressed) NeonGreenDim.copy(alpha = 0.25f) else DarkGreySurface)
                                    .border(
                                        width = 1.5.dp,
                                        color = if (leftPulsePressed) NeonGreen else if (leftTicks >= 8) NeonGreenDim.copy(alpha = 0.6f) else MediumGreyBorder,
                                        shape = RoundedCornerShape(12.dp)
                                    )
                                    .pointerInput(Unit) {
                                        awaitPointerEventScope {
                                            while (true) {
                                                awaitFirstDown()
                                                leftPulsePressed = true
                                                waitForUpOrCancellation()
                                                leftPulsePressed = false
                                                viewModel.sendMotorStop()
                                            }
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Text(
                                        text = "PULSE LEFT",
                                        color = if (leftPulsePressed) NeonGreen else TextLight,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = FontFamily.Monospace
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = if (leftPulsePressed) "PULSING..." else if (leftTicks >= 8) "VERIFIED" else "HOLD TO SPIN",
                                        color = if (leftPulsePressed) NeonGreen else if (leftTicks >= 8) NeonGreenDim else TextGrey,
                                        fontSize = 9.sp,
                                        fontFamily = FontFamily.Monospace
                                    )
                                }
                            }

                            // PULSE RIGHT TRACK
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(100.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (rightPulsePressed) NeonGreenDim.copy(alpha = 0.25f) else DarkGreySurface)
                                    .border(
                                        width = 1.5.dp,
                                        color = if (rightPulsePressed) NeonGreen else if (rightTicks >= 8) NeonGreenDim.copy(alpha = 0.6f) else MediumGreyBorder,
                                        shape = RoundedCornerShape(12.dp)
                                    )
                                    .pointerInput(Unit) {
                                        awaitPointerEventScope {
                                            while (true) {
                                                awaitFirstDown()
                                                rightPulsePressed = true
                                                waitForUpOrCancellation()
                                                rightPulsePressed = false
                                                viewModel.sendMotorStop()
                                            }
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Text(
                                        text = "PULSE RIGHT",
                                        color = if (rightPulsePressed) NeonGreen else TextLight,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = FontFamily.Monospace
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = if (rightPulsePressed) "PULSING..." else if (rightTicks >= 8) "VERIFIED" else "HOLD TO SPIN",
                                        color = if (rightPulsePressed) NeonGreen else if (rightTicks >= 8) NeonGreenDim else TextGrey,
                                        fontSize = 9.sp,
                                        fontFamily = FontFamily.Monospace
                                    )
                                }
                            }
                        }
                    }
                } else {
                    // PHASE 5: MANEUVER VERIFICATION (Left 90, Right 90, 180)
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp)
                    ) {
                        // Digital Compass HUD displaying live BNO055 orientation
                        Box(
                            modifier = Modifier
                                .size(150.dp)
                                .clip(RoundedCornerShape(75.dp))
                                .background(DarkGreySurface)
                                .border(2.dp, themeColor, RoundedCornerShape(75.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            // Dial Graphic with rotation
                            val headingAngleAnim by animateFloatAsState(
                                targetValue = if (isConnected) heading else 0f,
                                animationSpec = spring(stiffness = Spring.StiffnessLow),
                                label = "compass_rotation"
                            )

                            Canvas(modifier = Modifier.fillMaxSize().padding(10.dp)) {
                                val center = Offset(size.width / 2, size.height / 2)
                                val radius = size.minDimension / 2

                                // Draw compass tick marks
                                for (i in 0 until 360 step 30) {
                                    val angleRad = Math.toRadians((i - 90).toDouble())
                                    val startX = center.x + (radius - 8.dp.toPx()) * Math.cos(angleRad).toFloat()
                                    val startY = center.y + (radius - 8.dp.toPx()) * Math.sin(angleRad).toFloat()
                                    val endX = center.x + radius * Math.cos(angleRad).toFloat()
                                    val endY = center.y + radius * Math.sin(angleRad).toFloat()
                                    drawLine(
                                        color = themeColor.copy(alpha = 0.4f),
                                        start = Offset(startX, startY),
                                        end = Offset(endX, endY),
                                        strokeWidth = 1.dp.toPx()
                                    )
                                }

                                // Draw North pointer line rotating with the heading
                                val northAngleRad = Math.toRadians((headingAngleAnim - 90).toDouble())
                                val pointerEndX = center.x + (radius - 12.dp.toPx()) * Math.cos(northAngleRad).toFloat()
                                val pointerEndY = center.y + (radius - 12.dp.toPx()) * Math.sin(northAngleRad).toFloat()
                                drawLine(
                                    color = themeColor,
                                    start = center,
                                    end = Offset(pointerEndX, pointerEndY),
                                    strokeWidth = 3.dp.toPx()
                                )
                            }

                            // Dynamic Reading Text
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = if (!isConnected) "OFFLINE" else "${heading.toInt()}°",
                                    color = TextLight,
                                    fontSize = 24.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace
                                )
                                Text(
                                    text = "HEADING",
                                    color = themeColor.copy(alpha = 0.7f),
                                    fontSize = 8.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                        }

                        // Turn result telemetry display
                        LaunchedEffect(turnResult) {
                            if (turnResult.startsWith("TURN_DONE:")) {
                                turnResultMessage = "✓ TURN COMPLETE (${turnResult.substringAfter("TURN_DONE:")}°)"
                            } else if (turnResult.startsWith("TURN_TIMEOUT:")) {
                                turnResultMessage = "⚠ TIMEOUT (${turnResult.substringAfter("TURN_TIMEOUT:")})"
                            }
                        }

                        if (turnResultMessage.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = turnResultMessage,
                                color = if (turnResultMessage.startsWith("✓")) NeonGreen else NeonRed,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        // Macro Spin Turn Trigger Buttons
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // TURN LEFT 90
                            CyberButton(
                                text = "TURN L90",
                                enabled = isConnected,
                                glowColor = if (turnLeft90Clicked) NeonGreenGlow else themeGlow,
                                borderColor = if (turnLeft90Clicked) NeonGreen else themeColor,
                                textColor = if (turnLeft90Clicked) NeonGreen else TextLight,
                                modifier = Modifier.weight(1f)
                            ) {
                                turnLeft90Clicked = true
                                viewModel.sendTurnLeft90()
                            }

                            // TURN RIGHT 90
                            CyberButton(
                                text = "TURN R90",
                                enabled = isConnected,
                                glowColor = if (turnRight90Clicked) NeonGreenGlow else themeGlow,
                                borderColor = if (turnRight90Clicked) NeonGreen else themeColor,
                                textColor = if (turnRight90Clicked) NeonGreen else TextLight,
                                modifier = Modifier.weight(1f)
                            ) {
                                turnRight90Clicked = true
                                viewModel.sendTurnRight90()
                            }

                            // TURN 180
                            CyberButton(
                                text = "TURN 180",
                                enabled = isConnected,
                                glowColor = if (turn180Clicked) NeonGreenGlow else themeGlow,
                                borderColor = if (turn180Clicked) NeonGreen else themeColor,
                                textColor = if (turn180Clicked) NeonGreen else TextLight,
                                modifier = Modifier.weight(1f)
                            ) {
                                turn180Clicked = true
                                viewModel.sendTurn180()
                            }
                        }
                    }
                }
            }

            // 3. STEP-BY-STEP GUIDED INSTRUCTIONS CARD
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MediumGreyBorder, RoundedCornerShape(8.dp))
                    .background(DarkGreySurface)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (activePhase == 1) {
                    Text(
                        text = "PHASE 1: OBSTACLE DETECTION TEST",
                        color = themeColor,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 1.sp
                    )
                    
                    Text(
                        text = "1. Place a solid obstacle (hand, cardboard, wall) in front of the US-100 sonar sensor.",
                        color = TextGrey,
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace
                    )
                    
                    Text(
                        text = "2. Adjust the obstacle distance until the readout shows between 1 cm and 15 cm.",
                        color = TextGrey,
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace
                    )

                    Text(
                        text = "3. The verification button will automatically unlock when the safe detection zone is hit.",
                        color = TextGrey,
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace
                    )
                } else if (activePhase == 2) {
                    Text(
                        text = "SYSTEM TEST: PHASE 2/5",
                        color = themeColor,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 1.sp
                    )
                    Text(
                        text = "ANGULAR ORIENTATION (BNO055 IMU)",
                        color = TextLight,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )

                    Text(
                        text = "1. Physically rotate the robot tank chassis clockwise or counter-clockwise.",
                        color = TextGrey,
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace
                    )
                    
                    Text(
                        text = "2. Verify that the live digital heading updates smoothly in the compass display.",
                        color = TextGrey,
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace
                    )

                    Text(
                        text = "3. Complete a minimum rotation of 30.0° relative to your starting baseline (${"%.1f°".format(baselineHeading ?: 0f)}).",
                        color = TextGrey,
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace
                    )
                } else if (activePhase == 3) {
                    Text(
                        text = "SYSTEM TEST: PHASE 3/5",
                        color = themeColor,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 1.sp
                    )
                    Text(
                        text = "PROPULSION CHECK",
                        color = TextLight,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )

                    Text(
                        text = "Ensure the tank chassis is propped up on blocks so the tracks can spin freely. Press and hold each jog button to check motor response and rotation polarity.",
                        color = TextGrey,
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace
                    )
                } else if (activePhase == 4) {
                    Text(
                        text = "SYSTEM TEST: PHASE 4/5",
                        color = themeColor,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 1.sp
                    )
                    Text(
                        text = "ODOMETRY & ENCODERS",
                        color = TextLight,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )

                    Text(
                        text = "Hold the pulse buttons down to turn the wheels electrically. The A3144 sensors must smoothly count the 8 embedded magnets passing the chassis.",
                        color = TextGrey,
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace
                    )
                } else {
                    Text(
                        text = "SYSTEM TEST: PHASE 5/5",
                        color = themeColor,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 1.sp
                    )
                    Text(
                        text = "MANEUVER VERIFICATION",
                        color = TextLight,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )

                    Text(
                        text = "Trigger each macro turn command. Verify the tank chassis executes a zero-radius spin turn where tracks rotate in opposite directions.",
                        color = TextGrey,
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(PureBlack)
                        .border(1.dp, themeColorDim.copy(alpha = 0.5f), RoundedCornerShape(4.dp))
                        .padding(8.dp)
                ) {
                    Text(
                        text = if (activePhase == 1) "Verification: Distance readings are parsed directly from hardware US-100 UART telemetry."
                               else if (activePhase == 2) "Verification: Heading readings are parsed directly from BNO055 I2C absolute orientation telemetry."
                               else if (activePhase == 3) "Verification: Propulsion status verified manually via hold-to-run jog controls."
                               else if (activePhase == 4) "Verification: Odometry ticks parsed from A3144 Hall-Effect hardware falling-edge interrupts."
                               else "Verification: Live BNO055 absolute digital orientation heading feedback must update dynamically.",
                        color = themeColor.copy(alpha = 0.8f),
                        fontSize = 9.sp,
                        fontFamily = FontFamily.Monospace,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // 4. ACTION BUTTON
            CyberButton(
                text = if (activePhase == 1) {
                    if (isPhase1PassValid) "VERIFICATION: TEST PASSED" else "WAITING FOR DETECTOR RANGE..."
                } else if (activePhase == 2) {
                    if (test2Passed) "VERIFICATION: TEST PASSED" else "ROTATE CHASSIS >= 30° (CURRENT: ${shortestDiff.toInt()}°)"
                } else if (activePhase == 3) {
                    if (leftJogTracked && rightJogTracked) "TEST PASSED" else "JOG BOTH TRACKS TO VERIFY"
                } else if (activePhase == 4) {
                    if (leftTicks >= 8 && rightTicks >= 8) "TEST PASSED" else "WAITING FOR 8 PULSES..."
                } else {
                    if (turnLeft90Clicked && turnRight90Clicked && turn180Clicked) "FINISH SYSTEM TEST" else "EXECUTE ALL 3 MANEUVERS..."
                },
                enabled = isPassValid,
                glowColor = themeGlow,
                borderColor = if (isPassValid) themeColor else MediumGreyBorder,
                textColor = if (isPassValid) themeColor else TextGrey,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (activePhase == 1) {
                    activePhase = 2 // DisposableEffect handles stop/start
                } else if (activePhase == 2) {
                    activePhase = 3
                } else if (activePhase == 3) {
                    activePhase = 4
                } else if (activePhase == 4) {
                    activePhase = 5
                } else {
                    viewModel.sendStopWizard()
                    viewModel.resetTicks()
                    navController.popBackStack()
                }
            }
        }
    }
}
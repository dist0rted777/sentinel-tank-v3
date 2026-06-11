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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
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
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.sentinel.tank.ui.theme.DarkGreySurface
import com.sentinel.tank.ui.theme.MediumGreyBorder
import com.sentinel.tank.ui.theme.NeonGreen
import com.sentinel.tank.ui.theme.NeonGreenDim
import com.sentinel.tank.ui.theme.NeonGreenGlow
import com.sentinel.tank.ui.theme.PureBlack
import com.sentinel.tank.ui.theme.TextGrey
import com.sentinel.tank.ui.theme.TextLight
import com.sentinel.tank.viewmodel.ConnectionViewModel
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt

private data class DriveVector(
    val x: Float,
    val y: Float,
    val speedLevel: Int
)

@Composable
fun ManualControlHUDScreen(viewModel: ConnectionViewModel, navController: NavController) {
    val leftTicks by viewModel.leftTicks.collectAsState()
    val rightTicks by viewModel.rightTicks.collectAsState()
    val obstacleEstopEvents by viewModel.obstacleEstopEvents.collectAsState()

    var joystickX by remember { mutableFloatStateOf(0.0f) }
    var joystickY by remember { mutableFloatStateOf(0.0f) }
    var joystickActive by remember { mutableStateOf(false) }
    var speedLevel by remember { mutableIntStateOf(3) }
    var isLocked by remember { mutableStateOf(false) }
    var lockoutCountdown by remember { mutableIntStateOf(0) }
    var lockoutCycle by remember { mutableIntStateOf(0) }
    var handledEstopEvent by remember { mutableIntStateOf(obstacleEstopEvents) }
    val latestDrive = rememberUpdatedState(DriveVector(joystickX, joystickY, speedLevel))

    DisposableEffect(Unit) {
        viewModel.sendStartHud()
        onDispose {
            // Don't tear down HUD if patrol is actively running — that would halt motors
            // mid-patrol if the user navigates away or Android pauses the activity.
            // Error states are not in flight, so they tear down like IDLE.
            val ps = viewModel.patrolState.value
            if (ps == com.sentinel.tank.viewmodel.PatrolState.IDLE ||
                ps == com.sentinel.tank.viewmodel.PatrolState.ERROR_TIMEOUT ||
                ps == com.sentinel.tank.viewmodel.PatrolState.ERROR_NODE_FAILED) {
                viewModel.sendDriveStop()
                viewModel.sendStopHud()
            }
        }
    }

    LaunchedEffect(obstacleEstopEvents) {
        if (obstacleEstopEvents > handledEstopEvent) {
            handledEstopEvent = obstacleEstopEvents
            joystickX = 0.0f
            joystickY = 0.0f
            joystickActive = false
            isLocked = true
            lockoutCountdown = 3
            lockoutCycle += 1
            viewModel.sendDriveStop()
        }
    }

    LaunchedEffect(lockoutCycle) {
        if (lockoutCycle == 0) return@LaunchedEffect

        isLocked = true
        for (secondsRemaining in 3 downTo 1) {
            lockoutCountdown = secondsRemaining
            delay(1000)
        }
        lockoutCountdown = 0
        isLocked = false
    }

    LaunchedEffect(joystickActive, isLocked) {
        if (joystickActive && !isLocked) {
            while (true) {
                val drive = latestDrive.value
                viewModel.sendDriveCommand(drive.x, drive.y, drive.speedLevel)
                delay(50)
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PureBlack)
            .drawWithContent {
                drawContent()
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
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            HudTopBar(
                leftTicks = rollingTick(leftTicks),
                rightTicks = rollingTick(rightTicks),
                joystickX = joystickX,
                joystickY = joystickY,
                onBack = { navController.popBackStack() }
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                DynamicJoystick(
                    xAxis = joystickX,
                    yAxis = joystickY,
                    active = joystickActive,
                    locked = isLocked,
                    onAxisChange = { x, y ->
                        joystickX = x
                        joystickY = y
                    },
                    onActiveChange = { active ->
                        joystickActive = active
                    },
                    onReleased = {
                        joystickX = 0.0f
                        joystickY = 0.0f
                        joystickActive = false
                        viewModel.sendDriveStop()
                    }
                )
            }

            SpeedLevelSlider(
                level = speedLevel,
                locked = isLocked,
                onLevelChange = { speedLevel = it },
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(14.dp))

            HudCyberButton(
                text = "ENTER PATH PLANNING",
                modifier = Modifier.fillMaxWidth(),
                enabled = !isLocked,
                borderColor = NeonGreen,
                textColor = NeonGreen,
                glowColor = NeonGreenGlow,
                onClick = { navController.navigate("path_planning_screen") }
            )
        }

        if (isLocked) {
            EmergencyStopOverlay(lockoutCountdown = lockoutCountdown)
        }
    }
}

@Composable
private fun HudTopBar(
    leftTicks: Int,
    rightTicks: Int,
    joystickX: Float,
    joystickY: Float,
    onBack: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            HudCyberButton(
                text = "< BACK",
                modifier = Modifier.width(92.dp),
                enabled = true,
                borderColor = MediumGreyBorder,
                textColor = TextLight,
                glowColor = Color(0x11888888),
                onClick = onBack
            )

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "MANUAL CONTROL HUD",
                    color = NeonGreen,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 1.6.sp
                )
                Text(
                    text = "50MS DRIVE STREAM / RAW UDP",
                    color = TextGrey,
                    fontSize = 9.sp,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 1.sp
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            TickReadout(
                label = "LEFT WHEEL",
                value = leftTicks,
                modifier = Modifier.weight(1f)
            )
            TickReadout(
                label = "RIGHT WHEEL",
                value = rightTicks,
                modifier = Modifier.weight(1f)
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(DarkGreySurface, RoundedCornerShape(6.dp))
                .border(1.dp, MediumGreyBorder, RoundedCornerShape(6.dp))
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            HudAxisText(label = "X STEER", value = joystickX)
            HudAxisText(label = "Y THROTTLE", value = joystickY)
        }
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
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun TickReadout(label: String, value: Int, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .height(74.dp)
            .background(PureBlack, RoundedCornerShape(8.dp))
            .border(1.dp, NeonGreenDim, RoundedCornerShape(8.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label,
            color = TextGrey,
            fontSize = 10.sp,
            fontFamily = FontFamily.Monospace,
            letterSpacing = 1.sp
        )
        Text(
            text = value.toString().padStart(2, '0'),
            color = NeonGreen,
            fontSize = 24.sp,
            fontWeight = FontWeight.Black,
            fontFamily = FontFamily.Monospace
        )
    }
}

@Composable
private fun HudAxisText(label: String, value: Float) {
    Text(
        text = "$label ${String.format(Locale.US, "%+.2f", value)}",
        color = TextLight,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        fontFamily = FontFamily.Monospace
    )
}

@Composable
private fun DynamicJoystick(
    xAxis: Float,
    yAxis: Float,
    active: Boolean,
    locked: Boolean,
    onAxisChange: (Float, Float) -> Unit,
    onActiveChange: (Boolean) -> Unit,
    onReleased: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(286.dp)
            .pointerInput(locked) {
                if (locked) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent()
                            event.changes.forEach { it.consume() }
                        }
                    }
                } else {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        onActiveChange(true)
                        val initialAxes = axesFromTouch(down.position, size)
                        onAxisChange(initialAxes.first, initialAxes.second)
                        drag(down.id) { change ->
                            val axes = axesFromTouch(change.position, size)
                            onAxisChange(axes.first, axes.second)
                            change.consume()
                        }
                        onReleased()
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val accentColor = if (locked) Color(0xFFFF2A2A) else NeonGreen
            val glowColor = if (locked) Color(0x33FF2A2A) else NeonGreenGlow
            val center = Offset(size.width / 2f, size.height / 2f)
            val outerRadius = size.minDimension * 0.46f
            val motionRadius = size.minDimension * 0.34f
            val thumbRadius = size.minDimension * 0.105f
            val thumbCenter = center + Offset(xAxis * motionRadius, -yAxis * motionRadius)

            drawCircle(
                color = glowColor.copy(alpha = if (active) 1.0f else 0.45f),
                radius = outerRadius,
                center = center
            )
            drawCircle(
                color = if (locked) Color(0x88FF2A2A) else NeonGreenDim,
                radius = outerRadius,
                center = center,
                style = Stroke(width = 2.dp.toPx())
            )
            drawCircle(
                color = MediumGreyBorder,
                radius = motionRadius,
                center = center,
                style = Stroke(
                    width = 1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f)
                )
            )
            drawLine(
                color = Color(0x5500FF66),
                start = Offset(center.x - outerRadius, center.y),
                end = Offset(center.x + outerRadius, center.y),
                strokeWidth = 1.dp.toPx()
            )
            drawLine(
                color = Color(0x5500FF66),
                start = Offset(center.x, center.y - outerRadius),
                end = Offset(center.x, center.y + outerRadius),
                strokeWidth = 1.dp.toPx()
            )
            drawLine(
                color = accentColor.copy(alpha = if (active) 0.9f else 0.35f),
                start = center,
                end = thumbCenter,
                strokeWidth = 3.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawCircle(
                color = DarkGreySurface,
                radius = thumbRadius * 1.18f,
                center = thumbCenter
            )
            drawCircle(
                color = accentColor,
                radius = thumbRadius,
                center = thumbCenter,
                style = Stroke(width = 3.dp.toPx())
            )
            drawCircle(
                color = accentColor.copy(alpha = if (active) 0.35f else 0.16f),
                radius = thumbRadius * 0.72f,
                center = thumbCenter
            )
        }
    }
}

@Composable
private fun SpeedLevelSlider(
    level: Int,
    locked: Boolean,
    onLevelChange: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val accentColor = if (locked) Color(0xFFFF2A2A) else NeonGreen

    Column(
        modifier = modifier
            .background(DarkGreySurface, RoundedCornerShape(10.dp))
            .border(1.dp, MediumGreyBorder, RoundedCornerShape(10.dp))
            .padding(horizontal = 18.dp, vertical = 14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "MAX SPEED",
                color = TextGrey,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                letterSpacing = 1.2.sp
            )
            Text(
                text = "LEVEL $level / 5",
                color = accentColor,
                fontSize = 13.sp,
                fontWeight = FontWeight.Black,
                fontFamily = FontFamily.Monospace
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .pointerInput(locked) {
                    if (locked) {
                        awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent()
                                event.changes.forEach { it.consume() }
                            }
                        }
                        return@pointerInput
                    }

                    fun levelFromX(x: Float): Int {
                        val horizontalInset = 16.dp.toPx()
                        val startX = horizontalInset
                        val endX = size.width - horizontalInset
                        val fraction = ((x - startX) / (endX - startX)).coerceIn(0f, 1f)
                        return (1 + (fraction * 4f).roundToInt()).coerceIn(1, 5)
                    }

                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        onLevelChange(levelFromX(down.position.x))
                        drag(down.id) { change ->
                            onLevelChange(levelFromX(change.position.x))
                            change.consume()
                        }
                    }
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val y = size.height / 2f
                val horizontalInset = 16.dp.toPx()
                val startX = horizontalInset
                val endX = size.width - horizontalInset
                val activeX = startX + ((level - 1) / 4f) * (endX - startX)

                drawLine(
                    color = MediumGreyBorder,
                    start = Offset(startX, y),
                    end = Offset(endX, y),
                    strokeWidth = 4.dp.toPx(),
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = accentColor,
                    start = Offset(startX, y),
                    end = Offset(activeX, y),
                    strokeWidth = 6.dp.toPx(),
                    cap = StrokeCap.Round
                )
                repeat(5) { index ->
                    val tickX = startX + (index / 4f) * (endX - startX)
                    val tickLevel = index + 1
                    val selected = tickLevel <= level
                    drawCircle(
                        color = if (selected) accentColor else TextGrey,
                        radius = if (tickLevel == level) 7.dp.toPx() else 4.dp.toPx(),
                        center = Offset(tickX, y)
                    )
                }
            }
        }
    }
}

@Composable
private fun HudCyberButton(
    text: String,
    modifier: Modifier = Modifier,
    enabled: Boolean,
    borderColor: Color,
    textColor: Color,
    glowColor: Color,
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
            drawRoundRect(
                color = glowColor,
                size = Size(size.width, size.height),
                cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
            )
            val length = 12.dp.toPx()
            val stroke = 3.dp.toPx()
            drawLine(borderColor, Offset(0f, 0f), Offset(length, 0f), stroke)
            drawLine(borderColor, Offset(0f, 0f), Offset(0f, length), stroke)
            drawLine(borderColor, Offset(size.width, size.height), Offset(size.width - length, size.height), stroke)
            drawLine(borderColor, Offset(size.width, size.height), Offset(size.width, size.height - length), stroke)
        }
        Text(
            text = text,
            color = textColor,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace,
            letterSpacing = 1.4.sp,
            textAlign = TextAlign.Center
        )
    }
}

private fun axesFromTouch(position: Offset, size: IntSize): Pair<Float, Float> {
    val center = Offset(size.width / 2f, size.height / 2f)
    val motionRadius = min(size.width, size.height) * 0.34f
    if (motionRadius <= 0f) return 0.0f to 0.0f

    val rawDx = position.x - center.x
    val rawDy = position.y - center.y
    val distance = hypot(rawDx, rawDy)
    val scale = if (distance > motionRadius) motionRadius / distance else 1.0f
    val clampedDx = rawDx * scale
    val clampedDy = rawDy * scale

    val xAxis = (clampedDx / motionRadius).coerceIn(-1.0f, 1.0f)
    val yAxis = (-clampedDy / motionRadius).coerceIn(-1.0f, 1.0f)
    return xAxis to yAxis
}

private fun rollingTick(rawTicks: Int): Int {
    if (rawTicks <= 0) return 0
    return ((rawTicks - 1) % 10) + 1
}

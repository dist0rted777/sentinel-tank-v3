package com.sentinel.tank.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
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

// Yellow colors for medium battery charge level
val NeonYellow = Color(0xFFFFCC00)
val NeonYellowDim = Color(0xFFB38F00)
val NeonYellowGlow = Color(0x33FFCC00)

@Composable
fun DiagnosticsScreen(viewModel: ConnectionViewModel, navController: NavController) {
    val voltage by viewModel.batteryVoltage.collectAsState()
    val percentage by viewModel.batteryPercentage.collectAsState()
    val connectionState by viewModel.connectionState.collectAsState()
    val isConnected = connectionState == com.sentinel.tank.viewmodel.ConnectionStatus.CONNECTED

    val calibSys by viewModel.calibSys.collectAsState()
    val calibGyro by viewModel.calibGyro.collectAsState()
    val calibAccel by viewModel.calibAccel.collectAsState()
    val calibMag by viewModel.calibMag.collectAsState()
    val calibStatus by viewModel.calibStatus.collectAsState()
    val turnCalibStatus by viewModel.turnCalibStatus.collectAsState()

    // Set up navigation-bound UDP control listeners
    DisposableEffect(Unit) {
        viewModel.sendStartDiag() // Request telemetry broadcast immediately on entrance
        onDispose {
            viewModel.sendStopDiag() // Shut off telemetry broadcast immediately on departure
        }
    }

    // Determine color state based on raw voltage rules
    val statusColor = when {
        !isConnected -> TextGrey
        voltage >= 25.2f -> NeonGreen
        voltage >= 22.8f -> NeonYellow
        else -> NeonRed
    }

    val statusColorDim = when {
        !isConnected -> MediumGreyBorder
        voltage >= 25.2f -> NeonGreenDim
        voltage >= 22.8f -> NeonYellowDim
        else -> NeonRedDim
    }

    val glowColor = when {
        !isConnected -> Color.Transparent
        voltage >= 25.2f -> NeonGreenGlow
        voltage >= 22.8f -> NeonYellowGlow
        else -> NeonRedGlow
    }

    val infiniteTransition = rememberInfiniteTransition(label = "breathing")
    val alphaAnim by infiniteTransition.animateFloat(
        initialValue = 0.3f,
        targetValue = 0.7f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "alpha"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PureBlack)
            .drawWithContent {
                drawContent()
                val gridSpacing = 40.dp.toPx()
                // Cyber background grid lines
                var y = 0f
                while (y < size.height) {
                    drawLine(
                        color = Color(0x0600FF66),
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1f
                    )
                    y += gridSpacing
                }
                var x = 0f
                while (x < size.width) {
                    drawLine(
                        color = Color(0x0600FF66),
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
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            
            // 1. TOP NAVIGATION BACK BAR
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Back Button
                CyberButton(
                    text = "< BACK",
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
                        .border(1.dp, statusColorDim, RoundedCornerShape(4.dp))
                        .background(DarkGreySurface)
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = "SYS DIAGNOSTICS",
                        color = statusColor,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 1.sp
                    )
                }
            }

            // 2. MIDDLE SCREEN: BATTERY COMPONENT
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MediumGreyBorder, RoundedCornerShape(8.dp))
                    .background(DarkGreySurface)
                    .padding(24.dp)
            ) {
                Text(
                    text = "INA266 REAL-TIME POWER BUS",
                    color = TextGrey,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 1.sp
                )

                Spacer(modifier = Modifier.height(30.dp))

                // Custom Battery Visual Icon (Horizontal cell shape)
                Box(
                    modifier = Modifier
                        .width(180.dp)
                        .height(80.dp),
                    contentAlignment = Alignment.Center
                ) {
                    // Pulse Glow in background
                    if (isConnected) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            drawRoundRect(
                                color = glowColor.copy(alpha = glowColor.alpha * alphaAnim),
                                size = size,
                                cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
                            )
                        }
                    }

                    // Main Battery Body
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val stroke = 3.dp.toPx()
                        val capWidth = 10.dp.toPx()
                        val capHeight = 30.dp.toPx()
                        
                        // Battery Outer Border Box
                        drawRoundRect(
                            color = statusColor,
                            topLeft = Offset(0f, 0f),
                            size = Size(size.width - capWidth, size.height),
                            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
                            style = androidx.compose.ui.graphics.drawscope.Stroke(width = stroke)
                        )

                        // Battery Plus Terminal Cap
                        drawRoundRect(
                            color = statusColor,
                            topLeft = Offset(size.width - capWidth, (size.height - capHeight) / 2),
                            size = Size(capWidth, capHeight),
                            cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                        )

                        // Internal Energy Level Bar
                        if (isConnected && percentage > 0) {
                            val innerPadding = 8.dp.toPx()
                            val fillWidthMax = size.width - capWidth - (innerPadding * 2)
                            val fillWidth = fillWidthMax * (percentage / 100f)
                            val fillHeight = size.height - (innerPadding * 2)

                            drawRoundRect(
                                color = statusColor,
                                topLeft = Offset(innerPadding, innerPadding),
                                size = Size(fillWidth, fillHeight),
                                cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(30.dp))

                // Text Readouts
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = if (isConnected) {
                            "BATTERY VOLTAGE: ${String.format("%.2f", voltage)}V"
                        } else {
                            "BATTERY VOLTAGE: N/A"
                        },
                        color = TextLight,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 1.sp
                    )

                    Text(
                        text = if (isConnected) {
                            "BATTERY LEVEL: $percentage%"
                        } else {
                            "CONNECTION OFFLINE"
                        },
                        color = statusColor,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 1.sp
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))

                // Diagnostic Telemetry metadata
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(PureBlack)
                        .border(1.dp, MediumGreyBorder, RoundedCornerShape(4.dp))
                        .padding(12.dp)
                ) {
                    DiagnosticRow(label = "TELEMETRY MODE", value = if (isConnected) "ON-DEMAND ACTIVE" else "INACTIVE")
                    DiagnosticRow(label = "POLLING INTERVAL", value = "1000ms")
                    DiagnosticRow(
                        label = "CHARGE STATE", 
                        value = when {
                            !isConnected -> "UNKNOWN"
                            voltage >= 25.2f -> "FULL"
                            voltage >= 22.8f -> "NOMINAL"
                            else -> "CRITICAL CHARGE REQUIRED"
                        },
                        valueColor = statusColor
                    )
                }
            }

            // 3. BNO055 CALIBRATION PANEL
            BnoCalibrationPanel(
                sys = calibSys,
                gyro = calibGyro,
                accel = calibAccel,
                mag = calibMag,
                status = calibStatus,
                isConnected = isConnected,
                onSave = { viewModel.sendCalibSave() },
                onClear = { viewModel.sendCalibClear() },
                onStatusConsumed = { viewModel.clearCalibStatus() }
            )

            // 4. TURN ENCODER CALIBRATION PANEL
            TurnCalibrationPanel(
                status = turnCalibStatus,
                isConnected = isConnected,
                onCalibrate = { viewModel.sendCalibrateTurn() }
            )

            // 5. BOTTOM: SYSTEM TEST ACTION
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "WARNING: Verification requires active US-100 sonar sensor.",
                    color = NeonRed.copy(alpha = 0.8f),
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    textAlign = TextAlign.Center
                )

                CyberButton(
                    text = "BEGIN SYSTEM TEST",
                    enabled = isConnected,
                    glowColor = NeonGreenGlow,
                    borderColor = if (isConnected) NeonGreen else MediumGreyBorder,
                    textColor = if (isConnected) NeonGreen else TextGrey
                ) {
                    navController.navigate("test_wizard_screen")
                }
            }
        }
    }
}

// Wrapper for Diagnostics CyberButton to allow layout parameter injection
@Composable
fun CyberButton(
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

/**
 * BNO055 IMU calibration panel.
 *
 * Each of the four BNO055 channels reports a 0–3 calibration level. The system
 * level emerges from gyro + accel + mag fusion, so the user can only directly
 * affect the latter three:
 *   GYRO  — keep still for ~5 s
 *   ACCEL — place flat then on each of the 6 sides for ~2 s each
 *   MAG   — figure-8 motion in the air
 *
 * SAVE is only enabled when sys ≥ 2 (firmware also enforces this).
 */
@Composable
private fun BnoCalibrationPanel(
    sys: Int,
    gyro: Int,
    accel: Int,
    mag: Int,
    status: String?,
    isConnected: Boolean,
    onSave: () -> Unit,
    onClear: () -> Unit,
    onStatusConsumed: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MediumGreyBorder, RoundedCornerShape(8.dp))
            .background(DarkGreySurface)
            .padding(20.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "BNO055 IMU CALIBRATION",
                color = TextGrey,
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                letterSpacing = 1.sp
            )
            val fullyCal = sys == 3 && gyro == 3 && accel == 3 && mag == 3
            Text(
                text = if (fullyCal) "FULLY CALIBRATED" else "CALIBRATING...",
                color = if (fullyCal) NeonGreen else NeonYellow,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                letterSpacing = 1.sp
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        CalibBar(label = "SYS", level = sys)
        CalibBar(label = "GYRO", level = gyro)
        CalibBar(label = "ACCEL", level = accel)
        CalibBar(label = "MAG", level = mag)

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = "GYRO: keep still ~5s. ACCEL: rest flat, then on each of 6 sides. MAG: slow figure-8 in air.",
            color = TextGrey.copy(alpha = 0.75f),
            fontSize = 9.sp,
            fontFamily = FontFamily.Monospace,
            lineHeight = 13.sp
        )

        Spacer(modifier = Modifier.height(16.dp))

        val saveEnabled = isConnected && sys >= 2
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CyberButton(
                text = "SAVE TO NVS",
                enabled = saveEnabled,
                glowColor = NeonGreenGlow,
                borderColor = if (saveEnabled) NeonGreen else MediumGreyBorder,
                textColor = if (saveEnabled) NeonGreen else TextGrey,
                modifier = Modifier.weight(1f),
                onClick = onSave
            )
            CyberButton(
                text = "CLEAR NVS",
                enabled = isConnected,
                glowColor = NeonRedGlow,
                borderColor = if (isConnected) NeonRed else MediumGreyBorder,
                textColor = if (isConnected) NeonRed else TextGrey,
                modifier = Modifier.weight(1f),
                onClick = onClear
            )
        }

        if (status != null) {
            Spacer(modifier = Modifier.height(10.dp))
            val (statusText, statusColor) = when {
                status == "SAVED" -> "✓ Calibration persisted to NVS" to NeonGreen
                status == "CLEARED" -> "✓ NVS cleared. Re-calibrate on next boot." to NeonYellow
                status == "CALIB_ERROR:no_bno" -> "✗ BNO055 not initialized" to NeonRed
                status == "CALIB_ERROR:not_ready" -> "✗ System cal too low (need sys ≥ 2)" to NeonRed
                status == "CALIB_ERROR:nvs_write" -> "✗ NVS write failed" to NeonRed
                else -> "✗ $status" to NeonRed
            }
            Text(
                text = statusText,
                color = statusColor,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
            // Auto-clear status after 4 s so the panel doesn't pin a stale notice.
            LaunchedEffect(status) {
                delay(4000)
                onStatusConsumed()
            }
        }
    }
}

/**
 * Turn-encoder calibration panel.
 *
 * Triggers the firmware's CMD_CALIB_TURN routine: the tank spins a full 360°
 * in place while counting encoder ticks, derives ticks-per-degree, and stores
 * it in NVS. Turns then decelerate to a creep speed before the target heading
 * instead of overshooting at full speed.
 */
@Composable
private fun TurnCalibrationPanel(
    status: String?,
    isConnected: Boolean,
    onCalibrate: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MediumGreyBorder, RoundedCornerShape(8.dp))
            .background(DarkGreySurface)
            .padding(20.dp)
    ) {
        Text(
            text = "TURN ENCODER CALIBRATION",
            color = TextGrey,
            fontSize = 11.sp,
            fontFamily = FontFamily.Monospace,
            letterSpacing = 1.sp
        )

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = "WARNING: the tank will physically spin a full 360° in place. Run on the patrol surface with clear space around it.",
            color = NeonYellow.copy(alpha = 0.85f),
            fontSize = 9.sp,
            fontFamily = FontFamily.Monospace,
            lineHeight = 13.sp
        )

        Spacer(modifier = Modifier.height(16.dp))

        CyberButton(
            text = "CALIBRATE TURNS (360° SPIN)",
            enabled = isConnected,
            glowColor = NeonYellowGlow,
            borderColor = if (isConnected) NeonYellow else MediumGreyBorder,
            textColor = if (isConnected) NeonYellow else TextGrey,
            modifier = Modifier.fillMaxWidth(),
            onClick = onCalibrate
        )

        if (status != null) {
            Spacer(modifier = Modifier.height(10.dp))
            val statusColor = when {
                status.startsWith("Turn calibrated") -> NeonGreen
                status.startsWith("Calibrating") -> NeonYellow
                else -> NeonRed
            }
            Text(
                text = status,
                color = statusColor,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun CalibBar(label: String, level: Int) {
    val safe = level.coerceIn(0, 3)
    val color = when (safe) {
        3 -> NeonGreen
        2 -> NeonYellow
        else -> NeonRed
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            color = TextLight,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace,
            modifier = Modifier.width(56.dp)
        )
        Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            repeat(3) { index ->
                val filled = index < safe
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(10.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(if (filled) color else PureBlack)
                        .border(
                            1.dp,
                            if (filled) color else MediumGreyBorder,
                            RoundedCornerShape(2.dp)
                        )
                )
            }
        }
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = "$safe/3",
            color = color,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace,
            modifier = Modifier.width(28.dp),
            textAlign = TextAlign.End
        )
    }
}

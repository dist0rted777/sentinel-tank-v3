package com.sentinel.tank.ui.screens

import android.widget.Toast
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import com.sentinel.tank.viewmodel.ConnectionStatus
import com.sentinel.tank.viewmodel.ConnectionViewModel

import androidx.navigation.NavController

@Composable
fun LandingScreen(viewModel: ConnectionViewModel, navController: NavController) {
    val connectionState by viewModel.connectionState.collectAsState()
    val lastHeartbeat by viewModel.lastHeartbeatTime.collectAsState()
    val remoteIP by viewModel.remoteAddress.collectAsState()
    val context = LocalContext.current

    val isConnected = connectionState == ConnectionStatus.CONNECTED
    val stateColor = if (isConnected) NeonGreen else NeonRed
    val stateColorDim = if (isConnected) NeonGreenDim else NeonRedDim
    val glowColor = if (isConnected) NeonGreenGlow else NeonRedGlow

    // Setup pulsing animation for the connection glow
    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val pulseGlowAlpha by infiniteTransition.animateFloat(
        initialValue = 0.2f,
        targetValue = 0.9f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "alpha"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PureBlack)
            // Cyberpunk grid background lines
            .drawWithContent {
                drawContent()
                val gridSpacing = 40.dp.toPx()
                // Horizontal lines
                var y = 0f
                while (y < size.height) {
                    drawLine(
                        color = Color(0x0A00FF66),
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1f
                    )
                    y += gridSpacing
                }
                // Vertical lines
                var x = 0f
                while (x < size.width) {
                    drawLine(
                        color = Color(0x0A00FF66),
                        start = Offset(x, 0f),
                        end = Offset(x, size.height),
                        strokeWidth = 1f
                    )
                    x += gridSpacing
                }
            }
    ) {
        // Main Tech Container
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            
            // 1. TOP HEADER / TITLE
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 40.dp)
            ) {
                // Outer cyber border styling
                Box(
                    modifier = Modifier
                        .border(1.dp, stateColorDim, RoundedCornerShape(4.dp))
                        .background(DarkGreySurface)
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "SENTINEL COMMAND CENTER",
                        color = stateColor,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 2.sp,
                        textAlign = TextAlign.Center
                    )
                }
                
                Spacer(modifier = Modifier.height(8.dp))
                
                Text(
                    text = "MOBILE CONTROLLER HANDSHAKE PROT. v1.0.0",
                    color = TextGrey,
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 1.sp
                )
            }

            // 2. MIDDLE DIAGNOSTIC RADAR & STATE HIGHLIGHT
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MediumGreyBorder, RoundedCornerShape(8.dp))
                    .background(DarkGreySurface)
                    .padding(24.dp)
            ) {
                // Connection Status Pulse Dot
                Box(
                    modifier = Modifier.size(120.dp),
                    contentAlignment = Alignment.Center
                ) {
                    // Outer Pulsing Glow Circle
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawCircle(
                            color = glowColor,
                            radius = (size.minDimension / 2.5f) * pulseGlowAlpha
                        )
                    }
                    // Solid Indicator Core
                    Canvas(modifier = Modifier.size(24.dp)) {
                        drawCircle(
                            color = stateColor,
                            radius = size.minDimension / 2
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Connection status state text
                Text(
                    text = if (isConnected) "SYSTEM ONLINE" else "DISCONNECTED",
                    color = stateColor,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 1.5.sp
                )

                Spacer(modifier = Modifier.height(12.dp))

                // Underline spacer
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth(0.4f)
                        .height(2.dp)
                ) {
                    drawLine(
                        color = stateColorDim,
                        start = Offset(0f, 0f),
                        end = Offset(size.width, 0f),
                        strokeWidth = 4f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f)
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Technical Diagnostic Metadata
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(PureBlack)
                        .border(1.dp, MediumGreyBorder, RoundedCornerShape(4.dp))
                        .padding(16.dp)
                ) {
                    DiagnosticRow(label = "SSID", value = "SENTINEL TANK")
                    DiagnosticRow(label = "GATEWAY", value = "192.168.4.1")
                    DiagnosticRow(label = "LOCAL UDP PORT", value = "4210")
                    DiagnosticRow(
                        label = "ESP STATUS", 
                        value = if (isConnected) "BROADCASTING" else "IDLE / SCANNING"
                    )
                    DiagnosticRow(
                        label = "ESTABLISHED IP", 
                        value = remoteIP ?: "N/A",
                        valueColor = if (isConnected) NeonGreen else TextLight
                    )
                    DiagnosticRow(
                        label = "LAST HEARTBEAT",
                        value = if (lastHeartbeat > 0) "${(android.os.SystemClock.elapsedRealtime() - lastHeartbeat) / 1000}s ago" else "NEVER",
                        valueColor = if (isConnected) NeonGreen else TextLight
                    )
                }
            }

            // 3. BOTTOM BUTTONS (ENTER & SETTINGS)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // ENTER Button
                CyberButton(
                    text = "ENTER CONTROL HUD",
                    enabled = isConnected,
                    glowColor = glowColor,
                    borderColor = if (isConnected) NeonGreen else MediumGreyBorder,
                    textColor = if (isConnected) NeonGreen else TextGrey
                ) {
                    Toast.makeText(context, "Handshake verified. Launching Interface...", Toast.LENGTH_SHORT).show()
                    navController.navigate("manual_control_hud_screen")
                }

                // SETTINGS Button
                CyberButton(
                    text = "DIAGNOSTICS & SETTINGS",
                    enabled = true,
                    glowColor = Color(0x1A888888),
                    borderColor = MediumGreyBorder,
                    textColor = TextLight
                ) {
                    navController.navigate("diagnostics_screen")
                }
            }
        }
    }
}

@Composable
fun DiagnosticRow(
    label: String, 
    value: String, 
    valueColor: Color = TextLight
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = "$label:",
            color = TextGrey,
            fontSize = 11.sp,
            fontFamily = FontFamily.Monospace
        )
        Text(
            text = value,
            color = valueColor,
            fontSize = 11.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun CyberButton(
    text: String,
    enabled: Boolean,
    glowColor: Color,
    borderColor: Color,
    textColor: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(if (enabled) DarkGreySurface else PureBlack)
            .border(1.dp, borderColor, RoundedCornerShape(6.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        // Cyber tech corners
        Canvas(modifier = Modifier.fillMaxSize()) {
            val length = 12.dp.toPx()
            val stroke = 3.dp.toPx()
            if (enabled) {
                // Top-Left corner tag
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
                // Bottom-Right corner tag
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
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace,
            letterSpacing = 1.5.sp
        )
    }
}

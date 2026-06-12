package com.sentinel.tank.viewmodel

import android.os.SystemClock
import android.util.Log
import androidx.compose.runtime.mutableStateListOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sentinel.tank.model.Waypoint
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.SocketException
import java.net.SocketTimeoutException
import java.util.Locale
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicReference

enum class ConnectionStatus {
    CONNECTED,
    DISCONNECTED
}

enum class RecordingState {
    IDLE,
    RECORDING,
    RECORDING_STOPPED
}

enum class PatrolState {
    IDLE,
    MOVING_B_TO_A,
    PIVOTING_AT_A,
    MOVING_A_TO_B,
    PIVOTING_AT_B,
    ERROR_TIMEOUT,
    ERROR_NODE_FAILED
}

/**
 * Immutable telemetry snapshot cache. Written atomically into a StateFlow by the UDP
 * listener thread; read safely from any thread.
 *
 * Timestamps use SystemClock.elapsedRealtime() so isStale() is unaffected by wall-clock
 * adjustments (NTP, manual time changes).
 */
data class TelemetrySnapshot(
    val absoluteLeftTicks: Int = 0,
    val absoluteRightTicks: Int = 0,
    val headingDeg: Float = 0.0f,
    val arrivalTimestampMs: Long = 0L
) {
    /** Returns true if the data is older than 500ms relative to the monotonic clock. */
    fun isStale(): Boolean {
        if (arrivalTimestampMs == 0L) return true
        return SystemClock.elapsedRealtime() - arrivalTimestampMs > 500L
    }
}

class ConnectionViewModel : ViewModel() {

    private val TAG = "SentinelConnectionVM"
    private val UDP_PORT = 4210
    private val TIMEOUT_LIMIT_MS = 3000L

    // UI Connection State
    private val _connectionState = MutableStateFlow(ConnectionStatus.DISCONNECTED)
    val connectionState: StateFlow<ConnectionStatus> = _connectionState.asStateFlow()

    // Battery & Telemetry States
    private val _batteryVoltage = MutableStateFlow(0.0f)
    val batteryVoltage: StateFlow<Float> = _batteryVoltage.asStateFlow()

    private val _batteryPercentage = MutableStateFlow(0)
    val batteryPercentage: StateFlow<Int> = _batteryPercentage.asStateFlow()

    // Obstacle range tracking state
    private val _obstacleDistance = MutableStateFlow(-1)
    val obstacleDistance: StateFlow<Int> = _obstacleDistance.asStateFlow()

    // Monotonic E-Stop event counter for one-shot HUD lockouts
    private val _obstacleEstopEvents = MutableStateFlow(0)
    val obstacleEstopEvents: StateFlow<Int> = _obstacleEstopEvents.asStateFlow()

    // IMU Orientation state
    private val _imuHeading = MutableStateFlow(0.0f)
    val imuHeading: StateFlow<Float> = _imuHeading.asStateFlow()

    // Odometry encoder tick counts
    private val _leftTicks = MutableStateFlow(0)
    val leftTicks: StateFlow<Int> = _leftTicks.asStateFlow()

    private val _rightTicks = MutableStateFlow(0)
    val rightTicks: StateFlow<Int> = _rightTicks.asStateFlow()

    // Turn result telemetry for Phase 5 maneuver verification
    private val _turnResult = MutableStateFlow("")
    val turnResult: StateFlow<String> = _turnResult.asStateFlow()

    // BNO055 calibration levels (0–3 each). System emerges from gyro+accel+mag fusion.
    private val _calibSys = MutableStateFlow(0)
    val calibSys: StateFlow<Int> = _calibSys.asStateFlow()
    private val _calibGyro = MutableStateFlow(0)
    val calibGyro: StateFlow<Int> = _calibGyro.asStateFlow()
    private val _calibAccel = MutableStateFlow(0)
    val calibAccel: StateFlow<Int> = _calibAccel.asStateFlow()
    private val _calibMag = MutableStateFlow(0)
    val calibMag: StateFlow<Int> = _calibMag.asStateFlow()

    /** One-shot calibration action result: "SAVED", "CLEARED", "ERROR:reason", or null. */
    private val _calibStatus = MutableStateFlow<String?>(null)
    val calibStatus: StateFlow<String?> = _calibStatus.asStateFlow()

    /** Turn-encoder calibration (360° spin) result message, or null if none yet. */
    private val _turnCalibStatus = MutableStateFlow<String?>(null)
    val turnCalibStatus: StateFlow<String?> = _turnCalibStatus.asStateFlow()

    // Diagnostic information for a rich tech UI
    private val _lastHeartbeatTime = MutableStateFlow(0L)
    val lastHeartbeatTime: StateFlow<Long> = _lastHeartbeatTime.asStateFlow()

    private val _remoteAddress = MutableStateFlow<String?>(null)
    val remoteAddress: StateFlow<String?> = _remoteAddress.asStateFlow()

    // --- Path Planning: Telemetry Cache & Recording State Machine ---

    /** Latest telemetry snapshot cache - updated atomically on every TICKS:/HEADING: packet */
    private val _telemetrySnapshot = MutableStateFlow(TelemetrySnapshot())
    val telemetrySnapshot: StateFlow<TelemetrySnapshot> = _telemetrySnapshot.asStateFlow()

    /** Recording state machine: IDLE -> RECORDING -> RECORDING_STOPPED */
    private val _recordingState = MutableStateFlow(RecordingState.IDLE)
    val recordingState: StateFlow<RecordingState> = _recordingState.asStateFlow()

    private val _patrolState = MutableStateFlow(PatrolState.IDLE)
    val patrolState: StateFlow<PatrolState> = _patrolState.asStateFlow()

    /**
     * Per-node response slot. Set by the patrol loop just before sending PLAYBACK_NODE
     * (or CMD_TURN_180 between legs), cleared when the response arrives or times out.
     * Eliminates the conflated-channel race where a late NODE_COMPLETE from node N-1
     * could be consumed as the response for node N.
     */
    private val pendingNodeResponse = AtomicReference<CompletableDeferred<String>?>(null)
    private var patrolJob: Job? = null

    /** Human-readable reason for the last patrol failure (timeout or NODE_FAILED). */
    private val _patrolFailureReason = MutableStateFlow<String?>(null)
    val patrolFailureReason: StateFlow<String?> = _patrolFailureReason.asStateFlow()

    /** Dedicated TX thread for fire-and-forget immediate commands. */
    private val immediateTxExecutor: ExecutorService = Executors.newSingleThreadExecutor { r ->
        Thread(r, "SentinelImmediateTx").apply { isDaemon = true }
    }

    /** The master waypoint recording list, observable by Compose */
    val recordedWaypoints = mutableStateListOf<Waypoint>()

    /** Baseline encoder ticks captured at record start or after each waypoint append */
    @Volatile var baselineLeftTicks: Int = 0
        private set
    @Volatile var baselineRightTicks: Int = 0
        private set

    /** Tracks the timestamp of the last button press to filter jitter (< 100ms holds) */
    @Volatile var lastButtonPressTimeMs: Long = 0L

    /** Telemetry staleness alert flag, observed by the UI */
    private val _telemetryStaleAlert = MutableStateFlow(false)
    val telemetryStaleAlert: StateFlow<Boolean> = _telemetryStaleAlert.asStateFlow()

    /**
     * One-shot recording warning message (e.g. a forward drive that captured zero
     * encoder movement on both wheels). Null when there is nothing to show. Surfaced
     * so the user sees WHY a waypoint was rejected instead of the robot silently
     * spinning in place at replay.
     */
    private val _recordingWarning = MutableStateFlow<String?>(null)
    val recordingWarning: StateFlow<String?> = _recordingWarning.asStateFlow()

    @Volatile private var socket: DatagramSocket? = null

    init {
        startUdpListener()
        startWatchdogTimer()
    }

    /**
     * Starts a coroutine on Dispatchers.IO that binds a UDP socket to local port 4210
     * and listens for heartbeat packets.
     */
    private fun startUdpListener() {
        viewModelScope.launch(Dispatchers.IO) {
            val buffer = ByteArray(1024)
            Log.d(TAG, "Initializing UDP Socket on port $UDP_PORT...")
            
            try {
                // Bind to port 4210. reuseAddress must be set BEFORE bind to take effect
                // (it allows quick rebinds after an app restart), so create the socket
                // unbound and bind explicitly.
                val ds = DatagramSocket(null).apply {
                    reuseAddress = true
                    soTimeout = 1000 // Set a read timeout so blocking calls unblock and respect coroutine cancellation
                    bind(java.net.InetSocketAddress(UDP_PORT))
                }
                socket = ds
                Log.d(TAG, "UDP Socket successfully listening on port $UDP_PORT")

                while (isActive) {
                    val packet = DatagramPacket(buffer, buffer.size)
                    try {
                        ds.receive(packet)
                        val message = String(packet.data, 0, packet.length).trim()

                        // Any received packet implies the link is alive — lift the connection-state
                        // updates above the per-message dispatch instead of repeating them per branch.
                        _connectionState.value = ConnectionStatus.CONNECTED
                        _lastHeartbeatTime.value = SystemClock.elapsedRealtime()
                        _remoteAddress.value = packet.address.hostAddress

                        when {
                            message == "ESTOP_OBSTACLE" -> {
                                _obstacleEstopEvents.value = _obstacleEstopEvents.value + 1
                                Log.w(TAG, "Obstacle emergency stop packet received from ${packet.address.hostAddress}")
                            }
                            message == "NODE_COMPLETE" -> {
                                // Complete only the deferred that was registered by the patrol loop
                                // for this specific node. A stale NODE_COMPLETE arriving without a
                                // pending request is silently dropped.
                                pendingNodeResponse.get()?.complete("OK")
                            }
                            message.startsWith("NODE_FAILED:") -> {
                                // Firmware aborted the node (stall, watchdog, proximity, turn
                                // timeout, or an explicit stop). Delivered to the patrol loop so
                                // it halts instead of continuing from a wrong position.
                                Log.w(TAG, "Node failure reported by firmware: $message")
                                pendingNodeResponse.get()?.complete(message)
                            }
                            message.startsWith("HEARTBEAT") -> {
                                // Parse on-demand telemetry extensions if present
                                // (e.g. HEARTBEAT|VOLTAGE:24.60 or HEARTBEAT|DISTANCE:42)
                                try {
                                    val parts = message.split("|")
                                    for (part in parts) {
                                        if (part.startsWith("VOLTAGE:")) {
                                            val voltVal = part.substring("VOLTAGE:".length).toFloatOrNull()
                                            if (voltVal != null) {
                                                _batteryVoltage.value = voltVal
                                                // Formula: 21.0V = 0%, 25.4V = 100%
                                                val pct = (((voltVal - 21.0f) / (25.4f - 21.0f)) * 100f).toInt().coerceIn(0, 100)
                                                _batteryPercentage.value = pct
                                            }
                                        } else if (part.startsWith("DISTANCE:")) {
                                            val distVal = part.substring("DISTANCE:".length).toIntOrNull()
                                            if (distVal != null) {
                                                _obstacleDistance.value = distVal
                                            }
                                        }
                                    }
                                } catch (e: Exception) {
                                    Log.e(TAG, "Error parsing telemetry packet parts: ${e.message}")
                                }
                            }
                            message.startsWith("HEADING:") -> {
                                val headingVal = message.substring("HEADING:".length).toFloatOrNull()
                                if (headingVal != null) {
                                    _imuHeading.value = headingVal
                                    _telemetrySnapshot.update {
                                        it.copy(
                                            headingDeg = headingVal,
                                            arrivalTimestampMs = SystemClock.elapsedRealtime()
                                        )
                                    }
                                }
                            }
                            message.startsWith("TICKS:") -> {
                                val data = message.substring("TICKS:".length)
                                val parts = data.split(",")
                                if (parts.size == 2) {
                                    val left = parts[0].toIntOrNull()
                                    val right = parts[1].toIntOrNull()
                                    if (left != null && right != null) {
                                        _leftTicks.value = left
                                        _rightTicks.value = right
                                        _telemetrySnapshot.update {
                                            it.copy(
                                                absoluteLeftTicks = left,
                                                absoluteRightTicks = right,
                                                arrivalTimestampMs = SystemClock.elapsedRealtime()
                                            )
                                        }
                                    }
                                }
                            }
                            message.startsWith("TURN_DONE:") || message.startsWith("TURN_TIMEOUT:") -> {
                                _turnResult.value = message
                            }
                            message.startsWith("CALIB:") -> {
                                val parts = message.substring("CALIB:".length).split(",")
                                if (parts.size == 4) {
                                    parts[0].toIntOrNull()?.let { _calibSys.value = it }
                                    parts[1].toIntOrNull()?.let { _calibGyro.value = it }
                                    parts[2].toIntOrNull()?.let { _calibAccel.value = it }
                                    parts[3].toIntOrNull()?.let { _calibMag.value = it }
                                }
                            }
                            message == "CALIB_SAVED" -> {
                                _calibStatus.value = "SAVED"
                            }
                            message == "CALIB_CLEARED" -> {
                                _calibStatus.value = "CLEARED"
                            }
                            message.startsWith("CALIB_ERROR:") -> {
                                _calibStatus.value = message
                            }
                            message.startsWith("TURN_CALIB_DONE:") -> {
                                val tpd = message.removePrefix("TURN_CALIB_DONE:")
                                _turnCalibStatus.value = "Turn calibrated: $tpd ticks/°"
                            }
                            message.startsWith("TURN_CALIB_ERROR:") -> {
                                val reason = message.removePrefix("TURN_CALIB_ERROR:")
                                _turnCalibStatus.value = "Turn calib failed: $reason"
                            }
                        }
                    } catch (e: SocketTimeoutException) {
                        // Timeout hit; loop again and check if viewModelScope isActive
                    } catch (e: Exception) {
                        if (!isActive) break
                        Log.e(TAG, "Error receiving packet: ${e.message}", e)
                    }
                }
            } catch (e: SocketException) {
                Log.e(TAG, "SocketException inside startUdpListener: ${e.message}", e)
            } finally {
                closeSocket()
            }
        }
    }

    /**
     * Periodically checks if the duration since the last heartbeat has exceeded 3000ms.
     * Drops the connection state back to DISCONNECTED if a timeout occurs.
     */
    private fun startWatchdogTimer() {
        viewModelScope.launch(Dispatchers.Default) {
            while (isActive) {
                val timeSinceLast = SystemClock.elapsedRealtime() - _lastHeartbeatTime.value

                if (timeSinceLast >= TIMEOUT_LIMIT_MS && _connectionState.value == ConnectionStatus.CONNECTED) {
                    Log.w(TAG, "Watchdog triggered: No heartbeat for ${timeSinceLast}ms. Dropping connection.")
                    _connectionState.value = ConnectionStatus.DISCONNECTED
                    _remoteAddress.value = null
                }

                // Sleep for 250ms before checking again for tight, responsive timeouts
                delay(250)
            }
        }
    }

    /**
     * Transmits a command string over UDP to the ESP32 (192.168.4.1) on port 4210.
     */
    private fun sendUdpCommand(command: String) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val targetIP = java.net.InetAddress.getByName("192.168.4.1")
                val bytes = command.toByteArray()
                val packet = DatagramPacket(bytes, bytes.size, targetIP, UDP_PORT)

                val activeSocket = socket
                if (activeSocket != null && !activeSocket.isClosed) {
                    activeSocket.send(packet)
                    Log.d(TAG, "Sent UDP command '$command' via active port $UDP_PORT to 192.168.4.1")
                } else {
                    DatagramSocket().use { tempSocket ->
                        tempSocket.send(packet)
                        Log.d(TAG, "Sent UDP command '$command' via temporary socket to 192.168.4.1")
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to transmit UDP command '$command': ${e.message}", e)
            }
        }
    }

    fun sendStartDiag() {
        sendUdpCommand("START_DIAG")
    }

    fun sendStartPhase1() {
        sendUdpCommand("START_PHASE_1")
    }

    fun sendStopPhase1() {
        sendImmediateCommand("STOP_PHASE_1")
    }

    fun sendStartPhase2() {
        sendUdpCommand("START_PHASE_2")
    }

    fun sendStopPhase2() {
        sendImmediateCommand("STOP_PHASE_2")
    }

    fun sendStartPhase3() {
        sendUdpCommand("START_PHASE_3")
    }

    fun sendStopPhase3() {
        sendImmediateCommand("STOP_PHASE_3")
    }

    fun sendJogLeft() {
        sendUdpCommand("JOG_L_FWD")
    }

    fun sendJogRight() {
        sendUdpCommand("JOG_R_FWD")
    }

    fun sendMotorStop() {
        sendUdpCommand("MOTOR_STOP")
    }

    fun sendStartPhase4() {
        sendUdpCommand("START_PHASE_4")
    }

    fun sendStopPhase4() {
        sendImmediateCommand("STOP_PHASE_4")
    }

    fun sendStartPhase5() {
        sendUdpCommand("START_PHASE_5")
    }

    fun sendStopPhase5() {
        sendImmediateCommand("STOP_PHASE_5")
    }

    fun sendTurnLeft90() {
        sendUdpCommand("CMD_TURN_L90")
    }

    fun sendTurnRight90() {
        sendUdpCommand("CMD_TURN_R90")
    }

    fun sendTurn180() {
        sendUdpCommand("CMD_TURN_180")
    }

    fun sendStopWizard() {
        sendImmediateCommand("STOP_WIZARD")
    }

    fun sendStartHud() {
        sendUdpCommand("START_HUD")
    }

    fun sendStopHud() {
        sendImmediateCommand("STOP_HUD")
    }

    fun sendDriveCommand(xAxis: Float, yAxis: Float, speedLevel: Int) {
        val safeX = xAxis.coerceIn(-1.0f, 1.0f)
        val safeY = yAxis.coerceIn(-1.0f, 1.0f)
        val safeSpeed = speedLevel.coerceIn(0, 5)
        val command = String.format(Locale.US, "DRIVE:%.2f,%.2f,%d", safeX, safeY, safeSpeed)
        sendUdpCommand(command)
    }

    fun sendDriveStop() {
        sendImmediateCommand("DRIVE:0.0,0.0,0")
    }

    fun sendPathPlanningCommand(direction: String, speedLevel: Int) {
        val safeSpeed = speedLevel.coerceIn(1, 5)
        sendUdpCommand("$direction,$safeSpeed")
    }

    fun sendPathPlanningStop() {
        sendImmediateCommand("DIR:STOP")
    }

    fun resetTicks() {
        _leftTicks.value = 0
        _rightTicks.value = 0
    }

    fun sendStopDiag() {
        sendImmediateCommand("STOP_DIAG")
    }

    /** Persist the BNO055's current calibration offsets to NVS on the firmware side. */
    fun sendCalibSave() {
        sendUdpCommand("CALIB_SAVE")
    }

    /** Wipe the saved BNO055 calibration offsets from NVS. */
    fun sendCalibClear() {
        sendUdpCommand("CALIB_CLEAR")
    }

    /** Clear the one-shot calibStatus flag once the UI has consumed it. */
    fun clearCalibStatus() {
        _calibStatus.value = null
    }

    /**
     * Trigger the firmware's 360° turn-calibration spin (CMD_CALIB_TURN). The tank
     * physically rotates a full revolution to measure encoder ticks-per-degree,
     * which the firmware persists and uses to decelerate turns before the target.
     */
    fun sendCalibrateTurn() {
        _turnCalibStatus.value = "Calibrating: tank spinning 360°..."
        sendUdpCommand("CMD_CALIB_TURN")
    }

    // --- Path Planning Recording Methods ---

    /**
     * Starts recording: flushes any existing waypoints, captures baseline encoder
     * ticks from the current telemetry snapshot, and transitions to RECORDING state.
     */
    fun startRecording() {
        val snap = _telemetrySnapshot.value
        recordedWaypoints.clear()
        baselineLeftTicks = snap.absoluteLeftTicks
        baselineRightTicks = snap.absoluteRightTicks
        _recordingState.value = RecordingState.RECORDING
        _telemetryStaleAlert.value = false
        Log.d(TAG, "Path recording STARTED. Baseline L=${baselineLeftTicks} R=${baselineRightTicks}")
    }

    /**
     * Stops recording and transitions to RECORDING_STOPPED state.
     */
    fun stopRecording() {
        _recordingState.value = RecordingState.RECORDING_STOPPED
        Log.d(TAG, "Path recording STOPPED. Total waypoints: ${recordedWaypoints.size}")
    }

    /**
     * Dismisses the telemetry stale alert overlay.
     */
    fun dismissStaleAlert() {
        _telemetryStaleAlert.value = false
    }

    /**
     * Dismisses the recording warning overlay.
     */
    fun dismissRecordingWarning() {
        _recordingWarning.value = null
    }

    /**
     * Appends a waypoint to the recording list on directional button release.
     *
     * For DIR:UP / DIR:DOWN: calculates relative tick deltas from the baseline
     * and advances the baseline to the current absolute values.
     *
     * For all other directions (lateral/diagonal): hardcodes ticks to 0
     * because track shear slippage makes encoder data unreliable. Captures
     * the BNO055 heading at the exact moment of release.
     *
     * Jitter filter: ignores releases where hold duration was < 100ms.
     */
    fun appendWaypoint(cmd: String) {
        if (_recordingState.value != RecordingState.RECORDING) return

        // Jitter filter: ignore very short presses (< 100ms) for non-turn commands
        val holdDurationMs = SystemClock.elapsedRealtime() - lastButtonPressTimeMs
        val isTurn = cmd == "CMD_TURN_L90" || cmd == "CMD_TURN_R90" || cmd == "CMD_TURN_180"
        if (!isTurn && holdDurationMs < 100L) {
            Log.d(TAG, "Jitter filtered: hold duration ${holdDurationMs}ms < 100ms threshold")
            return
        }

        // Snapshot once: every field below sees the same TICKS/HEADING pair.
        val snap = _telemetrySnapshot.value
        if (snap.isStale()) {
            _telemetryStaleAlert.value = true
            Log.w(TAG, "Telemetry stale or missing – waypoint NOT appended for $cmd")
            return
        }

        val stepIndex = recordedWaypoints.size + 1
        val isLinear = cmd == "DIR:UP" || cmd == "DIR:DOWN"

        val leftDelta: Int
        val rightDelta: Int

        if (isLinear) {
            // Relative encoder deltas for linear movement
            leftDelta = snap.absoluteLeftTicks - baselineLeftTicks
            rightDelta = snap.absoluteRightTicks - baselineRightTicks

            // Zero-movement guard: a linear node needs distance on at least ONE encoder
            // to be replayable. If both wheels report zero ticks, the firmware would
            // insta-complete that node (progress >= 0) and the patrol would just pivot
            // in place — exactly the "it ignored my forward drive" failure. Reject it and
            // tell the user, rather than recording a no-op waypoint.
            if (leftDelta == 0 && rightDelta == 0) {
                _recordingWarning.value =
                    "No encoder movement captured for this drive. Both wheel encoders read 0 ticks — check the Hall sensor wiring, or hold the drive longer. Waypoint NOT recorded."
                Log.w(TAG, "Zero-movement linear node rejected for $cmd (L=0, R=0).")
                return
            }
        } else {
            // Lateral/diagonal: hardcode 0 ticks due to track shear slippage
            leftDelta = 0
            rightDelta = 0
        }
        // Either way, advance baselines so the next linear step starts clean.
        baselineLeftTicks = snap.absoluteLeftTicks
        baselineRightTicks = snap.absoluteRightTicks

        val waypoint = Waypoint(
            step = stepIndex,
            cmd = cmd,
            leftTicks = leftDelta,
            rightTicks = rightDelta,
            headingDeg = snap.headingDeg
        )

        recordedWaypoints.add(waypoint)
        Log.d(TAG, "Waypoint appended: ${waypoint.toDisplayString()}")
    }

    /**
     * Starts the perpetual background navigation loop.
     * Generates a reverse array, and oscillates back and forth.
     */
    fun startPatrolReplay() {
        if (_recordingState.value != RecordingState.RECORDING_STOPPED || recordedWaypoints.isEmpty()) return
        if (_patrolState.value != PatrolState.IDLE &&
            _patrolState.value != PatrolState.ERROR_TIMEOUT &&
            _patrolState.value != PatrolState.ERROR_NODE_FAILED) return

        _patrolFailureReason.value = null
        _patrolState.value = PatrolState.PIVOTING_AT_B

        // Reverse path: swap lateral/turn polarity. NOTE: we deliberately do NOT transform
        // the recorded heading because the firmware ignores the heading field in
        // PLAYBACK_NODE and locks onto its current heading on entry to a linear node
        // (see main.cpp EXEC_LINEAR_NODE init). Leaving the original heading here is
        // purely diagnostic — the firmware is the source of truth.
        val reverseArray = recordedWaypoints.reversed().map { wp ->
            val newCmd = when (wp.cmd) {
                "DIR:LEFT" -> "DIR:RIGHT"
                "DIR:RIGHT" -> "DIR:LEFT"
                "CMD_TURN_L90" -> "CMD_TURN_R90"
                "CMD_TURN_R90" -> "CMD_TURN_L90"
                else -> wp.cmd
            }
            Waypoint(
                step = wp.step,
                cmd = newCmd,
                leftTicks = wp.leftTicks,
                rightTicks = wp.rightTicks,
                headingDeg = wp.headingDeg
            )
        }
        val forwardArray = recordedWaypoints.toList()

        patrolJob = viewModelScope.launch(Dispatchers.IO) {
            try {
                while (isActive) {
                    // 1. Initial Spin Macro
                    _patrolState.value = PatrolState.PIVOTING_AT_B
                    if (!runPatrolNode("CMD_TURN_180", 8000L)) return@launch

                    // 2. Execute Leg 1 (B to A)
                    _patrolState.value = PatrolState.MOVING_B_TO_A
                    for (wp in reverseArray) {
                        if (!isActive) return@launch
                        val payload = "PLAYBACK_NODE:${wp.cmd},${wp.leftTicks},${wp.rightTicks},${wp.headingDeg}"
                        if (!runPatrolNode(payload, 25000L)) return@launch
                    }

                    // 3. Transition at Boundary A
                    if (!isActive) return@launch
                    _patrolState.value = PatrolState.PIVOTING_AT_A
                    if (!runPatrolNode("CMD_TURN_180", 8000L)) return@launch

                    // 4. Execute Leg 2 (A to B)
                    _patrolState.value = PatrolState.MOVING_A_TO_B
                    for (wp in forwardArray) {
                        if (!isActive) return@launch
                        val payload = "PLAYBACK_NODE:${wp.cmd},${wp.leftTicks},${wp.rightTicks},${wp.headingDeg}"
                        if (!runPatrolNode(payload, 25000L)) return@launch
                    }

                    // 5. Endless Cycle Reset -> Loop back to Step 1
                }
            } catch (e: Exception) {
                Log.e(TAG, "Patrol Replay exception: ${e.message}", e)
                _patrolState.value = PatrolState.IDLE
                sendPathPlanningStop()
            }
        }
    }

    /**
     * Sends one node command and suspends until its result packet arrives.
     * Returns true to continue the patrol; on timeout or NODE_FAILED it records
     * the failure reason, sets the matching error state, and returns false.
     */
    private suspend fun runPatrolNode(payload: String, timeoutMs: Long): Boolean {
        return when (val result = awaitNodeResponse(payload, timeoutMs)) {
            "OK" -> true
            null -> {
                _patrolFailureReason.value = "no response (timeout)"
                _patrolState.value = PatrolState.ERROR_TIMEOUT
                false
            }
            else -> {
                _patrolFailureReason.value = result.removePrefix("NODE_FAILED:")
                _patrolState.value = PatrolState.ERROR_NODE_FAILED
                // Firmware already stopped the motors when it reported the failure;
                // send a stop anyway in case that state is somehow out of sync.
                sendPathPlanningStop()
                false
            }
        }
    }

    /**
     * Sends one command and suspends until the matching NODE_COMPLETE ("OK") or
     * NODE_FAILED:<reason> arrives. Returns null on timeout.
     *
     * Uses a per-call CompletableDeferred so a late response from a prior node
     * cannot satisfy this call: only the deferred registered here is completed
     * by the listener.
     */
    private suspend fun awaitNodeResponse(payload: String, timeoutMs: Long): String? {
        val response = CompletableDeferred<String>()
        pendingNodeResponse.set(response)
        sendUdpCommand(payload)
        return try {
            withTimeout(timeoutMs) { response.await() }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Patrol: no node response within ${timeoutMs}ms for '$payload'")
            null
        } finally {
            pendingNodeResponse.compareAndSet(response, null)
        }
    }

    /**
     * Stops the patrol replay immediately.
     */
    fun stopPatrol() {
        patrolJob?.cancel()
        patrolJob = null
        sendPathPlanningStop()
        _patrolFailureReason.value = null
        _patrolState.value = PatrolState.IDLE
    }

    /**
     * Submits a UDP command to the dedicated immediate-TX executor and returns
     * immediately. Used for safety-critical stop packets where we want delivery
     * decoupled from coroutine scheduling but cannot afford to block the caller
     * (the previous Thread+join(80ms) impl was dropping ~5 frames per stop).
     *
     * Ordering is preserved because the executor is single-threaded.
     */
    private fun sendImmediateCommand(command: String) {
        immediateTxExecutor.execute {
            try {
                val buf = command.toByteArray()
                val packet = DatagramPacket(
                    buf, buf.size,
                    InetAddress.getByName("192.168.4.1"),
                    UDP_PORT
                )
                val activeSocket = socket
                if (activeSocket != null && !activeSocket.isClosed) {
                    activeSocket.send(packet)
                } else {
                    DatagramSocket().use { tempSocket ->
                        tempSocket.send(packet)
                    }
                }
                Log.d(TAG, "Immediate $command successfully sent.")
            } catch (e: Exception) {
                Log.e(TAG, "sendImmediateCommand($command) error: ${e.message}")
            }
        }
    }

    private fun closeSocket() {
        try {
            socket?.let {
                if (!it.isClosed) {
                    it.close()
                    Log.d(TAG, "UDP socket cleanly closed.")
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to close socket: ${e.message}")
        }
    }

    override fun onCleared() {
        super.onCleared()
        sendImmediateCommand("STOP_WIZARD")
        immediateTxExecutor.shutdown()
        closeSocket()
        Log.d(TAG, "ViewModel cleared. Socket and coroutines terminated.")
    }
}

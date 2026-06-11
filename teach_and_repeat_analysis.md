# Sentinel Tank V3.0 — Teach & Repeat System Analysis

## 1. System Architecture Overview

```mermaid
graph TB
    subgraph Android App
        PP["PathPlanningScreen<br/>(Teach UI)"]
        VM["ConnectionViewModel<br/>(State Machine + UDP)"]
        WP["Waypoint Model<br/>(step, cmd, L/R ticks, heading)"]
        PP --> VM
        VM --> WP
    end

    subgraph ESP32-S3 Firmware
        UDP["UDP Command Parser<br/>(port 4210)"]
        MC["Motor Controller<br/>(BTS7960 dual H-bridge)"]
        IMU["BNO055 IMU<br/>(heading @ 10Hz)"]
        ENC["A3144 Hall Encoders<br/>(L/R tick ISRs)"]
        US["US-100 Sonar<br/>(obstacle detection)"]
        PE["Patrol Engine<br/>(EXEC_LINEAR_NODE)"]
        TURN["Turn Controller<br/>(closed-loop heading)"]

        UDP --> MC
        UDP --> PE
        UDP --> TURN
        PE --> MC
        PE --> IMU
        PE --> ENC
        PE --> US
        TURN --> MC
        TURN --> IMU
    end

    VM <==>|WiFi AP + UDP 4210| UDP
    VM -->|"DIR:UP,3 / CMD_TURN_L90<br/>PLAYBACK_NODE:..."| UDP
    UDP -->|"TICKS:L,R / HEADING:deg<br/>NODE_COMPLETE / ESTOP"| VM

    style PP fill:#1a1a2e,stroke:#00ff66,color:#00ff66
    style VM fill:#1a1a2e,stroke:#00ff66,color:#00ff66
    style PE fill:#1a1a2e,stroke:#ff6600,color:#ff6600
    style TURN fill:#1a1a2e,stroke:#ff6600,color:#ff6600
```

The system is a **two-device architecture**:
- **Android app** (Kotlin/Jetpack Compose) acts as the command center, connected via WiFi AP to the ESP32
- **ESP32-S3 firmware** (C++/PlatformIO) is the real-time motor controller and sensor hub
- Communication is **bidirectional UDP** on port 4210

---

## 2. Desired Teach & Repeat Operation

### Phase 1: TEACH (Recording)

The operator **manually drives** the robot along a desired patrol path using the app's **8-way directional pad** (UP, DOWN, LEFT, RIGHT, and 4 diagonals, plus L90/R90 turn buttons):

1. User opens **Path Planning Screen** → app sends `START_HUD` to ESP32
2. User presses **START RECORD** → app captures baseline encoder ticks, enters `RECORDING` state
3. User **holds a direction button** (e.g., UP) → app streams `DIR:UP,3` packets at 50ms intervals to the ESP32
4. ESP32 drives motors while streaming back `TICKS:L,R` and `HEADING:deg` telemetry at 100ms intervals
5. User **releases the button** → app:
   - Sends `DIR:STOP` to brake the robot
   - Calculates **relative encoder deltas** (current ticks − baseline) for linear moves
   - Captures the current **BNO055 heading**
   - Creates a `Waypoint(step, cmd, leftTicks, rightTicks, headingDeg)` and appends it to the recording list
   - Resets baseline ticks for the next segment
6. User repeats for each path segment, building a **waypoint sequence** (deque)
7. User presses **STOP RECORD** → transitions to `RECORDING_STOPPED`

### Phase 2: REPEAT (Patrol Replay)

Once recorded, the user presses **BEGIN REPLAY** to start an **infinite back-and-forth patrol loop**:

1. App generates a **reverse array** by:
   - Reversing the waypoint order
   - Mirroring lateral commands (LEFT↔RIGHT, UP_L↔UP_R, etc.)
   - Flipping headings by +180°
2. **Patrol loop** (runs forever until stopped):
   ```
   a. PIVOT AT B:    Send CMD_TURN_180 → wait for NODE_COMPLETE (8s timeout)
   b. LEG B→A:       For each reversed waypoint → send PLAYBACK_NODE:cmd,L,R,heading → wait NODE_COMPLETE (5s timeout)
   c. PIVOT AT A:    Send CMD_TURN_180 → wait for NODE_COMPLETE (8s timeout)
   d. LEG A→B:       For each forward waypoint → send PLAYBACK_NODE:cmd,L,R,heading → wait NODE_COMPLETE (5s timeout)
   e. Loop back to (a)
   ```
3. ESP32 executes each `PLAYBACK_NODE` as:
   - **Linear nodes** (DIR:UP/DIR:DOWN): Reset encoders, drive at 60% PWM with **proportional compass correction** (K_P=2.0), terminate when right encoder reaches target ticks or 10s watchdog
   - **Turn nodes** (CMD_TURN_L90/R90/180): Closed-loop heading-hold at 40% PWM with 2° tolerance + 100ms dwell confirmation
   - **Other commands**: Immediately echo `NODE_COMPLETE` (dry-run handshake)
4. After each node completes, ESP32 sends `NODE_COMPLETE` → app advances to next waypoint

### Safety Systems
- **US-100 obstacle detection**: Forward lockout at <25cm, triggers `ESTOP_OBSTACLE` packet
- **3-second UI lockout** after E-Stop before controls re-arm
- **Telemetry staleness check**: Waypoints rejected if sensor data is >500ms old
- **Motor timeout**: Motors auto-stop if no drive packet received within 250ms
- **Watchdog timers**: 10s for linear moves, 3.5s/6s for turns

---

## 3. Identified Issues & Bugs

### 🔴 Critical Issues

#### Issue 1: Reverse Array Heading Calculation is Incorrect
**File**: [ConnectionViewModel.kt](file:///home/dist0rted/Documents/VIbeCOdingMyFInalYearProject3.0/android_app/app/src/main/java/com/sentinel/tank/viewmodel/ConnectionViewModel.kt#L543)
```kotlin
val newHeading = (wp.headingDeg + 180.0f) % 360.0f
```
This simply adds 180° to each waypoint's recorded heading. But the recorded heading is the **absolute compass heading at the moment the button was released** — it's not a direction-of-travel. When traversing in reverse, the robot should maintain the heading it arrives at after the 180° pivot, then use **relative heading changes** between consecutive waypoints. The current logic breaks down because:
- After a 180° turn at the endpoint, the robot is facing backwards
- The reverse waypoints should reference headings **relative to the robot's current orientation**, not absolute values offset by 180°

**Impact**: The robot will attempt to steer toward incorrect absolute compass headings during the return leg, causing it to veer off-path or spin in circles.

#### Issue 2: Firmware Ignores Heading in PLAYBACK_NODE for Linear Moves
**File**: [main.cpp](file:///home/dist0rted/Documents/VIbeCOdingMyFInalYearProject3.0/esp_firmware/src/main.cpp#L785)
```cpp
// Lock onto current heading to eliminate absolute compass drift during infinite loops
targetHeadingDeg = getCurrentHeading();
```
The heading sent in the `PLAYBACK_NODE` payload is **completely ignored**. The firmware locks onto whatever heading the robot is facing *at the moment it starts the node*. This means:
- If the 180° turn at the endpoint undershoots/overshoots by even 5°, that error **propagates to every subsequent linear node**
- The carefully recorded compass headings from the teach phase are wasted
- Over multiple patrol loops, heading drift accumulates

#### Issue 3: Only Right Encoder Used for Termination
**File**: [main.cpp](file:///home/dist0rted/Documents/VIbeCOdingMyFInalYearProject3.0/esp_firmware/src/main.cpp#L1128)
```cpp
// Rely entirely on Right Encoder to bypass faulty Left Encoder noise
bool targetReached = (currentRCount >= targetRightTicks);
```
The left encoder is completely ignored for termination. If the right encoder has noise, miscounts, or mechanical differences (different wheel diameter, different magnet spacing), the distance traveled will be systematically wrong. This comment implies there's already a **known hardware issue** with the left encoder.

#### Issue 4: Forward/Backward NOT Mirrored in Reverse Array
**File**: [ConnectionViewModel.kt](file:///home/dist0rted/Documents/VIbeCOdingMyFInalYearProject3.0/android_app/app/src/main/java/com/sentinel/tank/viewmodel/ConnectionViewModel.kt#L533-L541)
```kotlin
val newCmd = when (wp.cmd) {
    "DIR:LEFT" -> "DIR:RIGHT"
    "DIR:RIGHT" -> "DIR:LEFT"
    // ... diagonals mirrored
    else -> wp.cmd  // ← DIR:UP and DIR:DOWN pass through UNCHANGED
}
```
When building the reverse path, lateral commands are correctly mirrored (LEFT↔RIGHT), but **`DIR:UP` and `DIR:DOWN` are NOT flipped**. This means on the return leg (B→A), after the robot does a 180° turn and is now facing backwards, it receives `DIR:UP` commands — and drives **forward** (away from point A). The robot drives the same direction on both legs, making the patrol loop meaningless.

**Fix**: Add `"DIR:UP" -> "DIR:DOWN"` and `"DIR:DOWN" -> "DIR:UP"` to the `when` block.

#### Issue 5: Non-Linear Waypoints Are Effectively Useless During Replay
**File**: [ConnectionViewModel.kt](file:///home/dist0rted/Documents/VIbeCOdingMyFInalYearProject3.0/android_app/app/src/main/java/com/sentinel/tank/viewmodel/ConnectionViewModel.kt#L502-L504)  
**File**: [main.cpp](file:///home/dist0rted/Documents/VIbeCOdingMyFInalYearProject3.0/esp_firmware/src/main.cpp#L791-L796)

Diagonal and lateral waypoints (DIR:LEFT, DIR:UP_L, etc.) have **ticks hardcoded to 0**. During replay, the firmware receives these as non-UP/non-DOWN commands and immediately sends `NODE_COMPLETE` without any motor action. So:
- The user can **teach** complex paths with diagonal moves
- But the robot **cannot replay** any of them — they're skipped instantly
- This makes the 8-way pad misleading; only UP, DOWN, and turns actually replay

#### Issue 6: `DIR:UP,3` Hardcoded Special Case on ESP32
**File**: [main.cpp](file:///home/dist0rted/Documents/VIbeCOdingMyFInalYearProject3.0/esp_firmware/src/main.cpp#L559)
```cpp
} else if (command == "DIR:UP,3") {
```
Only `DIR:UP,3` (speed level 3 specifically) triggers the compass-assisted straight-line drive mode (`isManualUpActive`). Any other speed (e.g., `DIR:UP,1` or `DIR:UP,5`) falls through to generic `applyManualDrive()` with **no compass correction**. This means the teach phase only works reliably at speed 3 — changing speed breaks heading-hold behavior and produces paths that can't be accurately replayed.

### 🟠 Significant Issues

#### Issue 7: UDP Packet Loss with No Retransmission
UDP is inherently unreliable. The `NODE_COMPLETE` handshake mechanism is good, but:
- If the `PLAYBACK_NODE` command itself is lost, the ESP32 never receives it and never sends `NODE_COMPLETE`
- The app will timeout after 5 seconds and crash the patrol with `ERROR_TIMEOUT`
- There is **no retry logic** — a single dropped packet kills the entire patrol run

#### Issue 8: Encoder Ticks Are Never Reset on the ESP32 During Teach Phase
**File**: [main.cpp](file:///home/dist0rted/Documents/VIbeCOdingMyFInalYearProject3.0/esp_firmware/src/main.cpp#L50-L51)

The `left_tick_count` and `right_tick_count` are monotonically increasing `uint32_t` values that are never reset during HUD/path-planning mode. The app uses **relative deltas** (`absoluteTicks - baseline`), which works — but after extended driving, these 32-bit counters could overflow (at ~4.29 billion ticks), causing the delta calculation to produce garbage.

#### Issue 9: Concurrent Access to `telemetrySnapshot` Without Synchronization
**File**: [ConnectionViewModel.kt](file:///home/dist0rted/Documents/VIbeCOdingMyFInalYearProject3.0/android_app/app/src/main/java/com/sentinel/tank/viewmodel/ConnectionViewModel.kt#L112)

`telemetrySnapshot` is a mutable data class updated from the IO dispatcher (UDP listener) and read from the main thread (`appendWaypoint`). There's no `@Synchronized`, no `Mutex`, no `AtomicReference`. This is a **race condition**: the snapshot could be partially updated (e.g., ticks updated but heading still stale) when `appendWaypoint` reads it.

#### Issue 10: Motor Stop Code Is Massively Duplicated
**File**: [main.cpp](file:///home/dist0rted/Documents/VIbeCOdingMyFInalYearProject3.0/esp_firmware/src/main.cpp#L643-L728)

The same motor-stop pattern (set all 5 PWM channels to 0, digitalWrite all 5 pins LOW) is copy-pasted **at least 8 times** throughout the code, with platform-specific `#if` blocks each time. This is a maintenance nightmare — if a pin mapping changes, you need to update 8+ locations.

#### Issue 11: `sendUdpCommand` Is Asynchronous but `startPatrolReplay` Expects Ordering
**File**: [ConnectionViewModel.kt](file:///home/dist0rted/Documents/VIbeCOdingMyFInalYearProject3.0/android_app/app/src/main/java/com/sentinel/tank/viewmodel/ConnectionViewModel.kt#L294-L315)

`sendUdpCommand` launches a new coroutine on `Dispatchers.IO` and returns immediately. In `startPatrolReplay`, the code calls `sendUdpCommand(payload)` then immediately waits on `nodeCompleteChannel.receive()`. But the send is asynchronous — there's a **race** where the receive could block before the send even executes. In practice this likely works because `withTimeout` gives plenty of time, but it's architecturally fragile.

### 🟡 Minor Issues

#### Issue 12: BNO055 Calibration Status Never Checked
**File**: [main.cpp](file:///home/dist0rted/Documents/VIbeCOdingMyFInalYearProject3.0/esp_firmware/src/main.cpp#L108-L115)

The BNO055 requires calibration of its magnetometer, gyroscope, and accelerometer after each power-on. The firmware never reads the calibration status register (`getCalibration()`) and never reports it to the user. This means:
- After boot, heading data may be wildly inaccurate for 30-60 seconds
- The user could start recording a path with uncalibrated heading data, producing garbage waypoints
- There's no warning that the IMU needs to be moved through figure-8 motions to calibrate

#### Issue 13: Ultrasonic Sensor Read Blocks Main Loop
**File**: [main.cpp](file:///home/dist0rted/Documents/VIbeCOdingMyFInalYearProject3.0/esp_firmware/src/main.cpp#L313-L336)

`readUs100DistanceCm()` blocks for up to 30ms waiting for the UART response. During playback, this is called every 60ms, meaning the motor control loop has 30ms gaps where no compass correction occurs. At 60% PWM, the robot could travel several centimeters uncontrolled during each blocking read.

#### Issue 14: `MOTOR_L_RPWM_ALT` (GPIO 41) — Phantom Third Pin for Left Motor
**File**: [main.cpp](file:///home/dist0rted/Documents/VIbeCOdingMyFInalYearProject3.0/esp_firmware/src/main.cpp#L44)

There's a mysterious `MOTOR_L_RPWM_ALT` on GPIO 41 that's driven alongside the main left RPWM on GPIO 38 in some contexts but not others. It's not documented in either pin mapping file. This suggests a hardware bodge wire that should be formally documented — if it breaks or disconnects, the left motor may only get partial drive.

#### Issue 15: Simulated Sensor Fallbacks Mask Hardware Failures
**File**: [main.cpp](file:///home/dist0rted/Documents/VIbeCOdingMyFInalYearProject3.0/esp_firmware/src/main.cpp#L298-L311) and [L862-L874](file:///home/dist0rted/Documents/VIbeCOdingMyFInalYearProject3.0/esp_firmware/src/main.cpp#L862-L874)

When the INA226 or US-100 sensor fails, the firmware falls back to **simulated values** that bounce between fake ranges. During patrol replay, this means the obstacle avoidance system is using **fake distances** — the robot could drive straight into a wall while reporting "safe" simulated distances.

#### Issue 16: Pin Assignment Documentation is Out of Date
The older [pin assignment.md](file:///home/dist0rted/Documents/VIbeCOdingMyFInalYearProject3.0/pin%20assignment.md) still shows GPIO 8/9 for I2C and GPIO 10/11 for left motor, while [actual_pin_mapping.md](file:///home/dist0rted/Documents/VIbeCOdingMyFInalYearProject3.0/actual_pin_mapping.md) and the actual code use GPIO 10/11 for I2C and GPIO 38/39 for left motor. The old document should be deleted or clearly marked obsolete.

#### Issue 17: No Path Persistence
Recorded waypoints exist only in memory (`mutableStateListOf`). If the app is killed, backgrounded, or the phone rotates, the entire recorded path is **lost**. There's no serialization to disk.

#### Issue 18: No Undo/Edit for Recorded Waypoints
Once a waypoint is recorded, there's no way to remove it, edit it, or undo the last segment. If the operator makes a wrong move, they must restart the entire recording.

#### Issue 19: `CRITICAL_OBSTACLE_CM` is Hardcoded to 25cm
**File**: [main.cpp](file:///home/dist0rted/Documents/VIbeCOdingMyFInalYearProject3.0/esp_firmware/src/main.cpp#L246)

At 25cm, on a robot moving at 60% PWM, the stopping distance may exceed this threshold. The value should be dynamically adjusted based on current speed, or at minimum be configurable from the app.

---

## 4. Improvement Recommendations

### Priority 1: Fix the Replay Logic

| Change | Detail |
|--------|--------|
| **Use relative heading deltas** | Instead of storing absolute headings, store the *change* in heading between consecutive waypoints. During replay, apply these deltas relative to the current heading. |
| **Respect the waypoint heading on the ESP32** | Remove the `targetHeadingDeg = getCurrentHeading()` override in the patrol engine. Use the heading sent in the `PLAYBACK_NODE` payload, or better yet, compute it from the delta system above. |
| **Implement replay for non-linear commands** | Either: (a) Record tick counts for diagonal moves too (even if noisy), or (b) Convert diagonals to timed moves using a calibration table, or (c) Remove diagonals from the path planning UI entirely to avoid user confusion. |

### Priority 2: Communication Reliability

| Change | Detail |
|--------|--------|
| **Add retry logic for PLAYBACK_NODE** | If `NODE_COMPLETE` isn't received within 2s, retransmit the same `PLAYBACK_NODE` command (up to 3 retries) before failing. |
| **Add sequence numbers** | Tag each PLAYBACK_NODE with a sequence number to prevent duplicate execution if a NODE_COMPLETE was lost (not the command). |
| **Consider TCP for patrol commands** | Keep UDP for telemetry streaming (latency-sensitive), but use a TCP connection for critical command/ack sequences during patrol. |

### Priority 3: Data Integrity & Thread Safety

| Change | Detail |
|--------|--------|
| **Synchronize telemetrySnapshot** | Wrap reads/writes in a `Mutex` or use `AtomicReference` with immutable copies. |
| **Persist waypoints to disk** | Serialize `recordedWaypoints` to JSON/Protobuf in local storage. Allow loading saved paths. |
| **Add undo capability** | Let the user remove the last waypoint from the recording list. |

### Priority 4: Code Quality

| Change | Detail |
|--------|--------|
| **Extract motor-stop into a single function** | Replace all 8+ duplicated motor-stop blocks with calls to `stopAllMotors()` (which already exists but isn't used everywhere). |
| **Split main.cpp into modules** | Separate motor control, sensor reading, UDP protocol, and patrol engine into distinct files. The current 1293-line monolith is hard to maintain. |
| **Remove sensor simulators from production** | Or at minimum, gate them behind a `#define DEBUG_SIMULATOR` flag and have the robot **refuse to patrol** if real sensors are unavailable. |

### Priority 5: Navigation Accuracy

| Change | Detail |
|--------|--------|
| **Implement PID instead of P-only control** | The current heading correction uses only proportional gain (`K_P = 2.0`). Adding integral and derivative terms would reduce steady-state heading error and oscillation. |
| **Use both encoders with averaging** | Instead of relying on only the right encoder, use `(left + right) / 2` for distance, and use the *difference* for detecting track drift. If one encoder is truly broken, fix the hardware rather than coding around it. |
| **Add encoder-based odometry for turns** | Currently turns rely solely on the IMU. Using differential encoder counts as a secondary check would improve turn accuracy. |
| **Calibrate tick-to-distance mapping** | There's no documented relationship between encoder ticks and real-world distance. A calibration routine (drive 1 meter, count ticks) would enable accurate distance-based navigation. |

---

## 5. Summary

| **Make ultrasonic reads non-blocking** | Send the trigger byte, return immediately, read the response on the next loop iteration. This eliminates the 30ms blocking gap during which no motor correction occurs. |
| **Add BNO055 calibration check** | Read calibration status on boot and periodically. Display calibration quality in the app. Block recording until the IMU reports adequate calibration (≥2 on all axes). |
| **Fix `DIR:UP,3` hardcode** | Make compass-assisted straight-line drive work for all speed levels, not just speed 3. Extract the speed from the command string and use the same `isManualUpActive` path regardless. |

---

## 5. Summary

The Sentinel Tank has a solid foundational architecture: the WiFi AP + UDP communication, the handshake-based patrol engine, the safety systems (obstacle detection, lockouts, watchdogs), and the clean Compose UI are all well-engineered. The **biggest gap** is in the replay fidelity — the heading calculation for the reverse path is fundamentally flawed, non-linear waypoints can't replay, and the firmware ignores the carefully recorded heading data. Fixing the top four issues (direction mirroring, heading handling, non-linear waypoints, and the `DIR:UP,3` hardcode) would transform the system from a demo-grade prototype into a reliably functional teach-and-repeat robot.

# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project Overview

**Sentinel Tank V3.0** — a final-year project consisting of two tightly-coupled components:

1. **ESP32-S3 Firmware** (`esp_firmware/`) — Arduino/PlatformIO firmware that runs on the tank, exposes a Wi-Fi AP, and drives all hardware over UDP.
2. **Android App** (`android_app/`) — Kotlin/Compose app ("Sentinel Command Center") that connects to the tank over UDP and provides diagnostics, manual control, and Teach-and-Repeat autonomous patrol.

---

## ESP32-S3 Firmware

### Build & Flash

All commands run from `esp_firmware/`:

```bash
pio run                        # Build only
pio run --target upload        # Build and flash (requires /dev/ttyACM0)
pio device monitor             # Open serial monitor at 115200 baud
pio run --target upload && pio device monitor   # Flash then monitor
```

Sensor test subprojects (`bno055_sensor_test/`, `ina226_sensor_test/`, `ultrasonic_sensor_test/`, `gpio_8_9_pwm_test/`) are self-contained PlatformIO projects with the same commands.

### Architecture

`esp_firmware/src/main.cpp` is a single-file Arduino sketch. The `loop()` function is a cooperative state machine — not RTOS tasks. Key sections per iteration:

1. **UDP command parser** — receives and dispatches string commands from the Android app.
2. **1000ms heartbeat** — broadcasts `HEARTBEAT` (or `HEARTBEAT|VOLTAGE:xx.xx`) to port 4210.
3. **Phase 1** — US-100 ultrasonic telemetry at 150ms cadence.
4. **Phase 2 / HUD / Phase 5** — BNO055 IMU heading telemetry at 100ms cadence.
5. **Phase 3 & 4** — motor jog control with 250ms safety watchdog timeout.
6. **Turn state machine** — closed-loop IMU-guided spin turns (L90/R90/180) at 40% PWM with tick/heading-gated creep deceleration (drops to `TURN_CREEP_PWM` once encoder ticks reach 75% of the calibrated expected total, or heading error ≤ 25°), 2° tolerance + 100ms dwell. Ticks-per-degree comes from the `CMD_CALIB_TURN` 360° self-calibration spin, persisted in NVS (`turn_calib/tpd`).
7. **`EXEC_LINEAR_NODE`** — proportional compass-corrected straight-line drives using right encoder as primary termination signal.
8. **HUD manual drive** — 250ms dead-man timeout; compass-locked forward (`DIR:UP,3`).
9. **Odometry tick broadcast** — `TICKS:L,R` every 100ms while Phase 4 or HUD is active.

### Wi-Fi / UDP

- The ESP32-S3 creates a standalone AP: **SSID `SENTINEL TANK`**, password `12345678`.
- Static IP: `192.168.4.1`, subnet `255.255.255.0`.
- All traffic is UDP on port **4210**. The ESP broadcasts to `192.168.4.255`; the app unicasts to `192.168.4.1`.

### Active Pin Mapping (V3.0 — post hardware damage)

| Subsystem | Signal | GPIO | Notes |
|---|---|---|---|
| BNO055 IMU + INA226 | SDA/SCL | 10 / 11 | Shared I2C bus |
| US-100 Sonar | RX / TX (UART) | 18 / 21 | Serial1, 9600 baud |
| A3144 Left Encoder | OUT | 4 | Interrupt, FALLING edge, 10ms debounce |
| A3144 Right Encoder | OUT | 5 | Interrupt, FALLING edge, 10ms debounce |
| BTS7960 Right Motor | RPWM / LPWM | 13 / 14 | LEDC ch0 / ch1 |
| BTS7960 Left Motor | RPWM / LPWM | 38 / 39 | LEDC ch2 / ch4; alt RPWM on 41 (ch3) |

> **CRITICAL — GPIO 8 is physically damaged.** Never assign any peripheral, signal, or LEDC channel to GPIO 8. It causes intermittent I2C bus locks.

**Right motor polarity quirk:** positive drive direction maps to `LPWM` (GPIO 14), not `RPWM` (GPIO 13). See `driveRightChannel()`.

**ESP Arduino v3+ API:** `ledcWrite(pin, duty)` is pin-based. Older API uses `ledcWrite(channel, duty)`. All motor writes use the `#if ESP_ARDUINO_VERSION >= ESP_ARDUINO_VERSION_VAL(3, 0, 0)` guard — maintain this pattern when modifying motor code.

### Sensor Addresses & Fallbacks

- **BNO055** at I2C `0x29` (PS0/PS1 bridged to GND on breakout); falls back to a simulated heading if absent.
- **INA226** at I2C `0x40`; falls back to a simulated voltage ramp (21.5V–25.4V) if absent.
- **US-100** in UART serial mode (hardware jumper set). Returns distance in mm from a 2-byte response to `0x55` trigger; valid range 20–4500mm.

---

## Android App

### Build

From `android_app/`:

```bash
./gradlew assembleDebug          # Build debug APK
./gradlew installDebug           # Build and install to connected device
./gradlew lint                   # Run lint checks
```

Or open `android_app/` in Android Studio directly.

### Architecture

**Single ViewModel pattern:** `ConnectionViewModel` owns all UDP I/O, all sensor state (`StateFlow`s), and all business logic. All Compose screens receive it as a parameter.

**UDP socket lifecycle:** `ConnectionViewModel.init` binds a `DatagramSocket` on port 4210 with `reuseAddress = true` and `soTimeout = 1000ms`. The listener loop runs on `Dispatchers.IO`. Connection watchdog runs on `Dispatchers.Default`, marking DISCONNECTED after 3000ms without a heartbeat.

**Two send paths — important distinction:**
- `sendUdpCommand(command)` — launches a coroutine on `Dispatchers.IO`. Used for normal commands.
- `sendImmediateCommand(command)` — raw `Thread` + 80ms `join`. Used for safety-critical stops (`STOP_*`, `STOP_HUD`, `DRIVE:0,0,0`) to guarantee dispatch before the calling Compose scope exits.

### Screens & Navigation

| Screen | Route | Purpose |
|---|---|---|
| `LandingScreen` | `landing` | Connection status, entry point |
| `DiagnosticsScreen` | `diagnostics` | Battery voltage (INA226), sonar distance, IMU heading |
| `TestWizardScreen` | `test_wizard` | Phases 1–5 sequential hardware validation |
| `ManualControlHUDScreen` | `manual_hud` | Virtual joystick drive + turn commands |
| `PathPlanningScreen` | `path_planning` | Teach-and-Repeat recording + perpetual patrol replay |

Navigation is set up in `MainActivity.kt` using Navigation Compose.

### Teach-and-Repeat (Path Planning)

**Recording:** `startRecording()` captures baseline encoder ticks. On each directional button release, `appendWaypoint(cmd)` fires:
- Linear nodes (`DIR:UP`/`DIR:DOWN`): records relative tick deltas and advances baseline.
- Turn/lateral nodes: hardcodes 0 ticks (track slippage makes encoder data unreliable); still advances baseline.
- Jitter filter: holds < 100ms are discarded.
- Stale filter: rejects if `TelemetrySnapshot.arrivalTimestampMs` is 0 or > 500ms old.

**Patrol replay:** `startPatrolReplay()` launches a perpetual coroutine loop on `Dispatchers.IO`:
1. Spin 180° at boundary B.
2. Execute reverse waypoint array (B→A), sending `PLAYBACK_NODE:cmd,lTicks,rTicks,heading` and awaiting `NODE_COMPLETE` per node (25s timeout).
3. Spin 180° at boundary A.
4. Execute forward waypoint array (A→B).
5. Repeat indefinitely.

**Node result handshake:** the firmware replies `NODE_COMPLETE` when a linear or turn node finishes successfully, or `NODE_FAILED:reason` when it aborts (encoder stall, watchdog timeout, proximity stop, turn timeout, or an explicit stop command). The app registers a per-node `CompletableDeferred` in `pendingNodeResponse` (an `AtomicReference`) before sending each node command, so a late reply from a previous node can never satisfy the current one. On `NODE_FAILED` the patrol halts in `PatrolState.ERROR_NODE_FAILED` and surfaces the reason via `patrolFailureReason`.

**`ESTOP_OBSTACLE`:** firmware sends this when the US-100 triggers an emergency stop. App increments `_obstacleEstopEvents` (monotonic counter); the HUD screen observes this for one-shot lockout UI.

### Key State & Telemetry Packet Format

| Packet | Direction | Meaning |
|---|---|---|
| `HEARTBEAT` | ESP→App | Keep-alive (no telemetry) |
| `HEARTBEAT\|VOLTAGE:xx.xx` | ESP→App | Battery telemetry (21.0V=0%, 25.4V=100%) |
| `HEARTBEAT\|DISTANCE:xx` | ESP→App | Sonar distance in cm |
| `HEADING:xxx.xx` | ESP→App | BNO055 yaw in degrees |
| `TICKS:L,R` | ESP→App | Absolute encoder tick counts |
| `TURN_DONE:heading` / `TURN_TIMEOUT:err/target` | ESP→App | Turn result |
| `NODE_COMPLETE` | ESP→App | Node executed successfully |
| `NODE_FAILED:reason` | ESP→App | Node aborted (`stall`/`watchdog`/`proximity`/`turn_timeout`/`abort`); app halts patrol |
| `ESTOP_OBSTACLE` | ESP→App | Hardware emergency stop |
| `CALIB:sys,gyro,accel,mag` | ESP→App | BNO055 calibration levels (each 0–3) at 1 Hz |
| `CALIB_SAVED` / `CALIB_CLEARED` / `CALIB_ERROR:reason` | ESP→App | Calibration command ack |
| `TURN_CALIB_DONE:tpd` / `TURN_CALIB_ERROR:reason` | ESP→App | Turn-encoder calibration result (`tpd` = ticks per degree; reasons: `busy`/`no_bno`/`timeout`) |
| `START_DIAG` / `STOP_DIAG` | App→ESP | Toggle INA226 voltage telemetry |
| `START_HUD` / `STOP_HUD` | App→ESP | Toggle manual drive mode |
| `DRIVE:x,y,speed` | App→ESP | Joystick drive (x/y in [-1,1], speed 0–5) |
| `DIR:UP,3` / `DIR:STOP` | App→ESP | Compass-locked forward / stop |
| `CMD_TURN_L90` / `CMD_TURN_R90` / `CMD_TURN_180` | App→ESP | Execute closed-loop turn |
| `PLAYBACK_NODE:cmd,lTicks,rTicks,heading` | App→ESP | Execute single patrol node |
| `START_PHASE_N` / `STOP_PHASE_N` | App→ESP | Test wizard phase control (N=1–5) |
| `STOP_WIZARD` | App→ESP | Kill all phase/motor state |
| `CALIB_SAVE` / `CALIB_CLEAR` | App→ESP | Persist / wipe BNO055 offsets in NVS (`bno_calib/offsets`) |
| `CMD_CALIB_TURN` | App→ESP | 360° self-calibration spin: measures encoder ticks-per-degree for turn deceleration, persists to NVS (`turn_calib/tpd`) |

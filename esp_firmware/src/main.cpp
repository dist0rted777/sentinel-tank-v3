#include <Arduino.h>
#include <Preferences.h>
#include <WiFi.h>
#include <WiFiUdp.h>
#include <Wire.h>
#include <cmath>

// Wi-Fi AP Configuration
const char* apSSID = "SENTINEL TANK";
const char* apPassword = "12345678";

// IP Configuration for AP
IPAddress localIP(192, 168, 4, 1);
IPAddress gatewayIP(192, 168, 4, 1);
IPAddress subnetMask(255, 255, 255, 0);

// UDP Configuration
WiFiUDP udpServer;
const unsigned int localPort = 4210;
const char* broadcastAddress = "192.168.4.255";

#include <Adafruit_Sensor.h>
#include <Adafruit_BNO055.h>

// I2C Configuration for INA226 & BNO055 (Shared Bus)
const int I2C_SDA_PIN = 10;
const int I2C_SCL_PIN = 11;
const uint8_t INA226_ADDRESS = 0x40;
const uint8_t INA226_REG_BUS_VOLTAGE = 0x02;

// BNO055 IMU Configuration
Adafruit_BNO055 bno = Adafruit_BNO055(55, 0x29, &Wire);
bool bnoInitialized = false;
volatile bool phase_2_active = false;
unsigned long lastIMUTime = 0;
const unsigned long imuInterval = 100; // Poll BNO055 every 100ms (10Hz)

// BNO055 calibration: NVS-backed offsets + 1Hz status broadcast.
// BNO055 calibration levels are 0–3 per channel (3 = fully calibrated).
// The system level emerges from the fusion of gyro/accel/mag, so the user
// physically calibrates by: gyro = keep still, accel = 6 stable orientations,
// mag = figure-8 in air. Once sys >= 2, offsets can be saved to NVS so the
// device boots already calibrated.
Preferences calibStore;
const char* CALIB_NS = "bno_calib";
const char* CALIB_KEY = "offsets";
unsigned long lastCalibBroadcast = 0;
const unsigned long calibInterval = 1000; // 1Hz

// BTS7960 Motor Pin Configuration
// Right Track
const int MOTOR_R_RPWM = 13; // GPIO13 (Right Forward PWM)
const int MOTOR_R_LPWM = 14; // GPIO14 (Right Reverse)
// Left Track
const int MOTOR_L_RPWM = 38; // GPIO38 (Left Forward PWM)
const int MOTOR_L_LPWM = 39; // GPIO39 (Left Reverse)
const int MOTOR_L_RPWM_ALT = 41; // GPIO41 (Left Forward Alternate)

// A3144 Hall-Effect Encoder Pin Mappings
const int ENCODER_L_PIN = 4; // GPIO4 (Left Hall Sensor)
const int ENCODER_R_PIN = 5; // GPIO5 (Right Hall Sensor)

volatile uint32_t left_tick_count = 0;
volatile uint32_t right_tick_count = 0;
volatile bool phase_3_active = false;
volatile bool phase_4_active = false;
volatile bool phase_5_active = false;
volatile bool hud_active = false;
bool encoderInterruptsAttached = false;
unsigned long lastManualDriveTime = 0;
const unsigned long MANUAL_DRIVE_TIMEOUT_MS = 250; // Stop if HUD drive packets stop arriving
float activeManualThrottleY = 0.0f;

// Timing and heading constants for closed-loop turns (at 45% PWM)
const unsigned long TURN_MAX_TIMEOUT_90_MS = 3500;   // 3.5s safety watchdog timeout for 90 deg turns
const unsigned long TURN_MAX_TIMEOUT_180_MS = 6000;  // 6.0s safety watchdog timeout for 180 deg turn
const float TURN_TOLERANCE = 2.0f; // Stop when within 2° of target heading (with dwell)

enum TurnAction { TURN_NONE, TURN_L90, TURN_R90, TURN_180, TURN_CALIB };
TurnAction currentTurnAction = TURN_NONE;  // Only accessed from loop(), no volatile needed
unsigned long turnStartTime = 0;
unsigned long turnMaxTimeout = 0;
unsigned long turnDwellStartTime = 0; // Tracks consecutive time spent within tolerance
float turnStartHeading = 0.0f;    // Heading when turn began (for logging)
float turnTargetHeading = 0.0f;   // The EXACT heading we want to reach

// Encoder-gated turn deceleration: full PWM until the tick count nears the
// expected total for the turn angle (or heading error shrinks), then creep so
// momentum doesn't carry the tank past the target. Ticks-per-degree comes from
// the CMD_CALIB_TURN 360° self-calibration spin, persisted in NVS.
const float   TURN_DECEL_TICK_FRACTION = 0.75f; // creep once ticks reach 75% of expected
const float   TURN_DECEL_HEADING_ERR   = 25.0f; // or once heading error <= 25°
const uint8_t TURN_SPIN_PWM  = 102;             // ~40% full spin speed
const uint8_t TURN_CREEP_PWM = 85;              // ~33% creep speed (raise if tank stalls)
const unsigned long TURN_CALIB_TIMEOUT_MS = 15000;
const char* TURN_CALIB_NS  = "turn_calib";
const char* TURN_CALIB_KEY = "tpd";

float    turnTicksPerDeg = 0.0f;      // loaded from NVS; 0 = uncalibrated, tick gate disabled
uint32_t turnStartLeftTicks = 0;
uint32_t turnStartRightTicks = 0;
uint32_t turnExpectedTicks = 0;       // ticksPerDeg * turn angle; 0 = tick gate disabled
float calibCumRotation = 0.0f;        // signed degrees integrated during a TURN_CALIB spin
float calibLastHeading = 0.0f;

float simHeading = 0.0f; // Track simulated heading globally

// Execution state for Part 4 closed-loop straight-line path-planning
enum ExecutionState { EXEC_IDLE, EXEC_LINEAR_NODE };
volatile ExecutionState currentExecState = EXEC_IDLE;
volatile bool currentLinearCmdIsUp = true;
volatile uint32_t targetLeftTicks = 0;
volatile uint32_t targetRightTicks = 0;
volatile float targetHeadingDeg = 0.0f;

bool isManualUpActive = false;
float manualTargetHeading = 0.0f;

unsigned long linearStartTime = 0;
unsigned long lastLinearUltrasonicTime = 0;
const unsigned long linearUltrasonicInterval = 60; // 60ms scan cadence
const float K_P = 2.0f; // Proportional compass correction factor
const int LINEAR_BASE_PWM = 102; // ~40% base PWM for linear drives (recording & replay), matches turn speed
const unsigned long LINEAR_MAX_TIMEOUT_MS = 10000; // 10s safety watchdog

// Normalize angle to [0, 360) range
float normalizeAngle(float angle) {
    while (angle < 0.0f) angle += 360.0f;
    while (angle >= 360.0f) angle -= 360.0f;
    return angle;
}

// Returns signed shortest angular difference in [-180, +180]
float getAngleDifference(float current, float target) {
    float diff = current - target;
    while (diff < -180.0f) diff += 360.0f;
    while (diff > 180.0f) diff -= 360.0f;
    return diff;
}

float getCurrentHeading() {
    if (bnoInitialized) {
        sensors_event_t event;
        bno.getEvent(&event);
        return event.orientation.x;
    }
    return simHeading;
}

unsigned long lastJogTimeL = 0;
unsigned long lastJogTimeR = 0;
const unsigned long JOG_TIMEOUT_MS = 250; // 250ms safety window

unsigned long lastTicksTime = 0;
const unsigned long ticksInterval = 100; // 100ms ticks telemetry

void IRAM_ATTR left_encoder_isr() {
    static uint32_t last_interrupt_time = 0;
    uint32_t interrupt_time = micros();
    // 10ms (10,000 microseconds) blanking window to filter out high-frequency noise
    if (interrupt_time - last_interrupt_time > 10000) {
        left_tick_count++;
        last_interrupt_time = interrupt_time;
    }
}

void IRAM_ATTR right_encoder_isr() {
    static uint32_t last_interrupt_time = 0;
    uint32_t interrupt_time = micros();
    // 10ms (10,000 microseconds) blanking window to filter out high-frequency noise
    if (interrupt_time - last_interrupt_time > 10000) {
        right_tick_count++;
        last_interrupt_time = interrupt_time;
    }
}

void ensureEncoderInterruptsAttached() {
    if (!encoderInterruptsAttached) {
        attachInterrupt(digitalPinToInterrupt(ENCODER_L_PIN), left_encoder_isr, FALLING);
        attachInterrupt(digitalPinToInterrupt(ENCODER_R_PIN), right_encoder_isr, FALLING);
        encoderInterruptsAttached = true;
        Serial.println("[ENCODER] A3144 interrupts attached on GPIO4/GPIO5.");
    }
}

// Common setup for all closed-loop spin turns (manual, playback, calibration).
// Captures encoder baselines as deltas — the global counters must NOT be reset
// here because the TICKS telemetry feeds the app's recording baselines.
void beginTurn(TurnAction action, float angleOffsetDeg, unsigned long timeoutMs) {
    currentTurnAction = action;
    turnStartTime = millis();
    turnDwellStartTime = 0;
    turnMaxTimeout = timeoutMs;
    turnStartHeading = getCurrentHeading();
    turnTargetHeading = normalizeAngle(turnStartHeading + angleOffsetDeg);
    ensureEncoderInterruptsAttached();
    turnStartLeftTicks = left_tick_count;
    turnStartRightTicks = right_tick_count;
    turnExpectedTicks = (turnTicksPerDeg > 0.0f)
        ? (uint32_t)(turnTicksPerDeg * fabsf(angleOffsetDeg)) : 0;
}

float clampUnit(float value) {
    if (value > 1.0f) return 1.0f;
    if (value < -1.0f) return -1.0f;
    return value;
}

void writePwmOutput(int pin, int channel, uint8_t duty) {
#if ESP_ARDUINO_VERSION >= ESP_ARDUINO_VERSION_VAL(3, 0, 0)
    ledcWrite(pin, duty);
#else
    ledcWrite(channel, duty);
#endif
}

void stopAllMotors() {
    digitalWrite(MOTOR_R_RPWM, LOW);
    digitalWrite(MOTOR_R_LPWM, LOW);
    digitalWrite(MOTOR_L_RPWM, LOW);
    digitalWrite(MOTOR_L_LPWM, LOW);
    digitalWrite(MOTOR_L_RPWM_ALT, LOW);
    writePwmOutput(MOTOR_R_RPWM, 0, 0);
    writePwmOutput(MOTOR_R_LPWM, 1, 0);
    writePwmOutput(MOTOR_L_RPWM, 2, 0);
    writePwmOutput(MOTOR_L_RPWM_ALT, 3, 0);
    writePwmOutput(MOTOR_L_LPWM, 4, 0);
}

void driveLeftChannel(float channel, uint8_t duty) {
    if (channel > 0.0f && duty > 0) {
        writePwmOutput(MOTOR_L_LPWM, 4, 0);
        digitalWrite(MOTOR_L_LPWM, LOW);
        writePwmOutput(MOTOR_L_RPWM, 2, duty);
    } else if (channel < 0.0f && duty > 0) {
        writePwmOutput(MOTOR_L_RPWM, 2, 0);
        digitalWrite(MOTOR_L_RPWM, LOW);
        writePwmOutput(MOTOR_L_LPWM, 4, duty);
    } else {
        writePwmOutput(MOTOR_L_RPWM, 2, 0);
        writePwmOutput(MOTOR_L_LPWM, 4, 0);
        digitalWrite(MOTOR_L_RPWM, LOW);
        digitalWrite(MOTOR_L_LPWM, LOW);
    }
    writePwmOutput(MOTOR_L_RPWM_ALT, 3, 0);
    digitalWrite(MOTOR_L_RPWM_ALT, LOW);
}

void driveRightChannel(float channel, uint8_t duty) {
    // Polarity correction: positive right channel drives LPWM GPIO14, not RPWM GPIO13.
    if (channel > 0.0f && duty > 0) {
        writePwmOutput(MOTOR_R_RPWM, 0, 0);
        digitalWrite(MOTOR_R_RPWM, LOW);
        writePwmOutput(MOTOR_R_LPWM, 1, duty);
    } else if (channel < 0.0f && duty > 0) {
        writePwmOutput(MOTOR_R_LPWM, 1, 0);
        digitalWrite(MOTOR_R_LPWM, LOW);
        writePwmOutput(MOTOR_R_RPWM, 0, duty);
    } else {
        writePwmOutput(MOTOR_R_RPWM, 0, 0);
        writePwmOutput(MOTOR_R_LPWM, 1, 0);
        digitalWrite(MOTOR_R_RPWM, LOW);
        digitalWrite(MOTOR_R_LPWM, LOW);
    }
}

void applyManualDrive(float xAxis, float yAxis, int speedLevel) {
    float x = clampUnit(xAxis);
    float y = clampUnit(yAxis);
    int safeSpeed = constrain(speedLevel, 0, 5);
    float maxPwm = (safeSpeed / 5.0f) * 255.0f;

    float leftChannel = clampUnit(y + x);
    float rightChannel = clampUnit(y - x);

    uint8_t leftDuty = static_cast<uint8_t>(roundf(fabsf(leftChannel) * maxPwm));
    uint8_t rightDuty = static_cast<uint8_t>(roundf(fabsf(rightChannel) * maxPwm));

    driveLeftChannel(leftChannel, leftDuty);
    driveRightChannel(rightChannel, rightDuty);
}

// Telemetry & State Control Flags
volatile bool stream_diagnostics = false;
bool sensorDetected = false;

// US-100 Ultrasonic UART Configuration
const int US100_TRIG_PIN = 18; // US-100 TX -> ESP32 RX
const int US100_ECHO_PIN = 21; // US-100 RX -> ESP32 TX

volatile bool phase_1_active = false;
unsigned long lastUltrasonicTime = 0;
const unsigned long ultrasonicInterval = 150; // Poll US-100 every 150ms
unsigned long lastHudUltrasonicTime = 0;
const unsigned long hudUltrasonicInterval = 60; // Manual-drive safety scan cadence
const int CRITICAL_OBSTACLE_CM = 25;
int latestUltrasonicDistanceCm = -1;
bool obstacleForwardLockout = false;
// Obstacle lockout robustness: confirm before tripping, fail-open after a gap of
// valid data so a stale latch can't permanently block manual driving.
const unsigned long OBSTACLE_FAILOPEN_MS = 500; // clear latch after this long w/o valid data
const int OBSTACLE_CONFIRM_COUNT = 2;           // consecutive close reads needed to trip
unsigned long lastValidUltrasonicTime = 0;
int consecutiveCloseReads = 0;

IPAddress lastUdpClientIp(0, 0, 0, 0);
bool hasUdpClient = false;
unsigned long lastClientPacketTime = 0;
const unsigned long CLIENT_TTL_MS = 5000;

// Timing tracker
unsigned long lastHeartbeatTime = 0;
const unsigned long heartbeatInterval = 1000; // 1 second

// Simulation trackers (fallback for offline hardware tests)
float simulatedVoltage = 25.4f; // Start fully charged at 25.4V
bool discharging = true;

/**
 * Checks for physical INA226 sensor presence on the I2C bus.
 */
bool checkSensorPresence() {
    Wire.beginTransmission(INA226_ADDRESS);
    byte error = Wire.endTransmission();
    return (error == 0);
}

/**
 * Reads the raw Bus Voltage register from the INA226 sensor
 * and converts it to a standard voltage value.
 */
float readIna226Voltage() {
    Wire.beginTransmission(INA226_ADDRESS);
    Wire.write(INA226_REG_BUS_VOLTAGE);
    if (Wire.endTransmission() != 0) {
        return -1.0f; // I2C communication error
    }

    // Read 2 bytes from the Bus Voltage register
    uint8_t count = Wire.requestFrom(INA226_ADDRESS, (uint8_t)2);
    if (count == 2) {
        uint16_t rawVal = (Wire.read() << 8) | Wire.read();
        
        // INA226 Bus Voltage LSB is 1.25 mV (0.00125 V)
        float voltage = rawVal * 0.00125f;
        return voltage;
    }
    
    return -1.0f;
}

/**
 * Simulates a continuous discharging/charging curve for battery diagnostics validation.
 * Range: 21.5V to 25.4V
 */
float getSimulatedVoltage() {
    if (discharging) {
        simulatedVoltage -= 0.05f; // Drain slowly
        if (simulatedVoltage <= 21.5f) {
            discharging = false; // Recharge mode
        }
    } else {
        simulatedVoltage += 0.08f; // Recharge quickly
        if (simulatedVoltage >= 25.4f) {
            discharging = true; // Discharge mode
        }
    }
    return simulatedVoltage;
}

int readUs100DistanceCm() {
    while (Serial1.available() > 0) {
        Serial1.read();
    }

    Serial1.write(0x55);

    unsigned long readStart = millis();
    while (Serial1.available() < 2 && (millis() - readStart < 30)) {
        yield();
    }

    if (Serial1.available() >= 2) {
        uint8_t highByte = Serial1.read();
        uint8_t lowByte = Serial1.read();
        uint16_t distanceMm = (highByte << 8) | lowByte;

        if (distanceMm >= 20 && distanceMm <= 4500) {
            return distanceMm / 10;
        }
    }

    return -1;
}

void updateObstacleForwardLockout(int distanceCm) {
    if (distanceCm < 0) {
        // No valid reading. Fail-open: if the latch has been held with no valid
        // data for too long, clear it so manual driving isn't blocked forever by
        // a stale trip (e.g. one noisy read followed by failed reads).
        if (obstacleForwardLockout &&
            (millis() - lastValidUltrasonicTime > OBSTACLE_FAILOPEN_MS)) {
            obstacleForwardLockout = false;
            consecutiveCloseReads = 0;
            Serial.println("[SAFETY] Obstacle forward lockout CLEARED (no valid US-100 data, fail-open).");
        }
        return;
    }

    lastValidUltrasonicTime = millis();
    latestUltrasonicDistanceCm = distanceCm;

    // Require consecutive sub-threshold reads to trip, so a single noise-corrupted
    // frame can't fire a false ESTOP.
    if (distanceCm < CRITICAL_OBSTACLE_CM) {
        if (consecutiveCloseReads < OBSTACLE_CONFIRM_COUNT) {
            consecutiveCloseReads++;
        }
    } else {
        consecutiveCloseReads = 0;
    }

    bool shouldLockout = (consecutiveCloseReads >= OBSTACLE_CONFIRM_COUNT);
    if (obstacleForwardLockout != shouldLockout) {
        Serial.printf(
            "[SAFETY] Obstacle forward lockout %s at %d cm (threshold: < %d cm)\n",
            shouldLockout ? "ACTIVE" : "CLEARED",
            distanceCm,
            CRITICAL_OBSTACLE_CM
        );
    }
    obstacleForwardLockout = shouldLockout;
}

void sendEstopObstaclePacket() {
    const char* payload = "ESTOP_OBSTACLE";
    IPAddress targetIp = hasUdpClient ? lastUdpClientIp : IPAddress(192, 168, 4, 255);

    udpServer.beginPacket(targetIp, localPort);
    udpServer.print(payload);
    udpServer.endPacket();

    Serial.printf("[UDP ESTOP] Sent '%s' to %s:%d\n", payload, targetIp.toString().c_str(), localPort);
}

void triggerObstacleEmergencyStop(const char* source) {
    stopAllMotors();
    activeManualThrottleY = 0.0f;
    lastManualDriveTime = 0;
    Serial.printf(
        "[ESTOP] OBSTACLE emergency stop from %s. Last US-100 distance: %d cm\n",
        source,
        latestUltrasonicDistanceCm
    );
    sendEstopObstaclePacket();
}

// Aborts an in-flight EXEC_LINEAR_NODE and tells the client it failed.
// Without this, stop commands only zero the motors for one loop iteration —
// the linear-node branch re-applies PWM until tick target or watchdog.
void abortLinearNodeIfActive(const char* reason) {
    if (currentExecState != EXEC_LINEAR_NODE) return;
    currentExecState = EXEC_IDLE;
    stopAllMotors();
    char msg[48];
    snprintf(msg, sizeof(msg), "NODE_FAILED:%s", reason);
    IPAddress replyIp = hasUdpClient ? lastUdpClientIp : IPAddress(192, 168, 4, 255);
    udpServer.beginPacket(replyIp, localPort);
    udpServer.print(msg);
    udpServer.endPacket();
    Serial.printf("[PATROL_ENGINE] Linear node ABORTED (%s). Sent '%s'.\n", reason, msg);
}

void serviceHudProximitySafety(unsigned long currentMillis) {
    if (!hud_active || (currentMillis - lastHudUltrasonicTime < hudUltrasonicInterval)) {
        return;
    }

    lastHudUltrasonicTime = currentMillis;
    int distanceCm = readUs100DistanceCm();
    // Always update — a failed read (-1) is handled internally (fail-open timeout).
    updateObstacleForwardLockout(distanceCm);

    if (obstacleForwardLockout) {
        if (activeManualThrottleY > 0.0f) {
            triggerObstacleEmergencyStop("background_scan");
        }
        if (isManualUpActive) {
            isManualUpActive = false;
            stopAllMotors();
            Serial.println("[SAFETY ALERT] 97 - Manual Up Obstacle Detected!");
        }
    }
}

void setup() {
    Serial.begin(115200);
    delay(1000);
    Serial.println("\n--- SENTINEL TANK INITIALIZING (POWER MONITOR ONLY) ---");

    // Initialize UART Serial1 for US-100 sensor (9600 baud, 8N1, RX=18, TX=21)
    Serial1.begin(9600, SERIAL_8N1, US100_TRIG_PIN, US100_ECHO_PIN);
    Serial.println("[UART] US-100 Serial1 interface initialized (9600 baud).");

    // Initialize BTS7960 Pins
    pinMode(MOTOR_R_RPWM, OUTPUT);
    pinMode(MOTOR_R_LPWM, OUTPUT);
    pinMode(MOTOR_L_RPWM, OUTPUT);
    pinMode(MOTOR_L_LPWM, OUTPUT);
    pinMode(MOTOR_L_RPWM_ALT, OUTPUT);
    digitalWrite(MOTOR_R_RPWM, LOW);
    digitalWrite(MOTOR_R_LPWM, LOW);
    digitalWrite(MOTOR_L_RPWM, LOW);
    digitalWrite(MOTOR_L_LPWM, LOW);
    digitalWrite(MOTOR_L_RPWM_ALT, LOW);

    // Initialize A3144 Encoder Pins
    pinMode(ENCODER_L_PIN, INPUT_PULLUP);
    pinMode(ENCODER_R_PIN, INPUT_PULLUP);
    ensureEncoderInterruptsAttached();

    // Configure standard LEDC channels at 20kHz and 8-bit resolution
#if ESP_ARDUINO_VERSION >= ESP_ARDUINO_VERSION_VAL(3, 0, 0)
    ledcAttachChannel(MOTOR_R_RPWM, 20000, 8, 0);
    ledcAttachChannel(MOTOR_R_LPWM, 20000, 8, 1);
    ledcAttachChannel(MOTOR_L_RPWM, 20000, 8, 2);
    ledcAttachChannel(MOTOR_L_RPWM_ALT, 20000, 8, 3);
    ledcAttachChannel(MOTOR_L_LPWM, 20000, 8, 4);
#else
    ledcSetup(0, 20000, 8);
    ledcAttachPin(MOTOR_R_RPWM, 0);
    ledcSetup(1, 20000, 8);
    ledcAttachPin(MOTOR_R_LPWM, 1);
    ledcSetup(2, 20000, 8);
    ledcAttachPin(MOTOR_L_RPWM, 2);
    ledcSetup(3, 20000, 8);
    ledcAttachPin(MOTOR_L_RPWM_ALT, 3);
    ledcSetup(4, 20000, 8);
    ledcAttachPin(MOTOR_L_LPWM, 4);
#endif
    Serial.println("[LEDC] Motor PWM channels initialized (20kHz, 8-bit, GPIO13, 14, 38, 39 & 41).");

    // Initialize I2C interface on designated S3 GPIOs
    Wire.begin(I2C_SDA_PIN, I2C_SCL_PIN);
    Wire.setTimeOut(100); // 100 ms timeout to prevent bus locks
    Serial.printf("[I2C] Bus active on SDA: GPIO %d, SCL: GPIO %d\n", I2C_SDA_PIN, I2C_SCL_PIN);

    // Full I2C bus scan for diagnostics
    Serial.println("[I2C] Starting full bus scan...");
    int devicesFound = 0;
    for (uint8_t addr = 1; addr < 127; addr++) {
        Wire.beginTransmission(addr);
        byte error = Wire.endTransmission();
        if (error == 0) {
            Serial.printf("[I2C] [FOUND] Device at address 0x%02X\n", addr);
            devicesFound++;
        }
    }
    Serial.printf("[I2C] Bus scan complete. %d device(s) found.\n", devicesFound);

    // Verify if INA226 is present on default address 0x40
    sensorDetected = checkSensorPresence();
    if (sensorDetected) {
        Serial.println("[I2C] [SUCCESS] INA226 battery sensor detected at address 0x40");
    } else {
        Serial.println("[I2C] [WARNING] INA226 sensor NOT found at 0x40! Fallback to simulator driver active.");
    }

    // Verify if BNO055 is present on I2C fallback address 0x29
    Serial.println("[BNO055] Initializing Adafruit BNO055 driver...");
    if (!bno.begin()) {
        Serial.println("[BNO055] [WARNING] BNO055 sensor NOT found at address 0x29! Fallback to simulator driver active.");
    } else {
        Serial.println("[BNO055] [SUCCESS] BNO055 sensor detected at address 0x29!");
        bno.setExtCrystalUse(true);
        bnoInitialized = true;

        // Restore previously-saved calibration offsets from NVS, if any.
        // setSensorOffsets() must run while the BNO055 is in CONFIG mode; the
        // Adafruit driver handles the mode switch internally.
        calibStore.begin(CALIB_NS, true);  // read-only
        if (calibStore.isKey(CALIB_KEY)) {
            adafruit_bno055_offsets_t storedOffsets;
            size_t expected = sizeof(storedOffsets);
            size_t got = calibStore.getBytes(CALIB_KEY, &storedOffsets, expected);
            if (got == expected) {
                bno.setSensorOffsets(storedOffsets);
                Serial.println("[BNO055] Restored calibration offsets from NVS.");
            } else {
                Serial.printf("[BNO055] NVS calibration size mismatch (got %u, expected %u). Ignoring.\n",
                              (unsigned)got, (unsigned)expected);
            }
        } else {
            Serial.println("[BNO055] No saved calibration in NVS. Fresh calibration required.");
        }
        calibStore.end();
    }

    // Restore turn ticks-per-degree (from a previous CMD_CALIB_TURN spin), if any.
    calibStore.begin(TURN_CALIB_NS, true);  // read-only
    turnTicksPerDeg = calibStore.getFloat(TURN_CALIB_KEY, 0.0f);
    calibStore.end();
    if (turnTicksPerDeg > 0.0f) {
        Serial.printf("[TURN_CALIB] Restored %.3f ticks/° from NVS.\n", turnTicksPerDeg);
    } else {
        Serial.println("[TURN_CALIB] No turn calibration in NVS. Tick-gated deceleration disabled until CMD_CALIB_TURN runs.");
    }

    // Start Access Point Config
    if (!WiFi.softAPConfig(localIP, gatewayIP, subnetMask)) {
        Serial.println("[WIFI] AP config failed!");
    }

    if (WiFi.softAP(apSSID, apPassword, 1, 0, 4)) {
        Serial.printf("[WIFI] Standalone AP active. SSID: '%s'\n", apSSID);
        Serial.print("[WIFI] IP Address: ");
        Serial.println(WiFi.softAPIP());
    } else {
        Serial.println("[WIFI] softAP activation failed!");
    }

    // Start UDP Receiver
    udpServer.begin(localPort);
    Serial.printf("[UDP] Server listening on port %d\n", localPort);
}

void loop() {
    unsigned long currentMillis = millis();

    // 1. Process Incoming Command Packets
    int packetSize = udpServer.parsePacket();
    if (packetSize) {
        char packetBuffer[64];
        int len = udpServer.read(packetBuffer, 63);
        if (len > 0) {
            packetBuffer[len] = 0;
            // Trim whitespace
            String command = String(packetBuffer);
            command.trim();
            lastUdpClientIp = udpServer.remoteIP();
            hasUdpClient = true;
            lastClientPacketTime = currentMillis;

            if (command == "START_DIAG") {
                stream_diagnostics = true;
                Serial.println("[UDP CMD] Received 'START_DIAG'. Enabling on-demand I2C telemetry stream.");
            } else if (command == "STOP_DIAG") {
                stream_diagnostics = false;
                Serial.println("[UDP CMD] Received 'STOP_DIAG'. Disabling telemetry; placing I2C bus to sleep.");
            } else if (command == "START_HUD") {
                hud_active = true;
                phase_3_active = false;
                phase_4_active = false;
                phase_5_active = false;
                currentTurnAction = TURN_NONE;
                lastManualDriveTime = 0;
                activeManualThrottleY = 0.0f;
                lastHudUltrasonicTime = 0;
                // Clear any stale obstacle latch on (re)entering manual mode so a
                // trip from a previous session doesn't block the first forward drive.
                obstacleForwardLockout = false;
                consecutiveCloseReads = 0;
                lastJogTimeL = 0;
                lastJogTimeR = 0;
                ensureEncoderInterruptsAttached();
                stopAllMotors();
                Serial.println("[UDP CMD] Received 'START_HUD'. Enabling manual drive HUD and odometry telemetry.");
            } else if (command == "STOP_HUD") {
                hud_active = false;
                lastManualDriveTime = 0;
                activeManualThrottleY = 0.0f;
                currentTurnAction = TURN_NONE;
                abortLinearNodeIfActive("abort");
                stopAllMotors();
                Serial.println("[UDP CMD] Received 'STOP_HUD'. Manual drive HUD disabled and motors stopped.");
            } else if (command.startsWith("DIR:")) {
                hud_active = true;
                phase_3_active = false;
                phase_4_active = false;
                phase_5_active = false;
                currentTurnAction = TURN_NONE;
                abortLinearNodeIfActive("abort");
                ensureEncoderInterruptsAttached();
                
                if (command == "DIR:STOP") {
                    isManualUpActive = false;
                    activeManualThrottleY = 0.0f;
                    stopAllMotors();
                } else if (command == "DIR:UP,3") {
                    if (!isManualUpActive) {
                        manualTargetHeading = getCurrentHeading();
                        isManualUpActive = true;
                    }
                    activeManualThrottleY = 1.0f;
                    lastManualDriveTime = millis();
                } else {
                    isManualUpActive = false;
                    char dirStr[16];
                    int speedLevel = 0;
                    if (sscanf(command.c_str(), "%15[^,],%d", dirStr, &speedLevel) == 2) {
                        float xAxis = 0.0f;
                        float yAxis = 0.0f;
                        String dir = String(dirStr);
                        
                        if (dir == "DIR:UP") { xAxis = 0.0f; yAxis = 1.0f; }
                        else if (dir == "DIR:DOWN") { xAxis = 0.0f; yAxis = -1.0f; }
                        else if (dir == "DIR:LEFT") { xAxis = -1.0f; yAxis = 0.0f; }
                        else if (dir == "DIR:RIGHT") { xAxis = 1.0f; yAxis = 0.0f; }

                        
                        if (obstacleForwardLockout && yAxis > 0.0f) {
                            triggerObstacleEmergencyStop("teach_drive_drop");
                        } else {
                            activeManualThrottleY = yAxis;
                            applyManualDrive(xAxis, yAxis, speedLevel);
                            lastManualDriveTime = millis();
                        }
                    } else {
                        Serial.printf("[UDP CMD] Malformed DIR payload ignored: '%s'\n", command.c_str());
                    }
                }
            } else if (command.startsWith("DRIVE:")) {
                isManualUpActive = false;
                float xAxis = 0.0f;
                float yAxis = 0.0f;
                int speedLevel = 0;
                if (sscanf(command.c_str(), "DRIVE:%f,%f,%d", &xAxis, &yAxis, &speedLevel) == 3
                    && isfinite(xAxis) && isfinite(yAxis)) {
                    hud_active = true;
                    phase_3_active = false;
                    phase_4_active = false;
                    phase_5_active = false;
                    currentTurnAction = TURN_NONE;
                    abortLinearNodeIfActive("abort");
                    ensureEncoderInterruptsAttached();
                    if (obstacleForwardLockout && yAxis > 0.0f) {
                        triggerObstacleEmergencyStop("forward_drive_drop");
                        Serial.printf(
                            "[SAFETY] Dropped forward DRIVE packet while obstacle is under %d cm: '%s'\n",
                            CRITICAL_OBSTACLE_CM,
                            command.c_str()
                        );
                    } else {
                        activeManualThrottleY = yAxis;
                        applyManualDrive(xAxis, yAxis, speedLevel);
                        lastManualDriveTime = millis();
                    }
                } else {
                    Serial.printf("[UDP CMD] Malformed DRIVE payload ignored: '%s'\n", command.c_str());
                }
            } else if (command == "START_PHASE_1") {
                phase_1_active = true;
                Serial.println("[UDP CMD] Received 'START_PHASE_1'. Enabling US-100 UART telemetry stream.");
            } else if (command == "STOP_PHASE_1") {
                phase_1_active = false;
                Serial.println("[UDP CMD] Received 'STOP_PHASE_1'. Disabling US-100 UART telemetry stream.");
            } else if (command == "START_PHASE_2") {
                phase_2_active = true;
                Serial.println("[UDP CMD] Received 'START_PHASE_2'. Enabling BNO055 IMU telemetry stream.");
            } else if (command == "STOP_PHASE_2") {
                phase_2_active = false;
                Serial.println("[UDP CMD] Received 'STOP_PHASE_2'. Disabling BNO055 IMU telemetry stream.");
            } else if (command == "START_PHASE_3") {
                hud_active = false;
                phase_3_active = true;
                lastJogTimeL = 0;
                lastJogTimeR = 0;
                Serial.println("[UDP CMD] Received 'START_PHASE_3'. Enabling Low-Power Propulsion Check.");
            } else if (command == "STOP_PHASE_3") {
                phase_3_active = false;
                lastJogTimeL = 0;
                lastJogTimeR = 0;
                stopAllMotors();
                Serial.println("[UDP CMD] Received 'STOP_PHASE_3'. Disabling Propulsion Check and stopping motors.");
            } else if (command == "START_PHASE_4") {
                hud_active = false;
                phase_4_active = true;
                left_tick_count = 0;
                right_tick_count = 0;
                lastJogTimeL = 0;
                lastJogTimeR = 0;
                ensureEncoderInterruptsAttached();
                Serial.println("[UDP CMD] Received 'START_PHASE_4'. Enabling Odometry Encoders & Interrupts.");
            } else if (command == "STOP_PHASE_4") {
                phase_4_active = false;
                Serial.println("[UDP CMD] Received 'STOP_PHASE_4'. Disabling Phase 4 telemetry; encoder interrupts remain armed.");
            } else if (command == "START_PHASE_5") {
                hud_active = false;
                phase_5_active = true;
                currentTurnAction = TURN_NONE;
                Serial.println("[UDP CMD] Received 'START_PHASE_5'. Enabling Automated Maneuver Verification.");
            } else if (command == "STOP_PHASE_5") {
                phase_5_active = false;
                currentTurnAction = TURN_NONE;
                stopAllMotors();
                Serial.println("[UDP CMD] Received 'STOP_PHASE_5'. Stopping all motor turns.");
            } else if (command == "STOP_WIZARD") {
                hud_active = false;
                phase_5_active = false;
                phase_4_active = false;
                phase_3_active = false;
                currentTurnAction = TURN_NONE;
                abortLinearNodeIfActive("abort");
                lastJogTimeL = 0;
                lastJogTimeR = 0;
                stopAllMotors();
                Serial.println("[UDP CMD] Received 'STOP_WIZARD'. Stopping wizard modes and disabling all motors.");
            } else if ((phase_3_active || phase_4_active) && command == "JOG_L_FWD") {
                lastJogTimeL = millis();
            } else if ((phase_3_active || phase_4_active) && command == "JOG_R_FWD") {
                lastJogTimeR = millis();
            } else if ((phase_3_active || phase_4_active) && command == "MOTOR_STOP") {
                lastJogTimeL = 0;
                lastJogTimeR = 0;
            } else if ((phase_5_active || hud_active) && command == "CMD_TURN_L90") {
                if (currentTurnAction != TURN_NONE) {
                    Serial.println("[UDP CMD] Ignoring 'CMD_TURN_L90': turn already in flight.");
                } else {
                    beginTurn(TURN_L90, -90.0f, TURN_MAX_TIMEOUT_90_MS);
                    Serial.printf("[UDP CMD] Received 'CMD_TURN_L90'. Start: %.2f° -> Target: %.2f°\n", turnStartHeading, turnTargetHeading);
                }
            } else if ((phase_5_active || hud_active) && command == "CMD_TURN_R90") {
                if (currentTurnAction != TURN_NONE) {
                    Serial.println("[UDP CMD] Ignoring 'CMD_TURN_R90': turn already in flight.");
                } else {
                    beginTurn(TURN_R90, 90.0f, TURN_MAX_TIMEOUT_90_MS);
                    Serial.printf("[UDP CMD] Received 'CMD_TURN_R90'. Start: %.2f° -> Target: %.2f°\n", turnStartHeading, turnTargetHeading);
                }
            } else if (command == "CMD_TURN_180") {
                if (currentTurnAction != TURN_NONE) {
                    Serial.println("[UDP CMD] Ignoring 'CMD_TURN_180': turn already in flight.");
                } else {
                    beginTurn(TURN_180, 180.0f, TURN_MAX_TIMEOUT_180_MS);
                    Serial.printf("[UDP CMD] Received 'CMD_TURN_180'. Start: %.2f° -> Target: %.2f°\n", turnStartHeading, turnTargetHeading);
                }
            } else if (command == "CMD_CALIB_TURN") {
                // Self-calibration: spin 360° CW at the normal turn speed (so track
                // slippage matches real turns), count encoder ticks, derive ticks/degree.
                IPAddress replyIp = hasUdpClient ? lastUdpClientIp : IPAddress(192, 168, 4, 255);
                if (currentTurnAction != TURN_NONE || currentExecState != EXEC_IDLE) {
                    Serial.println("[TURN_CALIB] Refused: motion already in flight.");
                    udpServer.beginPacket(replyIp, localPort);
                    udpServer.print("TURN_CALIB_ERROR:busy");
                    udpServer.endPacket();
                } else if (!bnoInitialized) {
                    // Calibrating against the simulated heading would be meaningless.
                    Serial.println("[TURN_CALIB] Refused: BNO055 not initialized.");
                    udpServer.beginPacket(replyIp, localPort);
                    udpServer.print("TURN_CALIB_ERROR:no_bno");
                    udpServer.endPacket();
                } else {
                    beginTurn(TURN_CALIB, 0.0f, TURN_CALIB_TIMEOUT_MS);
                    calibCumRotation = 0.0f;
                    calibLastHeading = turnStartHeading;
                    Serial.printf("[TURN_CALIB] Starting 360° calibration spin. Start: %.2f°\n", turnStartHeading);
                }
            } else if (command.startsWith("PLAYBACK_NODE:") &&
                       currentTurnAction == TURN_NONE &&
                       currentExecState != EXEC_LINEAR_NODE) {
                stopAllMotors();
                char cmdStr[16];
                int lTarget = 0;
                int rTarget = 0;
                float hTarget = 0.0f;
                if (sscanf(command.c_str(), "PLAYBACK_NODE:%15[^,],%d,%d,%f", cmdStr, &lTarget, &rTarget, &hTarget) == 4) {
                    Serial.printf("[PATROL_ENGINE] Node Received -> CMD: %s | L_Target: %d | R_Target: %d | H_Target: %.2f\n", cmdStr, lTarget, rTarget, hTarget);
                    
                    String cmdType = String(cmdStr);
                    if (cmdType == "DIR:UP" || cmdType == "DIR:DOWN") {
                        // 1. Hard Brake
                        stopAllMotors();
                        
                        // 2. Interrupt Base Reset
                        left_tick_count = 0;
                        right_tick_count = 0;
                        ensureEncoderInterruptsAttached();
                        
                        // 3. State Transition
                        currentExecState = EXEC_LINEAR_NODE;
                        currentLinearCmdIsUp = (cmdType == "DIR:UP");
                        targetLeftTicks = lTarget; // Preserved for telemetry only
                        targetRightTicks = rTarget;
                        // Lock onto current heading to eliminate absolute compass drift during infinite loops
                        targetHeadingDeg = getCurrentHeading();
                        linearStartTime = millis();
                        lastLinearUltrasonicTime = 0;
                        
                        Serial.printf("[PATROL_ENGINE] Activated Linear Node -> Cmd: %s | L_Target: %d | R_Target: %d | H_Target: %.2f\n",
                                      cmdStr, lTarget, rTarget, targetHeadingDeg);
                    } else if (cmdType == "CMD_TURN_L90" || cmdType == "CMD_TURN_R90" || cmdType == "CMD_TURN_180") {
                        stopAllMotors();
                        TurnAction action = (cmdType == "CMD_TURN_L90") ? TURN_L90 : ((cmdType == "CMD_TURN_R90") ? TURN_R90 : TURN_180);
                        float angleOffset = (cmdType == "CMD_TURN_L90") ? -90.0f : ((cmdType == "CMD_TURN_R90") ? 90.0f : 180.0f);
                        beginTurn(action, angleOffset, (cmdType == "CMD_TURN_180") ? TURN_MAX_TIMEOUT_180_MS : TURN_MAX_TIMEOUT_90_MS);
                        Serial.printf("[PATROL_ENGINE] Activated Turn Node -> Cmd: %s | Start: %.2f° -> Target: %.2f°\n", cmdStr, turnStartHeading, turnTargetHeading);
                    } else {
                        // Safe Dry-Run Mock Echo Handshake for other commands
                        udpServer.beginPacket(lastUdpClientIp, localPort);
                        udpServer.print("NODE_COMPLETE");
                        udpServer.endPacket();
                    }
                } else {
                    Serial.printf("[PATROL_ENGINE] Malformed PLAYBACK_NODE payload: '%s'\n", command.c_str());
                }
            } else if (command == "CALIB_SAVE") {
                // Persist current BNO055 offsets to NVS so the device boots calibrated.
                // Refuse if the BNO055 is absent (simulator mode) or if the system
                // calibration level is too low to produce meaningful offsets.
                IPAddress replyIp = hasUdpClient ? lastUdpClientIp : IPAddress(192, 168, 4, 255);
                if (!bnoInitialized) {
                    Serial.println("[CALIB] Save refused: BNO055 not initialized.");
                    udpServer.beginPacket(replyIp, localPort);
                    udpServer.print("CALIB_ERROR:no_bno");
                    udpServer.endPacket();
                } else {
                    uint8_t sys, gyro, accel, mag;
                    bno.getCalibration(&sys, &gyro, &accel, &mag);
                    if (sys < 2) {
                        Serial.printf("[CALIB] Save refused: sys=%d (need >=2).\n", sys);
                        udpServer.beginPacket(replyIp, localPort);
                        udpServer.print("CALIB_ERROR:not_ready");
                        udpServer.endPacket();
                    } else {
                        adafruit_bno055_offsets_t offsets;
                        bno.getSensorOffsets(offsets);
                        calibStore.begin(CALIB_NS, false);  // read/write
                        size_t written = calibStore.putBytes(CALIB_KEY, &offsets, sizeof(offsets));
                        calibStore.end();
                        if (written == sizeof(offsets)) {
                            Serial.printf("[CALIB] Saved offsets to NVS (sys=%d gyro=%d accel=%d mag=%d).\n",
                                          sys, gyro, accel, mag);
                            udpServer.beginPacket(replyIp, localPort);
                            udpServer.print("CALIB_SAVED");
                            udpServer.endPacket();
                        } else {
                            Serial.printf("[CALIB] NVS write failed (wrote %u of %u bytes).\n",
                                          (unsigned)written, (unsigned)sizeof(offsets));
                            udpServer.beginPacket(replyIp, localPort);
                            udpServer.print("CALIB_ERROR:nvs_write");
                            udpServer.endPacket();
                        }
                    }
                }
            } else if (command == "CALIB_CLEAR") {
                calibStore.begin(CALIB_NS, false);
                bool removed = calibStore.remove(CALIB_KEY);
                calibStore.end();
                Serial.printf("[CALIB] Cleared NVS calibration (removed=%d).\n", removed);
                IPAddress replyIp = hasUdpClient ? lastUdpClientIp : IPAddress(192, 168, 4, 255);
                udpServer.beginPacket(replyIp, localPort);
                udpServer.print("CALIB_CLEARED");
                udpServer.endPacket();
            } else {
                Serial.printf("[UDP CMD] Unknown command received: '%s'\n", command.c_str());
            }
        }
    }

    serviceHudProximitySafety(currentMillis);

    // 2. Transmit periodic Heartbeats / On-Demand Telemetry every 1000ms
    if (currentMillis - lastHeartbeatTime >= heartbeatInterval) {
        lastHeartbeatTime = currentMillis;

        // Invalidate sticky client IP if no inbound traffic for CLIENT_TTL_MS
        if (hasUdpClient && (currentMillis - lastClientPacketTime > CLIENT_TTL_MS)) {
            hasUdpClient = false;
            Serial.println("[UDP] Client IP invalidated (no inbound packets for 5s).");
        }

        char packetPayload[128];

        if (stream_diagnostics) {
            // Telemetry Enabled: Poll INA226 (or simulate if missing)
            float voltage = -1.0f;
            
            if (sensorDetected) {
                voltage = readIna226Voltage();
                if (voltage < 0.0f) {
                    Serial.println("[I2C] [ERROR] Read failed! Re-trying bus scan...");
                    sensorDetected = checkSensorPresence();
                    voltage = getSimulatedVoltage(); // fallback if reading failed mid-run
                }
            } else {
                // Retry detection each cycle in case sensor was connected late
                sensorDetected = checkSensorPresence();
                if (sensorDetected) {
                    Serial.println("[I2C] [RECOVERED] INA226 sensor now detected!");
                    voltage = readIna226Voltage();
                    if (voltage < 0.0f) voltage = getSimulatedVoltage();
                } else {
                    voltage = getSimulatedVoltage();
                }
            }

            // Construct telemetry response
            snprintf(packetPayload, sizeof(packetPayload), "HEARTBEAT|VOLTAGE:%.2f", voltage);
            Serial.printf("[UDP TELEMETRY] Sent payload: '%s' to %s:%d\n", 
                          packetPayload, broadcastAddress, localPort);

        } else {
            // Telemetry Disabled: Keep I2C bus completely silent
            snprintf(packetPayload, sizeof(packetPayload), "HEARTBEAT");
            Serial.printf("[UDP HEARTBEAT] Sent payload: '%s' to %s:%d (I2C silent)\n", 
                          packetPayload, broadcastAddress, localPort);
        }

        // Broadcast to network
        udpServer.beginPacket(broadcastAddress, localPort);
        udpServer.print(packetPayload);
        udpServer.endPacket();
    }

    // 2b. Periodic BNO055 calibration status broadcast at 1Hz when the IMU is present.
    // Trivial payload (~13 bytes); always streamed so the diagnostics UI never lags.
    if (bnoInitialized && (currentMillis - lastCalibBroadcast >= calibInterval)) {
        lastCalibBroadcast = currentMillis;
        uint8_t sys, gyro, accel, mag;
        bno.getCalibration(&sys, &gyro, &accel, &mag);
        char calibPayload[32];
        snprintf(calibPayload, sizeof(calibPayload), "CALIB:%d,%d,%d,%d", sys, gyro, accel, mag);
        udpServer.beginPacket(broadcastAddress, localPort);
        udpServer.print(calibPayload);
        udpServer.endPacket();
    }

    // 3. Periodic Ultrasonic UART readings & telemetry (runs at 150ms intervals while active)
    if (phase_1_active && (currentMillis - lastUltrasonicTime >= ultrasonicInterval)) {
        lastUltrasonicTime = currentMillis;

        int distanceCm = readUs100DistanceCm();
        updateObstacleForwardLockout(distanceCm);

        // On read failure, report -1 (no data) rather than a fake distance — the
        // app renders this as "no reading" instead of a phantom close obstacle.

        // E. Send telemetry payload over UDP
        char obstaclePayload[64];
        snprintf(obstaclePayload, sizeof(obstaclePayload), "HEARTBEAT|DISTANCE:%d", distanceCm);
        
        udpServer.beginPacket(broadcastAddress, localPort);
        udpServer.print(obstaclePayload);
        udpServer.endPacket();

        // Print debug to USB Serial
        Serial.printf("[UDP ULTRASONIC] Sent distance: %d cm\n", distanceCm);
    }

    // 4. Periodic BNO055 IMU Readings & telemetry (runs at 100ms intervals while active)
    if ((phase_2_active || phase_5_active || hud_active) && (currentMillis - lastIMUTime >= imuInterval)) {
        lastIMUTime = currentMillis;

        float heading = -1.0f;
        if (bnoInitialized) {
            sensors_event_t event;
            bno.getEvent(&event);
            heading = event.orientation.x; // Yaw / Heading is orientation.x
        }

        // Fallback simulator if BNO055 is not initialized
        if (!bnoInitialized) {
            if (currentTurnAction == TURN_NONE) {
                simHeading += 1.0f;
                if (simHeading >= 360.0f) {
                    simHeading -= 360.0f;
                }
            }
            heading = simHeading;
        }

        // Send telemetry payload over UDP
        char headingPayload[64];
        snprintf(headingPayload, sizeof(headingPayload), "HEADING:%.2f", heading);
        
        udpServer.beginPacket(broadcastAddress, localPort);
        udpServer.print(headingPayload);
        udpServer.endPacket();

        // Print debug to USB Serial
        Serial.printf("[UDP IMU] Sent heading: %.2f deg\n", heading);
    }

    // 5. Phase 3 & 4 Safe Motor Jog Operations
    if (phase_3_active || phase_4_active) {
        unsigned long now = millis();

        // Left Track Jog Control
        if (now - lastJogTimeL < JOG_TIMEOUT_MS) {
#if ESP_ARDUINO_VERSION >= ESP_ARDUINO_VERSION_VAL(3, 0, 0)
            ledcWrite(MOTOR_L_RPWM, 115); // Boosted 45% duty cycle to GPIO38
            ledcWrite(MOTOR_L_RPWM_ALT, 115); // Boosted 45% duty cycle to GPIO41
#else
            ledcWrite(2, 115); // Channel 2 -> Left RPWM (GPIO38)
            ledcWrite(3, 115); // Channel 3 -> Left RPWM Alt (GPIO41)
#endif
            digitalWrite(MOTOR_L_LPWM, LOW);
        } else {
#if ESP_ARDUINO_VERSION >= ESP_ARDUINO_VERSION_VAL(3, 0, 0)
            ledcWrite(MOTOR_L_RPWM, 0);
            ledcWrite(MOTOR_L_RPWM_ALT, 0);
#else
            ledcWrite(2, 0);
            ledcWrite(3, 0);
#endif
            digitalWrite(MOTOR_L_LPWM, LOW);
        }

        // Right Track Jog Control (Polarity Correction: drive LPWM GPIO14, keep RPWM GPIO13 LOW)
        if (now - lastJogTimeR < JOG_TIMEOUT_MS) {
#if ESP_ARDUINO_VERSION >= ESP_ARDUINO_VERSION_VAL(3, 0, 0)
            ledcWrite(MOTOR_R_LPWM, 115); // Boosted 45% duty cycle to GPIO14
            ledcWrite(MOTOR_R_RPWM, 0);
#else
            ledcWrite(1, 115); // Channel 1 -> Right LPWM (GPIO14)
            ledcWrite(0, 0);   // Channel 0 -> Right RPWM (GPIO13)
#endif
            digitalWrite(MOTOR_R_RPWM, LOW);
        } else {
#if ESP_ARDUINO_VERSION >= ESP_ARDUINO_VERSION_VAL(3, 0, 0)
            ledcWrite(MOTOR_R_LPWM, 0);
            ledcWrite(MOTOR_R_RPWM, 0);
#else
            ledcWrite(1, 0);
            ledcWrite(0, 0);
#endif
            digitalWrite(MOTOR_R_RPWM, LOW);
        }
    } else if (currentTurnAction == TURN_CALIB) {
        // Calibration spin: rotate 360° CW at the normal turn speed (so track
        // slippage matches real turns), integrating IMU rotation until a full
        // revolution, then derive ticks-per-degree from the encoder deltas.
        // Only reachable with a live BNO055 (CMD_CALIB_TURN refuses otherwise).
        unsigned long now = millis();
        float currentHeading = getCurrentHeading();
        calibCumRotation += getAngleDifference(currentHeading, calibLastHeading);
        calibLastHeading = currentHeading;

        bool spinComplete = fabsf(calibCumRotation) >= 360.0f;
        bool timeoutTriggered = (now - turnStartTime >= turnMaxTimeout);

        if (!spinComplete && !timeoutTriggered) {
            // Spin CW (Left FORWARD, Right REVERSE) — same writes as a real CW turn
#if ESP_ARDUINO_VERSION >= ESP_ARDUINO_VERSION_VAL(3, 0, 0)
            ledcWrite(MOTOR_L_RPWM, TURN_SPIN_PWM);
            ledcWrite(MOTOR_L_RPWM_ALT, TURN_SPIN_PWM);
            ledcWrite(MOTOR_L_LPWM, 0);
            ledcWrite(MOTOR_R_RPWM, TURN_SPIN_PWM);
            ledcWrite(MOTOR_R_LPWM, 0);
#else
            ledcWrite(2, TURN_SPIN_PWM);
            ledcWrite(3, TURN_SPIN_PWM);
            ledcWrite(4, 0);
            ledcWrite(0, TURN_SPIN_PWM);
            ledcWrite(1, 0);
#endif
            digitalWrite(MOTOR_L_LPWM, LOW);
            digitalWrite(MOTOR_R_LPWM, LOW);
        } else {
            stopAllMotors();
            currentTurnAction = TURN_NONE;
            char calibMsg[48];
            if (spinComplete) {
                uint32_t leftDelta = left_tick_count - turnStartLeftTicks;
                uint32_t rightDelta = right_tick_count - turnStartRightTicks;
                float tpd = (float)max(leftDelta, rightDelta) / 360.0f;
                calibStore.begin(TURN_CALIB_NS, false);
                calibStore.putFloat(TURN_CALIB_KEY, tpd);
                calibStore.end();
                turnTicksPerDeg = tpd;
                snprintf(calibMsg, sizeof(calibMsg), "TURN_CALIB_DONE:%.3f", tpd);
                Serial.printf("[TURN_CALIB] Done. L=%u R=%u ticks over 360° -> %.3f ticks/° (saved to NVS).\n",
                              (unsigned)leftDelta, (unsigned)rightDelta, tpd);
            } else {
                snprintf(calibMsg, sizeof(calibMsg), "TURN_CALIB_ERROR:timeout");
                Serial.printf("[TURN_CALIB] Timeout after %.1f° of rotation. Calibration NOT saved.\n",
                              fabsf(calibCumRotation));
            }
            IPAddress replyIp = hasUdpClient ? lastUdpClientIp : IPAddress(192, 168, 4, 255);
            udpServer.beginPacket(replyIp, localPort);
            udpServer.print(calibMsg);
            udpServer.endPacket();
        }
    } else if (currentTurnAction != TURN_NONE) {
        unsigned long now = millis();

        // Periodically simulate heading changes in software mode if BNO055 is not physically active
        // NOTE: Update simHeading BEFORE reading getCurrentHeading() to avoid 1-iteration lag
        static unsigned long lastSimTurnTime = 0;
        static uint8_t lastSpinPwm = TURN_SPIN_PWM; // previous iteration's duty, scales the sim rate
        if (!bnoInitialized && (now - lastSimTurnTime >= 20)) {
            lastSimTurnTime = now;
            // 40% duty spins the tank at ~90 deg/second (1.8 deg per 20ms); creep slows it proportionally
            float simStep = 1.8f * ((float)lastSpinPwm / (float)TURN_SPIN_PWM);
            if (currentTurnAction == TURN_L90) {
                simHeading -= simStep;
            } else if (currentTurnAction == TURN_R90 || currentTurnAction == TURN_180) {
                simHeading += simStep;
            }
            simHeading = normalizeAngle(simHeading);
        }

        float currentHeading = getCurrentHeading();
        float headingErrorSigned = getAngleDifference(currentHeading, turnTargetHeading);
        float headingError = fabsf(headingErrorSigned);

        // Encoder/heading-gated deceleration: drop to creep speed before reaching
        // the target so momentum can't carry the tank past it. The tick gate fires
        // at a fraction of the calibrated expected total (0 = uncalibrated, gate
        // off); the heading gate also slows post-overshoot correction spins so
        // the tank stops oscillating across the target at full speed.
        uint32_t tickProgress = max(left_tick_count - turnStartLeftTicks,
                                    right_tick_count - turnStartRightTicks);
        bool nearTarget = (turnExpectedTicks > 0 &&
                           tickProgress >= (uint32_t)(turnExpectedTicks * TURN_DECEL_TICK_FRACTION))
                       || (headingError <= TURN_DECEL_HEADING_ERR);
        uint8_t spinPwm = nearTarget ? TURN_CREEP_PWM : TURN_SPIN_PWM;
        lastSpinPwm = spinPwm;

        // Check closed-loop termination criteria:
        // 1. Heading is within tolerance of target for 100ms consecutive
        // 2. Or safety watchdog timeout triggered
        if (headingError <= TURN_TOLERANCE) {
            if (turnDwellStartTime == 0) {
                turnDwellStartTime = now;
            }
        } else {
            turnDwellStartTime = 0; // Reset if it coasts out of tolerance
        }

        bool targetReached = (turnDwellStartTime != 0 && (now - turnDwellStartTime >= 100));
        bool timeoutTriggered = (now - turnStartTime >= turnMaxTimeout);

        if (!targetReached && !timeoutTriggered) {
            if (turnDwellStartTime != 0) {
                // Inside tolerance zone but still dwelling: drop motors to stabilize
#if ESP_ARDUINO_VERSION >= ESP_ARDUINO_VERSION_VAL(3, 0, 0)
                ledcWrite(MOTOR_L_RPWM, 0);
                ledcWrite(MOTOR_L_RPWM_ALT, 0);
                ledcWrite(MOTOR_L_LPWM, 0);
                ledcWrite(MOTOR_R_RPWM, 0);
                ledcWrite(MOTOR_R_LPWM, 0);
#else
                ledcWrite(2, 0);
                ledcWrite(3, 0);
                ledcWrite(4, 0);
                ledcWrite(0, 0);
                ledcWrite(1, 0);
#endif
                digitalWrite(MOTOR_L_RPWM, LOW);
                digitalWrite(MOTOR_L_RPWM_ALT, LOW);
                digitalWrite(MOTOR_R_RPWM, LOW);
                digitalWrite(MOTOR_L_LPWM, LOW);
                digitalWrite(MOTOR_R_LPWM, LOW);
            } else {
                // Apply corresponding PWM signals dynamically based on signed error
                if (headingErrorSigned > 0) {
                    // Target is to the CCW: Spin CCW (Left REVERSE, Right FORWARD)
#if ESP_ARDUINO_VERSION >= ESP_ARDUINO_VERSION_VAL(3, 0, 0)
                    ledcWrite(MOTOR_L_RPWM, 0);
                    ledcWrite(MOTOR_L_RPWM_ALT, 0);
                    ledcWrite(MOTOR_L_LPWM, spinPwm); // Left reverse
                    ledcWrite(MOTOR_R_RPWM, 0);
                    ledcWrite(MOTOR_R_LPWM, spinPwm); // Right forward
#else
                    ledcWrite(2, 0);
                    ledcWrite(3, 0);
                    ledcWrite(4, spinPwm);
                    ledcWrite(0, 0);
                    ledcWrite(1, spinPwm);
#endif
                    digitalWrite(MOTOR_L_RPWM, LOW);
                    digitalWrite(MOTOR_L_RPWM_ALT, LOW);
                    digitalWrite(MOTOR_R_RPWM, LOW);
                } else {
                    // Target is to the CW: Spin CW (Left FORWARD, Right REVERSE)
#if ESP_ARDUINO_VERSION >= ESP_ARDUINO_VERSION_VAL(3, 0, 0)
                    ledcWrite(MOTOR_L_RPWM, spinPwm); // Left forward
                    ledcWrite(MOTOR_L_RPWM_ALT, spinPwm);
                    ledcWrite(MOTOR_L_LPWM, 0);
                    ledcWrite(MOTOR_R_RPWM, spinPwm); // Right reverse
                    ledcWrite(MOTOR_R_LPWM, 0);
#else
                    ledcWrite(2, spinPwm);
                    ledcWrite(3, spinPwm);
                    ledcWrite(4, 0);
                    ledcWrite(0, spinPwm);
                    ledcWrite(1, 0);
#endif
                    digitalWrite(MOTOR_L_LPWM, LOW);
                    digitalWrite(MOTOR_R_LPWM, LOW);
                }
            }
        } else {
            // Turn completed or safety watchdog timeout tripped: drop all pins LOW
            float finalHeading = currentHeading;
            char turnMsg[80];
            if (timeoutTriggered) {
                Serial.printf("[WATCHDOG ALERT] Spin turn safety timeout! Heading: %.2f° / Target: %.2f° (error: %.2f°)\n", finalHeading, turnTargetHeading, headingError);
                snprintf(turnMsg, sizeof(turnMsg), "TURN_TIMEOUT:%.1f/%.1f", headingError, turnTargetHeading);
            } else {
                Serial.printf("[SUCCESS] Spin turn complete! Heading: %.2f° / Target: %.2f° (error: %.2f°)\n", finalHeading, turnTargetHeading, headingError);
                snprintf(turnMsg, sizeof(turnMsg), "TURN_DONE:%.1f", finalHeading);
            }
            // Send turn result telemetry back to Android app
            IPAddress replyIp = hasUdpClient ? lastUdpClientIp : IPAddress(192, 168, 4, 255);
            udpServer.beginPacket(replyIp, localPort);
            udpServer.print(turnMsg);
            udpServer.endPacket();

            delay(20); // Small delay to prevent UDP packet drop/collision at the receiver

            // Send node-result handshake for autonomous patrol loops. A timed-out
            // turn left the heading wrong — report failure so the patrol halts
            // instead of continuing from a bad orientation.
            udpServer.beginPacket(replyIp, localPort);
            udpServer.print(timeoutTriggered ? "NODE_FAILED:turn_timeout" : "NODE_COMPLETE");
            udpServer.endPacket();
            stopAllMotors();
            currentTurnAction = TURN_NONE;
        }
    } else if (currentExecState == EXEC_LINEAR_NODE) {
        unsigned long now = millis();
        uint32_t currentLCount = left_tick_count;
        uint32_t currentRCount = right_tick_count;
        float liveHeading = getCurrentHeading();
        float hError = getAngleDifference(liveHeading, targetHeadingDeg);
        float pwmOffset = hError * K_P;

        // --- Live-encoder selection -------------------------------------------------
        // Hardware reality (V3.0, post-damage): one Hall encoder can be dead/disconnected
        // and report 0 ticks forever. Each node records the tick delta from BOTH encoders;
        // the dead one records 0, so the encoder with the LARGER recorded target is the
        // live one for this node. Keying termination AND stall detection off that same
        // encoder means a dead encoder neither insta-completes the node (target 0 →
        // progress >= 0 always true) nor falsely trips the stall detector (progress stuck
        // at 0). This replaces the old "right encoder only" assumption.
        bool usingRightEncoder = (targetRightTicks >= targetLeftTicks);
        uint32_t nodeTarget   = usingRightEncoder ? targetRightTicks : targetLeftTicks;
        uint32_t nodeProgress = usingRightEncoder ? currentRCount    : currentLCount;

        // Encoder-stall tracking. Reset on entry to a new node (detect via linearStartTime change).
        // 800 ms grace allows motors to spin up; then 500 ms of zero live-encoder progress = stall.
        static unsigned long stallLastSeenStart = 0;
        static unsigned long stallProgressTime = 0;
        static uint32_t stallProgressTicks = 0;
        if (stallLastSeenStart != linearStartTime) {
            stallLastSeenStart = linearStartTime;
            stallProgressTime = now;
            stallProgressTicks = nodeProgress;
        }
        if (nodeProgress > stallProgressTicks) {
            stallProgressTime = now;
            stallProgressTicks = nodeProgress;
        }
        // A node with no recorded encoder distance (nodeTarget == 0) has nothing to drive
        // toward — never run the stall timer against it; it completes immediately below.
        bool encoderStalled = (nodeTarget > 0) &&
                              (now - linearStartTime >= 800) &&
                              (now - stallProgressTime >= 500);

        // 1. Proximity safety interlock check (when moving forward)
        bool proximityAbort = false;
        if (currentLinearCmdIsUp && (now - lastLinearUltrasonicTime >= linearUltrasonicInterval)) {
            lastLinearUltrasonicTime = now;
            int distanceCm = readUs100DistanceCm();
            if (distanceCm >= 0) {
                updateObstacleForwardLockout(distanceCm);
                if (distanceCm < 25) {
                    proximityAbort = true;
                }
            }
        }

        // Closed-Loop Termination Conditions
        // Terminate on the live encoder (selected above) reaching its recorded target.
        // nodeTarget == 0 means no encoder distance was recorded for this node, so it
        // completes immediately without driving (degenerate node — the app refuses to
        // record these, but this stays safe if one slips through).
        bool targetReached = (nodeProgress >= nodeTarget);
        bool watchdogTimeout = (now - linearStartTime >= LINEAR_MAX_TIMEOUT_MS);

        if (targetReached || watchdogTimeout || proximityAbort || encoderStalled) {
            // Hard Brake Instantly
            stopAllMotors();
            currentExecState = EXEC_IDLE;

            if (targetReached) {
                Serial.printf("[PATROL_ENGINE] Success! Linear node complete via %s encoder (%u/%u). L_ticks: %u, R_ticks: %u (Targets L/R: %u/%u)\n",
                              usingRightEncoder ? "RIGHT" : "LEFT", nodeProgress, nodeTarget,
                              currentLCount, currentRCount, targetLeftTicks, targetRightTicks);
            } else if (encoderStalled) {
                Serial.printf("[PATROL_ENGINE] Stall Alert! Right encoder idle 500ms (L_ticks: %u, R_ticks: %u). Aborting linear node.\n",
                              currentLCount, currentRCount);
            } else if (watchdogTimeout) {
                Serial.printf("[PATROL_ENGINE] Watchdog Alert! Safety timeout reached in linear node. L_ticks: %u, R_ticks: %u\n",
                              currentLCount, currentRCount);
            } else if (proximityAbort) {
                Serial.printf("[PATROL_ENGINE] Proximity Alert! Sonar triggered safety stop (< 25 cm). Aborting linear translation.\n");
            }

            // Transmit high-priority node result packet. Failures must NOT report
            // NODE_COMPLETE — the app would treat the node as executed and continue
            // the patrol from the wrong physical position.
            const char* resultMsg = "NODE_COMPLETE";
            if (!targetReached) {
                if (encoderStalled)       resultMsg = "NODE_FAILED:stall";
                else if (watchdogTimeout) resultMsg = "NODE_FAILED:watchdog";
                else                      resultMsg = "NODE_FAILED:proximity";
            }
            IPAddress replyIp = hasUdpClient ? lastUdpClientIp : IPAddress(192, 168, 4, 255);
            udpServer.beginPacket(replyIp, localPort);
            udpServer.print(resultMsg);
            udpServer.endPacket();

            Serial.printf("[PATROL_ENGINE] Sent '%s' handshake back to phone client.\n", resultMsg);
        } else {
            // 3. Proportional Compass correction & motor drive
            int leftPwm = currentLinearCmdIsUp ? (LINEAR_BASE_PWM - (int)pwmOffset) : (LINEAR_BASE_PWM + (int)pwmOffset);
            int rightPwm = currentLinearCmdIsUp ? (LINEAR_BASE_PWM + (int)pwmOffset) : (LINEAR_BASE_PWM - (int)pwmOffset);
            leftPwm = constrain(leftPwm, 0, 255);
            rightPwm = constrain(rightPwm, 0, 255);

            // Apply signals physically
            if (currentLinearCmdIsUp) {
                // UP: Left Forward (RPWM GPIO38), Right Forward (LPWM GPIO14)
#if ESP_ARDUINO_VERSION >= ESP_ARDUINO_VERSION_VAL(3, 0, 0)
                ledcWrite(MOTOR_L_RPWM, leftPwm);
                ledcWrite(MOTOR_L_RPWM_ALT, 0);
                ledcWrite(MOTOR_L_LPWM, 0);
                ledcWrite(MOTOR_R_RPWM, 0);
                ledcWrite(MOTOR_R_LPWM, rightPwm);
#else
                ledcWrite(2, leftPwm);
                ledcWrite(3, 0);
                ledcWrite(4, 0);
                ledcWrite(0, 0);
                ledcWrite(1, rightPwm);
#endif
                digitalWrite(MOTOR_L_LPWM, LOW);
                digitalWrite(MOTOR_L_RPWM_ALT, LOW);
                digitalWrite(MOTOR_R_RPWM, LOW);
            } else {
                // DOWN: Left Backward (LPWM GPIO39), Right Backward (RPWM GPIO13)
#if ESP_ARDUINO_VERSION >= ESP_ARDUINO_VERSION_VAL(3, 0, 0)
                ledcWrite(MOTOR_L_RPWM, 0);
                ledcWrite(MOTOR_L_RPWM_ALT, 0);
                ledcWrite(MOTOR_L_LPWM, leftPwm);
                ledcWrite(MOTOR_R_RPWM, rightPwm);
                ledcWrite(MOTOR_R_LPWM, 0);
#else
                ledcWrite(2, 0);
                ledcWrite(3, 0);
                ledcWrite(4, leftPwm);
                ledcWrite(0, rightPwm);
                ledcWrite(1, 0);
#endif
                digitalWrite(MOTOR_L_RPWM, LOW);
                digitalWrite(MOTOR_L_RPWM_ALT, LOW);
                digitalWrite(MOTOR_R_LPWM, LOW);
            }

            // Periodic telemetry log print to USB Serial for debugging
            static unsigned long lastLinearLogTime = 0;
            if (now - lastLinearLogTime >= 250) {
                lastLinearLogTime = now;
                Serial.printf("[PATROL_ENGINE] State: EXEC_LINEAR_NODE | Mode: %s | L_ticks: %u/%u | R_ticks: %u/%u | Heading: %.2f°/%.2f° (err: %.2f°) | PWM L/R: %d/%d\n",
                              currentLinearCmdIsUp ? "FORWARD" : "BACKWARD",
                              currentLCount, targetLeftTicks,
                              currentRCount, targetRightTicks,
                              liveHeading, targetHeadingDeg, hError,
                              leftPwm, rightPwm);
            }
        }
    } else if (hud_active) {
        unsigned long now = millis();
        if (lastManualDriveTime == 0 || (now - lastManualDriveTime) > MANUAL_DRIVE_TIMEOUT_MS) {
            stopAllMotors();
            activeManualThrottleY = 0.0f;
            isManualUpActive = false;
        }

        if (isManualUpActive) {
            float currentHeading = getCurrentHeading();
            float manualError = getAngleDifference(currentHeading, manualTargetHeading);
            
            float manualOffset = manualError * K_P;
            
            int leftPwm = LINEAR_BASE_PWM - (int)manualOffset;
            int rightPwm = LINEAR_BASE_PWM + (int)manualOffset;
            
            leftPwm = constrain(leftPwm, 0, 255);
            rightPwm = constrain(rightPwm, 0, 255);
            
            // Left Track: Drive GPIO38 (RPWM), hold GPIO39 (LPWM) LOW
#if ESP_ARDUINO_VERSION >= ESP_ARDUINO_VERSION_VAL(3, 0, 0)
            ledcWrite(MOTOR_L_RPWM, leftPwm);
            ledcWrite(MOTOR_L_RPWM_ALT, leftPwm);
            ledcWrite(MOTOR_L_LPWM, 0);
#else
            ledcWrite(2, leftPwm);
            ledcWrite(3, leftPwm);
            ledcWrite(4, 0);
#endif
            digitalWrite(MOTOR_L_LPWM, LOW);
            
            // Right Track: Drive GPIO14 (LPWM), hold GPIO13 (RPWM) LOW
#if ESP_ARDUINO_VERSION >= ESP_ARDUINO_VERSION_VAL(3, 0, 0)
            ledcWrite(MOTOR_R_LPWM, rightPwm);
            ledcWrite(MOTOR_R_RPWM, 0);
#else
            ledcWrite(1, rightPwm);
            ledcWrite(0, 0);
#endif
            digitalWrite(MOTOR_R_RPWM, LOW);
        }
    } else {
        // Ensure motor pins are strictly LOW when no phase is active
        stopAllMotors();
    }

    // 6. Periodic raw odometry tick telemetry every 100ms while Phase 4 or HUD is active
    if ((phase_4_active || hud_active) && (currentMillis - lastTicksTime >= ticksInterval)) {
        lastTicksTime = currentMillis;

        char ticksPayload[64];
        snprintf(ticksPayload, sizeof(ticksPayload), "TICKS:%u,%u", left_tick_count, right_tick_count);

        udpServer.beginPacket(broadcastAddress, localPort);
        udpServer.print(ticksPayload);
        udpServer.endPacket();

        Serial.printf("[UDP ODOMETRY] Sent ticks: L=%u, R=%u\n", left_tick_count, right_tick_count);
    }

    yield();
}

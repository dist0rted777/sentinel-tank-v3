#include <Arduino.h>

// ============================================================================
// CONFIGURATION: CHOOSE MODE
// ============================================================================
// Comment/uncomment the line below to switch modes:
// - Uncommented: UART Serial Mode (Requires JUMPER ON the back of US-100)
// - Commented: Trigger/Echo Mode (Requires JUMPER OFF the back of US-100)
#define USE_UART_MODE

// Pin definitions (Matches Sentinel Board Assignment)
const int US100_TRIG_PIN = 18; // TRIG in trigger mode / TX in UART mode
const int US100_ECHO_PIN = 21; // ECHO in trigger mode / RX in UART mode

#ifdef USE_UART_MODE
// Use Hardware Serial 1 on the ESP32-S3
HardwareSerial MySerial(1); 
#endif

void setup() {
    // Initialize USB CDC Serial Monitor
    Serial.begin(115200);
    delay(2000); 

    Serial.println("\n==================================================");
    Serial.println("         SENTINEL US-100 ULTRASONIC TESTER       ");
    Serial.println("==================================================");

#ifdef USE_UART_MODE
    Serial.println("[MODE] UART / Serial Mode selected.");
    Serial.println("[HARDWARE] **IMPORTANT**: Ensure the jumper is ON the back of the US-100!");
    Serial.printf("[PINS] US-100 TRIG/TX -> ESP32 GPIO %d (RX)\n", US100_TRIG_PIN);
    Serial.printf("[PINS] US-100 ECHO/RX -> ESP32 GPIO %d (TX)\n", US100_ECHO_PIN);
    
    // Initialize Serial1 (9600 baud, 8N1, RX=TRIG_PIN, TX=ECHO_PIN)
    MySerial.begin(9600, SERIAL_8N1, US100_TRIG_PIN, US100_ECHO_PIN);
#else
    Serial.println("[MODE] Trigger / Echo (HC-SR04) Mode selected.");
    Serial.println("[HARDWARE] **IMPORTANT**: Ensure the jumper is REMOVED from the back of the US-100!");
    Serial.printf("[PINS] TRIG Pin -> ESP32 GPIO %d (OUTPUT)\n", US100_TRIG_PIN);
    Serial.printf("[PINS] ECHO Pin -> ESP32 GPIO %d (INPUT)\n", US100_ECHO_PIN);

    pinMode(US100_TRIG_PIN, OUTPUT);
    pinMode(US100_ECHO_PIN, INPUT);
    digitalWrite(US100_TRIG_PIN, LOW); // Keep idle low
#endif
    Serial.println("==================================================\nStarting measurements...\n");
}

void loop() {
#ifdef USE_UART_MODE
    // UART MODE
    // 1. Flush any stale bytes
    while (MySerial.available() > 0) {
        MySerial.read();
    }

    // 2. Request distance by sending 0x55
    MySerial.write(0x55);
    delay(50); // Small delay for sensor to calculate and reply

    // 3. Read 2-byte response
    if (MySerial.available() >= 2) {
        uint8_t highByte = MySerial.read();
        uint8_t lowByte = MySerial.read();
        
        // Combine bytes to form distance in millimeters
        uint16_t distanceMm = (highByte << 8) | lowByte;
        float distanceCm = distanceMm / 10.0f;

        Serial.printf("[UART] Raw: 0x%02X 0x%02X | Distance: %d mm (%.1f cm)\n", 
                      highByte, lowByte, distanceMm, distanceCm);
    } else {
        Serial.println("[UART] [ERROR] No response received from US-100. Check wiring/jumper.");
    }

#else
    // TRIGGER/ECHO MODE
    // 1. Send clean 10 microsecond HIGH pulse to trigger pin
    digitalWrite(US100_TRIG_PIN, LOW);
    delayMicroseconds(2);
    digitalWrite(US100_TRIG_PIN, HIGH);
    delayMicroseconds(10);
    digitalWrite(US100_TRIG_PIN, LOW);

    // 2. Measure the duration of the echo pulse in microseconds
    // Timeout of 30000us (30ms) covers up to ~5 meters
    unsigned long duration = pulseIn(US100_ECHO_PIN, HIGH, 30000);

    // 3. Convert duration to distance in centimeters
    if (duration > 0) {
        // Speed of sound: 343 m/s = 0.0343 cm/us
        // Distance = duration * 0.0343 / 2
        float distanceCm = duration * 0.0343f / 2.0f;
        Serial.printf("[TRIG/ECHO] Echo Duration: %lu us | Distance: %.1f cm\n", duration, distanceCm);
    } else {
        Serial.println("[TRIG/ECHO] [WARNING] No echo detected. Check wiring/jumper.");
    }
#endif

    delay(500); // Poll every 500ms
}

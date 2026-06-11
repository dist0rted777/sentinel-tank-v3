#include <Arduino.h>

// Pins to test
const int TEST_PIN_8 = 8;
const int TEST_PIN_9 = 9;

// Safe low duty cycle (20% -> 51 out of 255)
// BTS7960 expects high-speed PWM to control the speed of the half-bridge
const int PWM_DUTY = 51; 

unsigned long lastPrintTime = 0;
const unsigned long printInterval = 1000; // 1 second

void setup() {
    Serial.begin(115200);
    delay(1000);
    Serial.println("\n==================================================");
    Serial.println("   SENTINEL TANK — GPIO 8 & 9 PWM DIAGNOSTIC TEST");
    Serial.println("==================================================");
    Serial.printf("Configuring GPIO %d and GPIO %d for LOW PWM output...\n", TEST_PIN_8, TEST_PIN_9);

    // Initialize analogWrite on the target pins (automatically sets up LEDC)
    analogWrite(TEST_PIN_8, PWM_DUTY);
    analogWrite(TEST_PIN_9, PWM_DUTY);

    Serial.printf("[STATUS] PWM actively driving at ~20%% duty cycle (%d/255).\n", PWM_DUTY);
    Serial.println("[ACTION] Connect your BTS7960 driver input probe to GPIO 8 or GPIO 9:");
    Serial.println("  - If the motor spins on GPIO 9 but NOT on GPIO 8, GPIO 8 has physical gate/pad damage.");
    Serial.println("  - If the motor spins on both, the pin is physically healthy and the issue lay elsewhere.");
    Serial.println("==================================================\n");
}

void loop() {
    unsigned long currentMillis = millis();

    // Pulse the onboard LED if available, and print status every second
    if (currentMillis - lastPrintTime >= printInterval) {
        lastPrintTime = currentMillis;
        Serial.printf("[RUNNING] Time: %lu s | Driving GPIO 8 & 9 (Duty: %d/255)\n", currentMillis / 1000, PWM_DUTY);
    }
}

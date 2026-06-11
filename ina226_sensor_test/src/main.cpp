#include <Arduino.h>
#include <Wire.h>
#include <INA226.h>

// I2C Pin Assignments for INA226
const int I2C_SDA_PIN = 10;
const int I2C_SCL_PIN = 11;

// INA226 address is typically 0x40 (can be modified by A0/A1 pin connections)
const uint8_t INA226_ADDRESS = 0x40;

INA226 INA(INA226_ADDRESS);

void performI2CScan() {
    Serial.println("\n==================================================");
    Serial.printf("[I2C SCAN] Starting bus scan on GPIO %d (SDA) / GPIO %d (SCL)...\n", I2C_SDA_PIN, I2C_SCL_PIN);
    Serial.println("==================================================");
    
    int devicesFound = 0;
    for (uint8_t address = 1; address < 127; address++) {
        Wire.beginTransmission(address);
        byte error = Wire.endTransmission();
        
        if (error == 0) {
            Serial.printf("  -> [FOUND] Device detected at 0x%02X ", address);
            if (address == 0x40) {
                Serial.println("(INA226 Power Monitor - Default Address)");
            } else if (address == 0x28 || address == 0x29) {
                Serial.println("(BNO055 Intelligent 9-DOF IMU)");
            } else {
                Serial.println("(Unknown Device)");
            }
            devicesFound++;
        } else if (error == 4) {
            Serial.printf("  -> [ERROR] Unknown error at address 0x%02X\n", address);
        }
    }
    
    if (devicesFound == 0) {
        Serial.println("  -> [WARNING] No I2C devices detected on the bus!");
        Serial.println("     Please check VCC, GND, SDA, and SCL connection lines.");
    } else {
        Serial.printf("  -> Scan complete. Found %d active I2C device(s).\n", devicesFound);
    }
    Serial.println("==================================================\n");
}

void setup() {
    Serial.begin(115200);
    delay(4000); // 4-second boot delay to catch monitor startup
    
    Serial.println("\n==============================================");
    Serial.println("     INA226 POWER MONITOR INTEGRATION TEST    ");
    Serial.println("==============================================");
    Serial.printf("Designated I2C Interface: SDA=GPIO %d, SCL=GPIO %d\n", I2C_SDA_PIN, I2C_SCL_PIN);

    // Physical check of SDA and SCL pin states with internal pull-ups enabled
    pinMode(I2C_SDA_PIN, INPUT_PULLUP);
    pinMode(I2C_SCL_PIN, INPUT_PULLUP);
    delay(100);
    int sda_state = digitalRead(I2C_SDA_PIN);
    int scl_state = digitalRead(I2C_SCL_PIN);
    Serial.printf("[PHYSICAL CHECK] SDA (GPIO %d) = %s | SCL (GPIO %d) = %s  (with internal pull-ups active)\n",
                  I2C_SDA_PIN, sda_state ? "HIGH" : "LOW", 
                  I2C_SCL_PIN, scl_state ? "HIGH" : "LOW");
    if (sda_state == LOW || scl_state == LOW) {
        Serial.println("  -> [ERROR] One or both I2C lines are stuck LOW!");
        Serial.println("     This indicates a hard physical short to GND on the line.");
    }

    // Initialize custom I2C bus
    Wire.begin(I2C_SDA_PIN, I2C_SCL_PIN, 100000U); // 100kHz standard I2C speed
    Wire.setTimeOut(100); // 100 ms timeout to prevent hanging

    // 1. Run physical I2C scan to verify hardware presence
    performI2CScan();

    // 2. Initialize INA226 library
    Serial.println("[INA226] Initializing INA226 driver...");
    bool success = INA.begin();
    
    if (!success) {
        Serial.println("\n[INA226] [FATAL] Unable to initialize communication with the INA226!");
        Serial.println("Suggestions for troubleshooting:");
        Serial.println("  1. Verify the sensor is powered (VCC -> 3.3V or 5V, GND -> GND).");
        Serial.println("  2. Check signal lines: SDA -> ESP32 GPIO 8, SCL -> ESP32 GPIO 9.");
        Serial.println("  3. Check if the device is responsive at address 0x40 in the scan above.");
        Serial.println("\nEntering infinite sleep loop...");
        while (1) {
            delay(1000);
        }
    }

    // Configure calibration:
    // Shunt resistor = 0.002 Ohm (typical for high current boards)
    // Max expected current = 15.0A
    Serial.println("[INA226] Configuring calibration (Shunt = 0.002 Ohm, Max Current = 15.0A)...");
    INA.setMaxCurrentShunt(15.0, 0.002);
    
    Serial.println("[INA226] [SUCCESS] Power monitor initialized successfully!");
    delay(1000);
}

void loop() {
    // Read measurements
    float busVoltage = INA.getBusVoltage();
    float shuntVoltage = INA.getShuntVoltage(); // in mV
    float current = INA.getCurrent(); // in mA
    float power = INA.getPower(); // in mW

    // Print values in a clean format
    Serial.println("--------------------------------------------------");
    Serial.printf("[VOLTAGE] Bus Voltage:   %6.3f V\n", busVoltage);
    Serial.printf("[SHUNT  ] Shunt Voltage: %6.3f mV\n", shuntVoltage * 1000.0); // convert to uV for readability
    Serial.printf("[CURRENT] Load Current:  %6.1f mA\n", current);
    Serial.printf("[POWER  ] System Power:  %6.1f mW\n", power);
    
    delay(1000); // 1Hz display rate
}

#include <Arduino.h>
#include <Wire.h>
#include <Adafruit_Sensor.h>
#include <Adafruit_BNO055.h>
#include <utility/imumaths.h>

// I2C Pin Assignments (Shared between INA226 and BNO055)
const int I2C_SDA_PIN = 10;
const int I2C_SCL_PIN = 11;

// BNO055 I2C default addresses: 0x28 (standard) or 0x29 (if ADR pin is HIGH)
// Adafruit_BNO055 uses 0x28 by default, but we can configure it.
Adafruit_BNO055 bno = Adafruit_BNO055(55, 0x28, &Wire);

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
                Serial.print("(INA226 Power Monitor)");
            } else if (address == 0x28 || address == 0x29) {
                Serial.printf("(BNO055 Intelligent 9-DOF IMU - ADR Pin %s)", address == 0x28 ? "LOW" : "HIGH");
            } else {
                Serial.print("(Unknown Device)");
            }
            Serial.println();
            devicesFound++;
        } else if (error == 4) {
            Serial.printf("  -> [ERROR] Unknown error at address 0x%02X\n", address);
        }
    }
    
    if (devicesFound == 0) {
        Serial.println("  -> [WARNING] No I2C devices detected on the bus!");
        Serial.println("     Please double-check VCC, GND, SDA (GPIO 8), and SCL (GPIO 9) wiring.");
    } else {
        Serial.printf("  -> Scan complete. Found %d active I2C device(s).\n", devicesFound);
    }
    Serial.println("==================================================\n");
}

void printSensorDetails() {
    sensor_t sensor;
    bno.getSensor(&sensor);
    Serial.println("----------- BNO055 SENSOR DETAILS -----------");
    Serial.printf("  Sensor Name:   %s\n", sensor.name);
    Serial.printf("  Driver Ver:    %d\n", sensor.version);
    Serial.printf("  Unique ID:     %d\n", sensor.sensor_id);
    Serial.printf("  Max Value:     %.2f m/s^2\n", sensor.max_value);
    Serial.printf("  Min Value:     %.2f m/s^2\n", sensor.min_value);
    Serial.printf("  Resolution:    %.2f m/s^2\n", sensor.resolution);
    Serial.println("----------------------------------------------");
    delay(1000);
}

void setup() {
    Serial.begin(115200);
    delay(4000);
    
    Serial.println("\n==============================================");
    Serial.println("     BNO055 9-DOF IMU INTEGRATION TEST        ");
    Serial.println("==============================================");
    Serial.printf("Shared I2C Interface Config: SDA=GPIO %d, SCL=GPIO %d\n", I2C_SDA_PIN, I2C_SCL_PIN);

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
        Serial.println("  -> [ERROR] One or both I2C lines are stuck LOW even with internal pull-ups active!");
        Serial.println("     This indicates a hard physical short to GND on the breadboard, ESP32 pin, or INA226.");
    }

    // Initialize custom I2C bus
    Wire.begin(I2C_SDA_PIN, I2C_SCL_PIN, 100000U); // 100kHz standard I2C speed
    Wire.setTimeOut(100); // 100 ms timeout to prevent hanging

    // 1. Run physical I2C scan to verify hardware presence
    performI2CScan();

    // 2. Initialize BNO055 library
    Serial.println("[BNO055] Initializing Adafruit BNO055 driver...");
    
    // First, try standard address 0x28
    bool success = bno.begin();
    
    if (!success) {
        // If 0x28 failed, try fallback address 0x29
        Serial.println("[BNO055] [RETRY] 0x28 not responding. Trying fallback address 0x29...");
        bno = Adafruit_BNO055(55, 0x29, &Wire);
        success = bno.begin();
    }

    if (!success) {
        Serial.println("\n[BNO055] [FATAL] Unable to initialize the BNO055 sensor!");
        Serial.println("Suggestions for troubleshooting:");
        Serial.println("  1. Verify the sensor is powered (VCC connected to 3.3V or 5V, GND to GND).");
        Serial.println("  2. Check signal wires: BNO055 SDA -> ESP32 GPIO 8, SCL -> ESP32 GPIO 9.");
        Serial.println("  3. Check if external pull-up resistors are installed (or enabled on your breakout).");
        Serial.println("  4. Monitor the I2C Scan above; the chip must appear at 0x28 or 0x29.");
        Serial.println("\nEntering infinite sleep loop...");
        while (1) {
            delay(1000);
        }
    }

    Serial.println("[BNO055] [SUCCESS] Sensor communication established!");
    
    // Print chip and driver details
    printSensorDetails();

    // Use external crystal for better calibration and timing stability
    bno.setExtCrystalUse(true);
    Serial.println("[BNO055] External crystal oscillator enabled for high precision.");
}

void loop() {
    // 1. Get a new sensor event (Euler angles orientation)
    sensors_event_t event;
    bno.getEvent(&event);

    // 2. Get calibration status (0 = uncalibrated, 3 = fully calibrated)
    uint8_t system, gyro, accel, mag;
    system = gyro = accel = mag = 0;
    bno.getCalibration(&system, &gyro, &accel, &mag);

    // 3. Read internal temperature
    int8_t temp = bno.getTemp();

    // 4. Read Quaternion data for advanced 3D visualizers
    imu::Quaternion quat = bno.getQuat();

    // Print neatly to serial monitor
    Serial.println("-----------------------------------------------------------------");
    Serial.printf("[EULER] Yaw/Heading: %6.2f | Pitch: %6.2f | Roll: %6.2f\n", 
                  event.orientation.x, event.orientation.z, event.orientation.y);
                  
    Serial.printf("[QUAT ] W: %6.3f | X: %6.3f | Y: %6.3f | Z: %6.3f\n",
                  quat.w(), quat.x(), quat.y(), quat.z());

    Serial.printf("[CALIB] SYS: %d | GYRO: %d | ACCEL: %d | MAG: %d ",
                  system, gyro, accel, mag);
                  
    // Add visual progress indicators for calibration
    Serial.print("[");
    Serial.print(system == 3 ? "■■■" : system == 2 ? "■■ " : system == 1 ? "■  " : "   ");
    Serial.print("]\n");

    Serial.printf("[TEMP ] Chip Temp: %d °C\n", temp);
    
    delay(500); // Read at 2Hz for readable serial scrolling
}

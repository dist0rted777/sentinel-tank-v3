# Sentinel Tank V3.0 — Physical Pin Mapping

This document lists the actual physical pin mappings utilized in the **Sentinel Tank V3.0** system following the migration from the damaged physical lines to the healthy shared I2C bus.

---

## 1. Primary Active Pin Assignment

The table below shows the definitive, operational pinouts for all onboard sensors, drivers, and diagnostic systems.

| Subsystem | Signal | ESP32-S3 GPIO | Interface | Target Configuration / Address | Notes |
| :--- | :--- | :---: | :--- | :---: | :--- |
| **BNO055 IMU** | SDA | **`GPIO 10`** | Shared I2C (Bus 1) | `0x29` | Reassigned from damaged `GPIO 8`. |
| **BNO055 IMU** | SCL | **`GPIO 11`** | Shared I2C (Bus 1) | `0x29` | Reassigned from damaged `GPIO 9`. |
| **INA226 Monitor** | SDA | **`GPIO 10`** | Shared I2C (Bus 1) | `0x40` | Reassigned from damaged `GPIO 8`. |
| **INA226 Monitor** | SCL | **`GPIO 11`** | Shared I2C (Bus 1) | `0x40` | Reassigned from damaged `GPIO 9`. |
| **US-100 Sonar** | TRIG (TX) | **`GPIO 18`** | Hardware UART | 9600 Baud | Plugs into ESP32 RX line. |
| **US-100 Sonar** | ECHO (RX) | **`GPIO 21`** | Hardware UART | 9600 Baud | Plugs into ESP32 TX line. |
| **A3144 Encoder (L)** | OUT | **`GPIO 4`** | Digital Input | Interrupt-based | Left wheel rotation speed tracking. |
| **A3144 Encoder (R)** | OUT | **`GPIO 5`** | Digital Input | Interrupt-based | Right wheel rotation speed tracking. |
| **BTS7960 Motor (R)** | RPWM | **`GPIO 13`** | PWM Output | PWM Channel 2 | Right motor forward speed. |
| **BTS7960 Motor (R)** | LPWM | **`GPIO 14`** | PWM Output | PWM Channel 3 | Right motor backward speed. |
| **BTS7960 Motor (R)** | EN (R + L) | **`5V`** | Hardwired | Constant HIGH | Enable lines bridged directly to 5V. |
| **BTS7960 Motor (L)** | RPWM | **`GPIO 38`** * | PWM Output | PWM Channel 0 | Migrated from `GPIO 10` to free up I2C. |
| **BTS7960 Motor (L)** | LPWM | **`GPIO 39`** * | PWM Output | PWM Channel 1 | Migrated from `GPIO 11` to free up I2C (using the healthy GPIO 9 pin). |
| **BTS7960 Motor (L)** | EN (R + L) | **`5V`** | Hardwired | Constant HIGH | Enable lines bridged directly to 5V. |

> [!NOTE]
> **\* Left Motor PWM Relocation**: Because `GPIO 10` and `GPIO 11` were repurposed to host the shared I2C bus for the BNO055 and INA226 sensors, the BTS7960 Left Motor controls have been migrated to the healthy, unused high-speed PWM pins `GPIO 12` (RPWM) and `GPIO 9` (LPWM). This avoids using `GPIO 15` (which acts as a strapping pin) and leverages the physically healthy `GPIO 9` pin (while `GPIO 8` remains abandoned due to pad damage).

---

## 2. Abandoned / Isolated Pins

> [!CAUTION]
> **Do NOT connect or assign any peripherals to the pins listed below!** Physical internal damage to the silicon boundary pads has rendered them unstable and prone to intermittent bus locking.

| Damaged GPIO Pin | Original Function | Current Status | Mitigation Action |
| :---: | :--- | :---: | :--- |
| **`GPIO 8`** | I2C Data (SDA) | **DAMAGED** | Unassigned in code and physically disconnected. |

---

## 3. Hardware Mappings & Configurations

### BNO055 Address Selection
Because both the BNO055 and the INA226 share the same I2C bus, the BNO055 address has been configured to **`0x29`** (via solder-bridging `PS0` / `PS1` pads to Ground on the breakout board) to prevent potential addressing conflicts.

### I2C Bus Pull-Ups
Both the BNO055 and INA226 modules contain onboard $10\text{k}\Omega$ pull-up resistors on the SDA and SCL lines. No additional physical pull-up resistors are required on the shared breadboard rails of the `GPIO 10/11` bus.

### US-100 Serial Mode
The US-100 Sonar sensor is configured in **Serial/UART mode** rather than Pulse-Width mode (activated by placing the physical jumper on the back of the sensor). This allows high-precision, low-overhead distance measurements over `Serial1` at a standard baud rate of `9600`.

# Sentinel Tank V3.0

An autonomous patrol tank robot built around an **ESP32-S3** and controlled by a native **Android** app. The tank exposes its own Wi-Fi access point and is driven entirely over UDP — supporting live diagnostics, manual joystick control, and a **Teach-and-Repeat** autonomous patrol mode.

This is a final-year engineering project consisting of two tightly-coupled components: the on-board firmware and the companion Android "Sentinel Command Center" app.

---

## System Overview

```
┌──────────────────────┐        Wi-Fi AP "SENTINEL TANK"        ┌──────────────────────┐
│  Android App          │   UDP :4210 (192.168.4.1 / .4.255)    │  ESP32-S3 Firmware    │
│  "Command Center"      │ <===================================> │  (on the tank)         │
│  - Diagnostics         │                                       │  - Motors (BTS7960)    │
│  - Manual HUD drive     │   commands  →                        │  - IMU (BNO055)        │
│  - Teach & Repeat       │   ←  telemetry / heartbeat           │  - Sonar (US-100)      │
│                         │                                       │  - Encoders, INA226    │
└──────────────────────┘                                        └──────────────────────┘
```

| Component | Tech | Path |
|---|---|---|
| **ESP32-S3 Firmware** | Arduino / PlatformIO (C++) | [`esp_firmware/`](esp_firmware/) |
| **Android App** | Kotlin / Jetpack Compose | [`android_app/`](android_app/) |

---

## Features

- **Wi-Fi-direct control** — the tank creates its own access point; no router or internet needed.
- **Live diagnostics** — battery voltage (INA226), ultrasonic distance (US-100), and IMU heading (BNO055).
- **Manual control HUD** — virtual joystick drive plus closed-loop 90°/180° spin turns.
- **Test wizard** — 5-phase sequential hardware validation routine.
- **Teach-and-Repeat patrol** — record a path by driving it once, then replay it as a perpetual back-and-forth patrol.
- **Safety first** — dead-man watchdog timeouts, ultrasonic emergency stop (`ESTOP_OBSTACLE`), and immediate-dispatch stop commands.

---

## Hardware

| Subsystem | Part | Notes |
|---|---|---|
| MCU | ESP32-S3 | Creates Wi-Fi AP, runs cooperative state-machine loop |
| IMU | BNO055 | I2C `0x29`, yaw heading for compass-locked drive & turns |
| Power monitor | INA226 | I2C `0x40`, battery voltage telemetry |
| Sonar | US-100 | UART serial mode, 9600 baud, 20–4500 mm range |
| Wheel encoders | A3144 hall (×2) | Interrupt-driven, odometry & turn calibration |
| Motor drivers | BTS7960 (×2) | LEDC PWM, left + right track drive |

### Pin Mapping (V3.0)

| Subsystem | Signal | GPIO |
|---|---|---|
| BNO055 + INA226 | SDA / SCL | 10 / 11 |
| US-100 Sonar | RX / TX (UART) | 18 / 21 |
| Left / Right Encoder | OUT | 4 / 5 |
| BTS7960 Right Motor | RPWM / LPWM | 13 / 14 |
| BTS7960 Left Motor | RPWM / LPWM | 38 / 39 |

> ⚠️ **GPIO 8 is physically damaged and must never be used** — it causes intermittent I2C bus locks.

---

## Network

- **SSID:** `SENTINEL TANK` &nbsp; **Password:** `12345678`
- **Static IP:** `192.168.4.1` (tank) — broadcasts to `192.168.4.255`
- **Transport:** UDP on port **4210** (app unicasts to the tank; tank broadcasts telemetry)

---

## Getting Started

### Firmware (ESP32-S3)

All commands run from `esp_firmware/`:

```bash
pio run                       # Build
pio run --target upload       # Build & flash (requires /dev/ttyACM0)
pio device monitor            # Serial monitor @ 115200 baud
```

Standalone sensor test projects live in `bno055_sensor_test/`, `ina226_sensor_test/`, `ultrasonic_sensor_test/`, and `gpio_8_9_pwm_test/`.

### Android App

From `android_app/` (or open the folder directly in Android Studio):

```bash
./gradlew assembleDebug       # Build debug APK
./gradlew installDebug        # Build & install to a connected device
```

Then power on the tank, join the `SENTINEL TANK` Wi-Fi network, and launch the app.

---

## How to Patrol (Teach-and-Repeat)

1. **Connect** to the tank from the Landing screen.
2. Open **Path Planning** and tap record, then drive the route once from boundary **A** to boundary **B**.
3. Stop recording, then **start patrol replay** — the tank spins 180° at each boundary and retraces the route indefinitely (A→B→A…), aborting safely on any obstacle or node failure.

---

## Repository Layout

```
esp_firmware/          ESP32-S3 firmware (main.cpp single-file sketch)
android_app/           Kotlin/Compose "Sentinel Command Center" app
bno055_sensor_test/    Standalone IMU test project
ina226_sensor_test/    Standalone power-monitor test project
ultrasonic_sensor_test/ Standalone sonar test project
gpio_8_9_pwm_test/     Standalone PWM test project
report/                Project report & documentation
CLAUDE.md              Detailed architecture & protocol reference
```

For the full UDP packet protocol, firmware state machine, and app architecture, see [`CLAUDE.md`](CLAUDE.md).

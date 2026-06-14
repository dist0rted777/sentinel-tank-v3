# PROJECT BRIEF — Single Source of Truth for Report Authoring

> This file is the shared reference for every sub-agent writing a chapter of the
> Sentinel Tank V3.0 final-year project report. **Read this first, then read the
> two guideline files.** Do not contradict anything here. Keep terminology,
> numbers, and citation conventions identical across all chapters.

---

## 0. Governing Documents (READ BEFORE WRITING)

1. `DIst0rted_Report_writing_guideline.md` — the formatting/structure standard (the "law").
2. `dIST0RTED_AI_Report_Writing_StepByStep_Guide.md` — the workflow.
3. `CLAUDE.md` — authoritative system/architecture description.
4. `teach_and_repeat_analysis.md` — detailed teach-and-repeat behaviour + 19 known issues.
5. `actual_pin_mapping.md` — definitive hardware pin map (V3.0, post-damage).
6. Source of truth for behaviour: `esp_firmware/src/main.cpp` and
   `android_app/app/src/main/java/com/sentinel/tank/viewmodel/ConnectionViewModel.kt`.

---

## 1. Administrative / Identity Fields (PLACEHOLDERS — do not invent)

Use these tokens verbatim wherever the front matter or title page needs them.
The orchestrator/student will fill them in later. **Never fabricate a real name,
matric number, or supervisor.**

- `[STUDENT FULL NAME]`
- `[MATRIC NUMBER]`
- `[DEPARTMENT NAME]` (project is electrical/electronic/mechatronics in nature)
- `[UNIVERSITY NAME]`, `[CITY]`
- `[DEGREE NAME]` e.g. Bachelor of Engineering (B.Eng.)
- `[PROGRAMME NAME]`
- `[SUPERVISOR TITLE AND NAME]`
- `[HOD TITLE AND NAME]`
- `[MONTH AND YEAR]` of submission

**Proposed project title** (placeholder, student may revise):
> DESIGN AND IMPLEMENTATION OF A WI-FI-CONTROLLED TEACH-AND-REPEAT
> AUTONOMOUS PATROL ROBOT (THE SENTINEL TANK)

---

## 2. Citation Policy (STRICT)

Decision: **Mix — real where confident, markers elsewhere.**

- Cite genuine, well-known, verifiable published works ONLY where you are
  confident they exist (landmark works on teach-and-repeat / route-following
  navigation, PID control, mobile-robot odometry, IMU dead-reckoning, UDP/Wi-Fi
  telemetry, ESP32). Use the modified-APA in-text form `(Author, Year)`.
- For any claim where you are NOT confident a specific real source exists, write
  `[CITATION NEEDED]` immediately after the sentence. Do NOT invent an author/year.
- Maintain a running list at the bottom of each chapter file under a
  `<!-- REFERENCES USED -->` HTML comment, listing every real citation you used
  with full details, so the orchestrator can assemble the master reference list.
- Real works you MAY cite if relevant (verify before final submission):
  - Furgale, P., & Barfoot, T. D. (2010). Visual teach and repeat for long-range
    rover autonomy. *Journal of Field Robotics*. (seminal teach-and-repeat paper)
  - Åström, K. J., & Hägglund, T. (1995/2006). *PID Controllers / Advanced PID
    Control*. (PID control reference)
  - Borenstein, J., Everett, H. R., & Feng, L. (1996). *Navigating Mobile Robots:
    Systems and Techniques*. (odometry / dead-reckoning)
  - Siegwart, R., Nourbakhsh, I. R., & Scaramuzza, D. (2011). *Introduction to
    Autonomous Mobile Robots*. (mobile robotics fundamentals)
  - Postel, J. (1980). User Datagram Protocol, RFC 768. (UDP)
  Anything beyond these → `[CITATION NEEDED]`.

---

## 3. Framing Policy

Decision: **Honest — achievements + limitations.**

- Present what genuinely works as results/achievements.
- Fold genuine limitations (from `teach_and_repeat_analysis.md`) into Discussion
  and into Chapter 5 Recommendations as future work — framed constructively.
- Chapter 3 (Materials & Method) describes the system **as designed and built**;
  do not editorialise bugs there. Save critique for Ch 4/5 (not in this pass).

---

## 4. Formatting Conventions (apply in every chapter)

- Markdown output. Chapter title block at top, e.g.:
  `# CHAPTER ONE` then `# INTRODUCTION` (rendered centered/bold in Word later).
- Section numbering: `## 1.1 Background of Study`, `### 1.1.1 Sub-topic`.
- Figures: caption **below**, format `**Figure X.Y:** Title (source)`. Use a
  placeholder block for the image: `> _[FIGURE X.Y: short description of image to insert]_`.
- Tables: caption **above**, format `**Table X.Y.** Title`. Use real markdown tables.
- Every figure/table MUST be referenced in the text before it appears.
- Equations: centered, numbered right `(X.Y)`; show Assumptions → Formula →
  Variables (with units) → Substitution → Result.
- Modified-APA in-text citations `(Author, Year)`; `et al.` for 3+ authors.
- Formal academic English, third person, past tense for what was done.
- Define every abbreviation at first use, e.g. "Inertial Measurement Unit (IMU)".
- Number figures/tables by chapter: Ch1 → 1.x, Ch2 → 2.x, Ch3 → 3.x.

---

## 5. PROJECT TECHNICAL FACTS (authoritative — use these, do not contradict)

### 5.1 What the system is
**Sentinel Tank V3.0** — a wheeled (differential-drive) autonomous patrol robot consisting of two
tightly-coupled subsystems:
1. **ESP32-S3 firmware** (Arduino/PlatformIO, C++): runs on the tank, hosts a
   standalone Wi-Fi Access Point, drives all hardware, runs a cooperative
   (non-RTOS) state-machine `loop()`.
2. **Android app** ("Sentinel Command Center", Kotlin + Jetpack Compose):
   diagnostics, manual control, and Teach-and-Repeat autonomous patrol.

### 5.2 Core capability: Teach-and-Repeat
- **Teach:** operator manually drives the robot along a patrol path; the app
  records a sequence of waypoints (command, left/right encoder tick deltas,
  BNO055 heading) on each directional-button release.
- **Repeat:** the app replays the waypoint sequence as a perpetual back-and-forth
  patrol (A→B→A…), pivoting 180° at each boundary, using a per-node
  `NODE_COMPLETE` handshake with the firmware.

### 5.3 Communications
- ESP32-S3 standalone AP: SSID `SENTINEL TANK`, password `12345678`,
  static IP `192.168.4.1`, subnet `255.255.255.0`.
- All traffic UDP on port **4210**. ESP broadcasts to `192.168.4.255`;
  app unicasts to `192.168.4.1`.
- Heartbeat every 1000 ms; app marks DISCONNECTED after 3000 ms without one.

### 5.4 Sensors & actuators
- **BNO055 IMU** at I2C `0x29` — absolute orientation / yaw heading (~10 Hz).
  Falls back to a simulated heading if absent.
- **INA226 power monitor** at I2C `0x40` — input voltage of two 12 V batteries in
  series (battery monitoring, not load). Falls back to a simulated voltage ramp
  21.5–25.4 V if absent. App maps 21.0 V = 0 %, 25.4 V = 100 %.
- **US-100 ultrasonic sonar** — UART (Serial1) mode, 9600 baud, 2-byte response to
  `0x55` trigger, valid range 20–4500 mm; obstacle E-stop threshold 25 cm.
- **A3144 Hall-effect wheel encoders** (L/R) — interrupt-driven, FALLING edge,
  10 ms debounce. Used for odometry / distance termination.
- **BTS7960 dual H-bridge motor drivers** — left and right drive wheels; LEDC PWM.

### 5.4b Power architecture (V3.0 — single buck converter)
- One **XL4015 buck converter** steps the 24 V pack down to the **5 V system rail**
  (through the master power switch); the previous separate 3.3 V buck was removed.
- **5 V rail powers:** ESP32-S3 (5 V input), BNO055 breakout, both A3144 encoders,
  BTS7960 logic/enable lines.
- **ESP32-S3 onboard 3.3 V regulator powers:** US-100 sonar, INA226, and the
  10 kΩ pull-ups on the encoder outputs (A3144 outputs are open-collector, so the
  GPIO 4/5 interrupt inputs only ever see 3.3 V).
- 24 V pack feeds the BTS7960 motor-power stages directly; INA226 senses pack
  voltage on the high side.

### 5.5 Active pin mapping (V3.0, post hardware damage) — authoritative
| Subsystem | Signal | GPIO | Notes |
|---|---|---|---|
| BNO055 IMU + INA226 | SDA / SCL | 10 / 11 | Shared I2C bus |
| US-100 Sonar | RX / TX (UART) | 18 / 21 | Serial1, 9600 baud |
| A3144 Left Encoder | OUT | 4 | Interrupt, FALLING, 10 ms debounce |
| A3144 Right Encoder | OUT | 5 | Interrupt, FALLING, 10 ms debounce |
| BTS7960 Right Motor | RPWM / LPWM | 13 / 14 | LEDC ch0 / ch1 |
| BTS7960 Left Motor | RPWM / LPWM | 38 / 39 | LEDC ch2 / ch4; alt RPWM on 41 (ch3) |

- **GPIO 8 is physically damaged** — never assigned; original I2C lines (8/9)
  abandoned after pad damage; bus migrated to GPIO 10/11. This hardware fault and
  the migration is a legitimate, citable part of the project's design narrative.
- **Right motor polarity quirk:** positive drive maps to LPWM (GPIO 14), not RPWM.

### 5.6 Control algorithms (as built)
- **Closed-loop spin turns** (L90 / R90 / 180): IMU-guided, 40 % PWM, 2° tolerance,
  100 ms dwell confirmation.
- **Linear nodes** (`EXEC_LINEAR_NODE`): proportional compass-corrected straight
  drive (P-only, K_P = 2.0), base PWM `LINEAR_BASE_PWM = 102` (~40 %, matching turn
  speed — verified in firmware), right encoder as primary termination signal.
  (NOTE: an older draft of `teach_and_repeat_analysis.md` says 60 %; the firmware
  constant 102/255 ≈ 40 % is authoritative. Use ~40 %.)
- **Manual HUD drive:** dynamic virtual-joystick vector drive + 250 ms dead-man
  timeout; compass-locked forward via `DIR:UP,3`.
- **Safety:** US-100 obstacle E-stop (`ESTOP_OBSTACLE`), motor watchdog (250 ms),
  per-node watchdog timeouts, telemetry staleness rejection (>500 ms).

### 5.7 Android app structure
- Single-ViewModel pattern: `ConnectionViewModel` owns all UDP I/O and state
  (`StateFlow`s). Screens: Landing, Diagnostics, Test Wizard (Phases 1–5),
  Manual Control HUD (virtual joystick + speed slider + per-wheel tick counter),
  Path Planning (Teach-and-Repeat).
- Two send paths: `sendUdpCommand` (async coroutine, normal) and
  `sendImmediateCommand` (raw Thread + 80 ms join, safety-critical stops).

### 5.8 Key UDP packet vocabulary (for accuracy if referenced)
- ESP→App: `HEARTBEAT`, `HEARTBEAT|VOLTAGE:xx.xx`, `HEARTBEAT|DISTANCE:xx`,
  `HEADING:xxx.xx`, `TICKS:L,R`, `TURN_DONE:` / `TURN_TIMEOUT:`, `NODE_COMPLETE`,
  `ESTOP_OBSTACLE`, `CALIB:sys,gyro,accel,mag`.
- App→ESP: `START_DIAG`/`STOP_DIAG`, `START_HUD`/`STOP_HUD`, `DRIVE:x,y,speed`,
  `DIR:UP,3`/`DIR:STOP`, `CMD_TURN_L90/R90/180`, `PLAYBACK_NODE:cmd,l,r,heading`,
  `START_PHASE_N`/`STOP_PHASE_N`, `STOP_WIZARD`, `CALIB_SAVE`/`CALIB_CLEAR`.

### 5.9 Software tools (name explicitly in Ch 3)
- Firmware: PlatformIO + Arduino-ESP32 core (v3+ pin-based `ledcWrite`).
- App: Android Studio, Kotlin, Jetpack Compose, Navigation Compose.
- Hardware schematic: see `Schematic_New-Project_2026-06-10.png` in repo root
  (reference as the project circuit schematic figure in Ch 3).

### 5.10 Genuine limitations (for Ch 4/5 ONLY — not this pass; do not surface in Ch 1–3 as faults)
From `teach_and_repeat_analysis.md`: reverse-leg heading handling, firmware
ignoring per-node heading, single-encoder termination, non-linear waypoint
replay gaps, P-only (not PID) control, UDP packet-loss with no retransmit,
blocking ultrasonic read, no path persistence, BNO055 calibration not gated.
These belong in future Results/Discussion/Recommendations, written honestly.

---

## 6. Cross-chapter consistency rules
- Refer to the robot as "the Sentinel Tank" or "the system" consistently.
- Abbreviations to define once and reuse: IMU, AP (Access Point), UDP, PWM, PID,
  I2C, UART, GPIO, IoT, HUD (Heads-Up Display manual control), ESP (Espressif).
- Use SI units. Voltages in V, distances in cm/mm/m, angles in degrees (°).
- Do not number references inside chapters; only collect them in the HTML comment.

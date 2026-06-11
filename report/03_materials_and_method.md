# CHAPTER THREE

# MATERIALS AND METHOD

This chapter describes the materials, components, and methods employed in the design and construction of the Sentinel Tank V3.0, a Wi-Fi-controlled teach-and-repeat autonomous patrol robot. The chapter presents the system as it was designed and built. It first enumerates the physical materials and the electronic components, then details the methodology: the development process, the two-device system architecture, the control-algorithm flowcharts, the circuit and pin-assignment design, photographs of the assembled system, the functional and communication requirements, the supporting engineering calculations, and the teach-and-repeat procedure as implemented. All commands, addresses, pin numbers, and control parameters reported here correspond to the actual firmware and application source.

---

## 3.1 Materials and Equipment

The realisation of the Sentinel Tank V3.0 required two categories of items: bulk physical materials that constitute the mechanical platform and its wiring, and active electronic components/equipment that provide sensing, computation, actuation, and the human-machine interface. These are presented in Sections 3.1.1 and 3.1.2 respectively.

### 3.1.1 Materials

The physical materials used in the construction of the robot are listed below. Each item is accompanied by a brief justification for its selection and a figure placeholder.

i. **Tracked chassis (tank platform):** A dual-track skid-steer chassis was selected as the mobile base. Continuous rubber tracks were chosen in preference to wheels because they provide a large ground-contact area, good traction on uneven indoor and outdoor patrol surfaces, and the ability to execute zero-radius (spin) turns by counter-rotating the two tracks. This skid-steer geometry directly supports the closed-loop spin-turn manoeuvres used during patrol.

> _[FIGURE 3.1: photograph/render of the bare tracked tank chassis with the two track assemblies visible]_

**Figure 3.1:** Tracked skid-steer chassis used as the mobile platform [SOURCE NEEDED]

ii. **Two 12 V rechargeable batteries (connected in series, 24 V nominal):** Two 12 V batteries were connected in series to provide a nominal 24 V supply rail. This higher bus voltage was chosen to supply adequate torque to the direct-current (DC) gear motors through the motor drivers and to give a usable battery-monitoring range. The pack feeds the motor-power stages directly and, through a single step-down (buck) converter, the regulated 5 V electronics rail (see Section 3.2.4). The series pack voltage is monitored continuously and mapped to a state-of-charge percentage (see Section 3.2.7.3).

> _[FIGURE 3.2: photograph of the two 12 V batteries wired in series]_

**Figure 3.2:** Two 12 V batteries connected in series to form the 24 V supply (source: manufacturer datasheet)

iii. **Connecting wires and jumper leads:** Stranded hook-up wire and jumper leads were used to interconnect the controller, sensors, encoders, and motor drivers. Appropriately rated conductors were selected for the motor-power lines to carry the stall and running currents of the DC motors without excessive voltage drop.

> _[FIGURE 3.3: assorted connecting wires and jumper leads]_

**Figure 3.3:** Connecting wires and jumper leads (source: manufacturer datasheet)

iv. **Breadboard / prototyping board:** A solderless breadboard was used to host the shared two-wire Inter-Integrated Circuit (I2C) bus rails for the orientation and power-monitoring sensors and to distribute signal lines during prototyping. The breadboard simplified iterative rewiring, which proved essential during the hardware-fault migration described in Section 3.2.5.

> _[FIGURE 3.4: prototyping breadboard]_

**Figure 3.4:** Solderless breadboard used for signal distribution (source: manufacturer datasheet)

v. **Mounting hardware (standoffs, screws, brackets, and adhesive mounts):** Standoffs, machine screws, brackets, and adhesive mounts were used to fix the controller board, sensors, encoders, and motor drivers rigidly to the chassis. Rigid mounting of the orientation sensor was particularly important, since any mechanical play would corrupt the absolute heading measurement on which the patrol controller depends.

> _[FIGURE 3.5: mounting hardware — standoffs, screws and brackets]_

**Figure 3.5:** Mounting hardware used to secure components to the chassis (source: manufacturer datasheet)

### 3.1.2 Components/Equipment

The active electronic components and equipment are listed below. For each item, its role within the system is described and a figure placeholder with source attribution is provided.

i. **ESP32-S3 development board:** The Espressif Systems (ESP) ESP32-S3 served as the single onboard controller. It runs the firmware that hosts the Wi-Fi Access Point (AP), parses all User Datagram Protocol (UDP) commands, reads every sensor, and drives the motors from a cooperative (non Real-Time Operating System) state-machine main loop. Its integrated Wi-Fi radio, multiple hardware timers, hardware Universal Asynchronous Receiver-Transmitter (UART) peripherals, and Light-Emitting-Diode Controller (LEDC) pulse-width-modulation (PWM) channels made it well suited to consolidating communication, sensing, and actuation on one device.

> _[FIGURE 3.6: ESP32-S3 development board]_

**Figure 3.6:** ESP32-S3 development board (source: manufacturer datasheet)

ii. **BNO055 absolute-orientation Inertial Measurement Unit (IMU):** The BNO055 nine-axis IMU, addressed at I2C `0x29`, provided the absolute yaw (compass) heading used by every closed-loop manoeuvre. The sensor fuses accelerometer, gyroscope, and magnetometer data internally to output an absolute orientation at approximately 10 Hz. The heading it reports is the feedback signal for the spin-turn controller and the compass-corrected linear drive. The breakout board is powered from the regulated 5 V system rail; its onboard regulator derives the sensor's core supply.

> _[FIGURE 3.7: BNO055 IMU breakout board]_

**Figure 3.7:** BNO055 absolute-orientation IMU (source: manufacturer datasheet)

iii. **INA226 power monitor:** The INA226 high-side power monitor, addressed at I2C `0x40`, measured the input voltage of the series 24 V battery pack. This voltage is reported to the application and mapped to a battery state-of-charge percentage for diagnostics (Section 3.2.7.3). The module is powered from the ESP32-S3's onboard 3.3 V regulator output.

> _[FIGURE 3.8: INA226 power-monitor module]_

**Figure 3.8:** INA226 power monitor (source: manufacturer datasheet)

iv. **US-100 ultrasonic sonar (UART mode):** The US-100 ultrasonic range-finder, operated in serial/UART mode at 9600 baud, provided forward obstacle detection. A jumper on the rear of the module selects serial mode; the firmware issues a `0x55` trigger byte and reads a two-byte distance response, valid over the range 20–4500 mm. Distances below the 25 cm threshold raise an emergency-stop event during patrol. The module is powered from the ESP32-S3's onboard 3.3 V regulator output, which also keeps its UART signalling at the controller's 3.3 V logic level.

> _[FIGURE 3.9: US-100 ultrasonic sonar module]_

**Figure 3.9:** US-100 ultrasonic sonar sensor (source: manufacturer datasheet)

v. **Two A3144 Hall-effect encoders (left/right):** A pair of A3144 Hall-effect switches served as the left- and right-wheel rotation encoders. Each encoder produces a digital pulse as a rotating magnet passes the sensor; the firmware counts these pulses on interrupts triggered on the FALLING edge with a 10 ms debounce window. The encoder tick counts provide odometry and the distance-termination signal for linear patrol nodes. The sensors are powered from the 5 V system rail; because the A3144 output is open-collector, each output is pulled up to the ESP32-S3's 3.3 V rail through a 10 kΩ resistor so that the interrupt inputs are never exposed to 5 V logic levels.

> _[FIGURE 3.10: A3144 Hall-effect sensor]_

**Figure 3.10:** A3144 Hall-effect wheel encoder (source: manufacturer datasheet)

vi. **Two BTS7960 dual H-bridge motor drivers:** Two BTS7960 high-current dual half-bridge drivers powered the left and right tracks respectively. Each driver accepts two PWM inputs (RPWM and LPWM) that set the forward and reverse drive of its motor; the drivers' enable lines were bridged permanently to the 5 V system rail, which also supplies the drivers' logic (VCC) side, while the motor-power stage is fed directly from the 24 V battery bus. The ESP32-S3 generates the PWM on LEDC channels at 20 kHz.

> _[FIGURE 3.11: BTS7960 dual H-bridge motor driver]_

**Figure 3.11:** BTS7960 dual H-bridge motor driver (source: manufacturer datasheet)

vii. **XL4015 step-down (buck) converter module:** A single XL4015 buck converter module stepped the 24 V battery bus down to the regulated 5 V system rail, switched through the master power switch. This 5 V rail powers the ESP32-S3 (through its 5 V input pin), the BNO055 IMU breakout, the two A3144 encoders, and the logic side of both BTS7960 motor drivers. All 3.3 V loads — the US-100 sonar, the INA226 power monitor, and the encoder-output pull-up resistors — are supplied from the ESP32-S3's onboard 3.3 V regulator output, so no separate 3.3 V converter is required. Consolidating all off-board power conversion into this single 5 V stage simplified the power tree and reduced the number of conversion stages that could fail.

> _[FIGURE 3.12: XL4015 step-down buck converter module]_

**Figure 3.12:** XL4015 step-down (buck) converter module (source: manufacturer datasheet)

viii. **DC gear motors:** Two brushed DC gear motors drove the left and right tracks. The gearing trades top speed for the torque required to move the tracked platform and to spin it about its centre during turns.

> _[FIGURE 3.13: DC gear motor]_

**Figure 3.13:** DC gear motor (source: manufacturer datasheet)

ix. **Android smartphone (command center):** An Android smartphone running the "Sentinel Command Center" application served as the operator's command center. The phone joins the robot's Wi-Fi AP and exchanges UDP packets with the ESP32-S3 to provide diagnostics, manual joystick control, and teach-and-repeat path planning.

> _[FIGURE 3.14: Android smartphone running the Sentinel Command Center app]_

**Figure 3.14:** Android smartphone hosting the Sentinel Command Center application (source: manufacturer datasheet)

---

## 3.2 Methods

This section presents the methodology followed in developing the Sentinel Tank V3.0, the system architecture, the control algorithms, the circuit and pin-assignment design, the assembled system, the functional and communication requirements, the supporting calculations, and the teach-and-repeat procedure.

### 3.2.1 Process Flowchart

The project was executed in a sequential, iterative process. The principal stages were: component sourcing, system design, firmware development, application development, integration, and testing and validation. Component sourcing assembled the chassis, controller, sensors, drivers, and power components. System design fixed the two-device architecture and the UDP command vocabulary. Firmware development implemented the AP, the sensor drivers, the motor control, and the patrol engine on the ESP32-S3. Application development built the Kotlin/Jetpack Compose command center. Integration connected the two devices over Wi-Fi and reconciled the packet protocol. Finally, testing and validation exercised the hardware phases, the manual drive, and the teach-and-repeat patrol, feeding observed faults back into earlier stages. The overall process is shown in Figure 3.15.

> _[FIGURE 3.15: vertical flowchart — Component Sourcing → System Design → Firmware Development → Application Development → Integration → Testing & Validation, with a feedback arrow from Testing back to Design/Firmware]_

**Figure 3.15:** Overall project methodology process flowchart [SOURCE NEEDED]

### 3.2.2 System Architecture / Block Diagram

The Sentinel Tank V3.0 is a two-device system. The first device is the ESP32-S3 firmware, which acts as the real-time motor controller and sensor hub. The second device is the Android application ("Sentinel Command Center"), which acts as the command center. The two devices communicate over a wireless link in which the ESP32-S3 hosts a standalone Wi-Fi AP and the smartphone joins it as a client.

On the ESP32-S3, a UDP command parser receives string commands and dispatches them to three principal consumers: the motor controller that drives the two BTS7960 H-bridges, the patrol engine that executes linear nodes, and the turn controller that executes closed-loop spin turns. The patrol engine and turn controller take feedback from the BNO055 IMU, the A3144 encoders, and the US-100 sonar. On the application side, a single `ConnectionViewModel` owns all UDP input/output and all state, exposing it to the Compose user-interface screens. The application sends commands such as `DIR:UP,3`, `CMD_TURN_L90`, and `PLAYBACK_NODE:…` to the firmware, while the firmware streams back telemetry such as `TICKS:L,R`, `HEADING:deg`, `NODE_COMPLETE`, and obstacle emergency-stop notifications. A mermaid architecture diagram of this arrangement is maintained in the project's teach-and-repeat analysis document and is reproduced as the block diagram in Figure 3.16.

> _[FIGURE 3.16: two-device block diagram — Android App (PathPlanningScreen, ConnectionViewModel, Waypoint model) on the left; ESP32-S3 Firmware (UDP parser, motor controller, IMU, encoders, sonar, patrol engine, turn controller) on the right; linked by a bidirectional "Wi-Fi AP + UDP 4210" channel]_

**Figure 3.16:** System architecture / block diagram of the two-device Sentinel Tank (adapted from the project teach-and-repeat analysis)

The wireless link is configured as follows. The ESP32-S3 creates a standalone AP with Service Set Identifier (SSID) `SENTINEL TANK` and password `12345678`, on static Internet Protocol (IP) address `192.168.4.1` with subnet mask `255.255.255.0`. All traffic is carried over UDP on port 4210: the ESP32-S3 broadcasts telemetry to `192.168.4.255`, while the application unicasts commands to `192.168.4.1` (Postel, 1980). A heartbeat packet is broadcast every 1000 ms; the application marks the connection as disconnected if no heartbeat arrives for 3000 ms.

### 3.2.3 Control Algorithm Flowcharts

Three control algorithms govern the robot's behaviour: the cooperative main-loop state machine, the closed-loop IMU spin-turn controller, and the proportional compass-corrected linear-node drive.

**(a) Cooperative `loop()` state machine.** The firmware does not use separate Real-Time Operating System tasks; instead, the Arduino `loop()` function executes a fixed sequence of cooperative tasks on every iteration, each gated by its own timing or state condition. On each pass the loop parses any incoming UDP command, emits the 1000 ms heartbeat (optionally carrying voltage), services US-100 sonar telemetry at a 150 ms cadence, services BNO055 heading telemetry at a 100 ms cadence, runs the motor-jog control with its 250 ms safety watchdog, advances the turn state machine, advances the linear-node executor, services the manual heads-up-display (HUD) drive with its 250 ms dead-man timeout, and broadcasts odometry ticks. Because each task yields quickly, the controller remains responsive to new commands while still meeting its periodic deadlines. This flow is shown in Figure 3.17.

> _[FIGURE 3.17: flowchart of the cooperative loop() — Start → Parse UDP command → Heartbeat (1000 ms) → Sonar telemetry (150 ms) → IMU heading (100 ms) → Motor jog + 250 ms watchdog → Turn state machine → Linear-node executor → HUD drive + 250 ms dead-man → Odometry broadcast → back to Start]_

**Figure 3.17:** Flowchart of the cooperative firmware `loop()` state machine [SOURCE NEEDED]

**(b) Closed-loop IMU spin-turn controller.** Spin turns (left 90°, right 90°, and 180°) are executed as closed-loop heading manoeuvres against the BNO055 absolute heading. On receiving a turn command, the controller computes the target heading and counter-rotates the two tracks at approximately 40 percent PWM. It continuously compares the current heading against the target, stopping when the heading error falls within the 2° tolerance and remains there for a 100 ms dwell confirmation, at which point it reports completion. A safety watchdog (3.5 s for 90° turns, 6.0 s for the 180° turn) terminates the manoeuvre if the tolerance is never met. This algorithm is shown in Figure 3.18.

> _[FIGURE 3.18: flowchart of the turn controller — Start turn → Compute target heading → Spin at 40% PWM → Compute heading error → |error| ≤ 2°? (No → continue / watchdog check; Yes → held ≥ 100 ms? No → continue; Yes → Stop motors → report TURN_DONE) ]_

**Figure 3.18:** Flowchart of the closed-loop IMU spin-turn controller (40 % PWM, 2° tolerance, 100 ms dwell) [SOURCE NEEDED]

**(c) Proportional compass-corrected linear-node drive.** Straight-line patrol segments are executed by the `EXEC_LINEAR_NODE` routine. The routine drives both tracks forward from a base duty (a base PWM of 102 counts on an 8-bit scale, approximately 40 percent) and applies a proportional (P-only) heading correction with gain K_P = 2.0: the heading error relative to the locked target heading is multiplied by K_P to produce a PWM offset that is added to one track and subtracted from the other, steering the robot back onto the target heading. The segment terminates when the right encoder reaches its target tick count, or when the 10 s safety watchdog expires. The right encoder is used as the primary termination signal. This algorithm is shown in Figure 3.19.

> _[FIGURE 3.19: flowchart of the linear-node drive — Start node → Lock target heading, reset encoders → Drive at base PWM → error = target − current heading → offset = K_P × error → apply ±offset to L/R tracks → right ticks ≥ target? (No → loop / watchdog; Yes → Stop → report NODE_COMPLETE) ]_

**Figure 3.19:** Flowchart of the proportional compass-corrected linear-node drive (K_P = 2.0, right-encoder termination) [SOURCE NEEDED]

### 3.2.4 Circuit / Schematic Design

The complete electrical interconnection of the system is captured in the project schematic file `Schematic_New-Project_2026-06-10.png`, reproduced as Figure 3.20. The schematic shows the ESP32-S3 at the centre, with five wiring groups radiating from it.

First, the power-distribution group. The 24 V series battery pack supplies the motor-power stages of the two BTS7960 drivers directly and, through the master power switch, feeds a single XL4015 buck converter that produces the regulated 5 V system rail. This 5 V rail powers the ESP32-S3 through its 5 V input pin, the BNO055 IMU breakout, the two A3144 encoders, and the logic (VCC) and enable lines of both BTS7960 drivers. Every 3.3 V load in the system is drawn from the ESP32-S3's onboard 3.3 V regulator output: the US-100 sonar, the INA226 power monitor, and the 10 kΩ pull-up resistors on the two encoder outputs. No separate 3.3 V converter exists; the single 5 V conversion stage and the controller's internal regulator together form the entire power tree. Second, a shared two-wire I2C bus carries the Serial Data (SDA) and Serial Clock (SCL) lines on GPIO 10 and GPIO 11 to both the BNO055 IMU (`0x29`) and the INA226 power monitor (`0x40`). Both modules carry onboard 10 kΩ pull-up resistors, so no additional pull-ups were required on the shared rails. Third, the two BTS7960 motor drivers are wired to four PWM lines: the right driver to GPIO 13 (RPWM) and GPIO 14 (LPWM), and the left driver to GPIO 38 (RPWM) and GPIO 39 (LPWM). Fourth, the two A3144 encoder outputs feed the digital interrupt inputs on GPIO 4 (left) and GPIO 5 (right); because the encoders run from the 5 V rail with open-collector outputs, each output is pulled up to the 3.3 V rail through a 10 kΩ resistor, keeping the interrupt inputs within the controller's logic levels. Fifth, the US-100 sonar is wired to the hardware UART (`Serial1`) on GPIO 18 and GPIO 21 at 9600 baud. The INA226 senses the pack voltage on the high side. The detailed assignment of every signal is given in Section 3.2.5.

> _[FIGURE 3.20: the project circuit schematic, imported from Schematic_New-Project_2026-06-10.png]_

**Figure 3.20:** Circuit schematic of the Sentinel Tank V3.0 (source: project schematic `Schematic_New-Project_2026-06-10.png`)

### 3.2.5 Pin Assignment

The General-Purpose Input/Output (GPIO) assignment of the ESP32-S3 reflects a design constraint that arose during construction. The original design routed the I2C bus on GPIO 8 and GPIO 9. During development, GPIO 8 sustained physical pad damage that rendered it unstable and prone to intermittent I2C bus locking. As a corrective design measure, the I2C bus was migrated to the healthy GPIO 10/11 pair, and the left-motor PWM signals that had previously occupied GPIO 10/11 were relocated to GPIO 38/39. GPIO 8 was thereafter left permanently unassigned and physically disconnected. The definitive, operational pin mapping that resulted is given in Table 3.1.

**Table 3.1.** Active GPIO pin assignment for the Sentinel Tank V3.0 (post-migration)

| Subsystem | Signal | ESP32-S3 GPIO | Notes |
|---|---|---|---|
| BNO055 IMU + INA226 | SDA / SCL | 10 / 11 | Shared I2C bus (IMU `0x29`, INA226 `0x40`) |
| US-100 Sonar | RX / TX (UART) | 18 / 21 | `Serial1`, 9600 baud |
| A3144 Left Encoder | OUT | 4 | Interrupt, FALLING edge, 10 ms debounce |
| A3144 Right Encoder | OUT | 5 | Interrupt, FALLING edge, 10 ms debounce |
| BTS7960 Right Motor | RPWM / LPWM | 13 / 14 | LEDC channels 0 / 1 |
| BTS7960 Left Motor | RPWM / LPWM | 38 / 39 | LEDC channels 2 / 4; alternate RPWM on 41 (channel 3) |
| (Damaged — abandoned) | — | 8 | Physically damaged; never assigned |

As noted in Table 3.1, the right-motor channel exhibits a polarity characteristic whereby positive (forward) drive maps to the LPWM line on GPIO 14 rather than the RPWM line on GPIO 13; this is handled in the firmware's right-channel drive function. All motor PWM is generated through the LEDC peripheral at 20 kHz with 8-bit resolution.

### 3.2.6 The Assembled System

The completed Sentinel Tank V3.0 integrates the chassis, controller, sensors, encoders, drivers, and battery pack into a single mobile unit. Photographs of the assembled robot from several viewpoints are provided in Figure 3.21, Figure 3.22, and Figure 3.23, showing the top-mounted controller and sensor layout, the front-facing US-100 sonar, and the side view of the tracks and motor drivers respectively.

> _[FIGURE 3.21: top view of the assembled robot showing controller, IMU and power monitor]_

**Figure 3.21:** Assembled Sentinel Tank — top view [SOURCE NEEDED]

> _[FIGURE 3.22: front view of the assembled robot showing the forward US-100 sonar]_

**Figure 3.22:** Assembled Sentinel Tank — front view [SOURCE NEEDED]

> _[FIGURE 3.23: side view of the assembled robot showing the tracks and motor drivers]_

**Figure 3.23:** Assembled Sentinel Tank — side view [SOURCE NEEDED]

### 3.2.7 System Overview and Functional Requirements

#### 3.2.7.1 Functional Requirements

The functional requirements that the system was designed to satisfy are enumerated below.

I. The robot shall host a standalone Wi-Fi AP (SSID `SENTINEL TANK`) to which a single Android smartphone connects.
II. The robot shall broadcast a periodic heartbeat so that the application can detect connection loss.
III. The system shall provide diagnostics telemetry comprising battery voltage, forward obstacle distance, and absolute heading.
IV. The system shall allow the operator to drive the robot manually using a virtual joystick and discrete turn commands.
V. The system shall execute closed-loop spin turns (left 90°, right 90°, and 180°) using IMU heading feedback.
VI. The system shall allow the operator to record (teach) a patrol path as a sequence of waypoints.
VII. The system shall replay (repeat) the recorded path as a perpetual back-and-forth patrol, pivoting 180° at each boundary.
VIII. The system shall halt the robot automatically when an obstacle is detected within the safety threshold and notify the operator.
IX. The system shall stop the motors automatically if drive commands cease, enforced by a dead-man timeout.
X. The system shall provide a sequential hardware-validation wizard covering the principal subsystems.

#### 3.2.7.2 Communication Protocol

All communication uses plain-text UDP packets on port 4210. The application unicasts command packets to the robot, and the robot broadcasts telemetry and acknowledgement packets. The principal packets are summarised in Table 3.2.

**Table 3.2.** Principal UDP packet vocabulary of the Sentinel Tank V3.0

| Packet | Direction | Meaning |
|---|---|---|
| `HEARTBEAT` / `HEARTBEAT\|VOLTAGE:xx.xx` | Robot → App | Keep-alive, optionally carrying battery voltage |
| `HEADING:xxx.xx` | Robot → App | BNO055 absolute yaw heading (degrees) |
| `TICKS:L,R` | Robot → App | Absolute left/right encoder tick counts |
| `TURN_DONE` / `TURN_TIMEOUT` | Robot → App | Turn completion or watchdog timeout |
| `NODE_COMPLETE` | Robot → App | A patrol node finished executing |
| `ESTOP_OBSTACLE` | Robot → App | Hardware obstacle emergency stop |
| `START_HUD` / `STOP_HUD` | App → Robot | Enter / leave manual drive mode |
| `DRIVE:x,y,speed` | App → Robot | Virtual-joystick vector drive |
| `DIR:UP,3` / `DIR:STOP` | App → Robot | Compass-locked forward / stop |
| `CMD_TURN_L90` / `CMD_TURN_R90` / `CMD_TURN_180` | App → Robot | Execute closed-loop spin turn |
| `PLAYBACK_NODE:cmd,l,r,heading` | App → Robot | Execute one patrol node |

#### 3.2.7.3 Battery Monitoring Calculation

The INA226 reports the input voltage of the series battery pack, which the application converts to a battery state-of-charge percentage using a linear mapping in which 21.0 V corresponds to 0 % and 25.4 V corresponds to 100 %. The calculation for a worked example is presented below.

Assumptions:

I. Lower bound voltage (V_min): 21.0 V (defined as 0 % charge).
II. Upper bound voltage (V_max): 25.4 V (defined as 100 % charge).
III. Measured pack voltage (V): 23.2 V (example INA226 reading).

The battery percentage is given by:

<div align="center">

P = (V − V_min) / (V_max − V_min) × 100&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;(3.1)

</div>

Where:

- P = battery state of charge (%)
- V = measured pack voltage (V)
- V_min = lower bound voltage = 21.0 V
- V_max = upper bound voltage = 25.4 V

Substituting the example reading:

<div align="center">

P = (23.2 − 21.0) / (25.4 − 21.0) × 100 = (2.2 / 4.4) × 100 = 50 %

</div>

A measured pack voltage of 23.2 V therefore corresponds to a battery state of charge of 50 %.

#### 3.2.7.4 Odometry and Distance

Odometry was obtained by counting pulses from the two A3144 Hall-effect encoders. Each encoder output is connected to a digital interrupt input; the firmware registers an interrupt on the FALLING edge of each pulse and applies a 10 ms software debounce window to reject contact bounce and electrical noise, incrementing a per-wheel tick counter on each valid edge. During manual driving and patrol the absolute counts are streamed to the application as `TICKS:L,R`, and the application records relative tick deltas for each path segment.

For distance-based termination of a linear patrol node, the firmware compares the right-wheel tick count against a target tick count and stops the segment when the target is reached. Converting a tick count to a real-world distance requires a calibration of the encoder, since the relationship depends on the wheel (sprocket) circumference and the number of ticks per revolution. The relationship is expressed in Equation (3.2).

<div align="center">

d = N × (C / T)&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;(3.2)

</div>

Where:

- d = distance travelled (m)
- N = number of encoder ticks counted (dimensionless)
- C = wheel/sprocket circumference (m per revolution)
- T = number of encoder ticks per wheel revolution (ticks per revolution)

In the implemented system, distance termination relies on the right-encoder target tick count directly; the absolute tick-to-distance calibration of C and T would be determined experimentally (for example, by driving a known one-metre distance and counting the resulting ticks).

### 3.2.8 Teach-and-Repeat Method

The core capability of the Sentinel Tank V3.0 is its teach-and-repeat patrol, implemented across the application and firmware as two procedures: teach (recording) and repeat (replay) (Furgale and Barfoot, 2010).

**Teach (recording).** The operator opens the Path Planning screen, which places the robot in manual HUD mode, and presses START RECORD; the application captures the baseline encoder tick counts and enters the recording state. The operator then manually drives the patrol path using the directional pad and turn buttons. While a direction button is held, the application streams drive commands and the firmware streams back `TICKS:L,R` and `HEADING:deg` telemetry. On each button release the application creates a waypoint comprising the command, the left and right encoder tick deltas relative to the baseline, and the current BNO055 heading, then advances the baseline for the next segment. For linear nodes the relative tick deltas are recorded; for turn and lateral nodes the tick fields are recorded as zero because track slippage makes their encoder data unreliable. Two filters protect data quality: a jitter filter discards button holds shorter than 100 ms, and a staleness filter rejects a waypoint if the telemetry snapshot is older than 500 ms (or has never arrived). The operator repeats this for each segment, building an ordered waypoint sequence, and presses STOP RECORD to finish.

**Repeat (replay).** When the operator begins replay, the application first generates a reversed waypoint array from the recorded sequence, mirroring the lateral commands and offsetting headings, so that the path can be traversed in both directions. It then launches a perpetual patrol loop on a background thread. At each boundary the loop commands a 180° spin pivot and awaits its completion; it then plays the leg one waypoint at a time. For each waypoint the application sends a `PLAYBACK_NODE:cmd,lTicks,rTicks,heading` packet and waits for the firmware's `NODE_COMPLETE` acknowledgement before advancing to the next node, subject to a per-node watchdog timeout. The firmware executes a linear node as a compass-corrected straight drive terminated by the right-encoder target, and a turn node as a closed-loop spin; on completion it emits `NODE_COMPLETE`. This per-node handshake keeps the application and firmware in lock-step throughout each leg. The loop then pivots 180° at the opposite boundary and replays the path in the other direction, repeating indefinitely until the operator stops the patrol. Throughout replay the US-100 sonar provides a forward obstacle emergency stop: a detection within 25 cm raises `ESTOP_OBSTACLE`, which the application surfaces to the operator.

### 3.2.9 Software Development Tools

The firmware for the ESP32-S3 was developed in C++ using PlatformIO with the Arduino-ESP32 core. The version-3 (and later) Arduino-ESP32 core provides the pin-based `ledcWrite(pin, duty)` PWM application programming interface, which the motor-control code uses (guarded for compatibility with the older channel-based interface). The Android command-center application was developed in Android Studio using the Kotlin programming language with the Jetpack Compose declarative user-interface toolkit and Navigation Compose for screen navigation. The application follows a single-ViewModel pattern in which `ConnectionViewModel` owns all UDP input/output and all observable state.

<!-- REFERENCES USED -->
<!--
Real citations used in this chapter:
1. Furgale, P., & Barfoot, T. D. (2010). Visual teach and repeat for long-range rover autonomy. Journal of Field Robotics.
2. Postel, J. (1980). User Datagram Protocol, RFC 768.

Placeholder markers in this chapter:
- [CITATION NEEDED]: 0
- [SOURCE NEEDED]: 9 (Figures 3.1, 3.15, 3.17, 3.18, 3.19, 3.21, 3.22, 3.23; and item i of 3.1.1)

Figures created (number — title):
- Figure 3.1: Tracked skid-steer chassis used as the mobile platform
- Figure 3.2: Two 12 V batteries connected in series to form the 24 V supply
- Figure 3.3: Connecting wires and jumper leads
- Figure 3.4: Solderless breadboard used for signal distribution
- Figure 3.5: Mounting hardware used to secure components to the chassis
- Figure 3.6: ESP32-S3 development board
- Figure 3.7: BNO055 absolute-orientation IMU
- Figure 3.8: INA226 power monitor
- Figure 3.9: US-100 ultrasonic sonar sensor
- Figure 3.10: A3144 Hall-effect wheel encoder
- Figure 3.11: BTS7960 dual H-bridge motor driver
- Figure 3.12: XL4015 step-down (buck) converter module
- Figure 3.13: DC gear motor
- Figure 3.14: Android smartphone hosting the Sentinel Command Center application
- Figure 3.15: Overall project methodology process flowchart
- Figure 3.16: System architecture / block diagram of the two-device Sentinel Tank
- Figure 3.17: Flowchart of the cooperative firmware loop() state machine
- Figure 3.18: Flowchart of the closed-loop IMU spin-turn controller
- Figure 3.19: Flowchart of the proportional compass-corrected linear-node drive
- Figure 3.20: Circuit schematic of the Sentinel Tank V3.0
- Figure 3.21: Assembled Sentinel Tank — top view
- Figure 3.22: Assembled Sentinel Tank — front view
- Figure 3.23: Assembled Sentinel Tank — side view

Tables created (number — title):
- Table 3.1: Active GPIO pin assignment for the Sentinel Tank V3.0 (post-migration)
- Table 3.2: Principal UDP packet vocabulary of the Sentinel Tank V3.0

Equations created (number — description):
- Equation (3.1): Battery state-of-charge from pack voltage
- Equation (3.2): Distance travelled from encoder ticks
-->

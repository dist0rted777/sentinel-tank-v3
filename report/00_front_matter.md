<!--
FRONT MATTER — Sentinel Tank V3.0 Final Year Project Report
Fill every [PLACEHOLDER] before submission. Page numbers in the TOC / List of
Tables / List of Figures are written as [p] and must be finalised after the
document is assembled in Word with real pagination (front matter = roman i, ii…;
body = arabic 1, 2…). See _PROJECT_BRIEF.md and the guideline for rules.
-->

# TITLE PAGE

<div align="center">

FINAL YEAR PROJECT TOPIC

ON

**DESIGN AND IMPLEMENTATION OF A WI-FI-CONTROLLED TEACH-AND-REPEAT
AUTONOMOUS PATROL ROBOT (THE SENTINEL TANK)**

BY

**[STUDENT FULL NAME]**

[MATRIC NUMBER]

SUBMITTED

TO

DEPARTMENT OF MECHANICAL AND MECHATRONICS ENGINEERING

[UNIVERSITY NAME] IN PARTIAL FULFILMENT OF THE
REQUIREMENT FOR THE AWARD OF
THE DEGREE BACHELOR OF SCIENCE (B.SC.) IN MECHATRONICS ENGINEERING

JUNE 2026

SUPERVISED

BY

[SUPERVISOR NAME]

</div>

---

<!-- Page i -->
# DECLARATION

I hereby declare that this research has been carried out by I, [STUDENT FULL NAME]
with the matriculation number [MATRIC NUMBER] and submitted to the Department of
Mechanical and Mechatronics Engineering, [UNIVERSITY NAME] in partial fulfilment of the
requirements for the award of Bachelor of Science (B.Sc.) degree in Mechatronics Engineering.

&nbsp;

[STUDENT FULL NAME] ……………………………………

Student &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp; Signature and Date

---

<!-- Page ii -->
# CERTIFICATION

I hereby certify that this research has been executed by [STUDENT FULL NAME] and
admitted to the Department of Mechanical and Mechatronics Engineering, [UNIVERSITY NAME] in
partial fulfilment of the requirements for the award of Bachelor of Science
(B.Sc.) degree in Mechatronics Engineering.

&nbsp;

[SUPERVISOR NAME] ……………………………………...

Supervisor &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp; Signature and Date

&nbsp;

[HEAD OF DEPARTMENT] ……………………………………...

Head of Department &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp; Signature and Date

Mechanical and Mechatronics Engineering

---

<!-- Page iii -->
# DEDICATION

<!--
PERSONAL SECTION — rewrite in your own voice before submission. Draft below. -->

This work is dedicated to God Almighty, the source of all wisdom and strength,
whose grace sustained me throughout this project. It is also dedicated to my
beloved parents, whose unwavering support, sacrifice, and encouragement made
this academic journey possible.

---

<!-- Page iv -->
# ACKNOWLEDGEMENTS

<!--
PERSONAL SECTION — rewrite in your own voice and insert real names before
submission. Draft below. -->

My deepest gratitude goes to God, who gave me the strength and clarity to see
this project through from a pile of burnt components to a working machine.

I am sincerely grateful to my supervisor, [SUPERVISOR NAME], for the guidance,
patience, and direction that shaped this work. I also thank the Head of
Department, [HEAD OF DEPARTMENT], and the entire academic and technical staff of the
Department of Mechanical and Mechatronics Engineering, [UNIVERSITY NAME], for their support throughout my studies.

I owe a particular debt to my parents, [INSERT: parents' names], whose
sacrifices and constant encouragement carried me through every setback,
including the days when a dead GPIO pin or a burnt motor driver made the whole
project feel impossible. To my siblings, [INSERT: names], thank you for
believing in me.

I thank the technicians of the [INSERT: lab/workshop name] for the use of their
tools and their advice during fabrication and testing. I am grateful to my
friends and coursemates, especially Abimbola [INSERT: full name] and [INSERT:
other names], for the late nights, the borrowed multimeter, and the second
opinions that often pointed me to the fault I had missed.

I will not forget the first time the tank turned a full 180 degrees, drove back
to me, turned again, and returned to where it had started. After weeks of
failures, watching it work brought me real joy and the certainty that I could
finish what I had started. That moment is woven into every page that follows.

---

<!-- Page v -->
# ABSTRACT

<!--
PERSONAL/TECHNICAL SECTION — review and refine after Chapter 4 results exist.
150–300 words, single paragraph, past tense, third person, no citations.
This draft is grounded in the documented system; update result figures once
Chapter 4 quantifies them. -->

Routine perimeter patrol of fixed routes is repetitive and labour-intensive work
that suits automation well, yet most low-cost autonomous solutions still depend on
costly sensors or external infrastructure. This project presents the design and
implementation of the Sentinel Tank, a low-cost, Wi-Fi-controlled wheeled robot
that performs teach-and-repeat autonomous patrol. The system was built around an
ESP32-S3 microcontroller running cooperative state-machine firmware and a
companion Android application written in Kotlin and Jetpack Compose, communicating
over a dedicated Wi-Fi access point using the User Datagram Protocol (UDP). During
the teach phase, an operator drives the robot manually along a desired path while
the application records a sequence of waypoints holding motion commands,
wheel-encoder tick counts, and Inertial Measurement Unit (IMU) heading. During the
repeat phase, the recorded path is replayed as a perpetual back-and-forth patrol,
using closed-loop IMU-guided turns, proportional compass-corrected straight-line
driving, and ultrasonic obstacle detection for safety. The integrated system
demonstrated manual joystick control, real-time battery and heading diagnostics,
closed-loop turns within a few degrees of their targets, and reproducible
autonomous traversal of a taught route. Testing also exposed limitations in replay
fidelity, namely heading-drift accumulation over successive patrol loops and
systematic distance error from single-encoder termination, which are documented
honestly and addressed as recommendations for future work. The project shows that
a functional teach-and-repeat patrol robot can be realised from inexpensive,
commercially available components and an ordinary smartphone interface.

---

<!-- Pages vi–viii -->
# Table of Contents

<!--
Page numbers shown as [p] are placeholders; finalise after Word assembly.
Sub-section entries for Chapters 1–3 will be reconciled against the actual
chapter files during the consistency-review step. -->

| Section | Page |
|---|---|
| DECLARATION | i |
| CERTIFICATION | ii |
| DEDICATION | iii |
| ACKNOWLEDGEMENTS | iv |
| ABSTRACT | v |
| TABLE OF CONTENTS | vi |
| LIST OF TABLES | [p] |
| LIST OF FIGURES | [p] |
| NOMENCLATURE | [p] |
| **CHAPTER ONE — INTRODUCTION** | 1 |
| 1.1 Background of Study | [p] |
| 1.2 Problem Statement | [p] |
| 1.3 Significance of the Study | [p] |
| 1.4 Aim | [p] |
| 1.4.1 Objectives | [p] |
| 1.5 Scope of Study | [p] |
| **CHAPTER TWO — LITERATURE REVIEW** | [p] |
| 2.1 Overview and Historical Development | [p] |
| 2.1.1 From Teleoperation to Autonomy | [p] |
| 2.1.2 The Rise of Low-Cost Microcontroller Robotics | [p] |
| 2.2 Core Technical Concepts | [p] |
| 2.2.1 Teach-and-Repeat / Route-Following Navigation | [p] |
| 2.2.2 Wheel Odometry and Dead-Reckoning | [p] |
| 2.2.3 Inertial Measurement and Heading Estimation | [p] |
| 2.2.4 Closed-Loop Control: Proportional and PID Control | [p] |
| 2.2.5 Ultrasonic Ranging and Obstacle Detection | [p] |
| 2.3 Existing Systems and Designs | [p] |
| 2.4 Sensing and Localisation | [p] |
| 2.5 Wireless Communication and Control | [p] |
| 2.6 Comparison and Advantages | [p] |
| 2.7 Research Gap | [p] |
| 2.8 Future Directions | [p] |
| **CHAPTER THREE — MATERIALS AND METHOD** | [p] |
| 3.1 Materials and Equipment | [p] |
| 3.1.1 Materials | [p] |
| 3.1.2 Components/Equipment | [p] |
| 3.2 Methods | [p] |
| 3.2.1 Process Flowchart | [p] |
| 3.2.2 System Architecture / Block Diagram | [p] |
| 3.2.3 Control Algorithm Flowcharts | [p] |
| 3.2.4 Circuit / Schematic Design | [p] |
| 3.2.5 Pin Assignment | [p] |
| 3.2.6 The Assembled System | [p] |
| 3.2.7 System Overview and Functional Requirements | [p] |
| 3.2.7.1 Functional Requirements | [p] |
| 3.2.7.2 Communication Protocol | [p] |
| 3.2.7.3 Battery Monitoring Calculation | [p] |
| 3.2.7.4 Odometry and Distance | [p] |
| 3.2.8 Teach-and-Repeat Method | [p] |
| 3.2.9 Software Development Tools | [p] |
| **CHAPTER FOUR — RESULTS AND DISCUSSION** | [p] |
| 4.1 Test Setup and Procedure | [p] |
| 4.2 Communication and Connectivity | [p] |
| 4.3 Sensor Accuracy | [p] |
| 4.3.1 Battery Monitoring | [p] |
| 4.3.2 Ultrasonic Ranging | [p] |
| 4.3.3 IMU Heading | [p] |
| 4.4 Encoder Calibration | [p] |
| 4.5 Closed-Loop Spin-Turn Accuracy | [p] |
| 4.6 Linear-Node Drive Accuracy | [p] |
| 4.7 Obstacle Emergency-Stop | [p] |
| 4.8 Teach-and-Repeat Patrol Replay | [p] |
| 4.9 Power and Endurance | [p] |
| 4.10 Development Challenges and Fault Diagnosis | [p] |
| 4.11 Discussion | [p] |
| **CHAPTER FIVE — CONCLUSION AND RECOMMENDATION** | [p] |
| 5.1 Conclusion | [p] |
| 5.2 Recommendations | [p] |
| References | [p] |

---

# LIST OF TABLES

| Table | Title | Page |
|---|---|---|
| Table 2.1 | Comparison of Representative Mobile-Robot System Types Relevant to the Sentinel Tank | [p] |
| Table 2.2 | Article Review Summary of Reviewed Works and System Types | [p] |
| Table 3.1 | Active GPIO Pin Assignment for the Sentinel Tank V3.0 (post-migration) | [p] |
| Table 3.2 | Principal UDP Packet Vocabulary of the Sentinel Tank V3.0 | [p] |
| Table 4.1 | Test Parameters and Reference Instruments | [p] |
| Table 4.2 | Communication-Link Performance versus Separation Distance | [p] |
| Table 4.3 | INA226 Reported Voltage versus Multimeter Reference | [p] |
| Table 4.4 | US-100 Reported Distance versus True Distance | [p] |
| Table 4.5 | BNO055 Reported Heading versus True Heading, Before and After Calibration | [p] |
| Table 4.6 | Encoder Calibration Constants | [p] |
| Table 4.7 | Closed-Loop Spin-Turn Accuracy over Repeated Trials | [p] |
| Table 4.8 | Linear-Node Distance and Heading-Hold Accuracy | [p] |
| Table 4.9 | Obstacle Emergency-Stop Trigger and Stopping Distance | [p] |
| Table 4.10 | Patrol Endpoint Position Error over Successive Loops | [p] |
| Table 4.11 | Power Consumption and Endurance | [p] |
| Table 4.12 | Repetition Accuracy of the Sentinel Tank in the Context of Reviewed Systems | [p] |

---

# LIST OF FIGURES

| Figure | Title | Page |
|---|---|---|
| Figure 3.1 | Wheeled differential-drive chassis used as the mobile platform | [p] |
| Figure 3.2 | Two 12 V batteries connected in series to form the 24 V supply | [p] |
| Figure 3.3 | Connecting wires and jumper leads | [p] |
| Figure 3.4 | Solderless breadboard used for signal distribution | [p] |
| Figure 3.5 | Mounting hardware used to secure components to the chassis | [p] |
| Figure 3.6 | ESP32-S3 development board | [p] |
| Figure 3.7 | BNO055 absolute-orientation IMU | [p] |
| Figure 3.8 | INA226 power monitor | [p] |
| Figure 3.9 | US-100 ultrasonic sonar sensor | [p] |
| Figure 3.10 | A3144 Hall-effect wheel encoder | [p] |
| Figure 3.11 | BTS7960 dual H-bridge motor driver | [p] |
| Figure 3.12 | XL4015 step-down (buck) converter module | [p] |
| Figure 3.13 | DC gear motor | [p] |
| Figure 3.14 | Android smartphone hosting the Sentinel Command Center application | [p] |
| Figure 3.15 | Overall project methodology process flowchart | [p] |
| Figure 3.16 | System architecture / block diagram of the two-device Sentinel Tank | [p] |
| Figure 3.17 | Flowchart of the cooperative firmware loop() state machine | [p] |
| Figure 3.18 | Flowchart of the closed-loop IMU spin-turn controller | [p] |
| Figure 3.19 | Flowchart of the proportional compass-corrected linear-node drive | [p] |
| Figure 3.20 | Circuit schematic of the Sentinel Tank V3.0 | [p] |
| Figure 3.21 | Assembled Sentinel Tank — top view | [p] |
| Figure 3.22 | Assembled Sentinel Tank — front view | [p] |
| Figure 3.23 | Assembled Sentinel Tank — side view | [p] |
| Figure 4.1 | Command latency and heartbeat loss versus phone-to-robot separation | [p] |
| Figure 4.2 | US-100 distance error, head-on and at an oblique target angle | [p] |
| Figure 4.3 | Closed-loop turn accuracy, including the 180° pivot before and after encoder-gated deceleration | [p] |
| Figure 4.4 | Linear-node distance error and lateral deviation versus target distance | [p] |
| Figure 4.5 | Accumulation of patrol endpoint position error over successive loops | [p] |

---

# NOMENCLATURE

<!-- Alphabetical. Add any further abbreviations introduced by the chapters
during the review step. -->

| Abbreviation | Full Meaning |
|---|---|
| AP | Access Point |
| API | Application Programming Interface |
| BNO055 | Bosch 9-axis absolute orientation IMU sensor |
| DC | Direct Current |
| GPIO | General-Purpose Input/Output |
| HUD | Heads-Up Display (manual control mode) |
| I2C | Inter-Integrated Circuit (bus) |
| IMU | Inertial Measurement Unit |
| INA226 | Texas Instruments current/voltage power monitor |
| IoT | Internet of Things |
| IP | Internet Protocol |
| ISR | Interrupt Service Routine |
| LEDC | LED Control (ESP32 PWM peripheral) |
| PID | Proportional–Integral–Derivative |
| PWM | Pulse-Width Modulation |
| RTOS | Real-Time Operating System |
| SI | Système International (International System of Units) |
| SSID | Service Set Identifier |
| UART | Universal Asynchronous Receiver/Transmitter |
| UDP | User Datagram Protocol |
| US-100 | Ultrasonic distance sensor module |
| XL4015 | Step-down (buck) DC–DC converter module |

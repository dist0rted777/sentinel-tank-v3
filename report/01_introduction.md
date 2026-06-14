# CHAPTER ONE

# INTRODUCTION

Mobile robots now work in places that used to need a person: factory floors, warehouse aisles, farm rows, hospital corridors, and the perimeters of secured sites. A mobile robot, in the broad sense, is a machine that can move through its environment, sense what is around it, and act on that environment with some independence from a human operator (Siegwart et al., 2011). What makes these machines attractive is consistency. They repeat a task the same way on the hundredth pass as on the first, and they do not tire on routes that are dull, long, or unsafe for people. Over the past decade the parts needed to build one, microcontrollers, sensors, and wireless modules, have fallen sharply in price, so capable platforms no longer belong only to well-funded laboratories (Hercog et al., 2023).

Security patrol is one of the clearest places this matters. Conventional perimeter and facility surveillance leans on human guards who walk the same fixed routes through long shifts. The work is monotonous, attention drifts with fatigue, and staffing it around the clock is expensive (Mashrik et al., 2017). A patrol robot answers each of those weaknesses directly. It runs a predefined route without flagging, it can carry sensors that extend what a guard would notice, and it holds coverage steady at any hour. Tie that robot into a networked control layer, the kind of arrangement usually grouped under the Internet of Things (IoT), and a single operator can watch telemetry, send commands, and supervise the patrol from a phone or laptop over a wireless link (Kabir et al., 2020).

The catch is cost. Many high-end patrol systems lean on the Global Positioning System (GPS), Light Detection and Ranging (LiDAR), or computer-vision pipelines, and those technologies push the price and the operational complexity beyond what most small organisations can justify, particularly in developing economies. This project takes the opposite route. It builds a low-cost, infrastructure-free patrol robot around the teach-and-repeat navigation paradigm, in which an operator first drives the robot manually along a route and the robot then reproduces that route on its own, indefinitely (Furgale and Barfoot, 2010).

## 1.1 Background of Study

Mobile robots used to be large, tethered, and confined to research institutions, where they needed substantial computing hardware just to move and sense. Microelectronics changed that. Navigation, sensing, and control that once filled a rack now run on a single low-power microcontroller (Siegwart et al., 2011). The central engineering problem shifted with it. The question is no longer how to find enough processing power; it is how to integrate sensors, actuators, and control algorithms intelligently on a device that has very little of it to spare (Hercog et al., 2023).

Self-localisation remains the hard part. Wheel odometry, read from rotary or Hall-effect encoders, gives a cheap estimate of how far the robot has travelled, but that estimate drifts. Wheel slip and surface irregularities introduce errors that accumulate without bound as the robot keeps moving (Borenstein et al., 1996). The common remedy is to fuse odometry with orientation from an Inertial Measurement Unit (IMU), which reports heading and angular motion and so sharpens both straight-line driving and turns (Borenstein et al., 1996). On top of that sensing sits a feedback controller. The Proportional-Integral-Derivative (PID) family is the usual choice for holding a heading and turning precisely despite mechanical imperfection (Åström and Hägglund, 1995).

Patrol automation grew alongside these advances, and it has one feature that simplifies the navigation problem considerably. A patrol robot does not need to explore unknown space; it needs to repeat a known route faithfully. That is exactly what teach-and-repeat navigation provides. A human drives the robot once along the desired path while the system records a sequence of waypoints, and the robot then replays that sequence on its own, correcting its motion against onboard sensors to stay on the learned route (Furgale and Barfoot, 2010). Because the route is demonstrated rather than computed from a global map, the approach removes any need for GPS or pre-surveyed maps, which is a decisive advantage indoors and anywhere satellite positioning is weak or absent (Furgale and Barfoot, 2010).

Low-cost wireless microcontrollers lowered the barrier further. The Espressif (ESP) family in particular pairs a capable processor with built-in Wi-Fi at very low cost, so one chip can drive motors, read sensors, and host a wireless network at the same time (Hercog et al., 2023). Combine that controller with a smartphone application and the result is a complete command-and-control system: the microcontroller handles real-time hardware while the phone supplies a rich graphical interface. The two normally talk over the User Datagram Protocol (UDP), a lightweight, connectionless transport that keeps latency low for streaming telemetry and commands (Postel, 1980).

The local case for affordable security automation is strong. Demand for low-cost perimeter security across homes, schools, warehouses, and small businesses is high in Nigeria and comparable economies, yet imported commercial patrol systems are often too expensive and depend on supporting infrastructure that may not be reliable, or even present (Kabir et al., 2020). A patrol robot assembled from commercial off-the-shelf (COTS) parts and driven by an ordinary smartphone offers a path toward security automation that can be bought, maintained, and repaired locally (Mashrik et al., 2017). It is also a useful teaching platform, because one project touches embedded firmware, sensor fusion, wireless communication, and closed-loop motion control at once.

## 1.2 Problem Statement

Manual security patrol is repetitive, labour-intensive, and exposed to human fatigue and inconsistency, and staffing guards continuously along fixed routes is costly and hard to sustain. The autonomous systems that could relieve this burden usually depend on expensive, infrastructure-bound technologies: GPS for outdoor position, LiDAR for mapping, and computer vision for perception. Those requirements raise both the purchase price and the running complexity of the robot, and they degrade or fail outright indoors and in infrastructure-poor settings. The result is that dependable patrol automation stays out of reach for many small organisations in developing economies.

What is needed is an affordable, infrastructure-free patrol robot that can be taught a route by direct demonstration and then repeat it reliably and indefinitely, using only low-cost onboard sensing and a control device the operator already owns. Such a system has to navigate repeatably without GPS, LiDAR, or vision, has to be built from inexpensive COTS components, and has to stay simple enough for a non-specialist to deploy and supervise from a smartphone.

## 1.3 Significance of the Study

In practical terms, this study delivers a working, low-cost patrol robot that can take over the monotonous fixed-route surveillance now done by human guards and hold consistent coverage of an indoor perimeter without fatigue. The economic argument follows from the parts list. The robot is built entirely from COTS components, an inexpensive ESP32-S3 microcontroller, and a standard Android smartphone as its controller, which makes it far cheaper than commercial alternatives and repairable with locally available parts. That affordability widens access to security automation in developing-country settings and supports the Sustainable Development Goals concerned with sustainable communities and resilient infrastructure (United Nations, 2015).

Academically, the project is an integrated demonstration of several core areas of embedded and control engineering at once: microcontroller firmware design, fusion of encoder odometry with IMU heading, closed-loop motion control, wireless telemetry over UDP, and a working implementation of teach-and-repeat navigation on resource-constrained hardware. It leaves behind both a deployable artefact and a reusable reference platform for teaching and for further research into low-cost autonomous navigation.

## 1.4 Aim

The project aims to design and implement a low-cost, Wi-Fi-controlled teach-and-repeat autonomous patrol robot that learns a patrol route by manual demonstration and reproduces it as a perpetual, sensor-corrected patrol, without relying on GPS, LiDAR, or vision.

### 1.4.1 Objectives

The specific objectives of the project are:

1. To design and construct the mechanical and electronic platform of a wheeled patrol robot built around the ESP32-S3 microcontroller, integrating motor drivers, wheel encoders, an inertial measurement unit, an ultrasonic sensor, and a power-monitoring module.
2. To develop firmware for the ESP32-S3 that performs motor control, sensor acquisition, closed-loop heading and turn control, safety monitoring, and User Datagram Protocol (UDP) communication over a self-hosted Wi-Fi Access Point (AP).
3. To develop an Android command-and-control application that provides connection management, diagnostics, manual driving, and the teach-and-repeat interface, communicating with the robot over UDP.
4. To implement the teach-and-repeat recording and replay system, in which the operator records a sequence of waypoints by manual driving and the robot replays them as a perpetual back-and-forth patrol using a per-node command-acknowledgement handshake.
5. To integrate and test the complete system, validating connectivity, sensing, manual control, closed-loop turns, and autonomous patrol replay under indoor conditions.

## 1.5 Scope of Study

This study covers the design, construction, and testing of a single wheeled patrol robot, the Sentinel Tank, together with its companion Android control application. The robot is built for indoor operation on flat, firm terrain. Uneven ground, slopes, and outdoor environments fall outside this work. Wireless control is bounded by the range of the robot's onboard Wi-Fi AP, and the controlling smartphone must stay within that range throughout operation.

Navigation is confined to the teach-and-repeat paradigm. The robot can only follow routes that have first been taught to it by manual demonstration. It does not perform Simultaneous Localisation and Mapping (SLAM), global path planning, or vision-based navigation, and it does not localise against any global map or GPS reference. Autonomous correction draws on the onboard IMU for heading and the wheel encoders for distance, with the ultrasonic sensor reserved for obstacle emergency-stop rather than path replanning.

The hardware is specific to this build: an ESP32-S3 microcontroller, a BNO055 IMU, an INA226 power monitor, a US-100 ultrasonic sonar, A3144 Hall-effect wheel encoders, and BTS7960 dual H-bridge motor drivers, all assembled from COTS parts. The firmware was developed with the PlatformIO and Arduino-ESP32 toolchain, and the control application in Kotlin with Jetpack Compose for Android. Every performance figure and behaviour reported in this work belongs to this particular hardware and software configuration.

<!-- REFERENCES USED
Real citations used in this chapter (full bibliographic details for master reference list assembly):

1. Åström, K. J., & Hägglund, T. (2006). Advanced PID Control. ISA - The Instrumentation, Systems and Automation Society, Research Triangle Park, NC, USA.
2. Borenstein, J., Everett, H. R., & Feng, L. (1996). Navigating Mobile Robots: Systems and Techniques. A. K. Peters, Ltd., Wellesley, MA, USA.
3. Furgale, P., & Barfoot, T. D. (2010). Visual teach and repeat for long-range rover autonomy. Journal of Field Robotics, 27(5), 534–560.
4. Hercog, D., Lerher, T., Truntič, M., & Težak, O. (2023). Design and implementation of ESP32-based IoT devices. Sensors, 23(15), 6739. https://doi.org/10.3390/s23156739
5. Kabir, A. Z. M. T., Mizan, A. M., Saha, P. K., & Songlap, K. M. M. R. (2020). IoT based smart home automation and security system using mobile app with assistant robot for developing countries. Proceedings of the 2020 IEEE Conference. https://ieeexplore.ieee.org/document/9369770
6. Mashrik, T., Zunair, H., & Karin, M. F. (2017). Design and implementation of security patrol robot using Android application. Proceedings of the 11th Asia Modelling Symposium (AMS 2017). https://doi.org/10.1109/AMS.2017.20
7. Postel, J. (1980). User Datagram Protocol. RFC 768, Internet Engineering Task Force.
8. Siegwart, R., Nourbakhsh, I. R., & Scaramuzza, D. (2011). Introduction to Autonomous Mobile Robots (2nd ed.). MIT Press, Cambridge, MA, USA.

Number of [CITATION NEEDED] markers left in this chapter: 1
(Remaining: Section 1.3 SDG sustainable communities — no verifiable academic source confirmed.)
-->

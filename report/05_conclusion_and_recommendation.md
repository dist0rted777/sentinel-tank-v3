# CHAPTER FIVE

# CONCLUSION AND RECOMMENDATION

## 5.1 Conclusion

This project set out to design and implement a low-cost, Wi-Fi-controlled teach-and-repeat autonomous patrol robot that learns a route by manual demonstration and reproduces it without GPS, LiDAR, or vision. The Sentinel Tank V3.0 achieved that aim. A wheeled platform was built around an ESP32-S3 microcontroller and integrated with BTS7960 motor drivers, A3144 Hall-effect wheel encoders, a BNO055 inertial measurement unit, a US-100 ultrasonic sensor, and an INA226 power monitor, all powered through a single buck-converter rail. Firmware on the ESP32-S3 hosts a standalone Wi-Fi Access Point, parses UDP commands, reads every sensor, drives the motors, and runs the closed-loop turn and linear-drive controllers from a cooperative state-machine loop. A companion Android application, written in Kotlin and Jetpack Compose, provides connection management, diagnostics, manual joystick control, and the teach-and-repeat interface. Each of the five project objectives stated in Section 1.4.1 was met.

Testing confirmed that the system works as an integrated whole. The communication link delivered low-latency telemetry over its usable indoor range, battery and heading diagnostics were accurate once the IMU had calibrated, the closed-loop turns settled within a few degrees of their targets, and the obstacle emergency-stop halted the robot reliably short of a head-on wall. The headline result is that a route taught by a single manual demonstration was replayed autonomously as a perpetual back-and-forth patrol, which is the capability the project was built to prove. The teach-and-repeat paradigm, first realised with research-grade vision and computing, was shown to be reproducible on an ultra-low-cost platform orchestrated entirely from a consumer smartphone.

The project is equally clear about what it does not do. Endpoint accuracy degrades over successive patrol loops because the system relies on open-loop dead-reckoning with no external position fix, because distance is terminated on a single encoder, because heading is held with proportional-only control, and because the firmware locks onto its instantaneous heading at the start of each node rather than the heading recorded during teaching. These are not unexplained failures. They are the well-understood consequences of trading vision-based localisation for inexpensive inertial and odometric sensing, and they were anticipated by the odometry and control literature reviewed in Chapter Two. Within its stated scope, indoor operation on flat terrain over a taught route, the Sentinel Tank V3.0 stands as a working, affordable, infrastructure-free demonstration of smartphone-orchestrated autonomous patrol, and as a reusable platform on which more capable but still low-cost systems can be built.

The outcome also stands fairly against what was first planned. The central goal, a robot that learns a route and drives it autonomously from one point to another, was achieved. A further goal, storing several routes so the robot could be commanded to any previously taught path, was not reached, because making the robot learn even a single path reliably proved to be the hardest part of the work. With that foundation now in place, multi-route storage becomes a realistic extension. The platform was built over roughly three months, and the single largest cost was the fabrication of the aluminium body rather than the sensors. _[INSERT: total project cost.]_

## 5.2 Recommendations

The testing and analysis pointed to a set of concrete improvements. They are ordered below from those that would most improve replay fidelity to those that would harden the system for sustained field use.

1. **Respect the recorded heading and use relative heading deltas.** The firmware should navigate each node toward the heading information carried in the playback command rather than locking onto its instantaneous heading at the start of the node. Recording and replaying the change in heading between consecutive waypoints, applied relative to the robot's current orientation, would stop a single pivot error from propagating through an entire return leg, the largest single source of patrol drift found in testing.

2. **Use both encoders and add a tick-to-distance calibration.** Distance termination should use both wheel encoders, averaging them for distance and using their difference to detect wheel slippage, rather than relying on the right encoder alone. The underlying left-encoder noise should be resolved in hardware. Combined with the ticks-per-metre calibration of Equation (3.2), this would reduce the systematic distance error measured in Section 4.6.

3. **Replace proportional-only control with a tuned PID controller.** Adding integral and derivative terms to the heading correction would remove the steady-state offset responsible for the lateral drift on straight runs and reduce overshoot on turns, improving both distance and heading accuracy without changing the sensor suite (Åström and Hägglund, 1995).

4. **Add command retransmission to the patrol link.** Because UDP does not guarantee delivery, a lost playback command currently stalls the patrol. Tagging each node command with a sequence number and retransmitting it if no acknowledgement returns within a short window, before failing, would make the patrol robust to the packet loss measured at the edge of wireless range (Section 4.2).

5. **Gate operation on IMU calibration and warn the operator.** The firmware should read the BNO055 calibration status, display it in the application, and block path recording until the sensor reports adequate calibration. This would prevent the large uncalibrated-heading error measured in Section 4.3.3 from corrupting a taught path.

6. **Persist recorded paths to storage.** Recorded waypoints currently exist only in memory and are lost if the application closes. Saving them to the device would let an operator reuse and edit a taught patrol rather than re-teaching it each session.

7. **Make the obstacle threshold speed-dependent and the ultrasonic read non-blocking.** Scaling the emergency-stop distance with drive speed would preserve the safety margin at higher speeds (Section 4.7), and triggering the ultrasonic measurement without blocking the control loop would remove the brief gaps in compass correction during each reading.

8. **Extend perception toward visual teach-and-repeat.** The clearest path beyond drift-limited dead-reckoning is to add a low-cost camera and occasional visual route matching to constrain odometric error, moving the platform toward the original visual formulation of the paradigm while keeping its low-cost character (Furgale and Barfoot, 2010; Warden and Situnayake, 2020).

9. **Tighten the mechanical drivetrain and treat the encoders as a primary subsystem.** The drive wheels are not held tightly enough, so the robot slips slightly when it stops and a true count can read one tick high. Securing the wheels and tyres firmly, and giving the same care to the magnet spacing, would improve odometry accuracy at its source, before any software correction is applied.

10. **Add forward obstacle coverage with three ultrasonic sensors.** Mounting ultrasonic sensors at the front, front-left, and front-right would let the robot detect an obstacle on the side it is turning toward during a pivot and switch to turning the other way. This would make the robot obstacle-aware during patrol, rather than only able to stop for an obstacle directly ahead.

Pursued roughly in this order, the earliest recommendations would convert the present demonstration into a reliably repeatable patrol robot, the middle group would harden it for unattended operation and improve the mechanical platform, and the later ones chart its evolution toward the bounded-accuracy navigation of richer systems, all without abandoning the affordability that defines the design.

<!-- REFERENCES USED
Real citations used in this chapter (already in master list):
- Åström and Hägglund (1995); Furgale and Barfoot (2010); Warden and Situnayake (2020).
No new references introduced. No [CITATION NEEDED] markers.
Recommendations are grounded in the project's teach_and_repeat_analysis.md issue list
and the Chapter 4 test findings.
-->

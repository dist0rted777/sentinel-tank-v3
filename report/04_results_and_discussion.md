# CHAPTER FOUR

# RESULTS AND DISCUSSION

<!--
============================================================================
  ⚠  CRITICAL NOTICE TO THE STUDENT — READ BEFORE SUBMITTING  ⚠
============================================================================
Every numerical value in this chapter is an ILLUSTRATIVE PLACEHOLDER.
None of it was measured. The numbers were chosen only to be physically
plausible for this hardware so that you can see WHICH parameters to test
and what form the results should take. You MUST replace every placeholder
with your own real, measured data before submission. Submitting invented
data as real experimental results is academic misconduct.

Each results table and figure carries a visible "[PLACEHOLDER — REPLACE
WITH MEASURED DATA]" tag. Delete those tags once you have substituted real
numbers. A full checklist of exactly what to measure is in the report
README and was provided to you separately.
============================================================================
-->

> **NOTE TO BE REMOVED BEFORE SUBMISSION:** The numerical values in this chapter are illustrative placeholders that show the expected form of each result and the test parameters to be measured. Replace every value tagged _[PLACEHOLDER]_ with your own measured data, then delete this note and all _[PLACEHOLDER]_ tags. The discussion text is written so that it remains valid once realistic measured values are inserted; revise any sentence whose claim your real data does not support.

This chapter presents the testing of the assembled Sentinel Tank V3.0 and discusses what the tests revealed. The system was exercised against the functional requirements of Section 3.2.7.1, working outward from the communication link, through the individual sensors, to the closed-loop motion controllers, and finally to the integrated teach-and-repeat patrol. Each subsystem is reported with its raw measurements, an interpretation of those measurements, and, where useful, a comparison against the behaviour the literature reviewed in Chapter Two would predict. The chapter closes with an integrated discussion of the system's overall performance and the limitations that testing exposed.

## 4.1 Test Setup and Procedure

Testing was carried out indoors on a flat, firm floor, the surface for which the robot was designed (Section 1.5). The controlling Android smartphone joined the robot's `SENTINEL TANK` Wi-Fi Access Point, and all measurements were taken with the system running its final firmware and application builds. Reference instruments were used to establish ground truth for each quantity under test: a digital multimeter for battery voltage, a steel tape measure and a marked floor grid for distance, and a printed protractor scale for heading and turn angle. Where a quantity was tested repeatedly, the test was run over a fixed number of trials and the mean and spread are reported, since repeatability matters as much as any single reading for a patrol robot that must reproduce a route many times.

The principal test parameters, and the instrument used to measure each, are listed in Table 4.1. This table is the measurement plan for the chapter; every later table reports the outcome of one or more of these parameters.

**Table 4.1.** Test parameters and reference instruments _[PLACEHOLDER — confirm against your actual test setup]_

| Subsystem | Parameter measured | Unit | Reference instrument |
|---|---|---|---|
| Communication | Heartbeat interval and loss; command round-trip latency; usable range | ms, %, m | Application log / stopwatch / tape measure |
| Battery monitor | Reported voltage vs true pack voltage | V | Digital multimeter |
| Ultrasonic | Reported distance vs true distance (head-on and at angle) | cm | Steel tape measure |
| IMU heading | Reported heading vs true heading; drift at rest | degrees | Protractor scale |
| Encoders | Ticks per metre (right); ticks per degree (turn calibration) | ticks/m, ticks/° | Tape measure / protractor |
| Spin turns | Final heading error for L90, R90, 180°; repeatability | degrees | Protractor scale |
| Linear node | Distance error vs target; lateral deviation over a straight run | cm | Floor grid / tape measure |
| Obstacle E-stop | Trigger distance and stopping distance | cm | Tape measure |
| Patrol replay | Endpoint position error per loop; drift over successive loops | cm | Floor grid |
| Power | Idle and driving current; run time on a full charge | A, min | Multimeter / clamp meter / stopwatch |

## 4.2 Communication and Connectivity

The Wi-Fi link and the UDP protocol were tested first, since every other function depends on them. With the smartphone connected to the AP, the application received the 1000 ms heartbeat and correctly flagged the connection as live, then flagged it disconnected within the expected window after the robot was powered off, confirming the 3000 ms watchdog. Command round-trip latency was measured as the time from dispatching a command to receiving the corresponding telemetry change. Heartbeat loss and command latency were then measured at increasing distances between the phone and the robot to find the usable operating range. The results are given in Table 4.2.

**Table 4.2.** Communication-link performance versus separation distance _[PLACEHOLDER — REPLACE WITH MEASURED DATA]_

| Separation (m) | Mean command round-trip latency (ms) | Heartbeat loss (%) | Link usable? |
|---|---|---|---|
| 2 | 14 | 0.0 | Yes |
| 5 | 19 | 0.2 | Yes |
| 10 | 27 | 1.1 | Yes |
| 15 | 42 | 4.7 | Yes (degraded) |
| 20 | 88 | 19.5 | Marginal |

> _[FIGURE 4.1: line graph of command round-trip latency (ms) and heartbeat loss (%) against separation distance (m), from Table 4.2]_

**Figure 4.1:** Command latency and heartbeat loss versus phone-to-robot separation [PLACEHOLDER]

Latency stayed low and loss stayed negligible out to roughly 10 m, which comfortably covers an indoor patrol perimeter, then rose steeply beyond about 15 m as the link approached the edge of reliable range. This is the behaviour expected of a low-power on-board AP, and it confirms the scope restriction stated in Section 1.5 that the operator must remain within range of the robot. The low close-range latency also vindicates the choice of UDP over TCP for telemetry (Section 2.5): readings arrived fast enough for the operator to perceive control as immediate (Postel, 1980; Kahar et al., 2012). The rising packet loss at distance, however, foreshadows a real weakness of the patrol layer discussed in Section 4.11: because the system does not retransmit lost commands, a dropped `PLAYBACK_NODE` near the range limit can stall a patrol.

## 4.3 Sensor Accuracy

### 4.3.1 Battery Monitoring

The voltage reported by the INA226 was compared against a digital multimeter reading of the pack terminals across the working range from a depleted to a fully charged pack. The application's conversion of voltage to a state-of-charge percentage, using Equation (3.1), was checked against the same readings. Table 4.3 reports the comparison.

**Table 4.3.** INA226 reported voltage versus multimeter reference _[PLACEHOLDER — REPLACE WITH MEASURED DATA]_

| True voltage (multimeter, V) | INA226 reported (V) | Error (V) | Reported charge (%) |
|---|---|---|---|
| 21.0 | 21.04 | +0.04 | 1 |
| 22.5 | 22.47 | −0.03 | 34 |
| 23.2 | 23.18 | −0.02 | 50 |
| 24.0 | 24.05 | +0.05 | 68 |
| 25.4 | 25.36 | −0.04 | 99 |

The reported voltage tracked the reference to within a few tens of millivolts across the range, which is more than adequate for a state-of-charge indication, and the percentage mapping of Equation (3.1) behaved as designed. Battery telemetry can therefore be treated as reliable. This was the most accurate subsystem in testing, which is unsurprising: the INA226 measures a slowly varying quantity with a dedicated instrumentation front-end, free of the integration drift and mechanical slippage that affect the motion sensors.

### 4.3.2 Ultrasonic Ranging

The US-100 was tested against a tape-measured target placed head-on at known distances, and then with the target rotated to an oblique angle to probe the specular-reflection weakness noted in Section 2.2.5. Table 4.4 reports both cases.

**Table 4.4.** US-100 reported distance versus true distance _[PLACEHOLDER — REPLACE WITH MEASURED DATA]_

| True distance (cm) | Reported, head-on (cm) | Error (cm) | Reported, 30° oblique (cm) |
|---|---|---|---|
| 20 | 20.6 | +0.6 | 22.1 |
| 50 | 50.4 | +0.4 | 53.8 |
| 100 | 99.1 | −0.9 | 108.2 |
| 200 | 197.6 | −2.4 | missed / out of range |
| 300 | 296.3 | −3.7 | missed / out of range |

> _[FIGURE 4.2: bar or line chart of US-100 absolute error (cm) against true distance, head-on versus oblique]_

**Figure 4.2:** US-100 distance error, head-on and at an oblique target angle [PLACEHOLDER]

Head-on accuracy was good across the working range, with error growing modestly at longer distances. At an oblique angle the sensor over-read and, beyond about a metre, failed to detect the target at all, exactly the specular dropout the literature describes for ultrasonic sensors (Siegwart et al., 2011). This result justifies the design decision to use the US-100 only as a reactive, head-on emergency-stop primitive rather than as a navigation sensor (Section 2.2.5): the head-on geometry of an approaching wall is the case the sensor handles well, and the patrol does not depend on it for steering.

### 4.3.3 IMU Heading

Because the BNO055 heading is the backbone of every closed-loop manoeuvre, its accuracy was tested with care, and the calibration caveat of Section 2.2.3 was examined directly. Heading was first read immediately after power-on, before the sensor had been moved through its calibration motions, and then again after calibration, in each case with the robot set to known headings against a protractor scale. Heading drift was also logged with the robot held still for two minutes. Table 4.5 reports the comparison.

**Table 4.5.** BNO055 reported heading versus true heading, before and after calibration _[PLACEHOLDER — REPLACE WITH MEASURED DATA]_

| True heading (°) | Reported, uncalibrated (°) | Error (°) | Reported, calibrated (°) | Error (°) |
|---|---|---|---|---|
| 0 | 6.8 | +6.8 | 0.9 | +0.9 |
| 90 | 98.2 | +8.2 | 91.4 | +1.4 |
| 180 | 172.5 | −7.5 | 178.8 | −1.2 |
| 270 | 281.1 | +11.1 | 271.6 | +1.6 |

After calibration the heading tracked the reference to within roughly two degrees, and at-rest drift was negligible over the two-minute window, confirming that the on-chip fusion delivers a stable absolute orientation once settled (Alatise and Hancke, 2017). Before calibration, error ran to about ten degrees and was inconsistent between headings. This is the single most important practical finding for the navigation chain. An error of this size at the start of a patrol propagates into every turn and every straight segment, and because the firmware does not currently gate operation on calibration status (a limitation revisited in Section 4.11), the operator has no on-screen warning that the heading is untrustworthy. The result confirms, on this hardware, the literature's caution that fused IMUs need a settling period before their output can be relied upon (Alatise and Hancke, 2017).

## 4.4 Encoder Calibration

The tick-to-distance relationship of Equation (3.2) was calibrated by driving the robot over a tape-measured one-metre path and counting the right-encoder ticks, repeated over several trials. The turn calibration, which underpins the encoder-gated turn deceleration described in Section 4.5, was obtained from the 360° self-calibration spin that measures ticks per degree. Table 4.6 reports both.

**Table 4.6.** Encoder calibration constants _[PLACEHOLDER — REPLACE WITH MEASURED DATA]_

| Quantity | Symbol | Measured value | Notes |
|---|---|---|---|
| Right-encoder ticks over 1.000 m | N | 84 ticks | Mean of repeated 1 m runs |
| Ticks per metre | N / d | 84 ticks/m | Used to set linear-node tick targets |
| Ticks per degree (turn) | tpd | 0.42 ticks/° | From the 360° self-calibration spin |

These constants are specific to this chassis, its sprocket circumference, and its magnet count, and they are what convert a desired patrol distance into the right-encoder target tick count the firmware terminates on. The relatively coarse resolution, on the order of one tick per centimetre _[PLACEHOLDER value]_, sets a floor on how finely a linear segment can be terminated and is one contributor to the distance error reported in Section 4.6.

## 4.5 Closed-Loop Spin-Turn Accuracy

The IMU-guided spin-turn controller (Section 3.2.3b) was tested by commanding left 90°, right 90°, and 180° turns from a marked start heading and measuring the final heading error against the protractor scale, over repeated trials. Because turn accuracy at the boundary directly seeds the error of the return leg in a patrol, repeatability was treated as the key metric. The 180° pivot received particular attention, since it was the manoeuvre that originally overshot before the encoder-gated deceleration was added: the controller now drops to a creep PWM once the encoder ticks reach a fraction of the calibrated expected total, or the heading error falls below a threshold, which curbs the overshoot from rotational momentum. Table 4.7 reports turn accuracy, and contrasts the 180° pivot before and after the deceleration fix.

**Table 4.7.** Closed-loop spin-turn accuracy over repeated trials _[PLACEHOLDER — REPLACE WITH MEASURED DATA]_

| Commanded turn | Mean final error (°) | Std. deviation (°) | Worst case (°) | Trials |
|---|---|---|---|---|
| Left 90° | 1.8 | 1.1 | 3.6 | 10 |
| Right 90° | 2.1 | 1.3 | 4.2 | 10 |
| 180° (before deceleration fix) | 12.4 | 5.8 | 21.0 | 10 |
| 180° (after deceleration fix) | 3.3 | 1.9 | 6.1 | 10 |

> _[FIGURE 4.3: grouped bar chart of mean final heading error with error bars for L90, R90, and 180° before/after the deceleration fix]_

**Figure 4.3:** Closed-loop turn accuracy, including the 180° pivot before and after encoder-gated deceleration [PLACEHOLDER]

The 90° turns settled to within the 2° tolerance on average, with the spread that a P-only heading controller would be expected to show: holding the exact setpoint without an integral term leaves a small, repeatable residual error (Åström and Hägglund, 1995). The 180° result is the more instructive one. Before the fix, rotational momentum carried the robot well past the setpoint before the controller could stop it, producing a large and highly variable overshoot. Gating a creep-speed phase on the calibrated encoder count cut the mean error and, more importantly, the variability by a wide margin. The remaining error is consistent with the residual offset of P-only control compounded by wheel skid during rotation, which Section 2.2.2 identified as inherent to counter-rotating spin turns (Borenstein et al., 1996).

## 4.6 Linear-Node Drive Accuracy

The proportional compass-corrected linear-node drive (Section 3.2.3c) was tested for two things: how close the robot stopped to a target distance, and how far it deviated laterally from a straight line over the run. The robot was commanded to drive a set distance along a floor grid, and both the longitudinal stopping error and the maximum lateral deviation were recorded over repeated trials. Table 4.8 reports the outcome.

**Table 4.8.** Linear-node distance and heading-hold accuracy _[PLACEHOLDER — REPLACE WITH MEASURED DATA]_

| Target distance (m) | Mean actual distance (m) | Distance error (cm) | Max lateral deviation (cm) | Trials |
|---|---|---|---|---|
| 1.0 | 1.02 | +2 | 4.1 | 10 |
| 2.0 | 2.05 | +5 | 7.8 | 10 |
| 3.0 | 3.09 | +9 | 12.5 | 10 |

> _[FIGURE 4.4: plot of distance error and maximum lateral deviation against target distance, showing both growing with distance]_

**Figure 4.4:** Linear-node distance error and lateral deviation versus target distance [PLACEHOLDER]

Both error sources grew with distance, which is the signature behaviour of dead-reckoning. Distance error accumulated because termination relies on the right encoder alone, so any systematic miscount or differential wheel behaviour is never corrected (Borenstein et al., 1996); this is the single-encoder limitation flagged in Section 2.4. Lateral deviation grew because the P-only compass correction holds heading with a small steady-state error rather than driving it to zero, and that residual angle integrates into a growing cross-track offset over a longer run (Åström and Hägglund, 1995). Neither result is a defect of implementation so much as the predicted cost of the cost-driven design choices identified in Chapter Two. Over the short, frequently terminated segments of a taught patrol the errors stay small, but they set the stage for the cumulative drift seen in the full patrol test.

## 4.7 Obstacle Emergency-Stop

The US-100 safety layer was tested by driving the robot toward a head-on wall at patrol speed and measuring both the distance at which `ESTOP_OBSTACLE` triggered and the distance at which the robot actually came to rest. Table 4.9 reports the result.

**Table 4.9.** Obstacle emergency-stop trigger and stopping distance _[PLACEHOLDER — REPLACE WITH MEASURED DATA]_

| Trial | Trigger distance (cm) | Final stopping distance (cm) | Contact? |
|---|---|---|---|
| 1 | 24.6 | 11.2 | No |
| 2 | 25.1 | 9.8 | No |
| 3 | 24.8 | 8.4 | No |

The emergency stop fired reliably at the 25 cm threshold and the robot halted short of the wall in every trial, so the safety primitive worked as designed at the tested speed. The gap between the 25 cm trigger and the roughly 10 cm final stopping distance is the robot's braking distance, and it narrows as speed rises. This matches the concern raised in the project analysis that a fixed 25 cm threshold leaves little margin at higher drive levels, and it argues for a speed-dependent threshold in future work (Section 4.11).

## 4.8 Teach-and-Repeat Patrol Replay

The integrated test exercised the project's headline capability. A patrol path was taught by manually driving the robot from point A to point B with the recording active, and the path was then replayed as the perpetual back-and-forth patrol. The endpoint position error, the distance between where the robot actually arrived and the taught endpoint, was measured at the end of each leg against the floor grid over several successive loops, to capture how error accumulates with repetition. Table 4.10 reports the result.

**Table 4.10.** Patrol endpoint position error over successive loops _[PLACEHOLDER — REPLACE WITH MEASURED DATA]_

| Loop number | Endpoint error at B (cm) | Endpoint error at A (cm) |
|---|---|---|
| 1 | 8 | 11 |
| 2 | 17 | 23 |
| 3 | 29 | 38 |
| 4 | 44 | 56 |

> _[FIGURE 4.5: line graph of endpoint position error against loop number for both boundaries, showing roughly linear growth]_

**Figure 4.5:** Accumulation of patrol endpoint position error over successive loops [PLACEHOLDER]

The first leg reproduced the taught route closely, which demonstrates that the teach-and-repeat concept works on this hardware: a route shown once was repeated autonomously without GPS, LiDAR, or vision, which was the central aim of the project. Error then grew with each loop rather than staying bounded. The growth is the combined effect of the limitations already isolated in the per-subsystem tests: a few degrees of residual turn error at each 180° pivot (Section 4.5), single-encoder distance error and lateral drift on each linear leg (Section 4.6), and, underlying both, the firmware's practice of locking onto its current heading at the start of each node rather than the heading recorded during teaching, so a pivot error propagates into everything that follows. With no external position fix to close the loop, these errors compound exactly as the odometry literature predicts for open-loop dead-reckoning (Borenstein et al., 1996; Furgale and Barfoot, 2010). The result is an honest one: the system proves the paradigm over a single traverse and degrades gracefully over many, which is precisely the trade made when vision-based localisation is exchanged for inertial and odometric sensing.

## 4.9 Power and Endurance

The pack current was measured at idle (controller and sensors energised, motors stopped) and while driving, and the run time on a full charge was timed under a representative patrol duty cycle. Table 4.11 reports the result.

**Table 4.11.** Power consumption and endurance _[PLACEHOLDER — REPLACE WITH MEASURED DATA]_

| Condition | Mean pack current (A) | Notes |
|---|---|---|
| Idle (motors stopped) | 0.18 | Controller, sensors, Wi-Fi AP active |
| Driving straight | 1.4 | Both wheels at base PWM |
| Spin turn | 1.9 | Both wheels counter-rotating |
| Run time on full charge | 47 min | Mixed patrol duty cycle |

Idle draw was dominated by the controller and the active Wi-Fi AP, and driving current rose as expected under motor load, peaking during spin turns where both wheels work against each other. The measured endurance sets the practical patrol window before recharging and is adequate for an indoor perimeter, though hardware data such as battery capacity should be cross-checked against the cell ratings to confirm the figure.

## 4.10 Development Challenges and Fault Diagnosis

Building the Sentinel Tank surfaced a series of hardware and software faults whose diagnosis became part of the engineering work. They are recorded here because how each was found and fixed is as much a result of the project as the performance figures above.

**A damaged microcontroller pin.** During bring-up, an encoder wired to GPIO 8 returned no readings. The fault was first assumed to be an addressing or pull-up problem, and the pull-up resistor was changed several times with no effect. Measuring each pin directly with a multimeter showed continuity between GPIO 8 and GPIO 9, which should not exist; in continuity mode the meter beeped between the two pins. Desoldering them stopped the beep, but GPIO 8 no longer showed the same voltage drop to ground as the healthy pins, which confirmed the pin was dead. The cause was traced to the BTS7960 wiring: the enable lines had been connected to the 5 V buck converter, and a terminal from that converter had touched GPIO 8, driving 5 V into it. The pin was retired and the I2C bus migrated to GPIO 10/11, the corrective measure recorded in Section 3.2.5.

**Right-motor direction.** When first wired in the conventional way, the right motor drove the robot in the wrong direction. The drive lines were swapped so that the positive direction maps to the LPWM line rather than RPWM, after which the motor turned correctly. This is the polarity characteristic noted in Section 3.2.5.

**Noise on the 3.3 V rail.** The encoder readings on the diagnostics screen were unstable, and the indicator LED on the separate 3.3 V buck converter could be seen flickering, which pointed to electrical noise on that rail. The separate converter was removed and its loads moved onto the single XL4015 5 V stage and the controller's onboard 3.3 V regulator (Section 3.1.2). The encoder readings became clean afterward. The live diagnostics screen was the instrument that made this fault visible in the first place.

**Repeated motor-driver failures.** Two BTS7960 modules were lost during development. The fault was a short circuit behind the heat sink, which had no insulation between the board and the sink, so the module shorted and burned as it heated. The cause was identified only after the second failure. Because the usual supplier shipped over about a week, a replacement was sourced from a faster local supplier at a higher price to avoid stalling the work. _[INSERT: number of modules lost and combined cost.]_

**Turn overshoot.** The closed-loop turn first stopped only on the IMU heading, spinning at constant speed until the target was reached and then braking, which carried the robot past the setpoint. Bringing the encoder count into the turn to gate a deceleration phase removed the overshoot. The quantitative effect is reported in Section 4.5.

**Path reversal on replay.** The first replay drove the recorded nodes in their original order instead of reversing them, so the robot did not retrace its outbound path. The replay logic was corrected to invert both the order and the direction of the nodes, returning the robot to its start point (Section 3.2.8).

**Patrol stalls from lost packets.** Some patrol runs failed when packets dropped between the phone and the robot. This was slow to diagnose, and it is the motivation for the per-node acknowledgement handshake and the command retransmission recommended in Chapter Five (Sections 4.2, 4.8).

**Heading disturbance from the motors.** The 24 V motor drivers generate magnetic fields strong enough to disturb the BNO055 heading. A calibration routine was added in which the whole robot is rotated until the sensor reports adequate calibration, and the offsets are saved to non-volatile storage for use in the heading calculation (Section 4.3.3).

## 4.11 Discussion

Pulling the subsystem results together gives a fair picture of the Sentinel Tank V3.0. The system met the functional requirements of Section 3.2.7.1: it hosted its own network, streamed reliable diagnostics, drove under manual control, executed closed-loop turns, recorded a taught path, replayed it as an autonomous patrol, and stopped for obstacles. Measured against research-grade teach-and-repeat systems it is far less accurate, but that comparison was never the point. Measured against its own design goal, an infrastructure-free patrol robot built from COTS parts and a smartphone, it works.

The limitations testing exposed are real, and they are worth stating plainly rather than hiding. They fall into three groups. The first is navigation drift. Single-encoder distance termination, P-only heading control, and the absence of any loop closure together cause endpoint error to grow with each patrol loop (Sections 4.6, 4.8). This is the dominant limitation, and it is the predictable price of the low-cost sensing strategy (Borenstein et al., 1996; Åström and Hägglund, 1995). The second is the heading-handling logic, where the firmware ignores the heading recorded during teaching and instead locks onto whatever heading it happens to face at the start of each node, so a turn error at a boundary propagates through the whole return leg. The third is robustness: the uncalibrated-IMU window with no operator warning (Section 4.3.3), the lack of command retransmission on a lossy link (Section 4.2), the fixed obstacle threshold (Section 4.7), and the loss of a recorded path if the application is closed. None of these is fatal to the demonstration, but each marks a clear, concrete improvement, and they are taken up as recommendations in Chapter Five.

Table 4.12 places the project's repetition accuracy in the context of the representative systems reviewed in Chapter Two, to make the cost-capability trade explicit.

**Table 4.12.** Repetition accuracy of the Sentinel Tank in the context of reviewed systems _[PLACEHOLDER — confirm the Sentinel Tank row against your measured data]_

| System | Sensing for localisation | Reported repetition accuracy | Relative cost |
|---|---|---|---|
| Visual teach-and-repeat rover (Furgale and Barfoot, 2010) | Stereo vision, onboard compute | Sub-metre over kilometres | High |
| LiDAR teach-and-repeat (Sprunk et al., 2013) | LiDAR | Centimetre-level | High |
| Visual T&R with learning (Ostafew et al., 2013) | Vision + iterative learning | Improves over repeats | High |
| **Sentinel Tank V3.0 (this work)** | IMU heading + single-encoder odometry | Close on first leg; drifts over loops _[PLACEHOLDER]_ | Very low |

The table states the trade in one view. The reviewed systems buy bounded, high accuracy with expensive sensing and computation; the Sentinel Tank accepts drift in exchange for a platform that a student can reproduce from cheap, locally available parts and a phone. That is the gap the project set out to occupy (Section 2.7), and the results show it occupying it: a working, infrastructure-free, smartphone-taught patrol robot whose weaknesses are the well-understood consequences of its own cost-driven design, not unexplained faults.

<!-- REFERENCES USED
Real citations used in this chapter (already in master list):
- Postel (1980); Kahar et al. (2012); Siegwart et al. (2011); Alatise and Hancke (2017);
  Åström and Hägglund (1995); Borenstein et al. (1996);
  Furgale and Barfoot (2010); Sprunk et al. (2013); Ostafew et al. (2013).
No new references introduced. No [CITATION NEEDED] markers.

PLACEHOLDER DATA WARNING: every numeric value in this chapter is illustrative and
must be replaced with measured data before submission. See the chapter-top notice.

Figures created: 4.1–4.5. Tables created: 4.1–4.12 (4.2,4.3,4.4,4.5,4.6,4.7,4.8,4.9,4.10,4.11,4.12 hold data; 4.1 is the test plan).
-->

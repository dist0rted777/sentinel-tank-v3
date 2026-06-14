# Chapter 4 — Bench Test Sheet (fill in as you go)

Print this or keep it open at the bench. Every blank below maps to a real table or
figure in `04_results_and_discussion.md`. Fill in your measured numbers, give them to
Claude, and the chapter's discussion gets rewritten around your real data and the
placeholder warnings removed.

**Setup to record once:** indoor, flat firm floor. Phone joined to `SENTINEL TANK` AP.
Final firmware + app build. Reference tools used: ____________________
(multimeter model, tape measure, protractor/printed angle scale, stopwatch).

Tip: do a few trials of each and write the spread, not just one reading. Repeatability
is the whole point of a patrol robot.

---

## 1. Communication & connectivity  → Table 4.2 / Fig 4.1  (§4.2)
Walk the phone away from the robot and record at each distance.

| Distance (m) | Cmd latency (ms) | Heartbeat loss (%) | Still usable? |
|---|---|---|---|
| 1  |  |  |  |
| 5  |  |  |  |
| 10 |  |  |  |
| 15 |  |  |  |
| 20 |  |  |  |

- At what distance did it become unreliable? ______ m
- Did the connection ever drop and recover? ______________________

## 2. Battery monitor  → Table 4.3  (§4.3.1)
Compare the app's voltage to a multimeter across the pack, at a few charge levels.

| Multimeter (V) | App reported (V) | App % shown |
|---|---|---|
|  |  |  |
|  |  |  |
|  |  |  |

## 3. Ultrasonic distance  → Table 4.4 / Fig 4.2  (§4.3.2)
Tape-measure the true distance; read the app. Do head-on AND at an angle (~30–45°).

| True dist (cm) | App head-on (cm) | App at angle (cm) |
|---|---|---|
| 20  |  |  |
| 50  |  |  |
| 100 |  |  |
| 200 |  |  |

## 4. IMU heading  → Table 4.5  (§4.3.3)
Point the robot at known angles. Record before calibration and after.

| True heading (°) | Reported BEFORE calib (°) | Reported AFTER calib (°) |
|---|---|---|
| 0   |  |  |
| 90  |  |  |
| 180 |  |  |
| 270 |  |  |

- Heading drift sitting still for 2 min (after calib): ______ °

## 5. Encoder calibration constants  → Table 4.6  (§4.4)
- Drive a known 1.0 m, count right-encoder ticks: ______ ticks  → ticks/metre = ______
- 360° self-calibration result (ticks-per-degree saved to NVS): ______

## 6. Closed-loop spin-turn accuracy  → Table 4.7 / Fig 4.3  (§4.5)
Final heading error after each turn, several trials. Record 180° BEFORE and AFTER the
encoder-gated deceleration fix if you still can; otherwise just the current (after).

| Turn | Trial 1 (°) | Trial 2 (°) | Trial 3 (°) | Mean err (°) |
|---|---|---|---|---|
| L90 |  |  |  |  |
| R90 |  |  |  |  |
| 180 (after fix) |  |  |  |  |
| 180 (before fix, if known) |  |  |  |  |

## 7. Linear-node drive accuracy  → Table 4.8 / Fig 4.4  (§4.6)
Command a distance on a floor grid; record where it stopped and worst sideways drift.

| Target (m) | Actual stop (m) | Distance error (cm) | Max lateral drift (cm) |
|---|---|---|---|
| 1.0 |  |  |  |
| 2.0 |  |  |  |
| 3.0 |  |  |  |

## 8. Obstacle emergency-stop  → Table 4.9  (§4.7)
Drive head-on at a wall at patrol speed.

| Trial | Trigger distance (cm) | Final stop distance (cm) | Hit wall? |
|---|---|---|---|
| 1 |  |  |  |
| 2 |  |  |  |
| 3 |  |  |  |

## 9. Teach-and-repeat patrol replay  → Table 4.10 / Fig 4.5  (§4.8)
Teach A→B, replay as patrol. Measure how far off the robot lands each loop.

| Loop | Endpoint error at B (cm) | Endpoint error at A (cm) |
|---|---|---|
| 1 |  |  |
| 2 |  |  |
| 3 |  |  |
| 4 |  |  |

- Which way does it drift over loops? ____________________

## 10. Power & endurance  → Table 4.11  (§4.9)
Read pack current (INA226 or inline meter) in each state; time a full charge.

| Condition | Mean current (A) |
|---|---|
| Idle (motors stopped, Wi-Fi on) |  |
| Driving straight |  |
| Spin turn |  |
| Run time on full charge (min) |  |

- Battery capacity from the cell label (to cross-check endurance): ______ mAh / Ah

---

## Also collect for figures / INSERT markers
- [ ] Photo: Fig 3.1 bare wheeled chassis (wheels + casters visible)
- [ ] Photo: Fig 3.21 / 3.22 / 3.23 finished robot (top / front / side)
- [ ] Chassis dimensions + total aluminium profile length
- [ ] Number of BTS7960 modules lost + their combined cost
- [ ] Total project cost (naira)
- [ ] Any serial logs / app screenshots worth using as figures

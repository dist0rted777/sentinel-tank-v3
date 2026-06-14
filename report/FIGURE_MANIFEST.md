# Figure & Image Manifest — Sentinel Tank V3.0 Report

All 23 figures in the report live in **Chapter 3 (Materials and Method)**.
Chapters 1 and 2 contain **no figures**. Each entry below tells you the figure
number, exactly where it sits in the report, what the image must show, and how to
obtain it. Captions go **below** the figure; add the bracketed source in
parentheses after the caption (guideline §Caption Format).

Acquisition legend:
- **PHOTO (yours)** — you must photograph your actual built robot/part.
- **PRODUCT IMG** — find a clean product/datasheet image online (cite the vendor/datasheet).
- **DIAGRAM** — you must draw it (draw.io, Visio, PowerPoint, or Lucidchart).
- **EXPORT** — already exists in the repo; just export it to PNG/PDF and drop it in.

---

## A. Photographs you must take of YOUR actual build (4)

| Fig | Location (§) | What to capture | Source line currently says |
|---|---|---|---|
| 3.1 | 3.1.1 Materials | The bare wheeled chassis with the two rear drive wheels and front gate-roller casters visible (before electronics mounted) | `[SOURCE NEEDED]` → write "(Author's photograph)" |
| 3.21 | 3.2.6 Assembled System | Top view of finished robot — controller, IMU, power monitor visible | `[SOURCE NEEDED]` → "(Author's photograph)" |
| 3.22 | 3.2.6 Assembled System | Front view — the forward-facing US-100 sonar | `[SOURCE NEEDED]` → "(Author's photograph)" |
| 3.23 | 3.2.6 Assembled System | Side view — wheels and motor drivers | `[SOURCE NEEDED]` → "(Author's photograph)" |

## B. Component / material images to supply yourself (13)

You will source these yourself and drop them into **`report/figures/`**. Because you
physically own the exact modules, a quick photo of your own part is the most accurate
option and avoids any licensing doubt; a clean vendor/datasheet image is the fallback.
Cite whichever you use in the caption.

Suggested filenames keep the figure order obvious (use any extension you like):

| Fig | Location (§) | Item to show | Suggested filename |
|---|---|---|---|
| 3.2 | 3.1.1 Materials | Two 12 V batteries wired in series (→ 24 V) | `3.02_battery_12v` |
| 3.3 | 3.1.1 Materials | Connecting wires / jumper leads | `3.03_jumper_wires` |
| 3.4 | 3.1.1 Materials | Solderless prototyping breadboard | `3.04_breadboard` |
| 3.5 | 3.1.1 Materials | Mounting hardware — standoffs, screws, brackets | `3.05_standoffs` |
| 3.6 | 3.1.2 Components | ESP32-S3 development board | `3.06_esp32s3` |
| 3.7 | 3.1.2 Components | BNO055 IMU breakout board | `3.07_bno055` |
| 3.8 | 3.1.2 Components | INA226 power-monitor module | `3.08_ina226` |
| 3.9 | 3.1.2 Components | US-100 ultrasonic sonar module | `3.09_us100_sonar` |
| 3.10 | 3.1.2 Components | A3144 Hall-effect sensor | `3.10_a3144_hall` |
| 3.11 | 3.1.2 Components | BTS7960 dual H-bridge motor driver | `3.11_bts7960` |
| 3.12 | 3.1.2 Components | XL4015 step-down (buck) converter module | `3.12_xl4015_buck` |
| 3.13 | 3.1.2 Components | DC gear motor | `3.13_dc_gear_motor` |
| 3.14 | 3.1.2 Components | Android smartphone running the Sentinel Command Center app | `3.14_android_phone` |

## C. Diagrams you must draw (5)

Draw these in draw.io / Visio / PowerPoint and export to PNG. The report text
already describes each box-and-arrow flow precisely — follow the placeholder
description in the matching section.

| Fig | Location (§) | Diagram to build | Caption source |
|---|---|---|---|
| 3.15 | 3.2.1 Process Flowchart | Vertical flowchart: Component Sourcing → System Design → Firmware Dev → App Dev → Integration → Testing & Validation, with a feedback arrow from Testing back to Design/Firmware | `[SOURCE NEEDED]` → "(Author's design)" |
| 3.16 | 3.2.2 System Architecture | Two-device block diagram: Android app (PathPlanningScreen, ConnectionViewModel, Waypoint model) ↔ "Wi-Fi AP + UDP 4210" ↔ ESP32-S3 (UDP parser, motor controller, IMU, encoders, sonar, patrol engine, turn controller) | Already cited "(adapted from the project teach-and-repeat analysis)" — basis is the mermaid diagram in `teach_and_repeat_analysis.md` |
| 3.17 | 3.2.3 Control Algorithm | Flowchart of the cooperative `loop()`: Parse UDP → Heartbeat(1000ms) → Sonar(150ms) → IMU(100ms) → Motor jog + 250ms watchdog → Turn SM → Linear-node executor → HUD drive + 250ms dead-man → Odometry broadcast → loop | `[SOURCE NEEDED]` → "(Author's design)" |
| 3.18 | 3.2.3 Control Algorithm | Flowchart of the IMU spin-turn controller: compute target heading → spin 40% PWM → |error|≤2°? → held ≥100ms? → stop + TURN_DONE (with watchdog branch) | `[SOURCE NEEDED]` → "(Author's design)" |
| 3.19 | 3.2.3 Control Algorithm | Flowchart of the linear-node drive: lock heading + reset encoders → drive base PWM → offset = K_P×error → apply ±offset to L/R → right ticks ≥ target? → stop + NODE_COMPLETE (with watchdog branch) | `[SOURCE NEEDED]` → "(Author's design)" |

## D. Existing asset — just copy (1)

| Fig | Location (§) | Asset | Action |
|---|---|---|---|
| 3.20 | 3.2.4 Circuit/Schematic | Project circuit schematic | **Already exists** as `Schematic_New-Project_2026-06-10.png` in the repo root (already a PNG). Copy it into `report/figures/` / insert directly into the document. Caption already cites the schematic file. |

---

## Summary counts

- **Total figures:** 23 (all in Chapter 3)
- **Photos of your build:** 4 (Fig 3.1, 3.21, 3.22, 3.23) — only you can supply these
- **Component/material images:** 13 (Fig 3.2–3.14) — you will supply these into `report/figures/`
- **Diagrams to draw:** 5 (Fig 3.15–3.19)
- **Ready to copy:** 1 (Fig 3.20 — schematic PNG already in repo)

> The `report/figures/` folder is empty and ready for you to drop your own images in.

> When you replace a placeholder, remember: image must not exceed page margins,
> caption sits **below** the figure, and the source goes in parentheses after the
> caption title (e.g. `Figure 3.6  ESP32-S3 development board (Espressif datasheet)`).

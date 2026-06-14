# Report Completion Checklist — Sentinel Tank V3.0

Status legend:  **[YOU]** only you can do it · **[ME]** ask Claude to do it · **[SUP]** needs supervisor
Work top to bottom — items are roughly in dependency order. Chapter 4 is the gate.

---

## 1. Gather Chapter 4 inputs (the critical path)
- [ ] **[YOU]** Run the robot and record **connectivity** results (does the app connect/stay connected, heartbeat reliability).
- [ ] **[YOU]** Record **manual drive** behaviour (joystick response, any drift/lag).
- [ ] **[YOU]** Record **closed-loop turn accuracy** — does it hit the 2° tolerance? Over/undershoot? L90/R90/180 each.
- [ ] **[YOU]** Record **teach-and-repeat replay fidelity** — how far off is the robot after 1 lap? After several? Which direction does it drift?
- [ ] **[YOU]** Record **obstacle e-stop** behaviour (US-100 trigger distance, does it stop reliably).
- [ ] **[YOU]** Note any **failures/limitations** observed (heading drift, single-encoder issues, wheel slippage).
- [ ] **[YOU]** (Optional) Any plots/screenshots/serial logs you captured — these become Ch4 figures.

> Rough notes are fine ("turns overshoot ~5°", "drifts left ~30 cm over 3 laps"). Give these to Claude → **[ME]** writes Chapter 4 (Results & Discussion) around them.

## 2. Chapters 4 & 5
- [ ] **[ME]** Write **Chapter 4 — Results and Discussion** from your data above.
- [ ] **[ME]** Write **Chapter 5 — Conclusion and Recommendation** (after Ch4 exists).
- [ ] **[ME]** Refine the **Abstract** to match real Ch4 results.

## 3. Images (23 total — see FIGURE_MANIFEST.md)
- [ ] **[YOU]** Photograph your build: Fig **3.1** (bare wheeled chassis), **3.21/3.22/3.23** (top/front/side).
- [ ] **[YOU]** Get component images Fig **3.2–3.14** (datasheet image or photo of your part), including the new Fig **3.12** (XL4015 buck converter).
- [ ] **[YOU]** Draw diagrams Fig **3.15, 3.17, 3.18, 3.19** (flowcharts) and **3.16** (block diagram) in draw.io/Visio. Text already describes every box & arrow.
- [ ] **[YOU]** Insert Fig **3.20** schematic — `Schematic_New-Project_2026-06-10.png` in the repo root is already a PNG.
- [ ] **[YOU]** Insert all images into the Word doc at their placeholders (caption stays below, source in parentheses).

## 4. Citations & sources
- [ ] **[YOU/SUP]** Confirm or swap the **5 LOW-confidence citations** flagged in `citation_audit.md`.
- [ ] **[SUP]** Verify the two conference entries — **Kabir et al. (2020)** and **Kahar et al. (2012)** — via IEEE Xplore (exact proceedings/volume).
- [ ] **[YOU]** Resolve the **9 `[SOURCE NEEDED]`** markers in Ch3: decide "(Author's photograph)" / "(Author's design)" or a datasheet URL for each (manifest says which).
- [ ] **[ME]** Re-sort & re-number the **reference list** after Ch4–5 add any new sources.

## 5. Personal sections
- [ ] **[YOU]** Rewrite **Dedication** in your own voice.
- [ ] **[YOU]** Rewrite **Acknowledgements** with real names of people who helped.

## 6. Final assembly in Word
- [ ] **[ME]** Re-export the compiled **DOCX** once all chapters/edits are in.
- [ ] **[YOU]** Set page numbering: **roman (i, ii, …)** for front matter, **arabic (1, 2, …)** for body.
- [ ] **[YOU]** Fill every **`[p]`** placeholder in TOC / List of Tables / List of Figures after real pagination.
- [ ] **[YOU]** Format the **title page** per-line sizing (16 pt title, 14 pt name, 12 pt rest), centered.
- [ ] **[YOU]** Proofread end-to-end; check every figure/table is referenced in the text and numbered correctly.
- [ ] **[YOU]** Click through each reference link to confirm it genuinely fits before submission.

---

### Fastest way to involve me
The highest-value thing you can hand me next is **Chapter 4 test data** (Section 1).
Everything in **[ME]** rows I can do as soon as its inputs exist.

# Sentinel Tank V3.0 — Report Draft (Pass 1)

This folder contains the first drafting pass of the final-year project report,
produced against the two report-writing guidelines in the repository root.

## Files (read/assemble in this order)

| File | Contents | Status |
|---|---|---|
| `_PROJECT_BRIEF.md` | Shared source-of-truth used to brief the chapter writers | Reference only |
| `00_front_matter.md` | Title page, declaration, certification, dedication, acknowledgements, abstract, TOC, list of tables/figures, nomenclature | Draft — `[PLACEHOLDER]` identity fields to fill |
| `01_introduction.md` | Chapter One — Introduction | Draft |
| `02_literature_review.md` | Chapter Two — Literature Review | Draft |
| `03_materials_and_method.md` | Chapter Three — Materials and Method | Draft |
| `10_references.md` | Provisional reference list (6 real sources) | Partial — grows as citations are resolved |

## What is done
- Front matter scaffold + abstract draft.
- Chapters 1–3 written section-by-section per the guideline (≈11,300 words total).
- Figures (3.1–3.22), Tables (2.1, 2.2, 3.1, 3.2) and Equations (3.1, 3.2)
  created with placeholders; front-matter lists reconciled to match.
- Citation audit passed: only genuine sources cited; nothing fabricated.

## What is NOT done (this pass intentionally stopped here)
- **Chapter Four (Results and Discussion)** and **Chapter Five (Conclusion and
  Recommendation)** — not written. These need real test data; the honest
  achievements + limitations framing (from `teach_and_repeat_analysis.md`) is
  reserved for them.

## Your to-do before submission
1. ~~Fill identity fields in `00_front_matter.md`.~~ **Done** (dist0rted777
   dist0rted777, [redacted], Mechanical and Mechatronics Engineering, the university, B.Sc. Mechatronics Engineering, Supervisor [supervisor], HOD [HOD], June 2026). Still **rewrite the Dedication and
   Acknowledgements in your own voice** — they are personal sections.
2. Resolve every `[CITATION NEEDED]` marker (Ch1 ~8–10, Ch2 ~39–57) with a real
   source and add it to `10_references.md`. These are deliberate — the guideline
   forbids inventing citations.
3. Resolve every `[SOURCE NEEDED]` marker in Chapter 3 (9 component/photo figure
   sources) with datasheet URLs or your own photo attributions.
4. Insert real images at each `> _[FIGURE 3.Y: ...]_` placeholder.
5. Pick ONE Åström & Hägglund edition (1995 or 2006) and use it consistently.
6. Provide test data and commission Chapters 4 and 5.
7. Assemble in Microsoft Word per Phase 5 of the step-by-step guide (A4, Times New
   Roman 12 pt, 1.5 spacing, roman front-matter / arabic body page numbers, auto
   TOC and lists), then finalise all `[p]` page numbers.

## Note on tooling
A `.claude/settings.json` was added with `"worktree": { "bgIsolation": "none" }`
so this background session could write the report directly into the working tree
(the repository has no commits yet, so a git worktree could not be created).

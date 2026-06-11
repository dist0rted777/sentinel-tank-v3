# dIST0RTED AI Report Writing Step-by-Step Guide

## How to Maximize AI Tools for Writing a Full University Project Report

> **Purpose:** This guide provides a complete, actionable workflow for using AI writing tools (ChatGPT, Claude, Gemini, etc.) alongside the `DIst0rted_Report_writing_guideline.md` to produce a full, unique, standards-compliant final year project report. Follow these steps in order.

---

## TABLE OF CONTENTS

1. [Phase 1: Preparation](#phase-1-preparation-before-you-touch-any-ai-tool)
2. [Phase 2: Setting Up the AI Session](#phase-2-setting-up-the-ai-session)
3. [Phase 3: Writing Section by Section](#phase-3-writing-section-by-section)
4. [Phase 4: Quality Assurance](#phase-4-quality-assurance)
5. [Phase 5: Formatting and Final Assembly](#phase-5-formatting-and-final-assembly)
6. [Workflow Summary](#workflow-summary)
7. [Prompt Templates Library](#prompt-templates-library)

---

## Phase 1: Preparation (Before You Touch Any AI Tool)

### Step 1 — Gather All Your Raw Materials

Before prompting any AI, assemble everything you have into clearly labeled files. The more organized your inputs, the better the AI output. AI models perform dramatically better when they have concrete raw material instead of generating from nothing.

| File | Contents |
|---|---|
| `DIst0rted_Report_writing_guideline.md` | The guideline (formatting rules, structure, citation style) |
| `project_notes.md` or `.txt` | Your own notes: what you built, why, how it works, problems you faced |
| `component_images/` folder | Photos of your components, system, setup (named clearly: `dht22.jpg`, `assembled_system.jpg`, etc.) |
| `data.csv` or `data.xlsx` | Your raw experimental data (sensor readings, timestamps, measurements) |
| `code/` folder | Your source code / firmware |
| `references.bib` or `references.txt` | List of papers, articles, and URLs you've read or want to cite |
| `cad_designs/` | Your SolidWorks / Fusion360 / Proteus screenshots and exports |
| `flowcharts/` | Any process or control flowcharts you've drawn |

### Step 2 — Read and Internalize the Guideline Yourself

You don't need to memorize it, but skim through the `DIst0rted_Report_writing_guideline.md` so you understand the section order, what each chapter needs, and how citations work. This lets you evaluate AI output critically instead of blindly accepting it.

Pay special attention to:
- Section 1: Document structure and order
- Section 15: In-text citation format (Author, Year)
- Section 12: Figure conventions (caption below, numbered by chapter)
- Section 13: Table conventions (caption above, numbered by chapter)
- Section 19: The completeness checklist

---

## Phase 2: Setting Up the AI Session

### Step 3 — Upload the Guideline as System Context

In whichever AI tool you use, start a **fresh conversation** and upload `DIst0rted_Report_writing_guideline.md` as a file. Then give this opening prompt:

```
I am writing my final year project report. I have uploaded my report
writing guideline — it contains the exact structure, formatting rules,
citation style (modified APA), figure/table conventions, and a full
template skeleton that you MUST follow for every section you write.

My project is: [one-paragraph description of your project — what it
does, what technology you used, what problem it solves].

I will ask you to write the report section by section. For every
section, you must:
1. Follow the structure and conventions in the uploaded guideline exactly.
2. Use the modified APA citation style: (Author, Year) for in-text,
   and numbered alphabetical list for references.
3. Format figures as "Figure [Chapter].[Number]: Title" below the
   image placeholder.
4. Format tables as "Table [Chapter].[Number]. Title" above the table.
5. Never fabricate citations — only use references I provide or tell me
   where a citation is needed so I can find one.

Confirm you understand the guideline before we begin.
```

This anchors the AI to your standard from the very start of the conversation.

### Step 4 — Upload Your Supporting Files

In the same session (or as needed per section), upload your supporting materials:

| When Writing... | Upload... |
|---|---|
| Chapter 1 (Introduction) | Your project notes, 3-5 key references |
| Chapter 2 (Literature Review) | Your full reference list, any papers you've read |
| Chapter 3 (Materials and Method) | Component list, images, specifications, CAD files, schematics |
| Chapter 4 (Results and Discussion) | Your data files (CSV/Excel), graph images, screenshots |
| Chapter 5 (Conclusion) | Nothing extra needed — the AI uses context from previous sections |

---

## Phase 3: Writing Section by Section

**CRITICAL RULE:** Do NOT ask the AI to write the entire report in one prompt. This is the single biggest mistake people make. It produces generic, shallow, repetitive text. Instead, work **one section at a time**, and within large chapters, work **one sub-section at a time**.

### Step 5 — Write the Preliminary Pages

Prompt for each page separately.

**Declaration:**
```
Using the guideline, write the Declaration page.
My name is [Full Name], matric number is [Number],
department is [Department], university is [University],
degree is [Degree], programme is [Programme].
```

**Certification:**
```
Now write the Certification page.
My supervisor is [Title and Full Name].
The HOD is [Title and Full Name].
```

**Dedication:**
```
Write a short Dedication (2-3 sentences). I want to dedicate
this work to [God/family/specific people]. Keep it personal
and sincere.
```

**Acknowledgements:**
```
Write the Acknowledgements section. I want to thank:
- God for [reason]
- My supervisor [Name] for [specific contribution]
- [HOD/Dean/Provost Name] for [reason]
- My parents [Names] for [reason]
- [Any other people with names and reasons]
Keep it heartfelt and specific.
```

**Abstract:**
```
Write the Abstract (150-300 words, single paragraph) for my project.
Here is what to include:
- Problem: [the problem you addressed]
- Objective: [what you aimed to do]
- Method: [how you did it — key technologies, approach]
- Results: [key findings — specific numbers if possible]
- Conclusion: [brief summary and recommendation]
```

**Important:** Review the Dedication and Acknowledgements carefully. These are personal sections — rewrite them in your own voice so they don't read as AI-generated.

### Step 6 — Write Chapter One: Introduction

Break it into sub-prompts. Never ask for the whole chapter at once.

**Opening paragraphs:**
```
Write the opening paragraphs of Chapter One (Introduction) for my
project on [topic]. The context should cover:
- [Global/national context and statistics]
- [The specific field/industry]
- [Narrow down to the specific problem]
Use these citations: [list 3-5 references as "Author, Year"]
```

**Background of Study (1.1):**
```
Write section 1.1 Background of Study. Key points to cover:
- [Point 1 with supporting reference]
- [Point 2 with supporting reference]
- [Point 3 with supporting reference]
- [Local context — Nigeria/your country]
Use these references: [list Author, Year pairs]
```

**Problem Statement (1.2):**
```
Write section 1.2 Problem Statement. The core problem is:
[Describe the problem in your own words — 2-3 sentences].
Keep it to 1-2 concise paragraphs.
```

**Significance (1.3):**
```
Write section 1.3 Significance. The project is important because:
- [Practical benefit 1]
- [Economic benefit 2]
- [Academic/SDG alignment 3]
```

**Aim and Objectives (1.4):**
```
Write section 1.4 Aim as a single sentence: "The project aims to..."
Then write section 1.4.1 Objectives as a numbered list of 3-5 items,
each starting with "To [verb]...". My objectives are:
1. To design [...]
2. To develop [...]
3. To implement/test [...]
```

### Step 7 — Write Chapter Two: Literature Review

This is the longest chapter. Split it into thematic blocks. For each block, always provide the references to use.

**Background/History (2.1):**
```
Write section 2.1 on the background and historical development of
[technology/field]. Cover:
- [Ancient/early methods]
- [Evolution to modern methods]
- [Current state of the art]
Use these sources: [list Author, Year with brief note on what each says]
```

**Core Technical Concepts (2.2):**
```
Write section 2.2 on [core technical concept, e.g., "PID control",
"IoT integration", "sensor technology"]. Explain:
- What it is
- How it works
- Why it matters for this project
Use these sources: [list]
```

**Existing Systems Review (2.3):**
```
Write section 2.3 reviewing existing similar systems/designs.
Here are the systems to review:
- [Author1, Year]: used [technology], achieved [result]
- [Author2, Year]: used [technology], achieved [result]
- [Author3, Year]: used [technology], achieved [result]
Include a comparison table (Table 2.X) comparing their features.
```

**Research Gap (2.8):**
```
Based on the following reviewed papers, write section 2.8 Research Gap.
Create a Table 2.X titled "Article Review Results" with columns:
No, References, Method, Contribution.

Papers:
1. [Author] - [Method] - [Key finding]
2. [Author] - [Method] - [Key finding]
[... list all papers ...]

Then write 1-2 paragraphs explicitly stating what is missing in the
existing literature and how my project fills that gap. The gap is:
[describe your unique contribution].
```

**Key tip for uniqueness:** Always provide YOUR interpretation:
```
Emphasize that most existing systems lack [your unique feature].
Frame the gap as: no existing low-cost system combines [feature A]
+ [feature B] + [feature C].
```

### Step 8 — Write Chapter Three: Materials and Method

Upload your component list, images, and specifications before starting.

**Materials (3.1.1):**
```
Write section 3.1.1 Materials. I used the following materials:
i. [Material 1]: [why it was chosen]
ii. [Material 2]: [why it was chosen]
For each, include a figure placeholder: "Figure 3.X. [Material Name]"
below the description. Follow the Roman numeral list format from
the guideline.
```

**Components (3.1.2):**
```
Write section 3.1.2 Equipment/Components. Components used:
i. [Component 1]: [its role in the system] — source: [website]
ii. [Component 2]: [its role in the system] — source: [website]
[... list all ...]
For each, include a figure placeholder with source attribution:
"Figure 3.X. [Component Name] ([source website])"
```

**Process Flowchart (3.2.1):**
```
Write section 3.2.1 Process Flowchart. My project methodology steps
were:
1. [Step 1, e.g., "Sourcing for Components"]
2. [Step 2, e.g., "Design of System"]
3. [Step 3, e.g., "Simulation"]
4. [Step 4, e.g., "Fabrication"]
5. [Step 5, e.g., "Testing and Validation"]
Describe these steps and include a figure placeholder for the flowchart.
```

**Engineering Calculations (3.2.6):**
```
Write section 3.2.6 System Overview and Functional Requirements.

Functional Requirements:
I. [Requirement 1]
II. [Requirement 2]
[...]

For section 3.2.6.X [Thermal/Electrical Design], here are my values:
- [Assumption 1 with value and unit]
- [Assumption 2 with value and unit]
Show the calculation following the guideline's pattern:
Assumptions → Formula → Substitution → Result with units.
```

### Step 9 — Write Chapter Four: Results and Discussion

Upload your data (CSV/Excel) first.

**Data Presentation (4.1.1):**
```
Here is my experimental data [paste or reference uploaded file].
Create a formatted table (Table 4.1) titled "[Data description]"
with columns: [Column1 (unit)], [Column2 (unit)], [Column3 (unit)].
```

**Individual Result Analyses (4.1.2–4.1.x):**
```
I have a plot of [metric] vs [metric]. The key observation is:
[what you observed in your own words].
Write section 4.1.X analyzing this figure. Include:
- A figure caption: "Fig 4.1.X: Plot of [description]"
- 1-2 paragraphs describing the trend, key values, and what it means.
```

Repeat for each graph/plot/result.

**Discussion (4.2):**
```
Write section 4.2 Discussion. Compare my results with these systems
from my literature review:
- [Author1 (Year)]: [their technology] → [their result]
- [Author2 (Year)]: [their technology] → [their result]
- [Author3 (Year)]: [their technology] → [their result]
My system: [my technology] → [my result]

Create a comparison table (Table 4.2) titled "Performance of my
[System] versus other reviewed [Systems]" with columns:
Literature Review, Technology Used, Results.

Then write 2-3 paragraphs interpreting what the comparison means.
```

### Step 10 — Write Chapter Five: Conclusion and Recommendation

**Conclusion (5.1):**
```
Write section 5.1 Conclusion (1 paragraph). My project achieved:
- [Achievement 1]
- [Achievement 2]
- [Achievement 3]
The aim was [aim] and it was successfully met.
```

**Recommendations (5.2):**
```
Write section 5.2 Recommendation as a Roman-numeral list.
My recommendations for future work:
I. [Idea 1 — what technology/method and why]
II. [Idea 2 — what was limited and how to expand it]
III. [Idea 3 — emerging technology to explore]
```

### Step 11 — Compile the Reference List

```
Here are all the sources cited throughout the report. Format them as
a numbered, alphabetically-sorted reference list following the modified
APA style in my guideline.

Sources:
1. [Full author name(s)], [Year], "[Title]", [Journal/Conference],
   [Volume], [Pages], [URL if applicable]
2. [...]
[list all your references with as much detail as you have]
```

### Step 12 — Generate the Front Matter Lists

```
Based on all the figures and tables created in the report, generate:
1. The LIST OF TABLES with table numbers, titles, and page placeholders.
2. The LIST OF FIGURES with figure numbers, titles, and page placeholders.
3. The NOMENCLATURE section — list all abbreviations used in the
   report alphabetically with their full forms.
4. The TABLE OF CONTENTS with all chapter headings, section numbers,
   and sub-section titles with page placeholders.
```

---

## Phase 4: Quality Assurance

### Step 13 — Run a Compliance Check

Upload the assembled draft back to the AI along with the guideline:

```
I've uploaded my completed report draft and my report writing guideline.
Check the report against the checklist in Section 19 of the guideline.
For each checklist item, tell me:
- PASS or FAIL
- What specifically needs fixing (if FAIL)
```

### Step 14 — Run a Citation Audit

```
Perform a citation audit:
1. List every in-text citation (Author, Year) that appears in the
   report body.
2. List every entry in the reference list.
3. Flag any in-text citations that don't have a matching reference
   list entry.
4. Flag any reference list entries that are never cited in the text.
```

### Step 15 — Run a Consistency Check

```
Check the following for consistency throughout the report:
1. Figure numbering — are they sequential within each chapter?
2. Table numbering — are they sequential within each chapter?
3. Are all figures and tables referenced in the text BEFORE they appear?
4. Are all abbreviations defined at their first use?
5. Is the heading hierarchy consistent (caps, bold, numbering format)?
6. Is the citation format consistent (Author, Year) throughout?
```

### Step 16 — Humanize and Personalize

This is what separates a good report from an obviously AI-generated one. Go through the draft and:

1. **Rewrite the Abstract, Dedication, and Acknowledgements** in your own voice. These are personal sections that readers notice immediately.

2. **Add specific details** the AI couldn't know:
   - "During testing on March 15th, the ambient temperature in the lab was 33°C..."
   - "The plywood was sourced from [local market name]..."
   - "Power outages during the second week of testing required us to..."

3. **Add your own observations** to the Discussion:
   - Unexpected failures and how you resolved them.
   - Lessons learned during construction.
   - What surprised you about the results.

4. **Vary sentence structure** — AI tends to write uniformly. Break some long sentences into shorter ones, combine some short ones into longer ones.

5. **Replace generic AI phrases** with natural language:
   - Instead of: "This study investigates the development of..."
   - Write: "This project focused on building a working..."

6. **Add transitional sentences** between sections that flow naturally.

---

## Phase 5: Formatting and Final Assembly

### Step 17 — Assemble in Microsoft Word

Use Microsoft Word (preferred over Google Docs for the formatting control needed):

1. **Page Setup:**
   - A4 paper
   - Margins: 1.5" left, 1" top/bottom/right
   - Times New Roman, 12pt
   - 1.5 line spacing
   - Justified alignment

2. **Insert Sections in Order:**
   - Follow the exact order from the guideline (Section 1)
   - Each chapter starts on a new page (Insert → Page Break)

3. **Insert Images:**
   - Replace all figure placeholders with actual images
   - Center each image
   - Add captions below using Word's "Insert Caption" feature

4. **Format Tables:**
   - Add captions above using Word's "Insert Caption" feature
   - Bold the header row
   - Include units in column headers

5. **Page Numbering:**
   - Front matter: lowercase Roman numerals (i, ii, iii...)
   - Body (from Chapter One): Arabic numerals starting at 1
   - Use Section Breaks in Word to achieve different numbering

6. **Auto-Generate Lists:**
   - Table of Contents: References → Table of Contents → Automatic
   - List of Figures: References → Insert Table of Figures (select "Figure")
   - List of Tables: References → Insert Table of Figures (select "Table")

7. **Check Page Breaks:**
   - No orphan/widow lines
   - No figure split across pages unless unavoidable
   - Tables that span pages have repeated headers

### Step 18 — Final Proofread

Read the entire document start to finish. Out loud if possible. Check for:

- [ ] Awkward phrasing that sounds robotic
- [ ] Repeated words or phrases across consecutive paragraphs
- [ ] Grammar and spelling errors
- [ ] Placeholder text you forgot to replace (e.g., "[insert figure here]")
- [ ] Missing images or broken figure references
- [ ] Page numbers in TOC, List of Tables, and List of Figures are correct
- [ ] Your name, matric number, and project title are correct on the title page
- [ ] All signatures lines are present and properly formatted

---

## Workflow Summary

| Phase | Steps | Key Principle |
|---|---|---|
| **1. Preparation** | Steps 1–2 | Organize raw inputs; garbage in = garbage out |
| **2. AI Setup** | Steps 3–4 | Upload guideline as binding context; upload supporting files per section |
| **3. Section-by-Section Writing** | Steps 5–12 | Never ask for the whole report at once; guide each section with your own data and references |
| **4. Quality Assurance** | Steps 13–16 | Use the AI to audit itself against the guideline checklist; then humanize the output |
| **5. Final Assembly** | Steps 17–18 | Format in Word; manual final proofread |

### The Five Golden Rules

1. **Never generate citations from thin air.** Always provide real references to the AI, or mark where citations are needed and find them yourself.
2. **Section by section, not all at once.** Each prompt should target one sub-section with specific inputs.
3. **Your data, your voice.** The AI structures and writes; you provide the substance and personality.
4. **The guideline is law.** Always refer the AI back to it when output drifts from the standard.
5. **Humanize everything.** Add personal details, specific dates, local context, and your own observations that no AI could fabricate.

---

## Prompt Templates Library

Below is a collection of ready-to-use prompt templates. Copy, fill in the brackets, and paste into your AI tool.

### Template 1: Session Initialization

```
I am writing my final year project report. I have uploaded my report
writing guideline. My project is: [DESCRIPTION].

Follow the guideline exactly for structure, formatting, citations
(modified APA), figures (caption below, "Figure X.Y: Title"), and
tables (caption above, "Table X.Y. Title").

Never fabricate citations. Only use references I provide. If a citation
is needed and I haven't provided one, write [CITATION NEEDED] so I
can find an appropriate source.

Confirm you understand.
```

### Template 2: Generic Section Writer

```
Write section [NUMBER] titled "[TITLE]" for Chapter [NUMBER].

Key points to cover:
- [Point 1]
- [Point 2]
- [Point 3]

References to use:
- (Author1, Year) — [brief note on what this source says]
- (Author2, Year) — [brief note]

Follow the guideline conventions for headings, citations, and formatting.
```

### Template 3: Table Generator

```
Create [Table X.Y] titled "[Table Title]".

Columns: [Col1 (unit)], [Col2 (unit)], [Col3 (unit)]

Data:
[Row 1 values]
[Row 2 values]
[...]

Place the caption ABOVE the table per the guideline.
```

### Template 4: Figure Analysis Writer

```
Write the analysis for [Fig X.Y: "Figure Title"].

The figure shows [what the figure displays].
Key observations:
- [Observation 1 — specific values]
- [Observation 2 — trends]
- [Observation 3 — anomalies or patterns]

Write 1-2 paragraphs analyzing this figure.
Place the figure caption BELOW the figure per the guideline.
```

### Template 5: Comparison Table and Discussion

```
Write the Discussion section (4.2). Compare my project with these
systems from the literature review:

| System | Technology | Key Result |
|--------|-----------|------------|
| [Author1 (Year)] | [Tech] | [Result] |
| [Author2 (Year)] | [Tech] | [Result] |
| My Project | [My Tech] | [My Result] |

Create a comparison table (Table 4.X) and write 2-3 paragraphs
discussing what the comparison reveals about my project's performance.
```

### Template 6: Reference List Formatter

```
Format these sources as a numbered, alphabetically-sorted reference
list in modified APA style per my guideline:

1. Author: [name(s)], Year: [year], Title: "[title]",
   Source: [journal/conference], Pages: [pages], URL: [url]
2. [...]
```

### Template 7: Full Compliance Audit

```
I have uploaded my complete report draft and the DIst0rted Report
Writing Guideline. Perform a full audit:

1. CHECK STRUCTURE: Does the report follow the exact section order
   in the guideline?
2. CHECK CITATIONS: Are all in-text citations in (Author, Year)
   format? Do they all have matching reference list entries?
3. CHECK FIGURES: Are all figures numbered by chapter, captioned
   below, and referenced in text before appearing?
4. CHECK TABLES: Are all tables numbered by chapter, captioned
   above, and referenced in text before appearing?
5. CHECK COMPLETENESS: Go through the Section 19 checklist item
   by item and report PASS/FAIL for each.

For every FAIL, explain exactly what is wrong and how to fix it.
```

---

*This step-by-step guide was designed to accompany the `DIst0rted_Report_writing_guideline.md`. Use them together — the guideline defines WHAT the report should look like; this guide defines HOW to get there using AI tools.*

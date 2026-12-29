# Functional Specification: Simple Android Workout Tracker

## 1. Core Goal & UX Principles
- **Purpose:** A fast, ad-free, subscription-free Android replacement for a gym notepad.
- **Zero Friction:** Opens directly to *today's workout* with last session's logged weights visible as reference.
- **Offline-First:** No login, no cloud dependency, no ads, no social feeds. Works reliably in gym basements with zero reception.

## 2. Built-in Split Templates
Users select a template on first launch (and can switch or edit splits later):
- **PPL (3-Day):** Push, Pull, Legs
- **PPL (6-Day):** Push A, Pull A, Legs A, Push B, Pull B, Legs B
- **Upper / Lower (4-Day):** Upper A, Lower A, Upper B, Lower B
- **UL + PPL (5-Day):** Upper, Lower, Push, Pull, Legs
- **Bro Split (5-Day):** Chest, Back, Shoulders, Arms, Legs
- **Full Body (3-Day):** Full Body A, Full Body B, Full Body C
- **Custom (1–7 Days):** Create and name custom workout days and assign tags.

## 3. Master Exercise Library & Smart Tagging
- **Pre-Seeded Master List:** ~100–150 common gym exercises (barbell, dumbbell, cable, machine, bodyweight).
- **Custom Exercises:** Users can add new exercises to the master list at any time.
- **Tag System:** Every exercise stores:
  - `primary_tag` (e.g., `chest`, `back`, `quads`, `hamstrings`, `shoulders`, `biceps`, `triceps`, `core`, `calves`)
  - `tags` list (movement patterns & muscles, e.g., `["push", "chest", "compound"]`)
  - `equipment` (optional: `barbell`, `dumbbell`, `machine`, `cable`, `bodyweight`)
- **Two-Tier Exercise Picker:** When tapping **"+ Add Exercise"** inside a workout day:
  1. **Recommended:** Shows exercises matching that day's tags that are *not* already added to the day.
  2. **All Others:** Searchable/collapsible section showing every other exercise in the master list.

## 4. Workout Logging Flow (Notepad Default + Optional Detail)
- **Default Notepad View:** Each row displays:
  `Exercise Name` | `Last Weight (ghost text)` | `Weight Input`
  - Single weight box per exercise (fast thumb entry).
  - Global `kg` / `lb` unit toggle in Settings.
- **Optional Expandable Sets & Reps:** Tapping an expand icon on an exercise row lets the user log individual sets (e.g., `Set 1: 20kg × 10`, `Set 2: 20kg × 8`) without forcing it.
- **Quick Notes:** Optional single-line note per exercise (e.g., *"seat height 4"*, *"slow eccentric"*).
- **Exercise History:** Tapping an exercise name shows past dates and logged weights in chronological order.

## 5. Data Ownership
- **Export / Import:** One-tap local backup to **JSON** or **CSV** so switching phones never loses workout history.

## 6. Release Notes (Version History)

### v1.0 (Initial Offline Release)
- **Built-in Split Templates & Custom Splits:** All 6 built-in templates plus custom 1–7 day split creation, editing, day management, and exercise reordering.
- **Master Library & Smart Tagging:** 132 pre-seeded exercises across 11 muscle tags and 5 equipment types, plus custom exercise creation with duplicate checking.
- **Two-Tier Exercise Picker:** `+ Add Exercise` modal separating **Recommended** (ranked by day tags) from searchable, collapsible **All Others**.
- **Fast Notepad Logging:** Opens directly to today's/next rotation day with last session's weight as ghost text, single weight input default, expandable optional sets/reps & quick notes, relative date stepper, and debounced auto-save.
- **History, Settings & Backup:** Tap an exercise name for chronological history, global `kg`/`lb` toggle, and local JSON + CSV export/import.

### v1.1 (Progress Tracking & Body Composition)
- **Progressive Overload Summary:** Top-bar trend button listing all recorded exercises by muscle category with sparklines, latest weight, and delta. Tapping any exercise opens a stock-market-style line chart with touch-to-scrub tooltips, dynamic zoom ranges (`1M`, `3M`, `6M`, `1Y`, `ALL`), and metric toggles (**Top Weight**, **Est. 1RM** via Epley formula, and **Volume**).
- **Personal Stats & Body Composition (in Settings):** One-time profile setup (height, tape unit `cm`/`in`, formula sex), dated check-ins, **auto BMI** (+ category), **US Navy Body Fat %** estimate & lean mass, flexed-vs-relaxed measurement guides for every tape field, and trend charts reusing the same line chart component.
- **Backup v2:** JSON export/import now includes profile settings and body measurements while remaining backward-compatible with v1 backups.

### Planned / Future Releases
- **v1.2 (Gym UX Polish):** Pinned setup notes per exercise, subtle PR badge on notepad rows, edit/delete actions inside Exercise History, inline rest timer pill.
- **v1.3 (Power-User Tools):** Month dot-calendar for past sessions, barbell plate calculator, warm-up set reference popover, dedicated Body Stats CSV export.
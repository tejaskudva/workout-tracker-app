# Technical Architecture Plan: Simple Android Workout Tracker

## 1. Tech Stack (Standalone Native Android)
- **Language:** Kotlin
- **UI Framework:** Jetpack Compose (Material 3)
- **Local Database:** Room (SQLite abstraction)
- **Architecture Pattern:** MVVM (`UI` → `ViewModel` → `Repository` → `Room DAO`)
- **Build System:** Gradle (Kotlin DSL), runnable via CLI (`./gradlew`) from VS Code / Google Antigravity
- **Hosting / Backend:** None. 100% standalone `.apk` sideloaded onto the Android device.

## 2. Database Schema (Room / SQLite)
- **`splits`**
  - `id` (PK, Long)
  - `name` (String)
  - `is_active` (Boolean)
  - `is_custom` (Boolean)
- **`split_days`**
  - `id` (PK, Long)
  - `split_id` (FK → `splits.id`)
  - `name` (String, e.g., "Push Day")
  - `day_order` (Int)
  - `matching_tags_json` (String, e.g., `["push","chest","triceps","shoulders"]`)
- **`exercises`**
  - `id` (PK, Long)
  - `name` (String, unique)
  - `primary_tag` (String)
  - `tags_json` (String)
  - `equipment` (String, nullable)
  - `is_custom` (Boolean)
- **`split_day_exercises`**
  - `id` (PK, Long)
  - `split_day_id` (FK → `split_days.id`)
  - `exercise_id` (FK → `exercises.id`)
  - `sort_order` (Int)
- **`workout_sessions`**
  - `id` (PK, Long)
  - `split_day_id` (FK → `split_days.id`)
  - `date` (String ISO `YYYY-MM-DD`)
  - `notes` (String, nullable)
- **`workout_entries`**
  - `id` (PK, Long)
  - `session_id` (FK → `workout_sessions.id`)
  - `exercise_id` (FK → `exercises.id`)
  - `weight` (Double)
  - `unit` (String: `"kg"` or `"lb"`)
  - `sets_json` (String, nullable — e.g., `[{"weight":20,"reps":10}]`)
  - `notes` (String, nullable)

## 3. Seed Data
- Pre-populate `exercises` (~100–150 items with tags) and default `splits`/`split_days` on first app launch via a Room `DatabaseCallback` reading bundled JSON files in `app/src/main/assets/`.

## 4. Phased Implementation Plan (For Google Antigravity)
- **Phase 1: Project Scaffold & Database** — Create Kotlin/Compose project with Gradle CLI support, Room entities/DAOs, and JSON seed loader for splits & master exercises.
- **Phase 2: Split Selector & Two-Tier Exercise Picker** — Build split selection screen, day management, and `+ Add Exercise` modal (`Recommended` vs `All Others` + create custom exercise).
- **Phase 3: Fast Notepad Logging Screen** — Build daily workout view showing last session's weights, single weight input default, expandable optional sets/reps, and instant auto-save.
- **Phase 4: History, Settings & Backup** — Add exercise history list, `kg`/`lb` toggle, and JSON/CSV export & import.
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

## 5. Technical Decisions & Schema Changelog

### v1.0 (Room Schema v1)
- **Toolchain:** Gradle `9.5.1`, AGP `9.3.3` (built-in Kotlin), Compose compiler plugin `2.3.20`, KSP `2.3.15`, Room `2.8.5`, Compose BOM `2026.08.00` (pinned for installed `android-37.0` SDK; `2026.12.00` required `37.1`). `minSdk = 26`, `targetSdk = 36`, `compileSdk = 37`.
- **Offline-Only Constraints:** Zero `INTERNET` or broad storage permissions in `AndroidManifest.xml`; zero ad/auth/analytics SDKs.
- **JSON & File I/O:** Uses Android's built-in `org.json` (no extra JSON dependency) and Storage Access Framework (`CreateDocument` / `OpenDocument`) for JSON/CSV backup.
- **Preferences:** Global `kg`/`lb` weight unit stored in local `SharedPreferences` (`AppPreferences`).
- **Backup Format (`v1`):** Natural-key JSON references (split/day/exercise names instead of raw SQLite IDs) for collision-free cross-device restores; RFC 4180 CSV encoder/decoder.
- **Navigation:** Lightweight state-driven screen switching inside `WorkoutSetupViewModel` + `BackHandler` (no extra navigation library).
- **Auto-Save Strategy:** In-memory text drafts per `(splitDayId, date)` seeded once from Room, debounced `250ms` writes, plus synchronous flush on context switches and `Lifecycle.Event.ON_STOP`.
- **Seed Loading:** Synchronous transactional insert inside `RoomDatabase.Callback.onCreate` reading `seed_exercises.json` (132 items) and `seed_splits.json` (6 templates) to avoid first-read race conditions.

### v1.1 (Room Schema v2)
- **Database Migration (`MIGRATION_1_2`):** Non-destructive migration adding `body_measurements` (unique index on `date`); no `fallbackToDestructiveMigration()` so in-place upgrades (`adb install -r` with same `applicationId` and signing key) preserve all existing data. Schema exported to `app/schemas/.../2.json`.
- **Profile Storage:** One-time profile fields (`height_cm`, `formula_sex`, `measure_unit`) added to `AppPreferences` rather than a single-row SQLite table.
- **Charting:** Pure Jetpack Compose `Canvas` (`StockLineChart` + `MiniSparkline`) with touch/drag scrubbing and dynamic range unlocking — zero third-party charting dependencies.
- **Analytics & Body Composition:** Pure-Kotlin calculators (`ProgressAnalytics`, `BodyMetricsCalculator`) using Epley 1RM formula and US Navy circumference method for BF%.
- **Backup Format (`v2`):** Extends JSON payload with `profile` and `body_measurements`; decoder remains backward-compatible with `v1` JSON backups.
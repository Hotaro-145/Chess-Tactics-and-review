# Chess: Tactics and review

An offline-first Android chess tactics trainer and Stockfish game review app built with Kotlin, Jetpack Compose, and Material 3.

**Creator:** [Hotaro-145](https://github.com/Hotaro-145)

## Features

- **Offline Chess Puzzles:** Thousands of bundled tactical puzzles stored in a local SQLite/Room database (`assets/puzzles.db`), playable 100% offline.
- **Training Modes:** Rated puzzles, custom rating-range & theme practice, spaced-repetition missed puzzle review, and timed drills (3-minute, 5-minute, and Survival).
- **Progress & Tiers:** Elo tracking, theme accuracy breakdowns, streaks, and an interactive tier progression map.
- **Online Game Sync & Offline Stockfish Review:**
  - Fetch and cache up to the latest 100 games combined from **Chess.com** and **Lichess**, or import custom PGNs.
  - Win/loss color-coded match list with incremental **Refresh**.
  - On-device **Stockfish** analysis (`arm64-v8a` / `armeabi-v7a`) with accuracy %, advantage timeline graph, move quality breakdown (`Best`, `Good`, `Inaccuracy`, `Mistake`, `Blunder`), **Key Moments** coaching tab with **Try Best** board practice, and interactive sandbox exploration.
- **Customizable Board & Feedback:** Multiple board palettes, piece sets, animation speeds, sound effects, and distinct haptic patterns.

## Building

1. Open the project in Android Studio (JDK 17, Android SDK 34).
2. Configure `sdk.dir` in `local.properties` (excluded from Git).
3. Run unit tests and build split APKs:
   ```bash
   ./gradlew testDebugUnitTest assembleDebug
   ```
   Generated APKs are placed in `app/build/outputs/apk/debug/`:
   - `app-arm64-v8a-debug.apk`
   - `app-armeabi-v7a-debug.apk`
   - `app-universal-debug.apk`

## Third-Party Notice

This project bundles **Stockfish** native binaries for offline chess analysis, which is licensed under the GNU General Public License v3.0 (GPLv3).

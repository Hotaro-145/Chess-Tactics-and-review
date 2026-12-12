# Chess: Tactics and review

An offline-first Android chess tactics trainer and Stockfish game review app built with Kotlin, Jetpack Compose, and Material 3.

**Creator:** [Hotaro-145](https://github.com/Hotaro-145)

## Screenshots

<table>
  <tr>
    <td><img src="screenshots/01_train.jpg" width="200" alt="Screenshot 1"/></td>
    <td><img src="screenshots/02_sections.jpg" width="200" alt="Screenshot 2"/></td>
    <td><img src="screenshots/03_review_hub.jpg" width="200" alt="Screenshot 3"/></td>
    <td><img src="screenshots/04_review_analysis.jpg" width="200" alt="Screenshot 4"/></td>
  </tr>
  <tr>
    <td><img src="screenshots/05_review_summary.jpg" width="200" alt="Screenshot 5"/></td>
    <td><img src="screenshots/06_key_moments.jpg" width="200" alt="Screenshot 6"/></td>
    <td><img src="screenshots/07_progress.jpg" width="200" alt="Screenshot 7"/></td>
    <td><img src="screenshots/08_settings.jpg" width="200" alt="Screenshot 8"/></td>
  </tr>
</table>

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

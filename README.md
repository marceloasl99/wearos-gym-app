<div align="center">

<img src="docs/app-icon.png" alt="Gym Control logo" width="120" />

# Gym Control

### Your smartwatch-first gym companion for Wear OS & Galaxy Watch

**Auto rep counter • Set & rep targets • Rest timer • Live heart rate • Health dashboard**

[![Platform](https://img.shields.io/badge/platform-Wear%20OS%20%7C%20Android-green)]()
[![Language](https://img.shields.io/badge/language-Kotlin-7F52FF)]()
[![UI](https://img.shields.io/badge/UI-Jetpack%20Compose-blue)]()
[![License](https://img.shields.io/badge/license-MIT-lightgrey)](LICENSE)

</div>

---

Gym Control is a smartwatch-first workout tracker built for the gym. Define your
target sets and reps, let the watch count your reps automatically via the
accelerometer, track rest periods and total workout time — and swipe to a health
dashboard with live vitals and weekly stats. No phone required.

> Based on [GymNemo](https://github.com/jmcaamanog/GymNemo) (MIT License).

## Features

| Feature | Description |
|---|---|
| 🏋️ **Set & rep targets** | Define your goal per exercise (e.g. `4x12`) — remembered automatically for next time. Progress shows as `n/target` on every screen. |
| 🔢 **Auto rep counter** | Detects repetitions via accelerometer peak detection with hysteresis. Manual `+`/`-` correction on screen. |
| ⏱️ **Rest timer** | Adaptive target rest (strength/hypertrophy/endurance) with haptic buzz when the goal is reached. |
| ❤️ **Live heart rate** | Real-time BPM from the watch sensor; average & max saved per session. |
| 🩺 **Health dashboard** | Swipe on the home screen: today's time, live HR, **estimated HR zone** (Tanaka formula), and weekly stats — sessions, time, kcal, reps, avg/max HR. |
| ⏲️ **Total gym-day timer** | Continuous elapsed time since your first exercise, across all exercises. |
| 🔥 **Calories & duration** | MET-based calorie estimation and daily totals. |
| 📱 **Phone companion** | Optional Android app with workout history, stats, PRs and CSV export via Wearable Data Layer. |
| 🗣️ **Voice exercise entry** | Add custom exercises by speaking their name. |
| 🌙 **Ambient mode** | Always-on display support for the watch face. |
| 🧩 **Watch tile & complication** | Quick access from the watch face. |

## Screenshots

| Setup (sets/reps) | Workout | Rest timer | Health dashboard | Summary | Watch tile |
|---|---|---|---|---|---|
| ![Setup](docs/screenshots/setup.png) | ![Workout](docs/screenshots/workout.png) | ![Rest](docs/screenshots/rest.png) | ![Health](docs/screenshots/health.png) | ![Summary](docs/screenshots/summary.png) | ![Tile](docs/tile-preview.png) |

## Tech Stack

- **Language:** Kotlin
- **UI:** Jetpack Compose for Wear OS (Material 3) + `HorizontalPager`
- **Architecture:** MVVM + Repository pattern
- **Local data:** Room (sessions & sets), DataStore & SharedPreferences
- **Wearable sync:** Google Play Services Wearable Data Layer
- **Sensors:** `SensorManager` — accelerometer (reps) & heart rate
- **Tile & Complication:** Wear Tiles + watch face complication

## Project Structure

```
├── app/                  # Wear OS app (the watch)
│   └── src/main/java/com/jmcaamanog/gymnemo/
│       ├── data/         # Room DB, DataStore, repository
│       ├── sensor/       # WorkoutSensorManager (reps + HR)
│       ├── ui/screens/   # Compose screens (incl. HealthDashboard, WorkoutSetup)
│       ├── viewmodel/    # WorkoutViewModel, SettingsViewModel
│       └── presentation/ # MainActivity + navigation
└── mobile/               # Android companion app (phone)
```

## Getting Started

### Prerequisites

- JDK 17+
- Android SDK with `platforms;android-36.1` and `build-tools;36.0.0`
- A Wear OS watch (Galaxy Watch, Pixel Watch, etc.) or emulator image

### Build

```bash
# Point Gradle to your SDK
echo "sdk.dir=/path/to/Android/Sdk" > local.properties

./gradlew :app:assembleDebug      # watch APK
./gradlew :mobile:assembleDebug   # phone APK
```

### Install on your watch (Wi-Fi debugging)

On the watch: **Settings → System → About → tap "Build number" 7×** (developer mode),
then **Settings → Connections → Wi-Fi → Advanced → Wireless debugging → ON**.

```bash
adb pair WATCH_IP:PAIRING_PORT
adb connect WATCH_IP:CONNECTION_PORT   # different port!
adb install app/build/outputs/apk/debug/app-debug.apk
```

Or download the latest APK from [Releases](../../releases).

## How it works

1. Swipe on the home screen for the **health dashboard**; tap the gym icon to train.
2. Pick a body part and an exercise, then set your target (e.g. `4x12`).
3. A 6-second countdown starts the set — the watch counts reps automatically.
4. Press the center button to rest: the set is logged with your counted reps
   and the rest timer starts.
5. **REPEAT** → next set · **NEW** → save & switch exercise (set count resets) ·
   **END** → finish and save the session.

## Roadmap

- [ ] Adjustable rep-detection sensitivity per exercise type
- [ ] Automatic rest timer start after each set
- [ ] Workout plans / routines
- [ ] Health Connect integration for HR history
- [ ] Real device screenshots

## License

MIT — see [LICENSE](LICENSE). Based on GymNemo by jmcaamanog.

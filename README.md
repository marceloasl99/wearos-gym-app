<div align="center">

<img src="docs/app-icon.png" alt="Gym Control logo" width="120" />

# Gym Control

### Your AI-free gym companion for Wear OS & Galaxy Watch

**Automatic rep counter • Set tracker • Rest timer • Live heart rate • Workout stats**

[![Platform](https://img.shields.io/badge/platform-Wear%20OS%20%7C%20Android-green)]()
[![Language](https://img.shields.io/badge/language-Kotlin-7F52FF)]()
[![UI](https://img.shields.io/badge/UI-Jetpack%20Compose-blue)]()
[![License](https://img.shields.io/badge/license-MIT-lightgrey)](LICENSE)

</div>

---

Gym Control is a smartwatch-first workout tracker built for the gym. It counts your
reps automatically using the watch accelerometer, keeps your set count per
exercise, times your rest periods, and tracks heart rate — all from your wrist,
no phone required.

> Based on [GymNemo](https://github.com/jmcaamanog/GymNemo) (MIT License).

## Features

| Feature | Description |
|---|---|
| 🏋️ **Auto rep counter** | Detects repetitions via accelerometer peak detection with hysteresis (no double counting). Manual `+`/`-` correction on screen. |
| 🔢 **Set counter per exercise** | Set number resets automatically when you switch exercises. |
| ⏱️ **Rest timer** | Adaptive target rest (strength/hypertrophy/endurance) with haptic buzz when the goal is reached. |
| ❤️ **Live heart rate** | Real-time BPM from the watch sensor; average & max saved per session. |
| 🔥 **Calories & duration** | MET-based calorie estimation and total workout time, plus daily totals. |
| 📱 **Phone companion** | Optional Android app with workout history, stats, PRs and CSV export via Wearable Data Layer. |
| 🗣️ **Voice exercise entry** | Add custom exercises by speaking their name. |
| 🌙 **Ambient mode** | Always-on display support for the watch face. |

## Screenshots

> 📸 *Real device screenshots coming soon — drop your `.png` files into `docs/screenshots/` and update the table below.*

| Workout screen | Rest timer | Session summary | Watch tile |
|---|---|---|---|
| ![Workout](docs/screenshots/workout.png) | ![Rest](docs/screenshots/rest.png) | ![Summary](docs/screenshots/summary.png) | ![Tile](docs/tile-preview.png) |

## Tech Stack

- **Language:** Kotlin
- **UI:** Jetpack Compose for Wear OS (Material 3)
- **Architecture:** MVVM + Repository pattern
- **Local data:** Room (sessions & sets), DataStore (preferences)
- **Wearable sync:** Google Play Services Wearable Data Layer
- **Sensors:** `SensorManager` — accelerometer (reps) & heart rate
- **Tile & Complication:** Wear Tiles + watch face complication

## Project Structure

```
├── app/                  # Wear OS app (the watch)
│   └── src/main/java/com/jmcaamanog/gymnemo/
│       ├── data/         # Room DB, DataStore, repository
│       ├── sensor/       # WorkoutSensorManager (reps + HR)
│       ├── ui/screens/   # Compose screens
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

## How it works

1. Pick a body part (arms / legs / torso) and an exercise.
2. A 6-second countdown starts the set.
3. The watch counts your reps automatically — tap `+`/`-` to fix miscounts.
4. Press the center button to rest: the app logs the set with your counted reps
   and starts the rest timer.
5. **REPEAT** goes to the next set, **NEW** saves and switches exercise
   (set count resets), **END** finishes and saves the session.

## Roadmap

- [ ] Adjustable rep-detection sensitivity per exercise type
- [ ] Automatic rest timer start after each set
- [ ] Workout plans / routines
- [ ] Health Connect integration for HR history

## License

MIT — see [LICENSE](LICENSE). Based on GymNemo by jmcaamanog.

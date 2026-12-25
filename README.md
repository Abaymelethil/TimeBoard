# TimeBoard

A minimal Android app with two home-screen widgets: a weekly class timetable and an exam countdown.

[![Download Latest APK](https://img.shields.io/github/v/release/abay-em/TimeBoard?label=Download%20Latest%20APK&style=for-the-badge)](https://github.com/abay-em/TimeBoard/releases/latest/download/TimeBoard-v1.0.apk)
[![All Releases](https://img.shields.io/badge/All%20Releases-GitHub-181717?style=for-the-badge&logo=github)](https://github.com/abay-em/TimeBoard/releases/latest)

## Install (Android APK)

1. **[Download TimeBoard-v1.0.apk (latest)](https://github.com/abay-em/TimeBoard/releases/latest/download/TimeBoard-v1.0.apk)** from [GitHub Releases](https://github.com/abay-em/TimeBoard/releases/latest).
2. Open the downloaded `.apk` on your phone. If prompted, allow **Install unknown apps** for your browser or file manager, then tap **Install**.
3. Open **TimeBoard** to add your classes/exams, then long-press your home screen → **Widgets** → add **Timetable** or **Exam Countdown**.

## What's in it

- **Timetable widget** — Shows Mon–Fri across 1–10 periods, scales down to 1 or 2 app rows, and highlights the current day and active period in blue once you set period times.
- **Exam countdown widget** — Counts down to your next upcoming exam (`d / h / m`), updating every minute. You can toggle exams as cancelled without deleting them.
- **Widget themes** — Pick `Black`, `White`, `Transparent`, or `Translucent` separately for each widget from inside the app.

## Building

Open the `TimeBoard` folder in Android Studio or build from the command line:

```bash
./gradlew assembleDebug
```

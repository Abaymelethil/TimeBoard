# TimeBoard

A minimal Android app with two home-screen widgets: a weekly class timetable and an exam countdown.

## What's in it

- **Timetable widget** — Shows Mon–Fri across 1–10 periods, scales down to 1 or 2 app rows, and highlights the current day and active period in blue once you set period times.
- **Exam countdown widget** — Counts down to your next upcoming exam (`d / h / m`), updating every minute. You can toggle exams as cancelled without deleting them.
- **Widget themes** — Pick `Black`, `White`, `Transparent`, or `Translucent` separately for each widget from inside the app.

## Building

Open the `TimeBoard` folder in Android Studio or build from the command line:

```bash
./gradlew assembleDebug
```

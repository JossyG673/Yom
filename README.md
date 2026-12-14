# Yom (ዮም)

Yom is a local-first Android morning dashboard built with Kotlin and Jetpack Compose. It has no account, backend, or cloud sync. Tasks, water progress, spending entries, and preferences stay on the device.

## Features

- Dark single-column dashboard with a time-based English greeting and locale-aware date.
- Nearby weather from Open-Meteo (approximate location permission); weather failures do not affect offline features.
- Persistent tasks with completion, inline editing, and swipe-to-delete.
- Daily water progress stored by local calendar date and reset automatically at midnight.
- Monthly expense totals in a configurable currency, with old entries retained locally.
- Settings for greeting name, water goal, currency, and daily reminder time; clear-data confirmation.
- WorkManager daily reminder and notification channel.

## Build

Open this directory in Android Studio and sync Gradle, or build with a configured Android SDK and Gradle installation:

```sh
gradle :app:assembleDebug
```

The app uses min SDK 26 and target SDK 34. No `local.properties` or secrets are required. Weather is the only feature that needs network access. Location and notification permissions are requested at runtime when needed.

## Data storage

Room database `yom.db` contains `tasks`, `water`, and `expenses`. Preferences are kept in the app's private `yom_preferences` store. Nothing is uploaded or synchronized.

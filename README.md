# Widgetzy

302 home screen widgets for Android, all drawn by one engine. Kotlin, Jetpack Compose for the app, RemoteViews for the widgets.

| Module | What it holds |
| --- | --- |
| `catalog` | Widget definitions, settings, calculator and game rules. Plain Kotlin, no Android. |
| `data` | Weather, music, calendar, battery and other sources, and saved state. |
| `engine` | The drawing canvas, every layout, the four widget providers and tap handling. |
| `ui` | Glass buttons, tab bar and other shared Compose parts. |
| `app` | Gallery, setup screens and settings. Sample data for previews lives only here, so a placed widget can't show it. |

## Adding a widget

1. Add an entry to `engine/src/main/assets/widgets.json`.
2. Add a layout with the same id in `engine/.../layouts`.

Tests fail if either is missing, if two widgets look alike, or if one uses too much memory.

## Live time

Launchers allow only the phone's own fonts in text that ticks by itself. A styled clock such as Cracked or Liquid glass is that same text in layers: cut into bands, shifted, mirrored, or hidden behind a mask drawn by `Frame.cover`. It stays right to the minute without an alarm or a background service. See `StyledClocks.kt`.

## Building

`./gradlew :app:assembleDebug` and `./gradlew test`. Tests save pictures of every widget to `app/build/sheets` and of the app to `app/build/screens`.

To look at a few widgets in every theme and size: `./gradlew :app:testDebugUnitTest --tests '*one category*' -Pcategory=Games`. A keyword works too.

## Before releasing

- Set `weather_contact` in `data/src/main/res/values/config.xml` to an email address or website. MET Norway requires one and may block apps without it.
- Sign with your own key. `keystore/debug.keystore` is only for test builds.

Try these on a real phone, since tests can't: the styled clocks in your launcher (some phones replace the system fonts), dice and coin animations, music controls with a player running, calendar and contact permissions, the compass and other sensors, the flashlight, alarms and timers, and live weather.

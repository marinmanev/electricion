# Electricion

A simple Android CAD app for electricians. Draw and measure an apartment, place switches, sockets and lights, and split the wiring into separate circuits that you can view one at a time. The app is in English and Bulgarian and follows the phone's language.

## Features (v0.1)

- **Apartments:** each apartment is a project saved on the phone.
- **Rooms:** draw rooms corner by corner on a 5 cm grid, with walls that snap straight. You can also **measure with the camera** (Google ARCore): aim the cross at each room corner and tap *Add corner*.
- **Exact lengths:** tap a wall and type its real length. The room stretches and keeps its right angles.
- **Points:** place sockets, switches, lights, junction boxes and the distribution board, each with a mounting height.
- **Circuits:** create circuits with a name, colour, breaker and cable type, and assign points to them. You can show all circuits together or one at a time.
- **Cable estimate:** for each circuit, the cable length from the board through its points. Runs go at right angles, 30 cm below the ceiling, plus a 10% reserve.
- **PDF export:** one A4 page with every circuit, then one page per circuit, with a legend and totals. You can share the PDF with any app.

## Install

Every push to `main` builds a debug APK on GitHub Actions. Open the latest run under **Actions → Build APK**, download the `electricion-debug-apk` artifact, unzip it and install the APK on the phone. You'll need to allow installing apps from unknown sources.

Camera measuring needs a phone that supports [Google Play Services for AR](https://developers.google.com/ar/devices). Everything else works on any Android 8.0+ phone.

## Build locally

Use Android Studio (Ladybug or newer), or run:

```
./gradlew assembleDebug
```

Stack: Kotlin, Jetpack Compose, kotlinx.serialization and ARCore.

# Electricion

A simple Android CAD app for electricians. Draw and measure an apartment, place switches, sockets and lights, and split the wiring into separate circuits that you can view one at a time. The app is in English and Bulgarian and follows the phone's language.

## Features (v0.1)

- **Apartments:** each apartment is a project saved on the phone.
- **Rooms:** sketch the room shape by tapping its corners (walls snap straight). The app then walks you round the walls, A→B, B→C and so on, so you can type each real length. The room stretches and keeps its right angles. You can re-measure any wall later.
- **Point-to-point measuring:** the *Measure* tool shows the distance between any two corners or points.
- **3D view:** walls raised to the ceiling height, with points at their mounting heights and the cable runs. Drag to rotate, pinch to zoom.
- **Points:** place sockets, switches, lights, junction boxes and the distribution board, each with a mounting height.
- **Circuits:** create circuits with a name, colour, breaker and cable type, and assign points to them. You can show all circuits together or one at a time.
- **Cable estimate:** for each circuit, the cable length from the board through its points. Runs go at right angles, 30 cm below the ceiling, plus a 10% reserve.
- **PDF export:** one A4 page with every circuit, then one page per circuit, with a legend and totals. You can share the PDF with any app.

## Install

Every push to `main` builds a debug APK and publishes it to the [latest release](../../releases/tag/latest). On the phone, open that page while signed in to GitHub and tap `electricion.apk`. You will need to allow installing apps from unknown sources.

Works on any Android 8.0+ phone.

## Build locally

Use Android Studio (Ladybug or newer), or run:

```
./gradlew assembleDebug
```

Stack: Kotlin, Jetpack Compose and kotlinx.serialization.

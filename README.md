# Electricion

A simple Android CAD app for electricians. Draw and measure an apartment, place switches, sockets and lights, and split the wiring into separate circuits that you can view one at a time. The app is in English and Bulgarian and follows the phone's language.

## Features (v0.1)

- **Apartments:** each apartment is a project saved on the phone.
- **Rooms:** sketch the room shape by tapping its corners (walls snap straight). The app then walks you round the walls, A→B, B→C and so on, so you can type each real length. The room stretches and keeps its right angles. You can re-measure any wall later.
- **Point-to-point measuring:** the *Measure* tool shows the distance between any two corners or points.
- **3D view:** walls raised to the ceiling height, with points at their mounting heights and the cable runs. Drag to rotate, pinch to zoom.
- **Points:** place sockets, switches, lights, junction boxes and the distribution board. Each point gets its own name (for example S2.3, the third socket on circuit 2), which you can rename. Each point shows its distance from both corners of the nearest wall (A, B…), and you can type a distance to move it exactly.
- **Switch types:** one-way, double (2-gang), two-way (staircase), intermediate (cross), dimmer, and push-button for an impulse relay. Each has its own plan symbol and wiring.
- **Doors and windows:** add them on walls, with width, height and sill height, and set their distance from either corner. They show on the plan and in 3D.
- **Default heights:** set the socket and switch heights for the apartment, and apply them to existing points if you want.
- **Circuits:** create circuits with a name, colour, breaker and cable type, and assign points to them. You can show all circuits together or one at a time.
- **Cable estimate:** for each circuit, the cable length from the board through its points. Runs go at right angles, 30 cm below the ceiling, plus a 10% reserve.
- **Undo / redo and delete:** undo any change, including corners while drawing. The *Delete* tool removes a room or point with one tap.
- **Save:** the plan saves automatically, and the ✓ button saves straight away.
- **Wiring diagram:** a single-line diagram of the board, generated from the circuits: supply, main switch, RCD (30 mA), and one breaker per circuit with its cable, length and points.
- **Connection diagrams:** for every socket, switch, light and junction box, a diagram of the incoming and outgoing cables, connectors and terminals in standard colours (L brown, N blue, PE green-yellow, switched L black), including switch loops. You choose which lights each switch controls.
- **Board wiring schematic:** the full board with L, N and PE drawn separately: 2-pole main switch, buses, 2-pole RCD with its own buses, one breaker per circuit, N and PE bars, outgoing terminals, and the names of the points on each circuit.
- **Panel builder:** build the board by hand from a catalogue of modular devices: main switch, MCB (B/C/D curves, 1–4 poles), RCD, RCBO, surge protector, contactor, impulse relay, staircase timer, time switch, energy meter, indicator lamp, DIN socket, bell transformer, N/PE terminal bars and blank covers. You can set ratings and sensitivity, assign circuits, move devices along and between DIN rails, choose 12, 18 or 24 modules per row, or fill it automatically from the circuits. It warns when a row is too full and makes a bill of materials.
- **Board front view:** the main switch, RCD and breakers laid out on 12-module DIN rails, with circuit names and a suggested enclosure size.
- **CAD export (DXF):** one DXF file with the floor plan at real size in millimetres, plus the board front view, single-line diagram and connection diagrams, each on its own layer. It opens in AutoCAD, LibreCAD, DraftSight and similar programs.
- **Printing:** prints every page through Android's print dialog. Each drawing scales automatically to the paper you choose (A4, A3, Letter…).
- **Project files:** export a project as a file to back it up or send it to another phone, and import it from the apartments list.
- **PDF export:** one A4 page with every circuit, one page per circuit, the board front view, connection diagrams for every point, and the single-line diagram. You can share the PDF with any app.

## Install

Every push to `main` builds a debug APK and publishes it to the [latest release](../../releases/tag/latest). On the phone, open that page while signed in to GitHub and tap `electricion.apk`. You will need to allow installing apps from unknown sources.

Works on any Android 8.0+ phone.

## Build locally

Use Android Studio (Ladybug or newer), or run:

```
./gradlew assembleDebug
```

Stack: Kotlin, Jetpack Compose and kotlinx.serialization.

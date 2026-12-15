# Electricion

**A pocket CAD app for electricians.** Draw and measure an apartment on your Android phone, place every socket, switch, light and junction box, split the wiring into circuits, build the distribution board, and get the wiring diagrams. Export to PDF and DXF, or print.

🇧🇬 [Прочетете на български](README.bg.md)

[![Build APK](https://github.com/marinmanev/electricion/actions/workflows/build.yml/badge.svg)](https://github.com/marinmanev/electricion/actions/workflows/build.yml)

---

## Contents

- [Install](#install)
- [Quick start](#quick-start)
- [Features](#features)
- [How to use it](#how-to-use-it)
  - [Apartments](#apartments)
  - [Drawing rooms](#drawing-rooms)
  - [Doors and windows](#doors-and-windows)
  - [Electrical points](#electrical-points)
  - [Circuits](#circuits)
  - [Measuring](#measuring)
  - [Views: plan, 3D, wiring diagram, panel builder](#views)
  - [Export, print and backup](#export-print-and-backup)
- [Symbols and conventions](#symbols-and-conventions)
- [How cable lengths are estimated](#how-cable-lengths-are-estimated)
- [Building from source](#building-from-source)
- [Project structure](#project-structure)
- [Limitations](#limitations)

---

## Install

1. On your phone, sign in to GitHub and open the **[latest release](https://github.com/marinmanev/electricion/releases/tag/latest)**.
2. Tap **`electricion.apk`** to download it. Direct link: <https://github.com/marinmanev/electricion/releases/download/latest/electricion.apk>
3. Open the downloaded file. When Android asks, allow **installing apps from unknown sources** for your browser or file manager.
4. To update later, download the APK again and install it over the old one. Your projects are kept.

**Requirements:** Android 8.0 (API 26) or newer. The app works fully offline.

The app follows the phone's language: **English** or **Bulgarian**. On Android 13+ you can also pick the app language under *Settings → Apps → Electricion → Language*.

---

## Quick start

1. Tap **+** and name the apartment.
2. Choose **Draw room** and tap the corners of the room. Tap the first corner again to close it.
3. Give the room a name. The app then asks for each wall in turn (A→B, B→C…). Type the real lengths you measured.
4. Go to **Place point** and choose **Distribution board**. Tap where the board is.
5. Tap **+ Add circuit** (for example "Kitchen sockets", 16 A, 3x2.5).
6. Pick **Socket**, **Switch** or **Light** and tap on the plan to place points on that circuit.
7. Open the **Wiring diagram** and **Panel builder** tabs to see the board.
8. Use **⋮ → Export PDF**, **Export CAD file (DXF)** or **Print**.

---

## Features

| Area | What you get |
|---|---|
| **Floor plan** | Rooms drawn corner by corner on a 5 cm grid, with walls that snap straight. Each wall's length is typed in, and the room stretches to keep right angles. Shows area and perimeter. Rooms can be renamed, moved, straightened and deleted. |
| **Measuring** | A wall-by-wall walkthrough with corner letters A, B, C… A point-to-point tool measures between any two corners or points. Each point and opening shows its distance from both corners of the nearest wall, and you can edit it. |
| **Doors and windows** | Placed on walls, with width, height and window sill height, and positioned by distance from either corner. Drawn on the plan with a door swing and window frame, and shown in 3D. |
| **Electrical points** | Sockets, switches, lights, junction boxes and the distribution board, each with its own mounting height and name. |
| **Switch types** | One-way, double (2-gang), two-way (staircase), intermediate (cross), dimmer and push-button (impulse relay). Each has its own plan symbol and wiring. |
| **Point names** | Automatic names per circuit (for example **S2.3** is the third socket on circuit 2), or your own name. |
| **Circuits** | Name, colour, breaker rating, cable type and whether it's on the RCD. Show all circuits together or one at a time on the plan, in 3D and in the PDF. |
| **Default heights** | Apartment-wide socket and switch heights, with *apply to existing points*. Ceiling height and main switch rating are set here too. |
| **3D view** | Walls raised to the ceiling height, with doors, windows, points at their heights and cable runs. Rotate and zoom. |
| **Connection diagrams** | For every socket, switch, light and junction box: incoming and outgoing cables, lever connectors and terminals in standard colours. Includes switch loops, double switches, and travellers for two-way and intermediate switches. |
| **Single-line diagram** | Generated from the circuits: supply, main switch, RCD and one breaker per circuit, with cable, length and point counts. |
| **Board wiring schematic** | Full L / N / PE diagram: 2-pole main switch, buses, 2-pole RCD with its own buses, breakers, N and PE bars, outgoing terminals, and the names of the points on each circuit. |
| **Panel builder** | Build the board by hand from a catalogue of modular devices (see below), or fill it from the circuits. Choose 12, 18 or 24 modules per row and any number of rows. Warns when a row is too full and makes a bill of materials. |
| **Cable lengths** | Per circuit, segment by segment (point → point, horizontal + vertical), with reserve %, extra metres or a length measured on site. Summary by cable type and a grand total, in the app (⋮ → Cable lengths) and in the PDF. |
| **Fixed position and height** | Each point has quick height presets (0.30, 0.40, 0.90, 1.10, 1.20, 1.50, 2.20 m, ceiling) or an exact value. The height shows on the plan (e.g. `К1.2 h0.30`) and is used in cable lengths. **Lock** fixes a point so it can't be moved, deleted or changed by "apply to all". |
| **Calculations** | A separate tab (and ⋮ → Calculations in a project): Ohm's law (any two of U, I, R, P), power and current with a suggested breaker, voltage drop with a 3/4/5 % check, minimum cable size, resistors in series/parallel and energy cost. Single- and three-phase. |
| **Undo / redo** | For every change, including single corners while drawing. |
| **Export** | PDF (plan, one page per circuit, board, connection diagrams and schematics), and DXF for AutoCAD, LibreCAD and similar programs, with layers. |
| **Print** | Android printing with automatic scaling to the chosen paper (A4, A3, Letter…). |
| **Backup** | Export a project as a file and import it on another phone. |

### Panel builder catalogue

Main switch (isolator) · Circuit breaker MCB (1P, 1P+N, 3P, 3P+N; curves B / C / D; 6–63 A) · RCD (1P+N / 3P+N; 10 / 30 / 100 / 300 mA) · RCBO · Surge protector (SPD) · Modular contactor · Impulse relay · Staircase timer · Time switch · Energy meter (1- and 3-phase) · Indicator lamp · DIN-rail socket · Bell transformer · N terminal bar · PE terminal bar · Blank cover.

Each device takes its real width in 18 mm modules. For example, an MCB 1P takes 1 module, an RCD 1P+N takes 2, and a 3P+N device takes 4.

---

## How to use it

### Apartments

The start screen lists your apartments. Tap **+** to create one, tap an apartment to open it, or use the bin icon to delete it. Use **Import project file** to open a project someone sent you.

Projects save automatically after every change. The **✓** button in the editor saves right away and confirms.

### Drawing rooms

1. Pick the **Draw room** tool.
2. Tap the corners in order. Each new wall snaps to horizontal or vertical on a 5 cm grid. A corner near an existing room's corner snaps onto it, so neighbouring rooms share walls.
3. **Undo** (or ↶ at the top) removes the last corner.
4. Close the room by tapping the first corner, or press **Finish room**.
5. Name the room. The app then walks you round the walls, **A → B, B → C, …**, so you can type each real length. Lengths accept a dot or a comma (3.45 or 3,45).

Changing a wall's length works like a CAD *stretch*. The corners beyond that wall move with it, so right angles stay right angles.

Later on, tap a room and choose **Measure walls** to go round again, or tap a single wall and choose **Edit length**. **Straighten corners** squares up walls that are within 15° of horizontal or vertical.

### Doors and windows

1. Pick **Door / window**, then choose **Door** or **Window**.
2. Tap a wall. The opening is placed where you tapped. A door starts at 0.90 × 2.05 m. A window starts at 1.20 × 1.40 m with a 0.90 m sill.
3. The panel shows the distance from **both corners** of the wall, for example *From B: 0.45 m* and *From C: 1.20 m*. Tap either one to type an exact distance. You can also set the width, height and sill.

### Electrical points

1. Pick **Place point**, then choose the type: **Socket, Switch, Light, Junction box** or **Distribution board**.
2. Choose the circuit with the chips under the types, or add a new one with **+**.
3. Tap the plan to place points. New sockets and switches use the apartment's default heights.

Tap a point with **Select** to:
- See its **name**, type and height, and **Rename** it.
- See its distance from **both corners of the nearest wall** and from the wall itself. Tap a distance to type an exact one and move the point.
- Change its **height** or **circuit**, or delete it.
- For switches, choose the **type** and which **lights it controls**.
- Open **Wiring** to see its connection diagram.

### Circuits

Open the list with **⋮ → Circuits**, or use **+ Add circuit** in the bottom bar. Each circuit has a name, colour, breaker (A), cable (for example 3x2.5), and an option for RCD 30 mA protection.

The chips at the bottom (**All**, then one per circuit) show one circuit at a time. Other points fade, and only that circuit's cable runs are drawn. This filter also applies to the 3D view.

Cable runs start at the distribution board and go through the circuit's points in the order you placed them.

### Measuring

- **Measure** tool: tap two points to see the distance between them, along with the horizontal and vertical parts. Taps snap to corners and points.
- **Corner distances:** each selected point, door or window shows its distance from the corners of its wall.
- **Wall lengths:** shown on every wall, and edited by tapping the wall.

### Views

The chips at the top switch between:

- **Plan:** the editable 2D drawing. Pinch to zoom and drag to pan.
- **3D:** drag to rotate and pinch to zoom.
- **Wiring diagram:** the board front view and bill of materials, then the single-line diagram, then the full board wiring schematic. Pinch to zoom.
- **Panel builder:** the editable board. Tap a device to set its poles, rating, curve and sensitivity, assign a circuit, rename it, move it with ◀ ▶ or to another rail with Row ↑ ↓, or delete it. **Fill from circuits** rebuilds the board from your circuits.

### Export, print and backup

All of these are in the **⋮** menu:

| Action | Result |
|---|---|
| **Export PDF** | Plan with all circuits, one plan page per circuit, board front view with bill of materials, connection diagrams (four per page), board wiring schematic and single-line diagram. Shared through any app. |
| **Export CAD file (DXF)** | One DXF (AutoCAD R12, millimetres). The plan is at real size. The board, single-line diagram, board wiring and connection diagrams sit beside it on layers `PLAN`, `BOARD_FRONT`, `SINGLE_LINE`, `BOARD_WIRING` and `CONNECTIONS`. |
| **Print** | Opens Android printing. Choose a printer or *Save as PDF* and any paper size. Every page scales to fit in landscape. |
| **Export project file** | A `.electricion.json` file to back up the project or send it to another phone. Use **Import project file** on the start screen to open it. |
| **Apartment settings** | Ceiling height, main switch rating, and default socket and switch heights. |

---

## Symbols and conventions

**Plan symbols**

| Symbol | Meaning |
|---|---|
| Circle, lower half filled | Socket |
| Small circle with one lever | One-way switch |
| Two levers | Double (2-gang) switch |
| Levers on both sides | Two-way (staircase) switch |
| Four levers | Intermediate (cross) switch |
| Lever plus arrow | Dimmer |
| Circle with a dot | Push-button |
| Circle with a cross | Light point |
| Small square | Junction box |
| Dark rectangle with a lightning bolt | Distribution board |
| Gap with a swing arc | Door |
| Gap with three thin lines | Window |

**Wire colours** (EN / BDS standard):
L: **brown** · N: **blue** · PE: **green-yellow** · switched L / traveller T1: **black** · L2 / traveller T2: **grey**

**Automatic point names:** `<type><circuit>.<number>`

| Type | English | Bulgarian |
|---|---|---|
| Socket | S | К |
| Switch | SW | Кл |
| Light | L | Л |
| Junction box | JB | РК |
| Distribution board | DB | ТБ |

For example, **S2.3** (or **К2.3**) is the third socket on circuit 2.

**Default mounting heights:** sockets 0.30 m, switches 1.10 m, lights at ceiling height, junction boxes 0.30 m below the ceiling, board 1.60 m. You can change the socket and switch defaults per apartment.

---

## How cable lengths are estimated

For each circuit, the cable starts at the distribution board and goes through the points in placement order. Between two points it:

- goes up from the first point to the cable run height, 30 cm below the ceiling,
- runs horizontally at right angles (along x, then along y),
- goes down to the next point's height.

A 10% reserve is added. This is an **estimate** for ordering material, not a replacement for measuring on site.

---

## Building from source

Requirements: JDK 17 and the Android SDK (or Android Studio Ladybug or newer).

```bash
git clone https://github.com/marinmanev/electricion.git
cd electricion
./gradlew assembleDebug
# APK: app/build/outputs/apk/debug/app-debug.apk
```

Every push to `main` builds the APK on GitHub Actions (`.github/workflows/build.yml`) and publishes it to the **latest** release.

**Stack:** Kotlin 2.0, Jetpack Compose (Material 3), kotlinx.serialization, Android `PdfDocument` and print framework. No network access and no third-party services.

---

## Project structure

```
app/src/main/java/com/electricion/app/
├── MainActivity.kt            App entry: apartments list ↔ editor
├── model/Model.kt             Data: Project, Room, Opening, Pin, Circuit, PanelLayout, PanelDevice
├── data/ProjectStore.kt       Saves each project as JSON in app storage; import/export
├── geo/Geometry.kt            Snapping, wall stretch, areas, nearest wall, cable routes and lengths
├── ui/
│   ├── ProjectListScreen.kt   Apartments list, import
│   ├── EditorScreen.kt        Main editor: tools, views, selection panels, dialogs, undo/redo
│   ├── PlanRenderer.kt        2D plan drawing (screen, PDF and DXF share it)
│   ├── Plan3DView.kt          3D view
│   ├── ConnectionRenderer.kt  Connection diagram of a single point
│   ├── SchematicRenderer.kt   Single-line diagram
│   ├── BoardWiringRenderer.kt Full L/N/PE board schematic
│   ├── CabinetRenderer.kt     Board front view and bill of materials
│   ├── PanelBuilderView.kt    Interactive panel builder
│   ├── PanelLogic.kt          Device catalogue labels, auto panel, bill of materials
│   ├── Labels.kt              Point names, switch and opening labels
│   └── Dialogs.kt             Shared dialogs
└── export/
    ├── PdfExporter.kt         PDF for any page size, sharing
    ├── DxfCanvas.kt           Canvas that records drawings as DXF entities
    ├── DxfExporter.kt         Puts every drawing into one DXF
    └── PlanPrintAdapter.kt    Printing with auto-scaling
app/src/main/res/values/strings.xml     English texts
app/src/main/res/values-bg/strings.xml  Bulgarian texts
```

Every drawing is written once against Android's `Canvas`. The screen, PDF pages, printing and DXF export all reuse the same renderers. DXF works through `DxfCanvas`, which records the lines, circles and text instead of drawing pixels.

---

## Limitations

- Measurements are typed by hand. There is no camera or laser-meter input.
- Cable routes follow placement order and right-angle runs. They're estimates, not routed paths.
- The single-line diagram and board wiring schematic come from the **circuits**. The board front view and bill of materials come from the **panel builder**.
- The diagrams are planning aids. Final installations must follow local regulations (for example Наредба № 3, BDS HD 60364) and be checked by a qualified electrician.
- The APK is a debug build, signed with a debug key.

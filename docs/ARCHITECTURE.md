# Architecture

## Goals

1. **Every number is testable.** Anything that produces a measurement is plain Kotlin in
   `:core:measure`, with no Android or ARCore types, and runs under `./gradlew test` in seconds.
2. **ARCore stays in one place.** Only `:core:ar` imports `com.google.ar.core`. It translates each
   frame into plain data (`ArFrameState`) for everything above it.
3. **Screens are functions of state.** Each screen draws an immutable UI state. The state is made by
   a pure function (`MeasureReducer.reduce`) that is unit tested with hand-built frames. The AR
   overlay is the same idea on the GL side: `OverlayLayout.build` is a pure, tested function.

## Layers

```
 UI            :feature:measure   :feature:history   :feature:settings
               ───────────────────────────────────────────────────────
 Platform      :core:ar (ARCore, GL)     :core:data (files, prefs)     :core:designsystem
               ───────────────────────────────────────────────────────
 Domain        :core:measure  (geometry · draft · units · repository interfaces)
```

Dependencies only point down. Features never depend on each other; `:app` is the only module that
sees all of them, and it wires them together in `AppContainer`.

## The measuring loop

```mermaid
sequenceDiagram
    participant GL as GL thread (MeasureEngine)
    participant VM as MeasureViewModel
    participant UI as MeasureScreen

    loop every camera frame
        GL->>GL: session.update(), draw camera
        GL->>GL: hit-test the centre, AimSolver picks the reticle
        GL->>GL: move pins to their anchors' poses
        GL->>GL: OverlayLayout.build(draft, reticle) and draw pins, lines, lens
        GL-->>VM: ArFrameState (StateFlow)
        VM->>VM: draft.withPinPositions(frame.pinPositions)
        VM->>VM: MeasureReducer.reduce(frame, draft, unit)
        VM-->>UI: MeasureUiState (readout, hints, buttons)
    end
    UI->>VM: onPlacePin()
    VM->>VM: draft.place(reticle) → Added / Closed / Rejected
    VM->>GL: setScene(draft, formatter)
    VM->>GL: setConstraint(...) when the draft's needs change
```

### Who owns what

| State | Owner | Why |
|---|---|---|
| What the user measured (`Draft`) | `MeasureViewModel` | One source of truth, survives the screen, immutable and testable. |
| Drawing pins and lines | `MeasureEngine` | Must use the same frame's matrices as the camera image, or pins lag and wander. |
| Aim, pin anchors, tracking guard | `MeasureEngine` | Updated every frame from ARCore data. Anchored pin positions flow back to the ViewModel through `ArFrameState.pinPositions`. |
| Saved measurements | `MeasurementRepository` | Persisted as 3D points, so units and summaries can be recomputed later. |

### Threading

- `MeasureEngine.onDrawFrame` runs on the GL thread. It is the only code that touches the ARCore
  `Session` or `Frame`, and it draws the camera image and the measurement overlay together.
- The ViewModel hands the engine the current draft (`setScene`) and reticle constraint as
  `@Volatile` immutable values: the engine only ever needs the latest one, and reads it once per
  frame.
- Results leave the GL thread as an immutable `ArFrameState` in a `StateFlow`.

### Sensors

`:core:ar` declares `HIGH_SAMPLING_RATE_SENSORS`. Since Android 12, apps without it receive the
gyroscope and accelerometer at no more than 200 Hz. ARCore fuses those with the camera, and on some
phones (seen on a Galaxy A55) its visual-inertial tracking then never initialises properly: no
planes are found, the camera pose jumps and pins appear to wander.

### Lifecycle

`ArSessionController` creates the ARCore session after the camera permission is granted and Google
Play Services for AR is installed. `ArHost` resumes and pauses it, together with the GL view, with
the screen's lifecycle. The controller and engine live in `AppContainer`, so leaving the measuring
screen for History and coming back keeps the session and its tracking.

## Persistence

Measurements are stored as **raw 3D points plus mode**, never as formatted strings. Changing the unit
in Settings re-renders the whole history, and a better area formula in a future version would apply
to old measurements too. The file format is versioned (`MeasurementFileDto.version`); unknown records
are skipped instead of failing the whole file, and writes go through a temp file and a rename.

## Dependency injection

`AppContainer` builds the graph by hand. With about six long-lived objects, a DI framework would add
build time and indirection without removing real complexity. See
[ADR 0003](adr/0003-manual-dependency-injection.md).

## Testing

| Suite | What it covers |
|---|---|
| `:core:measure` | Ray–plane and ray–line maths, projection round trips, Newell area on tilted polygons, aim selection (plane, feature point, extended plane), jump detection, draft rules (snap-to-close, spacing, undo, anchor refinement), every unit format. |
| `:core:data` | Round trip through the JSON file, rename/delete, corrupt file recovery. |
| `:feature:measure` | The reducer: live readouts, close-shape hint, closed area summary, tracking states, constraints. |
| `:core:measure` overlay | `OverlayLayout`: live segment and label, snap-to-close highlight, closed outlines, points behind the camera. |

What is not covered by automated tests: the ARCore glue in `MeasureEngine`, the GL renderers and
the Compose screens. Those need a physical ARCore phone and are checked by hand.

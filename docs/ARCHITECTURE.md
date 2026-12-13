# Architecture

## Goals

1. **Every number is testable.** Anything that produces a measurement is plain Kotlin in
   `:core:measure`, with no Android or ARCore types, and runs under `./gradlew test` in seconds.
2. **ARCore stays in one place.** Only `:core:ar` imports `com.google.ar.core`. It translates each
   frame into plain data (`ArFrameState`) for everything above it.
3. **Screens are functions of state.** Each screen draws an immutable UI state. The state is made by
   a pure function (`MeasureReducer.reduce`) that is unit tested with hand-built frames.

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
        GL->>GL: apply queued commands (anchor / remove pins)
        GL->>GL: solve reticle, refresh anchors, project to screen
        GL-->>VM: ArFrameState (StateFlow)
        VM->>VM: fold refined pin positions into Draft
        VM->>VM: MeasureReducer.reduce(frame, draft, unit)
        VM-->>UI: MeasureUiState
    end
    UI->>VM: onPlacePin()
    VM->>VM: draft.place(reticle) → Added / Closed / Rejected
    VM->>GL: addPin(id, position) (queued)
    VM->>GL: setConstraint(...) when the draft's needs change
```

### Who owns what

| State | Owner | Why |
|---|---|---|
| What the user measured (`Draft`) | `MeasureViewModel` | One source of truth, survives the screen, immutable and testable. |
| ARCore anchors | `MeasureEngine` | ARCore objects must only be touched on the GL thread. |
| Surface height, tracking guard | `MeasureEngine` | Updated every frame from ARCore data. |
| Saved measurements | `MeasurementRepository` | Persisted as 3D points, so units and summaries can be recomputed later. |

### Threading

- `MeasureEngine.onDrawFrame` runs on the GL thread. It is the only code that touches the ARCore
  `Session`, `Frame` or `Anchor`.
- Commands from the ViewModel (`addPin`, `removePin`, `clearPins`, `resetSurface`) go through a
  `ConcurrentLinkedQueue` and are applied at the start of the next frame.
- The reticle constraint is a single `@Volatile` value: the engine only ever needs the latest one.
- Results leave the GL thread as an immutable `ArFrameState` in a `StateFlow`.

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
| `:core:measure` | Ray–plane and ray–line maths, projection round trips, Newell area on tilted polygons, surface lock fallbacks, jump detection, draft rules (snap-to-close, spacing, undo), every unit format. |
| `:core:data` | Round trip through the JSON file, rename/delete, corrupt file recovery. |
| `:feature:measure` | The reducer: live readouts, close-shape hint, closed area summary, tracking states, constraints. |

What is not covered by automated tests: the ARCore glue in `MeasureEngine` and the Compose screens.
Those need a physical ARCore phone and are checked by hand.

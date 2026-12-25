# Mistar

**A pocket tape measure for Android, built on ARCore.** Point the phone, drop pins, read the number.
Mistar measures straight distances and multi-point paths, the area of any flat shape, and the height
of things standing on a surface, in the unit you choose.

**[Try the measuring rules in your browser](https://arroziqi.github.io/mistar/)**: a simulated 3D room, no
camera needed. The AR itself runs in the Android app.

<p>
  <a href="https://github.com/Arroziqi/mistar/actions/workflows/ci.yml"><img alt="CI" src="https://github.com/Arroziqi/mistar/actions/workflows/ci.yml/badge.svg"></a>
  <img alt="Kotlin" src="https://img.shields.io/badge/Kotlin-2.2-7F52FF?logo=kotlin&logoColor=white">
  <img alt="Jetpack Compose" src="https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?logo=jetpackcompose&logoColor=white">
  <img alt="ARCore" src="https://img.shields.io/badge/ARCore-1.56-34A853?logo=google&logoColor=white">
  <img alt="minSdk" src="https://img.shields.io/badge/minSdk-26-informational">
  <img alt="License" src="https://img.shields.io/badge/license-MIT-lightgrey">
</p>

## What it does

| Mode | How | Result |
|---|---|---|
| **Distance** | Drop a pin, move, drop another. Keep going for a path. | Total length, each segment, live while aiming |
| **Area** | Drop a pin on each corner, then return to the first one to close. | Area, perimeter and every edge |
| **Height** | Pin the base, then tilt up along the vertical guide to the top. | Vertical height |

- **Any unit:** metres, centimetres, millimetres, feet and inches, or inches. Saved measurements
  re-render in whatever unit you pick later.
- **History:** every saved measurement keeps its 3D points, shown as a top-down (or side) diagram.
  Rename, delete or share it as text.
- **Honest status:** the top pill says when a real surface has been found and why tracking is
  struggling (too fast, too dark, plain surface). Mistar never guesses a surface it has not seen.
- **Pins that stay put:** each pin is anchored to the plane or point it was placed on, so it follows
  ARCore's map corrections instead of drifting off.

## Architecture

Mistar is a multi-module Gradle project. The measuring logic is plain Kotlin with no Android or ARCore
dependency, so the maths behind every number is unit tested on the JVM.

```mermaid
graph TD
    app[":app<br/>Activity, DI container, navigation"]
    fm[":feature:measure<br/>camera screen, overlay, ViewModel"]
    fh[":feature:history<br/>list and detail"]
    fs[":feature:settings<br/>units, haptics"]
    ds[":core:designsystem<br/>theme and components"]
    ar[":core:ar<br/>ARCore session, GL loop, MeasureEngine"]
    data[":core:data<br/>JSON history, preferences"]
    m[":core:measure<br/>pure Kotlin: geometry, drafts, units"]

    app --> fm & fh & fs & data
    fm --> ar & ds
    fh --> ds
    fs --> ds
    ar --> m
    ds --> m
    data --> m
```

| Module | Responsibility |
|---|---|
| `:core:measure` | Vectors, rays, projection, polygon area, aim selection, tracking-jump detection, the immutable `Draft` of a measurement, overlay layout, unit formatting, repository interfaces. **JVM only.** |
| `:core:ar` | Owns the ARCore `Session` and runs `MeasureEngine`: one pass per frame that draws the camera image and the measurement over it with the same matrices, and publishes a plain `ArFrameState`. |
| `:core:data` | `FileMeasurementRepository` (atomic JSON file) and `PreferencesSettingsRepository`. |
| `:core:designsystem` | `MistarTheme` and the glass components drawn over the camera. |
| `:feature:*` | One screen each. State is produced by pure functions (`MeasureReducer`) and exposed by ViewModels. |
| `:app` | Wires everything together in `AppContainer`. |

More detail:

- [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md): layers, data flow and threading.
- [docs/AR_PIPELINE.md](docs/AR_PIPELINE.md): how a camera frame becomes a measurement.
- [docs/adr](docs/adr): the decisions behind the design, and the alternatives that were rejected.

## Download

Get the APK from the [latest release](https://github.com/Arroziqi/mistar/releases/latest) and open it on an
[ARCore-supported phone](https://developers.google.com/ar/devices) with Android 8.0 or newer. Android asks
you to allow installs from your browser or file manager the first time.

## Build and run

Requirements: Android Studio (or JDK 17+ and the Android SDK) and an
[ARCore-supported phone](https://developers.google.com/ar/devices).

```bash
./gradlew test            # unit tests, no device needed
./gradlew installDebug    # build and install on a connected phone
```

The app asks for the camera and, if needed, installs Google Play Services for AR on first launch.

To see what the AR engine sees, turn on its once-a-second diagnostics (camera pose, point cloud size,
hits under the lens, pins) and read them while measuring:

```bash
adb shell setprop log.tag.MistarAR DEBUG
adb logcat -s MistarAR
```

## Tips for accurate readings

- Sweep the phone slowly over the surface first, until the pill says **Surface ready**. A solid lens
  sits on a detected plane; a dashed one on a feature point or past a plane's edge, which is less
  accurate.
- Textured surfaces (wood, carpet, tiles) track far better than plain white or glossy ones.
- Keep pins within a few metres. Beyond 8 m the lens hides rather than show a made-up number.
- For height, start at the exact point where the object meets the floor or table.

Phone AR is typically accurate to a centimetre or two over a metre in good conditions. Mistar is a
quick estimate, not a substitute for a tape measure when it matters.

## Project layout

```
core/
  measure/        pure Kotlin + tests
  ar/             ARCore + OpenGL
  data/           persistence + tests
  designsystem/   Compose theme + components
feature/
  measure/        camera screen + reducer tests
  history/
  settings/
app/              entry point and DI
docs/             architecture, AR pipeline, ADRs
site/             landing page and browser demo (GitHub Pages)
```

## Contributing

Issues and pull requests are welcome. See [CONTRIBUTING.md](CONTRIBUTING.md) for the ground rules.

## License

[MIT](LICENSE) © 2026 Ahmad Arroziqi

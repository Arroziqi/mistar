# 0006. Aim at what ARCore hit, and anchor pins to it

**Status:** accepted. Supersedes the "fixed world points" part of
[0005](0005-draw-overlay-in-the-camera-frame.md); drawing the overlay in the camera frame stays.

## Context

Field tests on a Galaxy A55, with per-second diagnostics from the engine, showed three problems with
the earlier design:

- **One surface height for the whole scene.** A `SurfaceLock` kept a single height and intersected
  the aiming ray with an infinite plane at that height. That works for a floor seen from standing
  height. On a desk it does not: ARCore found planes for the laptop, the desk and the floor, from a
  few centimetres to half a metre apart, and the locked height followed whichever was hit last. Pins
  landed on the wrong one, floated above or below what was under the lens, and slid as the phone
  moved.
- **A guessed height.** With no surface after 20 s the lock assumed one 1.3 m below the phone. At a
  desk that put pins a metre under the table, where they moved with the camera.
- **Fixed world points.** ARCore corrects its map as it learns the scene; on a poorly textured
  surface the log showed the camera and a plane shift together by about 25 cm. Pins kept as fixed
  coordinates were left behind by that correction.

## Decision

- The aim comes from `Frame.hitTest` at the screen centre. [`AimSolver`](../../core/measure/src/main/kotlin/io/github/arroziqi/mistar/core/measure/geometry/AimSolver.kt)
  (pure Kotlin, unit tested) prefers a detected plane under the lens, then a feature point with an
  estimated normal, and only then extends **the plane aimed at last** past its edge. There is no
  scene-wide height and no guessed height.
- Every pin is backed by an ARCore anchor created on the trackable the lens was on when it was placed
  (`Trackable.createAnchor`), or a free anchor otherwise. Each frame the engine moves pins to their
  anchors' poses and publishes them in `ArFrameState.pinPositions`; the ViewModel folds them into the
  draft with `Draft.withPinPositions`, so the numbers follow too.
- The session asks for a 30 fps camera configuration without a depth sensor, at the highest texture
  resolution on offer, instead of ARCore's default.

## Consequences

- Each pin lands on the surface actually under the lens, so a laptop on a desk measures as a laptop.
- Pins follow ARCore's map corrections instead of being left behind.
- The lens can disappear on a surface ARCore has not seen yet; the user is asked to sweep the phone
  until a plane is found. That is slower than a guess, and honest.
- Anchors cost tracking resources. The engine keeps one per pin and releases it as soon as the pin is
  undone, cleared or saved.
- A real relocalisation (a camera jump beyond any hand movement) still clears the measurement, as
  before: anchors cannot repair a world that was replaced.

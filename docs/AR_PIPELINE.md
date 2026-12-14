# From camera frame to measurement

This document follows one frame through `MeasureEngine` and explains each step's maths. Each step
links to the pure-Kotlin class in `:core:measure` that does the work and has its own tests.

## 1. Camera and matrices

ARCore gives the camera pose, a projection matrix and a view matrix every frame. Mistar multiplies
them once into a view-projection matrix and wraps it in a
[`Projector`](../core/measure/src/main/kotlin/io/github/arroziqi/mistar/core/measure/geometry/Projector.kt):

- `project(world)` maps a 3D point to screen pixels. It returns `null` for points behind the camera
  (clip-space `w ≤ 0`), so pins behind you are hidden instead of mirrored onto the screen.
- `rayThrough(x, y)` does the reverse. It un-projects the pixel at the near and far clip planes with
  the inverted matrix and returns the ray between them. `centerRay()` is the aiming ray.

## 2. Aiming

The aim is whatever ARCore actually found under the lens. Each frame the engine hit-tests the screen
centre and keeps two kinds of hit: a point inside the polygon of a tracked, upward-facing plane, and
a tracked feature point with an estimated surface normal.
[`AimSolver`](../core/measure/src/main/kotlin/io/github/arroziqi/mistar/core/measure/geometry/AimSolver.kt)
then picks, in order of trust:

| Source | When | Lens |
|---|---|---|
| Detected plane | A plane is under the lens | Solid |
| Feature point | No plane under the lens, but a feature point is | Dashed |
| Extended plane | Nothing under the lens; a plane was aimed at before | Dashed: the ray meets **that** plane's height past its mapped edge |

There is no single surface height for the whole scene and no guessed height. A laptop on a desk has
surfaces a few centimetres apart, and one shared height would drop pins on the wrong one
([ADR 0006](adr/0006-aim-at-hits-and-anchor-pins.md)). Until a plane has been aimed at, the status pill
says the app is still searching.

Hits closer than 8 cm to the lens are ignored as misreads, and the reticle hides beyond 8 m, where
phone tracking error is larger than the thing being measured.

Once a measurement has started, a `ReticleConstraint` can narrow the aim:

| Constraint | Used when | Maths |
|---|---|---|
| `Free` | Nothing placed yet, or distance mode | `AimSolver`, as above |
| `HorizontalPlane(y)` | Area mode after the first corner | A plane hit at the same height if there is one, else ray ∩ plane `y`, so every corner lies in one plane |
| `VerticalLine(base)` | Height mode after the base pin | Closest point on the vertical line through the base to the ray |

[`Ray.intersectHorizontalPlane`](../core/measure/src/main/kotlin/io/github/arroziqi/mistar/core/measure/geometry/Ray.kt)
solves `origin.y + t·dir.y = planeY`. It rejects rays that are nearly parallel to the plane (slope
below 0.02) because the hit point would race off to the horizon with tiny hand movements.

`Ray.closestPointOnVerticalLine` treats the pole as a second line `base + s·up` and solves for the
pair of closest points between the two lines. The point on the pole is the aim. That makes height
feel natural: tilting the phone up slides the lens up the pole, even though the ray never exactly
touches it.

## 3. Pins

When the user taps **+**, the ViewModel asks the immutable
[`Draft`](../core/measure/src/main/kotlin/io/github/arroziqi/mistar/core/measure/draft/Draft.kt)
whether the point is acceptable:

- **Too close:** within 1 cm of the previous pin, it is rejected (a double tap).
- **Close the shape:** in area mode with at least three corners, a tap near the first corner closes
  the polygon. The snap radius is 20 cm, but never more than 35 % of the shortest edge. That stops
  small shapes from closing by accident.
- **Full:** height takes exactly two pins.

An accepted pin is backed by an ARCore anchor, created on the plane or feature point the lens was on
when it was placed (a free anchor otherwise). ARCore keeps correcting its map while the phone moves,
by tens of centimetres on a plain surface, and it moves anchors with every correction. Each frame the
engine moves every pin to its anchor's pose and publishes the positions in `ArFrameState.pinPositions`;
the ViewModel folds them into the draft with `Draft.withPinPositions`, so the numbers follow the pins.
Moves under a millimetre are ignored, so a still scene does not churn the UI.

## 4. Tracking jumps

Sometimes ARCore relocalises and the whole world shifts. Pins placed before that are no longer in
the right place.
[`TrackingGuard`](../core/measure/src/main/kotlin/io/github/arroziqi/mistar/core/measure/geometry/TrackingGuard.kt)
watches the camera position. A jump of more than 30 cm in one frame (plus 6 cm per frame of lost
tracking in between) counts as a reset: anchors cannot repair a world that was replaced. The engine
forgets the plane it was extending, and the ViewModel clears the pins and tells the user to measure again. A silently wrong number is worse than
none.

## 5. The numbers

[`Readout.of(draft)`](../core/measure/src/main/kotlin/io/github/arroziqi/mistar/core/measure/draft/Readout.kt)
computes everything from the pins' 3D positions:

- **Length:** the sum of the segment lengths in 3D.
- **Area:** Newell's method. It sums the cross products of consecutive vertices and halves the
  length of the result. That gives the true area of a planar polygon in any orientation, not just
  its shadow on the floor.
- **Height:** the vertical difference between the two pins.

[`MeasureFormatter`](../core/measure/src/main/kotlin/io/github/arroziqi/mistar/core/measure/units/MeasureFormatter.kt)
turns metres into the chosen unit. Feet and inches are rounded once, to tenths of an inch, before
being split, so a value never shows as `4′ 12.0″`.

## 6. Drawing

Everything is drawn with OpenGL, in the same frame and with the same matrices as the camera image,
so pins stay glued to the scene however fast the phone moves.

1. [`CameraBackgroundRenderer`](../core/ar/src/main/kotlin/io/github/arroziqi/mistar/core/ar/render/CameraBackgroundRenderer.kt)
   draws the camera image from an external OES texture, with the UVs ARCore provides for the
   current display rotation.
2. [`OverlayLayout.build`](../core/measure/src/main/kotlin/io/github/arroziqi/mistar/core/measure/overlay/OverlayLayout.kt)
   (pure Kotlin, unit tested) projects the draft's pins with this frame's `Projector` and decides
   the segments, labels, live segment to the lens and the area fill.
3. [`OverlayRenderer`](../core/ar/src/main/kotlin/io/github/arroziqi/mistar/core/ar/render/OverlayRenderer.kt)
   tessellates them into triangles and draws them with a flat-colour shader. Area fills use a
   stencil pass so concave outlines fill correctly. Labels are rendered once per distinct text into
   textures with Android's `Canvas`.

The Compose UI around it (status, readout card, buttons) only shows numbers and controls, where a
frame of delay is invisible.

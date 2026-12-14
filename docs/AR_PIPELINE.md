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

## 2. Finding the surface height

Pins should land on a real surface even where ARCore has not mapped a plane yet. The
[`SurfaceLock`](../core/measure/src/main/kotlin/io/github/arroziqi/mistar/core/measure/geometry/SurfaceLock.kt)
keeps one height `y` for the surface being measured. Its sources, from most to least trusted:

| Source | When | How |
|---|---|---|
| Detected plane | A horizontal, upward-facing plane is hit at the screen centre | Its height, if it is large enough and a plausible distance below the camera |
| Feature points | No plane yet, but feature points are hit | The median height of the last 10 samples, once 6 of them agree within 3 cm |
| Estimate | Nothing found after 600 tracked frames (about 20 s at 30 fps) | 1.3 m below the camera (a phone held at chest height) |

A better source always replaces a worse one, and the status pill tells the user which one is in use.

## 3. Aiming

Mistar does not use `Frame.hitTest` for the aiming point. Hit tests only return points on mapped
geometry, so the lens would vanish whenever it moves past the edge of a detected plane. Instead the
engine intersects its own centre ray with geometry chosen by a `ReticleConstraint`:

| Constraint | Used when | Maths |
|---|---|---|
| `Free` | Nothing placed yet, or distance mode | Detected plane hit if there is one, else ray ∩ horizontal plane at the locked height |
| `HorizontalPlane(y)` | Area mode after the first corner | Ray ∩ plane `y`, so every corner lies in one plane and the area is exact for that plane |
| `VerticalLine(base)` | Height mode after the base pin | Closest point on the vertical line through the base to the ray |

[`Ray.intersectHorizontalPlane`](../core/measure/src/main/kotlin/io/github/arroziqi/mistar/core/measure/geometry/Ray.kt)
solves `origin.y + t·dir.y = planeY`. It rejects rays that are nearly parallel to the plane (slope
below 0.02) because the hit point would race off to the horizon with tiny hand movements.

`Ray.closestPointOnVerticalLine` treats the pole as a second line `base + s·up` and solves for the
pair of closest points between the two lines. The point on the pole is the aim. That makes height
feel natural: tilting the phone up slides the lens up the pole, even though the ray never exactly
touches it.

The reticle hides beyond 8 m, where phone tracking error is larger than the thing being measured.

## 4. Pins

When the user taps **+**, the ViewModel asks the immutable
[`Draft`](../core/measure/src/main/kotlin/io/github/arroziqi/mistar/core/measure/draft/Draft.kt)
whether the point is acceptable:

- **Too close:** within 1 cm of the previous pin, it is rejected (a double tap).
- **Close the shape:** in area mode with at least three corners, a tap near the first corner closes
  the polygon. The snap radius is 20 cm, but never more than 35 % of the shortest edge. That stops
  small shapes from closing by accident.
- **Full:** height takes exactly two pins.

An accepted pin is a fixed point in ARCore's world coordinates. Mistar does not use ARCore anchors
for pins: an anchor placed where ARCore has not mapped geometry yet keeps being corrected as the
map changes, and on a phone that reads as pins wandering
([ADR 0005](adr/0005-draw-overlay-in-the-camera-frame.md)).

## 5. Tracking jumps

Sometimes ARCore relocalises and the whole world shifts. Pins placed before that are no longer in
the right place.
[`TrackingGuard`](../core/measure/src/main/kotlin/io/github/arroziqi/mistar/core/measure/geometry/TrackingGuard.kt)
watches the camera position. A jump of more than 30 cm in one frame (plus 6 cm per frame of lost
tracking in between) counts as a reset. The engine then releases the surface lock, and the
ViewModel clears the pins and tells the user to measure again. A silently wrong number is worse than
none.

## 6. The numbers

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

## 7. Drawing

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

# 0005. Draw the overlay in the camera frame, with fixed world points

**Status:** accepted. Supersedes [0002](0002-compose-overlay-instead-of-gl.md). The decision to keep
pins as fixed world points is superseded by [0006](0006-aim-at-hits-and-anchor-pins.md).

## Context

The first version drew pins and lines with a Compose `Canvas` over the `GLSurfaceView`, and kept
each pin as an ARCore `Anchor` whose refined pose was read back every frame.

On a real phone (Galaxy A55) the pins visibly wandered after being placed:

- The camera image and the Compose overlay reach the screen through different paths: the
  `SurfaceView` is composed by the system directly, while Compose waits for the main thread and the
  app window. The overlay ended up one to three frames behind the image, so every movement of the
  phone dragged the pins along before they settled.
- Anchors created where ARCore has no mapped geometry yet keep being corrected as the map changes,
  which adds slow drift on top.

## Decision

- `MeasureEngine` receives the whole `Draft` (`MeasureSession.setScene`) and draws it itself, on
  the GL thread, right after the camera image, using the projection and view matrices of that same
  frame. `OverlayRenderer` tessellates pins, lines, fills and the lens into triangles; labels are
  rendered to textures once per distinct text.
- What to draw is decided by a pure function, `OverlayLayout.build`, in `:core:measure`, so it is
  still unit tested without a device.
- Pins are fixed world points. No anchors.

## Consequences

- Pins stay fixed to the scene while the phone moves.
- The GL code is larger: a tessellator, two small shaders, a stencil pass for concave areas and a
  label texture cache.
- If ARCore corrects its map a lot (a long session, walking far), fixed points can end up a few
  centimetres off. The tracking-jump guard still clears pins after a real relocalisation.

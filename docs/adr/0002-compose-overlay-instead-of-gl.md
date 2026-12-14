# 0002. Draw the measurement overlay with Compose, not OpenGL

**Status:** superseded by [0005](0005-draw-overlay-in-the-camera-frame.md). On a device the overlay lagged the camera image by one to three frames, which made pins wander.

## Context

Pins, lines and labels must be drawn over the camera. Drawing them in OpenGL puts them in real 3D
with correct occlusion, but text in GL needs a glyph atlas, and every visual change means shader
work.

## Decision

OpenGL draws only the camera background. `MeasureEngine` projects every pin, the reticle and the
height guide to screen pixels each frame. `MeasureOverlay` draws them with a Compose `Canvas`.

## Consequences

- Labels use normal Compose text, theme colours and accessibility tooling.
- The overlay is a pure function of `MeasureUiState`, so how a screen looks depends only on its state.
- Lines are drawn in 2D, so they are never hidden behind real objects. For a measuring tool that is
  a feature: a measurement should stay visible.
- The overlay can lag the camera image by up to one frame. At 30 fps this is not visible.

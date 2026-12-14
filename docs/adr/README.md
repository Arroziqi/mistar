# Architecture decision records

Short notes on decisions that shape the code, and what was given up for them.

| # | Decision |
|---|---|
| [0001](0001-pure-kotlin-measure-core.md) | Keep the measuring maths in a pure-Kotlin module |
| [0002](0002-compose-overlay-instead-of-gl.md) | ~~Draw the measurement overlay with Compose, not OpenGL~~ (superseded by 0005) |
| [0003](0003-manual-dependency-injection.md) | Manual dependency injection |
| [0004](0004-store-points-not-results.md) | Store raw 3D points, not formatted results |
| [0005](0005-draw-overlay-in-the-camera-frame.md) | Draw the overlay in the camera frame (its fixed world points are superseded by 0006) |
| [0006](0006-aim-at-hits-and-anchor-pins.md) | Aim at what ARCore hit, and anchor pins to it |

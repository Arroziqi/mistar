# 0001. Keep the measuring maths in a pure-Kotlin module

**Status:** accepted

## Context

AR measuring bugs are usually maths bugs: a sign in a ray intersection, an area computed in the
wrong plane, a rounding error in feet and inches. With the maths inside ARCore-dependent classes,
each one could only be found on a physical phone.

## Decision

All geometry, measurement rules and formatting live in `:core:measure`, a `kotlin("jvm")` module
with no Android or ARCore dependency. It has its own small `Vec3`, `Mat4` and `Projector` instead of
ARCore's `Pose` or Android's `Matrix`. `:core:ar` converts ARCore types at the boundary.

## Consequences

- The maths has fast JVM unit tests that run in CI without an emulator.
- About 100 lines of matrix code are written by hand instead of borrowed from `android.opengl.Matrix`.
  They are covered by projection round-trip tests.
- The domain can be reused on another platform or AR SDK by writing a new `:core:ar`.

# 0004. Store raw 3D points, not formatted results

**Status:** accepted

## Context

A saved measurement could store its formatted result ("2.35 m²") or the geometry it came from.

## Decision

Store mode, the pins' 3D positions and whether the shape was closed. Compute the readout when it is
displayed.

## Consequences

- Changing the unit re-renders the whole history.
- History can draw each measurement's shape (`PlanView`).
- A fix to a formula fixes old measurements too.
- The positions are in ARCore's session coordinates, which mean nothing after the session ends.
  They are only ever used relative to each other, so this does not matter.

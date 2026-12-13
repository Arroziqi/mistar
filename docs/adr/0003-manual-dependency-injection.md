# 0003. Manual dependency injection

**Status:** accepted

## Context

The app has about six long-lived objects: two repositories, the AR session controller, the engine,
and the dependencies handed to each feature.

## Decision

`AppContainer`, created in `MistarApp.onCreate`, builds them with `by lazy`. Features receive what
they need through constructor parameters and small factory functions. No Hilt, Koin or Dagger.

## Consequences

- No annotation processing or generated code. The whole graph is in one readable file.
- If the graph grows past a couple of dozen objects, or needs scoped lifetimes, revisit this and
  move to Hilt. The constructors already take their dependencies, so the change is mechanical.

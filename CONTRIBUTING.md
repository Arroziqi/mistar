# Contributing to Mistar

Thanks for taking the time. Mistar is small on purpose, and these rules keep it that way.

## Before you start

- For anything larger than a bug fix, open an issue first so the approach can be agreed.
- Read [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) and the [ADRs](docs/adr). A change that goes
  against an ADR should come with a new ADR that supersedes it.

## Ground rules

- **Dependencies point down.** `:feature:*` → `:core:*`, never feature to feature. Only `:core:ar`
  imports `com.google.ar.core`.
- **Numbers are tested.** Anything that produces or changes a measurement belongs in
  `:core:measure` (plain Kotlin, no Android types) and comes with a unit test.
- **State is immutable.** Screens render a UI state built by a pure reducer; the `Draft` of a
  measurement returns a new copy on every change.
- **Comments say why.** Code says what it does; a comment explains a decision, a trade-off or a
  device quirk that is not obvious from the code.
- Formatting follows [.editorconfig](.editorconfig) (4 spaces, 120 columns, trailing commas).

## Checks

```bash
./gradlew test assembleDebug
```

CI runs the same on every push and pull request. Changes to `:core:ar` cannot be unit tested; say in
the pull request which phone you tried them on and what you measured.

## Commits

One logical change per commit, with a message that says what changed and why, in the imperative
("Anchor pins to the plane they were placed on").

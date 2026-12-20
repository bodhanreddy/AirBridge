# Android and Windows only: design

Date: 2026-12-20. Scope: repository layout, build and release workflows, README and docs. No app behavior changes.

## Why

The owner runs only the Android and Windows apps. The iOS, macOS and Linux apps are in the repo, are built by the release
workflow, and fill the README and docs, but nobody on this fork touches them. They make the repo large, slow the release
workflow, and make the README describe things this fork does not ship.

## Goals

1. Delete the `iOS/`, `macOS/` and `linux/` folders and everything that exists only for them.
2. Keep Android and Windows building, testing and behaving exactly as they do now.
3. Rewrite the README for this fork: Android and Windows, credit to upstream, AGPL kept.
4. After every green build of `main`, the Fork build workflow publishes a GitHub Release with the APK and the
   Windows exes, and rewrites the README's download links to that release.
5. Keep the shared tooling (`tools/i18n`, `tools/release`) and `release.yml` working for two apps instead of five.

## Non-goals

- No change to `docs/protocol.md` or `docs/airweb.md`. They are the shared spec; the `plat` values for other systems
  stay valid, and upstream builds can still be paired with.
- No change inside `android/` or `windows/` source except two comments that point at a deleted file.
  86 source files there mention other systems (key maps for controlling a Mac, `plat` values, the Windows iPhone link
  `IPhoneLink.cs` and `Ancs.cs`). That is peer compatibility. Nothing here can be compiled, so it is left alone.
- No pruning of `i18n/*.json` or `Words.json`. Regenerating them could drop a key Windows looks up dynamically.
- No in-app updater change. The apps keep pointing at this fork's `updates` branch, so a release here does not make them
  update by themselves.

## Anti-goals

- An Android or Windows build that breaks because a script or workflow still names a deleted folder.
- A README that links to a release that does not exist, or a workflow that publishes from a red build.
- A workflow that loops on its own README commit.

## Constraints

- Nothing here could be compiled or run. Every change is untested until the Fork build run on this branch is green.
- The Android signing key lives in the Actions cache. Moving downloads from the run page to Releases hides the run's
  warning about a new key, so the release notes must carry it.
- Android string keys stay stable. This change touches none.

## Approaches

1. **Delete everything and rewrite all tooling.** Cleanest, but means editing 86 source files with no compiler.
2. **Delete the three apps and what only they use; patch shared tooling; leave in-app peer code.** Mechanical, and
   every remaining edit is a build script, a doc or a workflow. *Chosen.*
3. **Keep the folders, just stop building them.** Does not meet the goal.

For releases: a release per build of `main` (tag `build-<run number>`, marked latest) against a single rolling
release that is replaced each time. Per-build was chosen because the owner asked for the README links to change with
each build, and it keeps older builds downloadable. Old releases are not pruned automatically.

## Left to the builder

The exact README wording, and the layout of the release notes.

# Android and Windows only: implementation plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Remove the iOS, macOS and Linux apps, rewrite the README, and make the Fork build workflow publish a release and update the README links.

**Architecture:** Delete the three app folders and their platform-only tooling, patch the shared scripts that name them, extend `fork-build.yml` with a `release` job that runs only on green `main` builds, and drive the README edit from a small script that can be run here.

**Tech Stack:** GitHub Actions, bash, Python 3, `gh` CLI.

**Spec:** `docs/superpowers/specs/2026-12-20-android-windows-only-design.md`

## Global Constraints

- Android and Windows source files are not edited, except the two comments in Task 4.
- Branch `claude/android-windows-only`; PR against the fork's `main`; never push to upstream.
- Every commit ends with the two attribution lines the session gave; the PR body ends with its own two lines.
- The PR description lists every change as untested.
- Asset names stay `AirBridge-Android.apk`, `AirBridge-Windows-x64.exe`, `AirBridge-Windows-ARM64.exe`.

## Review Focus

- `tools/i18n/build.py` and `collect.py` must not crash on missing folders (checked by compiling and a dry read).
- The release job must never run on a branch other than `main`, or when a job before it failed.
- The README script must fail loudly when its markers are missing, not leave the README stale.
- The bot's README commit must not trigger another build (`[skip ci]`, and `GITHUB_TOKEN` pushes do not trigger runs).
- A build with a freshly generated Android key must say so on the release page.

## File structure

| Path | Change |
|---|---|
| `iOS/`, `macOS/`, `linux/` | delete |
| `i18n/apple.json`, `docs/airbridge.jpg` | delete |
| `tools/release/sign_macos.sh`, `start_linux.sh`, `tools/i18n/wrap_swift.py`, `wrap_rs.py` | delete |
| `tools/i18n/build.py`, `collect.py` | patch: Windows and AirWeb outputs only |
| `tools/release/set_version.sh`, `check_version.sh`, `make_list.py`, `secrets.sh` | patch: Android and Windows only |
| `tools/release/update_readme_links.py` | create: rewrites the README download block |
| `.github/workflows/release.yml` | patch: drop `linux` and `apple` jobs and their references |
| `.github/workflows/fork-build.yml` | patch: `release` job, `new_key` output |
| `README.md`, `llms.txt`, `SECURITY.md`, `.github/release-notes.md` | rewrite or trim |
| `docs/building.md`, `what-works-where.md`, `fork-builds.md`, `releasing.md` | trim or extend |

## Task 1: Delete the three apps and their platform-only files

- [ ] **Step 1:** `git rm -r -q iOS macOS linux i18n/apple.json docs/airbridge.jpg tools/release/sign_macos.sh tools/release/start_linux.sh tools/i18n/wrap_swift.py tools/i18n/wrap_rs.py`
- [ ] **Step 2:** Confirm `git ls-files iOS macOS linux` prints nothing and `android/` and `windows/` file counts are 517 and 236.
- [ ] **Step 3:** Commit `repo: remove the iOS, macOS and Linux apps`.

## Task 2: Patch the shared tooling

**Interfaces:**
- Produces: `tools/release/update_readme_links.py <repo> <tag> <build_number> <sha> <date>` rewrites the text between `<!-- download-links:start -->` and `<!-- download-links:end -->` in `README.md`; exits 1 if either marker is missing.

- [ ] **Step 1:** `build.py`: Words.json output list is only `windows/AirBridge/Words.json`; AirWeb outputs are `PAGE` and `windows/AirBridge/AirWeb/airweb.html`; delete the `apple.json` block and the `strings(...)` calls.
- [ ] **Step 2:** `collect.py`: drop the Swift and Rust globs, the `apple.json` loop and the Linux lists loop; keep adding `Starts With`, `Ends With`, `Contains`.
- [ ] **Step 3:** `set_version.sh` and `check_version.sh`: Android and Windows lines only. `make_list.py`: `FILES` holds `android`, `windows-x64`, `windows-arm64`. `secrets.sh`: remove the Mac certificate block and the two `MAC_CERT_*` secrets.
- [ ] **Step 4:** Create `update_readme_links.py` with the interface above.
- [ ] **Step 5:** Run `python3 -m py_compile` on every Python file under `tools/` and `bash -n` on every `.sh`; run the README script on a copy of a README with markers (expect new links) and one without (expect exit 1).
- [ ] **Step 6:** Commit `repo: make the shared tooling Android and Windows only`.

## Task 3: Workflows

- [ ] **Step 1:** `release.yml`: remove jobs `linux` and `apple`; `publish.needs` becomes `[version, android, windows, windows-starts]`; the key check loop covers only the Android and Windows `UpdateList` files; header and `offer_to` text say Android and Windows.
- [ ] **Step 2:** `fork-build.yml`: give the Sign step `id: sign`, write `new_key=true` to `$GITHUB_OUTPUT` where it generates a key, expose it as an `android` job output.
- [ ] **Step 3:** Add job `release`: `needs: [android, windows, windows-starts]`; `if: github.ref == 'refs/heads/main'`; `permissions: contents: write`; its own `concurrency` group with `cancel-in-progress: false`. It downloads both artifacts, writes `SHA256SUMS.txt` and notes, runs `gh release create build-<run_number> --target $GITHUB_SHA --latest` with the three files, then runs `update_readme_links.py` on a fresh checkout of `main` and pushes with `[skip ci]`. A failed README push is a warning, not a failure.
- [ ] **Step 4:** Parse both files with `python3 -c "import yaml; yaml.safe_load(open(f))"`.
- [ ] **Step 5:** Commit `repo: publish a release per build and update README links`.

## Task 4: README and docs

- [ ] **Step 1:** Rewrite `README.md` for this fork with the two markers around the download table.
- [ ] **Step 2:** Update `docs/building.md`, `what-works-where.md` (Android and Windows columns only), `fork-builds.md` (Releases), `releasing.md`, `SECURITY.md`, `llms.txt`, `.github/release-notes.md`.
- [ ] **Step 3:** In `windows/AirBridge/Phone/Ancs.cs` and `windows/AirBridge.PhoneTests/Program.cs`, remove the pointer to `linux/crates/features/src/ancs.rs` from the comments. Comments only.
- [ ] **Step 4:** Commit `repo: new README and docs for the Android and Windows fork`.

## Task 5: Verify and open the PR

- [ ] **Step 1:** `git grep -n -i -E '(iOS|macOS|linux)/|xcodebuild|cargo|AppImage|\.dmg|\.ipa|sign_macos|start_linux|apple\.json'` outside `docs/protocol.md`, `docs/airweb.md`, `docs/superpowers/` and `i18n/` returns nothing that points at a deleted path.
- [ ] **Step 2:** Push the branch (the Fork build runs on `claude/**`), open the PR against `bodhanreddy/AirBridge` `main`, description lists everything as untested.

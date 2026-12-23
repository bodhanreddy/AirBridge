# Trim Settings and the Dead Updater Implementation Plan

**Goal:** Remove the Settings options (audit 2026-12-21) the owner does not need, plus the dead updater, release.yml and the pizza row, without touching the four things the owner keeps.

**Architecture:** Remove UI rows and, where a row only exists to switch a feature that cannot work on this fork (updater), the feature with it. Behaviour defaults, protocol and persisted setting values are left as they are.

**Tech Stack:** Kotlin/Compose (Android, flavors sideload and play), C# WPF (Windows), GitHub Actions.

**Spec:** the owner's request of 2026-12-23: "keep visible to nearby phones, AirWeb, keyboard shortcuts, connect to a Mac or PC; I'm okay with the rest".

## Global Constraints

- Keep: *Visible to nearby phones*, the AirWeb row and Devices-screen AirWeb button, the *Keyboard shortcuts* page, *Connect to a Mac or PC…*, and the iPhone row.
- No behaviour defaults change (PaymentPause stays default on, input hooks untouched, protocol untouched).
- Android string keys stay: no string is deleted from any locale.
- Nothing can be compiled here; CI (Fork build) is the only check.

## Owner's calls kept (deviations, easy to flip)

Frosted glass (performance toggle), Display arrangement and Capture keyboard in full screen (mechanics of the kept Connect workflow), Ring on this PC and Talk on this PC (Ring only shows when phone calls are on; Talk is already hidden unless call audio is supported). Unlock: only the Settings section is removed; the phone-unlock engine stays.

## Review Focus

- A removed row leaves an unused variable or import that breaks the build (Windows tests use TreatWarningsAsErrors; the app project is checked by CI).
- Removing the Android sideload manifest also removes `REQUEST_INSTALL_PACKAGES`; nothing else may rely on it.
- `ShortcutsLikeThisPc` stays editable in the Keyboard guide and the mirror window after its tray row goes.
- The CI release job and README bot must not depend on any deleted file.

## Task 1: Android

**Files:** modify `ui/settings/SettingsScreen.kt`, `ui/settings/ClipboardSettings.kt`, `ui/devices/DevicesScreen.kt`; delete `sideload/.../update/*`, `play/.../update/UpdateCard.kt`, `testSideload/.../update/UpdateListTest.kt`, `sideload/AndroidManifest.xml`.

- [ ] Settings: remove Invert x/y rows and their two `remember` vars, OS-gestures row, `MirrorTrustSection()`, `UnlockSection()`, the `pp_secure` row, `AdvancedSection()`, `UpdateSwitch()`, the pizza row. Keep a divider only between rows that remain.
- [ ] Clipboard: remove `ScreenshotsRow()` call and its divider (leave the function out too).
- [ ] Devices: remove `UpdateCard()` item.
- [ ] Delete the updater files and the sideload manifest.

## Task 2: Windows

**Files:** modify `App.xaml.cs`, `TrayPopupControl.xaml`, `TrayPopupControl.xaml.cs`, `UiSettings.cs`; delete `Update/`.

- [ ] Remove `Update.Updater.Start()`, the `UpdatePanel`, the update-check row, its wiring, `ShowUpdate`/`QueueUpdate`, the `Detach` line and `UiSettings.UpdateCheck`.
- [ ] Remove the "Tidy up finished transfers" row and `ToggleCardAutoHide_Click` and the `AutoHideSwitch` line.
- [ ] Remove the "Shortcuts like this PC" tray row, `HomeKeysSwitch` line and `ToggleHomeKeys_Click`.

## Task 3: Repo and docs

- [ ] Delete `release.yml`, `docs/releasing.md`, `.github/release-notes.md`, `.github/FUNDING.yml`, `tools/release/make_list.py`, `secrets.sh`, `signed_apk.sh`. Keep `set_version.sh`, `check_version.sh`, `update_readme_links.py`.
- [ ] Fix README (privacy paragraph), `llms.txt`, `docs/fork-builds.md` where they mention the updater or the `updates` branch.

## Task 4: Verify

- [ ] `git grep` for every removed identifier returns nothing outside strings and docs history.
- [ ] actionlint on workflows; no workflow references a deleted file.
- [ ] Push, open PR (changes listed untested), read the Fork build result.

## Plan check against the goal

| Owner's ask | Covered by |
|---|---|
| Keep nearby-phones, AirWeb, keyboard shortcuts, Connect to Mac/PC | Global Constraints; no task touches those rows |
| Rest of the audit's unnecessary/rare options gone | Tasks 1 and 2 |
| Pending: delete release.yml, remove pizza | Tasks 3 and 1 |
| Performance priority | Updater network checks removed; no hook or default changes |

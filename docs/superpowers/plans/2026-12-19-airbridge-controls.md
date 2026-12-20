# AirBridge controls Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Add Stop/Quit/Pause, a per-device "allow files" switch, an in-app Send button on Android and a QR-only pairing option to the Android and Windows apps, built by GitHub Actions on the owner's fork.

**Architecture:** Each rule lives in a small pure unit with a test (Android JUnit, Windows console test project) and is enforced at the one existing choke point: `AirBridgeService.shouldRun` and the file-offer/send entry points. The only wire change is the `xfer_reject` reason `denied`. A new fork workflow compiles and tests everything, because nothing can be built where this was written.

**Tech Stack:** Kotlin/Compose (Gradle, JUnit4), C# .NET 8 WPF (console test projects, `dotnet run`), GitHub Actions.

**Spec:** `docs/superpowers/specs/2026-12-19-airbridge-controls-design.md`

## Global Constraints

- Android and Windows apps only; Mac, Linux and iPhone are untouched.
- The only protocol addition is the reject reason `denied` for `xfer_reject`; no other wire change.
- Android keeps every existing `R.string` key. New text goes in the new `res/values/strings_controls.xml` (English default; the file carries `tools:ignore="MissingTranslation"` so lint doesn't fail on the 11 other languages).
- Windows: no existing English string is reworded. New text goes through `Words.T("…")` / `{w:T '…'}`; English is the key, so no `Words.json` entry is needed.
- A missing per-device value means the default: "allow files" is on, "QR only" is off.
- No new dependencies. No added background work or wake-ups.
- Every change is untested until the owner has run it. Commit messages end with the two trailer lines `Co-Authored-By: Claude Sonnet 5.5 <noreply@anthropic.com>` and `Claude-Session: https://claude.ai/code/session_01EvZeXFgVY6gWRiKRjMM3f1`.

## Review Focus

1. Re-pairing a device that has files switched off must not switch them back on (Android `PairStore.put` and Windows `PeerStore.Upsert` both rebuild the record). Tests in Tasks 4 and 5.
2. Settings and pairing files written before this change (no value) load as "allowed", never as "blocked" or a crash. Tests in Tasks 4 and 5.
3. After Stop, a reboot or a system restart of the service must leave the app stopped until the user opens it. Test in Task 2 (the rule), plus a read of every `AirBridgeService.start` caller.
4. A file offer from a files-off device is refused whatever its origin (share, clipboard, drag): one gate per platform in the offer handler. Tests in Tasks 4 and 5 pin the reason string `denied`.
5. With QR-only on, QR pairing still works and an unknown mode is not newly allowed. Test in Task 7.

(Pause leaving the single-instance lock alone cannot be unit tested; it is on the manual check list in Task 8.)

## File Structure

Android (`android/app/src/main/java/com/shazan/airbridge/`, tests under `android/app/src/test/java/com/shazan/airbridge/`):
- `app/StopState.kt` (new): the persisted "stopped" flag and the run rule.
- `connection/pairing/PeerFiles.kt` (new): the per-device files rule over a peer's JSON record.
- `share/SendFiles.kt` (new): sending chosen files to one device, shared by the Share sheet and the new button.
- `res/values/strings_controls.xml` (new): all new Android text.
- Modified: `app/AirBridgeService.kt`, `ui/AppNavigation.kt`, `ui/settings/SettingsScreen.kt`, `airweb/AirWebService.kt`, `connection/pairing/Pairing.kt`, `connection/ConnectionHub.kt`, `transfer/FileTransfer.kt`, `ui/devices/DeviceCard.kt`, `ui/devices/DevicesScreen.kt`, `share/ShareActivity.kt`, `android/app/src/sideload/.../update/Updater.kt`.

Windows (`windows/AirBridge/`):
- `Net/PeerRecord.cs` (new, split out of `Net/Pairing.cs`): `PeerRecord`, `PeerFiles`.
- `Net/PairingPolicy.cs`, `Net/NetSettings.cs` (new): QR-only rule and its saved setting.
- `windows/AirBridge.PeersTests/` (new): console test project for the pure units above.
- Modified: `Net/Pairing.cs`, `Net/FileTransfer.cs`, `Net/PeerService.cs`, `Net/Discovery.cs`, `Net/Session.cs`, `App.xaml.cs`, `TrayPopupControl.xaml`, `TrayPopupControl.xaml.cs`, `Update/Updater.cs`, the `.slnx` in `windows/`.

Repo: `.github/workflows/fork-build.yml` (new), `docs/fork-builds.md` (new), `docs/protocol.md` (§6.1).

---

### Task 1: Fork build pipeline and update hygiene

**Files:**
- Create: `.github/workflows/fork-build.yml`, `docs/fork-builds.md`
- Modify: `windows/AirBridge/Update/Updater.cs` (const `Home`), `android/app/src/sideload/java/com/shazan/airbridge/update/Updater.kt` (const `HOME`)

**Interfaces:**
- Produces: a workflow named `Fork build`, run on push to `claude/**` and `main`, on pull requests, and by hand. Jobs `android` (artifact `android`, file `AirBridge-Android.apk`), `windows` (artifact `windows`, file `AirBridge-Windows-x64.exe`), `windows-starts`. Later tasks add test projects to the `windows` job's test loop.

- [ ] **Step 1: Point both updaters at the fork.** Change `Home` and `HOME` to `https://raw.githubusercontent.com/bodhanreddy/AirBridge/updates/`. That branch does not exist, so the update check finds nothing; confirm by reading each `Updater` that a failed fetch is swallowed, not shown as an error. Without this, these builds would offer upstream's next signed release and replace your changes.
- [ ] **Step 2: Write `fork-build.yml`.** Model it on `.github/workflows/release.yml`; take these from it unchanged: the `android` job's setup-java 21, setup-gradle, `./gradlew --no-daemon :app:testSideloadDebugUnitTest :app:assembleSideloadRelease`, zipalign; the `windows` job's setup-dotnet 8.0.x, `for t in Input Mirror Link Clip Phone Drop` test loop and `windows/tools/build_release_exe.sh`; and the `windows-starts` job minus its version comparison. Drop the `version`, `linux`, `apple` and `publish` jobs and every `UPDATE_KEY`/Mac secret.
- [ ] **Step 3: Android signing in that workflow.** If the secret `ANDROID_KEYSTORE_BASE64` exists, sign with it as `release.yml` does (without its `CERT` check). Otherwise restore an `actions/cache` entry keyed `fork-android-key-v1` holding `fork-key.jks`; if absent, create it with `keytool -genkeypair -keystore fork-key.jks -alias fork -keyalg RSA -keysize 2048 -validity 10000 -storepass android -keypass android -dname "CN=AirBridge fork"`. Sign with `apksigner`, output `out/AirBridge-Android.apk`, upload as artifact `android`.
- [ ] **Step 4: Write `docs/fork-builds.md`** (about 25 lines): how to run the workflow, where the two artifacts are, that builds are signed with a key kept in the Actions cache (if the cache is evicted after 7 idle days the next APK has a new key: uninstall and re-pair), the optional `ANDROID_KEYSTORE_*` secrets for a permanent key, and that the apps do not auto-update.
- [ ] **Step 5: Commit and push.**

```bash
git add .github/workflows/fork-build.yml docs/fork-builds.md windows/AirBridge/Update/Updater.cs android/app/src/sideload/java/com/shazan/airbridge/update/Updater.kt
git commit -m "Add fork build workflow; stop the apps looking at upstream for updates"
git -C . -c push.negotiate=true push -u origin claude/airbridge-controls
```

- [ ] **Step 6: Checkpoint with the owner.** Ask the owner to open the fork's Actions tab. Expected: `Fork build` green, artifacts `android` and `windows`. Fix the workflow before Task 2 if it is red; every later task relies on it as the compiler.

---

### Task 2: Android Stop

**Files:**
- Create: `app/StopState.kt`, `res/values/strings_controls.xml`, test `.../app/StopStateTest.kt`
- Modify: `app/AirBridgeService.kt`, `airweb/AirWebService.kt`, `ui/AppNavigation.kt`, `ui/settings/SettingsScreen.kt`, `connection/ConnectionHub.kt`

**Interfaces:**
- Produces: `object StopState { fun isStopped(ctx: Context): Boolean; fun set(ctx: Context, stopped: Boolean); fun allows(stopped: Boolean, wanted: Boolean): Boolean }`, stored in `AirBridgePrefs` under key `STOPPED`. `AirBridgeService.stopForUser(ctx: Context)`. `AirWebService.stop(ctx: Context)` (public wrapper over its private stop action).

- [ ] **Step 1: Write the failing test** `StopStateTest`: `allows_isFalseWhileStopped` (`allows(true, true) == false`, `allows(true, false) == false`), `allows_followsWantedWhenNotStopped` (`allows(false, true) == true`, `allows(false, false) == false`).
- [ ] **Step 2: Run it to see it fail.** `cd android && ./gradlew :app:testSideloadDebugUnitTest --tests '*StopStateTest'`. Expected: FAIL, `StopState` unresolved.
- [ ] **Step 3: Implement `StopState`** (`allows` is `wanted && !stopped`). Run the command again. Expected: PASS.
- [ ] **Step 4: Make the service obey it.** In `AirBridgeService.shouldRun` wrap the existing expression: `StopState.allows(StopState.isStopped(ctx), <existing expression>)`. Add `stopForUser(ctx)`: `StopState.set(ctx, true)`, `AirWebService.stop(ctx)`, `PhoneMirror.stopFromUser()`, then `ctx.startService` with `ACTION_STOP`. Change the `ACTION_STOP` branch to set the flag and call the same two stops before `stopSelf()`. `BootReceiver` and the share path already go through `shouldRun`, so they need no change; confirm by reading every `AirBridgeService.start(` caller listed by `grep -rn "AirBridgeService.start(" android/app/src/main` and note any that bypass `shouldRun` and would revive a stopped app.
- [ ] **Step 5: Clear the flag only on deliberate actions.** `StopState.set(ctx, false)` at the top of the `LaunchedEffect(Unit)` in `AppNavigation.kt` that starts the service, in its `startPair(...)`, and in `ConnectionHub.connect(peerId)` (the user's Connect tap).
- [ ] **Step 6: Notification action and Settings row.** In `buildNotification` add a Stop action (`PendingIntent.getService`, request code 4, `ACTION_STOP`, `FLAG_UPDATE_CURRENT or FLAG_IMMUTABLE`), always shown. In `SettingsScreen.kt` add one `InfoRow` as the first row of the "This phone" card: title `ctl_stop` with a Stop button, which becomes title `ctl_stopped` with a Start button while `StopState.isStopped` (a `remember` state refreshed after each tap). New strings: `ctl_notif_stop`, `ctl_stop`, `ctl_stop_sub`, `ctl_stopped`, `ctl_stopped_sub`, `ctl_start`.
- [ ] **Step 7: Run the unit tests and commit.** `./gradlew :app:testSideloadDebugUnitTest`. Expected: PASS.

```bash
git add android
git commit -m "Android: add Stop that stays stopped until the app is opened"
```

---

### Task 3: Windows tray menu with Pause and Quit

**Files:**
- Modify: `App.xaml.cs`, `Net/PeerService.cs`, `Net/Discovery.cs`

**Interfaces:**
- Produces: `PeerService.Pause()`, `PeerService.Resume()`, `bool PeerService.IsPaused`; `Discovery.Pause()` / `Discovery.Resume()` that stop and restart advertising and querying without disposing (`Discovery.Dispose()` is permanent).

- [ ] **Step 1: Add `Discovery.Pause()`/`Resume()`** in `Net/Discovery.cs`, reusing its existing `Start(int)` and teardown code at the end of the file (read it first; if teardown cannot be separated from `Dispose`, split it into a private method that both call).
- [ ] **Step 2: Add `PeerService.Pause()`/`Resume()`.** `Pause`: `_client.StopAll()`, `Links.Shutdown()`, close every session as `Stop()` does, `_server.Stop()`, `Discovery.Pause()`, set `IsPaused`, `RaiseState()`. `Resume`: `_server.Start()` (and the `_serverRetry` fallback exactly as in `Start()`), `Discovery.Resume()` with the server port, re-ensure loops for `Store.All().Where(p => p.Dial)`, clear `IsPaused`, `RaiseState()`. Do not call `Stop()`/`Start()` (`Start` would subscribe the events twice) and never release the single-instance mutex.
- [ ] **Step 3: Right-click menu.** In `App.xaml.cs` remove the `TrayRightMouseUp` handler and give `_trayIcon` a `ContextMenu` with `Words.T("Pause AirBridge")` / `Words.T("Resume AirBridge")` (header swaps with `IsPaused`; rebuild on each open) and `Words.T("Quit AirBridge")` (`Shutdown()`). Left-click still toggles the popup.
- [ ] **Step 4: Commit.** CI is the compile check.

```bash
git add windows
git commit -m "Windows: right-click tray menu with Pause and Quit"
```

---

### Task 4: Windows per-device "allow files"

**Files:**
- Create: `Net/PeerRecord.cs`, `windows/AirBridge.PeersTests/AirBridge.PeersTests.csproj`, `windows/AirBridge.PeersTests/Program.cs`
- Modify: `Net/Pairing.cs`, `Net/FileTransfer.cs`, `TrayPopupControl.xaml.cs`, the `windows/*.slnx`, `.github/workflows/fork-build.yml` (add `Peers` to the test loop), `docs/protocol.md`

**Interfaces:**
- Produces:
  - `public sealed class PeerRecord` (moved unchanged from `Pairing.cs`) plus `public bool AllowFiles { get; set; } = true`, `public PeerRecord Clone()`, `public static PeerRecord Merge(PeerRecord? old, string id, string name, string plat, string protectedKey, bool dial, string? addr, int port, long pairedAt, string? hw)` holding today's `Upsert` merge rules (`Dial = dial || old.Dial`, `Addr = addr ?? old.Addr`, `Port = port != 0 ? port : old.Port`, `Hw = hw ?? old.Hw`) plus `AllowFiles = old?.AllowFiles ?? true`.
  - `public static class PeerFiles { public const string DeniedReason = "denied"; public static bool Allows(PeerRecord? peer); }` (null means allowed).
- Consumed by Task 7: the `AirBridge.PeersTests` project.

- [ ] **Step 1: Create the test project** like `AirBridge.DropTests` (net8.0 `Exe`, `TreatWarningsAsErrors`, `Compile Include="../AirBridge/Net/PeerRecord.cs"`), add it to the `.slnx`, and add a `Program.cs` with the `Check(name, ok)` pattern of `AirBridge.StaleTests`. Checks: "a record saved before AllowFiles existed loads as allowed" (`{"Id":"a"}`), "AllowFiles off survives a JSON round trip", "Clone keeps AllowFiles off", "a first pairing allows files" (`Merge(null, …)`), "re-pairing keeps AllowFiles off" (`Merge(old with AllowFiles=false, …)`), "Merge keeps Dial once set", "Merge keeps the old Hw when none is given", "PeerFiles.Allows(null) is true", "PeerFiles.Allows(record with AllowFiles off) is false". Return 1 when any check failed.
- [ ] **Step 2: Run to see it fail.** `dotnet run --project windows/AirBridge.PeersTests -c Release`. Expected: compile error, `PeerRecord.Merge` missing. (CI runs the same; the owner's machine need not.)
- [ ] **Step 3: Create `Net/PeerRecord.cs`** with the signatures above. In `Pairing.cs` delete the old class, make `PeerStore.Upsert` build its record with `PeerRecord.Merge(old, …, PairedAt: Protocol.NowMs())` and `PeerStore.Clone` call `p.Clone()`. Expected on run: all checks pass.
- [ ] **Step 4: Gate receiving and sending.** At the top of `FileTransferSession.OnOffer`, after the duplicate-id check: `if (!PeerFiles.Allows(_svc.Store.Get(_session.PeerId ?? ""))) { Log.Info(…); Reject(id, PeerFiles.DeniedReason); return; }`. At the top of `SendAsync`: the same test, returning `new TransferResult(false, Words.T("File sharing with this device is turned off"), Array.Empty<string>())`. Read `ClipboardSync.cs` around line 160 and make sure that a refused clipboard send (`clip: true`) shows no notification.
- [ ] **Step 5: Menu item.** In `PeerMenu` (`TrayPopupControl.xaml.cs`) before the first `Line()`: a checkable `MenuItem` headed `Words.T("Allow files with this device")`, `IsChecked = PeerFiles.Allows(App.Peers?.Store.Get(p.Id))`, whose click runs `App.Peers?.Store.Update(p.Id, r => r.AllowFiles = item.IsChecked)`.
- [ ] **Step 6: Protocol doc.** In `docs/protocol.md` §6.1 change the reason list to `busy|disk|user|denied` and add: "A receiver that has turned files off for the sender rejects with `denied`; a sender that doesn't know the reason shows a generic 'rejected'."
- [ ] **Step 7: Commit.**

```bash
git add windows docs .github
git commit -m "Windows: per-device switch for sending and receiving files"
```

---

### Task 5: Android per-device "allow files"

**Files:**
- Create: `connection/pairing/PeerFiles.kt`, test `.../connection/pairing/PeerFilesTest.kt`
- Modify: `connection/pairing/Pairing.kt`, `transfer/FileTransfer.kt`, `ui/devices/DeviceCard.kt`, `ui/devices/DevicesScreen.kt`, `res/values/strings_controls.xml`

**Interfaces:**
- Produces: `object PeerFiles { const val DENIED = "denied"; fun parseAllow(record: JSONObject): Boolean; fun writeAllow(record: JSONObject, allow: Boolean); fun carryOver(old: JSONObject?, into: JSONObject) }` (record key `files`; absent means allowed; `writeAllow(…, true)` removes the key). `PairedPeer.allowFiles: Boolean = true` (last constructor parameter). `PairStore.allowsFiles(id: String): Boolean`, `PairStore.setAllowFiles(id: String, allow: Boolean)`.

- [ ] **Step 1: Write the failing tests** in `PeerFilesTest`: `parseAllow_missingKeyIsAllowed`, `parseAllow_falseIsDenied`, `writeAllow_trueRemovesKey`, `carryOver_keepsDeniedFromOldRecord`, `carryOver_withNoOldRecordLeavesDefault`, `denied_isTheWireReason` (`PeerFiles.DENIED == "denied"`).
- [ ] **Step 2: Run to see it fail.** `cd android && ./gradlew :app:testSideloadDebugUnitTest --tests '*PeerFilesTest'`. Expected: FAIL, unresolved `PeerFiles`.
- [ ] **Step 3: Implement `PeerFiles`.** Run again. Expected: PASS.
- [ ] **Step 4: Wire the store.** In `PairStore`: `publish()` fills `allowFiles = PeerFiles.parseAllow(j)`; `put(...)` calls `PeerFiles.carryOver(record(id), j)` before saving (this is the re-pair rule); `setAllowFiles` follows `setUserPause` (read record, `writeAllow`, save, `publish()`).
- [ ] **Step 5: Gate both directions in `FileTransfer.kt`.** In `onOffer`, after the duplicate check: if `!PairStore.allowsFiles(s.peerId)` send `Protocol.withReason("xfer_reject", PeerFiles.DENIED).put("id", id)` and return. In `send(...)`: if `!PairStore.allowsFiles(s.peerId)` return, with a toast `xf_files_off` unless `clip` is true. In the `o.rejected` mapping add `"denied"` to the message `xf_denied` (`%1$s doesn't accept files from this phone`).
- [ ] **Step 6: Menu item.** `DeviceCard` takes `onSetFiles: (Boolean) -> Unit`; the overflow menu gets an item whose text is `ctl_files_block` when `peer.allowFiles` and `ctl_files_allow` otherwise, calling `onSetFiles(!peer.allowFiles)`. `DevicesScreen` passes `{ PairStore.setAllowFiles(peer.id, it) }`. Strings: `ctl_files_block`, `ctl_files_allow`, `xf_files_off`, `xf_denied`.
- [ ] **Step 7: Run all unit tests and commit.**

```bash
git add android
git commit -m "Android: per-device switch for sending and receiving files"
```

---

### Task 6: Android in-app Send button

**Files:**
- Create: `share/SendFiles.kt`, test `.../share/SendFilesTest.kt`
- Modify: `share/ShareActivity.kt`, `ui/devices/DeviceCard.kt`, `res/values/strings_controls.xml`

**Interfaces:**
- Produces: `object SendFiles { fun canReceive(caps: Set<String>): Boolean; fun send(ctx: Context, peerId: String, uris: List<Uri>) }`. `send` builds the `ACTION_SEND_FILES` start of `AirBridgeService` that `ShareActivity.share()` builds today (`EXTRA_PEER`, `clipData` of the uris, `FLAG_GRANT_READ_URI_PERMISSION`).
- Consumes: Task 5's `PairedPeer.allowFiles`.

- [ ] **Step 1: Write the failing test** `SendFilesTest`: `canReceive_isTrueWithXfer` (`setOf("clip","xfer")`), `canReceive_isFalseWithoutXfer`.
- [ ] **Step 2: Run to see it fail,** then implement `canReceive` (`"xfer" in caps`) and move the service-starting part of `ShareActivity.share()` (lines 206-246) into `SendFiles.send`, leaving `ShareActivity` calling it; the capability toast stays in `ShareActivity`. Run `./gradlew :app:testSideloadDebugUnitTest`. Expected: PASS.
- [ ] **Step 3: The button.** In `DeviceCard`, shown when `status == PeerStatus.CONNECTED && SendFiles.canReceive(caps) && peer.allowFiles` (also for a phone that is not controllable, and for a card that already has the control row): a `CardAction` labelled `ctl_send_files` with an icon already in the project's icon set (`Icons.AutoMirrored.Outlined.Send` if the core icons suffice). It launches `rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments())` with `arrayOf("*/*")` and calls `SendFiles.send(ctx, peer.id, uris)` for a non-empty result. String: `ctl_send_files`.
- [ ] **Step 4: Commit.**

```bash
git add android
git commit -m "Android: send files from the device card without the Share sheet"
```

---

### Task 7: Windows QR-only pairing

**Files:**
- Create: `Net/PairingPolicy.cs`, `Net/NetSettings.cs`
- Modify: `windows/AirBridge.PeersTests/*` (add checks and the file link), `Net/PeerService.cs`, `Net/Session.cs`, `TrayPopupControl.xaml`, `TrayPopupControl.xaml.cs`

**Interfaces:**
- Produces: `public static class PairingPolicy { public const string RefusalReason = "not_pairing"; public static bool AllowsMode(bool qrOnly, string mode); }`; `public static class NetSettings { public static bool QrOnlyPairing { get; set; } }` stored in `%LOCALAPPDATA%\AirBridge\network.json`, written like `Drop/DropSettings.cs`; `PeerService.QrOnlyPairing` read-through.

- [ ] **Step 1: Add failing checks** to `AirBridge.PeersTests` (link `PairingPolicy.cs`): "QR pairing is allowed when QR only is on", "confirm pairing is refused when QR only is on", "confirm pairing is allowed when QR only is off", "an unknown mode is never allowed" (both settings). Run the project; expected: compile error.
- [ ] **Step 2: Implement `PairingPolicy.AllowsMode`:** `mode == "qr" || (!qrOnly && mode == "confirm")`. Run again. Expected: all checks pass.
- [ ] **Step 3: `NetSettings`** with the `Stored` class, `Load`/`Save` and `Changed` event pattern of `DropSettings`; default false.
- [ ] **Step 4: Enforce it.** `PeerService.QrOnlyPairing => NetSettings.QrOnlyPairing`. In `Session.StartConfirm`, after the `PairingEnabled` check: `if (!PairingPolicy.AllowsMode(_svc.QrOnlyPairing, "confirm")) { Reject("pair_fail", PairingPolicy.RefusalReason); return false; }`.
- [ ] **Step 5: Switch in Settings.** Beside the "Start with Windows" row in `TrayPopupControl.xaml` add a switch `{w:T 'Pair with QR code only'}` with the caption `{w:T 'Turns off pairing with a 6-digit code, which is weaker on shared Wi-Fi.'}`, bound in `TrayPopupControl.xaml.cs` to `NetSettings.QrOnlyPairing` the way `StartupSwitch` is.
- [ ] **Step 6: Commit.**

```bash
git add windows
git commit -m "Windows: option to accept pairing by QR code only"
```

---

### Task 8: Check and open the pull request

- [ ] **Step 1: Verify before claiming anything.** Re-read the diff against the spec's goals 1 to 4 (`git diff main...HEAD --stat`, then each section); run the Android unit tests if a toolchain exists in the session, otherwise say they were not run.
- [ ] **Step 2: Push** with `git -c push.negotiate=true push origin claude/airbridge-controls`; the owner confirms the `Fork build` run is green on the Actions tab.
- [ ] **Step 3: Open the pull request against the fork's `main`.** If no GitHub pull-request tool is available in the session, give the owner `https://github.com/bodhanreddy/AirBridge/compare/main...claude/airbridge-controls?expand=1` and the description text. The description ends with `🤖 Generated with [Claude Code](https://claude.com/claude-code)` and the session link, lists every change as untested until run, and carries this manual check list: Pause then launching AirBridge a second time starts no second instance; Stop, reboot, phone stays stopped until the app is opened; re-pair a files-off device, it stays off; QR pairing still works with QR only on; the Windows app and the phone no longer offer an upstream update.

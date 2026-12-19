# AirBridge controls: design

Date: 2026-12-19. Scope: the Android and Windows apps only. Mac, Linux and iPhone are untouched.

## Why

The owner runs AirBridge daily on an Android phone and a PC and wants to trust it: to see how to send files from the
phone, to decide which paired device may send files, to stop the app when they choose, and to pair without a weak spot.
The UI should then be easier to live with.

## Goals

1. **Stop and Quit.** Android gets a real Stop (notification action and a Settings row). Windows gets a right-click tray
   menu with Pause/Resume and Quit.
2. **Per-device "allow files".** Files can be turned off for a paired device, in both directions (nothing is accepted
   from it, nothing is sent to it), from the device's own menu on each platform.
3. **In-app Send on Android.** A Send button on each connected device card, so sending no longer depends on finding the
   system Share sheet.
4. **Pairing hardening.** A "pair with QR only" option on the Windows host that refuses 6-digit confirm pairing.
5. **UI pass**, last, as its own design round (see "Out of this document").

## Non-goals

- No wire-format change that older AirBridge apps cannot ignore. Mac, Linux, iPhone and upstream builds keep working
  with the changed apps.
- No change to the handshake or the secure channel itself.
- No AirWeb approval step, and no change to how Android stores keys (both noted as follow-ups).
- No new dependencies.

## Anti-goals

- A "stopped" state that the app quietly leaves on its own. Only a deliberate user action may start it again.
- A files toggle that is only checked on one side, or only on the receive side.
- Added background work, extra wake-ups or slower startup: speed and battery stay as they are.

## Constraints

- **Nothing here could be compiled or run** when this was written (Linux sandbox, no Android SDK, WPF needs Windows).
  Every change is marked untested until the owner has built and tried it.
- **Localization.** Android keeps every existing `R.string` key and adds new keys for new text (English default, other
  languages fall back to English). Windows strings are looked up by their English text in `Words.json`; new text gets an
  entry there, and existing English strings are not reworded.
- **Compatibility.** The only protocol addition is the reject reason `denied` for `xfer_reject`. An older sender that
  does not know it shows its generic "rejected" message.
- Per-device settings must survive an old settings file (a missing value means the default).

## Approaches considered

**Stop on Android.** (a) Stop only the service: rejected, because `START_STICKY`, the boot receiver and every screen
that starts the service would bring it back. (b) A persisted "stopped" flag that `shouldRun()` honours, cleared only by a
user action: **chosen**. (c) Disabling components with `PackageManager`: rejected as heavy-handed and hard to undo.

**Per-device files setting.** (a) A global switch: rejected, because the owner asked for it per device. (b) A per-peer
boolean in each platform's existing paired-peer store, enforced at the one receive point and the one send point per
platform: **chosen**. Clipboard files and drag-and-drop arrive as ordinary file offers, so the same two gates cover them.

**Send on Android.** (a) A new Send tab: rejected as more UI than needed. (b) A button on each connected device card that
opens the system file picker and then uses the same code path as the Share sheet, including its capability check:
**chosen**.

**Pairing hardening.** (a) Add a commitment step to the handshake: rejected for now, because it changes the protocol and
every platform would have to change with it. (b) A host option that refuses confirm-mode pairing so only QR pairing
works: **chosen**. QR pairing is not affected by the 6-digit weakness.

## Decisions

Decided by the owner: the five items and their order; Android and Windows only; QR-only as the pairing hardening; the
UI pass last; the work is delivered as a pull request on the owner's fork.

Calls made by the author, to be checked:

- A newly set "stopped" state also stops AirWeb and mirroring, and leaves the system-bound accessibility and
  notification services idle (the app cannot switch them off).
- On Windows, Pause stops the listener and discovery but keeps the single-instance lock, so a second launch cannot
  start a duplicate.
- "Allow files" defaults to on, so nothing changes for existing pairings.
- Refusing a file for a device is silent on the receiving side apart from a log line; the sender sees the reject.
- The QR-only option defaults to off.

## Left to the builder

- Exact placement and wording of the new controls, within the existing visual style.
- Verifying that a re-pair does not reset a device's "allow files" value (Android `PairStore.put`).
- Verifying that `ConnectionHub.stop()` fully tears down mDNS/Nearby visibility, the listener and sockets.

## Out of this document

The UI pass changes how screens look, so it gets its own design with mockups, after items 1 to 4 are in.

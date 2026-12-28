# Android Desk Design Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: superpowers:executing-plans (native, inline). One reviewer at the end.

**Goal:** Apply the approved Android "Desk" design (light and dark) to the Android app.

**Architecture:** One theme layer (tokens, font, shapes) restyles every screen; the Devices, navigation, Clipboard, Transfers, Settings and Add-device screens are re-laid out; remote-control screens take the same tokens without moving any input surface.

**Tech Stack:** Kotlin, Jetpack Compose, Material 3. No new dependencies.

**Spec:** Project docs `claude/design/android-desk-design.md`, `android-Main.dc.html`, `android-Remote.dc.html`.

## Global Constraints
- Frontend only: no change to `connection/`, `transfer/` logic, protocol, updater logic, `control/` input behaviour, gestures or mirror geometry.
- Light: bg #FFFFFF, surface #F2F2F1, line #DEDEDD, ink #141414, muted #616161, accent #C2410C, destructive #B3261E. Dark: #141414, #1E1E1E, #303030, #EDEDED, #9C9C9C, #FF8A4C, #FF7A7A.
- Schibsted Grotesk 400/500, bundled. No SemiBold or Bold. Radius 8 (controls), 12 (panels). Flat: no glass.
- Existing string keys stay; new strings go in `res/values/strings_controls.xml`.
- minSdk 26, targetSdk 36, flavors `sideload` and `play` both compile.
- Compile and test check is the "Fork build" run on the pushed `claude/**` branch.

## Review Focus
1. Files picked for one device while another becomes the panel device: they must go to the device the picker was opened for.
2. Light mode on a surface that assumed dark (camera scanner, gesture log, QR backing, system bar icons, overlays): text stays readable.
3. Nothing paired: every setting that was reachable before is still reachable (clipboard settings in Settings), and no tab screen is left without a way out.
4. Several paired or connected devices: each can still be sent to, controlled, connected, disconnected, file-blocked and forgotten.
5. Stop/Start on the Desk and in Settings show the same state.

---

### Task 1: Desk model (pure logic, test first)
**Files:** Create `ui/devices/DeskModel.kt`, `app/src/test/java/com/shazan/airbridge/ui/devices/DeskModelTest.kt`
**Interfaces (produces):**
- `enum class Link { CONNECTED, BUSY, DOWN }`
- `data class DeskActions(send, connect, disconnect, trackpad, keyboard, screen, controlHint: Boolean)`
- `fun deskActions(link: Link, phone: Boolean, desktop: Boolean, caps: Set<String>, targetCap: String, canReceive: Boolean, allowFiles: Boolean, controllingYou: Boolean): DeskActions`
- `fun <T> deskPick(sorted: List<T>, selected: String?, id: (T) -> String): T?` (selected if present, else first)
- [ ] Tests: connected desktop gives send+trackpad+keyboard+screen; phone without target cap gives controlHint and no tiles; phone without `mirror_source` has no screen tile; blocked files hides send; controllingYou hides tiles and hint; DOWN gives connect only; BUSY gives disconnect only; deskPick falls back when the selected id is gone.
- [ ] Red, implement, green (compiled locally with the Kotlin compiler shipped in Gradle; CI runs it again).

### Task 2: Theme
**Files:** `ui/theme/{Color,Theme,Type,Components}.kt`; create `ui/theme/{ThemeSetting,DeskIcons}.kt`; delete `ui/theme/Glass.kt`; `res/font/`, `assets/` (OFL), `res/values{,-night}/colors.xml`, `themes.xml`.
**Produces:** `ThemeSetting.mode: ThemeMode{SYSTEM,LIGHT,DARK}` + `set(ctx, mode)` persisted as `AirBridgePrefs/THEME`; `AirBridgeTheme(forceDark: Boolean = false)`; `AbGroup`, `RowButton`, flat `AbCard`; `DeskIcons.*`.
- [ ] `Palette` keeps its names with Desk dark values (bubble, share targets follow); `LightPalette` added.
- [ ] System bar icons follow the resolved theme and are restored when a forced-dark screen leaves.

### Task 3: Shell and Desk
**Files:** `ui/AppNavigation.kt`, `ui/TabBar.kt`, `ui/devices/{DevicesScreen,TransferCard,RemoteControlSetupCard}.kt`, create `ui/devices/{DeskPanel,DeviceSheet}.kt`, delete `DeviceCard.kt`, `airweb/AirWebActivity.kt` (running card only), `sideload/.../UpdateCard.kt`.
- [ ] Flat 4-tab bar below the pages (Desk, Transfers, Clipboard, Settings); add `Screen.CLIPBOARD`; keep opened tabs composed.
- [ ] Desk: Stop/Start, warnings, panel, Send/Connect, tiles, other devices, AirWeb, Add device; options sheet.

### Task 4: Transfers, Clipboard, Settings, Add device, pairing
**Files:** `ui/files/FilesScreen.kt`, `ui/settings/{SettingsScreen,ClipboardSettings,PhoneNotifSettings,SetupGuide,AccessibilitySettings}.kt`, `ui/pairing/{AddDeviceScreen,PairingDialog,scan/QrScannerScreen}.kt`
- [ ] Rows with hairlines in place of cards; Theme row and dialog; Clipboard screen (rows also shown in Settings when nothing is paired); scanner forced dark.

### Task 5: Remote control screens
**Files:** `control/trackpad/{TrackpadTokens,TrackpadActivity}.kt`, `control/screen/{ScreenShortcuts,ScreenSurface}.kt`, `control/keyboard/RemoteKeyboard.kt`, `control/target/ControlGuide.kt` (colours)
- [ ] `Tp` reads light/dark; bar, tabs, chips, banners, tiles, keys restyled; two-column icon grid when rails do not fit. No pointer handling, sizes of input surfaces or mirror math changed.

### Task 6: Verify and deliver
- [ ] Syntax pass, resource and reference checks, independent review, fix, push `claude/android-desk-design`, check Fork build, PR against fork `main` listing what is untested.

## Deviations from the drawing
- A ⋮ button on the panel and on connected device rows opens the options sheet (the drawing shows no trigger).
- Tapping another device moves it into the panel.
- Existing wording and translations are kept where the drawing paraphrases them.
- The mirrored picture gets no ink frame (it would change the touch geometry).
- Floating bubble and the control-guide overlay stay dark in both themes.

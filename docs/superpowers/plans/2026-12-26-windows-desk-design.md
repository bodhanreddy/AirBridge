# Windows "Desk" Design Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task.

**Goal:** Give the Windows app the approved "Desk" design: one window with Desk, Transfers, Clipboard and Settings tabs, light and dark themes, flat look, Schibsted Grotesk.

**Architecture:** Colours move out of XAML into a code-built palette (`Theme.cs`) referenced with `DynamicResource`, so light/dark switches live. `MainWindow` hosts a new `HomeView` (tabs) that replaces `TrayPopupControl` and `TrayPopupWindow`. The other windows keep their structure and take the theme.

**Tech Stack:** C# .NET 8 WPF.

**Spec:** Project docs `claude/design/windows-desk-design.md`, `Desk.dc.html`, `Extra.dc.html`; attached "Desk (new)" HTML (same screens).

## Global Constraints
- Frontend only: no change to protocol, `Net/`, transfer logic, updater, `Phone/` logic, input behaviour.
- Keep existing `Words.T` keys where the wording is unchanged.
- Light: bg #FFFFFF, surface #F2F2F1, line #DEDEDD, ink #141414, muted #616161, accent #C2410C.
- Dark: bg #141414, surface #1E1E1E, line #303030, ink #EDEDED, muted #9C9C9C, accent #FF8A4C.
- Accent only for the connection and crossing edge. Radius 8 (controls), 12 (panels). Flat, no glass, no shadows-as-decoration.
- Font Schibsted Grotesk 400/500, bundled, fallback Segoe UI. No SemiBold/Bold.
- Window 1080x720, min 880x560, clamped to the work area.

## Review Focus
1. A XAML resource key that doesn't exist, or a brush referenced before the palette is applied: the app must not fail at startup.
2. No paired device / no network / paused: Desk must still show a way to add a device, resume, or understand why.
3. Frequent StateChanged/TransfersChanged while a rename box or menu is open: typing and focus must survive a refresh.
4. Theme or language change with other windows open (mirror, AirWeb): they must not be closed by a theme change.
5. Long device names, 3+ devices, several banners at once, small screens / 150 % scaling: content scrolls, nothing is cut off.

---
### Task 1: Palette, theme setting, font
**Files:** Create `Theme.cs`, `Fonts/*.ttf` + `Fonts/OFL.txt`; modify `Theme.xaml`, `UiSettings.cs` (`ThemeMode Theme`: 0 system, 1 light, 2 dark; drop `Glass`), `UiKit.cs` (title bar follows theme; drop glass), `App.xaml.cs` (`Theme.Start()` before any window), csproj.
**Produces:** `Theme.Start()`, `Theme.Apply()`, `Theme.IsDark`, `Theme.Changed`; brush keys `AB.Background, AB.Surface, AB.Line, AB.Foreground, AB.MutedForeground, AB.Accent, AB.OnAccent` plus the existing AB.* keys mapped onto them.

### Task 2: Main window with tabs
**Files:** Create `HomeView.xaml(.cs)`; modify `MainWindow.cs`, `App.xaml.cs` (tray left click opens the window), `Words.cs` users; delete `TrayPopupControl.*`, `TrayPopupWindow.cs`.
**Produces:** `HomeView` (tabs Desk/Transfers/Clipboard/Settings + Add device page), `HomeView.LinkFailText`, `App.TogglePause()`.
Keeps every action of the old panel: rename, update card, pair requests, firewall, control status, AirWeb open/stop, stale offer, peer menu, forget confirm, connect, mirror, notifications, send, displays, filters, network check, setup, tips, all settings, debug window (Ctrl+Shift+click title), quit.

### Task 3: Transfers history and Clipboard tab
**Files:** Create `TransferHistory.cs` (in-memory, max 50, this run only), `ClipboardFiltersView.xaml(.cs)`; delete `ClipboardFiltersWindow.*`.
**Produces:** `TransferHistory.Start(TransferBoard)`, `TransferHistory.Items`, `TransferHistory.Changed`.

### Task 4: Other windows and overlays take the theme
**Files:** `SendWindow`, `AirWebWindow`, `HostDiscoveryWindow`, `NetworkCheckWindow`, `PairPromptWindow`, `LinkDebugWindow`, `DisplayArrangementWindow`, `GuideWindow`, `SetupWindow`, `KeyboardGuideWindow`, `ProMirrorSetupWindow`, `PhoneNotifsWindow`, `CallWindow`, `PhoneMirrorWindow`, `QuickPreviewWindow`, `DropUi`, `DragGhost`, `CaptureHud`.
No hard-coded dark greys or white-alpha left, except: video areas (black), QR backing (white), call answer/decline (green/red).

### Task 5: Verify, PR
- XAML parses; every `AB.*` key referenced exists; C# parses (`csc` syntax errors: none); event handler names in XAML exist in code-behind; run the net8.0 test projects that restore without packages.
- Independent review of the diff; fix findings.
- Push `claude/desk-redesign`, open PR against fork `main`, list as untested.

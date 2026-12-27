using System;
using System.Collections.Generic;
using System.IO;
using System.Linq;
using System.Threading;
using System.Windows;
using System.Windows.Automation;
using System.Windows.Controls;
using System.Windows.Controls.Primitives;
using System.Windows.Input;
using System.Windows.Media;
using System.Windows.Shapes;
using AirBridge.Input;
using AirBridge.Net;
using AirBridge.Net.Link;

namespace AirBridge
{
    /// <summary>AirBridge's window: the desk (this PC and the device beside it), transfers, clipboard rules and settings.</summary>
    public partial class HomeView : UserControl
    {
        private static int _lastTab; // kept when the window is made again (language change, reopening)

        private string? _qrData;
        private int _refreshQueued, _transfersQueued;
        private bool _addOpen, _addTouched, _attached, _deskJustChecked;
        private PairedPeerView? _device; // the one drawn beside this PC

        public HomeView()
        {
            InitializeComponent();
            UpdateSwitch.IsChecked = UiSettings.UpdateCheck;
            UpdateSwitch.Click += (_, _) => Update.Updater.Switch(UpdateSwitch.IsChecked == true);
            LanguageNow.Text = LanguageName(Words.Chosen);
            new[] { TabDesk, TabTransfers, TabClipboard, TabSettings }[_lastTab].IsChecked = true;
            Loaded += (_, _) =>
            {
                Attach();
                App.Peers?.Secrets.OnQrShown();
                App.Peers?.Discovery.Boost();
                Refresh();
                RefreshTransfers();
                ShowUpdate();
                _ = CheckFirewallAsync();
                _ = Update.Updater.Look();
            };
            Unloaded += (_, _) => Detach();
        }

        private void Attach()
        {
            if (_attached) return;
            _attached = true;
            if (App.Peers != null) App.Peers.StateChanged += QueueRefresh;
            AirBridge.AirWeb.AirWebHost.StateChanged += QueueRefresh;
            App.PairRequestsChanged += QueueRefresh;
            Layout.Changed += QueueRefresh;
            PeerDirectory.Changed += QueueRefresh;
            TransferHistory.Changed += QueueTransfers;
            Update.Updater.Changed += QueueUpdate;
        }

        /// <summary>Lets go of the services' events, so a closed window can be freed.</summary>
        public void Detach()
        {
            if (!_attached) return;
            _attached = false;
            if (App.Peers != null) App.Peers.StateChanged -= QueueRefresh;
            AirBridge.AirWeb.AirWebHost.StateChanged -= QueueRefresh;
            App.PairRequestsChanged -= QueueRefresh;
            Layout.Changed -= QueueRefresh;
            PeerDirectory.Changed -= QueueRefresh;
            TransferHistory.Changed -= QueueTransfers;
            Update.Updater.Changed -= QueueUpdate;
        }

        /// <summary>Any thread: coalesces bursts into one refresh on the dispatcher.</summary>
        private void QueueRefresh()
        {
            if (Interlocked.Exchange(ref _refreshQueued, 1) == 1) return;
            Dispatcher.BeginInvoke(new Action(() => { Interlocked.Exchange(ref _refreshQueued, 0); Refresh(); }));
        }

        /// <summary>Progress arrives several times a second: only the transfer list is made again, and only while it shows.</summary>
        private void QueueTransfers()
        {
            if (Interlocked.Exchange(ref _transfersQueued, 1) == 1) return;
            Dispatcher.BeginInvoke(new Action(() => { Interlocked.Exchange(ref _transfersQueued, 0); RefreshTransfers(); }));
        }

        private Style St(string key) => (Style)FindResource(key);

        private static string LanguageName(string code) => code.Length == 0 ? Words.T("Same as Windows") : Words.Choices.First(x => x.Code == code).Name;

        private void ChangeLanguage_Click(object sender, RoutedEventArgs e)
        {
            var menu = new ContextMenu { PlacementTarget = LanguageButton, Placement = System.Windows.Controls.Primitives.PlacementMode.Bottom };
            foreach (var (code, _) in Words.Choices)
            {
                var m = new MenuItem { Header = LanguageName(code), IsCheckable = true, IsChecked = Words.Chosen == code };
                m.Checked += (_, _) => { menu.IsOpen = false; Dispatcher.BeginInvoke(new Action(() => Words.Chosen = code)); }; // a click, the keyboard and a screen reader alike
                menu.Items.Add(m);
            }
            menu.IsOpen = true;
        }

        private void QueueUpdate() => Dispatcher.BeginInvoke(new Action(ShowUpdate));

        private ProgressBar? _updateBar;

        /// <summary>"AirBridge 21 is ready": a small card above everything else, gone with its ✕ until the next start.</summary>
        private void ShowUpdate()
        {
            var s = Update.Updater.Now;
            if (s.Phase == Update.Updater.Phase.Loading && _updateBar != null) { _updateBar.Value = s.Part; return; }
            _updateBar = null;
            if (s.Phase == Update.Updater.Phase.None || s.Release == null) { UpdatePanel.Content = null; return; }
            var sp = new StackPanel();
            var head = new DockPanel();
            var x = new Button { Content = "\uE711", Style = St("AB.Button.Icon"), FontSize = 10, Width = 26, Height = 26, MinHeight = 26, Margin = new Thickness(6, -6, -8, -4), ToolTip = Words.T("Not now") };
            System.Windows.Automation.AutomationProperties.SetName(x, Words.T("Not now"));
            x.Click += (_, _) => Update.Updater.Later();
            DockPanel.SetDock(x, Dock.Right);
            if (s.Phase != Update.Updater.Phase.Installing) head.Children.Add(x);
            head.Children.Add(new TextBlock
            {
                Style = St("AB.Text"), FontWeight = FontWeights.Medium,
                Text = s.Phase switch
                {
                    Update.Updater.Phase.Loading => Words.T("Getting AirBridge {0}", s.Release.Build),
                    Update.Updater.Phase.Installing => Words.T("Installing AirBridge {0}. It opens again by itself.", s.Release.Build),
                    Update.Updater.Phase.Failed => Words.T("The update didn't work"),
                    _ => Words.T("AirBridge {0} is ready", s.Release.Build),
                },
            });
            sp.Children.Add(head);
            string text = s.Phase == Update.Updater.Phase.Failed ? s.Why : "";
            if (text.Length > 0) sp.Children.Add(new TextBlock { Text = text, Style = St("AB.Text.Caption"), TextWrapping = TextWrapping.Wrap, Margin = new Thickness(0, 4, 0, 0) });
            if (s.Phase == Update.Updater.Phase.Loading)
                sp.Children.Add(_updateBar = new ProgressBar { Style = St("AB.Progress"), Maximum = 1, Value = s.Part, Margin = new Thickness(0, 10, 0, 2) });
            else if (s.Phase != Update.Updater.Phase.Installing)
            {
                var go = new Button { Content = s.Phase == Update.Updater.Phase.Failed ? Words.T("Try again") : Words.T("Update ({0} MB)", s.Release.Size / 1048576), Style = St("AB.Button.Primary"), MinHeight = 30, Padding = new Thickness(14, 0, 14, 0), Margin = new Thickness(0, 10, 0, 0), HorizontalAlignment = HorizontalAlignment.Left };
                go.Click += (_, _) => _ = Update.Updater.Update();
                sp.Children.Add(go);
            }
            UpdatePanel.Content = Card(sp);
        }

        /// <summary>A bordered box for something that needs attention, above the desk.</summary>
        private static Border Card(UIElement child) => new Border
        {
            BorderThickness = new Thickness(1), CornerRadius = new CornerRadius(12), Padding = new Thickness(16, 12, 16, 16),
            Margin = new Thickness(0, 0, 0, 12), Child = child,
        }.Paint(Border.BorderBrushProperty, "AB.Line");

        private TextBlock Words1(string text, string style = "AB.Text", double size = 14) => new() { Text = text, Style = St(style), FontSize = size };

        private Button Act(string label, bool primary, Action run)
        {
            var b = new Button
            {
                Content = label, Style = St(primary ? "AB.Button.Primary" : "AB.Button.Secondary"),
                MinHeight = 32, Padding = new Thickness(14, 0, 14, 0), Margin = new Thickness(0, 0, 8, 0),
            };
            b.Click += (_, _) => run();
            return b;
        }

        private Border Banner(string title, string? sub, params Button[] buttons)
        {
            var sp = new StackPanel();
            var head = Words1(title);
            head.FontWeight = FontWeights.Medium;
            sp.Children.Add(head);
            if (sub != null) sp.Children.Add(Words1(sub, "AB.Text.Caption", 12));
            if (buttons.Length > 0)
            {
                var row = new WrapPanel { Margin = new Thickness(0, 10, 0, 0) };
                foreach (var b in buttons) row.Children.Add(b);
                sp.Children.Add(row);
            }
            return Card(sp);
        }

        private bool _firewallBad;

        private async System.Threading.Tasks.Task CheckFirewallAsync()
        {
            try
            {
                var ok = await FirewallHelper.IsConfiguredAsync();
                if (!IsLoaded) return;
                _firewallBad = ok == false;
                Refresh();
            }
            catch { }
        }

        private void Refresh()
        {
            var peers = App.Peers;
            if (peers == null) return;

            bool paused = peers.IsPaused;
            bool online = !paused && peers.Port != 0 && peers.BestAddress != null;
            string where = paused ? Words.T("Paused") : online ? $"{peers.BestAddress}" : peers.Port == 0 ? Words.T("Starting…") : Words.T("No network");
            DeviceNameText.Text = $"{peers.Identity.Name}, {where}";
            DeviceNameText.ToolTip = online ? $"{peers.Identity.Name}, {peers.BestAddress}:{peers.Port}" : null;
            PauseButton.Content = paused ? Words.T("Resume") : Words.T("Pause");

            var paired = peers.PairedPeers()
                .OrderByDescending(x => x.Connected).ThenByDescending(x => x.Plat is "android" or "ios")
                .ThenBy(x => x.Name, StringComparer.CurrentCultureIgnoreCase).ToList();
            _device = paired.FirstOrDefault();
            if (paired.Any(p => p.Id == _forgetting) == false) _forgetting = null;
            foreach (var p in paired) if (p.Connected) _connecting.Remove(p.Id);

            // Add a device opens by itself when nothing is paired, and otherwise only when asked.
            if (!_addTouched) _addOpen = paired.Count == 0;

            ShowBanners(peers, paused);
            ShowDevice(peers);
            ShowActions(peers, paired.Count > 0);
            ShowOthers(peers, paired);
            ShowAirWeb();
            ShowAdd(peers, online);
            ShowSettings();
            ShowPages();
        }

        private void ShowBanners(PeerService peers, bool paused)
        {
            BannerPanel.Children.Clear();
            foreach (var a in App.PairRequests) BannerPanel.Children.Add(BuildPairCard(a));
            if (paused) BannerPanel.Children.Add(Banner(Words.T("AirBridge is paused"), null, Act(Words.T("Resume"), true, App.TogglePause)));
            if (_firewallBad)
                BannerPanel.Children.Add(Banner(Words.T("Other devices may not find this PC"), Words.T("Windows Firewall isn't set up for AirBridge yet."),
                    Act(Words.T("Fix it"), false, () => ShowSingle(() => new NetworkCheckWindow()))));
            if (peers.ControlStatus is { } control)
            {
                var banner = Banner(control, null);
                AutomationProperties.SetLiveSetting((TextBlock)((StackPanel)banner.Child).Children[0], AutomationLiveSetting.Polite);
                BannerPanel.Children.Add(banner);
            }
            if (_forgetting != null && peers.PairedPeers().FirstOrDefault(x => x.Id == _forgetting) is { } gone)
                BannerPanel.Children.Add(Banner(Words.T("Forget {0}?", gone.Name), Words.T("You can pair it again any time."),
                    Act(Words.T("Forget"), true, () => { _forgetting = null; App.Peers?.Forget(gone.Id); Refresh(); }),
                    Act(Words.T("Cancel"), false, () => { _forgetting = null; Refresh(); })));
            if (peers.PendingStaleOffer is { } offer)
            {
                string text = offer.Ids.Count == 1
                    ? Words.T("1 older entry named “{0}” may be an earlier install of this device.", offer.Name)
                    : Words.T("{0} older entries named “{1}” may be earlier installs of this device.", offer.Ids.Count, offer.Name);
                BannerPanel.Children.Add(Banner(text, null,
                    Act(Words.T("Remove old"), false, () => peers.ResolveStale(remove: true)),
                    Act(Words.T("Keep"), false, () => peers.ResolveStale(remove: false))));
            }
        }

        /// <summary>A device wants to pair: its code and the answer, at the top of the desk.</summary>
        private UIElement BuildPairCard(PairApproval a)
        {
            var sp = new StackPanel();
            var head = Words1(Words.T("{0} wants to pair", a.PeerName));
            head.FontWeight = FontWeights.Medium;
            sp.Children.Add(head);
            sp.Children.Add(new TextBlock { Text = $"{a.Digits[..3]} {a.Digits[3..]}", Style = St("AB.Text.Digits"), FontSize = 32, HorizontalAlignment = HorizontalAlignment.Left, Margin = new Thickness(0, 4, 0, 2) });
            sp.Children.Add(Words1(Words.T("Accept if {0} shows the same code.", a.PeerName), "AB.Text.Caption", 12));
            var yes = Act(Words.T("Accept"), true, () => { });
            var no = Act(Words.T("Reject"), false, () => a.Decide(false));
            yes.Click += (_, _) => { a.Decide(true); yes.IsEnabled = no.IsEnabled = false; yes.Content = Words.T("Accepted"); };
            sp.Children.Add(new StackPanel { Orientation = Orientation.Horizontal, Margin = new Thickness(0, 10, 0, 0), Children = { yes, no } });
            return Card(sp);
        }

        private static bool IsPhone(string plat) => plat is "android" or "ios";

        private string StateOf(PeerService peers, PairedPeerView p)
        {
            bool trying = _connecting.TryGetValue(p.Id, out var since) && DateTime.UtcNow - since < TimeSpan.FromSeconds(12);
            string s = p.Connected ? Words.T("Connected") : trying ? Words.T("Connecting…") : Words.T("Not connected");
            if (p.Connected && DeviceBatteryStore.Get(p.Id) is { } b) s += $" · {b.Pct}%{(b.Charging ? " charging" : "")}";
            if (p.Id == peers.ControlPeerId) s += " " + Words.T("· Under control");
            var link = peers.Links.StatusFor(p.Id);
            if (link.Phase != LinkPhase.Off) s += " " + Words.T("· Fast link {0}", link.Text); // only worth a word while there is one
            return s;
        }

        /// <summary>The device beside this PC, on the side the pointer crosses to.</summary>
        private void ShowDevice(PeerService peers)
        {
            var p = _device;
            DeviceShape.Visibility = p == null ? Visibility.Collapsed : Visibility.Visible;
            StatusDot.Visibility = p?.Connected == true ? Visibility.Visible : Visibility.Collapsed;
            StatusDot.SetResourceReference(Shape.FillProperty, "AB.Accent");
            StatusText.Text = p == null ? Words.T("No devices yet. Use Add device below.") : StateOf(peers, p);
            var link = p == null ? default : peers.Links.StatusFor(p.Id);
            StatusText.ToolTip = p != null && link.Phase == LinkPhase.Failed ? LinkFailText(link.Reason) : null;

            var placement = p == null ? null : Layout.Snapshot().GetValueOrDefault(p.Id);
            var edge = EdgeExt.Parse(placement?.Edge);
            bool canPlace = p != null && (placement != null || PeerDirectory.Find(p.Id)?.Caps.Contains("ctl_target") == true);
            Sides.Visibility = canPlace ? Visibility.Visible : Visibility.Collapsed;
            SideLeft.IsChecked = edge == Edge.Left;
            SideRight.IsChecked = edge == Edge.Right;
            SideTop.IsChecked = edge == Edge.Top;
            SideBottom.IsChecked = edge == Edge.Bottom;

            CrossEdge.Visibility = Visibility.Collapsed;
            CrossHint.Text = "";
            if (p == null) return;

            var (x, y, w, h) = (edge ?? Edge.Right) switch
            {
                Edge.Left => (52d, 110d, 96d, 196d),
                Edge.Top => (256d, 16d, 168d, 84d),
                Edge.Bottom => (256d, 316d, 168d, 84d),
                _ => (532d, 110d, 96d, 196d),
            };
            Canvas.SetLeft(DeviceShape, x); Canvas.SetTop(DeviceShape, y);
            DeviceShape.Width = w; DeviceShape.Height = h;
            DeviceShape.Tag = new CornerRadius(IsPhone(p.Plat) ? 16 : 8);
            DeviceShape.SetResourceReference(Control.BorderBrushProperty, p.Connected ? "AB.Foreground" : "AB.MutedForeground");
            DeviceName.Text = p.Name;
            DeviceHint.Visibility = p.Connected ? Visibility.Visible : Visibility.Collapsed;
            AutomationProperties.SetName(DeviceShape, Words.T("Send files to {0}", p.Name));

            if (edge is not Edge e) return;
            if (!Layout.Settings().EdgeCaptureEnabled(e)) { CrossHint.Text = Words.T("Crossing turned off"); return; }
            if (!p.Connected) return;
            var (lx, ly, lw, lh) = e switch
            {
                Edge.Left => (146d, 110d, 4d, 196d),
                Edge.Top => (256d, 98d, 168d, 4d),
                Edge.Bottom => (256d, 314d, 168d, 4d),
                _ => (530d, 110d, 4d, 196d),
            };
            Canvas.SetLeft(CrossEdge, lx); Canvas.SetTop(CrossEdge, ly);
            CrossEdge.Width = lw; CrossEdge.Height = lh;
            CrossEdge.Visibility = Visibility.Visible;
            CrossHint.Text = Words.T("Push the pointer through the orange edge to control {0}", p.Name);
        }

        private void Side_Click(object sender, RoutedEventArgs e)
        {
            if (_device is not { } p || sender is not RadioButton { Tag: string side } || EdgeExt.Parse(side) is not Edge edge) return;
            var now = Layout.Snapshot().GetValueOrDefault(p.Id);
            Layout.Place(p.Id, p.Name, edge, now?.Offset ?? 0.25, now?.Size ?? 0.5);
            Refresh();
        }

        private PeerInfo? Ready(string? id) => App.Peers?.Peers().FirstOrDefault(x => x.Id == id);

        private void ShowActions(PeerService peers, bool any)
        {
            MoreButton.Visibility = any ? Visibility.Visible : Visibility.Collapsed;

            var here = Ready(_device?.Id);
            bool computer = here != null && PhoneMirrorHub.IsComputer(here) && PhoneMirrorHub.CanShowScreen(here);
            MirrorButton.Visibility = any ? Visibility.Visible : Visibility.Collapsed;
            MirrorButton.Content = computer ? Words.T("Show Screen") : Words.T("Mirror screen");
            MirrorButton.IsEnabled = computer || MirrorablePhones().Count > 0;
            MirrorButton.ToolTip = MirrorButton.IsEnabled ? null : Words.T("Connect a phone to mirror it");

            int unseen = Phone.PhoneNotifHub.Unseen;
            NotifsButton.Visibility = any ? Visibility.Visible : Visibility.Collapsed;
            NotifsButton.Content = unseen > 0 ? Words.T("Notifications, {0} new", unseen) : Words.T("Notifications");
            NotifsButton.IsEnabled = Phone.PhoneNotifHub.SourcePhones().Count > 0 || Phone.PhoneNotifHub.Store.Count > 0;
        }

        /// <summary>Every other paired device, one row each.</summary>
        private void ShowOthers(PeerService peers, List<PairedPeerView> paired)
        {
            PeersPanel.Children.Clear();
            foreach (var p in paired.Skip(1))
            {
                var row = new DockPanel();
                var button = p.Connected
                    ? Act(Words.T("More"), false, () => { })
                    : Act(Words.T("Connect"), false, () => Connect(p.Id));
                button.Margin = new Thickness(16, 0, 0, 0);
                button.VerticalAlignment = VerticalAlignment.Center;
                if (p.Connected) button.Click += (_, _) => OpenMenu(button, p);
                AutomationProperties.SetName(button, p.Connected ? Words.T("Options for {0}", p.Name) : $"{Words.T("Connect")} {p.Name}");
                DockPanel.SetDock(button, Dock.Right);
                row.Children.Add(button);
                var text = new TextBlock { Style = St("AB.Text"), FontSize = 14, TextWrapping = TextWrapping.NoWrap, TextTrimming = TextTrimming.CharacterEllipsis, VerticalAlignment = VerticalAlignment.Center };
                text.Inlines.Add(new System.Windows.Documents.Run(p.Name) { FontWeight = FontWeights.Medium });
                var state = new System.Windows.Documents.Run("   " + StateOf(peers, p));
                state.SetResourceReference(System.Windows.Documents.TextElement.ForegroundProperty, "AB.MutedForeground");
                text.Inlines.Add(state);
                row.Children.Add(text);
                var border = new Border { Style = (Style)Resources["Row"], Background = Brushes.Transparent, Child = row };
                border.ContextMenu = new ContextMenu();
                border.ContextMenuOpening += (_, _) => border.ContextMenu = PeerMenu(p);
                PeersPanel.Children.Add(border);
            }
        }

        private void ShowAirWeb()
        {
            var aw = AirBridge.AirWeb.AirWebHost.Session;
            if (aw == null) AirWebSub.Text = Words.T("Share with a device that has no AirBridge");
            else
            {
                int n = aw.Peers.Count;
                AirWebSub.Text = n == 0 ? Words.T("No one connected yet") : n == 1 ? Words.T("1 device connected") : Words.T("{0} devices connected", n);
            }
            AirWebOpen.Content = aw == null ? Words.T("Start") : Words.T("Open");
            AutomationProperties.SetName(AirWebOpen, Words.T("Open AirWeb"));
            AirWebStop.Visibility = aw == null ? Visibility.Collapsed : Visibility.Visible;
        }

        private void ShowAdd(PeerService peers, bool online)
        {
            if (!_addOpen) { QrCodeImage.Source = null; _qrData = null; return; } // not kept in memory while closed
            string? uri = peers.PairingUri;
            if (uri == null)
            {
                QrCodeImage.Source = null;
                _qrData = null;
                QrPlaceholder.Text = peers.IsPaused ? Words.T("AirBridge is paused") : peers.Port == 0 ? Words.T("Starting…") : Words.T("No network connection");
                QrPlaceholder.Visibility = Visibility.Visible;
            }
            else if (uri != _qrData)
            {
                _qrData = uri;
                QrCodeImage.Source = UiKit.RenderQr(uri, 6);
                QrPlaceholder.Visibility = Visibility.Collapsed;
            }
            QrCodeImage.Opacity = peers.PairingLocked ? 0.25 : 1;
            LockedText.Visibility = peers.PairingLocked ? Visibility.Visible : Visibility.Collapsed;
            AddressText.Text = online ? $"{peers.BestAddress}:{peers.Port}" : "";
        }

        private void ShowSettings()
        {
            ThemeNow.Text = ThemeName(UiSettings.Theme);
            DropShelfSwitch.IsChecked = AirBridge.Drop.DropSettings.ShelfEnabled;
            PreviewSwitch.IsChecked = UiSettings.SpacePreview;
            NotifsSwitch.IsChecked = Phone.PhoneSettings.ShowNotifs;
            CallsSwitch.IsChecked = Phone.PhoneSettings.ShowCalls;
            string ring = Phone.PhoneSettings.RingMode switch
            {
                Phone.RingMode.Always => Words.T("Always"),
                Phone.RingMode.Never => Words.T("Never"),
                _ => Words.T("Smart"),
            };
            RingModeButton.Content = ring;
            RingRow.Visibility = Phone.PhoneSettings.ShowCalls ? Visibility.Visible : Visibility.Collapsed;
            TalkSwitch.IsChecked = Phone.PhoneSettings.TalkHere;
            IPhoneSwitch.IsChecked = Phone.PhoneSettings.IPhoneAlerts;
            IPhoneRow.Visibility = App.Peers?.PairedPeers().Any(p => p.Plat == "ios") == true ? Visibility.Visible : Visibility.Collapsed;
            TalkRow.Visibility = Phone.PhoneSettings.ShowCalls && Phone.CallAudio.Supported ? Visibility.Visible : Visibility.Collapsed;
            StartupRow.Visibility = Startup.Supported ? Visibility.Visible : Visibility.Collapsed;
            if (Startup.Supported) StartupSwitch.IsChecked = Startup.Enabled;
            QrOnlySwitch.IsChecked = NetSettings.QrOnlyPairing;
            CaptureKeysSwitch.IsChecked = UiSettings.CaptureKeyboard;
        }

        private static string ThemeName(ThemeMode mode) => mode switch
        {
            ThemeMode.Light => Words.T("Light"),
            ThemeMode.Dark => Words.T("Dark"),
            _ => Words.T("Same as Windows"),
        };

        private void ChangeTheme_Click(object sender, RoutedEventArgs e)
        {
            var menu = new ContextMenu { PlacementTarget = ThemeButton, Placement = PlacementMode.Bottom };
            foreach (var mode in new[] { ThemeMode.System, ThemeMode.Light, ThemeMode.Dark })
            {
                var m = new MenuItem { Header = ThemeName(mode), IsCheckable = true, IsChecked = UiSettings.Theme == mode };
                m.Checked += (_, _) => { menu.IsOpen = false; UiSettings.Theme = mode; Theme.Apply(); Refresh(); };
                menu.Items.Add(m);
            }
            menu.IsOpen = true;
        }

        // ------------------------------------------------------------------ tabs

        private void Tab_Checked(object sender, RoutedEventArgs e)
        {
            if (SettingsPage == null) return; // still being built
            if (sender == TabDesk)
            {
                _deskJustChecked = true; // its Click follows at once
                Dispatcher.BeginInvoke(new Action(() => _deskJustChecked = false));
            }
            _lastTab = sender == TabTransfers ? 1 : sender == TabClipboard ? 2 : sender == TabSettings ? 3 : 0;
            ShowPages();
            RefreshTransfers();
            Scroll.ScrollToTop();
        }

        /// <summary>The Desk tab, pressed while Add device shows, goes back to the desk.</summary>
        private void DeskTab_Click(object sender, RoutedEventArgs e)
        {
            if (!_addOpen || _deskJustChecked) return;
            _addTouched = true;
            _addOpen = false;
            Refresh();
        }

        private void ShowPages()
        {
            bool desk = TabDesk.IsChecked == true;
            DeskPage.Visibility = desk && !_addOpen ? Visibility.Visible : Visibility.Collapsed;
            AddPage.Visibility = desk && _addOpen ? Visibility.Visible : Visibility.Collapsed;
            TransfersPage.Visibility = TabTransfers.IsChecked == true ? Visibility.Visible : Visibility.Collapsed;
            if (TabClipboard.IsChecked == true) ClipboardPage.Content ??= new ClipboardFiltersView();
            ClipboardPage.Visibility = TabClipboard.IsChecked == true ? Visibility.Visible : Visibility.Collapsed;
            SettingsPage.Visibility = TabSettings.IsChecked == true ? Visibility.Visible : Visibility.Collapsed;
        }

        // ------------------------------------------------------------------ transfers

        private void RefreshTransfers()
        {
            if (TransfersPage == null || TabTransfers.IsChecked != true) return;
            TransfersPanel.Children.Clear();
            var items = TransferHistory.Items;
            if (items.Count == 0) TransfersPanel.Children.Add(Words1(Words.T("No transfers since AirBridge started."), "AB.Text.Caption", 14));
            foreach (var t in items) TransfersPanel.Children.Add(BuildTransferRow(t));
        }

        private UIElement BuildTransferRow(TransferView t)
        {
            var grid = new Grid();
            grid.ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(2, GridUnitType.Star) });
            grid.ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(3, GridUnitType.Star) });
            grid.ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(72) });
            grid.ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(96) });

            var text = new StackPanel { VerticalAlignment = VerticalAlignment.Center, Margin = new Thickness(0, 0, 16, 0) };
            var name = Words1(t.Label);
            name.FontWeight = FontWeights.Medium; name.TextWrapping = TextWrapping.NoWrap; name.TextTrimming = TextTrimming.CharacterEllipsis;
            text.Children.Add(name);
            var meta = Words1((t.Incoming ? Words.T("From {0}", t.PeerName) : Words.T("To {0}", t.PeerName)) + (t.State == TransferState.Failed && t.Error != null ? $" · {t.Error}" : ""), "AB.Text.Caption", 13);
            meta.ToolTip = t.Error;
            text.Children.Add(meta);
            grid.Children.Add(text);

            var bar = new ProgressBar { Style = St("AB.Progress"), Value = t.Fraction, VerticalAlignment = VerticalAlignment.Center };
            if (t.State == TransferState.Failed) bar.SetResourceReference(Control.ForegroundProperty, "AB.Destructive");
            Grid.SetColumn(bar, 1);
            grid.Children.Add(bar);

            string pct = t.State == TransferState.Failed ? Words.T("Failed") : $"{(int)(t.Fraction * 100)}%";
            var right = Words1(pct);
            right.TextAlignment = TextAlignment.Right; right.VerticalAlignment = VerticalAlignment.Center;
            Grid.SetColumn(right, 2);
            grid.Children.Add(right);

            var saved = t.Incoming ? t.Saved : t.Sources;
            Button? action = t.State == TransferState.Active ? Act(Words.T("Cancel"), false, () => App.Peers?.Transfers.Cancel(t.Key))
                : t.State == TransferState.Done && saved.Count > 0 ? Act(Words.T("Show"), false, () => ShowInFolder(saved))
                : null;
            if (action != null)
            {
                action.Margin = new Thickness(16, 0, 0, 0);
                action.VerticalAlignment = VerticalAlignment.Center;
                Grid.SetColumn(action, 3);
                grid.Children.Add(action);
            }

            var row = new Border { Style = (Style)Resources["Row"], MinHeight = 72, Background = Brushes.Transparent, Child = grid };
            AutomationProperties.SetName(row, $"{(t.Incoming ? "Receiving" : "Sending")} {t.Label}, {pct}");
            // Its card was swiped to the background: a click brings it back on screen.
            if (AirBridge.Drop.TransferHud.Backgrounded.Any(c => c.TransferKey == t.Key))
            {
                row.Cursor = Cursors.Hand;
                row.ToolTip = Words.T("Show the card again");
                row.MouseLeftButtonUp += (_, e) => { e.Handled = true; AirBridge.Drop.TransferHud.BringBackTransfer(t.Key); };
            }
            return row;
        }

        private static void ShowInFolder(IReadOnlyList<string> files)
        {
            var path = files.FirstOrDefault(File.Exists);
            if (path == null) return;
            try { System.Diagnostics.Process.Start(new System.Diagnostics.ProcessStartInfo("explorer.exe", $"/select,\"{path}\"") { UseShellExecute = true }); }
            catch (Exception ex) { Log.Warn($"Show in folder failed: {ex.Message}"); }
        }

        // ------------------------------------------------------------------ devices

        private string? _forgetting;
        private readonly Dictionary<string, DateTime> _connecting = new();

        private void Connect(string id)
        {
            _connecting[id] = DateTime.UtcNow;
            App.Peers?.ConnectNow(id);
            Refresh();
        }

        private void OpenMenu(Button from, PairedPeerView p)
        {
            var menu = PeerMenu(p);
            menu.PlacementTarget = from;
            menu.Placement = PlacementMode.Bottom;
            menu.IsOpen = true;
        }

        private void More_Click(object sender, RoutedEventArgs e) { if (_device is { } p) OpenMenu(MoreButton, p); }

        private ContextMenu PeerMenu(PairedPeerView p)
        {
            var menu = new ContextMenu();
            void Add(string header, Action run) { var m = new MenuItem { Header = header }; m.Click += (_, _) => run(); menu.Items.Add(m); }
            void Line() { if (menu.Items.Count > 0 && menu.Items[^1] is not Separator) menu.Items.Add(new Separator()); }
            var peer = p.Connected ? PeerDirectory.Find(p.Id) : null;
            if (peer != null && (PhoneMirrorHub.CanMirror(peer) || PhoneMirrorHub.CanShowScreen(peer)))
                Add(PhoneMirrorHub.IsComputer(peer) ? Words.T("Show Screen") : Words.T("Mirror Screen"), () => { PhoneMirrorWindows.Show(peer); });
            if (peer != null) Add(Words.T("Send Files…"), PickFiles);
            // Files with this device, both directions: nothing is accepted from it and nothing is sent to it while off.
            var files = new MenuItem { Header = Words.T("Allow files with this device"), IsCheckable = true, IsChecked = PeerFiles.Allows(App.Peers?.Store.Get(p.Id)) };
            files.Click += (_, _) => App.Peers?.Store.Update(p.Id, r => r.AllowFiles = files.IsChecked);
            menu.Items.Add(files);
            // Pro mirroring (8.9) for phones: set it up, or turn it on/off and forget it.
            if (peer is { Platform: "android" } || (!p.Connected && Phone.ProMirror.Get(p.Id) != null))
            {
                Line();
                string? ip = App.Peers?.ReadySessions().FirstOrDefault(x => x.PeerId == p.Id)?.RemoteAddress?.Replace("::ffff:", "");
                if (Phone.ProMirror.Get(p.Id) is not Phone.ProMirror.Record r) Add(Words.T("Set Up Pro Mirroring…"), () => Phone.ProMirrorSetupWindow.Open(p.Id, p.Name, ip));
                else
                {
                    var toggle = new MenuItem { Header = Words.T("Use Pro Mirroring"), IsCheckable = true, IsChecked = r.Enabled };
                    toggle.Click += (_, _) => Phone.ProMirror.SetEnabled(p.Id, toggle.IsChecked);
                    menu.Items.Add(toggle);
                    Add(Words.T("Set Up Again…"), () => Phone.ProMirrorSetupWindow.Open(p.Id, p.Name, ip));
                    Add(Words.T("Forget Pro Mirroring"), () => Phone.ProMirror.Forget(p.Id));
                }
            }
            Line();
            if (p.Connected) Add(Words.T("Disconnect"), () => App.Peers?.Disconnect(p.Id));
            else Add(Words.T("Connect"), () => Connect(p.Id));
            Add(Words.T("Forget Device…"), () => { _forgetting = p.Id; Refresh(); TabDesk.IsChecked = true; Scroll.ScrollToTop(); }); // asked above the desk
            return menu;
        }

        /// <summary>User-facing text for §10.1 link_fail reasons.</summary>
        public static string LinkFailText(string? reason) => reason switch
        {
            LinkWire.Reason.HotspotActive => Words.T("Turn off Mobile Hotspot on this PC to use a fast link."),
            LinkWire.Reason.NoGoSupport => Words.T("This PC's Wi-Fi adapter could not start a Wi-Fi Direct group."),
            LinkWire.Reason.RadioOff => Words.T("Wi-Fi is off on this PC."),
            LinkWire.Reason.NoIp => Words.T("The Wi-Fi Direct adapter got no address."),
            LinkWire.Reason.JoinFailed => Words.T("The phone could not join the PC's Wi-Fi Direct network."),
            LinkWire.Reason.ApprovalDenied => Words.T("The connection request was declined on the phone."),
            LinkWire.Reason.Vpn => Words.T("A VPN is blocking the local connection."),
            LinkWire.Reason.ApiLevel => Words.T("The phone's Android version cannot join (Android 10 or later needed)."),
            LinkWire.Reason.Timeout => Words.T("The fast link did not come up in time."),
            LinkWire.Reason.Busy => Words.T("A fast link or transfer is already running."),
            LinkWire.Reason.User => Words.T("Cancelled."),
            _ => Words.T("Fast link failed ({0}).", reason),
        };

        private void Title_MouseLeftButtonUp(object sender, MouseButtonEventArgs e)
        {
            // Hidden Debug window for the Wi-Fi Direct device tests (S-W1/S-W3/S-W4): Ctrl+Shift+click "This PC".
            if ((Keyboard.Modifiers & (ModifierKeys.Control | ModifierKeys.Shift)) != (ModifierKeys.Control | ModifierKeys.Shift)) return;
            ShowSingle(() => new LinkDebugWindow());
        }

        private static void ShowSingle<T>(Func<T> create) where T : Window
        {
            Application.Current.Dispatcher.BeginInvoke(new Action(() =>
            {
                var existing = Application.Current.Windows.OfType<T>().FirstOrDefault();
                if (existing != null) { existing.Activate(); return; }
                create().Show();
            }));
        }

        private void OpenHostDiscovery_Click(object sender, RoutedEventArgs e)
        {
            ShowSingle(() => new HostDiscoveryWindow());
        }

        private void OpenArrangement_Click(object sender, RoutedEventArgs e)
        {
            ShowSingle(() => new DisplayArrangementWindow());
        }

        private void OpenGuide_Click(object sender, RoutedEventArgs e)
        {
            GuideWindow.ShowNow();
        }

        private void OpenSetup_Click(object sender, RoutedEventArgs e)
        {
            SetupWindow.ShowNow();
        }

        private void OpenNetworkCheck_Click(object sender, RoutedEventArgs e)
        {
            ShowSingle(() => new NetworkCheckWindow());
        }

        private void AirWeb_Click(object sender, RoutedEventArgs e)
        {
            AirBridge.AirWeb.AirWebHost.Show();
        }

        // ------------------------------------------------------------------ files

        private void Files_DragOver(object sender, DragEventArgs e)
        {
            e.Effects = e.Data.GetDataPresent(DataFormats.FileDrop) ? DragDropEffects.Copy : DragDropEffects.None;
            e.Handled = true;
        }

        private static string[] Dropped(DragEventArgs e) => e.Data.GetData(DataFormats.FileDrop) as string[] ?? Array.Empty<string>();

        private void Window_Drop(object sender, DragEventArgs e)
        {
            var files = Dropped(e);
            if (files.Length > 0) App.ShowSendWindow(files);
        }

        /// <summary>Dropped on the device: straight to it, with the same undo card as the drop shelf.</summary>
        private void Device_Drop(object sender, DragEventArgs e)
        {
            e.Handled = true;
            SendToDevice(Dropped(e));
        }

        private void SendToDevice(string[] paths)
        {
            if (paths.Length == 0) return;
            // Not connected, or a folder among them: the send window says what it can do.
            if (Ready(_device?.Id) is { } peer && peer.Caps.Contains("xfer") && paths.All(File.Exists))
                AirBridge.Drop.TransferHud.QueueSend(paths, peer);
            else App.ShowSendWindow(paths);
        }

        private static string[] ChooseFiles()
        {
            var dlg = new Microsoft.Win32.OpenFileDialog { Multiselect = true, Title = Words.T("Choose files to send") };
            return dlg.ShowDialog() == true ? dlg.FileNames : Array.Empty<string>();
        }

        private void DeviceShape_Click(object sender, RoutedEventArgs e) => SendToDevice(ChooseFiles());

        private void SendFiles_Click(object sender, RoutedEventArgs e) => PickFiles();

        private void PickFiles()
        {
            var files = ChooseFiles();
            if (files.Length > 0) App.ShowSendWindow(files);
        }

        private void AddDevice_Click(object sender, RoutedEventArgs e)
        {
            _addTouched = true;
            _addOpen = !_addOpen;
            if (_addOpen) App.Peers?.Secrets.OnQrShown();
            Refresh();
            Scroll.ScrollToTop();
        }

        private static List<PeerInfo> MirrorablePhones() =>
            App.Peers?.Peers().Where(x => !PhoneMirrorHub.IsComputer(x) && PhoneMirrorHub.CanMirror(x)).ToList() ?? new();

        /// <summary>The device on the desk, or the one phone there is; several phones: ask which.</summary>
        private void Mirror_Click(object sender, RoutedEventArgs e)
        {
            var phones = MirrorablePhones();
            if (Ready(_device?.Id) is { } here && (PhoneMirrorHub.CanMirror(here) || PhoneMirrorHub.CanShowScreen(here))) { PhoneMirrorWindows.Show(here); return; }
            if (phones.Count == 1) { PhoneMirrorWindows.Show(phones[0]); return; }
            var menu = new ContextMenu { PlacementTarget = MirrorButton, Placement = PlacementMode.Bottom };
            foreach (var p in phones) { var m = new MenuItem { Header = p.Name }; m.Click += (_, _) => PhoneMirrorWindows.Show(p); menu.Items.Add(m); }
            menu.IsOpen = phones.Count > 0;
        }

        /// <summary>The name was clicked: edit in place.</summary>
        private void RenameRow_Click(object sender, RoutedEventArgs e)
        {
            var peers = App.Peers;
            if (peers == null) return;
            NameBox.Text = peers.Identity.Name;
            RenameRow.Visibility = Visibility.Collapsed;
            RenameEdit.Visibility = Visibility.Visible;
            NameBox.Focus();
            NameBox.SelectAll();
        }

        private void NameBox_KeyDown(object sender, KeyEventArgs e)
        {
            if (e.Key == Key.Enter) { NameSave_Click(sender, e); e.Handled = true; }
            else if (e.Key == Key.Escape) { NameCancel_Click(sender, e); e.Handled = true; }
        }

        private void NameSave_Click(object sender, RoutedEventArgs e)
        {
            var peers = App.Peers;
            string name = NameBox.Text.Trim();
            if (peers != null && name.Length > 0 && name != peers.Identity.Name) peers.RenameSelf(name);
            NameCancel_Click(sender, e);
        }

        private void NameCancel_Click(object sender, RoutedEventArgs e)
        {
            RenameEdit.Visibility = Visibility.Collapsed;
            RenameRow.Visibility = Visibility.Visible;
            Keyboard.ClearFocus();
            Refresh();
        }

        private void StopAirWeb_Click(object sender, RoutedEventArgs e) => AirBridge.AirWeb.AirWebHost.Stop();

        private void ToggleCaptureKeys_Click(object sender, RoutedEventArgs e) => UiSettings.CaptureKeyboard = CaptureKeysSwitch.IsChecked == true;

        private void ToggleQrOnly_Click(object sender, RoutedEventArgs e) => NetSettings.QrOnlyPairing = QrOnlySwitch.IsChecked == true;

        private void ToggleStartup_Click(object sender, RoutedEventArgs e)
        {
            Startup.Enabled = StartupSwitch.IsChecked == true;
            Refresh();
        }

        private void ToggleDropShelf_Click(object sender, RoutedEventArgs e)
        {
            AirBridge.Drop.DropSettings.ShelfEnabled = !AirBridge.Drop.DropSettings.ShelfEnabled;
            Refresh();
        }

        private void TogglePreview_Click(object sender, RoutedEventArgs e)
        {
            UiSettings.SpacePreview = !UiSettings.SpacePreview;
            Refresh();
        }

        private void Pause_Click(object sender, RoutedEventArgs e) => App.TogglePause();

        private void OpenPhoneNotifs_Click(object sender, RoutedEventArgs e) => Phone.PhoneNotifsWindow.ShowWindow();

        private void TogglePhoneNotifs_Click(object sender, RoutedEventArgs e)
        {
            Phone.PhoneSettings.ShowNotifs = !Phone.PhoneSettings.ShowNotifs;
            Refresh();
        }

        private void ToggleIPhone_Click(object sender, RoutedEventArgs e) => Phone.PhoneSettings.IPhoneAlerts = IPhoneSwitch.IsChecked == true;

        private void ToggleTalkHere_Click(object sender, RoutedEventArgs e)
        {
            Phone.PhoneSettings.TalkHere = TalkSwitch.IsChecked == true;
        }

        private void TogglePhoneCalls_Click(object sender, RoutedEventArgs e)
        {
            Phone.PhoneSettings.ShowCalls = !Phone.PhoneSettings.ShowCalls;
            Refresh();
        }

        /// <summary>Smart (rings where you are) → Always → Never.</summary>
        private void RingMode_Click(object sender, RoutedEventArgs e)
        {
            Phone.PhoneSettings.RingMode = Phone.PhoneSettings.RingMode switch
            {
                Phone.RingMode.Smart => Phone.RingMode.Always,
                Phone.RingMode.Always => Phone.RingMode.Never,
                _ => Phone.RingMode.Smart,
            };
            Refresh();
        }

        private void Quit_Click(object sender, RoutedEventArgs e) => Application.Current.Shutdown();
    }
}

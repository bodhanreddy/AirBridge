using System;
using System.Windows;
using System.Windows.Media;
using Microsoft.Win32;

namespace AirBridge
{
    public enum ThemeMode { System, Light, Dark }

    /// <summary>
    /// Light and dark colours of the "Desk" design. The brushes live in the application's resources under AB.* keys; XAML
    /// reads them with DynamicResource and code with <see cref="Paint"/>, so an open window changes with the theme.
    /// </summary>
    public static class Theme
    {
        public static bool IsDark { get; private set; }

        /// <summary>UI thread: the colours just changed (window title bars follow).</summary>
        public static event Action? Changed;

        /// <summary>Before the first window: puts the colours in place and follows Windows' own light / dark switch.</summary>
        public static void Start()
        {
            Apply();
            SystemEvents.UserPreferenceChanged += OnSystemChanged;
        }

        /// <summary>SystemEvents is static and would keep its handler after the app is gone.</summary>
        public static void Stop() => SystemEvents.UserPreferenceChanged -= OnSystemChanged;

        private static void OnSystemChanged(object sender, UserPreferenceChangedEventArgs e)
        {
            if (e.Category != UserPreferenceCategory.General) return;
            Application.Current?.Dispatcher.BeginInvoke(new Action(() => { if (Wanted() != IsDark) Apply(); }));
        }

        private static bool Wanted() => UiSettings.Theme switch
        {
            ThemeMode.Light => false,
            ThemeMode.Dark => true,
            _ => WindowsIsDark(),
        };

        private static bool WindowsIsDark()
        {
            try
            {
                using var key = Registry.CurrentUser.OpenSubKey(@"Software\Microsoft\Windows\CurrentVersion\Themes\Personalize");
                return key?.GetValue("AppsUseLightTheme") is int light && light == 0;
            }
            catch { return false; }
        }

        public static void Apply()
        {
            IsDark = Wanted();
            var bg = Rgb(IsDark ? 0x141414u : 0xFFFFFFu);
            var surface = Rgb(IsDark ? 0x1E1E1Eu : 0xF2F2F1u);
            var line = Rgb(IsDark ? 0x303030u : 0xDEDEDDu);
            var ink = Rgb(IsDark ? 0xEDEDEDu : 0x141414u);
            var muted = Rgb(IsDark ? 0x9C9C9Cu : 0x616161u);
            var accent = Rgb(IsDark ? 0xFF8A4Cu : 0xC2410Cu);

            Set("AB.Background", bg);
            Set("AB.Surface", surface);
            Set("AB.Line", line);
            Set("AB.Foreground", ink);
            Set("AB.MutedForeground", muted);
            Set("AB.Accent", accent);
            Set("AB.OnAccent", bg); // words on an ink-filled button
            Set("AB.HoverOverlay", Color.FromArgb(0x0F, ink.R, ink.G, ink.B));
            Set("AB.PressOverlay", Color.FromArgb(0x1F, ink.R, ink.G, ink.B));
            Set("AB.Destructive", Rgb(IsDark ? 0xFF7A7Au : 0xB3261Eu));
            Set("AB.Warning", Rgb(IsDark ? 0xFFC53Du : 0x8A5A00u));
            Changed?.Invoke();
        }

        private static Color Rgb(uint v) => Color.FromRgb((byte)(v >> 16), (byte)(v >> 8), (byte)v);

        private static void Set(string key, Color color)
        {
            var brush = new SolidColorBrush(color);
            brush.Freeze();
            Application.Current.Resources[key] = brush;
        }

        /// <summary>For a window that colours itself in code: <paramref name="redraw"/> runs when the theme changes while it is open.</summary>
        public static void Follow(Window window, Action redraw)
        {
            Changed += redraw;
            window.Closed += (_, _) => Changed -= redraw;
        }

        /// <summary>Colours a part of a window built in code, and keeps it right when the theme changes.</summary>
        public static T Paint<T>(this T element, DependencyProperty property, string key) where T : FrameworkElement
        {
            element.SetResourceReference(property, key);
            return element;
        }
    }
}

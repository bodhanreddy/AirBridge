using System;
using System.IO;
using System.Text.Json;

namespace AirBridge.Net
{
    /// <summary>Network settings, in %LOCALAPPDATA%\AirBridge\network.json. A missing file or value means the default.</summary>
    public static class NetSettings
    {
        private sealed class Stored
        {
            /// <summary>Accept pairing by QR code only (no 6-digit code). Off by default.</summary>
            public bool QrOnlyPairing { get; set; }
        }

        private static readonly string FilePath = Path.Combine(Log.Dir, "network.json");
        private static readonly object Gate = new();
        private static Stored? _s;

        /// <summary>Raised (on the caller's thread) after a setting changed.</summary>
        public static event Action? Changed;

        public static bool QrOnlyPairing
        {
            get { lock (Gate) return Load().QrOnlyPairing; }
            set { lock (Gate) { Load().QrOnlyPairing = value; Save(); } Changed?.Invoke(); }
        }

        private static Stored Load()
        {
            if (_s != null) return _s;
            try { _s = File.Exists(FilePath) ? JsonSerializer.Deserialize<Stored>(File.ReadAllText(FilePath)) : null; }
            catch (Exception ex) { Log.Warn($"network.json unreadable ({ex.Message}); using defaults"); }
            return _s ??= new Stored();
        }

        private static void Save()
        {
            try
            {
                Directory.CreateDirectory(Log.Dir);
                File.WriteAllText(FilePath, JsonSerializer.Serialize(_s));
            }
            catch (Exception ex) { Log.Warn($"network.json not saved: {ex.Message}"); }
        }
    }
}

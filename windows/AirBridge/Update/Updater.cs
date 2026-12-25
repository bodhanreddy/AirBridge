using System;
using System.Diagnostics;
using System.IO;
using System.Linq;
using System.Net.Http;
using System.Reflection;
using System.Security.Cryptography;
using System.Threading;
using System.Threading.Tasks;
using System.Windows;
using AirBridge.Net;

namespace AirBridge.Update
{
    /// <summary>
    /// New builds of this fork without leaving the app: looks shortly after the start, once a day and when the popup opens, says so
    /// in a small card, and on "Update" downloads, checks and starts the new one-file exe, which puts itself in place (Install.cs)
    /// and opens again. One request to GitHub, nothing about this PC in it.
    /// </summary>
    public static class Updater
    {
        public enum Phase { None, Ready, Loading, Installing, Failed }
        public sealed record State(Phase Phase, Release? Release = null, double Part = 0, string Why = "");

        private const string Latest = "https://api.github.com/repos/bodhanreddy/AirBridge/releases/latest";
        /// <summary>GitHub allows 60 unsigned requests an hour; opening the popup again soon asks nothing.</summary>
        private static readonly TimeSpan Every = TimeSpan.FromMinutes(10);
        private static DateTime _looked;
        /// <summary>The build the user said "Not now" to: not offered again until the next start.</summary>
        private static int _dismissed;
        private static bool _started;
        private static readonly string Folder = Path.Combine(Log.Dir, "Update");
        private static readonly HttpClient Http = new() { Timeout = Timeout.InfiniteTimeSpan };
        private static Timer? _daily;
        private static CancellationTokenSource? _stop;
        private static Task _running = Task.CompletedTask;
        /// <summary>Held while the state changes, so a cancelled download can't bring its card back.</summary>
        private static readonly object Gate = new();

        public static State Now { get; private set; } = new(Phase.None);
        public static event Action? Changed;

        private static string System => global::System.Runtime.InteropServices.RuntimeInformation.OSArchitecture == global::System.Runtime.InteropServices.Architecture.Arm64 ? "ARM64" : "x64";

        /// <summary>The run number of the GitHub build (csproj); 0 for any other build.</summary>
        private static int Mine => int.TryParse(typeof(Updater).Assembly.GetCustomAttributes<AssemblyMetadataAttribute>()
            .FirstOrDefault(a => a.Key == "ForkBuild")?.Value, out int n) ? n : 0;

        public static void Start()
        {
            Http.DefaultRequestHeaders.UserAgent.ParseAdd("AirBridge");
            try { if (Directory.Exists(Folder)) Directory.Delete(Folder, true); } catch { } // the one that was just installed
            if (!Install.IsInstalled || Mine == 0) return; // a build from source, the zip: nothing to put in place
            _started = true;
            _daily = new Timer(_ => _ = Look(), null, TimeSpan.FromSeconds(8), TimeSpan.FromHours(24));
        }

        /// <summary>Quiet when there is nothing new or no internet.</summary>
        public static async Task Look()
        {
            if (!_started || !UiSettings.UpdateCheck || Now.Phase != Phase.None || DateTime.UtcNow - _looked < Every) return;
            _looked = DateTime.UtcNow;
            try
            {
                using var limit = new CancellationTokenSource(TimeSpan.FromSeconds(30));
                string json = await Http.GetStringAsync(Latest, limit.Token).ConfigureAwait(false);
                if (LatestRelease.Newer(json, "AirBridge-Windows-" + System + ".exe", Mine) is not { } r) return;
                if (!UiSettings.UpdateCheck || r.Build == _dismissed || Now.Phase != Phase.None) return;
                Log.Info($"update: build {r.Build} is there");
                Set(new(Phase.Ready, r));
                App.Notify(Words.T("AirBridge {0} is ready", r.Build), Words.T("Open AirBridge to update. It takes a moment."));
            }
            catch (Exception ex) { _looked = default; Log.Info("update: no answer: " + ex.GetType().Name); }
        }

        /// <summary>The switch in Settings. Off also takes a card that is showing away.</summary>
        public static void Switch(bool on)
        {
            UiSettings.UpdateCheck = on;
            if (!on) { if (Now.Phase != Phase.Installing) Later(); return; }
            _dismissed = 0;
            _looked = default;
            _ = Look();
        }

        /// <summary>Until the next start.</summary>
        public static void Later()
        {
            lock (Gate)
            {
                if (Now.Phase == Phase.Installing) return;
                _stop?.Cancel();
                _dismissed = Now.Release?.Build ?? 0;
                Set(new(Phase.None));
            }
        }

        /// <summary>UI thread.</summary>
        public static Task Update()
        {
            if (Now.Release is not { } r || Now.Phase is Phase.Loading or Phase.Installing) return Task.CompletedTask;
            bool again = Now.Phase == Phase.Failed;
            var stop = _stop = new CancellationTokenSource();
            var previous = _running;
            return _running = Run(r, again, previous, stop);
        }

        /// <summary>Installing closes AirBridge, so not while it is moving files, mirroring or serving AirWeb. UI thread.</summary>
        private static bool Busy() =>
            App.Peers?.Transfers.HasActive == true || AirBridge.AirWeb.AirWebHost.Session is { ActiveTransfers: > 0 }
            || PhoneMirrorWindows.Any || AirBridge.Input.MirrorSource.Sending || AirBridge.Phone.ProMirror.AnyActive;

        private static string BusyText() => Words.T("AirBridge is in use (files, mirroring or AirWeb). Try again when it's done.");

        /// <summary>Changes the card, unless this download was cancelled.</summary>
        private static bool Show(CancellationTokenSource stop, State s)
        {
            lock (Gate)
            {
                if (stop.IsCancellationRequested) return false;
                Set(s);
                return true;
            }
        }

        private static async Task Run(Release r, bool again, Task previous, CancellationTokenSource stop)
        {
            if (Busy()) { Show(stop, new(Phase.Failed, r, 0, BusyText())); return; }
            Show(stop, new(Phase.Loading, r));
            string file = Path.Combine(Folder, "AirBridge.exe"), part = file + ".part";
            try
            {
                await previous.ConfigureAwait(false); // a cancelled download may still hold the same file
                // "Try again": the release may have been replaced since we looked.
                if (again)
                {
                    using var limit = CancellationTokenSource.CreateLinkedTokenSource(stop.Token);
                    limit.CancelAfter(TimeSpan.FromSeconds(30));
                    string json = await Http.GetStringAsync(Latest, limit.Token).ConfigureAwait(false);
                    if (LatestRelease.Newer(json, "AirBridge-Windows-" + System + ".exe", Mine) is not { } latest) { Show(stop, new(Phase.None)); return; }
                    r = latest;
                    Show(stop, new(Phase.Loading, r));
                }
                Directory.CreateDirectory(Folder);
                using (var sum = IncrementalHash.CreateHash(HashAlgorithmName.SHA256))
                {
                    using var answer = await Http.GetAsync(r.Url, HttpCompletionOption.ResponseHeadersRead, stop.Token).ConfigureAwait(false);
                    answer.EnsureSuccessStatusCode();
                    long done = 0; int shown = -1;
                    await using (var from = await answer.Content.ReadAsStreamAsync(stop.Token).ConfigureAwait(false))
                    await using (var to = File.Create(part))
                    {
                        var b = new byte[1 << 17];
                        while (true)
                        {
                            using var quiet = CancellationTokenSource.CreateLinkedTokenSource(stop.Token);
                            quiet.CancelAfter(TimeSpan.FromSeconds(30));
                            int n = await from.ReadAsync(b, quiet.Token).ConfigureAwait(false);
                            if (n == 0) break;
                            done += n;
                            if (done > r.Size) throw new InvalidDataException();
                            sum.AppendData(b, 0, n);
                            await to.WriteAsync(b.AsMemory(0, n), stop.Token).ConfigureAwait(false);
                            int pct = (int)(done * 100 / r.Size);
                            if (pct != shown) { shown = pct; Show(stop, new(Phase.Loading, r, pct / 100.0)); }
                        }
                    }
                    if (done != r.Size || Convert.ToHexString(sum.GetHashAndReset()).ToLowerInvariant() != r.Sha256) throw new InvalidDataException();
                }
                File.Move(part, file, true);
                // Asked again here: something may have started during the download.
                if (await Application.Current.Dispatcher.InvokeAsync(Busy)) { Show(stop, new(Phase.Failed, r, 0, BusyText())); return; }
                if (!Show(stop, new(Phase.Installing, r))) return; // "Not now" at the last moment
                Log.Info($"update: installing build {r.Build}");
                // --reinstall: every fork build has the same version number, so never let the installer think this one is older.
                Process.Start(new ProcessStartInfo(file, "--reinstall") { UseShellExecute = false, WorkingDirectory = Folder });
                _ = Application.Current.Dispatcher.BeginInvoke(new Action(() => Application.Current.Shutdown()));
            }
            catch (Exception) when (stop.IsCancellationRequested) { TryDelete(part); }
            catch (Exception ex)
            {
                Log.Warn("update: " + ex.Message);
                TryDelete(part);
                Show(stop, new(Phase.Failed, r, 0, ex switch
                {
                    InvalidDataException => Words.T("The download was not complete or not genuine, so it was thrown away."),
                    IOException when ex.HResult == unchecked((int)0x80070070) => Words.T("There isn't enough room on this PC."),
                    _ => Words.T("No connection to the download. Try again in a moment."),
                }));
            }
        }

        private static void TryDelete(string f) { try { File.Delete(f); } catch { } }

        private static void Set(State s) { Now = s; Changed?.Invoke(); }
    }
}

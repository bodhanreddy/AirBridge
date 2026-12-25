using System;
using System.Diagnostics;
using System.IO;
using System.IO.Compression;
using System.Linq;
using System.Reflection;
using System.Runtime.InteropServices;
using System.Runtime.InteropServices.ComTypes;
using System.Threading;
using System.Windows;
using AirBridge.Net;
using Microsoft.Win32;
using Windows.Management.Deployment;

namespace AirBridge
{
    /// <summary>
    /// The one-file download (AirBridge-Windows-x64.exe). Double-clicked from Downloads, it installs itself for this user:
    /// copies itself to %LOCALAPPDATA%\Programs\AirBridge, unpacks what it carries (Pro mirroring's server), adds Start menu and desktop shortcuts and an entry under Installed apps (with
    /// Uninstall), then starts the installed copy. No admin prompt, no .NET to download. A newer download updates the
    /// installed copy the same way; an older or equal one just starts it. The folder build (zip) never does any of this.
    /// </summary>
    public static class Install
    {
        private const string ExtraPrefix = "extra/";
        private const string UninstallKey = @"Software\Microsoft\Windows\CurrentVersion\Uninstall\AirBridge";

        public static string Dir => Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData), "Programs", "AirBridge");
        public static string Exe => Path.Combine(Dir, "AirBridge.exe");

        /// <summary>True for the one-file build (its assemblies live inside the exe, so they have no path).</summary>
        private static bool IsOneFile => string.IsNullOrEmpty(typeof(Install).Assembly.Location)
                                         && typeof(Install).Assembly.GetManifestResourceNames().Any(n => n.StartsWith(ExtraPrefix, StringComparison.Ordinal));

        /// <summary>This is the installed copy, the one a newer download replaces.</summary>
        public static bool IsInstalled => IsOneFile && Environment.ProcessPath is { } me && string.Equals(Path.GetFullPath(me), Path.GetFullPath(Exe), StringComparison.OrdinalIgnoreCase);

        private static Version MyVersion => typeof(Install).Assembly.GetName().Version ?? new Version(0, 0);

        /// <summary>
        /// No questions and no window: what winget, Scoop and scripts pass. "--quiet" is ours; "/S", "/quiet" and
        /// "--silent" are what other installers use, so those work too.
        /// </summary>
        public static bool Quiet(string[] args) =>
            args.Any(a => a is "--quiet" or "--silent" || a.Equals("/S", StringComparison.OrdinalIgnoreCase) || a.Equals("/quiet", StringComparison.OrdinalIgnoreCase));

        /// <summary>
        /// Runs before anything else. True when this process is done: it installed (or found) the installed copy and
        /// started it, or it uninstalled. False: carry on as AirBridge.
        /// </summary>
        public static bool Handle(string[] args)
        {
            if (args.Contains("--uninstall")) { Uninstall(Quiet(args)); return true; }
            if (!IsOneFile) return false;
            string? me = Environment.ProcessPath;
            if (me == null) return false;
            if (string.Equals(Path.GetFullPath(me), Path.GetFullPath(Exe), StringComparison.OrdinalIgnoreCase)) return false;

            bool installing = false, swapped = false;
            try
            {
                Version? installed = InstalledVersion();
                // Also a different build of the same version (a fixed exe re-released under one number): never keep running the old one.
                if (installed == null || installed < MyVersion || (installed == MyVersion && !SameFile(me, Exe)) || args.Contains("--reinstall"))
                {
                    installing = true;
                    Directory.CreateDirectory(Dir);
                    InstallSwap.Replace(me, Exe, StopInstalled, UnpackExtras);
                    swapped = true;
                    // The new build is in place: a shortcut or registry entry that fails must not undo that.
                    try { Shortcuts(); RegisterUninstall(); }
                    catch (Exception ex) { Log.Warn($"Installed, but not fully registered: {ex.Message}"); }
                    Log.Info($"Installed {MyVersion} to {Dir}" + (installed != null ? $" (was {installed})" : ""));
                }
                // A quiet install (winget, Scoop) only installs; AirBridge starts the first time the user opens it.
                if (Quiet(args)) return true;
                StartInstalled(args);
                return true;
            }
            catch (Exception ex)
            {
                Log.Warn($"Install failed: {ex.Message}");
                // winget and Scoop must see the failure, and a quiet install never starts anything.
                if (installing && Quiet(args)) Environment.Exit(1);
                // An update that did not go in: go back to the installed copy, not on from a temporary folder.
                if (installing && !swapped && File.Exists(Exe))
                {
                    try
                    {
                        StopInstalled(); // the one that started this update must be gone, or the next one just hands off to it
                        StartInstalled(args);
                        MessageBox.Show(Words.T("AirBridge couldn't install the update. Your previous version was started instead.") + "\n\n" + ex.Message,
                                        "AirBridge", MessageBoxButton.OK, MessageBoxImage.Warning);
                        return true;
                    }
                    catch (Exception again) { Log.Warn($"The installed copy did not start either: {again.Message}"); }
                }
                // A first install that fails (a locked folder, a full disk): run from where it is rather than not at all.
                Log.Warn($"Running from {me}");
                return false;
            }
        }

        private static void StartInstalled(string[] args)
        {
            string passOn = string.Join(" ", args.Where(a => a != "--reinstall").Select(a => $"\"{a}\""));
            Process.Start(new ProcessStartInfo(Exe, passOn) { UseShellExecute = false, WorkingDirectory = Dir });
        }

        /// <summary>Same size and same first and last megabyte: the same build (cheap enough to run on every start from Downloads).</summary>
        private static bool SameFile(string a, string b)
        {
            try
            {
                var fa = new FileInfo(a); var fb = new FileInfo(b);
                if (fa.Length != fb.Length) return false;
                using var sa = fa.OpenRead(); using var sb = fb.OpenRead();
                int chunk = (int)Math.Min(1 << 20, fa.Length);
                foreach (long at in new[] { 0L, fa.Length - chunk })
                {
                    byte[] ba = new byte[chunk], bb = new byte[chunk];
                    sa.Seek(at, SeekOrigin.Begin); sb.Seek(at, SeekOrigin.Begin);
                    sa.ReadExactly(ba); sb.ReadExactly(bb);
                    if (!ba.AsSpan().SequenceEqual(bb)) return false;
                }
                return true;
            }
            catch { return false; }
        }

        private static Version? InstalledVersion()
        {
            if (!File.Exists(Exe)) return null;
            var v = FileVersionInfo.GetVersionInfo(Exe);
            return new Version(v.FileMajorPart, v.FileMinorPart, v.FileBuildPart, v.FilePrivatePart);
        }

        /// <summary>
        /// The installed copy is running (an update, an uninstall): ask it to close, then make sure. Never this process:
        /// Uninstall runs from the installed exe, and it used to close itself here before removing anything (#39).
        /// </summary>
        private static void StopInstalled()
        {
            int me = Environment.ProcessId;
            foreach (var p in Process.GetProcessesByName("AirBridge").Concat(Process.GetProcessesByName("AirBridge.Widgets")))
            {
                try
                {
                    if (p.Id == me) continue;
                    string? path = p.MainModule?.FileName;
                    if (path == null || !path.StartsWith(Dir, StringComparison.OrdinalIgnoreCase)) continue;
                    p.CloseMainWindow();
                    if (!p.WaitForExit(2000)) { p.Kill(); p.WaitForExit(3000); }
                }
                catch { }
                finally { p.Dispose(); }
            }
            // Closed while it was controlling another device, AirBridge can leave the cursor blank; put it back.
            Input.CursorHider.Restore(force: true);
        }

        /// <summary>Writes every "extra/..." resource next to the installed exe; a widgets.zip among them is unpacked there.</summary>
        private static void UnpackExtras()
        {
            var asm = typeof(Install).Assembly;
            foreach (string name in asm.GetManifestResourceNames().Where(n => n.StartsWith(ExtraPrefix, StringComparison.Ordinal)))
            {
                string rel = name[ExtraPrefix.Length..].Replace('/', Path.DirectorySeparatorChar).Replace('\\', Path.DirectorySeparatorChar);
                using Stream? s = asm.GetManifestResourceStream(name);
                if (s == null) continue;
                if (rel.Equals("widgets.zip", StringComparison.OrdinalIgnoreCase))
                {
                    using var zip = new ZipArchive(s, ZipArchiveMode.Read);
                    foreach (var e in zip.Entries.Where(e => e.Length > 0 || !e.FullName.EndsWith('/')))
                    {
                        string dest = Path.GetFullPath(Path.Combine(Dir, e.FullName));
                        if (!dest.StartsWith(Path.GetFullPath(Dir), StringComparison.OrdinalIgnoreCase)) continue;
                        Directory.CreateDirectory(Path.GetDirectoryName(dest)!);
                        e.ExtractToFile(dest, overwrite: true);
                    }
                    continue;
                }
                string path = Path.Combine(Dir, rel);
                Directory.CreateDirectory(Path.GetDirectoryName(path)!);
                using var f = File.Create(path);
                s.CopyTo(f);
            }
        }

        private static string StartMenuLink => Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.Programs), "AirBridge.lnk");
        private static string DesktopLink => Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.DesktopDirectory), "AirBridge.lnk");

        private static void Shortcuts()
        {
            MakeLink(StartMenuLink);
            if (!File.Exists(DesktopLink)) MakeLink(DesktopLink);
        }

        private static void MakeLink(string path)
        {
            try
            {
                var link = (IShellLinkW)new ShellLink();
                link.SetPath(Exe);
                link.SetWorkingDirectory(Dir);
                link.SetIconLocation(Exe, 0);
                link.SetDescription("Your devices, one clipboard, one set of files");
                ((IPersistFile)link).Save(path, true);
            }
            catch (Exception ex) { Log.Warn($"Shortcut {path} not made: {ex.Message}"); }
        }

        /// <summary>The entry under Settings › Apps › Installed apps, with Uninstall.</summary>
        private static void RegisterUninstall()
        {
            using var k = Registry.CurrentUser.CreateSubKey(UninstallKey);
            k.SetValue("DisplayName", "AirBridge");
            k.SetValue("DisplayVersion", MyVersion.ToString(3));
            k.SetValue("Publisher", "Shazan Zaidi");
            k.SetValue("DisplayIcon", Exe);
            k.SetValue("InstallLocation", Dir);
            k.SetValue("UninstallString", $"\"{Exe}\" --uninstall");
            k.SetValue("QuietUninstallString", $"\"{Exe}\" --uninstall --quiet");
            k.SetValue("URLInfoAbout", "https://github.com/ShazanZaidii/AirBridge");
            k.SetValue("NoModify", 1, RegistryValueKind.DWord);
            k.SetValue("NoRepair", 1, RegistryValueKind.DWord);
            try
            {
                long bytes = Directory.EnumerateFiles(Dir, "*", SearchOption.AllDirectories).Sum(f => new FileInfo(f).Length);
                k.SetValue("EstimatedSize", (int)(bytes / 1024), RegistryValueKind.DWord);
            }
            catch { }
        }

        /// <summary>
        /// Installed apps › AirBridge › Uninstall, or "--uninstall --quiet" from winget and Scoop. Your pairings and
        /// settings stay, so a reinstall finds them.
        /// </summary>
        private static void Uninstall(bool quiet)
        {
            if (!quiet)
            {
                var answer = MessageBox.Show(Words.T("Remove AirBridge from this PC?") + "\n\n" + Words.T("Your paired devices and settings are kept, in case you install it again."),
                                             Words.T("Uninstall AirBridge"), MessageBoxButton.OKCancel, MessageBoxImage.Question);
                if (answer != MessageBoxResult.OK) return;
            }
            Log.Info("Uninstalling" + (quiet ? " (quiet)" : ""));
            StopInstalled();
            Startup.Enabled = false;
            try
            {
                var pm = new PackageManager();
                foreach (var p in pm.FindPackagesForUser(string.Empty).Where(p => p.Id.Name is "AirBridge.Identity" or "AirBridge.Widgets"))
                    pm.RemovePackageAsync(p.Id.FullName).AsTask().Wait(TimeSpan.FromSeconds(20));
            }
            catch (Exception ex) { Log.Warn($"Uninstall: identity packages not removed: {ex.Message}"); }
            foreach (string l in new[] { StartMenuLink, DesktopLink }) { try { File.Delete(l); } catch { } }
            try { Registry.CurrentUser.DeleteSubKeyTree(UninstallKey, throwOnMissingSubKey: false); } catch { }
            try { ShellIntegration.Unregister(); } catch { }
            try { Phone.PhoneToasts.Unregister(); } catch { }
            // The folder holds this very exe: a short-lived cmd removes it once this process has exited.
            Process.Start(new ProcessStartInfo("cmd.exe", $"/c ping 127.0.0.1 -n 3 > nul & rmdir /s /q \"{Dir}\"")
            {
                CreateNoWindow = true, UseShellExecute = false, WindowStyle = ProcessWindowStyle.Hidden,
            });
        }

        [ComImport, Guid("00021401-0000-0000-C000-000000000046")]
        private class ShellLink { }

        [ComImport, InterfaceType(ComInterfaceType.InterfaceIsIUnknown), Guid("000214F9-0000-0000-C000-000000000046")]
        private interface IShellLinkW
        {
            void GetPath([Out, MarshalAs(UnmanagedType.LPWStr)] System.Text.StringBuilder file, int max, IntPtr data, int flags);
            void GetIDList(out IntPtr idl);
            void SetIDList(IntPtr idl);
            void GetDescription([Out, MarshalAs(UnmanagedType.LPWStr)] System.Text.StringBuilder name, int max);
            void SetDescription([MarshalAs(UnmanagedType.LPWStr)] string name);
            void GetWorkingDirectory([Out, MarshalAs(UnmanagedType.LPWStr)] System.Text.StringBuilder dir, int max);
            void SetWorkingDirectory([MarshalAs(UnmanagedType.LPWStr)] string dir);
            void GetArguments([Out, MarshalAs(UnmanagedType.LPWStr)] System.Text.StringBuilder args, int max);
            void SetArguments([MarshalAs(UnmanagedType.LPWStr)] string args);
            void GetHotkey(out short key);
            void SetHotkey(short key);
            void GetShowCmd(out int cmd);
            void SetShowCmd(int cmd);
            void GetIconLocation([Out, MarshalAs(UnmanagedType.LPWStr)] System.Text.StringBuilder path, int max, out int index);
            void SetIconLocation([MarshalAs(UnmanagedType.LPWStr)] string path, int index);
            void SetRelativePath([MarshalAs(UnmanagedType.LPWStr)] string path, int reserved);
            void Resolve(IntPtr hwnd, int flags);
            void SetPath([MarshalAs(UnmanagedType.LPWStr)] string file);
        }
    }
}

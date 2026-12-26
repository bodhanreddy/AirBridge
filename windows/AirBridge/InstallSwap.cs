using System;
using System.IO;
using System.Threading;

namespace AirBridge
{
    /// <summary>
    /// Puts a new exe where the installed one is without ever leaving a half-written one behind: a full disk or a locked
    /// file keeps the old build. Plain files only, so it is checked without Windows (see AirBridge.DropTests).
    /// </summary>
    public static class InstallSwap
    {
        /// <summary>
        /// Copies <paramref name="source"/> next to <paramref name="target"/> while the old app is untouched, then
        /// <paramref name="stop"/> (close it), <paramref name="extras"/> (what goes beside the exe), and last the swap,
        /// so anything that fails before it is tried again on the next run. Throws on failure.
        /// </summary>
        public static void Replace(string source, string target, Action stop, Action extras, int tries = 10, int waitMs = 300)
        {
            RemoveAbandoned(target);
            string staged = $"{target}.{Environment.ProcessId}.new"; // per process: two installers must not share one
            try
            {
                using (var from = File.OpenRead(source))
                using (var to = File.Create(staged))
                {
                    from.CopyTo(to);
                    to.Flush(flushToDisk: true); // before the rename, or a power cut can leave an empty exe
                }
                stop();
                extras();
                for (int i = 0; ; i++)
                {
                    try { File.Move(staged, target, overwrite: true); return; }
                    // A closing app or a virus scanner holds the old exe for a moment.
                    catch (Exception ex) when (i < tries && ex is IOException or UnauthorizedAccessException) { Thread.Sleep(waitMs); }
                }
            }
            finally
            {
                try { File.Delete(staged); } catch { } // gone already after a swap
            }
        }

        /// <summary>A .new file left by a power cut or a killed installer. Only old ones: another may be installing now.</summary>
        private static void RemoveAbandoned(string target)
        {
            try
            {
                string dir = Path.GetDirectoryName(target)!;
                foreach (string f in Directory.GetFiles(dir, Path.GetFileName(target) + ".*.new"))
                    if (File.GetLastWriteTimeUtc(f) < DateTime.UtcNow.AddDays(-1)) File.Delete(f);
            }
            catch { }
        }
    }
}

using System;

namespace AirBridge
{
    /// <summary>Small decisions of the installer that can be checked without Windows (see AirBridge.PeersTests).</summary>
    public static class InstallRules
    {
        /// <summary>
        /// Whether a running process is another copy of the installed app that install or uninstall must stop.
        /// The process doing the uninstall is itself the installed exe (Installed apps runs "exe --uninstall"), so it must
        /// never count itself: stopping it ended the uninstall the moment OK was pressed.
        /// </summary>
        public static bool IsOtherInstalledProcess(string? processPath, string installDir, int processId, int ownProcessId) =>
            processId != ownProcessId && processPath != null && processPath.StartsWith(installDir, StringComparison.OrdinalIgnoreCase);
    }
}

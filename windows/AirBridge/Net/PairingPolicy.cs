namespace AirBridge.Net
{
    /// <summary>Which pairing modes this PC accepts as a host.</summary>
    public static class PairingPolicy
    {
        /// <summary>The <c>pair_fail</c> reason for a mode that is turned off (the same one used while pairing is closed).</summary>
        public const string RefusalReason = "not_pairing";

        /// <summary>
        /// QR pairing is always allowed. The 6-digit confirm code is allowed unless "QR only" is on. Any other mode is not
        /// allowed, so adding a mode later never becomes accepted by accident.
        /// </summary>
        public static bool AllowsMode(bool qrOnly, string mode) => mode == "qr" || (!qrOnly && mode == "confirm");
    }
}

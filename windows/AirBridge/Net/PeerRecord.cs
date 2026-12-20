namespace AirBridge.Net
{
    public sealed class PeerRecord
    {
        public string Id { get; set; } = "";
        public string Name { get; set; } = "";
        public string Plat { get; set; } = "";
        /// <summary>K protected with DPAPI (CurrentUser), base64.</summary>
        public string Key { get; set; } = "";
        /// <summary>True if this peer is a host we dial (we paired with it as a client).</summary>
        public bool Dial { get; set; }
        public string? Addr { get; set; }
        public int Port { get; set; }
        public long PairedAt { get; set; }
        /// <summary>The device's hardware fingerprint (<c>hello.hw</c>): the same physical device under an older install shares it.</summary>
        public string? Hw { get; set; }
        /// <summary>Whether files may be received from and sent to this device. A record saved before this existed has none: allowed.</summary>
        public bool AllowFiles { get; set; } = true;

        public PeerRecord Clone() => new()
        {
            Id = Id, Name = Name, Plat = Plat, Key = Key, Dial = Dial, Addr = Addr, Port = Port, PairedAt = PairedAt, Hw = Hw, AllowFiles = AllowFiles,
        };

        /// <summary>
        /// The record after (re-)pairing: what pairing just learned, over what was known. A device paired again keeps its
        /// dial role, last address and fingerprint, and above all its "allow files" choice.
        /// </summary>
        public static PeerRecord Merge(PeerRecord? old, string id, string name, string plat, string protectedKey, bool dial,
            string? addr, int port, long pairedAt, string? hw) => new()
        {
            Id = id, Name = name, Plat = plat, Key = protectedKey,
            Dial = dial || (old?.Dial ?? false),
            Addr = addr ?? old?.Addr,
            Port = port != 0 ? port : old?.Port ?? 0,
            PairedAt = pairedAt,
            Hw = hw ?? old?.Hw,
            AllowFiles = old?.AllowFiles ?? true,
        };
    }

    /// <summary>The per-device files rule. One place decides, for receiving and for sending.</summary>
    public static class PeerFiles
    {
        /// <summary><c>xfer_reject</c> reason sent when files from that device are switched off.</summary>
        public const string DeniedReason = "denied";

        /// <summary>A device we have no record of is allowed (the rule only ever narrows what a paired device may do).</summary>
        public static bool Allows(PeerRecord? peer) => peer?.AllowFiles ?? true;
    }
}

using System;
using System.Text.Json;
using AirBridge;
using AirBridge.Net;

internal static class Program
{
    private static int _passed, _failed;

    private static void Check(string name, bool ok)
    {
        if (ok) _passed++;
        else { _failed++; Console.WriteLine("FAIL: " + name); }
    }

    private static PeerRecord Filesless() => new() { Id = "a", Name = "Phone", Plat = "android", Key = "k", Dial = true, Addr = "10.0.0.2", Port = 47632, PairedAt = 1, Hw = "H", AllowFiles = false };

    public static int Main()
    {
        var legacy = JsonSerializer.Deserialize<PeerRecord>("{\"Id\":\"a\"}")!;
        Check("a record saved before AllowFiles existed loads as allowed", legacy.AllowFiles && PeerFiles.Allows(legacy));

        var off = JsonSerializer.Deserialize<PeerRecord>(JsonSerializer.Serialize(Filesless()))!;
        Check("AllowFiles off survives a JSON round trip", !off.AllowFiles);
        Check("Clone keeps AllowFiles off", !Filesless().Clone().AllowFiles);

        var first = PeerRecord.Merge(null, "a", "Phone", "android", "k", false, null, 0, 5, null);
        Check("a first pairing allows files", first.AllowFiles);

        var again = PeerRecord.Merge(Filesless(), "a", "Phone 2", "android", "k2", false, null, 0, 9, null);
        Check("re-pairing keeps AllowFiles off", !again.AllowFiles);
        Check("Merge keeps Dial once set", again.Dial);
        Check("Merge keeps the old Hw when none is given", again.Hw == "H");
        Check("Merge keeps the old address and port when none is given", again.Addr == "10.0.0.2" && again.Port == 47632);
        Check("Merge takes the new name, key and pairing time", again.Name == "Phone 2" && again.Key == "k2" && again.PairedAt == 9);
        Check("Merge takes a new address, port and Hw", PeerRecord.Merge(Filesless(), "a", "P", "android", "k", true, "10.0.0.9", 47633, 9, "H2") is { Addr: "10.0.0.9", Port: 47633, Hw: "H2" });

        Check("PeerFiles.Allows(null) is true", PeerFiles.Allows(null));
        Check("PeerFiles.Allows(record with AllowFiles off) is false", !PeerFiles.Allows(Filesless()));
        Check("the reject reason is denied", PeerFiles.DeniedReason == "denied");

        Check("QR pairing is allowed when QR only is on", PairingPolicy.AllowsMode(true, "qr"));
        Check("QR pairing is allowed when QR only is off", PairingPolicy.AllowsMode(false, "qr"));
        Check("confirm pairing is refused when QR only is on", !PairingPolicy.AllowsMode(true, "confirm"));
        Check("confirm pairing is allowed when QR only is off", PairingPolicy.AllowsMode(false, "confirm"));
        Check("an unknown mode is never allowed", !PairingPolicy.AllowsMode(true, "nfc") && !PairingPolicy.AllowsMode(false, "nfc") && !PairingPolicy.AllowsMode(false, ""));
        Check("the refusal reason is the one pairing already uses", PairingPolicy.RefusalReason == "not_pairing");

        const string dir = @"C:\Users\me\AppData\Local\Programs\AirBridge";
        Check("the uninstalling process never stops itself", !InstallRules.IsOtherInstalledProcess(dir + @"\AirBridge.exe", dir, 100, 100));
        Check("another running copy of the installed app is stopped", InstallRules.IsOtherInstalledProcess(dir + @"\AirBridge.exe", dir, 200, 100));
        Check("the path comparison ignores case", InstallRules.IsOtherInstalledProcess(dir.ToUpperInvariant() + @"\AIRBRIDGE.EXE", dir, 200, 100));
        Check("a copy running from Downloads is left alone", !InstallRules.IsOtherInstalledProcess(@"C:\Users\me\Downloads\AirBridge.exe", dir, 200, 100));
        Check("a process whose path cannot be read is left alone", !InstallRules.IsOtherInstalledProcess(null, dir, 200, 100));

        Console.WriteLine($"{_passed} passed, {_failed} failed");
        return _failed == 0 ? 0 : 1;
    }
}

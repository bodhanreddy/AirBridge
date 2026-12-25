using System;
using System.Collections.Generic;
using System.Linq;
using System.Text.Json.Nodes;
using AirBridge.Net;

namespace AirBridge.Phone
{
    /// <summary>What AirBridge's Windows 11 widgets show (widgets.json, read by AirBridge.Widgets.exe). Pure, so it is tested.</summary>
    public static class WidgetData
    {
        /// <summary>What the widgets show now, as widgets.json.</summary>
        public static JsonObject Build(IEnumerable<(string Name, string Platform, BatteryLevel? Battery)> devices, BatteryLevel? thisPc)
        {
            var batteries = new JsonArray();
            foreach (var d in devices)
                if (d.Battery is BatteryLevel b)
                    batteries.Add(new JsonObject { ["name"] = d.Name, ["pct"] = b.Pct, ["charging"] = b.Charging, ["kind"] = d.Platform == "android" || d.Platform == "ios" ? "Phone" : "Computer" });
            if (thisPc is BatteryLevel own)
                batteries.Add(new JsonObject { ["name"] = "This PC", ["pct"] = own.Pct, ["charging"] = own.Charging, ["kind"] = "Computer" });
            return new JsonObject { ["batteries"] = batteries };
        }
    }
}

using System;
using System.Linq;
using System.Text.Json.Nodes;

namespace AirBridge.Widgets
{
    /// <summary>The widgets' Adaptive Card templates and the data they bind to (from AirBridge's widgets.json). Pure.</summary>
    public static class Templates
    {
        /// <summary>Each device's battery: its name, the level as a bar and a number, "Charging" when it is.</summary>
        public const string Batteries = """
        {
          "type": "AdaptiveCard",
          "$schema": "http://adaptivecards.io/schemas/adaptive-card.json",
          "version": "1.5",
          "body": [
            {
              "type": "Container",
              "$data": "${devices}",
              "spacing": "Small",
              "items": [
                {
                  "type": "ColumnSet",
                  "columns": [
                    { "type": "Column", "width": "stretch", "items": [
                      { "type": "TextBlock", "text": "${name}", "weight": "Bolder", "size": "Small", "wrap": false },
                      { "type": "TextBlock", "text": "${state}", "isSubtle": true, "size": "Small", "spacing": "None", "wrap": false }
                    ] },
                    { "type": "Column", "width": "auto", "verticalContentAlignment": "Center", "items": [
                      { "type": "TextBlock", "text": "${pct}%", "size": "Medium", "weight": "Bolder" }
                    ] }
                  ]
                }
              ]
            },
            {
              "type": "TextBlock",
              "text": "No device with a battery is connected. Open AirBridge to connect your phone.",
              "isVisible": "${empty}",
              "wrap": true,
              "isSubtle": true,
              "size": "Small"
            }
          ],
          "actions": [ { "type": "Action.Execute", "title": "Open AirBridge", "verb": "open" } ]
        }
        """;

        private static string Str(JsonNode? n, string k) => n?[k] is JsonValue v && v.TryGetValue(out string? s) ? s ?? "" : "";

        public static JsonObject BatteriesData(JsonObject feed)
        {
            var devices = new JsonArray();
            if (feed["batteries"] is JsonArray list)
                foreach (var d in list)
                {
                    int pct = d?["pct"] is JsonValue p && p.TryGetValue(out int x) ? Math.Clamp(x, 0, 100) : 0;
                    bool charging = d?["charging"] is JsonValue c && c.TryGetValue(out bool b) && b;
                    devices.Add(new JsonObject { ["name"] = Str(d, "name"), ["pct"] = pct, ["state"] = charging ? "Charging" : Str(d, "kind") });
                }
            return new JsonObject { ["devices"] = devices, ["empty"] = devices.Count == 0 };
        }

    }
}

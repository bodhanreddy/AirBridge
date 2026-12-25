using System;
using System.Text.Json;

namespace AirBridge.Update
{
    public sealed record Release(int Build, string Url, long Size, string Sha256);

    /// <summary>GitHub's answer for the fork's latest release. Every green build of main is one, tagged build-&lt;number&gt;.</summary>
    public static class LatestRelease
    {
        /// <summary>The download of <paramref name="file"/>, when the release is a newer build than <paramref name="mine"/>.
        /// A build made outside GitHub Actions (0) is offered nothing.</summary>
        public static Release? Newer(string json, string file, int mine)
        {
            if (mine <= 0) return null;
            using var doc = JsonDocument.Parse(json);
            var o = doc.RootElement;
            string tag = Text(o, "tag_name");
            if (!tag.StartsWith("build-", StringComparison.Ordinal) || !int.TryParse(tag.AsSpan(6), out int build) || build <= mine) return null;
            if (!o.TryGetProperty("assets", out var assets)) return null;
            foreach (var a in assets.EnumerateArray())
            {
                if (Text(a, "name") != file) continue;
                string digest = Text(a, "digest");
                if (digest.StartsWith("sha256:", StringComparison.Ordinal)) digest = digest[7..];
                long size = a.TryGetProperty("size", out var s) && s.TryGetInt64(out long n) ? n : 0;
                string url = Text(a, "browser_download_url");
                return url.StartsWith("https://", StringComparison.Ordinal) && size > 0 && digest.Length == 64
                    ? new Release(build, url, size, digest.ToLowerInvariant()) : null;
            }
            return null;
        }

        private static string Text(JsonElement o, string name) =>
            o.TryGetProperty(name, out var v) && v.ValueKind == JsonValueKind.String ? v.GetString() ?? "" : "";
    }
}

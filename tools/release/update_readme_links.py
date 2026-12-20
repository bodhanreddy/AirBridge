#!/usr/bin/env python3
"""Points the README's download table at one build's release (docs/fork-builds.md).
   update_readme_links.py <owner/repo> <tag> <build number> <commit sha> <date> [README path]
Rewrites what is between the two marker comments and nothing else. Exits 1, changing nothing, if a marker is missing."""
import sys

START, END = "<!-- download-links:start -->", "<!-- download-links:end -->"


def block(repo, tag, build, sha, date):
    base = f"https://github.com/{repo}/releases/download/{tag}/"
    return "\n".join([
        START,
        f"**Latest build: #{build}**, {date}, commit [`{sha[:7]}`](https://github.com/{repo}/commit/{sha}), "
        f"[release page](https://github.com/{repo}/releases/tag/{tag}). Older builds are under [Releases](https://github.com/{repo}/releases).",
        "",
        "| | | First time you open it |",
        "|---|---|---|",
        f"| **Android** | [APK]({base}AirBridge-Android.apk) | Allow installs from your browser if it asks. If Play Protect blocks it, see below |",
        f"| **Windows** | [Installer]({base}AirBridge-Windows-x64.exe) ([ARM]({base}AirBridge-Windows-ARM64.exe)) | If Windows warns you: More info › Run anyway |",
        END,
    ])


def main(argv):
    if len(argv) not in (6, 7):
        sys.exit(__doc__)
    repo, tag, build, sha, date = argv[1:6]
    path = argv[6] if len(argv) == 7 else "README.md"
    text = open(path, encoding="utf-8").read()
    a, b = text.find(START), text.find(END)
    if a < 0 or b < a:
        sys.exit(f"{path} has no {START} ... {END} block")
    new = text[:a] + block(repo, tag, build, sha, date) + text[b + len(END):]
    with open(path, "w", encoding="utf-8", newline="") as f:
        f.write(new)
    print(f"{path}: download links now point at {tag}")


if __name__ == "__main__":
    main(sys.argv)

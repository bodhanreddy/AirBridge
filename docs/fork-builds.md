# Fork builds

This fork has its own build, so you never need Android Studio or .NET on your own computer.

## Getting the apps

The easy way: open **Releases** on the fork. Every green build of `main` publishes one (`build-<run number>`, marked latest) with
`AirBridge-Android.apk`, `AirBridge-Windows-x64.exe`, `AirBridge-Windows-ARM64.exe` and the checksums, and the download links in the
README are rewritten to point at it. The release notes say if the APK got a new signing key (see below).

To get a build from a branch, or one that never became a release:

1. Open the fork on GitHub, then **Actions**, then **Fork build**. It runs by itself on every push to `main` or a `claude/**` branch;
   to run it by hand use **Run workflow**. Only runs of `main` publish a release.
2. Open the finished run. Under **Artifacts**:
   - `android`: `AirBridge-Android.apk`. Copy it to the phone and open it.
   - `windows`: `AirBridge-Windows-x64.exe` (most PCs) and `-ARM64.exe`. Run it; it installs itself.
   - `picture-windows`: a screenshot of the exe starting on a real Windows machine.
3. A red run means a test or the build failed. Open the failing step to see why.

Artifacts are kept for 14 days. Releases are kept until you delete them; they are not pruned.

### How the release step works

The `release` job needs the Android, Windows and Windows-starts jobs, so nothing is published from a red build or an exe that does
not start. It creates the release, then runs `tools/release/update_readme_links.py` and pushes the README change to `main` with
`[skip ci]` (and a push made with the workflow's own token does not start a run anyway). That push needs `main` to accept pushes from
the workflow: if it is protected, the step goes red, the release is still out, and the README keeps the previous links.

## The Android signing key

An APK must be signed to install, and an update only installs over an app signed with the same key.

- By default the workflow makes a key once and keeps it in the Actions cache (`fork-android-key-v1`), so later builds are signed the same.
  The cache is per branch: a key made by a run on a feature branch is not seen by runs on `main`, so the first build after the
  merge gets a new key and the phone will not update over the old one (uninstall and re-pair). The release notes of that build say so.
  To avoid that, set the
  `ANDROID_KEYSTORE_*` secrets once, or run the workflow on `main` (Actions, Run workflow) before you start using the APK.
  GitHub removes cache entries that go unused for 7 days. If that happens the run says so in a warning: uninstall AirBridge on the
  phone, install the new APK and pair again.
- For a permanent key, make a keystore once and add these four secrets to the fork (Settings, Secrets and variables, Actions):
  `ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD`. The workflow then uses them.

The upstream release key is not available to a fork, so these APKs cannot update the AirBridge you installed from the upstream project:
uninstall it first and pair again.

## Updates

Both apps ask GitHub for this fork's latest release (Android when the app is opened, Windows at start, once a day and when the popup
opens) and offer it if its `build-<number>` is higher than their own. Neither installs while files are moving, a screen is mirrored or AirWeb
is in use. The download is checked against the size and SHA-256 that
GitHub reports, and you confirm the install. **Tell me about new versions** in Settings turns the check off. Nothing is signed beyond that: whoever can publish a release on the fork can offer an
update, though Android refuses an APK signed with another key.

A build from a branch also carries its run number, so it is only offered releases made after it. A build made anywhere else is
offered nothing.

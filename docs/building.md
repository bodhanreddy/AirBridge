# Building AirBridge

Run these from the top of the repository. This fork has no local-build requirement: GitHub builds both apps on every push
([fork-builds.md](fork-builds.md)).

| | |
|---|---|
| Android | `cd android && ./gradlew assembleDebug` (or open `android/` in Android Studio) |
| Windows | `dotnet build windows/AirBridge/AirBridge.csproj -r win-x64 -p:Platform=x64` (.NET 8 SDK) |

Both apps speak the same documented protocol, [protocol.md](protocol.md). That's also where to start if you
want to write a client for something else.

## Sending a change

Pull requests are welcome. Commits start with the folder they touch: `android:`, `windows:` or `repo:`.

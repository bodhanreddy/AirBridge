#!/bin/bash
# Fails unless every app carries this version.
set -euo pipefail
V=${1:?}; cd "$(dirname "$0")/../.."; bad=0
see() { [ "$2" = "$V" ] || { echo "$1 says $2, not $V" >&2; bad=1; }; }
see android "$(sed -n 's/.*versionName = "\(.*\)".*/\1/p' android/app/build.gradle.kts)"
see windows "$(sed -n 's/.*<Version>\(.*\)<\/Version>.*/\1/p' windows/AirBridge/AirBridge.csproj)"
[ $bad = 0 ] && echo "every app is $V"
exit $bad

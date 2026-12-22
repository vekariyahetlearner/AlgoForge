#!/usr/bin/env bash
# Check one standalone Android release against the last public AlgoForge APK.
set -euo pipefail
if [[ $# -ne 2 ]]; then
    echo "Usage: $0 previous.apk candidate.apk" >&2
    exit 2
fi
sdk="${ANDROID_HOME:-${ANDROID_SDK_ROOT:?Set ANDROID_HOME to the Android SDK directory}}"
tools="$sdk/build-tools/35.0.0"
expected=cd76c42e4c4ffd122255f06626e2452f6ff3e3b865a62ce011f4e4eb8f7b97dd

check_apk() {
    local file="$1" certs info
    certs=$("$tools/apksigner" verify --min-sdk-version 26 --print-certs "$file")
    grep -qx "Signer #1 certificate SHA-256 digest: $expected" <<<"$certs" ||
        { echo "Unexpected release signing certificate in $file" >&2; exit 1; }
    info=$("$tools/aapt" dump badging "$file")
    grep -q "^package: name='com.algoforge.dsa' " <<<"$info" ||
        { echo "Wrong package in $file" >&2; exit 1; }
    sed -n "s/^package: .*versionCode='\\([0-9]*\\)'.*/\\1/p" <<<"$info"
}

old_code=$(check_apk "$1")
new_code=$(check_apk "$2")
[[ "$old_code" && "$new_code" && "$new_code" -gt "$old_code" ]] ||
    { echo "Version code must increase ($old_code to $new_code)" >&2; exit 1; }

info=$("$tools/aapt" dump badging "$2")
if grep -Eq "^application-debuggable|^package: .*split='" <<<"$info"; then
    echo "Expected a standalone release APK" >&2
    exit 1
fi
grep -qx "sdkVersion:'26'" <<<"$info" || { echo "Minimum Android version changed" >&2; exit 1; }
for abi in arm64-v8a armeabi-v7a x86 x86_64; do
    grep -q "^native-code: .*'$abi'" <<<"$info" || { echo "Missing $abi" >&2; exit 1; }
done
"$tools/zipalign" -c -P 16 4 "$2"
unzip -tq "$2"
echo "Release signature, package, version ($old_code to $new_code), architecture and alignment checks passed."
sha256sum "$2"

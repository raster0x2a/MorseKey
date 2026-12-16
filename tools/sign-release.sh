#!/usr/bin/env bash
# Sign the release build using a PKCS12 keystore held outside the repository.
set -euo pipefail
umask 077
: "${MORSEKEY_KEYSTORE_BASE64:?Missing release keystore}"
: "${MORSEKEY_KEYSTORE_PASSWORD:?Missing keystore password}"
: "${ANDROID_HOME:?Android SDK required}"
tools="$ANDROID_HOME/build-tools/35.0.0"
version=${1:?Expected release version}
[[ "$version" =~ ^[0-9]+\.[0-9]+\.[0-9]+$ ]] || exit 1
source_apk=app/build/outputs/apk/release/app-release-unsigned.apk
output=app/build/distribution
filename="MorseKey-$version.apk"
temp=$(mktemp -d)
trap 'rm -rf -- "$temp"' EXIT
printf '%s' "$MORSEKEY_KEYSTORE_BASE64" | tr -d '[:space:]' | base64 --decode > "$temp/key.p12"
unset MORSEKEY_KEYSTORE_BASE64
"$tools/apksigner" sign --ks "$temp/key.p12" --ks-type PKCS12 \
    --ks-pass env:MORSEKEY_KEYSTORE_PASSWORD --ks-key-alias morsekey \
    --v4-signing-enabled false --out "$temp/$filename" "$source_apk"
unset MORSEKEY_KEYSTORE_PASSWORD
"$tools/zipalign" -c 4 "$temp/$filename"
"$tools/apksigner" verify --verbose --print-certs "$temp/$filename" > "$temp/verification"
grep -Fx 'Number of signers: 1' "$temp/verification"
grep -Fx "Signer #1 certificate SHA-256 digest: $(cat tools/release-certificate.sha256)" "$temp/verification"
"$tools/aapt2" dump badging "$temp/$filename" > "$temp/package"
grep -F "package: name='jp.morsekey.ime' " "$temp/package" | grep -F "versionName='$version'"
mkdir -p "$output"
mv "$temp/$filename" "$output/$filename"
(cd "$output" && sha256sum "$filename" > "$filename.sha256" && sha256sum -c "$filename.sha256")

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
# Clipboard transfers can add a BOM, line breaks or invisible formatting marks.
# Release passwords are generated as 48 unpadded base64url characters.
python3 - "$temp" <<'PYTHON'
import base64
import os
from pathlib import Path
import re
import sys
import unicodedata

def clean(name):
    raw = os.environ[name]
    return "".join(c for c in raw if not c.isspace() and unicodedata.category(c) != "Cf")

directory = Path(sys.argv[1])
password = clean("MORSEKEY_KEYSTORE_PASSWORD")
if not re.fullmatch(r"[A-Za-z0-9_-]{48}", password):
    sys.exit("MORSEKEY_KEYSTORE_PASSWORD has an invalid format. Check the repository secret.")
try:
    key = base64.b64decode(clean("MORSEKEY_KEYSTORE_BASE64"), validate=True)
except ValueError:
    sys.exit("MORSEKEY_KEYSTORE_BASE64 must contain the base64-encoded PKCS12 file.")
(directory / "key.p12").write_bytes(key)
(directory / "password").write_text(password, encoding="ascii")
PYTHON
unset MORSEKEY_KEYSTORE_BASE64 MORSEKEY_KEYSTORE_PASSWORD
"$tools/apksigner" sign --ks "$temp/key.p12" --ks-type PKCS12 \
    --ks-pass "file:$temp/password" --ks-key-alias morsekey \
    --v4-signing-enabled false --out "$temp/$filename" "$source_apk"
rm -f -- "$temp/key.p12" "$temp/password"
"$tools/zipalign" -c 4 "$temp/$filename"
"$tools/apksigner" verify --verbose --print-certs "$temp/$filename" > "$temp/verification"
grep -Fx 'Number of signers: 1' "$temp/verification"
grep -Fx "Signer #1 certificate SHA-256 digest: $(cat tools/release-certificate.sha256)" "$temp/verification"
"$tools/aapt2" dump badging "$temp/$filename" > "$temp/package"
grep -F "package: name='jp.morsekey.ime' " "$temp/package" | grep -F "versionName='$version'"
mkdir -p "$output"
mv "$temp/$filename" "$output/$filename"
(cd "$output" && sha256sum "$filename" > "$filename.sha256" && sha256sum -c "$filename.sha256")

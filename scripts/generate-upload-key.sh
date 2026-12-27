#!/usr/bin/env bash
# Generates the Play *upload* key (Play App Signing keeps the real app-signing key on Google's side).
# Run it on YOUR machine (needs a JDK). Never commit the .jks file or the passwords.
set -euo pipefail
umask 077 # the key file is for you alone

OUT="${1:-$HOME/simple-upload-key.jks}"
ALIAS="${2:-simple-upload}"

[ -e "$OUT" ] && { echo "Refusing to overwrite existing $OUT" >&2; exit 1; }
command -v keytool >/dev/null || { echo "keytool not found: install a JDK 17" >&2; exit 1; }

read -r -s -p "Keystore password (min 12 chars): " PASS; echo
[ "${#PASS}" -ge 12 ] || { echo "Password too short" >&2; exit 1; }

# Through the environment: on the command line, any user of this machine could read the password in the list of processes.
export PASS
keytool -genkeypair -v -keystore "$OUT" -alias "$ALIAS" -keyalg RSA -keysize 4096 -validity 10000 \
  -storepass:env PASS -keypass:env PASS -dname "CN=Simple, O=Simple, C=FR"

cat <<MSG

Created: $OUT   (BACK IT UP somewhere safe: a password manager + an offline copy)

Add these 4 GitHub secrets to the "release" environment (Settings > Environments > release), never to the repository itself, e.g. with the gh CLI:
  base64 -w0 "$OUT" | gh secret set --env release ANDROID_KEYSTORE_BASE64
  gh secret set --env release ANDROID_KEYSTORE_PASSWORD   # the password you just typed
  gh secret set --env release ANDROID_KEY_PASSWORD        # same password
  echo -n "$ALIAS" | gh secret set --env release ANDROID_KEY_ALIAS
MSG

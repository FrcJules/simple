#!/usr/bin/env bash
# Toolchain for Claude Code cloud sessions (claude.ai/code): Gradle 9.6 and the Android SDK, so the launcher can be built and its
# JVM tests (Robolectric, Roborazzi screenshots) run there. No emulator in the cloud: instrumented tests stay in GitHub CI.
#
# How to use: copy this whole file into the cloud environment's "Setup script" on claude.ai (the maintainer controls it there; the
# repository runs nothing by itself: no hook, so a branch cannot change what executes at session start). Network access:
# "Limited" + "Allow package managers" + allowed domain `dl.google.com`. The result is cached about 7 days.
# Never run it on the shared dev VM: it downloads ~500 MB and the VM must not build (see CLAUDE.md).
# Downloads are checked against SHA-256 sums pinned below; update them together with the versions.
set -euo pipefail

GRADLE_VERSION=9.6.0
# Published at https://services.gradle.org/distributions/gradle-9.6.0-bin.zip.sha256
GRADLE_SHA256=bbaeb2fef8710818cf0e261201dab964c572f92b942812df0c3620d62a529a01
CMDLINE_TOOLS_ZIP=commandlinetools-linux-16111833_latest.zip
# Computed once; its SHA-1 (e025545c62a8e64c7559119566a569fb1dec5f60) matches Google's repository2-3.xml catalogue.
CMDLINE_TOOLS_SHA256=0877a1d048fe4a24efe2eff536ca4223f7adeb58648bb81909d33c446918cfa8
ANDROID_PLATFORM="platforms;android-37.1" # compileSdk 37.1 (apps/launcher-android/app/build.gradle.kts)

TOOLS="$HOME/tools"
ANDROID_HOME="$TOOLS/android-sdk"
export ANDROID_HOME ANDROID_SDK_ROOT="$ANDROID_HOME"
mkdir -p "$TOOLS"
TMP=$(mktemp -d)
trap 'rm -rf "$TMP"' EXIT

fetch() { # url, sha256, destination
  curl -fsSL --proto '=https' --tlsv1.2 -o "$3" "$1"
  echo "$2  $3" | sha256sum -c --quiet -
}

if [ ! -x "$TOOLS/gradle-$GRADLE_VERSION/bin/gradle" ]; then
  fetch "https://services.gradle.org/distributions/gradle-$GRADLE_VERSION-bin.zip" "$GRADLE_SHA256" "$TMP/gradle.zip"
  unzip -q -o "$TMP/gradle.zip" -d "$TOOLS"
fi

if [ ! -x "$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager" ]; then
  fetch "https://dl.google.com/android/repository/$CMDLINE_TOOLS_ZIP" "$CMDLINE_TOOLS_SHA256" "$TMP/cmdline-tools.zip"
  mkdir -p "$ANDROID_HOME/cmdline-tools"
  unzip -q -o "$TMP/cmdline-tools.zip" -d "$TMP/cmdline"
  rm -rf "$ANDROID_HOME/cmdline-tools/latest"
  mv "$TMP/cmdline/cmdline-tools" "$ANDROID_HOME/cmdline-tools/latest"
fi
SDKMANAGER="$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager"
# sdkmanager checks the packages it installs against its own catalogue.
yes | "$SDKMANAGER" --licenses >/dev/null
if [ ! -d "$ANDROID_HOME/platforms/android-37.1" ]; then
  "$SDKMANAGER" --install "platform-tools" "$ANDROID_PLATFORM" >/dev/null
fi

# Every shell of the cloud session gets the SDK and Gradle (values quoted with %q).
LINE=$(printf 'export ANDROID_HOME=%q ANDROID_SDK_ROOT=%q PATH=%q:"$PATH"' "$ANDROID_HOME" "$ANDROID_HOME" "$TOOLS/gradle-$GRADLE_VERSION/bin")
grep -qxF "$LINE" "$HOME/.bashrc" 2>/dev/null || echo "$LINE" >> "$HOME/.bashrc"

echo "cloud-setup: Gradle $GRADLE_VERSION and Android SDK ($ANDROID_PLATFORM) ready in $TOOLS"

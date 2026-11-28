#!/usr/bin/env bash
# Toolchain for Claude Code cloud sessions (claude.ai/code): Gradle 9.6 and the Android SDK, so the launcher can be built and its
# JVM tests (Robolectric, Roborazzi screenshots) run there. No emulator in the cloud: instrumented tests stay in GitHub CI.
#
# Run by the SessionStart hook of .claude/settings.json in every session; it does nothing outside a cloud session
# (CLAUDE_CODE_REMOTE=true), so the shared dev VM never downloads or builds anything. Optional speed-up: also put
# `CLAUDE_CODE_REMOTE=true bash scripts/cloud-setup.sh` in the cloud environment's "Setup script" (cached ~7 days).
# Cloud network access: "Limited" + "Allow package managers" + allowed domain `dl.google.com` (Android SDK downloads).
# Safe to run again: every step is skipped when already done.
set -euo pipefail

# Not a cloud session (the shared dev VM, CI): leave silently.
[ "${CLAUDE_CODE_REMOTE:-}" = "true" ] || exit 0

GRADLE_VERSION=9.6.0
ANDROID_PLATFORM="platforms;android-37.1" # compileSdk 37.1 (apps/launcher-android/app/build.gradle.kts)
CMDLINE_TOOLS_ZIP=commandlinetools-linux-16111833_latest.zip
TOOLS="$HOME/tools"
export ANDROID_HOME="$TOOLS/android-sdk" ANDROID_SDK_ROOT="$TOOLS/android-sdk"
mkdir -p "$TOOLS"

# Gradle (the project has no wrapper: CI also uses a fixed Gradle version).
if [ ! -x "$TOOLS/gradle-$GRADLE_VERSION/bin/gradle" ]; then
  curl -fsSL -o /tmp/gradle.zip "https://services.gradle.org/distributions/gradle-$GRADLE_VERSION-bin.zip"
  unzip -q -o /tmp/gradle.zip -d "$TOOLS" && rm -f /tmp/gradle.zip
fi

# Android command-line tools, then the platform; build-tools are fetched by the Android Gradle plugin on first build.
if [ ! -x "$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager" ]; then
  curl -fsSL -o /tmp/cmdline-tools.zip "https://dl.google.com/android/repository/$CMDLINE_TOOLS_ZIP"
  mkdir -p "$ANDROID_HOME/cmdline-tools"
  unzip -q -o /tmp/cmdline-tools.zip -d "$ANDROID_HOME/cmdline-tools" && rm -f /tmp/cmdline-tools.zip
  rm -rf "$ANDROID_HOME/cmdline-tools/latest" && mv "$ANDROID_HOME/cmdline-tools/cmdline-tools" "$ANDROID_HOME/cmdline-tools/latest"
fi
SDKMANAGER="$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager"
yes | "$SDKMANAGER" --licenses >/dev/null || true
if [ ! -d "$ANDROID_HOME/platforms/android-37.1" ]; then
  "$SDKMANAGER" --install "platform-tools" "$ANDROID_PLATFORM" >/dev/null
fi

# For every shell of the session: CLAUDE_ENV_FILE (SessionStart hooks) and ~/.bashrc.
if [ -n "${CLAUDE_ENV_FILE:-}" ]; then
  echo "export ANDROID_HOME=$ANDROID_HOME ANDROID_SDK_ROOT=$ANDROID_HOME PATH=$TOOLS/gradle-$GRADLE_VERSION/bin:\$PATH" >> "$CLAUDE_ENV_FILE"
fi
PROFILE_LINE="export ANDROID_HOME=$ANDROID_HOME ANDROID_SDK_ROOT=$ANDROID_HOME PATH=$TOOLS/gradle-$GRADLE_VERSION/bin:\$PATH"
grep -qxF "$PROFILE_LINE" "$HOME/.bashrc" 2>/dev/null || echo "$PROFILE_LINE" >> "$HOME/.bashrc"

echo "cloud-setup: Gradle $GRADLE_VERSION and Android SDK ($ANDROID_PLATFORM) ready in $TOOLS"

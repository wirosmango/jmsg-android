#!/usr/bin/env sh
# Small Gradle bootstrapper. Downloads the pinned Gradle distribution on first use.
set -eu
GRADLE_VERSION="9.6.0"
GRADLE_NAME="gradle-${GRADLE_VERSION}"
GRADLE_USER_HOME="${GRADLE_USER_HOME:-$HOME/.gradle}"
INSTALL_ROOT="${GRADLE_USER_HOME}/jmsg-wrapper/${GRADLE_NAME}"
GRADLE_BIN="${INSTALL_ROOT}/${GRADLE_NAME}/bin/gradle"

if [ -x "$GRADLE_BIN" ]; then
    exec "$GRADLE_BIN" "$@"
fi

mkdir -p "$INSTALL_ROOT"
ZIP_PATH="${INSTALL_ROOT}/${GRADLE_NAME}-bin.zip"
URL="https://services.gradle.org/distributions/${GRADLE_NAME}-bin.zip"
echo "Gradle ${GRADLE_VERSION} is not installed; downloading it from ${URL}"
if command -v curl >/dev/null 2>&1; then
    curl -fL "$URL" -o "$ZIP_PATH"
elif command -v wget >/dev/null 2>&1; then
    wget -O "$ZIP_PATH" "$URL"
else
    echo "curl or wget is required to download Gradle." >&2
    exit 1
fi
unzip -q -o "$ZIP_PATH" -d "$INSTALL_ROOT"
rm -f "$ZIP_PATH"
exec "$GRADLE_BIN" "$@"

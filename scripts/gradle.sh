#!/usr/bin/env bash
set -euo pipefail

GRADLE_VERSION="8.13"
GRADLE_ROOT="${GRADLE_USER_HOME:-$HOME/.gradle}/cum-distributions"
GRADLE_HOME="$GRADLE_ROOT/gradle-$GRADLE_VERSION"
GRADLE_BIN="$GRADLE_HOME/bin/gradle"

if [[ ! -x "$GRADLE_BIN" ]]; then
    mkdir -p "$GRADLE_ROOT"
    archive="$GRADLE_ROOT/gradle-$GRADLE_VERSION-bin.zip"
    temporary="$archive.tmp"

    curl --fail --location --retry 3 \
        "https://services.gradle.org/distributions/gradle-$GRADLE_VERSION-bin.zip" \
        --output "$temporary"
    mv "$temporary" "$archive"
    unzip -q -o "$archive" -d "$GRADLE_ROOT"
    rm -f "$archive"
fi

exec "$GRADLE_BIN" "$@"

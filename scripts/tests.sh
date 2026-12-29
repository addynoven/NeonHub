#!/usr/bin/env bash
# The three test runs of docs/RULES.md rule 14.
#   scripts/tests.sh plain                         unit tests without the screen tests
#   scripts/tests.sh screen <TestClass> [record]   one screen's tests ("previews" for the preview pictures)
#   scripts/tests.sh release                       everything once
# Screen tests run on a Mac, the only place where pictures are compared. "plain" follows the build mode.
set -euo pipefail
cd "$(dirname "$0")/.."

on_mac() {
  if [ "$(uname)" = Darwin ]; then eval "./gradlew $1"; else scripts/mac-dev-install.sh --build-only --task "$1"; fi
}

case "${1:-}" in
  plain)
    if [ "$(uname)" != Darwin ] && grep -qx pc "$HOME/.config/neonmanga-build-mode" 2>/dev/null; then
      scripts/safe-build.sh testDebugUnitTest
    else
      on_mac testDebugUnitTest
    fi
    ;;
  screen)
    class="${2:?name the test class, or previews}"
    filter="neonhub.screentest.*$class"
    [ "$class" = previews ] && filter="com.github.takahirom.roborazzi.*"
    record=""
    [ "${3:-}" = record ] && record=" -Proborazzi.test.record=true"
    on_mac ":app:testDebugUnitTest -PscreenTests --tests '$filter'$record"
    ;;
  release) on_mac "testDebugUnitTest -PscreenTests" ;;
  *)
    sed -n '2,6p' "$0"
    exit 2
    ;;
esac

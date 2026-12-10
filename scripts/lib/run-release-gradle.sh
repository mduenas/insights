#!/usr/bin/env bash
# Usage: scripts/lib/run-release-gradle.sh <bundle-task> <crashlytics-upload-task> [extra gradle args...]
# Runs the release Gradle build with the per-run truststore and fails unless the
# Crashlytics mapping upload task actually ran. Used by scripts/deploy/deploy-android.js.
set -euo pipefail
REPO_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
cd "$REPO_ROOT"
# shellcheck source=gradle-release-guards.sh
source "$REPO_ROOT/scripts/lib/gradle-release-guards.sh"
trap release_guards_cleanup EXIT

BUNDLE_TASK="$1"; CRASHLYTICS_TASK="$2"; shift 2
gradle_truststore_setup
GRADLE_ARGS=(./gradlew "$BUNDLE_TASK" "$CRASHLYTICS_TASK" --console=plain "$@" ${GRADLE_TRUSTSTORE_ARGS[@]+"${GRADLE_TRUSTSTORE_ARGS[@]}"})
GRADLE_LOG="$(release_guards_mktemp_log)"
if ! "${GRADLE_ARGS[@]}" 2>&1 | tee "$GRADLE_LOG"; then
  if grep -q 'PKIX path building failed' "$GRADLE_LOG"; then
    echo "Gradle failed on a TLS trust error (PKIX), probably a TLS-intercepting proxy." >&2
    echo "Re-run outside the proxy, or set GRADLE_EXTRA_CA_FILE to the proxy's CA PEM." >&2
  fi
  exit 1
fi
require_crashlytics_upload "$GRADLE_LOG" "$CRASHLYTICS_TASK"

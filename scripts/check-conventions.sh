#!/usr/bin/env bash
# Checks an Orders API checkout against docs/CONVENTIONS.md and prints one JSON
# verdict per convention to stdout.
#
#   scripts/check-conventions.sh [app-dir]        # default: ./app
#
# What it runs, in order:
#   1. ./mvnw test-compile                         -> compiles
#   2. ./mvnw test (the app's own tests)           -> tests_pass
#   3. the harness tests in checks/, copied into the app for this run only:
#        ArchitectureCheck   (ArchUnit, a copy the app cannot edit) -> layering, exceptions, error_contract
#        ConventionProbeTest (HTTP probes against the whole app)    -> endpoint_works, error_contract, trace_id
#   4. static source checks in check_conventions.py                 -> test_naming, test_style, logging, ...
#
# Deterministic: same tree in, same JSON out. Build logs go to stderr only with -v.
set -euo pipefail

repo="$(cd "$(dirname "$0")/.." && pwd)"
app="$(cd "${1:-$repo/app}" && pwd)"
verbose="${CHECK_VERBOSE:-0}"
work="$(mktemp -d)"
probe_dir="$app/src/test/java/dev/skillslibrary/orders/checks"

cleanup() {
  rm -rf "$probe_dir" "$work"
}
trap cleanup EXIT

mvn() {
  (cd "$app" && ./mvnw -B -q "$@") >"$work/mvn.log" 2>&1
  local rc=$?
  [ "$verbose" = 1 ] && cat "$work/mvn.log" >&2
  return $rc
}

compiled=yes
mvn -DskipTests test-compile || compiled=no
cp "$work/mvn.log" "$work/compile.log"

mkdir -p "$work/app-reports" "$work/check-reports"
if [ "$compiled" = yes ]; then
  rm -rf "$app/target/surefire-reports"
  mvn test || true
  cp "$app/target/surefire-reports/"TEST-*.xml "$work/app-reports/" 2>/dev/null || true

  mkdir -p "$probe_dir"
  cp "$repo/checks/"*.java "$probe_dir/"
  rm -rf "$app/target/surefire-reports"
  mvn test -Dtest='ArchitectureCheck,ConventionProbeTest' -Dsurefire.failIfNoSpecifiedTests=false || true
  cp "$app/target/surefire-reports/"TEST-*.xml "$work/check-reports/" 2>/dev/null || true
  rm -rf "$probe_dir" "$app/target/surefire-reports" "$app/target/test-classes/dev/skillslibrary/orders/checks"
fi

python3 "$repo/scripts/check_conventions.py" \
  --app "$app" \
  --compiled "$compiled" \
  --compile-log "$work/compile.log" \
  --app-reports "$work/app-reports" \
  --check-reports "$work/check-reports"

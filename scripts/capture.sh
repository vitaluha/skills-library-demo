#!/usr/bin/env bash
# One captured agent run.
#
#   scripts/capture.sh <task-id> <baseline|skill> <run-n>
#
# Writes captures/$ARTICLE/<mode>/<run-n>/:
#   transcript.jsonl   raw `claude -p --output-format stream-json --verbose` output, untouched
#   stderr.log         the CLI's stderr
#   diff.patch         everything the agent changed, new files included
#   mvn-test.log       `./mvnw -q test` after the run, and its exit code in mvn-test.exit
#   conventions.json   scripts/check-conventions.sh on the agent's result
#   meta.json          model, versions, base commit, wall time, cost/tokens, skill use
#
# The agent's workspace is app/ exported from $BASE_REF into a fresh git repo, so the
# agent sees only the application: not docs/CONVENTIONS.md, not the skill source,
# not checks/, not earlier captures. In skill mode the skill is copied to
# .claude/skills/spring-boot-api/, where Claude Code discovers project skills, and
# committed into the workspace's base so it does not show up in the diff.
#
# Isolation from the person running it: the CLI runs with CLAUDE_CONFIG_DIR set to a
# dedicated directory, so no personal CLAUDE.md, skills, hooks, plugins or memory load.
# Log that directory in once:  CLAUDE_CONFIG_DIR=~/.claude-skills-demo claude
#
# Env: ARTICLE (article-01), BASE_REF (base-01), CAPTURE_MODEL (claude-sonnet-5-5),
#      CAPTURE_BUDGET_USD (1.25), CAPTURE_CONFIG_DIR (~/.claude-skills-demo)
set -euo pipefail

task="${1:?task id}"; mode="${2:?baseline|skill}"; run="${3:?run number}"
case "$mode" in baseline|skill) ;; *) echo "mode must be baseline or skill" >&2; exit 2 ;; esac

repo="$(cd "$(dirname "$0")/.." && pwd)"
article="${ARTICLE:-article-01}"
base_ref="${BASE_REF:-base-01}"
model="${CAPTURE_MODEL:-claude-sonnet-5-5}"
budget="${CAPTURE_BUDGET_USD:-1.25}"
config="${CAPTURE_CONFIG_DIR:-$HOME/.claude-skills-demo}"
prompt_file="$repo/tasks/$task.txt"
out="$repo/captures/$article/$mode/$run"

[ -f "$prompt_file" ] || { echo "no task file: $prompt_file" >&2; exit 2; }
[ -e "$out/meta.json" ] && { echo "already captured: $out (delete it to re-run)" >&2; exit 2; }

if ! CLAUDE_CONFIG_DIR="$config" claude auth status 2>/dev/null | grep -q '"loggedIn": true'; then
  echo "The capture config dir is not logged in: $config" >&2
  echo "Run once:  CLAUDE_CONFIG_DIR=$config claude   (then /login, then /exit)" >&2
  exit 3
fi

base_sha="$(git -C "$repo" rev-parse "$base_ref^{commit}")"
tmp="$(mktemp -d)"
trap 'rm -rf "$tmp"' EXIT
ws="$tmp/app"

git -C "$repo" archive "$base_sha" app | tar -x -C "$tmp"
if [ "$mode" = skill ]; then
  mkdir -p "$ws/.claude/skills"
  git -C "$repo" archive "$base_sha" skills/spring-boot-api | tar -x -C "$tmp"
  mv "$tmp/skills/spring-boot-api" "$ws/.claude/skills/spring-boot-api"
  rm -rf "$tmp/skills"
fi
export GIT_AUTHOR_NAME=capture GIT_AUTHOR_EMAIL=capture@example.invalid
export GIT_COMMITTER_NAME=capture GIT_COMMITTER_EMAIL=capture@example.invalid
export GIT_AUTHOR_DATE=2026-10-01T00:00:00Z GIT_COMMITTER_DATE=2026-10-01T00:00:00Z
git -C "$ws" init -q -b main
git -C "$ws" add -A
git -C "$ws" commit -q -m "base $base_sha"

mkdir -p "$out"
prompt="$(cat "$prompt_file")"
started="$(python3 -c 'import time; print(time.time())')"
set +e
(cd "$ws" && CLAUDE_CONFIG_DIR="$config" claude -p "$prompt" \
  --model "$model" \
  --output-format stream-json --verbose \
  --max-budget-usd "$budget" \
  --no-session-persistence \
  --setting-sources project \
  --permission-mode acceptEdits \
  --allowedTools "Read" "Edit" "Write" "Glob" "Grep" "Skill" "TodoWrite" \
    "Bash(./mvnw *)" "Bash(ls *)" "Bash(cat *)" "Bash(find *)" "Bash(grep *)" \
    "Bash(git status*)" "Bash(git diff*)" "Bash(git log*)" \
  ) >"$out/transcript.jsonl" 2>"$out/stderr.log"
agent_exit=$?
set -e
ended="$(python3 -c 'import time; print(time.time())')"

git -C "$ws" add -A
git -C "$ws" -c diff.mnemonicPrefix=false diff --src-prefix=a/ --dst-prefix=b/ --cached --binary HEAD -- . ':(exclude)target' >"$out/diff.patch"

set +e
(cd "$ws" && ./mvnw -B -q test) >"$out/mvn-test.log" 2>&1
echo $? >"$out/mvn-test.exit"
set -e
"$repo/scripts/check-conventions.sh" "$ws" >"$out/conventions.json"

python3 "$repo/scripts/capture_meta.py" \
  --transcript "$out/transcript.jsonl" \
  --task "$task" --mode "$mode" --run "$run" --model "$model" --budget "$budget" \
  --base-ref "$base_ref" --base-sha "$base_sha" \
  --claude-version "$(claude --version 2>/dev/null | head -1)" \
  --agent-exit "$agent_exit" --started "$started" --ended "$ended" \
  >"$out/meta.json"

echo "$out"
python3 -c "import json,sys; m=json.load(open('$out/meta.json')); print('  skill invoked:', m['skill_invoked'], '| cost:', m['cost_usd'], '| wall:', m['wall_seconds'], 's')"

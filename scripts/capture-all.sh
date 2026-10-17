#!/usr/bin/env bash
# All captures for one article, then the summary.
#
#   scripts/capture-all.sh article-01
#
# Runs are interleaved (baseline 1, skill 1, baseline 2, ...) so both modes see the
# same conditions over time. Existing runs are skipped, so an interrupted batch resumes.
set -euo pipefail
repo="$(cd "$(dirname "$0")/.." && pwd)"
article="${1:?article id, e.g. article-01}"
runs="${RUNS:-3}"

case "$article" in
  article-01) task=get-order-by-id ;;
  *) echo "unknown article: $article" >&2; exit 2 ;;
esac

export ARTICLE="$article"
for n in $(seq 1 "$runs"); do
  for mode in baseline skill; do
    if [ -e "$repo/captures/$article/$mode/$n/meta.json" ]; then
      echo "skip $mode/$n (exists)"
    else
      "$repo/scripts/capture.sh" "$task" "$mode" "$n"
    fi
  done
done
python3 "$repo/scripts/summarize.py" "$repo/captures/$article" >"$repo/captures/$article/summary.json"
echo "$repo/captures/$article/summary.json"

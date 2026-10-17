#!/usr/bin/env bash
# Approximate context cost of each part of the skill, for the "How a skill loads" piece.
#
#   scripts/measure-skill.sh [skill-dir]     # default: skills/spring-boot-api
#
# Method: characters / 4, rounded, labelled "approx". No tokenizer runs here (the
# exact count depends on the model's tokenizer); chars/4 is a common rough rule
# for English and code. Prints JSON.
set -euo pipefail
repo="$(cd "$(dirname "$0")/.." && pwd)"
dir="${1:-$repo/skills/spring-boot-api}"
python3 - "$dir" <<'PY'
import json, pathlib, sys
d = pathlib.Path(sys.argv[1])
text = (d / "SKILL.md").read_text()
_, front, body = text.split("---", 2)
def m(label, s, loads):
    return {"part": label, "loads": loads, "chars": len(s), "words": len(s.split()),
            "tokens_approx": round(len(s) / 4)}
parts = [
    m("frontmatter (name + description)", front.strip(), "always (discovery)"),
    m("SKILL.md body", body.strip(), "on activation"),
]
for ref in sorted((d / "references").glob("*.md")):
    parts.append(m(f"references/{ref.name}", ref.read_text().strip(), "only when read"))
print(json.dumps({"skill": d.name, "method": "approx: characters / 4 (no tokenizer)", "parts": parts}, indent=2))
PY

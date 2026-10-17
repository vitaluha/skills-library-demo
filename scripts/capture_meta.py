#!/usr/bin/env python3
"""Reads a stream-json transcript and prints meta.json for one capture. Standard library only."""
import argparse
import json


def main():
    ap = argparse.ArgumentParser()
    for name in ["transcript", "task", "mode", "run", "model", "budget", "base-ref", "base-sha",
                 "claude-version", "agent-exit", "started", "ended"]:
        ap.add_argument("--" + name, required=True)
    a = ap.parse_args()

    events = []
    with open(a.transcript, encoding="utf-8") as fh:
        for line in fh:
            line = line.strip()
            if line:
                try:
                    events.append(json.loads(line))
                except json.JSONDecodeError:
                    pass

    init = next((e for e in events if e.get("type") == "system" and e.get("subtype") == "init"), {})
    result = next((e for e in reversed(events) if e.get("type") == "result"), {})

    tool_uses = []
    for e in events:
        if e.get("type") != "assistant":
            continue
        for block in (e.get("message") or {}).get("content") or []:
            if block.get("type") == "tool_use":
                tool_uses.append(block)

    def mentions_skill(block):
        return "spring-boot-api" in json.dumps(block.get("input") or {})

    skill_calls = [b for b in tool_uses if b.get("name") == "Skill" and mentions_skill(b)]
    reads = [(b.get("input") or {}).get("file_path", "") for b in tool_uses if b.get("name") == "Read"]
    skill_file_reads = sorted({r.split(".claude/skills/")[-1] for r in reads if ".claude/skills/spring-boot-api" in r})

    meta = {
        "task": a.task,
        "mode": a.mode,
        "run": int(a.run),
        "model_requested": a.model,
        "models_used": sorted((result.get("modelUsage") or {}).keys()),
        "claude_code_version": a.claude_version,
        "base_ref": a.base_ref,
        "base_commit": a.base_sha,
        "budget_usd": float(a.budget),
        "agent_exit_code": int(a.agent_exit),
        "result_subtype": result.get("subtype"),
        "is_error": result.get("is_error"),
        "num_turns": result.get("num_turns"),
        "wall_seconds": round(float(a.ended) - float(a.started), 1),
        "api_duration_ms": result.get("duration_api_ms"),
        "cost_usd": result.get("total_cost_usd"),
        "usage": result.get("usage"),
        "skills_available": init.get("skills"),
        "slash_commands_available": init.get("slash_commands"),
        "skill_invoked": bool(skill_calls),
        "skill_invocations": len(skill_calls),
        "skill_files_read_directly": skill_file_reads,
        "tool_calls": len(tool_uses),
        "tool_call_counts": {n: sum(1 for b in tool_uses if b.get("name") == n)
                             for n in sorted({b.get("name") for b in tool_uses})},
        "permission_denials": result.get("permission_denials"),
    }
    print(json.dumps(meta, indent=2))


if __name__ == "__main__":
    main()

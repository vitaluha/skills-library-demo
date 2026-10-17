#!/usr/bin/env python3
"""captures/<article>/summary.json: pass counts per mode and convention, plus per-run rows."""
import json
import pathlib
import sys

ORDER = ["compiles", "tests_pass", "endpoint_works", "error_contract", "trace_id", "layering",
         "exceptions", "test_naming", "test_style", "logging"]


def main(folder):
    folder = pathlib.Path(folder)
    out = {"article": folder.name, "modes": {}}
    for mode_dir in sorted(p for p in folder.iterdir() if p.is_dir()):
        runs = []
        for run_dir in sorted((p for p in mode_dir.iterdir() if (p / "meta.json").exists()), key=lambda p: int(p.name)):
            meta = json.loads((run_dir / "meta.json").read_text())
            conv = json.loads((run_dir / "conventions.json").read_text())["conventions"]
            runs.append({
                "run": meta["run"],
                "skill_invoked": meta["skill_invoked"],
                "cost_usd": meta["cost_usd"],
                "wall_seconds": meta["wall_seconds"],
                "result_subtype": meta["result_subtype"],
                "conventions": {k: conv[k]["pass"] for k in ORDER if k in conv},
            })
        n = len(runs)
        counts = {k: sum(1 for r in runs if r["conventions"].get(k)) for k in ORDER}
        counts["skill_invoked"] = sum(1 for r in runs if r["skill_invoked"])
        costs = [r["cost_usd"] for r in runs if isinstance(r["cost_usd"], (int, float))]
        out["modes"][mode_dir.name] = {
            "n": n,
            "pass_counts": counts,
            "total_cost_usd": round(sum(costs), 4) if costs else None,
            "runs": runs,
        }
    print(json.dumps(out, indent=2))


if __name__ == "__main__":
    main(sys.argv[1])

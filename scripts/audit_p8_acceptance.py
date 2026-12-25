#!/usr/bin/env python3
"""P8 milestone gate: independent fixtures are evidence, not sign-off.
Run after the full build and audit_functional_scope.py. Report-only by default.
Use --require-complete to fail on incomplete review or mechanics. An optional
review TSV (id, style, decision, evidence) records explicit source-backed decisions;
a mechanics TSV (gate, evidence) records closed gates with actual evidence.
Neither file is generated from numerical participation.
"""
import argparse
import csv
from collections import Counter
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
REPORTS = ROOT / "build/reports"
VECTORS = ROOT / "src/test/resources/com/keida/ctl"
MECHANICS = {
    "equip-unlocks", "ammo-fuel-state", "charge-degradation-recipes",
    "effect-rounding-xp", "defensive-training-xp", "prayer-sustain",
    "salamander-scorch", "quiver-recovery", "barbarian-smithing",
    "mage-arena", "reference-discrepancies", "live-validation-plan",
    "scaling-regression", "worn-stat-source",
}

def rows(path):
    with path.open(encoding="utf-8", newline="") as f:
        return list(csv.DictReader(f, delimiter="\t"))

def unique(records, key):
    output = {}
    for record in records:
        k = key(record)
        if k in output:
            raise ValueError(f"duplicate evidence key: {k}")
        output[k] = record
    return output

def evaluate(scope, profiles, decisions, gates):
    ids = unique(scope, lambda x: x["id"])
    pairs = unique(profiles, lambda x: (x["id"], x["style"]))
    expected = {(i, style) for i in ids for style in ("melee", "ranged", "magic")}
    if len(ids) != 5100 or set(pairs) != expected:
        raise ValueError("source IDs or style audit are incomplete")
    if set(decisions) - expected or set(gates) - MECHANICS:
        raise ValueError("unknown review key")
    open_rows = []
    for key, p in pairs.items():
        d = decisions.get(key, {})
        recognized = bool(p["profiles"])
        allowed = {"supported"} if recognized else {"excluded", "not-applicable"}
        if d.get("decision") not in allowed or not d.get("evidence", "").strip():
            open_rows.append(p)
    return open_rows, sorted(g for g in MECHANICS if not gates.get(g, {}).get("evidence", "").strip())

def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--require-complete", action="store_true")
    parser.add_argument("--review", type=Path)
    parser.add_argument("--mechanics", type=Path)
    args = parser.parse_args()
    scope = rows(REPORTS / "ctl-functional-scope.tsv")
    profiles = rows(REPORTS / "ctl-style-evidence.tsv")
    review = unique(rows(args.review), lambda x: (x["id"], x["style"])) if args.review else {}
    mechanics = unique(rows(args.mechanics), lambda x: x["gate"]) if args.mechanics else {}
    open_rows, open_gates = evaluate(scope, profiles, review, mechanics)
    recognized = [p for p in profiles if p["profiles"]]
    missing = [p for p in recognized if not int(p["fixture_appearances"])]
    counts = Counter(r["disposition"] for r in scope)
    print("P8 source IDs:", len(scope))
    for status, count in sorted(counts.items()):
        print(f"  {status}: {count}")
    print(f"Recognized style profiles: {len(recognized)}; fixture participation: {len(recognized)-len(missing)}")
    print("Recognized without matching fixture:", ", ".join(f'{p["id"]}/{p["style"]}' for p in missing) or "none")
    print("Explicit profile sign-offs pending:", len(open_rows))
    print("Mechanics sign-offs pending:", ", ".join(open_gates) or "none")
    out = REPORTS / "ctl-p8-open-review.tsv"
    with out.open("w", encoding="utf-8", newline="") as f:
        writer = csv.DictWriter(f, fieldnames=list(profiles[0]), delimiter="\t", lineterminator="\n")
        writer.writeheader()
        writer.writerows(open_rows)
    # The explicit known exceptions cannot silently pass merely by adding a sign-off.
    weapon_disputes = (VECTORS / "wiki-weapon-disputed.tsv").read_text().strip()
    unresolved = rows(VECTORS / "wiki-weapon-unresolved.tsv")
    water = any(int(p["disputed_water_appearances"]) for p in profiles)
    blocked = bool(open_rows or open_gates or missing or weapon_disputes or unresolved or water)
    print("P8 acceptance:", "BLOCKED" if blocked else "PASS")
    return 1 if args.require_complete and blocked else 0

if __name__ == "__main__":
    raise SystemExit(main())

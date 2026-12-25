#!/usr/bin/env python3
"""Compare fresh reference outputs to committed evidence; never rewrite evidence.

The legacy JSON runs have a frozen row order and known counts. New
equipment is covered separately by the comprehensive weapon/accessory
tables. This is numerical reproduction, not a mechanical sign-off.
"""
import math
import json
import sys
from pathlib import Path

root = Path(__file__).resolve().parents[2]
fixtures = root / "src/test/resources/com/keida/ctl"
reference = Path(sys.argv[1])

def rows(path):
    return [line for line in path.read_text().splitlines()
            if line and not line.startswith("#")]

for suffix in ("weapon", "accessory", "blessing", "barbed-proxy", "manual-magic", "style", "level-defence"):
    a, b = rows(fixtures / f"wiki-{suffix}-vectors.tsv"), rows(reference / f"ctl-{suffix}-vectors.tsv")
    assert a == b, f"{suffix}: regenerated table differs"
    print(f"{suffix}: {len(a)} identical rows")
assert rows(fixtures / "wiki-weapon-unresolved.tsv") == rows(reference / "ctl-weapon-unresolved.tsv")

for suffix, raw, count in (
    ("crab", "/tmp/ctl-wiki-vectors.json", 478),
    ("generated", "/tmp/ctl-wiki-generated-vectors.json", 814),
    ("soulreaper", "/tmp/ctl-wiki-soulreaper.json", 8),
):
    old = rows(fixtures / f"wiki-{suffix}-vectors.tsv")
    fresh = json.loads(Path(raw).read_text())
    assert len(old) == len(fresh) == count, (suffix, len(old), len(fresh))
    for index, (line, r) in enumerate(zip(old, fresh)):
        x = line.split("\t")
        assert [int(x[0]), x[1], x[2], x[3]] == [r["level"], r["style"]["name"], r["style"]["type"].upper(), r["style"]["stance"].upper()], (suffix, index)
        assert all(math.isclose(float(x[i]), float(r[k]), rel_tol=1e-12, abs_tol=1e-12)
                   for i, k in enumerate(("accuracy", "expected", "ticks", "dps", "max"), 4)), (suffix, index)
        items = ";".join(",".join(str(item[key]) for key in ("id", "stab", "slash", "crush", "str")) for item in r["items"])
        assert x[9] == items, (suffix, index, "items")
    print(f"{suffix}: {count} reproduced numerical rows")

#!/usr/bin/env python3
"""Compare deterministic results and work counts, never machine-dependent timing."""
import pathlib
import re
import sys
import difflib

root = pathlib.Path(__file__).resolve().parent
fixtures = {"guarded-full": "witness ", "economic-scaling": "scaling ", "ready-candidate-bank": "ready-bank "}
for fixture, prefix in fixtures.items():
    expected = (root / "baselines" / (fixture + ".txt")).read_text().splitlines()
    output = pathlib.Path(sys.argv[1], fixture + ".log").read_text().splitlines()
    actual = [re.sub(r"\b(?:wall_ms|gen_ms|ms)=\d+\.\d+\s*", "", line) for line in output if line.startswith(prefix)]
    if actual != expected:
        print("\n".join(difflib.unified_diff(expected, actual, fromfile="baseline", tofile=fixture)))
        sys.exit(1)
    print(f"{fixture}: {len(actual)} matching rows")

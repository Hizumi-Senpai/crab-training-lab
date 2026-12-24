#!/usr/bin/env python3
"""Convert independently executed reference numerical results to test fixtures."""
import json, sys
from pathlib import Path
rows=json.loads(Path(sys.argv[1]).read_text())
generated=len(sys.argv)>2 and sys.argv[2]=="generated"
out=Path(__file__).resolve().parents[2]/"src/test/resources/com/keida/ctl"/("wiki-generated-vectors.tsv" if generated else "wiki-crab-vectors.tsv")
assert len(rows)==(814 if generated else 478)
assert all(r["defenceRoll"]==640 for r in rows)
out.write_text("# Numerical outputs from Wiki DPS calculator 69eb3b45194c34c35a7f6aa976baea4f9b925ac4; test-only; see docs/WIKI-VERIFICATION.md\n# level\tstyle\ttype\tstance\taccuracy\texpected\tticks\tdps\tmax\titem(id,stab,slash,crush,str)\n"+"".join("\t".join(map(str,[r["level"],r["style"]["name"],r["style"]["type"].upper(),r["style"]["stance"].upper(),r["accuracy"],r["expected"],r["ticks"],r["dps"],r["max"],";".join(",".join(str(i[k]) for k in ["id","stab","slash","crush","str"]) for i in r["items"])]))+"\n" for r in rows))
print(f"Generated {len(rows)} numeric reference fixtures")

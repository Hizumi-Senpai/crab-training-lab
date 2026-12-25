#!/usr/bin/env python3
"""Strict, per-ID functional scope audit; unresolved items are never exclusions.

Use the same pinned source and actual Java catalog manifest as the coverage audit.
A recognized item may still require additional styles or effects. No arbitrary
performance threshold, no off-style negative-only recommendation and no inferred exclusion
based solely on a cosmetic-sounding name or missing requirements.
"""
import sys,csv,collections
sys.dont_write_bytecode=True
from pathlib import Path
from generate_shared_catalog import read,WIKI_HASH,BEST_GEAR_HASH,BEST_REQ_HASH
from style_evidence import write_evidence
from p8_families import excluded
ROOT=Path(__file__).resolve().parents[1]

# These names explicitly identify unavailable game states/modes. Do not match
# "corrupted", "echo", or "uncharged" globally: some are legitimate normal gear.
SPECIAL=("(deadman", "(the gauntlet)", "(lms)", "(beta)", "(nz)", "(bh)", "(pete kayer's challenges)")
UNUSABLE_STATES={"locked","broken"}

def main(best,wiki):
    items=read(wiki/"equipment.json",WIKI_HASH)
    standard={x["id"]:x["isStandardGear"] for x in read(best/"gear_prices.json.gz",BEST_GEAR_HASH,True)}
    req={x["id"]:x["skills"] for x in read(best/"equipment_requirements.json.gz",BEST_REQ_HASH,True)}
    reports=ROOT/"build/reports"
    modeled=collections.defaultdict(set)
    for r in csv.DictReader((reports/"ctl-catalog-ids.tsv").open(),delimiter="\t"):
        modeled[int(r["id"])].add(r["style"])
    rows=[];counts=collections.Counter()
    for x in sorted(items,key=lambda x:x["id"]):
        i=x["id"];name=x["name"];n=name.lower();version=x["version"].lower()
        o=x["offensive"];b=x["bonuses"]
        weapon=x["slot"]=="weapon";ammo=x["slot"]=="ammo"
        attack=weapon and x["speed"]>0
        offense=any(v>0 for v in o.values()) or any(b[k]>0 for k in ("str","ranged_str","magic_str"))
        prayer=b["prayer"]!=0
        flags=[]
        if attack:flags.append("attack-capable-category-review")
        if ammo:flags.append("ammo-compatibility")
        if offense:flags.append("positive-relevant-offense")
        if any(v<0 for v in o.values()):flags.append("negative-bonuses-not-standalone-relevance")
        if prayer:flags.append("prayer-sustain")
        if any(x["defensive"].values()):flags.append("defence-sustain-review")
        if i not in req:flags.append("requirements-source-missing")
        if not standard.get(i,False):flags.append("standard-source-unconfirmed")
        if version in ("inactive","uncharged","empty"):flags.append("verify-state-function")
        if modeled[i]:
            status="catalogued; effect/style completeness pending"
            reason="Recognized by current Java model; not a complete-effect certification"
            if prayer:flags.append("prayer-drain-unmodeled")
        elif excluded(x):
            status="excluded: sourced restricted or historical state"
            reason="; ".join(excluded(x))
        elif any(t in n for t in SPECIAL) or n in ("castle wars arrow","castle wars bolt","corrupted axe","corrupted pickaxe","corrupted harpoon","corrupted sceptre","crystal sceptre") or n.startswith(("crystal ","corrupted ")) and n.endswith((" (basic)"," (attuned)"," (perfected)")):
            status="excluded: named incompatible mode"
            reason="Source name identifies an incompatible game-mode or encounter copy"
        elif version in UNUSABLE_STATES:
            status="excluded: unusable equipment state"
            reason="Source state indicates broken/locked/depleted unusable variant; activation route reviewed separately"
        elif attack or ammo or offense or prayer:
            status="review: functional evidence"
            reason="Attack, ammunition, positive relevant offensive bonus or Prayer evidence; no effectiveness threshold"
        else:
            status="review: effects or cosmetic"
            reason="No direct offense/Prayer evidence; confirm passive, defensive/sustain or cosmetic status before exclusion"
        counts[status]+=1
        rows.append((i,name,x["version"],x["slot"],status,reason,",".join(sorted(modeled[i])),",".join(flags)))
    assert len(rows)==len(items)==len({r[0] for r in rows})
    with (reports/"ctl-functional-scope.tsv").open("w") as f:
        w=csv.writer(f,delimiter="\t",lineterminator="\n")
        w.writerow(("id","name","version","slot","disposition","reason","modeled_styles","review_flags"));w.writerows(rows)
    write_evidence(reports,items,rows,modeled,req,standard,WIKI_HASH)
    print("Functional scope:",len(rows),"source IDs")
    for k,v in counts.items():print(k,v)
    print("No final completeness percentage until all unresolved effects and exclusions are verified.")
if __name__=="__main__":main(Path(sys.argv[1]),Path(sys.argv[2]))

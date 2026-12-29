#!/usr/bin/env python3
"""Audit pinned source IDs against the catalogs actually loaded by the Java tests.
An indexed ID is not a promise of equipability, correct effects or a purchasable item.
"""
import sys,collections,csv
sys.dont_write_bytecode=True
from generate_shared_catalog import read, BEST_GEAR_HASH, BEST_REQ_HASH, WIKI_HASH, OUT, DEFER as MELEE_DEFER
from generate_style_catalog import DEFER as STYLE_DEFER
from ordinary_families import rule as ordinary_rule
from pathlib import Path
ROOT=Path(__file__).resolve().parents[1]
def main(best,wiki):
    source=read(wiki/"equipment.json",WIKI_HASH)
    old={i["id"]:i for i in read(best/"gear_prices.json.gz",BEST_GEAR_HASH,True)}
    req={i["id"]:i["skills"] for i in read(best/"equipment_requirements.json.gz",BEST_REQ_HASH,True)}
    report=ROOT/"build/reports"
    by=collections.defaultdict(dict)
    with (report/"ctl-catalog-ids.tsv").open() as f:
        for row in csv.DictReader(f,delimiter="\t"):by[int(row["id"])][row["style"]]=row["policy"]
    counts={k:collections.Counter() for k in ("melee","ranged","magic")}
    rows=[]
    for item in sorted(source,key=lambda i:i["id"]):
        i=item["id"];n=item["name"].lower();v=item["version"].lower()
        statuses=[]
        for mode in counts:
            modeled=mode in by[i] or mode=="ranged" and ("R" in by[i] or "B" in by[i] or "A" in by[i] or "AM" in by[i]) or mode=="magic" and ("M" in by[i] or "B" in by[i] or "AM" in by[i])
            if modeled:status="catalogued"
            elif v in ("broken","locked","inactive","uncharged","0") or any(z in n for z in ("(lms)","(beta)","deadman")):status="inactive-or-special-state"
            else:
                o=item["offensive"];b=item["bonuses"];slot=item["slot"]
                relevant=(max(o["stab"],o["slash"],o["crush"],b["str"])>0 if mode=="melee" else max(o["ranged"],b["ranged_str"])>0 if mode=="ranged" else max(o["magic"],b["magic_str"])>0)
                if not relevant:status="no-positive-style-bonus-review-effects-separately"
                elif i not in old or not old[i]["isStandardGear"]:status="source-gap-or-nonstandard-review"
                elif i not in req:status="requirements-review"
                else:status="candidate-not-modeled-review"
            counts[mode][status]+=1;statuses.append(status)
        rows.append([i,item["name"],item["version"],item["slot"],*statuses,",".join(k+":"+v for k,v in by[i].items())])
    with (report/"ctl-equipment-coverage.tsv").open("w") as f:
        w=csv.writer(f,delimiter="\t",lineterminator="\n");w.writerow(["id","name","version","slot","melee","ranged","magic","catalog-policy"]);w.writerows(rows)
    # Group gaps by style/slot/item name and distinguish a missing item family
    # from missing variants of an already-modelled family. Numerical ordering
    # is only triage (NOT a best-in-slot or DPS ranking).
    status_by={row[0]:dict(zip(counts,row[4:7])) for row in rows}
    families=collections.defaultdict(list)
    for item in source:
        for mode in counts:
            status=status_by[item["id"]][mode]
            if status in ("no-positive-style-bonus-review-effects-separately","inactive-or-special-state"):continue
            families[(mode,item["slot"],item["name"].lower())].append(item)
    missing=[];variants=[];summary=collections.defaultdict(collections.Counter)
    special_markers=("deadman","(lms)","(beta)","pete kayer","wilderness champion","corrupted","perfected","(bh)","wristbands of the arena","calamity","maoma","koriff","saika","echo ")
    for (mode,slot,name),items in families.items():
        supported=[i for i in items if status_by[i["id"]][mode]=="catalogued"]
        gaps=[i for i in items if status_by[i["id"]][mode]!="catalogued"]
        if not gaps:summary[(mode,slot)]["complete family"]+=1;continue
        def rank(i):
            o=i["offensive"];b=i["bonuses"]
            return (b["str"],max(o["stab"],o["slash"],o["crush"])) if mode=="melee" else (b["ranged_str"],o["ranged"]) if mode=="ranged" else (b["magic_str"],o["magic"])
        candidate=max(gaps,key=rank)
        status=status_by[candidate["id"]][mode]
        disposition="existing family; verify variant/state" if supported else "missing family; verify requirements/effect"
        if any(z in name for z in special_markers):disposition="special mode/state; exclude or verify"
        strength,accuracy=rank(candidate)
        result=[mode,slot,candidate["name"],candidate["id"],candidate["version"],strength,accuracy,len(gaps),len(supported),status,disposition]
        (variants if supported else missing).append(result)
        summary[(mode,slot)][disposition]+=1
    fields=["style","slot","name","representative_id","version","style_damage_bonus_raw","style_accuracy_bonus","missing_ids","catalogued_ids","source_reason","disposition"]
    for filename,entries in (("ctl-equipment-family-gaps.tsv",missing),("ctl-equipment-variant-gaps.tsv",variants)):
        entries.sort(key=lambda a:(a[0],a[1],a[10].startswith("special"),-a[5],-a[6],a[2]))
        with (report/filename).open("w") as f:
            w=csv.writer(f,delimiter="\t",lineterminator="\n");w.writerow(fields);w.writerows(entries)
    # Every source ID gets exactly one disposition for each skill. This is a
    # backlog classification, not a claim that all ordinary candidates are safe.
    triage=collections.Counter()
    byid={x["id"]:x for x in source}
    with (report/"ctl-bulk-review-queue.tsv").open("w") as f:
        w=csv.writer(f,delimiter="\t",lineterminator="\n")
        w.writerow(["id","name","version","slot","style","disposition","original-status"])
        for row in rows:
            i,n,v,slot=row[:4];x=byid[i];name=n.lower();version=v.lower()
            for mode,status in zip(counts,row[4:7]):
                if status=="catalogued":decision="modeled"
                elif status=="inactive-or-special-state" or any(z in name for z in special_markers) or "locked" in version or "(the gauntlet)" in name:decision="excluded-state-or-mode"
                elif status=="no-positive-style-bonus-review-effects-separately":decision="no-positive-stat; effect-review-only"
                elif i in old and not old[i]["isStandardGear"]:decision="nonstandard-source; verify-or-exclude"
                elif slot=="ammo" or x["category"] in ("Salamander","Chinchompas","Thrown","Powered Staff","Powered Book") or any(z in name for z in (MELEE_DEFER if mode=="melee" else STYLE_DEFER)):decision="mechanic-or-unlock-review"
                elif ordinary_rule(x) is not None:decision="reviewed-family; style-eligibility-review"
                elif i not in req:decision="requirement-evidence-needed"
                elif i not in old:decision="source-evidence-needed"
                else:decision="ordinary-candidate-review"
                triage[(mode,decision)]+=1
                w.writerow([i,n,v,slot,mode,decision,status])
    assert sum(triage.values())==len(source)*len(counts)
    for (mode,decision),count in sorted(triage.items()):print("Bulk triage",mode,decision,count)
    print("Missing style/slot/name families:",len(missing),"Existing families with variant gaps:",len(variants))
    for key,c in sorted(summary.items()):print("Family triage",*key,dict(c))
    print("Pinned source IDs:",len(source),"loaded unique IDs:",sum(bool(x) for x in by.values()))
    for mode,c in counts.items():print(mode,dict(c))
    for i in (33639,34681,34684,34696,34708,34715,34719,34725,33595):
        print(next(row for row in rows if row[0]==i))
if __name__=="__main__":main(Path(sys.argv[1]),Path(sys.argv[2]))

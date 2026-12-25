"""Deterministic review groups, not automatic equivalence or runtime eligibility.
Only source-backed families receive a scoped disposition. Every ID retains its
own requirements/state and prior audit flags; equal numerical stats alone do
not establish equal mechanics.
"""
import csv, collections, re, sys
from pathlib import Path
from generate_shared_catalog import read, WIKI_HASH, ALIASES_HASH

# Explicit source families, no blanket zero-stat or name-prefix exclusion.
SKILLING={
    "angler":{13258,13259,13260,13261,25592,25594,25596,25598},
    "prospector":{12013,12014,12015,12016,25549,25551,25553,25555},
    "lumberjack":{10933,10939,10940,10941,28169,28171,28173,28175},
    "carpenter":{24872,24874,24876,24878},
    "farmer":{13640,13641,13642,13643,13644,13645,13646,13647},
    "pyromancer":{20704,20706,20708,20710},
    "raiments-of-the-eye":{26850,26852,26854,26856,26858,26860,26862,26864,26866,26868,26870,26872,26874},
    "smiths":{27023,27025,27027,27029,27031},
}
SKILLING_BY_ID={i:family for family,ids in SKILLING.items() for i in ids}
def group(x):
    n=x["name"].casefold()
    if x.get("id") in SKILLING_BY_ID:return SKILLING_BY_ID[x["id"]]
    if re.fullmatch(r"graceful (hood|top|legs|gloves|boots|cape)( \((adventurer|agility arena|arceuus|hallowed|hosidius|kourend|lovakengj|piscarilius|shayzien|trailblazer|varlamore)\))?",n):
        return "graceful"
    if re.fullmatch(r"banner \((arrav|asgarnia|dorgeshuun|dragon|fairy|guthix|ham|horse|jogre|kandarin|misthalin|money|saradomin|skull|varrock|zamorak)\)",n):
        return "construction-banner"
    # Exact name, slot and category; keep variant state in the row.
    return f'{x["slot"]}/{x["category"]}/{n}'

def disposition(x):
    if group(x)=="graceful" and x["slot"]!="weapon" and not any(v for k in ("offensive","defensive","bonuses") for v in x[k].values()):
        return ("stationary-xp-neutral; travel-sustain separate",
                "https://oldschool.runescape.wiki/w/Graceful_outfit")
    if x.get("id") in SKILLING_BY_ID and x["slot"]!="weapon" and not any(v for k in ("offensive","defensive","bonuses") for v in x[k].values()):
        return ("stationary-xp-neutral; skilling effect",
                "https://oldschool.runescape.wiki/w/Skilling_equipment")
    return ("review","")

def generate(items, scope, aliases, out):
    ids={x["id"]:x for x in items}
    if len(ids)!=len(items) or set(ids)!=set(scope):raise ValueError("incomplete source/audit join")
    groups=collections.defaultdict(list)
    for i,x in sorted(ids.items()):groups[group(x)].append(i)
    fields=("slot","category","speed","isTwoHanded","offensive","defensive","bonuses")
    with (out/"ctl-family-review.tsv").open("w") as f:
        w=csv.writer(f,delimiter="\t",lineterminator="\n")
        w.writerow(("family","id","name","state","audit","source_alias","numeric_alias_match","scoped_review","evidence"))
        for family, members in sorted(groups.items()):
            for i in members:
                x=ids[i];base=aliases.get(str(i));match=base in ids and all(x[k]==ids[base][k] for k in fields)
                status,evidence=disposition(x)
                w.writerow((family,i,x["name"],x["version"],scope[i],base or "",int(match),status,evidence))
    with (out/"ctl-family-summary.tsv").open("w") as f:
        w=csv.writer(f,delimiter="\t",lineterminator="\n")
        w.writerow(("family","ids","functional_review","passive_review","scoped_reviewed"))
        for family,members in sorted(groups.items(),key=lambda p:(-sum(scope[i].startswith("review:") for i in p[1]),p[0])):
            w.writerow((family,len(members),sum(scope[i]=="review: functional evidence" for i in members),sum(scope[i]=="review: effects or cosmetic" for i in members),sum(disposition(ids[i])[0]!="review" for i in members)))
    print("Family review:",len(ids),"IDs in",len(groups),"groups;",sum(disposition(x)[0]!="review" for x in items),"scoped decisions")
if __name__=="__main__":
    wiki=Path(sys.argv[1]);out=Path(__file__).resolve().parents[1]/"build/reports"
    with (out/"ctl-functional-scope.tsv").open() as f:scope={int(r["id"]):r["disposition"] for r in csv.DictReader(f,delimiter="\t")}
    generate(read(wiki/"equipment.json",WIKI_HASH),scope,read(wiki/"equipment_aliases.json",ALIASES_HASH),out)

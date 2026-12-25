#!/usr/bin/env python3
"""Generate catalog candidates and discovery index from pinned numerical sources.
Run from any directory: python3 scripts/generate_shared_catalog.py BEST_DATA WIKI_JSON
No remote requests at runtime; preserve reviewed overrides separately.
"""
import collections,gzip,hashlib,json,re,sys
sys.dont_write_bytecode=True
from ordinary_families import rule as ordinary_rule
from functional_variants import poison_links
from p8_families import CRYSTAL_TOOLS, INFERNAL, VOID, ECHO, MAX_CAPES, MAX_CAPE_SKILLS, KITCHEN, COLLECTION_STAFFS, extra_rule
from pathlib import Path

ROOT=Path(__file__).resolve().parents[1]
OUT=ROOT/"src/main/resources/com/keida/ctl"
WIKI_HASH="15396054b2e3cb4c964e0ae8f6d76cc9ccc63cf3844c1f5ebac7dbf361a41359"
ALIASES_HASH="63a8aaa6ff8acf15ec69c580af820136e0bdb7ec9ae3d08ad000b77264869111"
BEST_GEAR_HASH="b39cebe133bb173c0ae3a8c77e2723d6885e15500405709eb4ae5160ad55cd40"
BEST_REQ_HASH="e23b53b353821877fe544f5477f4557c26585e3d8337532c43affb271ec6bda2"
SKILLS=("attack","strength","defence","ranged","magic","hitpoints")
EXTRA_SKILLS={"collection_rank","western_hard","final_dawn","rfd_equip_stage","sailing","prayer","agility","slayer","mining","woodcutting","fishing","hunter","thieving","runecraft","herblore","crafting","fletching","construction","smithing","cooking","firemaking","farming","barbarian_smithing","wanted","ghommal_master","ghommal_grandmaster","haunted_mine","desert_treasure_ii","kingdom","while_guthix_sleeps"}
CATEGORIES={"Slash Sword","Stab Sword","Whip","Axe","2h Sword","Spiked","Blunt","Bludgeon","Claw","Spear","Polearm","Banner","Bladed Staff","Multi-Melee","Partisan","Pickaxe","Polestaff","Staff","Unarmed","Scythe","Flail","Bulwark","Salamander"}
SLOTS={"head","body","legs","shield","cape","neck","hands","feet","ring"}
BAD_STATES={"broken","locked","inactive","uncharged","0","poison","poison+","poison++","karambwan poison"}
# These effects or availability rules are not yet represented by CTL's
# Gemstone Crab scenario/gear-frontier model. Do not assume ordinary scoring.
DEFER=("obligator","bulwark","soulreaper","dharok","verac","guthan","karil","ahrim","void knight","elite void","void melee","berserker necklace","amulet of the damned","blue moon","eclipse moon","sulphur nagua","crimson kisten","hallowfell","hasta","dragon hunter lance","viggora","ursine","craw's","sunspear","infernal axe","infernal pickaxe","infernal harpoon","(the gauntlet)","corrupted","calamity","(nz)")
# Shared corrections for stale requirements across matching variants.
OVERRIDE={"ghrazi rapier":{"attack":80},"inquisitor's mace":{"attack":80},"blade of saeldor":{"attack":80},"blade of saeldor (c)":{"attack":80},"crystal halberd":{"attack":70,"strength":35,"agility":50,"western_hard":1},"zombie axe":{"attack":65},"voidwaker":{"attack":75},"dragon warhammer":{"strength":60},"amulet of rancour":{"hitpoints":90},"granite hammer":{"attack":50,"strength":50}}
def read(path,expected,compressed=False):
    raw=path.read_bytes()
    if compressed:raw=gzip.decompress(raw)
    if hashlib.sha256(raw).hexdigest()!=expected:raise ValueError(f"Unexpected source revision: {path}")
    return json.loads(raw)
def build(best,wiki):
    gear={z["id"]:z for z in read(best/"gear_prices.json.gz",BEST_GEAR_HASH,True)}
    req={z["id"]:z["skills"] for z in read(best/"equipment_requirements.json.gz",BEST_REQ_HASH,True)}
    items=read(wiki/"equipment.json",WIKI_HASH)
    assert len({z["id"] for z in items})==len(items)
    byname=collections.defaultdict(set)
    for i,r in req.items():
        if i in gear:
            z=gear[i];byname[(z["name"].lower(),z["slot"],z["category"])].add(tuple(sorted(r.items())))
    rows=[];discovery=[]
    for x in sorted(items,key=lambda z:z["id"]):
        i=x["id"];n=x["name"].lower();v=x["version"].lower();slot=x["slot"];cat=x["category"];w=slot=="weapon"
        old=gear.get(i)
        reviewed=ordinary_rule(x)
        if v in BAD_STATES and i not in INFERNAL|CRYSTAL_TOOLS|{29892,22486,25738,25741,26945,30305,11284,28329,19550,19710,25246,26761,22368,22542,27657}:reason="inactive-or-excluded-state"
        elif any(word in n for word in DEFER) and not (extra_rule(x) or reviewed and ("hasta" in n or n=="dragon hunter lance" or i in (28988,27287,11128,23240))):reason="effect-or-unlock-deferred"
        elif (not old or not old["isStandardGear"]) and i not in CRYSTAL_TOOLS|MAX_CAPES|set(KITCHEN)|set(COLLECTION_STAFFS)|{34766,20720,22840,278,746,747,11709,19941,22433,22435,24693,24695,33709,33711,25644,29893,22486,25738,25741,26945,26948,21649,24880,616,13392,13393,*range(7639,7649),30955,31248,30305,667,772,975,6313,6315,6317,2961,2963}:reason="missing-standard-gear-evidence"
        elif w and (cat not in CATEGORIES or not 1<=x["speed"]<=10):reason="non-melee-or-unsupported-category"
        elif i in (13392,13393,29892):reason="magic-only-accessory"
        elif not w and slot not in SLOTS:reason="outside-modeled-slots"
        elif w and max(x["offensive"][k] for k in ("stab","slash","crush"))<=0 and reviewed is None:reason="no-positive-melee-accuracy"
        elif i not in (13342,29893) and not w and max(x["offensive"][k] for k in ("stab","slash","crush"))<=0 and x["bonuses"]["str"]<=0 and not (reviewed and (any(x["offensive"].values()) or any(x["bonuses"].values()))):reason="no-modeled-offensive-bonus"
        else:
            reviewed=ordinary_rule(x)
            skills=req.get(i)
            if reviewed and (extra_rule(x) or skills is None or n.startswith(("initiate ","proselyte ")) or reviewed[0].get("wanted") or reviewed[0].get("barbarian_smithing") or n in ("spirit shield","blessed spirit shield","elysian spirit shield","spectral spirit shield") or x["slot"]=="weapon" and (" axe" in n or "pickaxe" in n or "warhammer" in n)):skills=reviewed[0]
            same=byname.get((n,slot,cat),set())
            if skills is None and len(same)==1:skills=dict(next(iter(same)))
            if "scythe of vitur" in n and v=="charged":skills={"attack":80,"strength":90}
            elif n in OVERRIDE:skills=OVERRIDE[n]
            if i in MAX_CAPES:skills=MAX_CAPE_SKILLS
            if skills is None:reason="missing-requirements"
            elif set(skills)-set(SKILLS)-EXTRA_SKILLS:reason="unsupported-requirement-kind"
            elif any(not isinstance(val,int) or val<0 or val>99 for val in skills.values()):reason="invalid-requirement"
            else:
                mech="MACUAHUITL" if n=="dual macuahuitl" else "FANG" if "osmumten's fang" in n else "DOUBLE" if n in {"sulphur blades","glacial temotli","earthbound tecpatl","torag's hammers"} else "NORMAL"
                rows.append((i,x["name"],slot.upper(),cat,x["speed"],str(x["isTwoHanded"]).lower(),mech,*[skills.get(k,0) for k in SKILLS],",".join(f"{k}={v}" for k,v in sorted(skills.items()) if k in EXTRA_SKILLS) or "-"))
                reason="generated-candidate"
        discovery.append((i,reason))
    # Wiki alias tables are calculator equivalences, not proof of equipability.
    # Only accept stat-identical, non-broken/non-locked cosmetic variants.
    aliases=read(wiki/"equipment_aliases.json",ALIASES_HASH)
    byid={x["id"]:x for x in items}
    equal_fields=("slot","category","speed","isTwoHanded","offensive","defensive","bonuses")
    safe_states={"","normal","unpoisoned","charged","trailblazer","trailblazer reloaded"}
    safe_aliases=[]
    for raw,base in sorted(aliases.items(),key=lambda p:int(p[0])):
        i=int(raw)
        x,y=byid.get(i),byid.get(base)
        if not x or not y or i==base:continue
        n=x["name"].lower()
        if x["version"].lower() not in safe_states:continue
        if any(word in n for word in (*DEFER,"deadman","challenges","(beta)","(lms)")):continue
        if any(x[k]!=y[k] for k in equal_fields):continue
        if i in req and base in req and req[i]!=req[base]:continue
        # No alias may bypass a known additional requirement.
        if i in req and (base not in req or set(req[i])-set(SKILLS)-EXTRA_SKILLS):continue
        safe_aliases.append((i,base))
    # Poison is irrelevant to normal attack XP at the poison-immune crab.
    # Runtime requires an active supported base; no new mechanics inferred.
    existing={i for i,_ in safe_aliases}
    for i,base in sorted(poison_links(items).items()):
        if i in existing:continue
        if i in req and base in req and req[i]!=req[base]:continue
        safe_aliases.append((i,base))
    for i,base in VOID.items():
        x,y=byid[i],byid.get(base)
        if y and all(x[k]==y[k] for k in equal_fields) and i not in {a for a,b in safe_aliases}:
            safe_aliases.append((i,base))
    return rows,discovery,safe_aliases
if __name__=="__main__":
    rows,discovery,aliases=build(Path(sys.argv[1]),Path(sys.argv[2]))
    (OUT/"melee-generated.tsv").write_text("# id\tname\tslot\tcategory\tticks\ttwoHanded\tmechanic\tattack\tstrength\tdefence\tranged\tmagic\thitpoints\textraRequirements\n"+"".join("\t".join(map(str,r))+"\n" for r in rows))
    (OUT/"equipment-discovery.tsv").write_text("# id\tclassification (reviewed CTL entries take precedence)\n"+"".join(f"{i}\t{reason}\n" for i,reason in discovery))
    (OUT/"equipment-aliases.tsv").write_text("# id\tstat-identical base id; eligible base required at runtime\n"+"".join(f"{i}\t{base}\n" for i,base in aliases))
    print("Safe alias links:",len(aliases))
    print("Discovery:",len(discovery),"Generated:",len(rows),"Weapon rows:",sum(r[2]=="WEAPON" for r in rows))
    print(dict(collections.Counter(reason for _,reason in discovery)))

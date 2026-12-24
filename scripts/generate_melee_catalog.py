#!/usr/bin/env python3
"""Build a restricted melee metadata catalog from pinned Best DPS numerical data.
No prices, images, descriptions, or upstream runtime code are imported.
"""
import gzip, json, re, hashlib, sys
from pathlib import Path
BASE="1ee5b22ba1475ce31cd671e4c08bf83ab16a9c56"
GEAR_HASH="b39cebe133bb173c0ae3a8c77e2723d6885e15500405709eb4ae5160ad55cd40"
REQ_HASH="e23b53b353821877fe544f5477f4557c26585e3d8337532c43affb271ec6bda2"
def load(p, expected):
    raw=gzip.decompress(p.read_bytes())
    assert hashlib.sha256(raw).hexdigest()==expected, f"Unexpected data revision: {p}"
    return json.loads(raw)
def build(src):
    gear=load(src/"gear_prices.json.gz",GEAR_HASH)
    req={r["id"]:r["skills"] for r in load(src/"equipment_requirements.json.gz",REQ_HASH)}
    # Explicit named inclusions only. Missing/stale requirements are overridden
    # by researched facts. Weapon effects not modeled by CTL stay excluded.
    weapons={
        "abyssal bludgeon": (70,70), "abyssal dagger":(70,0),
        "abyssal tentacle":(75,0), "zombie axe":(65,0),
        "sarachnis cudgel":(65,0), "granite hammer":(50,50),
        "ghrazi rapier":(80,0), "blade of saeldor":(80,0),
        "blade of saeldor (c)":(80,0), "inquisitor's mace":(80,0),
        "noxious halberd":(80,0),
        "saradomin sword":(70,0),
        "saradomin's blessed sword":(75,0), "dragon claws":(60,0),
        "sulphur blades":(55,0), "glacial temotli":(55,0),
        "earthbound tecpatl":(55,0), "voidwaker":(75,0),
        "abyssal whip (or)":(70,0),
    }
    armour={
        "fighter torso": {"defence":40}, "neitiznot faceguard":{"defence":70},
        "berserker helm":{"defence":45}, "torva full helm":{"defence":80},
        "torva platebody":{"defence":80},"torva platelegs":{"defence":80},
        "oathplate helm":{"defence":78},"oathplate chest":{"defence":78},"oathplate legs":{"defence":78},
        "amulet of rancour":{"hitpoints":90},"amulet of rancour (s)":{"hitpoints":90},
        "amulet of strength":{},"amulet of power":{},"amulet of glory":{},"amulet of glory (t)":{},
        "ultor ring":{},"bellator ring":{},"warrior ring":{},"warrior ring (i)":{},
        "brimstone ring":{},"treasonous ring":{},"treasonous ring (i)":{},
        "tyrannical ring":{},"tyrannical ring (i)":{},"ferocious gloves":{"attack":80,"defence":80},
        "mythical cape":{},"infernal cape":{},"obsidian cape":{},"obsidian cape (r)":{},
        "climbing boots":{"strength":16},"climbing boots (g)":{"strength":16},"guardian boots":{"defence":75},
        "spiked manacles":{},
    }
    tier={"bronze":1,"iron":1,"steel":5,"black":10,"mithril":20,"adamant":30,"rune":40,"dragon":60}
    metal=re.compile(r"^(bronze|iron|steel|black|mithril|adamant|rune|dragon) (scimitar|sword|longsword|mace|warhammer|battleaxe|2h sword|dagger|full helm|platebody|platelegs|plateskirt|boots|defender)$")
    supported_categories={"Slash Sword","Stab Sword","Whip","Axe","2h Sword","Spiked","Blunt","Bludgeon","Claw","Spear","Polearm"}
    rows=[]
    for x in gear:
        name=x["name"].lower();version=x.get("version","");slot=x["slot"];cat=x["category"]
        if not x.get("isStandardGear",True):continue
        if version.lower() in {"broken","locked","inactive","poison","poison+","poison++"}:continue
        if version=="Uncharged" and not name.startswith("amulet of glory"):continue
        skills=dict(req.get(x["id"],{}))
        match=metal.fullmatch(name)
        if match:
            t,kind=match.groups();level=tier[t]
            if kind=="warhammer":skills={"strength":level}
            elif kind=="defender":skills={"attack":level,"defence":level}
            elif slot=="weapon":skills={"attack":level}
            else:skills={"defence":level}
        elif name in weapons and slot=="weapon":
            a,s=weapons[name];skills.update(attack=a,strength=s)
        elif name in armour and slot!="weapon":
            skills=armour[name]
        else:continue
        if slot=="weapon" and (cat not in supported_categories or not 1<=x["speed"]<=10):continue
        if set(skills)-{"attack","strength","defence","ranged","magic","hitpoints"}:continue
        mech="DOUBLE" if name in {"sulphur blades","glacial temotli","earthbound tecpatl"} else "NORMAL"
        rows.append((x["id"],x["name"],slot.upper(),cat,x["speed"],str(x["isTwoHanded"]).lower(),mech,*[skills.get(k,0) for k in ("attack","strength","defence","ranged","magic","hitpoints")]))
    rows.sort()
    assert len({r[0] for r in rows})==len(rows)
    return rows
if __name__=="__main__":
    rows=build(Path(sys.argv[1]))
    out=Path(__file__).resolve().parents[1]/"src/main/resources/com/keida/ctl/melee-catalog.tsv"
    out.write_text("# id\tname\tslot\tcategory\tticks\ttwoHanded\tmechanic\tattack\tstrength\tdefence\tranged\tmagic\thitpoints\n"+"".join("\t".join(map(str,r))+"\n" for r in rows))
    print(f"Generated {len(rows)} curated metadata rows ({sum(r[2]=='WEAPON' for r in rows)} weapon rows)")

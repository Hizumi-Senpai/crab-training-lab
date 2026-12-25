#!/usr/bin/env python3
"""Generate additive Ranged/Magic candidates from the pinned shared numerical data.
Reviewed rows take priority; unknown requirements/effects are not inferred.
"""
import sys
sys.dont_write_bytecode=True
from generate_shared_catalog import read, BEST_GEAR_HASH, BEST_REQ_HASH, WIKI_HASH, OUT
from pathlib import Path
from ordinary_families import rule as ordinary_rule, STYLE_ALIASES
from functional_variants import poison_links
from p8_families import VOID,ECHO,MAX_CAPES,MAX_CAPE_SKILLS,extra_rule

# Explicit corrections to stale/missing requirements; no inferred quest completion.
REVIEW={
34762:({},"buy"),34772:({},"owned"),
616:({},"owned"),13392:({},"owned"),13393:({},"owned"),
**{i:({},"owned") for i in range(7639,7649)},
32879:({"ranged":60},"buy"),
9102:({"magic":65,"defence":40},"owned"),9104:({"magic":65,"defence":40},"owned"),
29591:({"ranged":77,"while_guthix_sleeps":1},"owned"),30070:({"magic":65},"buy"),
767:({},"buy"),22368:({"attack":30,"magic":30},"buy"),9013:({},"owned"),21276:({},"owned"),27253:({"magic":80,"defence":80,"prayer":80},"owned"),
6603:({"attack":10,"wanted":1},"buy"),
29806:({},"buy"),31081:({"prayer":50},"buy"),6585:({},"buy"),19707:({},"buy"),22975:({},"buy"),
29280:({"ranged":60,"defence":50},"buy"),29283:({"ranged":60},"buy"),
29286:({"ranged":60,"defence":50},"buy"),29289:({"ranged":60,"defence":50},"buy"),
30076:({"ranged":70,"defence":40},"buy"),30079:({"ranged":70},"buy"),
27374:({"ranged":70},"owned"),34633:({"magic":75},"owned"),
**{i:({"strength":80,"defence":80,"ranged":80,"magic":80},"owned" if i!=31088 else "buy") for i in [31088,31091,31092,31093,31094,31095,31096,31097]},

27624:({"attack":50,"magic":70,"strength":60,"secrets":1},"owned"),
28260:({"attack":50,"magic":75,"strength":60,"secrets":1},"owned"),28262:({"attack":50,"magic":75,"strength":60,"secrets":1},"owned"),
28264:({"attack":50,"magic":75,"strength":60,"secrets":1},"owned"),28266:({"attack":50,"magic":75,"strength":60,"secrets":1},"owned"),
31106:({"hitpoints":90},"buy"),
29594:({"magic":77,"attack":50},"buy"),
4675:({"attack":50,"magic":50,"ancient":1},"buy"),

34681:({"ranged":80},"buy"),

26235:({"ranged":80,"defence":45},"buy"),26374:({"ranged":80},"buy"),
20997:({"ranged":85},"buy"),11785:({"ranged":70},"buy"),21902:({"ranged":64},"buy"),
21012:({"ranged":70},"buy"),21000:({"ranged":75,"defence":75},"buy"),
33639:({"hitpoints":90},"buy"),7462:({},"owned"),
28310:({"leviathan":1},"buy"),28313:({"duke":1},"buy"),
26241:({"magic":78,"defence":75},"buy"),26243:({"magic":78,"defence":75},"buy"),26245:({"magic":78,"defence":75},"buy"),
25985:({"magic":80,"defence":80,"prayer":80},"buy"),27251:({"magic":80,"defence":80,"prayer":80},"owned"),
6889:({"magic":60},"buy"),11924:({"defence":60},"buy"),11926:({"defence":60},"buy"),
24422:({"magic":72,"hitpoints":50},"buy"),24423:({"magic":82,"hitpoints":50},"buy"),
24424:({"magic":75,"hitpoints":50},"buy"),24425:({"magic":75,"hitpoints":50},"buy"),
21006:({"magic":80},"buy"),11791:({"magic":75,"attack":75},"buy"),
28955:({},"owned"),28951:({},"owned"),28947:({},"owned"),
}
# Avoid coupled set/effect or encounter-specific gear until separately modeled.
DEFER=("void","crystal","faerdhinen","eclipse","blue moon","blood moon","salve","slayer helmet","black mask","amulet of the damned","ahrim","karil","dharok","verac","guthan","torag","tome of","confliction","twinflame","salamander","chinchompa","atlatl","hunter's spear","venator bow","tonalztics","ogre","craw's","webweaver","deadman","blighted","corrupted","(lms)","(beta)","historical","training bow","holy water","seercull","bone staff","accursed","thammaron","warped sceptre")
# Purchase-safe ordinary families; other data-backed candidates remain owned-only pending unlock audit.
BUY_PREFIX=("bronze ","iron ","steel ","mithril ","adamant ","rune ","dragon ","oak ","willow ","maple ","yew ","magic shortbow","magic longbow","mystic ","infinity ","green d'hide","blue d'hide","red d'hide","black d'hide","3rd age ","blessed d'hide","robin hood","ranger boots","wizard ","staff of ","battlestaff","air battlestaff","water battlestaff","earth battlestaff","fire battlestaff","amulet of magic","amulet of power","amulet of glory","odium ward","malediction ward")
KEYS=("ranged","magic","defence","attack","hitpoints")
EXTRA={"sailing","strength","prayer","agility","slayer","mining","woodcutting","fishing","hunter","thieving","runecraft","herblore","crafting","fletching","construction","smithing","cooking","firemaking","farming","leviathan","duke","ancient","secrets","wanted","haunted_mine","desert_treasure_ii","kingdom","while_guthix_sleeps"}
def main(best,wiki):
    gear={x["id"]:x for x in read(best/"gear_prices.json.gz",BEST_GEAR_HASH,True)}
    req={x["id"]:x["skills"] for x in read(best/"equipment_requirements.json.gz",BEST_REQ_HASH,True)}
    data=read(wiki/"equipment.json",WIKI_HASH)
    rows={}
    for line in (OUT/"ranged-magic-reviewed.tsv").read_text().splitlines():
        if line.startswith("#"):continue
        v=line.split("\t");rows[int(v[1])]=v+["-","legacy"]
    for x in data:
        i=x["id"];n=x["name"].lower();slot=x["slot"];cat=x["category"];ver=x["version"].lower()
        if i in rows or (i not in REVIEW and (i not in gear or not gear[i]["isStandardGear"])):continue
        if i not in REVIEW and (ver not in ("","normal","unpoisoned") or any(z in n for z in DEFER)):continue
        if slot=="ammo":continue # projectile compatibility separately verified
        if slot=="weapon" and cat not in ("Bow","Crossbow","Staff") and i!=11791:continue
        if slot not in ("head","cape","neck","weapon","body","shield","legs","hands","feet","ring"):continue
        r=x["offensive"]["ranged"]>0 or x["bonuses"]["ranged_str"]>0
        m=x["offensive"]["magic"]>0 or x["bonuses"]["magic_str"]>0
        if slot=="weapon":r=cat in ("Bow","Crossbow");m=cat=="Staff" or i==11791
        if not(r or m):continue
        family=ordinary_rule(x)
        skills,policy=REVIEW.get(i,(req.get(i),"buy" if n.startswith(BUY_PREFIX) else "owned"))
        if family and skills is None:skills,policy=family
        if skills is None or set(skills)-set(KEYS)-EXTRA:continue
        if not all(type(v)==int and 0<=v<=99 for v in skills.values()):continue
        # Dragonhide body/quest reward variants require confirmed ownership unless explicitly reviewed.
        if i not in REVIEW and (slot=="body" and "d'hide" in n or "defender" in n or "shield" in n and n.startswith("dragon") or "dragonfire" in n):policy="owned"
        rows[i]=list(map(str,["B" if r and m else "R" if r else "M",i,x["name"],slot,cat,x["speed"],int(x["isTwoHanded"]),x["version"],*[skills.get(k,0) for k in KEYS],x["offensive"]["ranged"],x["bonuses"]["ranged_str"],x["offensive"]["magic"],x["bonuses"]["magic_str"],",".join(f"{k}={v}" for k,v in sorted(skills.items()) if k in EXTRA) or "-",policy]))
    # Coupled sets and self-ammunition weapons: explicit active states only.
    special={
        9705:("R",{},"owned"),
        2883:("R",{"ranged":30,"chompy":1},"owned"),4827:("R",{"ranged":30,"zogre":1},"buy"),
        **{i:("R",{"ranged":60},"buy" if i==11235 else "owned") for i in (11235,12765,12766,12767,12768)},
        **{i:("R",{},"owned") for i in (2866,4773,4778,4783,4788,4793,4798,4803)},
        839:("R",{},"buy"),
        8880:("R",{"ranged":28},"owned"),
        6724:("R",{"ranged":50},"buy"),
        **{i:("B",{"attack":l,"ranged":l,"magic":l},"buy") for i,l in ((10149,30),(10146,50),(10147,60),(10148,70),(28834,80))},
        **{i:("B",{},"owned") for i in (10142,10143,10144,10145,28837)},
        25865:("R",{"ranged":80,"agility":70,"elves":1},"buy"),
        25867:("R",{"ranged":80,"agility":70,"elves":1},"owned"),
        29000:("R",{"ranged":75,"attack":50,"strength":50},"buy"),
        34725:("M",{"magic":85},"buy"),
        30634:("M",{"magic":60},"buy"),
        **{i:("M",{"magic":50},"buy") for i in (20714,20716,25574,25576,30064,30066)},
        777:("M",{},"owned"),
        **{i:("M",{"magic":59},"buy") for i in (34407,34413,34419,34425,34428)},
        31113:("M",{"magic":83},"buy"),
        28585:("M",{"magic":62},"buy"),
        22555:("M",{"magic":60},"buy"),
        27665:("M",{"magic":70},"buy"),
        22550:("R",{"ranged":60},"buy"),27655:("R",{"ranged":70},"buy"),
        28919:("R",{"ranged":75},"buy"),28922:("R",{"ranged":75},"buy"),
        27612:("R",{"ranged":80},"buy"),27610:("R",{"ranged":80},"owned"),
        28688:("R",{"ranged":75},"owned"),
        31575:("R",{"ranged":45},"buy"),31579:("R",{"ranged":55},"buy"),31583:("R",{"ranged":65},"buy"),
        28902:("R",{"ranged":75},"owned"),
        **{i:("R",{"ranged":80,"agility":70,"elves":1},"owned") for i in (25884,25886,25888,25890,25892,25894,25896)},
        **{x["id"]:("R",{"defence":70,"agility":50,"elves":1},"owned") for x in data if x["name"].startswith(("Crystal helm (","Crystal body (","Crystal legs (")) and x["version"]=="Active" and x["name"].endswith(("(Amlodd)","(Cadarn)","(Crwys)","(Hefin)","(Iorwerth)","(Ithell)","(Trahaearn)"))},
        19478:("R",{"ranged":65},"buy"),
        **{i:("R",{"ranged":75,"monkey2":1},"owned") for i in (19481,26712)},
        **{i:("R",{},"owned") for i in (825,826,827,828,829,830,19484,21318)},
        10156:("R",{"ranged":50},"buy"),
        837:("R",{},"buy"),9174:("R",{},"buy"),
        9177:("R",{"ranged":26},"buy"),28869:("R",{"ranged":66,"hunter":50},"buy"),
        **{i:("R",{},"owned") for i in (10158,10159,28872,28878,877,9139,9141,9142,9143,9144)},
        **{i:("M",{"magic":75,"defence":50},"buy" if i in (29013,29016,29019) else "owned") for i in (29013,29016,29019,29037,29039,29041)},
        27788:("M",{"magic":60},"owned"),27679:("M",{"magic":70},"owned"),
        27785:("M",{"magic":60},"owned"),27676:("M",{"magic":70},"owned"),
        **{i:("M",{"magic":75},"owned") for i in (11907,22288,33326,33323,33322)},
        **{i:("M",{"magic":78},"owned") for i in (22292,33318,33314)},
        **{i:("M",{"magic":50,"attack":50},"owned") for i in (1409,12658,33330,33332)},
        **{i:("M",{"magic":75,"attack":75},"owned") for i in (24144,12904)},
        **{i:("M",{"magic":75,"attack":75},"buy") for i in (22296,12902)},
        **{i:("B",{},"buy" if i in (11133,11126) else "owned") for i in (11133,11126,11124,11122,11120,11118,11972,11974)},
        25731:("M",{"magic":82},"owned"),
        8841:("M",{"attack":42,"strength":42,"defence":42,"ranged":42,"magic":42,"hitpoints":42,"prayer":22},"owned"),
        4170:("M",{"magic":50,"slayer":55},"owned"),21255:("M",{"magic":50,"slayer":55},"owned"),
        23983:("R",{"ranged":70,"agility":50,"roving":1},"owned"),
        **{i:("R",{"defence":70,"agility":50,"elves":1},"buy") for i in (23971,23975,23979)},
        **{i:(mode,{"attack":42,"strength":42,"defence":42,"ranged":42,"magic":42,"hitpoints":42,"prayer":22},"owned") for i,mode in [(11664,"R"),(11663,"M"),(8839,"B"),(8840,"B"),(8842,"B"),(13072,"B"),(13073,"B")]},
    }
    special[11708]=("R",{},"owned")
    special[11709]=("M",{},"owned")
    special[29892]=("M",{},"owned")
    special[29893]=("B",{},"owned")
    # Reviewed direct attacks only. See docs/v1.6/COVERAGE.md for evidence
    # and deliberately conservative acquisition and unlock policies.
    broodoo=[x for x in data if x["name"].startswith("Broodoo shield (")]
    assert len(broodoo)==33 and all(x["slot"]=="shield" and x["offensive"]["magic"]==3 for x in broodoo)
    for x in broodoo:
        special[x["id"]]=("M",{"magic":25,"defence":25},"owned")
    for i in (22002,22003):
        special[i]=("R",{"defence":75,"ranged":70,"ward_access":1},"owned")
    for i in (25344,25346):
        special[i]=("B",{"prayer":70},"owned")
    for x in data:
        i=x["id"]
        if i not in special:continue
        mode,skills,policy=special[i]
        if x["slot"]=="ammo":x=dict(x,category="Tar" if x["name"].lower().endswith(" tar") else "Javelin" if "javelin" in x["name"].lower() else "Bolt")
        rows[i]=list(map(str,[mode,i,x["name"],x["slot"],x["category"],x["speed"],int(x["isTwoHanded"]),x["version"],*[skills.get(k,0) for k in KEYS],x["offensive"]["ranged"],x["bonuses"]["ranged_str"],x["offensive"]["magic"],x["bonuses"]["magic_str"],",".join(f"{k}={v}" for k,v in sorted(skills.items()) if k not in KEYS) or "-",policy]))
    special[28988]=("M",{"attack":70,"magic":75},"buy")
    x=next(x for x in data if x["id"]==28988)
    rows[28988]=list(map(str,["M",28988,x["name"],"weapon",x["category"],x["speed"],1,x["version"],0,75,0,70,0,x["offensive"]["ranged"],x["bonuses"]["ranged_str"],x["offensive"]["magic"],x["bonuses"]["magic_str"],"-","buy"]))
    # All active Barrows ranged/magic states; used variants remain owned-only.
    for x in data:
        i=x["id"];n=x["name"].lower();v=x["version"].lower();slot=x["slot"]
        if n.startswith(("ahrim's ","karil's ")) and v in ("undamaged","100","75","50","25"):
            magic=n.startswith("ahrim");skills={"magic" if magic else "ranged":70}
            if slot!="weapon":skills["defence"]=70
            elif magic:skills["attack"]=70
            rows[i]=list(map(str,["M" if magic else "R",i,x["name"],slot,x["category"],x["speed"],int(x["isTwoHanded"]),x["version"],*[skills.get(k,0) for k in KEYS],x["offensive"]["ranged"],x["bonuses"]["ranged_str"],x["offensive"]["magic"],x["bonuses"]["magic_str"],"-","buy" if v=="undamaged" else "owned"]))
        elif i in (12851,12853,4740):
            rows[i]=list(map(str,["R" if i==4740 else "B",i,x["name"],slot,"Bolt" if i==4740 else x["category"],x["speed"],int(x["isTwoHanded"]),x["version"],0,0,0,0,0,x["offensive"]["ranged"],x["bonuses"]["ranged_str"],x["offensive"]["magic"],x["bonuses"]["magic_str"],"-","buy" if i==12851 else "owned"]))
    # Known compatible ordinary projectiles, including newer source rows.
    # Enchanted Ascension procs are modeled at half conventional rates.
    for x in data:
        i=x["id"];n=x["name"].lower()
        if x["slot"]!="ammo" or i in rows:continue
        ordinary=i in (34684,34690,34696,34702,34708) or (n.startswith("seeking ") and "arrow" in n and "broad" not in n)
        if not ordinary:continue
        cat="Ascension bolt" if i in (34684,34690,34696,34702,34708) else "Arrow"
        rows[i]=list(map(str,["R",i,x["name"],"ammo",cat,0,0,x["version"],0,0,0,0,0,x["offensive"]["ranged"],x["bonuses"]["ranged_str"],0,0,"-","owned"]))
    # Diary, skillcape, and reward capes: owned only, with optional explicit manual preview.
    for x in data:
        i=x["id"];n=x["name"].lower();ver=x["version"].lower()
        if x["slot"]!="cape":continue
        skillcape=ver in ("trimmed","untrimmed") and req.get(i) and any(v==99 for v in req[i].values())
        reviewed=i in (13121,13122,13123,13124,10498,10499,22109,28947,28951,28955,2412,2413,2414,21791,21793,21795)
        if not(skillcape or reviewed):continue
        skills=req.get(i,{})
        if i==10498:skills={"ranged":30}
        if i==10499:skills={"ranged":50}
        if i==22109:skills={"ranged":70}
        if i in (28947,28951,28955):skills={"ranged":75}
        if i in (2412,2413,2414):skills={"magic":60}
        if i in (21791,21793,21795):skills={"magic":75}
        rows[i]=list(map(str,["B",i,x["name"],"cape",x["category"],x["speed"],int(x["isTwoHanded"]),x["version"],*[skills.get(k,0) for k in KEYS],x["offensive"]["ranged"],x["bonuses"]["ranged_str"],x["offensive"]["magic"],x["bonuses"]["magic_str"],",".join(f"{k}={v}" for k,v in sorted(skills.items()) if k in EXTRA) or "-","owned"]))
    # Explicit reviewed corrections and modes for original entries.
    for i in (1135,2503):rows[i][-1]="owned"
    rows[13235][9]="75"
    rows[13237][8]="75"
    rows[22323][9]="82"
    for i in [31088,31091,31092,31093,31094,31095,31096,31097]:
        if i in rows:
            rows[i][0]="B";rows[i][8:13]=["80","80","80","0","0"];rows[i][-2]="strength=80";rows[i][-1]="buy"
    # Strength-based ranged equipment: deliberately reviewed, not blanket melee imports.
    strength_only={
        1725:({}, "buy"),29801:({"hitpoints":90},"buy"),19553:({"hitpoints":75},"buy"),
        22981:({"attack":80,"defence":80},"owned"),11840:({"defence":60},"buy"),13239:({"defence":75,"strength":75},"buy"),
        11773:({},"owned"),28307:({},"owned"),6570:({},"owned"),21295:({},"owned"),
        24271:({"defence":70},"owned"),11832:({"defence":65},"buy"),11834:({"defence":65},"buy"),
        30750:({"defence":78},"buy"),30753:({"defence":78},"buy"),30756:({"defence":78},"buy"),
        11133:({},"buy"),7462:({},"owned"),
    }
    # Eclipse set adds only its direct attack bonuses; delayed burn XP is not assumed.
    for x in data:
        i=x["id"];n=x["name"].lower()
        if n.startswith("eclipse moon ") and x["slot"] in ("head","body","legs") and x["version"].lower() in ("new","used"):
            strength_only[i]=({"ranged":75,"defence":50},"buy" if x["version"].lower()=="new" else "owned")
        if i in strength_only and i not in rows:
            skills,policy=strength_only[i]
            rows[i]=list(map(str,["A",i,x["name"],x["slot"],x["category"],x["speed"],int(x["isTwoHanded"]),x["version"],*[skills.get(k,0) for k in KEYS],x["offensive"]["ranged"],x["bonuses"]["ranged_str"],x["offensive"]["magic"],x["bonuses"]["magic_str"],",".join(f"{k}={v}" for k,v in skills.items() if k not in KEYS) or "-",policy]))
        if i==28991:
            rows[i]=list(map(str,["R",i,x["name"],"ammo","Atlatl dart",0,0,"",0,0,0,0,0,0,0,0,0,"-","owned"]))
    # Ordinary enchanted projectiles; Gemstone Crab ruby uses fixed 300 HP. Omit poison/status effects.
    bolt_names={"ruby bolts (e)","ruby dragon bolts (e)","diamond bolts (e)","diamond dragon bolts (e)","onyx bolts (e)","onyx dragon bolts (e)","opal bolts (e)","opal dragon bolts (e)","pearl bolts (e)","pearl dragon bolts (e)","dragonstone bolts (e)","dragonstone dragon bolts (e)"}
    for x in data:
        i=x["id"]
        if x["slot"]=="ammo" and x["name"].lower() in bolt_names:
            rows[i]=list(map(str,["R",i,x["name"],"ammo","Bolt",0,0,x["version"],0,0,0,0,0,x["offensive"]["ranged"],x["bonuses"]["ranged_str"],0,0,"-","owned"]))
    # A thrown dart and a loaded dart share an ID but have different equipment slots.
    # Separate resource preserves the two contexts.
    thrown={}
    for x in data:
        i=x["id"];n=x["name"].lower()
        if x["category"] not in ("Thrown","Chinchompas") or x["version"].lower() not in ("","normal","unpoisoned"):continue
        if not (n.endswith((" dart"," knife"," thrownaxe")) or n in ("toktz-xil-ul","hunter's spear","chinchompa","red chinchompa","black chinchompa")):continue
        skills={"ranged":{10033:45,10034:55,11959:65}[i]} if i in (10033,10034,11959) else {"ranged":55,"strength":30} if i==29305 else req.get(i,{"ranged":50} if i==25849 else {} if n.startswith(("bronze ","iron ")) else None)
        if skills is None or set(skills)-set(KEYS)-EXTRA:continue
        thrown[i]=list(map(str,["R",i,x["name"],"weapon",x["category"],x["speed"],0,x["version"],*[skills.get(k,0) for k in KEYS],x["offensive"]["ranged"],x["bonuses"]["ranged_str"],0,0,",".join(f"{k}={v}" for k,v in skills.items() if k not in KEYS) or "-","buy",x["bonuses"]["str"]]))
    header="# mode\tid\tname\tslot\tcategory\tspeed\t2h\tversion\tr\tm\td\ta\th\taccuracyR\tstrengthR\taccuracyM\tdamageM\textra\tpolicy\tmeleeStrength\n"

    strength={i["id"]:i["bonuses"]["str"] for i in data}
    prayer={i["id"]:i["bonuses"]["prayer"] for i in data}
    # Bulk ordinary families. Existing reviewed rows keep precedence; expand
    # cross-style participation only when the pinned item has a relevant bonus.
    for x in data:
        i=x["id"];reviewed=ordinary_rule(x)
        if x["slot"]=="shield" and x["id"] in (27550,27552,33101):continue # atlatl is two-handed
        if reviewed and reviewed[0].get("wanted"):continue # ordinary melee armour, not a ranged/magic candidate
        if not reviewed or x["slot"] not in ("head","cape","neck","body","shield","legs","hands","feet","ring"):continue
        if i not in gear or not gear[i]["isStandardGear"]:continue
        r=x["offensive"]["ranged"]>0 or x["bonuses"]["ranged_str"]>0 or x["bonuses"]["prayer"]>0
        m=x["offensive"]["magic"]>0 or x["bonuses"]["magic_str"]>0 or x["bonuses"]["prayer"]>0
        strength_relevant=x["bonuses"]["str"]>0 and x["slot"]!="shield"
        if not(r or m or strength_relevant):continue
        mode="B" if r and m else "R" if r else "AM" if m and strength_relevant else "M" if m else "A"
        if i in rows:
            # Preserve special/reviewed modes; only broaden verified ordinary positive roles.
            if rows[i][0] in ("A","R","M") and mode=="B":rows[i][0]="B"
            continue
        skills,policy=reviewed
        if not extra_rule(x) and i in req and set(req[i])<=set(KEYS)|EXTRA and not x["name"].lower().startswith(("initiate ","proselyte ","sunfire fanatic ","slayer helmet","blessed spirit shield")) and not x["name"].lower().endswith("slayer helmet (i)"):skills=req[i]
        skills=dict(skills)
        n=x["name"].lower()
        if n.startswith("initiate "):skills["recruitment_drive"]=1
        if n.startswith("proselyte "):skills["slug_menace"]=1
        if n.endswith("platebody") and n.split()[0] in ("rune","gilded","ancient","armadyl","bandos","guthix","saradomin","zamorak"):skills["dragon_slayer"]=1
        if n.startswith("dragon sq shield"):skills["legends"]=1
        rows[i]=list(map(str,[mode,i,x["name"],x["slot"],x["category"],x["speed"],int(x["isTwoHanded"]),x["version"],*[skills.get(k,0) for k in KEYS],x["offensive"]["ranged"],x["bonuses"]["ranged_str"],x["offensive"]["magic"],x["bonuses"]["magic_str"],",".join(f"{k}={v}" for k,v in skills.items() if k not in KEYS) or "-",policy]))
    byid={x["id"]:x for x in data}
    equal_fields=("slot","category","speed","isTwoHanded","offensive","defensive","bonuses")
    for i,base in STYLE_ALIASES.items():
        x,y=byid.get(i),byid.get(base)
        if i in rows or base not in rows or not x or not y:continue
        if not all(x[k]==y[k] for k in equal_fields):continue
        if i in req and base in req and req[i]!=req[base]:continue
        row=rows[base].copy();row[1]=str(i);row[2]=x["name"];row[7]=x["version"];row[-1]="owned"
        rows[i]=row
    for i,base in {**VOID,**ECHO}.items():
        if base not in rows:continue
        x,y=byid[i],byid[base]
        assert all(x[k]==y[k] for k in equal_fields)
        row=rows[base].copy();row[1]=str(i);row[7]=x["version"];row[-1]="owned";rows[i]=row
    # Direct projectiles with verified ordinary/known proc models. Broad ammo
    # retains its Slayer gate; special-mode arrows are not admitted.
    plain_bolts={879,880,881,9145,9335,9336,9337,9338,9339,9340,9341,9342,21955,21957,21959,21961,21963,21965,21967,21969,21971,21973}
    no_damage_proc={9237,9239,9240,9241,21934,21938,21940,21942}
    for i in sorted(plain_bolts|no_damage_proc|{8882,4160,11875,21316,33601,9706}):
        if i in rows:continue
        x=byid[i]
        skills={k:v for k,v in req.get(i,{}).items() if k in KEYS or k in EXTRA}
        if i in (4160,33601):skills={"ranged":50,"slayer":55}
        if i==11875:skills={"ranged":61,"slayer":55}
        if i==21316:skills={"ranged":61,"slayer":65}
        cat="Arrow" if i in (4160,33601,9706) else "Bolt"
        rows[i]=list(map(str,["R",i,x["name"],"ammo",cat,0,0,x["version"],*[skills.get(k,0) for k in KEYS],x["offensive"]["ranged"],x["bonuses"]["ranged_str"],0,0,",".join(f"{k}={v}" for k,v in sorted(skills.items()) if k in EXTRA) or "-","owned"]))
    # Wiki: fire arrows use the ordinary metal's bow tier in combat,
    # not the quest rope exception. Ice arrows require yew or stronger.
    # These quest supplies are not hypothetical GE purchases.
    quest_arrows={78:40,598:1,942:1,2532:1,2533:1,2534:5,2535:5,
        2536:20,2537:20,2538:30,2539:30,2540:40,2541:40,
        21328:50,21330:50,11217:60,11222:60}
    for i,tier in sorted(quest_arrows.items()):
        x=byid[i]
        rows[i]=list(map(str,["R",i,x["name"],"ammo","Arrow",0,0,x["version"],tier,0,0,0,0,
            x["offensive"]["ranged"],x["bonuses"]["ranged_str"],0,0,"-","owned"]))
    # Poison does not change mithril's bow tier. Source 5625 incorrectly
    # reports 30 Ranged; copy the identical base after explicit verification.
    assert poison_links(data).get(5625)==888
    # Poison variants preserve distinct inventory IDs and prices, but inherit
    # the same direct-hit model and projectile compatibility.
    ammo_links={}
    for i,base in sorted(poison_links(data).items()):
        x=byid[i]
        if i!=5625 and i in req and base in req and req[i]!=req[base]:continue
        for pool in (rows,thrown):
            if i in pool or base not in pool:continue
            row=pool[base].copy();row[1]=str(i);row[7]=x["version"]
            pool[i]=row
            if pool is rows and row[3]=="ammo":ammo_links[i]=base
    # Test-only evidence; the plugin reads the expanded ranged-ammo.tsv.
    (OUT.resolve().parents[4]/"test/resources/com/keida/ctl/poison-ammo-aliases.tsv").write_text("# poisoned projectile id\tbase compatibility id\n"+"".join(f"{i}\t{base}\n" for i,base in ammo_links.items()))
    (OUT/"thrown-weapons.tsv").write_text(header+"".join("\t".join(thrown[i])+"\n" for i in sorted(thrown)))
    # Override stale pre-Sailing requirements even on reviewed/special rows.
    # Plain cape inventory ID 13280 is absent from the pinned numerical
    # source; retain its reviewed worn ID here and resolve ownership at snapshot.
    for i in MAX_CAPES:
        x=byid[i]
        r=x["offensive"]["ranged"]>0 or x["bonuses"]["ranged_str"]>0 or x["bonuses"]["prayer"]>0
        m=x["offensive"]["magic"]>0 or x["bonuses"]["magic_str"]>0 or x["bonuses"]["prayer"]>0
        if i==13342:r=m=True
        if not r and not m:continue
        mode="B" if r and m else "R" if r else "M"
        rows[i]=list(map(str,[mode,i,x["name"],x["slot"],x["category"],x["speed"],int(x["isTwoHanded"]),x["version"],
            *[MAX_CAPE_SKILLS.get(k,0) for k in KEYS],x["offensive"]["ranged"],x["bonuses"]["ranged_str"],x["offensive"]["magic"],x["bonuses"]["magic_str"],
            ",".join(f"{k}={v}" for k,v in sorted(MAX_CAPE_SKILLS.items()) if k in EXTRA),"owned"]))
    # Keep charged purchase IDs separate; never quote a nontradeable charged variant.
    for i in (12926,11905,12899,22323,27275):rows[i][-1]="buy"
    (OUT/"ranged-magic-preview.tsv").write_text("# mode\tid\tname\tslot\tcategory\tspeed\t2h\tversion\tr\tm\td\ta\th\taccuracyR\tstrengthR\taccuracyM\tdamageM\textra\tpolicy\tmeleeStrength\tprayer\n"+"".join("\t".join(rows[i]+[str(strength.get(i,0)),str(prayer.get(i,0))])+"\n" for i in sorted(rows)))
    # Separate manual-only uncharged powered profiles; never enter StyleIndex or
    # automatic/AFK/progression recommendations. Use exact pinned stats.
    manual={11908:75,22290:75,33328:75,12900:78,22294:78,33316:78,33320:78,27277:85,28583:62,31115:83}
    (OUT/"manual-magic-weapons.tsv").write_text("# Manual-only uncharged powered staff profiles, pinned stats\n"+"".join(
        "\t".join(map(str,["M",i,byid[i]["name"],"weapon",byid[i]["category"],byid[i]["speed"],int(byid[i]["isTwoHanded"]),byid[i]["version"],0,manual[i],0,0,0,0,0,byid[i]["offensive"]["magic"],byid[i]["bonuses"]["magic_str"],"-","owned",strength.get(i,0),prayer.get(i,0)]))+"\n" for i in sorted(manual)))
    # Worn-only accessories: actual equipped IDs can contribute negative stats
    # without being candidates for the selected training skill. Unknown effects
    # remain partial, and no acquisition or equip gate is inferred.
    worn=[]
    for x in data:
        if x["slot"] not in ("head","cape","neck","body","shield","legs","hands","feet","ring"):continue
        i=x["id"]
        worn.append(["B",i,x["name"],x["slot"],x["category"],0,0,x["version"],0,0,0,0,0,
            x["offensive"]["ranged"],x["bonuses"]["ranged_str"],x["offensive"]["magic"],x["bonuses"]["magic_str"],"-","worn",x["bonuses"]["str"],x["bonuses"]["prayer"]])
    (OUT/"worn-accessory-stats.tsv").write_text("# Pinned equipment numerical stats; Worn only, never a search candidate\n"+"".join("\t".join(map(str,r))+"\n" for r in sorted(worn,key=lambda r:r[1])))
    print("Generated",len(rows),"rows",sum(v[-1]=="buy" for v in rows.values()),"explicit/generated buy candidates")
if __name__=="__main__":main(Path(sys.argv[1]),Path(sys.argv[2]))

"""Reviewed ordinary item-family rules. No speculative zero requirements.
Used by both pinned catalog generators; known special mechanics stay explicit.
"""
import re

# All entries are ordinary combat use (not skilling yield or special attacks).
# Explicit groups allow missing upstream requirements to be resolved together.
TIERS={"bronze":1,"iron":1,"steel":5,"black":10,"mithril":20,"adamant":30,"rune":40,"dragon":60,"3rd age":65}
NO_LEVEL_NAMES={
    "amulet of accuracy","amulet of magic","amulet of magic (t)","amulet of power","amulet of power (t)",
    "unholy symbol","holy symbol","monk's robe","monk's robe top","monk's robe (g)","monk's robe top (g)","holy book","holy book (or)","leather cowl","leather body","leather body (g)","leather chaps","leather chaps (g)",
    "leather vambraces","leather gloves","boots","black robe","blue wizard robe","wizard hat","blue wizard hat",
    "black wizard hat (g)","black wizard hat (t)","blue wizard hat (g)","blue wizard hat (t)",
    "black wizard robe (g)","black wizard robe (t)","blue wizard robe (g)","blue wizard robe (t)",
    "zamorak monk top","zamorak monk bottom","fremennik kilt",
    "book of balance","book of balance (or)","book of darkness","book of darkness (or)",
    "book of law","book of law (or)","book of war","book of war (or)","unholy book","unholy book (or)",
    "clue hunter garb","clue hunter trousers","amulet of fury (or)",
}
OWNED_NAMES={"amulet of accuracy","clue hunter garb","clue hunter trousers","amulet of fury (or)"}
from p8_families import extra_rule
def rule(x):
    n=x["name"].lower();v=x["version"].lower();slot=x["slot"]
    extra=extra_rule(x)
    if extra:return extra
    # White Knight equipment is legal after Wanted!; shop rank is not an
    # equip gate. White warhammer uniquely needs Strength and Prayer.
    if 6587<=x["id"]<=6633 and n.startswith("white ") and v in ("","unpoisoned"):
        if slot=="weapon":
            levels={"strength":10,"prayer":10} if n=="white warhammer" else {"attack":10}
            if n=="white halberd":levels["strength"]=5
            return {**levels,"wanted":1},"buy"
        if slot in ("head","body","legs","shield","hands","feet"):return {"defence":10,"wanted":1},"buy"
    if x["id"] in (667,772,975,6313,6315,6317,2961,2963):
        # Combat equip, not the skill needed to create or use the tool.
        return {},"owned" if x["id"] in (667,772,2963) else "buy"
    # Ordinary crab attacks, including fast weapons with zero/negative bonuses.
    if x["id"] in (12727,23360,24219,27645,5016,5018,9703,10129,3899,6760,6762,6764):
        return {},"owned" if x["id"] in (12727,9703,3899) else "buy"
    if x["id"] in (2402,6745,6746,2952):return {},"owned"
    if x["id"] in (25979,25981,27287,27291,30891):
        return {"attack":65 if x["id"]==25979 else 80},"owned"
    if x["id"]==33101:return {},"buy"
    if x["id"] in (11128,23240):return {},"buy" if x["id"]==11128 else "owned"
    if x["id"]==27021:return {"attack":60},"owned"
    if x["id"] in (27253,27550,27552):
        return ({"magic":80,"defence":80,"prayer":80} if x["id"]==27253 else {"attack":70,"defence":70,"ghommal_master" if x["id"]==27550 else "ghommal_grandmaster":1}),"owned"
    if x["id"]==28988:return {"attack":70,"magic":75},"buy"
    # Reward variants have identical ordinary combat stats; no task bonus at crab.
    if slot=="head" and n.endswith("slayer helmet (i)") and v in ("","normal","soul wars","emir's arena"):
        return {"defence":10},"owned"
    if slot=="ring" and n=="ring of the gods (i)" and v in ("","normal","soul wars","emir's arena"):
        return {},"owned"
    if v not in ("","normal","unpoisoned"):return None
    if slot=="weapon" and n in ("battlestaff","air battlestaff","water battlestaff","earth battlestaff","fire battlestaff"):
        return {"attack":30,"magic":30},"buy"
    if slot=="weapon" and n in ("magic staff","staff of bob the cat"):
        return {},"buy"
    if slot=="weapon" and n=="bone dagger":return {},"owned"
    if slot=="weapon":
        m=re.fullmatch(r"(bronze|iron|steel|black|mithril|adamant|rune|dragon) halberd",n)
        if m:return {"attack":TIERS[m[1]],"strength":TIERS[m[1]]//2},"buy"
        m=re.fullmatch(r"(bronze|iron|steel|mithril|adamant|rune|dragon|gilded|zamorakian) hasta",n)
        if m:return {"attack":40 if m[1]=="gilded" else 70 if m[1]=="zamorakian" else TIERS[m[1]],"barbarian_smithing":1},"buy"
        if n=="dragon hunter lance":return {"attack":78,"barbarian_smithing":1},"buy"
    if n.startswith("sunfire fanatic "):return {"defence":40,"prayer":60},"buy"
    if n in ("druid's robe","druid's robe top","priest gown (top)","priest gown (bottom)","shade robe","shade robe top"):
        return {},"buy"
    if n.startswith("damaged book ("):return {},"owned"
    if n in ("holy symbol","unholy symbol"):return {},"buy"
    if n in ("3rd age cloak","3rd age druidic robe top","3rd age druidic robe bottoms"):
        return {"prayer":65,**({"defence":65} if slot in ("body","legs") else {})},"buy"
    if n in ("spirit shield","blessed spirit shield","elysian spirit shield","spectral spirit shield"):
        return ({"defence":45,"prayer":55} if n=="spirit shield" else {"defence":70,"prayer":60} if n=="blessed spirit shield" else {"defence":75,"prayer":75} if n=="elysian spirit shield" else {"defence":75,"magic":65,"prayer":70}),"buy"
    if n in ("hardleather gloves","bronze gloves","iron gloves","steel gloves","black gloves","mithril gloves","mithril gloves (wrapped)","adamant gloves","rune gloves","rune gloves (wrapped)","dragon gloves"):
        return {"defence":34 if n.startswith(("rune","dragon")) else 13 if n.startswith("adamant") else 1},"owned"
    if n in ("cooking gauntlets","goldsmith gauntlets","klank's gauntlets","strength amulet (t)","spiked boots","crab claw","crabclaw hook"):
        return {},"owned" if n!="strength amulet (t)" else "buy"
    if n.startswith("karamja gloves ") or n.startswith("explorer's ring ") or n.startswith("falador shield "):
        return {},"owned"
    if n in ("fremennik hat","mask of ranul","shaman mask","beacon ring"):
        return {},"owned"
    if n in ("masori assembler max cape",):return {"ranged":99},"owned"
    if n in ("slayer helmet",):return None
    if slot!="weapon" and n in NO_LEVEL_NAMES:
        return {}, "owned" if n in OWNED_NAMES or n.startswith("book of ") or n.startswith("unholy book") or n.startswith("holy book") else "buy"
    if slot=="head" and re.fullmatch(r"(blue|cream|green|grey|pink|purple|red|teal|turquoise|yellow) hat",n):
        return {}, "buy"
    if n.startswith("ghostly ") and slot!="weapon":return {}, "owned"
    if n.startswith("moonclan ") and slot!="weapon":return {}, "owned"
    if re.fullmatch(r"mystic (hat|robe top|robe bottom|gloves|boots) \(or\)",n):
        return {"magic":40,"defence":20},"owned"
    if re.fullmatch(r"elder chaos (hood|top|robe) \(or\)",n):
        return {"magic":40},"owned"
    if n=="gilded coif":return {"ranged":20},"buy"
    if n.startswith("hueycoatl hide ") and slot in ("head","hands","body","legs"):
        return dict({"ranged":70},**({"defence":40} if slot in ("head","body") else {})),"buy"
    if n in ("fire cape","infernal cape"):return {},"owned"
    if n.startswith("fremennik sea boots ") and slot=="feet":return {},"owned"
    # Metal armour may reduce Ranged or Magic accuracy even when it contributes
    # nothing to melee damage. Keep real equipment penalties, not just upgrades.
    if slot in ("head","body","legs","shield","feet","hands"):
        m=re.fullmatch(r"(bronze|iron|steel|black|mithril|adamant|rune|dragon) (med helm|full helm|chainbody|platebody|platelegs|plateskirt|sq shield|kiteshield|boots|gauntlets)(?: \(g\)| \(t\)| \(h[1-5]\))?",n)
        if m:
            tier=TIERS[m[1]]
            # Quest-gated armour remains owned-only; no inferred quest completion.
            return {"defence":tier},"owned" if n in ("rune platebody","dragon sq shield","dragon sq shield (g)") else "buy"
        if re.fullmatch(r"(ancient|armadyl|bandos|guthix|saradomin|zamorak) (full helm|platebody|platelegs|plateskirt|kiteshield)",n):
            return {"defence":40},"owned" if n.endswith("platebody") else "buy"
        if n.startswith("initiate ") and n.split()[-1] in ("sallet","hauberk","cuisse"):
            return {"defence":20,"prayer":10},"owned"
        if n.startswith("proselyte ") and n.split()[-1] in ("sallet","hauberk","cuisse","tasset"):
            return {"defence":30,"prayer":20},"owned"
        if n in ("holy wraps","holy sandals"):return {"prayer":31},"buy"
        if n=="devout boots":return {"prayer":60},"buy"
        if n.startswith("gilded ") and n.split(" ",1)[1] in ("full helm","med helm","platebody","chainbody","platelegs","plateskirt","kiteshield","sq shield","boots"):
            return {"defence":40},"owned" if n.endswith("platebody") else "buy"
    if slot=="ring" and n=="ring of the gods":return {},"buy"
    if slot=="weapon":
        m=re.fullmatch(r"(bronze|iron|steel|black|mithril|adamant|rune|dragon|3rd age) (felling axe|axe|pickaxe|dagger|claws)",n)
        if m:return {"attack":TIERS[m[1]]},"buy"
        m=re.fullmatch(r"(bronze|iron|steel|black|mithril|adamant|rune) (shortsword|longsword|scimitar|mace|battleaxe|2h sword)",n)
        if m:return {"attack":TIERS[m[1]]},"buy"
        m=re.fullmatch(r"(bronze|iron|steel|black|mithril|adamant|rune) warhammer",n)
        if m:return {"strength":TIERS[m[1]]},"buy"
        # Plain metal spears, no hasta unlock inference.
        m=re.fullmatch(r"(bronze|iron|steel|black|mithril|adamant|rune|dragon) spear",n)
        if m:return {"attack":TIERS[m[1]]},"buy"
    return None

# Numerically identical variants with known compatible ammunition or ordinary
# accessories. Do not automatically import set-dependent, charged, or PvP copies.
# Keys map cosmetic ID to already reviewed base ID; full numeric equality required.
STYLE_ALIASES={
    12436:6585,29804:29801,20366:19553,26719:11834,28055:11840,22234:11840,
    28053:21902,25918:21012,25916:21012,26486:9185,
    27119:20595,27117:20520,27115:20517,
    26539:4097,26537:4095,26531:4089,26535:4093,26533:4091,
    30779:30753,30777:30750,30781:30756,
    26768:11771,25260:11771,26770:11773,25264:11773,26767:11770,25258:11770,
}

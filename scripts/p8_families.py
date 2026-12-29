"""Evidence-backed families, with explicit state exceptions.
No blanket inclusion of unknown requirements or mode copies.
"""
VOID={26463:8839,26465:8840,26467:8842,26469:13072,26471:13073,26473:11663,26475:11664,26477:11665}
ECHO={30434:27610,30436:27612,30437:26241,30439:26243,30441:26245,
      30445:4708,30447:4712,30449:4714,30568:4710}
for ids,base in [([30519,30525,30531,30537],4708),([30521,30527,30533,30539],4712),([30523,30529,30535,30541],4714),([30570,30571,30572,30573],4710)]:
    ECHO.update({i:base for i in ids})
CRYSTAL_TOOLS={23673,23675,23680,23682,23762,23764,28220,28223}
INFERNAL={13241,13242,13243,13244,21031,21033,25059,25063,25066,25367,25369,25371,30342,30343,30345,30346,30347,30348}
BLACKJACKS={4599,4600,6408,6410,6412,6414,6416,6418,6420}
HALOS={12637,12638,12639,24192,24195,24198,24201,24204}
SALVE={4081,10588,12017,12018,25250,25278,26763,26782}
PRAYER=HALOS|SALVE|{25434,25436,25438,25440,26221,26223,26225,26227,26229,22326,22327,22328,11836,26720,29560,29562,29564,33002,19550,19710,20655,20657,25246,25248,26761,26762}
# Explicit non-usable item states, not inferred by absence of positive stats.
ARENA={26723,26725,26726,26727,26729,26730,26731,26733,26735,26737,26739,26741,26743,26745,26747,26749,26751,26753,26755,26757,26759,27110,27111,27112}
MAX_CAPE_SKILLS={k:99 for k in ("attack","strength","defence","ranged","magic","hitpoints","prayer","agility","slayer","mining","woodcutting","fishing","hunter","thieving","runecraft","herblore","crafting","fletching","construction","smithing","cooking","firemaking","farming","sailing")}
MAX_CAPES={13342,13329,13331,13333,13335,13337,20760,21285,21776,21780,21784,21898,24855,27363,28902,34625}
# Kitchen weapon equip thresholds, not chest purchase thresholds.
# Final battle is required for the tenderiser and cleaver.
COLLECTION_STAFFS={i:rank for rank,i in enumerate(range(30597,30614,2),1)}
KITCHEN={7433:(0,1),7435:(0,2),7437:(5,3),7439:(10,4),
         7441:(20,5),7443:(30,6),7445:(40,7),7447:(40,8),
         7449:(40,9),7451:(40,9)}
def extra_rule(x):
    i=x["id"];n=x["name"].lower()
    # Source-reviewed main-game equipment. Inactive Arclight retains
    # Darklight ordinary attacks; the conservative 75 Attack gate remains.
    if i in {*range(6773,6780),13141,13142,13143,13144}:return {},"owned"
    if i==34027:return {"attack":75},"buy" # single-target primary hit only
    if i==25171:return {"defence":30},"owned"
    if i==28945:return {"defence":75},"owned" # recoil disabled/no recoil XP credit
    if i in (33722,34766,34772):return {},"owned"
    if i==34762:return {},"buy"
    if i in COLLECTION_STAFFS:return {"collection_rank":COLLECTION_STAFFS[i]},"owned"
    if i==20720:return {"firemaking":50},"owned"
    if i==22840:return {},"owned"
    if i in (278,746,747,11708,11709):return {},"owned"
    if i in (19941,22433,22435,24693,24695,33709,33711,25644,29892,29893):return {},"owned"
    if i in (22486,25738,25741):return {"attack":80,"strength":90},"buy" if i==22486 else "owned"
    if i in KITCHEN:
        attack,stage=KITCHEN[i]
        return {"attack":attack,"rfd_equip_stage":stage},"owned"
    if i in (26945,26948):return {"attack":30,"magic":30},"owned"
    if i in (21649,24880):return {},"owned"
    if i in MAX_CAPES:return dict(MAX_CAPE_SKILLS),"owned"
    if i in (9102,9104):return {"magic":65,"defence":40},"owned"
    if i==30321:return {"strength":50,"defence":50},"buy"
    if i==30305:return {"attack":75},"owned"
    if i==33631:return {"attack":60,"strength":85},"buy"
    if i==24697:return {"attack":50},"owned"
    if i==616 or 7639<=i<=7648 or i in (13392,13393):return {},"owned"
    if i==30955:return {"attack":60,"final_dawn":1},"owned"
    if i==31248:return {"attack":65},"buy"
    # Construction banners have ordinary melee attack styles. Crest/crafting
    # requirements are acquisition gates, not combat-level equip requirements.
    if i in {8650,8652,8654,8656,8658,8660,8662,8664,8666,8668,8670,8672,8674,8676,8678,8680}:return {},"owned"
    if i==10150:return {},"buy"
    if i==7409:return {},"owned"
    if i in (21015,28682):return {"attack":75,"defence":75},"buy" if i==21015 else "owned"
    if i in (22542,22545,27657,27660):return {"attack":60 if i in (22542,22545) else 70},"buy" if i in (22542,27657) else "owned"
    if i in (10149,10146,10147,10148,28834):
        level={10149:30,10146:50,10147:60,10148:70,28834:80}[i]
        return {"attack":level,"ranged":level,"magic":level},"buy"
    if i in (2460,2462,2464,2466,2468,2470,2472,2474,2476,4086,4566,19918,23206,13108,13109,13110,13111):
        return {},"owned"
    if i==12357:return {"attack":40},"buy"
    if i in (13068,13069,13222,19476,31290,21760):return {},"owned"
    if i==29589:return {"attack":77,"while_guthix_sleeps":1},"owned"
    if i==29591:return {"ranged":77,"while_guthix_sleeps":1},"owned"
    if i==30070:return {"magic":65},"buy"
    if i==10077:return {},"buy"
    if i in (29566,29568,29570):return {},"owned"
    if i in CRYSTAL_TOOLS:return {"attack":70,"agility":50},"owned"
    if i in INFERNAL:return {"attack":60},"owned"
    if i in BLACKJACKS:return {},"owned"
    if i in HALOS:return {},"owned"
    if i in SALVE:return {"haunted_mine":1},"owned"
    if i in (25434,25436,25438,25440):return {},"owned" # firemaking is acquisition, not equip
    if i in (26221,26223,26225,26227,26229):return {},"buy"
    if i in (22326,22327,22328):return {"defence":75},"buy"
    if i in (11836,26720):return {"defence":65},"owned"
    if i in (29560,29562,29564):return {"defence":40},"owned"
    if i==33002:return {"prayer":31},"owned"
    if i in (19550,19710,20655,20657,25246,25248,26761,26762):return {"hitpoints":75},"owned"
    if i==11284:return {"defence":75},"buy"
    if i in (21633,21634):return {"defence":75,"magic":70},"owned"
    if i in (28327,28329):return {"desert_treasure_ii":1},"owned"
    if i==22557:return {},"buy"
    if i==25818:return {"kingdom":1},"owned"
    if i==22368:return {"magic":30,"attack":30},"buy"
    if i in (9013,21276):return {},"owned"
    return None

# These exact 0% Barrows IDs cannot be worn until repaired.
BARROWS_ZERO={4860,4866,4872,4878,4884,4890,4896,4902,4908,4914,4920,4926,
              4932,4938,4944,4950,4956,4962,4968,4974,4980,4986,4992,4998}
def excluded(x):
    i=x["id"];n=x["name"].lower();v=x["version"].lower()
    if i in {33800,33801}:return "The Blood Moon Rises encounter-only ballista/ammunition removed after the quest segment", "https://oldschool.runescape.wiki/w/Silvthrill_ballista"
    if i==9419:return "Agility shortcut grapple; not a combat projectile", "https://oldschool.runescape.wiki/w/Mith_grapple"
    if i in {23997,25862}:return "Inactive enhanced crystal weapon cannot train until charged; activation and corruption routes modeled", "https://oldschool.runescape.wiki/w/Blade_of_Saeldor_(inactive)" if i==23997 else "https://oldschool.runescape.wiki/w/Bow_of_Faerdhinen_(inactive)"
    if i in {7806,7807,7808,7809}:return "Quest anger weapons work only on their designated rage-room monsters", "https://oldschool.runescape.wiki/w/A_Soul%27s_Bane"
    if i in {24617,24619}:return "Blighted Vesta longsword restricted to designated PvP areas; inactive also needs activation", "https://oldschool.runescape.wiki/w/Vesta%27s_blighted_longsword"
    if i==22516:return "Theatre of Blood encounter-only Dawnbringer", "https://oldschool.runescape.wiki/w/Dawnbringer"
    if i==23907:return "Zalcano skilling projectile; not a normal combat attack", "https://oldschool.runescape.wiki/w/Zalcano"
    if i in {22547,27652}:return "Uncharged self-ammunition revenant bow cannot fire; activation route remains supported", "https://oldschool.runescape.wiki/w/Craw%27s_bow" if i==22547 else "https://oldschool.runescape.wiki/w/Webweaver_bow"
    if i==11707:return "Melee splash weapon explicitly unable to deal damage; no damage-derived crab XP", "https://oldschool.runescape.wiki/w/Update:Poll_80_%26_Shooting_Stars_Changes"
    if i in {25110,25112}:return "Temporary League-only echo tool", "https://oldschool.runescape.wiki/w/Raging_Echoes_League/Relics"
    if i in {30363}:return "Temporary League clue compass relic item", "https://oldschool.runescape.wiki/w/Clue_compass_(item)"
    if i in {30371,30380,30384}:return "Temporary League echo combat item", "https://oldschool.runescape.wiki/w/Raging_Echoes_League/Echo_bosses_and_echo_equipment"
    if i in {33243,33245,33247,33249,33251,33253,33255,33257}:return "Temporary Demonic Pacts League echo gear", "https://oldschool.runescape.wiki/w/Demonic_Pacts_League/Echo_bosses_and_echo_equipment"
    if i in {22331,22333,22335,33063}:return "Temporary Deadman starter pack gear", "https://oldschool.runescape.wiki/w/Starter_bow" if i!=33063 else "https://oldschool.runescape.wiki/w/Update:Deadman:_Annihilation_-_Everything_You_Need_To_Know"
    if 11748<=i<=11758:return "Removed imbued pre-2019 crystal bow state", "https://oldschool.runescape.wiki/w/Crystal_bow_(historical)"
    if i==30574 and v=="0":return "Fully degraded Echo Ahrim staff cannot be equipped before repair", "https://oldschool.runescape.wiki/w/Barrows_equipment"
    if i in {12924,28687,31577,31581,31585} and v=="empty":return "Empty blowpipe cannot fire until loaded", "https://oldschool.runescape.wiki/w/Blowpipe"
    if i in {30373,30374}:return "Temporary League-only Drygore blowpipe", "https://oldschool.runescape.wiki/w/Drygore_blowpipe"
    if i in BARROWS_ZERO and v=="0":return "Fully degraded Barrows state unusable until repaired", "https://oldschool.runescape.wiki/w/Barrows_equipment"
    if i in (28792,28794,28796):return "Rat-only weapon cannot attack Gemstone Crab", "https://oldschool.runescape.wiki/w/"+x["name"].replace(" ","_")
    if i in (22227,22228,22229,22230):return "Barbarian Assault-exclusive projectile", "https://oldschool.runescape.wiki/w/Barbarian_Assault"
    if i==24721:return "Hallowed Sepulchre-only grapple", "https://oldschool.runescape.wiki/w/Hallowed_grapple"
    if i==732:return "Holy water only damages demons", "https://oldschool.runescape.wiki/w/Holy_water"
    if i in {494,496,498,500,502,504,506,6741}:return "Historical broken axe; removed in 2014", "https://oldschool.runescape.wiki/w/Broken_axe_(dragon)"
    if i in {468,470,472,474,476,478,11923,12594}:return "Historical broken pickaxe; removed in 2014", "https://oldschool.runescape.wiki/w/Broken_pickaxe_(dragon)"
    if i==25114:return "Raging Echoes temporary league harpoon", "https://oldschool.runescape.wiki/w/Echo_harpoon"
    if i in ARENA:return "Emir's Arena restricted reward/supply equipment", "https://oldschool.runescape.wiki/w/Emir%27s_Arena"
    if n=="crystal bow (historical)":return "Historical pre-rework state", "https://oldschool.runescape.wiki/w/Crystal_bow_(historical)"
    if v.startswith("locked +"):return "Locked equipment state", "pinned equipment.json version"
    if n in ("castle wars arrow","castle wars bolt","castle wars bolts"):return "Castle Wars restricted ammunition", "https://oldschool.runescape.wiki/w/Castle_Wars"
    return None

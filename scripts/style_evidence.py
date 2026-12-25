"""Join per-skill recognition, effect leads and numeric fixture participation.
The output is a review queue. Never use it for candidate eligibility.
"""
import csv
from collections import Counter
from pathlib import Path

VECTORS = Path(__file__).resolve().parents[1] / "src/test/resources/com/keida/ctl"
MODES = {"melee": {"melee"}, "ranged": {"R", "B", "A", "AM"}, "magic": {"M", "B", "AM"}}


def participation():
    counts, disputed = Counter(), Counter()
    for name in ("crab", "generated", "soulreaper", "style"):
        with (VECTORS / f"wiki-{name}-vectors.tsv").open(encoding="utf-8") as source:
            for row in csv.reader(source, delimiter="\t"):
                if not row or row[0].startswith("#"):
                    continue
                if name == "style":
                    style = "ranged" if row[3] == "-" else "magic"
                    ids = set(map(int, row[0].split(",")))
                    if 25574 in ids and row[3] == "WATER_BOLT":
                        disputed.update((i, style) for i in ids)
                else:
                    style = "melee"
                    ids = {int(item.split(",")[0]) for item in row[9].split(";")}
                counts.update((i, style) for i in ids)
    isolated = set()
    with (VECTORS / "wiki-accessory-vectors.tsv").open(encoding="utf-8") as source:
        for row in csv.reader(source, delimiter="\t"):
            if not row or row[0].startswith("#"):
                continue
            ids = list(map(int, row[1].split(",")))
            key = (ids[-1], row[0])
            if key in isolated:
                raise ValueError(f"Duplicate isolated accessory {key}")
            isolated.add(key)
            if key==(32879,"ranged"):
                # Pinned source has only the primary shot, not the passive.
                # Keep the fixture row but do not count it as a matching profile.
                counts.update((i,row[0]) for i in ids[:-1])
            else:
                counts.update((i, row[0]) for i in ids)
    weapon_vectors = VECTORS / "wiki-weapon-vectors.tsv"
    with (VECTORS / "wiki-weapon-disputed.tsv").open(encoding="utf-8") as source:
        exceptions = {tuple(row[:7]) for row in csv.reader(source, delimiter="\t")}
    with weapon_vectors.open(encoding="utf-8") as source:
        for row in csv.reader(source, delimiter="\t"):
            if not row or row[0].startswith("#") or tuple(row[:7]) in exceptions:
                continue
            counts.update((i, row[0]) for i in ({int(row[2])} if row[0]=="melee" else {int(row[2]), int(row[3])}) if i)
    with (VECTORS / "wiki-blessing-vectors.tsv").open(encoding="utf-8") as source:
        for row in csv.reader(source, delimiter="\t"):
            if row and not row[0].startswith("#"):
                counts[int(row[1]), row[0]] += 1
    return counts, disputed, isolated


def signals(item, style):
    offense, bonus = item["offensive"], item["bonuses"]
    values = {
        "melee": (offense["stab"], offense["slash"], offense["crush"], bonus["str"]),
        "ranged": (offense["ranged"], bonus["ranged_str"]),
        "magic": (offense["magic"], bonus["magic_str"]),
    }[style]
    if max(values) > 0:
        yield "positive-offense"
    if min(values) < 0:
        yield "worn-penalty"
    if item["slot"] == "weapon":
        yield "check-attack-profile"
    if item["slot"] == "ammo":
        yield "check-projectile-fuel-or-passive"
    if style == "ranged" and bonus["str"] and item["slot"] not in ("weapon", "ammo", "shield"):
        yield "atlatl-strength-review"
    if bonus["prayer"]:
        yield "prayer-sustain"
    if any(item["defensive"].values()):
        yield "defensive-sustain"
    if item["version"].lower() in ("inactive", "uncharged", "empty", "0"):
        yield "check-state"


def write_evidence(reports, items, rows, modeled, requirements, standard, revision):
    vectors, disputed, isolated = participation()
    scope = {row[0]: row[4] for row in rows}
    output, recognized = [], set()
    for item in sorted(items, key=lambda x: x["id"]):
        i = item["id"]
        for style, modes in MODES.items():
            key = (i, style)
            leads = tuple(signals(item, style))
            profiles = sorted(modes & modeled[i])
            if profiles:
                recognized.add(key)
                status = "recognized-review-effects"
            elif scope[i].startswith("excluded:"):
                status = scope[i]
            elif any(k in leads for k in ("positive-offense", "atlatl-strength-review")):
                status = "review-style-or-hybrid"
            elif "worn-penalty" in leads:
                status = "review-worn-penalty-and-effects"
            else:
                status = "review-profile-sustain-or-passive"
            output.append((i, item["name"], item["version"], item["slot"], style, status,
                           ",".join(profiles), ",".join(leads), scope[i], int(i in requirements),
                           int(standard.get(i, False)), vectors[key], disputed[key], revision,
                           "disputed-hopper-passive" if key==(32879,"ranged") and key in isolated else "fixed-direct-kit" if key in isolated else "pending",
                           "unverified"))
    if len(output) != len(scope) * len(MODES):
        raise ValueError("Duplicate or missing source ID")
    if vectors.keys() - recognized:
        raise ValueError(f"Numeric fixtures outside recognized profiles: {sorted(vectors.keys()-recognized)}")
    with (reports / "ctl-style-evidence.tsv").open("w", encoding="utf-8", newline="") as f:
        writer = csv.writer(f, delimiter="\t", lineterminator="\n")
        writer.writerow(("id", "name", "version", "slot", "style", "status", "profiles", "leads",
                         "id_scope", "requirements_record", "standard_gear", "fixture_appearances",
                         "disputed_water_appearances", "equipment_sha256",
                         "accessory_reference", "live_validation"))
        writer.writerows(output)
    print("Per-style records", len(output), "recognized", len(recognized),
          "present in reference kits", len(recognized.intersection(vectors)))

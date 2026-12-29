"""Poison variants of identical normal-attack gear at the poison-immune crab."""
from collections import defaultdict
STATES={"poison","poison+","poison++","karambwan poison"}
BASE_STATES={"","normal","unpoisoned"}
def poison_links(items):
    groups=defaultdict(list)
    for x in items:groups[x["name"],x["slot"],x["category"]].append(x)
    fields=("offensive","defensive","bonuses","speed","isTwoHanded")
    out={}
    for x in items:
        if x["version"].lower() not in STATES:continue
        if any(s in x["name"].lower() for s in ("(bh)","deadman","(lms)","(beta)")):continue
        bases=[y for y in groups[x["name"],x["slot"],x["category"]] if y["version"].lower() in BASE_STATES and all(x[k]==y[k] for k in fields)]
        if len(bases)==1:out[x["id"]]=bases[0]["id"]
    return out

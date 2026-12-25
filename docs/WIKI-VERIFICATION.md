# Independent Wiki calculator verification

2026-12-23, CTL v0.1.7-dev.

## Reference and reproducibility
Reference: https://github.com/weirdgloop/osrs-dps-calc at commit 69eb3b45194c34c35a7f6aa976baea4f9b925ac4.
Separate development clone: a separate local checkout of osrs-dps-calc.
The upstream pinned Yarn 4.9.2 installer completed with peer-dependency warnings. No upstream implementation is linked, copied into CTL production, or needed to run CTL.
The original CTL reference harness in scripts/reference/CTLReference.test.ts imports and executes the upstream calculator in its own checkout.

Reproduce:
1. Check out the above revision separately.
2. Install dependencies with node .yarn/releases/yarn-4.9.2.cjs install --immutable.
3. Copy scripts/reference/CTLReference.test.ts to the reference checkout's src/tests/CTLReference.test.ts.
4. Run node .yarn/releases/yarn-4.9.2.cjs test --coverage=false --runInBand --runTestsByPath src/tests/CTLReference.test.ts.
5. Run python3 scripts/reference/convert_vectors.py /tmp/ctl-wiki-vectors.json from CTL.
6. Run ./scripts/dev.sh --offline test --tests com.keida.ctl.WikiCalculatorParityTest.

## Results
478 explicit stance and equipment cases on Gemstone Crab (NPC ID 14779); 350 original matrix cases including 24 full Blood Moon cases, plus 128 Inquisitor combinations. 454 cases match raw reference accuracy, expected damage, attack cycle, DPS and actual max hit to numerical tolerance (fang's internal base max converted to actual capped max). The 24 full Blood Moon cases match accuracy, expected damage and max hit; cycle and DPS intentionally use the Wiki-documented exact 33% rather than reference implementation's 1/3. The reference output is retained unmodified in the numeric fixtures; Java tests apply the explicit correction only to those cases. XP is derived separately from 3.5 XP per damage with selected-skill stance share, not a direct reference XP tracker. Low-level arithmetic cases may include hypothetical gear beyond actual equip requirements; separate tests exercise eligibility. No live gameplay data.

All eight Inquisitor subsets tested with Inquisitor's mace and zombie axe, levels 80 and 99, all melee styles. Crush gets +0.5% helm, +1% body, +1% legs to roll and max hit with integer truncation; no extra full-set or mace multiplier. Other styles receive no passive boost. Frontier separates Moon count and Inquisitor bonus to preserve non-dominated alternatives. 80 deterministic randomized exhaustive comparisons now also include Inquisitor pieces.

Sources:
https://oldschool.runescape.wiki/w/Gemstone_Crab
https://oldschool.runescape.wiki/w/Multi-hit_weapons
https://oldschool.runescape.wiki/w/Inquisitor%27s_armour
https://oldschool.runescape.wiki/w/Update:Summer_Sweep-Up_Gear_%26_PvM_Changes
https://oldschool.runescape.wiki/w/Avernic_treads
https://oldschool.runescape.wiki/w/Weapons/Categories

## Remaining gaps
No independent boosted-scenario matrix yet; earlier Best DPS integration checks remain. The Obligator is on the next equipment audit list: new weapon with different stance speeds, large-target passive and charge state; do not score it as ordinary crush gear. Need independent fixture and ownership/price mapping before recommending. No claim of universal best in slot, full unlock coverage, verified live item stats or in-client QA. Source attribution and final distribution licensing review remain required.

## v1.6 release re-verification (2026-12-25)
Use the pinned separate checkout; copy all seven scripts/reference/CTL*.test.ts, regenerate ctl-style-evidence.tsv and ctl-weapon-inputs.tsv, and set CTL_GENERATED_FIXTURE to the absolute path of the committed wiki-generated-vectors.tsv. Run all seven Jest suites, then python3 -B scripts/reference/verify_fresh_vectors.py /absolute/path/to/reference-checkout from CTL. The verifier compares fresh outputs, never changes committed evidence. All 6,433 numeric rows reproduced, including known disputes and conditional proxies.

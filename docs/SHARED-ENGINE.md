# Shared calculation engine and data pipeline (v0.1.8-dev)

## Scope
Gemstone Crab, melee normal attacks, selected-skill XP. CTL retains legal stance filtering before optimization, real-level gates, ownership, GP budget, time estimates and guidance. No other locations, no automated inputs. The upstream generic DPS optimizer is not included.

## Engine
Since v1.7 the shipped `com.bestdps` classes hold only the rules that can apply to Gemstone Crab (Defence and Magic 1, size 5, no attributes, weakness or flat armour). Other monsters, raid scaling, budgets and the generic optimizer were removed to stay under the Plugin Hub automatic review size. The unreduced calculator lives in the test sources as `com.bestdps.reference`; `CrabCalculatorParityTest` requires exactly equal results for every catalog weapon across varied kits, levels, prayers, spells and settings. Change both, or explain the difference, when a combat rule changes. Ammunition compatibility, melee styles and the hand-reviewed melee rows are data tables (`ranged-ammo.tsv`, `combat-styles.tsv`, `melee-reviewed.tsv`).

Best DPS BSD-2-Clause revision 1ee5b22ba1475ce31cd671e4c08bf83ab16a9c56.
The calculation classes previously kept in test scope were moved into production; the original license is bundled under META-INF/licenses/best-dps.txt. Explicit-stance adapter retains CTL's stance type and attack/strength boosts; CTL derives selected XP from normal attack DPS. Two adaptations: exact 33% Bloodrager proc and Earthbound tecpatl independent hits. Current Fang displayed maximum is the capped max, not the internal pre-cap max. The old score implementation is preserved in Git history, not called in production.
The CTL frontier retains Moon, Inquisitor and Obsidian counts. Additional gear interactions or inputs require appropriate search-state handling; imported engine support alone is not sufficient to safely recommend every item.

## Dataset
Wiki reference revision 69eb3b45194c34c35a7f6aa976baea4f9b925ac4, 5,100 equipment records; Best DPS pinned gear and requirements. Generation uses source SHA-256 checks. It indexes IDs and classification reasons and selects candidates by standard gear evidence, melee category and attack speed, available supported-skill requirements, positive melee bonuses, valid state, and exclusions for unsupported effects/unlocks. Consistent exact-name/slot/category requirement inheritance is allowed; prior explicit reviewed overrides take precedence. RuneLite ItemManager still supplies runtime offensive stats. Existing cached price interface, no new network service.
Run:
  python3 scripts/generate_shared_catalog.py /path/to/references/best-dps/src/main/resources/com/bestdps/data /path/to/references/osrs-dps-calc/cdn/json
Outputs melee-generated.tsv (262 candidate rows, 203 weapon rows) and equipment-discovery.tsv (5,100 IDs). Combined active catalog 395 IDs, 227 weapon IDs. Source dataset is not a comprehensive current requirement database. No claim that all variants are equipable, all effects implemented, or all recommendations valid in live game. The discovery index is not the optimizer's candidate pool. Source revisions must be updated and validated explicitly; no automatic unattended data replacement.

## Validation
Existing 478 independent fixtures retained; new sweep executes actual Wiki calculator on all 203 generated weapon rows and each melee stance (736 cases). 1,214 total reference scenarios, including 24 documented Moon-adjusted cases; 40 JUnit tests.
Reproduce new sweep from separate pinned Wiki checkout:
  cp scripts/reference/CTLGeneratedReference.test.ts /path/to/references/osrs-dps-calc/src/tests/
  cd /path/to/references/osrs-dps-calc
  node .yarn/releases/yarn-4.9.2.cjs test --coverage=false --runInBand --runTestsByPath src/tests/CTLGeneratedReference.test.ts
Then from CTL:
  python3 scripts/reference/convert_vectors.py /tmp/ctl-wiki-generated-vectors.json generated
  ./scripts/dev.sh --offline test
New sweep checks weapon-only scenarios, not every armour combination or live price, charge state or equip requirement. Earlier independent matrix covers selected full gear sets. Quest gates reuse upstream QuestUnlocks plus CTL overrides, but not exhaustive. Data attribution separate from BSD code. Wiki fixtures are test-only.

## Remaining work
Newly discovered Obligator is not in pinned Best DPS engine and is deliberately deferred (charged/uncharged and stance-specific speed/passive). Missing requirement metadata, unmodeled special effects and extra skills are separate reasons for exclusion. Continue with current shared data/engine updates and broad batch verification instead of manual per-item additions. Need live manual client verification, supply and degradation costs, comprehensive unlock checks, multi-item budgets, and final license/Hub review.

## 0.1.9 batch eligibility and search reuse
The same pinned Wiki checkout supplies equipment_aliases.json (SHA-256 63a8aaa6ff8acf15ec69c580af820136e0bdb7ec9ae3d08ad000b77264869111). The generator creates 361 candidate alias links only if source and base match slot, category, speed, handedness, offensive/defensive/other bonuses, and pass state/name and known requirement filters. Runtime activates links only when the base is already supported; existing entries with conflicting level gates retain their own metadata. Preserve actual IDs for worn/bank/price matching, canonical mechanics and name where safe. Suppress equivalent already-owned purchases. Broken, locked, uncharged weapons and selected restricted states are not auto-promoted. Alias data is a calculator equivalence, not comprehensive equipability evidence.
The generated catalog now has 291 rows (225 weapons). It imports additional recognized skill gates; a missing level fails closed, and the client snapshots real levels across skills. Source tool skill gates may be conservative when use and equip requirements differ. Explicitly defer temporary/alternate-mode items. 554 combined active IDs / 277 weapon IDs. Unknown requirements and unmodeled mechanics remain excluded.
Accessory dominance fronts depend on damage type and whether a shield can be worn; weapon stats are a constant additive offset within each search. Cache these fronts for the current rank call, then prepend each legal weapon for actual shared-engine scoring. Set dimensions and XP filtering retained. Synthetic 554-ID test ran in 434.99 ms versus prior 395-ID 905.68 ms (different pools; indicative only, not a controlled speed benchmark). 43 tests, 1,292 independent numerical scenarios (478 previous + refreshed 814 generated weapon-stance vectors; 24 Moon-adjusted). New regressions verify alias ID, stance and level inheritance, excluded states, additional skills, and owned-equivalent purchase filtering. No live game or price QA.

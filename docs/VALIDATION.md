# Validation

References: OSRS Wiki Experience and Combat tables, Gemstone Crab and its strategy page.
- Level 80: 1,986,068 XP; 99: 13,034,431 XP.
- Normal dedicated melee skill: 4 XP/damage. Controlled: one third to each melee skill.
- Crab multiplier: 0.875; dedicated estimate 3.5 XP per XP-awarding damage.
- Model: XP/hour = XP-awarding DPS * 3600 * XP per damage * combat uptime.
- Estimate excludes overkill/rounding, specials and non-XP damage unless DPS is already adjusted by user. Not a general damage calculator.
- Net GP per hour saved is net upgrade cost divided by positive hours saved; input net cost manually, does not automatically model resale or supply costs.

Manual QA (not yet run): launch isolated developer client, verify panel at narrow width, manual XP mode works at login screen, live XP follows selected skill when authenticated, incorrect stance gives zero, alternative saves time only if its selected-skill rate is higher, logout clears live snapshot, normal RuneLite untouched. User controls all game inputs.

Rules references:
- https://github.com/runelite/plugin-hub
- https://github.com/runelite/runelite/wiki/Rejected-or-Rolled-Back-Features
- https://github.com/runelite/runelite/wiki/Plugin-Hub-Review
- https://github.com/runelite/runelite/wiki/Using-Jagex-Accounts

## Automated results (2026-12-23)
12 tests passed, zero failures. Includes known level XP, wrong and shared stances, uptime, target completion, invalid input, time savings, and two headless UI tests. Offline build passed with cached Gradle dependencies. This does not establish in-game compatibility.

## 0.1.1 equipment regression (2026-12-23)
Clean offline Gradle build: 21 tests, zero failures (10 math, 8 optimizer/snapshot, 3 Swing panel).
Independent arithmetic vector: level 80 Attack and Strength, unboosted full Blood Moon (only four set items), +121 crush and +91 strength bonus, Pummel. Crab defence roll 640; max hit 22 split 11/11; first accuracy 0.9802837664; second unconditional probability p^2; expected cycle 3.464038927 ticks; modeled DPS 5.214813492 and continuous XP/hr 65,706.65. These are reference-fixture results, not user account measurements.
Scimitar-only level 80 vector: max 18, 3.666908619 DPS. Other tests cover whip skill exclusions, shared opt-in, two-handed restrictions, incomplete set, fang reroll and level gates, zero uptime sorting, immutable session snapshots, asynchronous panel result and planner transfer.
Still required: compare to external calculator exact vectors and real in-client observations. No live client was launched for this milestone.

## 0.1.2 Best DPS comparisons
Pinned reference: guccifurs/best-dps 1ee5b22ba1475ce31cd671e4c08bf83ab16a9c56. 270 unboosted explicit-stance cases (15 legal stances across 3 Attack levels, 3 Strength levels and 2 accessory configurations) match accuracy and DPS within 1e-10. Six additional potion/prayer scenarios match DPS. Both implementations now share RollMath; this is integration parity, not fully independent primitive verification or direct Wiki calculator execution.
Blood Moon full-set case: damage numerator matches; Best DPS uses 1/3 proc while Wiki documents 33 of 100 outcomes. CTL retains .33 and .33*.67 conditional second proc. Difference is intentionally tested, not hidden.
Sources: https://oldschool.runescape.wiki/w/Dual_macuahuitl (exact 33%); https://oldschool.runescape.wiki/w/Super_combat_potion (5 + floor(15%)); https://oldschool.runescape.wiki/w/Piety (20% accuracy and 23% strength).
Boost scenarios are manually selected hypothetical sustained prayer/peak potion estimates. Unlock, supplies, prayer drain and potion decay are not modeled; real levels still gate gear.
24 tests, zero failures. Live and independent Wiki calculator verification remain pending.

## 0.1.3 catalog and performance
28 tests pass, including corrected level requirements, legal bludgeon Strength-only stance, invalid/broken exclusion, independent double hits, 80 deterministic randomized frontier/exhaustive comparisons and synthetic 217-ID bank. One measured search completed in 81.74 ms, ranking 83 Strength weapon families; synthetic stats, not user inventory or a guaranteed runtime. Prior parity tests retained. Live client, comprehensive unlock coverage and direct Wiki calculator validation still pending.

## 0.1.4 economics
33 tests pass (4 new pure UpgradePlanner cases and one headless UI workflow). Verify complete worn-kit requirements, unsupported item refusal, no dedicated Strength on whip, shared toggle, duplicate-slot rejection, positive price/budget/owned filters, level gates, free baseline, reoptimization, efficiency ranking, zero-goal GP/hour handling, planner transfer and session reset. Synthetic item prices only. Live bank and ItemManager price behavior, current active stance, purchase price freshness, multi-item upgrades, resale, consumables and narrow UI remain unverified/unimplemented.

## 0.1.5 budget and methods
38 tests pass, including four new pure cases and one headless UI case. Test slider endpoints, exact custom GP, >2.147b synthetic price in unlimited mode, crab multipliers, realization, locked-method ordering, target time and per-location inputs. Verify four target stat records in pinned Best DPS monster dataset (Gemstone 14779; Ammonite 7799; Sand 5935; Rock 100): defence level 1 and melee bonuses zero. Wiki sources: https://oldschool.runescape.wiki/w/Gemstone_Crab ; https://oldschool.runescape.wiki/w/Ammonite_Crab ; https://oldschool.runescape.wiki/w/Sand_Crab ; https://oldschool.runescape.wiki/w/Rock_Crab ; https://oldschool.runescape.wiki/w/Pay-to-play_melee_training . Gemstone XP multiplier .875, other three 1. No measured uptime or XP rates. No live game or narrow-width visual QA.

## 0.1.6 scope regression
38 tests pass on clean offline build. Updated headless panel test verifies only Gemstone Crab is exposed, other location names and selectors are absent, the 100% and 80% uptime projections match the existing planner, and the access state is displayed. Existing budget and dormant multi-location model tests retained. Live client verification remains pending.

## 0.1.7 independent calculator
39 tests pass, including one test covering 478 independently executed Wiki calculator cases. 454 match raw reference; 24 full Blood Moon cases deliberately adjust cycle/DPS for documented exact .33 proc. See WIKI-VERIFICATION.md. Expanded catalog: 227 IDs, 91 weapons. Existing 80 randomized exhaustive comparisons include Inquisitor armour. Live validation remains pending.

## 0.1.8 shared scoring regression
40 tests; 478 prior independent Wiki cases plus 736 generated weapon-stance vectors = 1,214 cases. 24 full Moon cases adjusted as before; remaining 1,190 compare directly. The earlier Best DPS comparison tests now exercise adapter integration rather than independent engines. Synthetic full active catalog search remains under 10s regression gate; actual measured runtime recorded in build XML. No live tests.

## 0.1.9
43 tests pass; refreshed generated weapon reference sweep has 814 vectors (plus 478 existing, total 1,292). Added alias and additional-skill gate regressions and owned-equivalent purchase test. Accessory-frontier cache retains previous randomized exhaustive parity regression. One synthetic 554-ID search measured 434.99 ms; not a controlled before/after benchmark. Live client verification remains pending.

## 0.2.0
50 tests pass including six new BudgetOptimizer tests and one headless UI test. 60 randomized exhaustive cost-front comparisons (Moon and Inquisitor), separate Obsidian test, combined cost, zero/unlimited, overflow, ownership, eligibility, two-handed rules, and UI transfer. Synthetic 520-priced-candidate run: 2058.29 ms, 90 nondominated cost/rate plans. Existing 1,292 independent Wiki fixtures retained. No live prices, account, or UI visual QA.

## 0.2.1 release preparation
51 automated tests pass, including three-tab grouping and all previous workflow/independent fixtures. No live game login or visual inspection performed. Source scan checks common forbidden APIs, not a formal Hub review.

## 0.2.2 live-feedback UI iteration
54 automated tests pass; added fixed-kit slot swap eligibility/cost/handedness checks, persistent boost control and stable price refresh headless workflow. User confirmed earlier live client login, XP capture and worn/inventory recommendation (nine supported items). Screenshot exposed usability gaps and a maximization problem; this iteration needs another manual visual and bank/price QA pass.

## 0.2.3
55 JUnit tests pass. New headless workflow covers auto owned calculation, worn vs owned slot differences, full affordable setup and total cost transfer, boost-triggered recalculation, zero budget and reset. Prior slot workflow additionally checks visual rows exist. 1,292 independent numerical fixtures retained. Actual live visual/paid search QA on this revision pending.

## 0.2.4
57 tests, including actual worn-slot display for an incomplete model, zero-melee-bonus ammo handling, reset, and simulated no-bank cached-price request/response and budget-change recomputation. Existing 1,292 independent calculation cases retained. Live verification of new behavior remains pending.

## 0.2.5
59 tests pass; 8 new five-stack Soulreaper reference cases (1,300 total, including 24 existing Moon adjustments). Tests cover endgame level gates and purchase ID mapping, slot search, selected swap and planner cost. Actual Scythe price availability and live preview rendering remain pending.

## 0.2.6
61 tests, including per-weapon results vs separate constrained budget searches at five budget levels, complete kit improvement vs fixed swap, two-handed shield exclusion and restored one-handed defender. Headless preview and catalog audit UI assertions added. Live sprite and actual bank audit recheck pending.

## 0.2.7
63 tests including automatic refresh of an open slot comparison after budget changes, preview icon and summary restoration, combined Gear/Plan tab structure and tight vs ample Soulreaper/Oathplate budget fixture. Synthetic armour prices; 1,300 existing reference cases retained. Live visual recheck pending.

## 0.2.8
67 tests including snapshot round-trip, corrupt data rejection, forget/refresh semantics, character and mode validation, preferences restored into a new panel and preserved across session reset. Existing 1,300 independent calculation cases retained. Actual ConfigManager disk/sync and live restart/account isolation verification pending.

## 0.2.9
68 automated tests, including 50m slider endpoints and exact custom amounts with distinct zero position. Existing 1,300 numerical fixtures retained. User reports remembered-bank/settings version working well; formal live isolation and new slider QA pending.

## 0.3.0
72 tests; ownership source and missing-level assertions, combined-search equivalence at five budgets, owned Oathplate free in 300m Soulreaper plan, UI accessible source and border checks. Synthetic 522-quote budget baseline ~2.09s on development PC; reused weapon results avoid a second search (not a measured live speedup). 1,300 existing independent numerical cases. Real client UI and measured XP still need user validation.

## 0.3.1
75 tests, including automatic bank visit state machine (ready/closed/reopen/forget/reset), retained paid-slot cost in fixed previews, unified panel and hidden manual calculator, automatic comparison on purchase/preview/goal changes, legacy preference migration and bank prompt. Existing 1,300 independent calculation cases retained. Live bank interface timing and narrow-panel QA pending.

## 0.3.2
77 tests, including Scythe real 80 Attack / 90 Strength gates, tooltip price and named unlock, Ardougne cloak 1 eligibility, persisted quest option and full UI flow where hypothetical Ultor ring becomes available while under-level Scythe remains excluded. Actual account levels, boss kill varps, hover rendering and new wider price collection performance require live QA. Existing 1,300 reference cases retained.

## 0.3.3
79 tests pass, including compact budget markers, finite/unlimited input visibility, brief source-notice state, advanced maintenance control placement, worn-only unsupported warnings and neutral-ammo suppression, and reviewed item requirements. Existing 1,300 independent numerical cases retained. Actual 6.5-second notification disappearance and narrow RuneLite visual rendering require live verification.

## 0.3.4
82 tests including prayer thresholds, Knight Waves and Zeal unlock gates, member restrictions, all potion/prayer combinations and existing boost parity checks. Saved preferences migrate as toggle intent, not a forced unlock. Prior 1,300 numerical fixtures retained; new prayer combinations are checked against the shared engine reference, not independent live measurements. Live detection of named varbits and prayer selector pending.

## 0.3.5 full regression
Clean offline Gradle build: 82 tests in 15 suites, zero failures/errors/skips; existing 1,300 numerical cases exercised through their regression tests. Tooltip wording and no-time-savings behavior tested. Package Java 11 bytecode and icon equality verified; no test classes or nested jars, attribution present; preliminary restricted API scan passed. Actual gameplay, live tooltip/branding and external review not verified in this run.

## 1.0.0 candidate
Clean build: 82 tests, 15 suites, no failures or skips. Java 11 bytecode, alpha-channel icon, bundled license notices and preliminary restricted API scan verified. User approved submission based on live testing of prior development build; live check of this branding-only build pending.

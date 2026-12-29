# Full-setup budget optimization (v0.2.0-dev)

## User workflow
Scan an open bank, read cached prices, calculate the best owned loadout, select a budget and Find best full setup. Owned / Free performs no purchases; No budget limit uses Long.MAX_VALUE, not the cash-stack maximum. Finite custom GP input remains. The original single-item purchase analysis was removed in 2.1. Output includes fastest supported setup, its full shopping list and gross cost, estimated XP gain and target time saved, plus the most efficient nondominated setup by XP/hour gain per million GP. The existing planner transfer uses fastest setup and combined price.

## Search
Candidates are scanned supported owned gear (zero cost) plus positive cached quotes for eligible unowned gear. Owned equivalent variants suppress redundant purchases. Each slot can be empty; two-handed weapons exclude shield. Enumerate only selected-skill-eligible stances, including shared only when selected. Cost feasibility checked by subtraction before addition to avoid overflow. Preserve relevant Moon, Inquisitor and Obsidian set dimensions; irrelevant Moon/Obsidian dimensions are omitted only when the pinned Gemstone Crab engine cannot activate that set with the given weapon. The algorithm depends on the same monotonic score assumptions as the owned optimizer. New cross-slot mechanics require new state dimensions.

For each slot, generate affordable states and Pareto-prune within equal set signature, comparing gross GP cost, attack and strength. Sort by cost, descending attack/strength; Fenwick prefix maxima discard dominated states. Cache per damage type, handedness and relevant set flags. Score survivors via the shared combat engine, and retain only final cost/rate trade-offs that cannot be matched by a cheaper plan. The returned frontier is exact within the modeled candidate pool and mechanics when the search completes. No claim of global game-wide BiS.

Explicit limits: 500,000 generated states per expansion, 1,000,000 evaluated loadouts per search. Exceeding either throws a visible message, not an approximate optimum. Cancellation checks in worker loops. The UI currently requires an eligible owned baseline and a scanned bank with cached quotes before paid comparison. Real-time availability, quantities beyond one item per slot, acquisition/charge costs, taxes, resale, future level unlocks and supplies are not included. Prices are estimates, not trade execution. No game automation.

## Validation
60 deterministic randomized small-pool comparisons with exhaustive enumeration of every feasible kit and legal Strength stance, including Moon/Inquisitor trade-offs. Separate Obsidian test, multi-buy and combined cost, lower/upper slider behavior, long price and overflow safety, stance/requirement/shield gating, headless purchase-to-planner transfer and reset. 520 synthetic quotes produced 90 nondominated points in approximately 2.06 seconds on Bazzite; synthetic stats and prices, not measured live workload. All 50 tests pass with earlier 1,292 numerical Wiki scenarios retained.

## 0.2.4 preview workflow
Bank scan is no longer required for cached-price comparisons. Known worn/inventory ownership is used and missing bank ownership is clearly labeled. Budget changes automatically request cached prices and recompute after debounce. The search remains bounded, cancellable, and read-only; a bank scan is recommended for accurate purchase costs.

## 0.2.6 per-weapon comparison
The same budget search can retain the highest XP-rate plan for every eligible weapon family, breaking ties by lower total purchase cost. Reuse cached accessory fronts and existing score cap; do not discard alternatives just because another weapon dominates them globally. The slot UI defaults to full-kit weapon comparisons; fixed-kit mode remains optional.

## 2.1
Kits are no longer scored one by one. XP is an accuracy part times a damage part, so scoring each total attack and Strength bonus once gives the XP of every combination. Weapons without a rule of their own (`DpsCalculator.hasMeleeRule`) share those results when speed, damage type and stance match. Dual macuahuitl, the full Verac's set and Dinh's bulwark don't split this way and are still scored kit by kit (`BudgetOptimizer.separable`). A set that already misses a piece is dropped as soon as that slot is filled. The limit of 1,000,000 scores is gone, since only a few thousand are needed. `MeleeSearchTest` checks each of these facts for every weapon.

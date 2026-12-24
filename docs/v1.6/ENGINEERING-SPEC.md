# Engineering specification: fast, exact, comprehensive XP optimization

Revision 1 • planning only. Read [overview](README.md) and [backlog](IMPLEMENTATION-BACKLOG.md). Java 11-compatible code; preserve current public release and existing behavior until equivalence is demonstrated. Class names and APIs below are proposals, not claims about existing implementation.

## 1. Problem and invariants

The local v1.5.23 engine is functional but its Ranged/Magic full-catalog regression took 91.682 seconds; melee synthetic stress test took 3.125 seconds. Source inspection shows OtherStyleOptimizer.search constructs accessory states for each weapon, repeatedly copies maps, applies effect signatures and scans projectile/spell options; pruneGrouped scans earlier states within groups. OtherStylePanel.search computes owned baseline and inspection search even before Worn evaluation. BudgetOptimizer already caches accessory frontiers for melee and performs Pareto reductions; reuse the design lessons, not necessarily the exact keys. Existing safety caps throw when search grows too large; don't simply raise or remove them. Profile to identify actual time/allocation hotspots before implementing speculative improvements.

Non-negotiable invariants:
- Legal selected-skill XP objective, correct style, target, attack cycle, rounding, effects and resource quantities. XP-bearing and non-XP damage separate; casting XP independent of hit accuracy where applicable. Preserve target XP multiplier and current verified formulas.
- Every relevant functional ID remains recognized/inspectable; a dominated item may be skipped in global optimization but never erased from the catalog. Distinct prices, ownership, requirements and charged/degraded states cannot be merged merely because stats match.
- No hypothetical future unlock or unknown price is presented as currently available or free. Budget uses real acquisition cost and shared material availability. Identify hypothetical ammunition, boosts and unlocks.
- Exact results for the chosen supported model, including ties and alternatives as specified. When interrupted, limited or unknown, show a valid feasible incumbent labeled provisional, never a certified optimum. Independent model correctness is a separate question from optimizer exactness.
- Responsive client, no gameplay automation, no extra network/telemetry/native dependencies. Immutable snapshots; no access to live RuneLite client from worker threads. Keep Java and existing license/credits. Don't change plugin submission.
- Relevant-style scope: positive relevant offense, legal attack/fuel, genuinely relevant effects or sustain; not negative-only off-style recommendations. Worn must reflect actual meaningful penalties if modeled or label omissions. No need to enumerate every off-style combination.

## 2. Target architecture

    Versioned source metadata -> deterministic catalog compiler -> immutable indexed catalog
                                      |                         |
                         provenance / coverage               compatibility tables
                                                                |
    RuneLite client-thread adapter -> immutable player / market / scenario snapshots
                                                                |
                        eligibility + acquisition resolver -> candidate indexes
                                                                |
                       per-equivalence-class accessory frontier cache
                                                                |
                           exact XP scorer + resource evaluator
                                                                |
                 global / per-family / per-slot / progression query engine
                                                                |
                       bounded result cache and generation-aware scheduler
                                                                |
                     UI view models (Worn / Owned / Budget / Compare)

Suggested package boundaries: catalog (data/indexes), model (snapshot and effects), economics (recipes/resources/prices), scoring (pure functions), search (frontiers, bounds, result selection), orchestration (cache/worker generations), presentation (Swing/RuneLite). Initially keep existing package paths and adapters if moving files makes review harder. No big-bang rewrite.

### 2.1 Catalog compiler and data model

Use pinned source revisions/checksums and existing deterministic TSV generators. Start with generated human-reviewable TSV; measure binary loading before considering a binary representation. Runtime should not parse remote sources or fetch new data. Build-time validation rejects duplicate or unresolved IDs, invalid slots/styles, speed <=0 on attack-capable weapons, invalid state transitions, missing effect/recipe references, illegal compatibility edges, conflicting requirements, and unsupported alias cycles. Validate actual schema and preserve attribution. Do not turn unknowns into zero.

Proposed immutable ItemDef fields: actual itemId; dense index; familyId; cosmetic/functional equivalence ID with explicit evidence; slot; category; handedness; legal attack mode mask; requirement index; offensive and defensive bonus vectors; prayer/Strength/Ranged/Magic bonuses (exact units); weapon profile ID; charge/degradation state; effect and set membership IDs; projectile/compatibility group; acquisition policy; recipe and provenance keys; verification facets. Names/icons remain display metadata, not hot-loop logic. A canonical ID never silently substitutes actual inventory quantities or GE prices.

Primitive backing tables: int[] indexed by dense ID for stats, speeds, mode masks, effect groups, prices via separate long[] snapshot; long[] or BitSet for eligible candidate sets; indexed arrays by slot and training mode; compatible ammo lists per weapon/profile. Use sparse itemId-to-index lookup; do not allocate by arbitrary large raw IDs without measuring. Per worker reusable scratch buffers. Use immutable shared catalog data across threads. Keep actual itemId for results. Compile strings and category decisions once, with typed handlers for exceptional mechanics. Preserve integer arithmetic and truncation from verified formulas; long for products/GP and checked overflow where appropriate. No floating-point approximate dominance or unverified fast-math.

Maintain a per-ID per-applicable-style evidence matrix: RECOGNIZED, MODELED, INDEPENDENTLY_VERIFIED; separate live validation flag. Facets: stats, requirements, stance, speed, damage/XP, ammo, passive, set, state, cost and applicability. A missing facet blocks a complete claim, not necessarily all useful preview. Include exclusions with evidence and re-review trigger. The 658 and 2,144 queues are work items, not a denominator.

### 2.2 Snapshot contracts and eligibility

Create immutable PlayerSnapshot (character/mode scoped identity; real and boosted levels; known quest/diary/unlock state; worn IDs; inventory/bank item quantities and scan freshness; known charge state; revision); MarketSnapshot (actual item prices, unknown flag, revision/time, price policy); Scenario (target, training skill, stance/shared policy, prayer/boost assumptions, ammo/spell, upkeep/uptime parameters, current HP, distance, unlock confirmations, acquisition policy, budget, objective). Catalog version, engine formula revision and context are part of every request. No mutable Map or live client references escaping capture. Separate known yes/no/unknown; never infer a quest from a guessed varbit or unlock by mere ownership. Current equipped item may be evidence of a specific unlock where justified and documented.

Use indexes to intersect legal style/slot, level thresholds, quest/state gates, ownership or purchasable/recipe paths and compatibility. Filter eligibility once per snapshot/scenario, not per candidate combination. Future level previews explicit and separately cached. Acquisition policy: OWNED, PURCHASABLE, ACTIVATABLE/ASSEMBLABLE, REWARD/LOCKED, UNKNOWN; real quantity ledger for shared ingredients and initial charges. Do not discard owned reward items because GE price is unknown. Prices cannot default to free. Distinguish charged vs uncharged, active vs inactive, used vs broken. Ammo inventory and supply cost are separate; if hypothetical purchasable ammo is allowed in Owned, say so rather than asserting zero GP consumption.

### 2.3 Pure XP scoring

Expose a pure evaluator that accepts compact aggregated stats plus weapon/ammo/spell/effect contexts and returns legal status, reason, exact modeled attack cycle, accuracy, max hit, expected XP-bearing damage/attack, non-XP damage, casting XP/attack, XP per skill, XP per hour at defined uptime, resource use vector and known/unknown cost. Keep old scorer as reference adapter during migration. A single typed effect registry should declare prerequisites, target/skill conditions, order of operations, rounding, damage attribution, upkeep and optimizer signature/bound dependencies. Generic stat-only gear is data, not new code.

Handle multi-hit, charged and powered weapons, direct/non-XP procs, set combinations, ammo and spell restrictions, boosts, elemental weaknesses, special stance shares and resource consumption. Don't make a blanket DPS*4 formula. Pure selected-skill XP can differ from damage; reference old verified calculations and external evidence. Score final exact candidates using authoritative model. No unverified effect guesses or generic unknown-to-zero fallback. If a model can only estimate a subset, return a partial status and omitted facets.

Use precomputed XP thresholds 1–99, level/requirement masks, known compatibility lists, set bit flags, attack speeds and small static roll/rounding tables where justified. Avoid enormous all-level/all-loadout lookup tables. Accuracy and max-hit memoization may be keyed by exact effective levels, bonuses, target, effect and stance state; measure hit rate and memory before enabling. Never cache continuous approximations as exact results.

## 3. Search design

### 3.1 Query-specific outputs

Worn: score actual supported kit only; immediate path, no Owned/Budget enumeration. Return unknown effects, unsupported relevant slots, actual vs assumed supplies/boosts, and separate comparison update. An unrelated piece need not be recommended; actual meaningful penalty must either be included in score or visibly flagged as omitted. Don't substitute the best dart or spell without marking it hypothetical.

Owned: legal known owned equipment plus explicitly allowed hypothetical supplies; rank exact selected-skill XP and deterministic tie rules. Budget: global cost/rate frontier and per-family exact best as requested, not merely a single BIS result. Per-slot: lock all other slots; score relevant alternatives quickly. Per-weapon: preserve every relevant family and meaningful variant inspection; avoid expensive global calculations just to show a slot. Progression/economic profiles are separate future objectives with their own dominance dimensions.

Result contract: query key/generation, status EXACT_FOR_MODELED_INPUT / FEASIBLE_PROVISIONAL / PARTIAL_MODEL / CANCELLED / NO_LEGAL_SETUP / ERROR (or equivalent separate exactness/model confidence fields), kit actual IDs, selected stance/spell/ammo, predicted XP, accuracy, max hit, cost and upkeep confidence, explanation, source revisions, optional safe upper bound, duration. Exactness is relative to supported model and declared search scope. No stale output mislabeled current.

### 3.2 Weapon equivalence classes and accessory frontiers

Largest opportunity: compute accessory combinations once for each **proven compatible context**, rather than per weapon. E.g. an ordinary Ranged bow/crossbow can share most accessory frontiers if handedness, relevant Strength vs Ranged damage scaling, effect dependencies, ammo/slot restrictions, requirements and resource behavior permit. A crystal bow, Eclipse atlatl, Barrows set, god staff or unusual weapon may need a distinct class. Do not group just by weapon category/name. Handedness and disabled slots matter. Ammo/spell-dependent gear such as tomes, elemental necklaces and gloves, or quiver effects may be carried as a signature or separate class. Worn and per-family queries never inherit a wrong shared frontier.

Define AccessoryContextKey from catalog/engine revision, style and stat basis, allowed slots, relevant effect/recipe signatures and dependencies, legal candidate snapshot/price revisions, budget envelope and objective. Prefer explicit immutable equality over magic bits or lossy hash. Exact key includes any weapon-specific constraint or resource demand that changes feasible accessories. Reuse a superset frontier only when dominance remains valid for all consumers; otherwise split classes. Do not include weapon ID when truly irrelevant, or accidentally omit weapon-dependent effects. Verify cached and uncached equality across pairs.

Algorithm sketch:
1. Generate eligible candidates by slot; add empty choice only when legal.
2. Reduce identical/effect-equivalent alternatives locally using objective-safe dominance, retaining cheapest actual witness and preserving inspection list.
3. Start frontier with empty aggregate, cost zero, empty resource ledger.
4. For each slot, combine states with legal choices, enforce budget/material feasibility; update aggregate stats, effect state and witness, then Pareto-prune by identical future-relevant signature. Deterministic slot order, optionally smallest candidate count first if semantics unaffected.
5. Store immutable frontier keyed by context; reuse across compatible weapon choices. Budget envelope may cover multiple smaller budgets when all cost/rate alternatives retained; not a smaller frontier reused for larger budget.
6. For each weapon/stance and accessory state, enumerate compatible ammo/spells, use exact cost/quantity resolution and exact score. Update global frontier and per-family winners. Material sharing must be conserved; no double-spending the same tear/seed.
7. Build display objects only for retained results. Preserve actual item ID witnesses, exact price and tie ordering. Cancel safely; partial frontiers never mark complete.

If resource demand can be nonadditive (shared component credit), carry sufficient ledger state or avoid pruning until safe. If a candidate at a higher cost unlocks cheaper shared acquisition later, ordinary additive dominance is unsafe. Respect constraints like same slot and two-handed conflicts.

### 3.3 Pareto dominance and branch-and-bound

For two states under identical future-relevant effect/resource signature, A may dominate B only when A is no more expensive, no worse on every objective-relevant monotone stat, has no greater resource demand and no worse relevant supply/eligibility state, with at least one strict improvement or deterministic equivalence. If all stats/cost tie, use stable canonical preference and preserve actual inspection IDs. Any effect dependent on specific stats or context that can invert monotonicity must be grouped or excluded from the rule. For max-XP with upkeep tie-break, preserve cheaper upkeep where rate/cost tie; future lowest-cost/AFK goals need their own dimensions. Unknown is not automatically better than known.

Example: identical gloves +4 Strength 20k, +6 50k, +5 100k, +8 200k. The +5 option is dominated by +6 50k for the global search only if all other meaningful stats, state, effects and upkeep permit. Both remain inspectable.

For additive three-dimensional cost/accuracy/damage frontiers, sort by ascending cost then descending accuracy/damage. Coordinate-compress accuracy; a Fenwick tree storing maximum damage for qualifying accuracy can reduce dominance checks to O(n log n) per compatible signature. Existing melee implementation is a useful reference. Preserve tie witnesses, resource dimensions and exact effects; for nonadditive/multidimensional cases use a proven method or retain states. Benchmark alternative algorithms with deterministic fixtures before choosing. Add counters for expanded/pruned/frontier sizes.

Branch-and-bound: start with valid feasible incumbent (e.g. current worn or greedy legal kit, verified exact scorer). For incomplete state, compute optimistic upper bound using best remaining-slot stats/bonuses, maximum favorable effects, legal speed floor and target/casting XP ceilings; ignoring budget in a bound can be safe but weaker. A bound must **never underestimate** achievable XP, including nonlinear effects and rounding. If proof unavailable, do not prune that branch. For max-XP query prune only when bound cannot beat incumbent under tie rules; for cost/rate frontier prune only when all attainable outcomes dominated, not merely slower than global max. Maintain objective-aware per-family incumbents. Validate bound >= exhaustive maximum on small cases; test pathological passive/set/charge cases. Unknown effects are not grounds to certify global optimality.

### 3.4 Compact search representation

Replace hot-loop EnumMap copies, string normalization and stream/list allocations incrementally with compact indexed aggregate states. State pool or primitive parallel arrays (attack, damage, cost, effect state, resource signature, parent index, chosen item index). Reconstruct gear from witness chain only when retained; avoid retaining whole parent graph indefinitely, compact surviving states or store fixed slot vectors when measurements favor them. Choose structure-of-arrays vs small immutable state based on JFR/allocation benchmarks, not aesthetics. Reuse bounded worker-local buffers; clear references on reuse; never share mutable scratch across workers. No off-heap or native code. Avoid allocation of display GearItem/Loadout in every score; adapter builds legacy object only for reference checks and selected results. Use exact comparisons, overflow protection and deterministic ordering. Optimize by measured hotspots.

## 4. Caching, invalidation and incremental updates

Three bounded layers:
- Static indexes and formula tables: immutable per catalog/engine version.
- Candidate/frontier cache: character-scoped eligibility, price and material revision; context key and budget coverage. Immutable completed states only.
- Result cache: query type, relevant player snapshot revision, target/skill, stance, weapon/slot locks, spell/ammo, HP/boost/prayer/uptime, objective, budget envelope and engine/catalog revision. Cache valid result/frontier and metadata, not UI component instances.

Cache correctness: exact equality of semantic key, not hash alone; epoch/generation prevents stale commits. Character, game mode, bank quantities, unlocks, known item state, prices, player levels, boosts, prayer and relevant assumptions invalidate affected layers. Target XP level alone changes time estimate; gaining XP without leveling changes remaining XP but not fixed-level optimum. Budget slider inside complete frontier envelope selects floor cost point via binary search, only for supported objective and exact same revisions; more expensive budget extends/rebuilds frontier. Do not use global frontier for locked per-weapon comparison. Price changes affect both purchase feasibility and upkeep; update dependent cache or invalidate all conservatively first. Bank changes cannot leak across accounts. GE freshness clearly indicated. Unknown charge state and manual overrides are distinct keys.

Initial conservative invalidation matrix:
| Change | Index | Candidate/frontier | Score/result | UI |
|---|---|---|---|---|
| XP gain, no level | keep | keep | keep rate | update time |
| target goal only | keep | keep | keep rate; progression key changes | update |
| combat level/unlock | keep | invalidate relevant | invalidate | refresh |
| budget within envelope | keep | keep | select frontier | refresh |
| budget above envelope | keep | extend/rebuild | invalidate/extend | refresh |
| worn slot | keep | owned changes only if ownership snapshot changes | Worn/slot refresh | refresh |
| bank/inventory/charge | keep | invalidate relevant | invalidate | refresh |
| boost/prayer/HP/distance/ammo/spell | keep | reuse only if context unaffected | invalidate affected | refresh |
| market price revision | keep | invalidate affected cost contexts | invalidate cost/rank | refresh |
| logout/account/mode | keep static | clear | clear | reset |
| catalog/engine version | rebuild | clear | clear | reset |

Use bounded LRU or explicit weight limits (propose initial budget after measuring heap, e.g. 32 MiB cache max, not a commitment). Track hit/miss/eviction/size locally in dev only. Prefer short-lived per-session memory; no persisted private bank data beyond existing approved policy. Coalesce duplicate in-flight same-key requests; no stale data shown as current. Cancellation must propagate and cache only verified complete immutable results. Never persist provisional results as exact. Add tests that independently mutate every key field and check hit/miss and output; cache-enabled/disabled parity; collision tests; account isolation; eviction stress.

## 5. Concurrency and responsive presentation

Capture client state on correct RuneLite thread; never read client from computation workers. Use generation token on each semantic request; debounce rapid changes (budget drag, rapid controls) but show valid cached/worn estimates immediately. Cancel superseded requests and check cancellation at slot, state batch, ammo/spell and scoring boundaries. A stale generation cannot publish UI or overwrite current cache. Dispatch immutable view models on EDT. Distinguish calculating, cancelled, partial model, no legal setup, unsupported and actual failures; don't swallow exception as generic no estimate. Log safe diagnostic categories, no account names or bank details in public logs.

Start single worker with efficient algorithms. Only after profiling, consider a dedicated bounded pool of 1–2 workers or a conservative configurable cap relative to available CPUs, never common pool/unbounded executors. Independent weapon/context searches can parallelize; immutable shared frontier caches, worker-local scratch and deterministic merge of winners. Avoid nested parallelism, task per item and oversubscription. Measure wall latency, CPU time, allocations, GC and gameplay impact. No automatic background scanning or game input. Idle preparation only from already captured data, low-priority/cancellable, and not at cost of game responsiveness. No external service or native runtime.

Progressive results: immediately show scored worn/current best known feasible legal setup with assumptions; then update only if generation matches. Label provisional "best found so far", not exact until completed/bounded proof. A limit must present valid partial status and optionally resume or narrow budget, not claim optimality. Preserve old engine fallback for transition only when it can provide correct legal result; no fallback to unverified assumptions. Keep default UI compact; Advanced exposes uncertainty and detailed alternatives. Show confidence and real vs hypothetical supply/boost. Keep item glow, ammo slots and existing UI behavior intact unless deliberate UX task.

## 6. Economics and long-term extension

Future shared resource evaluator returns equipment capital, initial charges/crafting, hourly consumption, prayer restoration, ammunition/runes, repairs, material credits, resale and fee assumptions. Show unknown price explicitly. No recurring cost counted as gear purchase capital. Distinguish total budget and capital limit; optimize maximum XP, best value (marginal time saved/GP), lowest running cost under time/goal constraint, maximum AFK (interruptions, ammo, charge, prayer), each with clear trade-offs. Do not apply max-XP dominance to other goals without proof.

Progression planner: segment by levels/unlock/max-hit thresholds, recompute legal equipment and rates, integrate time and supplies to target, compare keep-versus-buy/resell routes. Dynamic programming over level and acquisition state or bounded exact alternatives only after current-level optimizer is stable. Future unlocks never represented as current availability. Include owned gear and shared materials, don't encourage unnecessary upgrades shortly before replacement. Preserve independent XP tests. Expand to other crabs, Nagua, Scurrius, NMZ only after target-specific mechanics, access, downtime and costs verified.

## 7. Correctness strategy and performance gates

Keep legacy scorer/optimizer as oracle for already verified cases during migration, but it is not independent proof of game mechanics. Add deterministic exhaustive small-domain solver (enumerate legal kit, ammo, spells and exact resource consumption; compare max XP, frontier and per-family winner, not only top gear). Seeded property tests for monotonic budgets, order invariance, alias mechanics, resource conservation, nonnegative costs, legal results, stale snapshots and dominance/upper-bound validity. Compare independent pinned reference vectors and document intentional rounding differences; broaden melee coverage to ranged, magic and boosts, direct vs secondary XP, charge/state and spell gating. Use known fixtures to avoid needing purchased gear. Manual read-only test sessions with available items compare selected-skill XP, observed uptime and actual consumption against assumptions; no telemetry or game automation.

Benchmark cold/warm Worn, Owned, budget, slot, per-family, full catalog, restrictive/unrestricted budget, small and huge bank, hybrid/set/recipe cases, slider bursts and cancellation. Reproduce previous 1,050-quote melee and 91.682-second R/M test; inspect exact workload rather than use as user-latency claim. Measure individual paths p50/p95/p99 wall time, CPU, allocations, heap peak/retained cache, GC, candidate/score count, cache hit rate and cancellations on documented CPU/JDK/heap/catalog/fixture. Use JFR or JVM profiling in dev; benchmark separately from functional CI to avoid noisy hard timing assertions. If adding benchmark dependencies, keep dev-only and confirm compatibility/licenses. Record warmup, repetitions, seed, hardware, date, source hash. UI latency includes scheduling/EDT separately. Never cherry-pick best run. Proposed p95 goals: Worn 50 ms; slot 100 ms; cached slider 50 ms; Owned 250 ms; typical budget 1 s; extensive full search 5 s. Define exact workload before accepting targets; monitor heap and CPU impact. Cancellation proposed <100 ms under load, measure on reference hardware. No claims of achieved speed until evidence.

## 8. Migration and maintenance

Small commits, stable tests first. Keep release source frozen. Add internal switch/adapter for legacy vs new engine, default unchanged until parity, then remove legacy duplication only after verified acceptance and rollback checkpoint. No new catalog mass import during profiling/baseline comparisons; resume reviewed family expansion once scaling gates pass. Version data/index schemas and invalidate caches on incompatible change. Ensure deterministic reproducible build, no new network or runtime dependencies, pinned provenance. Keep documentation of unknown effects and license requirements. Use [backlog](IMPLEMENTATION-BACKLOG.md) as dependency order, not an instruction to land everything at once.

# Implementation backlog and acceptance gates

Planning revision 1. [Specification](ENGINEERING-SPEC.md) is normative for proposed behavior. Each work package is independently reviewable; no claim that any is completed. Start from authorized local v1.5.23-dev, not public main. Read actual repository instructions and reconcile paths first. Do not add unrelated equipment while measuring a baseline. No code push, main merge, public release or Hub submission change unless separately authorized.

## P0 — Baseline, scope and reproducibility

**P0.1 Source and release boundary**
- [ ] Verify clean branch, exact commit, JDK, Gradle, pinned references, local development permissions, current build and test results. Record repository/commit and data hashes without exposing local credentials or private paths.
- [ ] Confirm current local review (1788e04) and audit artifacts, existing AGENTS/instructions if present, release status and notices.
- [ ] Establish dedicated development branch from actual reviewed development source. Preserve baseline tag/commit or local rollback branch. Don't branch implementation from the public planning-only tree.
Acceptance: source provenance, test baseline, known limitations, authorized working location; no release changes.

**P0.2 Reproducible performance harness**
- [ ] Inspect fullCatalogBudgetSearchCompletes and syntheticCatalogBudgetSearch; separate setup, candidate generation, per-slot expansion, prune, exact scoring, spell/ammo loops and UI scheduling.
- [ ] Create deterministic synthetic + scrubbed realistic fixtures (no user bank/account data published). Include max/low stats, 0/limited/high budget, large bank, expensive charge recipes, no valid setup, each combat style.
- [ ] Capture cold and warm wall time, p50/p95/p99 where sample size adequate, CPU/allocations/heap/GC, state counts, cache metrics, cancellation, EDT latency. Record hardware/JDK/heap, revision, repetitions and warmup. Use JFR offline if appropriate.
- [ ] Add no-behavior-change instrumentation behind dev harness; keep production overhead low.
Acceptance: baseline results reproducible and hot spots identified; 177 historical tests remain passing or actual current count recorded. Do not compare different workloads as if identical. Checkpoint baseline.

## P1 — Immediate Worn path and honest results (P0)

- [ ] Extract Worn evaluator from OtherStylePanel and verify melee path similarly. No Owned/Budget search required to show Worn. Actual relevant worn bonuses applied or explicit omitted-effect/slot warning; separate hypothetical ammo/boosts from observed. Unrelated off-style item excluded from recommendations, not silently assumed neutral if actually affects worn setup.
- [ ] Distinct result confidence (model coverage versus search exactness) and statuses. Show immediate feasible result; asynchronously schedule authorized comparison work, cancellable and generation-safe. Do not change client state. Retain existing slot UI and glow.
- [ ] Tests: no global search invoked for Worn, partial unsupported gear, actual vs hypothetical dart/spell, wrong ammo, stale snapshot, no legal weapon, error display, account transition.
Acceptance: parity for fully modeled Worn, honest partial estimates, EDT remains responsive; benchmark target p95 <50 ms calculation, separately measure UI.

## P2 — Unified indexed catalog (P0; compatible with P1)

- [ ] Define ItemDef schema, provenance/effect coverage, weapon profile, actual vs canonical ID, state/requirement/recipe/compatibility IDs and runtime adapter. Keep Java 11, checksummed source generators, clear licensing.
- [ ] Compile indexes by slot/style/profile; precompute compatible projectiles and static requirements/masks; parse names and set membership once. Add schema validation, deterministic regeneration, manifest parity.
- [ ] Migrate ordinary stat-only groups first; leave special mechanics behind tested adapters until migrated. Keep actual IDs and price/ownership distinct. Include relevant hybrid gear; exclude negative-only off-style candidate expansion.
- [ ] Tests: duplicate IDs/alias cycle, variant stat/requirement conflicts, invalid compatibility, actual distinct price and ownership, same catalog recognition and legal candidate sets for baseline; relevant skill filter; no data source/license changes.
Acceptance: parity baseline and deterministic generated outputs. Measure loading/index memory and eligibility speed.

## P3 — Shared accessory frontiers (P1/P2)

- [ ] Instrument R/M repeated accessory searches. Extract exact accessory enumeration as pure function.
- [ ] Define explicit AccessoryContextKey and signature contract. Test ordinary same-context reuse and incompatible cases (two-hand, atlatl Strength, crystal/Barrows/void, elemental tome/god cape, shared materials, upkeep and ammo restrictions).
- [ ] Share immutable frontier across compatible weapons within query first, then cache across queries after P6 key tests. Preserve per-weapon/slot inspection and actual ID witnesses. Budget envelope semantics explicit.
- [ ] Tests: cached/uncached and legacy/exhaustive parity per class; material conservation; incompatible context never shares; same contexts hit; relevant special cases preserved; deterministic ties.
Acceptance: fewer frontier constructions/scoring calls and material speed improvement on same workload without correctness regressions; record before/after.

## P4 — Exact dominance and bounded search (P3)

- [ ] Pre-prune per-slot ordinary choices with explicit dominance and effect/resource signature. Keep inspection list unchanged. Improve R/M pruneGrouped using verified efficient algorithm (Fenwick for additive cost/accuracy/damage, other groups conservative).
- [ ] Add exact global and per-family cost/rate frontier handling; tie behavior explicit. Validate equivalent weapon/stance pruning without losing family inspection.
- [ ] Prototype upper bounds only for provably safe groups; seed feasible incumbent and prune by safe bound. Unknown/nonmonotone effect groups remain unpruned. Do not raise score cap as solution.
- [ ] Tests: deterministic exhaustive small-domain comparisons across seeded levels/gear/budget; no illegal result; equal stats different upkeep/requirements, set-dependent dominated pieces, shared resource routes, zero-cost credits vs unknown; upper-bound never below attainable XP; exact frontier and per-family parity.
Acceptance: evidence of fewer expansions/score calls, exactness, bounded memory; explicit incomplete status if cap reached.

## P5 — Allocation-light scoring (P2/P3/P4)

- [ ] Profile after algorithm changes; prioritize largest remaining allocations. Introduce primitive aggregate states and reusable worker-local buffers, parent/witness reconstruction; avoid repeated EnumMap/strings/streams in hot loops.
- [ ] Precompute typed effect IDs, compatibility, legal speed and stat tables; move common pure roll math to compact evaluator without changing rounding. Keep legacy scorer adapter for cross-check. Only migrate special handlers with reference fixtures.
- [ ] Tests: same exact per-hit damage/accuracy/attack ticks/XP/cost output; no buffer cross-contamination, overflow, alias ownership confusion, numerical drift; exhaustive optimizer parity.
Acceptance: benchmark CPU/heap allocations/GC before and after; no memory retention regression. Roll back individual optimization if parity fails.

## P6 — Semantic caches and incremental UI (P1/P3/P4)

- [ ] Build immutable catalog/snapshot/context/query keys and bounded completed-frontier/result cache; conservative invalidation first. Add same-key request coalescing and generation-aware cancellation.
- [ ] Cache global cost/rate frontier over declared budget envelope; floor lookup for slider within envelope, rebuild/extend when outside. Separate per-family/slot, goal/progression and economic objectives.
- [ ] Distinguish XP-only change, target goal, combat level, inventory quantities, price, charge, prayer, unlocks, actual vs assumed, mode and engine revision. Capture client state correctly, immutable view publication on EDT.
- [ ] Test all key fields mutated individually, equality vs collision, eviction, logout/character isolation, price refresh, material change, old generation completion, cancellation, warm/cold parity, slider burst and no stale/partial cache.
Acceptance: cached budget p95 <50 ms proposed; ordinary changes avoid redundant enumeration, no stale results; memory cap validated.

## P7 — Controlled parallelism (only if P0–P6 profile justifies)

- [ ] Benchmark sequential against small bounded dedicated pool on representative lower-core and high-core hardware. Independent context groups, immutable caches, worker-local scratch, deterministic merge. Avoid common-pool/nested tasks; bounded queue.
- [ ] Test cancellation, shutdown, exception isolation, generation races, repeatability, account switch, cache concurrency and memory footprint.
Acceptance: meaningful end-to-end improvement without degrading game/EDT, heap or CPU budget. If not, keep single worker; parallelism is optional.

## P8 — Full functional coverage and verification (after scaling gate; verification ongoing)

- [ ] Reconcile audit of 5,100 source IDs: local baseline 1,970 recognized, 658 functional evidence, 2,144 effects/cosmetic review, 328 excluded states/modes. Verify all applicable skills/effects for recognized IDs and all exclusions. No arbitrary cap or popularity filter.
- [ ] Import ordinary reviewed families in bulk; group poison/cosmetic/state aliases only when equivalent, maintain actual IDs, prices and legal requirements. Verify weapons, ammo/fuel, charge/degradation, special effects and unlocks separately. Review no-direct-stat entries for passive/sustain relevance; exclude only when documented.
- [ ] Expand independent reference vectors for Melee/Ranged/Magic, boosted and stance sharing, cast XP and non-XP damage, ammo and spell compatibility, requirements, effect order/rounding, charge and recipes. Use pinned data, source citations, no assumed mechanics. Keep deferred live checks for unavailable items.
- [ ] Explicitly address partial Barbarian Smithing detection, Mage Arena unlocks, quiver secondary ammo/recovery, salamander Scorch/fuel, passive and degradation exceptions, ranged defensive/magic defensive casting XP and prayer sustain. Verify actual current source; these are audit leads, not confirmed bugs.
Acceptance: per-ID per-applicable-style disposition and evidence; no hidden relevant omissions; relevant-skill candidate tests, independent numeric fixtures, known unknowns. Catalog count is not completeness metric. Run scaling harness after each large import.

## P9 — Complete training economics (P8 verified relevant mechanics)

- [ ] Shared typed resource/recipe ledger with actual quantities, acquisition capital, initial charges, hourly consumption, prayer, repairs, runes/ammo, owned credit, resale and GE fee assumptions. Distinguish unknown/free, cost per XP and cost per hour saved; cost range and timestamp.
- [ ] Max XP, best value, lowest running cost, maximum AFK profiles with explicit objective and constraints. Pareto frontier preserves appropriate dimensions; no arbitrary weights hidden. AFK considers interruption/sustain, no game automation.
Acceptance: exact quantity/price/budget tests, example comparisons and manual available-gear supply checks. No fictitious zero prices.

## P10 — Level-aware progression and UX (P9)

- [ ] Segment XP remaining by level/unlock and max-hit breakpoints; use exact level-specific rates, duration and supply costs; compare keep/buy/resell routes and avoid redundant upgrades. Current vs future gear explicitly separate.
- [ ] User-selected target and goal, useful milestone recommendations, simple default Worn/Owned/Budget, compact gear comparison, optional Advanced assumptions. Color-independent labels, keyboard navigation, narrow sidebar testing, real vs hypothetical and confidence. Preserve existing layout where useful.
Acceptance: level threshold/rounding tests, route legality and resource conservation, known target time/cost comparisons, user-started observed XP measurements, manual QA.

## P11 — Release readiness (all required gates)

- [ ] All regression and reference tests pass, current coverage and limits documented, benchmark matrix recorded, measured target tradeoffs approved, no hidden unverified effects, no crashes/EDT freeze or stale results.
- [ ] Manual tests with available gear only; no purchases just to test. Validate actual bank read, prices, charge/requirements and UI. Preserve privacy, read-only policy, no native code/external processes/runtime service or new unreviewed dependency.
- [ ] Check applicable current RuneLite rules and licensing independently before submission. Existing BSD code attribution and Wiki-derived data notices stay intact; unresolved distribution rights review is a blocker, not presumed approval. Keep initial melee submission separate. Version/release only with maintainer approval.
Acceptance: documented review checklist signed off; explicit authorization before public code merge/release/Hub action.

## P12 — Later locations

Only after Gemstone Crab foundation mature: Sand/Rock/Ammonite Crabs, Sulphur Nagua, Scurrius, Nightmare Zone. Verify per-target XP, access, damage/flat armour, specials, rewards, supplies, downtime and attention. Keep name/identity unless approved scope change.

## Benchmark matrix and sign-off template

For each checkpoint record commit, data revision, test fixture, hardware/OS/JDK/heap, warmup/runs, p50/p95/p99 (where sample supports it), wall/CPU, peak and retained memory, allocations/GC, expansions/frontier/scoring counts, cache metrics, cancellation, exactness comparisons and known limitations. Cold and warm results separate. Use deterministic fixture IDs; no private user data in logs. Proposed p95 goals from overview, define workload and tolerance before gate. Timing CI not fragile; correctness gates deterministic, performance regression tracked on controlled machine.

| Scenario | Key assertion | Proposed target |
|---|---|---|
| Worn actual/hypothetical | no global search; correct warning | <50 ms |
| Locked slot swap | exact relevant alternatives | <100 ms |
| Warm budget slider | floor lookup on valid frontier | <50 ms |
| Owned typical | legal optimum, account isolation | <250 ms |
| Budget typical | exact complete frontier under cap | <1 s |
| Full catalog | exact or explicitly provisional if incomplete | <5 s |
| Rapid changes/cancel | no stale publish; responsive | <100 ms cancellation proposal |
| High-memory stress | bounded cache/heap, no unbounded queue | establish baseline budget |
| Expanded catalog | same correctness and acceptable scale | compare same fixture and larger sizes |

Every PR/commit report: purpose, files, baseline, exactness evidence, tests and counts, benchmark before/after, measured limitations, risk/rollback, next dependency. No green checkbox unless corresponding evidence exists. Stop and report unresolved licensing, access, benchmark failure, formula uncertainty or user-authorized manual testing rather than silently inventing results.

# v1.6 — High-Performance XP Optimization Engine

**Design baseline:** December 24, 2026 • local develop v1.5.23-dev (2437ed1), planning review (1788e04).  
**Status:** proposed engineering initiative, not a released feature or completed benchmark.

## Start here

- [Engineering specification](ENGINEERING-SPEC.md): architecture, precise contracts, algorithms, memory, cache, concurrency, UI, accuracy and migration.
- [Implementation backlog](IMPLEMENTATION-BACKLOG.md): dependency-ordered work packages, acceptance gates, tests, benchmarks, rollback and release boundaries.
- [ChatGPT Work handoff](WORK-HANDOFF.md): copy-ready kickoff prompt, review and reporting conventions, environment checks.

Public main currently contains the separate submitted melee release. The reviewed v1.5.23 code is in a local development checkout, not in this planning branch. Obtain authorized access to that checkout or an explicitly approved development-source branch before implementing. Do not assume public main contains the newer Ranged/Magic engine; do not upload unreviewed source, overwrite main, change the Hub submission, publish a release or distribute unresolved licensed data merely to make the development plan accessible.

## Product objective

Given a player's actual levels, owned gear, unlocks, budget and chosen skill, promptly identify the fastest legal XP training setup and explain useful alternatives. XP, not DPS, is the measure: casting XP, stance allocation, XP-bearing direct damage, non-XP effects, target multipliers, uptime and resource costs are distinct. Every functional item relevant to its training style must be supported regardless of popularity. Unrelated bronze armour does not enter Ranged/Magic recommendations; genuine hybrids (atlatl Strength gear), passive/set effects and sustain can be relevant. Preserve individual item identity and pricing even when mechanics are shared. No numerical item quota.

Java-only, self-contained, read-only RuneLite plugin. No game input, automated purchases or equipment changes, native runtime, external optimizer, telemetry or direct network requests. Preserve existing licensing and credits, user privacy and the release freeze. Rust is optional development-only tooling, not a runtime dependency; profile Java first.

## Baseline (local development, not public-release claims)

| Metric | Value |
|---|---:|
| Source IDs | 5,100 |
| Catalogued IDs | 1,970 |
| Unmodeled functional evidence | 658 |
| Effects/cosmetic review | 2,144 |
| Excluded unusable states | 195 |
| Excluded incompatible modes | 133 |
| Melee / Ranged / Magic (overlapping) | 1,146 / 851 / 613 |
| Automated tests | 177 passing, 27 suites |
| Java source / test lines | 10,982 / 2,995 |
| Built JAR | ~426 KiB |
| Melee synthetic budget test | 3.125 s, 1,050 simulated quotes |
| Ranged/Magic full catalog test | 91.682 s |

These are previous test results on the development machine, not comparable workloads, not UI latency, and not a final equipment completion percentage. Recognized gear is not necessarily fully modeled or independently verified. Record current results again before changing code.

## Proposed order

1. Measure and stabilize; isolate Worn from expensive global search.
2. Unify indexed data and reuse exact accessory frontiers.
3. Add safe dominance/bounds and efficient numerical evaluation.
4. Cache/invalidate incrementally; optional bounded parallelism only if measured.
5. Complete relevant-skill equipment/effect coverage and independent verification.
6. Extend economics, level-aware routes, recommendation profiles and UX.
7. Release only after manual QA, applicable policy and data-rights clearance.
8. Other training locations only after Gemstone Crab is mature.

Performance targets are hypotheses: Worn p95 <50 ms, individual comparison <100 ms, cached budget adjustment <50 ms, Owned <250 ms, typical Budget <1 s, complex full search <5 s on agreed reference hardware. No guarantee of these targets until measured.


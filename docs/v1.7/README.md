# v1.7 — engine maintainability, performance and accuracy

Started December 25, 2026. User moved Plugin Hub PR #23031 out of
draft; verified open, ready for review, mergeable, unmerged. Official
Hub build for fbc94bf succeeded; human review, live QA and data
distribution clearance remain outstanding. Submitted source
2edb958b297ae87783b07520fa6be4ac2330ae00 is frozen. Main homepage only
updated at cfce697a7ecad468fd0f18e0e63b363769da9c56. At kickoff, no new development source had been published. Local dev/v1.7-engine starts at
9c4baf3 (v1.6 release ledger), scorer baseline 3f9cd64. Keep v1.6
support/fixes separate and obtain approval for manifest changes.

## Audit and priority order

| Component at baseline | Lines | Problem / boundary |
|---|---:|---|
| TrainingPanel | 1408 | UI, state and asynchronous orchestration mixed |
| ProgressionSearch | 856 | Multi-stage state, inventory settlement and enumeration intertwined |
| OtherStyleOptimizer | 850 | Catalog types, acquisition, mechanics, score and frontier |
| OtherStylePanel | 723 | Repeated UI and query lifecycle responsibilities |
| EconomicSearch | 657 | Shared effects plus cost/sustain bounds and prefix traversal |
| CombatTrainingLabPlugin | 540 | Snapshot collection, requirements, quotes and publication |

These are source line counts, not performance or quality metrics.
Do not split by size alone. Prefer a well-defined single owner for
policy, no duplicate implementations, no behavior changes during
moves. Shared computation must remain allocation-conscious Java 11.
Avoid generalized mega-search abstraction: objectives, state identity,
caps and exactness proofs differ between XP, economics, AFK and routes.

### P1 — Consolidation

- First package: move R/M acquisition and candidate policy to
  StyleAcquisition and StyleCandidates. Migrate callers/tests to the
  new owners, no forwarding duplicates. Preserve legacy quote
  sentinel conventions and ordering. Shared-material and progression
  settlement policies deliberately remain separate.
- Implemented P1.2: separate combat/cast definitions and fixed-kit scoring
  from XP traversal. Preserve equip rules and compact-bound assumptions.
- Implemented fixed charge recipe facts shared by starter, recurring,
  prepaid and progression accounting.
- P1.3 implemented common Crystal/Treads crafting facts and seven sidebar worker lifecycles.
- Review remaining duplication of recipe ingredients across CraftingLedger,
  StarterCharges and ProgressionAcquisition; one source of reviewed
  recipe facts, different accounting semantics retained.
- Extract shared UI result/session state and snapshot adapters from
  TrainingPanel/OtherStylePanel; maintain exact cancellation and
  character isolation.
- P1.4 implemented progression settlement, inventory transition, retained
  route and shared work-budget boundaries with exhaustive output parity.

### P2 — Performance

P2.2 implemented an exact Magic winner search; unlimited all-spell Magic now
completes. P2.3 moved that search into a shared engine and applied it to
melee. P2.4 added Ranged and retired the exhaustive searches to the tests.

Re-profile after P1; preserve current guard thresholds until evidence
supports change. Main remaining bottleneck is unrestricted Magic
economic search: all spells 10m still beyond 1m production work cap;
unlimited all-spell diagnostic beyond 5m. Prior fixed-spell and Ranged
improvements must not regress. Measure same fixture, work visits,
score counts, objective witnesses, allocations and wall times. No
parallelism before evidence of a stable gain, bounded work and client
resource isolation. No native/Rust runtime.

### P3 — Accuracy and coverage

Carry forward full P8 evidence and open gates (180 functional cases,
2120 other review, 14991 explicit dispositions, 14 mechanics). Prioritize
meaningful legal equipment and documented mechanic fixes; no invented
reference/quest/charge evidence. Distinguish direct XP from other damage.
User-controlled live samples only, no test gear purchases or game inputs.

### P4 — Progression and economics

Expand exact inventory and shared-material settlement; avoid forced
sales, duplicate credit and loss of economically relevant gear identity.
Keep fastest-only and full route contracts distinct.

### P5 — Locations (later)

Prepare target-specific pure calculation contexts, starting with
other crabs. Review XP multipliers, attack/defence and applicable
equipment effects before enabling. No boss cues, input automation,
simulation of restricted encounters or unreviewed expansion.

## Acceptance for each package

Full clean regression build, Python audits and existing independent
reference assertions. Compare 135 guarded full XP witnesses; compare
economic scaling/AFK/route completion, work counts and objective
results with previous evidence. New unit and exhaustive tests for
changed policies. Record performance without claiming gains from
noise. Preserve licenses, original source and existing PR. User
must verify in-game behavior; headless tests are not live QA.

See WORK-LEDGER.md for checkpoints, blockers and rollback.

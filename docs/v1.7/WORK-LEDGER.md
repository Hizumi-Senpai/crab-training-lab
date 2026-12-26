# v1.7 engineering ledger

Base 9c4baf3 (implementation 3f9cd64); public submitted 2edb958.
Existing PR now ready for review; official build succeeded. Homepage
documentation only updated at cfce697a. Keep public source frozen.

## P1.1 — acquisition and candidate policy extraction

Moved 19 named helper methods (including overloads) from
OtherStyleOptimizer to StyleAcquisition, and the ordered eligibility/
price pool builder to StyleCandidates. All production and test callers
now use the policy owners; no duplicate forwarding implementations.
Retain recipe/state identity, legacy missing quote sentinels, free
owned gear, ordinary vs quest ammo, charged-state and positive-price
supply policy, shared ledger, candidate order and mutation isolation.
OtherStyleOptimizer shrank 850 -> 724 lines (14.8%); new modules
124 and 45 lines. This is responsibility separation, not a net
line-count reduction. No combat math, catalog, cap, recipe, or
progression semantics changed. Local versions now 1.7.0-dev.
Initial extraction script asserted 20 method names instead of 19
and exited before writing; corrected count and reran. Focused tests
then clean rebuild pass.

Full 459 Java tests / 85 suites, zero failures/errors/skips; seven
Python audit tests. Two new tests cover candidate ownership, quote,
ammo, ordering and isolated mutable pools. All 135 XP witnesses,
18 economic scaling and 24 ready-bank AFK/route rows match previous
checkpoint (except timings). Guarded full cold pair 2.183s vs
previous 2.251s; warm 1.584/1.567s vs prior 1.540s. Warm allocations
3.058/3.049GB vs 3.027GB cumulative; small sampled regressions
(~1.8–2.8% warm time, ~0.7–1.0% allocation) merit rechecking before
performance work, not evidence of speed improvement. No live QA.
Logs v17-acquisition-{focused,build,xp,scaling,bank}. No new
mechanical verification, P8 gates unchanged.

Next: isolate cast definitions/scoring and frontier traversal;
consolidate shared recipe facts without conflating accounting policies.
Then profile unrestricted Magic. Rollback 9c4baf3; submitted source and
manifest untouched; only public README changed.

## P1.2 — spell/scoring boundaries and fixed charge recipes

Rollback 374cb08. Extracted Spell (88 lines) and StyleScoring
(73 lines) from OtherStyleOptimizer (724 -> 589 lines; original
850 at v1.7 kickoff). Enum order, selector/attack legality,
fixed-kit score, resource accounting and selected-skill XP
semantics preserved. Migrated all callers; no parallel scoring
implementation. Remaining item/catalog types, effects, bounds
and traversal still share the optimizer; further separation
should be based on specific ownership and profiling evidence.

ChargeRecipes owns ten reviewed fixed per-use ingredient patterns.
StarterCharges, ProgressionAcquisition, PrepaidCharges and
TrainingResources reuse these immutable facts; explicit activation
and recurring/prepaid scope still differ. Preserve ether deposit,
trident GP, exact resource emission order, pipe pool identity and
Ayak alternatives; no new supported IDs or assumed charge state.
Fractional recipes and alternate settlements remain in their
existing owners. Remaining duplicate crystal and Treads crafting
facts are candidates for the next package, not yet consolidated.

Focused scoring/reference and charge/settlement checks pass.
Full 461 Java tests / 86 suites, zero failures/errors/skips,
seven Python audit tests. Two additional tests cover immutable
recipes, distinct accounting scope and exact ordered emission.
135 XP witnesses, 18 economic scaling and 24 ready-bank AFK/route
rows exactly match previous checkpoint excluding timings.
Same headless guarded full fixture: cold pair 2.188s (prior
2.183s); warm 1.550/1.510s (prior 1.584/1.567s).
Warm cumulative allocations 2.974/2.965GB vs 3.057/3.049GB.
Small sampled improvement; peak pool sums varied, not total heap
or proof of a live FPS gain. No scorer, catalog, cap or price
semantics changed. Logs v17-scoring-{focused,build,xp,scaling,bank}
and v17-charge-facts-focused. No fresh external mechanics evidence
or live client QA; full P8 and release licensing gates unchanged.

Next: common crystal/Treads crafting definitions, separate
UI/session orchestration and progression transitions, then
profile unrestricted Magic. No public push or submission changes.

## P1.3 — shared crafting facts and search-worker lifecycle

Rollback 2f46d39. CraftingFacts centralizes crystal seed quantities,
tiers, base shard requirements and NPC fees for Bowfa/armour;
Treads state masks, components, shared tear quantities and assembly
requirements; glove tear quantity and skill gate. Three accounting
owners use the same facts. Preserve existing missing-quote conventions,
legacy prorated exchange vs physical stock settlement, exact inactive
reactivation, distinct retained-state consumption and corruption rules.
No new recipe or mechanical verification. SearchWorkerSlot owns the
seven existing sidebar task references. Detach before cancel, accept
completion only from the current task, protect partial Worn publication.
No additional threads or pools; existing debounce, cache and scope
semantics retained. Initial cancellation test assumed callbacks for
never-started SwingWorkers; revised test waits for worker start outside
EDT and separately verifies immediate cancellation without callback.
Five new tests: crystal/treads quote parity and three worker lifecycle
cases. Focused and full build passed: 466 Java tests, 88 suites, seven
Python audits. All 135 XP, 18 economic and 24 AFK/route witness rows
identical to prior checkpoint except timing. Guarded full cold pair
2.217s, warm 1.553/1.547s vs previous 2.188s, 1.550/1.510s;
warm cumulative allocation 3.052/3.030GB vs 2.974/2.965GB.
Small sampled regression; re-profile before optimization, no claim
of speed increase. Worn R/M p95 .154/.135ms; EDT including creation
p95 10.802ms; cached lookup p95 .161/.056ms; four sampled cancellation
stop latencies .044–.071ms. Headless only, not live FPS/heap proof.
Logs v17-crafting-worker-{focused,new-tests,build,xp,scaling,bank,worn,cache}.
Next: progression inventory transitions and targeted Magic profile.
Further UI separation should focus on actual snapshot/result state,
not more abstractions for their own sake. No public source, PR or
license changes; live QA and P8 outstanding.

## P1.4 — progression settlement, inventory and route boundaries

Rollback 9632264. ProgressionSearch 856 -> 397 lines. New owners:
ProgressionSettlement (319), ProgressionInventory (235),
ProgressionFrontier (66), ProgressionStage (36), ProgressionWork (27).
Total lines rise from 856 to 1080; this is responsibility separation,
not a size reduction. Internal methods that passed 13-16 arguments now
take a stage and a settled outcome. No recipe, price, charge, dominance,
cap, ordering or public search contract changed. The two former resale
block-skip implementations are one; the single-item rule still requires
the block's own digit to be unset, so visit counts are unchanged.

Evidence: a randomized dump of status, visits, flags, limit reason,
ordered routes and every step field was captured from 9632264 and
compared byte for byte. 18,000 searches (full, uncompressed and
fastest-only; two generators, the second with equal-value unused bank
gear), about 2.0m route steps, covering prepaid charges, seed exchange,
Eye refills, component recipes, resale and limits: identical. A planted
charge-refill defect was detected by the same comparison. Eight new
direct tests (ProgressionComponentsTest): 474 Java tests / 89 suites and
149 deterministic benchmark rows match. Route fixture timings are within
noise; no speed claim.

Environment: this checkpoint was validated headless outside Bazzite,
JDK 21 with --release 11, using minimal stand-ins for RuneLite client/UI
types. CombatTrainingLabPlugin itself was not compiled there and is
unchanged. The Gradle build, CI and live QA remain authoritative.

## P2.1 — economic search hot path

Profiled economic-magic-capacity. At v1.6 sources, suppliesRune rebuilt
family-name strings for every cost check (~30% of sampled allocation),
item requirement maps were re-iterated for the same Levels (~14%), and
EconomicFrontier walked nested TreeMap views. Changes: per-item cached
rune mask and last-Levels eligibility answer; EconomicFrontier uses
sorted primitive capital bands, same dominance, unknown-cost separation
and insertion-order ties. No bound, cap, traversal or scorer change.

Same headless host, third run, before -> after (ms), visits unchanged:
fixed spell 20m 6444 -> 3907; fixed spell unlimited 11677 -> 6248; all
spells 10m 5358 -> 3918; fixed ammo unlimited 2051 -> 1061; all ammo 10m
4390 -> 3322. 183 capacity/budget/attack/XP rows, including objective
hashes and visits, identical; all 149 baseline rows match. Ordinary
guarded-full Magic timing was too noisy to claim a change; its warm
allocation fell about 5%. Compare again on Bazzite before relying on times.

Still open: all-spell unlimited Magic stops at 5m visits, and faster
visits do not raise the production 100k/1m limits. The sidebar displays
four winners, but the search retains a four-axis frontier (6,293 options
in the fixed-spell unlimited fixture). A prototype on v1.6 sources that
searched maximum XP alone, dropping prayer and repair axes, used 47,766
rather than 1,725,239 visits there with the same XP and cost, and
completed 33 of 36 test scenarios against 24. It is not implemented here:
each displayed objective needs its own projection, bounds and tie proof
(the frontier implicitly breaks equal XP/cost ties by lower upkeep).

## P2.2 — exact Magic winner search

Rollback c8d6147. The sidebar shows four winners but Magic built the full
four-axis frontier. MagicWinnerSearch solves each displayed goal directly
(see ARCHITECTURE). WholeKitWinners selects it for Magic and keeps
EconomicSearch for Ranged and as the fallback. EconomicSearch, its limits
and its API are unchanged. Winner search has its own work unit and limits
(1m normal, 10m extended, 65,536 live kits); the largest measured fixture
used about 331k.

An independent review of the prototype found that an uncharged god-spell
case could rank a Charge cape without its rune cost, giving 870,942.857
instead of 864,000 GP/hr. Reproduced, fixed and kept as a regression.
The rewrite also draws effect representatives only from the player's own
eligible items, breaks equal XP and prayer ties by running cost, and
rescores each winner. That rescoring exposed one tie-pass defect during
development, before release.

Headless, warm, all four winners versus EconomicSearch: fixed spell
unlimited about 6.6 s before; all spells 10m about 3.9 s before, 0.36 s
after; all spells unlimited previously stopped at every limit, 0.33 s after.
Reference values for that last fixture come from EconomicSearch run
without production limits: 78,147,148 visits, same four XP and capital
values.

Verification against EconomicSearch: 8,000 winner comparisons with
compression disabled (4,586 had no eligible winner in either), plus 1,644
with it enabled, including Void, Ahrim, Charge, shared tears, budgets,
low levels and missing quotes: no difference. MagicWinnerModelTest checks
every Magic catalog item against the scorer. Eleven planted defects, one
per effect or accounting rule, are each detected by the new tests.
487 Java tests / 92 suites; 149 benchmark rows unchanged.

This proves agreement with the project's scorer, not with live play.
Equal XP and capital can still select different equal gear than the
frontier would. Ranged and melee are unchanged. Live QA outstanding.

## P2.3 — shared winner engine and exact melee winner search

Rollback 5f56af5. WinnerSearch now owns the style-neutral search from
P2.2; MagicWinnerSearch keeps only its projection. New MeleeWinnerSearch
supplies melee attacks. WholeKitWinners selects both, and falls back to
MeleeEconomicSearch or EconomicSearch if a winner fails full rescoring.
Reference searches, their limits and Ranged behavior are unchanged.

Baseline with real catalog entries and invented bonuses/quotes: every
budgeted melee comparison tried stopped at the 100k production limit and
again at 3m. The new search completed 150 full-shop cases, median about
0.11 s and worst 3.5 s headless, at most 1.39m of its 3m work limit.

Defects found and fixed during development: rounding noise around 1e-12
GP could choose an equal-cost style with a third of the XP (also possible
in P2.2); and the running-cost bound credited the most prayer and a
restore boost even when both needed one slot, which was exact but left
large shops with 12+ drain prayers unfinished. Both have regressions.

Evidence: melee 5,600 winner comparisons with the uncompressed reference
and Magic 16,000, no difference. Full-shop XP winners also equal
BudgetOptimizer's independent XP frontier. MeleeWinnerModelTest checks
every melee catalog name against CrabOptimizer.score. Twelve planted melee
defects are each detected. 497 Java tests / 94 suites; 149 benchmark
rows unchanged.

Fixture melee bonuses are invented because RuneLite supplies real ones at
runtime, so timings with real gear still need checking in the client.
Agreement is with the project's scorer, not live play. Next: Ranged.

## P2.4 — review size, Ranged winner search and source reduction

Rollback 9c954aa. The Hub bot reported 256k tokens for v1.6.0; automatic
review stops at 200k. v1.7 had grown to about 273k. It is now about 187k to
194k by five different estimates, all scaled to the bot's 256k. The Hub's own
count for v1.7 is unknown until it runs. scripts/test_review_size.py fails if
the estimate passes 196k.

Removed or moved, with no sidebar feature dropped:
- com.bestdps holds only Gemstone Crab rules. The full calculator is in the
  test sources; CrabCalculatorParityTest needs exact equality for every
  catalog weapon.
- New RangedWinnerSearch. All three styles use WinnerSearch, so the
  exhaustive economic searches moved to the tests. There is no longer a
  production fallback: a winner that fails its final check is reported as
  unfinished.
- CrabOptimizer.rank uses BudgetOptimizer. The previous implementation is
  OwnedReference in the tests; same XP and as many pieces for 3,171 weapons.
- Hand-reviewed gear rows, combat styles, ammunition compatibility, item
  lists and longer sidebar text are data files.
- Test-only overloads moved to *Calls classes. Unused guides for other crabs
  were removed.

Evidence: Ranged 8,000 random banks and shops against the uncompressed
reference, 20,970 winners, no difference; every Ranged and Magic item against
the scorer; planted defects detected, after adding two missing test cases.
Unlimited Ranged finishes in about 1 s headless; it used to stop at its work
limit. 1,500 random progression cases give byte-identical routes to 9c954aa.
Fifteen painted sidebar states are pixel-identical to 9c954aa except the
Ranged comparison, which now shows winners. 505 Java tests / 97 suites; 149
benchmark rows unchanged. Live QA outstanding. Submitted v1.6.0 untouched.

## P2.5 — budgets ready before they are asked for

Rollback dcb4e78. Live report: Magic and Ranged budgets were instant only
after the slider had already passed them, and melee always searched again.

- Melee keeps every cost step like the other styles. Same kits as the previous
  search (now BudgetReference in the tests), about 2.5 times faster on
  unlimited invented shops, and no "search too large" for shops that used to
  stop.
- ResultCache is shared by all styles; Preload fills it. A first version kept
  whole scored kits: 13-24 MB per melee search, and the cache pushed out and
  reloaded results forever. Steps now hold references only (2-3 MB), and a
  query is never started twice for the same inputs. PreloadTest covers both.
- Spare runes and potion doses used to count as changed inputs, restarting the
  search after every cast.
- Potion, prayer and Strength potion ticks are kept per style.

Evidence: 800 random melee comparisons (about 90,000 kits) identical at five
budgets each; five of six planted mistakes detected, the sixth only picks
between kits equal in cost and stats. Simulated session with 1,100 melee and
all style quotes, two slow cores, 512-768 MB heap: selected style ready in
1-2 s, all styles in about 22 s, then every slider, style and quest change in
under 45 ms; 22 MB heap after collection. 513 Java tests / 99 suites; 149
benchmark rows unchanged. Estimated review size 195.9k, just under the guard.
Bonuses and prices are invented, so live timings and in-game behaviour still
need checking. Submitted v1.6.0 untouched.

## 2.0.0-dev: new look, part 1

v1.7.0 (`16e3477`) is submitted and frozen on release/v1.7.0-draft; this branch
goes on as 2.0.0-dev.

- One Dashboard for all styles replaces the two copies of rate labels, view
  buttons and budget controls.
- The budget and the view now follow the user from style to style.
- No scoring or search code changed.

Evidence: 518 Java tests / 100 suites, 149 benchmark rows unchanged, sidebar
painted and looked at for every style and Defence method. The paint tool uses a
stand-in dark theme and no item icons, so the real client still needs a look.

## 2.0.0-dev: pinned gear

- "Use" on a slot card pins an item for its style; unowned reward capes can be
  pinned too. Gain and cost tiles cover purchases only, so both leave pins out.
- Both slot lists share one card. Removed: a slot list that was never visible
  and the text copy of a previewed kit, which the gear grid already shows.

Evidence: 120 random melee and 60 random Ranged/Magic shops with one or two pins
match an enumeration of every legal kit; planted mistakes in each of the five
places that force a slot are detected. Pins survive a world hop, and an
impossible pin is explained. 525 Java tests / 101 suites, 149 benchmark rows
unchanged, estimated review size 195.8k. Not checked in the real client yet.

## 2.0.0-dev: code pass

- Pins saved in config key pinsV1 (item ids only; unknown entries are ignored).
- Melee slider step 23 ms -> 12 ms median on the slow test machine with 1,360
  quotes: one draw per step, and shop comparisons are reused.
- AFK and Progression share KitWalk; icons, supply costs and unlock names share
  one helper each. Review size 196.9k -> 194.3k.

Evidence: results and work counts of all 149 benchmark rows unchanged.
Per-tick savings are by design and not measured in the real client.

## 2.0.0 release candidate

Home page rewritten for the new look with a real screenshot from the
maintainer. Frozen on release/v2.0.0-draft, which replaces the unpublished
v1.7.0 in the Plugin Hub submission. See docs/V2.0.0.md.

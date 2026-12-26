# Architecture and development decisions

1. Java 11 target is required by RuneLite; use JDK 21 locally. Rust, native libraries, HTTP services and AI inference are deliberately excluded from the shipped plugin.
2. Keep core math pure Java and independent of the client. RuneLite reads player stats on its event/client thread; Swing displays snapshots on the EDT. Avoid per-tick work beyond cheap changed-value checks.
3. Keep the initial implementation small; no arbitrary network or filesystem access, no external runtime dependencies, no input injection, no game action automation. All guides are advisory. No boss-mechanics cues, prayer recommendations or action timing.
4. Build distinct combat progression functionality rather than duplicating Loadout Lab or Leveling Helper. Evaluate reusable BSD-licensed code only when needed, preserve all attribution and review data licenses; avoid copying GPL code into a permissively licensed project. Historical Loadout Lab companion UI contract is retired; verify any currently supported public integration before relying on it.
5. Bazzite is the development workstation (Git, JDK, Gradle, IDE, local unit tests). Unraid can later host a source backup or CI runner if desired; no new server services now. GitHub can later host a public release and CI after permission. Keep game account snapshots and credentials out of repositories and backups.
6. ChatGPT for implementation/review; local Hermes/RTX 5090 optionally for independent review, writing and offline research on sanitized source. No GPU required for builds or runtime. Use local tools for reproducible validation, not AI-generated estimates as game facts.
7. Journal each milestone in docs/devlog, update ROADMAP and CHANGELOG, record decisions and test output. Logs are project documents, not runtime player telemetry. Store generated build logs under ignored logs/.
8. Version source and tests together. Use small reviewable commits, never copy plugin JARs into the production installation. Public release is not implied by local development.

## 0.1.1 equipment layer
- GearCatalog is a deliberately bounded allowlist using RuneLite gameval constants. RuneLite ItemManager provides offensive stats from its own existing item-stat map. No direct data-service calls from CTL. Unknown item IDs and missing stats are not invented.
- EquipmentSnapshot stores live worn/inventory IDs in memory. A visible, ready bank is scanned automatically after one settling tick and may be retained in RuneLite character/mode configuration as normalized equipment-candidate IDs and timestamp; later open-bank changes refresh it. Clear live state on transitions and load only a matching RuneScape profile. Cached ownership is potentially stale. Forget saved bank deletes the current character snapshot and suppresses saving during that bank visit. Configuration uses RuneLite sync policy; CTL adds no network service.
- CrabOptimizer enumerates one item per slot, rejects shields with two-handed weapons, applies level and legal stance checks, deduplicates equal variants, ranks by selected-skill damage/second. Shared training is opt-in. A SwingWorker runs searches off the EDT and cancels stale calculations; CTL never equips or attacks.

## 0.1.3 frontier search
For each weapon and legal stance, accumulate attack bonus and strength bonus through equipment slots. Prune dominated states within equal Moon-piece count. For the modeled normal/independent-hit/chained-hit/fang damage functions against positive-defence Gemstone Crab, increasing attack and strength cannot reduce modeled DPS; retaining the Moon count prevents loss of eventual set activation. This is XP-score exact over the supported model, not a universal BiS claim. Ties can choose different gear, and new mechanics require new state dimensions or a different algorithm. No arbitrary top-N cut.

## 0.1.4 comparison and economics
UpgradePlanner validates every worn item against supported metadata and real levels; it refuses partial-kit estimates, invalid slot combinations and unavailable eligible stances. It uses the best eligible stance for the selected skill, not the active combat style. Purchases use a single new item plus the entire scanned owned pool; rerun exact supported score search per candidate. Rank positive gains against the optimized free owned baseline, not worn gear. Missing/zero quotes and unowned requirements excluded; quotes are session-only; bank ownership can be restored from character-scoped configuration. RuneLite ItemManager getItemPrice uses its existing cache and user price-source configuration; CTL adds no HTTP client or independent price service. Read when requested explicitly or through budget/slot preview, with or without a bank snapshot. Quotes may be stale; no quote timestamp exposed by this adapter. Use gross purchase cost with no assumed resale. Purchase work runs off the Swing EDT; changes invalidate pending results. Detailed purchase lists use XP at search time; the main comparison uses current selected XP and goal, including the full gross cost of retained purchased pieces in a fixed swap.

## 0.1.5 location guidance and budget semantics
BudgetScale uses 19 growing steps from zero to 1b (50m steps until 1.7.0), with Long.MAX_VALUE as unlimited sentinel and zero for no purchases. The finite custom input remains separate and the label always displays its exact value; slider thumb rounds up to the next step (capped at 1b) so a positive custom budget never shares the Owned / Free position. The purchase planner remains single-item, not a combined shopping-cart search. TrainingMethods compares four crabs with identical modeled melee defence rolls; no claim that distinct real encounters have identical realized rates. The per-method realization fraction includes downtime, overkill and missed opportunities, independent of the gear planner uptime setting. Defaults 90/80/75/70 percent are scenario assumptions only. Training guides are static advisory text with Wiki links. Access checks use RuneLite quest state and current world membership; unknown quest states when logged out, no quest gate for Hosidius/Rellekka assuming membership. No combat tracking or automation.

## 0.1.6 scope decision
Gemstone Crab only is exposed in the current panel. TrainingMethods retains experimental other-crab models and tests, but no active location selector or runtime access check for those methods. One combat uptime assumption now drives the crab guide, gear search and purchase planner. Future locations are deferred until initial release validation.

## 0.1.7 independent verification
Official Wiki calculator stays in a separate development clone. Only test-scope numeric fixtures and our original reference harness are kept here. Frontier groups by Moon count and Inquisitor half-percent units to retain gear effects; current score monotonicity holds within equal groups. No runtime dependency added.

## 0.1.8 shared engine migration
Production scorer calls BSD Best DPS DpsCalculator via explicit-stance adapter. The old CTL damage branch is retired; Git checkpoint 506e7e4 retains it. CTL still performs its own XP-filtered dominance search and budget logic; the upstream generic DPS optimizer is not included. The shipped calculator is reduced to Gemstone Crab and checked against the full one in the test sources (docs/SHARED-ENGINE.md). Frontiers additionally retain Obsidian count. No runtime network service or upstream UI. Discovery metadata and candidate generation are separate from runtime item stats.

## 0.1.9
Pinned Wiki alias data is filtered by full numeric equivalence and safe state, then mapped to an active base while retaining actual item ID. Additional recognized skill gates are immutable entry metadata and real-level snapshot inputs. Rank caches accessory frontiers keyed by melee damage type and shield compatibility; no cross-session cache.

## 0.2.0 budget search
BudgetOptimizer uses cost/attack/strength dominance within relevant set-effect signatures, per-slot dynamic fronts and cached accessory fronts. Fenwick prefix maxima prune dominated states in O(n log n) per generated batch. Actual stance scoring remains the shared engine. Retain nondominated final XP/cost plans. Cancellable worker; explicit search caps rather than silent approximate results. See BUDGET-OPTIMIZER.md.

One unlimited budget search answers every smaller budget. BudgetOptimizer.SearchResult and StyleFrontier keep each useful cost step, overall and per weapon; ResultCache stores them under a MeleeQuery or StyleQuery holding every other input. Fronts are merged slot by slot while sorted, so beaten kits are dropped before they are built. A weapon's kits are skipped when the scorer, given slightly better bonuses, still cannot beat that weapon's best kit at the same cost. BudgetStepsTest requires the same kits as BudgetReference, which searches one budget at a time.

Preload fills ResultCache in the background while the panel is on screen: the selected style first, then the other quest-gear choice, then the other styles. It runs one search at a time at low priority, never on the client thread, and never repeats a search for unchanged inputs. A new choice interrupts it and goes first. Spare runes and unrelated items are left out of the inputs (CraftingLedger.useful, StyleQuery.counted), so casting and drinking do not restart it. The first load asks for RuneLite's cached GE prices once; it makes no network request.

## 0.3.2 future gear
Retain cached quotes for all supported tradeable states, including level/quest-locked entries. Poll modeled quest/boss locks on equipment/level/price changes and every ten ticks; cache quest completion checks per poll. Keep locked owned candidates separate. User opt-in includes them and locked quotes in budget and slot searches, never in best usable owned baseline. Real level checks remain in optimizer. Distinct future notice and lock border; display requirements and actual weapon levels. DT2 ring gate uses RuneLite named boss kill-count varps or currently worn ring evidence; quest kill varp availability needs live verification. If kill count is not confirmed, keep conservative lock; preview possible with opt-in. Ardougne diary capes support normal melee bonuses; missing metadata is not a player lock.

## 0.3.4 automatic boosts
AvailableBoosts selects strongest standard offensive melee prayers using real Prayer/Defence/Attack/Strength, membership, KR_KNIGHTWAVES_STATE == 8 and PRAYER_ZEAL_UNLOCKED > 0. Zeal 25% attack / 28% strength; Piety 20% / 23%; Chivalry 15% / 18%; independent lower prayer thresholds. Legacy enum preference stores enabled/disabled intent; live eligible scenario is separate. Peak super combat and divine super combat share +5+floor(15% base), as do separate super attack/strength. Assumes obtainable supplies and sustained prayer; no potion decay, upkeep, restore usage or special brew stacking. References: https://oldschool.runescape.wiki/w/Prayer , https://oldschool.runescape.wiki/w/Knight_Waves_Training_Ground , https://oldschool.runescape.wiki/w/Divine_super_combat_potion .

### P8e melee search refinement

Reviewed direct ordinary attacks have a conservative perfect-accuracy upper XP bound, including full Void and maximum modeled Inquisitor bonus. Skip only when neither the cost frontier nor requested per-family best can improve. Nonordinary weapon effects remain in full scoring; Berserker necklace retained in separate relevant Obsidian effect group. Original search caps retained. See v1.6/WORK-LEDGER.md.

### v1.6 P9/P10 progression foundation

ProgressionSearch is bounded and independent of RuneLite/Swing: explicit
candidate kits and level-specific rate functions, direct acquisition
quotes, optional net resale and expected physical supply balances.
Prefix dominance requires identical retained gear identities plus no
worse cash, stock and time. ProgressionCandidates adapts existing
scorers and resource recipes; it is not a global kit generator. Keep
single-stage economic equivalence separate from route identity. Missing
costs/limits remain visible, and no game action is performed.

### v1.6 catalog-driven progression preview

ProgressionCatalog enumerates bounded direct/owned identity-preserving
kits for the selected skill's level range. ProgressionPreview uses raw
exact-ID GE quotes separate from transformed acquisition valuations,
filters physical supplies from gear identities and optionally credits
carried observations only. R/M Swing modal captures a frozen snapshot
and runs generation and search off EDT, reports limits without partial
winners. No sales/crafting in this preview. Melee catalog adapter
requires caller-supplied verified equipment stats.

### v1.6 progression acquisition and resale

Raw cached direct GE base prices are separate from transformed state
quotes. Narrow fresh-market starter recipes overlap the first stage's
expected supply consumption without creating free stock. Recipe quotes
do not assume resale or owned-component credit. All styles expose
the bounded frozen-snapshot progression preview; optional net resale
is advisory only.

### v1.6 interruption-aware training preview

AfkTraining compares selected-kit boost variants with explicit
relocation, prayer, refresh, ready supplies and other limits.
ResourceLedger ready lines are separate from replacement materials.
Unknown readiness blocks qualification; no live timer or automation.
Progression stage dominance uses same gear/required identities,
level-specific total physical consumption, GP and time; excludes
starter-obligation quotes. The reference switch disables compression.

### v1.6 owned AFK equipment and charged-state transitions

AfkGearSearch is a bounded advisory owned-kit enumerator, not the
normal XP search. Explicit readiness is keyed by item ID or internal
pool owner, including dart type. Frozen background worker reports
no partial optimum. ProgressionSearch branches between fresh base
purchase and conversion of retained base IDs, removes consumed
identities before sales, and adds reserved activation materials
after overlapping starter quantities. No deposit recovery.

### v1.6 layered economic search and shared acquisition

EconomicSearch builds one layer's same-effect ordinary-stat/cost
frontier before generating the next; exhaustive reference DFS
remains. Budget AFK uses owned/direct-price eligible gear with
separate ready stock inputs. Progression reserved material
balances span stages; raw melee base prices are distinct from
single-kit adjusted acquisition quotes. Crystal shards require
physical stock, not a synthetic GE price. Fresh component recipe
does not imply an owned-component transformation.

### v1.6 scoped economics and conservative readiness

EconomicSearch can explicitly restrict the weapon ID while
retaining complete accessory comparison. Per-weapon ordinary
stat projection omits unused melee strength except for
strength-based Ranged weapons; unknown effects remain distinct.
Scope is included in advisory output, exhaustion returns no
winner. Loaded blowpipe scale readiness assumes one per shot;
expected replacement ledger remains 2/3 per shot.

### v1.6 factored bounded economics and retained charge balances

Economic projection retains modeled effect/slot tokens and repair
coordinate; unknown identities and shared recipe inputs stay
distinct. Bounded resident prefix batches stream to completed
frontier, preserving exactness when complete; work and retained
result limits remain explicit. Progression routes retain manual
prepaid charges by exact owned weapon ID, offset only that
weapon's fixed replacement recipe, and consume explicit component
IDs before sales. No automatic charge observations or trade actions.

### v1.6 cross-weapon economic contexts

R/M share accessory enumeration only for identical projected
candidate/slot contexts. Weapon cases retain their own projectile
and spell lists and full-kit evaluation. Shared-material recipe
weapons are isolated and direct-only capital lower bound excludes
non-additive recipe purchases. Melee shares handedness contexts
with all six ordinary stat dimensions and exact effect identities.
Fixed-recipe progression starter surplus remains with the acquired
weapon, not transferable physical stock. Extended economic search
is opt-in, retains memory bounds and discloses exhaustion.

### v1.6 attack-context economic pruning

EconomicAttackFront applies reviewed ordinary projectile and
five-tick elemental cast dominance only in the economic search.
Cast alternatives retain actual elemental neck, tome, bolt and
smoke effects and modeled cost/XP/accuracy/damage/prayer axes.
Unreviewed effects remain separate; exhaustive reference does
not use these rules. Resident batches reclaim unused earlier
depth capacity without changing total prefix or work bounds.

### Compact economic and retained-route scoring

Completed frontier caches coordinates indexed by capital and
upkeep knowledge. Compact Magic rejects strictly dominated
reviewed casts; full scorer materializes survivors. Owned-only
routes can compare different kits only when retained inventory
is unchanged. Explicit next-stage state cap and no partial
optimal route. AFK base scores reused only at full uptime.

### Readiness-safe ordinary accessory generation

ReadyCandidateFront removes locally dominated ordinary choices
before complete-kit generation. AFK retains relevant defence,
capital and supply/charge identity; health/durability remains
an explicit scenario assumption. Quote-free progression adds
earliest legal level to the dominance vector and preserves
empty until an ordinary replacement is available. Quoted
routes and all unreviewed effects retain distinct identities.
Unpruned reference modes remain for validation.

### Alternative acquisitions and scoped charge reserves

Progression quotes retain separate acquisition alternatives,
required owned components, optional component credits, physical
starter/reserved materials and paid initial capacity. Stage
transitions consume actual component identities before sale;
generation capital is an optimistic bound, not affordability.
Blowpipe reserves are exact weapon/material pairs; crystal
uses individual item charge balances and whole physical shard
refills rather than seed-equivalent economic valuations.
Manual inputs and expected costs are advisory, not live counters.

### Scoped crystal readiness and Hopper estimate

Crystal armour ready pools carry exact piece IDs and use the
manual incoming-hit assumption. Hopper extra-shot estimate is
a distinct frontier effect, with conservative ready ammunition
and separately expected replacement cost. Its pinned reference
omits the extra shot; the effect is not independently certified.

### Whole page and seed replenishment

Progression retains prepaid Eye casts, scoped tome page types
and unused whole-page charge capacity. Charged rune-source tomes
must have a positive balance. Purchase-enabled post-quest
crystal routes may convert entire enhanced teleport seeds
into 150 physical shards and retain surplus. Other conversion
routes are not implied; prequest NPC refill remains unknown.

### No-resale paid route generation

Reviewed ordinary accessories may dominate paid alternatives
when the replacement unlocks no later, costs no more and
preserves all relevant route-wide stat axes. Recipe inputs,
outputs, special effects, restricted ranged accessories and
resale contexts retain identity. Future component credits
affect the optimistic generation bound only; stage settlement
still requires actual owned components.

### Affordability pruning and closed Magic contexts

Resale mask traversal skips only aligned blocks whose maximum
net proceeds cannot fund the current transition. Every feasible
retained inventory stays distinct. Magic prefix signatures may
discard dormant Void identity when no remaining slot can
complete it; tome/gauntlet projections are conditional on the
actual supported spell and weapon context. Exact raw unknown
identities and shared recipe costs remain protected.

### Skillcape eligibility and recovery

Max cape candidate requirements include Sailing. Snapshot
ownership normalizes inventory and worn regular Max cape IDs
to one retained identity. Manual Vorkath head scenario applies
only to ordinary Ranging/Max capes; economic and normal frontiers
retain their distinct recovery identity. Cosmetic variants
retain base-item perks rather than ordinary Max cape perks.
Magic cast-front caching keys off tome supply and elemental
neck contexts, not irrelevant ordinary shield identity.

### Kitchen weapon eligibility

Recipe for Disaster kitchen weapon requirements distinguish
equip progress from chest access. The partial-quest count
conservatively omits Awowogei until the final battle is
confirmed; normal and alternate quest-completion state
distinction remains open. Ordinary teleport/skilling weapon
attacks do not spend unrelated utility charges.

### Exact inactive-state activation

Retained inactive equipment can be transformed through an
explicit required component even when no market base quote
exists. Market acquisitions remain separate; ornamented and
enhanced states do not receive ordinary market substitutes.
Scythe variants distinguish charged and uncharged stats and
whole 100-charge refills with exact weapon-scoped surplus.
Hourly charge demand remains a conservative per-attack bound.

### Damage-dependent charge costs

Gemstone Crab Scythe expected charge demand reflects the
chance of at least one damaging independent splat, while
AFK readiness budgets every attack. Damage-sensitive
economic groups require equality of offensive axes before
ordinary accessory dominance; standard weapons retain
their existing pruning. Progression accounts for whole
Scythe and Obligator refill batches and retains exact
paid charge capacity across stages, including Smash.

### Inventory-aware replenishment and assembly

Progression branches on sequential whole Eye charge recipes
and minimal whole crystal seed exchange covers. Stage
settlement shares a single physical stock balance across
refills and crafting, preserving unused materials and paid
charge capacity. Market-only Eye splits with no differing
retained stock can collapse to the least-cost quoted recipe.
Required unquoted owned assembly parts are consumed exactly;
optional quoted component credits remain distinct. Explicit
recipe notes identify exchanges and expected final stock.
Existing route work and state limits remain enforced.

### Melee crystal charges

Ordinary Blade of Saeldor uses the same shard replacement
valuation and exact whole-shard progression charge pool
as reviewed ranged crystal equipment. Corrupted variants
do not consume weapon charges. Purchase-enabled melee
progression can use the shared post-Song-of-the-Elves seed
exchange search; this is not automatic acquisition or
corruption. Hourly price estimates and actual carried
shard capacity remain separate.

### Crystal weapon acquisition transitions

Progression distinguishes enhanced seed creation, exact
inactive activation, and base-colour corruption. Corruption
consumes the source and credits remaining whole loaded shards,
not unknown historical or simulated passive progress. NPC
fees are separate. Legacy post-SOTE crystal weapon singing
uses real seed and shard stock. Route-only melee profiles are
not actionable direct-market quotes. Existing work and
resident-state bounds remain unchanged.

### Passive crystal corruption progress

The route's scoped state retains non-spendable earned
attack progress independently from loaded charges. Both
credit whole shards toward corruption, capped at base cost;
NPC fees and physical refill costs remain separate. Unknown
history receives no credit. Manual input requires exact
retained active weapon. Transforming the source removes
both pools. Uncharged autocast sceptres use ordinary rune
costs, not powered attacks or ether.

### Collection rank and manual Magic isolation

Collection staff eligibility reads a current count/total
snapshot with dynamic Gilded threshold; no rank inferred
from owned gear or future skill levels. The manual-only
trident preview has a separate generated profile table and
explicit scoring entry point. It compares owned weapons
with supported worn accessories and selected spells,
without entering automatic, AFK or progression searches.

### Fixed-spell economic partitions

Fixed-spell Magic without live Void alternatives may
process independent effect-token partitions separately
under the same bounded prefix scheduler. Exact direct
capital sums and cached blessing bonus avoid redundant
kit settlement; shared recipes still settle real stock.
Reviewed elemental attack fronts compare actual cast
cycles and XP, not secondary damage or raw DPS. Mixed
cycle dominance requires no slower attack and no worse
cost, stats or modeled hit/cast XP. Full scoring remains
authoritative for retained options.

### v1.7 acquisition/candidate boundary

StyleAcquisition owns R/M capital quotes, ownership and recipe-state identity. StyleCandidates builds a fresh ordered pool for each XP or economic query from immutable StyleIndex data and scenario-adjusted prices. OtherStyleOptimizer keeps scoring and frontier traversal; CraftingLedger retains shared-material settlement and ProgressionAcquisition retains stage-specific obligations. These accounting contracts are distinct; moving shared quote policy does not authorize changes to recipe semantics. See v1.7/README.md.

### v1.7 spell and fixed-charge boundaries

Spell owns supported spell definitions and legality; StyleScoring owns fixed-kit selected-skill XP, stance/result types and effective spells. The optimizer retains search traversal and candidate state. ChargeRecipes provides immutable fixed per-use material facts and ordered emission. Starter, prepaid, recurring and route accounting preserve their separate eligibility, quantities and activation obligations. Alternate recipes and shared-material settlement are not conflated.

### v1.7 shared crafting and worker lifecycle

CraftingFacts owns fixed crystal and Treads creation facts. Acquisition, shared material ledger and progression retain different quote/settlement contracts. SearchWorkerSlot is EDT-owned and shared by all seven sidebar workers: detach before cancellation, current-task-only publication and completion. No new executor or worker pool.

### v1.7 progression boundaries

ProgressionSearch owns route inputs, results, stage offers and acquisition-variant enumeration. ProgressionStage is one immutable decision (route, kit, level, purchases). ProgressionSettlement turns it into fully paid resource outcomes: starter obligations, loaded charges, refills, alternate recipes, seed exchange and supply purchases. ProgressionInventory turns each paid outcome into owned-component and resale choices. ProgressionFrontier keeps nondominated routes per exact owned-gear set and enforces the resident limit. They stream to each other in a fixed order and charge one shared ProgressionWork, so the split adds no work allowance and buffers no outcomes. Settlement must not sell gear; inventory must not price supplies; neither chooses a winner.

### v1.7 whole-kit winner search

WinnerSearch finds only the four sidebar winners (XP, GP/hr, GP per XP, prayer time) for every style. A result that fails full rescoring is reported as unfinished, never shown. EconomicSearch, MeleeEconomicSearch and their frontier helpers are the exhaustive references and now live in the test sources only. On the Gemstone Crab, XP for a fixed attack is a function of a few accessory totals and effect flags; capital, prayer and repairs are additive. An Attack fixes everything else. Attacks are ordered by their best conceivable key and skipped once none can improve; within an attack, slots are added one at a time with dominance over only the totals that goal uses. Bounds use exact remaining offence and prayer/capital frontiers, so results are exact, not heuristic. A restore boost and the most prayer may need the same slot, so running cost is bounded with and without the boost separately. Keys are rounded to 1e-6 so floating-point noise cannot outrank XP; equal winners prefer lower running cost. Work, memory and cancellation limits publish no winner.

StyleWinnerSearch: what Ranged and Magic share (candidates, Void sets, additive totals, prices, final check).

RangedWinnerSearch: an attack is weapon, projectile, Rapid/Accurate, Void set, cape behaviour (ammo saving, quiver bonus and splinters), Hopper, and which crystal pieces are crafted. Crafted crystal pieces are priced together because they share shards and seeds.

MagicWinnerSearch: an attack is weapon, spell, set bonus, tome and Charge. Gloves and boots are one jointly priced choice because they share demon tears.

MeleeWinnerSearch: an attack is weapon, style and set bonus (Void, Blood Moon, Dharok, Verac, Obsidian). Inquisitor pieces and the berserker necklace are flags; Dinh's bulwark also totals defence. Charged Scythe cost rises with accuracy and damage, so its cost goals compare offence exactly, and kits without the Void bonus are partitioned by their first missing Void piece so that cost is never understated.

MagicWinnerModelTest and MeleeWinnerModelTest compare each projection with the scorer for every catalog item: a new effect must be represented before they can pass.

## 2.0.0 shared top section
Dashboard holds the rate card, the view and the budget for all styles; TrainingPanel (melee) and OtherStylePanel read its `view` and `budget` and are told about changes through two callbacks. The marks and "Next upgrade" come from `ResultCache.Entry.steps()` of a finished unlimited range only, because a partial range could miss a cheaper step; steps under 1% are not marked. UpgradeGlowButton paints the slot itself so that the rays stay behind the item icon.

## 2.0.0 pinned gear
`Pins` keeps the user's choices per style (melee, ranged, magic) for the client session. `Pins.apply` writes them into the scenario values of `Levels` (`ctl_pin_<slot>`), so every query key changes with them, and pinned items are added to the owned pool, so they cost nothing. `BudgetOptimizer.eligibleChoices` and `StyleCandidates.eligibleCandidates` then reduce that slot to the pinned item; `forced` removes the empty slot from both the budget searches and the whole-kit comparisons. A pinned shield removes two-handed weapons. A pin that is not in the pool is ignored. The worn view never uses pins.

## 2.0.0 client thread
`CombatTrainingLabPlugin.onGameTick` runs every 0.6 s for as long as the user plays. Three answers are kept: finished quests (each question runs a game script; unfinished ones are asked again every ten ticks), the last confirmed profile/account/mode combination, and Ranged/Magic market prices (read again after five minutes or on request). Everything that depends on owned items or levels is still recomputed on each inventory change.

## 2.0.0 shared kit walk
`KitWalk` enumerates kits for the AFK gear and Progression tools, with one work limit and budget check. Subclasses only score and collect.

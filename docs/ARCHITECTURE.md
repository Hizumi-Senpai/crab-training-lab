# How the code works

A guide for anyone reviewing or changing Crab Training Lab. You don't need to
know the project, only Java. Why things became this way is in
[DESIGN-HISTORY.md](DESIGN-HISTORY.md).

**In one sentence:** the plugin reads your levels, gear and prices, works out on
your own computer which gear trains the Gemstone Crab fastest, and shows the
answer in a sidebar.

## What it touches

| | |
|---|---|
| **Reads from the game** | Levels and XP, worn gear, inventory, bank (only while you have it open), rune pouch and quiver, finished quests, diaries, boss kill counts, unlocked prayers, world type |
| **Reads from RuneLite** | Item names, stats, icons and cached Grand Exchange prices, and the keys that tell your characters apart |
| **Saves** | Through RuneLite's settings, group `combattraininglab`: the IDs of training gear seen in your bank (per character), your settings, pinned items, and potion and prayer choices. RuneLite may sync these like any other setting. |
| **Shows** | One sidebar. No overlays, no menu entries, no chat messages |
| **Opens** | This project's GitHub issues page, and only when you press "Report unsupported gear" |

What it does **not** do:

- It never clicks, types, moves, equips, buys or changes anything in the game.
- It makes no network requests of its own, sends no telemetry, and has no login.
- It reads no files except its own bundled tables, and writes none.
- It uses no reflection, no native code, no other programs, and no libraries
  besides what RuneLite already has.
- It runs no game scripts itself. RuneLite's own `Quest.getState` runs a
  read-only one, so finished quests are remembered and the others are only asked
  about every ten ticks.
- It gives no advice on what to do during a fight. It is a planner.

[`scripts/test_code_guide.py`](../scripts/test_code_guide.py) searches the source
for code that would break this list, on every push. It also fails when this guide
names a file that is gone, or misses one that is new.

## From game to sidebar

```mermaid
flowchart TD
    A["Game tick<br>CombatTrainingLabPlugin.onGameTick"] --> B{"Did anything change?"}
    B -- "no (most ticks)" --> A
    B -- yes --> C["Read what's owned, and what gear costs<br>Unlocks, Containers, GearPrices"]
    C --> D["Give it to the sidebar<br>TrainingPanel, OtherStylePanel"]
    D --> E["Search for the best gear, in the background<br>BudgetOptimizer, OtherStyleOptimizer"]
    E --> F["XP per hour of one kit<br>CrabOptimizer, StyleScoring, DpsCalculator"]
    F --> E
    E --> G["Show the answer<br>Dashboard, GearView, ItemList, Upkeep"]
```

Each kind of work has its own thread:

| Thread | Does |
|---|---|
| Client thread | Reads the game, in `onGameTick`. It never searches. |
| Swing thread | Draws the sidebar, and holds what it shows |
| Background | Searches, with `SwingWorker` in `SearchWorkerSlot`. It gets copies that don't change, never the client. |

After a logout, world hop or character change, `SessionPublication` throws away
anything still on its way to the sidebar, so one character's gear never shows up
for another.

## Where to start reading

1. `CombatTrainingLabPlugin.onGameTick`. It is the whole plugin in one method: is
   this the right character, what are the levels, what changed, what is owned,
   what does it cost, show it.
2. `Unlocks`, `Containers` and `GearPrices`. Together with the plugin class, these
   are the only files that ask the game for anything.
3. `SavedState`: everything that is saved, and how it is checked when read back.
4. `TrainingPanel`, by its chapters: `// News from the game`, then
   `// Finding the best gear`, then `// Showing the gear`.
5. `CrabOptimizer.score`, for how XP per hour is worked out, and
   `BudgetOptimizer.detailed`, for how the best kit is found.

A method is followed by what it uses, so files read from top to bottom. A helper
that several methods share comes after the first one that needs it.

## Every file

All in `src/main/java/com/keida/ctl`.

**Reading the game**

| File | What it does |
|---|---|
| `CombatTrainingLabPlugin` | Start, stop and game ticks |
| `Unlocks` | Levels, quests, diaries, boss rewards and prayers |
| `CollectionRank` | The collection log rank, which some gear needs |
| `Containers` | What's worn, carried and banked |
| `BankVisit` | When the open bank may be read |
| `EquipmentSnapshot` | What the player has, as one unchanging copy |
| `GearPrices` | What gear and supplies cost |
| `SavedState` | What is saved, and reading it back safely |
| `SessionPublication` | Drops updates that belong to an earlier login |

**The sidebar**

| File | What it does |
|---|---|
| `TrainingPanel` | The whole sidebar, and the melee styles |
| `OtherStylePanel` | The gear part for Ranged and Magic |
| `Dashboard` | XP per hour, target level, view and budget |
| `BudgetScale` | The steps of the budget slider, and when a kit is worth the money |
| `Pins` | Items the player wants in every kit |
| `GearView` | The gear part: status, picture, comparison and list |
| `EquipmentGrid`, `UpgradeGlowButton` | The gear picture and its slots |
| `ItemList` | What else fits in the clicked slot |
| `Upkeep`, `Supplies` | Running costs, and "What to bring" |
| `KitCosts` | "Compare kits by cost" |
| `RecentXpRate` | The XP per hour you really get |
| `RateLayout`, `Ui`, `Text` | Shared layout, and longer texts |
| `GearExplanation`, `ReleaseModelNotes` | Why an item was picked, and what isn't confirmed in game |

**Finding the best gear**

| File | What it does |
|---|---|
| `GearCatalog` | Supported melee gear |
| `EquipmentRequirements` | Who can wear what |
| `CrabOptimizer` | XP per hour of one melee kit |
| `BudgetOptimizer` | The best melee kits for any budget |
| `UpgradePlanner`, `SlotAlternatives`, `TrainingComparison` | One change at a time, and what it costs |
| `OtherStyleOptimizer` | The Ranged and Magic tables, and the best kits |
| `StyleScoring` | XP per hour of one Ranged or Magic kit |
| `StyleCandidates`, `StyleIndex`, `AccessoryContext` | Which items a search has to look at |
| `StyleFrontier` | The best kits at every price |
| `Spell` | Spells, and who can cast them |
| `GearTraits` | Gear effects beyond plain stats |
| `WornEvaluator` | The kit that is worn now |
| `AvailableBoosts` | The best melee prayer |

**Costs**

| File | What it does |
|---|---|
| `TrainingResources`, `ResourceLedger` | What each weapon, spell and boost uses up |
| `TrainingUpkeep`, `TrainingEconomics` | GP per hour, and sorting by it |
| `PrayerSupply`, `PrayerSustain` | Prayer points used and restored |
| `ChargeRecipes`, `StarterCharges`, `StaffRecipes` | Weapon charges |
| `CraftingFacts`, `CraftingLedger`, `StyleAcquisition` | Gear made from parts |
| `WholeKitWinners`, `WinnerSearch` | The four answers of "Compare kits by cost" |
| `MeleeWinnerSearch`, `StyleWinnerSearch`, `RangedWinnerSearch`, `MagicWinnerSearch` | That search for each style |

**Shared**

| File | What it does |
|---|---|
| `TrainingMath`, `LevelProjection` | XP tables, and hours to a level |
| `MeleeQuery`, `StyleQuery` | Everything one search depends on |
| `ResultCache`, `Preload` | Remembers answers, and works them out ahead |
| `SearchWorkerSlot`, `XpSearchGuard` | One background search at a time, with a limit |

`src/main/java/com/bestdps` is the damage calculator from
[Best DPS](https://github.com/guccifurs/best-dps) by Noid (BSD-2-Clause), cut down
to what can happen at the Gemstone Crab. See [SHARED-ENGINE.md](SHARED-ENGINE.md).

The `.tsv` files in `src/main/resources/com/keida/ctl` are plain tables of gear and
texts. Nothing in them is run. Where the data comes from is in the
[third-party notices](../THIRD-PARTY-NOTICES.md).

## Two ideas behind the searches

**One search answers every budget.** Instead of searching again when the slider
moves, a search keeps the best kit at each price where something gets better. The
slider only looks up the answer, and skips steps that give less than 1% more XP.

**A beaten kit is dropped early.** If one half-built kit costs less and has better
bonuses than another, the other can never win. Kits with special effects, such as
set bonuses, are only compared with kits that have the same ones. A search that
grows too big stops and says so. It never shows half an answer.

## How it's checked

| Question | Test |
|---|---|
| Does the damage match the OSRS Wiki calculator? | `WikiCalculatorParityTest` and the other `Wiki…ParityTest` files |
| Does the cut-down calculator match the full one? | `CrabCalculatorParityTest` |
| Do the fast searches find the same kits as slow, simple ones? | `BudgetStepsTest`, `MeleeWinnerSearchTest`, `RangedWinnerSearchTest`, `MagicWinnerSearchTest` |
| Is one character's data kept away from another? | `SavedStateTest`, `ReleaseLifecycleTest` |
| Does the sidebar work? | `TrainingPanelTest`, `ReleaseLifecycleTest` |

Run them with `./gradlew test build` on JDK 21, and
`python3 -m unittest discover -s scripts -p 'test_*.py'`. What isn't confirmed yet
is in [V2.1.0.md](V2.1.0.md).

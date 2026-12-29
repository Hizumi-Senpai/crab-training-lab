# Crab Training Lab: what to look at later

Last updated 29 December 2026, for 2.1.0. A list of ideas, not promises. Nothing
here is broken enough to change the version that's waiting for review. The simple
sidebar and the read-only design stay: no game input, equipping, buying or combat.

Part 1 is about the code we have. Part 2 is about new features.

# Part 1: the current code

## Small fixes for the next version

| What | Why | Where |
|---|---|---|
| Read melee prices again after five minutes | They're only read at login, on a level up or when gear changes, so they can be hours old. Ranged and Magic already do this | `GearPrices.readMelee`, `CombatTrainingLabPlugin.onGameTick` |
| Let "Compare kits by cost" be cancelled while it runs | The button is disabled until it's done. The largest Ranged test takes about 0.3 seconds, so this is a nicety | `KitCosts` |
| Let go of the last comparison and old queries when closed or logged out | A small amount of memory is kept until the next comparison | `KitCosts.clear`, `TrainingPanel.resetSession` |
| Point `checkpoint.sh` at the current branch | It still insists on `dev/v1.7-engine` | `scripts/checkpoint.sh` |

Reading prices again may only start a new search if a price really changed.

## Not confirmed in the game yet

These matter more than any cleanup: a perfect search with a wrong formula still
gives a wrong answer.

- Obligator: how damage rounds and when charges are used.
- Hopper: how the extra shot rounds, and what ammunition it uses.
- Barbed bolts: which crossbows take them.
- Water Bolt with a tome: accuracy.
- Crystal armour: how many hits an hour cost a charge.
- What's loaded in a blowpipe or quiver, which the plugin can't always see.
- How much of an hour is really spent fighting, compared with measured rates.

Also open: whether the data that comes from the OSRS Wiki may be shipped this way.
See [THIRD-PARTY-NOTICES.md](../THIRD-PARTY-NOTICES.md). A reviewer may ask.

## The sidebar: looked into on 29 December 2026

Question: would merging `TrainingPanel` (melee) and `OtherStylePanel` (Ranged and
Magic) make the plugin smaller or faster? **No. Leave them as two files.**

**Size.** Together they are 26,900 of 135,600 estimated tokens. What looks alike
is mostly alike in name only: melee kits and Ranged or Magic kits are different
types with different rules. The parts that really were the same (gear picture,
item list, status text, costs, running searches in the background, the top of the
sidebar) are already shared.

| Idea | Saves about | Verdict |
|---|---:|---|
| One search flow for all styles | at most 900 tokens (0.7%) | Risky. Melee shows what you own first and adds the budget after |
| One "better item" hint for all styles | at most 300 (0.2%) | They check different slots with different scoring |
| Item notes in a table instead of a row of ifs | under 400 (0.3%) | Safe. Do it when adding more notes |
| One call for both limits of the Ranged and Magic comparison | 9 | Reads better, saves nothing |
| Prayer names from the prayer bonus | none | Tried it, came out larger |

The first two are upper limits, from the size of the code that would go. The last
three were tried in a separate copy.

**Speed.** Measured with the real sidebar code, a made-up account and no screen,
so drawing isn't included. Typical time in milliseconds, with the slowest in brackets:

| | Game thread | Sidebar thread |
|---|---:|---:|
| Nothing changed | 0.01 to 0.04 (1.1) | 0.01 to 0.03 (1.1) |
| XP drop | 0.1 (2.1) | 0.3 to 1.7 (6.9) |
| Potion sip | 0.8 to 1.5 (6.8) | 2.2 to 3.1 (22) |
| Gear change | 1.1 to 2.6 (6.7) | 3.7 to 14 (18) |
| Other style, already worked out | not measured | 4.9 (9.5) |

A game tick is 600 ms and a frame at 60 FPS is 17 ms, so there is nothing to win
here. The sidebar still updates its text while it's closed. That usually costs
under 2 ms for an XP drop, on its own thread, so it isn't worth a special case.

**Memory.** Two accounts, an hour of game ticks each, with gear changes, world
hops, style changes and slider moves. After clearing up, both stayed between 13
and 18 MB, with short peaks of up to 48 MB that went away again. No sign of a leak.

Still to do in the real client: FPS with the sidebar open, and memory over a long
session with a full bank.

## Ideas from the code review of 29 December 2026

| Idea | When |
|---|---|
| Let a click join a background search that's already running. A finished one is used already, so the gain is small | If waiting for an answer is ever noticeable |
| Limits in seconds or memory next to the ones that count work. The search loops already check both the limit and cancelling | If a real account ever runs into a slow search |
| Combine the budget searches of melee and the other styles | Only with every fixed benchmark and list compared before and after |
| Move more gear definitions into tables | When a definition has to change anyway |
| Warn when a benchmark gets much slower. The checks compare answers, not time | When working on search speed again |

Decided against: two cards for kits that look the same under "Compare kits by
cost". They're merged when everything on the card is equal, XP per hour included,
so there would be nothing to tell them apart by.

# Part 2: new features

Written on 23 December 2026, before the first submission. Already done since then:
measured XP per hour, value marks on the budget slider, GP per hour, supplies to
bring, levels gained on the way to the goal, and Ranged and Magic.

## Priority 1: measured training and useful economics
- User-started/stopped session measurement: selected-skill XP delta over elapsed time, with clear pause/reset, character isolation and uncertainty about attribution to the crab. Compare observed versus predicted XP/hr and calculate realized uptime.
- Best value upgrades: present a few meaningful Pareto-optimal price points, marginal XP/hour, hours saved and cost per hour saved; distinguish gross capital from net costs after resale and GE fees.
- Active boost detection and optional real-level versus boosted-level view; check actual prayer, potion and decay states. Keep hypothetical boost toggles for planning.
- Consumable economics: potions, prayer restoration, weapon charges, repair/degradation costs, ammo and supply availability. Distinguish one-time acquisition from hourly cost.
- Level-up-aware training projections: update DPS/max-hit breakpoints over the route to the target; allow future equipment unlock milestones without implying it is usable now.

- Suggested inventory (requested by the user, after the first public release). Show what to bring for the chosen kit and boosts:
  - Divine potions cost 10 Hitpoints per 5-minute dose. A regen bracelet restores 2 per minute, so 10 in the same time: no food needed. It takes the hands slot, so show the XP/hr it costs.
  - Without the bracelet, natural regeneration restores about 5 per dose: a mix of food and potions.
  - With prayers on: prayer potions, divine potions and food.
  - Magic: saturated heart (5-minute boost, reusable) instead of potions.
  - The crab itself hits for at most 1. Check all numbers in game before release.

## Priority 2: accuracy and equipment coverage
- More independently verified weapon effects, including Obliterator/other deferred items where reliable data exists; requirements, quest and boss unlocks, variants, ornaments, charge states and untradeable acquisition.
- Validate weapon and armour effects, rounding and level gates against independent reference vectors; audit data provenance before expanding imports.
- Optional broader owned-item sources such as Dude Where's My Stuff, subject to Plugin Hub rules, consent and stable integration contracts.
- Optional bank/acquisition navigation integration only through supported, read-only interfaces.
- Improve speed and cancellation for large catalogs, inspect ties and explain the limiting requirement or price.
- Accessibility and compact layout improvements: keyboard navigation, readable tooltips and color-independent ownership labels.

## Priority 3: expand combat styles at Gemstone Crab
- Ranged: ammunition costs, blowpipe and other charge mechanics, ranged stance XP split, defensive ranged XP and legal boosts.
- Magic: spell/weapon selection, rune costs, autocast style, spell unlocks, cast XP and damage XP; separate magic and defensive experience.
- Unified skill-specific comparisons without assuming equal XP formulas.

## Priority 4: expand training methods
- Other crabs (Sand, Rock, Ammonite); retained prototype data must be revalidated.
- Sulphur Nagua: negative flat armour, multi-hit weapons, special effects and active/AFK tradeoffs.
- Scurrius: solo/group target variants, ratbane weapons and bonus XP.
- Nightmare Zone: target selection, overloads, absorption supplies and reward costs.
- Other training locations only after target-specific accuracy, access, downtime and reward modeling; compare actual XP, supply costs and attention requirements.
- Keep Crab Training Lab identity while crab-focused; reconsider scope/name only if the user approves a broader release.

## Release principles
Prioritize fixes and verified data over feature count. Do not claim full equipment coverage or measured performance from theoretical estimates. Keep a separate test matrix and versioned changelog for each new feature. No noncombat skill guides planned.

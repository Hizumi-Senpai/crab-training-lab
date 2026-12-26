# Crab Training Lab — post-release roadmap
2026-12-23 | Scope freeze for the initial Gemstone Crab melee release.

This is a backlog, not a promise of implementation. Finish acceptance testing, source/data rights review and Plugin Hub approval first. Preserve the simple default UI and read-only design; advanced options should be optional. No game inputs, auto-equipping, automatic purchases or combat automation.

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

<img src="docs/images/banner.svg" alt="Crab Training Lab: find the gear that trains you fastest, with the GP you have" width="100%">

**A free RuneLite plugin that finds the gear giving you the most XP per hour at the Gemstone Crab**, using what you own, or what you could buy with the GP you choose.

> [!NOTE]
> **Not on the Plugin Hub yet.** Version 1.7.0 is being prepared. Version 1.6.0 was [submitted for review](https://github.com/runelite/plugin-hub/pull/23031) first.

<img src="docs/images/budget-slider.svg" alt="Illustration with example numbers: as the budget slider moves up, the suggested gear and the estimated XP per hour change" width="100%">

## Why not just wear best-in-slot?

The setup with the highest DPS isn't always the fastest way to train the skill you picked. Attack style, shared XP, spell XP, level requirements and price all matter. This plugin compares whole setups by **XP per hour in your chosen skill**.

| View | What it answers |
|---|---|
| **Worn** | How fast am I training right now? |
| **Owned** | What's the fastest setup already in my bank? |
| **Budget** | What should I buy with this much GP? |

It covers Attack, Strength, Defence, Ranged and Magic, with prayers, potions and spells. Click any gear slot to see alternatives and why they are better or worse.

## New in 1.7.0

- **The budget slider answers right away.** Budgets for every style are worked out in the background while the panel is open, and remembered when you switch.
- **Casting spells or drinking potions no longer restarts the calculations.**
- **Whole-kit cost comparisons now work without a budget limit.** They show the fastest setup, the cheapest to run, the best value and the one where prayer lasts longest.
- **A cleaner sidebar.** Defence training no longer pushes the panel sideways.

See the [changelog](https://github.com/Hizumi-Senpai/crab-training-lab/blob/dev/v1.7-engine/CHANGELOG.md) for everything.

## Getting started

Once it's on the Plugin Hub:

1. Pick a skill and your target level.
2. Open your bank once, so the plugin knows which training gear you own.
3. Choose **Worn**, **Owned** or **Budget**, then drag the slider.

## Good to know

- Numbers are **estimates** from modelled combat and RuneLite's cached Grand Exchange prices. Your real rate can differ.
- Boosts, stances and gear you haven't unlocked are "what if" setups. "Best" means best among the gear and effects the plugin supports.
- Costs leave out resale value and trading fees. A few item effects are still unconfirmed and are marked where they matter.
- Progression routes, AFK profiles and manual casting are **experimental**.

[What was checked, and what wasn't](https://github.com/Hizumi-Senpai/crab-training-lab/blob/dev/v1.7-engine/docs/V1.7.0.md)

## Privacy and safety

The plugin only reads and shows information. It never clicks, fights, equips or buys anything, sends no telemetry and makes no network requests of its own. The gear IDs from your last bank visit are saved per character through RuneLite, and you can clear them in **Advanced settings**.

## Help

[Report an issue](https://github.com/Hizumi-Senpai/crab-training-lab/issues). For wrong gear or numbers, please include your levels, the skill, the view and the item names.

**Developers:** Java 11 target, built with JDK 21: `./gradlew test build`. See [how development works](https://github.com/Hizumi-Senpai/crab-training-lab/blob/dev/v1.7-engine/docs/DEVELOPMENT.md) and [the architecture](https://github.com/Hizumi-Senpai/crab-training-lab/blob/dev/v1.7-engine/docs/ARCHITECTURE.md).

## Credits and license

Made by **Hizumi-Senpai** with AI-assisted development. Java code is [BSD-2-Clause](LICENSE), including the attributed [Best DPS](https://github.com/guccifurs/best-dps) engine by Noid. Equipment data credits the OSRS Wiki contributors; Wiki-derived data is licensed separately under CC BY-NC-SA 3.0 where applicable, and its distribution is still under review. See the [third-party notices](https://github.com/Hizumi-Senpai/crab-training-lab/blob/dev/v1.7-engine/THIRD-PARTY-NOTICES.md).

This is a free, noncommercial, independent fan project. It is not endorsed by Jagex, RuneLite, Best DPS or the OSRS Wiki.

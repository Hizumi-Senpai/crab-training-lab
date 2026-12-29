<img src="docs/images/banner.svg" alt="Crab Training Lab: find the gear that trains you fastest, with the GP you have" width="100%">

**A free RuneLite plugin that finds the gear giving you the most XP per hour at the Gemstone Crab**, using what you own, or what you could buy with the GP you choose.

> [!TIP]
> **Now on the Plugin Hub.** In RuneLite, open the settings, go to **Plugin Hub**, search for **Crab Training Lab** and press **Install**.

<p align="center"><img src="docs/images/panel.png" width="290" alt="Screenshot of the sidebar: 115,942 estimated XP per hour for Strength, 39.5 hours to level 99, 62 max hit, the running cost, the budget slider with gold upgrade marks, the suggested gear with gold and red borders, and what to bring"><br><em>A real screenshot. Your numbers depend on your levels, gear and prices.</em></p>

## See it at a glance

- **Your XP per hour**, hours to your goal, max hit, hit chance and DPS, with your real rate right below.
- **A budget slider with gold marks** where your gear really gets better. **Next upgrade** jumps to the next one.
- **Borders that mean something:** gold is gear to buy, red is gear you can't use yet.
- **A glowing slot** has a better option. Click it to see what and how to get it.
- **Pin any item** and the rest of the kit is built around it. Handy for a cape you plan to earn.

## Why not just wear best-in-slot?

The setup with the highest DPS isn't always the fastest way to train the skill you picked. Attack style, spell XP, level requirements and price all matter. This plugin compares whole setups by **XP per hour in your chosen skill**.

| View | What it answers |
|---|---|
| **Worn** | How fast am I training right now? |
| **Owned** | What's the fastest setup already in my bank? |
| **Budget** | What should I buy with this much GP? |

It covers Attack, Strength, Defence, Ranged and Magic, with prayers, potions and spells. Click any gear slot to see alternatives and why they are better or worse.

## New in 2.1

- **What it costs:** GP per hour and GP per XP next to your XP per hour.
- **What to bring:** potions, ammunition, runes and charges for the time you want to train.
- **Much faster searches**, and a shorter, simpler settings list.
- **Your choices stay**, also after a restart or a world hop.

## New in 2.0

- **A completely new look**, shared by every combat style.
- **Budgets answer right away.** They are worked out in the background and remembered.
- **Pinned gear** that stays on while you move the budget, and is still there next time.
- **Small steps for small budgets:** 1m, 2m, 3m, 5m and up, or type any amount.
- **Lighter on the game** while you play.

See the [changelog](https://github.com/Hizumi-Senpai/crab-training-lab/blob/release/v2.1.0/CHANGELOG.md) for everything.

## Getting started

1. Install it from the Plugin Hub, and click the crab in the sidebar.
2. Pick a skill, and set your target level next to **hours to**.
3. Open your bank once, so the plugin knows which training gear you own.
4. Choose **Worn**, **Owned** or **Budget**. In Budget, drag the slider or press **Next upgrade**.
5. Click a gear slot to compare, and **Use** to pin an item.

## Good to know

- Numbers are **estimates** from modelled combat and RuneLite's cached Grand Exchange prices. Your real rate can differ.
- Boosts, stances and gear you haven't unlocked are "what if" setups. "Best" means best among the gear and effects the plugin supports.
- Budget can include gear you can't use yet. It has a red border, and hovering shows what it needs.
- Costs leave out resale value and trading fees. A few item effects are still unconfirmed and are marked where they matter.

[What was checked, and what wasn't](https://github.com/Hizumi-Senpai/crab-training-lab/blob/release/v2.1.0/docs/V2.1.0.md)

## Privacy and safety

The plugin only reads and shows information. It never clicks, fights, equips or buys anything, sends no telemetry and makes no network requests of its own. The gear IDs from your last bank visit are saved per character through RuneLite, and you can clear them under **Settings**. Pinned items and your settings are saved through RuneLite too.

## Help

[Report an issue](https://github.com/Hizumi-Senpai/crab-training-lab/issues). For wrong gear or numbers, please include your levels, the skill, the view and the item names.

## How the code works

For reviewers, and anyone curious.

Every game tick, the plugin checks if your levels, gear or prices changed. If they did, it hands a copy to the sidebar, which searches for the best gear in the background and shows the answer.

| | |
|---|---|
| **Reads** | Levels, XP, worn gear, inventory, bank while it's open, quests and unlocks, and RuneLite's item stats and prices |
| **Saves** | Training gear IDs from your bank, settings, pins and boost choices, through RuneLite's own settings |
| **Never** | Clicks, types, equips, buys, or changes anything in the game |
| **Doesn't use** | Its own network requests, files, reflection, native code or extra libraries |

- **Start here:** [`CombatTrainingLabPlugin.onGameTick`](https://github.com/Hizumi-Senpai/crab-training-lab/blob/release/v2.1.0/src/main/java/com/keida/ctl/CombatTrainingLabPlugin.java) is the whole plugin in one method. Only that class, `Unlocks` and `Containers` talk to the game.
- **Full guide:** [How the code works](https://github.com/Hizumi-Senpai/crab-training-lab/blob/release/v2.1.0/docs/ARCHITECTURE.md) has a diagram, every file in one line, and what is tested.
- **Checked on every push:** a script searches the source for anything that would break the table above.
- **Build it:** Java 11 target, JDK 21, `./gradlew test build`. See [how development works](https://github.com/Hizumi-Senpai/crab-training-lab/blob/release/v2.1.0/docs/DEVELOPMENT.md).

## Credits and license

Made by **Hizumi-Senpai** with AI-assisted development. Java code is [BSD-2-Clause](LICENSE), including the attributed [Best DPS](https://github.com/guccifurs/best-dps) engine by Noid. Equipment data credits the OSRS Wiki contributors; Wiki-derived data is licensed separately under CC BY-NC-SA 3.0 where applicable, and its distribution is still under review. See the [third-party notices](https://github.com/Hizumi-Senpai/crab-training-lab/blob/release/v2.1.0/THIRD-PARTY-NOTICES.md).

This is a free, noncommercial, independent fan project. It is not endorsed by Jagex, RuneLite, Best DPS or the OSRS Wiki.

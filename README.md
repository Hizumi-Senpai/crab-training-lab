# Crab Training Lab

**Train for XP, not just best-in-slot DPS.**

Crab Training Lab is a free, independent RuneLite plugin for choosing equipment to train at Gemstone Crab. Find faster training setups for your skill, levels, owned gear and GP budget.

> **v1.6.0:** [Submitted to RuneLite Plugin Hub — awaiting review](https://github.com/runelite/plugin-hub/pull/23031). The official build passed; the plugin is not yet available through Plugin Hub.

## What it does

| Feature | Description |
|---|---|
| Five combat skills | Attack, Strength, Defence, Ranged and Magic |
| Worn | Estimate XP with your equipped gear |
| Owned | Compare supported setups using equipment you already have |
| Budget | Find upgrades within your GP limit |
| Compare | See modeled XP/hr, time to goal, equipment costs and estimated upkeep |

**Why XP-first?** The highest DPS setup is not always the fastest way to train your chosen skill. Attack styles, XP sharing, casting experience, requirements and costs matter.

The v1.6.0 candidate also includes optional whole-kit cost comparisons and experimental progression, AFK equipment and manual spell-casting previews. Large searches have safety limits; incomplete searches do not claim an optimum.

## Getting started

Once accepted into Plugin Hub:

1. Choose your skill and target level.
2. Open your bank so the plugin can remember supported equipment.
3. Select Worn, Owned or Budget. Click gear slots to inspect alternatives.

Estimates depend on selected boosts, attack styles, uptime, unlocks and supplies. Unsupported or disputed mechanics are identified where applicable. Results are modeled estimates, not guaranteed in-game rates.

## Development and verification

- [v1.6.0 submitted source](https://github.com/Hizumi-Senpai/crab-training-lab/tree/2edb958b297ae87783b07520fa6be4ac2330ae00)
- [Changelog](https://github.com/Hizumi-Senpai/crab-training-lab/blob/2edb958b297ae87783b07520fa6be4ac2330ae00/CHANGELOG.md)
- [Validation, performance and limitations](https://github.com/Hizumi-Senpai/crab-training-lab/blob/2edb958b297ae87783b07520fa6be4ac2330ae00/docs/V1.6-DRAFT.md)
- [Report an issue](https://github.com/Hizumi-Senpai/crab-training-lab/issues)

The submitted candidate passed 457 Java tests and reproduced 6,433 independent numerical reference rows, including documented discrepancies. Expanded live QA and data distribution confirmation remain pending. The main branch retains the original source baseline; subsequent development is kept separate from the submitted commit.

## Privacy and credits

Read-only: no automated combat, game inputs, purchases, telemetry or direct network requests. Remembered bank candidate IDs and timestamps are character/mode scoped through RuneLite's ConfigManager; preferences follow RuneLite's settings-sync policy.

Maintained by **Hizumi-Senpai** with AI-assisted development. Java code is [BSD-2-Clause](LICENSE), including the attributed [Best DPS](https://github.com/guccifurs/best-dps) engine by Noid. Applicable Wiki-derived numerical data is separately attributed under CC BY-NC-SA 3.0; see the [candidate's third-party notices](https://github.com/Hizumi-Senpai/crab-training-lab/blob/2edb958b297ae87783b07520fa6be4ac2330ae00/THIRD-PARTY-NOTICES.md). Distribution compatibility remains under review. Free, noncommercial independent fan project; no endorsement by Jagex, RuneLite, Best DPS or the OSRS Wiki.

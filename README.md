# Crab Training Lab

**Train for XP, not just best-in-slot DPS.**

Crab Training Lab is a free, independent RuneLite plugin for choosing gear to train at Gemstone Crab. It compares supported setups for your selected skill, levels, owned gear and GP budget.

> **Development branch — v1.7.0-dev.** Unreleased, unsupported development snapshots. The frozen v1.6.0 [Plugin Hub submission](https://github.com/runelite/plugin-hub/pull/23031) is ready for review; live QA and data distribution confirmation remain open. See [v1.7 engineering plan](docs/v1.7/README.md) and [development workflow](docs/DEVELOPMENT.md).

## Why XP-first?

The highest-damage setup is not always the fastest way to train a particular skill. Attack styles, XP sharing, gear requirements and acquisition costs matter.

- **Worn:** estimate training with your equipped gear.
- **Owned:** find a faster setup using items you already have.
- **Budget:** compare upgrades within your chosen GP limit.
- **Compare:** see XP/hr, estimated hours to your target, purchase cost and hours saved.

## Getting started

1. Choose Attack, Strength, Defence, Ranged or Magic and your target level.
2. Open your bank so the plugin can remember supported equipment.
3. Choose Worn, Owned or Budget, then click gear slots to compare alternatives. Hover items for requirements and pricing.

Estimates use modeled combat mechanics and cached GE prices. Boosts and stances are hypothetical; actual training rates may differ. Cost per hour saved excludes resale, fees and running costs. Unsupported gear effects are not guaranteed to be covered. Best setup means best within the supported model and completed search, not independently verified best-in-game gear. Large searches can stop at safety limits; no optimal result is claimed when incomplete.

## Training-specific estimates

Compare observed and estimated XP/hr, distinct casting XP and damage XP, charged weapon supplies, and modeled upkeep. Future gear previews are hypothetical. See [validation and limitations](docs/V1.6-DRAFT.md). Special attacks, unverified effects and some charge recipes remain outside the model. Whole-kit cost comparisons are optional previews; progression, AFK equipment/profile comparisons and manual staff casting are experimental, not guaranteed training routes or uninterrupted windows. All are read-only.

## Privacy and safety

Read-only: no automated game inputs, combat, equipping or purchases, telemetry, credential storage or direct network requests. Bank candidate IDs and scan time are saved per character/mode through RuneLite's ConfigManager; preferences follow RuneLite profile/settings-sync policy. Clear remembered bank data in Advanced settings. Live scanning waits for RuneLite to match the current character and game mode to its profile. Account-specific scenario confirmations clear on session reset; open training snapshots close when the session ends.

## Credits and license

Maintained by **Hizumi-Senpai** with AI-assisted development. Java code is [BSD-2-Clause](LICENSE), including the attributed [Best DPS](https://github.com/guccifurs/best-dps) shared engine by Noid. Equipment data credits OSRS Wiki contributors; applicable Wiki-derived data is separately licensed CC BY-NC-SA 3.0. See [third-party notices](THIRD-PARTY-NOTICES.md) for source revisions, original notices and the pending data-licensing review. Free, noncommercial independent fan project; no endorsement by Jagex, RuneLite, Best DPS or the OSRS Wiki.

[Report an issue](https://github.com/Hizumi-Senpai/crab-training-lab/issues) · [Validation](docs/VALIDATION.md) · [Budget optimizer](docs/BUDGET-OPTIMIZER.md) · [Roadmap](docs/FUTURE-ADDITIONS.md)

For developers: Java 11 target; run `./gradlew test build` with a compatible Gradle JDK.

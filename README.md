# Crab Training Lab

**Train for XP, not just best-in-slot DPS.**

Crab Training Lab is a free, independent RuneLite plugin for choosing gear to train at Gemstone Crab. It compares supported setups for your selected skill, levels, owned gear and GP budget.

> **Availability:** Initial melee release submitted to the [RuneLite Plugin Hub](https://github.com/runelite/plugin-hub/pull/23031); approval pending.

## Why XP-first?

The highest-damage setup is not always the fastest way to train a particular skill. Attack styles, XP sharing, gear requirements and acquisition costs matter.

- **Worn:** estimate training with your equipped gear.
- **Owned:** find a faster setup using items you already have.
- **Budget:** compare upgrades within your chosen GP limit.
- **Compare:** see XP/hr, estimated hours to your target, purchase cost and hours saved.

## Getting started

1. Choose Attack, Strength or Defence and your target level.
2. Open your bank so the plugin can remember supported equipment.
3. Choose Worn, Owned or Budget, then click gear slots to compare alternatives. Hover items for requirements and pricing.

Estimates use modeled combat mechanics and cached GE prices. Boosts and stances are hypothetical; actual training rates may differ. Cost per hour saved excludes resale, fees and running costs. Unsupported gear effects are not guaranteed to be covered.

## In development

Ranged and Magic training, observed XP comparisons, additional equipment mechanics and supply-cost estimates are being developed separately. These are not features of the submitted melee release.

## Privacy and safety

Read-only: no automated game inputs, combat, equipping or purchases, telemetry, credential storage or direct network requests. Bank candidate IDs and scan time are saved per character/mode through RuneLite's ConfigManager; preferences follow RuneLite profile/settings-sync policy. Clear remembered bank data in Advanced settings.

## Credits and license

Maintained by **Hizumi-Senpai** with AI-assisted development. Java code is [BSD-2-Clause](LICENSE), including the attributed [Best DPS](https://github.com/guccifurs/best-dps) shared engine by Noid. Equipment data credits OSRS Wiki contributors; applicable Wiki-derived data is separately licensed CC BY-NC-SA 3.0. See [third-party notices](THIRD-PARTY-NOTICES.md) for source revisions, original notices and the pending data-licensing review. Free, noncommercial independent fan project; no endorsement by Jagex, RuneLite, Best DPS or the OSRS Wiki.

[Report an issue](https://github.com/Hizumi-Senpai/crab-training-lab/issues) · [Validation](docs/VALIDATION.md) · [Budget optimizer](docs/BUDGET-OPTIMIZER.md) · [Roadmap](docs/FUTURE-ADDITIONS.md)

For developers: Java 11 target; run `./gradlew test build` with a compatible Gradle JDK.

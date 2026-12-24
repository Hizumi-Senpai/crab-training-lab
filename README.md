# Crab Training Lab

A free, noncommercial, independent RuneLite plugin for planning melee training at Gemstone Crab. Initial release candidate; Plugin Hub approval pending.

## How to use
1. Choose Attack, Strength or Defence and a target level.
2. Open your bank to let the plugin remember supported equipment automatically.
3. Choose hypothetical potion and prayer boosts, and switch between Worn, Owned and Budget.
4. Move the budget slider in 50m steps, choose Free or No limit, or enter an exact GP amount.
5. Click equipment slots to compare alternatives, and preview a complete optimized weapon setup. Hover items for requirements, ownership and purchase prices.

The main comparison shows estimated XP/hour, hours to target, hours saved, gross purchase cost and cost per hour saved. That last metric is purchase cost divided by training hours saved, not profit; resale, fees and ongoing supply/charge costs are excluded.

Owned equipment has a green border, equipment requiring acquisition has gold, unknown equipment has gray, and modeled unlock restrictions have red. The optional quest-locked toggle previews future setups; real level requirements remain enforced. Advanced settings contains bank maintenance, detailed diagnostics, manual calculations and the training guide.

## Limitations and privacy
Read-only; no game inputs, combat automation, purchases, equipping, direct network requests, telemetry, or credential storage. Bank equipment candidate IDs and scan time are saved per RuneScape character/mode via RuneLite ConfigManager; preferences follow RuneLite's profile and settings-sync policy. The saved bank can be stale and can be forgotten in Advanced settings. Prices are RuneLite cached estimates. Boosts are hypothetical peak estimates, and worn estimates use the best eligible stance, not the actual active stance. Scythe upkeep and Soulreaper stack assumptions are disclosed. Unsupported effects and items are excluded or warned about; this is not an all-gear guarantee or observed XP tracker. Large searches are bounded and cancellable.

## Development and validation
Java 11 target, standard Plugin Hub build. Use a compatible Gradle JDK and run `./gradlew test build`. For manual testing, use `./gradlew run` and follow [RuneLite's Jagex account instructions](https://github.com/runelite/runelite/wiki/Using-Jagex-Accounts). No gameplay automation.

The 0.3.5 development build passed 82 automated tests in 15 suites, with 1,300 numerical reference cases (24 with documented Blood Moon adjustment). See [validation](docs/VALIDATION.md), [budget optimizer](docs/BUDGET-OPTIMIZER.md), [future roadmap](docs/FUTURE-ADDITIONS.md). Numerical fixtures are not live XP measurements.

## Credits and licenses
Original Java code and the [Best DPS](https://github.com/guccifurs/best-dps) shared engine (Noid, pinned revision 1ee5b22ba1475ce31cd671e4c08bf83ab16a9c56) are BSD-2-Clause; their respective copyright notices are retained. Equipment metadata is derived from OSRS Wiki contributors and the Wiki DPS calculator numerical data, not its GPL implementation. The Wiki-derived data is separately marked CC BY-NC-SA 3.0 where applicable; see [third-party notices](THIRD-PARTY-NOTICES.md). The intended distribution is free and noncommercial. Reviewers are asked to confirm the data licensing approach before acceptance. Original AI-assisted icon; no Loadout Lab source or artwork copied. Not affiliated with or endorsed by Jagex, RuneLite, Best DPS or the OSRS Wiki.

AI-assisted development, maintained by Hizumi-Senpai. Please [report issues](https://github.com/Hizumi-Senpai/crab-training-lab/issues) with the item ID, expected behavior and a screenshot without account identifiers. Do not include credentials or bank exports.

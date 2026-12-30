# Changelog

## Next version

- **The Budget view only spends on a real step up.** It used to take any gain,
  however small: with a Helm of Neitiznot and an Ardougne cloak it could suggest
  a Blood Moon helm and a mixed hide cape, 820,000 GP for 0.1% more XP. Now a
  more expensive kit has to give at least 1% more, the same as the gold marks on
  the slider. *No budget limit* still shows the best kit there is.
- **Your Ava's device stays on when you move the budget slider.** From about
  18,000 GP, Ranged swapped it for a mixed hide cape. That gives 10 to 50 more XP
  an hour, but none of your ammunition comes back. The hint on the cape slot
  follows the same rule. Without an Ava's device, the mixed hide cape is still
  suggested.
- **Locked items count as yours.** Capes, void, defenders and other gear locked
  with a trouver parchment weren't recognized, so you were told to buy or earn
  something you already had.
- **The cape slot only glows when it's worth it.** It also did for a cape you'd
  still have to earn that gives a handful of XP, such as the next Ardougne cloak.
  Now a cape you don't have takes at least 1% more XP, or saving ammunition.
- **A shorter cape list for Ranged and Magic.** Capes you don't have are only
  listed if they'd help, and "Not owned" is red like in the other styles.

## 2.1.0 (2026-12-29)

- GP per hour and GP per XP next to XP per hour.
- "What to bring" lists potions, ammunition, runes and charges for 30 minutes,
  1, 2 or 4 hours, in every style.
- Every ammunition in the list shows what it costs per hour, what that saves or
  adds, and GP per XP. Weapons and capes do too when it makes a difference.
- Poisoned ammunition no longer repeats the plain kind. The cheapest one is
  listed, and named, such as "Rune dart(p)".
- All styles share one gear picture, item list, comparison and upkeep, so they
  look and work the same. Ranged and Magic gain the item search and a quick look
  when you click an item.
- Ranged and Magic searches are 4 to 5 times faster and use about a quarter of
  the memory.
- Melee searches are about 8 times faster and use an eighth of the memory.
- Settings are one short list. Options for one kind of gear, such as Soulreaper
  stacks or chinchompa distance, only show up when that gear does. How much of an
  hour you spend fighting can now be set for every style.
- "Costs" shows what each part costs per hour and what it adds up to until your
  target level. "Compare kits by cost" lists a kit that wins twice only once,
  and closes when you press it again.
- The hours to your target count the levels you gain on the way.
- Runes in a rune pouch and ammunition in a quiver count as carried in "What to
  bring".
- Potion and prayer choices are remembered for Ranged and Magic too, also after a
  restart. So is divine or regular super combat.
- Changing worlds no longer resets the rest of your Ranged and Magic settings.
  Chosen ammunition and spell, and unlocks you confirmed, are only cleared for
  another character.
- "Forget saved bank" also shows up when you start on Ranged or Magic.
- Removed tools that repeated the rest of the sidebar: the training costs window,
  training insights, purchase analysis, gear details, the manual DPS calculator
  and the text guide.
- Removed the experimental tools: Progression, AFK gear, AFK profiles and
  Manual casting. Their code is kept on the branch research/experimental-tools.
- Fixed: Budget works when you own no weapon for a melee style yet. It used to
  say "Calculating budget setup" forever.
- Fixed: "What to bring" turns green as soon as you withdraw enough. It used to
  wait for your next XP drop.
- Fixed: a Magic fang or Saradomin's light in your bank counts as owned when a
  staff is priced by its parts.
- Quests and other unlocks are written in words everywhere, such as "Complete The
  Final Dawn".
- After "Forget saved bank", the sidebar tells you to open your bank again.
- Fixed: the runes under "What to bring", and the skills that locked gear needs,
  were listed in a different order each time RuneLite started.

Behind the scenes:

- About 30% less code to review than 2.0.0.
- Every file reads from top to bottom: each method is followed by what it uses,
  and the two sidebar files have chapters.
- The plugin class only tells the story of a game tick. Unlocks, containers and
  prices moved to their own classes.
- One statement per line, and braces around every block.
- A new guide to the code for reviewers, with a check that keeps it true.

## 2.0.0 — release candidate (2026-12-25)

- New look: XP/hr, hours to your goal, max hit, hit chance and DPS at the top,
  with your real rate underneath. Every style shares it.
- The budget slider starts with small steps (1m, 2m, 3m, 5m…) that grow.
  Gold marks show where your gear really improves, and "Next upgrade" jumps there.
- Each style starts at 0 budget, so the marks and "Next upgrade" show what to
  aim for. The chosen view stays the same when you change style.
- The target level is at the top, next to "hours to".
- Only gear you still have to buy or unlock gets a coloured border. A slot
  with a better option shows gold sun rays; changed slots flash briefly.
- Pin gear: click a slot, then "Use" on an item. It stays on while you move the
  budget, and the rest of the kit is built around it. Good for capes and other
  gear you earn instead of buy. Its price is never hidden: the pinned row says
  what is not counted. Click the row to unpin.
- "Allow shared XP" is gone. Styles that split XP are now used only when nothing
  better trains your skill, and the panel says so.
- Larger Plugin Hub icon and a clearer description.
- Fixed: the arrows on the exact budget box stopped working after the slider moved.
- Uncharged items that share a name with the charged version now say so.
- Pins are remembered after closing RuneLite.
- Lighter on the game: quests, prices and the account profile are asked for far
  less often, and moving the budget slider draws the panel once instead of
  three times.
- Worn gear that can't be fully counted is named instead of numbered.
- Settings and extra tools are folded away at the bottom.

## 1.7.0 — release candidate (2026-12-25)

- Budgets load by themselves: once the panel is open, every style and both
  quest-gear choices are worked out in the background and remembered, so the
  slider, style and quest changes answer at once.
- Faster melee budget search with identical kits; large budgets no longer stop
  with "search too large".
- Casting spells and drinking potions no longer restart the calculations.
- Each style keeps its own potion and prayer choice when switching.
- Defence no longer pushes the sidebar to the right, and the gear colour key
  shows "Locked".

Behind the scenes:

- Separate acquisition, candidate, spell and fixed-kit scoring policies.
- Share fixed charge recipes and Crystal/Treads crafting facts.
- Unify seven sidebar search-worker lifecycles.
- Separate progression resource settlement, inventory transitions and
  retained routes from route searching; results and work counts unchanged.
- Faster whole-kit Ranged/Magic economic comparisons with identical results.
- New exact Ranged, Magic and melee whole-kit comparisons: separate searches for
  the four displayed winners. Unlimited budgets now finish.
- Equal-cost winners no longer lose XP to floating-point rounding noise.
- Smaller source: the bundled Best DPS calculator now holds only Gemstone
  Crab rules, checked for exact equality against the full calculator.
- GitHub-backed development, pinned RuneLite dependency and CI.

## 1.6.0 — draft candidate (2026-12-25)

- Add Ranged and Magic alongside melee XP optimization, defensive styles,
  spell and projectile selection, and broader equipment coverage.
- Accelerate candidate searches with exact bounds and cache reuse.
- Add bounded cost previews, experimental progression, AFK and manual
  staff comparisons; explicit assumptions and unknown-cost handling.
- Improve account isolation, cancellation, cached results, and warnings.
- Preserve attribution and independent reference evidence.

Live QA and distribution confirmation pending. See docs/V1.6-DRAFT.md.

## 1.0.0
Initial melee-only Plugin Hub draft submission.

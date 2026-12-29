package com.keida.ctl;

import static com.keida.ctl.OtherStyleOptimizer.*;
import static com.keida.ctl.OtherStyleOptimizerCalls.*;
import static com.keida.ctl.StyleAcquisition.*;
import static com.keida.ctl.StyleAcquisitionCalls.*;
import static com.keida.ctl.StyleScoring.*;

import com.bestdps.calc.PrayerBonuses;
import com.bestdps.data.GearSlot;
import java.util.*;

/** Exact bounded reference search over eligible R/M kits. No XP-only
 * dominance, including across weapons, ammo, spells or partial sets.
 * Exhaustion is an explicit result: never present partial winners as optimal.
 * Explicit Rapid/Accurate where supported; supply assumptions and effect scope
 * still apply; sustain here is continuous offensive prayer duration only.
 */
final class EconomicSearch
{

	static final long DEFAULT_LIMIT = 100_000,
		EXTENDED_LIMIT = 1_000_000;
	static final int DEFAULT_LIVE_PREFIXES = 4096;
	static final int DEFAULT_FRONTIER = 16384;

	static final class Result
	{

		final boolean complete;
		final long visited, scored, compactRejected, branchRejected;
		final int peakPrefixes, frontierBuilds, sharedWeapons;
		final String limitReason;
		final List<WholeKitWinners.StyleKit> options;

		Result(
			boolean complete,
			long visited,
			long scored,
			List<WholeKitWinners.StyleKit> options,
			int peakPrefixes,
			String limitReason,
			int frontierBuilds,
			int sharedWeapons,
			long compactRejected,
			long branchRejected
		)
		{
			this.complete = complete;
			this.visited = visited;
			this.scored = scored;
			this.peakPrefixes = peakPrefixes;
			this.limitReason = limitReason;
			this.frontierBuilds = frontierBuilds;
			this.sharedWeapons = sharedWeapons;
			this.options = List.copyOf(options);
			this.compactRejected = compactRejected;
			this.branchRejected = branchRejected;
		}

		Optional<WholeKitWinners.StyleKit> best(TrainingEconomics.Order order)
		{
			if (!complete)
			{
				return Optional.empty();
			}
			return EconomicFrontier.best(options, order, o -> o.plan.xp, o -> o.plan.cost, o -> o.upkeep);
		}

		Optional<WholeKitWinners.StyleKit> longestPrayer()
		{
			if (!complete)
			{
				return Optional.empty();
			}
			return options
				.stream()
				.filter(o -> !Double.isNaN(o.prayerMinutes))
				.max(
					Comparator.comparingDouble((WholeKitWinners.StyleKit o) -> o.prayerMinutes)
						.thenComparingDouble(o -> o.plan.xp)
						.thenComparingLong(o -> -o.plan.cost)
				);
		}
	}

	private final boolean range, potion, allowLevels;
	private final GearCatalog.Levels lv;
	private final Set<Integer> owned;
	private final Map<Integer, Long> prices;
	private final long budget, limit;
	private final PrayerBonuses prayers;
	private final double uptime;
	private final int selectedAmmo, prayerPoints, drain, selectedWeapon, blessing;
	private final Spell selectedSpell;
	private final boolean autoPrayer, inventoryPrayerBoost, compress;
	private final StyleCandidates.Candidates candidates;
	private final StyleIndex index;
	private final EconomicFrontier<WholeKitWinners.StyleKit> frontier = new EconomicFrontier<>(
		o -> o.plan.xp,
		o -> o.plan.cost,
		o -> o.upkeep,
		o -> o.prayerMinutes
	);
	private long visited, scored, compactRejected, branchRejected;
	private final Map<Item, Map<Spell, SpellCeiling>> ceilings = new HashMap<>();
	private final SpellCeiling.Roll scratch = new SpellCeiling.Roll();
	private int peakPrefixes, frontierBuilds, sharedWeapons;
	private final int liveLimit, frontierLimit;
	private String limitReason = "";
	private boolean exhausted;

	private EconomicSearch(
		boolean range,
		GearCatalog.Levels lv,
		Set<Integer> owned,
		Map<Integer, Long> prices,
		long budget,
		boolean potion,
		PrayerBonuses prayers,
		double uptime,
		int selectedAmmo,
		Spell selectedSpell,
		boolean allowLevels,
		int prayerPoints,
		int drain,
		long limit,
		boolean compress,
		boolean autoPrayer,
		boolean inventoryPrayerBoost,
		int selectedWeapon,
		int liveLimit,
		int frontierLimit
	)
	{
		if (liveLimit <= 0 || frontierLimit <= 0)
		{
			throw new IllegalArgumentException("memory bounds");
		}
		this.liveLimit = liveLimit;
		this.frontierLimit = frontierLimit;
		this.selectedWeapon = selectedWeapon;
		this.autoPrayer = autoPrayer;
		this.inventoryPrayerBoost = inventoryPrayerBoost;
		this.compress = compress;
		if (limit <= 0 || budget < 0)
		{
			throw new IllegalArgumentException("invalid search limits");
		}
		this.range = range;
		this.lv = lv;
		this.owned = Set.copyOf(owned);
		this.prices = scenarioPrices(prices, owned, selectedSpell, lv);
		this.budget = budget;
		this.potion = potion;
		this.prayers = prayers;
		this.uptime = uptime;
		this.selectedAmmo = selectedAmmo;
		this.blessing = blessingPrayer(bestBlessing(this.owned, 0));
		this.selectedSpell = selectedSpell;
		this.allowLevels = allowLevels;
		this.prayerPoints = prayerPoints;
		this.drain = drain;
		this.limit = limit;
		index = StyleIndex.of(range);
		candidates = StyleCandidates.eligibleCandidates(range, lv, this.owned, this.prices, budget, allowLevels);
		if (compress)
		{
			candidates.by.replaceAll((slot, rows) ->
				ReferenceCompression.equivalent(
					rows,
					i ->
					{
						Object key = ReferenceCompression.styleKey(i);
						return key == null || !additiveOrdinary(i) ? null : List.of(key, i.eligible(lv, range));
					},
					i -> candidates.costs.get(i),
					i -> i.gear.getId()
				)
			);
			candidates.by.replaceAll((slot, rows) ->
				ReferenceCompression.equivalent(
					rows,
					i ->
						owned.contains(i.gear.getId()) && i.eligible(lv, range) && candidates.costs.get(i) == 0
							? ReferenceCompression.ownedStyleEffectKey(i)
							: null,
					i -> candidates.costs.get(i),
					i -> i.gear.getId()
				)
			);
			candidates.by.replaceAll((slot, rows) ->
				EconomicCompression.ordinaryFront(
					rows,
					i -> !additiveOrdinary(i) ? null : EconomicCompression.styleStats(i, range),
					i -> List.of(range && (i.mode.equals("A") || i.mode.equals("AM")), i.eligible(lv, range)),
					i -> candidates.costs.get(i),
					i -> i.gear.getId()
				)
			);
		}
	}

	static Result search(
		boolean range,
		GearCatalog.Levels lv,
		Set<Integer> owned,
		Map<Integer, Long> prices,
		long budget,
		boolean potion,
		PrayerBonuses prayers,
		double uptime,
		int selectedAmmo,
		Spell selectedSpell,
		boolean allowLevels,
		int prayerPoints,
		int drain,
		long limit
	)
	{
		return search(range, lv, owned, prices, budget, potion, prayers, uptime, selectedAmmo, selectedSpell, allowLevels, prayerPoints, drain, limit, true);
	}

	static Result search(
		boolean range,
		GearCatalog.Levels lv,
		Set<Integer> owned,
		Map<Integer, Long> prices,
		long budget,
		boolean potion,
		PrayerBonuses prayers,
		double uptime,
		int selectedAmmo,
		Spell selectedSpell,
		boolean allowLevels,
		int prayerPoints,
		int drain,
		long limit,
		boolean compress
	)
	{
		return search(
			range,
			lv,
			owned,
			prices,
			budget,
			potion,
			prayers,
			uptime,
			selectedAmmo,
			selectedSpell,
			allowLevels,
			prayerPoints,
			drain,
			limit,
			compress,
			false,
			false
		);
	}

	static Result search(
		boolean range,
		GearCatalog.Levels lv,
		Set<Integer> owned,
		Map<Integer, Long> prices,
		long budget,
		boolean potion,
		PrayerBonuses prayers,
		double uptime,
		int selectedAmmo,
		Spell selectedSpell,
		boolean allowLevels,
		int prayerPoints,
		int drain,
		long limit,
		boolean compress,
		boolean autoPrayer,
		boolean inventoryPrayerBoost
	)
	{
		return search(
			range,
			lv,
			owned,
			prices,
			budget,
			potion,
			prayers,
			uptime,
			selectedAmmo,
			selectedSpell,
			allowLevels,
			prayerPoints,
			drain,
			limit,
			compress,
			autoPrayer,
			inventoryPrayerBoost,
			0
		);
	}

	static Result search(
		boolean range,
		GearCatalog.Levels lv,
		Set<Integer> owned,
		Map<Integer, Long> prices,
		long budget,
		boolean potion,
		PrayerBonuses prayers,
		double uptime,
		int selectedAmmo,
		Spell selectedSpell,
		boolean allowLevels,
		int prayerPoints,
		int drain,
		long limit,
		boolean compress,
		boolean autoPrayer,
		boolean inventoryPrayerBoost,
		int selectedWeapon
	)
	{
		return search(
			range,
			lv,
			owned,
			prices,
			budget,
			potion,
			prayers,
			uptime,
			selectedAmmo,
			selectedSpell,
			allowLevels,
			prayerPoints,
			drain,
			limit,
			compress,
			autoPrayer,
			inventoryPrayerBoost,
			selectedWeapon,
			DEFAULT_LIVE_PREFIXES,
			DEFAULT_FRONTIER
		);
	}

	static Result search(
		boolean range,
		GearCatalog.Levels lv,
		Set<Integer> owned,
		Map<Integer, Long> prices,
		long budget,
		boolean potion,
		PrayerBonuses prayers,
		double uptime,
		int selectedAmmo,
		Spell selectedSpell,
		boolean allowLevels,
		int prayerPoints,
		int drain,
		long limit,
		boolean compress,
		boolean autoPrayer,
		boolean inventoryPrayerBoost,
		int selectedWeapon,
		int liveLimit,
		int frontierLimit
	)
	{
		return new EconomicSearch(
			range,
			lv,
			owned,
			prices,
			budget,
			potion,
			prayers,
			uptime,
			selectedAmmo,
			selectedSpell,
			allowLevels,
			prayerPoints,
			drain,
			limit,
			compress,
			autoPrayer,
			inventoryPrayerBoost,
			selectedWeapon,
			liveLimit,
			frontierLimit
		).run();
	}

	// Direct-price ordinary purchases never reserve shared crafting
	// materials. Recipe or zero-quote items stay identity-sensitive.
	private boolean additiveOrdinary(Item item)
	{
		int id = item.gear.getId();
		return !CraftingLedger.active(lv) || owns(owned, id) || (!CraftingLedger.recipe(id) && !knownZero(id));
	}

	private boolean visit()
	{
		checkCancelled();
		if (visited >= limit)
		{
			exhausted = true;
			limitReason = "work limit";
			return false;
		}
		visited++;
		return true;
	}

	private static final class WeaponCase
	{

		final Item weapon;
		final List<Item> ammo;
		final List<Spell> spells;
		final long cost;
		final boolean sharedRecipe;

		WeaponCase(Item weapon, List<Item> ammo, List<Spell> spells, long cost, boolean sharedRecipe)
		{
			this.weapon = weapon;
			this.ammo = List.copyOf(ammo);
			this.spells = List.copyOf(spells);
			this.cost = cost;
			this.sharedRecipe = sharedRecipe;
		}
	}

	private static final class Choice
	{

		final Item item;
		final int token;
		final int[] stats;
		final long cost;

		Choice(Item item, int token, int[] stats, long cost)
		{
			this.item = item;
			this.token = token;
			this.stats = stats;
			this.cost = cost;
		}

		List<Integer> key()
		{
			var k = new ArrayList<Integer>();
			k.add(item == null ? 0 : item.gear.getId());
			k.add(token);
			if (stats != null)
			{
				for (int v : stats)
				{
					k.add(v);
				}
			}
			return List.copyOf(k);
		}
	}

	// A budget cutoff indexes the affordable choices without reordering
	// them. This retains the original traversal and tie witnesses while
	// avoiding a separate impossible prefix proposal for every expensive item.
	static final class AffordableChoices
	{

		private final NavigableMap<Long, BitSet> masks = new TreeMap<>();
		private final BitSet empty = new BitSet();
		private final long maximum;

		AffordableChoices(long[] costs)
		{
			var order = new TreeMap<Long, List<Integer>>();
			for (int i = 0; i < costs.length; i++)
			{
				order.computeIfAbsent(costs[i], k -> new ArrayList<>()).add(i);
			}
			maximum = order.isEmpty() ? Long.MIN_VALUE : order.lastKey();
			var mask = new BitSet(costs.length);
			for (var entry : order.entrySet())
			{
				for (int i : entry.getValue())
				{
					mask.set(i);
				}
				masks.put(entry.getKey(), (BitSet) mask.clone());
			}
		}

		// Null means all choices fit; the returned masks are read-only.
		BitSet at(long remaining)
		{
			if (remaining >= maximum)
			{
				return null;
			}
			var e = masks.floorEntry(remaining);
			return e == null ? empty : e.getValue();
		}
	}

	private static final class ChoiceRow
	{

		final List<Choice> choices;
		final AffordableChoices affordable;
		final long minimum;
		final boolean ordinary;
		final int[] maxima;
		final int minimumPrayer;

		ChoiceRow(List<Choice> choices, boolean magic)
		{
			this.choices = choices;
			affordable = new AffordableChoices(
				choices
					.stream()
					.mapToLong(c -> c.cost)
					.toArray()
			);
			minimum = choices
				.stream()
				.mapToLong(c -> c.cost)
				.min()
				.orElse(Long.MAX_VALUE);
			ordinary =
				magic &&
				choices.stream().allMatch(c -> c.item == null || (c.token == 0 && c.stats != null && EconomicCompression.styleStats(c.item, false) != null));
			maxima = new int[] { Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE };
			if (ordinary)
			{
				for (var c : choices)
				{
					for (int i = 0; i < maxima.length; i++)
					{
						maxima[i] = Math.max(maxima[i], c.item == null ? 0 : c.stats[i]);
					}
				}
			}
			minimumPrayer = ordinary
				? choices
						.stream()
						.mapToInt(c -> c.item == null ? 0 : c.stats[2])
						.min()
						.orElse(0)
				: 0;
		}
	}

	private static final class Group
	{

		final List<List<Choice>> choices;
		final List<WeaponCase> weapons = new ArrayList<>();
		final Map<List<Integer>, Map<Item, List<Spell>>> castFronts = new HashMap<>();
		final int dimensions;
		final int[] remainingVoid;
		final long[] minimumSuffix;
		final boolean[] ordinarySuffix;
		final int[][] maximumSuffix;
		final int[] minimumPrayerSuffix;
		final boolean closeVoid;
		final List<ChoiceRow> rows;
		final List<List<ChoiceRow>> partitions;

		Group(List<List<Choice>> choices, int dimensions, boolean magic)
		{
			this.choices = choices;
			this.dimensions = dimensions;
			closeVoid = choices
				.stream()
				.flatMap(Collection::stream)
				.noneMatch(c -> c.item != null && c.token > 0 && c.item.gear.getNormalizedName().contains("void"));
			var indexed = new ArrayList<ChoiceRow>();
			var parts = new ArrayList<List<ChoiceRow>>();
			for (var row : choices)
			{
				indexed.add(new ChoiceRow(row, magic));
				var byToken = new LinkedHashMap<Integer, List<Choice>>();
				for (var c : row)
				{
					byToken.computeIfAbsent(c.token, k -> new ArrayList<>()).add(c);
				}
				var partition = new ArrayList<ChoiceRow>();
				for (var part : byToken.values())
				{
					partition.add(new ChoiceRow(List.copyOf(part), magic));
				}
				parts.add(List.copyOf(partition));
			}
			rows = List.copyOf(indexed);
			partitions = List.copyOf(parts);
			remainingVoid = new int[choices.size() + 1];
			minimumSuffix = new long[choices.size() + 1];
			ordinarySuffix = new boolean[choices.size() + 1];
			ordinarySuffix[choices.size()] = true;
			maximumSuffix = new int[choices.size() + 1][3];
			minimumPrayerSuffix = new int[choices.size() + 1];
			for (int depth = choices.size() - 1; depth >= 0; depth--)
			{
				var row = rows.get(depth);
				minimumSuffix[depth] = CraftingLedger.add(row.minimum, minimumSuffix[depth + 1]);
				ordinarySuffix[depth] = row.ordinary && ordinarySuffix[depth + 1];
				if (ordinarySuffix[depth])
				{
					for (int i = 0; i < 3; i++)
					{
						maximumSuffix[depth][i] = row.maxima[i] + maximumSuffix[depth + 1][i];
					}
					minimumPrayerSuffix[depth] = row.minimumPrayer + minimumPrayerSuffix[depth + 1];
				}
				int mask = remainingVoid[depth + 1];
				for (var c : choices.get(depth))
				{
					mask |= magicVoidBit(c.token);
				}
				remainingVoid[depth] = mask;
			}
		}
	}

	private Result run()
	{
		var groups = new LinkedHashMap<Object, Group>();
		boolean ledger = CraftingLedger.active(lv);
		for (var weapon : candidates.by.getOrDefault(GearSlot.WEAPON, List.of()))
		{
			if (selectedWeapon != 0 && weapon.gear.getId() != selectedWeapon)
			{
				continue;
			}
			if (!visit())
			{
				break;
			}
			if (defenceTraining(lv) && weapon.salamander())
			{
				continue;
			}
			var ammo = new ArrayList<Item>();
			for (var a : index.projectiles(weapon))
			{
				if (candidates.costs.containsKey(a) && (!range || selectedAmmo == 0 || a.gear.getId() == selectedAmmo))
				{
					ammo.add(a);
				}
			}
			if (compress && range && selectedAmmo == 0)
			{
				ammo = new ArrayList<>(EconomicAttackFront.ammo(ammo, prices, lv));
			}
			var spells = range ? List.<Spell>of() : StyleIndex.casts(weapon, lv, selectedSpell);
			if (
				range
					? weapon.selfAmmo()
						? selectedAmmo != 0
						: ammo.isEmpty()
					: weapon.powered()
						? selectedSpell != null || (weapon.salamander() && ammo.isEmpty())
						: spells.isEmpty()
			)
			{
				continue;
			}
			var slots = new ArrayList<GearSlot>();
			for (var slot : GearSlot.values())
			{
				if (
					slot != GearSlot.WEAPON &&
					slot != GearSlot.AMMO &&
					!(slot == GearSlot.SHIELD && weapon.gear.isTwoHanded()) &&
					!candidates.by.getOrDefault(slot, List.of()).isEmpty()
				)
				{
					slots.add(slot);
				}
			}
			if (compress)
			{
				// Combine ordinary additive slots before splitting into
				// special-effect identities. The prefix partition is per
				// weapon and depth; rearranging slots cannot change legality.
				slots.sort(
					Comparator.comparingInt(
						(GearSlot slot) ->
							(int) candidates.by
								.get(slot)
								.stream()
								.filter(
									i ->
										supportsWeapon(i, weapon, range) &&
										(EconomicCompression.styleStats(i, range) == null || !additiveOrdinary(i) || !i.eligible(lv, range))
								)
								.count()
					)
						.thenComparingInt(slot -> candidates.by.get(slot).size())
						.thenComparingInt(Enum::ordinal)
				);
			}
			var kit = new EnumMap<GearSlot, Item>(GearSlot.class);
			kit.put(GearSlot.WEAPON, weapon);
			if (compress)
			{
				var choices = choices(weapon, slots, spells);
				int dims = ReferenceCompression.dimensions(range, weapon);
				// Exact per-slot identities and projected stats/effect tokens.
				// Shared-material costs can depend on weapon, so isolate them.
				boolean sharedRecipe = ledger && CraftingLedger.recipe(weapon.gear.getId()) && !owns(owned, weapon.gear.getId());
				Object key = sharedRecipe
					? weapon
					: List.of(
							dims,
							choices
								.stream()
								.map(rows -> rows.stream().map(Choice::key).collect(java.util.stream.Collectors.toList()))
								.collect(java.util.stream.Collectors.toList())
						);
				var group = groups.computeIfAbsent(key, k -> new Group(choices, dims, !range));
				group.weapons.add(new WeaponCase(weapon, ammo, spells, candidates.costs.get(weapon), sharedRecipe));
			}
			else
			{
				walk(weapon, slots, 0, kit, ammo, spells, candidates.costs.get(weapon));
			}
			if (exhausted)
			{
				break;
			}
		}
		if (compress && !exhausted)
		{
			for (var group : groups.values())
			{
				if (!visit())
				{
					break;
				}
				frontierBuilds++;
				sharedWeapons += group.weapons.size() - 1;
				long min = group.weapons
					.stream()
					.mapToLong(w -> w.sharedRecipe ? 0 : w.cost)
					.min()
					.orElse(Long.MAX_VALUE);
				if (min > budget)
				{
					continue;
				}
				expand(List.of(new Prefix(new EnumMap<>(GearSlot.class), new int[group.dimensions], List.of(), 0)), 0, 0, group, budget - min);
				if (exhausted)
				{
					break;
				}
			}
		}
		return new Result(
			!exhausted,
			visited,
			scored,
			exhausted ? List.of() : frontier.options(),
			peakPrefixes,
			limitReason,
			frontierBuilds,
			sharedWeapons,
			compactRejected,
			branchRejected
		);
	}

	private static int magicVoidBit(int token)
	{
		switch (-token)
		{
			case 11663:
				return 1;
			case 8839:
			case 13072:
				return 2;
			case 8840:
			case 13073:
				return 4;
			case 8842:
				return 8;
			default:
				return 0;
		}
	}

	// Ordinary/elite Void requires the mage helm, top, robe and gloves.
	// When the remaining slots cannot complete the set, its projected
	// stats still apply but its dormant effect identity no longer matters.
	// Raw-ID tokens (locked/unknown pieces) must not be erased.
	static List<Integer> closeMagicVoid(List<Integer> effects, int remaining)
	{
		int mask = remaining;
		boolean seen = false;
		for (int n = 1; n < effects.size(); n += 2)
		{
			int bit = magicVoidBit(effects.get(n));
			mask |= bit;
			seen |= bit != 0;
		}
		if (!seen || mask == 15)
		{
			return effects;
		}
		var out = new ArrayList<Integer>();
		for (int n = 0; n < effects.size(); n += 2)
		{
			if (magicVoidBit(effects.get(n + 1)) == 0)
			{
				out.add(effects.get(n));
				out.add(effects.get(n + 1));
			}
		}
		return List.copyOf(out);
	}

	private static final class Prefix
	{

		final EnumMap<GearSlot, Item> kit;
		final int[] stats;
		final List<Integer> effects;
		final long cost;

		Prefix(EnumMap<GearSlot, Item> kit, int[] stats, List<Integer> effects, long cost)
		{
			this.kit = kit;
			this.stats = stats;
			this.effects = effects;
			this.cost = cost;
		}
	}

	private ReferenceCompression.Projection projection(Item i, Item weapon, List<Spell> spells)
	{
		return i != null && i.eligible(lv, range) && additiveOrdinary(i) ? ReferenceCompression.projection(i, range, weapon, spells) : null;
	}

	/** Complete local fronts before expanding. If a layer reaches its
	 * resident cap, recurse on that batch and continue the input stream.
	 * Losing cross-batch dominance only adds work; it never removes a
	 * feasible kit. Parent/child batches share the same work counter. */
	private List<List<Choice>> choices(Item weapon, List<GearSlot> slots, List<Spell> spells)
	{
		var choices = new ArrayList<List<Choice>>();
		for (var slot : slots)
		{
			checkCancelled();
			var rows = new ArrayList<Item>();
			var projections = new HashMap<Item, ReferenceCompression.Projection>();
			for (var i : candidates.by.get(slot))
			{
				if (supportsWeapon(i, weapon, range))
				{
					rows.add(i);
					projections.put(i, projection(i, weapon, spells));
				}
			}
			rows = new ArrayList<>(
				EconomicCompression.ordinaryFront(
					rows,
					i ->
					{
						var p = projections.get(i);
						return p == null ? null : p.stats;
					},
					i ->
					{
						var p = projections.get(i);
						return p == null ? i : Integer.valueOf(p.token);
					},
					i -> candidates.costs.get(i),
					i -> i.gear.getId()
				)
			);
			var local = new ArrayList<Choice>();
			boolean fill = false;
			for (var i : rows)
			{
				var p = projections.get(i);
				long cost = candidates.costs.get(i);
				// Shared recipes have non-additive capital costs. Their exact
				// identities remain in the key, but omit their independent
				// valuations from this direct-cost lower bound.
				if (CraftingLedger.active(lv) && CraftingLedger.recipe(i.gear.getId()) && !owns(owned, i.gear.getId()))
				{
					cost = 0;
				}
				local.add(new Choice(i, p == null ? i.gear.getId() : p.token, p == null ? null : p.stats, cost));
				if (p != null && p.token == 0 && EconomicCompression.freeNonnegative(p.stats, cost))
				{
					fill = true;
				}
			}
			if (!fill)
			{
				local.add(new Choice(null, 0, null, 0));
			}
			choices.add(List.copyOf(local));
		}
		return List.copyOf(choices);
	}

	private Map<Item, List<Spell>> castFront(Group group, Item shield, Item neck)
	{
		int id = tomeRune(shield); // only rune supply / matching tome effect enters Cast
		int n = neck == null ? 0 : neck.gear.getId();
		int element = Set.of(34407, 34413, 34419, 34425, 34428).contains(n) ? n : 0;
		return group.castFronts.computeIfAbsent(List.of(id, element), k ->
		{
			var ordinary = new ArrayList<EconomicAttackFront.Cast>();
			var keep = new HashMap<Item, List<Spell>>();
			for (var w : group.weapons)
			{
				var spells = new ArrayList<Spell>();
				keep.put(w.weapon, spells);
				for (var spell : w.spells)
				{
					if (!w.sharedRecipe && EconomicAttackFront.ordinary(w.weapon, spell, lv))
					{
						ordinary.add(new EconomicAttackFront.Cast(w.weapon, spell, w.cost, shield, neck, prices, uptime, lv, potion));
					}
					else
					{
						spells.add(spell);
					}
				}
			}
			for (var c : EconomicAttackFront.casts(ordinary))
			{
				keep.get(c.weapon).add(c.spell);
			}
			keep.replaceAll((w, spells) -> List.copyOf(spells));
			return Map.copyOf(keep);
		});
	}

	/** Only exact effect-bearing identities may share a completed block.
	 * Reviewed ordinary items contribute additive stats and no resources.
	 * Preserve a representative kit and independently optimistic coordinates. */
	private static final class LeafBlock
	{

		final Prefix representative;
		int count,
			maxAccuracy = Integer.MIN_VALUE,
			maxDamage = Integer.MIN_VALUE,
			maxPrayer = Integer.MIN_VALUE,
			minPrayer = Integer.MAX_VALUE;
		long minCost = Long.MAX_VALUE;
		final Map<Item, Set<Spell>> rejected = new HashMap<>();

		LeafBlock(Prefix p)
		{
			representative = p;
		}

		void add(Prefix p, int a, int d, int prayer)
		{
			count++;
			minCost = Math.min(minCost, p.cost);
			maxAccuracy = Math.max(maxAccuracy, a);
			maxDamage = Math.max(maxDamage, d);
			maxPrayer = Math.max(maxPrayer, prayer);
			minPrayer = Math.min(minPrayer, prayer);
		}
	}

	private Map<Prefix, LeafBlock> leafBounds(List<Prefix> layer, Group group)
	{
		if (range || allowLevels || layer.size() < 8 || frontier.size() == 0 || drain < 0)
		{
			return Map.of();
		}
		var blocks = new HashMap<List<Long>, LeafBlock>();
		var index = new IdentityHashMap<Prefix, LeafBlock>();
		for (var p : layer)
		{
			checkCancelled();
			var key = new ArrayList<Long>();
			int a = 0,
				d = 0,
				prayer = 0;
			boolean ready = true;
			// Relative bands preserve useful groups at both small and
			// very large budgets; never round the actual capital bound.
			long step = Math.max(1, Long.highestOneBit(p.cost) >>> 2);
			key.add(p.cost & -step);
			for (var i : p.kit.values())
			{
				if (!i.eligible(lv, false))
				{
					ready = false;
					break;
				}
				if (EconomicCompression.styleStats(i, false) == null)
				{
					key.add((long) i.gear.getId());
				}
				a += i.gear.getOffensive().getMagic();
				d += i.gear.getBonuses().getMagicDamage();
				prayer += i.gear.getBonuses().getPrayer();
			}
			if (!ready)
			{
				continue;
			}
			var b = blocks.computeIfAbsent(key, k -> new LeafBlock(p));
			b.add(p, a, d, prayer);
			index.put(p, b);
		}
		for (var b : blocks.values())
		{
			if (b.count < 8)
			{
				continue;
			}
			var kit = new EnumMap<>(b.representative.kit);
			var casts = castFront(group, kit.get(GearSlot.SHIELD), kit.get(GearSlot.NECK));
			boolean restoreBoost =
				inventoryPrayerBoost ||
				kit
					.values()
					.stream()
					.anyMatch(i -> PrayerSupply.equippedBoost(i.gear.getId()));
			for (var w : group.weapons)
			{
				if (w.sharedRecipe || w.spells.isEmpty() || !w.weapon.eligible(lv, false))
				{
					continue;
				}
				long cost = CraftingLedger.add(b.minCost, w.cost);
				if (cost == Long.MAX_VALUE || cost > budget || b.minPrayer + blessing + w.weapon.gear.getBonuses().getPrayer() <= -30)
				{
					continue;
				}
				kit.put(GearSlot.WEAPON, w.weapon);
				int bonus = b.maxPrayer + blessing + w.weapon.gear.getBonuses().getPrayer();
				double sustain = PrayerSustain.minutes(prayerPoints, drain, bonus);
				double restore = autoPrayer
					? PrayerSupply.gpPerHour(
							prices.getOrDefault(2434, 0L),
							prayerPoints,
							drain,
							bonus,
							restoreBoost || PrayerSupply.equippedBoost(w.weapon.gear.getId())
						)
					: 0;
				for (var spell : casts.get(w.weapon))
				{
					if (!EconomicAttackFront.ordinary(w.weapon, spell, lv) || !spell.allowed(w.weapon, lv, kit))
					{
						continue;
					}
					if (!visit())
					{
						return Map.of();
					}
					var ceiling = ceilings
						.computeIfAbsent(w.weapon, k -> new EnumMap<>(Spell.class))
						.computeIfAbsent(spell, k -> SpellCeiling.create(w.weapon, k, lv, potion, prayers, uptime));
					if (ceiling == null)
					{
						continue;
					}
					double xp = ceiling.evaluate(
						new State(
							kit,
							b.maxAccuracy + w.weapon.gear.getOffensive().getMagic(),
							b.maxDamage + w.weapon.gear.getBonuses().getMagicDamage(),
							cost
						),
						scratch
					);
					if (!Double.isFinite(xp) || xp <= 0)
					{
						continue;
					}
					double upkeep = TrainingResources.styleCost(kit, false, lv, potion, uptime, scratch.ticks, spell, prices, null) + restore;
					if (Double.isFinite(upkeep))
					{
						upkeep = Math.max(0, upkeep - Math.max(1e-7, 8 * Math.ulp(upkeep)));
					}
					if (frontier.covered(xp + 1e-7, cost, upkeep, sustain))
					{
						b.rejected.computeIfAbsent(w.weapon, k -> EnumSet.noneOf(Spell.class)).add(spell);
					}
				}
				kit.remove(GearSlot.WEAPON);
			}
		}
		return index;
	}

	private void expand(List<Prefix> layer, int depth, int ancestors, Group group, long accessoryBudget)
	{
		if (exhausted)
		{
			return;
		}
		if (ancestors + layer.size() > liveLimit)
		{
			exhausted = true;
			limitReason = "prefix memory limit";
			return;
		}
		peakPrefixes = Math.max(peakPrefixes, ancestors + layer.size());
		if (depth == group.choices.size())
		{
			var bounds = leafBounds(layer, group);
			if (exhausted)
			{
				return;
			}
			for (var prefix : layer)
			{
				var bound = bounds.get(prefix);
				var castOptions = range ? Map.<Item, List<Spell>>of() : castFront(group, prefix.kit.get(GearSlot.SHIELD), prefix.kit.get(GearSlot.NECK));
				for (var w : group.weapons)
				{
					if (exhausted)
					{
						return;
					}
					if (!w.sharedRecipe && w.cost > budget - prefix.cost)
					{
						continue;
					}
					if (!w.spells.isEmpty() && castOptions.get(w.weapon).isEmpty())
					{
						continue;
					}
					prefix.kit.put(GearSlot.WEAPON, w.weapon);
					long total = CraftingLedger.active(lv) ? kitCost(prefix.kit, owned, prices, lv) : CraftingLedger.add(prefix.cost, w.cost);
					if (total != Long.MAX_VALUE && total <= budget)
					{
						if ((range && !w.weapon.selfAmmo()) || w.weapon.salamander())
						{
							for (var a : w.ammo)
							{
								if (exhausted)
								{
									return;
								}
								prefix.kit.put(GearSlot.AMMO, a);
								evaluate(prefix.kit, null, total);
							}
							prefix.kit.remove(GearSlot.AMMO);
						}
						else if (w.spells.isEmpty())
						{
							evaluate(prefix.kit, null, total);
						}
						else
						{
							for (var spell : castOptions.get(w.weapon))
							{
								if (exhausted)
								{
									return;
								}
								if (bound != null && bound.rejected.getOrDefault(w.weapon, Set.of()).contains(spell))
								{
									branchRejected++;
									continue;
								}
								evaluate(prefix.kit, spell, total);
							}
						}
					}
					prefix.kit.remove(GearSlot.WEAPON);
				}
			}
			return;
		}
		// For Magic without active Void alternatives, different effect
		// tokens cannot dominate across a slot. Complete one token
		// partition at a time instead of interleaving all of them.
		if (!range && group.remainingVoid[0] == 0 && group.closeVoid)
		{
			for (var choices : group.partitions.get(depth))
			{
				expandChoices(layer, depth, ancestors, group, accessoryBudget, choices);
				if (exhausted)
				{
					return;
				}
			}
		}
		else
		{
			expandChoices(layer, depth, ancestors, group, accessoryBudget, group.rows.get(depth));
		}
	}

	/** For a wholly stat-only remaining suffix, use independent maximum
	 * accuracy/damage/prayer and minimum capital, plus the unchanged
	 * fixed spell/repair context. All four objectives must be covered
	 * for every feasible attack. Unknown effects or charge modes fall back.
	 * Maxima need not be simultaneously attainable: that only loosens the bound. */
	private boolean coveredSuffix(Prefix prefix, Group group, ChoiceRow row, int depth)
	{
		if (range || allowLevels || !row.ordinary || !group.ordinarySuffix[depth + 1] || frontier.size() == 0 || row.choices.size() < 3)
		{
			return false;
		}
		int a = row.maxima[0] + group.maximumSuffix[depth + 1][0];
		int d = row.maxima[1] + group.maximumSuffix[depth + 1][1];
		int prayer = blessing + row.maxima[2] + group.maximumSuffix[depth + 1][2];
		int minPrayer = blessing + row.minimumPrayer + group.minimumPrayerSuffix[depth + 1];
		boolean restoreBoost = inventoryPrayerBoost;
		for (var i : prefix.kit.values())
		{
			if (!i.eligible(lv, false))
			{
				return false;
			}
			a += i.gear.getOffensive().getMagic();
			d += i.gear.getBonuses().getMagicDamage();
			prayer += i.gear.getBonuses().getPrayer();
			minPrayer += i.gear.getBonuses().getPrayer();
			restoreBoost |= PrayerSupply.equippedBoost(i.gear.getId());
		}
		long accessory = CraftingLedger.add(prefix.cost, CraftingLedger.add(row.minimum, group.minimumSuffix[depth + 1]));
		var kit = new EnumMap<>(prefix.kit);
		var casts = castFront(group, kit.get(GearSlot.SHIELD), kit.get(GearSlot.NECK));
		for (var w : group.weapons)
		{
			checkCancelled();
			long capital = CraftingLedger.add(accessory, w.sharedRecipe ? 0 : w.cost);
			if (capital == Long.MAX_VALUE || capital > budget)
			{
				continue;
			}
			if (w.sharedRecipe || w.spells.isEmpty() || !w.weapon.eligible(lv, false))
			{
				return false;
			}
			kit.put(GearSlot.WEAPON, w.weapon);
			if (minPrayer + w.weapon.gear.getBonuses().getPrayer() <= -30 || drain < 0)
			{
				return false;
			}
			int bonus = prayer + w.weapon.gear.getBonuses().getPrayer();
			double sustain = PrayerSustain.minutes(prayerPoints, drain, bonus);
			double restore = autoPrayer
				? PrayerSupply.gpPerHour(
						prices.getOrDefault(2434, 0L),
						prayerPoints,
						drain,
						bonus,
						restoreBoost || PrayerSupply.equippedBoost(w.weapon.gear.getId())
					)
				: 0;
			for (var spell : casts.get(w.weapon))
			{
				checkCancelled();
				if (!spell.allowed(w.weapon, lv, kit))
				{
					continue;
				}
				if (!EconomicAttackFront.ordinary(w.weapon, spell, lv))
				{
					return false;
				}
				var ceiling = ceilings
					.computeIfAbsent(w.weapon, k -> new EnumMap<>(Spell.class))
					.computeIfAbsent(spell, k -> SpellCeiling.create(w.weapon, k, lv, potion, prayers, uptime));
				if (ceiling == null)
				{
					return false;
				}
				double xp = ceiling.evaluate(
					new State(kit, a + w.weapon.gear.getOffensive().getMagic(), d + w.weapon.gear.getBonuses().getMagicDamage(), capital),
					scratch
				);
				if (!Double.isFinite(xp) || xp <= 0)
				{
					return false;
				}
				double upkeep = TrainingResources.styleCost(kit, false, lv, potion, uptime, scratch.ticks, spell, prices, null) + restore;
				// A margin protects FP boundaries; NaN is stable because
				// only reviewed non-resource accessories are omitted.
				if (Double.isFinite(upkeep))
				{
					upkeep = Math.max(0, upkeep - Math.max(1e-7, 8 * Math.ulp(upkeep)));
				}
				if (!frontier.covered(xp + 1e-7, capital, upkeep, sustain))
				{
					return false;
				}
			}
		}
		return true;
	}

	private void expandChoices(List<Prefix> layer, int depth, int ancestors, Group group, long accessoryBudget, ChoiceRow row)
	{
		var choices = row.choices;
		var next = new LinkedHashMap<List<Integer>, List<Prefix>>();
		int retained = 0;
		int remaining = liveLimit - ancestors - layer.size();
		if (remaining <= 0)
		{
			exhausted = true;
			limitReason = "prefix memory limit";
			return;
		}
		// Reclaim unused capacity of earlier layers; reserve at least a
		// proportional share for each remaining depth.
		int cap = Math.max(1, remaining / (group.choices.size() - depth));
		for (var prefix : layer)
		{
			// Even an unlimited budget cannot admit a saturated sum.
			long remainingCost = Math.min(accessoryBudget, Long.MAX_VALUE - 1) - prefix.cost;
			long tail = group.minimumSuffix[depth + 1];
			if (tail > remainingCost || row.minimum > remainingCost - tail)
			{
				if (!visit())
				{
					return;
				}
				continue;
			}
			remainingCost -= tail;
			if (coveredSuffix(prefix, group, row, depth))
			{
				if (!visit())
				{
					return;
				}
				branchRejected++;
				continue;
			}
			var affordable = row.affordable.at(remainingCost);
			// Charge one work visit for the indexed rejection, and one for
			// each proposed affordable prefix. No limit or memory cap changes.
			if (affordable != null && !visit())
			{
				return;
			}
			for (
				int i = affordable == null ? 0 : affordable.nextSetBit(0);
				i >= 0 && i < choices.size();
				i = affordable == null ? i + 1 : affordable.nextSetBit(i + 1)
			)
			{
				var choice = choices.get(i);
				if (!visit())
				{
					return;
				}
				long sum = CraftingLedger.add(prefix.cost, choice.cost);
				if (sum == Long.MAX_VALUE || sum > accessoryBudget)
				{
					continue;
				}
				int[] stats = prefix.stats;
				var effects = prefix.effects;
				if (choice.item != null)
				{
					if (choice.token != 0)
					{
						var ids = new ArrayList<>(effects);
						ids.add(choice.item.gear.getSlot().ordinal());
						ids.add(choice.token);
						effects = List.copyOf(ids);
					}
					if (choice.stats != null)
					{
						stats = stats.clone();
						ReferenceCompression.accumulate(stats, choice.stats);
					}
				}
				if (!range && group.closeVoid)
				{
					effects = closeMagicVoid(effects, group.remainingVoid[depth + 1]);
				}
				var front = next.computeIfAbsent(effects, k -> new ArrayList<>());
				boolean dominated = false;
				if (sum != Long.MAX_VALUE)
				{
					for (var prior : front)
					{
						checkCancelled();
						if (prior.cost <= sum && EconomicCompression.covers(prior.stats, stats))
						{
							dominated = true;
							break;
						}
					}
					if (dominated)
					{
						continue;
					}
					final int[] v = stats;
					int before = front.size();
					front.removeIf(prior -> prior.cost != Long.MAX_VALUE && sum <= prior.cost && EconomicCompression.covers(v, prior.stats));
					retained -= before - front.size();
				}
				var selected = new EnumMap<>(prefix.kit);
				if (choice.item != null)
				{
					selected.put(choice.item.gear.getSlot(), choice.item);
				}
				front.add(new Prefix(selected, stats, effects, sum));
				retained++;
				if (retained >= cap)
				{
					expand(flatten(next), depth + 1, ancestors + layer.size(), group, accessoryBudget);
					if (exhausted)
					{
						return;
					}
					next.clear();
					retained = 0;
				}
			}
		}
		if (retained > 0)
		{
			expand(flatten(next), depth + 1, ancestors + layer.size(), group, accessoryBudget);
		}
	}

	private static List<Prefix> flatten(Map<List<Integer>, List<Prefix>> groups)
	{
		var all = new ArrayList<Prefix>();
		for (var group : groups.values())
		{
			all.addAll(group);
		}
		return all;
	}

	private void walk(Item weapon, List<GearSlot> slots, int n, EnumMap<GearSlot, Item> kit, List<Item> ammo, List<Spell> spells, long sum)
	{
		if (!visit())
		{
			return;
		}
		boolean ledger = CraftingLedger.active(lv);
		if (!ledger && sum > budget)
		{
			return;
		}
		if (n == slots.size())
		{
			long cost = kitCost(kit, owned, prices, lv);
			if (cost == Long.MAX_VALUE || cost > budget)
			{
				return;
			}
			if ((range && !weapon.selfAmmo()) || weapon.salamander())
			{
				for (var a : ammo)
				{
					if (exhausted)
					{
						break;
					}
					kit.put(GearSlot.AMMO, a);
					evaluate(kit, null, cost);
				}
				kit.remove(GearSlot.AMMO);
			}
			else if (spells.isEmpty())
			{
				evaluate(kit, null, cost);
			}
			else
			{
				for (var spell : spells)
				{
					if (exhausted)
					{
						break;
					}
					evaluate(kit, spell, cost);
				}
			}
			return;
		}
		var slot = slots.get(n);
		var choices = candidates.by.getOrDefault(slot, List.of());
		// Empty is dominated only by a ready, free, stat-only option that
		// supports this weapon. Never replace a set/effect choice this way.
		boolean fill =
			compress &&
			choices
				.stream()
				.anyMatch(
					i ->
						supportsWeapon(i, weapon, range) &&
						i.eligible(lv, range) &&
						additiveOrdinary(i) &&
						EconomicCompression.freeNonnegative(EconomicCompression.styleStats(i, range), candidates.costs.get(i))
				);
		if (!fill)
		{
			walk(weapon, slots, n + 1, kit, ammo, spells, sum);
		}
		for (var item : choices)
		{
			if (exhausted)
			{
				break;
			}
			if (!supportsWeapon(item, weapon, range))
			{
				continue;
			}
			long next = CraftingLedger.add(sum, candidates.costs.get(item));
			if (!ledger && next > budget)
			{
				continue;
			}
			kit.put(slot, item);
			walk(weapon, slots, n + 1, kit, ammo, spells, next);
		}
		kit.remove(slot);
	}

	private void evaluate(Map<GearSlot, Item> kit, Spell spell, long cost)
	{
		if (range && !defenceTraining(lv))
		{
			evaluate(kit, spell, cost, RangedStance.RAPID);
			if (!exhausted && !kit.get(GearSlot.WEAPON).salamander())
			{
				evaluate(kit, spell, cost, RangedStance.ACCURATE);
			}
		}
		else
		{
			evaluate(kit, spell, cost, RangedStance.AUTO);
		}
	}

	private void evaluate(Map<GearSlot, Item> kit, Spell spell, long cost, RangedStance stance)
	{
		if (!visit())
		{
			return;
		}
		// Reviewed direct casts only. A compact covered result
		// needs no Loadout, request or immutable Plan allocation. Materialize
		// every surviving candidate through the authoritative scorer.
		if (compress && !range && !allowLevels && frontier.size() > 0 && EconomicAttackFront.ordinary(kit.get(GearSlot.WEAPON), spell, lv))
		{
			var w = kit.get(GearSlot.WEAPON);
			var ceiling = ceilings
				.computeIfAbsent(w, k -> new EnumMap<>(Spell.class))
				.computeIfAbsent(spell, k -> SpellCeiling.create(w, k, lv, potion, prayers, uptime));
			if (ceiling != null)
			{
				int a = 0,
					d = 0,
					bonus = 0;
				boolean ready = true,
					restoreBoost = inventoryPrayerBoost;
				for (var i : kit.values())
				{
					ready &= i.eligible(lv, false);
					a += i.gear.getOffensive().getMagic();
					d += i.gear.getBonuses().getMagicDamage();
					bonus += i.gear.getBonuses().getPrayer();
					restoreBoost |= PrayerSupply.equippedBoost(i.gear.getId());
				}
				if (ready && spell.allowed(w, lv, kit))
				{
					double x = ceiling.evaluate(new State(kit, a, d, cost), scratch);
					if (Double.isFinite(x) && x > 0)
					{
						bonus += blessing;
						double restore = autoPrayer ? PrayerSupply.gpPerHour(prices.getOrDefault(2434, 0L), prayerPoints, drain, bonus, restoreBoost) : 0;
						double u = TrainingResources.styleCost(kit, false, lv, potion, uptime, scratch.ticks, spell, prices, null) + restore;
						double duration = PrayerSustain.minutes(prayerPoints, drain, bonus);
						// Strict margin makes compact rejection conservative
						// around floating-point ties. Full scorer owns ties.
						if (frontier.covered(x + 1e-7, cost, u, duration))
						{
							compactRejected++;
							return;
						}
					}
				}
			}
		}
		var p = score(kit, range, lv, potion, prayers, uptime, spell, cost, prices, allowLevels, stance);
		if (p == null || !Double.isFinite(p.xp) || p.xp <= 0)
		{
			return;
		}
		scored++;
		int bonus = p.kit
			.values()
			.stream()
			.mapToInt(i -> i.gear.getBonuses().getPrayer())
			.sum();
		if (freeAmmoSlot(p, range))
		{
			bonus += blessing;
		}
		boolean restoreBoost =
			inventoryPrayerBoost ||
			p.kit
				.values()
				.stream()
				.anyMatch(i -> PrayerSupply.equippedBoost(i.gear.getId()));
		double restore = autoPrayer ? PrayerSupply.gpPerHour(prices.getOrDefault(2434, 0L), prayerPoints, drain, bonus, restoreBoost) : 0;
		frontier.add(new WholeKitWinners.StyleKit(p, PrayerSustain.minutes(prayerPoints, drain, bonus), p.upkeep + restore));
		if (frontier.size() > frontierLimit)
		{
			exhausted = true;
			limitReason = "result frontier memory limit";
		}
	}
}

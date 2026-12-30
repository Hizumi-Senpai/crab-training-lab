package com.keida.ctl;

import static com.keida.ctl.StyleAcquisition.*;
import static com.keida.ctl.StyleCandidates.eligibleCandidates;
import static com.keida.ctl.StyleScoring.*;

import com.bestdps.calc.*;
import com.bestdps.data.*;
import com.keida.ctl.GearCatalog.Levels;
import java.util.*;
import net.runelite.api.gameval.ItemID;

/** Finds the best Ranged and Magic kits. It also holds the tables of their gear, and the rules for what fits together. */
final class OtherStyleOptimizer
{
	static final Map<Integer, Item> ITEMS = load("ranged-magic-preview.tsv");
	static final Map<Integer, Item> THROWN = load("thrown-weapons.tsv");
	private static final Set<Integer> NOTABLE_LOCKED = Tables.ids("notable-locked");
	private static final Set<Integer> ANCIENT_STAVES = Tables.ids("ancient-staves");
	static final Set<Integer> SUPPLIES = Tables.ids("supplies");
	static final Set<Integer> OWNED_QUEST_PROJECTILES = Tables.ids("quest-projectiles");

	static final class Item
	{
		final String mode;
		final GearItem gear;
		final int id;
		final GearSlot slot;
		final String plainName;
		final int r, m, d, a, h;
		final Map<String, Integer> extra;
		final String policy;
		/** Special effects, see {@link GearTraits}. */
		final long traits;

		Item(String[] v)
		{
			mode = v[0];
			r = Integer.parseInt(v[8]);
			m = Integer.parseInt(v[9]);
			d = Integer.parseInt(v[10]);
			a = Integer.parseInt(v[11]);
			h = Integer.parseInt(v[12]);
			id = Integer.parseInt(v[1]);
			slot = GearSlot.valueOf(v[3].toUpperCase(Locale.ROOT));
			var ex = new HashMap<String, Integer>();
			if (v.length > 17 && !v[17].equals("-"))
			{
				for (String part : v[17].split(","))
				{
					String[] kv = part.split("=");
					ex.put(kv[0], Integer.parseInt(kv[1]));
				}
			}
			extra = Map.copyOf(ex);
			policy = v.length > 18 ? v[18] : "legacy";
			gear = new GearItem(
				id,
				v[2],
				v[7],
				slot,
				v[4],
				Integer.parseInt(v[5]),
				v[6].equals("1"),
				new StatBlock(0, 0, 0, Integer.parseInt(v[15]), Integer.parseInt(v[13]), 0, 0, 0, 0),
				StatBlock.ZERO,
				new StatBlock(
					0,
					0,
					0,
					0,
					0,
					v.length > 19 ? Integer.parseInt(v[19]) : 0,
					Integer.parseInt(v[14]),
					Integer.parseInt(v[16]),
					v.length > 20 ? Integer.parseInt(v[20]) : 0
				)
			);
			plainName = gear.getNormalizedName();
			traits = GearTraits.of(this);
		}

		boolean matches(boolean range)
		{
			return mode.equals("B") || mode.equals(range ? "R" : "M") || (range && mode.equals("A")) || mode.equals("AM");
		}

		// Items are shared between threads. Both caches are safe: they hold one value that anyone would work out the
		// same.
		private int runeMask = -1;
		private Permit permit;

		private static final class Permit
		{
			final Levels levels;
			final boolean allowed;

			Permit(Levels levels, boolean allowed)
			{
				this.levels = levels;
				this.allowed = allowed;
			}
		}

		boolean eligible(Levels l, boolean range)
		{
			if (!matches(range))
			{
				return false;
			}
			var p = permit;
			if (p == null || p.levels != l)
			{
				permit = p = new Permit(l, EquipmentRequirements.permits(l, a, 0, d, r, m, h, extra, false));
			}
			return p.allowed;
		}

		// Level previews do not raise the player's damage-calculation stats.
		boolean previewEligible(Levels l, boolean range, boolean allowLevels)
		{
			if (!allowLevels && (eligible(l, range) || Pins.at(l, slot) != id))
			{
				return eligible(l, range);
			}
			return matches(range) && EquipmentRequirements.permits(l, a, 0, d, r, m, h, extra, true);
		}

		private static int actual(Levels l, String key)
		{
			return EquipmentRequirements.actual(l, key);
		}

		private static void missing(List<String> out, String name, int required, int actual)
		{
			if (required > actual)
			{
				out.add(required + " " + name + " (you: " + actual + ")");
			}
		}

		String missingRequirements(Levels l)
		{
			var out = new ArrayList<String>();
			missing(out, "Ranged", r, l.ranged);
			missing(out, "Magic", m, l.magic);
			missing(out, "Defence", d, l.defence);
			missing(out, "Attack", a, l.attack);
			missing(out, "Hitpoints", h, l.hp);
			extra
				.entrySet()
				.stream()
				.sorted(Map.Entry.comparingByKey())
				.forEach(e ->
				{
					if (actual(l, e.getKey()) < e.getValue())
					{
						out.add(EquipmentRequirements.missing(e.getKey(), e.getValue(), l));
					}
				});
			return String.join(", ", out);
		}

		String requirements()
		{
			var out = new ArrayList<String>();
			if (r > 0)
			{
				out.add(r + " Ranged");
			}
			if (m > 0)
			{
				out.add(m + " Magic");
			}
			if (d > 0)
			{
				out.add(d + " Defence");
			}
			if (a > 0)
			{
				out.add(a + " Attack");
			}
			if (h > 0)
			{
				out.add(h + " Hitpoints");
			}
			new TreeMap<>(extra).forEach((key, value) -> out.add(EquipmentRequirements.describe(key, value)));
			return out.isEmpty() ? "No modeled level requirement" : String.join(", ", out);
		}

		boolean ancientStaff()
		{
			return ANCIENT_STAVES.contains(gear.getId());
		}

		/** Charged and uncharged versions share a name. */
		String kind()
		{
			return gear.getName() + (gear.getVersion().equals("Uncharged") ? " (uncharged)" : "");
		}

		/** So do poisoned ones, which cost different amounts. Named like in the game: "Rune dart(p+)". */
		String label()
		{
			return kind() + (gear.getVersion().startsWith("Poison") ? "(" + gear.getVersion().replace("Poison", "p") + ")" : "");
		}

		boolean rewardCape()
		{
			return gear.getSlot() == GearSlot.CAPE && ownedOnly();
		}

		String capeUnlock()
		{
			int id = gear.getId();
			if (id >= 13121 && id <= 13124)
			{
				return "Ardougne diary tier " + (id - 13120);
			}
			if (id == 10498 || id == 10499)
			{
				return "Animal Magnetism";
			}
			if (id == 22109)
			{
				return "Dragon Slayer II and Vorkath head";
			}
			if (Set.of(28947, 28951, 28955, 28902).contains(id))
			{
				return "Fortis Colosseum; charge/bless separately";
			}
			if (Set.of(21791, 21793, 21795).contains(id))
			{
				return "Mage Arena II";
			}
			if (id == 34633)
			{
				return "Mage Arena II and Pete Kayer final challenge";
			}
			if (id == ItemID.SOUL_CAPE_RED || id == ItemID.SOUL_CAPE_BLUE)
			{
				return "Soul Wars reward · 70 Prayer";
			}
			if (id == 27374)
			{
				return "Ava’s assembler and Masori crafting materials";
			}
			if (Set.of(2412, 2413, 2414).contains(id))
			{
				return "Mage Arena I";
			}
			if (extra.size() > 12)
			{
				return "99 in every skill";
			}
			return requirements();
		}

		boolean salamander()
		{
			return gear.getCategory().equalsIgnoreCase("Salamander");
		}

		boolean chin()
		{
			return gear.getCategory().equalsIgnoreCase("Chinchompas");
		}

		boolean powered()
		{
			return salamander() || gear.getCategory().equals("Powered Staff") || gear.getCategory().equals("Powered Book");
		}

		boolean thrown()
		{
			return gear.getSlot() == GearSlot.WEAPON && (gear.getCategory().equals("Thrown") || chin()) && !blowpipe() && !ralos();
		}

		boolean atlatl()
		{
			return gear.getId() == 29000 || gear.getId() == 29305;
		}

		boolean ralos()
		{
			return gear.getId() == 28919 || gear.getId() == 28922;
		}

		boolean revenantBow()
		{
			return gear.getId() == 22550 || gear.getId() == 27655;
		}

		boolean venator()
		{
			return Set.of(27610, 27612, 30434, 30436).contains(gear.getId());
		}

		boolean corruptedBow()
		{
			return gear.getNormalizedName().startsWith("bow of faerdhinen (c)");
		}

		boolean selfAmmo()
		{
			return thrown() || ralos() || revenantBow() || corruptedBow() || Set.of(25865, 25867, 23983).contains(gear.getId());
		}

		boolean woodenPipe()
		{
			int id = gear.getId();
			return id == 31575 || id == 31579 || id == 31583;
		}

		boolean blowpipe()
		{
			return gear.getId() == 12926 || gear.getId() == 28688 || woodenPipe();
		}

		boolean ownedOnly()
		{
			if (policy.equals("buy"))
			{
				return false;
			}
			if (policy.equals("owned") || policy.equals("worn"))
			{
				return true;
			}
			return powered() || blowpipe() || Set.of(10499, 22109, 12788, 11771, 11770, 21791, 21793, 21795, 1135, 31097).contains(gear.getId());
		}
	}

	static Levels futureLevels(Levels real, boolean include)
	{
		if (!include)
		{
			return real;
		}
		var extra = new HashMap<>(real.extra);
		extra.put("leviathan", 1);
		extra.put("duke", 1);
		extra.put("elves", 1);
		extra.put("roving", 1);
		return real.with(extra);
	}

	static int bestBlessing(Set<Integer> owned, int worn)
	{
		return owned
			.stream()
			.filter(BLESSINGS::containsKey)
			.sorted(
				Comparator.comparingInt((Integer id) -> blessingPrayer(id))
					.reversed()
					.thenComparingInt(id -> id == worn ? 0 : 1)
					.thenComparingInt(Integer::intValue)
			)
			.findFirst()
			.orElse(0);
	}

	// Blessings sit in the ammo slot but aren't ammunition.
	static final Map<Integer, String> BLESSINGS = Map.ofEntries(
		Map.entry(20235, "Ancient blessing"),
		Map.entry(20220, "Holy blessing"),
		Map.entry(20229, "Honourable blessing"),
		Map.entry(20226, "Peaceful blessing"),
		Map.entry(20223, "Unholy blessing"),
		Map.entry(20232, "War blessing"),
		Map.entry(22941, "Rada's blessing 1"),
		Map.entry(22943, "Rada's blessing 2"),
		Map.entry(22945, "Rada's blessing 3"),
		Map.entry(22947, "Rada's blessing 4")
	);

	static int blessingPrayer(int id)
	{
		return id == 22947 ? 2 : id == 22941 ? 0 : BLESSINGS.containsKey(id) ? 1 : 0;
	}

	static boolean freeAmmoSlot(Plan p, boolean range)
	{
		return p != null && ((!range && !p.kit.get(GearSlot.WEAPON).salamander()) || internalAmmo(p) || p.kit.get(GearSlot.WEAPON).selfAmmo());
	}

	static boolean internalAmmo(Plan p)
	{
		return p != null && p.kit.get(GearSlot.WEAPON).blowpipe();
	}

	static boolean capeImproves(Plan base, Plan candidate, boolean range)
	{
		if (base == null || candidate == null)
		{
			return false;
		}
		Item weapon = base.kit.get(GearSlot.WEAPON),
			now = base.kit.get(GearSlot.CAPE),
			other = candidate.kit.get(GearSlot.CAPE);
		boolean collects = range && collectsAmmo(weapon) && !quiver(now) && !quiver(other);
		if (collects && savesAmmo(now) != savesAmmo(other))
		{
			return savesAmmo(other);
		}
		if (Math.round(candidate.xp) > Math.round(base.xp))
		{
			return true;
		}
		if (Math.round(candidate.xp) < Math.round(base.xp))
		{
			return false;
		}
		if (Double.isFinite(base.upkeep) && Double.isFinite(candidate.upkeep) && Math.round(candidate.upkeep) < Math.round(base.upkeep))
		{
			return true;
		}
		// Even without cached ammo prices, verified recovery can improve running cost.
		return collects && recovery(other) < recovery(now) && !skillCapeRecovery(now) && !skillCapeRecovery(other);
	}

	/** A cape that has to be earned first only gets a hint for at least this much more XP, or for saving ammunition. */
	static final double WORTH_EARNING = 1.01;

	static boolean worthEarning(Plan base, Plan candidate, boolean range)
	{
		return (
			capeImproves(base, candidate, range) &&
			(candidate.xp >= base.xp * WORTH_EARNING ||
				(range && savesAmmo(candidate.kit.get(GearSlot.CAPE)) && !savesAmmo(base.kit.get(GearSlot.CAPE))))
		);
	}

	/** Whether a cape can bring back what this weapon fires. */
	private static boolean collectsAmmo(Item weapon)
	{
		return (
			!weapon.chin() &&
			!weapon.salamander() &&
			!weapon.plainName.startsWith("karil's ") &&
			(!weapon.selfAmmo() || weapon.thrown())
		);
	}

	static boolean savesAmmo(Item cape)
	{
		return recovery(cape) < 1;
	}

	static double recovery(Item cape)
	{
		if (cape == null)
		{
			return 1;
		}
		int id = cape.id;
		if (Set.of(22109, 21898, 27374, 27363).contains(id))
		{
			return .20;
		}
		if (Set.of(10499, 13337, 9756, 9757, 13342).contains(id))
		{
			return .28;
		}
		if (id == 10498)
		{
			return .40;
		}
		return 1;
	}

	static boolean quiver(Item cape)
	{
		return cape != null && Set.of(28947, 28951, 28955, 28902).contains(cape.id);
	}

	static boolean skillCapeRecovery(Item cape)
	{
		return cape != null && Set.of(9756, 9757, 13342).contains(cape.id);
	}

	static boolean supportsWeapon(Item i, Item w)
	{
		return supportsWeapon(i, w, true);
	}

	static Item wornProjectile(Item w, Item cape, int primary, int secondary, int choice)
	{
		if (w == null || w.selfAmmo() || w.blowpipe())
		{
			return null;
		}
		Item a = ITEMS.get(primary),
			b = quiver(cape) ? ITEMS.get(secondary) : null;
		// Actual ammo-slot priority takes precedence over a hypothetical manual supply choice.
		if (b != null && !b.plainName.contains("arrow") && !b.plainName.contains("bolt"))
		{
			b = null;
		}
		Item fired = compatibleAmmo(a, w) ? a : compatibleAmmo(b, w) ? b : null;
		return fired != null && (choice == 0 || fired.id == choice) ? fired : null;
	}

	static boolean compatibleAmmo(Item ammo, Item weapon)
	{
		return ammo != null && weapon != null && RangedAmmo.strengthApplies(ammo.gear, weapon.gear);
	}

	static boolean notableLocked(Item item)
	{
		return NOTABLE_LOCKED.contains(item.id);
	}

	static boolean improves(Plan base, List<Plan> alternatives)
	{
		return base != null && alternatives.stream().anyMatch(p -> Math.round(p.xp) > Math.round(base.xp));
	}

	static List<Plan> slotAlternatives(
		Plan base,
		GearSlot slot,
		boolean range,
		Levels lv,
		Set<Integer> owned,
		Map<Integer, Long> prices,
		long budget,
		boolean potion,
		PrayerBonuses prayers,
		double uptime,
		boolean allowLevels
	)
	{
		if (
			base == null ||
			slot == GearSlot.WEAPON ||
			(slot == GearSlot.AMMO && base.kit.get(GearSlot.WEAPON).selfAmmo()) ||
			(slot == GearSlot.SHIELD && base.kit.get(GearSlot.WEAPON).gear.isTwoHanded())
		)
		{
			return List.of();
		}
		var out = new ArrayList<Plan>();
		for (var item : StyleIndex.of(range).slot(slot))
		{
			if (OWNED_QUEST_PROJECTILES.contains(item.id) && !owns(owned, item.id))
			{
				continue;
			}
			if (
				!supportsWeapon(item, base.kit.get(GearSlot.WEAPON), range) ||
				item.slot != slot ||
				item == base.kit.get(slot) ||
				!item.previewEligible(lv, range, allowLevels)
			)
			{
				continue;
			}
			var kit = new EnumMap<GearSlot, Item>(GearSlot.class);
			kit.putAll(base.kit);
			kit.put(slot, item);
			var costKit = new EnumMap<GearSlot, Item>(kit);
			if (slot != GearSlot.CAPE && manualCape(base, owned))
			{
				costKit.remove(GearSlot.CAPE);
			}
			long cost = kitCost(costKit, owned, scenarioPrices(prices, owned, base.spell, lv), lv);
			if (cost == Long.MAX_VALUE || cost > budget || (budget == 0 && !owns(owned, item.id) && item.slot != GearSlot.AMMO))
			{
				continue;
			}
			var result = score(kit, range, lv, potion, prayers, uptime, base.spell, cost, prices, allowLevels);
			if (result != null)
			{
				out.add(result);
			}
		}
		out.sort(
			Comparator.comparingDouble((Plan q) -> q.xp)
				.reversed()
				.thenComparingLong(q -> q.cost)
		);
		return List.copyOf(out);
	}

	static boolean manualCape(Plan p, Set<Integer> owned)
	{
		var cape = p.kit.get(GearSlot.CAPE);
		return cape != null && cape.rewardCape() && !owns(owned, cape.id);
	}

	static List<Plan> rewardCapeAlternatives(
		Plan base,
		boolean range,
		Levels lv,
		Set<Integer> owned,
		Map<Integer, Long> prices,
		long budget,
		boolean potion,
		PrayerBonuses prayers,
		double uptime,
		boolean allowLevels
	)
	{
		var out = new ArrayList<Plan>();
		if (base == null)
		{
			return out;
		}
		for (var item : StyleIndex.of(range).slot(GearSlot.CAPE))
		{
			if (
				!supportsWeapon(item, base.kit.get(GearSlot.WEAPON), range) ||
				!item.rewardCape() ||
				!item.previewEligible(lv, range, allowLevels) ||
				owns(owned, item.id) ||
				item == base.kit.get(GearSlot.CAPE)
			)
			{
				continue;
			}
			var kit = new EnumMap<GearSlot, Item>(GearSlot.class);
			kit.putAll(base.kit);
			kit.remove(GearSlot.CAPE);
			long cost = kitCost(kit, owned, scenarioPrices(prices, owned, base.spell, lv), lv);
			if (cost == Long.MAX_VALUE || cost > budget)
			{
				continue;
			}
			kit.put(GearSlot.CAPE, item);
			var plan = score(kit, range, lv, potion, prayers, uptime, base.spell, cost, prices, allowLevels);
			if (plan != null)
			{
				out.add(plan);
			}
		}
		out.sort(
			Comparator.comparingDouble((Plan p) -> p.xp)
				.reversed()
				.thenComparing(p -> p.kit.get(GearSlot.CAPE).gear.getName())
		);
		return out;
	}

	static Map<Integer, Item> load(String resource)
	{
		Map<Integer, Item> out = new LinkedHashMap<>();
		for (var row : Tables.rows(resource))
		{
			insert(out, new Item(row));
		}
		return Collections.unmodifiableMap(out);
	}

	static void insert(Map<Integer, Item> rows, Item item)
	{
		var gear = item.gear;
		if (
			gear.getId() <= 0 ||
			!Set.of("R", "M", "A", "AM", "B").contains(item.mode) ||
			!Set.of("owned", "buy", "legacy", "worn").contains(item.policy) ||
			(gear.getSlot() == GearSlot.WEAPON && gear.getSpeed() <= 0) ||
			rows.putIfAbsent(gear.getId(), item) != null
		)
		{
			throw new IllegalArgumentException("Invalid or duplicate style row " + gear.getId());
		}
	}

	static int godCape(Item cape)
	{
		if (cape == null)
		{
			return 0;
		}
		switch (cape.id)
		{
			case 2412:
			case 21791:
			case 21776:
				return 1;
			case 2413:
			case 21793:
			case 21784:
				return 2;
			case 2414:
			case 21795:
			case 21780:
				return 3;
			default:
				return 0;
		}
	}

	static Levels godScenario(Levels lv, boolean sara, boolean guthix, boolean zam, boolean charge)
	{
		if (lv == null)
		{
			return null;
		}
		var extra = new HashMap<>(lv.extra);
		extra.put("ctl_god_1", sara ? 1 : 0);
		extra.put("ctl_god_2", guthix ? 1 : 0);
		extra.put("ctl_god_3", zam ? 1 : 0);
		extra.put("ctl_god_charge", charge ? 1 : 0);
		return lv.with(extra);
	}

	static boolean hopperApplies(Map<GearSlot, Item> kit)
	{
		var w = kit.get(GearSlot.WEAPON);
		return hopper(kit) && w != null && !w.gear.isTwoHanded() && w.gear.getCategory().equalsIgnoreCase("Crossbow");
	}

	static boolean hopper(Map<GearSlot, Item> kit)
	{
		var shield = kit.get(GearSlot.SHIELD);
		return shield != null && shield.id == 32879;
	}

	static Levels skillCapeRecoveryScenario(Levels lv, boolean upgraded)
	{
		if (lv == null)
		{
			return null;
		}
		var extra = new HashMap<>(lv.extra);
		extra.put("ctl_skillcape_vorkath", upgraded ? 1 : 0);
		return lv.with(extra);
	}

	static double recovery(Item cape, Levels lv)
	{
		if (skillCapeRecovery(cape) && lv.has("ctl_skillcape_vorkath"))
		{
			return .20;
		}
		if (!quiver(cape))
		{
			return recovery(cape);
		}
		int rate = lv.get("ctl_quiver_recovery");
		return rate == 80 ? .20 : rate == 72 ? .28 : 1;
	}

	static long crystalArmourPieces(Map<GearSlot, Item> kit)
	{
		return kit
			.values()
			.stream()
			.filter(i ->
			{
				String n = i.plainName;
				return n.startsWith("crystal helm") || n.startsWith("crystal body") || n.startsWith("crystal legs");
			})
			.count();
	}

	static Levels upkeepScenario(Levels lv, int recovery, int hits)
	{
		if (lv == null)
		{
			return null;
		}
		var extra = new HashMap<>(lv.extra);
		extra.put("ctl_quiver_recovery", recovery);
		extra.put("ctl_crystal_hits", hits);
		return lv.with(extra);
	}

	static Levels defenceTraining(Levels lv, boolean enabled)
	{
		if (lv == null)
		{
			return null;
		}
		var extra = new HashMap<>(lv.extra);
		if (enabled)
		{
			extra.put("ctl_defence_training", 1);
		}
		else
		{
			extra.remove("ctl_defence_training");
		}
		return lv.with(extra);
	}

	static PrayerBonuses prayers(boolean range, int prayer, int defence, boolean rigour, boolean augury, boolean deadeye, boolean vigour, boolean on)
	{
		if (!on)
		{
			return PrayerBonuses.NONE;
		}
		double r =
			rigour && prayer >= 74 && defence >= 70
				? 1.20
				: deadeye && prayer >= 62
					? 1.18
					: prayer >= 44 && !deadeye
						? 1.15
						: prayer >= 26
							? 1.10
							: prayer >= 8
								? 1.05
								: 1;
		double m =
			augury && prayer >= 77 && defence >= 70
				? 1.25
				: vigour && prayer >= 63
					? 1.18
					: prayer >= 45 && !vigour
						? 1.15
						: prayer >= 27
							? 1.10
							: prayer >= 9
								? 1.05
								: 1;
		return range
			? new PrayerBonuses(1, 1, r, r == 1.20 ? 1.23 : r, 1, 0)
			: new PrayerBonuses(1, 1, 1, 1, m, m == 1.25 ? 4 : m == 1.18 ? 3 : m == 1.15 ? 2 : m == 1.10 ? 1 : 0);
	}

	static boolean barrowsSet(Map<GearSlot, Item> kit, String family)
	{
		for (var slot : List.of(GearSlot.WEAPON, GearSlot.HEAD, GearSlot.BODY, GearSlot.LEGS))
		{
			var i = kit.get(slot);
			if (i == null || !i.plainName.startsWith(family + " "))
			{
				return false;
			}
		}
		return true;
	}

	static boolean damned(Map<GearSlot, Item> kit)
	{
		var n = kit.get(GearSlot.NECK);
		return n != null && Set.of(12851, 12853).contains(n.id);
	}

	static double barrowsRepair(Map<GearSlot, Item> kit, double uptime)
	{
		double sum = 0;
		for (var i : kit.values())
		{
			if (i.plainName.startsWith("ahrim's ") || i.plainName.startsWith("karil's "))
			{
				switch (i.slot)
				{
					case WEAPON:
						sum += 100000;
						break;
					case HEAD:
						sum += 60000;
						break;
					case BODY:
						sum += 90000;
						break;
					case LEGS:
						sum += 80000;
						break;
					default:
						break;
				}
			}
		}
		return (sum / 15) * uptime;
	}

	static Levels atlatlBoost(Levels lv, boolean on)
	{
		if (!on)
		{
			return lv;
		}
		var extra = new HashMap<>(lv.extra);
		extra.put("ctl_atlatl_boost", 1);
		return lv.with(extra);
	}

	// Cached bits: air, water, earth, fire. No other rune is ever supplied.
	static boolean suppliesRune(Item staff, int rune)
	{
		int bit = rune == 556 ? 1 : rune == 555 ? 2 : rune == 557 ? 4 : rune == 554 ? 8 : 0;
		if (bit == 0)
		{
			return false;
		}
		int mask = staff.runeMask;
		if (mask < 0)
		{
			mask =
				(resolveRuneSupply(staff, 556) ? 1 : 0) |
				(resolveRuneSupply(staff, 555) ? 2 : 0) |
				(resolveRuneSupply(staff, 557) ? 4 : 0) |
				(resolveRuneSupply(staff, 554) ? 8 : 0);
			staff.runeMask = mask;
		}
		return (mask & bit) != 0;
	}

	private static boolean resolveRuneSupply(Item staff, int rune)
	{
		String n = staff.plainName;
		if (staff.id == 30634)
		{
			return rune == 554 || rune == 555;
		}
		if (staff.id == 21006)
		{
			return rune == 555;
		}
		for (String family : List.of("air", "water", "earth", "fire", "mist", "dust", "mud", "smoke", "steam", "lava"))
		{
			if (!(n.equals("staff of " + family) || n.startsWith(family + " battlestaff") || n.startsWith("mystic " + family + " staff")))
			{
				continue;
			}
			switch (family)
			{
				case "air":
					return rune == 556;
				case "water":
					return rune == 555;
				case "earth":
					return rune == 557;
				case "fire":
					return rune == 554;
				case "mist":
					return rune == 556 || rune == 555;
				case "dust":
					return rune == 556 || rune == 557;
				case "mud":
					return rune == 555 || rune == 557;
				case "smoke":
					return rune == 556 || rune == 554;
				case "steam":
					return rune == 555 || rune == 554;
				case "lava":
					return rune == 557 || rune == 554;
				default:
					return false;
			}
		}
		return false;
	}

	static int tomeRune(Item i)
	{
		return i == null ? 0 : tomeRune(i.id);
	}

	static int tomeRune(int id)
	{
		return id == 20714 ? 554 : id == 25574 ? 555 : id == 30064 ? 557 : 0;
	}

	static int tomePage(int id)
	{
		return id == 20714 ? 20718 : id == 25574 ? 25578 : id == 30064 ? 30068 : 0;
	}

	static double price(Map<Integer, Long> prices, int id)
	{
		long p = prices.getOrDefault(id, 0L);
		return p > 0 ? p : Double.NaN;
	}

	/** The best kit of every weapon at every price up to the budget. */
	static StyleFrontier frontier(
		boolean range,
		Levels lv,
		Set<Integer> owned,
		Map<Integer, Long> prices,
		long budget,
		boolean potion,
		PrayerBonuses prayers,
		double uptime,
		int selectedAmmo,
		Spell selectedSpell,
		boolean allowLevels,
		XpSearchGuard guard
	)
	{
		prices = scenarioPrices(prices, owned, selectedSpell, lv);
		var candidates = eligibleCandidates(range, lv, owned, prices, budget, allowLevels);
		boolean ledger = CraftingLedger.active(lv);
		var fronts = new HashMap<AccessoryContext, List<State>>();
		var out = new ArrayList<List<Plan>>();
		for (var w : candidates.by.getOrDefault(GearSlot.WEAPON, List.of()))
		{
			long wc = candidates.costs.getOrDefault(w, Long.MAX_VALUE);
			if (wc > budget || (defenceTraining(lv) && w.salamander()) || (w.selfAmmo() && selectedAmmo != 0) || (w.powered() && selectedSpell != null))
			{
				continue;
			}
			var ammunition = Collections.<Item>singletonList(null);
			if ((range && !w.selfAmmo()) || w.salamander())
			{
				ammunition = new ArrayList<>(StyleIndex.of(range).projectiles(w));
				ammunition.removeIf(a -> !candidates.costs.containsKey(a) || (range && selectedAmmo != 0 && a.id != selectedAmmo));
				ammunition.sort(Comparator.comparingInt(a -> -a.gear.getBonuses().getRangedStrength()));
			}
			var spells = range || w.powered() ? Collections.<Spell>singletonList(null) : StyleIndex.casts(w, lv, selectedSpell);
			// Strongest first: once there's a good kit, most others can be skipped.
			var best = new TreeMap<Long, Plan>();
			for (var spell : spells)
			{
				var context = new AccessoryContext(w, spell, range, ledger, owned);
				boolean priced = context.recipeWeapon != 0;
				var states = fronts.get(context);
				if (states == null)
				{
					states = accessories(w, context.relevant, priced ? wc : 0, priced, range, lv, owned, prices, budget, ledger, candidates, guard);
					guard.keep(states.size());
					fronts.put(context, states);
				}
				for (var ammo : ammunition)
				{
					var attack = new State(Map.of(), 0, 0, 0).add(w, priced ? 0 : wc, range);
					if (ammo != null)
					{
						attack = attack.add(ammo, 0, range);
					}
					// The most XP a block of similar kits can reach, by asking the scorer about the top of the block.
					var ceilings = new HashMap<Long, Double>();
					for (var accessories : states)
					{
						checkCancelled();
						guard.work(1);
						if (accessories.cost + attack.cost > budget)
						{
							break;
						}
						var cheaper = best.floorEntry(accessories.cost + attack.cost);
						State kit = null;
						if (cheaper != null)
						{
							long block = accessories.block(attack, context.relevant);
							var ceiling = ceilings.get(block);
							if (ceiling == null)
							{
								kit = accessories.with(attack);
								var top = score(kit.topOfBlock(range), range, lv, potion, prayers, uptime, spell, 0, prices, allowLevels);
								ceilings.put(block, (ceiling = top == null ? Double.NEGATIVE_INFINITY : top.xp));
							}
							if (ceiling < cheaper.getValue().xp - 1e-8)
							{
								continue;
							}
						}
						if (kit == null)
						{
							kit = accessories.with(attack);
						}
						var plan = score(kit.kit, range, lv, potion, prayers, uptime, spell, kit.cost, prices, allowLevels);
						if (plan == null || (cheaper != null && !better(plan, cheaper.getValue())))
						{
							continue;
						}
						best.put(plan.cost, plan);
						best.tailMap(plan.cost, false)
							.values()
							.removeIf(dearer -> !better(dearer, plan));
					}
				}
			}
			if (!best.isEmpty())
			{
				out.add(List.copyOf(best.values()));
			}
		}
		return new StyleFrontier(budget, out);
	}

	static boolean defenceTraining(Levels lv)
	{
		return lv.has("ctl_defence_training");
	}

	/**
	 * Every combination of accessories worth its price for this kind of attack. The weapon only counts if it shares
	 * crafting materials with them.
	 */
	static List<State> accessories(
		Item w,
		long relevant,
		long wc,
		boolean priced,
		boolean range,
		Levels lv,
		Set<Integer> owned,
		Map<Integer, Long> prices,
		long budget,
		boolean ledger,
		StyleCandidates.Candidates candidates,
		XpSearchGuard guard
	)
	{
		var empty = new State(Map.of(GearSlot.WEAPON, w), 0, 0, 0);
		List<State> states = List.of(new State(empty.kit, 0, 0, wc));
		for (var slot : GearSlot.values())
		{
			var options = candidates.by.getOrDefault(slot, List.of());
			if (options.isEmpty() || slot == GearSlot.WEAPON || slot == GearSlot.AMMO || (slot == GearSlot.SHIELD && w.gear.isTwoHanded()))
			{
				continue;
			}
			var local = new ArrayList<State>();
			for (var i : options)
			{
				if (supportsWeapon(i, w, range))
				{
					local.add(empty.add(i, candidates.costs.get(i), range));
				}
			}
			var next = new ArrayList<State>();
			if (!StyleCandidates.forced(candidates.by, slot, lv))
			{
				next.addAll(states);
			}
			var choices = prune(local, relevant, ledger, owned, false);
			for (var st : states)
			{
				for (var choice : choices)
				{
					checkCancelled();
					guard.work(1);
					var i = choice.kit.get(slot);
					if (ledger && CraftingLedger.recipe(i.id) && !owns(owned, i.id))
					{
						var made = st.add(i, 0, range);
						var parts = new EnumMap<GearSlot, Item>(made.kit);
						if (!priced)
						{
							parts.remove(GearSlot.WEAPON);
						}
						long total = kitCost(parts, owned, prices, lv);
						if (total != Long.MAX_VALUE && total <= budget)
						{
							next.add(new State(made.kit, made.accuracy, made.damage, total, made.repair, made.traits));
						}
					}
					else if (choice.cost != Long.MAX_VALUE && choice.cost <= budget - st.cost)
					{
						next.add(st.add(i, choice.cost, range));
					}
				}
			}
			guard.keep(next.size());
			// Boots are the last thing that can share materials, and gloves the last piece of a set.
			boolean settled = slot == GearSlot.FEET || slot == GearSlot.RING;
			states = prune(next, relevant, ledger && !settled, owned, slot == GearSlot.HANDS || settled);
		}
		return List.copyOf(states);
	}

	static final class State
	{
		private static final int BLOCK = 48;
		private static final Map<List<Integer>, Item> BOOTS = new java.util.concurrent.ConcurrentHashMap<>();
		final Map<GearSlot, Item> kit;
		final int accuracy, damage, repair;
		final long cost, traits;

		State(Map<GearSlot, Item> k, int a, int d, long c)
		{
			this(k, a, d, c, 0);
		}

		State(Map<GearSlot, Item> k, int a, int d, long c, int repair)
		{
			this(
				k,
				a,
				d,
				c,
				repair,
				k
					.values()
					.stream()
					.mapToLong(i -> i.traits)
					.sum()
			);
		}

		private State(Map<GearSlot, Item> k, int a, int d, long c, int repair, long traits)
		{
			kit = k;
			accuracy = a;
			damage = d;
			cost = c;
			this.repair = repair;
			this.traits = traits;
		}

		// Moon pieces in the lowest three bits, then a bit per Barrows slot and one for unknown wear.
		boolean noMoreRepairsThan(State s)
		{
			return (repair & 7) <= (s.repair & 7) && (repair & ~7 & ~s.repair) == 0;
		}

		private static int repair(Item item)
		{
			String n = item.plainName;
			if (n.startsWith("blue moon ") || n.startsWith("eclipse moon "))
			{
				return 1;
			}
			if (n.startsWith("ahrim's ") || n.startsWith("karil's "))
			{
				return 1 << (3 + item.slot.ordinal());
			}
			if (n.contains("amulet of the damned"))
			{
				return 1 << 16;
			}
			return 0;
		}

		/** Kits with the same relevant traits and nearly the same stats are in one block. */
		long block(State attack, long relevant)
		{
			return (
				(GearTraits.withoutUnfinishedSets(traits & relevant) << 20) ^
				((long) (Math.floorDiv(accuracy + attack.accuracy, BLOCK) + 512) << 10) ^
				(Math.floorDiv(damage + attack.damage, BLOCK) + 128)
			);
		}

		/** These accessories with a weapon and its ammunition. */
		State with(State attack)
		{
			var k = new EnumMap<GearSlot, Item>(kit);
			k.putAll(attack.kit);
			return new State(k, accuracy + attack.accuracy, damage + attack.damage, cost + attack.cost, repair + attack.repair, traits);
		}

		/** This kit in boots that lift it to the best stats of its block. Boots have no special effects. */
		Map<GearSlot, Item> topOfBlock(boolean range)
		{
			var top = new EnumMap<GearSlot, Item>(kit);
			top.remove(GearSlot.FEET);
			int a = (Math.floorDiv(accuracy, BLOCK) + 1) * BLOCK - 1,
				d = (Math.floorDiv(damage, BLOCK) + 1) * BLOCK - 1;
			for (var i : top.values())
			{
				a -= accuracy(i, range);
				d -= damage(i, kit, range);
			}
			top.put(
				GearSlot.FEET,
				BOOTS.computeIfAbsent(List.of(a, d), k ->
					StyleWinnerSearch.synthetic("B", "stats only", "feet", k.get(0), k.get(1), k.get(0), k.get(1), k.get(1))
				)
			);
			return top;
		}

		private static int accuracy(Item i, boolean range)
		{
			var stats = i.gear.getOffensive();
			return range ? stats.getRanged() : stats.getMagic();
		}

		private static int damage(Item i, Map<GearSlot, Item> kit, boolean range)
		{
			var stats = i.gear.getBonuses();
			return !range ? stats.getMagicDamage() : kit.get(GearSlot.WEAPON).atlatl() ? stats.getStrength() : stats.getRangedStrength();
		}

		State add(Item i, long price, boolean range)
		{
			var k = new EnumMap<GearSlot, Item>(GearSlot.class);
			k.putAll(kit);
			k.put(i.slot, i);
			return new State(k, accuracy + accuracy(i, range), damage + damage(i, k, range), cost + price, repair + repair(i), traits + i.traits);
		}
	}

	/**
	 * Drops every kit that a cheaper or equally cheap one matches or beats. Only kits with the same relevant traits are
	 * compared.
	 */
	static List<State> prune(List<State> states, long relevant, boolean materialAware, Set<Integer> owned, boolean setsClosed)
	{
		states.sort(
			Comparator.comparingLong((State s) -> s.cost)
				.thenComparing(Comparator.comparingInt((State s) -> s.accuracy).reversed())
				.thenComparing(Comparator.comparingInt((State s) -> s.damage).reversed())
		);
		var kept = new ArrayList<State>();
		if (states.isEmpty())
		{
			return kept;
		}
		int low = Integer.MAX_VALUE,
			high = Integer.MIN_VALUE;
		for (var s : states)
		{
			low = Math.min(low, s.accuracy);
			high = Math.max(high, s.accuracy);
		}
		var groups = new HashMap<Long, Dominance>();
		int width = high - low + 1;
		for (var s : states)
		{
			checkCancelled();
			var group = groups.computeIfAbsent(frontierKey(s, relevant, materialAware, owned, setsClosed), k -> new Dominance(width));
			if (group.keep(s, high - s.accuracy + 1))
			{
				kept.add(s);
			}
		}
		return kept;
	}

	static void checkCancelled()
	{
		if (Thread.currentThread().isInterrupted())
		{
			throw new java.util.concurrent.CancellationException();
		}
	}

	/** The kits kept so far with the same relevant traits. Kits arrive by price, then by falling accuracy. */
	private static final class Dominance
	{
		/** Best damage of all cheaper kits, by accuracy rank (a Fenwick tree of maximums). */
		final int[] cheaper;
		/** Kits at the current price. Running costs decide between those. */
		final Map<Long, List<State>> samePrice = new HashMap<>();
		long cost = -1;

		Dominance(int width)
		{
			cheaper = new int[width + 1];
			Arrays.fill(cheaper, Integer.MIN_VALUE);
		}

		boolean keep(State s, int pos)
		{
			if (cost != s.cost)
			{
				for (var kits : samePrice.values())
				{
					for (var prior : kits)
					{
						int rank = pos + s.accuracy - prior.accuracy;
						for (int i = rank; i < cheaper.length; i += i & -i)
						{
							cheaper[i] = Math.max(cheaper[i], prior.damage);
						}
					}
				}
				samePrice.clear();
				cost = s.cost;
			}
			for (int i = pos; i > 0; i -= i & -i)
			{
				if (cheaper[i] >= s.damage)
				{
					return false;
				}
			}
			var alike = samePrice.computeIfAbsent(s.traits & GearTraits.RUNNING_COST, k -> new ArrayList<>());
			for (var prior : alike)
			{
				if (prior.damage >= s.damage && prior.noMoreRepairsThan(s))
				{
					return false;
				}
			}
			alike.add(s);
			return true;
		}
	}

	private static long frontierKey(State s, long relevant, boolean materialAware, Set<Integer> owned, boolean setsClosed)
	{
		// Crafted crystal armour and Confliction gauntlets share materials with other pieces, whatever the weapon.
		long key = s.traits & (materialAware ? relevant | GearTraits.CRYSTAL | GearTraits.CONFLICTION : relevant);
		if (setsClosed)
		{
			key = GearTraits.withoutUnfinishedSets(key);
		}
		if (!materialAware)
		{
			return key;
		}
		var feet = s.kit.get(GearSlot.FEET);
		key |= (long) (feet == null ? 0 : Math.max(0, treadsMask(feet.id))) << 40;
		int shift = 48;
		for (var slot : List.of(GearSlot.HEAD, GearSlot.BODY, GearSlot.LEGS))
		{
			var piece = s.kit.get(slot);
			if (piece != null && crystalComponent(piece.id) && !owns(owned, piece.id))
			{
				key |= (long) (owned.contains(inactiveCrystal(piece.id)) ? 1 : 2) << shift;
			}
			shift += 2;
		}
		return key;
	}

	static boolean better(Plan p, Plan old)
	{
		if (p == null)
		{
			return false;
		}
		if (old == null || p.xp > old.xp + 1e-8)
		{
			return true;
		}
		if (Math.abs(p.xp - old.xp) >= 1e-8)
		{
			return false;
		}
		if (p.cost != old.cost)
		{
			return p.cost < old.cost;
		}
		if (Double.isFinite(p.upkeep) && (!Double.isFinite(old.upkeep) || p.upkeep < old.upkeep))
		{
			return true;
		}
		if (Double.isFinite(old.upkeep) && (!Double.isFinite(p.upkeep) || old.upkeep < p.upkeep))
		{
			return false;
		}
		return p.kit.containsKey(GearSlot.CAPE) && !old.kit.containsKey(GearSlot.CAPE);
	}

	static Levels chinDistance(Levels lv, int distance)
	{
		if (lv == null)
		{
			return null;
		}
		var ex = new HashMap<>(lv.extra);
		ex.put("ctl_chin_distance", Math.max(1, Math.min(7, distance)));
		return lv.with(ex);
	}

	static boolean supportsWeapon(Item i, Item w, boolean range)
	{
		return !range || (!i.mode.equals("A") && !i.mode.equals("AM")) || w.atlatl();
	}
}

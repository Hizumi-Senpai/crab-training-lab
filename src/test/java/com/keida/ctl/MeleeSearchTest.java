package com.keida.ctl;

import static com.keida.ctl.GearCatalog.*;
import static org.junit.Assert.*;

import com.bestdps.calc.DpsCalculator;
import com.keida.ctl.CrabOptimizer.*;
import com.keida.ctl.TrainingMath.*;
import java.util.*;
import org.junit.Test;

/** The melee budget search scores few kits and works out the rest. These are the facts it relies on. */
public class MeleeSearchTest {
    private final Random random = new Random(3);
    private final Map<Slot, List<Gear>> all = new EnumMap<>(Slot.class), sets = new EnumMap<>(Slot.class);

    public MeleeSearchTest() {
        for (var entry : new TreeMap<>(ITEMS).values()) {
            var gear = MeleeFixture.gear(entry, 1);
            all.computeIfAbsent(entry.slot, k -> new ArrayList<>()).add(gear);
            if (voidPiece(entry) != 0 || entry.moon || inquisitorUnits(entry) != 0 || obsidianPiece(entry) != 0 || barrows(entry) || berserkerEffect(entry) != 0)
                sets.computeIfAbsent(entry.slot, k -> new ArrayList<>()).add(gear);
        }
    }

    /** Random armour: mixed, or mostly one set. */
    private List<Gear> armour(Entry weapon, int n) {
        var kit = new ArrayList<Gear>();
        String theme = List.of("obsidian", "blood moon", "inquisitor", "void", weapon.name.toLowerCase().split(" ")[0]).get(random.nextInt(5));
        for (var slot : Slot.values()) {
            if (slot == Slot.WEAPON || slot == Slot.SHIELD && weapon.twoHanded) continue;
            var items = n % 2 == 0 ? all.get(slot) : sets.getOrDefault(slot, all.get(slot));
            var themed = n % 4 < 3 ? List.<Gear>of() : items.stream().filter(g -> g.entry.name.toLowerCase().contains(theme)).collect(java.util.stream.Collectors.toList());
            if (!themed.isEmpty()) items = themed;
            kit.add(items.get(random.nextInt(items.size())));
        }
        return kit;
    }

    private static Skill skill(Stance stance) {
        return stance == Stance.AGGRESSIVE ? Skill.STRENGTH : stance == Stance.DEFENSIVE ? Skill.DEFENCE : Skill.ATTACK;
    }

    private static double xp(Entry weapon, Style style, int attack, int strength, List<Gear> armour, Levels levels, Boost boost) {
        var kit = new ArrayList<Gear>();
        kit.add(new Gear(weapon, attack, attack, attack, strength));
        kit.addAll(armour);
        return CrabOptimizer.score(kit, style, levels, skill(style.stance), .9, boost).xp;
    }

    private Levels levels() {
        return MeleeFixture.levels(1 + random.nextInt(99), 1 + random.nextInt(99), Map.of("dharok_hp", 1 + random.nextInt(99), "ctl_soulreaper_stacks", random.nextInt(6)));
    }

    @Test public void xpIsAnAccuracyPartTimesADamagePart() {
        int checked = 0;
        var mixed = new TreeSet<String>();
        for (var weapon : all.get(Slot.WEAPON)) for (var style : weapon.entry.styles) for (int n = 0; n < 16; n++) {
            var armour = armour(weapon.entry, n);
            var levels = levels();
            var boost = Boost.values()[random.nextInt(Boost.values().length)];
            int a = random.nextInt(250) - 60, s = random.nextInt(200) - 40;
            double both = xp(weapon.entry, style, a, s, armour, levels, boost), base = xp(weapon.entry, style, 200, 200, armour, levels, boost);
            double parts = xp(weapon.entry, style, a, 200, armour, levels, boost) * xp(weapon.entry, style, 200, s, armour, levels, boost) / base;
            int barrows = armour.stream().mapToInt(g -> relevantBarrowsPiece(g.entry, verac(weapon.entry) ? 2 : 0)).sum();
            if (Math.abs(both - parts) > 1e-6) mixed.add(weapon.entry.name);
            if (!BudgetOptimizer.separable(weapon.entry, barrows)) continue;
            assertEquals(weapon.entry.name + " " + style, both, parts, 1e-7);
            checked++;
        }
        assertTrue(checked + "", checked > 20_000);
        // The two exceptions really are exceptions, so the search scores those kits one by one.
        assertEquals(new TreeSet<>(List.of("Dual macuahuitl", "Verac's flail")), mixed);
    }

    @Test public void weaponsWithoutARuleDifferOnlyInStatsAndSpeed() {
        var first = new HashMap<String, Entry>();
        int plain = 0, ruled = 0;
        for (var weapon : all.get(Slot.WEAPON)) {
            var entry = weapon.entry;
            if (obligator(entry) || DpsCalculator.hasMeleeRule(weapon.engineItem)) { ruled++; continue; }
            plain++;
            for (var style : entry.styles) {
                var like = first.computeIfAbsent(entry.ticks + "|" + style.damage + "|" + style.stance, k -> entry);
                var same = like.styles.stream().filter(s -> s.damage == style.damage && s.stance == style.stance).findFirst().orElseThrow();
                for (int n = 0; n < 12; n++) {
                    var armour = armour(entry, n);
                    var levels = levels();
                    int a = random.nextInt(250) - 60, s = random.nextInt(200) - 40;
                    assertEquals(entry.name + " like " + like.name, xp(like, same, a, s, armour, levels, Boost.PIETY), xp(entry, style, a, s, armour, levels, Boost.PIETY), 0);
                }
            }
        }
        assertTrue(plain + " " + ruled, plain > 500 && ruled > 20);
    }

    /** Small shops that lean towards sets, against trying every combination. */
    @Test public void theSearchFindsWhatTryingEverythingFinds() {
        int full = 0;
        for (int n = 0; n < Integer.getInteger("shops", 60); n++) {
            var weapon = all.get(Slot.WEAPON).stream().filter(g -> g.entry.styles.stream().anyMatch(s -> s.stance == Stance.AGGRESSIVE)).skip(random.nextInt(300)).findFirst().orElseThrow();
            if (n % 3 != 0) {
                var special = new ArrayList<>(all.get(Slot.WEAPON));
                special.removeIf(g -> !obsidianWeapon(g.entry) && !dharok(g.entry) && !verac(g.entry) && g.entry.mechanic != Mechanic.MACUAHUITL && !bulwark(g.entry) && !g.entry.name.startsWith("Inquisitor"));
                weapon = special.get(random.nextInt(special.size()));
            }
            // One of each kind: recolours count as the same item, but have different invented stats here.
            var shop = new LinkedHashMap<Integer, Gear>();
            shop.put(equivalentId(weapon.entry.id), weapon);
            for (int k : new int[]{0, 3}) for (var g : armour(weapon.entry, k)) shop.put(equivalentId(g.entry.id), g);
            var levels = levels();
            var price = new HashMap<Integer, Long>();
            for (var g : shop.values()) price.put(g.entry.id, (long) random.nextInt(6) * 100);
            var owned = new ArrayList<Gear>();
            var quotes = new ArrayList<UpgradePlanner.Quote>();
            for (var g : shop.values()) if (price.get(g.entry.id) == 0) owned.add(g); else quotes.add(new UpgradePlanner.Quote(g, price.get(g.entry.id)));
            var ids = new HashSet<Integer>();
            for (var g : owned) ids.add(g.entry.id);
            long budget = 300 + random.nextInt(2000);
            var found = BudgetOptimizer.detailed(owned, ids, quotes, levels, Skill.STRENGTH, false, .9, Boost.PIETY, budget, true).frontier;
            var kits = new ArrayList<List<Gear>>(List.of(List.of(weapon)));
            for (var slot : Slot.values()) if (slot != Slot.WEAPON) for (var kit : List.copyOf(kits)) for (var g : shop.values()) if (g.entry.slot == slot) {
                var more = new ArrayList<>(kit);
                more.add(g);
                kits.add(more);
            }
            double best = 0;
            for (var kit : kits) if (kit.stream().mapToLong(g -> price.get(g.entry.id)).sum() <= budget) for (var style : weapon.entry.styles)
                best = Math.max(best, CrabOptimizer.score(kit, style, levels, Skill.STRENGTH, .9, Boost.PIETY).xp);
            assertEquals("shop " + n + " " + weapon.entry.name, best, found.isEmpty() ? 0 : found.get(found.size() - 1).result.xp, 1e-6);
            if (best > 0) full++;
        }
        assertTrue(full + "", full > 20);
    }
}

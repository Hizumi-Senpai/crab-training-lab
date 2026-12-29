package com.keida.ctl;

import static com.keida.ctl.OtherStyleOptimizer.*;
import static org.junit.Assert.*;

import com.bestdps.calc.PrayerBonuses;
import com.bestdps.data.GearSlot;
import java.util.*;
import org.junit.Test;

/** The Ranged and Magic search skips kits on three assumptions. Each is checked here against the scorer, for every weapon and attack. */
public class SearchLimitTest {
    private static final GearCatalog.Levels LEVELS = levels();
    private static final int SHOPS = Integer.getInteger("shops", 16);
    private static final Set<String> SEEN = new TreeSet<>();

    private static GearCatalog.Levels levels() {
        var extra = new HashMap<>(XpBenchmark.MAX.extra);
        for (var item : ITEMS.values()) item.extra.keySet().forEach(unlock -> extra.put(unlock, 99));
        for (int god = 1; god <= 3; god++) extra.put("ctl_god_" + god, 1);
        for (String on : List.of("ctl_god_charge", "ancient", "kingdom", "underground_pass", "kandarin_hard", "fragment_fire")) extra.put(on, 1);
        extra.put("slayer", 99);
        return XpBenchmark.MAX.with(extra);
    }

    private interface Check { void run(State accessories, State other, State attack, Spell spell, boolean range, GearCatalog.Levels lv, long relevant); }

    /** Every weapon with every spell or ammunition it can use, each with pairs of random accessories. */
    private static void everyAttack(int pairs, Check check) {
        var random = new Random(11);
        for (var lv : List.of(LEVELS, defenceTraining(LEVELS, true))) for (boolean range : new boolean[]{true, false}) {
            var bySlot = new EnumMap<GearSlot, List<Item>>(GearSlot.class);
            for (var item : StyleIndex.of(range).ordered) if (item.eligible(lv, range)) bySlot.computeIfAbsent(item.slot, k -> new ArrayList<>()).add(item);
            for (var weapon : bySlot.get(GearSlot.WEAPON)) {
                var attacks = new ArrayList<Map.Entry<Item, Spell>>();
                if (range && !weapon.selfAmmo() || weapon.salamander()) for (var ammo : StyleIndex.of(range).projectiles(weapon)) attacks.add(new AbstractMap.SimpleEntry<>(ammo, null));
                else if (range || weapon.powered()) attacks.add(new AbstractMap.SimpleEntry<>(null, null));
                else for (var spell : Spell.values()) attacks.add(new AbstractMap.SimpleEntry<>(null, spell));
                for (var a : attacks) {
                    var attack = new State(Map.of(), 0, 0, 0).add(weapon, 0, range);
                    if (a.getKey() != null) attack = attack.add(a.getKey(), 0, range);
                    for (int n = 0; n < pairs; n++) check.run(accessories(bySlot, weapon, range, random), accessories(bySlot, weapon, range, random),
                        attack, a.getValue(), range, lv, GearTraits.relevant(weapon, a.getValue(), range));
                    SEEN.add(weapon.plainName + (a.getValue() == null ? "" : "/" + a.getValue()) + (a.getKey() == null ? "" : "/" + a.getKey().plainName));
                }
            }
        }
    }

    private static State accessories(Map<GearSlot, List<Item>> bySlot, Item weapon, boolean range, Random random) {
        var kit = new State(Map.of(GearSlot.WEAPON, weapon), 0, 0, 0);
        boolean special = random.nextBoolean();
        for (var slot : bySlot.keySet()) {
            if (slot == GearSlot.WEAPON || slot == GearSlot.AMMO || slot == GearSlot.SHIELD && weapon.gear.isTwoHanded() || random.nextInt(8) == 0) continue;
            var items = new ArrayList<>(bySlot.get(slot));
            if (special) items.removeIf(i -> (i.traits & ~GearTraits.RUNNING_COST) == 0);
            if (items.isEmpty()) items = new ArrayList<>(bySlot.get(slot));
            var item = items.get(random.nextInt(items.size()));
            if (supportsWeapon(item, weapon, range)) kit = kit.add(item, 0, range);
        }
        return kit;
    }

    private static double xp(Map<GearSlot, Item> kit, Spell spell, boolean range, GearCatalog.Levels lv) {
        var plan = StyleScoring.score(kit, range, lv, true, PrayerBonuses.NONE, .9, spell, 0, Map.of());
        return plan == null ? Double.NEGATIVE_INFINITY : plan.xp;
    }

    /** The same kit in plain boots, chosen so that its totals go up by this much. */
    private static Map<GearSlot, Item> raised(State kit, int accuracy, int damage, boolean range) {
        var out = new EnumMap<GearSlot, Item>(kit.kit);
        out.remove(GearSlot.FEET);
        var without = new State(Map.of(), 0, 0, 0).add(kit.kit.get(GearSlot.WEAPON), 0, range);
        for (var item : out.values()) if (item.slot != GearSlot.WEAPON) without = without.add(item, 0, range);
        int a = kit.accuracy - without.accuracy + accuracy, d = kit.damage - without.damage + damage;
        out.put(GearSlot.FEET, StyleWinnerSearch.synthetic("B", "stats only", "feet", a, d, a, d, d));
        return out;
    }

    @Test public void moreAccuracyOrDamageNeverLowersXp() {
        int[] checked = {0};
        everyAttack(2, (accessories, other, attack, spell, range, lv, relevant) -> {
            var kit = accessories.with(attack);
            double last = xp(raised(kit, 0, 0, range), spell, range, lv);
            assertEquals(xp(kit.kit, spell, range, lv), last, 1e-9);
            for (int more : new int[]{1, 2, 7, 30}) {
                double accurate = xp(raised(kit, more, 0, range), spell, range, lv), strong = xp(raised(kit, 0, more, range), spell, range, lv);
                assertTrue(attack.kit + " " + spell + " accuracy +" + more, accurate >= last - 1e-9);
                assertTrue(attack.kit + " " + spell + " damage +" + more, strong >= last - 1e-9);
                if (last > 0) checked[0]++;
            }
        });
        assertTrue(checked[0] + "", checked[0] > 10_000);
    }

    /** The limit is worked out once per block, from whichever kit comes first, and used for every other kit in it. */
    @Test public void aBlockLimitIsNeverTooLow() {
        int[] checked = {0};
        everyAttack(8, (first, second, attack, spell, range, lv, relevant) -> {
            // Give the second kit the first one's block where that's possible: same relevant traits, stats moved into range.
            if (GearTraits.withoutUnfinishedSets(first.traits & relevant) != GearTraits.withoutUnfinishedSets(second.traits & relevant)) return;
            if (first.block(attack, relevant) != second.block(attack, relevant)) return;
            double real = xp(second.with(attack).kit, spell, range, lv);
            if (real <= 0) return;
            double limit = xp(first.with(attack).topOfBlock(range), spell, range, lv);
            assertTrue(attack.kit + " " + spell + ": " + limit + " < " + real, limit >= real - 1e-8);
            checked[0]++;
        });
        assertTrue(checked[0] + "", checked[0] > 5_000);
    }

    /** Small shops, where trying every combination is possible. */
    @Test public void theSearchFindsWhatTryingEverythingFinds() {
        var random = new Random(5);
        int compared = 0;
        for (int n = 0; n < SHOPS; n++) {
            boolean range = n % 2 == 0;
            var prices = new HashMap<Integer, Long>();
            var pool = new ArrayList<Item>();
            for (var slot : GearSlot.values()) {
                var items = new ArrayList<Item>();
                for (var i : StyleIndex.of(range).ordered) if (i.slot == slot && i.eligible(LEVELS, range) && (slot != GearSlot.WEAPON || !i.salamander())) items.add(i);
                Collections.shuffle(items, random);
                var special = new ArrayList<>(items);
                special.removeIf(i -> (i.traits & ~GearTraits.RUNNING_COST) == 0);
                for (int k = 0; k < (slot == GearSlot.WEAPON || slot == GearSlot.AMMO ? 3 : 2); k++) pool.add(k == 0 && !special.isEmpty() ? special.get(0) : items.get(k));
            }
            var owned = new HashSet<Integer>();
            for (var i : pool) owned.add(i.id);
            // Some items come as two: darts can be thrown or loaded in a blowpipe, and wilderness sceptres swap to their autocast form for free.
            for (var i : StyleIndex.of(range).ordered) if (i.slot != GearSlot.AMMO && StyleAcquisition.owns(owned, i.id) && !pool.contains(i) && i.eligible(LEVELS, range)) pool.add(i);
            var found = OtherStyleOptimizerCalls.frontier(range, LEVELS, owned, prices, 0, false, PrayerBonuses.NONE, .9, 0, null, false).best(0);
            double best = 0;
            for (var w : pool) if (w.slot == GearSlot.WEAPON) best = Math.max(best, everything(pool, owned, w, range));
            assertEquals("shop " + n, best, found == null ? 0 : found.xp, 1e-7);
            if (best > 0) compared++;
        }
        assertTrue(compared + "", compared > SHOPS * 3 / 4);
    }

    private static double everything(List<Item> shop, Set<Integer> owned, Item weapon, boolean range) {
        // Ordinary ammunition is a supply, so any that fits counts. Quest ammunition has to be owned.
        var pool = new ArrayList<>(shop);
        pool.removeIf(i -> i.slot == GearSlot.AMMO);
        for (var a : StyleIndex.of(range).projectiles(weapon)) if (a.eligible(LEVELS, range) && (!OWNED_QUEST_PROJECTILES.contains(a.id) || owned.contains(a.id))) pool.add(a);
        List<Map<GearSlot, Item>> kits = List.of(Map.of(GearSlot.WEAPON, weapon));
        for (var slot : GearSlot.values()) {
            if (slot == GearSlot.WEAPON || slot == GearSlot.AMMO && (!range || weapon.selfAmmo())) continue;
            var next = new ArrayList<>(kits);
            for (var item : pool) if (item.slot == slot) for (var kit : kits) {
                var more = new EnumMap<GearSlot, Item>(kit);
                more.put(slot, item);
                next.add(more);
            }
            kits = next;
        }
        double best = 0;
        var spells = range || weapon.powered() ? Collections.<Spell>singletonList(null) : StyleIndex.casts(weapon, LEVELS, null);
        for (var kit : kits) for (var spell : spells) {
            var plan = StyleScoring.score(kit, range, LEVELS, false, PrayerBonuses.NONE, .9, spell, 0, Map.of());
            if (plan != null) best = Math.max(best, plan.xp);
        }
        return best;
    }

    /** The mechanics that are easiest to get wrong really were part of the checks above. */
    @Test public void unusualMechanicsAreCovered() {
        everyAttack(1, (a, b, c, d, e, f, g) -> {});
        for (String wanted : List.of("twinflame staff/", "/SUNFIRE_WAVE", "/SEARING_WAVE", "/ruby dragon bolts (e)", "/ruby bolts (e)", "zaryte crossbow/", "eclipse atlatl/",
            "hunter's spear", "tumeken's shadow", "harmonised nightmare staff/", "/SARADOMIN_STRIKE", "karil's crossbow/", "toxic blowpipe/"))
            assertTrue(wanted, SEEN.stream().anyMatch(s -> s.contains(wanted)));
    }
}

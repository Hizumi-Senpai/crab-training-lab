package com.keida.ctl;

import static com.keida.ctl.OtherStyleOptimizer.*;
import static org.junit.Assert.*;

import com.bestdps.calc.PrayerBonuses;
import com.bestdps.data.GearSlot;
import java.util.*;
import org.junit.Test;

public class GearTraitsTest {
    /** Same slot and stats, but no special effect and nothing to recognise it by. */
    private static Item plain(Item i) {
        var offence = i.gear.getOffensive();
        var bonus = i.gear.getBonuses();
        return new Item(new String[]{"B", "9999999", "Plain", i.slot.name().toLowerCase(Locale.ROOT), "", "0", "0", "", "0", "0", "0", "0", "0",
            "" + offence.getRanged(), "" + bonus.getRangedStrength(), "" + offence.getMagic(), "" + bonus.getMagicDamage(), "-", "buy",
            "" + bonus.getStrength(), "" + bonus.getPrayer()});
    }

    /** The pieces that finish this weapon's Barrows set, if it has one and this slot has any. */
    private static List<Item> wholeSet(Item weapon, List<Item> slot, List<Item> otherwise) {
        String family = weapon.plainName.startsWith("karil's ") ? "karil's " : weapon.plainName.startsWith("ahrim's ") ? "ahrim's " : null;
        var pieces = new ArrayList<Item>();
        if (family != null) for (var item : slot) if (item.plainName.startsWith(family) || item.traits == GearTraits.DAMNED) pieces.add(item);
        return pieces.isEmpty() ? otherwise : pieces;
    }

    /** The search skips kits based on this, so the damage formula itself has to agree, for every weapon. */
    @Test public void traitsThatAreNotRelevantNeverChangeXp() {
        var extra = new HashMap<>(XpBenchmark.MAX.extra);
        for (int god = 1; god <= 3; god++) extra.put("ctl_god_" + god, 1);
        extra.put("ctl_god_charge", 1);
        for (var item : ITEMS.values()) item.extra.keySet().forEach(unlock -> extra.put(unlock, 99));
        var levels = XpBenchmark.MAX.with(extra);
        var random = new Random(7);
        int compared = 0, replaced = 0;
        for (boolean range : new boolean[]{true, false}) {
            var bySlot = new EnumMap<GearSlot, List<Item>>(GearSlot.class);
            for (var item : ITEMS.values()) if (item.eligible(levels, range)) bySlot.computeIfAbsent(item.slot, k -> new ArrayList<>()).add(item);
            // Special gear is rare, so it gets half of the picks.
            var special = new EnumMap<GearSlot, List<Item>>(GearSlot.class);
            bySlot.forEach((slot, items) -> {
                var some = new ArrayList<>(items);
                some.removeIf(i -> i.traits == 0);
                if (!some.isEmpty()) special.put(slot, some);
            });
            for (var weapon : bySlot.get(GearSlot.WEAPON)) {
                for (int n = 0; n < 60; n++) {
                    var kit = new EnumMap<GearSlot, Item>(Map.of(GearSlot.WEAPON, weapon));
                    for (var slot : bySlot.keySet()) {
                        if (slot == GearSlot.WEAPON || slot == GearSlot.AMMO || slot == GearSlot.SHIELD && weapon.gear.isTwoHanded()) continue;
                        var from = random.nextBoolean() ? special.getOrDefault(slot, bySlot.get(slot)) : bySlot.get(slot);
                        // Sets are too rare to come up by chance.
                        if (n % 4 == 0) from = wholeSet(weapon, bySlot.get(slot), from);
                        var item = from.get(random.nextInt(from.size()));
                        if (supportsWeapon(item, weapon, range)) kit.put(slot, item);
                    }
                    if ((range || weapon.salamander()) && !weapon.selfAmmo()) {
                        var fits = new ArrayList<>(bySlot.get(GearSlot.AMMO));
                        fits.removeIf(a -> !compatibleAmmo(a, weapon));
                        if (fits.isEmpty()) continue;
                        kit.put(GearSlot.AMMO, fits.get(random.nextInt(fits.size())));
                    }
                    var spell = range || weapon.powered() ? null : Spell.values()[random.nextInt(Spell.values().length)];
                    // Only a god staff casts its god's spell, and the cape only matters with that one.
                    if (spell != null && godStaff(weapon) && n % 2 == 0) for (var s : Spell.values()) if (s.god() != 0 && s.allowed(weapon, levels, kit)) spell = s;
                    long relevant = GearTraits.relevant(weapon, spell, range);
                    assertTrue(GearTraits.has(relevant, GearTraits.VOID_BODY | GearTraits.ELITE));
                    var bare = new EnumMap<GearSlot, Item>(kit);
                    for (var slot : kit.keySet()) {
                        var item = kit.get(slot);
                        if (item.traits != 0 && (item.traits & relevant) == 0) { bare.put(slot, plain(item)); replaced++; }
                    }
                    var a = StyleScoring.score(kit, range, levels, true, PrayerBonuses.NONE, .9, spell, 0, Map.of());
                    var b = StyleScoring.score(bare, range, levels, true, PrayerBonuses.NONE, .9, spell, 0, Map.of());
                    assertEquals(weapon.gear.getName() + " " + spell, a == null, b == null);
                    if (a != null) { assertEquals(weapon.gear.getName() + " " + spell, a.xp, b.xp, 1e-9); compared++; }
                }
            }
        }
        assertTrue(compared + " " + replaced, compared > 5000 && replaced > 5000);
    }

    @Test public void aFullKitAddsUpToTheTraitsOfItsItems() {
        long kit = 0;
        for (int id : new int[]{11663, 13072, 13073, 8842, 34428, 22975, 25574}) {
            long traits = ITEMS.get(id).traits;
            assertTrue(traits != 0 && (kit & traits) == 0);
            kit += traits;
        }
        assertTrue(GearTraits.has(kit, GearTraits.VOID_BODY | GearTraits.ELITE | GearTraits.VOID_MAGE_HELM | GearTraits.BRIMSTONE | GearTraits.TOME_WATER));
        assertEquals(kit, GearTraits.withoutUnfinishedSets(kit));
        assertEquals(0, GearTraits.withoutUnfinishedSets(kit) & GearTraits.AHRIM);
        long noGloves = kit - ITEMS.get(8842).traits;
        assertEquals(0, GearTraits.withoutUnfinishedSets(noGloves) & (GearTraits.VOID_BODY | GearTraits.ELITE | GearTraits.VOID_HELMS));
        assertEquals(3, 3 * GearTraits.VIRTUS & GearTraits.ALL_VIRTUS);
    }
}

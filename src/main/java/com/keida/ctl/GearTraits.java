package com.keida.ctl;

import com.bestdps.data.GearSlot;
import com.keida.ctl.OtherStyleOptimizer.Item;
import java.util.Set;

/**
 * What Ranged and Magic gear does beyond its plain stats, packed into one number per item.
 * A kit has one item per slot and no two slots share a bit, so a kit's traits are the sum of its items' traits.
 * Weapons have none here: they decide which traits matter (see {@link #relevant}).
 */
final class GearTraits {
    private GearTraits() {}

    /** Virtus pieces, counted: 0 to 3. */
    static final long VIRTUS = 1, ALL_VIRTUS = 3;
    static final long CONFLICTION = 1 << 2, BRIMSTONE = 1 << 3, CHAOS_GAUNTLETS = 1 << 4;
    static final long AMULET_AIR = 1 << 5, AMULET_WATER = 1 << 6, AMULET_EARTH = 1 << 7, AMULET_FIRE = 1 << 8;
    static final long ANY_AMULET = AMULET_AIR | AMULET_WATER | AMULET_EARTH | AMULET_FIRE;
    static final long TOME_FIRE = 1 << 9, TOME_WATER = 1 << 10, TOME_EARTH = 1 << 11;
    static final long HOPPER = 1 << 12;

    static final long VOID_MAGE_HELM = 1 << 13, VOID_RANGER_HELM = 1 << 14, VOID_TOP = 1 << 15, VOID_ROBE = 1 << 16, VOID_GLOVES = 1 << 17;
    static final long ELITE_TOP = 1 << 18, ELITE_ROBE = 1 << 19;
    static final long VOID_BODY = VOID_TOP | VOID_ROBE | VOID_GLOVES, VOID_HELMS = VOID_MAGE_HELM | VOID_RANGER_HELM, ELITE = ELITE_TOP | ELITE_ROBE;

    static final long CRYSTAL_HELM = 1 << 20, CRYSTAL_BODY = 1 << 21, CRYSTAL_LEGS = 1 << 22, CRYSTAL = CRYSTAL_HELM | CRYSTAL_BODY | CRYSTAL_LEGS;
    static final long AHRIM_HEAD = 1 << 23, AHRIM_BODY = 1 << 24, AHRIM_LEGS = 1 << 25, KARIL_HEAD = 1 << 26, KARIL_BODY = 1 << 27, KARIL_LEGS = 1 << 28;
    static final long DAMNED = 1 << 29;
    static final long AHRIM = AHRIM_HEAD | AHRIM_BODY | AHRIM_LEGS | DAMNED, KARIL = KARIL_HEAD | KARIL_BODY | KARIL_LEGS | DAMNED;

    /** Quivers fire harder. The other capes differ only in how much ammo they save. */
    static final long QUIVER = 1L << 30, GOD_CAPE = 1L << 32, SAVES_AMMO = 1L << 34, ANY_CAPE = 1L << 37;
    static final long ANY_QUIVER = 3 * QUIVER, ANY_GOD_CAPE = 3 * GOD_CAPE;
    /** Doesn't change XP by itself, but between two kits with the same XP and price it's what decides. */
    static final long RUNNING_COST = 7 * SAVES_AMMO | ANY_CAPE | CRYSTAL | TOME_FIRE | TOME_WATER | TOME_EARTH;

    static long of(Item item) {
        String name = item.plainName;
        switch (item.slot) {
            case CAPE:
                return cape(item);
            case HEAD:
                return name.equals("void mage helm") ? VOID_MAGE_HELM : name.equals("void ranger helm") ? VOID_RANGER_HELM
                    : armour(name, "crystal helm", CRYSTAL_HELM, AHRIM_HEAD, KARIL_HEAD);
            case BODY:
                return name.equals("void knight top") ? VOID_TOP : name.equals("elite void top") ? VOID_TOP | ELITE_TOP
                    : armour(name, "crystal body", CRYSTAL_BODY, AHRIM_BODY, KARIL_BODY);
            case LEGS:
                return name.equals("void knight robe") ? VOID_ROBE : name.equals("elite void robe") ? VOID_ROBE | ELITE_ROBE
                    : armour(name, "crystal legs", CRYSTAL_LEGS, AHRIM_LEGS, KARIL_LEGS);
            case HANDS:
                return name.equals("void knight gloves") ? VOID_GLOVES : item.id == 777 ? CHAOS_GAUNTLETS : item.id == 31106 ? CONFLICTION : 0;
            case RING:
                return item.id == 22975 ? BRIMSTONE : 0;
            case SHIELD:
                return item.id == 20714 ? TOME_FIRE : item.id == 25574 ? TOME_WATER : item.id == 30064 ? TOME_EARTH : item.id == 32879 ? HOPPER : 0;
            case NECK:
                return item.id == 34428 ? ANY_AMULET : name.startsWith("amulet of the damned") ? DAMNED : name.startsWith("amulet of ") ? element(name.substring(10)) & ANY_AMULET : 0;
            default:
                return 0;
        }
    }

    private static long armour(String name, String crystal, long crystalPiece, long ahrim, long karil) {
        return name.startsWith("virtus ") ? VIRTUS : name.startsWith(crystal) ? crystalPiece
            : name.startsWith("ahrim's ") ? ahrim : name.startsWith("karil's ") ? karil : 0;
    }

    private static long cape(Item cape) {
        double recovery = OtherStyleOptimizer.recovery(cape);
        long saves = recovery == .20 ? 3 : recovery == .28 ? 2 : recovery == .40 ? 1 : 0;
        long quiver = Set.of(28955, 28902).contains(cape.id) ? 3 : cape.id == 28947 ? 2 : cape.id == 28951 ? 1 : 0;
        return ANY_CAPE + quiver * QUIVER + OtherStyleOptimizer.godCape(cape) * GOD_CAPE
            + (OtherStyleOptimizer.skillCapeRecovery(cape) ? saves + 4 : saves) * SAVES_AMMO;
    }

    static boolean has(long traits, long wanted) {
        return (traits & wanted) == wanted;
    }

    /** The traits that can change XP with this weapon and spell (null for Ranged and powered staves).
     * Two kits that differ in anything else hit the same. */
    static long relevant(Item weapon, Spell spell, boolean range) {
        String name = weapon.plainName;
        boolean oneHanded = !weapon.gear.isTwoHanded();
        long traits = VOID_BODY | ELITE;
        if (range) {
            traits |= VOID_RANGER_HELM | ANY_QUIVER;
            if (oneHanded && weapon.gear.getCategory().equalsIgnoreCase("Crossbow")) traits |= HOPPER;
            if (name.startsWith("crystal bow") || name.startsWith("bow of faerdhinen")) traits |= CRYSTAL;
            if (name.startsWith("karil's ")) traits |= KARIL;
            return traits;
        }
        traits |= VOID_MAGE_HELM | BRIMSTONE;
        if (oneHanded) traits |= CONFLICTION;
        if (name.startsWith("ahrim's ")) traits |= AHRIM;
        if (spell == null) return traits;
        if (spell.god() != 0) traits |= ANY_GOD_CAPE;
        if (spell.ancient()) traits |= ALL_VIRTUS;
        if (spell.stats.getName().endsWith("Bolt")) traits |= CHAOS_GAUNTLETS;
        return traits | element(spell.stats.getElement());
    }

    /** The amulet and tome that strengthen an element's spells. */
    private static long element(String element) {
        switch (element) {
            case "air": return AMULET_AIR;
            case "water": return AMULET_WATER | TOME_WATER;
            case "earth": return AMULET_EARTH | TOME_EARTH;
            case "fire": return AMULET_FIRE | TOME_FIRE;
            default: return 0;
        }
    }

    /** Once head, neck, body, legs and hands are chosen, a set that isn't complete never will be. */
    static long withoutUnfinishedSets(long traits) {
        if (!has(traits, VOID_BODY) || (traits & VOID_HELMS) == 0) traits &= ~(VOID_BODY | VOID_HELMS | ELITE);
        else if (!has(traits, ELITE)) traits &= ~ELITE;
        if (!has(traits, AHRIM)) traits &= ~(AHRIM & ~DAMNED);
        if (!has(traits, KARIL)) traits &= ~(KARIL & ~DAMNED);
        return has(traits, AHRIM) || has(traits, KARIL) ? traits : traits & ~DAMNED;
    }
}

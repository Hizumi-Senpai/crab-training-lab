package com.keida.ctl;

import static com.keida.ctl.OtherStyleOptimizer.ITEMS;
import static org.junit.Assert.*;

import com.bestdps.data.GearSlot;
import com.keida.ctl.StyleScoring.Plan;
import java.util.*;
import java.util.stream.Collectors;
import org.junit.Test;

/** Poisoned ammunition does the same as the plain kind, so it's one line in the list. */
public class DistinctChoicesTest {
    private static final int DRAGON = 11230, DRAGON_P = 11231, RUNE = 811, RUNE_P = 817, RUNE_PP = 5641;

    private static Plan plan(int dart, Map<Integer, Long> prices) {
        var kit = new EnumMap<GearSlot, OtherStyleOptimizer.Item>(GearSlot.class);
        kit.put(GearSlot.WEAPON, ITEMS.get(12926));
        kit.put(GearSlot.AMMO, ITEMS.get(dart));
        return StyleScoring.score(kit, true, UpgradePlannerTest.MAX, false, OtherStyleOptimizer.prayers(true, 99, 99, true, true, true, true, false), 1, null, 0, prices, false);
    }

    private static List<Integer> shown(int inUse, Map<Integer, Long> prices, int... others) {
        var choices = Arrays.stream(others).mapToObj(o -> plan(o, prices)).collect(Collectors.toList());
        return OtherStylePanel.distinct(choices, plan(inUse, prices), GearSlot.AMMO, p -> p.upkeep).stream().map(p -> p.kit.get(GearSlot.AMMO).id).collect(Collectors.toList());
    }

    @Test public void theCheapestOfEachKindIsLeft() {
        var prices = Map.of(12934, 200L, DRAGON, 1000L, DRAGON_P, 900L, RUNE, 60L, RUNE_P, 50L, RUNE_PP, 400L);
        assertEquals(List.of(RUNE_P), shown(DRAGON_P, prices, DRAGON, RUNE, RUNE_P, RUNE_PP));
        assertEquals("a cheaper version of what's in use is worth knowing", List.of(DRAGON_P, RUNE_P), shown(DRAGON, prices, DRAGON_P, RUNE, RUNE_P));
        assertEquals("a known price beats an unknown one", List.of(RUNE), shown(DRAGON, Map.of(12934, 200L, DRAGON, 1000L, RUNE, 60L), DRAGON_P, RUNE_P, RUNE, RUNE_PP));
        assertEquals(List.of(), shown(DRAGON, prices));
    }

    @Test public void namesTellThemApart() {
        assertEquals("Rune dart", ITEMS.get(RUNE).label());
        assertEquals("Rune dart(p)", ITEMS.get(RUNE_P).label());
        assertEquals("Rune dart(p++)", ITEMS.get(RUNE_PP).label());
        assertEquals("Rune dart", ITEMS.get(RUNE_PP).kind());
    }
}

package com.keida.ctl;

import static org.junit.Assert.*;

import java.awt.*;
import java.util.*;
import java.util.stream.Collectors;
import javax.swing.*;
import org.junit.Test;

public class UpkeepTest {
    private static final Map<Integer, Long> PRICES = Map.of(23685, 12_000L, 892, 100L, 2434, 8_000L);

    private static Upkeep upkeep(int drain) {
        var ledger = new ResourceLedger().item(23685, "Divine super combat potion(4)", 3).item(892, "Rune arrow", 504)
            .refill(565, "Blood rune", 2_160).pool("weapon", "Weapon charges", 1_080);
        return new Upkeep(ledger, 36_000 + 50_400 + 1_000, PRICES, 99, drain, 0, false);
    }

    private static String list(Upkeep upkeep, double hours) {
        return upkeep.needs(hours).stream().map(n -> n.name + " " + (long) n.count).collect(Collectors.joining(", "));
    }

    @Test public void bringsPotionsFirstAndLeavesRefillsAtTheBank() {
        // Prayer: 2,400 points an hour less the first 99, at 31 points a dose.
        assertEquals("Divine super combat potion(4) 3, Prayer potion(4) 19, Rune arrow 550, Weapon charges 1100", list(upkeep(24), 1));
        assertEquals("Divine super combat potion(4) 2, Rune arrow 300, Weapon charges 550", list(upkeep(0), .5));
        assertEquals("Divine super combat potion(4) 12, Rune arrow 2100, Weapon charges 4400", list(upkeep(0), 4));
    }

    @Test public void amountsAreRoundedUpToEasyNumbers() {
        double[][] cases = {{0, 0}, {3, 3}, {19.2, 20}, {20.1, 30}, {200, 200}, {201, 250}, {2_001, 2_100}, {20_001, 21_000}};
        for (var c : cases) assertEquals(c[1], Upkeep.roundUp(c[0]), 0);
    }

    @Test public void breakdownAddsUpAndUnknownIsNeverFree() {
        var known = upkeep(0);
        assertEquals(87_400, known.total(), 0);
        String text = new Upkeep(new ResourceLedger().item(892, "Rune arrow", 504), 51_400, PRICES, 99, 0, 0, false).breakdown(200_000, 99);
        assertTrue(text, text.contains("51,400 GP/hr") && text.contains("Rune arrow: 50,400") && text.contains("Repairs and fees: 1,000") && text.contains("All the way to level 99: <b>200k GP</b>"));
        assertTrue(known.breakdown(Double.NaN, 99).contains("Blood rune: price missing") && !known.breakdown(Double.NaN, 99).contains("All the way"));
        assertTrue(Double.isNaN(new Upkeep(new ResourceLedger(), 0, Map.of(), 99, 24, 0, false).total()));
    }

    @Test public void listShowsCountsAndRemembersTheTime() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            var list = new Supplies();
            assertFalse(list.isVisible());
            list.show(upkeep(0), Double.NaN, 99, id -> id == 23685 ? 3 : 0);
            var potions = (JLabel) find(list, "Bring 23685");
            assertEquals("3", potions.getText());
            assertEquals(EquipmentGrid.OWNED, potions.getForeground());
            assertEquals(0, list.choice());
            ((JToggleButton) find(list, "Bring for 4h")).doClick();
            potions = (JLabel) find(list, "Bring 23685");
            assertEquals("12", potions.getText());
            assertEquals(Color.WHITE, potions.getForeground());
            var other = new Supplies();
            other.choose(list.choice());
            other.show(upkeep(0), Double.NaN, 99, id -> -1);
            assertEquals("12", ((JLabel) find(other, "Bring 23685")).getText());
        });
    }

    private static Component find(Container in, String name) {
        for (var c : in.getComponents()) {
            if (name.equals(c.getName())) return c;
            var inside = c instanceof Container ? find((Container) c, name) : null;
            if (inside != null) return inside;
        }
        return null;
    }

    @Test public void otherChoicesSayWhatTheyCost() {
        assertEquals("<font color=#8fd397>-1.6m GP/hr</font><br>1.1m GP/hr · 12.79 GP/XP", Upkeep.compare(2_700_000, 1_100_000, 86_000, true));
        assertTrue(Upkeep.compare(100_000, 350_000, 86_000, false).startsWith("<font color=#d98585>+250k GP/hr"));
        assertEquals("Same cost<br>100k GP/hr · 1.00 GP/XP", Upkeep.compare(100_000, 100_000, 100_000, true));
        assertEquals("nothing to say about a helmet", "", Upkeep.compare(100_000, 100_000, 100_000, false));
        assertEquals("never free", "Price missing", Upkeep.compare(100_000, Double.NaN, 100_000, true));
        assertEquals("", Upkeep.compare(100_000, Double.NaN, 100_000, false));
        assertEquals("nothing to compare with", "50k GP/hr · 0.50 GP/XP", Upkeep.compare(Double.NaN, 50_000, 100_000, true));
        assertTrue(Upkeep.cheaper(100_000, 50_000));
        assertFalse(Upkeep.cheaper(100_000, Double.NaN) || Upkeep.cheaper(Double.NaN, 50_000) || Upkeep.cheaper(100_000, 100_000));
    }
}

package com.keida.ctl;

import static org.junit.Assert.*;

import java.awt.*;
import java.util.*;
import java.util.List;
import javax.swing.*;
import org.junit.Test;

public class ItemListTest {
    private final List<String> done = new ArrayList<>();

    private ItemList.Row row(int id, String name, double gain) {
        return new ItemList.Row(id, name, gain, false, "Owned", null, () -> done.add("use " + id), () -> done.add("look " + id));
    }

    private static String text(Container in) {
        var b = new StringBuilder();
        for (var c : in.getComponents()) {
            if (c instanceof JLabel) b.append(((JLabel) c).getText()).append('\n');
            else if (c instanceof AbstractButton) b.append(((AbstractButton) c).getText()).append('\n');
            else if (c instanceof Container) b.append(text((Container) c));
        }
        return b.toString();
    }

    private static <T extends Component> T find(Container in, String name, Class<T> type) {
        for (var c : in.getComponents()) {
            if (type.isInstance(c) && name.equals(c.getName())) return type.cast(c);
            var inside = c instanceof Container ? find((Container) c, name, type) : null;
            if (inside != null) return inside;
        }
        return null;
    }

    @Test public void searchPagesAndLockedItems() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            var list = new ItemList("slot", null, () -> false);
            assertFalse(list.isVisible());
            list.open("CAPE alternatives", "Fire cape");
            var rows = new ArrayList<ItemList.Row>();
            for (int i = 1; i <= 10; i++) rows.add(row(i, "Cape " + i, 5 - i));
            list.show(rows, List.of(new ItemList.Locked("Infernal cape", "Complete the Inferno", false), new ItemList.Locked("Max cape", "All 99s", true)),
                query -> List.of(new ItemList.Locked("Ardougne cloak", "Above current budget", true)), "A note");
            assertNotNull(find(list, "Preview swap 8", JPanel.class));
            assertNull(find(list, "Preview swap 9", JPanel.class));
            assertTrue(text(list).contains("Infernal cape") && text(list).contains("A note"));
            assertFalse(text(list).contains("Max cape"));
            find(list, "More slot alternatives", JButton.class).doClick();
            assertNotNull(find(list, "Preview swap 10", JPanel.class));

            var search = find(list, "Search slot alternatives", JTextField.class);
            search.setText("max");
            assertTrue(text(list).contains("Max cape") && text(list).contains("All 99s"));
            search.setText("ardougne");
            assertTrue(text(list).contains("Above current budget"));
            search.setText("cape 10");
            find(list, "Use 10", JButton.class).doClick();
            var card = find(list, "Preview swap 10", JPanel.class);
            var click = new java.awt.event.MouseEvent(card, java.awt.event.MouseEvent.MOUSE_CLICKED, 0, java.awt.event.InputEvent.BUTTON1_DOWN_MASK, 1, 1, 1, false, java.awt.event.MouseEvent.BUTTON1);
            for (var l : card.getMouseListeners()) l.mouseClicked(click);
            assertEquals(List.of("use 10", "look 10"), done);

            // The search stays while the same slot is refreshed, and goes when another is opened.
            list.open("CAPE alternatives", "Fire cape");
            assertEquals("cape 10", search.getText());
            list.open("RING alternatives", "Empty slot");
            assertEquals("", search.getText());
            list.close();
            assertFalse(list.isVisible());
        });
    }
}

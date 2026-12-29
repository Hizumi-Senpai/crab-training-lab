package com.keida.ctl;

import java.awt.Component;
import java.awt.Container;
import javax.swing.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class TrainingPanelTest {
    private static String cards(TrainingPanel p){
        var out=new StringBuilder();var todo=new java.util.ArrayDeque<Container>();todo.add(field(p,"slot alternatives",JPanel.class));
        while(!todo.isEmpty())for(var c:todo.pop().getComponents()){if(c instanceof JLabel)out.append(((JLabel)c).getText()).append("\n");if(c instanceof Container)todo.add((Container)c);}
        return out.toString();
    }
    private static void waitForCards(TrainingPanel p,java.util.concurrent.CountDownLatch ready,String text){
        field(p,"slot alternatives",JPanel.class).addContainerListener(new java.awt.event.ContainerAdapter(){
            @Override public void componentAdded(java.awt.event.ContainerEvent e){if(cards(p).contains(text))ready.countDown();}
        });
    }
    /** Click a slot card: a quick look at one changed item. */
    private static void look(TrainingPanel p,int id){
        var card=field(p,"Preview swap "+id,JPanel.class);
        for(var l:card.getMouseListeners())l.mouseClicked(new java.awt.event.MouseEvent(card,java.awt.event.MouseEvent.MOUSE_CLICKED,0,java.awt.event.InputEvent.BUTTON1_DOWN_MASK,1,1,1,false,java.awt.event.MouseEvent.BUTTON1));
    }
    static Component find(Container parent, String name) {
        for (Component c : parent.getComponents()) {
            if (name.equals(c.getName())) return c;
            if (c instanceof Container) {
                Component nested = find((Container)c, name);
                if (nested != null) return nested;
            }
        }
        return null;
    }
    private static <T extends Component> T field(TrainingPanel panel, String name, Class<T> type) {
        return type.cast(find(panel,name));
    }
    private static String label(TrainingPanel panel, String name) {
        return field(panel,name,JLabel.class).getText();
    }
    @Test public void manualPlanAndStanceChanges() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            TrainingPanel p = new TrainingPanel();
            assertEquals("--",label(p,"XP remaining"));
            field(p,"Use live skill XP",JCheckBox.class).doClick();
            field(p,"Current XP",JSpinner.class).setValue(8_034_431);
            field(p,"Current DPS",JSpinner.class).setValue(9.0);
            field(p,"Upgrade DPS",JSpinner.class).setValue(10.0);
            field(p,"Combat uptime (%)",JSpinner.class).setValue(100);
            field(p,"Net upgrade GP",JSpinner.class).setValue(10_000_000);
            assertEquals("5,000,000",label(p,"XP remaining"));
            assertEquals("113,400",label(p,"Current XP/hr"));
            assertEquals("126,000",label(p,"Upgrade XP/hr"));
            assertEquals("4.4",label(p,"Hours saved"));
            field(p,"Current stance",JComboBox.class).setSelectedItem(TrainingMath.Stance.ACCURATE);
            assertEquals("0",label(p,"Current XP/hr"));
            assertEquals("--",label(p,"Hours saved"));
        });
    }
    @Test public void liveSnapshotSelectionAndLogout() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            TrainingPanel p = new TrainingPanel();
            p.updateXp(new int[]{1000,2000,3000});
            assertEquals("13,032,431",label(p,"XP remaining"));
            field(p,"Skill",JComboBox.class).setSelectedItem(TrainingMath.Skill.ATTACK);
            assertEquals("13,033,431",label(p,"XP remaining"));
            p.updateXp(null);
            assertEquals("--",label(p,"XP remaining"));
        });
    }
    @Test public void ownedGearRecommendationPopulatesPlanner() throws Exception {
        java.util.concurrent.CountDownLatch ready=new java.util.concurrent.CountDownLatch(1);
        TrainingPanel[] holder=new TrainingPanel[1];
        SwingUtilities.invokeAndWait(()->{
            TrainingPanel p=new TrainingPanel();holder[0]=p;
            var w=GearCatalog.ITEMS.get(net.runelite.api.gameval.ItemID.DUAL_MACUAHUITL);
            p.updateEquipment(java.util.List.of(new CrabOptimizer.Gear(w,115,-4,121,81)),
                new GearCatalog.Levels(80,80,80,80,80,80),"Test snapshot");
            JTextArea output=field(p,"Recommendation",JTextArea.class);
            output.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
                public void insertUpdate(javax.swing.event.DocumentEvent e){if(output.getText().contains("Dual macuahuitl"))ready.countDown();}
                public void removeUpdate(javax.swing.event.DocumentEvent e){}
                public void changedUpdate(javax.swing.event.DocumentEvent e){}
            });
            field(p,"Find best supported gear",JButton.class).doClick();
        });
        assertTrue("optimizer did not return",ready.await(10,java.util.concurrent.TimeUnit.SECONDS));
        SwingUtilities.invokeAndWait(()->{
            TrainingPanel p=holder[0];
            assertTrue(field(p,"Recommendation",JTextArea.class).getText().contains("Pummel"));
            assertTrue(((Number)field(p,"Current DPS",JSpinner.class).getValue()).doubleValue()>0);
            p.updateEquipment(java.util.List.of(),null,"Log in to scan equipment.");
            assertFalse(field(p,"Find best supported gear",JButton.class).isEnabled());
            assertEquals("",field(p,"Recommendation",JTextArea.class).getText());
        });
    }
    @Test public void purchaseWorkflowAndSessionReset() throws Exception {
        var ready=new java.util.concurrent.CountDownLatch(1);
        var purchaseReady=new java.util.concurrent.CountDownLatch(1);
        TrainingPanel[] holder=new TrainingPanel[1];
        SwingUtilities.invokeAndWait(()->{
            TrainingPanel p=new TrainingPanel();holder[0]=p;
            var scim=UpgradePlannerTest.SCIM;
            var axe=UpgradePlannerTest.AXE;
            var snap=EquipmentSnapshot.empty().bank(java.util.Set.of(scim.entry.id)).containers(java.util.Set.of(scim.entry.id),java.util.Set.of());
            p.updateEquipment(java.util.List.of(scim),UpgradePlannerTest.MAX,"Test bank",snap,java.util.List.of(new UpgradePlanner.Quote(axe,2_000_000)));
            field(p,"Recommendation",JTextArea.class).getDocument().addDocumentListener(listener(ready,field(p,"Recommendation",JTextArea.class),"Dragon scimitar"));
            field(p,"Find best supported gear",JButton.class).doClick();
        });
        assertTrue(ready.await(10,java.util.concurrent.TimeUnit.SECONDS));
        SwingUtilities.invokeAndWait(()->{
            TrainingPanel p=holder[0];
            field(p,"Gear view WORN",JToggleButton.class).doClick();
            assertTrue(label(p,"Gear comparison").contains("<b>+0</b>"));
            var area=field(p,"Purchase results",JTextArea.class);
            area.getDocument().addDocumentListener(listener(purchaseReady,area,"Zombie axe"));
            field(p,"Find single-item upgrades",JButton.class).doClick();
        });
        assertTrue(purchaseReady.await(10,java.util.concurrent.TimeUnit.SECONDS));
        SwingUtilities.invokeAndWait(()->{
            TrainingPanel p=holder[0];
            field(p,"Preview fastest purchase",JButton.class).doClick();
            assertTrue(label(p,"Gear comparison").contains("<b>2m</b>"));
            assertTrue(label(p,"Gear status").contains("Preview"));
            p.resetSession();
            assertFalse(field(p,"Find single-item upgrades",JButton.class).isEnabled());
            assertFalse(field(p,"Preview fastest purchase",JButton.class).isEnabled());
            assertEquals(0.0,field(p,"Current DPS",JSpinner.class).getValue());
            assertEquals("",field(p,"Purchase results",JTextArea.class).getText());
        });
    }
    private static javax.swing.event.DocumentListener listener(java.util.concurrent.CountDownLatch latch,JTextArea area,String text) {
        return new javax.swing.event.DocumentListener() {
            public void insertUpdate(javax.swing.event.DocumentEvent e){if(area.getText().contains(text))latch.countDown();}
            public void removeUpdate(javax.swing.event.DocumentEvent e){}
            public void changedUpdate(javax.swing.event.DocumentEvent e){}
        };
    }
    @Test public void budgetSliderAndTrainingGuides() throws Exception {
        SwingUtilities.invokeAndWait(()->{
            TrainingPanel p=new TrainingPanel();
            var slider=field(p,"Budget slider",JSlider.class);
            var budget=field(p,"Purchase budget GP",JSpinner.class);
            slider.setValue(0);
            assertEquals("Owned / Free",label(p,"Budget selection"));
            assertEquals(0L,((Number)budget.getValue()).longValue());
            slider.setValue(slider.getMaximum());
            assertEquals("No budget limit",label(p,"Budget selection"));
            assertFalse(budget.isEnabled());
            slider.setValue(4);assertTrue(budget.isEnabled());
            assertEquals(5_000_000L,((Number)budget.getValue()).longValue());
            slider.setValue(6);assertEquals("15,000,000 GP",label(p,"Budget selection"));
            budget.setValue(37_500_000L);assertEquals("37,500,000 GP",label(p,"Budget selection"));
            assertEquals(9,slider.getValue());slider.setValue(0);assertEquals(0L,((Number)budget.getValue()).longValue());
            field(p,"Use live skill XP",JCheckBox.class).doClick();
            field(p,"Current XP",JSpinner.class).setValue(8_034_431);
            field(p,"Current DPS",JSpinner.class).setValue(10.0);
            field(p,"Combat uptime (%)",JSpinner.class).setValue(100);
            String projection=field(p,"Training comparison",JTextArea.class).getText();
            assertTrue(projection.contains("126,000 XP/hr"));
            assertFalse(projection.contains("Ammonite"));
            assertFalse(projection.contains("Sand Crab"));
            assertFalse(projection.contains("Rock Crab"));
            assertNull(find(p,"Method"));assertNull(find(p,"Realization (%)"));
            assertTrue(field(p,"Training guide",JTextArea.class).getText().contains("Children of the Sun"));
            field(p,"Combat uptime (%)",JSpinner.class).setValue(80);
            assertTrue(field(p,"Training comparison",JTextArea.class).getText().contains("100,800 XP/hr"));
            assertEquals("100,800",label(p,"Current XP/hr"));
            p.updateAccess(java.util.Map.of(TrainingMethods.Method.GEM,TrainingMethods.Access.LOCKED));
            assertTrue(field(p,"Training guide",JTextArea.class).getText().contains("LOCKED"));
        });
    }
    @Test public void multiItemBudgetWorkflow() throws Exception {
        var ready=new java.util.concurrent.CountDownLatch(1);
        var resultReady=new java.util.concurrent.CountDownLatch(1);
        TrainingPanel[] holder=new TrainingPanel[1];
        SwingUtilities.invokeAndWait(()->{
            var p=new TrainingPanel();holder[0]=p;
            var scim=UpgradePlannerTest.SCIM;
            var ring=UpgradePlannerTest.g(28307,0,12);
            var neck=UpgradePlannerTest.RANCOUR;
            var snap=EquipmentSnapshot.empty().bank(java.util.Set.of(scim.entry.id)).containers(java.util.Set.of(scim.entry.id),java.util.Set.of());
            p.updateEquipment(java.util.List.of(scim),UpgradePlannerTest.MAX,"Test bank",snap,java.util.List.of(new UpgradePlanner.Quote(ring,3_000_000),new UpgradePlanner.Quote(neck,4_000_000)));
            field(p,"Purchase budget GP",JSpinner.class).setValue(7_000_000L);
            var area=field(p,"Recommendation",JTextArea.class);
            area.getDocument().addDocumentListener(listener(ready,area,"Dragon scimitar"));
            field(p,"Find best supported gear",JButton.class).doClick();
        });
        assertTrue(ready.await(10,java.util.concurrent.TimeUnit.SECONDS));
        SwingUtilities.invokeAndWait(()->{
            var p=holder[0];var area=field(p,"Purchase results",JTextArea.class);
            area.getDocument().addDocumentListener(listener(resultReady,area,"Total purchase cost: 7,000,000 GP"));
            field(p,"Find best full setup",JButton.class).doClick();
        });
        assertTrue(resultReady.await(10,java.util.concurrent.TimeUnit.SECONDS));
        SwingUtilities.invokeAndWait(()->{
            var p=holder[0];
            field(p,"Preview fastest purchase",JButton.class).doClick();
            assertTrue(label(p,"Gear comparison").contains("<b>7m</b>"));
            var text=field(p,"Purchase results",JTextArea.class).getText();
            assertTrue(text.contains("Amulet of rancour"));assertTrue(text.contains("Ultor ring"));
            assertTrue(text.contains("Best XP gain per 1m GP"));
            field(p,"Budget slider",JSlider.class).setValue(0);
            assertFalse(field(p,"Preview fastest purchase",JButton.class).isEnabled());
            field(p,"Find best full setup",JButton.class).doClick();
            assertTrue(field(p,"Purchase results",JTextArea.class).getText().contains("Owned / Free"));
            p.resetSession();assertFalse(field(p,"Find best full setup",JButton.class).isEnabled());
        });
    }
    @Test public void releasePanelHasSingleGearViewAndAdvancedCalculator() throws Exception {
        SwingUtilities.invokeAndWait(()->{
            TrainingPanel p=new TrainingPanel();
            assertNull(find(p,"CTL tabs"));assertNull(find(p,"Scan open bank"));
            assertNull(find(p,"Use as planner baseline"));assertNull(find(p,"Use selected swap in planner"));
            assertNotNull(find(p,"Budget slider"));assertNotNull(find(p,"Gear comparison"));
            assertNotNull(find(p,"Recommendation"));assertNotNull(find(p,"Find best full setup"));
            var manual=field(p,"Manual calculator panel",JPanel.class);
            assertFalse(manual.isVisible());
            field(p,"Advanced settings",JToggleButton.class).doClick();
            field(p,"Manual calculator",JToggleButton.class).doClick();
            assertTrue(manual.isVisible());assertNotNull(find(manual,"Current XP/hr"));
        });
    }
    @Test public void gearGridBoostAndStablePriceRefresh() throws Exception {
        var ready=new java.util.concurrent.CountDownLatch(1);
        var slots=new java.util.concurrent.CountDownLatch(1);
        TrainingPanel[] holder=new TrainingPanel[1];
        SwingUtilities.invokeAndWait(()->{
            var p=new TrainingPanel();holder[0]=p;
            var scim=UpgradePlannerTest.SCIM;
            var snap=EquipmentSnapshot.empty().bank(java.util.Set.of(scim.entry.id)).containers(java.util.Set.of(scim.entry.id),java.util.Set.of());
            p.updateEquipment(java.util.List.of(scim),UpgradePlannerTest.MAX,"Test bank",snap,java.util.List.of());
            field(p,"Super combat toggle",JCheckBox.class).doClick();
            p.updateAvailablePrayer(CrabOptimizer.Boost.PIETY);
            field(p,"Best prayer toggle",JCheckBox.class).doClick();
            var area=field(p,"Recommendation",JTextArea.class);
            area.getDocument().addDocumentListener(listener(ready,area,"Dragon scimitar"));
            field(p,"Find best supported gear",JButton.class).doClick();
        });
        assertTrue(ready.await(10,java.util.concurrent.TimeUnit.SECONDS));
        SwingUtilities.invokeAndWait(()->{
            var p=holder[0];var scim=UpgradePlannerTest.SCIM;
            assertTrue(field(p,"Recommendation",JTextArea.class).getText().contains("Super + Piety"));
            assertTrue(field(p,"Gear slot WEAPON",JButton.class).isEnabled());
            assertTrue(((Number)field(p,"Current DPS",JSpinner.class).getValue()).doubleValue()>0);
            var snap=EquipmentSnapshot.empty().bank(java.util.Set.of(scim.entry.id)).containers(java.util.Set.of(scim.entry.id),java.util.Set.of(123456));
            p.updateEquipment(java.util.List.of(scim),UpgradePlannerTest.MAX,"Price snapshot",snap,java.util.List.of(new UpgradePlanner.Quote(UpgradePlannerTest.AXE,2_000_000)));
            assertTrue(field(p,"Gear slot WEAPON",JButton.class).isEnabled());
            waitForCards(p,slots,"Zombie axe");
            field(p,"Gear slot WEAPON",JButton.class).doClick();
        });
        assertTrue(slots.await(10,java.util.concurrent.TimeUnit.SECONDS));
        SwingUtilities.invokeAndWait(()->{
            var p=holder[0];assertTrue(cards(p).contains("2,000,000 GP"));
            assertTrue(field(p,"slot alternatives",JPanel.class).getComponentCount()>0);
            look(p,28810);
            assertTrue(label(p,"Gear status").contains("2,000,000 GP total"));
            assertTrue(field(p,"Gear slot WEAPON",JButton.class).getToolTipText().contains("Zombie axe"));
            assertTrue(label(p,"Gear status").contains("Preview"));
            assertTrue(label(p,"Gear comparison").contains("<b>2m</b>"));
            field(p,"Gear back",JButton.class).doClick();
            assertTrue(field(p,"Gear slot WEAPON",JButton.class).getToolTipText().contains("Dragon scimitar"));
            look(p,28810);
            p.updateCatalogAudit(java.util.List.of("Test item — missing-requirements"));
            assertTrue(field(p,"Unmodeled gear",JToggleButton.class).isVisible());
            assertTrue(label(p,"Gear comparison").contains("<b>2m</b>"));
            field(p,"Search slot alternatives",JTextField.class).setText("fang");
            assertNull(find((Container)p,"Preview swap 28810"));
            field(p,"Search slot alternatives",JTextField.class).setText("zombie");
            assertNotNull(find((Container)p,"Preview swap 28810"));
            p.resetSession();assertFalse(field(p,"Gear slot WEAPON",JButton.class).isEnabled());
            assertEquals("",cards(p));
        });
    }
    @Test public void automaticOwnedSearchAndGearViews() throws Exception {
        var ready=new java.util.concurrent.CountDownLatch(1);
        var paid=new java.util.concurrent.CountDownLatch(1);
        var boosted=new java.util.concurrent.CountDownLatch(1);
        TrainingPanel[] holder=new TrainingPanel[1];
        SwingUtilities.invokeAndWait(()->{
            var p=new TrainingPanel();holder[0]=p;
            p.updateXp(new int[]{1000,2000,3000});
            var scim=UpgradePlannerTest.SCIM;
            var cape=UpgradePlannerTest.CAPE;
            var snapshot=EquipmentSnapshot.empty().bank(java.util.Set.of(scim.entry.id,cape.entry.id))
                .containers(java.util.Set.of(scim.entry.id),java.util.Set.of());
            var area=field(p,"Recommendation",JTextArea.class);
            area.getDocument().addDocumentListener(listener(ready,area,"Dragon scimitar"));
            p.updateEquipment(java.util.List.of(scim,cape),UpgradePlannerTest.MAX,"Test bank",snapshot,
                java.util.List.of(new UpgradePlanner.Quote(UpgradePlannerTest.AXE,2_000_000)));
            // No calculation button press: gear snapshot schedules it automatically.
        });
        assertTrue(ready.await(10,java.util.concurrent.TimeUnit.SECONDS));
        SwingUtilities.invokeAndWait(()->{
            var p=holder[0];
            assertTrue(label(p,"Gear time to target").matches(">?[0-9,.]+"));
            assertTrue(field(p,"Gear slot CAPE",JButton.class).getToolTipText().contains(UpgradePlannerTest.CAPE.entry.name));
            field(p,"Gear view WORN",JToggleButton.class).doClick();
            assertTrue(label(p,"Gear status").contains("best eligible stance"));
            assertEquals("CAPE — inspect alternatives · More XP available",field(p,"Gear slot CAPE",JButton.class).getToolTipText());
            field(p,"Gear view OWNED",JToggleButton.class).doClick();
            assertTrue(label(p,"Gear status").contains("Best owned"));
            var area=field(p,"Purchase results",JTextArea.class);
            area.getDocument().addDocumentListener(listener(paid,area,"Total purchase cost: 2,000,000 GP"));
            field(p,"Gear view AFFORDABLE",JToggleButton.class).doClick();
        });
        assertTrue(paid.await(10,java.util.concurrent.TimeUnit.SECONDS));
        SwingUtilities.invokeAndWait(()->{
            var p=holder[0];
            assertTrue(label(p,"Gear comparison").contains("<b>2m</b>"));
            var weapon=field(p,"Gear slot WEAPON",JButton.class);
            assertTrue(weapon.getAccessibleContext().getAccessibleDescription().contains("Purchase / charge"));
            assertEquals(EquipmentGrid.PURCHASE,((javax.swing.border.LineBorder)weapon.getBorder()).getLineColor());
            var cape=field(p,"Gear slot CAPE",JButton.class);
            assertTrue(cape.getAccessibleContext().getAccessibleDescription().contains("Scanned bank"));
            assertEquals(EquipmentGrid.QUIET,((javax.swing.border.LineBorder)cape.getBorder()).getLineColor());
            assertTrue(field(p,"Gear slot WEAPON",JButton.class).getToolTipText().contains("Zombie axe"));
            assertTrue(label(p,"Gear comparison").contains("<b>2m</b>"));
            assertTrue(field(p,"Gear comparison",JLabel.class).getToolTipText().matches("(?s).*Cost per hour saved: [0-9].*"));
            var explanation=field(p,"Gear comparison",JLabel.class).getToolTipText();
            assertTrue(explanation.contains("Excludes resale value"));
            field(p,"Target level",JSpinner.class).setValue(1);
            assertFalse(field(p,"Gear comparison",JLabel.class).getToolTipText().matches("(?s).*Cost per hour saved: [0-9].*"));
            field(p,"Target level",JSpinner.class).setValue(99);
            assertTrue(field(p,"Gear comparison",JLabel.class).getToolTipText().matches("(?s).*Cost per hour saved: [0-9].*"));
            field(p,"Gear view OWNED",JToggleButton.class).doClick();
            var area=field(p,"Recommendation",JTextArea.class);
            area.getDocument().addDocumentListener(listener(boosted,area,"Super combat (peak)"));
            field(p,"Super combat toggle",JCheckBox.class).doClick();
            assertFalse(field(p,"Preview fastest purchase",JButton.class).isEnabled());
        });
        assertTrue(boosted.await(10,java.util.concurrent.TimeUnit.SECONDS));
        SwingUtilities.invokeAndWait(()->{
            var p=holder[0];
            assertTrue(field(p,"Gear slot WEAPON",JButton.class).isEnabled());
            field(p,"Budget slider",JSlider.class).setValue(0);
            field(p,"Gear view AFFORDABLE",JToggleButton.class).doClick();
            assertTrue(label(p,"Gear comparison").contains("<b>0</b>"));
            p.resetSession();
            assertFalse(field(p,"Gear slot WEAPON",JButton.class).isEnabled());
        });
    }
    @Test public void wornViewShowsActualSlotsEvenWhenEstimateUnavailable() throws Exception {
        SwingUtilities.invokeAndWait(()->{
            var p=new TrainingPanel();var scim=UpgradePlannerTest.SCIM;
            var slots=java.util.Map.of(GearCatalog.Slot.WEAPON,scim.entry.id,GearCatalog.Slot.HEAD,123456);
            var snap=EquipmentSnapshot.empty().containers(java.util.Set.of(scim.entry.id,123456,987654),java.util.Set.of(),slots,987654,true);
            p.updateEquipment(java.util.List.of(scim),UpgradePlannerTest.MAX,"Test worn",snap,java.util.List.of());
            field(p,"Gear view WORN",JToggleButton.class).doClick();
            assertTrue(field(p,"Gear slot HEAD",JButton.class).getToolTipText().contains("123456"));
            assertTrue(field(p,"Gear slot WEAPON",JButton.class).getToolTipText().contains(Integer.toString(scim.entry.id)));
            assertTrue(field(p,"Gear slot AMMO",JButton.class).isVisible());
            assertEquals("—",label(p,"Gear summary"));
            assertTrue(field(p,"Unsupported worn warning",JLabel.class).isVisible());
            assertTrue(label(p,"Unsupported worn warning").contains("123456"));
            assertFalse(label(p,"Unsupported worn warning").contains("987654"));
            var safe=EquipmentSnapshot.empty().containers(java.util.Set.of(scim.entry.id,987654),java.util.Set.of(),
                java.util.Map.of(GearCatalog.Slot.WEAPON,scim.entry.id),987654,true);
            p.updateEquipment(java.util.List.of(scim),UpgradePlannerTest.MAX,"Test neutral ammo",safe,java.util.List.of());
            assertTrue(label(p,"Gear summary").matches("[0-9,]+"));
            assertTrue(label(p,"Gear status").contains("ammo excluded"));
            assertFalse(field(p,"Unsupported worn warning",JLabel.class).isVisible());
            p.resetSession();assertFalse(field(p,"Gear slot AMMO",JButton.class).isVisible());
        });
    }
    @Test public void changingBudgetWithoutBankRequestsPricesAndRefreshes() throws Exception {
        var ready=new java.util.concurrent.CountDownLatch(1);
        var requested=new java.util.concurrent.CountDownLatch(1);
        var paid=new java.util.concurrent.CountDownLatch(1);
        var changed=new java.util.concurrent.CountDownLatch(1);
        TrainingPanel[] holder=new TrainingPanel[1];
        var scim=UpgradePlannerTest.SCIM;
        var snap=EquipmentSnapshot.empty().containers(java.util.Set.of(scim.entry.id),java.util.Set.of());
        SwingUtilities.invokeAndWait(()->{
            var p=new TrainingPanel(requested::countDown,null);holder[0]=p;
            var area=field(p,"Recommendation",JTextArea.class);
            area.getDocument().addDocumentListener(listener(ready,area,"Dragon scimitar"));
            p.updateEquipment(java.util.List.of(scim),UpgradePlannerTest.MAX,"No bank",snap,java.util.List.of());
        });
        assertTrue(ready.await(10,java.util.concurrent.TimeUnit.SECONDS));
        SwingUtilities.invokeAndWait(()->{
            var p=holder[0];assertTrue(field(p,"Read cached GE prices",JButton.class).isEnabled());
            assertTrue(label(p,"Equipment status").contains("Open your bank to scan automatically"));
            field(p,"Purchase budget GP",JSpinner.class).setValue(2_000_000L);
        });
        assertTrue(requested.await(10,java.util.concurrent.TimeUnit.SECONDS));
        SwingUtilities.invokeAndWait(()->{
            var p=holder[0];var area=field(p,"Purchase results",JTextArea.class);
            area.getDocument().addDocumentListener(listener(paid,area,"Total purchase cost: 2,000,000 GP"));
            p.updateEquipment(java.util.List.of(scim),UpgradePlannerTest.MAX,"Cached price snapshot read.",snap,
                java.util.List.of(new UpgradePlanner.Quote(UpgradePlannerTest.AXE,2_000_000)));
        });
        assertTrue(paid.await(10,java.util.concurrent.TimeUnit.SECONDS));
        SwingUtilities.invokeAndWait(()->{
            var p=holder[0];var area=field(p,"Purchase results",JTextArea.class);
            assertTrue(area.getText().contains("Bank not scanned"));
            area.getDocument().addDocumentListener(listener(changed,area,"No supported purchase combination"));
            field(p,"Purchase budget GP",JSpinner.class).setValue(1_000_000L);
        });
        assertTrue(changed.await(10,java.util.concurrent.TimeUnit.SECONDS));
        SwingUtilities.invokeAndWait(()->holder[0].resetSession());
    }
    @Test public void budgetChangeRefreshesOpenSlotAndVisibleGear() throws Exception {
        var ready=new java.util.concurrent.CountDownLatch(1);
        var initial=new java.util.concurrent.CountDownLatch(1);
        var refreshed=new java.util.concurrent.CountDownLatch(1);
        TrainingPanel[] holder=new TrainingPanel[1];
        SwingUtilities.invokeAndWait(()->{
            var p=new TrainingPanel();holder[0]=p;
            var scim=UpgradePlannerTest.SCIM;
            var snap=EquipmentSnapshot.empty().containers(java.util.Set.of(scim.entry.id),java.util.Set.of());
            var area=field(p,"Recommendation",JTextArea.class);
            area.getDocument().addDocumentListener(listener(ready,area,"Dragon scimitar"));
            p.updateEquipment(java.util.List.of(scim),UpgradePlannerTest.MAX,"Test bank",snap,
                java.util.List.of(new UpgradePlanner.Quote(UpgradePlannerTest.AXE,2_000_000)));
        });
        assertTrue(ready.await(10,java.util.concurrent.TimeUnit.SECONDS));
        SwingUtilities.invokeAndWait(()->{
            var p=holder[0];
            waitForCards(p,initial,"Zombie axe");
            field(p,"Gear slot WEAPON",JButton.class).doClick();
        });
        assertTrue(initial.await(10,java.util.concurrent.TimeUnit.SECONDS));
        SwingUtilities.invokeAndWait(()->{
            var p=holder[0];
            look(p,28810);
            waitForCards(p,refreshed,"No eligible alternatives");
            field(p,"Purchase budget GP",JSpinner.class).setValue(1_000_000L);
        });
        assertTrue(refreshed.await(10,java.util.concurrent.TimeUnit.SECONDS));
        SwingUtilities.invokeAndWait(()->{
            var p=holder[0];
            assertTrue(field(p,"Gear view AFFORDABLE",JToggleButton.class).isSelected());
            assertTrue(field(p,"Gear slot WEAPON",JButton.class).getToolTipText().contains("Dragon scimitar"));
            assertFalse(field(p,"Gear back",JButton.class).isVisible());
            p.resetSession();
        });
    }
    @Test public void preferencesSurviveFreshPanelAndSessionReset() throws Exception {
        SwingUtilities.invokeAndWait(()->{
            var original=new TrainingPanel();
            var saved=new java.util.concurrent.atomic.AtomicReference<SavedState.Preferences>();
            original.setPreferencesSink(saved::set);
            field(original,"Skill",JComboBox.class).setSelectedItem(TrainingMath.Skill.DEFENCE);
            field(original,"Target level",JSpinner.class).setValue(90);
            field(original,"Combat uptime (%)",JSpinner.class).setValue(85);
            field(original,"Super combat toggle",JCheckBox.class).doClick();
            original.updateAvailablePrayer(CrabOptimizer.Boost.PIETY);
            field(original,"Best prayer toggle",JCheckBox.class).doClick();
            field(original,"Budget slider",JSlider.class).setValue(BudgetScale.last());
            field(original,"Advanced settings",JToggleButton.class).doClick();
            field(original,"Purchase details",JToggleButton.class).doClick();
            assertNotNull(saved.get());
            var restored=new TrainingPanel();
            String legacy=saved.get().encode().replaceFirst("\\|0\\|false$","|1");
            restored.restorePreferences(SavedState.Preferences.decode(legacy));
            assertEquals(original.preferences().encode(),restored.preferences().encode());
            assertTrue(field(restored,"Super combat toggle",JCheckBox.class).isSelected());
            assertTrue(field(restored,"Best prayer toggle",JCheckBox.class).isSelected());
            assertFalse(field(restored,"Purchase budget GP",JSpinner.class).isEnabled());
            assertEquals("No budget limit",label(restored,"Budget selection"));
            restored.resetSession();
            assertEquals(original.preferences().encode(),restored.preferences().encode());
            original.cancelSearch();restored.cancelSearch();
        });
    }
    @Test public void budgetAllowsUnderlevelScytheButQuestToggleControlsRing() throws Exception {
        var ready=new java.util.concurrent.CountDownLatch(1);
        var legal=new java.util.concurrent.CountDownLatch(1);
        var future=new java.util.concurrent.CountDownLatch(1);
        TrainingPanel[] holder=new TrainingPanel[1];
        SwingUtilities.invokeAndWait(()->{
            var p=new TrainingPanel();holder[0]=p;
            var scim=UpgradePlannerTest.SCIM;
            var ring=UpgradePlannerTest.g(28307,0,12);
            var scythe=UpgradePlannerTest.g(22325,110,75);
            var lv=new GearCatalog.Levels(79,89,99,99,99,99);
            var snap=EquipmentSnapshot.empty().bank(java.util.Set.of(scim.entry.id)).containers(java.util.Set.of(scim.entry.id),java.util.Set.of());
            var area=field(p,"Recommendation",JTextArea.class);
            area.getDocument().addDocumentListener(listener(ready,area,"Dragon scimitar"));
            p.updateFutureGear(java.util.Map.of(28307,"Defeat Vardorvis"),java.util.List.of());
            p.updateEquipment(java.util.List.of(scim),lv,"Test bank",snap,
                java.util.List.of(new UpgradePlanner.Quote(ring,50_000_000),new UpgradePlanner.Quote(scythe,500_000_000)));
            field(p,"Budget slider",JSlider.class).setValue(BudgetScale.last());
        });
        assertTrue(ready.await(10,java.util.concurrent.TimeUnit.SECONDS));
        SwingUtilities.invokeAndWait(()->{
            var p=holder[0];var area=field(p,"Purchase results",JTextArea.class);
            area.getDocument().addDocumentListener(listener(legal,area,"Total purchase cost: 500,000,000 GP"));
            if(area.getText().contains("Total purchase cost: 500,000,000 GP"))legal.countDown();
            assertFalse(field(p,"Include quest-locked gear",JCheckBox.class).isSelected());
        });
        assertTrue(legal.await(10,java.util.concurrent.TimeUnit.SECONDS));
        SwingUtilities.invokeAndWait(()->{
            var p=holder[0];
            var weapon=field(p,"Gear slot WEAPON",JButton.class);
            assertTrue(weapon.getToolTipText(),weapon.getToolTipText().contains("Scythe"));
            assertTrue(weapon.getToolTipText(),weapon.getToolTipText().contains("Attack 80 (you: 79)"));
            assertEquals(EquipmentGrid.LOCKED,((javax.swing.border.LineBorder)weapon.getBorder()).getLineColor());
            var area=field(p,"Purchase results",JTextArea.class);
            area.getDocument().addDocumentListener(listener(future,area,"Ultor ring"));
            field(p,"Include quest-locked gear",JCheckBox.class).doClick();
        });
        assertTrue(future.await(10,java.util.concurrent.TimeUnit.SECONDS));
        SwingUtilities.invokeAndWait(()->{
            var p=holder[0];
            assertTrue(label(p,"Gear note").contains("not usable yet"));
            var weapon=field(p,"Gear slot WEAPON",JButton.class);
            assertTrue(weapon.getToolTipText(),weapon.getToolTipText().contains("Scythe"));
            assertTrue(weapon.getToolTipText(),weapon.getToolTipText().contains("Attack 80 (you: 79)"));
            assertEquals(EquipmentGrid.LOCKED,((javax.swing.border.LineBorder)weapon.getBorder()).getLineColor());
            var ring=field(p,"Gear slot RING",JButton.class);
            assertTrue(ring.getToolTipText().contains("Defeat Vardorvis"));
            assertEquals(EquipmentGrid.LOCKED,((javax.swing.border.LineBorder)ring.getBorder()).getLineColor());
            assertTrue(SavedState.Preferences.decode(p.preferences().encode()).questGear);
            p.resetSession();
        });
    }
    @Test public void compactControlsAndTransientSourceNotice() throws Exception {
        SwingUtilities.invokeAndWait(()->{
            var p=new TrainingPanel();
            var slider=field(p,"Budget slider",JSlider.class);
            assertEquals(BudgetScale.last()+1,slider.getLabelTable().size());
            slider.setValue(6);
            assertTrue(field(p,"Purchase budget GP",JSpinner.class).isVisible());
            assertFalse(field(p,"Budget selection",JLabel.class).isVisible());
            slider.setValue(BudgetScale.last());
            assertFalse(field(p,"Purchase budget GP",JSpinner.class).isVisible());
            assertTrue(field(p,"Budget selection",JLabel.class).isVisible());
            var scim=UpgradePlannerTest.SCIM;
            var snap=EquipmentSnapshot.empty().bank(java.util.Set.of(scim.entry.id,123456))
                .containers(java.util.Set.of(scim.entry.id),java.util.Set.of());
            p.updateEquipment(java.util.List.of(scim),UpgradePlannerTest.MAX,"Test bank",snap,java.util.List.of());
            assertEquals("Bank updated",label(p,"Equipment status"));
            assertFalse(field(p,"Unsupported worn warning",JLabel.class).isVisible());
            p.updateCatalogAudit(java.util.List.of("Unknown test item"));
            var advanced=field(p,"Advanced settings",JToggleButton.class);
            assertFalse(field(p,"Unmodeled gear",JToggleButton.class).getParent().isVisible());
            advanced.doClick();
            assertTrue(field(p,"Unmodeled gear",JToggleButton.class).getParent().isVisible());
            assertTrue(SwingUtilities.isDescendingFrom(field(p,"Forget saved bank",JButton.class),field(p,"Unmodeled gear",JToggleButton.class).getParent()));
            p.resetSession();p.dispose();
        });
    }
    @Test public void insightsLiveSessionCostsAndProjection() throws Exception {
        var ready=new java.util.concurrent.CountDownLatch(1);
        TrainingPanel[] holder=new TrainingPanel[1];
        SwingUtilities.invokeAndWait(()->{
            var p=new TrainingPanel();holder[0]=p;
            var g=UpgradePlannerTest.SCIM;
            var xp=TrainingMath.xpForLevel(80);
            p.updateXp(new int[]{xp,xp,xp});
            p.updateEquipment(java.util.List.of(g),new GearCatalog.Levels(80,80,80,80,80,80),"Test",
                EquipmentSnapshot.empty().bank(java.util.Set.of(g.entry.id)).containers(java.util.Set.of(g.entry.id),java.util.Set.of()),java.util.List.of());
            var output=field(p,"Recommendation",JTextArea.class);
            output.getDocument().addDocumentListener(new javax.swing.event.DocumentListener(){
                public void insertUpdate(javax.swing.event.DocumentEvent e){if(output.getText().contains("Dragon scimitar"))ready.countDown();}
                public void removeUpdate(javax.swing.event.DocumentEvent e){}
                public void changedUpdate(javax.swing.event.DocumentEvent e){}
            });
            field(p,"Find best supported gear",JButton.class).doClick();
        });
        assertTrue(ready.await(10,java.util.concurrent.TimeUnit.SECONDS));
        SwingUtilities.invokeAndWait(()->{
            var p=holder[0];
            field(p,"Advanced settings",JToggleButton.class).doClick();
            field(p,"Training insights",JToggleButton.class).doClick();
            p.updateSupplyPrices(new TrainingUpkeep.Prices(10000,20000,8000,300,5000,2000000));
            p.updateLiveBoosts(LiveBoosts.read(95,97,80,java.util.Set.of(net.runelite.api.Prayer.PIETY)));
            assertTrue(label(p,"Observed boosts").contains("Attack 95 / 80"));
            assertTrue(label(p,"Observed boosts").contains("PIETY"));
            assertTrue(label(p,"Level-aware projection").contains("With level-ups"));
            assertTrue(label(p,"Upkeep estimate").contains("Upkeep:"));
            int xp=TrainingMath.xpForLevel(80);
            p.updateXp(new int[]{xp+100,xp+100,xp+100});
            assertTrue(label(p,"Session XP comparison").contains("100 XP"));
            assertTrue(label(p,"Actual XP rate").contains("Measuring"));
            assertEquals(" ",label(p,"Actual time to target"));
            field(p,"Reset XP session",JButton.class).doClick();
            assertTrue(label(p,"Actual XP rate").contains("—"));
            p.resetSession();assertFalse(field(p,"Reset XP session",JButton.class).isEnabled());
            assertTrue(label(p,"Observed boosts").contains("Log in"));
            p.dispose();
        });
    }
    @Test public void combatStyleSelectorSwitchesAndTracksSelectedXp() throws Exception {
        SwingUtilities.invokeAndWait(()->{
            var p=new TrainingPanel();
            var selector=field(p,"Skill",JComboBox.class);
            var lv=new GearCatalog.Levels(80,90,80,99,85,90);
            var snap=EquipmentSnapshot.empty().bank(java.util.Set.of(12926,27235,27238,27241,1381))
                .containers(java.util.Set.of(12926),java.util.Set.of());
            int[] xp={100,200,300,400,500};
            p.updateXp(xp);
            p.updateOtherStyles(lv,snap,java.util.Map.of(11230,1000L,12934,200L,558,10L),70,false,false,false,false);
            selector.setSelectedItem(TrainingMath.Skill.RANGED);
            assertFalse(field(p,"Advanced settings",JToggleButton.class).isVisible());
            assertTrue(field(p,"Style potion",JCheckBox.class).getText().contains("ranging"));
            p.updateXp(new int[]{100,200,300,500,500});
            assertTrue(label(p,"Actual XP rate").contains("Measuring"));
            assertEquals(" ",label(p,"Actual time to target"));
            selector.setSelectedItem(TrainingMath.Skill.MAGIC);
            assertTrue(field(p,"Style potion",JCheckBox.class).getText().contains("magic"));
            assertTrue(label(p,"Actual XP rate").contains("—"));
            p.updateXp(new int[]{100,200,300,500,600});
            assertTrue(label(p,"Actual XP rate").contains("Measuring"));
            selector.setSelectedItem(TrainingMath.Skill.STRENGTH);
            assertTrue(field(p,"Advanced settings",JToggleButton.class).isVisible());
            assertTrue(label(p,"Actual XP rate").contains("—"));
            p.resetSession();p.dispose();
        });
    }
    @Test public void rangedSlotCardsPreviewAndReturn() throws Exception {
        var ready=new java.util.concurrent.CountDownLatch(1);
        TrainingPanel[] holder=new TrainingPanel[1];
        SwingUtilities.invokeAndWait(()->{
            var p=new TrainingPanel();holder[0]=p;
            field(p,"Skill",JComboBox.class).setSelectedItem(TrainingMath.Skill.RANGED);
            var lv=new GearCatalog.Levels(82,91,80,99,90,89);
            var snap=EquipmentSnapshot.empty().bank(java.util.Set.of(12926,27235,27238,27241,2491,26235,22109));
            var estimate=field(p,"Gear summary",JLabel.class);
            estimate.addPropertyChangeListener("text",e->{if(estimate.getText().matches("[0-9,]+"))ready.countDown();});
            p.updateXp(new int[]{100,200,300,10000000,500});
            p.updateOtherStyles(lv,snap,java.util.Map.of(11230,1000L,12934,200L),70,false,false,false,false);
        });
        assertTrue(ready.await(10,java.util.concurrent.TimeUnit.SECONDS));
        SwingUtilities.invokeAndWait(()->{
            var p=holder[0];var hands=field(p,"Style gear HANDS",JButton.class);
            assertTrue(hands.getToolTipText().contains("Zaryte vambraces"));
            assertFalse(field(p,"Style list",JPanel.class).isVisible());
            hands.doClick();
            assertTrue(field(p,"Style list",JPanel.class).isVisible());
            var preview=field(p,"Use 2491",JButton.class);
            assertNotNull(preview);preview.doClick();
            assertTrue(hands.getToolTipText().toLowerCase(java.util.Locale.ROOT).contains("d'hide"));
            field(p,"Unpin HANDS",JButton.class).doClick();
            assertTrue(hands.getToolTipText().contains("Zaryte vambraces"));assertNull(find((Container)p,"Unpin HANDS"));
            p.dispose();
        });
    }
    @Test public void meleeEconomicPreviewUsesSelectedStanceAndReturnsToBest() throws Exception {
        var ready=new java.util.concurrent.CountDownLatch(1);
        var compared=new java.util.concurrent.CountDownLatch(1);
        TrainingPanel[] holder=new TrainingPanel[1];
        SwingUtilities.invokeAndWait(()->{
            var p=new TrainingPanel();holder[0]=p;
            field(p,"Skill",JComboBox.class).setSelectedItem(TrainingMath.Skill.ATTACK);
            var lv=new GearCatalog.Levels(99,99,99,99,99,99);
            var whip=new CrabOptimizer.Gear(GearCatalog.ITEMS.get(4151),0,82,0,82);
            var tentacle=new CrabOptimizer.Gear(GearCatalog.ITEMS.get(12006),0,90,0,86);
            var snap=EquipmentSnapshot.empty().bank(java.util.Set.of(4151,12006));
            var button=field(p,"Melee economic comparison",JButton.class);
            button.addPropertyChangeListener("visible",e->{if(Boolean.TRUE.equals(e.getNewValue()))ready.countDown();});
            button.addComponentListener(new java.awt.event.ComponentAdapter(){
                public void componentShown(java.awt.event.ComponentEvent e){ready.countDown();}
            });
            p.updateSupplyPrices(new TrainingUpkeep.Prices(10000,20000,8000,300,5000,2000000));
            p.updateEquipment(java.util.List.of(whip,tentacle),lv,"Test bank",snap,java.util.List.of());
            field(p,"Find best supported gear",JButton.class).doClick();
        });
        // The component is headless; also poll the displayed result on EDT.
        for(int i=0;i<100&&ready.getCount()!=0;i++){
            SwingUtilities.invokeAndWait(()->{if(field(holder[0],"Melee economic comparison",JButton.class).isVisible())ready.countDown();});
            if(ready.getCount()!=0)Thread.sleep(20);
        }
        assertEquals(0,ready.getCount());
        SwingUtilities.invokeAndWait(()->{
            var p=holder[0];var button=field(p,"Melee economic comparison",JButton.class);
            button.addPropertyChangeListener("enabled",e->{if(Boolean.TRUE.equals(e.getNewValue()))compared.countDown();});
            button.doClick();
        });
        assertTrue(compared.await(10,java.util.concurrent.TimeUnit.SECONDS));
        SwingUtilities.invokeAndWait(()->{
            var p=holder[0];var results=field(p,"Melee economic results",JPanel.class);
            JButton cheap=null;
            for(var c:results.getComponents())if(c instanceof JButton&&((JButton)c).getText().contains("Lowest known GP/1m XP"))cheap=(JButton)c;
            assertNotNull(cheap);assertTrue(cheap.getText().contains("Abyssal whip"));cheap.doClick();
            assertTrue(field(p,"Gear back",JButton.class).isVisible());
            field(p,"Gear back",JButton.class).doClick();
            assertFalse(field(p,"Gear back",JButton.class).isVisible());
            p.dispose();
        });
    }
    @Test public void economicPreviewIsOptInAndCanReturnToXpWinner() throws Exception {
        var ready=new java.util.concurrent.CountDownLatch(1);
        var compared=new java.util.concurrent.CountDownLatch(1);
        TrainingPanel[] holder=new TrainingPanel[1];
        SwingUtilities.invokeAndWait(()->{
            var p=new TrainingPanel();holder[0]=p;
            field(p,"Skill",JComboBox.class).setSelectedItem(TrainingMath.Skill.RANGED);
            var lv=new GearCatalog.Levels(99,99,99,99,99,99);
            var snap=EquipmentSnapshot.empty().bank(java.util.Set.of(861,10499,1718,19547));
            var estimate=field(p,"Gear summary",JLabel.class);
            estimate.addPropertyChangeListener("text",e->{if(estimate.getText().matches("[0-9,]+"))ready.countDown();});
            var quotes=new java.util.HashMap<Integer,Long>();
            for(var a:StyleIndex.RANGED.projectiles(OtherStyleOptimizer.ITEMS.get(861)))quotes.put(a.gear.getId(),1000L);
            quotes.put(882,1L);
            p.updateXp(new int[]{100,200,300,10000000,500});
            p.updateOtherStyles(lv,snap,quotes,70,false,false,false,false);
        });
        assertTrue(ready.await(10,java.util.concurrent.TimeUnit.SECONDS));
        SwingUtilities.invokeAndWait(()->{
            var p=holder[0];var results=field(p,"Style economic results",JPanel.class);
            assertEquals(0,results.getComponentCount());
            var button=field(p,"Style economic comparison",JButton.class);
            assertTrue(button.isVisible());
            button.addPropertyChangeListener("enabled",e->{if(Boolean.TRUE.equals(e.getNewValue()))compared.countDown();});
            button.doClick();
        });
        assertTrue(compared.await(10,java.util.concurrent.TimeUnit.SECONDS));
        SwingUtilities.invokeAndWait(()->{
            var p=holder[0];var results=field(p,"Style economic results",JPanel.class);
            JButton cheap=null;
            for(var c:results.getComponents())if(c instanceof JButton&&((JButton)c).getText().contains("Lowest known GP/1m XP"))cheap=(JButton)c;
            assertNotNull(cheap);cheap.doClick();
            assertTrue(field(p,"Style back",JButton.class).isVisible());
            assertTrue(field(p,"Style gear AMMO",JButton.class).getToolTipText().contains("Bronze arrow"));
            field(p,"Style back",JButton.class).doClick();
            assertFalse(field(p,"Style back",JButton.class).isVisible());
            p.dispose();
        });
    }
    @Test public void wornUpgradeHintsAreDismissedByInspection() throws Exception{
        var ready=new java.util.concurrent.CountDownLatch(1);
        TrainingPanel[] holder=new TrainingPanel[1];
        SwingUtilities.invokeAndWait(()->{
            var p=new TrainingPanel();holder[0]=p;
            field(p,"Skill",JComboBox.class).setSelectedItem(TrainingMath.Skill.RANGED);
            field(p,"Gear view WORN",JToggleButton.class).doClick();
            var lv=new GearCatalog.Levels(82,91,80,99,90,89);
            var snap=EquipmentSnapshot.empty().bank(java.util.Set.of(861,882,10499)).containers(java.util.Set.of(861,882,10499),java.util.Set.of());
            var estimate=field(p,"Gear summary",JLabel.class);
            estimate.addPropertyChangeListener("text",e->{if(estimate.getText().matches("[0-9,]+"))ready.countDown();});
            p.updateXp(new int[]{100,200,300,10000000,500});
            p.updateOtherStyles(lv,snap,java.util.Map.of(882,10L,892,100L),70,false,false,false,false);
        });
        assertTrue(ready.await(10,java.util.concurrent.TimeUnit.SECONDS));
        SwingUtilities.invokeAndWait(()->{
            var p=holder[0];var cape=field(p,"Style gear CAPE",JButton.class);var ammo=field(p,"Style gear AMMO",JButton.class);
            assertEquals(Boolean.TRUE,cape.getClientProperty("upgradeHint"));
            assertEquals(Boolean.TRUE,ammo.getClientProperty("upgradeHint"));
            cape.doClick();assertEquals(Boolean.FALSE,cape.getClientProperty("upgradeHint"));
            ammo.doClick();assertEquals(Boolean.FALSE,ammo.getClientProperty("upgradeHint"));
            p.dispose();
        });
    }
    @Test public void rangedBudgetShowsLockedItemInGridWithMissingLevel() throws Exception{
        var ready=new java.util.concurrent.CountDownLatch(1);
        TrainingPanel[] holder=new TrainingPanel[1];
        SwingUtilities.invokeAndWait(()->{
            var p=new TrainingPanel();holder[0]=p;
            field(p,"Skill",JComboBox.class).setSelectedItem(TrainingMath.Skill.RANGED);
            field(p,"Gear view AFFORDABLE",JToggleButton.class).doClick();
            field(p,"Budget slider",JSlider.class).setValue(field(p,"Budget slider",JSlider.class).getMaximum());
            var lv=new GearCatalog.Levels(82,91,80,82,81,89);
            var snap=EquipmentSnapshot.empty().bank(java.util.Set.of(12926,19547));
            var estimate=field(p,"Gear summary",JLabel.class);
            estimate.addPropertyChangeListener("text",e->{if(estimate.getText().matches("[0-9,]+"))ready.countDown();});
            p.updateXp(new int[]{100,200,300,10000000,500});
            p.updateOtherStyles(lv,snap,java.util.Map.of(33639,150_000_000L,11230,1000L,12934,200L),70,false,false,false,false);
        });
        assertTrue(ready.await(10,java.util.concurrent.TimeUnit.SECONDS));
        SwingUtilities.invokeAndWait(()->{
            var p=holder[0];var neck=field(p,"Style gear NECK",JButton.class);
            assertTrue(neck.getToolTipText(),neck.getToolTipText().contains("Necklace of rupture"));
            assertTrue(neck.getToolTipText(),neck.getToolTipText().contains("Locked: 90 Hitpoints (you: 89)"));
            assertEquals(EquipmentGrid.LOCKED,((javax.swing.border.LineBorder)neck.getBorder()).getLineColor());
            p.dispose();
        });
    }
    @Test public void blowpipeShowsPhysicalBlessingAndDartsUnderWeapon() throws Exception {
        var ready=new java.util.concurrent.CountDownLatch(1);
        TrainingPanel[] holder=new TrainingPanel[1];
        SwingUtilities.invokeAndWait(()->{
            var p=new TrainingPanel();holder[0]=p;
            field(p,"Skill",JComboBox.class).setSelectedItem(TrainingMath.Skill.RANGED);
            field(p,"Gear view WORN",JToggleButton.class).doClick();
            var lv=new GearCatalog.Levels(82,91,80,99,90,89);
            var snap=EquipmentSnapshot.empty().bank(java.util.Set.of(12926,20235,22947))
                .containers(java.util.Set.of(12926,20235),java.util.Set.of(),java.util.Map.of(),20235,true);
            var estimate=field(p,"Gear summary",JLabel.class);
            estimate.addPropertyChangeListener("text",e->{if(estimate.getText().matches("[0-9,]+"))ready.countDown();});
            p.updateXp(new int[]{100,200,300,10000000,500});
            p.updateOtherStyles(lv,snap,java.util.Map.of(25849,300L,11230,1000L,12934,200L),70,false,false,false,false);
        });
        assertTrue(ready.await(10,java.util.concurrent.TimeUnit.SECONDS));
        SwingUtilities.invokeAndWait(()->{
            var p=holder[0];var weapon=field(p,"Style gear WEAPON",JButton.class);
            var ammo=field(p,"Style gear AMMO",JButton.class);var cape=field(p,"Style gear CAPE",JButton.class);
            assertEquals(20235,ammo.getClientProperty("item"));
            assertTrue(ammo.getToolTipText().contains("Ancient blessing"));
            assertTrue(weapon.getToolTipText().contains("Loaded darts (assumed)"));
            assertEquals(Boolean.TRUE,cape.getClientProperty("upgradeHint"));
            assertEquals(Boolean.FALSE,ammo.getClientProperty("upgradeHint"));
            ammo.doClick();
            assertFalse(field(p,"Style supply choice",JComboBox.class).isVisible());
            var before=label(p,"Gear summary");
            field(p,"Use 22947",JButton.class).doClick();
            assertTrue(ammo.getToolTipText().contains("Rada's blessing 4"));
            assertEquals(before,label(p,"Gear summary"));
            field(p,"Style back",JButton.class).doClick();
            assertEquals(20235,ammo.getClientProperty("item"));
            var darts=field(p,"Style gear DARTS",JButton.class);
            assertTrue(darts.isVisible());assertTrue(darts.getToolTipText().contains("Loaded (assumed)"));
            var grid=darts.getParent();assertEquals(9,grid.getComponentZOrder(darts));
            darts.doClick();
            var supply=field(p,"Style supply choice",JComboBox.class);
            assertTrue(supply.isVisible());
            assertEquals("Auto loaded darts",supply.getItemAt(0));
            // Four versions of each dart, one line for each kind.
            var offered=new java.util.ArrayList<String>();for(int i=1;i<supply.getItemCount();i++)offered.add(supply.getItemAt(i).toString());
            assertTrue(offered.toString(),offered.contains("Rune dart")&&offered.stream().noneMatch(o->o.contains("(p")));
            assertEquals(offered.size(),new java.util.HashSet<>(offered).size());
            var names=new java.util.ArrayList<String>();var all=new StringBuilder();
            for(var c:field(p,"Style alternatives",JPanel.class).getComponents())if(c instanceof JPanel){String t=texts((JPanel)c);all.append(t);names.add(t.replaceAll("(?s).*<b>(.*?)</b>.*","$1"));}
            else if(c instanceof JLabel)all.append(((JLabel)c).getText());
            assertTrue(names.toString(),names.size()>3&&names.size()==new java.util.HashSet<>(names).size());
            assertTrue(all.toString(),all.toString().contains("GP/XP")&&all.toString().contains("Price missing"));
            assertFalse("only darts",all.toString().toLowerCase().contains("bow"));
            cape.doClick();assertEquals(Boolean.FALSE,cape.getClientProperty("upgradeHint"));
            p.dispose();
        });
    }
    @Test public void magicSpellSelectorVisibleAndAncientsClearlyAvailable() throws Exception{
        SwingUtilities.invokeAndWait(()->{
            var p=new TrainingPanel();
            field(p,"Skill",JComboBox.class).setSelectedItem(TrainingMath.Skill.MAGIC);
            var spell=field(p,"Magic spell selector",JComboBox.class);assertTrue(spell.isVisible());
            var lv=new GearCatalog.Levels(99,99,99,99,99,99,java.util.Map.of("ancient",1));
            p.updateOtherStyles(lv,EquipmentSnapshot.empty().bank(java.util.Set.of(4675)),java.util.Map.of(555,5L,560,200L,565,300L),70,false,false,false,false);
            int ice=Spell.ICE_BARRAGE.ordinal()+1;
            assertEquals("Ancient: Ice Barrage",spell.getItemAt(ice));spell.setSelectedIndex(ice);assertEquals(ice,spell.getSelectedIndex());
            p.updateOtherStyles(UpgradePlannerTest.MAX,EquipmentSnapshot.empty(),java.util.Map.of(),70,false,false,false,false);
            assertTrue(spell.getItemAt(ice).toString().contains("Locked"));
            spell.setSelectedIndex(ice);assertEquals(0,spell.getSelectedIndex());
            field(p,"Skill",JComboBox.class).setSelectedItem(TrainingMath.Skill.STRENGTH);assertFalse(spell.getParent().isVisible());p.dispose();
        });
    }
    @Test public void meleeCapeRewardGlowAndManualPreview() throws Exception{
        var ready=new java.util.concurrent.CountDownLatch(1);
        TrainingPanel[] holder=new TrainingPanel[1];
        SwingUtilities.invokeAndWait(()->{
            var p=new TrainingPanel();holder[0]=p;
            var scim=UpgradePlannerTest.SCIM;
            var snap=EquipmentSnapshot.empty().bank(java.util.Set.of(scim.entry.id)).containers(java.util.Set.of(scim.entry.id),java.util.Set.of());
            var area=field(p,"Recommendation",JTextArea.class);area.getDocument().addDocumentListener(listener(ready,area,"Dragon scimitar"));
            p.updateEquipment(java.util.List.of(scim),UpgradePlannerTest.MAX,"Test bank",snap,java.util.List.of());
        });
        assertTrue(ready.await(10,java.util.concurrent.TimeUnit.SECONDS));
        var alternatives=new java.util.concurrent.CountDownLatch(1);
        SwingUtilities.invokeAndWait(()->{
            var p=holder[0];var cape=field(p,"Gear slot CAPE",JButton.class);
            assertTrue(Boolean.TRUE.equals(cape.getClientProperty("upgradeHint")));
            waitForCards(p,alternatives,"Infernal cape");
            cape.doClick();assertEquals(Boolean.FALSE,cape.getClientProperty("upgradeHint"));
        });
        assertTrue(alternatives.await(10,java.util.concurrent.TimeUnit.SECONDS));
        SwingUtilities.invokeAndWait(()->{
            var p=holder[0];var cape=field(p,"Gear slot CAPE",JButton.class);
            look(p,21295);
            assertTrue(cape.getToolTipText().contains("Unowned reward"));
            assertEquals(EquipmentGrid.LOCKED,((javax.swing.border.LineBorder)cape.getBorder()).getLineColor());
            assertTrue(label(p,"Gear status").contains("Unowned reward"));
            p.dispose();
        });
    }
    /** Without any input: prices are requested, every style is loaded, and from
     * then on each budget, style and quest choice is answered immediately. */
    @Test(timeout=60000) public void everythingLoadsByItselfAndStaysReady() throws Exception {
        var fixture=new MeleeFixture(9,.05,.12,java.util.Set.of(4587));
        var quotes=new java.util.ArrayList<UpgradePlanner.Quote>();for(var q:fixture.quotes)quotes.add(new UpgradePlanner.Quote(q.gear,q.price*40));
        var lv=MeleeFixture.levels(80,80,java.util.Map.of());
        var ids=new java.util.HashSet<>(fixture.ids);ids.addAll(java.util.Set.of(861,1381));
        var snap=EquipmentSnapshot.empty().containers(java.util.Set.of(4587),ids).bank(ids);
        var prices=java.util.Map.of(892,100L,11230,1000L,12934,200L,558,10L,556,5L,861,1500L,2503,60_000_000L,4708,90_000_000L);
        int[] asked={0};TrainingPanel[] ref=new TrainingPanel[1];
        SwingUtilities.invokeAndWait(()->{
            var p=new TrainingPanel(()->asked[0]++,null){@Override public boolean isShowing(){return true;}};ref[0]=p;
            p.updateFutureGear(java.util.Map.of(quotes.get(0).gear.entry.id,"A quest"),java.util.List.of());
            p.updateEquipment(fixture.owned,lv,"Ready",snap,java.util.List.of());
            p.updateOtherStyles(lv,snap,prices,70,true,true,false,false);
        });
        for(int i=0;i<500&&asked[0]==0;i++)Thread.sleep(10);
        assertEquals("prices requested once",1,asked[0]);
        SwingUtilities.invokeAndWait(()->ref[0].updateEquipment(fixture.owned,lv,"Cached price snapshot read.",snap,quotes));
        int[] state={0,1};
        for(int i=0;i<2000&&(state[0]<19||state[1]!=0);i++){Thread.sleep(10);SwingUtilities.invokeAndWait(()->{state[0]=ref[0].preloaded();state[1]=ref[0].preloading()?1:0;});}
        assertEquals("3 melee skills x (owned + 2 quest choices), 2 styles x (owned + 2 x 2)",19,state[0]);
        SwingUtilities.invokeAndWait(()->{
            var p=ref[0];var skill=field(p,"Skill",JComboBox.class);
            for(var goal:new TrainingMath.Skill[]{TrainingMath.Skill.STRENGTH,TrainingMath.Skill.RANGED,TrainingMath.Skill.ATTACK,TrainingMath.Skill.MAGIC,TrainingMath.Skill.STRENGTH}){
                skill.setSelectedItem(goal);
                boolean style=goal==TrainingMath.Skill.RANGED||goal==TrainingMath.Skill.MAGIC;
                if(style)field(p,"Gear view AFFORDABLE",JToggleButton.class).doClick();
                var slider=field(p,"Budget slider",JSlider.class);
                for(int position:new int[]{4,1,slider.getMaximum(),2,0}){
                    slider.setValue(position);
                    // Read in the same event: no timer or search may be needed.
                    assertTrue(goal+" at "+position,label(p,"Gear summary").matches("[0-9,]+"));
                    if(!style&&position>0){
                        var want=new MeleeQuery(fixture.owned,fixture.ids,quotes.subList(1,quotes.size()),GearCatalog.withSoulreaperStacks(lv,5),goal,false,.9,CrabOptimizer.Boost.NONE,true).calculate(BudgetScale.at(position)).frontier;
                        String rate=String.format(java.util.Locale.US,"%,.0f",want.get(want.size()-1).result.xp);
                        assertTrue(goal+" at "+position+": "+rate+" not in "+label(p,"Gear summary"),label(p,"Gear summary").contains(rate));
                    }
                }
            }
            p.resetSession();assertEquals(0,p.preloaded());p.dispose();
        });
    }
    @Test public void eachStyleKeepsItsOwnPotionAndPrayerChoice() throws Exception {
        SwingUtilities.invokeAndWait(()->{
            var p=new TrainingPanel();var skill=field(p,"Skill",JComboBox.class);
            var potion=field(p,"Style potion",JCheckBox.class);var prayer=field(p,"Style prayer",JCheckBox.class);
            skill.setSelectedItem(TrainingMath.Skill.RANGED);potion.setSelected(true);
            skill.setSelectedItem(TrainingMath.Skill.MAGIC);assertFalse(potion.isSelected());prayer.setSelected(true);
            skill.setSelectedItem(TrainingMath.Skill.STRENGTH);
            skill.setSelectedItem(TrainingMath.Skill.RANGED);assertTrue(potion.isSelected());assertFalse(prayer.isSelected());
            skill.setSelectedItem(TrainingMath.Skill.MAGIC);assertFalse(potion.isSelected());assertTrue(prayer.isSelected());
            p.resetSession();skill.setSelectedItem(TrainingMath.Skill.RANGED);assertFalse("settings belong to one account",potion.isSelected());
            p.dispose();
        });
    }
    private static void checkRows(Container column){
        for(var row:column.getComponents()){
            if(column.getLayout() instanceof BoxLayout)assertEquals("centred rows push the others aside: "+row.getName()+" "+row.getClass(),Component.LEFT_ALIGNMENT,row.getAlignmentX(),0);
            if(row instanceof Container)checkRows((Container)row);
        }
    }
    private static void layOut(Container c){c.doLayout();for(var x:c.getComponents())if(x instanceof Container)layOut((Container)x);}
    @Test public void everyRowUsesTheFullWidthForEveryTrainingMethod() throws Exception {
        SwingUtilities.invokeAndWait(()->{
            var p=new TrainingPanel();checkRows(p);
            field(p,"Skill",JComboBox.class).setSelectedItem(TrainingMath.Skill.DEFENCE);
            var method=field(p,"Defence method",JComboBox.class);
            for(int i=0;i<method.getItemCount();i++){
                method.setSelectedIndex(i);p.setSize(225,3000);layOut(p);
                int left=method.getParent().getX();var skill=method.getParent().getComponent(0);
                assertTrue(method.isVisible()&&method.getWidth()>60&&skill.getWidth()+method.getWidth()>200);
                for(var row:p.getComponents())if(row.isVisible())assertEquals(String.valueOf(row.getName()),left,row.getX());
            }
            p.dispose();
        });
    }
    private static String texts(java.awt.Container in){
        var b=new StringBuilder();
        for(var c:in.getComponents())b.append(c instanceof JLabel?((JLabel)c).getText()+"\n":c instanceof java.awt.Container?texts((java.awt.Container)c):"");
        return b.toString();
    }
}

package com.keida.ctl;

import javax.inject.Inject;
import javax.swing.SwingUtilities;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.Item;
import net.runelite.api.ItemContainer;
import net.runelite.api.Skill;
import net.runelite.api.Quest;
import net.runelite.api.QuestState;
import net.runelite.api.events.AccountHashChanged;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.ItemContainerChanged;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.game.ItemManager;
import net.runelite.client.game.ItemStats;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.ui.ClientToolbar;
import net.runelite.client.ui.NavigationButton;
import net.runelite.client.util.ImageUtil;

@PluginDescriptor(name = "Crab Training Lab", internalName = "combat-training-lab", enabledByDefault = false, description = "Plan Gemstone Crab melee XP and equipment upgrade costs", tags = {"combat", "training", "xp", "gear"})
public class CombatTrainingLabPlugin extends Plugin {
    @Inject private Client client;
    @Inject private ClientToolbar toolbar;
    @Inject private ItemManager itemManager;
    @Inject private net.runelite.client.config.ConfigManager configManager;
    private String bankProfile;
    private final AtomicBoolean forgetRequested=new AtomicBoolean();
    private volatile TrainingPanel panel;
    private NavigationButton nav;
    private int[] lastXp, lastLevels;
    private Map<String,Integer> lastExtraLevels=Map.of();
    private EquipmentSnapshot equipment=EquipmentSnapshot.empty();
    private final BankVisit bankVisit=new BankVisit();
    private final AtomicBoolean pricesRequested=new AtomicBoolean();
    private List<UpgradePlanner.Quote> quotes=List.of();
    private Map<Integer,String> priceReasons=Map.of();
    private Map<Integer,String> lastQuestLocks=Map.of();
    private int lockPoll;
    private CrabOptimizer.Boost lastPrayer;
    private boolean pricesRead;
    private Map<TrainingMethods.Method,TrainingMethods.Access> lastAccess;
    private final AtomicBoolean containersDirty=new AtomicBoolean(true);

    @Override protected void startUp() {
        containersDirty.set(true);
        SwingUtilities.invokeLater(() -> {
            panel = new TrainingPanel(() -> pricesRequested.set(true), itemManager);
            panel.restorePreferences(SavedState.Preferences.decode(configManager.getConfiguration(SavedState.GROUP,SavedState.PREFS)));
            panel.setPreferencesSink(prefs->configManager.setConfiguration(SavedState.GROUP,SavedState.PREFS,prefs.encode()));
            panel.setForgetBankAction(()->forgetRequested.set(true));
            nav = NavigationButton.builder().tooltip("Crab Training Lab")
                .icon(ImageUtil.loadImageResource(getClass(), "icon.png")).panel(panel).build();
            toolbar.addNavigation(nav);
        });
    }
    @Override protected void shutDown() {
        SwingUtilities.invokeLater(() -> {
            if (nav != null) toolbar.removeNavigation(nav);
            if (panel != null) panel.dispose();
            nav = null;
            panel = null;
        });
        reset();
    }
    @Subscribe public void onItemContainerChanged(ItemContainerChanged event) {
        int id=event.getContainerId();
        if(id==InventoryID.INV || id==InventoryID.WORN || id==InventoryID.BANK) containersDirty.set(true);
    }
    @Subscribe public void onGameTick(GameTick event) {
        if (client.getGameState() != GameState.LOGGED_IN || panel==null) return;
        String profile=configManager.getRSProfileKey();
        if(!Objects.equals(profile,bankProfile)){
            // Only trust the RuneLite profile once it matches the logged-in character and mode.
            if(profile!=null){
                var type=net.runelite.client.config.RuneScapeProfileType.getCurrent(client);
                long hash=client.getAccountHash();
                if(!SavedState.matchesProfile(configManager.getRSProfiles(),profile,hash,type))return;
            }
            if(bankProfile!=null)reset();
            bankProfile=profile;
            if(profile!=null){
                var saved=SavedState.loadBank(configManager,profile);
                if(saved!=null&&!equipment.bankScanned)equipment=equipment.restore(saved);
                else if(equipment.bankScanned)SavedState.saveBank(configManager,profile,new SavedState.Bank(equipment.bankTimestamp,equipment.bank));
            }
            containersDirty.set(true);
        }
        int[] xp = {client.getSkillExperience(Skill.ATTACK), client.getSkillExperience(Skill.STRENGTH), client.getSkillExperience(Skill.DEFENCE)};
        if (!Arrays.equals(lastXp, xp)) {lastXp=xp;publish(xp);}
        int[] levels={client.getRealSkillLevel(Skill.ATTACK),client.getRealSkillLevel(Skill.STRENGTH),client.getRealSkillLevel(Skill.DEFENCE),
            client.getRealSkillLevel(Skill.RANGED),client.getRealSkillLevel(Skill.MAGIC),client.getRealSkillLevel(Skill.HITPOINTS)};
        boolean members=client.getWorldType().contains(net.runelite.api.WorldType.MEMBERS);
        boolean waves=client.getVarbitValue(net.runelite.api.gameval.VarbitID.KR_KNIGHTWAVES_STATE)==8;
        boolean zeal=client.getVarbitValue(net.runelite.api.gameval.VarbitID.PRAYER_ZEAL_UNLOCKED)>0;
        var prayer=AvailableBoosts.prayer(client.getRealSkillLevel(Skill.PRAYER),levels[2],levels[0],levels[1],waves,zeal,members);
        if(prayer!=lastPrayer){
            lastPrayer=prayer;TrainingPanel target=panel;
            if(target!=null)SwingUtilities.invokeLater(()->{if(target==panel)target.updateAvailablePrayer(prayer);});
        }
        var methodAccess=TrainingMethods.unknownAccess();
        if(client.getWorldType().contains(net.runelite.api.WorldType.MEMBERS)) {
            methodAccess.put(TrainingMethods.Method.GEM,questAccess(Quest.CHILDREN_OF_THE_SUN));
        } else methodAccess.put(TrainingMethods.Method.GEM,TrainingMethods.Access.LOCKED);
        if(!methodAccess.equals(lastAccess)){
            lastAccess=Map.copyOf(methodAccess);TrainingPanel target=panel;
            if(target!=null)SwingUtilities.invokeLater(()->{if(target==panel)target.updateAccess(methodAccess);});
        }
        Map<String,Integer> extraLevels=new HashMap<>();
        for(Skill skill:Skill.values())if(skill!=Skill.OVERALL)extraLevels.put(skill.name().toLowerCase(Locale.ROOT),client.getRealSkillLevel(skill));
        boolean changed=!Arrays.equals(lastLevels,levels)||!extraLevels.equals(lastExtraLevels);
        lastExtraLevels=Map.copyOf(extraLevels);
        lastLevels=levels;
        boolean dirty=containersDirty.getAndSet(false);
        boolean priceScan=pricesRequested.getAndSet(false);
        boolean forget=forgetRequested.getAndSet(false);
        var bankWidget=client.getWidget(InterfaceID.Bankmain.ITEMS);
        ItemContainer bank=client.getItemContainer(InventoryID.BANK);
        boolean visible=bankWidget!=null&&!bankWidget.isHidden();
        var bankAction=bankVisit.tick(visible,bank!=null,dirty,forget);
        boolean checkLocks=dirty||changed||priceScan||forget||bankAction!=BankVisit.Action.NONE||++lockPoll>=10;
        boolean lockChanged=false;
        if(checkLocks){
            lockPoll=0;
            Map<Integer,String> locks=new HashMap<>();
            Map<Quest,Boolean> completed=new EnumMap<>(Quest.class);
            for(var entry:GearCatalog.ITEMS.values()){
                String reason=questLock(entry,completed);if(reason!=null)locks.put(entry.id,reason);
            }
            lockChanged=!locks.equals(lastQuestLocks);lastQuestLocks=Map.copyOf(locks);
        }
        if(!dirty&&!changed&&!priceScan&&!forget&&!lockChanged&&bankAction==BankVisit.Action.NONE)return;
        boolean ownedUncharged=equipment.owned().contains(22486);
        var worn=client.getItemContainer(InventoryID.WORN);
        int ammo=itemAt(worn,net.runelite.api.EquipmentInventorySlot.AMMO);
        var ammoStats=ammo>0?itemManager.getItemStats(ammo):null;
        // Ammo is outside the melee optimizer. Only ignore it for worn scoring if
        // known stats prove zero melee attack/strength contribution.
        var ammoEquip=ammoStats==null?null:ammoStats.getEquipment();
        boolean neutralAmmo=ammoEquip!=null&&ammoEquip.getAstab()==0&&ammoEquip.getAslash()==0&&ammoEquip.getAcrush()==0&&ammoEquip.getStr()==0;
        equipment=equipment.containers(ids(worn),ownedIds(client.getItemContainer(InventoryID.INV)),wornSlots(worn),ammo,neutralAmmo);
        String note="";
        if(forget){
            if(bankProfile!=null)configManager.unsetConfiguration(SavedState.GROUP,bankProfile,SavedState.BANK);
            equipment=equipment.forgetBank();note=visible?"Saved bank cleared. Close and reopen your bank to scan again. ":"Saved bank cleared. ";
        }else if(bankAction!=BankVisit.Action.NONE){
            var ids=ownedIds(bank);
            // Retain equipment candidates only, not supplies, currency or unrelated bank contents.
            ids.removeIf(id->!GearCatalog.ITEMS.containsKey(id)&&!GearCatalog.DISCOVERED.contains(id)&&id!=22486);
            boolean persist=bankAction==BankVisit.Action.OPEN||!equipment.bankScanned||equipment.rememberedBank||!equipment.bank.equals(ids);
            if(persist)equipment=equipment.bank(ids);
            if(persist)SavedState.saveBank(configManager,bankProfile,new SavedState.Bank(equipment.bankTimestamp,ids));
        }

        List<CrabOptimizer.Gear> supported=new ArrayList<>();
        List<CrabOptimizer.Gear> futureOwned=new ArrayList<>();
        int missing=0,locked=0,deferred=0,irrelevant=0;
        List<String> deferredNames=new ArrayList<>();
        for(int id:equipment.owned()) {
            GearCatalog.Entry e=GearCatalog.ITEMS.get(id);
            if(e==null){
                if(GearCatalog.DISCOVERED.contains(id)){
                    var stats=itemManager.getItemStats(id);
                    var equip=stats==null?null:stats.getEquipment();
                    if(equip!=null&&stats.isEquipable()&&equip.getSlot()!=net.runelite.api.EquipmentInventorySlot.AMMO.getSlotIdx()
                        &&(equip.getAstab()>0||equip.getAslash()>0||equip.getAcrush()>0||equip.getStr()>0)){
                        deferred++;
                        deferredNames.add(itemManager.getItemComposition(id).getName()+" — "+GearExplanation.catalogReason(GearCatalog.DISCOVERY_REASONS.getOrDefault(id,"not modeled")));
                    }else irrelevant++;
                }
                continue;
            }
            boolean questLocked=lastQuestLocks.containsKey(e.id);if(questLocked)locked++;
            ItemStats stats=itemManager.getItemStats(id);
            if(stats==null || stats.getEquipment()==null || !stats.isEquipable()){missing++;continue;}
            var g=stats.getEquipment();
            (questLocked?futureOwned:supported).add(new CrabOptimizer.Gear(e,g.getAstab(),g.getAslash(),g.getAcrush(),g.getStr()));
        }
        var lv=new GearCatalog.Levels(levels[0],levels[1],levels[2],levels[3],levels[4],levels[5],extraLevels);
        // Eligibility and the charged Scythe acquisition quote depend on real levels and ownership.
        // Reuse cached quotes on unrelated inventory events; refresh when these inputs change.
        if(priceScan || pricesRead&&(changed||ownedUncharged!=equipment.owned().contains(22486))) {
            pricesRead=true;
            Map<Integer,String> reasons=new HashMap<>();
            {
                var collected=new ArrayList<UpgradePlanner.Quote>();
                for(var entry:GearCatalog.ITEMS.values()) {
                    // Keep cached quotes for future level/quest diagnostics; optimizer still enforces levels.
                    // Only quote the canonical charged Scythe; the actual GE purchase is
                    // the uncharged item plus the first batch of 100 charges.
                    if(GearCatalog.chargedScythe(entry)&&entry.id!=22325)continue;
                    int purchaseId=GearCatalog.purchaseId(entry);
                    var composition=itemManager.getItemComposition(purchaseId);
                    if(composition==null){reasons.put(entry.id,"Item definition unavailable.");continue;}
                    if(!composition.isGeTradeable() || composition.getNote()!=-1 || composition.getPlaceholderTemplateId()!=-1){
                        reasons.put(entry.id,"No direct GE purchase for this state; acquire or unlock separately.");continue;
                    }
                    long price=itemManager.getItemPrice(purchaseId);
                    if(GearCatalog.chargedScythe(entry)){
                        long blood=itemManager.getItemPrice(565),vial=itemManager.getItemPrice(22446);
                        if(blood<=0||vial<=0){reasons.put(entry.id,"Missing cached charge-material prices.");continue;}
                        if(equipment.owned().contains(22486))price=0;
                        else if(price<=0){reasons.put(entry.id,"No cached GE price.");continue;}
                        price+=200*blood+vial;
                    }
                    if(price<=0){reasons.put(entry.id,"No cached GE price.");continue;}
                    ItemStats stats=itemManager.getItemStats(entry.id);
                    if(stats==null || stats.getEquipment()==null || !stats.isEquipable()){reasons.put(entry.id,"Equipment stats unavailable.");continue;}
                    var g=stats.getEquipment();
                    collected.add(new UpgradePlanner.Quote(new CrabOptimizer.Gear(entry,g.getAstab(),g.getAslash(),g.getAcrush(),g.getStr()),price));
                }
                quotes=List.copyOf(collected);priceReasons=Map.copyOf(reasons);
                note+="Cached price snapshot read. ";
            }
        }
        TrainingPanel target=panel;
        String message=note+(equipment.bankScanned?equipment.bankLabel()+" + worn/inventory. ":"Open your bank to scan automatically. Worn/inventory only. ")+supported.size()+" supported items."
            +(missing>0?" "+missing+" missing stat records.":"")+(locked>0?" "+locked+" quest locked.":"")+(deferred>0?" "+deferred+" melee items not supported.":"")
            +(irrelevant>0?" "+irrelevant+" other equipment IDs excluded from melee estimates.":"");
        Collections.sort(deferredNames);
        final List<String> catalogAudit=List.copyOf(deferredNames);
        final String statusMessage=message;
        List<CrabOptimizer.Gear> immutable=List.copyOf(supported);
        var snapshot=equipment;
        var priced=quotes;
        var reasons=new HashMap<>(priceReasons);
        var locks=lastQuestLocks;
        var future=List.copyOf(futureOwned);
        final var reasonSnapshot=Map.copyOf(reasons);
        Map<Integer,String> equippedNames=new HashMap<>();
        for(int id:snapshot.modeledWorn()){
            var composition=itemManager.getItemComposition(id);
            if(composition!=null)equippedNames.put(id,composition.getName());
        }
        final var equippedNameSnapshot=Map.copyOf(equippedNames);
        if(target!=null) SwingUtilities.invokeLater(()->{if(target==panel){target.updateWornNames(equippedNameSnapshot);target.updateEligibility(reasonSnapshot);target.updateFutureGear(locks,future);target.updateEquipment(immutable,lv,statusMessage,snapshot,priced);target.updateCatalogAudit(catalogAudit);}});
    }
    private TrainingMethods.Access questAccess(Quest quest){
        return quest.getState(client)==QuestState.FINISHED?TrainingMethods.Access.AVAILABLE:TrainingMethods.Access.LOCKED;
    }
    private String questLock(GearCatalog.Entry e,Map<Quest,Boolean> completed) {
        if(e.name.equals("Ultor ring"))return client.getVarpValue(net.runelite.api.gameval.VarPlayerID.TOTAL_VARDORVIS_KILLS)>0||itemAt(client.getItemContainer(InventoryID.WORN),net.runelite.api.EquipmentInventorySlot.RING)==e.id?null:"Defeat Vardorvis (Desert Treasure II); kill not confirmed";
        if(e.name.equals("Bellator ring"))return client.getVarpValue(net.runelite.api.gameval.VarPlayerID.TOTAL_WHISPERER_KILLS)>0||itemAt(client.getItemContainer(InventoryID.WORN),net.runelite.api.EquipmentInventorySlot.RING)==e.id?null:"Defeat the Whisperer (Desert Treasure II); kill not confirmed";
        for(Quest q:GearExplanation.requiredQuests(e))
            if(!completed.computeIfAbsent(q,key->key.getState(client)==QuestState.FINISHED))return q.getName();
        return null;
    }
    private static int itemAt(ItemContainer container,net.runelite.api.EquipmentInventorySlot slot){
        if(container==null)return 0;
        Item item=container.getItem(slot.getSlotIdx());
        return item==null||item.getId()<=0||item.getQuantity()<=0?0:item.getId();
    }
    static Map<GearCatalog.Slot,Integer> wornSlots(ItemContainer container){
        Map<GearCatalog.Slot,Integer> result=new EnumMap<>(GearCatalog.Slot.class);
        for(var slot:GearCatalog.Slot.values()){
            var source=net.runelite.api.EquipmentInventorySlot.valueOf(slot==GearCatalog.Slot.NECK?"AMULET":slot==GearCatalog.Slot.HANDS?"GLOVES":slot==GearCatalog.Slot.FEET?"BOOTS":slot.name());
            int id=itemAt(container,source);if(id>0)result.put(slot,id);
        }
        return result;
    }
    static Set<Integer> ids(ItemContainer container) {
        Set<Integer> ids=new HashSet<>();
        if(container!=null)for(Item item:container.getItems())if(item!=null && item.getId()>0 && item.getQuantity()>0)ids.add(item.getId());
        return ids;
    }
    private Set<Integer> ownedIds(ItemContainer container) {
        Set<Integer> result=new HashSet<>();
        for(int id:ids(container)) {
            var composition=itemManager.getItemComposition(id);
            if(composition==null || composition.getPlaceholderTemplateId()!=-1)continue;
            result.add(composition.getNote()!=-1?composition.getLinkedNoteId():id);
        }
        return result;
    }
    @Subscribe public void onProfileChanged(net.runelite.client.events.ProfileChanged event){
        TrainingPanel target=panel;
        if(target!=null)SwingUtilities.invokeLater(()->{if(target==panel)target.restorePreferences(SavedState.Preferences.decode(configManager.getConfiguration(SavedState.GROUP,SavedState.PREFS)));});
    }
    @Subscribe public void onRuneScapeProfileChanged(net.runelite.client.events.RuneScapeProfileChanged event){reset();}
    @Subscribe public void onAccountHashChanged(AccountHashChanged event) {reset();}
    @Subscribe public void onGameStateChanged(GameStateChanged event) {
        if (event.getGameState() == GameState.LOGIN_SCREEN || event.getGameState() == GameState.LOGIN_SCREEN_AUTHENTICATOR
            || event.getGameState()==GameState.LOGGING_IN || event.getGameState()==GameState.HOPPING
            || event.getGameState()==GameState.CONNECTION_LOST) reset();
    }
    private void reset() {
        bankProfile=null;forgetRequested.set(false);
        lastPrayer=null;lastXp=null;lastLevels=null;lastExtraLevels=Map.of();lastAccess=null;equipment=EquipmentSnapshot.empty();
        bankVisit.reset();pricesRequested.set(false);quotes=List.of();pricesRead=false;priceReasons=Map.of();lastQuestLocks=Map.of();lockPoll=0;containersDirty.set(true);
        TrainingPanel target=panel;
        if(target!=null)SwingUtilities.invokeLater(()->{if(target==panel){target.resetSession();}});
    }
    private void publish(int[] xp) {
        TrainingPanel target = panel;
        if (target != null) SwingUtilities.invokeLater(() -> {
            if (target == panel) target.updateXp(xp);
        });
    }
}

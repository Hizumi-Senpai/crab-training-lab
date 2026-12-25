package com.keida.ctl;
import net.runelite.api.gameval.ItemID;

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

@PluginDescriptor(name = "Crab Training Lab", internalName = "crab-training-lab", description = "Plan Gemstone Crab melee, Ranged and Magic XP and gear upgrades", tags = {"combat", "training", "xp", "gear"})
public class CombatTrainingLabPlugin extends Plugin {
    @Inject private Client client;
    @Inject private ClientToolbar toolbar;
    @Inject private ItemManager itemManager;
    @Inject private net.runelite.client.config.ConfigManager configManager;
    private String bankProfile;
    private final SessionPublication uiSession=new SessionPublication();
    private final AtomicBoolean forgetRequested=new AtomicBoolean();
    private volatile TrainingPanel panel;
    private NavigationButton nav;
    private int[] lastXp, lastLevels;
    private Map<String,Integer> lastExtraLevels=Map.of();
    private EquipmentSnapshot equipment=EquipmentSnapshot.empty();
    private final CraftingLedger.Snapshot materialSnapshot=new CraftingLedger.Snapshot();
    private Map<Integer,Integer> materialCounts=Map.of();
    private final BankVisit bankVisit=new BankVisit();
    private final AtomicBoolean pricesRequested=new AtomicBoolean();
    private List<UpgradePlanner.Quote> quotes=List.of();
    private Map<Integer,String> priceReasons=Map.of();
    private Map<Integer,String> lastQuestLocks=Map.of();
    private int lockPoll;
    private CrabOptimizer.Boost lastPrayer;
    private LiveBoosts lastLiveBoosts;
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
        // Validate even an unchanged profile key. During a character/mode
        // transition RuneLite can briefly expose a missing or stale profile.
        // Do not scan, display, or persist that account's bank until matched.
        var type=net.runelite.client.config.RuneScapeProfileType.getCurrent(client);
        long hash=client.getAccountHash();
        if(!SavedState.matchesProfile(configManager.getRSProfiles(),profile,hash,type)){
            if(bankProfile!=null||lastXp!=null)reset();
            return;
        }
        if(!Objects.equals(profile,bankProfile)){
            if(bankProfile!=null)reset();
            bankProfile=profile;
            var saved=SavedState.loadBank(configManager,profile);
            if(saved!=null)equipment=equipment.restore(saved);
            containersDirty.set(true);
        }
        int[] xp = {client.getSkillExperience(Skill.ATTACK), client.getSkillExperience(Skill.STRENGTH), client.getSkillExperience(Skill.DEFENCE),client.getSkillExperience(Skill.RANGED),client.getSkillExperience(Skill.MAGIC)};
        if (!Arrays.equals(lastXp, xp)) {lastXp=xp;publish(xp);}
        int[] levels={client.getRealSkillLevel(Skill.ATTACK),client.getRealSkillLevel(Skill.STRENGTH),client.getRealSkillLevel(Skill.DEFENCE),
            client.getRealSkillLevel(Skill.RANGED),client.getRealSkillLevel(Skill.MAGIC),client.getRealSkillLevel(Skill.HITPOINTS)};
        boolean members=client.getWorldType().contains(net.runelite.api.WorldType.MEMBERS);
        boolean waves=client.getVarbitValue(net.runelite.api.gameval.VarbitID.KR_KNIGHTWAVES_STATE)==8;
        boolean zeal=client.getVarbitValue(net.runelite.api.gameval.VarbitID.PRAYER_ZEAL_UNLOCKED)>0;
        var prayer=AvailableBoosts.prayer(client.getRealSkillLevel(Skill.PRAYER),levels[2],levels[0],levels[1],waves,zeal,members);
        if(prayer!=lastPrayer){
            lastPrayer=prayer;TrainingPanel target=panel;
            if(target!=null)postSession(()->{if(target==panel)target.updateAvailablePrayer(prayer);});
        }
        var activePrayers=EnumSet.noneOf(net.runelite.api.Prayer.class);
        for(var p:new net.runelite.api.Prayer[]{net.runelite.api.Prayer.ZEAL,net.runelite.api.Prayer.PIETY,net.runelite.api.Prayer.CHIVALRY,
            net.runelite.api.Prayer.INCREDIBLE_REFLEXES,net.runelite.api.Prayer.IMPROVED_REFLEXES,net.runelite.api.Prayer.CLARITY_OF_THOUGHT,
            net.runelite.api.Prayer.ULTIMATE_STRENGTH,net.runelite.api.Prayer.SUPERHUMAN_STRENGTH,net.runelite.api.Prayer.BURST_OF_STRENGTH})
            if(client.isPrayerActive(p))activePrayers.add(p);
        var observed=LiveBoosts.read(client.getBoostedSkillLevel(Skill.ATTACK),client.getBoostedSkillLevel(Skill.STRENGTH),client.getBoostedSkillLevel(Skill.DEFENCE),activePrayers);
        if(!observed.equals(lastLiveBoosts)){
            lastLiveBoosts=observed;TrainingPanel target=panel;
            if(target!=null)postSession(()->{if(target==panel)target.updateLiveBoosts(observed);});
        }
        var methodAccess=TrainingMethods.unknownAccess();
        if(client.getWorldType().contains(net.runelite.api.WorldType.MEMBERS)) {
            methodAccess.put(TrainingMethods.Method.GEM,questAccess(Quest.CHILDREN_OF_THE_SUN));
        } else methodAccess.put(TrainingMethods.Method.GEM,TrainingMethods.Access.LOCKED);
        if(!methodAccess.equals(lastAccess)){
            lastAccess=Map.copyOf(methodAccess);TrainingPanel target=panel;
            if(target!=null)postSession(()->{if(target==panel)target.updateAccess(methodAccess);});
        }
        Map<String,Integer> extraLevels=new HashMap<>();
        for(Skill skill:Skill.values())if(skill!=Skill.OVERALL)extraLevels.put(skill.name().toLowerCase(Locale.ROOT),client.getRealSkillLevel(skill));
        extraLevels.put("collection_rank",members?CollectionRank.rank(
            client.getVarpValue(net.runelite.api.gameval.VarPlayerID.COLLECTION_COUNT),
            client.getVarpValue(net.runelite.api.gameval.VarPlayerID.COLLECTION_COUNT_MAX)):0);
        extraLevels.put("rfd_equip_stage",kitchenEquipStage(client));
        extraLevels.put("final_dawn",Quest.THE_FINAL_DAWN.getState(client)==QuestState.FINISHED?1:0);
        extraLevels.put("elves",Quest.SONG_OF_THE_ELVES.getState(client)==QuestState.FINISHED?1:0);
        extraLevels.put("western_hard",client.getVarbitValue(net.runelite.api.gameval.VarbitID.WESTERN_DIARY_HARD_COMPLETE)>0?1:0);
        extraLevels.put("roving",Quest.ROVING_ELVES.getState(client)==QuestState.FINISHED?1:0);
        extraLevels.put("secrets",Quest.SECRETS_OF_THE_NORTH.getState(client)==QuestState.FINISHED?1:0);
        extraLevels.put("kingdom",Quest.A_KINGDOM_DIVIDED.getState(client)==QuestState.FINISHED?1:0);
        extraLevels.put("monkey2",Quest.MONKEY_MADNESS_II.getState(client)==QuestState.FINISHED?1:0);
        extraLevels.put("underground_pass",Quest.UNDERGROUND_PASS.getState(client)==QuestState.FINISHED?1:0);
        extraLevels.put("ancient",Quest.DESERT_TREASURE_I.getState(client)==QuestState.FINISHED?1:0);
        extraLevels.put("recruitment_drive",Quest.RECRUITMENT_DRIVE.getState(client)==QuestState.FINISHED?1:0);
        extraLevels.put("slug_menace",Quest.THE_SLUG_MENACE.getState(client)==QuestState.FINISHED?1:0);
        extraLevels.put("dragon_slayer",Quest.DRAGON_SLAYER_I.getState(client)==QuestState.FINISHED?1:0);
        extraLevels.put("while_guthix_sleeps",Quest.WHILE_GUTHIX_SLEEPS.getState(client)==QuestState.FINISHED?1:0);
        extraLevels.put("haunted_mine",Quest.HAUNTED_MINE.getState(client)==QuestState.FINISHED?1:0);
        extraLevels.put("desert_treasure_ii",Quest.DESERT_TREASURE_II__THE_FALLEN_EMPIRE.getState(client)==QuestState.FINISHED?1:0);
        extraLevels.put("wanted",Quest.WANTED.getState(client)==QuestState.FINISHED?1:0);
        extraLevels.put("legends",Quest.LEGENDS_QUEST.getState(client)==QuestState.FINISHED?1:0);
        // Full miniquest or worn weapon is conservative evidence; partial Smithing
        // varbit semantics remain unverified, so never guess a numeric threshold.
        int actualWeapon=itemAt(client.getItemContainer(InventoryID.WORN),net.runelite.api.EquipmentInventorySlot.WEAPON);
        // Do not infer early quest progression from ownership.
        int offhand=itemAt(client.getItemContainer(InventoryID.WORN),net.runelite.api.EquipmentInventorySlot.SHIELD);
        // Exact live CA status encoding still needs verification. Worn reward
        // proves the current equip gate; unknown bank-only tier stays locked.
        extraLevels.put("ghommal_master",offhand==27550||offhand==27552?1:0);
        extraLevels.put("ghommal_grandmaster",offhand==27552?1:0);
        extraLevels.put("ward_access",extraLevels.get("dragon_slayer")==1||offhand==ItemID.DRAGONFIRE_WARD||offhand==ItemID.DRAGONFIRE_WARD_UNCHARGED?1:0);
        var actualEntry=GearCatalog.ITEMS.get(actualWeapon);
        extraLevels.put("barbarian_smithing",Quest.BARBARIAN_TRAINING.getState(client)==QuestState.FINISHED||actualEntry!=null&&actualEntry.extra.containsKey("barbarian_smithing")?1:0);
        extraLevels.put("chompy",Quest.BIG_CHOMPY_BIRD_HUNTING.getState(client)==QuestState.FINISHED?1:0);
        extraLevels.put("zogre",Quest.ZOGRE_FLESH_EATERS.getState(client)==QuestState.FINISHED?1:0);
        extraLevels.put("leviathan",client.getVarpValue(net.runelite.api.gameval.VarPlayerID.TOTAL_LEVIATHAN_KILLS)>0?1:0);
        extraLevels.put("duke",client.getVarpValue(net.runelite.api.gameval.VarPlayerID.TOTAL_DUKE_SUCELLUS_KILLS)>0?1:0);
        extraLevels.put("fragment_air",client.getVarbitValue(net.runelite.api.gameval.VarbitID.TFA_MOTE_AIR_UNLOCKED)>0?1:0);
        extraLevels.put("fragment_water",client.getVarbitValue(net.runelite.api.gameval.VarbitID.TFA_MOTE_WATER_UNLOCKED)>0?1:0);
        extraLevels.put("fragment_earth",client.getVarbitValue(net.runelite.api.gameval.VarbitID.TFA_MOTE_EARTH_UNLOCKED)>0?1:0);
        extraLevels.put("fragment_fire",client.getVarbitValue(net.runelite.api.gameval.VarbitID.TFA_MOTE_FIRE_UNLOCKED)>0?1:0);
        extraLevels.put("kandarin_hard",client.getVarbitValue(net.runelite.api.gameval.VarbitID.KANDARIN_HARD_REWARD)>0?1:0);
        extraLevels.put("ctl_ruby_low_hp",client.getBoostedSkillLevel(Skill.HITPOINTS)<10?1:0);
        var quiverAmmo=client.getItemContainer(InventoryID.DIZANAS_QUIVER_AMMO);
        if(quiverAmmo!=null)for(Item item:quiverAmmo.getItems()){
            if(item!=null&&item.getId()>0&&item.getQuantity()>0&&OtherStyleOptimizer.ITEMS.containsKey(item.getId())){
                extraLevels.put("ctl_quiver_ammo_id",item.getId());break;
            }
        }
        var inv=client.getItemContainer(InventoryID.INV);
        var liveStock=observeLiveSupplies(inv,quiverAmmo);
        boolean suppliesChanged=!equipment.observations.sameLive(liveStock);
        int prayerLevel=client.getRealSkillLevel(Skill.PRAYER);
        boolean rigour=members&&client.getVarbitValue(net.runelite.api.gameval.VarbitID.PRAYER_RIGOUR_UNLOCKED)>0;
        boolean augury=members&&client.getVarbitValue(net.runelite.api.gameval.VarbitID.PRAYER_AUGURY_UNLOCKED)>0;
        boolean deadeye=members&&client.getVarbitValue(net.runelite.api.gameval.VarbitID.PRAYER_DEADEYE_UNLOCKED)>0;
        boolean vigour=members&&client.getVarbitValue(net.runelite.api.gameval.VarbitID.PRAYER_MYSTIC_VIGOUR_UNLOCKED)>0;
        extraLevels.put("ctl_rigour",rigour?1:0);
        extraLevels.put("ctl_augury",augury?1:0);
        extraLevels.put("ctl_deadeye",deadeye?1:0);
        extraLevels.put("ctl_vigour",vigour?1:0);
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
        if(!dirty&&!changed&&!priceScan&&!forget&&!lockChanged&&bankAction==BankVisit.Action.NONE){
            if(suppliesChanged){
                equipment=equipment.withObservations(liveStock);
                var target=panel;var snap=equipment;
                if(target!=null)postSession(()->{if(target==panel)target.updateSupplyObservations(snap);});
            }
            return;
        }
        var oldOwned=equipment.owned();
        boolean ownedUncharged=oldOwned.contains(22486);
        boolean ownedObligator=equipment.owned().contains(34717);
        var worn=client.getItemContainer(InventoryID.WORN);
        int ammo=itemAt(worn,net.runelite.api.EquipmentInventorySlot.AMMO);
        var ammoStats=ammo>0?itemManager.getItemStats(ammo):null;
        // Ammo is outside the melee optimizer. Only ignore it for worn scoring if
        // known stats prove zero melee attack/strength contribution.
        var ammoEquip=ammoStats==null?null:ammoStats.getEquipment();
        boolean neutralAmmo=ammoEquip!=null&&ammoEquip.getAstab()==0&&ammoEquip.getAslash()==0&&ammoEquip.getAcrush()==0&&ammoEquip.getStr()==0;
        equipment=equipment.containers(ids(worn),ownedIds(client.getItemContainer(InventoryID.INV)),wornSlots(worn),ammo,neutralAmmo).withPrayerDoses(prayerDoses(client.getItemContainer(InventoryID.INV)))
            .withCarriedSupplies(carriedQuantities(client.getItemContainer(InventoryID.INV),worn),client.getItemContainer(InventoryID.INV)!=null&&worn!=null).withObservations(liveStock);
        String note="";
        if(forget){
            if(bankProfile!=null)configManager.unsetConfiguration(SavedState.GROUP,bankProfile,SavedState.BANK);
            equipment=equipment.forgetBank();note=visible?"Saved bank cleared. Close and reopen your bank to scan again. ":"Saved bank cleared. ";
        }else if(bankAction!=BankVisit.Action.NONE){
            var ids=ownedIds(bank);
            // Retain equipment candidates only, not supplies, currency or unrelated bank contents.
            ids.removeIf(id->!GearCatalog.ITEMS.containsKey(id)&&!GearCatalog.DISCOVERED.contains(id)&&!OtherStyleOptimizer.ITEMS.containsKey(id)&&!OtherStyleOptimizer.THROWN.containsKey(id)&&!OtherStyleOptimizer.BLESSINGS.containsKey(id)&&!Set.of(12924,11908,12900,22481,27277,34727,31115,28583,24511,24514,24517,25859,31109,22552,27662,22547,27652,31577,31581,31585,25862,23997,23985,23989,23973,23977,23981).contains(id)&&id!=22486&&id!=13280);
            boolean persist=bankAction==BankVisit.Action.OPEN||!equipment.bankScanned||equipment.rememberedBank||!equipment.bank.equals(ids);
            if(persist)equipment=equipment.bank(ids);
            equipment=equipment.withObservations(equipment.observations.bank(bankQuantities(bank),System.currentTimeMillis()));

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
                        &&(equip.getAstab()!=0||equip.getAslash()!=0||equip.getAcrush()!=0||equip.getStr()!=0||equip.getPrayer()!=0)){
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
            (questLocked?futureOwned:supported).add(new CrabOptimizer.Gear(e,g.getAstab(),g.getAslash(),g.getAcrush(),g.getStr(),g.getDstab(),g.getDslash(),g.getDcrush(),g.getDrange(),g.getPrayer()));
        }
        var previousMaterials=materialCounts;
        materialCounts=materialSnapshot.update(bankAction!=BankVisit.Action.NONE?materialQuantities(bank):Map.of(),
            materialQuantities(client.getItemContainer(InventoryID.INV)),bankAction!=BankVisit.Action.NONE,forget);
        extraLevels.put(CraftingLedger.ACTIVE,1);
        materialCounts.forEach((id,qty)->extraLevels.put(CraftingLedger.key(id),qty));
        var lv=new GearCatalog.Levels(levels[0],levels[1],levels[2],levels[3],levels[4],levels[5],extraLevels);
        // Eligibility and the charged Scythe acquisition quote depend on real levels and ownership.
        // Reuse cached quotes on unrelated inventory events; refresh when these inputs change.
        if(priceScan || pricesRead&&(changed||!previousMaterials.equals(materialCounts)||!oldOwned.equals(equipment.owned())||ownedUncharged!=equipment.owned().contains(22486)||ownedObligator!=equipment.owned().contains(34717))) {
            pricesRead=true;
            Map<Integer,String> reasons=new HashMap<>();
            {
                var collected=new ArrayList<UpgradePlanner.Quote>();
                for(var entry:GearCatalog.ITEMS.values()) {
                    // Keep cached quotes for future level/quest diagnostics; optimizer still enforces levels.
                    // Only quote the canonical charged Scythe; the actual GE purchase is
                    // the uncharged item plus the first batch of 100 charges.
                    if(GearCatalog.chargedScythe(entry)&&entry.id!=22325&&!equipment.owned().contains(GearCatalog.purchaseId(entry)))continue;
                    if(entry.id==23995||entry.id==24551||entry.id==23987){
                        // Progression-only recipe candidate, never a direct GE
                        // purchase of a charged/corrupted item.
                        if(ProgressionAcquisition.shared(entry.id,Map.of(25859,(long)itemManager.getItemPrice(25859),
                            23997,(long)itemManager.getItemPrice(23997),4207,(long)itemManager.getItemPrice(4207)),lv,equipment.owned())!=null){
                            var stats=itemManager.getItemStats(entry.id);
                            if(stats!=null&&stats.isEquipable()&&stats.getEquipment()!=null){
                                var g=stats.getEquipment();
                                collected.add(new UpgradePlanner.Quote(new CrabOptimizer.Gear(entry,g.getAstab(),g.getAslash(),g.getAcrush(),g.getStr(),g.getDstab(),g.getDslash(),g.getDcrush(),g.getDrange(),g.getPrayer()),Long.MAX_VALUE,true,0));
                            }
                        }
                        continue;
                    }
                    int purchaseId=GearCatalog.purchaseId(entry);
                    var composition=itemManager.getItemComposition(purchaseId);
                    if(composition==null){reasons.put(entry.id,"Item definition unavailable.");continue;}
                    boolean treads=entry.id>=31091&&entry.id<=31097;
                    boolean ownedActivation=(GearCatalog.chargedScythe(entry)||GearCatalog.chargedObligator(entry))&&equipment.owned().contains(purchaseId);
                    if(!treads&&!ownedActivation&&(!composition.isGeTradeable() || composition.getNote()!=-1 || composition.getPlaceholderTemplateId()!=-1)){
                        reasons.put(entry.id,"No direct GE purchase for this state; acquire or unlock separately.");continue;
                    }
                    long price=itemManager.getItemPrice(purchaseId);
                    long rawBasePrice=price;
                    if(treads){
                        var materials=new HashMap<Integer,Long>();
                        for(int id:List.of(31088,31111,13239,13237,13235))materials.put(id,(long)itemManager.getItemPrice(id));
                        price=CraftingLedger.treads(entry.id,equipment.owned(),materials,lv,CraftingLedger.count(lv,CraftingLedger.TEARS));
                        if(price==Long.MAX_VALUE){reasons.put(entry.id,"Missing crafting material quote or requirement.");continue;}
                    }
                    boolean charged=GearCatalog.chargedScythe(entry)||GearCatalog.chargedObligator(entry);
                    if(charged){
                        var requirements=GearCatalog.chargedScythe(entry)?Map.of(565,200,22446,1):Map.of(34669,1,561,60,560,60);
                        var materials=new HashMap<Integer,Long>();
                        for(int id:requirements.keySet())materials.put(id,(long)itemManager.getItemPrice(id));
                        long charge=StarterCharges.materials(requirements,materials,lv);
                        if(equipment.owned().contains(purchaseId))price=0;
                        else if(price<=0){reasons.put(entry.id,"No cached GE price.");continue;}
                        price=CraftingLedger.add(price,charge);
                    }
                    if(price==Long.MAX_VALUE||price<0||price==0&&!treads&&!charged){reasons.put(entry.id,"Missing cached price or charge materials.");continue;}
                    ItemStats stats=itemManager.getItemStats(entry.id);
                    if(stats==null || stats.getEquipment()==null || !stats.isEquipable()){reasons.put(entry.id,"Equipment stats unavailable.");continue;}
                    var g=stats.getEquipment();
                    collected.add(new UpgradePlanner.Quote(new CrabOptimizer.Gear(entry,g.getAstab(),g.getAslash(),g.getAcrush(),g.getStr(),g.getDstab(),g.getDslash(),g.getDcrush(),g.getDrange(),g.getPrayer()),price,(treads||charged)&&price==0,rawBasePrice));
                }
                quotes=List.copyOf(collected);priceReasons=Map.copyOf(reasons);
                note+="Cached price snapshot read. ";
            }
        }
        Map<Integer,Long> stylePrices=new HashMap<>(),directStylePrices=new HashMap<>();
        var styleIds=new HashSet<>(OtherStyleOptimizer.ITEMS.keySet());styleIds.addAll(OtherStyleOptimizer.SUPPLIES);styleIds.addAll(OtherStyleOptimizer.THROWN.keySet());styleIds.addAll(Set.of(23997,25862,31088,31111,13239,13237,13235,23956,25859,20716,25576,30066));
        for(int id:styleIds){
            var comp=itemManager.getItemComposition(OtherStyleOptimizer.purchaseId(id));
            if(comp!=null&&comp.isGeTradeable()){
                long price=itemManager.getItemPrice(OtherStyleOptimizer.purchaseId(id));
                if(price>0){
                    stylePrices.put(id,price);
                    if(comp.getNote()==-1&&comp.getPlaceholderTemplateId()==-1)
                        directStylePrices.put(OtherStyleOptimizer.purchaseId(id),price);
                }
            }
        }
        for(int id:List.of(25865,23971,23975,23979)){
            long cost=OtherStyleOptimizer.crystalAcquisition(id,stylePrices,lv,equipment.owned());if(cost>0)stylePrices.put(id,cost);
        }
        for(int id:List.of(24423,24424,24425)){
            long cost=OtherStyleOptimizer.nightmareAcquisition(id,stylePrices,equipment.owned());if(cost>=0)stylePrices.put(id,cost);else stylePrices.remove(id);
        }
        for(int id=31091;id<=31097;id++){long cost=OtherStyleOptimizer.treadsAcquisition(id,stylePrices,lv,equipment.owned());if(cost>0)stylePrices.put(id,cost);}
        for(int id:List.of(20714,25574,30064)){
            int base=OtherStyleOptimizer.purchaseId(id);
            long book=equipment.owned().contains(base)?0:CraftingLedger.buy(stylePrices,base,1);
            long cost=CraftingLedger.add(book,StarterCharges.materials(Map.of(OtherStyleOptimizer.tomePage(id),1),stylePrices,lv));
            if(cost!=Long.MAX_VALUE)stylePrices.put(id,cost);else stylePrices.remove(id);
        }
        // Retain the direct gauntlet quote; CraftingLedger compares it to crafting across the whole kit.
        for(int id:List.of(12926,11905,12899,22323,27275,34725,31113,28585,22555,27665,22550,27655,28922)){
            long cost=StarterCharges.quote(id,equipment.owned(),stylePrices,lv);
            if(cost!=Long.MAX_VALUE)stylePrices.put(id,cost);else stylePrices.remove(id);
        }
        for(int id:List.of(12902,22296)){
            long cost=StaffRecipes.quote(id,equipment.owned(),stylePrices,lv);
            if(cost!=Long.MAX_VALUE)stylePrices.put(id,cost);else stylePrices.remove(id);
        }
        final var styleQuotes=Map.copyOf(stylePrices);
        final var directStyleQuotes=Map.copyOf(directStylePrices);
        var supplyPrices=new TrainingUpkeep.Prices(itemManager.getItemPrice(12695),itemManager.getItemPrice(23685),itemManager.getItemPrice(2434),
            itemManager.getItemPrice(565),itemManager.getItemPrice(22446),itemManager.getItemPrice(4151),itemManager.getItemPrice(34669),itemManager.getItemPrice(561),itemManager.getItemPrice(560),itemManager.getItemPrice(21820),Map.of(23959,(long)itemManager.getItemPrice(23959),23956,(long)itemManager.getItemPrice(23956),4207,(long)itemManager.getItemPrice(4207),25859,(long)itemManager.getItemPrice(25859),10142,(long)itemManager.getItemPrice(10142),10143,(long)itemManager.getItemPrice(10143),10144,(long)itemManager.getItemPrice(10144),10145,(long)itemManager.getItemPrice(10145),28837,(long)itemManager.getItemPrice(28837)));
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
        if(target!=null) postSession(()->{if(target==panel){target.updateSupplyPrices(supplyPrices);target.updateWornNames(equippedNameSnapshot);target.updateEligibility(reasonSnapshot);target.updateFutureGear(locks,future);target.updateEquipment(immutable,lv,statusMessage,snapshot,priced);target.updateCatalogAudit(catalogAudit);target.updateOtherStyles(lv,snapshot,styleQuotes,directStyleQuotes,prayerLevel,rigour,augury,deadeye,vigour);}});
    }
    private TrainingMethods.Access questAccess(Quest quest){
        return quest.getState(client)==QuestState.FINISHED?TrainingMethods.Access.AVAILABLE:TrainingMethods.Access.LOCKED;
    }
    /** Do not count the pure-account alternate Awowogei completion as
     * equipment eligibility. Final battle proves full reward access.
     * Until the exact normal/alternate state is distinguished, count the
     * other seven subquests only; this is deliberately conservative. */
    static int kitchenEquipStage(net.runelite.api.Client client){
        if(Quest.RECIPE_FOR_DISASTER__CULINAROMANCER.getState(client)==QuestState.FINISHED)return 9;
        int count=0;
        for(Quest q:List.of(Quest.RECIPE_FOR_DISASTER__MOUNTAIN_DWARF,
            Quest.RECIPE_FOR_DISASTER__WARTFACE__BENTNOZE,Quest.RECIPE_FOR_DISASTER__PIRATE_PETE,
            Quest.RECIPE_FOR_DISASTER__LUMBRIDGE_GUIDE,Quest.RECIPE_FOR_DISASTER__EVIL_DAVE,
            Quest.RECIPE_FOR_DISASTER__SKRACH_UGLOGWEE,Quest.RECIPE_FOR_DISASTER__SIR_AMIK_VARZE))
            if(q.getState(client)==QuestState.FINISHED)count++;
        return count;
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
    private static final int[] POUCH_TYPES={net.runelite.api.gameval.VarbitID.RUNE_POUCH_TYPE_1,net.runelite.api.gameval.VarbitID.RUNE_POUCH_TYPE_2,
        net.runelite.api.gameval.VarbitID.RUNE_POUCH_TYPE_3,net.runelite.api.gameval.VarbitID.RUNE_POUCH_TYPE_4,net.runelite.api.gameval.VarbitID.RUNE_POUCH_TYPE_5,net.runelite.api.gameval.VarbitID.RUNE_POUCH_TYPE_6};
    private static final int[] POUCH_AMOUNTS={net.runelite.api.gameval.VarbitID.RUNE_POUCH_QUANTITY_1,net.runelite.api.gameval.VarbitID.RUNE_POUCH_QUANTITY_2,
        net.runelite.api.gameval.VarbitID.RUNE_POUCH_QUANTITY_3,net.runelite.api.gameval.VarbitID.RUNE_POUCH_QUANTITY_4,net.runelite.api.gameval.VarbitID.RUNE_POUCH_QUANTITY_5,net.runelite.api.gameval.VarbitID.RUNE_POUCH_QUANTITY_6};
    private SupplyObservations observeLiveSupplies(ItemContainer inv,ItemContainer quiver){
        boolean hasPouch=false;
        if(inv!=null)for(var item:inv.getItems())if(item!=null&&item.getQuantity()>0&&(item.getId()==12791||item.getId()==24416||item.getId()==27281||item.getId()==27509)){hasPouch=true;break;}
        Map<Integer,Long> pouch=Map.of();boolean pouchKnown=inv!=null&&!hasPouch;
        if(hasPouch){
            var runeEnum=client.getEnum(net.runelite.api.EnumID.RUNEPOUCH_RUNE);
            if(runeEnum!=null){
                int[] types=new int[POUCH_TYPES.length],amounts=new int[POUCH_TYPES.length];
                for(int i=0;i<types.length;i++){types[i]=client.getVarbitValue(POUCH_TYPES[i]);amounts[i]=client.getVarbitValue(POUCH_AMOUNTS[i]);}
                pouch=SupplyObservations.runeCounts(types,amounts,runeEnum::getIntValue);pouchKnown=true;
            }
        }
        var q=new HashMap<Integer,Long>();
        if(quiver!=null)for(var item:quiver.getItems())if(item!=null&&item.getId()>0&&item.getQuantity()>0)q.merge(item.getId(),(long)item.getQuantity(),Long::sum);
        return equipment.observations.live(pouch,pouchKnown,q,quiver!=null);
    }
    private Map<Integer,Long> bankQuantities(ItemContainer bank){
        var out=new HashMap<Integer,Long>();
        if(bank!=null)for(var item:bank.getItems()){
            if(item==null||item.getId()<=0||item.getQuantity()<=0)continue;
            var c=itemManager.getItemComposition(item.getId());
            if(c==null||c.getPlaceholderTemplateId()!=-1)continue;
            int id=c.getNote()!=-1?c.getLinkedNoteId():item.getId();
            if(id>0)out.merge(id,(long)item.getQuantity(),Long::sum);
        }
        return out;
    }
    private Map<Integer,Long> carriedQuantities(ItemContainer inventory,ItemContainer worn){
        var counts=new HashMap<Integer,Long>();
        for(var container:new ItemContainer[]{inventory,worn})if(container!=null)
            for(var item:container.getItems())if(item!=null&&item.getId()>0&&item.getQuantity()>0){
                var composition=itemManager.getItemComposition(item.getId());
                // Notes and placeholders are not immediately usable supplies.
                if(composition==null||composition.getNote()!=-1||composition.getPlaceholderTemplateId()!=-1)continue;
                counts.merge(item.getId(),(long)item.getQuantity(),Long::sum);
            }
        return counts;
    }
    static long prayerDoses(ItemContainer container){
        if(container==null)return -1;
        long total=0;
        for(Item item:container.getItems())if(item!=null&&item.getQuantity()>0)
            total+=(long)PrayerSupply.doseCount(item.getId())*item.getQuantity();
        return total;
    }
    static Set<Integer> ids(ItemContainer container) {
        Set<Integer> ids=new HashSet<>();
        if(container!=null)for(Item item:container.getItems())if(item!=null && item.getId()>0 && item.getQuantity()>0)ids.add(item.getId());
        return ids;
    }
    private Map<Integer,Integer> materialQuantities(ItemContainer container){
        var out=new HashMap<Integer,Integer>();
        if(container!=null)for(Item item:container.getItems()){
            if(item==null||item.getId()<=0||item.getQuantity()<=0)continue;
            var composition=itemManager.getItemComposition(item.getId());
            if(composition==null||composition.getPlaceholderTemplateId()!=-1)continue;
            int id=composition.getNote()!=-1?composition.getLinkedNoteId():item.getId();
            if(CraftingLedger.TRACKED.contains(id))out.merge(id,item.getQuantity(),(a,b)->(int)Math.min(Integer.MAX_VALUE,(long)a+b));
        }
        return out;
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
        if(target!=null)postSession(()->{if(target==panel)target.restorePreferences(SavedState.Preferences.decode(configManager.getConfiguration(SavedState.GROUP,SavedState.PREFS)));});
    }
    @Subscribe public void onRuneScapeProfileChanged(net.runelite.client.events.RuneScapeProfileChanged event){reset();}
    @Subscribe public void onAccountHashChanged(AccountHashChanged event) {reset();}
    @Subscribe public void onGameStateChanged(GameStateChanged event) {
        if (event.getGameState() == GameState.LOGIN_SCREEN || event.getGameState() == GameState.LOGIN_SCREEN_AUTHENTICATOR
            || event.getGameState()==GameState.LOGGING_IN || event.getGameState()==GameState.HOPPING
            || event.getGameState()==GameState.CONNECTION_LOST) reset();
    }
    private void postSession(Runnable update){SwingUtilities.invokeLater(uiSession.guarded(update));}
    private void reset() {
        uiSession.invalidate();
        bankProfile=null;forgetRequested.set(false);
        lastLiveBoosts=null;lastPrayer=null;lastXp=null;lastLevels=null;lastExtraLevels=Map.of();lastAccess=null;equipment=EquipmentSnapshot.empty();
        bankVisit.reset();materialSnapshot.reset();materialCounts=Map.of();pricesRequested.set(false);quotes=List.of();pricesRead=false;priceReasons=Map.of();lastQuestLocks=Map.of();lockPoll=0;containersDirty.set(true);
        TrainingPanel target=panel;
        if(target!=null)postSession(()->{if(target==panel){target.resetSession();}});
    }
    private void publish(int[] xp) {
        TrainingPanel target = panel;
        if (target != null) postSession(() -> {
            if (target == panel) target.updateXp(xp);
        });
    }
}

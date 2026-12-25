package com.keida.ctl;

import java.util.*;

/** Live containers plus optional remembered bank snapshot; no account names. */
final class EquipmentSnapshot {
    final Set<Integer> bank,worn,inventory;
    final boolean bankScanned;
    final long bankTimestamp;
    final boolean rememberedBank;
    final Map<GearCatalog.Slot,Integer> wornSlots;
    final int ammo;
    final boolean neutralAmmo;
    final Map<Integer,Long> carriedSupplies;
    final SupplyObservations observations;
    final boolean carriedSuppliesKnown;
    final long inventoryPrayerDoses; // -1 unknown; actual unnoted doses only
    EquipmentSnapshot(Set<Integer> bank,Set<Integer> worn,Set<Integer> inventory,boolean scanned) {
        this(bank,worn,inventory,scanned,Map.of(),0,false,scanned?System.currentTimeMillis():0,false,-1,Map.of(),false,SupplyObservations.EMPTY);
    }
    private EquipmentSnapshot(Set<Integer> bank,Set<Integer> worn,Set<Integer> inventory,boolean scanned,
            Map<GearCatalog.Slot,Integer> slots,int ammo,boolean neutralAmmo,long timestamp,boolean remembered,long prayerDoses,Map<Integer,Long> supplies,boolean suppliesKnown,SupplyObservations observations) {
        bankTimestamp=timestamp;rememberedBank=remembered;inventoryPrayerDoses=prayerDoses;carriedSupplies=Map.copyOf(supplies);carriedSuppliesKnown=suppliesKnown;this.observations=observations;
        this.wornSlots=Map.copyOf(slots);this.ammo=ammo;this.neutralAmmo=neutralAmmo;
        this.bank=Set.copyOf(bank);this.worn=Set.copyOf(worn);this.inventory=Set.copyOf(inventory);bankScanned=scanned;
    }
    static EquipmentSnapshot empty() {return new EquipmentSnapshot(Set.of(),Set.of(),Set.of(),false);}
    EquipmentSnapshot containers(Set<Integer> worn,Set<Integer> inventory) {return new EquipmentSnapshot(bank,worn,inventory,bankScanned,Map.of(),0,false,bankTimestamp,rememberedBank,-1,Map.of(),false,observations.live(Map.of(),false,Map.of(),false));}
    EquipmentSnapshot containers(Set<Integer> worn,Set<Integer> inventory,Map<GearCatalog.Slot,Integer> slots,int ammo,boolean neutralAmmo) {
        return new EquipmentSnapshot(bank,worn,inventory,bankScanned,slots,ammo,neutralAmmo,bankTimestamp,rememberedBank,-1,Map.of(),false,observations.live(Map.of(),false,Map.of(),false));
    }
    EquipmentSnapshot withPrayerDoses(long doses){
        return new EquipmentSnapshot(bank,worn,inventory,bankScanned,wornSlots,ammo,neutralAmmo,bankTimestamp,rememberedBank,doses,carriedSupplies,carriedSuppliesKnown,observations);
    }
    EquipmentSnapshot withCarriedSupplies(Map<Integer,Long> counts,boolean known){
        return new EquipmentSnapshot(bank,worn,inventory,bankScanned,wornSlots,ammo,neutralAmmo,bankTimestamp,rememberedBank,inventoryPrayerDoses,counts,known,observations);
    }
    EquipmentSnapshot withObservations(SupplyObservations stocks){
        return new EquipmentSnapshot(bank,worn,inventory,bankScanned,wornSlots,ammo,neutralAmmo,bankTimestamp,rememberedBank,inventoryPrayerDoses,carriedSupplies,carriedSuppliesKnown,stocks);
    }
    long carriedCount(int id){return carriedSuppliesKnown?carriedSupplies.getOrDefault(id,0L):-1;}
    Set<Integer> modeledWorn() {
        var ids=new HashSet<>(worn);
        if(neutralAmmo&&ammo>0&&!wornSlots.containsValue(ammo))ids.remove(ammo);
        return ids;
    }
    int missingMeleeFuel(){
        var weapon=GearCatalog.ITEMS.get(wornSlots.getOrDefault(GearCatalog.Slot.WEAPON,0));
        if(weapon==null)return 0;
        int fuel=GearCatalog.fuel(weapon);
        return fuel!=0&&ammo!=fuel?fuel:0;
    }
    EquipmentSnapshot bank(Set<Integer> bank) {return new EquipmentSnapshot(bank,worn,inventory,true,wornSlots,ammo,neutralAmmo,System.currentTimeMillis(),false,inventoryPrayerDoses,carriedSupplies,carriedSuppliesKnown,observations);}
    EquipmentSnapshot restore(SavedState.Bank saved){
        return new EquipmentSnapshot(saved.ids,worn,inventory,true,wornSlots,ammo,neutralAmmo,saved.timestamp,true,inventoryPrayerDoses,carriedSupplies,carriedSuppliesKnown,observations.forgetBank());
    }
    EquipmentSnapshot forgetBank(){
        return new EquipmentSnapshot(Set.of(),worn,inventory,false,wornSlots,ammo,neutralAmmo,0,false,inventoryPrayerDoses,carriedSupplies,carriedSuppliesKnown,observations.forgetBank());
    }
    String bankLabel(){
        if(!bankScanned)return "Bank not scanned";
        if(!rememberedBank)return "Scanned bank ("+scanDate()+")";
        return "Saved bank ("+scanDate()+"); may be stale";
    }
    private String scanDate(){return java.time.format.DateTimeFormatter.ofPattern("MMM d HH:mm",Locale.US).withZone(java.time.ZoneId.systemDefault()).format(java.time.Instant.ofEpochMilli(bankTimestamp));}
    Set<Integer> owned() {Set<Integer> ids=new HashSet<>(bank);ids.addAll(worn);ids.addAll(inventory);if(ids.remove(13280))ids.add(13342);return ids;}
}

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
    EquipmentSnapshot(Set<Integer> bank,Set<Integer> worn,Set<Integer> inventory,boolean scanned) {
        this(bank,worn,inventory,scanned,Map.of(),0,false,scanned?System.currentTimeMillis():0,false);
    }
    private EquipmentSnapshot(Set<Integer> bank,Set<Integer> worn,Set<Integer> inventory,boolean scanned,
            Map<GearCatalog.Slot,Integer> slots,int ammo,boolean neutralAmmo,long timestamp,boolean remembered) {
        bankTimestamp=timestamp;rememberedBank=remembered;
        this.wornSlots=Map.copyOf(slots);this.ammo=ammo;this.neutralAmmo=neutralAmmo;
        this.bank=Set.copyOf(bank);this.worn=Set.copyOf(worn);this.inventory=Set.copyOf(inventory);bankScanned=scanned;
    }
    static EquipmentSnapshot empty() {return new EquipmentSnapshot(Set.of(),Set.of(),Set.of(),false);}
    EquipmentSnapshot containers(Set<Integer> worn,Set<Integer> inventory) {return new EquipmentSnapshot(bank,worn,inventory,bankScanned,Map.of(),0,false,bankTimestamp,rememberedBank);}
    EquipmentSnapshot containers(Set<Integer> worn,Set<Integer> inventory,Map<GearCatalog.Slot,Integer> slots,int ammo,boolean neutralAmmo) {
        return new EquipmentSnapshot(bank,worn,inventory,bankScanned,slots,ammo,neutralAmmo,bankTimestamp,rememberedBank);
    }
    Set<Integer> modeledWorn() {
        var ids=new HashSet<>(worn);
        if(neutralAmmo&&ammo>0&&!wornSlots.containsValue(ammo))ids.remove(ammo);
        return ids;
    }
    EquipmentSnapshot bank(Set<Integer> bank) {return new EquipmentSnapshot(bank,worn,inventory,true,wornSlots,ammo,neutralAmmo,System.currentTimeMillis(),false);}
    EquipmentSnapshot restore(SavedState.Bank saved){
        return new EquipmentSnapshot(saved.ids,worn,inventory,true,wornSlots,ammo,neutralAmmo,saved.timestamp,true);
    }
    EquipmentSnapshot forgetBank(){
        return new EquipmentSnapshot(Set.of(),worn,inventory,false,wornSlots,ammo,neutralAmmo,0,false);
    }
    String bankLabel(){
        if(!bankScanned)return "Bank not scanned";
        if(!rememberedBank)return "Scanned bank ("+scanDate()+")";
        return "Saved bank ("+scanDate()+"); may be stale";
    }
    private String scanDate(){return java.time.format.DateTimeFormatter.ofPattern("MMM d HH:mm",Locale.US).withZone(java.time.ZoneId.systemDefault()).format(java.time.Instant.ofEpochMilli(bankTimestamp));}
    Set<Integer> owned() {Set<Integer> ids=new HashSet<>(bank);ids.addAll(worn);ids.addAll(inventory);return ids;}
}

package com.keida.ctl;

import java.util.*;
import static com.keida.ctl.OtherStyleOptimizer.*;
import static com.keida.ctl.StyleAcquisition.*;

/**
 * Weapons in the same context share one list of accessory kits. Valid only inside one query,
 * which fixes prices, eligibility, budget and model. Projectiles and spells are scored later, with the actual weapon.
 */
final class AccessoryContext {
    /** Ranged weapons that hit with Strength instead. */
    private final boolean strength;
    private final boolean twoHanded;
    /** Effects that can change XP with these weapons. */
    final long relevant;
    final int recipeWeapon;

    AccessoryContext(Item w,boolean range,boolean ledger,Set<Integer> owned){
        strength=range&&w.atlatl();
        twoHanded=w.gear.isTwoHanded();
        relevant=GearTraits.relevant(w,range);
        int id=w.id;
        recipeWeapon=ledger&&CraftingLedger.recipe(id)&&!owns(owned,id)?id:0;
    }
    @Override public boolean equals(Object o){
        if(!(o instanceof AccessoryContext))return false;
        var c=(AccessoryContext)o;
        return strength==c.strength&&relevant==c.relevant&&twoHanded==c.twoHanded&&recipeWeapon==c.recipeWeapon;
    }
    @Override public int hashCode(){return Objects.hash(strength,relevant,twoHanded,recipeWeapon);}
}

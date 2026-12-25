package com.keida.ctl;

import java.util.*;
import static com.keida.ctl.OtherStyleOptimizer.*;
import static com.keida.ctl.StyleAcquisition.*;

/**
 * Valid only inside one query, which fixes prices, eligibility, budget and model.
 * Projectiles and spells are scored after attaching the actual weapon. Their
 * accessory effects (tomes, elemental amulets, quivers, etc.) survive in frontierKey.
 */
final class AccessoryContext {
    enum Basis { RANGED, STRENGTH, MAGIC }
    enum Family { ORDINARY, AHRIM, KARIL, GOD, CRYSTAL }
    final Basis basis;
    final Family family;
    final boolean twoHanded;
    final int recipeWeapon;

    AccessoryContext(Item w,boolean range,boolean ledger,Set<Integer> owned){
        basis=!range?Basis.MAGIC:w.atlatl()?Basis.STRENGTH:Basis.RANGED;
        twoHanded=w.gear.isTwoHanded();
        String name=w.gear.getNormalizedName();
        family=godStaff(w)?Family.GOD:name.startsWith("ahrim's ")?Family.AHRIM:
            name.startsWith("karil's ")?Family.KARIL:
            name.startsWith("crystal bow")||name.startsWith("bow of faerdhinen")?Family.CRYSTAL:Family.ORDINARY;
        int id=w.gear.getId();
        recipeWeapon=ledger&&CraftingLedger.recipe(id)&&!owns(owned,id)?id:0;
    }
    @Override public boolean equals(Object o){
        if(!(o instanceof AccessoryContext))return false;
        var c=(AccessoryContext)o;
        return basis==c.basis&&family==c.family&&twoHanded==c.twoHanded&&recipeWeapon==c.recipeWeapon;
    }
    @Override public int hashCode(){return Objects.hash(basis,family,twoHanded,recipeWeapon);}
}

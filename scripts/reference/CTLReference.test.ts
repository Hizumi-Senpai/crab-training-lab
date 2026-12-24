import { test } from '@jest/globals';
import { getTestMonsterById, getTestPlayer, findEquipmentById } from '@/tests/utils/TestUtils';
import PlayerVsNPCCalc from '@/lib/PlayerVsNPCCalc';
import { getCombatStylesForCategory } from '@/utils';
import { EquipmentCategory } from '@/enums/EquipmentCategory';
import fs from 'fs';
test('CTL independent Gemstone Crab fixtures', () => {
  const monster = getTestMonsterById(14779);
  const weapons = [1205,1321,1422,1337,4587,4151,26219,28997,13263,28810,24417,22324,29084,29889,30957,29796,13652,13576,11838,27690];
  const accessories = [19553,6570,11773,11133,31097];
  const rows: any[] = [];
  for (const id of weapons) {
    const weapon = findEquipmentById(id);
    for (const style of getCombatStylesForCategory(weapon.category as EquipmentCategory)) {
      if (!['stab','slash','crush'].includes(style.type || '')) continue;
      for (const level of (id===1205||id===1321||id===1422||id===1337?[1,5,20]:[80,99])) {
        for (const extra of [false,true]) {
          const ids = [id,...(extra?accessories:[])];
          const equipment = Object.fromEntries(ids.map(i=>{const e=findEquipmentById(i);return [e.slot,e];}));
          const player = getTestPlayer(monster,{skills:{atk:level,str:level,def:level,hp:99},style,equipment});
          const calc = new PlayerVsNPCCalc(player,monster);
          rows.push({ids,style,level,attackRoll:calc.getMaxAttackRoll(),defenceRoll:calc.getNPCDefenceRoll(),accuracy:calc.getHitChance(),max:calc.getDistribution().getMax(),dps:calc.getDps(),expected:calc.getExpectedDamage(),ticks:calc.getExpectedAttackSpeed(),items:ids.map(i=>{const e=findEquipmentById(i);return {id:i,stab:e.offensive.stab,slash:e.offensive.slash,crush:e.offensive.crush,str:e.bonuses.str};})});
        }
      }
    }
  }
  for (const level of [75,80,99]) for (const extra of [false,true]) {
    const ids = [28997,29028,29022,29025,...(extra?accessories:[])];
    const equipment = Object.fromEntries(ids.map(i=>{const e=findEquipmentById(i);return [e.slot,e];}));
    const weapon=findEquipmentById(28997);
    for (const style of getCombatStylesForCategory(weapon.category as EquipmentCategory)) {
      if (!['stab','slash','crush'].includes(style.type || '')) continue;
      const player=getTestPlayer(monster,{skills:{atk:level,str:level,def:level,hp:99},style,equipment});
      const calc=new PlayerVsNPCCalc(player,monster);
      rows.push({ids,style,level,attackRoll:calc.getMaxAttackRoll(),defenceRoll:calc.getNPCDefenceRoll(),accuracy:calc.getHitChance(),max:calc.getDistribution().getMax(),dps:calc.getDps(),expected:calc.getExpectedDamage(),ticks:calc.getExpectedAttackSpeed(),items:ids.map(i=>{const e=findEquipmentById(i);return {id:i,stab:e.offensive.stab,slash:e.offensive.slash,crush:e.offensive.crush,str:e.bonuses.str};})});
    }
  }
  for (const id of [24417,28810]) for (const level of [80,99]) for (let mask=0;mask<8;mask++) {
    const ids=[id,...[24419,24420,24421].filter((_,i)=>mask & (1<<i)),...accessories];
    const weapon=findEquipmentById(id);
    const equipment=Object.fromEntries(ids.map(i=>{const e=findEquipmentById(i);return [e.slot,e];}));
    for (const style of getCombatStylesForCategory(weapon.category as EquipmentCategory)) {
      if (!['stab','slash','crush'].includes(style.type || '')) continue;
      const player=getTestPlayer(monster,{skills:{atk:level,str:level,def:level,hp:99},style,equipment});
      const calc=new PlayerVsNPCCalc(player,monster);
      rows.push({ids,style,level,attackRoll:calc.getMaxAttackRoll(),defenceRoll:calc.getNPCDefenceRoll(),accuracy:calc.getHitChance(),max:calc.getDistribution().getMax(),dps:calc.getDps(),expected:calc.getExpectedDamage(),ticks:calc.getExpectedAttackSpeed(),items:ids.map(i=>{const e=findEquipmentById(i);return {id:i,stab:e.offensive.stab,slash:e.offensive.slash,crush:e.offensive.crush,str:e.bonuses.str};})});
    }
  }
  fs.writeFileSync('/tmp/ctl-wiki-vectors.json',JSON.stringify(rows,null,2));
  console.log('Generated independent vectors:',rows.length);
});

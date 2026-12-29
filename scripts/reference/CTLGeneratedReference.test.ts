import { test } from '@jest/globals';
import { getTestMonsterById, getTestPlayer, findEquipmentById } from '@/tests/utils/TestUtils';
import PlayerVsNPCCalc from '@/lib/PlayerVsNPCCalc';
import { getCombatStylesForCategory } from '@/utils';
import { EquipmentCategory } from '@/enums/EquipmentCategory';
import fs from 'fs';
test('Generated CTL melee catalog reference sweep',()=>{
  // Reproduce the frozen legacy sweep, not an unrelated local checkout.
  // The current expanded catalog is covered by CTLWeaponReference.
  const file=process.env.CTL_GENERATED_FIXTURE;
  if(!file)throw new Error('Set CTL_GENERATED_FIXTURE to the checked-in wiki-generated-vectors.tsv');
  const ids=[...new Set(fs.readFileSync(file,'utf8').split('\n')
    .filter(x=>x && !x.startsWith('#')).map(x=>Number(x.split('\t')[9].split(',')[0])))];
  const monster=getTestMonsterById(14779);
  const rows:any[]=[];
  for(const id of ids) {
    const weapon=findEquipmentById(id);
    for(const style of getCombatStylesForCategory(weapon.category as EquipmentCategory)){
      if(!['stab','slash','crush'].includes(style.type||''))continue;
      const player=getTestPlayer(monster,{skills:{atk:99,str:99,def:99,hp:99},style,equipment:{weapon}});
      const calc=new PlayerVsNPCCalc(player,monster);
      rows.push({ids:[id],style,level:99,defenceRoll:calc.getNPCDefenceRoll(),accuracy:calc.getHitChance(),max:calc.getDistribution().getMax(),dps:calc.getDps(),expected:calc.getExpectedDamage(),ticks:calc.getExpectedAttackSpeed(),items:[{id,stab:weapon.offensive.stab,slash:weapon.offensive.slash,crush:weapon.offensive.crush,str:weapon.bonuses.str}]});
    }
  }
  fs.writeFileSync('/tmp/ctl-wiki-generated-vectors.json',JSON.stringify(rows));
  console.log('Generated weapon stance vectors:',rows.length);
});

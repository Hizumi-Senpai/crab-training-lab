import { test } from '@jest/globals';
import { findEquipmentById, findSpell, getTestMonsterById, getTestPlayer } from '@/tests/utils/TestUtils';
import PlayerVsNPCCalc from '@/lib/PlayerVsNPCCalc';
import fs from 'fs';

// Run only in a disposable copy of the pinned Wiki calculator. No upstream code shipped.
test('Crab direct attacks and autocasts', () => {
  const monster = getTestMonsterById(14779);
  const rows = ['# Wiki calculator 69eb3b4, Gemstone Crab 14779, direct damage only',
    '# ids\tlevel\tboosted\tspell\taccuracy\tmax\texpected\tticks\tdps'];
  const kits = [
    [861,892], [861,892,10499,27235,27238,27241], [9185,9144], [9185,9144,22002],
    [9185,9144,22003], [861,892,11664,13072,13073,8842],
    [1381], [1381,777], [1381,20714], [1381,25574], [1381,11663,13072,13073,8842],
    [1381,6215], [1381,6235], [12000,22975], [24423,31106],
  ];
  for (const ids of kits) for (const level of [80,99]) for (const boosted of [false,true]) {
    const ranged = ids[0] === 861 || ids[0] === 9185;
    const equipment = Object.fromEntries(ids.map(i=>{const e=findEquipmentById(i);return [e.slot,e];}));
    for (const [name,key] of ranged ? [['','-']] : [
      ['Wind Strike','STRIKE'],['Water Bolt','WATER_BOLT'],['Fire Wave','FIRE_WAVE'],
      ...(level===99 ? [['Fire Surge','FIRE_SURGE']] : []),
    ]) {
      const player=getTestPlayer(monster,{
        skills:{atk:99,str:99,def:99,hp:99,ranged:level,magic:level},
        boosts:{ranged:boosted&&ranged?4+Math.floor(level/10):0,magic:boosted&&!ranged?4:0},
        style:ranged?{name:'Rapid',type:'ranged',stance:'Rapid'}:{name:'Spell',type:'magic',stance:'Autocast'},
        equipment,...(ranged?{}:{spell:findSpell(name)}),
      });
      const calc=new PlayerVsNPCCalc(player,monster);
      rows.push([ids.join(','),level,+boosted,key,calc.getDisplayHitChance(),calc.getDistribution().getMax(),
        calc.getExpectedDamage(),calc.getExpectedAttackSpeed(),calc.getDps()].join('\t'));
    }
  }
  fs.writeFileSync('ctl-style-vectors.tsv',rows.join('\n')+'\n');
});

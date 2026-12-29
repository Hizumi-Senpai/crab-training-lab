import { test } from '@jest/globals';
import { findEquipmentById, findSpell, getTestMonsterById, getTestPlayer } from '@/tests/utils/TestUtils';
import PlayerVsNPCCalc from '@/lib/PlayerVsNPCCalc';
import fs from 'fs';

// Read only the recognized ID and profile. All stats and calculations come
// from the pinned external reference. Each kit isolates one nonweapon slot.
test('Gemstone Crab single accessories', () => {
  const monster = getTestMonsterById(14779);
  const rows = ['# Wiki calculator 69eb3b4, level 99, no boosts, one accessory',
    '# style\tids\taccuracy\tmax\texpected\tticks\tdps\tmelee_stats'];
  const manifest = fs.readFileSync('ctl-style-evidence.tsv','utf8').trimEnd().split('\n');
  for (const line of manifest.slice(1)) {
    const [raw,,,slot,mode,status,profile] = line.split('\t');
    if (status !== 'recognized-review-effects' || ['ammo','weapon'].includes(slot)) continue;
    const id = Number(raw);
    const melee = mode === 'melee';
    const magic = mode === 'magic';
    const ids = melee ? [1205,id] : magic ? [1381,id] :
      profile === 'A' ? [29000,28991,id] : [9185,9144,id];
    const equipment = Object.fromEntries(ids.map(i => {
      const e = findEquipmentById(i);
      return [e.slot,e];
    }));
    if (Object.keys(equipment).length !== ids.length) throw Error(line);
    const player = getTestPlayer(monster,{
      skills:{atk:99,str:99,def:99,hp:99,ranged:99,magic:99},
      style:melee ? {name:'Lunge',type:'stab',stance:'Aggressive'} :
        magic ? {name:'Spell',type:'magic',stance:'Autocast'} :
          {name:'Rapid',type:'ranged',stance:'Rapid'},
      equipment,...(magic ? {spell:findSpell('Fire Surge')} : {}),
    });
    const calc = new PlayerVsNPCCalc(player,monster);
    const values = melee ? ids.map(i => {
      const e = findEquipmentById(i);
      return [e.offensive.stab,e.offensive.slash,e.offensive.crush,e.bonuses.str].join(',');
    }).join(';') : '-';
    rows.push([mode,ids.join(','),calc.getDisplayHitChance(),calc.getDistribution().getMax(),
      calc.getExpectedDamage(),calc.getExpectedAttackSpeed(),calc.getDps(),values].join('\t'));
  }
  fs.writeFileSync('ctl-accessory-vectors.tsv',rows.join('\n')+'\n');
});

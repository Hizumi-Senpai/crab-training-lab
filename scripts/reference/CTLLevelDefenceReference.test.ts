import {test} from '@jest/globals';
import {findEquipmentById,findSpell,getTestMonsterById,getTestPlayer} from '@/tests/utils/TestUtils';
import PlayerVsNPCCalc from '@/lib/PlayerVsNPCCalc';
import fs from 'fs';
test('fixed lower level normal and defensive attacks',()=>{
  const monster=getTestMonsterById(14779,{inputs:{monsterCurrentHp:300}});
  const rows=['# Pinned Wiki 69eb3b4; fixed legal kits, unboosted, no diary',
    '# style\tlevel\tweapon\tammo\tstance\tspell\tdistance\taccuracy\tmax\texpected\tticks\tdps\tmelee_stats'];
  const emit=(mode:string,level:number,w:number,a:number,stance:string,spell:string,dist=1)=>{
    const weapon=findEquipmentById(w);
    const equipment:any={weapon};
    if(a)equipment.ammo=findEquipmentById(a);
    const name=weapon.category==='Chinchompas'?'Long fuse':stance==='Defensive Autocast'?'Spell':stance;
    const player=getTestPlayer(monster,{
      skills:{atk:level,str:level,def:level,hp:level,ranged:level,magic:level},
      buffs:{kandarinDiary:false,chinchompaDistance:dist},
      style:{name,type:mode==='melee'?'stab':mode,stance} as any,
      equipment,...(spell==='-'?{}:{spell:findSpell(spell.replaceAll('_',' ').toLowerCase().replace(/\b\w/g,c=>c.toUpperCase()))}),
    });
    const calc=new PlayerVsNPCCalc(player,monster);
    const stats=mode==='melee'?[weapon.offensive.stab,weapon.offensive.slash,weapon.offensive.crush,weapon.bonuses.str].join(','):'-';
    rows.push([mode,level,w,a,stance,spell,dist,calc.getDisplayHitChance(),calc.getDistribution().getMax(),calc.getExpectedDamage(),calc.getExpectedAttackSpeed(),calc.getDps(),stats].join('\t'));
  };
  for(const level of [13,25,40,50,60,75,85,99]){
    emit('melee',level,1205,0,'Aggressive','-');
    for(const stance of ['Rapid','Longrange'])emit('ranged',level,841,882,stance,'-');
    emit('magic',level,1381,0,'Defensive Autocast','FIRE_STRIKE');
    emit('magic',level,1381,0,'Autocast','FIRE_STRIKE');
  }
  for(const level of [55,65,75,85,99])
    for(const distance of [1,4,7])emit('ranged',level,10033,0,'Longrange','-',distance);
  for(const level of [75,80,85,99])emit('magic',level,11905,0,'Longrange','-');
  fs.writeFileSync('ctl-level-defence-vectors.tsv',rows.join('\n')+'\n');
});

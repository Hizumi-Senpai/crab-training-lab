import { test } from '@jest/globals';
import { findEquipmentById, findSpell, getTestMonsterById, getTestPlayer } from '@/tests/utils/TestUtils';
import { getCombatStylesForCategory } from '@/utils';
import { EquipmentCategory } from '@/enums/EquipmentCategory';
import PlayerVsNPCCalc from '@/lib/PlayerVsNPCCalc';
import fs from 'fs';

// Selection inputs are synthetic; use independent stats and calculation.
// Keep failures as explicit unresolved inputs rather than fabricate values.
test('weapon and projectile direct attack sweep', () => {
  const monster=getTestMonsterById(14779,{inputs:{monsterCurrentHp:300}});
  const rows=['# Pinned Wiki calculator 69eb3b4, no boosts, level 99',
    '# Painted shortbow 34772 uses source-confirmed identical 841 compatibility ID; pinned ammo table missing 34772.',
    '# style\ttarget\tweapon\tammo\tattack_type\tstance\tspell\taccuracy\tmax\texpected\tticks\tdps\tmelee_stats'];
  const unresolved=['style\ttarget\tweapon\tammo\treason'];
  const add=(mode:string,target:number,w:number,a:number,type:string,stance:string,spell:string,spellName:string,attackName?:string) => {
    try {
      const weapon=findEquipmentById(w);
      // Thrown darts/knives are sometimes stored as ammo in the source.
      const equipment:any={weapon:{...weapon,slot:'weapon',...(w===33323?{name:findEquipmentById(11905).name}:{})}};
      // 11 Nov 2026 game update explicitly equates Painted shortbow and
      // Shortbow. The pinned calculator has no 34772 ammo-table entry;
      // without this compatibility-only substitution it drops arrow stats.
      // Unlike the unresolved barbed proxy, this is a documented exact
      // weapon equivalence. Keep the actual tested ID in the output.
      if(w===34772){
        const base=findEquipmentById(841);
        for(const key of ['slot','category','speed','isTwoHanded','offensive','defensive','bonuses'] as const){
          if(JSON.stringify(weapon[key])!==JSON.stringify(base[key]))throw Error('painted shortbow source mismatch '+key);
        }
        equipment.weapon.id=841;
      }
      if(a) equipment.ammo=findEquipmentById(a);
      const player=getTestPlayer(monster,{
        skills:{atk:99,str:99,def:99,hp:99,ranged:99,magic:99},
        buffs:{chinchompaDistance:1,kandarinDiary:false},
        style:{name:attackName || (weapon.category==='Chinchompas'?(stance==='Rapid'?'Medium fuse':'Short fuse'):stance),type,stance} as any,
        equipment,...(spell==='-'?{}:{spell:findSpell(spellName)}),
      });
      const calc=new PlayerVsNPCCalc(player,monster);
      const stats=mode==='melee'?[weapon.offensive.stab,weapon.offensive.slash,weapon.offensive.crush,weapon.bonuses.str].join(','):'-';
      const vals=[calc.getDisplayHitChance(),calc.getDistribution().getMax(),calc.getExpectedDamage(),calc.getExpectedAttackSpeed(),calc.getDps()];
      if(vals.some(v=>!Number.isFinite(v)))throw Error('nonfinite reference');
      rows.push([mode,target,w,a,type,stance,spell,...vals,stats,...(attackName?[attackName]:[])].join('\t'));
    } catch(e) {unresolved.push([mode,target,w,a,String(e).replace(/[\r\n\t]/g,' ')].join('\t'));}
  };
  const manifest=fs.readFileSync('ctl-style-evidence.tsv','utf8').trimEnd().split('\n');
  for(const line of manifest.slice(1)){
    const [raw,,,slot,mode,status]=line.split('\t');
    if(mode!=='melee'||slot!=='weapon'||status!=='recognized-review-effects')continue;
    const id=Number(raw),w=findEquipmentById(id);
    const styles=getCombatStylesForCategory(w.category as EquipmentCategory).filter(s=>['stab','slash','crush'].includes(s.type||''));
    // Preserve named Obligator stances: Thrust-Agg and Smash share damage/XP style.
    if(styles.length===0){unresolved.push([mode,id,id,0,'special or missing reference stance'].join('\t'));continue;}
    const seen=new Set<string>();
    for(const s of styles){
      const distinct=id===34715||id===34717;
      const key=s.type+':'+s.stance+(distinct?':'+s.name:'');if(seen.has(key))continue;seen.add(key);
      const tar:Record<number,number>={10149:10142,10146:10143,10147:10144,10148:10145,28834:28837};
      add(mode,id,id,tar[id]||0,s.type!,s.stance!,'-','-',distinct?s.name:undefined);
    }
  }
  for(const line of fs.readFileSync('ctl-weapon-inputs.tsv','utf8').trimEnd().split('\n').slice(1)){
    const [mode,target,w,a,stance,spell,spellName]=line.split('\t');
    add(mode,Number(target),Number(w),Number(a),mode==='ranged'?'ranged':'magic',stance,spell,spellName);
  }
  const blessings=['# pinned reference, no boosts, free ammo slot',
    '# style\tid\tprayer\taccuracy\tmax\texpected\tticks\tdps'];
  for(const id of [20220,20223,20226,20229,20232,20235,22941,22943,22945,22947]){
    const blessing=findEquipmentById(id);
    for(const mode of ['ranged','magic']){
      const ranged=mode==='ranged';
      const player=getTestPlayer(monster,{
        skills:{atk:99,str:99,def:99,hp:99,ranged:99,magic:99},
        buffs:{kandarinDiary:false,chinchompaDistance:1},
        equipment:{weapon:findEquipmentById(ranged?23983:1381),ammo:blessing},
        style:ranged?{name:'Rapid',type:'ranged',stance:'Rapid'}:{name:'Spell',type:'magic',stance:'Autocast'},
        ...(ranged?{}:{spell:findSpell('Fire Surge')}),
      });
      const calc=new PlayerVsNPCCalc(player,monster);
      blessings.push([mode,id,blessing.bonuses.prayer,calc.getDisplayHitChance(),calc.getDistribution().getMax(),
        calc.getExpectedDamage(),calc.getExpectedAttackSpeed(),calc.getDps()].join('\t'));
    }
  }
  fs.writeFileSync('ctl-blessing-vectors.tsv',blessings.join('\n')+'\n');
  fs.writeFileSync('ctl-weapon-vectors.tsv',rows.join('\n')+'\n');
  fs.writeFileSync('ctl-weapon-unresolved.tsv',unresolved.join('\n')+'\n');
  console.log('reference rows',rows.length-2,'unresolved',unresolved.length-1);
});

// The pinned ammo table lacks 881. Keep its original failing row above.
// This isolated diagnostic changes only the compatibility identity to
// ordinary opal bolts (879); name and all numerical stats stay those of 881.
// It is a conditional arithmetic check, NOT proof of live equip compatibility.
test('barbed bolt arithmetic with explicitly substituted compatibility ID', () => {
  const monster=getTestMonsterById(14779,{inputs:{monsterCurrentHp:300}});
  const ammo=findEquipmentById(881);
  const rows=['# Pinned 69eb3b4; barbed stats/name, compatibility proxy 879; conditional only',
    '# weapon\taccuracy\tmax\texpected\tticks\tdps'];
  for(const id of [9174,8880,9185]){
    const player=getTestPlayer(monster,{
      skills:{atk:99,str:99,def:99,hp:99,ranged:99,magic:99},
      buffs:{kandarinDiary:false,chinchompaDistance:1},
      style:{name:'Rapid',type:'ranged',stance:'Rapid'},
      equipment:{weapon:findEquipmentById(id),ammo:{...ammo,id:879}},
    });
    const calc=new PlayerVsNPCCalc(player,monster);
    const values=[calc.getDisplayHitChance(),calc.getDistribution().getMax(),calc.getExpectedDamage(),calc.getExpectedAttackSpeed(),calc.getDps()];
    if(values.some(v=>!Number.isFinite(v))||values[0]<=0||values[2]<=0)throw Error('invalid proxy result');
    rows.push([id,...values].join('\t'));
  }
  fs.writeFileSync('ctl-barbed-proxy-vectors.tsv',rows.join('\n')+'\n');
});

// Manual-only exact uncharged powered staff states; deliberately separate
// from the automatic profile audit.
test('manual uncharged powered staff spell arithmetic', () => {
  const monster=getTestMonsterById(14779,{inputs:{monsterCurrentHp:300}});
  const rows=['# Pinned Wiki calculator 69eb3b4; explicit Manual Cast, lvl 99',
    '# id\tspell\taccuracy\tmax\texpected\tticks\tdps'];
  for(const id of [11908,12900,22290,22294,33316,33320,33328,27277,28583,31115]){
    for(const spell of ['Fire Surge','Ice Burst','Undead Grasp']){
      const player=getTestPlayer(monster,{
        skills:{atk:99,str:99,def:99,hp:99,ranged:99,magic:99},
        style:{name:'Spell',type:'magic',stance:'Manual Cast'},
        equipment:{weapon:findEquipmentById(id)},
        spell:findSpell(spell),
      });
      const calc=new PlayerVsNPCCalc(player,monster);
      const values=[calc.getDisplayHitChance(),calc.getDistribution().getMax(),calc.getExpectedDamage(),calc.getExpectedAttackSpeed(),calc.getDps()];
      if(values.some(v=>!Number.isFinite(v))||values[2]<=0)throw Error('invalid manual reference');
      rows.push([id,spell,...values].join('\t'));
    }
  }
  fs.writeFileSync('ctl-manual-magic-vectors.tsv',rows.join('\n')+'\n');
});

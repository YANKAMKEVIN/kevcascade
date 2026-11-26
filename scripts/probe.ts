import { Simulation } from '../src/core/sim/simulation';
import type { LevelDef } from '../src/core/types';
const L: LevelDef = { id:'t', world:'etabli', name:'t', zones:[], inventory:{}, solution:[], entities:[
  {type:'ball', x:1, y:2},
  {type:'wall', x:2.5, y:4, w:4, h:0.3, angle:15},
  {type:'wall', x:5, y:10, w:10, h:0.3},
  ...[0,1,2,3,4,5].map(i=>({type:'domino' as const, x:4.6+i*0.7, y:9.85, angle: i===0?12:0})),
  {type:'button', id:'b', x:9, y:9.72},
  {type:'goal', x:8, y:14},
  {type:'ball', x:8, y:12, heldBy:'b'},
]};
const s = new Simulation(L, []);
s.launch();
for (let i=0;i<1800 && s.outcome==='running';i++){ const ev=s.step(); for(const e of ev) if(e.type!=='impact') console.log(s.time.toFixed(2), JSON.stringify(e)); }
console.log(s.outcome, s.time.toFixed(2));
for (const a of s.actors) if (a.kind==='domino') console.log(a.x.toFixed(2), a.y.toFixed(2), a.angle.toFixed(1));

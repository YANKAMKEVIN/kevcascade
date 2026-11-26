import { Simulation } from '../src/core/sim/simulation';
import type { LevelDef } from '../src/core/types';
const L: LevelDef = { id:'t', world:'etabli', name:'t', zones:[], inventory:{}, solution:[], entities:[
  {type:'ball', x:1, y:2},
  {type:'wall', x:5, y:10, w:10, h:0.3},
  ...[0,1,2,3,4,5,6,7,8,9,10].map(i=>({type:'domino' as const, x:1+i*0.7, y:9.85, angle: i===0?12:0})),
]};
const t=performance.now(); let steps=0;
for(let k=0;k<20;k++){const s=new Simulation(L,[]); s.launch(); for(let i=0;i<600;i++){s.step();steps++;}}
console.log(((performance.now()-t)/steps*1000).toFixed(1),'us/step');

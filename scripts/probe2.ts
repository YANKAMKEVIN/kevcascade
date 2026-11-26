import { Simulation } from '../src/core/sim/simulation';
import { LEVELS } from '../src/core/levels';
const L = { ...LEVELS.find(l=>l.id==='1-6')!, entities: LEVELS.find(l=>l.id==='1-6')!.entities.map(e => e.type==='ball' && e.x===1.2 ? { ...e, x: 6.0, y: 4.5 } : e) };
const s = new Simulation(L, []); s.launch();
const b2 = s.actors.filter(a=>a.kind==='ball')[1]!;
for (let i=0;i<400;i++){ s.step(); if(i%10===0) console.log(s.time.toFixed(2), b2.x.toFixed(2), b2.y.toFixed(2)); }

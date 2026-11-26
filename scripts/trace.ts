/** Trace d'une tentative : npx tsx scripts/trace.ts <id> '[["plank",x,y,a]]' [dx dy du lancer de Lumi] */
import { Simulation } from '../src/core/sim/simulation';
import { LEVELS } from '../src/core/levels';
import type { Placement, PieceKind } from '../src/core/types';
const [id, js, mx, my] = process.argv.slice(2);
let L = LEVELS.find(l => l.id === id)!;
if (mx) { let done = false; L = { ...L, entities: L.entities.map(e => { if (!done && e.type === 'ball') { done = true; return { ...e, x: Number(mx), y: Number(my) }; } return e; }) }; }
const pl: readonly Placement[] = js ? (JSON.parse(js) as [PieceKind, number, number, number][]).map(([kind, x, y, angle]) => ({ kind, x, y, angle })) : L.solution;
const s = new Simulation(L, pl); s.launch();
let i = 0;
while (s.outcome === 'running' && i < 1900) {
  const ev = s.step(); i++;
  for (const e of ev) if (e.type !== 'impact' && e.type !== 'domino') console.log(s.time.toFixed(2), e.type, 'id' in e ? e.id : '');
  if (i % 20 === 0) console.log('  ', s.time.toFixed(1), s.actors.filter(a => a.kind === 'ball').map(a => a.gone ? 'X' : `(${a.x.toFixed(1)},${a.y.toFixed(1)})`).join(' '));
}
console.log(s.outcome, s.time.toFixed(2), `étincelles ${s.sparks}/${s.totalSparks}`);

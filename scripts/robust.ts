import { Simulation } from '../src/core/sim/simulation';
import { LEVELS } from '../src/core/levels';
import type { Placement, PieceKind } from '../src/core/types';
const [id, js] = process.argv.slice(2);
const L = LEVELS.find(l => l.id === id)!;
const pl: readonly Placement[] = js ? (JSON.parse(js) as [PieceKind, number, number, number][]).map(([kind, x, y, angle]) => ({ kind, x, y, angle })) : L.solution;
for (const g of [0.98, 0.99, 0.995, 1, 1.005, 1.01, 1.02]) { const s = new Simulation(L, pl, { gravityScale: g }); const o = s.run(); const b = s.actors.filter(a=>a.kind==='ball').map(a=>`(${a.x.toFixed(1)},${a.y.toFixed(1)})`).join(' '); console.log(g, o, s.time.toFixed(2), b); }

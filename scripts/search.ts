/** Recherche aléatoire de solutions (aide à la conception et contrôle de difficulté). */
import { Simulation } from '../src/core/sim/simulation';
import { LEVELS } from '../src/core/levels';
import { SNAP, snap } from '../src/core/geometry';
import { validatePlacements } from '../src/core/placement';
import type { Placement, PieceKind } from '../src/core/types';

const [id, nStr, onlyKinds] = process.argv.slice(2);
const L = LEVELS.find(l => l.id === id)!;
const N = Number(nStr ?? 3000);
let seed = 12345; const rnd = () => ((seed = (seed * 1103515245 + 12345) % 2147483648) / 2147483648);
const kinds: PieceKind[] = [];
for (const [k, n] of Object.entries(L.inventory)) for (let i = 0; i < (n ?? 0); i++) kinds.push(k as PieceKind);
const use = onlyKinds ? kinds.slice(0, Number(onlyKinds)) : kinds;
const found: { pl: Placement[]; sparks: number; robust: boolean }[] = [];
let tries = 0;
for (let i = 0; i < N; i++) {
  const pl: Placement[] = [];
  for (const k of use) {
    const z = L.zones[Math.floor(rnd() * L.zones.length)]!;
    pl.push({ kind: k, x: snap(z.x + rnd() * z.w, SNAP.grid), y: snap(z.y + rnd() * z.h, SNAP.grid), angle: snap(rnd() * 360, SNAP.angle) % 360 });
  }
  if (!validatePlacements(L, pl).ok) continue;
  tries++;
  const s = new Simulation(L, pl);
  if (s.run() !== 'won') continue;
  const flip = pl.map(p => p.kind === 'plank' ? { ...p, angle: (p.angle + 180) % 360 } : p);
  const robust = [0.99, 0.995, 1.005, 1.01].every(g => new Simulation(L, pl, { gravityScale: g }).run() === 'won') && new Simulation(L, flip).run() === 'won';
  found.push({ pl, sparks: s.sparks, robust });
}
console.log(`${id}: ${found.length} solutions / ${tries} essais valides (${(100*found.length/Math.max(1,tries)).toFixed(1)}%), robustes: ${found.filter(f=>f.robust).length}`);
for (const f of found.filter(f => f.robust).slice(0, 6)) console.log('  ', f.sparks, JSON.stringify(f.pl.map(p => [p.kind, p.x, p.y, p.angle])));

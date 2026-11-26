/** Propose 2 étincelles sur le trajet de la solution (hors du trajet par défaut). Écrit scripts/sparks.json */
import { writeFileSync } from 'node:fs';
import { Simulation } from '../src/core/sim/simulation';
import { LEVELS } from '../src/core/levels';
import type { LevelDef, Placement } from '../src/core/types';
function path(L: LevelDef, pl: readonly Placement[]) {
  const s = new Simulation(L, pl); s.launch();
  const balls = s.actors.filter(a => a.kind === 'ball'); const per = balls.map(() => [] as {x:number;y:number}[]);
  while (s.outcome === 'running') { s.step(); balls.forEach((b, k) => { if (!b.gone && b.body?.isDynamic()) per[k]!.push({ x: b.x, y: b.y }); }); }
  return per.flat();
}
const out: Record<string, [number, number][]> = {};
for (const L0 of LEVELS) {
  const L = { ...L0, entities: L0.entities.filter(e => e.type !== 'spark') };
  const p = path(L, L.solution); const d = path(L, []);
  const goal = L.entities.find(e => e.type === 'goal')!;
  const len: number[] = [0]; for (let i = 1; i < p.length; i++) len.push(len[i-1]! + Math.min(0.5, Math.hypot(p[i]!.x - p[i-1]!.x, p[i]!.y - p[i-1]!.y)));
  const total = len[len.length - 1]!;
  let prev: {x:number;y:number} | null = null;
  const pick = (f: number) => {
    for (const df of [0, 0.05, -0.05, 0.1, -0.1, 0.15, -0.15, 0.2, -0.2, 0.25, -0.25]) {
      const target = total * (f + df); const i = len.findIndex(v => v >= target); if (i < 0) continue;
      const q = { x: Math.round(p[i]!.x * 4) / 4, y: Math.round(p[i]!.y * 4) / 4 };
      if (d.some(r => Math.hypot(r.x - q.x, r.y - q.y) < 0.9)) continue;
      if (prev && Math.hypot(prev.x - q.x, prev.y - q.y) < 1.5) continue;
      if (Math.hypot(goal.x - q.x, goal.y - q.y) < 1.4) continue;
      return q;
    }
    return null;
  };
  const a = pick(0.35); prev = a; const b = pick(0.72);
  const res = [a, b].filter((q): q is {x:number;y:number} => !!q && q.y > 0.5);
  out[L.id] = res.map(q => [q.x, q.y]);
  const check = new Simulation({ ...L, entities: [...L.entities, ...res.map(q => ({ type: 'spark' as const, ...q }))] }, L.solution);
  check.run();
  console.log(L.id, JSON.stringify(out[L.id]), `total ${total.toFixed(1)}m`, check.outcome, `${check.sparks}/${check.totalSparks}`);
}
writeFileSync('scripts/sparks.json', JSON.stringify(out, null, 1));

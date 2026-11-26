/** Labo de conception : simule un niveau (avec/sans solution) et dessine un SVG de contrôle. */
import { writeFileSync, mkdirSync } from 'node:fs';
import { Simulation } from '../src/core/sim/simulation';
import { LEVELS } from '../src/core/levels';
import { boxCorners, pieceSize, DIM } from '../src/core/geometry';
import { WORLD_W, WORLD_H, type LevelDef, type Placement } from '../src/core/types';

function trace(level: LevelDef, pl: readonly Placement[]) {
  const s = new Simulation(level, pl); s.launch();
  const path: { x: number; y: number; t: number }[] = []; const evs: string[] = [];
  const tracked = new Map<number, {x:number;y:number}[]>();
  let i = 0;
  while (s.outcome === 'running' && i < 2000) {
    const ev = s.step(); i++;
    for (const e of ev) if (e.type !== 'impact' && e.type !== 'domino') evs.push(`${s.time.toFixed(2)} ${e.type}${'id' in e ? ' ' + e.id : ''}`);
    for (const a of s.actors) if (a.kind === 'ball' && !a.gone && a.body?.isDynamic()) { const arr = tracked.get(a.uid) ?? []; if (i % 3 === 0) arr.push({x:a.x,y:a.y}); tracked.set(a.uid, arr); }
    const m = s.mainBall(); if (m && !m.gone && i % 15 === 0) path.push({ x: m.x, y: m.y, t: s.time });
  }
  return { outcome: s.outcome, time: s.time, sparks: s.sparks, total: s.totalSparks, path, evs, tracked, sim: s };
}

function svg(level: LevelDef, pl: readonly Placement[], tracked: Map<number, {x:number;y:number}[]>) {
  const S = 50; const o: string[] = [];
  o.push(`<svg xmlns="http://www.w3.org/2000/svg" width="${WORLD_W*S}" height="${WORLD_H*S}" viewBox="0 0 ${WORLD_W} ${WORLD_H}"><rect width="100%" height="100%" fill="#14213d"/>`);
  for (let x = 0; x <= WORLD_W; x++) o.push(`<line x1="${x}" y1="0" x2="${x}" y2="${WORLD_H}" stroke="#ffffff18" stroke-width="0.02"/>`);
  for (let y = 0; y <= WORLD_H; y++) o.push(`<line x1="0" y1="${y}" x2="${WORLD_W}" y2="${y}" stroke="#ffffff18" stroke-width="0.02"/>`);
  for (const z of level.zones) o.push(`<rect x="${z.x}" y="${z.y}" width="${z.w}" height="${z.h}" fill="#4fd1c522" stroke="#4fd1c5" stroke-width="0.04" stroke-dasharray="0.1"/>`);
  const s = new Simulation(level, pl);
  const col: Record<string,string> = { wall:'#7a5a3a', domino:'#c8874a', crate:'#a07040', weight:'#334', seesaw:'#c8874a', spring:'#ff6b6b', fan:'#4fd1c5', button:'#ff6b6b', gate:'#5a3a2a', firecracker:'#e33', plank:'#e6b070' };
  for (const a of s.actors) {
    if (a.r) { const c = a.kind==='goal'?'#ffcf5a':a.kind==='spark'?'#fff27a':'#ffd';
      o.push(`<circle cx="${a.x}" cy="${a.y}" r="${a.r}" fill="${a.kind==='ball'?c:'none'}" stroke="${c}" stroke-width="0.05"/>`);
      if (a.heldBy) o.push(`<text x="${a.x}" y="${a.y-0.4}" font-size="0.3" fill="#fff">⏸${a.heldBy}</text>`);
      continue; }
    const pts = boxCorners(a.x, a.y, a.w, a.h, a.angle).map(p=>`${p.x},${p.y}`).join(' ');
    o.push(`<polygon points="${pts}" fill="${col[a.kind]??'#888'}" opacity="${a.placed?0.95:0.85}" stroke="${a.placed?'#fff':'none'}" stroke-width="0.03"/>`);
    if (a.kind==='fan') { const d={x:Math.cos(a.angle*Math.PI/180),y:Math.sin(a.angle*Math.PI/180)}; o.push(`<line x1="${a.x}" y1="${a.y}" x2="${a.x+d.x*DIM.fan.reach}" y2="${a.y+d.y*DIM.fan.reach}" stroke="#4fd1c5" stroke-width="${DIM.fan.width}" opacity="0.12"/>`); }
    if (a.id || a.heldBy) o.push(`<text x="${a.x-0.3}" y="${a.y-0.3}" font-size="0.3" fill="#fff">${a.id??''}${a.heldBy?'⏸'+a.heldBy:''}</text>`);
  }
  const cols = ['#ffcf5a','#7af','#f7a','#7f7'];
  [...tracked.values()].forEach((arr, k) => o.push(`<polyline points="${arr.map(p=>`${p.x},${p.y}`).join(' ')}" fill="none" stroke="${cols[k%4]}" stroke-width="0.05" opacity="0.8"/>`));
  void pieceSize;
  o.push('</svg>'); return o.join('\n');
}

const ids = process.argv.slice(2);
mkdirSync('/tmp/lab', { recursive: true });
for (const L of LEVELS.filter(l => ids.length === 0 || ids.includes(l.id))) {
  const sol = trace(L, L.solution); const none = trace(L, []);
  console.log(`\n=== ${L.id} « ${L.name} » solution: ${sol.outcome} t=${sol.time.toFixed(1)} étincelles ${sol.sparks}/${sol.total} | sans pièce: ${none.outcome}`);
  if (ids.length) { console.log('  evts:', sol.evs.join(' | ')); console.log('  trajet:', sol.path.map(p=>`(${p.x.toFixed(1)},${p.y.toFixed(1)})`).join(' ')); }
  writeFileSync(`/tmp/lab/${L.id}.svg`, svg(L, L.solution, sol.tracked));
}

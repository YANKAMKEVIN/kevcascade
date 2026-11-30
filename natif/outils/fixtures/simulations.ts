/**
 * Tentatives complètes jouées par la simulation web (solutions de référence, gravité perturbée,
 * poses aléatoires) : verdict, événements pas à pas et empreinte de l'état des acteurs.
 */
import { LEVELS } from '../../../src/core/levels';
import { checkSpot, stockLeft } from '../../../src/core/placement';
import { Simulation } from '../../../src/core/sim/simulation';
import { SNAP } from '../../../src/core/geometry';
import type { LevelDef, Placement, PieceKind } from '../../../src/core/types';
import { PIECE_KINDS } from '../../../src/core/types';
import { floor } from '../../../src/core/levels/kit';
import { Empreinte, mulberry32 } from './commun';

/** Poses aléatoires valides : des cases de grille tirées au hasard dans les zones. */
export function posesAleatoires(level: LevelDef, rng: () => number): Placement[] {
  const out: Placement[] = [];
  for (const kind of PIECE_KINDS as readonly PieceKind[]) {
    for (let essai = 0; essai < 200 && stockLeft(level, out, kind) > 0; essai++) {
      const z = level.zones[Math.floor(rng() * level.zones.length)]!;
      const x = Math.round((z.x + rng() * z.w) / SNAP.grid) * SNAP.grid;
      const y = Math.round((z.y + rng() * z.h) / SNAP.grid) * SNAP.grid;
      const angle = Math.floor(rng() * 24) * SNAP.angle;
      const p = { kind, x, y, angle };
      if (!checkSpot(level, p, out)) out.push(p);
    }
  }
  return out;
}

function empreinte(sim: Simulation): string {
  const e = new Empreinte();
  for (const a of sim.actors) {
    e.ajoute(a.x);
    e.ajoute(a.y);
    e.ajoute(a.angle);
    e.ajoute(a.on ? 1 : 0);
    e.ajoute(a.gone ? 1 : 0);
    e.ajoute(a.heldBy === undefined ? 0 : 1);
  }
  return e.hex;
}

/** Petits niveaux d'essai (repris des tests web) pour les cas absents de la campagne. */
const ESSAIS: LevelDef[] = [
  { id: 'essai-perdue', world: 'etabli', name: 'perdue', zones: [{ x: 0, y: 0, w: 10, h: 16 }], inventory: { plank: 3 }, solution: [],
    entities: [{ type: 'ball', x: 2, y: 2 }, { type: 'goal', x: 8, y: 5 }] },
  { id: 'essai-repos', world: 'etabli', name: 'repos', zones: [{ x: 0, y: 0, w: 10, h: 16 }], inventory: { plank: 3 }, solution: [],
    entities: [{ type: 'ball', x: 2, y: 13.9 }, floor(0, 10, 14.6), { type: 'goal', x: 8, y: 5 }] },
  { id: 'essai-principale', world: 'etabli', name: 'principale', zones: [{ x: 0, y: 0, w: 10, h: 16 }], inventory: {}, solution: [],
    entities: [
      { type: 'ball', x: 2, y: 2, heldBy: 'b' }, { type: 'ball', x: 4, y: 2 }, { type: 'ball', x: 6, y: 2, main: true },
      { type: 'button', id: 'b', x: 6, y: 9.87 }, floor(0, 10, 10), { type: 'goal', x: 2, y: 9 },
      { type: 'fan', x: 8.5, y: 8, angle: 180, heldBy: 'b' }, { type: 'crate', x: 8, y: 9.5, size: 0.6 },
    ] },
];

function tentative(level: LevelDef, placements: Placement[], gravityScale?: number) {
  const sim = new Simulation(level, placements, gravityScale ? { gravityScale } : {});
  const evenements: unknown[] = [];
  const reperes: string[] = [];
  // Un pas avant le lancement : rien ne doit bouger.
  sim.step();
  sim.launch();
  let pas = 0;
  const max = Math.ceil(30 / (1 / 60)) + 10;
  while (pas < max && sim.outcome === 'running') {
    for (const ev of sim.step()) evenements.push([pas, ev]);
    pas++;
    if (pas % 10 === 0) reperes.push(empreinte(sim));
  }
  return {
    level: level.id,
    ...(LEVELS.includes(level) ? {} : { def: level }),
    placements,
    ...(gravityScale ? { gravityScale } : {}),
    resultat: sim.outcome,
    pas,
    temps: sim.time,
    etincelles: sim.sparks,
    total: sim.totalSparks,
    evenements,
    reperes,
    acteurs: sim.actors.map((a) => ({
      uid: a.uid, kind: a.kind, id: a.id ?? null, placed: a.placed, w: a.w, h: a.h, r: a.r,
      x: a.x, y: a.y, angle: a.angle, heldBy: a.heldBy ?? null, on: a.on, gone: a.gone, main: a.main,
      corps: a.body !== null,
    })),
  };
}

export function simulationsFixture() {
  const runs = [];
  for (const level of LEVELS) {
    const rng = mulberry32(7000 + LEVELS.indexOf(level));
    runs.push(tentative(level, [...level.solution]));
    runs.push(tentative(level, [...level.solution], 1.03));
    for (let k = 0; k < 4; k++) runs.push(tentative(level, posesAleatoires(level, rng)));
  }
  for (const level of ESSAIS) runs.push(tentative(level, []));
  return { runs };
}

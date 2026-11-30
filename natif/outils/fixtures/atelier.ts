/**
 * Atelier : validation des poses, glisser, rotation, sélection au doigt et pose au clavier.
 * Des cas tirés au hasard (reproductibles) sur chaque niveau, avec la réponse du jeu web.
 */
import { LEVELS } from '../../../src/core/levels';
import { boxCorners, boxesOverlap, normAngle, rotate, snap } from '../../../src/core/geometry';
import { checkSpot, entityBox, stockLeft, validatePlacements } from '../../../src/core/placement';
import { clampToZones, hitPiece, pieceOutline, placeAt, removePiece, rotatePiece, snapInZones, snapped } from '../../../src/core/editor';
import { freeSpot, nudgePiece } from '../../../src/core/keyboard-edit';
import type { Placement, PieceKind } from '../../../src/core/types';
import { PIECE_KINDS } from '../../../src/core/types';
import { mulberry32 } from './commun';
import { posesAleatoires } from './simulations';

const r = (v: number): number => Math.round(v * 1000) / 1000;

export function atelierFixture() {
  const rng = mulberry32(31337);
  const geometrie = [];
  for (let i = 0; i < 300; i++) {
    const a = { x: r(rng() * 10), y: r(rng() * 16), w: r(0.2 + rng() * 3), h: r(0.2 + rng() * 2), angle: Math.floor(rng() * 24) * 15 };
    const b = { x: r(a.x + (rng() - 0.5) * 4), y: r(a.y + (rng() - 0.5) * 4), w: r(0.2 + rng() * 3), h: r(0.2 + rng() * 2), angle: r(rng() * 360) };
    const margin = [0, -0.02, 0.1][i % 3]!;
    geometrie.push({
      a, b, margin, overlap: boxesOverlap(a, b, margin), corners: boxCorners(a.x, a.y, a.w, a.h, a.angle),
      rotate: rotate(a.x, a.y, b.angle), snap: snap(b.x, 0.25), norm: normAngle(b.angle - 400),
    });
  }
  const niveaux = LEVELS.map((level, li) => {
    const lr = mulberry32(500 + li);
    const sol = [...level.solution];
    const spots = [];
    for (let i = 0; i < 160; i++) {
      const kind = PIECE_KINDS[Math.floor(lr() * 3)] as PieceKind;
      const onGrid = lr() < 0.75;
      const x = onGrid ? Math.round((lr() * 12 - 1) * 4) / 4 : r(lr() * 12 - 1);
      const y = onGrid ? Math.round((lr() * 18 - 1) * 4) / 4 : r(lr() * 18 - 1);
      const angle = lr() < 0.85 ? Math.floor(lr() * 24) * 15 : [7.5, -15, 360, 372][Math.floor(lr() * 4)]!;
      const others = sol.slice(0, Math.floor(lr() * (sol.length + 1)));
      const p = { kind, x, y, angle };
      spots.push({ p, others, result: checkSpot(level, p, others) });
    }
    const ensembles = [];
    for (let i = 0; i < 12; i++) {
      const base = i % 3 === 0 ? sol : posesAleatoires(level, lr);
      const set = i % 4 === 1 ? [...base, ...base.map((p) => ({ ...p }))] : base;
      ensembles.push({ placements: set, check: validatePlacements(level, set), stock: PIECE_KINDS.map((k) => stockLeft(level, set, k)) });
    }
    const gestes = [];
    for (let i = 0; i < 40; i++) {
      const x = r(lr() * 12 - 1);
      const y = r(lr() * 18 - 1);
      const kind = PIECE_KINDS[Math.floor(lr() * 3)] as PieceKind;
      const angle = r(lr() * 720 - 360);
      const cand = snapped(kind, x, y, angle);
      const index = sol.length > 0 && lr() < 0.5 ? Math.floor(lr() * sol.length) : null;
      const inZone = snapInZones(level, x, y);
      gestes.push({
        x, y, kind, angle, snapped: cand, clamp: clampToZones(level, x, y), snapIn: inZone,
        index, placeAt: placeAt(level, sol, index, { ...cand, ...inZone }),
        hit: hitPiece(sol, x, y), hitLarge: hitPiece(sol, x, y, 0.6),
      });
    }
    const rotations = sol.map((_, i) => ({ index: i, plus: rotatePiece(level, sol, i, 1), moins: rotatePiece(level, sol, i, -1) }));
    const retraits = sol.map((_, i) => removePiece(sol, i));
    const contours = sol.map((p) => pieceOutline(p));
    const libres = PIECE_KINDS.map((k) => freeSpot(level, [], k));
    const clavier = [];
    const depart: Placement[] = [];
    for (const k of PIECE_KINDS) {
      const s = freeSpot(level, depart, k);
      if (s) depart.push(s);
    }
    for (let i = 0; i < depart.length; i++) {
      for (const [dx, dy] of [[1, 0], [-1, 0], [0, 1], [0, -1], [1, 1], [-1, -1], [1, -1], [0, 0]] as const) {
        clavier.push({ placements: depart, index: i, dx, dy, result: nudgePiece(level, depart, i, dx, dy) });
      }
    }
    return {
      id: level.id, spots, ensembles, gestes, rotations, retraits, contours, libres,
      libresApres: PIECE_KINDS.map((k) => freeSpot(level, sol, k)), clavier,
      boites: level.entities.map((e) => entityBox(e)),
    };
  });
  return { geometrie, niveaux };
}

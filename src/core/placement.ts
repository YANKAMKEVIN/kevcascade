import { DIM, SNAP, boxesOverlap, pieceSize, rotate } from './geometry';
import type { EntityDef, LevelDef, Placement, PieceKind, Zone } from './types';
import { WORLD_H, WORLD_W } from './types';

export type PlacementError = 'angle' | 'grid' | 'stock' | 'zone' | 'bounds' | 'overlap';

export interface PlacementCheck {
  ok: boolean;
  errors: { index: number; reason: PlacementError }[];
}

type OBB = { x: number; y: number; w: number; h: number; angle: number };

const EPS = 1e-6;

export function inZone(z: Zone, x: number, y: number): boolean {
  return x >= z.x - EPS && x <= z.x + z.w + EPS && y >= z.y - EPS && y <= z.y + z.h + EPS;
}

export function pieceBox(p: Placement): OBB {
  const { w, h } = pieceSize(p.kind);
  return { x: p.x, y: p.y, w, h, angle: p.angle };
}

/** Boîte englobante (au repos) d'une entité du niveau, ou null si elle ne gêne pas la pose. */
export function entityBox(e: EntityDef): OBB | null {
  const angle = 'angle' in e && e.angle !== undefined ? e.angle : 0;
  switch (e.type) {
    case 'wall':
    case 'gate':
      return { x: e.x, y: e.y, w: e.w, h: e.h, angle };
    case 'ball':
      return { x: e.x, y: e.y, w: DIM.ballR * 2, h: DIM.ballR * 2, angle: 0 };
    case 'goal':
      return { x: e.x, y: e.y, w: DIM.goalR * 2, h: DIM.goalR * 2, angle: 0 };
    case 'spark':
      return null;
    case 'domino': {
      const off = rotate(0, -DIM.domino.h / 2, angle);
      return { x: e.x + off.x, y: e.y + off.y, w: DIM.domino.w, h: DIM.domino.h, angle };
    }
    case 'crate': {
      const s = e.size ?? DIM.crate;
      return { x: e.x, y: e.y, w: s, h: s, angle: 0 };
    }
    case 'weight':
      return { x: e.x, y: e.y, ...DIM.weight, angle: 0 };
    case 'seesaw':
      return { x: e.x, y: e.y, w: e.length, h: 0.22, angle };
    case 'spring':
      return { x: e.x, y: e.y, ...DIM.spring, angle };
    case 'fan':
      return { x: e.x, y: e.y, w: DIM.fan.w, h: DIM.fan.h, angle };
    case 'button':
      return { x: e.x, y: e.y, ...DIM.button, angle };
    case 'firecracker':
      return { x: e.x, y: e.y, w: DIM.firecracker.w, h: DIM.firecracker.h, angle: 0 };
  }
}

function onGrid(v: number): boolean {
  return Math.abs(v / SNAP.grid - Math.round(v / SNAP.grid)) < 1e-4;
}

/** Vérifie qu'une pièce peut être posée à cet endroit (indépendamment du stock). */
export function checkSpot(level: LevelDef, p: Placement, others: readonly Placement[]): PlacementError | null {
  if (!Number.isFinite(p.angle) || p.angle < 0 || p.angle >= 360 || !onGrid(p.angle / SNAP.angle * SNAP.grid)) return 'angle';
  if (!onGrid(p.x) || !onGrid(p.y)) return 'grid';
  if (!level.zones.some((z) => inZone(z, p.x, p.y))) return 'zone';
  const box = pieceBox(p);
  const r = Math.hypot(box.w, box.h) / 2;
  if (p.x - r < -1 || p.x + r > WORLD_W + 1 || p.y - r < -1 || p.y + r > WORLD_H + 1) return 'bounds';
  for (const e of level.entities) {
    const eb = entityBox(e);
    if (eb && boxesOverlap(box, eb, -0.02)) return 'overlap';
  }
  for (const o of others) if (o !== p && boxesOverlap(box, pieceBox(o), -0.02)) return 'overlap';
  return null;
}

export function stockLeft(level: LevelDef, placements: readonly Placement[], kind: PieceKind): number {
  const used = placements.filter((p) => p.kind === kind).length;
  return (level.inventory[kind] ?? 0) - used;
}

/** Validation complète d'un ensemble de poses (utilisée par le jeu, les tests et la sauvegarde). */
export function validatePlacements(level: LevelDef, placements: readonly Placement[]): PlacementCheck {
  const errors: PlacementCheck['errors'] = [];
  const counts: Partial<Record<PieceKind, number>> = {};
  placements.forEach((p, index) => {
    counts[p.kind] = (counts[p.kind] ?? 0) + 1;
    if ((counts[p.kind] ?? 0) > (level.inventory[p.kind] ?? 0)) {
      errors.push({ index, reason: 'stock' });
      return;
    }
    const err = checkSpot(level, p, placements.slice(0, index));
    if (err) errors.push({ index, reason: err });
  });
  return { ok: errors.length === 0, errors };
}

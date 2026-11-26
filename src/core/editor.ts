/** Logique pure de l'atelier : poser, déplacer, tourner, retirer des pièces. */
import { SNAP, boxCorners, normAngle, pieceSize, snap } from './geometry';
import { checkSpot, inZone, stockLeft, type PlacementError } from './placement';
import type { LevelDef, Placement, PieceKind } from './types';

export const DEFAULT_ANGLE: Record<PieceKind, number> = { plank: 0, spring: 0, fan: 0 };

export function snapped(kind: PieceKind, x: number, y: number, angle: number): Placement {
  return { kind, x: snap(x, SNAP.grid), y: snap(y, SNAP.grid), angle: normAngle(snap(angle, SNAP.angle)) };
}

/** Rapproche un point de la zone la plus proche (pour que le glisser « colle » à la zone). */
export function clampToZones(level: LevelDef, x: number, y: number): { x: number; y: number } {
  let best = { x, y };
  let bestD = Infinity;
  for (const z of level.zones) {
    if (inZone(z, x, y)) return { x, y };
    const cx = Math.min(z.x + z.w, Math.max(z.x, x));
    const cy = Math.min(z.y + z.h, Math.max(z.y, y));
    const d = Math.hypot(cx - x, cy - y);
    if (d < bestD) {
      bestD = d;
      best = { x: cx, y: cy };
    }
  }
  return best;
}

export interface EditResult {
  placements: Placement[];
  error: PlacementError | null;
}

/** Pose (index = null) ou déplace (index) une pièce. En cas d'erreur, rien ne change. */
export function placeAt(level: LevelDef, placements: readonly Placement[], index: number | null, cand: Placement): EditResult {
  const others = placements.filter((_, i) => i !== index);
  if (index === null && stockLeft(level, placements, cand.kind) <= 0) return { placements: [...placements], error: 'stock' };
  const err = checkSpot(level, cand, others);
  if (err) return { placements: [...placements], error: err };
  const next = [...placements];
  if (index === null) next.push(cand);
  else next[index] = cand;
  return { placements: next, error: null };
}

/** Tourne d'un cran ; saute les angles impossibles. */
export function rotatePiece(level: LevelDef, placements: readonly Placement[], index: number, dir: 1 | -1): EditResult {
  const p = placements[index];
  if (!p) return { placements: [...placements], error: null };
  const others = placements.filter((_, i) => i !== index);
  for (let k = 1; k < 360 / SNAP.angle; k++) {
    const cand = { ...p, angle: normAngle(p.angle + dir * k * SNAP.angle) };
    if (!checkSpot(level, cand, others)) {
      const next = [...placements];
      next[index] = cand;
      return { placements: next, error: null };
    }
  }
  return { placements: [...placements], error: 'overlap' };
}

export function removePiece(placements: readonly Placement[], index: number): Placement[] {
  return placements.filter((_, i) => i !== index);
}

/** Indice de la pièce sous le point (tolérance tactile en mètres), ou -1. */
export function hitPiece(placements: readonly Placement[], x: number, y: number, tol = 0.25): number {
  for (let i = placements.length - 1; i >= 0; i--) {
    const p = placements[i]!;
    const { w, h } = pieceSize(p.kind);
    const a = (-p.angle * Math.PI) / 180;
    const dx = x - p.x;
    const dy = y - p.y;
    const lx = dx * Math.cos(a) - dy * Math.sin(a);
    const ly = dx * Math.sin(a) + dy * Math.cos(a);
    if (Math.abs(lx) <= w / 2 + tol && Math.abs(ly) <= h / 2 + tol + 0.15) return i;
  }
  return -1;
}

export function pieceOutline(p: Placement): { x: number; y: number }[] {
  const { w, h } = pieceSize(p.kind);
  return boxCorners(p.x, p.y, w, h, p.angle);
}

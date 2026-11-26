/** Petits outils pour écrire les niveaux à la main de façon lisible. */
import type { DominoDef, EntityDef, Placement, PieceKind, WallDef, Zone } from '../types';

const r3 = (v: number): number => Math.round(v * 1000) / 1000;

/** Mur/rampe défini par ses deux extrémités (épaisseur t). */
export function ramp(x1: number, y1: number, x2: number, y2: number, t = 0.3, id?: string): WallDef {
  const len = Math.hypot(x2 - x1, y2 - y1);
  const angle = (Math.atan2(y2 - y1, x2 - x1) * 180) / Math.PI;
  return { type: 'wall', x: r3((x1 + x2) / 2), y: r3((y1 + y2) / 2), w: r3(len), h: t, angle: r3(angle), ...(id ? { id } : {}) };
}

/** Sol horizontal dont le DESSUS est à la hauteur y. */
export function floor(x1: number, x2: number, y: number, t = 0.3): WallDef {
  return { type: 'wall', x: r3((x1 + x2) / 2), y: r3(y + t / 2), w: r3(x2 - x1), h: t };
}

/** Pilier vertical de x, du haut y1 au bas y2. */
export function pillar(x: number, y1: number, y2: number, t = 0.3): WallDef {
  return { type: 'wall', x, y: r3((y1 + y2) / 2), w: t, h: r3(y2 - y1) };
}

/** Rangée de dominos posés sur un sol de hauteur y ; le premier peut être penché. */
export function dominoRow(x0: number, y: number, n: number, gap = 0.7, firstTilt = 0): DominoDef[] {
  return Array.from({ length: n }, (_, i) => ({
    type: 'domino' as const,
    x: r3(x0 + i * gap),
    y,
    ...(i === 0 && firstTilt ? { angle: firstTilt } : {}),
  }));
}

export function zone(x: number, y: number, w: number, h: number): Zone {
  return { x, y, w, h };
}

export function put(kind: PieceKind, x: number, y: number, angle = 0): Placement {
  return { kind, x, y, angle };
}

export type Entities = EntityDef[];

/** Dimensions et réglages physiques partagés par la simulation, le rendu et la validation. */

export const DIM = {
  ballR: 0.3,
  plank: { w: 2.4, h: 0.24 },
  spring: { w: 1.0, h: 0.42 },
  fan: { w: 0.8, h: 0.8, reach: 4.6, width: 1.5, force: 26 },
  domino: { w: 0.22, h: 1.1 },
  crate: 0.9,
  weight: { w: 0.9, h: 0.7 },
  button: { w: 1.0, h: 0.26 },
  firecracker: { w: 0.4, h: 0.8, radius: 3.2, impulse: 10 },
  goalR: 0.6,
  sparkR: 0.38,
} as const;

export const PHYS = {
  gravity: 10,
  dt: 1 / 60,
  velocityIters: 8,
  positionIters: 3,
  springSpeed: 12.5,
  /** Durée max d'une tentative (s). */
  timeLimit: 30,
  /** Temps d'immobilité avant d'annoncer l'échec (s). */
  restDelay: 1.6,
  /** Délai de mèche entre deux pétards reliés (s). */
  fuse: 0.3,
} as const;

/** Pas de la grille de pose (m) et pas angulaire (degrés). */
export const SNAP = { grid: 0.25, angle: 15 } as const;

export const DEG = Math.PI / 180;

export function rotate(x: number, y: number, deg: number): { x: number; y: number } {
  const a = deg * DEG;
  const c = Math.cos(a);
  const s = Math.sin(a);
  return { x: x * c - y * s, y: x * s + y * c };
}

export function snap(v: number, step: number): number {
  return Math.round(v / step) * step;
}

export function normAngle(deg: number): number {
  const r = deg % 360;
  return r < 0 ? r + 360 : r;
}

/** Demi-dimensions de la boîte d'une pièce posable. */
export function pieceSize(kind: 'plank' | 'spring' | 'fan'): { w: number; h: number } {
  switch (kind) {
    case 'plank':
      return DIM.plank;
    case 'spring':
      return DIM.spring;
    case 'fan':
      return DIM.fan;
  }
}

/** Les 4 coins d'une boîte orientée (centre, taille, angle). */
export function boxCorners(cx: number, cy: number, w: number, h: number, angle: number): { x: number; y: number }[] {
  const hw = w / 2;
  const hh = h / 2;
  return [
    [-hw, -hh],
    [hw, -hh],
    [hw, hh],
    [-hw, hh],
  ].map(([px, py]) => {
    const r = rotate(px as number, py as number, angle);
    return { x: cx + r.x, y: cy + r.y };
  });
}

/** Test de recouvrement de deux boîtes orientées (théorème des axes séparateurs). */
export function boxesOverlap(
  a: { x: number; y: number; w: number; h: number; angle: number },
  b: { x: number; y: number; w: number; h: number; angle: number },
  margin = 0,
): boolean {
  const ca = boxCorners(a.x, a.y, a.w + margin, a.h + margin, a.angle);
  const cb = boxCorners(b.x, b.y, b.w + margin, b.h + margin, b.angle);
  const axes = [a.angle, a.angle + 90, b.angle, b.angle + 90].map((d) => ({ x: Math.cos(d * DEG), y: Math.sin(d * DEG) }));
  for (const ax of axes) {
    const pa = ca.map((p) => p.x * ax.x + p.y * ax.y);
    const pb = cb.map((p) => p.x * ax.x + p.y * ax.y);
    if (Math.max(...pa) < Math.min(...pb) || Math.max(...pb) < Math.min(...pa)) return false;
  }
  return true;
}

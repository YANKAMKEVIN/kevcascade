import { WORLD_H, WORLD_W } from '../core/types';

/** Projection monde (mètres) → écran (pixels CSS). */
export interface Camera {
  scale: number;
  ox: number;
  oy: number;
}

/** Ajuste le plateau dans un rectangle en gardant les proportions et une marge. */
export function fitCamera(viewW: number, viewH: number, pad = 8): Camera {
  const scale = Math.max(1, Math.min((viewW - pad * 2) / WORLD_W, (viewH - pad * 2) / WORLD_H));
  return { scale, ox: (viewW - WORLD_W * scale) / 2, oy: (viewH - WORLD_H * scale) / 2 };
}

/** Marges occupées par l'interface autour du plateau (pixels CSS). */
export interface Insets {
  top: number;
  right: number;
  bottom: number;
  left: number;
}

/** Ajuste le plateau dans l'espace laissé libre par l'interface (en haut/bas en portrait, sur les côtés en paysage). */
export function fitInsets(viewW: number, viewH: number, inset: Insets, pad = 8): Camera {
  const c = fitCamera(Math.max(0, viewW - inset.left - inset.right), Math.max(0, viewH - inset.top - inset.bottom), pad);
  return { scale: c.scale, ox: c.ox + inset.left, oy: c.oy + inset.top };
}

export function toScreen(c: Camera, x: number, y: number): { x: number; y: number } {
  return { x: c.ox + x * c.scale, y: c.oy + y * c.scale };
}

export function toWorld(c: Camera, sx: number, sy: number): { x: number; y: number } {
  return { x: (sx - c.ox) / c.scale, y: (sy - c.oy) / c.scale };
}

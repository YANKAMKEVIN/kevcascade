import type { Insets } from '../render/camera';

/**
 * Téléphone couché : l'interface passe sur les côtés du plateau (titre à gauche, pièces et Lancer à droite)
 * au lieu de l'écraser en haut et en bas. Même requête que dans `styles.css` (vérifié par un test).
 */
export const SIDE_LAYOUT_QUERY = '(orientation: landscape) and (max-height: 560px)';

/** Rectangle minimal (ce que renvoie getBoundingClientRect). */
export interface Box {
  top: number;
  right: number;
  bottom: number;
  left: number;
}

/** Espace pris par l'interface autour du plateau, selon la disposition. */
export function boardInsets(w: number, h: number, side: boolean, top: Box | null, tray: Box | null): Insets {
  if (side) {
    return {
      top: 0,
      bottom: 0,
      left: top ? Math.max(0, top.right) : 0,
      right: tray ? Math.max(0, w - tray.left) : 0,
    };
  }
  return {
    top: (top?.bottom ?? 0) + 4,
    bottom: Math.max(0, (tray ? h - tray.top : 0) - 6),
    left: 0,
    right: 0,
  };
}
